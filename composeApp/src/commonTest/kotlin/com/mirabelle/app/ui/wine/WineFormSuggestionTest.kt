package com.mirabelle.app.ui.wine

import com.mirabelle.app.images.EditableImage
import com.mirabelle.shared.dto.ImageDto
import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.dto.WineDto
import com.mirabelle.shared.dto.WineEnrichmentOrganolepticDto
import com.mirabelle.shared.dto.WineEnrichmentRequestDto
import com.mirabelle.shared.dto.WineEnrichmentResponseDto
import com.mirabelle.shared.dto.WineMutationDto
import com.mirabelle.shared.dto.WinePhotoRecognitionResponseDto
import com.mirabelle.shared.repository.WineRepository
import com.mirabelle.shared.usecase.CreateWineUseCase
import com.mirabelle.shared.usecase.DeleteWineUseCase
import com.mirabelle.shared.usecase.EnrichWineUseCase
import com.mirabelle.shared.usecase.GetWineDetailUseCase
import com.mirabelle.shared.usecase.RecognizeWinePhotoUseCase
import com.mirabelle.shared.usecase.UpdateWineUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class WineFormSuggestionTest {
    @Test
    fun applyingSuggestionKeepsRatingAndImage() {
        val viewModel = newViewModel()
        viewModel.update {
            copy(
                name = "Current wine",
                rating = 5,
                image = EditableImage(existing = ImageDto("my-image", "/my-image")),
            )
        }

        viewModel.applyEnrichment(
            WineEnrichmentResponseDto(
                name = "Suggested wine",
                organo = WineEnrichmentOrganolepticDto(acidity = 3),
            )
        )

        assertEquals("Suggested wine", viewModel.state.value.name)
        assertEquals(3, viewModel.state.value.acidity)
        assertEquals(5, viewModel.state.value.rating)
        assertEquals("my-image", viewModel.state.value.image?.existing?.id)
    }

    @Test
    fun typeSuggestionChangesColorButInvalidTypeDoesNot() {
        val viewModel = newViewModel()
        viewModel.update { copy(type = "red", color = "#123456") }

        viewModel.applyEnrichment(WineEnrichmentResponseDto(type = "rose"))
        assertEquals("rose", viewModel.state.value.type)
        assertEquals("#d85c94", viewModel.state.value.color)

        viewModel.applyEnrichment(WineEnrichmentResponseDto(type = "purple"))
        assertEquals("rose", viewModel.state.value.type)
        assertEquals("#d85c94", viewModel.state.value.color)
    }

    @Test
    fun dismissingSuggestionLeavesUserFieldsAsTheyWere() {
        val viewModel = newViewModel()
        viewModel.update {
            copy(
                name = "Current wine",
                enrichmentPreview = WineEnrichmentResponseDto(name = "Other"),
            )
        }

        viewModel.dismissEnrichmentPreview()

        assertEquals("Current wine", viewModel.state.value.name)
        assertNull(viewModel.state.value.enrichmentPreview)
    }

    @Test
    fun requestWithoutNameOrProducerShowsValidationError() {
        val viewModel = newViewModel()

        viewModel.enrich()

        assertNotNull(viewModel.state.value.enrichmentError)
        assertFalse(viewModel.state.value.isEnriching)
    }

    private fun newViewModel(): WineFormViewModel {
        val repository = UnusedWineRepository()
        return WineFormViewModel(
            wineId = null,
            getWineDetail = GetWineDetailUseCase(repository),
            createWine = CreateWineUseCase(repository),
            updateWine = UpdateWineUseCase(repository),
            deleteWine = DeleteWineUseCase(repository),
            enrichWine = EnrichWineUseCase(repository),
            recognizeWinePhoto = RecognizeWinePhotoUseCase(repository),
        )
    }

    private class UnusedWineRepository : WineRepository {
        override suspend fun getWines(sort: String?) = error("Unexpected request")

        override suspend fun getWine(id: String): WineDto = error("Unexpected request")

        override suspend fun createWine(
            wine: WineMutationDto,
            images: List<ImageUploadDto>,
        ): WineDto = error("Unexpected request")

        override suspend fun updateWine(
            id: String,
            wine: WineMutationDto,
            images: List<ImageUploadDto>,
        ): WineDto = error("Unexpected request")

        override suspend fun deleteWine(id: String) = error("Unexpected request")

        override suspend fun enrichWine(
            request: WineEnrichmentRequestDto
        ): WineEnrichmentResponseDto = error("Unexpected request")

        override suspend fun recognizeWinePhoto(
            image: ImageUploadDto,
            language: String,
        ): WinePhotoRecognitionResponseDto = error("Unexpected request")
    }
}
