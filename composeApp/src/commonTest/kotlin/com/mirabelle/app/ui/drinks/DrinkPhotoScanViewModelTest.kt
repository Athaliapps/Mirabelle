package com.mirabelle.app.ui.drinks

import com.mirabelle.app.images.PickedImage
import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.DrinkRepository
import com.mirabelle.shared.usecase.*
import kotlin.test.*
import kotlinx.coroutines.*

class DrinkPhotoScanViewModelTest {
    private val photo = PickedImage("scan", "bottle.png", "image/png", byteArrayOf(1, 2, 3))

    private fun candidate(confidence: Double = 0.96, abv: Double? = 40.0) =
        DrinkPhotoRecognitionCandidateDto(
            name = "Dry gin",
            category = "gin",
            abv = abv,
            confidence = confidence,
        )

    private class Fixture : DrinkRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var scan = CompletableDeferred<DrinkPhotoRecognitionResponseDto>()
        var scanCalls = 0
        var writes = 0
        var failSave = false
        var saved: DrinkMutationDto? = null
        var uploads = emptyList<ImageUploadDto>()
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

        override suspend fun recognizeDrinkPhoto(
            image: ImageUploadDto,
            language: String,
        ): DrinkPhotoRecognitionResponseDto {
            scanCalls++
            return withContext(NonCancellable) { scan.await() }
        }

        override suspend fun createDrink(
            drink: DrinkMutationDto,
            images: List<ImageUploadDto>,
        ): DrinkDto {
            writes++
            if (failSave) error("save failed")
            saved = drink
            uploads = images
            return DrinkDto(
                "new",
                drink.name,
                drink.producer,
                drink.category,
                drink.origin,
                drink.abv,
                drink.rating,
                drink.pairings,
                drink.notes,
            )
        }

        override suspend fun enrichDrink(
            request: DrinkEnrichmentRequestDto
        ): DrinkEnrichmentResponseDto = error("must not enrich")

        override suspend fun getDrinks(sort: String?) = emptyList<DrinkDto>()

        override suspend fun getDrink(id: String): DrinkDto = error("unused")

        override suspend fun updateDrink(
            id: String,
            drink: DrinkMutationDto,
            images: List<ImageUploadDto>,
        ): DrinkDto = error("unused")

        override suspend fun deleteDrink(id: String) = Unit
    }

    @Test
    fun automaticSaveKeepsPhotoAndRatingAndDoesNotDoubleSubmit() {
        val f = Fixture()
        f.vm.update { copy(rating = 4) }
        f.vm.scanBottlePhoto(photo, "fr")
        f.vm.scanBottlePhoto(photo, "fr")
        f.scan.complete(DrinkPhotoRecognitionResponseDto(listOf(candidate())))
        f.vm.save()
        f.vm.retryPhotoScan("fr")
        assertEquals(1, f.scanCalls)
        assertEquals(1, f.writes)
        assertEquals(4, f.saved?.rating)
        assertEquals("scan", f.saved?.image?.uploadKey)
        assertContentEquals(photo.bytes, f.uploads.single().bytes)
        assertTrue(f.vm.state.value.saved)
        f.scope.cancel()
    }

    @Test
    fun ambiguousChoiceSavesWithoutAnotherAiCall() {
        val f = Fixture()
        f.vm.scanBottlePhoto(photo, "en")
        f.scan.complete(
            DrinkPhotoRecognitionResponseDto(
                listOf(candidate(0.8), candidate(0.75).copy(name = "Other gin"))
            )
        )
        assertEquals(0, f.writes)
        val choice = f.vm.state.value.photoScanCandidates.first()
        f.vm.addPhotoCandidate(choice)
        f.vm.addPhotoCandidate(choice)
        assertEquals(1, f.writes)
        assertEquals(1, f.scanCalls)
        f.scope.cancel()
    }

    @Test
    fun unknownAbvRequiresManualCompletionAndPreservesExistingFacts() {
        val f = Fixture()
        f.vm.update { copy(producer = "My producer", notes = "My notes") }
        f.vm.scanBottlePhoto(photo, "es")
        f.scan.complete(DrinkPhotoRecognitionResponseDto(extracted = candidate(0.3, null)))
        assertEquals("My producer", f.vm.state.value.producer)
        assertEquals("My notes", f.vm.state.value.notes)
        f.vm.save()
        assertEquals(0, f.writes)
        f.vm.update { copy(abv = "0", category = "non_alcoholic") }
        f.vm.save()
        assertEquals(0.0, f.saved?.abv)
        f.scope.cancel()
    }

    @Test
    fun editsCancellationAndPhotoReplacementIgnoreLateResponses() {
        for (action in
            listOf<(Fixture) -> Unit>(
                { it.vm.update { copy(name = "Edited") } },
                { it.vm.cancelPhotoScan() },
                { it.vm.updateImage(photo.copy(uploadKey = "replacement")) },
                { it.vm.removeImage() },
            )) {
            val f = Fixture()
            f.vm.scanBottlePhoto(photo, "en")
            action(f)
            f.scan.complete(DrinkPhotoRecognitionResponseDto(listOf(candidate())))
            assertEquals(0, f.writes)
            assertFalse(f.vm.state.value.isPhotoScanning)
            assertTrue(f.vm.state.value.photoScanCandidates.isEmpty())
            f.scope.cancel()
        }
    }

    @Test
    fun failuresKeepPhotoAndFactsForRetry() {
        val f = Fixture()
        f.vm.scanBottlePhoto(photo, "en")
        f.scan.completeExceptionally(IllegalStateException("provider unavailable"))
        assertNotNull(f.vm.state.value.photoScanError)
        assertEquals(photo, f.vm.state.value.image?.picked)
        f.scan = CompletableDeferred()
        f.failSave = true
        f.vm.retryPhotoScan("en")
        f.scan.complete(DrinkPhotoRecognitionResponseDto(listOf(candidate())))
        assertEquals("Dry gin", f.vm.state.value.name)
        assertNotNull(f.vm.state.value.error)
        assertEquals(photo, f.vm.state.value.image?.picked)
        f.failSave = false
        f.vm.save()
        assertEquals(2, f.scanCalls)
        assertTrue(f.vm.state.value.saved)
        f.scope.cancel()
    }
}
