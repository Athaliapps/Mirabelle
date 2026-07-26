package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.AuthSessionStatusDto
import com.mirabelle.shared.dto.AuthTokenResponseDto
import com.mirabelle.shared.dto.OidcNativeStartResponseDto
import com.mirabelle.shared.repository.AuthRepository

class GetAuthSessionUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke(authorizationHeader: String? = null): AuthSessionStatusDto =
        repository.sessionStatus(authorizationHeader)
}

class StartOidcLoginUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke(returnTo: String? = null): OidcNativeStartResponseDto =
        repository.startOidc(returnTo)
}

class ExchangeOidcLoginUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke(state: String): AuthTokenResponseDto =
        repository.exchangeOidc(state)
}

class LogoutUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke() = repository.logout()
}
