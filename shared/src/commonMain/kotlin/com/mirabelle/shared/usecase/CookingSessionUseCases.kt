package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.CookingSessionDto
import com.mirabelle.shared.dto.CookingSessionSourceDto
import com.mirabelle.shared.dto.StartCookingSessionRequestDto
import com.mirabelle.shared.dto.UpdateCookingProgressRequestDto
import com.mirabelle.shared.repository.CookingSessionRepository

class StartCookingSessionUseCase(private val repository: CookingSessionRepository) {
    suspend operator fun invoke(source: CookingSessionSourceDto, servings: Int): CookingSessionDto =
        repository.startSession(
            StartCookingSessionRequestDto(source = source, servings = servings.coerceAtLeast(1))
        )
}

class GetCookingSessionUseCase(private val repository: CookingSessionRepository) {
    suspend operator fun invoke(id: String): CookingSessionDto = repository.getSession(id)
}

class GetActiveCookingSessionUseCase(private val repository: CookingSessionRepository) {
    suspend operator fun invoke(source: CookingSessionSourceDto): CookingSessionDto =
        repository.getActiveSession(source)
}

class UpdateCookingProgressUseCase(private val repository: CookingSessionRepository) {
    suspend operator fun invoke(
        id: String,
        request: UpdateCookingProgressRequestDto,
    ): CookingSessionDto = repository.updateSession(id, request)
}

class DeleteCookingSessionUseCase(private val repository: CookingSessionRepository) {
    suspend operator fun invoke(id: String) {
        repository.deleteSession(id)
    }
}
