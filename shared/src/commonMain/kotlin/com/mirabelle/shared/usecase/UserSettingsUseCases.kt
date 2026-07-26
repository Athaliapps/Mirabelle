package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.UpdateUserSettingsDto
import com.mirabelle.shared.dto.UserSettingsDto
import com.mirabelle.shared.repository.UserSettingsRepository

class GetUserSettingsUseCase(private val repository: UserSettingsRepository) {
    suspend operator fun invoke(): UserSettingsDto = repository.getSettings()
}

class UpdateUserSettingsUseCase(private val repository: UserSettingsRepository) {
    suspend operator fun invoke(language: String): UserSettingsDto =
        repository.updateSettings(UpdateUserSettingsDto(language = language))
}
