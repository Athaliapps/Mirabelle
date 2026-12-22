package com.mirabelle.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.nav_cocktails
import mirabelle.composeapp.generated.resources.nav_dinners
import mirabelle.composeapp.generated.resources.nav_drinks
import mirabelle.composeapp.generated.resources.nav_recipes
import mirabelle.composeapp.generated.resources.nav_settings
import mirabelle.composeapp.generated.resources.nav_shopping
import mirabelle.composeapp.generated.resources.nav_wine_cellar
import org.jetbrains.compose.resources.StringResource

enum class TopLevelDestination(val route: Route, val icon: ImageVector, val label: StringResource) {
    Recipes(Route.RecipeList, Icons.Outlined.RestaurantMenu, Res.string.nav_recipes),
    Wine(Route.WineCellar, Icons.Outlined.WineBar, Res.string.nav_wine_cellar),
    Drinks(Route.DrinkCellar, Icons.Outlined.Liquor, Res.string.nav_drinks),
    Cocktails(Route.CocktailList, Icons.Outlined.LocalBar, Res.string.nav_cocktails),
    Shopping(Route.ShoppingList, Icons.Outlined.ShoppingCart, Res.string.nav_shopping),
    Dinners(Route.DinnerList, Icons.Outlined.DinnerDining, Res.string.nav_dinners),
    Settings(Route.Settings, Icons.Outlined.Settings, Res.string.nav_settings);

    val testTag: String
        get() = if (this == Wine) "nav-wines" else "nav-${name.lowercase()}"
}
