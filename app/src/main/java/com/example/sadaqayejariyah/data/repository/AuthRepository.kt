package com.example.sadaqayejariyah.data.repository

import com.example.sadaqayejariyah.core.util.PasswordHasher
import com.example.sadaqayejariyah.data.local.dao.UserDao
import com.example.sadaqayejariyah.data.local.entity.PasswordResetCodeEntity
import com.example.sadaqayejariyah.data.local.entity.UserEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject
import javax.inject.Singleton

sealed class AuthResult {
    data class Success(val user: UserEntity) : AuthResult()
    data class Failure(val messageKey: String) : AuthResult()
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class AuthRepository @Inject constructor(
    private val userDao: UserDao,
    private val preferencesRepository: PreferencesRepository,
) {
    /** Current logged-in user, or null for guest. Reacts to both session changes and profile edits. */
    val currentUser: Flow<UserEntity?> = preferencesRepository.currentUserId.flatMapLatest { id ->
        if (id == null) kotlinx.coroutines.flow.flowOf(null) else userDao.observeById(id)
    }

    suspend fun findByPhone(phone: String): UserEntity? = userDao.findByPhone(phone.trim())

    suspend fun register(name: String, phone: String, countryCode: String, countryIso: String, password: String?): AuthResult {
        val existing = userDao.findByPhone(phone.trim())
        if (existing != null) return AuthResult.Failure("phoneAlreadyRegistered")
        val user = UserEntity(
            name = name.trim(),
            phone = phone.trim(),
            countryCode = countryCode,
            countryIso = countryIso,
            passwordHash = password?.takeIf { it.isNotBlank() }?.let { PasswordHasher.hash(it) },
        )
        val id = userDao.insert(user)
        val saved = user.copy(id = id)
        preferencesRepository.setCurrentUserId(id)
        return AuthResult.Success(saved)
    }

    suspend fun login(phone: String, password: String?): AuthResult {
        val user = userDao.findByPhone(phone.trim()) ?: return AuthResult.Failure("userNotFound")
        if (user.isBlocked) return AuthResult.Failure("userBlocked")
        if (user.passwordHash != null) {
            if (password.isNullOrBlank() || !PasswordHasher.matches(password, user.passwordHash)) {
                return AuthResult.Failure("invalidCredentials")
            }
        }
        preferencesRepository.setCurrentUserId(user.id)
        return AuthResult.Success(user)
    }

    suspend fun logout() {
        preferencesRepository.setCurrentUserId(null)
    }

    suspend fun setPassword(userId: Long, newPassword: String) {
        userDao.setPasswordHash(userId, PasswordHasher.hash(newPassword))
    }

    suspend fun updateProfile(userId: Long, name: String, avatarUri: String?) {
        userDao.updateProfile(userId, name, avatarUri)
    }

    suspend fun changePhone(userId: Long, newPhone: String): Boolean {
        val existing = userDao.findByPhone(newPhone.trim())
        if (existing != null && existing.id != userId) return false
        userDao.setPhone(userId, newPhone.trim())
        return true
    }

    /** Generates a 6-digit reset code, stored server-side-equivalent (Room) so an admin can relay it — no OTP/SMS provider exists. */
    suspend fun generateResetCode(phone: String): String? {
        val user = userDao.findByPhone(phone.trim()) ?: return null
        val code = PasswordHasher.generateResetCode()
        userDao.insertResetCode(
            PasswordResetCodeEntity(
                userId = user.id,
                code = code,
                expiresAt = System.currentTimeMillis() + 15 * 60 * 1000,
            )
        )
        return code
    }

    suspend fun resetPassword(phone: String, code: String, newPassword: String): AuthResult {
        val user = userDao.findByPhone(phone.trim()) ?: return AuthResult.Failure("userNotFound")
        val resetCode = userDao.findValidResetCode(user.id, code.trim())
            ?: return AuthResult.Failure("invalidResetCode")
        if (resetCode.expiresAt < System.currentTimeMillis()) return AuthResult.Failure("invalidResetCode")
        userDao.updateResetCode(resetCode.copy(used = true))
        userDao.setPasswordHash(user.id, PasswordHasher.hash(newPassword))
        preferencesRepository.setCurrentUserId(user.id)
        return AuthResult.Success(user)
    }

    suspend fun latestResetCodeFor(userId: Long): PasswordResetCodeEntity? = userDao.latestResetCodeFor(userId)

    fun observeAllUsers() = userDao.observeAll()

    suspend fun setBlocked(userId: Long, blocked: Boolean) = userDao.setBlocked(userId, blocked)
}
