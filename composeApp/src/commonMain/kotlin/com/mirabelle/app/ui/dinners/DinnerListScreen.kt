package com.mirabelle.app.ui.dinners

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.WineRed
import com.mirabelle.app.ui.components.ConfirmDeleteDialog
import com.mirabelle.app.ui.components.EditorialPageScaffold
import com.mirabelle.app.ui.components.EmptyState
import com.mirabelle.app.ui.components.ErrorCard
import com.mirabelle.app.ui.components.MirabelleInteractiveCard
import com.mirabelle.app.ui.components.MirabelleListHeader
import com.mirabelle.app.ui.components.MirabellePrimaryActionButton
import com.mirabelle.app.ui.components.MirabelleSearchField
import com.mirabelle.app.ui.wine.joinWineParts
import com.mirabelle.shared.dto.DinnerCourseDto
import com.mirabelle.shared.dto.DinnerDto
import com.mirabelle.shared.dto.DinnerFreeItemDto
import com.mirabelle.shared.dto.DinnerFreeItemKindDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_delete
import mirabelle.composeapp.generated.resources.action_edit
import mirabelle.composeapp.generated.resources.action_new_dinner
import mirabelle.composeapp.generated.resources.dinner_card_wines
import mirabelle.composeapp.generated.resources.dinner_delete_body
import mirabelle.composeapp.generated.resources.dinner_delete_title
import mirabelle.composeapp.generated.resources.dinner_meta
import mirabelle.composeapp.generated.resources.dinner_more_courses
import mirabelle.composeapp.generated.resources.dinner_search_placeholder
import mirabelle.composeapp.generated.resources.dinners_empty_hint
import mirabelle.composeapp.generated.resources.dinners_empty_title
import mirabelle.composeapp.generated.resources.dinners_no_results_title
import mirabelle.composeapp.generated.resources.nav_dinners
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun DinnerListScreen(
    refreshKey: Int,
    onDinnerTap: (String) -> Unit,
    onNewDinner: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: DinnerListViewModel = koinViewModel(),
) {
    val uiState by viewModel.state.collectAsState()

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            viewModel.retry()
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isLoading,
        onRefresh = viewModel::retry,
        modifier = Modifier.fillMaxSize(),
    ) {
        DinnerListContent(uiState, viewModel, onDinnerTap, onNewDinner, onEdit)
    }
}

@Composable
private fun DinnerListContent(
    uiState: DinnerListUiState,
    viewModel: DinnerListViewModel,
    onDinnerTap: (String) -> Unit,
    onNewDinner: () -> Unit,
    onEdit: (String) -> Unit,
) {
    var dinnerToDelete by remember { mutableStateOf<DinnerDto?>(null) }

    dinnerToDelete?.let { dinner ->
        ConfirmDeleteDialog(
            title = stringResource(Res.string.dinner_delete_title),
            body = stringResource(Res.string.dinner_delete_body, dinner.name),
            onConfirm = {
                viewModel.deleteDinner(dinner.id)
                dinnerToDelete = null
            },
            onDismiss = { dinnerToDelete = null },
        )
    }

    EditorialPageScaffold { compact ->
        DinnerListHeader(
            query = uiState.searchQuery,
            onQueryChange = viewModel::onSearchQueryChanged,
            compact = compact,
            onNewDinner = onNewDinner,
        )

        Spacer(Modifier.height(if (compact) 18.dp else 24.dp))

        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Accent)
                }
            }
            uiState.error != null -> {
                ErrorCard(
                    message = uiState.error.asString(),
                    onRetry = viewModel::retry,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
            uiState.dinners.isEmpty() -> {
                val isEmptySearch = uiState.searchQuery.isBlank()
                EmptyState(
                    title =
                        if (isEmptySearch) stringResource(Res.string.dinners_empty_title)
                        else
                            stringResource(
                                Res.string.dinners_no_results_title,
                                uiState.searchQuery,
                            ),
                    hint = stringResource(Res.string.dinners_empty_hint),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    icon =
                        if (isEmptySearch) Icons.Outlined.RestaurantMenu else Icons.Outlined.Search,
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(uiState.dinners, key = { it.id }) { dinner ->
                        DinnerCard(
                            dinner = dinner,
                            onClick = { onDinnerTap(dinner.id) },
                            onEdit = { onEdit(dinner.id) },
                            onDelete = { dinnerToDelete = dinner },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DinnerListHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    compact: Boolean,
    onNewDinner: () -> Unit,
) {
    MirabelleListHeader(
        title = stringResource(Res.string.nav_dinners),
        compact = compact,
        control = { modifier ->
            MirabelleSearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(Res.string.dinner_search_placeholder),
                modifier = modifier,
            )
        },
        action = { modifier ->
            MirabellePrimaryActionButton(
                label = stringResource(Res.string.action_new_dinner),
                onClick = onNewDinner,
                modifier = modifier,
            )
        },
    )
}

@Composable
private fun DinnerCard(
    dinner: DinnerDto,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val freeFoods = dinner.freeItems.filter { it.kind == DinnerFreeItemKindDto.Food }
    val freeDrinks = dinner.freeItems.filter { it.kind == DinnerFreeItemKindDto.Drink }
    val menuItemCount = dinner.courses.size + freeFoods.size
    val pairedWineCount = dinner.courses.sumOf { it.pairingCount() } + freeDrinks.size
    val previewCourses = dinner.courses.take(3)
    val previewFreeFoods = freeFoods.take((3 - previewCourses.size).coerceAtLeast(0))

    MirabelleInteractiveCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(shape = CircleShape, color = Accent, modifier = Modifier.size(58.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            menuItemCount.toString(),
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        text = dinner.name,
                        fontSize = 25.sp,
                        lineHeight = 28.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DinnerMetaPill(
                            text =
                                stringResource(
                                    Res.string.dinner_meta,
                                    "$menuItemCount",
                                    "${dinner.servings}",
                                )
                        )
                        if (pairedWineCount > 0) {
                            DinnerMetaPill(
                                text =
                                    stringResource(Res.string.dinner_card_wines, "$pairedWineCount")
                            )
                        }
                    }
                    dinner.notes
                        ?.takeIf { it.isNotBlank() }
                        ?.let { notes ->
                            Text(
                                text = notes,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = InkSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                }
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = onEdit) {
                        Text(
                            stringResource(Res.string.action_edit),
                            fontSize = 13.sp,
                            color = Accent,
                        )
                    }
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = WineRed),
                    ) {
                        Text(stringResource(Res.string.action_delete), fontSize = 13.sp)
                    }
                }
            }

            if (previewCourses.isNotEmpty() || previewFreeFoods.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    previewCourses.forEachIndexed { index, course ->
                        DinnerCoursePreviewRow(index = index, course = course)
                    }
                    previewFreeFoods.forEachIndexed { index, item ->
                        DinnerFreeItemPreviewRow(index = previewCourses.size + index, item = item)
                    }
                    val previewCount = previewCourses.size + previewFreeFoods.size
                    if (menuItemCount > previewCount) {
                        Text(
                            stringResource(
                                Res.string.dinner_more_courses,
                                "${menuItemCount - previewCount}",
                            ),
                            fontSize = 12.sp,
                            color = InkTertiary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DinnerFreeItemPreviewRow(index: Int, item: DinnerFreeItemDto) {
    Surface(shape = RoundedCornerShape(18.dp), color = CreamBackground) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = Accent.copy(alpha = 0.14f)) {
                Text(
                    "${index + 1}",
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    color = Accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                item.name,
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
                color = InkPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DinnerMetaPill(text: String) {
    Surface(shape = CircleShape, color = CreamBackground, border = BorderStroke(1.dp, BorderRule)) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            fontSize = 12.sp,
            color = InkSecondary,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun DinnerCoursePreviewRow(index: Int, course: DinnerCourseDto) {
    val firstWine = course.pairedWines().firstOrNull()
    val firstDrink = course.drinks.firstOrNull()
    Surface(shape = RoundedCornerShape(18.dp), color = CreamBackground) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = Accent.copy(alpha = 0.14f)) {
                Text(
                    "${index + 1}",
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    color = Accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    course.recipe.name,
                    fontSize = 14.sp,
                    color = InkPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                when {
                    firstWine != null -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.WineBar,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 5.dp).size(15.dp),
                                tint = Accent,
                            )
                            Text(
                                joinWineParts(firstWine.name, firstWine.vintage),
                                fontSize = 12.sp,
                                color = InkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    firstDrink != null -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.LocalBar,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 5.dp).size(15.dp),
                                tint = Accent,
                            )
                            Text(
                                joinWineParts(firstDrink.name, firstDrink.producer),
                                fontSize = 12.sp,
                                color = InkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DinnerCourseDto.pairedWines() = (wines + listOfNotNull(wine)).distinctBy { it.id }

private fun DinnerCourseDto.pairingCount(): Int = pairedWines().size + drinks.size
