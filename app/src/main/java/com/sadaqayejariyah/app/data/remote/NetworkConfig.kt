package com.sadaqayejariyah.app.data.remote

/** Backend base URL — VPS, fronted by Nginx + Let's Encrypt (BACKEND_API_SPEC.md § Deployment target). */
object NetworkConfig {
    const val BASE_URL: String = "https://androidapi.sadaqayejariyah.org/"

    const val CONNECT_TIMEOUT_SECONDS = 15L
    const val READ_TIMEOUT_SECONDS = 20L
    const val WRITE_TIMEOUT_SECONDS = 20L
}
