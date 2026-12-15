package com.mirabelle.app.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.app.images.EditableImage
import com.mirabelle.app.images.ImageSelectionError
import com.mirabelle.app.images.PickedImage
import com.mirabelle.app.video.LocalVideo
import com.mirabelle.app.video.SharedRecipe
import com.mirabelle.shared.dto.RecipeIngredientDto
import com.mirabelle.shared.dto.RecipeMutationDto
import com.mirabelle.shared.dto.RecipePhotoRecognitionResponseDto
import com.mirabelle.shared.dto.RecipePhotoValidationError
import com.mirabelle.shared.dto.RecipeStepMutationDto
import com.mirabelle.shared.dto.VideoRecipeDraftDto
import com.mirabelle.shared.dto.recipePhotoValidationError
import com.mirabelle.shared.repository.RecipeInUseException
import com.mirabelle.shared.repository.VideoImportRepository
import com.mirabelle.shared.usecase.CreateRecipeUseCase
import com.mirabelle.shared.usecase.DeleteRecipeUseCase
import com.mirabelle.shared.usecase.EnrichRecipeWinePairingNotesUseCase
import com.mirabelle.shared.usecase.FetchPublicVideoUseCase
import com.mirabelle.shared.usecase.GetRecipeDetailUseCase
import com.mirabelle.shared.usecase.ImportRecipeUseCase
import com.mirabelle.shared.usecase.RecognizeRecipePhotoUseCase
import com.mirabelle.shared.usecase.UpdateRecipeUseCase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import mirabelle.composeapp.generated.resources.*
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.recipe_error_delete
import mirabelle.composeapp.generated.resources.recipe_error_import
import mirabelle.composeapp.generated.resources.recipe_error_load_one
import mirabelle.composeapp.generated.resources.recipe_error_save
import mirabelle.composeapp.generated.resources.recipe_error_wine_pairing
import mirabelle.composeapp.generated.resources.recipe_in_use_body
import mirabelle.composeapp.generated.resources.validation_add_ingredient
import mirabelle.composeapp.generated.resources.validation_add_step
import mirabelle.composeapp.generated.resources.validation_enter_minutes
import mirabelle.composeapp.generated.resources.validation_enter_servings
import mirabelle.composeapp.generated.resources.validation_name_required

data class RecipeFormState(
    val scanPhotos: List<PickedImage> = emptyList(),
    val photoSelectionError: UiText? = null,
    val isPhotoScanning: Boolean = false,
    val photoScanError: UiText? = null,
    val photoScanMessage: UiText? = null,
    val photoScanWarnings: List<String> = emptyList(),
    val name: String = "",
    val time: String = "",
    val servings: String = "",
    val rating: Int? = null,
    val image: EditableImage? = null,
    val winePairingNotes: String = "",
    val isFillingWinePairingNotes: Boolean = false,
    val importUrl: String = "",
    val sourceUrl: String? = null,
    val imageSourceUrl: String? = null,
    val imageOriginalUrl: String? = null,
    val isImporting: Boolean = false,
    val ingredients: List<EditableIngredient> = listOf(EditableIngredient()),
    val steps: List<EditableStep> = listOf(EditableStep()),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val validationErrors: Map<String, UiText> = emptyMap(),
    val error: UiText? = null,
)

enum class QuantityReview {
    Optional,
    Required,
    Measured,
}

data class EditableIngredient(
    val sourceLine: String? = null,
    val quantityReview: QuantityReview = QuantityReview.Optional,
    val ingredientId: String? = null,
    val qty: String = "",
    val unit: String = "",
    val name: String = "",
) {
    val quantityNeedsReview: Boolean
        get() = quantityReview == QuantityReview.Required
}

data class EditableStep(val text: String = "", val images: List<EditableImage> = emptyList())

private enum class RecipeScanField {
    Name,
    Time,
    Servings,
    Ingredients,
    Steps,
}

class RecipeFormViewModel(
    private val recipeId: String?,
    private val getRecipeDetail: GetRecipeDetailUseCase,
    private val createRecipe: CreateRecipeUseCase,
    private val importRecipe: ImportRecipeUseCase,
    private val updateRecipe: UpdateRecipeUseCase,
    private val deleteRecipe: DeleteRecipeUseCase,
    private val enrichWinePairingNotes: EnrichRecipeWinePairingNotesUseCase,
    private val recognizeRecipePhoto: RecognizeRecipePhotoUseCase,
    private val testScope: CoroutineScope? = null,
    videoRepository: VideoImportRepository? = null,
    fetchPublicVideo: FetchPublicVideoUseCase? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(RecipeFormState(isLoading = recipeId != null))
    val state: StateFlow<RecipeFormState> = _state.asStateFlow()
    internal val videoImport =
        VideoImportController(
            videoRepository,
            testScope ?: viewModelScope,
            ::applyVideoDraft,
            fetchPublicVideo,
        )

    private val scope
        get() = testScope ?: viewModelScope

    private var revision = 0L
    private var photoSelectionRevision = 0L
    private var scanJob: Job? = null
    private var importJob: Job? = null
    private var hasUserEdits = false
    private var photoOwnedFields = emptySet<RecipeScanField>()
    private var leftForm = false
    private var saveCompleted = false

    private fun edit(transform: (RecipeFormState) -> RecipeFormState) {
        if (_state.value.isSaving || saveCompleted || leftForm) return
        videoImport.cancelPending()
        cancelPhotoScan()
        importJob?.cancel()
        hasUserEdits = true
        _state.update { current ->
            val updated = transform(current)
            photoOwnedFields =
                photoOwnedFields
                    .filter { field ->
                        when (field) {
                            RecipeScanField.Name -> current.name == updated.name
                            RecipeScanField.Time -> current.time == updated.time
                            RecipeScanField.Servings -> current.servings == updated.servings
                            RecipeScanField.Ingredients ->
                                current.ingredients == updated.ingredients
                            RecipeScanField.Steps -> current.steps == updated.steps
                        }
                    }
                    .toSet()
            updated.copy(isImporting = false)
        }
    }

    fun cancelPhotoScan() {
        photoSelectionRevision++
        revision++
        scanJob?.cancel()
        scanJob = null
        _state.update { it.copy(isPhotoScanning = false, photoScanError = null) }
    }

    fun leaveForm() {
        leftForm = true
        cancelPhotoScan()
        videoImport.resetSource()
        importJob?.cancel()
        _state.update { it.copy(scanPhotos = emptyList(), isImporting = false) }
    }

    private fun canChangeScanPhotos(): Boolean {
        val current = _state.value
        return recipeId == null &&
            !current.isSaving &&
            !current.isLoading &&
            !current.isImporting &&
            !saveCompleted &&
            !leftForm
    }

    fun beginScanPhotoSelection(): Long? {
        if (!canChangeScanPhotos() || _state.value.isPhotoScanning) return null
        videoImport.dismiss()
        return ++photoSelectionRevision
    }

    fun addScanPhotos(requestId: Long, photos: List<PickedImage>) {
        if (requestId != photoSelectionRevision || !canChangeScanPhotos() || photos.isEmpty())
            return
        val selected = _state.value.scanPhotos + photos
        val error = recipePhotoValidationError(selected.map { it.bytes })
        if (error != null) {
            photoSelectionRevision++
            _state.update { it.copy(photoSelectionError = photoValidationMessage(error)) }
            return
        }
        updateScanPhotos(selected)
    }

    fun failScanPhotoSelection(
        requestId: Long,
        error: ImageSelectionError = ImageSelectionError.Read,
    ) {
        if (requestId != photoSelectionRevision || !canChangeScanPhotos()) return
        photoSelectionRevision++
        _state.update {
            it.copy(
                photoSelectionError =
                    when (error) {
                        ImageSelectionError.Count -> UiText(Res.string.recipe_scan_count_error)
                        ImageSelectionError.Size -> UiText(Res.string.recipe_scan_size_error)
                        ImageSelectionError.Read -> UiText(Res.string.image_picker_error)
                    }
            )
        }
    }

    fun removeScanPhoto(uploadKey: String) {
        if (!canChangeScanPhotos()) return
        updateScanPhotos(_state.value.scanPhotos.filterNot { it.uploadKey == uploadKey })
    }

    fun clearScanPhotos() {
        if (!canChangeScanPhotos()) return
        updateScanPhotos(emptyList())
    }

    fun moveScanPhoto(uploadKey: String, offset: Int) {
        if (!canChangeScanPhotos() || offset !in listOf(-1, 1)) return
        val photos = _state.value.scanPhotos.toMutableList()
        val index = photos.indexOfFirst { it.uploadKey == uploadKey }
        val target = index + offset
        if (index < 0 || target !in photos.indices) return
        photos.add(target, photos.removeAt(index))
        updateScanPhotos(photos)
    }

    private fun updateScanPhotos(photos: List<PickedImage>) {
        videoImport.dismiss()
        cancelPhotoScan()
        _state.update {
            it.copy(
                scanPhotos = photos,
                photoSelectionError = null,
                photoScanMessage = null,
                photoScanWarnings = emptyList(),
            )
        }
    }

    private fun photoValidationMessage(error: RecipePhotoValidationError): UiText =
        UiText(
            when (error) {
                RecipePhotoValidationError.Count -> Res.string.recipe_scan_count_error
                RecipePhotoValidationError.ImageSize,
                RecipePhotoValidationError.TotalSize -> Res.string.recipe_scan_size_error
                RecipePhotoValidationError.Format -> Res.string.recipe_scan_format_error
                RecipePhotoValidationError.Empty -> Res.string.image_picker_error
            }
        )

    fun scanRecipePhotos(language: String) {
        val current = _state.value
        if (!canChangeScanPhotos() || current.isPhotoScanning) return
        val photos = current.scanPhotos
        val error = recipePhotoValidationError(photos.map { it.bytes })
        if (error != null) {
            _state.update { it.copy(photoSelectionError = photoValidationMessage(error)) }
            return
        }
        videoImport.dismiss()
        cancelPhotoScan()
        val requestRevision = ++revision
        val mayAutoSave = !hasUserEdits
        _state.update {
            it.copy(
                photoSelectionError = null,
                isPhotoScanning = true,
                photoScanError = null,
                photoScanMessage = null,
                photoScanWarnings = emptyList(),
                error = null,
            )
        }
        scanJob =
            scope.launch {
                try {
                    val uploads = photos.map { requireNotNull(EditableImage(picked = it).upload()) }
                    val result = recognizeRecipePhoto(uploads, language).sanitized()
                    if (requestRevision != revision || leftForm) return@launch
                    _state.update {
                        it.copy(isPhotoScanning = false, photoScanWarnings = result.warnings)
                    }
                    when (result.status) {
                        "single" -> {
                            applyPhotoFacts(result)
                            if (mayAutoSave && result.canAutoSave()) save()
                            else
                                _state.update {
                                    it.copy(
                                        photoScanMessage = UiText(Res.string.recipe_scan_review)
                                    )
                                }
                        }
                        "multiple" ->
                            _state.update {
                                it.copy(photoScanMessage = UiText(Res.string.recipe_scan_multiple))
                            }
                        else ->
                            _state.update {
                                it.copy(
                                    photoScanMessage = UiText(Res.string.recipe_scan_unreadable)
                                )
                            }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (requestRevision == revision && !leftForm)
                        _state.update {
                            it.copy(
                                isPhotoScanning = false,
                                photoScanError = UiText(Res.string.recipe_scan_error),
                            )
                        }
                }
            }
    }

    fun retryPhotoScan(language: String) {
        if (_state.value.photoScanError == null) return
        scanRecipePhotos(language)
    }

    private fun applyPhotoFacts(result: RecipePhotoRecognitionResponseDto) {
        val replaced = mutableSetOf<RecipeScanField>()
        fun canReplace(field: RecipeScanField, blank: Boolean): Boolean =
            (blank || field in photoOwnedFields).also { if (it) replaced.add(field) }
        _state.update { current ->
            current.copy(
                name =
                    if (canReplace(RecipeScanField.Name, current.name.isBlank()))
                        result.name.orEmpty()
                    else current.name,
                time =
                    if (canReplace(RecipeScanField.Time, current.time.isBlank()))
                        result.time?.toString().orEmpty()
                    else current.time,
                servings =
                    if (canReplace(RecipeScanField.Servings, current.servings.isBlank()))
                        result.servings?.toString().orEmpty()
                    else current.servings,
                ingredients =
                    if (
                        canReplace(
                            RecipeScanField.Ingredients,
                            current.ingredients.all {
                                it.name.isBlank() && it.qty.isBlank() && it.unit.isBlank()
                            },
                        )
                    ) {
                        result.ingredients
                            .map {
                                EditableIngredient(
                                    sourceLine = it.rawLine,
                                    quantityReview =
                                        if (it.isComplete()) QuantityReview.Optional
                                        else QuantityReview.Required,
                                    name = it.name ?: it.rawLine,
                                    qty = it.qty?.toString().orEmpty(),
                                    unit = it.unit.orEmpty(),
                                )
                            }
                            .ifEmpty { listOf(EditableIngredient()) }
                    } else current.ingredients,
                steps =
                    if (
                        canReplace(
                            RecipeScanField.Steps,
                            current.steps.all { it.text.isBlank() && it.images.isEmpty() },
                        )
                    ) {
                        result.steps.map { EditableStep(it) }.ifEmpty { listOf(EditableStep()) }
                    } else current.steps,
            )
        }
        photoOwnedFields = replaced
    }

    fun acceptUnquantifiedIngredient(index: Int) {
        edit {
            it.copy(
                ingredients =
                    it.ingredients.mapIndexed { i, ingredient ->
                        if (i == index)
                            ingredient.copy(qty = "", quantityReview = QuantityReview.Optional)
                        else ingredient
                    }
            )
        }
    }

    fun reload() {
        videoImport.resetSource()
        cancelPhotoScan()
        importJob?.cancel()
        leftForm = false
        saveCompleted = false
        hasUserEdits = false
        photoOwnedFields = emptySet()
        load()
    }

    fun markSavedHandled() {
        _state.update { it.copy(saved = false) }
    }

    fun markDeletedHandled() {
        _state.update { it.copy(deleted = false) }
    }

    fun delete() {
        val id = recipeId ?: return
        scope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                deleteRecipe(id)
                _state.update { it.copy(isSaving = false, deleted = true) }
            } catch (e: RecipeInUseException) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error =
                            UiText(Res.string.recipe_in_use_body, e.dinnerNames.joinToString(", ")),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.recipe_error_delete, e.message),
                    )
                }
            }
        }
    }

    fun updateName(value: String) = edit { it.copy(name = value) }

    fun updateTime(value: String) = edit { it.copy(time = value.filter(Char::isDigit)) }

    fun updateServings(value: String) = edit { it.copy(servings = value.filter(Char::isDigit)) }

    fun updateRating(value: Int?) = edit { it.copy(rating = value) }

    fun updateImage(image: PickedImage) = edit {
        it.copy(
            image = EditableImage(picked = image),
            imageSourceUrl = null,
            imageOriginalUrl = null,
        )
    }

    fun removeImage() = edit {
        it.copy(image = null, imageSourceUrl = null, imageOriginalUrl = null)
    }

    fun updateWinePairingNotes(value: String) = edit { it.copy(winePairingNotes = value) }

    fun fillWinePairingNotesWithAi(languageCode: String) {
        val id = recipeId ?: return
        scope.launch {
            _state.update { it.copy(isFillingWinePairingNotes = true, error = null) }
            try {
                val notes = enrichWinePairingNotes(id, languageCode)
                _state.update {
                    it.copy(isFillingWinePairingNotes = false, winePairingNotes = notes)
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isFillingWinePairingNotes = false,
                        error = UiText(Res.string.recipe_error_wine_pairing, e.message),
                    )
                }
            }
        }
    }

    internal fun applyVideoDraft(draft: VideoRecipeDraftDto, url: String) {
        edit {
            it.copy(
                name = draft.name,
                time = draft.time?.toString().orEmpty(),
                servings = draft.servings?.toString().orEmpty(),
                sourceUrl = url.ifBlank { null },
                ingredients =
                    draft.ingredients
                        .mapIndexed { index, i ->
                            EditableIngredient(
                                qty = i.qty?.toString()?.removeSuffix(".0").orEmpty(),
                                unit = i.unit,
                                name = i.name,
                                quantityReview =
                                    if (i.qty == null) QuantityReview.Required
                                    else QuantityReview.Measured,
                                sourceLine =
                                    if (i.qty == null) draft.ingredientSourceLine(index) else null,
                            )
                        }
                        .ifEmpty { listOf(EditableIngredient()) },
                steps =
                    draft.steps
                        .map { step -> EditableStep(step) }
                        .ifEmpty { listOf(EditableStep()) },
                image = null,
                imageSourceUrl = null,
                imageOriginalUrl = null,
                validationErrors = emptyMap(),
                error = null,
            )
        }
    }

    private fun VideoRecipeDraftDto.ingredientSourceLine(index: Int): String? {
        val field = "ingredients.$index"
        return listOf(field, "$field.qty", "$field.name").firstNotNullOfOrNull { key ->
            evidence.firstOrNull { it.field == key }?.quote
        }
    }

    fun updateImportUrl(value: String) = edit {
        if (value.trim() != it.importUrl.trim()) {
            val draft = videoImport.state.value
            videoImport.resetSource()
            if (!VideoImportRepository.isVideoUrl(it.importUrl) && draft.showText && !draft.review)
                videoImport.text(draft.pastedText)
        }
        it.copy(importUrl = value, error = null)
    }

    internal fun importSharedRecipe(share: SharedRecipe, language: String) {
        videoImport.language = language
        updateImportUrl(share.url)
        if (share.text.isNotBlank()) videoImport.text(share.text)
        importVideo(share.video, sharedLink = share.readLink)
    }

    internal fun importVideo(video: LocalVideo? = null, sharedLink: Boolean = false) {
        if (
            !canChangeScanPhotos() || _state.value.isPhotoScanning || videoImport.state.value.busy
        ) {
            video?.close()
            return
        }
        cancelPhotoScan()
        importJob?.cancel()
        videoImport.start(_state.value.importUrl.trim(), video, sharedLink)
    }

    fun importFromUrl() {
        val url = _state.value.importUrl.trim()
        if (
            (url.isBlank() &&
                videoImport.state.value.pastedText.isBlank() &&
                !videoImport.state.value.hasVideoEvidence) ||
                _state.value.isImporting ||
                videoImport.state.value.busy ||
                _state.value.isPhotoScanning ||
                _state.value.isSaving ||
                saveCompleted ||
                leftForm
        )
            return
        cancelPhotoScan()
        if (url.isBlank() || VideoImportRepository.isVideoUrl(url)) {
            importVideo()
            return
        }
        videoImport.dismiss()
        val requestRevision = ++revision
        hasUserEdits = true
        _state.update { it.copy(isImporting = true) }
        importJob =
            scope.launch {
                _state.update {
                    it.copy(isImporting = true, error = null, validationErrors = emptyMap())
                }
                try {
                    val recipe = importRecipe(url)
                    if (requestRevision != revision || leftForm) return@launch
                    photoOwnedFields = emptySet()
                    _state.update {
                        it.copy(
                            name = recipe.name,
                            time = recipe.time.toString(),
                            servings = recipe.servings.toString(),
                            rating = recipe.rating,
                            sourceUrl = recipe.sourceUrl,
                            imageSourceUrl = recipe.imageSourceUrl,
                            imageOriginalUrl = recipe.imageOriginalUrl,
                            image =
                                recipe.importedCover?.let { cover ->
                                    EditableImage(candidate = cover)
                                },
                            ingredients =
                                recipe.ingredients
                                    .map { ingredient ->
                                        EditableIngredient(
                                            ingredientId = ingredient.ingredientId,
                                            qty =
                                                ingredient.qty
                                                    .takeIf { qty -> qty > 0.0 }
                                                    ?.toString()
                                                    ?.trimEnd('0')
                                                    ?.trimEnd('.')
                                                    .orEmpty(),
                                            unit = ingredient.unit,
                                            name = ingredient.name,
                                        )
                                    }
                                    .ifEmpty { listOf(EditableIngredient()) },
                            steps =
                                recipe.steps
                                    .map { step -> EditableStep(text = step.text) }
                                    .ifEmpty { listOf(EditableStep()) },
                            isImporting = false,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (requestRevision != revision || leftForm) return@launch
                    _state.update {
                        it.copy(
                            isImporting = false,
                            error = UiText(Res.string.recipe_error_import, e.message),
                        )
                    }
                }
            }
    }

    fun updateIngredient(index: Int, ingredient: EditableIngredient) {
        edit {
            it.copy(
                ingredients =
                    it.ingredients.mapIndexed { i, current ->
                        if (i == index)
                            ingredient.copy(
                                sourceLine = current.sourceLine,
                                quantityReview =
                                    when {
                                        current.quantityReview == QuantityReview.Optional ->
                                            QuantityReview.Optional
                                        ingredient.qty.toDoubleOrNull()?.let {
                                            it.isFinite() && it > 0
                                        } == true -> QuantityReview.Measured
                                        else -> QuantityReview.Required
                                    },
                            )
                        else current
                    }
            )
        }
    }

    fun addIngredient() = edit { it.copy(ingredients = it.ingredients + EditableIngredient()) }

    fun removeIngredient(index: Int) {
        edit {
            val updated = it.ingredients.filterIndexed { i, _ -> i != index }
            it.copy(ingredients = updated.ifEmpty { listOf(EditableIngredient()) })
        }
    }

    fun updateStep(index: Int, value: String) {
        edit {
            it.copy(
                steps =
                    it.steps.mapIndexed { i, current ->
                        if (i == index) current.copy(text = value) else current
                    }
            )
        }
    }

    fun addStep() = edit { it.copy(steps = it.steps + EditableStep()) }

    fun removeStep(index: Int) {
        edit {
            val updated = it.steps.filterIndexed { i, _ -> i != index }
            it.copy(steps = updated.ifEmpty { listOf(EditableStep()) })
        }
    }

    fun addStepImage(index: Int, image: PickedImage) {
        edit {
            it.copy(
                steps =
                    it.steps.mapIndexed { i, step ->
                        if (i == index)
                            step.copy(images = step.images + EditableImage(picked = image))
                        else step
                    }
            )
        }
    }

    fun removeStepImage(stepIndex: Int, imageIndex: Int) {
        edit {
            it.copy(
                steps =
                    it.steps.mapIndexed { i, step ->
                        if (i == stepIndex) {
                            step.copy(
                                images = step.images.filterIndexed { idx, _ -> idx != imageIndex }
                            )
                        } else {
                            step
                        }
                    }
            )
        }
    }

    fun save() {
        val current = _state.value
        if (
            current.isSaving ||
                videoImport.state.value.busy ||
                current.isLoading ||
                current.isPhotoScanning ||
                current.isImporting ||
                saveCompleted ||
                leftForm
        )
            return
        val errors = validate(current)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(validationErrors = errors) }
            return
        }

        _state.update { it.copy(isSaving = true, error = null, validationErrors = emptyMap()) }
        scope.launch {
            try {
                val dto =
                    RecipeMutationDto(
                        id = recipeId.orEmpty(),
                        name = current.name.trim(),
                        time = current.time.toIntOrNull() ?: 0,
                        servings = current.servings.toInt(),
                        rating = current.rating,
                        image = current.image?.ref(),
                        winePairingNotes = current.winePairingNotes,
                        sourceUrl = current.sourceUrl,
                        imageSourceUrl = current.imageSourceUrl,
                        imageOriginalUrl = current.imageOriginalUrl,
                        ingredients =
                            current.ingredients
                                .filter { it.name.isNotBlank() }
                                .map {
                                    RecipeIngredientDto(
                                        ingredientId = it.ingredientId,
                                        qty = it.qty.toDoubleOrNull() ?: 0.0,
                                        unit = it.unit.trim(),
                                        name = it.name.trim(),
                                    )
                                },
                        steps =
                            current.steps
                                .filter { it.text.isNotBlank() }
                                .map { step ->
                                    RecipeStepMutationDto(
                                        text = step.text.trim(),
                                        images = step.images.mapNotNull { it.ref() },
                                    )
                                },
                    )
                val uploads =
                    listOfNotNull(current.image?.upload()) +
                        current.steps.flatMap { step -> step.images.mapNotNull { it.upload() } }
                if (recipeId == null) createRecipe(dto, uploads)
                else updateRecipe(recipeId, dto, uploads)
                saveCompleted = true
                _state.update { it.copy(isSaving = false, saved = true, scanPhotos = emptyList()) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.recipe_error_save, e.message),
                    )
                }
            }
        }
    }

    private fun load() {
        if (recipeId == null) {
            _state.value = RecipeFormState()
            return
        }
        scope.launch {
            _state.update { it.copy(isLoading = true, saved = false, error = null) }
            try {
                val recipe = getRecipeDetail(recipeId)
                _state.update {
                    it.copy(
                        name = recipe.name,
                        time = recipe.time.toString(),
                        servings = recipe.servings.toString(),
                        image = recipe.image?.let { image -> EditableImage(existing = image) },
                        winePairingNotes = recipe.winePairingNotes,
                        sourceUrl = recipe.sourceUrl,
                        imageSourceUrl = recipe.imageSourceUrl,
                        imageOriginalUrl = recipe.imageOriginalUrl,
                        ingredients =
                            recipe.ingredients.map { ingredient ->
                                EditableIngredient(
                                    ingredientId = ingredient.ingredientId,
                                    qty = ingredient.qty.toString().trimEnd('0').trimEnd('.'),
                                    unit = ingredient.unit,
                                    name = ingredient.name,
                                )
                            },
                        steps =
                            recipe.steps
                                .map { step ->
                                    EditableStep(
                                        text = step.text,
                                        images =
                                            step.images.map { image ->
                                                EditableImage(existing = image)
                                            },
                                    )
                                }
                                .ifEmpty { listOf(EditableStep()) },
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.recipe_error_load_one, e.message),
                    )
                }
            }
        }
    }

    private fun validate(state: RecipeFormState): Map<String, UiText> {
        val errors = mutableMapOf<String, UiText>()
        if (state.name.isBlank()) errors["name"] = UiText(Res.string.validation_name_required)
        if (state.time.toIntOrNull()?.let { it >= 0 } != true)
            errors["time"] = UiText(Res.string.validation_enter_minutes)
        if ((state.servings.toIntOrNull() ?: 0) <= 0)
            errors["servings"] = UiText(Res.string.validation_enter_servings)
        if (state.ingredients.none { it.name.isNotBlank() })
            errors["ingredients"] = UiText(Res.string.validation_add_ingredient)
        if (
            state.ingredients.any {
                it.quantityNeedsReview ||
                    (it.qty.isNotBlank() &&
                        it.qty.toDoubleOrNull()?.let { q -> q.isFinite() && q > 0 } != true)
            }
        )
            errors["ingredients"] = UiText(Res.string.recipe_scan_quantity_review)
        if (state.steps.none { it.text.isNotBlank() })
            errors["steps"] = UiText(Res.string.validation_add_step)
        return errors
    }
}
