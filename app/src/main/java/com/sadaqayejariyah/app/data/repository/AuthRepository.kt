package com.sadaqayejariyah.app.data.repository

import com.sadaqayejariyah.app.data.local.dao.UserDao
import com.sadaqayejariyah.app.data.local.entity.UserEntity
import com.sadaqayejariyah.app.data.remote.ApiErrorCode
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.ApiService
import com.sadaqayejariyah.app.data.remote.SessionTokens
import com.sadaqayejariyah.app.data.remote.TokenStore
import com.sadaqayejariyah.app.data.remote.dto.AdminUserListResponseDto
import com.sadaqayejariyah.app.data.remote.dto.BlockUserRequestDto
import com.sadaqayejariyah.app.data.remote.dto.ChangePhoneRequestDto
import com.sadaqayejariyah.app.data.remote.dto.LoginRequestDto
import com.sadaqayejariyah.app.data.remote.dto.LogoutRequestDto
import com.sadaqayejariyah.app.data.remote.dto.PasswordResetConfirmDto
import com.sadaqayejariyah.app.data.remote.dto.PasswordResetRequestDto
import com.sadaqayejariyah.app.data.remote.dto.RegisterRequestDto
import com.sadaqayejariyah.app.data.remote.dto.UpdateMeRequestDto
import com.sadaqayejariyah.app.data.remote.dto.UserDto
import com.sadaqayejariyah.app.data.remote.safeApiCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

sealed class AuthResult {
    data class Success(val user: UserEntity? = null) : AuthResult()
    data class Failure(val messageKey: String) : AuthResult()
}

/** App-wide auth events that screens outside the auth flow (e.g. MainActivity) may need to react to. */
sealed class AuthEvent {
    /** Session was force-cleared — either a 403 USER_BLOCKED response or an un-refreshable token. */
    object ForcedLogout : AuthEvent()
}

/** Minimal shape for the admin-only "look up a pending reset code" screen. */
data class AdminResetCodeInfo(val code: String, val expiresAtMillis: Long?, val isExpired: Boolean)

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class AuthRepository @Inject constructor(
    private val userDao: UserDao,
    private val preferencesRepository: PreferencesRepository,
    private val apiService: ApiService,
    private val tokenStore: TokenStore,
    private val deviceTokenRepository: DeviceTokenRepository,
) {
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _authEvents = MutableSharedFlow<AuthEvent>(extraBufferCapacity = 1)
    val authEvents: SharedFlow<AuthEvent> = _authEvents

    /** Current logged-in user, or null for guest. Reacts to both session changes and profile edits. */
    val currentUser: Flow<UserEntity?> = preferencesRepository.currentUserId.flatMapLatest { id ->
        if (id == null) kotlinx.coroutines.flow.flowOf(null) else userDao.observeById(id)
    }

    init {
        // Safety net for sessions cleared outside of explicit logout() — e.g. TokenAuthenticator
        // giving up after a failed refresh. Keeps the local "who am I" cache in sync with the
        // token store so the UI actually routes back to login instead of showing a stale user.
        repositoryScope.launch {
            var sawSession = false
            tokenStore.session.collect { session ->
                if (session != null) {
                    sawSession = true
                } else if (sawSession) {
                    sawSession = false
                    if (preferencesRepository.currentUserId.first() != null) {
                        preferencesRepository.setCurrentUserId(null)
                        _authEvents.tryEmit(AuthEvent.ForcedLogout)
                    }
                }
            }
        }
    }

    // --- Registration / login / logout ---

    suspend fun register(name: String, phone: String, countryCode: String, countryIso: String, password: String): AuthResult {
        if (password.length < 8) return AuthResult.Failure("passwordTooShort")
        val result = safeApiCall {
            apiService.register(RegisterRequestDto(name.trim(), phone.trim(), countryCode, countryIso, password))
        }
        return when (result) {
            is ApiResult.Success -> {
                val body = result.data
                persistSession(body.accessToken, body.refreshToken, body.user)
                val saved = upsertLocalUser(body.user, countryCode, countryIso)
                preferencesRepository.setCurrentUserId(saved.id)
                // Best-effort — never fails registration; the bearer token is already valid at
                // this point (persistSession ran above) so AuthInterceptor attaches it.
                runCatching { deviceTokenRepository.registerCurrentToken() }
                AuthResult.Success(saved)
            }
            else -> result.toFailure()
        }
    }

    suspend fun login(phone: String, password: String): AuthResult {
        val result = safeApiCall { apiService.login(LoginRequestDto(phone.trim(), password)) }
        handleUnauthorizedIfNeeded(result)
        return when (result) {
            is ApiResult.Success -> {
                val body = result.data
                persistSession(body.accessToken, body.refreshToken, body.user)
                val saved = upsertLocalUser(body.user, null, null)
                preferencesRepository.setCurrentUserId(saved.id)
                // Best-effort — never fails login; see BACKEND_API_SPEC.md's device-token endpoints.
                runCatching { deviceTokenRepository.registerCurrentToken() }
                AuthResult.Success(saved)
            }
            else -> result.toFailure()
        }
    }

    suspend fun logout() {
        // Best-effort, and must run BEFORE the session is cleared below — it needs the still-valid
        // bearer token to authenticate the DELETE call, and a signed-out device should stop
        // receiving pushes meant for this account.
        runCatching { deviceTokenRepository.unregisterCurrentToken() }
        val refreshToken = tokenStore.currentRefreshToken()
        if (refreshToken != null) {
            // Best-effort — we're clearing the local session regardless of whether this succeeds.
            runCatching { safeApiCall { apiService.logout(LogoutRequestDto(refreshToken)) } }
        }
        tokenStore.clear()
        preferencesRepository.setCurrentUserId(null)
    }

    /** Best-effort re-registration for an already-logged-in session — call once at app start (see MainActivity) so this device's token stays fresh (`last_seen_at`) without waiting for a fresh login. */
    suspend fun registerDeviceTokenIfLoggedIn() {
        if (currentUser.first() != null) {
            runCatching { deviceTokenRepository.registerCurrentToken() }
        }
    }

    private fun persistSession(accessToken: String, refreshToken: String, user: UserDto) {
        val expiresAt = System.currentTimeMillis() + TokenStore.ACCESS_TOKEN_TTL_MS - TokenStore.EXPIRY_SAFETY_MARGIN_MS
        tokenStore.save(SessionTokens(accessToken, refreshToken, expiresAt, user.id, user.role))
    }

    /** Best-effort refresh of the cached profile — call opportunistically (e.g. app start); never blocks the UI. */
    suspend fun refreshCurrentUserFromServer(): ApiResult<UserEntity> {
        val result = safeApiCall { apiService.me() }
        handleUnauthorizedIfNeeded(result)
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(upsertLocalUser(result.data, null, null))
            is ApiResult.KnownError -> result
            is ApiResult.NetworkError -> result
            is ApiResult.UnknownError -> result
        }
    }

    // --- Profile ---

    suspend fun updateProfile(userId: Long, name: String, avatarUri: String?): AuthResult {
        val result = safeApiCall { apiService.updateMe(UpdateMeRequestDto(name = name, avatarUrl = avatarUri)) }
        handleUnauthorizedIfNeeded(result)
        return when (result) {
            is ApiResult.Success -> AuthResult.Success(upsertLocalUser(result.data, null, null))
            else -> result.toFailure()
        }
    }

    suspend fun changePhone(userId: Long, newPhone: String): AuthResult {
        val result = safeApiCall { apiService.changePhone(ChangePhoneRequestDto(newPhone.trim())) }
        handleUnauthorizedIfNeeded(result)
        return when (result) {
            is ApiResult.Success -> AuthResult.Success(upsertLocalUser(result.data, null, null))
            else -> result.toFailure()
        }
    }

    // --- Password reset (admin-relayed code — see BACKEND_API_SPEC.md) ---

    /** Always resolves to a generic "if this number is registered..." outcome — never reveals whether the phone exists. */
    suspend fun requestPasswordReset(phone: String): AuthResult {
        val result = safeApiCall { apiService.requestPasswordReset(PasswordResetRequestDto(phone.trim())) }
        return when (result) {
            is ApiResult.Success -> AuthResult.Success(null)
            else -> result.toFailure()
        }
    }

    suspend fun confirmPasswordReset(phone: String, code: String, newPassword: String): AuthResult {
        val result = safeApiCall { apiService.confirmPasswordReset(PasswordResetConfirmDto(phone.trim(), code.trim(), newPassword)) }
        return when (result) {
            is ApiResult.Success -> AuthResult.Success(null)
            else -> result.toFailure()
        }
    }

    // --- Admin: users ---

    /** Local cache, reactive — reflects whatever the last successful [refreshAllUsersFromServer] call cached. */
    fun observeAllUsers(): Flow<List<UserEntity>> = userDao.observeAll()

    suspend fun refreshAllUsersFromServer(search: String? = null): ApiResult<List<UserEntity>> {
        val result = safeApiCall { apiService.adminListUsers(search = search?.ifBlank { null }) }
        handleUnauthorizedIfNeeded(result)
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(upsertUsers(result.data))
            is ApiResult.KnownError -> result
            is ApiResult.NetworkError -> result
            is ApiResult.UnknownError -> result
        }
    }

    private suspend fun upsertUsers(response: AdminUserListResponseDto): List<UserEntity> =
        response.users.map { upsertLocalUser(it, null, null) }

    /** Admin action — requires connectivity, no offline queueing (rare, low-volume). */
    suspend fun setBlocked(userId: Long, blocked: Boolean): ApiResult<Unit> {
        val serverId = userDao.findById(userId)?.serverId
            ?: return ApiResult.UnknownError(IllegalStateException("No serverId cached for local user $userId"))
        val result = safeApiCall { apiService.adminSetBlocked(serverId, BlockUserRequestDto(blocked)) }
        handleUnauthorizedIfNeeded(result)
        if (result is ApiResult.Success) upsertLocalUser(result.data, null, null)
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.KnownError -> result
            is ApiResult.NetworkError -> result
            is ApiResult.UnknownError -> result
        }
    }

    /** The only place a pending reset code is ever readable — admin-only, per BACKEND_API_SPEC.md. */
    suspend fun fetchAdminResetCode(userId: Long): ApiResult<AdminResetCodeInfo?> {
        val serverId = userDao.findById(userId)?.serverId
            ?: return ApiResult.UnknownError(IllegalStateException("No serverId cached for local user $userId"))
        val result = safeApiCall { apiService.adminGetResetCodes(serverId) }
        handleUnauthorizedIfNeeded(result)
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(
                AdminResetCodeInfo(result.data.code, parseIsoToMillisOrNull(result.data.expiresAt), result.data.isExpired)
            )
            // A 404 here means "no pending reset code for this user" — a normal, expected
            // state (e.g. they never requested one, or it was already used/replaced) —
            // not a failure the admin screen should show as an error.
            is ApiResult.KnownError -> if (result.code == ApiErrorCode.NOT_FOUND) ApiResult.Success(null) else result
            is ApiResult.NetworkError -> result
            is ApiResult.UnknownError -> result
        }
    }

    // --- Forced logout on USER_BLOCKED ---

    /** Repositories should call this after every API call so a blocked user is force-logged-out everywhere, not just in auth calls. */
    suspend fun handleUnauthorizedIfNeeded(result: ApiResult<*>) {
        if (result is ApiResult.KnownError && result.code == ApiErrorCode.USER_BLOCKED) {
            tokenStore.clear()
            preferencesRepository.setCurrentUserId(null)
            _authEvents.tryEmit(AuthEvent.ForcedLogout)
        }
    }

    // --- Local<->server identity mapping ---

    /**
     * Finds (by serverId) or creates the local cache row for a server user, so the rest of the
     * app's foreign keys (zikr sessions, competition submissions, admin participant lists, etc.)
     * can keep using a stable local Long id exactly as before the backend integration.
     */
    internal suspend fun upsertLocalUser(dto: UserDto, countryCode: String?, countryIso: String?): UserEntity {
        val existing = userDao.findByServerId(dto.id)
        val merged = UserEntity(
            id = existing?.id ?: 0,
            serverId = dto.id,
            name = dto.name,
            phone = dto.phone,
            countryCode = countryCode ?: existing?.countryCode ?: "+880",
            countryIso = countryIso ?: existing?.countryIso ?: "BD",
            passwordHash = null,
            role = dto.role,
            isBlocked = dto.isBlocked,
            avatarUri = dto.avatarUrl ?: existing?.avatarUri,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
        )
        return if (existing != null) {
            userDao.update(merged)
            merged
        } else {
            val id = userDao.insert(merged)
            merged.copy(id = id)
        }
    }

    private fun parseIsoToMillisOrNull(iso: String): Long? = runCatching {
        java.time.Instant.parse(iso).toEpochMilli()
    }.getOrNull()

    private fun <T> ApiResult<T>.toFailure(): AuthResult.Failure = when (this) {
        is ApiResult.KnownError -> AuthResult.Failure(toMessageKey())
        is ApiResult.NetworkError -> AuthResult.Failure("network")
        is ApiResult.UnknownError -> AuthResult.Failure("somethingWentWrong")
        is ApiResult.Success -> AuthResult.Failure("somethingWentWrong") // unreachable from call sites above
    }
}

/** Maps a known backend error code to a localization key understood by LoginScreen/ProfileScreen. */
fun ApiResult.KnownError.toMessageKey(): String = when (code) {
    ApiErrorCode.USER_BLOCKED -> "userBlocked"
    ApiErrorCode.INVALID_CREDENTIALS -> "invalidCredentials"
    ApiErrorCode.PHONE_TAKEN -> "phoneAlreadyRegistered"
    ApiErrorCode.INVALID_RESET_CODE -> "invalidResetCode"
    ApiErrorCode.USER_NOT_FOUND -> "userNotFound"
    ApiErrorCode.RATE_LIMITED -> "rateLimited"
    ApiErrorCode.NOT_PARTICIPANT -> "notParticipant"
    ApiErrorCode.COMPETITION_NOT_LIVE -> "competitionNotLive"
    ApiErrorCode.ALREADY_SUBMITTED_TODAY -> "onceDailyNote"
    else -> "somethingWentWrong"
}
