package com.mirabelle.app.ui.wine

import androidx.compose.runtime.Composable
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun WineCellarPlaceholder(
    refreshKey: Int,
    onWineTap: (String) -> Unit,
    onNewWine: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: WineCellarViewModel = koinViewModel(),
) {
    WineCellarScreen(
        refreshKey = refreshKey,
        onWineTap = onWineTap,
        onNewWine = onNewWine,
        onEdit = onEdit,
        viewModel = viewModel,
    )
}
