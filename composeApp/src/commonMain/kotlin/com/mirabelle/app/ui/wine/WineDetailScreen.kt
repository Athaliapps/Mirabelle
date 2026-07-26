package com.mirabelle.app.ui.wine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.CellarBorder
import com.mirabelle.app.theme.CellarMuted
import com.mirabelle.app.theme.CellarPanel
import com.mirabelle.app.theme.CellarSurface
import com.mirabelle.app.theme.CellarText
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.ui.components.EditorialDetailFact
import com.mirabelle.app.ui.components.EditorialDetailHeader
import com.mirabelle.app.ui.components.EditorialDetailHero
import com.mirabelle.app.ui.components.EditorialDetailNote
import com.mirabelle.app.ui.components.EditorialFactGrid
import com.mirabelle.app.ui.components.EditorialHeaderActionButton
import com.mirabelle.app.ui.components.EditorialMediaPrimaryLayout
import com.mirabelle.app.ui.components.EditorialNotesSection
import com.mirabelle.app.ui.components.EditorialPageScaffold
import com.mirabelle.app.ui.components.EditorialSectionTitle
import com.mirabelle.app.ui.components.EmptyState
import com.mirabelle.app.ui.components.ErrorCard
import com.mirabelle.app.ui.components.RatingStars
import com.mirabelle.shared.dto.WineDto
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_add_to_shopping
import mirabelle.composeapp.generated.resources.action_edit_wine
import mirabelle.composeapp.generated.resources.empty_wine
import mirabelle.composeapp.generated.resources.error_generic
import mirabelle.composeapp.generated.resources.field_country
import mirabelle.composeapp.generated.resources.field_nose
import mirabelle.composeapp.generated.resources.field_notes
import mirabelle.composeapp.generated.resources.field_pairings
import mirabelle.composeapp.generated.resources.field_palate
import mirabelle.composeapp.generated.resources.field_producer
import mirabelle.composeapp.generated.resources.field_region
import mirabelle.composeapp.generated.resources.field_vintage
import mirabelle.composeapp.generated.resources.profile_acidity
import mirabelle.composeapp.generated.resources.profile_body
import mirabelle.composeapp.generated.resources.profile_finish
import mirabelle.composeapp.generated.resources.profile_fruit
import mirabelle.composeapp.generated.resources.profile_tannin
import mirabelle.composeapp.generated.resources.section_organoleptic_profile
import mirabelle.composeapp.generated.resources.section_tasting_notes
import mirabelle.composeapp.generated.resources.wine_added_to_shopping
import mirabelle.composeapp.generated.resources.wine_not_found_hint
import mirabelle.composeapp.generated.resources.wine_not_found_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun WineDetailScreen(
    wineId: String,
    refreshKey: Int = 0,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onShoppingListChanged: () -> Unit = {},
    viewModel: WineDetailViewModel =
        koinViewModel(key = "wine-detail-$wineId") { parametersOf(wineId) },
) {
    val uiState by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val addedMessage = stringResource(Res.string.wine_added_to_shopping)

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            viewModel.retry()
        }
    }

    LaunchedEffect(uiState.addedToShopping) {
        if (uiState.addedToShopping) {
            onShoppingListChanged()
            snackbarHostState.showSnackbar(addedMessage)
            viewModel.markAddedHandled()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        EditorialPageScaffold(maxContentWidth = 1040.dp) { compact ->
            when {
                uiState.isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Accent)
                    }
                }
                uiState.error != null && uiState.wine == null -> {
                    ErrorCard(
                        message =
                            uiState.error?.asString() ?: stringResource(Res.string.error_generic),
                        onRetry = viewModel::retry,
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                    )
                }
                uiState.wine == null -> {
                    EmptyState(
                        title = stringResource(Res.string.wine_not_found_title),
                        hint = stringResource(Res.string.wine_not_found_hint),
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                        image = Res.drawable.empty_wine,
                        icon = Icons.Outlined.WineBar,
                    )
                }
                else -> {
                    val wine = uiState.wine!!
                    WineDetailContent(
                        wine = wine,
                        compact = compact,
                        isAddingToShopping = uiState.isAddingToShopping,
                        softError = uiState.error?.asString(),
                        onBack = onBack,
                        onEdit = { onEdit(wine.id) },
                        onAddToShopping = viewModel::addToShopping,
                        onRating = viewModel::updateRating,
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        ) { data ->
            Snackbar(snackbarData = data)
        }
    }
}

@Composable
private fun WineDetailContent(
    wine: WineDto,
    compact: Boolean,
    isAddingToShopping: Boolean,
    softError: String?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddToShopping: () -> Unit,
    onRating: (Int?) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp),
    ) {
        EditorialDetailHeader(
            title = wine.name,
            subtitle = wineLocationText(wine.producer, wine.region, wine.country),
            accentColor = wineDisplayColor(wine),
            actionLabel = stringResource(Res.string.action_edit_wine),
            compact = compact,
            onBack = onBack,
            onAction = onEdit,
            extraActions = {
                EditorialHeaderActionButton(
                    label = stringResource(Res.string.action_add_to_shopping),
                    onClick = onAddToShopping,
                    icon = Icons.Outlined.ShoppingCart,
                    showLabel = !compact,
                    isLoading = isAddingToShopping,
                )
            },
        ) {
            RatingStars(
                rating = wine.rating,
                interactive = true,
                showToTestWhenEmpty = true,
                starSize = 30.dp,
                spacing = 6.dp,
                onRating = onRating,
            )
        }
        val hasImage = wine.image != null
        val useSplitHeroNotes = !compact && hasImage && wine.hasTastingNotes()
        val useSplitHeroProfile = !compact && hasImage && !wine.hasTastingNotes()
        when {
            useSplitHeroNotes -> WineHeroTastingLayout(wine = wine)
            useSplitHeroProfile -> WineHeroProfileLayout(wine = wine)
            hasImage -> WineHero(wine = wine, compact = compact)
        }
        if (!useSplitHeroProfile) {
            OrganolepticSection(wine = wine, compact = compact)
        }
        if (!useSplitHeroNotes) {
            TastingNotesSection(wine = wine, compact = compact)
        }
        softError?.let { Text(it, color = Accent, fontSize = 13.sp) }
        Spacer(Modifier.height(if (compact) 18.dp else 28.dp))
    }
}

@Composable
private fun WineHeroTastingLayout(wine: WineDto) {
    EditorialMediaPrimaryLayout(
        compact = false,
        media = { WineHero(wine = wine, compact = false) },
        primary = { TastingNotesSection(wine = wine, compact = false) },
    )
}

@Composable
private fun WineHeroProfileLayout(wine: WineDto) {
    EditorialMediaPrimaryLayout(
        compact = false,
        media = { WineHero(wine = wine, compact = false) },
        primary = { OrganolepticSection(wine = wine, compact = true) },
    )
}

@Composable
private fun WineHero(wine: WineDto, compact: Boolean) {
    EditorialDetailHero(
        image = wine.image,
        title = wine.name,
        accentColor = wineDisplayColor(wine),
        placeholderIcon = Icons.Outlined.WineBar,
        compact = compact,
        showPlaceholder = false,
    )
}

@Composable
private fun OrganolepticSection(wine: WineDto, compact: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 22.dp else 30.dp),
        color = CellarSurface,
        border = BorderStroke(1.dp, CellarBorder),
    ) {
        if (compact) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                EditorialSectionTitle(
                    text = stringResource(Res.string.section_organoleptic_profile),
                    compact = true,
                    color = CellarText,
                )
                Box(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    RadarChart(wine = wine, dark = true)
                }
                WineFactGrid(wine = wine, compact = true)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.widthIn(min = 280.dp, max = 340.dp)) {
                    EditorialSectionTitle(
                        text = stringResource(Res.string.section_organoleptic_profile),
                        compact = false,
                        color = CellarText,
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().height(300.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        RadarChart(wine = wine, dark = true)
                    }
                }
                WineFactGrid(wine = wine, compact = false, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WineFactGrid(wine: WineDto, compact: Boolean, modifier: Modifier = Modifier) {
    val facts =
        listOf(
            EditorialDetailFact(stringResource(Res.string.field_producer), wine.producer),
            EditorialDetailFact(
                stringResource(Res.string.field_region),
                wine.region.ifBlank { "-" },
            ),
            EditorialDetailFact(stringResource(Res.string.field_country), wine.country),
            EditorialDetailFact(
                stringResource(Res.string.field_vintage),
                joinWineParts(wineTypeLabel(wine.type), wine.vintage).ifBlank { "-" },
            ),
        )
    EditorialFactGrid(
        facts = facts,
        compact = compact,
        modifier = modifier,
        cardColor = CellarPanel,
        borderColor = CellarBorder,
        valueColor = CellarText,
        labelColor = CellarMuted,
    )
}

@Composable
private fun TastingNotesSection(wine: WineDto, compact: Boolean) {
    val notes =
        listOfNotNull(
            wine.nose
                .takeIf { it.isNotBlank() }
                ?.let { EditorialDetailNote(stringResource(Res.string.field_nose), it) },
            wine.palate
                .takeIf { it.isNotBlank() }
                ?.let { EditorialDetailNote(stringResource(Res.string.field_palate), it) },
            wine.pairings
                .takeIf { it.isNotBlank() }
                ?.let { EditorialDetailNote(stringResource(Res.string.field_pairings), it) },
            wine.notes
                .takeIf { it.isNotBlank() }
                ?.let { EditorialDetailNote(stringResource(Res.string.field_notes), it) },
        )
    EditorialNotesSection(
        title = stringResource(Res.string.section_tasting_notes),
        notes = notes,
        compact = compact,
    )
}

private fun WineDto.hasTastingNotes(): Boolean =
    listOf(nose, palate, pairings, notes).any { it.isNotBlank() }

@Composable
private fun RadarChart(wine: WineDto, dark: Boolean, modifier: Modifier = Modifier) {
    val values =
        listOf(
            wine.organo.acidity,
            wine.organo.tannin,
            wine.organo.body,
            wine.organo.fruit,
            wine.organo.finish,
        )
    val labels =
        listOf(
            stringResource(Res.string.profile_acidity),
            stringResource(Res.string.profile_tannin),
            stringResource(Res.string.profile_body),
            stringResource(Res.string.profile_fruit),
            stringResource(Res.string.profile_finish),
        )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2
            val centerY = size.height / 2
            val radius = minOf(size.width, size.height) / 2 * 0.62f
            drawRadarChart(
                centerX = centerX,
                centerY = centerY,
                radius = radius,
                values = values,
                wineColor = wineDisplayColor(wine),
                dark = dark,
            )
        }

        val angles = List(5) { index -> (PI * 2 * index / 5 - PI / 2).toFloat() }
        val labelRadius = minOf(maxWidth, maxHeight) * 0.32f + 22.dp

        labels.forEachIndexed { index, label ->
            val angle = angles[index]
            Text(
                text = label,
                modifier =
                    Modifier.align(Alignment.Center)
                        .offset(x = labelRadius * cos(angle), y = labelRadius * sin(angle)),
                fontSize = 11.sp,
                color = if (dark) CellarMuted else InkTertiary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun DrawScope.drawRadarChart(
    centerX: Float,
    centerY: Float,
    radius: Float,
    values: List<Int>,
    wineColor: Color,
    dark: Boolean,
) {
    val center = Offset(centerX, centerY)
    val angles = List(5) { i -> (PI * 2 * i / 5 - PI / 2).toFloat() }
    val gridColor = if (dark) CellarMuted.copy(alpha = 0.36f) else InkTertiary.copy(alpha = 0.3f)

    for (level in 1..5) {
        val r = radius * level / 5f
        val path = Path()
        angles.forEachIndexed { index, angle ->
            val x = centerX + r * cos(angle)
            val y = centerY + r * sin(angle)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color = gridColor, style = Stroke(width = 1.dp.toPx()))
    }

    angles.forEach { angle ->
        drawLine(
            color = gridColor,
            start = center,
            end = Offset(centerX + radius * cos(angle), centerY + radius * sin(angle)),
            strokeWidth = 1.dp.toPx(),
        )
    }

    val dataPath = Path()
    values.forEachIndexed { index, value ->
        val r = radius * value.coerceIn(0, 5) / 5f
        val angle = angles[index]
        val x = centerX + r * cos(angle)
        val y = centerY + r * sin(angle)
        if (index == 0) dataPath.moveTo(x, y) else dataPath.lineTo(x, y)
    }
    dataPath.close()

    drawPath(dataPath, color = wineColor.copy(alpha = if (dark) 0.58f else 0.3f), style = Fill)
    drawPath(dataPath, color = Accent, style = Stroke(width = 2.dp.toPx()))
}
