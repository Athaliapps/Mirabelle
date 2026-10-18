package com.mirabelle.shared.di

import com.mirabelle.shared.repository.ArchiveRepository
import com.mirabelle.shared.repository.AuthRepository
import com.mirabelle.shared.repository.CocktailRepository
import com.mirabelle.shared.repository.CookingSessionRepository
import com.mirabelle.shared.repository.DinnerRepository
import com.mirabelle.shared.repository.DrinkRepository
import com.mirabelle.shared.repository.KtorArchiveRepository
import com.mirabelle.shared.repository.KtorAuthRepository
import com.mirabelle.shared.repository.KtorCocktailRepository
import com.mirabelle.shared.repository.KtorCookingSessionRepository
import com.mirabelle.shared.repository.KtorDinnerRepository
import com.mirabelle.shared.repository.KtorDrinkRepository
import com.mirabelle.shared.repository.KtorRecipeRepository
import com.mirabelle.shared.repository.KtorShoppingRepository
import com.mirabelle.shared.repository.KtorUserSettingsRepository
import com.mirabelle.shared.repository.KtorWineRepository
import com.mirabelle.shared.repository.RecipeRepository
import com.mirabelle.shared.repository.ShoppingRepository
import com.mirabelle.shared.repository.UserSettingsRepository
import com.mirabelle.shared.repository.WineRepository
import com.mirabelle.shared.usecase.AddCocktailToShoppingUseCase
import com.mirabelle.shared.usecase.AddDinnerToShoppingUseCase
import com.mirabelle.shared.usecase.AddMeasurementTokenUseCase
import com.mirabelle.shared.usecase.AddRecipeToShoppingUseCase
import com.mirabelle.shared.usecase.AddWineToShoppingUseCase
import com.mirabelle.shared.usecase.CreateCocktailUseCase
import com.mirabelle.shared.usecase.CreateDinnerUseCase
import com.mirabelle.shared.usecase.CreateDrinkUseCase
import com.mirabelle.shared.usecase.CreateRecipeUseCase
import com.mirabelle.shared.usecase.CreateWineUseCase
import com.mirabelle.shared.usecase.DeleteCocktailUseCase
import com.mirabelle.shared.usecase.DeleteCookingSessionUseCase
import com.mirabelle.shared.usecase.DeleteDinnerUseCase
import com.mirabelle.shared.usecase.DeleteDrinkUseCase
import com.mirabelle.shared.usecase.DeleteMeasurementTokenUseCase
import com.mirabelle.shared.usecase.DeleteRecipeUseCase
import com.mirabelle.shared.usecase.DeleteWineUseCase
import com.mirabelle.shared.usecase.EnrichDrinkUseCase
import com.mirabelle.shared.usecase.EnrichRecipeWinePairingNotesUseCase
import com.mirabelle.shared.usecase.EnrichWineUseCase
import com.mirabelle.shared.usecase.ExchangeOidcLoginUseCase
import com.mirabelle.shared.usecase.ExportArchiveUseCase
import com.mirabelle.shared.usecase.GetActiveCookingSessionUseCase
import com.mirabelle.shared.usecase.GetAuthSessionUseCase
import com.mirabelle.shared.usecase.GetCocktailDetailUseCase
import com.mirabelle.shared.usecase.GetCocktailsUseCase
import com.mirabelle.shared.usecase.GetCookingSessionUseCase
import com.mirabelle.shared.usecase.GetDinnerDetailUseCase
import com.mirabelle.shared.usecase.GetDinnersUseCase
import com.mirabelle.shared.usecase.GetDrinkDetailUseCase
import com.mirabelle.shared.usecase.GetDrinksUseCase
import com.mirabelle.shared.usecase.GetIngredientsUseCase
import com.mirabelle.shared.usecase.GetMeasurementTokensUseCase
import com.mirabelle.shared.usecase.GetRecipeDetailUseCase
import com.mirabelle.shared.usecase.GetRecipesUseCase
import com.mirabelle.shared.usecase.GetShoppingStateUseCase
import com.mirabelle.shared.usecase.GetUserSettingsUseCase
import com.mirabelle.shared.usecase.GetWineDetailUseCase
import com.mirabelle.shared.usecase.GetWinesUseCase
import com.mirabelle.shared.usecase.ImportArchiveUseCase
import com.mirabelle.shared.usecase.ImportCocktailUseCase
import com.mirabelle.shared.usecase.ImportRecipeUseCase
import com.mirabelle.shared.usecase.LogoutUseCase
import com.mirabelle.shared.usecase.MergeIngredientsUseCase
import com.mirabelle.shared.usecase.MergeShoppingListUseCase
import com.mirabelle.shared.usecase.ParseCookingTimersUseCase
import com.mirabelle.shared.usecase.RecognizeDrinkPhotoUseCase
import com.mirabelle.shared.usecase.RecognizeRecipePhotoUseCase
import com.mirabelle.shared.usecase.RecognizeWinePhotoUseCase
import com.mirabelle.shared.usecase.SaveShoppingStateUseCase
import com.mirabelle.shared.usecase.ScaleIngredientsUseCase
import com.mirabelle.shared.usecase.SearchIngredientsUseCase
import com.mirabelle.shared.usecase.StartCookingSessionUseCase
import com.mirabelle.shared.usecase.StartOidcLoginUseCase
import com.mirabelle.shared.usecase.UpdateCocktailUseCase
import com.mirabelle.shared.usecase.UpdateCookingProgressUseCase
import com.mirabelle.shared.usecase.UpdateDinnerUseCase
import com.mirabelle.shared.usecase.UpdateDrinkUseCase
import com.mirabelle.shared.usecase.UpdateIngredientNameUseCase
import com.mirabelle.shared.usecase.UpdateRecipeUseCase
import com.mirabelle.shared.usecase.UpdateUserSettingsUseCase
import com.mirabelle.shared.usecase.UpdateWineUseCase
import org.koin.dsl.module

// Route parameters include Strings; keep application configuration a distinct type.
data class ApiBaseUrl(val value: String)

val sharedModule = module {
    single<com.mirabelle.shared.repository.RecipeImageRepository> {
        com.mirabelle.shared.repository.KtorRecipeImageRepository(get(), get<ApiBaseUrl>().value)
    }
    factory { com.mirabelle.shared.usecase.RecipeImagesUseCase(get()) }
    single { provideHttpClient() }
    single { ApiBaseUrl(provideBaseUrl()) }

    // A detail-screen String parameter must never override the configured API URL.
    single<AuthRepository> { KtorAuthRepository(get(), get<ApiBaseUrl>().value) }
    single<RecipeRepository> { KtorRecipeRepository(get(), get<ApiBaseUrl>().value) }
    single<WineRepository> { KtorWineRepository(get(), get<ApiBaseUrl>().value) }
    single<DrinkRepository> { KtorDrinkRepository(get(), get<ApiBaseUrl>().value) }
    single<CocktailRepository> { KtorCocktailRepository(get(), get<ApiBaseUrl>().value) }
    single<ShoppingRepository> { KtorShoppingRepository(get(), get<ApiBaseUrl>().value) }
    single<DinnerRepository> { KtorDinnerRepository(get(), get<ApiBaseUrl>().value) }
    single<ArchiveRepository> { KtorArchiveRepository(get(), get<ApiBaseUrl>().value) }
    single<CookingSessionRepository> {
        KtorCookingSessionRepository(get(), get<ApiBaseUrl>().value)
    }
    single<UserSettingsRepository> { KtorUserSettingsRepository(get(), get<ApiBaseUrl>().value) }

    // Use cases
    factory { GetAuthSessionUseCase(get()) }
    factory { StartOidcLoginUseCase(get()) }
    factory { ExchangeOidcLoginUseCase(get()) }
    factory { LogoutUseCase(get()) }
    factory { GetUserSettingsUseCase(get()) }
    factory { UpdateUserSettingsUseCase(get()) }
    factory { GetRecipesUseCase(get()) }
    factory { GetRecipeDetailUseCase(get()) }
    factory { SearchIngredientsUseCase(get()) }
    factory { GetIngredientsUseCase(get()) }
    factory { GetMeasurementTokensUseCase(get()) }
    factory { AddMeasurementTokenUseCase(get()) }
    factory { DeleteMeasurementTokenUseCase(get()) }
    factory { MergeIngredientsUseCase(get()) }
    factory { UpdateIngredientNameUseCase(get()) }
    factory { ScaleIngredientsUseCase() }
    factory { ParseCookingTimersUseCase() }
    factory { CreateRecipeUseCase(get()) }
    single<com.mirabelle.shared.repository.VideoImportRepository> {
        com.mirabelle.shared.repository.KtorVideoImportRepository(get(), get<ApiBaseUrl>().value)
    }
    factory { ImportRecipeUseCase(get()) }
    factory { RecognizeRecipePhotoUseCase(get()) }
    factory { UpdateRecipeUseCase(get()) }
    factory { EnrichRecipeWinePairingNotesUseCase(get()) }
    factory { DeleteRecipeUseCase(get()) }
    factory { GetWinesUseCase(get()) }
    factory { GetWineDetailUseCase(get()) }
    factory { CreateWineUseCase(get()) }
    factory { UpdateWineUseCase(get()) }
    factory { DeleteWineUseCase(get()) }
    factory { EnrichWineUseCase(get()) }
    factory { EnrichDrinkUseCase(get()) }
    factory { RecognizeWinePhotoUseCase(get()) }
    factory { RecognizeDrinkPhotoUseCase(get()) }
    factory { MergeShoppingListUseCase(get()) }
    factory { GetShoppingStateUseCase(get()) }
    factory { SaveShoppingStateUseCase(get()) }
    factory { GetDinnersUseCase(get()) }
    factory { GetDinnerDetailUseCase(get()) }
    factory { CreateDinnerUseCase(get()) }
    factory { UpdateDinnerUseCase(get()) }
    factory { DeleteDinnerUseCase(get()) }
    factory { GetDrinksUseCase(get()) }
    factory { GetDrinkDetailUseCase(get()) }
    factory { CreateDrinkUseCase(get()) }
    factory { UpdateDrinkUseCase(get()) }
    factory { DeleteDrinkUseCase(get()) }
    factory { GetCocktailsUseCase(get()) }
    factory { GetCocktailDetailUseCase(get()) }
    factory { ImportCocktailUseCase(get()) }
    factory { CreateCocktailUseCase(get()) }
    factory { UpdateCocktailUseCase(get()) }
    factory { DeleteCocktailUseCase(get()) }
    factory { AddCocktailToShoppingUseCase(get()) }
    factory { AddDinnerToShoppingUseCase(get()) }
    factory { AddRecipeToShoppingUseCase(get()) }
    factory { AddWineToShoppingUseCase(get()) }
    factory { StartCookingSessionUseCase(get()) }
    factory { GetCookingSessionUseCase(get()) }
    factory { GetActiveCookingSessionUseCase(get()) }
    factory { UpdateCookingProgressUseCase(get()) }
    factory { DeleteCookingSessionUseCase(get()) }
    factory { ExportArchiveUseCase(get()) }
    factory { ImportArchiveUseCase(get()) }
}
