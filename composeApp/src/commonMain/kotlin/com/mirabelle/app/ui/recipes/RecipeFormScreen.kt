package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mirabelle.app.i18n.LanguageState
import com.mirabelle.app.images.EditableImage
import com.mirabelle.app.images.ImageUrlImportDialog
import com.mirabelle.app.images.PickedImage
import com.mirabelle.app.images.rememberImagePickerLauncher
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.AccentLight
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.WineRed
import com.mirabelle.app.ui.components.EditorialFormSection
import com.mirabelle.app.ui.components.PickedImagePreview
import com.mirabelle.app.ui.components.RatingPicker
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.app.ui.components.SectionBand
import com.mirabelle.app.ui.forms.EditableIngredientFields
import com.mirabelle.app.ui.forms.EditorialFormScaffold
import com.mirabelle.app.ui.forms.EditorialTextField
import com.mirabelle.app.ui.forms.FormError
import com.mirabelle.app.ui.forms.ImageRemoveOverlayButton
import com.mirabelle.app.ui.forms.IngredientEditorRow
import com.mirabelle.app.ui.forms.PhotoActionChip
import com.mirabelle.app.ui.forms.rememberFormViewModelKey
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_cancel
import mirabelle.composeapp.generated.resources.action_choose_image
import mirabelle.composeapp.generated.resources.action_delete
import mirabelle.composeapp.generated.resources.action_fill_with_ai
import mirabelle.composeapp.generated.resources.action_import
import mirabelle.composeapp.generated.resources.action_remove_image
import mirabelle.composeapp.generated.resources.action_save_recipe
import mirabelle.composeapp.generated.resources.action_saving
import mirabelle.composeapp.generated.resources.action_take_photo
import mirabelle.composeapp.generated.resources.action_use_image_url
import mirabelle.composeapp.generated.resources.field_import_url
import mirabelle.composeapp.generated.resources.field_minutes
import mirabelle.composeapp.generated.resources.field_name
import mirabelle.composeapp.generated.resources.field_servings
import mirabelle.composeapp.generated.resources.field_step_number
import mirabelle.composeapp.generated.resources.recipe_add_ingredient
import mirabelle.composeapp.generated.resources.recipe_add_step
import mirabelle.composeapp.generated.resources.recipe_delete_body
import mirabelle.composeapp.generated.resources.recipe_delete_title
import mirabelle.composeapp.generated.resources.recipe_detail_cooking_steps
import mirabelle.composeapp.generated.resources.recipe_form_information
import mirabelle.composeapp.generated.resources.recipe_importing
import mirabelle.composeapp.generated.resources.recipe_scan_unquantified
import mirabelle.composeapp.generated.resources.recipe_step_image_delete_body
import mirabelle.composeapp.generated.resources.recipe_step_image_delete_title
import mirabelle.composeapp.generated.resources.recipe_wine_pairing_notes
import mirabelle.composeapp.generated.resources.recipe_wine_pairing_notes_hint
import mirabelle.composeapp.generated.resources.section_import
import mirabelle.composeapp.generated.resources.section_ingredients
import mirabelle.composeapp.generated.resources.section_step_images
import mirabelle.composeapp.generated.resources.sort_rating
import mirabelle.composeapp.generated.resources.title_edit_recipe
import mirabelle.composeapp.generated.resources.title_new_recipe
import mirabelle.composeapp.generated.resources.video_change_source
import mirabelle.composeapp.generated.resources.video_import_hint
import mirabelle.composeapp.generated.resources.video_import_ready
import mirabelle.composeapp.generated.resources.video_quantity_unknown
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun RecipeFormScreen(recipeId: String?, onDone: () -> Unit, onDeleted: () -> Unit = onDone) {
    val viewModelKey = rememberFormViewModelKey(prefix = "recipe-form", entityId = recipeId)
    val viewModel: RecipeFormViewModel =
        koinViewModel(key = viewModelKey, parameters = { parametersOf(recipeId) })
    val state by viewModel.state.collectAsState()
    val videoState by viewModel.videoImport.state.collectAsState()
    val languageCode = LanguageState.current.code

    LaunchedEffect(recipeId) { viewModel.reload() }
    DisposableEffect(viewModel) { onDispose { viewModel.leaveForm() } }

    val isEditing = recipeId != null
    val fallbackTitle =
        stringResource(if (isEditing) Res.string.title_edit_recipe else Res.string.title_new_recipe)
    EditorialFormScaffold(
        title = fallbackTitle,
        saveLabel =
            stringResource(
                if (state.isSaving) Res.string.action_saving else Res.string.action_save_recipe
            ),
        isEditing = isEditing,
        isLoading = state.isLoading,
        isSaving = state.isSaving || videoState.busy,
        saved = state.saved,
        deleted = state.deleted,
        error = state.error,
        onBack = onDone,
        onSave = viewModel::save,
        onSavedHandled = viewModel::markSavedHandled,
        onDeletedHandled = viewModel::markDeletedHandled,
        onDeleted = onDeleted,
        onDelete = viewModel::delete,
        deleteTitle = stringResource(Res.string.recipe_delete_title),
        deleteBody =
            stringResource(Res.string.recipe_delete_body, state.name.ifBlank { fallbackTitle }),
    ) { compact ->
        RecipeFormContent(
            state = state,
            viewModel = viewModel,
            isEditing = isEditing,
            compact = compact,
            languageCode = languageCode,
        )
    }
    if (state.isPhotoScanning) {
        RecipeScanWaitingScreen(
            photo = state.scanPhotos.firstOrNull(),
            onCancel = viewModel::cancelPhotoScan,
        )
    }
}

@Composable
private fun RecipeFormContent(
    state: RecipeFormState,
    viewModel: RecipeFormViewModel,
    isEditing: Boolean,
    compact: Boolean,
    languageCode: String,
) {
    val videoState by viewModel.videoImport.state.collectAsState()
    val videoApplied = videoState.review && videoState.selectedRecipeIndex != null
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp),
    ) {
        if (!isEditing) {
            if (!videoApplied) RecipeScanControls(state, viewModel, languageCode)
            ImportFromUrlEditor(
                state = state,
                viewModel = viewModel,
                compact = compact,
                languageCode = languageCode,
            )
        }

        HeroPhotoEditor(
            image = state.image,
            compact = compact,
            onPicked = viewModel::updateImage,
            onRemove = viewModel::removeImage,
            hidePlaceholder = videoApplied,
        )

        RecipeInformationSection(state = state, viewModel = viewModel, compact = compact)
        if (isEditing) {
            WinePairingNotesEditor(
                state = state,
                viewModel = viewModel,
                compact = compact,
                languageCode = languageCode,
            )
        }
        IngredientsEditor(state = state, viewModel = viewModel, compact = compact)
        StepsEditor(state = state, viewModel = viewModel, compact = compact)

        Spacer(Modifier.height(if (compact) 18.dp else 28.dp))
    }
}

@Composable
private fun HeroPhotoEditor(
    image: EditableImage?,
    compact: Boolean,
    onPicked: (PickedImage) -> Unit,
    onRemove: () -> Unit,
    hidePlaceholder: Boolean = false,
) {
    val picker = rememberImagePickerLauncher(onImagePicked = onPicked)
    var showUrlDialog by remember { mutableStateOf(false) }

    if (showUrlDialog) {
        ImageUrlImportDialog(onDismiss = { showUrlDialog = false }, onPicked = onPicked)
    }

    val hasImage = image != null
    val height =
        when {
            hasImage && compact -> 230.dp
            hasImage -> 310.dp
            compact -> 150.dp
            else -> 172.dp
        }
    val actions: @Composable () -> Unit = {
        ImageActionChip(
            label = stringResource(Res.string.action_choose_image),
            icon = Icons.Outlined.Image,
            onClick = picker::pickFromLibrary,
        )
        ImageActionChip(
            label = stringResource(Res.string.action_take_photo),
            icon = Icons.Filled.PhotoCamera,
            onClick = picker::takePhoto,
            accent = true,
        )
        ImageActionChip(
            label = stringResource(Res.string.action_use_image_url),
            icon = Icons.Filled.ContentPaste,
            onClick = { showUrlDialog = true },
        )
        if (image != null) {
            ImageActionChip(
                label = stringResource(Res.string.action_remove_image),
                icon = Icons.Filled.Close,
                onClick = onRemove,
            )
        }
    }
    if (hidePlaceholder && image == null) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            actions()
        }
        return
    }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(height),
            shape = RoundedCornerShape(if (compact) 24.dp else 30.dp),
            color = CreamBackground,
            border = BorderStroke(1.dp, BorderRule),
        ) {
            Box(Modifier.fillMaxSize()) {
                EditableHeroImage(
                    image = image,
                    modifier = Modifier.fillMaxSize(),
                    onRemove = onRemove,
                )
                if (image != null) {
                    ImageRemoveOverlayButton(
                        onClick = onRemove,
                        modifier =
                            Modifier.align(Alignment.TopEnd).padding(if (compact) 10.dp else 14.dp),
                    )
                }
                if (!compact) {
                    Row(
                        modifier =
                            Modifier.align(Alignment.BottomStart)
                                .padding(if (compact) 12.dp else 16.dp)
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        actions()
                    }
                }
            }
        }
        if (compact) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                actions()
            }
        }
    }
}

@Composable
private fun EditableHeroImage(
    image: EditableImage?,
    modifier: Modifier,
    onRemove: (() -> Unit)? = null,
) {
    when {
        image?.candidate != null ->
            RemoteImage(
                image =
                    com.mirabelle.shared.dto.ImageDto(
                        image.candidate.id,
                        image.candidate.previewUrl,
                    ),
                modifier = modifier,
                contentScale = ContentScale.Fit,
                onRemove = onRemove,
            )
        image?.picked != null ->
            PickedImagePreview(
                image = image.picked,
                modifier = modifier,
                contentScale = ContentScale.Fit,
                onRemove = onRemove,
            )
        image?.existing != null ->
            RemoteImage(
                image = image.existing,
                modifier = modifier,
                contentScale = ContentScale.Fit,
                onRemove = onRemove,
            )
        else -> RecipePlaceholderImage(modifier = modifier)
    }
}

@Composable
private fun ImageActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    accent: Boolean = false,
    isLoading: Boolean = false,
) {
    Surface(
        modifier = Modifier.heightIn(min = 42.dp).clip(RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = if (accent) Accent else CardBackground.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, if (accent) Accent else BorderRule),
    ) {
        TextButton(
            onClick = onClick,
            enabled = !isLoading,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = if (accent) Color.White else Accent,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (accent) Color.White else InkPrimary,
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                label,
                color = if (accent) Color.White else InkPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ImportFromUrlEditor(
    state: RecipeFormState,
    viewModel: RecipeFormViewModel,
    compact: Boolean,
    languageCode: String,
) {
    val videoState by viewModel.videoImport.state.collectAsState()
    val imported = videoState.review && videoState.selectedRecipeIndex != null
    var changingSource by remember(videoState.job?.id) { mutableStateOf(false) }
    EditorialFormSection(
        title =
            stringResource(
                if (imported) Res.string.video_import_ready else Res.string.section_import
            ),
        compact = compact,
        action =
            if (imported && !compact)
                ({
                    PhotoActionChip(
                        label = stringResource(Res.string.video_change_source),
                        icon = Icons.Outlined.Link,
                        onClick = { changingSource = !changingSource },
                    )
                })
            else null,
    ) {
        if (!imported || changingSource) {
            Text(
                stringResource(Res.string.video_import_hint),
                color = InkSecondary,
                fontSize = 13.sp,
            )
            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EditorialTextField(
                        value = state.importUrl,
                        onChange = viewModel::updateImportUrl,
                        label = stringResource(Res.string.field_import_url),
                        enabled = !state.isImporting && !state.isPhotoScanning && !state.isSaving,
                    )
                    ImportButton(
                        state = state,
                        onClick = viewModel::importFromUrl,
                        videoBusy = videoState.busy,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    EditorialTextField(
                        value = state.importUrl,
                        onChange = viewModel::updateImportUrl,
                        label = stringResource(Res.string.field_import_url),
                        enabled = !state.isImporting && !state.isPhotoScanning && !state.isSaving,
                        modifier = Modifier.weight(1f),
                    )
                    ImportButton(
                        state = state,
                        onClick = viewModel::importFromUrl,
                        videoBusy = videoState.busy,
                    )
                }
            }
        }
        VideoImportPanel(viewModel, state.importUrl, languageCode)
        if (imported && compact) {
            PhotoActionChip(
                label = stringResource(Res.string.video_change_source),
                icon = Icons.Outlined.Link,
                onClick = { changingSource = !changingSource },
            )
        }
    }
}

@Composable
private fun ImportButton(state: RecipeFormState, onClick: () -> Unit, videoBusy: Boolean = false) {
    Button(
        onClick = onClick,
        enabled =
            state.importUrl.isNotBlank() &&
                !state.isImporting &&
                !videoBusy &&
                !state.isPhotoScanning &&
                !state.isSaving,
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        Text(
            stringResource(
                if (state.isImporting || videoBusy) Res.string.recipe_importing
                else Res.string.action_import
            ),
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun RecipeInformationSection(
    state: RecipeFormState,
    viewModel: RecipeFormViewModel,
    compact: Boolean,
) {
    EditorialFormSection(
        title = stringResource(Res.string.recipe_form_information),
        compact = compact,
    ) {
        EditorialTextField(
            value = state.name,
            onChange = viewModel::updateName,
            label = stringResource(Res.string.field_name),
            error = state.validationErrors["name"],
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EditorialTextField(
                value = state.time,
                onChange = viewModel::updateTime,
                label = stringResource(Res.string.field_minutes),
                error = state.validationErrors["time"],
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            EditorialTextField(
                value = state.servings,
                onChange = viewModel::updateServings,
                label = stringResource(Res.string.field_servings),
                error = state.validationErrors["servings"],
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        Spacer(Modifier.height(14.dp))
        RecipeRatingPicker(rating = state.rating, onRatingChange = viewModel::updateRating)
    }
}

@Composable
private fun RecipeRatingPicker(rating: Int?, onRatingChange: (Int?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.sort_rating),
            fontSize = 12.sp,
            color = InkTertiary,
            fontWeight = FontWeight.Bold,
        )
        RatingPicker(rating = rating, onRating = onRatingChange, compactStars = false)
    }
}

@Composable
private fun WinePairingNotesEditor(
    state: RecipeFormState,
    viewModel: RecipeFormViewModel,
    compact: Boolean,
    languageCode: String,
) {
    SectionBand(
        title = stringResource(Res.string.recipe_wine_pairing_notes),
        compact = compact,
        containerColor = CreamBackground,
        action = {
            ImageActionChip(
                label = stringResource(Res.string.action_fill_with_ai),
                icon = Icons.Outlined.AutoAwesome,
                onClick = { viewModel.fillWinePairingNotesWithAi(languageCode) },
                accent = true,
                isLoading = state.isFillingWinePairingNotes,
            )
        },
    ) {
        EditorialTextField(
            value = state.winePairingNotes,
            onChange = viewModel::updateWinePairingNotes,
            label = stringResource(Res.string.recipe_wine_pairing_notes_hint),
            minLines = 4,
        )
    }
}

@Composable
private fun IngredientsEditor(
    state: RecipeFormState,
    viewModel: RecipeFormViewModel,
    compact: Boolean,
) {
    EditorialFormSection(
        title = stringResource(Res.string.section_ingredients),
        compact = compact,
    ) {
        FormError(state.validationErrors["ingredients"])
        state.ingredients.forEachIndexed { index, ingredient ->
            if (index > 0) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = BorderRule.copy(alpha = 0.7f), thickness = 1.dp)
                Spacer(Modifier.height(10.dp))
            }
            IngredientEditorRow(
                ingredient = ingredient.toEditableFields(),
                compact = compact,
                quantityError =
                    if (ingredient.quantityNeedsReview)
                        stringResource(Res.string.video_quantity_unknown)
                    else null,
                onChange = { fields ->
                    viewModel.updateIngredient(index, fields.toRecipeIngredient())
                },
                onRemove = { viewModel.removeIngredient(index) },
            )
            ingredient.sourceLine?.let { Text(it, color = InkSecondary, fontSize = 12.sp) }
            if (ingredient.quantityNeedsReview) {
                TextButton(onClick = { viewModel.acceptUnquantifiedIngredient(index) }) {
                    Text(stringResource(Res.string.recipe_scan_unquantified), color = Accent)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        AddRowButton(
            text = stringResource(Res.string.recipe_add_ingredient),
            onClick = viewModel::addIngredient,
        )
    }
}

private fun EditableIngredient.toEditableFields(): EditableIngredientFields =
    EditableIngredientFields(name = name, qty = qty, unit = unit)

private fun EditableIngredientFields.toRecipeIngredient(): EditableIngredient =
    EditableIngredient(ingredientId = null, name = name, qty = qty, unit = unit)

@Composable
private fun StepsEditor(state: RecipeFormState, viewModel: RecipeFormViewModel, compact: Boolean) {
    EditorialFormSection(
        title = stringResource(Res.string.recipe_detail_cooking_steps),
        compact = compact,
    ) {
        FormError(state.validationErrors["steps"])
        state.steps.forEachIndexed { index, step ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            StepEditorCard(index = index, step = step, compact = compact, viewModel = viewModel)
        }
        Spacer(Modifier.height(14.dp))
        AddRowButton(
            text = stringResource(Res.string.recipe_add_step),
            onClick = viewModel::addStep,
        )
    }
}

@Composable
private fun StepEditorCard(
    index: Int,
    step: EditableStep,
    compact: Boolean,
    viewModel: RecipeFormViewModel,
) {
    val picker = rememberImagePickerLauncher(onImagePicked = { viewModel.addStepImage(index, it) })
    var imageToDelete by remember { mutableStateOf<Int?>(null) }
    var showUrlDialog by remember { mutableStateOf(false) }

    if (showUrlDialog) {
        ImageUrlImportDialog(
            onDismiss = { showUrlDialog = false },
            onPicked = { viewModel.addStepImage(index, it) },
        )
    }

    imageToDelete?.let { imageIndex ->
        AlertDialog(
            onDismissRequest = { imageToDelete = null },
            title = { Text(stringResource(Res.string.recipe_step_image_delete_title)) },
            text = { Text(stringResource(Res.string.recipe_step_image_delete_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        imageToDelete = null
                        viewModel.removeStepImage(index, imageIndex)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WineRed),
                ) {
                    Text(stringResource(Res.string.action_delete), color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { imageToDelete = null }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 14.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(12.dp), color = AccentLight) {
                    Text(
                        text = "${index + 1}",
                        modifier = Modifier.size(34.dp).padding(top = 6.dp),
                        textAlign = TextAlign.Center,
                        color = Accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.weight(1f))
                RemoveIconButton(onClick = { viewModel.removeStep(index) })
            }
            EditorialTextField(
                value = step.text,
                onChange = { viewModel.updateStep(index, it) },
                label = stringResource(Res.string.field_step_number, "${index + 1}"),
                minLines = 3,
            )
            if (step.images.isNotEmpty()) {
                Text(
                    stringResource(Res.string.section_step_images),
                    fontSize = 12.sp,
                    color = InkTertiary,
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth().height(if (compact) 86.dp else 100.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(step.images) { imageIndex, image ->
                        EditableStepImageThumbnail(
                            image = image,
                            compact = compact,
                            onRemove = { imageToDelete = imageIndex },
                        )
                    }
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ImageActionChip(
                    label = stringResource(Res.string.action_choose_image),
                    icon = Icons.Outlined.Image,
                    onClick = picker::pickFromLibrary,
                )
                ImageActionChip(
                    label = stringResource(Res.string.action_take_photo),
                    icon = Icons.Filled.PhotoCamera,
                    onClick = picker::takePhoto,
                    accent = true,
                )
                ImageActionChip(
                    label = stringResource(Res.string.action_use_image_url),
                    icon = Icons.Filled.ContentPaste,
                    onClick = { showUrlDialog = true },
                )
            }
        }
    }
}

@Composable
private fun EditableStepImageThumbnail(
    image: EditableImage,
    compact: Boolean,
    onRemove: () -> Unit,
) {
    val width = if (compact) 112.dp else 132.dp
    val height = if (compact) 84.dp else 98.dp
    Box(modifier = Modifier.size(width = width, height = height)) {
        Surface(
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
            shape = RoundedCornerShape(14.dp),
            color = CardBackground,
            border = BorderStroke(1.dp, BorderRule),
        ) {
            when {
                image.picked != null ->
                    PickedImagePreview(
                        image = image.picked,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                image.existing != null ->
                    RemoteImage(
                        image = image.existing,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        placeholderSize = 10.dp,
                        onRemove = onRemove,
                    )
                else ->
                    Box(
                        Modifier.fillMaxSize().background(CreamBackground),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(image.label, fontSize = 11.sp, color = InkTertiary)
                    }
            }
        }
        Surface(
            modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(36.dp).zIndex(1f),
            shape = CircleShape,
            color = WineRed,
            border = BorderStroke(2.dp, Color.White),
            shadowElevation = 3.dp,
        ) {
            IconButton(onClick = onRemove, modifier = Modifier.fillMaxSize()) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun RemoveIconButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(54.dp).padding(top = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = AccentLight,
    ) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = WineRed)
        }
    }
}

@Composable
private fun AddRowButton(text: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = AccentLight,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        TextButton(
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = Accent)
            Spacer(Modifier.width(7.dp))
            Text(text, color = InkPrimary, fontWeight = FontWeight.Bold)
        }
    }
}
