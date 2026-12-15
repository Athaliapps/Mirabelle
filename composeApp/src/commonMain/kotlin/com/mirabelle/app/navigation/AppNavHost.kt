package com.mirabelle.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.mirabelle.app.ui.cocktails.CocktailDetailScreen
import com.mirabelle.app.ui.cocktails.CocktailFormScreen
import com.mirabelle.app.ui.cocktails.CocktailListScreen
import com.mirabelle.app.ui.cooking.DinnerCookingScreen
import com.mirabelle.app.ui.cooking.RecipeCookingScreen
import com.mirabelle.app.ui.dinners.DinnerDetailScreen
import com.mirabelle.app.ui.dinners.DinnerFormScreen
import com.mirabelle.app.ui.dinners.DinnerListScreen
import com.mirabelle.app.ui.drinks.DrinkCellarScreen
import com.mirabelle.app.ui.drinks.DrinkDetailScreen
import com.mirabelle.app.ui.drinks.DrinkFormScreen
import com.mirabelle.app.ui.recipes.RecipeDetailScreen
import com.mirabelle.app.ui.recipes.RecipeFormScreen
import com.mirabelle.app.ui.recipes.RecipeListScreen
import com.mirabelle.app.ui.settings.IngredientManagementScreen
import com.mirabelle.app.ui.settings.MeasurementTokensScreen
import com.mirabelle.app.ui.settings.SettingsScreen
import com.mirabelle.app.ui.shopping.ShoppingListScreen
import com.mirabelle.app.ui.wine.WineCellarScreen
import com.mirabelle.app.ui.wine.WineDetailScreen
import com.mirabelle.app.ui.wine.WineFormScreen

@Composable
fun AppNavHost(
    backStack: NavBackStack<NavKey>,
    onLogout: () -> Unit,
    onManageAccount: (() -> Unit)? = null,
) {
    var recipeListRefreshKey by remember { mutableIntStateOf(0) }
    var recipeDetailRefreshKey by remember { mutableIntStateOf(0) }
    var wineListRefreshKey by remember { mutableIntStateOf(0) }
    var wineDetailRefreshKey by remember { mutableIntStateOf(0) }
    var drinkListRefreshKey by remember { mutableIntStateOf(0) }
    var drinkDetailRefreshKey by remember { mutableIntStateOf(0) }
    var cocktailListRefreshKey by remember { mutableIntStateOf(0) }
    var cocktailDetailRefreshKey by remember { mutableIntStateOf(0) }
    var dinnerListRefreshKey by remember { mutableIntStateOf(0) }
    var dinnerDetailRefreshKey by remember { mutableIntStateOf(0) }
    var shoppingListRefreshKey by remember { mutableIntStateOf(0) }

    val recipeImagesViewModel: com.mirabelle.app.ui.recipes.RecipeImageSearchViewModel =
        org.koin.compose.viewmodel.koinViewModel(key = "recipe-images")
    androidx.compose.runtime.LaunchedEffect(backStack.lastOrNull()) {
        if (backStack.lastOrNull() != Route.RecipeImages) recipeImagesViewModel.close()
    }
    com.mirabelle.app.video.SharedRecipePrompt(backStack.lastOrNull()) { shareId ->
        backStack.add(Route.RecipeForm(shareId = shareId))
    }
    NavDisplay(
        backStack = backStack,
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        popTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        predictivePopTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        entryProvider =
            entryProvider {
                entry<Route.RecipeList> {
                    RecipeListScreen(
                        refreshKey = recipeListRefreshKey,
                        onRecipeTap = { recipeId -> backStack.add(Route.RecipeDetail(recipeId)) },
                        onNewRecipe = { backStack.add(Route.RecipeForm(null)) },
                        onEdit = { recipeId -> backStack.add(Route.RecipeForm(recipeId)) },
                    )
                }
                entry<Route.RecipeImages> {
                    com.mirabelle.app.ui.recipes.RecipeImageSearchScreen(
                        viewModel = recipeImagesViewModel,
                        onDone = {
                            backStack.removeLastOrNull()
                            recipeListRefreshKey++
                        },
                    )
                }
                entry<Route.ShoppingList> { _ ->
                    ShoppingListScreen(refreshKey = shoppingListRefreshKey)
                }
                entry<Route.WineCellar> { _ ->
                    WineCellarScreen(
                        refreshKey = wineListRefreshKey,
                        onWineTap = { wineId -> backStack.add(Route.WineDetail(wineId)) },
                        onNewWine = { backStack.add(Route.WineForm(null)) },
                        onEdit = { wineId -> backStack.add(Route.WineForm(wineId)) },
                    )
                }
                entry<Route.DrinkCellar> { _ ->
                    DrinkCellarScreen(
                        refreshKey = drinkListRefreshKey,
                        onDrinkTap = { drinkId -> backStack.add(Route.DrinkDetail(drinkId)) },
                        onNewDrink = { backStack.add(Route.DrinkForm(null)) },
                    )
                }
                entry<Route.CocktailList> {
                    CocktailListScreen(
                        refreshKey = cocktailListRefreshKey,
                        onCocktailTap = { cocktailId ->
                            backStack.add(Route.CocktailDetail(cocktailId))
                        },
                        onNewCocktail = { backStack.add(Route.CocktailForm(null)) },
                        onEdit = { cocktailId -> backStack.add(Route.CocktailForm(cocktailId)) },
                    )
                }
                entry<Route.DinnerList> {
                    DinnerListScreen(
                        refreshKey = dinnerListRefreshKey,
                        onDinnerTap = { dinnerId -> backStack.add(Route.DinnerDetail(dinnerId)) },
                        onNewDinner = { backStack.add(Route.DinnerForm(null)) },
                        onEdit = { dinnerId -> backStack.add(Route.DinnerForm(dinnerId)) },
                    )
                }
                entry<Route.Settings> { _ ->
                    SettingsScreen(
                        onFindImages = { backStack.add(Route.RecipeImages) },
                        onIngredientsClick = { backStack.add(Route.IngredientManagement) },
                        onMeasurementTokensClick = { backStack.add(Route.MeasurementTokens) },
                        onLogout = onLogout,
                        onManageAccount = onManageAccount,
                        onDataChanged = {
                            recipeListRefreshKey++
                            recipeDetailRefreshKey++
                            wineListRefreshKey++
                            wineDetailRefreshKey++
                            drinkListRefreshKey++
                            drinkDetailRefreshKey++
                            cocktailListRefreshKey++
                            cocktailDetailRefreshKey++
                            dinnerListRefreshKey++
                            dinnerDetailRefreshKey++
                            shoppingListRefreshKey++
                        },
                    )
                }
                entry<Route.IngredientManagement> { _ ->
                    IngredientManagementScreen(onBack = { backStack.removeLastOrNull() })
                }
                entry<Route.MeasurementTokens> { _ ->
                    MeasurementTokensScreen(onBack = { backStack.removeLastOrNull() })
                }
                entry<Route.RecipeDetail> { key ->
                    RecipeDetailScreen(
                        recipeId = key.id,
                        initialServings = key.servings,
                        refreshKey = recipeDetailRefreshKey,
                        onBack = { backStack.removeLastOrNull() },
                        onEdit = { recipeId -> backStack.add(Route.RecipeForm(recipeId)) },
                        onCook = { recipeId, servings ->
                            backStack.add(Route.RecipeCooking(recipeId, servings))
                        },
                        onShoppingListChanged = { shoppingListRefreshKey++ },
                    )
                }
                entry<Route.WineDetail> { key ->
                    WineDetailScreen(
                        wineId = key.id,
                        refreshKey = wineDetailRefreshKey,
                        onBack = { backStack.removeLastOrNull() },
                        onEdit = { wineId -> backStack.add(Route.WineForm(wineId)) },
                        onShoppingListChanged = { shoppingListRefreshKey++ },
                    )
                }
                entry<Route.DrinkDetail> { key ->
                    DrinkDetailScreen(
                        drinkId = key.id,
                        refreshKey = drinkDetailRefreshKey,
                        onBack = { backStack.removeLastOrNull() },
                        onEdit = { drinkId -> backStack.add(Route.DrinkForm(drinkId)) },
                    )
                }
                entry<Route.CocktailDetail> { key ->
                    CocktailDetailScreen(
                        cocktailId = key.id,
                        refreshKey = cocktailDetailRefreshKey,
                        onBack = { backStack.removeLastOrNull() },
                        onEdit = { cocktailId -> backStack.add(Route.CocktailForm(cocktailId)) },
                        onShoppingListChanged = { shoppingListRefreshKey++ },
                    )
                }
                entry<Route.DinnerDetail> { key ->
                    DinnerDetailScreen(
                        dinnerId = key.id,
                        refreshKey = dinnerDetailRefreshKey,
                        onBack = { backStack.removeLastOrNull() },
                        onEdit = { dinnerId -> backStack.add(Route.DinnerForm(dinnerId)) },
                        onRecipeTap = { recipeId, servings ->
                            backStack.add(Route.RecipeDetail(recipeId, servings))
                        },
                        onCook = { dinnerId -> backStack.add(Route.DinnerCooking(dinnerId)) },
                        onShoppingListChanged = { shoppingListRefreshKey++ },
                    )
                }
                entry<Route.RecipeCooking> { key ->
                    RecipeCookingScreen(
                        recipeId = key.id,
                        servings = key.servings,
                        onBack = { backStack.removeLastOrNull() },
                    )
                }
                entry<Route.DinnerCooking> { key ->
                    DinnerCookingScreen(
                        dinnerId = key.id,
                        onBack = { backStack.removeLastOrNull() },
                    )
                }
                entry<Route.RecipeForm> { key ->
                    RecipeFormScreen(
                        recipeId = key.id,
                        shareId = key.shareId,
                        onDone = {
                            backStack.removeLastOrNull()
                            recipeListRefreshKey++
                            key.id?.let { recipeDetailRefreshKey++ }
                        },
                        onDeleted = {
                            backStack.removeLastOrNull()
                            if (key.id != null) backStack.removeLastOrNull()
                            recipeListRefreshKey++
                        },
                    )
                }
                entry<Route.WineForm> { key ->
                    WineFormScreen(
                        wineId = key.id,
                        onDone = {
                            backStack.removeLastOrNull()
                            wineListRefreshKey++
                            key.id?.let { wineDetailRefreshKey++ }
                        },
                        onDeleted = {
                            backStack.removeLastOrNull()
                            if (key.id != null) backStack.removeLastOrNull()
                            wineListRefreshKey++
                        },
                    )
                }
                entry<Route.DrinkForm> { key ->
                    DrinkFormScreen(
                        drinkId = key.id,
                        onDone = {
                            backStack.removeLastOrNull()
                            drinkListRefreshKey++
                            key.id?.let { drinkDetailRefreshKey++ }
                        },
                        onDeleted = {
                            backStack.removeLastOrNull()
                            if (key.id != null) backStack.removeLastOrNull()
                            drinkListRefreshKey++
                        },
                    )
                }
                entry<Route.CocktailForm> { key ->
                    CocktailFormScreen(
                        cocktailId = key.id,
                        onDone = {
                            backStack.removeLastOrNull()
                            cocktailListRefreshKey++
                            key.id?.let { cocktailDetailRefreshKey++ }
                        },
                        onDeleted = {
                            backStack.removeLastOrNull()
                            if (key.id != null) backStack.removeLastOrNull()
                            cocktailListRefreshKey++
                        },
                    )
                }
                entry<Route.DinnerForm> { key ->
                    DinnerFormScreen(
                        dinnerId = key.id,
                        onDone = {
                            backStack.removeLastOrNull()
                            dinnerListRefreshKey++
                            key.id?.let { dinnerDetailRefreshKey++ }
                        },
                        onDeleted = {
                            backStack.removeLastOrNull()
                            if (key.id != null) backStack.removeLastOrNull()
                            dinnerListRefreshKey++
                        },
                    )
                }
            },
    )
}
