package com.example.sadaqayejariyah.core.util

import java.security.MessageDigest

/**
 * Local-only password hashing (SHA-256). This is fine for on-device auth while there is
 * no backend, but once a real server exists, password hashing must move server-side
 * (bcrypt/argon2) — never trust a client-computed hash as the source of truth.
 */
object PasswordHasher {
    fun hash(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun matches(raw: String, hash: String?): Boolean {
        if (hash == null) return false
        return hash(raw) == hash
    }

    fun generateResetCode(): String = (100000..999999).random().toString()
}
