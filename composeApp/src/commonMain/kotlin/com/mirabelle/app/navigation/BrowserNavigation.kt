package com.mirabelle.app.navigation

import androidx.compose.runtime.Composable

expect fun initialBrowserRoute(): Route?

expect fun replaceBrowserRoute(route: Route)

@Composable expect fun BrowserRouteObserver(onRoute: (Route) -> Unit)

fun Route.toBrowserPath(): String =
    when (this) {
        is Route.RecipeList -> "/recipes"
        is Route.RecipeImages -> "/recipes/missing-images"
        is Route.ShoppingList -> "/shopping"
        is Route.WineCellar -> "/wines"
        is Route.DrinkCellar -> "/drinks"
        is Route.CocktailList -> "/cocktails"
        is Route.DinnerList -> "/dinners"
        is Route.Settings -> "/settings"
        is Route.IngredientManagement -> "/settings/ingredients"
        is Route.MeasurementTokens -> "/settings/measurement-tokens"
        is Route.RecipeDetail ->
            if (servings == null) "/recipes/${id.encodePathSegment()}"
            else "/recipes/${id.encodePathSegment()}/servings/$servings"
        is Route.WineDetail -> "/wines/${id.encodePathSegment()}"
        is Route.DrinkDetail -> "/drinks/${id.encodePathSegment()}"
        is Route.CocktailDetail -> "/cocktails/${id.encodePathSegment()}"
        is Route.DinnerDetail -> "/dinners/${id.encodePathSegment()}"
        is Route.RecipeCooking -> "/recipes/${id.encodePathSegment()}/cook/$servings"
        is Route.DinnerCooking -> "/dinners/${id.encodePathSegment()}/cook"
        is Route.RecipeForm ->
            id?.let { "/recipes/${it.encodePathSegment()}/edit" } ?: "/recipes/new"
        is Route.WineForm -> id?.let { "/wines/${it.encodePathSegment()}/edit" } ?: "/wines/new"
        is Route.DrinkForm -> id?.let { "/drinks/${it.encodePathSegment()}/edit" } ?: "/drinks/new"
        is Route.CocktailForm ->
            id?.let { "/cocktails/${it.encodePathSegment()}/edit" } ?: "/cocktails/new"
        is Route.DinnerForm ->
            id?.let { "/dinners/${it.encodePathSegment()}/edit" } ?: "/dinners/new"
    }

fun routeFromBrowserPath(path: String?): Route? {
    val withoutHash = path.orEmpty().removePrefix("#")
    val cleaned = withoutHash.substringBefore('?').removePrefix("/").trim('/')

    val parts = cleaned.split('/').filter { it.isNotBlank() }.map { it.decodePathSegment() }
    return when {
        parts.isEmpty() || parts == listOf("recipes") -> Route.RecipeList
        parts == listOf("shopping") -> Route.ShoppingList
        parts == listOf("wines") -> Route.WineCellar
        parts == listOf("drinks") -> Route.DrinkCellar
        parts == listOf("cocktails") -> Route.CocktailList
        parts == listOf("dinners") -> Route.DinnerList
        parts == listOf("settings") -> Route.Settings
        parts == listOf("settings", "ingredients") -> Route.IngredientManagement
        parts == listOf("settings", "measurement-tokens") -> Route.MeasurementTokens
        parts.size == 2 && parts[0] == "recipes" && parts[1] == "missing-images" ->
            Route.RecipeImages
        parts.size == 2 && parts[0] == "recipes" && parts[1] == "new" -> Route.RecipeForm()
        parts.size == 2 && parts[0] == "wines" && parts[1] == "new" -> Route.WineForm()
        parts.size == 2 && parts[0] == "drinks" && parts[1] == "new" -> Route.DrinkForm()
        parts.size == 2 && parts[0] == "cocktails" && parts[1] == "new" -> Route.CocktailForm()
        parts.size == 2 && parts[0] == "dinners" && parts[1] == "new" -> Route.DinnerForm()
        parts.size == 2 && parts[0] == "recipes" -> Route.RecipeDetail(parts[1])
        parts.size == 4 && parts[0] == "recipes" && parts[2] == "servings" ->
            parts[3].toIntOrNull()?.let { Route.RecipeDetail(parts[1], it) }
        parts.size == 4 && parts[0] == "recipes" && parts[2] == "cook" ->
            parts[3].toIntOrNull()?.let { Route.RecipeCooking(parts[1], it) }
        parts.size == 3 && parts[0] == "recipes" && parts[2] == "edit" -> Route.RecipeForm(parts[1])
        parts.size == 2 && parts[0] == "wines" -> Route.WineDetail(parts[1])
        parts.size == 3 && parts[0] == "wines" && parts[2] == "edit" -> Route.WineForm(parts[1])
        parts.size == 2 && parts[0] == "drinks" -> Route.DrinkDetail(parts[1])
        parts.size == 3 && parts[0] == "drinks" && parts[2] == "edit" -> Route.DrinkForm(parts[1])
        parts.size == 2 && parts[0] == "cocktails" -> Route.CocktailDetail(parts[1])
        parts.size == 3 && parts[0] == "cocktails" && parts[2] == "edit" ->
            Route.CocktailForm(parts[1])
        parts.size == 2 && parts[0] == "dinners" -> Route.DinnerDetail(parts[1])
        parts.size == 3 && parts[0] == "dinners" && parts[2] == "edit" -> Route.DinnerForm(parts[1])
        parts.size == 3 && parts[0] == "dinners" && parts[2] == "cook" ->
            Route.DinnerCooking(parts[1])
        else -> null
    }
}

fun Route.browserBackStack(): List<Route> =
    when (this) {
        is Route.RecipeList -> listOf(this)
        is Route.RecipeImages -> listOf(Route.RecipeList, this)
        is Route.RecipeDetail -> listOf(Route.RecipeList, this)
        is Route.RecipeForm ->
            id?.let { listOf(Route.RecipeList, Route.RecipeDetail(it), this) }
                ?: listOf(Route.RecipeList, this)
        is Route.RecipeCooking -> listOf(Route.RecipeList, Route.RecipeDetail(id, servings), this)
        is Route.ShoppingList -> listOf(this)
        is Route.WineCellar -> listOf(this)
        is Route.WineDetail -> listOf(Route.WineCellar, this)
        is Route.WineForm ->
            id?.let { listOf(Route.WineCellar, Route.WineDetail(it), this) }
                ?: listOf(Route.WineCellar, this)
        is Route.DrinkCellar -> listOf(this)
        is Route.DrinkDetail -> listOf(Route.DrinkCellar, this)
        is Route.DrinkForm ->
            id?.let { listOf(Route.DrinkCellar, Route.DrinkDetail(it), this) }
                ?: listOf(Route.DrinkCellar, this)
        is Route.CocktailList -> listOf(this)
        is Route.CocktailDetail -> listOf(Route.CocktailList, this)
        is Route.CocktailForm ->
            id?.let { listOf(Route.CocktailList, Route.CocktailDetail(it), this) }
                ?: listOf(Route.CocktailList, this)
        is Route.DinnerList -> listOf(this)
        is Route.DinnerDetail -> listOf(Route.DinnerList, this)
        is Route.DinnerForm ->
            id?.let { listOf(Route.DinnerList, Route.DinnerDetail(it), this) }
                ?: listOf(Route.DinnerList, this)
        is Route.DinnerCooking -> listOf(Route.DinnerList, Route.DinnerDetail(id), this)
        is Route.Settings -> listOf(this)
        is Route.IngredientManagement -> listOf(Route.Settings, this)
        is Route.MeasurementTokens -> listOf(Route.Settings, this)
    }

private fun String.encodePathSegment(): String =
    encodeToByteArray().joinToString("") { byte ->
        val value = byte.toInt() and 0xff
        if (
            (value in 'A'.code..'Z'.code) ||
                (value in 'a'.code..'z'.code) ||
                (value in '0'.code..'9'.code) ||
                value == '-'.code ||
                value == '_'.code ||
                value == '.'.code ||
                value == '~'.code
        ) {
            value.toChar().toString()
        } else {
            "%${value.toString(16).uppercase().padStart(2, '0')}"
        }
    }

private fun String.decodePathSegment(): String {
    if ('%' !in this) return this
    val bytes = mutableListOf<Byte>()
    var index = 0
    while (index < length) {
        val char = this[index]
        if (char == '%' && index + 2 < length) {
            val value = substring(index + 1, index + 3).toIntOrNull(16)
            if (value != null) {
                bytes.add(value.toByte())
                index += 3
                continue
            }
        }
        char.toString().encodeToByteArray().forEach(bytes::add)
        index++
    }
    return bytes.toByteArray().decodeToString()
}
