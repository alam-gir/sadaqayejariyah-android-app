package com.sadaqayejariyah.app.data.remote

import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/** Endpoints that must never carry a (possibly stale) bearer token. */
private val NO_AUTH_PATHS = listOf(
    "api/auth/register",
    "api/auth/login",
    "api/auth/refresh",
    "api/auth/password-reset/request",
    "api/auth/password-reset/confirm",
)

@Singleton
class AuthInterceptor @Inject constructor(
    private val tokenStore: TokenStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath.removePrefix("/")
        if (NO_AUTH_PATHS.any { path == it }) {
            return chain.proceed(request)
        }
        val token = tokenStore.currentAccessToken() ?: return chain.proceed(request)
        val authed = request.newBuilder()
            .header("Authorization", "Bearer $token")
            .build()
        return chain.proceed(authed)
    }
}
