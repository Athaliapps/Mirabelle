package com.mirabelle.app.ui.wine

import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.WineDto

data class WineDetailUiState(
    val wine: WineDto? = null,
    val isLoading: Boolean = true,
    val isAddingToShopping: Boolean = false,
    val addedToShopping: Boolean = false,
    val error: UiText? = null,
)
