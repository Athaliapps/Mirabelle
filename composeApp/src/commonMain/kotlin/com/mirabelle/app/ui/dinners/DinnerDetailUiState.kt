package com.mirabelle.app.ui.dinners

import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.DinnerDto

data class DinnerDetailUiState(
    val dinner: DinnerDto? = null,
    val isLoading: Boolean = true,
    val isAddingToShopping: Boolean = false,
    val addedToShopping: Boolean = false,
    val error: UiText? = null,
)
