package com.example.sadaqayejariyah.data.remote

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Connection
import java.sql.DriverManager
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PostgresManager @Inject constructor() {

    // Map localhost to 10.0.2.2 for Android Emulator
    private val dbUrl = "jdbc:postgresql://10.0.2.2:5432/durud-o-istegfar-dev"
    private val properties = Properties().apply {
        put("user", "postgres")
        put("password", "admin")
        // Required for newer PostgreSQL servers when not using SSL
        put("ssl", "false")
    }

    suspend fun <T> execute(block: (Connection) -> T): T = withContext(Dispatchers.IO) {
        var connection: Connection? = null
        try {
            // Ensure driver is loaded
            Class.forName("org.postgresql.Driver")
            connection = DriverManager.getConnection(dbUrl, properties)
            block(connection)
        } catch (e: Exception) {
            Log.e("PostgresManager", "Database execution failed", e)
            throw e
        } finally {
            connection?.close()
        }
    }

    suspend fun initializeDatabase() {
        execute { connection ->
            val statement = connection.createStatement()
            statement.execute("""
                CREATE TABLE IF NOT EXISTS users (
                    id SERIAL PRIMARY KEY,
                    phone VARCHAR(20) UNIQUE NOT NULL,
                    name VARCHAR(100) NOT NULL,
                    password_hash VARCHAR(255),
                    role VARCHAR(20) DEFAULT 'user',
                    country_code VARCHAR(10),
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
            """.trimIndent())
            
            statement.execute("""
                CREATE TABLE IF NOT EXISTS sessions (
                    id SERIAL PRIMARY KEY,
                    user_id INTEGER REFERENCES users(id),
                    refresh_token VARCHAR(255) NOT NULL,
                    expires_at TIMESTAMP NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
            """.trimIndent())
            Log.d("PostgresManager", "Database tables initialized successfully")
        }
    }
}
