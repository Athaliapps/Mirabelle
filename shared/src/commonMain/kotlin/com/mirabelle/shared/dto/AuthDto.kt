package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable
enum class AuthModeDto {
    Disabled,
    Basic,
    Oidc,
    ExternalJwt,
}

@Serializable
data class AuthSessionStatusDto(
    val mode: AuthModeDto,
    val authenticated: Boolean,
    val subject: String? = null,
    val email: String? = null,
    val accountManagementUrl: String? = null,
)

@Serializable data class OidcNativeStartRequestDto(val returnTo: String? = null)

@Serializable data class OidcNativeStartResponseDto(val authorizationUrl: String, val state: String)

@Serializable data class OidcNativeExchangeRequestDto(val state: String)

@Serializable data class AuthTokenResponseDto(val token: String, val expiresAt: Long)
