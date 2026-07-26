package com.mirabelle.app.ui.wine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.app.images.EditableImage
import com.mirabelle.app.images.PickedImage
import com.mirabelle.shared.dto.OrganolepticDto
import com.mirabelle.shared.dto.WineEnrichmentRequestDto
import com.mirabelle.shared.dto.WineEnrichmentResponseDto
import com.mirabelle.shared.dto.WineMutationDto
import com.mirabelle.shared.dto.WinePhotoRecognitionCandidateDto
import com.mirabelle.shared.repository.WineInUseException
import com.mirabelle.shared.usecase.CreateWineUseCase
import com.mirabelle.shared.usecase.DeleteWineUseCase
import com.mirabelle.shared.usecase.EnrichWineUseCase
import com.mirabelle.shared.usecase.GetWineDetailUseCase
import com.mirabelle.shared.usecase.RecognizeWinePhotoUseCase
import com.mirabelle.shared.usecase.UpdateWineUseCase
import com.mirabelle.shared.usecase.WinePhotoRecognitionDecisionType
import com.mirabelle.shared.usecase.decideWinePhotoRecognition
import com.mirabelle.shared.usecase.isSupportedWineType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.validation_color_hex
import mirabelle.composeapp.generated.resources.validation_country_required
import mirabelle.composeapp.generated.resources.validation_name_required_short
import mirabelle.composeapp.generated.resources.validation_producer_required
import mirabelle.composeapp.generated.resources.wine_enrich_validation
import mirabelle.composeapp.generated.resources.wine_error_delete
import mirabelle.composeapp.generated.resources.wine_error_enrich
import mirabelle.composeapp.generated.resources.wine_error_enrich_json
import mirabelle.composeapp.generated.resources.wine_error_load_one
import mirabelle.composeapp.generated.resources.wine_error_save
import mirabelle.composeapp.generated.resources.wine_in_use_body
import mirabelle.composeapp.generated.resources.wine_photo_scan_bytes_required
import mirabelle.composeapp.generated.resources.wine_photo_scan_error
import mirabelle.composeapp.generated.resources.wine_photo_scan_no_match

data class WineFormState(
    val name: String = "",
    val producer: String = "",
    val region: String = "",
    val country: String = "",
    val type: String = "red",
    val vintage: String = "",
    val rating: Int? = null,
    val color: String = "#7a1818",
    val acidity: Int = 0,
    val tannin: Int = 0,
    val body: Int = 0,
    val fruit: Int = 0,
    val finish: Int = 0,
    val nose: String = "",
    val palate: String = "",
    val pairings: String = "",
    val notes: String = "",
    val image: EditableImage? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isEnriching: Boolean = false,
    val isPhotoScanning: Boolean = false,
    val photoScanCandidates: List<WinePhotoRecognitionCandidateDto> = emptyList(),
    val photoScanError: UiText? = null,
    val photoScanMessage: UiText? = null,
    val enrichmentPreview: WineEnrichmentResponseDto? = null,
    val enrichmentError: UiText? = null,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val errors: Map<String, UiText> = emptyMap(),
    val error: UiText? = null,
)

class WineFormViewModel(
    private val wineId: String?,
    private val getWineDetail: GetWineDetailUseCase,
    private val createWine: CreateWineUseCase,
    private val updateWine: UpdateWineUseCase,
    private val deleteWine: DeleteWineUseCase,
    private val enrichWine: EnrichWineUseCase,
    private val recognizeWinePhoto: RecognizeWinePhotoUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(WineFormState(isLoading = wineId != null))
    val state: StateFlow<WineFormState> = _state.asStateFlow()
    private val json = Json {
        prettyPrint = true
        isLenient = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    init {
        load()
    }

    fun reload() {
        load()
    }

    fun markSavedHandled() {
        _state.update { it.copy(saved = false) }
    }

    fun markDeletedHandled() {
        _state.update { it.copy(deleted = false) }
    }

    fun delete() {
        val id = wineId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                deleteWine(id)
                _state.update { it.copy(isSaving = false, deleted = true) }
            } catch (e: WineInUseException) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error =
                            UiText(Res.string.wine_in_use_body, e.dinnerNames.joinToString(", ")),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.wine_error_delete, e.message),
                    )
                }
            }
        }
    }

    fun update(transform: WineFormState.() -> WineFormState) = _state.update { it.transform() }

    fun updateImage(image: PickedImage) =
        _state.update { it.copy(image = EditableImage(picked = image)) }

    fun removeImage() = _state.update { it.copy(image = null) }

    fun scanBottlePhoto(image: PickedImage, languageCode: String = "en") {
        if (wineId != null) {
            updateImage(image)
            return
        }

        val editableImage = EditableImage(picked = image)
        val upload = editableImage.upload()
        if (upload?.bytes == null) {
            _state.update {
                it.copy(
                    image = editableImage,
                    photoScanError = UiText(Res.string.wine_photo_scan_bytes_required),
                    photoScanMessage = null,
                    photoScanCandidates = emptyList(),
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    image = editableImage,
                    isPhotoScanning = true,
                    photoScanCandidates = emptyList(),
                    photoScanError = null,
                    photoScanMessage = null,
                    errors = emptyMap(),
                    error = null,
                )
            }
            try {
                val response = recognizeWinePhoto(upload, languageCode)
                val decision = decideWinePhotoRecognition(response)
                when (decision.type) {
                    WinePhotoRecognitionDecisionType.AutoSave -> {
                        val candidate = decision.candidate
                        if (candidate == null) {
                            prefillPhotoFacts(response.extracted)
                        } else {
                            _state.update { it.copy(isPhotoScanning = false, isSaving = true) }
                            createRecognizedWine(candidate, editableImage)
                        }
                    }
                    WinePhotoRecognitionDecisionType.ShowCandidates -> {
                        _state.update {
                            it.copy(
                                isPhotoScanning = false,
                                photoScanCandidates = decision.candidates,
                            )
                        }
                    }
                    WinePhotoRecognitionDecisionType.Prefill -> {
                        prefillPhotoFacts(decision.extracted)
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isPhotoScanning = false,
                        isSaving = false,
                        photoScanError = UiText(Res.string.wine_photo_scan_error, e.message),
                    )
                }
            }
        }
    }

    fun dismissPhotoScanError() {
        _state.update { it.copy(photoScanError = null) }
    }

    fun dismissPhotoScanMessage() {
        _state.update { it.copy(photoScanMessage = null) }
    }

    fun dismissPhotoCandidates() {
        _state.update { it.copy(photoScanCandidates = emptyList()) }
    }

    fun addPhotoCandidate(candidate: WinePhotoRecognitionCandidateDto) {
        val image = _state.value.image
        if (image?.upload()?.bytes == null) {
            _state.update {
                it.copy(
                    photoScanCandidates = emptyList(),
                    photoScanError = UiText(Res.string.wine_photo_scan_bytes_required),
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    isSaving = true,
                    photoScanCandidates = emptyList(),
                    photoScanError = null,
                    photoScanMessage = null,
                    errors = emptyMap(),
                    error = null,
                )
            }
            try {
                createRecognizedWine(candidate, image)
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        photoScanError = UiText(Res.string.wine_photo_scan_error, e.message),
                    )
                }
            }
        }
    }

    fun enrich(languageCode: String = "en") {
        val current = _state.value
        if (current.name.isBlank() && current.producer.isBlank()) {
            _state.update { it.copy(enrichmentError = UiText(Res.string.wine_enrich_validation)) }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(isEnriching = true, enrichmentError = null, enrichmentPreview = null)
            }
            try {
                val enriched =
                    enrichWine(
                        WineEnrichmentRequestDto(
                            language = languageCode,
                            name = current.name.trim(),
                            producer = current.producer.trim(),
                            region = current.region.trim(),
                            country = current.country.trim(),
                            type = current.type,
                            vintage = current.vintage.trim(),
                            nose = current.nose.trim(),
                            palate = current.palate.trim(),
                            pairings = current.pairings.trim(),
                            notes = current.notes.trim(),
                        )
                    )
                _state.update { it.copy(isEnriching = false, enrichmentPreview = enriched) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isEnriching = false,
                        enrichmentError = UiText(Res.string.wine_error_enrich, e.message),
                    )
                }
            }
        }
    }

    fun dismissEnrichmentPreview() {
        _state.update { it.copy(enrichmentPreview = null) }
    }

    fun applyEnrichment(suggestion: WineEnrichmentResponseDto) {
        _state.update { current ->
            val suggestedType = suggestion.type?.takeIf { it in validWineTypes }
            val typeChanged = suggestedType != null && suggestedType != current.type
            current.copy(
                name = suggestion.name ?: current.name,
                producer = suggestion.producer ?: current.producer,
                region = suggestion.region ?: current.region,
                country = suggestion.country ?: current.country,
                type = suggestedType ?: current.type,
                vintage = suggestion.vintage ?: current.vintage,
                color =
                    if (typeChanged) defaultColorForType(suggestedType.orEmpty())
                    else current.color,
                acidity = suggestion.organo?.acidity ?: current.acidity,
                tannin = suggestion.organo?.tannin ?: current.tannin,
                body = suggestion.organo?.body ?: current.body,
                fruit = suggestion.organo?.fruit ?: current.fruit,
                finish = suggestion.organo?.finish ?: current.finish,
                nose = suggestion.nose ?: current.nose,
                palate = suggestion.palate ?: current.palate,
                pairings = suggestion.pairings ?: current.pairings,
                notes = suggestion.notes ?: current.notes,
                enrichmentPreview = null,
                enrichmentError = null,
            )
        }
    }

    fun manualAiRequestJson(languageCode: String = "en"): String {
        val current = _state.value
        val request =
            WineEnrichmentRequestDto(
                language = languageCode,
                name = current.name.trim(),
                producer = current.producer.trim(),
                region = current.region.trim(),
                country = current.country.trim(),
                type = current.type,
                vintage = current.vintage.trim(),
                nose = current.nose.trim(),
                palate = current.palate.trim(),
                pairings = current.pairings.trim(),
                notes = current.notes.trim(),
            )
        return json.encodeToString(request)
    }

    fun importManualAiJson(rawJson: String): Boolean {
        val payload = rawJson.extractJsonObject()
        val suggestion =
            runCatching { json.decodeFromString<WineEnrichmentResponseDto>(payload) }.getOrNull()
        if (suggestion == null) {
            _state.update { it.copy(enrichmentError = UiText(Res.string.wine_error_enrich_json)) }
            return false
        }
        _state.update { it.copy(enrichmentPreview = suggestion, enrichmentError = null) }
        return true
    }

    fun save() {
        val current = _state.value
        val errors = validate(current)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, errors = emptyMap(), error = null) }
            try {
                val dto =
                    WineMutationDto(
                        id = wineId.orEmpty(),
                        name = current.name.trim(),
                        producer = current.producer.trim(),
                        region = current.region.trim(),
                        country = current.country.trim(),
                        type = current.type,
                        vintage = current.vintage.trim(),
                        rating = current.rating,
                        color = current.color.trim(),
                        organo =
                            OrganolepticDto(
                                acidity = current.acidity,
                                tannin = current.tannin,
                                body = current.body,
                                fruit = current.fruit,
                                finish = current.finish,
                            ),
                        nose = current.nose.trim(),
                        palate = current.palate.trim(),
                        pairings = current.pairings.trim(),
                        notes = current.notes.trim(),
                        image = current.image?.ref(),
                    )
                val uploads = listOfNotNull(current.image?.upload())
                if (wineId == null) createWine(dto, uploads) else updateWine(wineId, dto, uploads)
                _state.update { it.copy(isSaving = false, saved = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(isSaving = false, error = UiText(Res.string.wine_error_save, e.message))
                }
            }
        }
    }

    private suspend fun createRecognizedWine(
        candidate: WinePhotoRecognitionCandidateDto,
        image: EditableImage,
    ) {
        val dto =
            candidate.toMutationDto(image)
                ?: throw IllegalArgumentException(
                    "The selected candidate is missing required fields."
                )
        createWine(dto, listOfNotNull(image.upload()))
        _state.update {
            it.copy(
                isPhotoScanning = false,
                isSaving = false,
                saved = true,
                photoScanCandidates = emptyList(),
                photoScanError = null,
                photoScanMessage = null,
            )
        }
    }

    private fun prefillPhotoFacts(candidate: WinePhotoRecognitionCandidateDto?) {
        _state.update { current ->
            if (candidate == null) {
                current.copy(
                    isPhotoScanning = false,
                    photoScanMessage = UiText(Res.string.wine_photo_scan_no_match),
                )
            } else {
                current
                    .withPhotoFacts(candidate)
                    .copy(
                        isPhotoScanning = false,
                        photoScanMessage = UiText(Res.string.wine_photo_scan_no_match),
                    )
            }
        }
    }

    private fun load() {
        val id =
            wineId
                ?: run {
                    _state.value = WineFormState()
                    return
                }
        viewModelScope.launch {
            try {
                val wine = getWineDetail(id)
                _state.update {
                    it.copy(
                        name = wine.name,
                        producer = wine.producer,
                        region = wine.region,
                        country = wine.country,
                        type = wine.type,
                        vintage = wine.vintage,
                        rating = wine.rating,
                        color = wine.color,
                        acidity = wine.organo.acidity,
                        tannin = wine.organo.tannin,
                        body = wine.organo.body,
                        fruit = wine.organo.fruit,
                        finish = wine.organo.finish,
                        nose = wine.nose,
                        palate = wine.palate,
                        pairings = wine.pairings,
                        notes = wine.notes,
                        image = wine.image?.let { image -> EditableImage(existing = image) },
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.wine_error_load_one, e.message),
                    )
                }
            }
        }
    }

    private fun WinePhotoRecognitionCandidateDto.toMutationDto(
        image: EditableImage
    ): WineMutationDto? {
        val resolvedName = name?.trim().orEmpty()
        val resolvedProducer = producer?.trim().orEmpty()
        val resolvedCountry = country?.trim().orEmpty()
        val resolvedType = type?.trim()?.lowercase()?.takeIf { it.isSupportedWineType() }.orEmpty()
        if (resolvedName.isBlank() || resolvedProducer.isBlank() || resolvedCountry.isBlank()) {
            return null
        }
        if (resolvedType.isBlank()) return null

        return WineMutationDto(
            name = resolvedName,
            producer = resolvedProducer,
            region = region?.trim().orEmpty(),
            country = resolvedCountry,
            type = resolvedType,
            vintage = vintage?.trim().orEmpty(),
            rating = null,
            color = defaultColorForType(resolvedType),
            organo =
                OrganolepticDto(
                    acidity = organo?.acidity ?: 0,
                    tannin = organo?.tannin ?: 0,
                    body = organo?.body ?: 0,
                    fruit = organo?.fruit ?: 0,
                    finish = organo?.finish ?: 0,
                ),
            nose = nose?.trim().orEmpty(),
            palate = palate?.trim().orEmpty(),
            pairings = pairings?.trim().orEmpty(),
            notes = notes?.trim().orEmpty(),
            image = image.ref(),
        )
    }

    private fun WineFormState.withPhotoFacts(
        candidate: WinePhotoRecognitionCandidateDto
    ): WineFormState {
        val suggestedType = candidate.type?.trim()?.lowercase()?.takeIf { it.isSupportedWineType() }
        val typeChanged = suggestedType != null && suggestedType != type
        return copy(
            name = candidate.name ?: name,
            producer = candidate.producer ?: producer,
            region = candidate.region ?: region,
            country = candidate.country ?: country,
            type = suggestedType ?: type,
            vintage = candidate.vintage ?: vintage,
            color = if (typeChanged) defaultColorForType(suggestedType.orEmpty()) else color,
            acidity = candidate.organo?.acidity ?: acidity,
            tannin = candidate.organo?.tannin ?: tannin,
            body = candidate.organo?.body ?: body,
            fruit = candidate.organo?.fruit ?: fruit,
            finish = candidate.organo?.finish ?: finish,
            nose = candidate.nose ?: nose,
            palate = candidate.palate ?: palate,
            pairings = candidate.pairings ?: pairings,
            notes = candidate.notes ?: notes,
            photoScanCandidates = emptyList(),
            photoScanError = null,
        )
    }

    private fun validate(state: WineFormState): Map<String, UiText> {
        val errors = mutableMapOf<String, UiText>()
        if (state.name.isBlank()) errors["name"] = UiText(Res.string.validation_name_required_short)
        if (state.producer.isBlank())
            errors["producer"] = UiText(Res.string.validation_producer_required)
        if (state.country.isBlank())
            errors["country"] = UiText(Res.string.validation_country_required)
        if (!Regex("^#[0-9a-fA-F]{6}$").matches(state.color.trim()))
            errors["color"] = UiText(Res.string.validation_color_hex)
        return errors
    }

    private fun defaultColorForType(type: String): String =
        when (type) {
            "white" -> "#c9a961"
            "rose" -> "#d85c94"
            "sparkling" -> "#e0c882"
            else -> "#7a1818"
        }

    private val validWineTypes = setOf("red", "white", "rose", "sparkling")
}

private fun String.extractJsonObject(): String {
    val trimmed = trim()
    val start = trimmed.indexOf('{')
    val end = trimmed.lastIndexOf('}')
    return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
}
