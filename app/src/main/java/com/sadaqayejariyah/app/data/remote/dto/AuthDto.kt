package com.sadaqayejariyah.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    val id: String,
    val phone: String,
    val name: String,
    val role: String, // "user" | "admin"
    val isBlocked: Boolean = false,
    val avatarUrl: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class AuthResponseDto(
    val user: UserDto,
    val accessToken: String,
    val refreshToken: String,
)

@Serializable
data class RegisterRequestDto(
    val name: String,
    val phone: String,
    val countryCode: String,
    val countryIso: String,
    val password: String,
)

@Serializable
data class LoginRequestDto(
    val phone: String,
    val password: String,
)

@Serializable
data class RefreshRequestDto(
    val refreshToken: String,
)

@Serializable
data class RefreshResponseDto(
    val accessToken: String,
    val refreshToken: String,
)

@Serializable
data class LogoutRequestDto(
    val refreshToken: String,
)

@Serializable
data class UpdateMeRequestDto(
    val name: String? = null,
    val avatarUrl: String? = null,
)

@Serializable
data class ChangePhoneRequestDto(
    val newPhone: String,
)

@Serializable
data class PasswordResetRequestDto(
    val phone: String,
)

@Serializable
data class PasswordResetConfirmDto(
    val phone: String,
    val code: String,
    val newPassword: String,
)
