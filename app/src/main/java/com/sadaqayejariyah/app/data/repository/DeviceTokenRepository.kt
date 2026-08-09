package com.sadaqayejariyah.app.data.repository

import com.google.firebase.messaging.FirebaseMessaging
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.ApiService
import com.sadaqayejariyah.app.data.remote.dto.RegisterDeviceTokenRequestDto
import com.sadaqayejariyah.app.data.remote.safeApiCall
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Registers/unregisters this device's FCM token against `POST /api/device-tokens` /
 * `DELETE /api/device-tokens/{token}` (BACKEND_API_SPEC.md § Notification endpoints). Every call
 * site treats this as best-effort — a failure here (offline, Firebase misconfigured, no token
 * yet) never blocks or fails login/logout/app-start, it just means this device won't receive
 * push until the next successful registration.
 */
@Singleton
class DeviceTokenRepository @Inject constructor(
    private val apiService: ApiService,
) {
    /** Call on login/register success and on app start when already logged in, per the spec's "call on every app start" note (also bumps `last_seen_at` server-side). */
    suspend fun registerCurrentToken(): ApiResult<Unit> {
        val token = fetchFcmToken() ?: return ApiResult.UnknownError(IllegalStateException("No FCM token available"))
        return registerToken(token)
    }

    /** Called by [com.sadaqayejariyah.app.notification.AppFirebaseMessagingService.onNewToken] whenever FCM rotates the token. */
    suspend fun registerToken(token: String): ApiResult<Unit> =
        safeApiCall { apiService.registerDeviceToken(RegisterDeviceTokenRequestDto(token)) }.toUnit()

    /** Call on logout, while the session's bearer token is still valid — a signed-out device should stop receiving pushes meant for that account. */
    suspend fun unregisterCurrentToken(): ApiResult<Unit> {
        val token = fetchFcmToken() ?: return ApiResult.Success(Unit) // nothing to unregister
        return safeApiCall { apiService.unregisterDeviceToken(token) }.toUnit()
    }

    private suspend fun fetchFcmToken(): String? = suspendCancellableCoroutine { cont ->
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token -> if (cont.isActive) cont.resume(token) }
            .addOnFailureListener { if (cont.isActive) cont.resume(null) }
    }
}

private fun <T> ApiResult<T>.toUnit(): ApiResult<Unit> = when (this) {
    is ApiResult.Success -> ApiResult.Success(Unit)
    is ApiResult.KnownError -> this
    is ApiResult.NetworkError -> this
    is ApiResult.UnknownError -> this
}
