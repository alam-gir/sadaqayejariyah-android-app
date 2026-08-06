package com.example.sadaqayejariyah.data.remote

import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton

data class User(
    val id: Int,
    val phone: String,
    val name: String,
    val passwordHash: String?,
    val role: String,
    val countryCode: String?
)

@Singleton
class UserRepository @Inject constructor(
    private val dbManager: PostgresManager
) {
    suspend fun checkUserExists(phone: String): Boolean {
        return dbManager.execute { connection ->
            val stmt = connection.prepareStatement("SELECT 1 FROM users WHERE phone = ?")
            stmt.setString(1, phone)
            val rs = stmt.executeQuery()
            rs.next()
        }
    }

    suspend fun registerUser(name: String, phone: String, passwordHash: String?, countryCode: String = "+880"): User? {
        return dbManager.execute { connection ->
            val stmt = connection.prepareStatement(
                "INSERT INTO users (name, phone, password_hash, country_code) VALUES (?, ?, ?, ?) RETURNING *",
            )
            stmt.setString(1, name)
            stmt.setString(2, phone)
            stmt.setString(3, passwordHash) // nullable
            stmt.setString(4, countryCode)
            
            try {
                val rs = stmt.executeQuery()
                if (rs.next()) {
                    User(
                        id = rs.getInt("id"),
                        phone = rs.getString("phone"),
                        name = rs.getString("name"),
                        passwordHash = rs.getString("password_hash"),
                        role = rs.getString("role"),
                        countryCode = rs.getString("country_code")
                    )
                } else null
            } catch (e: Exception) {
                Log.e("UserRepository", "Registration failed", e)
                null
            }
        }
    }

    suspend fun loginUser(phone: String, passwordHash: String): User? {
        return dbManager.execute { connection ->
            val stmt = connection.prepareStatement("SELECT * FROM users WHERE phone = ? AND password_hash = ?")
            stmt.setString(1, phone)
            stmt.setString(2, passwordHash)
            
            val rs = stmt.executeQuery()
            if (rs.next()) {
                User(
                    id = rs.getInt("id"),
                    phone = rs.getString("phone"),
                    name = rs.getString("name"),
                    passwordHash = rs.getString("password_hash"),
                    role = rs.getString("role"),
                    countryCode = rs.getString("country_code")
                )
            } else null
        }
    }
}
