package com.sadaqayejariyah.app.data.remote

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class SessionTokens(
    val accessToken: String,
    val refreshToken: String,
    /** Epoch millis the access token expires at (server issues 30-min JWTs). */
    val accessTokenExpiresAt: Long,
    /** Server-side user id (uuid) — the identity backing the current session. */
    val userId: String,
    val role: String,
)

/**
 * Encrypted, persisted holder for the current session's access/refresh tokens. Also mirrors
 * the session in an in-memory [StateFlow] so the rest of the app (and [TokenAuthenticator]/
 * [AuthInterceptor]) can react without touching disk on every read.
 */
@Singleton
class TokenStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "sadaqaye_jariyah_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private val _session = MutableStateFlow(loadFromDisk())
    val session: StateFlow<SessionTokens?> = _session.asStateFlow()

    private fun loadFromDisk(): SessionTokens? {
        val access = prefs.getString(KEY_ACCESS, null) ?: return null
        val refresh = prefs.getString(KEY_REFRESH, null) ?: return null
        val userId = prefs.getString(KEY_USER_ID, null) ?: return null
        val role = prefs.getString(KEY_ROLE, null) ?: "user"
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        return SessionTokens(access, refresh, expiresAt, userId, role)
    }

    @Synchronized
    fun save(tokens: SessionTokens) {
        prefs.edit()
            .putString(KEY_ACCESS, tokens.accessToken)
            .putString(KEY_REFRESH, tokens.refreshToken)
            .putLong(KEY_EXPIRES_AT, tokens.accessTokenExpiresAt)
            .putString(KEY_USER_ID, tokens.userId)
            .putString(KEY_ROLE, tokens.role)
            .apply()
        _session.value = tokens
    }

    /** Updates just the access/refresh pair after a successful refresh, keeping identity fields. */
    @Synchronized
    fun updateAccessTokens(accessToken: String, refreshToken: String, expiresAt: Long) {
        val current = _session.value ?: return
        save(current.copy(accessToken = accessToken, refreshToken = refreshToken, accessTokenExpiresAt = expiresAt))
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
        _session.value = null
    }

    fun currentAccessToken(): String? = _session.value?.accessToken
    fun currentRefreshToken(): String? = _session.value?.refreshToken
    fun currentUserId(): String? = _session.value?.userId
    fun isLoggedIn(): Boolean = _session.value != null

    companion object {
        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_EXPIRES_AT = "access_token_expires_at"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_ROLE = "role"

        /** Access tokens are 30-minute JWTs (spec) — treat as expired a bit early to be safe. */
        const val ACCESS_TOKEN_TTL_MS = 30 * 60 * 1000L
        const val EXPIRY_SAFETY_MARGIN_MS = 30 * 1000L
    }
}
