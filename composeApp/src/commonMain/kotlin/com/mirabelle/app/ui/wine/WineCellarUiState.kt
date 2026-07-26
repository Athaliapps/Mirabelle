package com.mirabelle.app.ui.wine

import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.WineDto

data class WineCellarUiState(
    val wines: List<WineDto> = emptyList(),
    val activeSort: String = "region",
    val isLoading: Boolean = true,
    val error: UiText? = null,
)
