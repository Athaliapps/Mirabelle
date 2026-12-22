package com.mirabelle.app.ui.drinks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.i18n.LanguageState
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.images.PickedImage
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BeerColor
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.BrandyColor
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CiderColor
import com.mirabelle.app.theme.CocktailColor
import com.mirabelle.app.theme.GinColor
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.LiqueurColor
import com.mirabelle.app.theme.MirabelleRadius
import com.mirabelle.app.theme.NonAlcoholicDrinkColor
import com.mirabelle.app.theme.RumColor
import com.mirabelle.app.theme.TequilaColor
import com.mirabelle.app.theme.WhiskeyColor
import com.mirabelle.app.ui.components.AiEnrichmentReviewDialog
import com.mirabelle.app.ui.components.AiFillButton
import com.mirabelle.app.ui.components.DomainAccent
import com.mirabelle.app.ui.components.EditorialDetailFact
import com.mirabelle.app.ui.components.EditorialDetailHeader
import com.mirabelle.app.ui.components.EditorialDetailHero
import com.mirabelle.app.ui.components.EditorialDetailNote
import com.mirabelle.app.ui.components.EditorialDetailPanel
import com.mirabelle.app.ui.components.EditorialFactGrid
import com.mirabelle.app.ui.components.EditorialFormSection
import com.mirabelle.app.ui.components.EditorialMediaPrimaryLayout
import com.mirabelle.app.ui.components.EditorialNotesSection
import com.mirabelle.app.ui.components.EditorialObjectCard
import com.mirabelle.app.ui.components.EditorialPageScaffold
import com.mirabelle.app.ui.components.EditorialSectionTitle
import com.mirabelle.app.ui.components.EnrichmentChange
import com.mirabelle.app.ui.components.ErrorCard
import com.mirabelle.app.ui.components.MirabelleFilterPills
import com.mirabelle.app.ui.components.MirabelleGrid
import com.mirabelle.app.ui.components.MirabelleListHeader
import com.mirabelle.app.ui.components.MirabellePrimaryActionButton
import com.mirabelle.app.ui.components.RatingDisplay
import com.mirabelle.app.ui.components.RatingPicker
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.app.ui.forms.EditorialFormScaffold
import com.mirabelle.app.ui.forms.EditorialTextField
import com.mirabelle.app.ui.forms.FormImageEditor
import com.mirabelle.app.ui.forms.rememberFormViewModelKey
import com.mirabelle.shared.dto.DrinkDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_edit_drink
import mirabelle.composeapp.generated.resources.action_new_drink
import mirabelle.composeapp.generated.resources.action_save_drink
import mirabelle.composeapp.generated.resources.action_saving
import mirabelle.composeapp.generated.resources.drink_delete_body
import mirabelle.composeapp.generated.resources.drink_delete_title
import mirabelle.composeapp.generated.resources.drink_empty_hint
import mirabelle.composeapp.generated.resources.drink_empty_title
import mirabelle.composeapp.generated.resources.drink_enrich_help
import mirabelle.composeapp.generated.resources.drink_error_load
import mirabelle.composeapp.generated.resources.drink_not_found_hint
import mirabelle.composeapp.generated.resources.drink_not_found_title
import mirabelle.composeapp.generated.resources.field_abv
import mirabelle.composeapp.generated.resources.field_category
import mirabelle.composeapp.generated.resources.field_name
import mirabelle.composeapp.generated.resources.field_notes
import mirabelle.composeapp.generated.resources.field_origin
import mirabelle.composeapp.generated.resources.field_pairings
import mirabelle.composeapp.generated.resources.field_producer
import mirabelle.composeapp.generated.resources.nav_drinks
import mirabelle.composeapp.generated.resources.section_drink_information
import mirabelle.composeapp.generated.resources.section_tasting_notes
import mirabelle.composeapp.generated.resources.sort_rating
import mirabelle.composeapp.generated.resources.sort_type
import mirabelle.composeapp.generated.resources.title_edit_drink
import mirabelle.composeapp.generated.resources.title_new_drink
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val drinkCategories = com.mirabelle.shared.dto.drinkCategoryCodes
private val drinkSortOptions = listOf("category", "origin", "rating")

@Composable
fun DrinkCellarScreen(
    refreshKey: Int,
    onDrinkTap: (String) -> Unit,
    onNewDrink: () -> Unit,
    viewModel: DrinkCellarViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(refreshKey) { if (refreshKey > 0) viewModel.retry() }

    EditorialPageScaffold { compact ->
        val columns = if (compact) 1 else 2

        DrinkListHeader(
            activeSort = state.activeSort,
            onSortChanged = viewModel::onSortChanged,
            onNewDrink = onNewDrink,
            compact = compact,
        )
        Spacer(Modifier.height(if (compact) 18.dp else 24.dp))

        when {
            state.isLoading ->
                Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                    CircularProgressIndicator(color = Accent)
                }
            state.error != null ->
                ErrorCard(
                    message =
                        state.error?.asString() ?: stringResource(Res.string.drink_error_load, ""),
                    onRetry = viewModel::retry,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            state.drinks.isEmpty() ->
                EmptyDrinkState(
                    title = stringResource(Res.string.drink_empty_title),
                    hint = stringResource(Res.string.drink_empty_hint),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            else ->
                MirabelleGrid(
                    columns = columns,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalSpacing = 14.dp,
                    horizontalSpacing = 14.dp,
                    bottomPadding = 24.dp,
                ) {
                    items(state.drinks, key = { it.id }) { drink ->
                        DrinkCard(drink = drink, onClick = { onDrinkTap(drink.id) })
                    }
                }
        }
    }
}

@Composable
fun DrinkDetailScreen(
    drinkId: String,
    refreshKey: Int = 0,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: DrinkDetailViewModel =
        koinViewModel(key = "drink-detail-$drinkId") { parametersOf(drinkId) },
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            viewModel.refresh()
        }
    }

    EditorialPageScaffold(maxContentWidth = 1040.dp) { compact ->
        when {
            state.isLoading ->
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = Accent)
                }
            state.error != null ->
                ErrorCard(
                    message = state.error?.asString().orEmpty(),
                    onRetry = viewModel::retry,
                    modifier = Modifier.fillMaxWidth().height(420.dp),
                )
            state.drink == null ->
                EmptyDrinkState(
                    title = stringResource(Res.string.drink_not_found_title),
                    hint = stringResource(Res.string.drink_not_found_hint),
                    modifier = Modifier.fillMaxWidth().height(420.dp),
                )
            else -> DrinkDetailContent(state.drink!!, compact, onBack, onEdit)
        }
    }
}

@Composable
fun DrinkFormScreen(drinkId: String?, onDone: () -> Unit, onDeleted: () -> Unit = onDone) {
    val viewModelKey = rememberFormViewModelKey(prefix = "drink-form", entityId = drinkId)
    val viewModel: DrinkFormViewModel = koinViewModel(key = viewModelKey) { parametersOf(drinkId) }
    val state by viewModel.state.collectAsState()

    LaunchedEffect(drinkId) { viewModel.reload() }

    val languageCode = LanguageState.current.code
    state.enrichment?.let { suggestion ->
        val changes = buildList {
            fun addText(label: String, current: String, suggested: String?) {
                if (!suggested.isNullOrBlank() && current.trim() != suggested.trim())
                    add(EnrichmentChange(label, current.ifBlank { "—" }, suggested))
            }
            addText(stringResource(Res.string.field_name), state.name, suggestion.name)
            addText(stringResource(Res.string.field_producer), state.producer, suggestion.producer)
            suggestion.category
                ?.takeIf { it != state.category }
                ?.let { category ->
                    addText(
                        stringResource(Res.string.sort_type),
                        categoryLabel(state.category),
                        categoryLabel(category),
                    )
                }
            addText(stringResource(Res.string.field_origin), state.origin, suggestion.origin)
            suggestion.abv
                ?.takeIf { it != state.abv.toDoubleOrNull() }
                ?.let { abv ->
                    addText(stringResource(Res.string.field_abv), state.abv, abv.formatNumber())
                }
            addText(stringResource(Res.string.field_pairings), state.pairings, suggestion.pairings)
            addText(stringResource(Res.string.field_notes), state.notes, suggestion.notes)
        }
        AiEnrichmentReviewDialog(
            changes,
            suggestion.confidence,
            suggestion.warnings,
            viewModel::applyEnrichment,
            viewModel::dismissEnrichment,
        )
    }
    DisposableEffect(viewModel) { onDispose { viewModel.cancelPhotoScan() } }
    if (state.photoScanCandidates.isNotEmpty()) {
        DrinkScanCandidates(
            state.photoScanCandidates,
            viewModel::addPhotoCandidate,
            viewModel::cancelPhotoScan,
        )
    }
    val isEditing = drinkId != null
    EditorialFormScaffold(
        title =
            stringResource(
                if (isEditing) Res.string.title_edit_drink else Res.string.title_new_drink
            ),
        saveLabel =
            stringResource(
                if (state.isSaving) Res.string.action_saving else Res.string.action_save_drink
            ),
        isEditing = isEditing,
        isLoading = state.isLoading,
        isSaving = state.isSaving,
        saved = state.saved,
        deleted = state.deleted,
        error = state.error,
        onBack = onDone,
        onSave = viewModel::save,
        saveModifier = Modifier.testTag("drink-save"),
        onSavedHandled = viewModel::markSavedHandled,
        onDeletedHandled = viewModel::markDeletedHandled,
        onDeleted = onDeleted,
        onDelete = viewModel::delete,
        deleteTitle = stringResource(Res.string.drink_delete_title),
        deleteBody = stringResource(Res.string.drink_delete_body, state.name),
    ) { compact ->
        DrinkFormContent(
            state = state,
            compact = compact,
            onUpdate = viewModel::update,
            onPicked = viewModel::updateImage,
            onRemoveImage = viewModel::removeImage,
            onEnrich = { viewModel.enrichWithAi(languageCode) },
            canScan = !isEditing,
            onScan = { viewModel.scanBottlePhoto(it, languageCode) },
            onCancelScan = viewModel::cancelPhotoScan,
            onRetryScan = { viewModel.retryPhotoScan(languageCode) },
        )
    }
}

@Composable
private fun DrinkListHeader(
    activeSort: String,
    onSortChanged: (String) -> Unit,
    onNewDrink: () -> Unit,
    compact: Boolean,
) {
    MirabelleListHeader(
        title = stringResource(Res.string.nav_drinks),
        compact = compact,
        controlMaxWidth = 480.dp,
        control = { modifier ->
            DrinkSortBar(
                activeSort = activeSort,
                onSortChanged = onSortChanged,
                modifier = modifier,
            )
        },
        action = { modifier ->
            MirabellePrimaryActionButton(
                label = stringResource(Res.string.action_new_drink),
                onClick = onNewDrink,
                modifier = modifier,
            )
        },
    )
}

@Composable
private fun DrinkDetailContent(
    drink: DrinkDto,
    compact: Boolean,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp),
    ) {
        EditorialDetailHeader(
            title = drink.name,
            subtitle = drinkMetaText(drink),
            accentColor = categoryColor(drink.category),
            actionLabel = stringResource(Res.string.action_edit_drink),
            compact = compact,
            onBack = onBack,
            onAction = { onEdit(drink.id) },
        ) {
            RatingDisplay(rating = drink.rating, starSize = 30.dp, spacing = 6.dp)
        }
        DrinkHeroInfoLayout(drink = drink, compact = compact)
        DrinkTastingNotesSection(drink = drink, compact = compact)
        Spacer(Modifier.height(if (compact) 18.dp else 28.dp))
    }
}

@Composable
private fun DrinkHeroInfoLayout(drink: DrinkDto, compact: Boolean) {
    EditorialMediaPrimaryLayout(
        compact = compact,
        media = {
            EditorialDetailHero(
                image = drink.image,
                title = drink.name,
                accentColor = categoryColor(drink.category),
                placeholderIcon = Icons.Outlined.LocalBar,
                compact = compact,
            )
        },
        primary = { DrinkFactsSection(drink = drink, compact = compact) },
    )
}

@Composable
private fun DrinkFormContent(
    state: DrinkFormState,
    compact: Boolean,
    onUpdate: (DrinkFormState.() -> DrinkFormState) -> Unit,
    onPicked: (PickedImage) -> Unit,
    onRemoveImage: () -> Unit,
    onEnrich: () -> Unit,
    canScan: Boolean,
    onScan: (PickedImage) -> Unit,
    onCancelScan: () -> Unit,
    onRetryScan: () -> Unit,
) {
    FormImageEditor(
        image = state.image,
        onPicked = onPicked,
        onRemove = onRemoveImage,
        compact = compact,
        accentColor = categoryColor(state.category),
        placeholderIcon = Icons.Outlined.LocalBar,
        scanAction = if (canScan) ({ DrinkScanButton(state, onScan, onCancelScan) }) else null,
    )
    DrinkScanFeedback(state, onRetryScan)
    EditorialFormSection(
        title = stringResource(Res.string.section_drink_information),
        compact = compact,
        action = {
            AiFillButton(
                isLoading = state.isEnriching,
                onClick = onEnrich,
                enabled = !state.isSaving && !state.isLoading && !state.isPhotoScanning,
            )
        },
    ) {
        EditorialTextField(
            value = state.name,
            inputModifier = Modifier.testTag("drink-name"),
            onChange = { value -> onUpdate { copy(name = value) } },
            label = stringResource(Res.string.field_name),
            errorText = state.errors["name"]?.asString(),
        )
        EditorialTextField(
            value = state.producer,
            onChange = { value -> onUpdate { copy(producer = value) } },
            label = stringResource(Res.string.field_producer),
        )
        Text(
            stringResource(Res.string.drink_enrich_help),
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = InkSecondary,
        )
        state.enrichmentError?.let {
            Text(it.asString(), color = androidx.compose.material3.MaterialTheme.colorScheme.error)
        }
        CategoryPicker(selected = state.category, onSelected = { onUpdate { copy(category = it) } })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EditorialTextField(
                value = state.origin,
                onChange = { value -> onUpdate { copy(origin = value) } },
                label = stringResource(Res.string.field_origin),
                modifier = Modifier.weight(1f),
            )
            EditorialTextField(
                value = state.abv,
                onChange = { value -> onUpdate { copy(abv = value.filterAbv()) } },
                label = stringResource(Res.string.field_abv),
                modifier = Modifier.weight(1f),
            )
        }
        RatingPicker(rating = state.rating, onRating = { onUpdate { copy(rating = it) } })
    }
    EditorialFormSection(
        title = stringResource(Res.string.section_tasting_notes),
        compact = compact,
    ) {
        EditorialTextField(
            value = state.pairings,
            onChange = { value -> onUpdate { copy(pairings = value) } },
            label = stringResource(Res.string.field_pairings),
            minLines = 3,
        )
        EditorialTextField(
            value = state.notes,
            onChange = { value -> onUpdate { copy(notes = value) } },
            label = stringResource(Res.string.field_notes),
            minLines = 4,
        )
    }
}

@Composable
private fun DrinkSortBar(
    activeSort: String,
    onSortChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    MirabelleFilterPills(
        options = drinkSortOptions,
        selected = activeSort,
        label = { sortLabel(it) },
        onSelected = onSortChanged,
        modifier = modifier,
    )
}

@Composable
private fun DrinkCard(drink: DrinkDto, onClick: () -> Unit) {
    EditorialObjectCard(
        title = drink.name,
        subtitle = drinkMetaText(drink),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        accent = DomainAccent(categoryColor(drink.category), Icons.Outlined.LocalBar),
        thumbnail = { DrinkThumbnail(drink = drink, modifier = Modifier.size(104.dp)) },
        metadata = { RatingDisplay(rating = drink.rating) },
    )
}

@Composable
private fun DrinkThumbnail(drink: DrinkDto, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = categoryColor(drink.category).copy(alpha = 0.18f),
        border = BorderStroke(1.dp, BorderRule),
    ) {
        if (drink.image != null) {
            RemoteImage(
                image = drink.image,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(shape = CircleShape, color = categoryColor(drink.category)) {
                    Icon(
                        Icons.Outlined.LocalBar,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.padding(18.dp).size(38.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DrinkFactsSection(drink: DrinkDto, compact: Boolean) {
    val facts =
        listOf(
            EditorialDetailFact(
                stringResource(Res.string.field_category),
                categoryLabel(drink.category),
            ),
            EditorialDetailFact(
                stringResource(Res.string.field_producer),
                drink.producer.ifBlank { "-" },
            ),
            EditorialDetailFact(
                stringResource(Res.string.field_origin),
                drink.origin.ifBlank { "-" },
            ),
            EditorialDetailFact(
                stringResource(Res.string.field_abv),
                if (drink.abv > 0.0) "${drink.abv.formatNumber()}%" else "-",
            ),
        )

    EditorialDetailPanel(compact = compact) {
        EditorialSectionTitle(
            text = stringResource(Res.string.section_drink_information),
            compact = compact,
        )
        Spacer(Modifier.height(2.dp))
        EditorialFactGrid(facts = facts, compact = compact)
    }
}

@Composable
private fun DrinkTastingNotesSection(drink: DrinkDto, compact: Boolean) {
    val notes =
        listOfNotNull(
            drink.pairings
                .takeIf { it.isNotBlank() }
                ?.let { EditorialDetailNote(stringResource(Res.string.field_pairings), it) },
            drink.notes
                .takeIf { it.isNotBlank() }
                ?.let { EditorialDetailNote(stringResource(Res.string.field_notes), it) },
        )
    EditorialNotesSection(
        title = stringResource(Res.string.section_tasting_notes),
        notes = notes,
        compact = compact,
    )
}

@Composable
private fun CategoryPicker(selected: String, onSelected: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.field_category), fontSize = 12.sp, color = InkTertiary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            drinkCategories.forEach { category ->
                val isSelected = category == selected
                Surface(
                    modifier = Modifier.clickable { onSelected(category) },
                    shape = RoundedCornerShape(MirabelleRadius.pill),
                    color = if (isSelected) categoryColor(category) else CardBackground,
                    border =
                        BorderStroke(1.dp, if (isSelected) categoryColor(category) else BorderRule),
                ) {
                    Text(
                        categoryLabel(category),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = if (isSelected) Color.White else InkSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDrinkState(title: String, hint: String, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(shape = CircleShape, color = Accent.copy(alpha = 0.14f)) {
                Icon(
                    Icons.Outlined.LocalBar,
                    contentDescription = null,
                    modifier = Modifier.padding(18.dp).size(46.dp),
                    tint = Accent,
                )
            }
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
            Text(hint, fontSize = 14.sp, color = InkSecondary)
        }
    }
}

private fun categoryColor(category: String): Color =
    when (category) {
        "whiskey" -> WhiskeyColor
        "rum" -> RumColor
        "gin" -> GinColor
        "tequila" -> TequilaColor
        "brandy" -> BrandyColor
        "liqueur" -> LiqueurColor
        "cocktail" -> CocktailColor
        "beer" -> BeerColor
        "cider" -> CiderColor
        "non_alcoholic" -> NonAlcoholicDrinkColor
        else -> Accent
    }

internal fun categoryLabel(category: String): String =
    category.replace('_', ' ').replaceFirstChar {
        if (it.isLowerCase()) it.titlecase() else it.toString()
    }

@Composable
private fun sortLabel(sort: String): String =
    when (sort) {
        "rating" -> stringResource(Res.string.sort_rating)
        "category" -> stringResource(Res.string.sort_type)
        else -> stringResource(Res.string.field_origin)
    }

private fun drinkMetaText(drink: DrinkDto): String =
    listOfNotNull(
            categoryLabel(drink.category),
            drink.producer.takeIf { it.isNotBlank() },
            drink.origin.takeIf { it.isNotBlank() },
            drink.abv.takeIf { it > 0.0 }?.let { "${it.formatNumber()}%" },
        )
        .joinToString(" · ")

private fun Double.formatNumber(): String =
    if (this % 1.0 == 0.0) toInt().toString() else toString().trimEnd('0').trimEnd('.')

private fun String.filterAbv(): String = filter { it.isDigit() || it == '.' }.take(6)
