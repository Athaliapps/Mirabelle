package com.mirabelle.app.ui.recipes

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.RecipeImageException
import com.mirabelle.shared.repository.RecipeImageRepository
import com.mirabelle.shared.usecase.RecipeImagesUseCase
import kotlin.test.*
import kotlinx.coroutines.*

class RecipeImageSearchViewModelTest {
    private class Fixture : RecipeImageRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val recipes =
            (1..2)
                .map {
                    RecipeDto(
                        "$it",
                        "Recipe $it",
                        20,
                        2,
                        ingredients = emptyList(),
                        steps = emptyList(),
                    )
                }
                .toMutableList()
        val saves = mutableListOf<Pair<String, String>>()
        val expectedCovers = mutableListOf<String?>()
        val pending = mutableMapOf<String, CompletableDeferred<RecipeDto>>()
        var searchResult: CompletableDeferred<RecipeImageSuggestionsDto>? = null
        var nonCancellableSearch = false
        var searches = 0
        val vm = RecipeImageSearchViewModel({ recipes.toList() }, RecipeImagesUseCase(this), scope)

        init {
            vm.load("en")
        }

        override suspend fun status() = ImageSearchStatusDto(enabled = true)

        override suspend fun search(
            recipeId: String,
            input: ImageSearchRequestDto,
        ): RecipeImageSuggestionsDto {
            searches++
            val result = searchResult
            if (result != null)
                return if (nonCancellableSearch) withContext(NonCancellable) { result.await() }
                else result.await()
            return suggestions(recipeId)
        }

        override suspend fun apply(
            recipeId: String,
            candidateId: String,
            expectedImageId: String?,
        ): RecipeDto {
            saves += recipeId to candidateId
            expectedCovers += expectedImageId
            return CompletableDeferred<RecipeDto>().also { pending[recipeId] = it }.await()
        }

        fun suggestions(id: String) =
            RecipeImageSuggestionsDto(
                listOf(
                    RecipeImageCandidateDto(
                        "photo-$id",
                        "Photo",
                        "https://example.org/recipe",
                        "/preview",
                    )
                )
            )

        fun row(id: String) = vm.state.value.rows.single { it.recipe.id == id }

        fun success(id: String) {
            val recipe =
                recipes.single { it.id == id }.copy(image = ImageDto("cover-$id", "/saved-$id"))
            recipes[recipes.indexOfFirst { it.id == id }] = recipe
            pending.getValue(id).complete(recipe)
        }

        fun dispose() {
            vm.close()
            scope.cancel()
        }
    }

    @Test
    fun clickingSavesImmediatelyAndDuplicateClicksDoNotSaveAgain() {
        val f = Fixture()
        try {
            f.vm.search("1")
            assertTrue(f.saves.isEmpty())
            f.vm.save("1", "photo-1")
            f.vm.save("1", "photo-1")
            f.vm.search("1")
            f.vm.query("1", "changed")
            assertEquals(listOf("1" to "photo-1"), f.saves)
            assertEquals(1, f.searches)
            assertEquals("Recipe 1", f.row("1").query)
            assertEquals("photo-1", f.row("1").savingCandidate)
            assertNull(f.row("1").recipe.image)
            f.success("1")
            assertEquals("saved", f.row("1").outcome)
            assertEquals("/saved-1", f.row("1").recipe.image?.url)
            assertEquals(1, f.row("1").candidates.size)
            assertNull(f.row("2").recipe.image)
            f.vm.save("1", "photo-1")
            assertEquals(1, f.saves.size)
        } finally {
            f.dispose()
        }
    }

    @Test
    fun otherRecipesRemainUsableAndStoppingSearchDoesNotCancelSaves() {
        val f = Fixture()
        try {
            for (id in listOf("1", "2")) {
                f.vm.search(id)
                f.vm.save(id, "photo-$id")
            }
            assertEquals(2, f.saves.size)
            f.vm.load("en", next = true)
            assertEquals(2, f.vm.state.value.rows.size)
            f.vm.cancel()
            f.success("1")
            assertTrue(f.vm.state.value.saving)
            f.success("2")
            assertFalse(f.vm.state.value.saving)
            assertTrue(f.vm.state.value.rows.all { it.outcome == "saved" })
        } finally {
            f.dispose()
        }
    }

    @Test
    fun failedSaveKeepsCandidatesAndCanBeRetried() {
        val f = Fixture()
        try {
            f.vm.search("1")
            f.vm.save("1", "photo-1")
            f.pending.getValue("1").completeExceptionally(RecipeImageException("download_failed"))
            assertEquals("download_failed", f.row("1").outcome)
            assertNull(f.row("1").savingCandidate)
            assertEquals(1, f.row("1").candidates.size)
            f.vm.save("1", "photo-1")
            f.success("1")
            assertEquals(2, f.saves.size)
            assertEquals("saved", f.row("1").outcome)
        } finally {
            f.dispose()
        }
    }

    @Test
    fun expiredCandidatesRequireSearchAndExistingCoversAreProtected() {
        for (code in listOf("candidate_expired", "image_already_present", "recipe_deleted")) {
            val f = Fixture()
            try {
                f.vm.search("1")
                f.vm.save("1", "photo-1")
                f.pending.getValue("1").completeExceptionally(RecipeImageException(code))
                f.vm.save("1", "photo-1")
                assertEquals(1, f.saves.size)
                if (code == "candidate_expired") {
                    f.vm.search("1")
                    f.vm.save("1", "photo-1")
                    assertEquals(2, f.saves.size)
                } else assertTrue(f.row("1").finished)
            } finally {
                f.dispose()
            }
        }
    }

    @Test
    fun cancelledSearchCannotOverwriteNewSave() {
        val f = Fixture()
        try {
            f.vm.search("1")
            val late = CompletableDeferred<RecipeImageSuggestionsDto>()
            f.searchResult = late
            f.nonCancellableSearch = true
            f.vm.search("1")
            f.vm.save("1", "photo-1")
            assertTrue(f.saves.isEmpty())
            f.vm.cancel()
            f.vm.save("1", "photo-1")
            f.success("1")
            late.complete(f.suggestions("1"))
            assertEquals("saved", f.row("1").outcome)
            assertEquals(1, f.row("1").candidates.size)
        } finally {
            f.dispose()
        }
    }

    @Test
    fun changeReopensWithoutSearchingAndKeepDoesNotSave() {
        val f = Fixture()
        try {
            f.vm.search("1")
            f.vm.save("1", "photo-1")
            f.success("1")
            f.vm.changePhoto("1", true)
            assertTrue(f.row("1").editing)
            assertEquals("photo-1", f.row("1").savedCandidate)
            f.vm.save("1", "photo-1")
            f.vm.changePhoto("1", false)
            assertFalse(f.row("1").editing)
            assertTrue(f.row("1").focusChange)
            f.vm.focusHandled("1")
            assertFalse(f.row("1").focusChange)
            assertEquals(1, f.searches)
            assertEquals(1, f.saves.size)
        } finally {
            f.dispose()
        }
    }

    @Test
    fun replacementFailureRetainsCoverAndConflictRefreshesWithoutAutomaticRetry() {
        val f = Fixture()
        try {
            f.vm.search("1")
            f.vm.save("1", "photo-1")
            f.success("1")
            f.vm.changePhoto("1", true)
            val newCandidate =
                RecipeImageCandidateDto(
                    "other-photo",
                    "Other",
                    "https://example.org/other",
                    "/preview",
                )
            f.searchResult = CompletableDeferred(RecipeImageSuggestionsDto(listOf(newCandidate)))
            f.vm.search("1")
            f.vm.save("1", "other-photo")
            assertEquals(listOf(null, "cover-1"), f.expectedCovers)
            assertEquals("cover-1", f.row("1").recipe.image?.id)
            f.pending.getValue("1").completeExceptionally(RecipeImageException("download_failed"))
            assertTrue(f.row("1").editing)
            assertEquals("cover-1", f.row("1").recipe.image?.id)
            f.vm.save("1", "other-photo")
            f.recipes[0] = f.recipes[0].copy(image = ImageDto("external-cover", "/external"))
            f.pending.getValue("1").completeExceptionally(RecipeImageException("cover_changed"))
            assertEquals("external-cover", f.row("1").recipe.image?.id)
            assertEquals("cover_changed", f.row("1").outcome)
            assertFalse(f.row("1").editing)
            assertEquals(3, f.saves.size)
            f.vm.changePhoto("1", true)
            f.vm.save("1", "other-photo")
            assertEquals("external-cover", f.expectedCovers.last())
            f.success("1")
            assertEquals("other-photo", f.row("1").savedCandidate)
            assertFalse(f.row("1").editing)
            assertTrue(f.row("1").focusChange)
        } finally {
            f.dispose()
        }
    }

    @Test
    fun closingAndReopeningReloadsServerTruthAndDiscardsOldSearch() {
        val f = Fixture()
        try {
            val late = CompletableDeferred<RecipeImageSuggestionsDto>()
            f.searchResult = late
            f.nonCancellableSearch = true
            f.vm.search("1")
            f.vm.close()
            f.recipes[0] = f.recipes[0].copy(image = ImageDto("saved-elsewhere", "/saved"))
            f.vm.load("fr")
            late.complete(f.suggestions("1"))
            assertEquals(listOf("2"), f.vm.state.value.rows.map { it.recipe.id })
            assertTrue(f.row("2").candidates.isEmpty())
            assertTrue(f.saves.isEmpty())
        } finally {
            f.dispose()
        }
    }
}
