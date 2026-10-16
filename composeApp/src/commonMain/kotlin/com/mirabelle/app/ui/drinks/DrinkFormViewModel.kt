package com.mirabelle.app.ui.drinks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.app.images.EditableImage
import com.mirabelle.app.images.PickedImage
import com.mirabelle.shared.dto.DrinkEnrichmentRequestDto
import com.mirabelle.shared.dto.DrinkEnrichmentResponseDto
import com.mirabelle.shared.dto.DrinkMutationDto
import com.mirabelle.shared.dto.DrinkPhotoRecognitionCandidateDto
import com.mirabelle.shared.usecase.CreateDrinkUseCase
import com.mirabelle.shared.usecase.DeleteDrinkUseCase
import com.mirabelle.shared.usecase.DrinkPhotoRecognitionDecisionType
import com.mirabelle.shared.usecase.EnrichDrinkUseCase
import com.mirabelle.shared.usecase.GetDrinkDetailUseCase
import com.mirabelle.shared.usecase.RecognizeDrinkPhotoUseCase
import com.mirabelle.shared.usecase.UpdateDrinkUseCase
import com.mirabelle.shared.usecase.decideDrinkPhotoRecognition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.drink_enrich_error
import mirabelle.composeapp.generated.resources.drink_enrich_validation
import mirabelle.composeapp.generated.resources.drink_error_delete
import mirabelle.composeapp.generated.resources.drink_error_load_one
import mirabelle.composeapp.generated.resources.drink_error_save
import mirabelle.composeapp.generated.resources.drink_scan_abv_required
import mirabelle.composeapp.generated.resources.drink_scan_bytes_required
import mirabelle.composeapp.generated.resources.drink_scan_error
import mirabelle.composeapp.generated.resources.drink_scan_no_match
import mirabelle.composeapp.generated.resources.validation_name_required_short

data class DrinkFormState(
    val name: String = "",
    val producer: String = "",
    val category: String = "whiskey",
    val origin: String = "",
    val abv: String = "",
    val rating: Int? = null,
    val pairings: String = "",
    val notes: String = "",
    val image: EditableImage? = null,
    val isPhotoScanning: Boolean = false,
    val photoScanCandidates: List<DrinkPhotoRecognitionCandidateDto> = emptyList(),
    val photoScanError: UiText? = null,
    val photoScanMessage: UiText? = null,
    val photoScanWarnings: List<String> = emptyList(),
    val scanNeedsAbv: Boolean = false,
    val isEnriching: Boolean = false,
    val enrichment: DrinkEnrichmentResponseDto? = null,
    val enrichmentError: UiText? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val errors: Map<String, UiText> = emptyMap(),
    val error: UiText? = null,
)

class DrinkFormViewModel(
    private val drinkId: String?,
    private val getDrinkDetail: GetDrinkDetailUseCase,
    private val createDrink: CreateDrinkUseCase,
    private val updateDrink: UpdateDrinkUseCase,
    private val deleteDrink: DeleteDrinkUseCase,
    private val enrichDrink: EnrichDrinkUseCase,
    private val recognizeDrinkPhoto: RecognizeDrinkPhotoUseCase,
    private val scopeOverride: CoroutineScope? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(DrinkFormState(isLoading = drinkId != null))
    val state: StateFlow<DrinkFormState> = _state.asStateFlow()

    private val scope
        get() = scopeOverride ?: viewModelScope

    private var scanJob: Job? = null
    private var enrichmentJob: Job? = null
    private var revision = 0L

    init {
        load()
    }

    fun reload() = load()

    fun markSavedHandled() {
        _state.update { it.copy(saved = false) }
    }

    fun markDeletedHandled() {
        _state.update { it.copy(deleted = false) }
    }

    fun update(transform: DrinkFormState.() -> DrinkFormState) {
        if (_state.value.isSaving || _state.value.saved) return
        cancelPhotoScan()
        cancelEnrichment()
        _state.update { it.transform().copy(errors = it.errors - "form") }
    }

    private fun cancelEnrichment() {
        revision++
        enrichmentJob?.cancel()
        enrichmentJob = null
        _state.update { it.copy(isEnriching = false, enrichment = null, enrichmentError = null) }
    }

    fun dismissEnrichment() = cancelEnrichment()

    fun enrichWithAi(language: String) {
        val current = _state.value
        if (
            current.isEnriching ||
                current.isPhotoScanning ||
                current.isLoading ||
                current.isSaving ||
                current.saved
        )
            return
        val request =
            DrinkEnrichmentRequestDto(
                current.name.trim(),
                current.producer.trim(),
                current.category,
                current.origin.trim(),
                current.abv.trim(),
                current.pairings.trim(),
                current.notes.trim(),
                language,
            )
        if (!request.isValid()) {
            _state.update { it.copy(enrichmentError = UiText(Res.string.drink_enrich_validation)) }
            return
        }
        val requestRevision = ++revision
        _state.update { it.copy(isEnriching = true, enrichment = null, enrichmentError = null) }
        enrichmentJob =
            scope.launch {
                try {
                    val suggestion = enrichDrink(request)
                    if (revision == requestRevision)
                        _state.update { it.copy(isEnriching = false, enrichment = suggestion) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (revision == requestRevision)
                        _state.update {
                            it.copy(
                                isEnriching = false,
                                enrichmentError = UiText(Res.string.drink_enrich_error),
                            )
                        }
                }
            }
    }

    fun applyEnrichment() {
        val suggestion = _state.value.enrichment?.sanitized() ?: return
        _state.update {
            it.copy(
                name = suggestion.name ?: it.name,
                producer = suggestion.producer ?: it.producer,
                category = suggestion.category ?: it.category,
                origin = suggestion.origin ?: it.origin,
                abv = suggestion.abv?.formatAbv() ?: it.abv,
                pairings = suggestion.pairings ?: it.pairings,
                notes = suggestion.notes ?: it.notes,
                enrichment = null,
                enrichmentError = null,
                errors = emptyMap(),
            )
        }
        revision++
    }

    fun updateImage(image: PickedImage) = update { copy(image = EditableImage(picked = image)) }

    fun removeImage() = update { copy(image = null) }

    fun cancelPhotoScan() {
        revision++
        scanJob?.cancel()
        scanJob = null
        _state.update {
            it.copy(
                isPhotoScanning = false,
                photoScanCandidates = emptyList(),
                photoScanError = null,
                photoScanMessage = null,
                photoScanWarnings = emptyList(),
            )
        }
    }

    fun scanBottlePhoto(image: PickedImage, language: String) {
        val current = _state.value
        if (
            drinkId != null ||
                current.isPhotoScanning ||
                current.isSaving ||
                current.isLoading ||
                current.saved
        )
            return
        cancelPhotoScan()
        cancelEnrichment()
        val editable = EditableImage(picked = image)
        val upload = editable.upload()
        _state.update { it.copy(image = editable, scanNeedsAbv = true) }
        if (upload?.bytes == null) {
            _state.update { it.copy(photoScanError = UiText(Res.string.drink_scan_bytes_required)) }
            return
        }
        val requestRevision = ++revision
        _state.update { it.copy(isPhotoScanning = true, error = null) }
        scanJob =
            scope.launch {
                try {
                    val response = recognizeDrinkPhoto(upload, language).sanitized()
                    if (revision != requestRevision) return@launch
                    val decision = decideDrinkPhotoRecognition(response)
                    _state.update {
                        it.copy(isPhotoScanning = false, photoScanWarnings = response.warnings)
                    }
                    when (decision.type) {
                        DrinkPhotoRecognitionDecisionType.AutoSave -> {
                            val candidate = requireNotNull(decision.candidate)
                            prefillPhotoFacts(candidate)
                            save()
                        }
                        DrinkPhotoRecognitionDecisionType.ShowCandidates ->
                            _state.update { it.copy(photoScanCandidates = decision.candidates) }
                        DrinkPhotoRecognitionDecisionType.Prefill -> {
                            prefillPhotoFacts(decision.extracted)
                            _state.update {
                                it.copy(photoScanMessage = UiText(Res.string.drink_scan_no_match))
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (revision == requestRevision)
                        _state.update {
                            it.copy(
                                isPhotoScanning = false,
                                photoScanError = UiText(Res.string.drink_scan_error),
                            )
                        }
                }
            }
    }

    fun retryPhotoScan(language: String) {
        _state.value.image?.picked?.let { scanBottlePhoto(it, language) }
    }

    fun addPhotoCandidate(candidate: DrinkPhotoRecognitionCandidateDto) {
        val current = _state.value
        if (
            current.isSaving ||
                current.saved ||
                candidate !in current.photoScanCandidates ||
                !candidate.isUsableForSave()
        )
            return
        prefillPhotoFacts(candidate)
        save()
    }

    private fun prefillPhotoFacts(candidate: DrinkPhotoRecognitionCandidateDto?) {
        val facts = candidate?.sanitized()
        _state.update {
            it.copy(
                name = facts?.name ?: it.name,
                producer = facts?.producer ?: it.producer,
                category = facts?.category ?: it.category,
                origin = facts?.origin ?: it.origin,
                abv = facts?.abv?.formatAbv() ?: it.abv,
                pairings = facts?.pairings ?: it.pairings,
                notes = facts?.notes ?: it.notes,
                photoScanCandidates = emptyList(),
                photoScanWarnings = (it.photoScanWarnings + facts?.warnings.orEmpty()).distinct(),
                scanNeedsAbv = true,
            )
        }
    }

    fun save() {
        val current = _state.value
        if (current.isSaving || current.isLoading || current.isPhotoScanning || current.saved)
            return
        val errors = validate(current)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        cancelEnrichment()
        val abv = current.abv.trim().toDoubleOrNull() ?: 0.0
        val dto =
            DrinkMutationDto(
                id = drinkId.orEmpty(),
                name = current.name.trim(),
                producer = current.producer.trim(),
                category = current.category,
                origin = current.origin.trim(),
                abv = abv,
                rating = current.rating,
                pairings = current.pairings.trim(),
                notes = current.notes.trim(),
                image = current.image?.ref(),
            )
        val uploads = listOfNotNull(current.image?.upload())

        _state.update {
            it.copy(
                isSaving = true,
                errors = emptyMap(),
                error = null,
                photoScanCandidates = emptyList(),
            )
        }
        scope.launch {
            try {
                if (drinkId == null) createDrink(dto, uploads)
                else updateDrink(drinkId, dto, uploads)
                _state.update { it.copy(isSaving = false, saved = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.drink_error_save, e.message),
                    )
                }
            }
        }
    }

    fun delete() {
        val id = drinkId ?: return
        if (_state.value.isSaving) return
        cancelEnrichment()
        scope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                deleteDrink(id)
                _state.update { it.copy(isSaving = false, deleted = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.drink_error_delete, e.message),
                    )
                }
            }
        }
    }

    private fun load() {
        cancelPhotoScan()
        cancelEnrichment()
        if (drinkId == null) {
            _state.value = DrinkFormState()
            return
        }
        scope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val drink = getDrinkDetail(drinkId)
                _state.update {
                    it.copy(
                        name = drink.name,
                        producer = drink.producer,
                        category = drink.category,
                        origin = drink.origin,
                        abv = drink.abv.takeIf { value -> value > 0.0 }?.formatAbv().orEmpty(),
                        rating = drink.rating,
                        pairings = drink.pairings,
                        notes = drink.notes,
                        image = drink.image?.let { image -> EditableImage(existing = image) },
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.drink_error_load_one, e.message),
                    )
                }
            }
        }
    }

    private fun validate(state: DrinkFormState): Map<String, UiText> = buildMap {
        if (
            (state.scanNeedsAbv || state.abv.isNotBlank()) &&
                state.abv.toDoubleOrNull()?.let { it.isFinite() && it in 0.0..100.0 } != true
        )
            put("form", UiText(Res.string.drink_scan_abv_required))
        if (state.name.isBlank()) put("name", UiText(Res.string.validation_name_required_short))
    }
}

private fun Double.formatAbv(): String =
    if (this % 1.0 == 0.0) toInt().toString() else toString().trimEnd('0').trimEnd('.')
