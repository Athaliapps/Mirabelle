package com.mirabelle.app.ui.recipes

import com.mirabelle.shared.dto.*
import kotlin.test.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel

class RecipeVideoImportViewModelTest {
    private val url = "https://www.instagram.com/reel/PANCAKES/"
    private val draft =
        VideoRecipeDraftDto(
            "Pancakes",
            time = 20,
            servings = 2,
            ingredients = listOf(VideoIngredientDto("flour", 200.0, "g")),
            steps = listOf("Mix and cook."),
        )

    private fun ready(recipe: VideoRecipeDraftDto = draft) =
        VideoImportJobDto("job", "ready", result = VideoExtractionDto(listOf(recipe)))

    @Test
    fun fillsTheEditorWithoutSaving() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.updateImportUrl(url)
            f.vm.videoImport.text("Mix the flour and cook.")
            f.vm.importFromUrl()
            f.videoResponse.complete(ready())
            assertEquals("Pancakes", f.vm.state.value.name)
            assertEquals("20", f.vm.state.value.time)
            assertEquals("2", f.vm.state.value.servings)
            assertEquals("g", f.vm.state.value.ingredients.single().unit)
            assertEquals(url, f.vm.state.value.sourceUrl)
            assertEquals(0, f.writes)
            f.vm.save()
            assertEquals(1, f.writes)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun anUnknownAmountShowsTheBestAvailableQuoteForItsIngredient() {
        val name = VideoEvidenceDto("ingredients.0.name", "flour")
        val amount = VideoEvidenceDto("ingredients.0.qty", "some flour")
        val line = VideoEvidenceDto("ingredients.0", "Add some flour.")
        val other = VideoEvidenceDto("ingredients.1.qty", "one egg")
        val cases =
            listOf(
                listOf(other, name, amount, line) to "Add some flour.",
                listOf(other, name, amount) to "some flour",
                listOf(other, name) to "flour",
                listOf(other) to null,
            )
        for ((evidence, expected) in cases) {
            val f = RecipePhotoScanViewModelTest.Fixture()
            try {
                f.vm.applyVideoDraft(
                    draft.copy(
                        ingredients = listOf(VideoIngredientDto("flour")),
                        evidence = evidence,
                    ),
                    url,
                )
                assertEquals(expected, f.vm.state.value.ingredients.single().sourceLine)
            } finally {
                f.scope.cancel()
            }
        }
    }

    @Test
    fun unknownQuantityRequiresCorrectionBeforeSave() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.applyVideoDraft(
                draft.copy(ingredients = listOf(VideoIngredientDto("flour", null, ""))),
                url,
            )
            assertTrue(f.vm.state.value.ingredients.single().quantityNeedsReview)
            f.vm.save()
            assertEquals(0, f.writes)
            f.vm.acceptUnquantifiedIngredient(0)
            f.vm.save()
            assertEquals(1, f.writes)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun lateVideoResultDoesNotReplaceManualEdits() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.updateImportUrl(url)
            f.vm.videoImport.text("Mix the flour and cook.")
            f.vm.importFromUrl()
            f.vm.updateName("My recipe")
            f.videoResponse.complete(ready())
            assertEquals("My recipe", f.vm.state.value.name)
            assertEquals(0, f.writes)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun lateVideoResultDoesNotChangeAnExitedForm() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.updateImportUrl(url)
            f.vm.videoImport.text("Mix the flour and cook.")
            f.vm.importFromUrl()
            f.vm.leaveForm()
            f.videoResponse.complete(ready())
            assertEquals("", f.vm.state.value.name)
            assertEquals(0, f.writes)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun lateVideoFailureDoesNotAddAnErrorAfterManualEdits() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.updateImportUrl(url)
            f.vm.videoImport.text("Mix the flour and cook.")
            f.vm.importFromUrl()
            f.vm.updateName("My recipe")
            f.videoResponse.completeExceptionally(
                com.mirabelle.shared.repository.VideoImportException("quota_exhausted")
            )
            assertNull(f.vm.videoImport.state.value.error)
            assertEquals("My recipe", f.vm.state.value.name)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun multipleRecipesStayOnTheFormUntilOneIsSelected() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.updateImportUrl(url)
            f.vm.videoImport.text("Mix the flour and cook.")
            f.vm.importFromUrl()
            f.videoResponse.complete(
                VideoImportJobDto(
                    "job",
                    "ready",
                    result = VideoExtractionDto(listOf(draft, draft.copy(name = "Waffles"))),
                )
            )
            assertEquals("", f.vm.state.value.name)
            f.vm.videoImport.selectRecipe(1)
            assertEquals("Waffles", f.vm.state.value.name)
            assertEquals(0, f.writes)
            f.vm.videoImport.selectRecipe(0)
            assertEquals("Pancakes", f.vm.state.value.name)
            assertEquals(0, f.writes)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun correctingAQuantityClearsItsReviewFlag() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.applyVideoDraft(
                draft.copy(ingredients = listOf(VideoIngredientDto("flour", null, ""))),
                url,
            )
            f.vm.updateIngredient(
                0,
                f.vm.state.value.ingredients.single().copy(qty = "200", unit = "g"),
            )
            assertFalse(f.vm.state.value.ingredients.single().quantityNeedsReview)
            f.vm.save()
            assertEquals(1, f.writes)
            assertEquals(200.0, f.saved?.ingredients?.single()?.qty)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun clearingACorrectedAmountStillRequiresReview() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.applyVideoDraft(
                draft.copy(ingredients = listOf(VideoIngredientDto("flour", null, ""))),
                url,
            )
            f.vm.updateIngredient(0, EditableIngredient(name = "flour", qty = "200", unit = "g"))
            f.vm.updateIngredient(0, EditableIngredient(name = "flour", qty = "", unit = "g"))
            f.vm.save()
            assertEquals(0, f.writes)
            assertTrue(f.vm.state.value.ingredients.single().quantityNeedsReview)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun keepsSmallAmountsAtTheirOriginalPrecision() {
        for (amount in listOf(0.125, 0.004)) {
            val f = RecipePhotoScanViewModelTest.Fixture()
            try {
                f.vm.applyVideoDraft(
                    draft.copy(ingredients = listOf(VideoIngredientDto("flour", amount, "kg"))),
                    url,
                )
                assertEquals(amount, f.vm.state.value.ingredients.single().qty.toDouble())
                f.vm.save()
                assertEquals(amount, f.saved?.ingredients?.single()?.qty)
            } finally {
                f.scope.cancel()
            }
        }
    }

    @Test
    fun aLateOldErrorDoesNotStopTheNewImportOrPermitAnOverwrite() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.updateImportUrl(url)
            f.vm.videoImport.text("Mix the flour and cook.")
            f.vm.importFromUrl()
            val old = f.videoResponse
            f.videoResponse = CompletableDeferred()
            f.vm.updateImportUrl("https://www.instagram.com/reel/OTHER/")
            f.vm.videoImport.text("Mix the flour and cook.")
            f.vm.importFromUrl()
            old.completeExceptionally(
                com.mirabelle.shared.repository.VideoImportException("quota_exhausted")
            )
            assertTrue(f.vm.videoImport.state.value.busy)
            f.vm.updateName("My manual recipe")
            f.videoResponse.complete(ready())
            assertEquals("My manual recipe", f.vm.state.value.name)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun addingAttributionKeepsThePastedRecipe() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.videoImport.text("Pancake instructions")
            f.vm.updateImportUrl(url)
            assertEquals("Pancake instructions", f.vm.videoImport.state.value.pastedText)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun changingTheUrlClearsTheOldFallbackAndError() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.updateImportUrl(url)
            f.vm.videoImport.text("Mix the flour and cook.")
            f.vm.importFromUrl()
            f.videoResponse.completeExceptionally(IllegalStateException("offline"))
            f.vm.videoImport.text("Pancake instructions")
            f.vm.updateImportUrl("https://www.instagram.com/reel/SOUP/")
            assertNull(f.vm.videoImport.state.value.error)
            assertEquals("", f.vm.videoImport.state.value.pastedText)
        } finally {
            f.scope.cancel()
        }
    }

    @Test
    fun aLateWebsiteResponseOrErrorCannotChangeTheVideoDraft() {
        for (fail in listOf(false, true)) {
            val f = RecipePhotoScanViewModelTest.Fixture()
            try {
                f.vm.updateImportUrl("https://example.com/recipe")
                f.vm.importFromUrl()
                f.vm.updateImportUrl(url)
                f.vm.videoImport.text("Mix the flour and cook.")
                f.vm.importFromUrl()
                f.videoResponse.complete(ready())
                if (fail) f.urlResult.completeExceptionally(IllegalStateException("offline"))
                else
                    f.urlResult.complete(
                        RecipeMutationDto(
                            name = "Old",
                            time = 1,
                            servings = 1,
                            ingredients = emptyList(),
                            steps = emptyList(),
                        )
                    )
                assertEquals("Pancakes", f.vm.state.value.name)
                assertNull(f.vm.state.value.error)
                assertEquals(0, f.writes)
            } finally {
                f.scope.cancel()
            }
        }
    }

    @Test
    fun aWebsiteImportClearsThePreviousVideoSourceStatus() {
        val f = RecipePhotoScanViewModelTest.Fixture()
        try {
            f.vm.updateImportUrl(url)
            f.vm.videoImport.text("Mix the flour and cook.")
            f.vm.importFromUrl()
            f.videoResponse.complete(ready())
            assertTrue(f.vm.videoImport.state.value.review)
            f.vm.updateImportUrl("https://example.com/soup")
            f.vm.importFromUrl()
            assertFalse(f.vm.videoImport.state.value.review)
        } finally {
            f.scope.cancel()
        }
    }
}
