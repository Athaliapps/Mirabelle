package com.mirabelle.app.ui.wine

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.RoseDisplay
import com.mirabelle.app.ui.components.ConfirmDeleteDialog
import com.mirabelle.app.ui.components.EditorialPageScaffold
import com.mirabelle.app.ui.components.EmptyState
import com.mirabelle.app.ui.components.ErrorCard
import com.mirabelle.app.ui.components.MirabelleFilterPills
import com.mirabelle.app.ui.components.MirabelleGrid
import com.mirabelle.app.ui.components.MirabelleInteractiveCard
import com.mirabelle.app.ui.components.MirabelleListCardSkeleton
import com.mirabelle.app.ui.components.MirabelleListHeader
import com.mirabelle.app.ui.components.MirabellePrimaryActionButton
import com.mirabelle.app.ui.components.MirabelleThumbnailFrame
import com.mirabelle.app.ui.components.RatingDisplay
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.shared.dto.WineDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.a11y_collapse
import mirabelle.composeapp.generated.resources.a11y_expand
import mirabelle.composeapp.generated.resources.action_new_wine
import mirabelle.composeapp.generated.resources.bottles_count
import mirabelle.composeapp.generated.resources.empty_wine
import mirabelle.composeapp.generated.resources.error_generic
import mirabelle.composeapp.generated.resources.nav_wine_cellar
import mirabelle.composeapp.generated.resources.rating_to_test
import mirabelle.composeapp.generated.resources.sort_rating
import mirabelle.composeapp.generated.resources.sort_region
import mirabelle.composeapp.generated.resources.sort_type
import mirabelle.composeapp.generated.resources.sort_vintage
import mirabelle.composeapp.generated.resources.wine_delete_body
import mirabelle.composeapp.generated.resources.wine_delete_title
import mirabelle.composeapp.generated.resources.wine_empty_hint
import mirabelle.composeapp.generated.resources.wine_empty_title
import mirabelle.composeapp.generated.resources.wine_row_content_description
import mirabelle.composeapp.generated.resources.wine_type_content_description
import mirabelle.composeapp.generated.resources.wine_unspecified_region
import mirabelle.composeapp.generated.resources.wine_unspecified_vintage
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val sortOptions = listOf("region", "type", "vintage", "rating")

fun parseHexColor(hex: String): Color {
    return try {
        val cleanHex = hex.removePrefix("#")
        Color(("FF$cleanHex").toLong(16))
    } catch (_: Exception) {
        Color.Gray
    }
}

fun wineDisplayColor(wine: WineDto): Color =
    if (wine.type == "rose") RoseDisplay else parseHexColor(wine.color)

@Composable
fun WineCellarScreen(
    refreshKey: Int,
    onWineTap: (String) -> Unit,
    onNewWine: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: WineCellarViewModel = koinViewModel(),
) {
    val uiState by viewModel.state.collectAsState()
    val expandedSections = remember { mutableStateMapOf<String, Boolean>() }
    var wineToDelete by remember { mutableStateOf<WineDto?>(null) }

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            viewModel.retry()
        }
    }

    wineToDelete?.let { wine ->
        ConfirmDeleteDialog(
            title = stringResource(Res.string.wine_delete_title),
            body = stringResource(Res.string.wine_delete_body, wine.name),
            onConfirm = {
                viewModel.deleteWine(wine.id)
                wineToDelete = null
            },
            onDismiss = { wineToDelete = null },
        )
    }

    EditorialPageScaffold { compact ->
        val columns = if (compact) 1 else 2
        val surfacePadding = if (compact) 18.dp else 28.dp

        WineListHeader(
            activeSort = uiState.activeSort,
            onSortChanged = viewModel::onSortChanged,
            onNewWine = onNewWine,
            compact = compact,
        )

        Spacer(Modifier.height(if (compact) 18.dp else 24.dp))

        when {
            uiState.isLoading -> {
                MirabelleGrid(columns = columns, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(6) { WineCardSkeleton(compact = compact) }
                }
            }
            uiState.error != null -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = surfacePadding),
                ) {
                    item {
                        ErrorCard(
                            message =
                                uiState.error?.asString()
                                    ?: stringResource(Res.string.error_generic),
                            onRetry = viewModel::retry,
                            modifier = Modifier.fillMaxWidth().height(420.dp),
                        )
                    }
                }
            }
            uiState.wines.isEmpty() -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = surfacePadding),
                ) {
                    item {
                        EmptyState(
                            title = stringResource(Res.string.wine_empty_title),
                            hint = stringResource(Res.string.wine_empty_hint),
                            modifier = Modifier.fillMaxWidth().height(420.dp),
                            image = Res.drawable.empty_wine,
                            icon = Icons.Outlined.WineBar,
                        )
                    }
                }
            }
            else -> {
                val unspecifiedRegion = stringResource(Res.string.wine_unspecified_region)
                val unspecifiedVintage = stringResource(Res.string.wine_unspecified_vintage)
                val toTestRating = stringResource(Res.string.rating_to_test)
                val grouped =
                    uiState.wines.groupBy { wine ->
                        when (uiState.activeSort) {
                            "type" -> wine.type
                            "vintage" -> wine.vintage.ifBlank { unspecifiedVintage }
                            "rating" -> wine.rating?.toString() ?: toTestRating
                            else -> wine.region.ifBlank { unspecifiedRegion }
                        }
                    }

                MirabelleGrid(columns = columns, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    grouped.forEach { (groupKey, wines) ->
                        item(key = "header-$groupKey", span = { GridItemSpan(maxLineSpan) }) {
                            val isExpanded = expandedSections.getOrPut(groupKey) { true }
                            SectionHeader(
                                title =
                                    if (uiState.activeSort == "type") wineTypeLabel(groupKey)
                                    else groupKey,
                                icon = sectionIcon(uiState.activeSort),
                                count = wines.size,
                                isExpanded = isExpanded,
                                onToggle = { expandedSections[groupKey] = !isExpanded },
                            )
                        }

                        val isExpanded = expandedSections.getOrPut(groupKey) { true }
                        if (isExpanded) {
                            items(wines, key = { it.id }) { wine ->
                                WineCard(
                                    wine = wine,
                                    onClick = { onWineTap(wine.id) },
                                    compact = compact,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WineListHeader(
    activeSort: String,
    onSortChanged: (String) -> Unit,
    onNewWine: () -> Unit,
    compact: Boolean,
) {
    MirabelleListHeader(
        title = stringResource(Res.string.nav_wine_cellar),
        compact = compact,
        controlMinWidth = 360.dp,
        controlMaxWidth = 520.dp,
        control = { modifier ->
            SortBar(activeSort = activeSort, onSortChanged = onSortChanged, modifier = modifier)
        },
        action = { modifier ->
            MirabellePrimaryActionButton(
                label = stringResource(Res.string.action_new_wine),
                onClick = onNewWine,
                modifier = modifier,
            )
        },
    )
}

@Composable
private fun SortBar(
    activeSort: String,
    onSortChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    MirabelleFilterPills(
        options = sortOptions,
        selected = activeSort,
        label = { sortLabel(it) },
        onSelected = onSortChanged,
        modifier = modifier,
    )
}

@Composable
private fun SectionHeader(
    title: String,
    icon: ImageVector,
    count: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val rotation by
        animateFloatAsState(targetValue = if (isExpanded) 0f else -90f, animationSpec = tween(200))

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.padding(end = 8.dp).size(20.dp),
            tint = Accent,
        )

        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.width(8.dp))

        Text(
            text = pluralStringResource(Res.plurals.bottles_count, count, "$count"),
            fontSize = 11.sp,
            color = InkTertiary,
        )

        Spacer(Modifier.weight(1f))

        Icon(
            Icons.Default.ExpandMore,
            contentDescription =
                if (isExpanded) stringResource(Res.string.a11y_collapse)
                else stringResource(Res.string.a11y_expand),
            modifier = Modifier.rotate(rotation).size(20.dp),
            tint = InkTertiary,
        )
    }
}

@Composable
private fun WineCard(wine: WineDto, onClick: () -> Unit, compact: Boolean) {
    val imageSize = if (compact) 96.dp else 118.dp
    val titleSize = if (compact) 22.sp else 24.sp
    val ratingLabel = wine.rating?.let { "$it/5" } ?: stringResource(Res.string.rating_to_test)
    val rowContentDescription =
        stringResource(
            Res.string.wine_row_content_description,
            wine.name,
            wine.producer,
            wine.vintage.ifBlank { stringResource(Res.string.wine_unspecified_vintage) },
            ratingLabel,
        )

    MirabelleInteractiveCard(
        onClick = onClick,
        modifier =
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                contentDescription = rowContentDescription
            },
    ) {
        Row(
            modifier = Modifier.defaultMinSize(minHeight = imageSize + 22.dp).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 22.dp),
        ) {
            WineThumbnail(wine = wine, size = imageSize)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = wine.name,
                    fontSize = titleSize,
                    lineHeight = (titleSize.value + 4).sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = joinWineParts(wine.producer, wine.vintage),
                    fontSize = if (compact) 15.sp else 16.sp,
                    lineHeight = 22.sp,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WineTypeChip(wine = wine)
                    RatingDisplay(rating = wine.rating, starSize = 14.dp)
                }
            }
        }
    }
}

@Composable
private fun WineThumbnail(wine: WineDto, size: androidx.compose.ui.unit.Dp) {
    MirabelleThumbnailFrame(modifier = Modifier.size(size)) {
        if (wine.image != null) {
            RemoteImage(
                image = wine.image,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)),
                contentDescription = wine.name,
                placeholderSize = 11.dp,
                contentScale = ContentScale.Crop,
                clipRadius = 22.dp,
            )
        } else {
            WinePlaceholderThumbnail(wine = wine, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun WinePlaceholderThumbnail(wine: WineDto, modifier: Modifier = Modifier) {
    val color = wineDisplayColor(wine)
    val typeLabel = wineTypeLabel(wine.type)
    val typeContentDescription = stringResource(Res.string.wine_type_content_description, typeLabel)
    Box(
        modifier =
            modifier.background(CreamBackground).semantics {
                contentDescription = typeContentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.size(64.dp).clip(CircleShape).background(color.copy(alpha = 0.92f)))
        Icon(
            Icons.Outlined.WineBar,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(34.dp),
        )
    }
}

@Composable
private fun WineTypeChip(wine: WineDto) {
    val color = wineDisplayColor(wine)
    Surface(shape = RoundedCornerShape(12.dp), color = color.copy(alpha = 0.12f)) {
        Text(
            text = wineTypeLabel(wine.type),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun WineCardSkeleton(compact: Boolean = false) {
    MirabelleListCardSkeleton(compact = compact, trailingLine = true)
}

private fun sectionIcon(sort: String): ImageVector =
    when (sort) {
        "rating" -> Icons.Filled.Star
        "region" -> Icons.Outlined.Place
        else -> Icons.Outlined.WineBar
    }

@Composable
private fun sortLabel(sort: String): String =
    when (sort) {
        "type" -> stringResource(Res.string.sort_type)
        "vintage" -> stringResource(Res.string.sort_vintage)
        "rating" -> stringResource(Res.string.sort_rating)
        else -> stringResource(Res.string.sort_region)
    }
