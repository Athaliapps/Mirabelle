package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable data class UserSettingsDto(val language: String = "en")

@Serializable data class UpdateUserSettingsDto(val language: String)
