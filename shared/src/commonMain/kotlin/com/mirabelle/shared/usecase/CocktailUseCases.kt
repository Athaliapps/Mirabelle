package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.CocktailDto
import com.mirabelle.shared.dto.CocktailMutationDto
import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.dto.SelectedCocktailDto
import com.mirabelle.shared.repository.CocktailRepository
import com.mirabelle.shared.repository.ShoppingRepository

class GetCocktailsUseCase(private val repository: CocktailRepository) {
    suspend operator fun invoke(query: String? = null, sort: String? = null): List<CocktailDto> =
        repository.getCocktails(query = query, sort = sort)
}

class GetCocktailDetailUseCase(private val repository: CocktailRepository) {
    suspend operator fun invoke(id: String): CocktailDto = repository.getCocktail(id)
}

class ImportCocktailUseCase(private val repository: CocktailRepository) {
    suspend operator fun invoke(url: String) = repository.importCocktail(url)
}

class CreateCocktailUseCase(private val repository: CocktailRepository) {
    suspend operator fun invoke(cocktail: CocktailMutationDto, images: List<ImageUploadDto>) =
        repository.createCocktail(cocktail, images)
}

class UpdateCocktailUseCase(private val repository: CocktailRepository) {
    suspend operator fun invoke(
        id: String,
        cocktail: CocktailMutationDto,
        images: List<ImageUploadDto>,
    ) = repository.updateCocktail(id, cocktail, images)
}

class DeleteCocktailUseCase(private val repository: CocktailRepository) {
    suspend operator fun invoke(id: String) = repository.deleteCocktail(id)
}

class AddCocktailToShoppingUseCase(private val repository: ShoppingRepository) {
    suspend operator fun invoke(cocktail: CocktailDto) {
        val current = repository.getState()
        val selectedCocktails =
            if (current.selectedCocktails.any { it.cocktailId == cocktail.id }) {
                current.selectedCocktails
            } else {
                current.selectedCocktails + SelectedCocktailDto(cocktailId = cocktail.id)
            }

        repository.saveState(current.copy(selectedCocktails = selectedCocktails))
    }
}
