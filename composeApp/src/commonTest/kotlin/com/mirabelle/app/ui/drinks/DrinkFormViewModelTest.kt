package com.mirabelle.app.ui.drinks

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.DrinkRepository
import com.mirabelle.shared.usecase.*
import kotlin.test.*
import kotlinx.coroutines.*

class DrinkFormViewModelTest {
    private class Fixture : DrinkRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var calls = 0
        var writes = 0
        var pending = CompletableDeferred<DrinkEnrichmentResponseDto>()
        val vm =
            DrinkFormViewModel(
                null,
                GetDrinkDetailUseCase(this),
                CreateDrinkUseCase(this),
                UpdateDrinkUseCase(this),
                DeleteDrinkUseCase(this),
                EnrichDrinkUseCase(this),
                RecognizeDrinkPhotoUseCase(this),
                scope,
            )

        override suspend fun enrichDrink(
            request: DrinkEnrichmentRequestDto
        ): DrinkEnrichmentResponseDto {
            calls++
            return withContext(NonCancellable) { pending.await() }
        }

        override suspend fun recognizeDrinkPhoto(
            image: ImageUploadDto,
            language: String,
        ): DrinkPhotoRecognitionResponseDto = error("unused")

        override suspend fun getDrinks(sort: String?) = emptyList<DrinkDto>()

        override suspend fun getDrink(id: String): DrinkDto = error("unused")

        override suspend fun createDrink(
            drink: DrinkMutationDto,
            images: List<ImageUploadDto>,
        ): DrinkDto {
            writes++
            error("unused")
        }

        override suspend fun updateDrink(
            id: String,
            drink: DrinkMutationDto,
            images: List<ImageUploadDto>,
        ): DrinkDto = error("unused")

        override suspend fun deleteDrink(id: String) {
            writes++
        }
    }

    @Test
    fun previewRequiresApplyAndPreservesRating() {
        val f = Fixture()
        f.vm.update {
            copy(
                name = "Gin",
                rating = 4,
                image = com.mirabelle.app.images.EditableImage(existing = ImageDto("mine", "/mine")),
            )
        }
        f.vm.enrichWithAi("fr")
        f.vm.enrichWithAi("fr")
        assertEquals(1, f.calls)
        assertTrue(f.vm.state.value.isEnriching)
        f.pending.complete(
            DrinkEnrichmentResponseDto(name = "Dry gin", abv = 40.0, category = "gin")
        )
        assertEquals("Gin", f.vm.state.value.name)
        assertNotNull(f.vm.state.value.enrichment)
        f.vm.applyEnrichment()
        assertEquals("Dry gin", f.vm.state.value.name)
        assertEquals("40", f.vm.state.value.abv)
        assertEquals("mine", f.vm.state.value.image?.existing?.id)
        assertEquals(4, f.vm.state.value.rating)
        assertNull(f.vm.state.value.enrichment)
        assertEquals(0, f.writes)
        f.scope.cancel()
    }

    @Test
    fun editingInvalidatesLateSuggestions() {
        val f = Fixture()
        f.vm.update { copy(name = "Gin") }
        f.vm.enrichWithAi("en")
        f.vm.update { copy(name = "Rum") }
        f.pending.complete(DrinkEnrichmentResponseDto(name = "Old gin"))
        assertEquals("Rum", f.vm.state.value.name)
        assertNull(f.vm.state.value.enrichment)
        assertFalse(f.vm.state.value.isEnriching)
        f.scope.cancel()
    }

    @Test
    fun validationDismissAndFailureLeaveFormUnchanged() {
        val f = Fixture()
        f.vm.enrichWithAi("en")
        assertEquals(0, f.calls)
        assertNotNull(f.vm.state.value.enrichmentError)
        f.vm.update { copy(name = "Gin") }
        f.vm.enrichWithAi("en")
        f.pending.completeExceptionally(IllegalStateException("provider unavailable"))
        assertNotNull(f.vm.state.value.enrichmentError)
        assertFalse(f.vm.state.value.isEnriching)
        f.pending = CompletableDeferred()
        f.vm.enrichWithAi("en")
        f.pending.complete(DrinkEnrichmentResponseDto(name = "Other"))
        f.vm.dismissEnrichment()
        assertEquals("Gin", f.vm.state.value.name)
        assertNull(f.vm.state.value.enrichment)
        assertEquals(0, f.writes)
        f.scope.cancel()
    }
}
