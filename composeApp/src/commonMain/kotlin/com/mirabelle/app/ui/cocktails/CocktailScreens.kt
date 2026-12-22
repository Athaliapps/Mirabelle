package com.mirabelle.app.ui.cocktails

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CocktailColor
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.ui.components.ConfirmDeleteDialog
import com.mirabelle.app.ui.components.DomainAccents
import com.mirabelle.app.ui.components.EditorialDetailHeader
import com.mirabelle.app.ui.components.EditorialDetailHero
import com.mirabelle.app.ui.components.EditorialDetailNote
import com.mirabelle.app.ui.components.EditorialFormSection
import com.mirabelle.app.ui.components.EditorialHeaderActionButton
import com.mirabelle.app.ui.components.EditorialIngredientLine
import com.mirabelle.app.ui.components.EditorialMediaPrimaryLayout
import com.mirabelle.app.ui.components.EditorialNotesSection
import com.mirabelle.app.ui.components.EditorialObjectCard
import com.mirabelle.app.ui.components.EditorialPageScaffold
import com.mirabelle.app.ui.components.EmptyState
import com.mirabelle.app.ui.components.ErrorCard
import com.mirabelle.app.ui.components.MirabelleFilterPills
import com.mirabelle.app.ui.components.MirabelleGrid
import com.mirabelle.app.ui.components.MirabelleListHeader
import com.mirabelle.app.ui.components.MirabellePrimaryActionButton
import com.mirabelle.app.ui.components.MirabelleSearchField
import com.mirabelle.app.ui.components.MirabelleSecondaryActionButton
import com.mirabelle.app.ui.components.RatingDisplay
import com.mirabelle.app.ui.components.RatingPicker
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.app.ui.components.SectionBand
import com.mirabelle.app.ui.components.capitalizeFirstLetterForDisplay
import com.mirabelle.app.ui.forms.EditableIngredientFields
import com.mirabelle.app.ui.forms.EditorialFormScaffold
import com.mirabelle.app.ui.forms.EditorialTextField
import com.mirabelle.app.ui.forms.FormError
import com.mirabelle.app.ui.forms.FormImageEditor
import com.mirabelle.app.ui.forms.IngredientEditorRow
import com.mirabelle.app.ui.forms.rememberFormViewModelKey
import com.mirabelle.app.ui.recipes.RecipeCardSkeleton
import com.mirabelle.shared.dto.CocktailDto
import com.mirabelle.shared.dto.CocktailIngredientDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_add_to_shopping
import mirabelle.composeapp.generated.resources.action_edit_cocktail
import mirabelle.composeapp.generated.resources.action_import
import mirabelle.composeapp.generated.resources.action_new_cocktail
import mirabelle.composeapp.generated.resources.action_save_cocktail
import mirabelle.composeapp.generated.resources.action_saving
import mirabelle.composeapp.generated.resources.cocktail_add_ingredient
import mirabelle.composeapp.generated.resources.cocktail_add_step
import mirabelle.composeapp.generated.resources.cocktail_added_to_shopping
import mirabelle.composeapp.generated.resources.cocktail_delete_body
import mirabelle.composeapp.generated.resources.cocktail_delete_title
import mirabelle.composeapp.generated.resources.cocktail_empty_hint
import mirabelle.composeapp.generated.resources.cocktail_empty_title
import mirabelle.composeapp.generated.resources.cocktail_error_load
import mirabelle.composeapp.generated.resources.cocktail_importing
import mirabelle.composeapp.generated.resources.cocktail_no_results_hint
import mirabelle.composeapp.generated.resources.cocktail_no_results_title
import mirabelle.composeapp.generated.resources.cocktail_not_found_hint
import mirabelle.composeapp.generated.resources.cocktail_not_found_title
import mirabelle.composeapp.generated.resources.cocktail_search_placeholder
import mirabelle.composeapp.generated.resources.empty_recipes
import mirabelle.composeapp.generated.resources.field_description
import mirabelle.composeapp.generated.resources.field_import_url
import mirabelle.composeapp.generated.resources.field_name
import mirabelle.composeapp.generated.resources.field_notes
import mirabelle.composeapp.generated.resources.field_step_number
import mirabelle.composeapp.generated.resources.nav_cocktails
import mirabelle.composeapp.generated.resources.section_cocktail_information
import mirabelle.composeapp.generated.resources.section_import
import mirabelle.composeapp.generated.resources.section_ingredients
import mirabelle.composeapp.generated.resources.section_method
import mirabelle.composeapp.generated.resources.sort_rating
import mirabelle.composeapp.generated.resources.title_edit_cocktail
import mirabelle.composeapp.generated.resources.title_new_cocktail
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val cocktailSortOptions = listOf("name", "rating")

@Composable
fun CocktailListScreen(
    refreshKey: Int,
    onCocktailTap: (String) -> Unit,
    onNewCocktail: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: CocktailListViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var cocktailToDelete by remember { androidx.compose.runtime.mutableStateOf<CocktailDto?>(null) }

    LaunchedEffect(refreshKey) { if (refreshKey > 0) viewModel.retry() }

    cocktailToDelete?.let { cocktail ->
        ConfirmDeleteDialog(
            title = stringResource(Res.string.cocktail_delete_title),
            body = stringResource(Res.string.cocktail_delete_body, cocktail.name),
            onConfirm = {
                viewModel.deleteCocktail(cocktail.id)
                cocktailToDelete = null
            },
            onDismiss = { cocktailToDelete = null },
        )
    }

    EditorialPageScaffold { compact ->
        val columns = if (compact) 1 else 2
        CocktailListHeader(
            state = state,
            compact = compact,
            onQueryChange = viewModel::onSearchQueryChanged,
            onSortChanged = viewModel::onSortChanged,
            onNewCocktail = onNewCocktail,
        )
        Spacer(Modifier.height(if (compact) 18.dp else 24.dp))

        when {
            state.isLoading ->
                MirabelleGrid(columns = columns, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(6) { RecipeCardSkeleton(compact = compact) }
                }
            state.error != null ->
                ErrorCard(
                    message =
                        state.error?.asString()
                            ?: stringResource(Res.string.cocktail_error_load, ""),
                    onRetry = viewModel::retry,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            state.cocktails.isEmpty() ->
                EmptyState(
                    title =
                        if (state.searchQuery.isBlank()) {
                            stringResource(Res.string.cocktail_empty_title)
                        } else {
                            stringResource(Res.string.cocktail_no_results_title, state.searchQuery)
                        },
                    hint =
                        if (state.searchQuery.isBlank()) {
                            stringResource(Res.string.cocktail_empty_hint)
                        } else {
                            stringResource(Res.string.cocktail_no_results_hint)
                        },
                    image = if (state.searchQuery.isBlank()) Res.drawable.empty_recipes else null,
                    icon =
                        if (state.searchQuery.isBlank()) Icons.Outlined.LocalBar
                        else Icons.Outlined.Search,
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
                    items(state.cocktails, key = { it.id }) { cocktail ->
                        CocktailCard(
                            cocktail = cocktail,
                            compact = compact,
                            onClick = { onCocktailTap(cocktail.id) },
                            onEdit = { onEdit(cocktail.id) },
                            onDelete = { cocktailToDelete = cocktail },
                        )
                    }
                }
        }
    }
}

@Composable
fun CocktailDetailScreen(
    cocktailId: String,
    refreshKey: Int = 0,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onShoppingListChanged: () -> Unit,
    viewModel: CocktailDetailViewModel =
        koinViewModel(key = "cocktail-detail-$cocktailId") { parametersOf(cocktailId) },
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val addedText = stringResource(Res.string.cocktail_added_to_shopping)

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            viewModel.retry()
        }
    }

    LaunchedEffect(state.addedToShopping) {
        if (state.addedToShopping) {
            snackbarHostState.showSnackbar(addedText)
            viewModel.markAddedToShoppingHandled()
            onShoppingListChanged()
        }
    }

    Box(Modifier.fillMaxSize()) {
        EditorialPageScaffold(maxContentWidth = 1040.dp) { compact ->
            when {
                state.isLoading ->
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        CircularProgressIndicator(color = Accent)
                    }
                state.error != null && state.cocktail == null ->
                    ErrorCard(
                        message = state.error?.asString().orEmpty(),
                        onRetry = viewModel::retry,
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                    )
                state.cocktail == null ->
                    EmptyState(
                        title = stringResource(Res.string.cocktail_not_found_title),
                        hint = stringResource(Res.string.cocktail_not_found_hint),
                        icon = Icons.Outlined.LocalBar,
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                    )
                else ->
                    CocktailDetailContent(
                        cocktail = state.cocktail!!,
                        compact = compact,
                        isAddingToShopping = state.isAddingToShopping,
                        error = state.error?.asString(),
                        onBack = onBack,
                        onEdit = onEdit,
                        onAddToShopping = viewModel::addToShopping,
                    )
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(20.dp),
        ) { data ->
            Snackbar(containerColor = InkPrimary, contentColor = Color.White) {
                Text(data.visuals.message)
            }
        }
    }
}

@Composable
fun CocktailFormScreen(cocktailId: String?, onDone: () -> Unit, onDeleted: () -> Unit = onDone) {
    val viewModelKey = rememberFormViewModelKey(prefix = "cocktail-form", entityId = cocktailId)
    val viewModel: CocktailFormViewModel =
        koinViewModel(key = viewModelKey) { parametersOf(cocktailId) }
    val state by viewModel.state.collectAsState()

    LaunchedEffect(cocktailId) { viewModel.reload() }

    val isEditing = cocktailId != null
    EditorialFormScaffold(
        title =
            stringResource(
                if (isEditing) Res.string.title_edit_cocktail else Res.string.title_new_cocktail
            ),
        saveLabel =
            stringResource(
                if (state.isSaving) Res.string.action_saving else Res.string.action_save_cocktail
            ),
        isEditing = isEditing,
        isLoading = state.isLoading,
        isSaving = state.isSaving,
        saved = state.saved,
        deleted = state.deleted,
        error = state.error,
        onBack = onDone,
        onSave = viewModel::save,
        saveModifier = Modifier.testTag("cocktail-save"),
        onSavedHandled = viewModel::markSavedHandled,
        onDeletedHandled = viewModel::markDeletedHandled,
        onDeleted = onDeleted,
        onDelete = viewModel::delete,
        deleteTitle = stringResource(Res.string.cocktail_delete_title),
        deleteBody = stringResource(Res.string.cocktail_delete_body, state.name),
    ) { compact ->
        CocktailFormContent(
            state = state,
            compact = compact,
            onUpdate = viewModel::update,
            onImportUrlChange = viewModel::updateImportUrl,
            onImport = viewModel::importFromUrl,
            onPicked = viewModel::updateImage,
            onRemoveImage = viewModel::removeImage,
            onIngredientChange = viewModel::updateIngredient,
            onAddIngredient = viewModel::addIngredient,
            onRemoveIngredient = viewModel::removeIngredient,
            onStepChange = viewModel::updateStep,
            onAddStep = viewModel::addStep,
            onRemoveStep = viewModel::removeStep,
        )
    }
}

@Composable
private fun CocktailListHeader(
    state: CocktailListUiState,
    compact: Boolean,
    onQueryChange: (String) -> Unit,
    onSortChanged: (String) -> Unit,
    onNewCocktail: () -> Unit,
) {
    MirabelleListHeader(
        title = stringResource(Res.string.nav_cocktails),
        compact = compact,
        controlMaxWidth = 540.dp,
        control = { modifier ->
            Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MirabelleSearchField(
                    query = state.searchQuery,
                    onQueryChange = onQueryChange,
                    placeholder = stringResource(Res.string.cocktail_search_placeholder),
                )
                MirabelleFilterPills(
                    options = cocktailSortOptions,
                    selected = state.activeSort,
                    label = { cocktailSortLabel(it) },
                    onSelected = onSortChanged,
                )
            }
        },
        action = { modifier ->
            MirabellePrimaryActionButton(
                label = stringResource(Res.string.action_new_cocktail),
                onClick = onNewCocktail,
                modifier = modifier,
                icon = Icons.Outlined.LocalBar,
            )
        },
    )
}

@Composable
private fun CocktailCard(
    cocktail: CocktailDto,
    compact: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    EditorialObjectCard(
        title = cocktail.name,
        subtitle = cocktailMetaText(cocktail),
        onClick = onClick,
        compact = compact,
        accent = DomainAccents.Cocktail,
        thumbnail = {
            CocktailThumbnail(
                cocktail = cocktail,
                modifier = Modifier.size(if (compact) 98.dp else 112.dp),
            )
        },
        metadata = { RatingDisplay(rating = cocktail.rating, starSize = 18.dp) },
        actions = {
            SmallCardAction(Icons.Filled.Edit, onEdit)
            SmallCardAction(Icons.Filled.Close, onDelete)
        },
    )
}

@Composable
private fun CocktailDetailContent(
    cocktail: CocktailDto,
    compact: Boolean,
    isAddingToShopping: Boolean,
    error: String?,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onAddToShopping: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp),
    ) {
        EditorialDetailHeader(
            title = cocktail.name,
            subtitle = cocktailMetaText(cocktail),
            accentColor = CocktailColor,
            actionLabel = stringResource(Res.string.action_edit_cocktail),
            compact = compact,
            onBack = onBack,
            onAction = { onEdit(cocktail.id) },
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
            RatingDisplay(rating = cocktail.rating, starSize = 28.dp, spacing = 5.dp)
        }
        error?.let { Text(it, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
        CocktailHeroIngredientsLayout(cocktail = cocktail, compact = compact)
        CocktailMethodSection(cocktail = cocktail, compact = compact)
        CocktailNotesSection(cocktail = cocktail, compact = compact)
        Spacer(Modifier.height(if (compact) 18.dp else 28.dp))
    }
}

@Composable
private fun CocktailHeroIngredientsLayout(cocktail: CocktailDto, compact: Boolean) {
    EditorialMediaPrimaryLayout(
        compact = compact,
        media = {
            EditorialDetailHero(
                image = cocktail.image,
                title = cocktail.name,
                accentColor = CocktailColor,
                placeholderIcon = Icons.Outlined.LocalBar,
                compact = compact,
            )
        },
        primary = { CocktailIngredientsSection(cocktail = cocktail, compact = compact) },
    )
}

@Composable
private fun CocktailFormContent(
    state: CocktailFormState,
    compact: Boolean,
    onUpdate: (CocktailFormState.() -> CocktailFormState) -> Unit,
    onImportUrlChange: (String) -> Unit,
    onImport: () -> Unit,
    onPicked: (com.mirabelle.app.images.PickedImage) -> Unit,
    onRemoveImage: () -> Unit,
    onIngredientChange: (Int, EditableCocktailIngredient) -> Unit,
    onAddIngredient: () -> Unit,
    onRemoveIngredient: (Int) -> Unit,
    onStepChange: (Int, EditableCocktailStep) -> Unit,
    onAddStep: () -> Unit,
    onRemoveStep: (Int) -> Unit,
) {
    ImportFromUrlPanel(
        state = state,
        compact = compact,
        onImportUrlChange = onImportUrlChange,
        onImport = onImport,
    )
    FormImageEditor(
        image = state.image,
        onPicked = onPicked,
        onRemove = onRemoveImage,
        compact = compact,
    )
    EditorialFormSection(
        title = stringResource(Res.string.section_cocktail_information),
        compact = compact,
    ) {
        EditorialTextField(
            value = state.name,
            inputModifier = Modifier.testTag("cocktail-name"),
            onChange = { value -> onUpdate { copy(name = value) } },
            label = stringResource(Res.string.field_name),
            error = state.errors["name"],
        )
        EditorialTextField(
            value = state.description,
            onChange = { value -> onUpdate { copy(description = value) } },
            label = stringResource(Res.string.field_description),
            minLines = 2,
        )
        RatingPicker(rating = state.rating, onRating = { onUpdate { copy(rating = it) } })
    }
    CocktailIngredientsEditor(
        state = state,
        compact = compact,
        onIngredientChange = onIngredientChange,
        onAddIngredient = onAddIngredient,
        onRemoveIngredient = onRemoveIngredient,
    )
    CocktailStepsEditor(
        state = state,
        compact = compact,
        onStepChange = onStepChange,
        onAddStep = onAddStep,
        onRemoveStep = onRemoveStep,
    )
    EditorialFormSection(title = stringResource(Res.string.field_notes), compact = compact) {
        EditorialTextField(
            value = state.notes,
            onChange = { value -> onUpdate { copy(notes = value) } },
            label = stringResource(Res.string.field_notes),
            minLines = 4,
        )
    }
}

@Composable
private fun ImportFromUrlPanel(
    state: CocktailFormState,
    compact: Boolean,
    onImportUrlChange: (String) -> Unit,
    onImport: () -> Unit,
) {
    EditorialFormSection(title = stringResource(Res.string.section_import), compact = compact) {
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ImportField(state, onImportUrlChange)
                ImportButton(state, onImport)
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                ImportField(state, onImportUrlChange, Modifier.weight(1f))
                ImportButton(state, onImport)
            }
        }
    }
}

@Composable
private fun ImportField(
    state: CocktailFormState,
    onImportUrlChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    EditorialTextField(
        value = state.importUrl,
        onChange = onImportUrlChange,
        label = stringResource(Res.string.field_import_url),
        enabled = !state.isImporting,
        modifier = modifier,
    )
}

@Composable
private fun ImportButton(state: CocktailFormState, onImport: () -> Unit) {
    MirabellePrimaryActionButton(
        label =
            stringResource(
                if (state.isImporting) Res.string.cocktail_importing else Res.string.action_import
            ),
        onClick = onImport,
        enabled = state.importUrl.isNotBlank() && !state.isImporting,
        icon = Icons.Filled.ContentPaste,
    )
}

@Composable
private fun CocktailIngredientsEditor(
    state: CocktailFormState,
    compact: Boolean,
    onIngredientChange: (Int, EditableCocktailIngredient) -> Unit,
    onAddIngredient: () -> Unit,
    onRemoveIngredient: (Int) -> Unit,
) {
    EditorialFormSection(
        title = stringResource(Res.string.section_ingredients),
        compact = compact,
    ) {
        FormError(state.errors["ingredients"])
        state.ingredients.forEachIndexed { index, ingredient ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            IngredientEditorRow(
                ingredient = ingredient.toEditableFields(),
                fieldTag = { "cocktail-$it-$index" },
                compact = compact,
                onChange = { fields -> onIngredientChange(index, fields.toCocktailIngredient()) },
                onRemove = { onRemoveIngredient(index) },
            )
        }
        Spacer(Modifier.height(14.dp))
        MirabelleSecondaryActionButton(
            label = stringResource(Res.string.cocktail_add_ingredient),
            onClick = onAddIngredient,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun EditableCocktailIngredient.toEditableFields(): EditableIngredientFields =
    EditableIngredientFields(name = name, qty = qty, unit = unit)

private fun EditableIngredientFields.toCocktailIngredient(): EditableCocktailIngredient =
    EditableCocktailIngredient(name = name, qty = qty.filterQuantity(), unit = unit)

@Composable
private fun CocktailStepsEditor(
    state: CocktailFormState,
    compact: Boolean,
    onStepChange: (Int, EditableCocktailStep) -> Unit,
    onAddStep: () -> Unit,
    onRemoveStep: (Int) -> Unit,
) {
    EditorialFormSection(title = stringResource(Res.string.section_method), compact = compact) {
        FormError(state.errors["steps"])
        state.steps.forEachIndexed { index, step ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                EditorialTextField(
                    value = step.text,
                    inputModifier = Modifier.testTag("cocktail-step-$index"),
                    onChange = { value -> onStepChange(index, step.copy(text = value)) },
                    label = stringResource(Res.string.field_step_number, "${index + 1}"),
                    minLines = 2,
                    modifier = Modifier.weight(1f),
                )
                IconChip(
                    icon = Icons.Filled.Close,
                    onClick = { onRemoveStep(index) },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        MirabelleSecondaryActionButton(
            label = stringResource(Res.string.cocktail_add_step),
            onClick = onAddStep,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CocktailThumbnail(cocktail: CocktailDto, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = CocktailColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, BorderRule),
    ) {
        if (cocktail.image != null) {
            RemoteImage(
                image = cocktail.image,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(shape = CircleShape, color = CocktailColor) {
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
private fun CocktailIngredientsSection(cocktail: CocktailDto, compact: Boolean) {
    SectionBand(title = stringResource(Res.string.section_ingredients), compact = compact) {
        cocktail.ingredients.forEachIndexed { index, ingredient ->
            if (index > 0) {
                HorizontalDivider(color = BorderRule.copy(alpha = 0.7f), thickness = 1.dp)
            }
            CocktailIngredientRow(ingredient = ingredient)
        }
    }
}

@Composable
private fun CocktailIngredientRow(ingredient: CocktailIngredientDto) {
    EditorialIngredientLine(
        name = ingredient.name.capitalizeFirstLetterForDisplay(),
        nameColor = InkPrimary,
    ) {
        val quantity = ingredient.quantityText()
        if (quantity.isNotBlank()) {
            Text(
                quantity,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Bold,
                color = InkTertiary,
            )
        }
    }
}

@Composable
private fun CocktailMethodSection(cocktail: CocktailDto, compact: Boolean) {
    SectionBand(title = stringResource(Res.string.section_method), compact = compact) {
        cocktail.steps.forEachIndexed { index, step ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    modifier = Modifier.size(28.dp),
                    shape = CircleShape,
                    color = CocktailColor,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "${index + 1}",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    step.text,
                    modifier = Modifier.weight(1f),
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = InkPrimary,
                )
            }
        }
    }
}

@Composable
private fun CocktailNotesSection(cocktail: CocktailDto, compact: Boolean) {
    val notes =
        listOfNotNull(
            cocktail.description
                .takeIf { it.isNotBlank() }
                ?.let { EditorialDetailNote(stringResource(Res.string.field_description), it) },
            cocktail.notes
                .takeIf { it.isNotBlank() }
                ?.let { EditorialDetailNote(stringResource(Res.string.field_notes), it) },
        )
    EditorialNotesSection(
        title = stringResource(Res.string.field_notes),
        notes = notes,
        compact = compact,
    )
}

@Composable
private fun SmallCardAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.size(34.dp).clickable(onClick = onClick),
        shape = CircleShape,
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = null,
                tint = InkPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun IconChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.size(46.dp).clickable(onClick = onClick),
        shape = CircleShape,
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = null,
                tint = InkPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun CocktailIngredientDto.quantityText(): String =
    listOf(qty.takeIf { it > 0.0 }?.formatNumber(), unit.takeIf { it.isNotBlank() })
        .filterNotNull()
        .joinToString(" ")

@Composable
private fun cocktailSortLabel(sort: String): String =
    when (sort) {
        "rating" -> stringResource(Res.string.sort_rating)
        else -> stringResource(Res.string.field_name)
    }

@Composable
private fun cocktailMetaText(cocktail: CocktailDto): String =
    cocktail.description.takeIf { it.isNotBlank() } ?: stringResource(Res.string.nav_cocktails)

private fun String.filterQuantity(): String =
    filter { it.isDigit() || it == '.' || it == '/' }.take(12)

private fun Double.formatNumber(): String =
    if (this % 1.0 == 0.0) toInt().toString() else toString().trimEnd('0').trimEnd('.')
