package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable data class MeasurementTokenDto(val token: String, val isDefault: Boolean)

@Serializable data class MeasurementTokenRequestDto(val token: String)
