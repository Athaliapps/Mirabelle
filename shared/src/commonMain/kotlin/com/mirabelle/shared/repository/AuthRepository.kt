package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.AuthSessionStatusDto
import com.mirabelle.shared.dto.AuthTokenResponseDto
import com.mirabelle.shared.dto.OidcNativeExchangeRequestDto
import com.mirabelle.shared.dto.OidcNativeStartRequestDto
import com.mirabelle.shared.dto.OidcNativeStartResponseDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

interface AuthRepository {
    suspend fun sessionStatus(authorizationHeader: String? = null): AuthSessionStatusDto

    suspend fun startOidc(returnTo: String? = null): OidcNativeStartResponseDto

    suspend fun exchangeOidc(state: String): AuthTokenResponseDto

    suspend fun logout()
}

class KtorAuthRepository(private val httpClient: HttpClient, private val baseUrl: String) :
    AuthRepository {
    override suspend fun sessionStatus(authorizationHeader: String?): AuthSessionStatusDto =
        httpClient
            .get("$baseUrl/auth/session") {
                authorizationHeader?.let { header(HttpHeaders.Authorization, it) }
            }
            .body()

    override suspend fun startOidc(returnTo: String?): OidcNativeStartResponseDto =
        httpClient
            .post("$baseUrl/auth/native/start") {
                setBody(OidcNativeStartRequestDto(returnTo = returnTo))
            }
            .body()

    override suspend fun exchangeOidc(state: String): AuthTokenResponseDto =
        httpClient
            .post("$baseUrl/auth/native/exchange") {
                setBody(OidcNativeExchangeRequestDto(state = state))
            }
            .body()

    override suspend fun logout() {
        httpClient.post("$baseUrl/auth/logout")
    }
}

class AuthRequiredException : RuntimeException("Authentication required")

object ClientAuthStore {
    private var authorizationHeader: String? = null

    fun authorizationHeader(): String? = authorizationHeader

    fun authorizationHeaderFor(url: String): String? =
        authorizationHeader.takeIf {
            com.mirabelle.shared.auth.sameOrigin(url, com.mirabelle.shared.di.provideBaseUrl())
        }

    fun setAuthorizationHeader(header: String?) {
        authorizationHeader = header?.takeIf { it.isNotBlank() }
    }

    fun clear() {
        authorizationHeader = null
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun basicHeader(username: String, password: String): String =
        "Basic " + Base64.encode("$username:$password".encodeToByteArray())

    fun bearerHeader(token: String): String = "Bearer $token"
}
