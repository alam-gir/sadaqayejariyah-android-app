package com.sadaqayejariyah.app.data.remote

import com.sadaqayejariyah.app.data.remote.dto.RefreshRequestDto
import dagger.Lazy
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On a 401, refreshes the access token exactly once even under concurrent requests (mutex
 * single-flight — every caller that lands here while a refresh is already underway just waits
 * for it and reuses the result instead of firing another /auth/refresh call), then retries the
 * original request. If refresh fails, clears the session so the app routes back to login.
 *
 * [apiServiceProvider] is injected lazily to break the dependency cycle: the [ApiService] this
 * authenticator eventually calls is itself built from the OkHttpClient that installs this
 * authenticator.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val tokenStore: TokenStore,
    private val apiServiceProvider: Lazy<ApiService>,
) : Authenticator {

    private val mutex = Mutex()

    override fun authenticate(route: Route?, response: Response): Request? {
        // Don't try to refresh auth endpoints themselves, and don't loop forever.
        if (responseCount(response) >= 2) return null
        val failedToken = response.request.header("Authorization")?.removePrefix("Bearer ")

        val newAccessToken = runBlocking {
            mutex.withLock {
                // Another caller may have already refreshed while we were waiting on the lock.
                val current = tokenStore.currentAccessToken()
                if (current != null && current != failedToken) {
                    current
                } else {
                    refreshTokens()
                }
            }
        } ?: run {
            tokenStore.clear()
            return null
        }

        return response.request.newBuilder()
            .header("Authorization", "Bearer $newAccessToken")
            .build()
    }

    private suspend fun refreshTokens(): String? {
        val refreshToken = tokenStore.currentRefreshToken() ?: return null
        val result = safeApiCall { apiServiceProvider.get().refresh(RefreshRequestDto(refreshToken)) }
        return when (result) {
            is ApiResult.Success -> {
                val body = result.data
                val expiresAt = System.currentTimeMillis() + TokenStore.ACCESS_TOKEN_TTL_MS - TokenStore.EXPIRY_SAFETY_MARGIN_MS
                tokenStore.updateAccessTokens(body.accessToken, body.refreshToken, expiresAt)
                body.accessToken
            }
            else -> null
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
