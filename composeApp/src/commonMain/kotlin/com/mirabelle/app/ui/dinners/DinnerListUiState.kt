package com.mirabelle.app.ui.dinners

import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.DinnerDto

data class DinnerListUiState(
    val dinners: List<DinnerDto> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val error: UiText? = null,
)
