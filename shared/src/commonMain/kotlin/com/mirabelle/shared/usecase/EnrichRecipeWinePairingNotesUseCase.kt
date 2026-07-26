package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.RecipeRepository

class EnrichRecipeWinePairingNotesUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(id: String, language: String) =
        repository.enrichWinePairingNotes(id, language)
}
