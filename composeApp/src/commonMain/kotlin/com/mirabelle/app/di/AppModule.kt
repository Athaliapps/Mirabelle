package com.mirabelle.app.di

import com.mirabelle.app.ui.auth.AuthSessionViewModel
import com.mirabelle.app.ui.cocktails.CocktailDetailViewModel
import com.mirabelle.app.ui.cocktails.CocktailFormViewModel
import com.mirabelle.app.ui.cocktails.CocktailListViewModel
import com.mirabelle.app.ui.cooking.CookingModeViewModel
import com.mirabelle.app.ui.dinners.DinnerDetailViewModel
import com.mirabelle.app.ui.dinners.DinnerFormViewModel
import com.mirabelle.app.ui.dinners.DinnerListViewModel
import com.mirabelle.app.ui.drinks.DrinkCellarViewModel
import com.mirabelle.app.ui.drinks.DrinkDetailViewModel
import com.mirabelle.app.ui.drinks.DrinkFormViewModel
import com.mirabelle.app.ui.recipes.RecipeDetailViewModel
import com.mirabelle.app.ui.recipes.RecipeFormViewModel
import com.mirabelle.app.ui.recipes.RecipeListViewModel
import com.mirabelle.app.ui.settings.IngredientManagementViewModel
import com.mirabelle.app.ui.settings.MeasurementTokensViewModel
import com.mirabelle.app.ui.settings.SettingsViewModel
import com.mirabelle.app.ui.shopping.ShoppingListViewModel
import com.mirabelle.app.ui.wine.WineCellarViewModel
import com.mirabelle.app.ui.wine.WineDetailViewModel
import com.mirabelle.app.ui.wine.WineFormViewModel
import com.mirabelle.shared.di.sharedModule
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appModule = module {
    viewModelOf(::AuthSessionViewModel)
    viewModelOf(::RecipeListViewModel)
    viewModel { com.mirabelle.app.ui.recipes.RecipeImageSearchViewModel(get(), get()) }
    viewModelOf(::ShoppingListViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::IngredientManagementViewModel)
    viewModelOf(::MeasurementTokensViewModel)
    viewModelOf(::WineCellarViewModel)
    viewModelOf(::DrinkCellarViewModel)
    viewModelOf(::CocktailListViewModel)
    viewModelOf(::DinnerListViewModel)
    viewModel { params ->
        RecipeDetailViewModel(
            recipeId = params.get(),
            initialServings = params.getOrNull(),
            getRecipeDetail = get(),
            scaleIngredients = get(),
            addRecipeToShopping = get(),
        )
    }
    viewModel { params ->
        WineDetailViewModel(
            wineId = params.get(),
            getWineDetail = get(),
            updateWine = get(),
            addWineToShopping = get(),
        )
    }
    viewModel { params -> DrinkDetailViewModel(drinkId = params.get(), getDrinkDetail = get()) }
    viewModel { params ->
        CocktailDetailViewModel(
            cocktailId = params.get(),
            getCocktailDetail = get(),
            addCocktailToShopping = get(),
        )
    }
    viewModel { params ->
        DinnerDetailViewModel(
            dinnerId = params.get(),
            getDinnerDetail = get(),
            addDinnerToShopping = get(),
        )
    }
    viewModel { params ->
        CookingModeViewModel(
            source = params.get(),
            requestedServings = params.get(),
            getRecipeDetail = get(),
            getDinnerDetail = get(),
            startCookingSession = get(),
            updateCookingProgress = get(),
            scaleIngredients = get(),
        )
    }
    viewModel { params ->
        RecipeFormViewModel(
            recipeId = params.getOrNull(),
            getRecipeDetail = get(),
            createRecipe = get(),
            importRecipe = get(),
            videoRepository = get(),
            fetchPublicVideo =
                if (com.mirabelle.app.video.supportsPublicVideoLinks) get() else null,
            updateRecipe = get(),
            deleteRecipe = get(),
            enrichWinePairingNotes = get(),
            recognizeRecipePhoto = get(),
        )
    }
    viewModel { params ->
        WineFormViewModel(
            wineId = params.getOrNull(),
            getWineDetail = get(),
            createWine = get(),
            updateWine = get(),
            deleteWine = get(),
            enrichWine = get(),
            recognizeWinePhoto = get(),
        )
    }
    viewModel { params ->
        DrinkFormViewModel(
            drinkId = params.getOrNull(),
            getDrinkDetail = get(),
            createDrink = get(),
            updateDrink = get(),
            deleteDrink = get(),
            enrichDrink = get(),
            recognizeDrinkPhoto = get(),
        )
    }
    viewModel { params ->
        CocktailFormViewModel(
            cocktailId = params.getOrNull(),
            getCocktailDetail = get(),
            importCocktail = get(),
            createCocktail = get(),
            updateCocktail = get(),
            deleteCocktail = get(),
        )
    }
    viewModel { params ->
        DinnerFormViewModel(
            dinnerId = params.getOrNull(),
            getDinnerDetail = get(),
            createDinner = get(),
            updateDinner = get(),
            deleteDinner = get(),
            getRecipes = get(),
            getWines = get(),
            getDrinks = get(),
        )
    }
}

val allModules = listOf(sharedModule, appModule)
