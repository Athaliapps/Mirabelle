package com.mirabelle.app.ui.recipes

import com.mirabelle.app.images.PickedImage
import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.RecipeRepository
import com.mirabelle.shared.usecase.*
import kotlin.test.*
import kotlinx.coroutines.*

class RecipePhotoScanViewModelTest {
    private val photo =
        PickedImage(
            "scan",
            "recipe.png",
            "image/png",
            byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10),
        )
    private val facts =
        RecipePhotoRecognitionResponseDto(
            status = "single",
            name = "Cake",
            time = 30,
            servings = 4,
            ingredients =
                listOf(RecipePhotoIngredientDto("1/2 cup flour", "flour", 0.5, "cup", "measured")),
            steps = listOf("Bake at 180°C."),
            complete = true,
            confidence = 0.95,
        )

    internal class Fixture : RecipeRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var response = CompletableDeferred<RecipePhotoRecognitionResponseDto>()
        var urlResult = CompletableDeferred<RecipeMutationDto>()
        var scans = 0
        var scanned = emptyList<ImageUploadDto>()
        var writes = 0
        var imports = 0
        var failSave = false
        var saved: RecipeMutationDto? = null
        var uploads = emptyList<ImageUploadDto>()
        var videoResponse = CompletableDeferred<VideoImportJobDto>()
        val vm =
            RecipeFormViewModel(
                null,
                GetRecipeDetailUseCase(this),
                CreateRecipeUseCase(this),
                ImportRecipeUseCase(this),
                UpdateRecipeUseCase(this),
                DeleteRecipeUseCase(this),
                EnrichRecipeWinePairingNotesUseCase(this),
                RecognizeRecipePhotoUseCase(this),
                scope,
                videoRepository =
                    object : com.mirabelle.shared.repository.VideoImportRepository {
                        override suspend fun capabilities() =
                            VideoImportCapabilitiesDto(true, acceptsDeviceEvidence = true)

                        override suspend fun create(
                            input: VideoImportRequestDto
                        ): VideoImportJobDto {
                            val pending = videoResponse
                            return withContext(NonCancellable) { pending.await() }
                        }

                        override suspend fun get(id: String): VideoImportJobDto = error("unused")
                    },
            )

        override suspend fun recognizeRecipePhoto(
            images: List<ImageUploadDto>,
            language: String,
        ): RecipePhotoRecognitionResponseDto {
            scans++
            scanned = images
            val pending = response
            return withContext(NonCancellable) { pending.await() }
        }

        override suspend fun createRecipe(
            recipe: RecipeMutationDto,
            images: List<ImageUploadDto>,
        ): RecipeDto {
            writes++
            if (failSave) error("save failed")
            saved = recipe
            uploads = images
            return RecipeDto(
                "new",
                recipe.name,
                recipe.time,
                recipe.servings,
                rating = recipe.rating,
                ingredients = recipe.ingredients,
                steps = recipe.steps.map { RecipeStepDto(it.text) },
            )
        }

        override suspend fun importRecipe(url: String): RecipeMutationDto {
            imports++
            return withContext(NonCancellable) { urlResult.await() }
        }

        override suspend fun getRecipes(query: String?) = emptyList<RecipeDto>()

        override suspend fun getRecipeById(id: String): RecipeDto = error("unused")

        override suspend fun searchIngredients(query: String?) = emptyList<IngredientDto>()

        override suspend fun getMeasurementTokens() = emptyList<MeasurementTokenDto>()

        override suspend fun addMeasurementToken(token: String): MeasurementTokenDto =
            error("unused")

        override suspend fun deleteMeasurementToken(token: String) = Unit

        override suspend fun mergeIngredients(sourceId: String, targetId: String): IngredientDto =
            error("unused")

        override suspend fun updateIngredientName(id: String, name: String): IngredientDto =
            error("unused")

        override suspend fun updateRecipe(
            id: String,
            recipe: RecipeMutationDto,
            images: List<ImageUploadDto>,
        ): RecipeDto = error("unused")

        override suspend fun deleteRecipe(id: String) = Unit

        override suspend fun enrichWinePairingNotes(id: String, language: String): String =
            error("must not enrich")
    }

    private fun RecipeFormViewModel.prepareAndScan(photo: PickedImage, language: String) {
        clearScanPhotos()
        beginScanPhotoSelection()?.let { addScanPhotos(it, listOf(photo)) }
        scanRecipePhotos(language)
    }

    @Test
    fun addingTheMissingPageReplacesUntouchedScanFactsAndCanSave() {
        val f = Fixture()
        f.vm.prepareAndScan(photo, "en")
        f.response.complete(facts.copy(complete = false, steps = listOf("Partial step")))
        val second = photo.copy(uploadKey = "second")
        f.vm.addScanPhotos(f.vm.beginScanPhotoSelection()!!, listOf(second))
        f.response = CompletableDeferred()
        f.vm.scanRecipePhotos("en")
        val complete =
            facts.copy(
                ingredients =
                    facts.ingredients +
                        RecipePhotoIngredientDto("2 eggs", "eggs", 2.0, "", "measured")
            )
        f.response.complete(complete)
        assertEquals(1, f.writes)
        assertEquals(listOf("flour", "eggs"), f.saved?.ingredients?.map { it.name })
        assertEquals(listOf("Bake at 180°C."), f.saved?.steps?.map { it.text })
        f.scope.cancel()
    }

    @Test
    fun rescanningReplacesOnlyFactsTheUserDidNotEdit() {
        val f = Fixture()
        f.vm.prepareAndScan(photo, "en")
        f.response.complete(facts.copy(complete = false, steps = listOf("Partial step")))
        f.vm.updateName("My cake")
        f.vm.updateTime("50")
        f.vm.addScanPhotos(
            f.vm.beginScanPhotoSelection()!!,
            listOf(photo.copy(uploadKey = "second")),
        )
        f.response = CompletableDeferred()
        f.vm.scanRecipePhotos("en")
        f.response.complete(facts.copy(servings = 8))
        assertEquals(0, f.writes)
        assertEquals("My cake", f.vm.state.value.name)
        assertEquals("50", f.vm.state.value.time)
        assertEquals("8", f.vm.state.value.servings)
        assertEquals(listOf("Bake at 180°C."), f.vm.state.value.steps.map { it.text })
        f.scope.cancel()
    }

    @Test
    fun selectedPagesWaitForScanAndKeepTheirOrder() {
        val f = Fixture()
        val photos = List(6) { photo.copy(uploadKey = "page-$it") }
        f.vm.addScanPhotos(f.vm.beginScanPhotoSelection()!!, photos)
        assertEquals(0, f.scans)
        f.vm.moveScanPhoto("page-2", -1)
        f.vm.removeScanPhoto("page-0")
        assertEquals(
            listOf("page-2", "page-1", "page-3", "page-4", "page-5"),
            f.vm.state.value.scanPhotos.map { it.uploadKey },
        )
        f.vm.scanRecipePhotos("en")
        assertEquals(
            f.vm.state.value.scanPhotos.map { it.uploadKey },
            f.scanned.map { it.uploadKey },
        )
        f.response.complete(facts)
        assertEquals(1, f.writes)
        assertTrue(f.vm.state.value.scanPhotos.isEmpty())
        f.scope.cancel()
    }

    @Test
    fun invalidAdditionsKeepEveryExistingPhoto() {
        val f = Fixture()
        f.vm.addScanPhotos(f.vm.beginScanPhotoSelection()!!, listOf(photo))
        for (addition in
            listOf(
                List(6) { photo.copy(uploadKey = "extra-$it") },
                listOf(photo.copy(bytes = byteArrayOf(1))),
                listOf(photo.copy(bytes = ByteArray(12_582_913))),
                List(3) {
                    photo.copy(bytes = ByteArray(9_000_000).also { photo.bytes!!.copyInto(it) })
                },
            )) {
            f.vm.addScanPhotos(f.vm.beginScanPhotoSelection()!!, addition)
            assertEquals(listOf(photo), f.vm.state.value.scanPhotos)
            assertNotNull(f.vm.state.value.photoSelectionError)
            assertEquals(0, f.scans)
        }
        f.scope.cancel()
    }

    @Test
    fun cancelledSelectionAndReadFailureKeepExistingPhotos() {
        val f = Fixture()
        f.vm.addScanPhotos(f.vm.beginScanPhotoSelection()!!, listOf(photo))
        f.vm.addScanPhotos(f.vm.beginScanPhotoSelection()!!, emptyList())
        assertEquals(listOf(photo), f.vm.state.value.scanPhotos)
        f.vm.failScanPhotoSelection(f.vm.beginScanPhotoSelection()!!)
        assertEquals(listOf(photo), f.vm.state.value.scanPhotos)
        assertNotNull(f.vm.state.value.photoSelectionError)
        f.scope.cancel()
    }

    @Test
    fun latePickerResultsCannotChangeClosedSavedOrCancelledForm() {
        for (action in
            listOf<(Fixture) -> Unit>(
                { it.vm.leaveForm() },
                { it.vm.cancelPhotoScan() },
                { it.vm.updateName("My edit") },
                { it.vm.clearScanPhotos() },
            )) {
            val f = Fixture()
            val token = f.vm.beginScanPhotoSelection()!!
            action(f)
            f.vm.addScanPhotos(token, listOf(photo))
            f.vm.failScanPhotoSelection(token)
            assertTrue(f.vm.state.value.scanPhotos.isEmpty())
            assertNull(f.vm.state.value.photoSelectionError)
            f.scope.cancel()
        }
        val f = Fixture()
        f.vm.prepareAndScan(photo, "en")
        f.response.complete(facts)
        assertNull(f.vm.beginScanPhotoSelection())
        f.vm.addScanPhotos(1, listOf(photo))
        assertTrue(f.vm.state.value.scanPhotos.isEmpty())
        f.scope.cancel()
    }

    @Test
    fun changingPhotoOrderCancelsThePendingScan() {
        val f = Fixture()
        f.vm.addScanPhotos(
            f.vm.beginScanPhotoSelection()!!,
            listOf(photo, photo.copy(uploadKey = "second")),
        )
        f.vm.scanRecipePhotos("en")
        f.vm.moveScanPhoto("second", -1)
        f.response.complete(facts)
        assertEquals(0, f.writes)
        assertEquals("", f.vm.state.value.name)
        f.scope.cancel()
    }

    @Test
    fun reopenedFormCanScanAfterNavigation() {
        val f = Fixture()
        f.vm.leaveForm()
        f.vm.reload()
        f.vm.prepareAndScan(photo, "en")
        f.response.complete(facts)
        assertEquals(1, f.writes)
        f.scope.cancel()
    }

    @Test
    fun clearScanSavesOnceWithoutUploadingSourcePhoto() {
        val f = Fixture()
        f.vm.prepareAndScan(photo, "en")
        f.vm.scanRecipePhotos("en")
        f.response.complete(facts)
        f.vm.save()
        f.vm.markSavedHandled()
        f.vm.save()
        assertEquals(1, f.scans)
        assertEquals(1, f.writes)
        assertEquals(0.5, f.saved?.ingredients?.single()?.qty)
        assertNull(f.saved?.image)
        assertNull(f.saved?.rating)
        assertTrue(f.uploads.isEmpty())
        assertNull(f.vm.state.value.scanPhotos.singleOrNull())
        f.scope.cancel()
    }

    @Test
    fun existingEditsRatingAndCoverSurviveAndRequireReview() {
        val f = Fixture()
        val cover = photo.copy(uploadKey = "cover")
        f.vm.updateName("My recipe")
        f.vm.updateRating(4)
        f.vm.updateImage(cover)
        f.vm.prepareAndScan(photo, "fr")
        f.response.complete(facts)
        assertEquals(0, f.writes)
        assertEquals("My recipe", f.vm.state.value.name)
        assertEquals(4, f.vm.state.value.rating)
        assertEquals(cover, f.vm.state.value.image?.picked)
        f.vm.save()
        assertEquals(1, f.writes)
        assertEquals("cover", f.uploads.single().uploadKey)
        assertNull(f.vm.state.value.scanPhotos.singleOrNull())
        f.scope.cancel()
    }

    @Test
    fun missingAmountMustBeResolvedAndSourceLineRemainsVisible() {
        val f = Fixture()
        f.vm.prepareAndScan(photo, "es")
        f.response.complete(
            facts.copy(
                ingredients =
                    listOf(facts.ingredients.single().copy(qty = null, quantityStatus = "unknown"))
            )
        )
        assertEquals(0, f.writes)
        assertEquals("", f.vm.state.value.ingredients.single().qty)
        assertEquals("1/2 cup flour", f.vm.state.value.ingredients.single().sourceLine)
        f.vm.save()
        assertEquals(0, f.writes)
        f.vm.updateIngredient(0, EditableIngredient(name = "flour", qty = "0.5", unit = "cup"))
        f.vm.save()
        assertEquals(1, f.writes)
        f.scope.cancel()
    }

    @Test
    fun failedSaveRetainsPhotoAndRetryDoesNotScanAgain() {
        val f = Fixture()
        f.failSave = true
        f.vm.prepareAndScan(photo, "en")
        f.response.complete(facts)
        assertEquals(photo, f.vm.state.value.scanPhotos.singleOrNull())
        assertEquals("Cake", f.vm.state.value.name)
        f.failSave = false
        f.vm.retryPhotoScan("en")
        f.vm.save()
        assertEquals(1, f.scans)
        assertEquals(2, f.writes)
        assertNull(f.vm.state.value.scanPhotos.singleOrNull())
        f.scope.cancel()
    }

    @Test
    fun staleResponsesCannotApplyAfterEditCancelOrNavigation() {
        for (action in
            listOf<(RecipeFormViewModel) -> Unit>(
                { it.updateName("Mine") },
                { it.cancelPhotoScan() },
                { it.leaveForm() },
            )) {
            val f = Fixture()
            f.vm.prepareAndScan(photo, "en")
            action(f.vm)
            f.response.complete(facts)
            assertEquals(0, f.writes)
            assertFalse(f.vm.state.value.isPhotoScanning)
            assertNotEquals("Cake", f.vm.state.value.name)
            f.scope.cancel()
        }
    }

    @Test
    fun replacementPhotoIgnoresOldResponse() {
        val f = Fixture()
        f.vm.prepareAndScan(photo, "en")
        val old = f.response
        f.response = CompletableDeferred()
        f.vm.prepareAndScan(photo.copy(uploadKey = "new"), "en")
        old.complete(facts.copy(name = "Old"))
        assertEquals(0, f.writes)
        f.response.complete(facts.copy(name = "New"))
        assertEquals("New", f.saved?.name)
        assertEquals(1, f.writes)
        f.scope.cancel()
    }

    @Test
    fun recognitionFailureCanRetryAndMissingFactsNeverDefault() {
        val f = Fixture()
        f.vm.prepareAndScan(photo, "en")
        f.response.completeExceptionally(IllegalStateException("provider failed"))
        assertEquals(photo, f.vm.state.value.scanPhotos.singleOrNull())
        assertNotNull(f.vm.state.value.photoScanError)
        f.response = CompletableDeferred()
        f.vm.retryPhotoScan("en")
        f.response.complete(facts.copy(time = null, servings = null))
        assertEquals("", f.vm.state.value.time)
        assertEquals("", f.vm.state.value.servings)
        assertEquals(0, f.writes)
        assertEquals(2, f.scans)
        f.scope.cancel()
    }

    @Test
    fun multipleAndNonRecipesDoNotPopulateForm() {
        for (status in listOf("multiple", "not_recipe", "unreadable")) {
            val f = Fixture()
            f.vm.prepareAndScan(photo, "en")
            f.response.complete(facts.copy(status = status))
            assertEquals("", f.vm.state.value.name)
            assertEquals(0, f.writes)
            assertNotNull(f.vm.state.value.photoScanMessage)
            f.scope.cancel()
        }
    }

    @Test
    fun selectingPhotosIgnoresLateVideoResultsAndErrors() {
        for (fail in listOf(false, true)) {
            val f = Fixture()
            try {
                f.vm.updateImportUrl("https://youtu.be/abcdefghijk")
                f.vm.videoImport.text("Mix the flour and cook.")
                f.vm.importFromUrl()
                val selection = assertNotNull(f.vm.beginScanPhotoSelection())
                if (fail) f.videoResponse.completeExceptionally(IllegalStateException("offline"))
                else
                    f.videoResponse.complete(
                        VideoImportJobDto(
                            "video",
                            "ready",
                            result = VideoExtractionDto(listOf(VideoRecipeDraftDto("Old"))),
                        )
                    )
                f.vm.addScanPhotos(selection, listOf(photo, photo.copy(uploadKey = "second")))
                assertEquals(2, f.vm.state.value.scanPhotos.size)
                assertFalse(f.vm.videoImport.state.value.busy)
                assertNull(f.vm.videoImport.state.value.error)
                assertEquals("", f.vm.state.value.name)
                assertEquals(0, f.writes)
            } finally {
                f.scope.cancel()
            }
        }
    }

    @Test
    fun startingVideoIgnoresLatePhotoResultsAndErrors() {
        for (fail in listOf(false, true)) {
            val f = Fixture()
            try {
                f.vm.prepareAndScan(photo, "en")
                f.vm.updateImportUrl("https://youtu.be/abcdefghijk")
                f.vm.videoImport.text("Mix the flour and cook.")
                f.vm.importFromUrl()
                if (fail) f.response.completeExceptionally(IllegalStateException("offline"))
                else f.response.complete(facts)
                assertTrue(f.vm.videoImport.state.value.busy)
                assertNull(f.vm.state.value.photoScanError)
                assertEquals("", f.vm.state.value.name)
                assertEquals(0, f.writes)
            } finally {
                f.scope.cancel()
            }
        }
    }

    @Test
    fun importsCannotOverlapAndLateUrlResultCannotOverwriteEdits() {
        val f = Fixture()
        f.vm.updateImportUrl("https://example.com/recipe")
        f.vm.importFromUrl()
        f.vm.importFromUrl()
        f.vm.prepareAndScan(photo, "en")
        assertEquals(0, f.scans)
        assertEquals(1, f.imports)
        f.vm.updateName("Mine")
        f.urlResult.complete(
            RecipeMutationDto(
                name = "Old",
                time = 1,
                servings = 1,
                ingredients = emptyList(),
                steps = emptyList(),
            )
        )
        assertEquals("Mine", f.vm.state.value.name)
        assertFalse(f.vm.state.value.isImporting)
        f.scope.cancel()
    }
}
