package com.mirabelle.server.archive

import com.mirabelle.server.db.dao.CocktailDao
import com.mirabelle.server.db.dao.DinnerDao
import com.mirabelle.server.db.dao.DrinkDao
import com.mirabelle.server.db.dao.IngredientNames
import com.mirabelle.server.db.dao.RecipeDao
import com.mirabelle.server.db.dao.RecipeImportSettingsDao
import com.mirabelle.server.db.dao.ShoppingDao
import com.mirabelle.server.db.dao.WineDao
import com.mirabelle.server.db.tables.CocktailIngredientsTable
import com.mirabelle.server.db.tables.CocktailStepsTable
import com.mirabelle.server.db.tables.CocktailsTable
import com.mirabelle.server.db.tables.CookingSessionsTable
import com.mirabelle.server.db.tables.DinnerCourseDrinksTable
import com.mirabelle.server.db.tables.DinnerCourseWinesTable
import com.mirabelle.server.db.tables.DinnerCoursesTable
import com.mirabelle.server.db.tables.DinnerFreeItemsTable
import com.mirabelle.server.db.tables.DinnersTable
import com.mirabelle.server.db.tables.DrinksTable
import com.mirabelle.server.db.tables.ImagesTable
import com.mirabelle.server.db.tables.IngredientAliasesTable
import com.mirabelle.server.db.tables.IngredientsTable
import com.mirabelle.server.db.tables.RecipeIngredientsTable
import com.mirabelle.server.db.tables.RecipeMeasurementTokensTable
import com.mirabelle.server.db.tables.RecipesTable
import com.mirabelle.server.db.tables.ShoppingStateTable
import com.mirabelle.server.db.tables.StepImagesTable
import com.mirabelle.server.db.tables.StepsTable
import com.mirabelle.server.db.tables.WinesTable
import com.mirabelle.shared.dto.ArchiveCountsDto
import com.mirabelle.shared.dto.ArchiveImportSkippedItemDto
import com.mirabelle.shared.dto.ArchiveImportSummaryDto
import com.mirabelle.shared.dto.ArchiveManifestDto
import com.mirabelle.shared.dto.CocktailArchiveDto
import com.mirabelle.shared.dto.CocktailArchiveItemDto
import com.mirabelle.shared.dto.CocktailMutationDto
import com.mirabelle.shared.dto.CookingSessionArchiveDto
import com.mirabelle.shared.dto.CookingSessionArchiveItemDto
import com.mirabelle.shared.dto.DinnerArchiveDto
import com.mirabelle.shared.dto.DinnerArchiveItemDto
import com.mirabelle.shared.dto.DinnerCourseArchiveItemDto
import com.mirabelle.shared.dto.DinnerCourseMutationDto
import com.mirabelle.shared.dto.DinnerFreeItemArchiveItemDto
import com.mirabelle.shared.dto.DinnerFreeItemMutationDto
import com.mirabelle.shared.dto.DinnerMutationDto
import com.mirabelle.shared.dto.DrinkArchiveDto
import com.mirabelle.shared.dto.DrinkArchiveItemDto
import com.mirabelle.shared.dto.DrinkMutationDto
import com.mirabelle.shared.dto.ImportModeDto
import com.mirabelle.shared.dto.IngredientAliasArchiveItemDto
import com.mirabelle.shared.dto.IngredientArchiveDto
import com.mirabelle.shared.dto.IngredientArchiveItemDto
import com.mirabelle.shared.dto.MeasurementTokenDto
import com.mirabelle.shared.dto.RecipeImportSettingsArchiveDto
import com.mirabelle.shared.dto.ShoppingArchiveDto
import com.mirabelle.shared.dto.ShoppingStateDto
import com.mirabelle.shared.dto.WineArchiveDto
import com.mirabelle.shared.dto.WineArchiveItemDto
import com.mirabelle.shared.dto.WineMutationDto
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipOutputStream
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

class ArchiveService
internal constructor(
    private val recipeDao: RecipeDao,
    private val wineDao: WineDao,
    private val drinkDao: DrinkDao,
    private val cocktailDao: CocktailDao,
    private val dinnerDao: DinnerDao,
    private val shoppingDao: ShoppingDao,
    private val recipeImportSettingsDao: RecipeImportSettingsDao,
    private val mediaStore: ArchiveMediaStore,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }
    private val recipeJsonLd =
        RecipeJsonLdArchiveAdapter(
            mediaStore = mediaStore,
            ingredientExists = ::ingredientExists,
            resolveOrCreateIngredient = ::resolveOrCreateIngredient,
        )

    fun exportArchive(): ByteArray {
        val recipes = recipeDao.getAll()
        val wines = wineDao.getAll()
        val drinks = drinkDao.getAll()
        val cocktails = cocktailDao.getAll()
        val dinners = dinnerDao.getAll()
        val shopping = shoppingDao.getState()
        val ingredients = exportIngredients()
        val recipeImportSettings =
            RecipeImportSettingsArchiveDto(
                measurementTokens = recipeImportSettingsDao.measurementTokens()
            )
        val cookingSessions = exportCookingSessions()
        val mediaCounter = ArchiveMediaCounter()
        val bytes = ByteArrayOutputStream()

        ZipOutputStream(bytes).use { zip ->
            recipes.forEach { recipe ->
                zip.writeJson(
                    "recipes/${recipe.id}.jsonld",
                    recipeJsonLd.export(recipe, zip, mediaCounter).toString(),
                )
            }
            zip.writeJson(
                "wines.json",
                json.encodeToString(
                    WineArchiveDto(
                        items =
                            wines.map { wine ->
                                WineArchiveItemDto(
                                    id = wine.id,
                                    name = wine.name,
                                    producer = wine.producer,
                                    region = wine.region,
                                    country = wine.country,
                                    type = wine.type,
                                    vintage = wine.vintage,
                                    rating = wine.rating,
                                    color = wine.color,
                                    organo = wine.organo,
                                    nose = wine.nose,
                                    palate = wine.palate,
                                    pairings = wine.pairings,
                                    notes = wine.notes,
                                    image =
                                        mediaStore.addMedia(
                                            zip,
                                            wine.image,
                                            "media/wines/${wine.id}.webp",
                                            mediaCounter,
                                        ),
                                    imageId = wine.image?.id,
                                )
                            }
                    )
                ),
            )
            zip.writeJson(
                "drinks.json",
                json.encodeToString(
                    DrinkArchiveDto(
                        items =
                            drinks.map { drink ->
                                DrinkArchiveItemDto(
                                    id = drink.id,
                                    name = drink.name,
                                    producer = drink.producer,
                                    category = drink.category,
                                    origin = drink.origin,
                                    abv = drink.abv,
                                    rating = drink.rating,
                                    pairings = drink.pairings,
                                    notes = drink.notes,
                                    image =
                                        mediaStore.addMedia(
                                            zip,
                                            drink.image,
                                            "media/drinks/${drink.id}.webp",
                                            mediaCounter,
                                        ),
                                    imageId = drink.image?.id,
                                )
                            }
                    )
                ),
            )
            zip.writeJson(
                "cocktails.json",
                json.encodeToString(
                    CocktailArchiveDto(
                        items =
                            cocktails.map { cocktail ->
                                CocktailArchiveItemDto(
                                    id = cocktail.id,
                                    name = cocktail.name,
                                    description = cocktail.description,
                                    rating = cocktail.rating,
                                    notes = cocktail.notes,
                                    image =
                                        mediaStore.addMedia(
                                            zip,
                                            cocktail.image,
                                            "media/cocktails/${cocktail.id}.webp",
                                            mediaCounter,
                                        ),
                                    imageId = cocktail.image?.id,
                                    ingredients = cocktail.ingredients,
                                    steps = cocktail.steps,
                                )
                            }
                    )
                ),
            )
            zip.writeJson(
                "dinners.json",
                json.encodeToString(DinnerArchiveDto(items = dinners.map { it.toArchiveItem() })),
            )
            zip.writeJson(
                "shopping.json",
                json.encodeToString(ShoppingArchiveDto(state = shopping)),
            )
            zip.writeJson("ingredients.json", json.encodeToString(ingredients))
            zip.writeJson("recipe-import-settings.json", json.encodeToString(recipeImportSettings))
            zip.writeJson("cooking-sessions.json", json.encodeToString(cookingSessions))
            zip.writeJson(
                "manifest.json",
                json.encodeToString(
                    ArchiveManifestDto(
                        exportedAt = Instant.now().toString(),
                        counts =
                            ArchiveCountsDto(
                                recipes = recipes.size,
                                wines = wines.size,
                                drinks = drinks.size,
                                cocktails = cocktails.size,
                                dinners = dinners.size,
                                shoppingSelections =
                                    shopping.selectedRecipes.size +
                                        shopping.selectedCocktails.size +
                                        shopping.selectedWines.size +
                                        shopping.extraItems.size,
                                ingredients = ingredients.ingredients.size,
                                ingredientAliases = ingredients.aliases.size,
                                measurementTokens = recipeImportSettings.measurementTokens.size,
                                cookingSessions = cookingSessions.items.size,
                                media = mediaCounter.count,
                            ),
                    )
                ),
            )
        }
        return bytes.toByteArray()
    }

    fun importArchive(
        bytes: ByteArray,
        mode: ImportModeDto = ImportModeDto.Merge,
    ): ArchiveImportSummaryDto {
        val entries = bytes.readArchiveEntries()
        val version = archiveVersion(entries)
        require(version <= 3) { "Unsupported archive version: $version" }

        val oldImagePaths =
            if (mode == ImportModeDto.Replace) {
                validateReplaceArchive(entries)
                clearDomainData()
            } else {
                emptyList()
            }

        val summary = ImportAccumulator()
        importIngredients(entries, summary)
        importRecipeImportSettings(entries, summary)
        importRecipes(entries, summary, mode)
        importWines(entries, summary, mode)
        importDrinks(entries, summary, mode)
        importCocktails(entries, summary, mode)
        importDinners(entries, summary, mode)
        importShopping(entries, summary, mode)
        importCookingSessions(entries, summary, mode)

        if (!entries.containsKey("recipe-import-settings.json") && mode == ImportModeDto.Replace) {
            recipeImportSettingsDao.ensureDefaultMeasurementTokens()
        }
        if (mode == ImportModeDto.Replace) {
            mediaStore.deleteUnreferencedOldMedia(oldImagePaths)
        }

        return summary.toSummary()
    }

    private fun validateReplaceArchive(entries: Map<String, ByteArray>) {
        val recipeIds = mutableSetOf<String>()
        val wineIds = mutableSetOf<String>()
        val drinkIds = mutableSetOf<String>()
        val cocktailIds = mutableSetOf<String>()
        val dinnerIds = mutableSetOf<String>()

        entries["manifest.json"]?.let { manifest ->
            runCatching { json.decodeFromString<ArchiveManifestDto>(manifest.decodeToString()) }
                .getOrElse { throw IllegalArgumentException("Malformed manifest.json") }
        }
        entries
            .filterKeys { it.startsWith("recipes/") && it.endsWith(".jsonld") }
            .forEach { (path, content) ->
                val recipeJson =
                    runCatching { json.parseToJsonElement(content.decodeToString()).jsonObject }
                        .getOrElse { throw IllegalArgumentException("Malformed recipe: $path") }
                recipeJsonLd.validateMediaReferences(recipeJson, entries)
                recipeJsonLd.recipeId(recipeJson)?.let(recipeIds::add)
            }
        entries["wines.json"]?.let { archiveBytes ->
            val archive =
                runCatching { json.decodeFromString<WineArchiveDto>(archiveBytes.decodeToString()) }
                    .getOrElse { throw IllegalArgumentException("Malformed wines.json") }
            archive.items.forEach {
                it.id.takeIf(String::isNotBlank)?.let(wineIds::add)
                it.image?.let { path -> mediaStore.validateMediaReference(path, entries) }
            }
        }
        entries["drinks.json"]?.let { archiveBytes ->
            val archive =
                runCatching {
                        json.decodeFromString<DrinkArchiveDto>(archiveBytes.decodeToString())
                    }
                    .getOrElse { throw IllegalArgumentException("Malformed drinks.json") }
            archive.items.forEach {
                it.id.takeIf(String::isNotBlank)?.let(drinkIds::add)
                it.image?.let { path -> mediaStore.validateMediaReference(path, entries) }
            }
        }
        entries["cocktails.json"]?.let { archiveBytes ->
            val archive =
                runCatching {
                        json.decodeFromString<CocktailArchiveDto>(archiveBytes.decodeToString())
                    }
                    .getOrElse { throw IllegalArgumentException("Malformed cocktails.json") }
            archive.items.forEach {
                it.id.takeIf(String::isNotBlank)?.let(cocktailIds::add)
                it.image?.let { path -> mediaStore.validateMediaReference(path, entries) }
            }
        }
        entries["dinners.json"]?.let {
            val archive =
                runCatching { json.decodeFromString<DinnerArchiveDto>(it.decodeToString()) }
                    .getOrElse { throw IllegalArgumentException("Malformed dinners.json") }
            archive.items.forEach { dinner ->
                dinner.id.takeIf(String::isNotBlank)?.let(dinnerIds::add)
                dinner.courses.forEach { course ->
                    require(course.recipeId in recipeIds) {
                        "Dinner references a missing recipe: ${course.recipeId}"
                    }
                    course.wineIds.forEach { wineId ->
                        require(wineId in wineIds) { "Dinner references a missing wine: $wineId" }
                    }
                    course.drinkIds.forEach { drinkId ->
                        require(drinkId in drinkIds) {
                            "Dinner references a missing drink: $drinkId"
                        }
                    }
                }
            }
        }
        entries["shopping.json"]?.let {
            val archive =
                runCatching { json.decodeFromString<ShoppingArchiveDto>(it.decodeToString()) }
                    .getOrElse { throw IllegalArgumentException("Malformed shopping.json") }
            archive.state.selectedRecipes.forEach { selection ->
                require(selection.recipeId in recipeIds) {
                    "Shopping list references a missing recipe: ${selection.recipeId}"
                }
            }
            archive.state.selectedWines.forEach { selection ->
                require(selection.wineId in wineIds) {
                    "Shopping list references a missing wine: ${selection.wineId}"
                }
            }
            archive.state.selectedCocktails.forEach { selection ->
                require(selection.cocktailId in cocktailIds) {
                    "Shopping list references a missing cocktail: ${selection.cocktailId}"
                }
            }
        }
        entries["ingredients.json"]?.let {
            runCatching { json.decodeFromString<IngredientArchiveDto>(it.decodeToString()) }
                .getOrElse { throw IllegalArgumentException("Malformed ingredients.json") }
        }
        entries["recipe-import-settings.json"]?.let {
            runCatching {
                    json.decodeFromString<RecipeImportSettingsArchiveDto>(it.decodeToString())
                }
                .getOrElse {
                    throw IllegalArgumentException("Malformed recipe-import-settings.json")
                }
        }
        entries["cooking-sessions.json"]?.let {
            val archive =
                runCatching { json.decodeFromString<CookingSessionArchiveDto>(it.decodeToString()) }
                    .getOrElse { throw IllegalArgumentException("Malformed cooking-sessions.json") }
            archive.items.forEach { session ->
                when (session.sourceType) {
                    "recipe" ->
                        require(session.sourceId in recipeIds) {
                            "Cooking session references a missing recipe: ${session.sourceId}"
                        }
                    "dinner" ->
                        require(session.sourceId in dinnerIds) {
                            "Cooking session references a missing dinner: ${session.sourceId}"
                        }
                    else ->
                        throw IllegalArgumentException(
                            "Cooking session has unsupported source: ${session.sourceType}"
                        )
                }
            }
        }
    }

    private fun archiveVersion(entries: Map<String, ByteArray>): Int {
        val manifest = entries["manifest.json"] ?: return 1
        return runCatching { json.decodeFromString<ArchiveManifestDto>(manifest.decodeToString()) }
            .getOrElse { throw IllegalArgumentException("Malformed manifest.json") }
            .version
    }

    private fun importRecipes(
        entries: Map<String, ByteArray>,
        summary: ImportAccumulator,
        mode: ImportModeDto,
    ) {
        entries
            .filterKeys { it.startsWith("recipes/") && it.endsWith(".jsonld") }
            .forEach { (path, content) ->
                val recipeJson =
                    runCatching { json.parseToJsonElement(content.decodeToString()).jsonObject }
                        .getOrElse {
                            summary.skip("recipe", path, "Malformed JSON-LD")
                            return@forEach
                        }
                val name = recipeJson.text("name") ?: path
                val recipeId = summary.importRecipeId(recipeJsonLd.recipeId(recipeJson), mode)
                runCatching {
                        recipeDao.upsert(
                            recipeId,
                            recipeJsonLd.toMutation(
                                recipeJson = recipeJson,
                                entries = entries,
                                sink = summary,
                                ownerName = name,
                                mode = mode,
                            ),
                        )
                    }
                    .onSuccess { summary.createdRecipes++ }
                    .onFailure { summary.skip("recipe", name, it.message ?: "Invalid recipe") }
            }
    }

    private fun importWines(
        entries: Map<String, ByteArray>,
        summary: ImportAccumulator,
        mode: ImportModeDto,
    ) {
        entries["wines.json"]?.let { wineBytes ->
            runCatching { json.decodeFromString<WineArchiveDto>(wineBytes.decodeToString()) }
                .onSuccess { archive ->
                    archive.items.forEach { item ->
                        val wineId = summary.importWineId(item.id.takeIf { it.isNotBlank() }, mode)
                        runCatching {
                                wineDao.upsert(
                                    wineId,
                                    WineMutationDto(
                                        name = item.name,
                                        producer = item.producer,
                                        region = item.region,
                                        country = item.country,
                                        type = item.type,
                                        vintage = item.vintage,
                                        rating = item.rating,
                                        color = item.color,
                                        organo = item.organo,
                                        nose = item.nose,
                                        palate = item.palate,
                                        pairings = item.pairings,
                                        notes = item.notes,
                                        image =
                                            item.image?.let { path ->
                                                mediaStore.restoreMedia(
                                                    path = path,
                                                    entries = entries,
                                                    preferredId = item.imageId,
                                                    sink = summary,
                                                    ownerType = "wine",
                                                    ownerName = item.name,
                                                    mode = mode,
                                                )
                                            },
                                    ),
                                )
                            }
                            .onSuccess { summary.createdWines++ }
                            .onFailure {
                                summary.skip("wine", item.name, it.message ?: "Invalid wine")
                            }
                    }
                }
                .onFailure { summary.skip("wine", "wines.json", "Malformed JSON") }
        }
    }

    private fun importDrinks(
        entries: Map<String, ByteArray>,
        summary: ImportAccumulator,
        mode: ImportModeDto,
    ) {
        entries["drinks.json"]?.let { drinkBytes ->
            runCatching { json.decodeFromString<DrinkArchiveDto>(drinkBytes.decodeToString()) }
                .onSuccess { archive ->
                    archive.items.forEach { item ->
                        val drinkId =
                            summary.importDrinkId(item.id.takeIf { it.isNotBlank() }, mode)
                        runCatching {
                                drinkDao.upsert(
                                    drinkId,
                                    DrinkMutationDto(
                                        name = item.name,
                                        producer = item.producer,
                                        category = item.category,
                                        origin = item.origin,
                                        abv = item.abv,
                                        rating = item.rating,
                                        pairings = item.pairings,
                                        notes = item.notes,
                                        image =
                                            item.image?.let { path ->
                                                mediaStore.restoreMedia(
                                                    path = path,
                                                    entries = entries,
                                                    preferredId = item.imageId,
                                                    sink = summary,
                                                    ownerType = "drink",
                                                    ownerName = item.name,
                                                    mode = mode,
                                                )
                                            },
                                    ),
                                )
                            }
                            .onSuccess { summary.createdDrinks++ }
                            .onFailure {
                                summary.skip("drink", item.name, it.message ?: "Invalid drink")
                            }
                    }
                }
                .onFailure { summary.skip("drink", "drinks.json", "Malformed JSON") }
        }
    }

    private fun importCocktails(
        entries: Map<String, ByteArray>,
        summary: ImportAccumulator,
        mode: ImportModeDto,
    ) {
        entries["cocktails.json"]?.let { cocktailBytes ->
            runCatching {
                    json.decodeFromString<CocktailArchiveDto>(cocktailBytes.decodeToString())
                }
                .onSuccess { archive ->
                    archive.items.forEach { item ->
                        val cocktailId =
                            summary.importCocktailId(item.id.takeIf { it.isNotBlank() }, mode)
                        runCatching {
                                cocktailDao.upsert(
                                    cocktailId,
                                    CocktailMutationDto(
                                        name = item.name,
                                        description = item.description,
                                        rating = item.rating,
                                        notes = item.notes,
                                        image =
                                            item.image?.let { path ->
                                                mediaStore.restoreMedia(
                                                    path = path,
                                                    entries = entries,
                                                    preferredId = item.imageId,
                                                    sink = summary,
                                                    ownerType = "cocktail",
                                                    ownerName = item.name,
                                                    mode = mode,
                                                )
                                            },
                                        ingredients = item.ingredients,
                                        steps = item.steps,
                                    ),
                                )
                            }
                            .onSuccess { summary.createdCocktails++ }
                            .onFailure {
                                summary.skip(
                                    "cocktail",
                                    item.name,
                                    it.message ?: "Invalid cocktail",
                                )
                            }
                    }
                }
                .onFailure { summary.skip("cocktail", "cocktails.json", "Malformed JSON") }
        }
    }

    private fun importDinners(
        entries: Map<String, ByteArray>,
        summary: ImportAccumulator,
        mode: ImportModeDto,
    ) {
        entries["dinners.json"]?.let { dinnerBytes ->
            runCatching { json.decodeFromString<DinnerArchiveDto>(dinnerBytes.decodeToString()) }
                .onSuccess { archive ->
                    archive.items.forEach { item ->
                        runCatching {
                                val missing = item.missingDinnerReferences(summary)
                                require(missing == null) { missing ?: "Invalid dinner reference" }
                                val dinnerId =
                                    summary.importDinnerId(item.id.takeIf { it.isNotBlank() }, mode)
                                dinnerDao.upsert(
                                    dinnerId,
                                    DinnerMutationDto(
                                        name = item.name,
                                        servings = item.servings,
                                        notes = item.notes,
                                        courses =
                                            item.courses
                                                .sortedBy { it.position }
                                                .map { course ->
                                                    DinnerCourseMutationDto(
                                                        recipeId =
                                                            summary.recipeIds[course.recipeId]
                                                                ?: course.recipeId,
                                                        wineIds =
                                                            course.wineIds
                                                                .map { summary.wineIds[it] ?: it }
                                                                .distinct(),
                                                        drinkIds =
                                                            course.drinkIds
                                                                .map { summary.drinkIds[it] ?: it }
                                                                .distinct(),
                                                    )
                                                },
                                        freeItems =
                                            item.freeItems
                                                .sortedBy { it.position }
                                                .map {
                                                    DinnerFreeItemMutationDto(
                                                        name = it.name,
                                                        kind = it.kind,
                                                    )
                                                },
                                    ),
                                )
                            }
                            .onSuccess { summary.createdDinners++ }
                            .onFailure {
                                summary.skip("dinner", item.name, it.message ?: "Invalid dinner")
                            }
                    }
                }
                .onFailure { summary.skip("dinner", "dinners.json", "Malformed JSON") }
        }
    }

    private fun importShopping(
        entries: Map<String, ByteArray>,
        summary: ImportAccumulator,
        mode: ImportModeDto,
    ) {
        entries["shopping.json"]?.let { shoppingBytes ->
            runCatching {
                    json.decodeFromString<ShoppingArchiveDto>(shoppingBytes.decodeToString())
                }
                .onSuccess { archive ->
                    val imported = archive.state.filteredForExistingReferences(summary)
                    val state =
                        if (mode == ImportModeDto.Merge) {
                            shoppingDao.getState().mergeWith(imported)
                        } else {
                            imported
                        }
                    shoppingDao.saveState(state)
                    summary.restoredShoppingState = true
                }
                .onFailure { summary.skip("shopping", "shopping.json", "Malformed JSON") }
        }
    }

    private fun importIngredients(entries: Map<String, ByteArray>, summary: ImportAccumulator) {
        entries["ingredients.json"]?.let { ingredientBytes ->
            runCatching {
                    json.decodeFromString<IngredientArchiveDto>(ingredientBytes.decodeToString())
                }
                .onSuccess { archive ->
                    archive.ingredients.forEach { item ->
                        runCatching { upsertIngredient(item) }
                            .onSuccess { summary.importedIngredients++ }
                            .onFailure {
                                summary.skip(
                                    "ingredient",
                                    item.name,
                                    it.message ?: "Invalid ingredient",
                                )
                            }
                    }
                    archive.aliases.forEach { item ->
                        runCatching { upsertIngredientAlias(item) }
                            .onSuccess { summary.importedIngredientAliases++ }
                            .onFailure {
                                summary.skip(
                                    "ingredient_alias",
                                    item.normalizedName,
                                    it.message ?: "Invalid ingredient alias",
                                )
                            }
                    }
                }
                .onFailure { summary.skip("ingredients", "ingredients.json", "Malformed JSON") }
        }
    }

    private fun importRecipeImportSettings(
        entries: Map<String, ByteArray>,
        summary: ImportAccumulator,
    ) {
        entries["recipe-import-settings.json"]?.let { settingsBytes ->
            runCatching {
                    json.decodeFromString<RecipeImportSettingsArchiveDto>(
                        settingsBytes.decodeToString()
                    )
                }
                .onSuccess { archive ->
                    archive.measurementTokens.forEach { token ->
                        runCatching { upsertMeasurementToken(token) }
                            .onSuccess { summary.importedMeasurementTokens++ }
                            .onFailure {
                                summary.skip(
                                    "measurement_token",
                                    token.token,
                                    it.message ?: "Invalid measurement token",
                                )
                            }
                    }
                }
                .onFailure {
                    summary.skip(
                        "recipe_import_settings",
                        "recipe-import-settings.json",
                        "Malformed JSON",
                    )
                }
        }
    }

    private fun importCookingSessions(
        entries: Map<String, ByteArray>,
        summary: ImportAccumulator,
        mode: ImportModeDto,
    ) {
        entries["cooking-sessions.json"]?.let { sessionBytes ->
            runCatching {
                    json.decodeFromString<CookingSessionArchiveDto>(sessionBytes.decodeToString())
                }
                .onSuccess { archive ->
                    archive.items.forEach { item ->
                        runCatching {
                                val mappedItem = item.remapReferences(summary, mode)
                                val missing = mappedItem.missingCookingSource()
                                require(missing == null) { missing ?: "Invalid cooking source" }
                                upsertCookingSession(mappedItem)
                            }
                            .onSuccess { summary.importedCookingSessions++ }
                            .onFailure {
                                summary.skip(
                                    "cooking_session",
                                    item.id,
                                    it.message ?: "Invalid cooking session",
                                )
                            }
                    }
                }
                .onFailure {
                    summary.skip("cooking_session", "cooking-sessions.json", "Malformed JSON")
                }
        }
    }

    private fun clearDomainData(): List<String> = transaction {
        val paths = ImagesTable.selectAll().map { it[ImagesTable.relativePath] }
        CookingSessionsTable.deleteAll()
        ShoppingStateTable.deleteAll()
        DinnerCourseDrinksTable.deleteAll()
        DinnerCourseWinesTable.deleteAll()
        DinnerCoursesTable.deleteAll()
        DinnerFreeItemsTable.deleteAll()
        DinnersTable.deleteAll()
        CocktailStepsTable.deleteAll()
        CocktailIngredientsTable.deleteAll()
        CocktailsTable.deleteAll()
        StepImagesTable.deleteAll()
        RecipeIngredientsTable.deleteAll()
        StepsTable.deleteAll()
        RecipesTable.deleteAll()
        WinesTable.deleteAll()
        DrinksTable.deleteAll()
        IngredientAliasesTable.deleteAll()
        IngredientsTable.deleteAll()
        RecipeMeasurementTokensTable.deleteAll()
        ImagesTable.deleteAll()
        paths
    }

    private fun exportIngredients(): IngredientArchiveDto = transaction {
        IngredientArchiveDto(
            ingredients =
                IngredientsTable.selectAll().map {
                    IngredientArchiveItemDto(
                        id = it[IngredientsTable.id],
                        name = it[IngredientsTable.name],
                        normalizedName = it[IngredientsTable.normalizedName],
                    )
                },
            aliases =
                IngredientAliasesTable.selectAll().map {
                    IngredientAliasArchiveItemDto(
                        normalizedName = it[IngredientAliasesTable.normalizedName],
                        ingredientId = it[IngredientAliasesTable.ingredientId],
                    )
                },
        )
    }

    private fun exportCookingSessions(): CookingSessionArchiveDto = transaction {
        CookingSessionArchiveDto(
            items =
                CookingSessionsTable.selectAll().map {
                    CookingSessionArchiveItemDto(
                        id = it[CookingSessionsTable.id],
                        sourceType = it[CookingSessionsTable.sourceType],
                        sourceId = it[CookingSessionsTable.sourceId],
                        servings = it[CookingSessionsTable.servings],
                        activeRecipeIndex = it[CookingSessionsTable.activeRecipeIndex],
                        activeStepIndex = it[CookingSessionsTable.activeStepIndex],
                        progress =
                            runCatching {
                                    json.decodeFromString<
                                        com.mirabelle.shared.dto.UpdateCookingProgressRequestDto
                                    >(
                                        it[CookingSessionsTable.progressJson]
                                    )
                                }
                                .getOrDefault(
                                    com.mirabelle.shared.dto.UpdateCookingProgressRequestDto(0, 0)
                                ),
                        startedAt = it[CookingSessionsTable.startedAt],
                        updatedAt = it[CookingSessionsTable.updatedAt],
                        completedAt = it[CookingSessionsTable.completedAt],
                    )
                }
        )
    }

    private fun com.mirabelle.shared.dto.DinnerDto.toArchiveItem(): DinnerArchiveItemDto =
        DinnerArchiveItemDto(
            id = id,
            name = name,
            servings = servings,
            notes = notes,
            courses =
                courses.map { course ->
                    DinnerCourseArchiveItemDto(
                        recipeId = course.recipe.id,
                        wineIds =
                            (course.wines + listOfNotNull(course.wine)).map { it.id }.distinct(),
                        drinkIds = course.drinks.map { it.id }.distinct(),
                        position = course.position,
                    )
                },
            freeItems =
                freeItems.map {
                    DinnerFreeItemArchiveItemDto(
                        id = it.id,
                        name = it.name,
                        kind = it.kind,
                        position = it.position,
                    )
                },
        )

    private fun upsertIngredient(item: IngredientArchiveItemDto) {
        transaction {
            val normalized = item.normalizedName.ifBlank { IngredientNames.normalize(item.name) }
            val rowById =
                IngredientsTable.selectAll().where { IngredientsTable.id eq item.id }.firstOrNull()
            val rowByName =
                IngredientsTable.selectAll()
                    .where { IngredientsTable.normalizedName eq normalized }
                    .firstOrNull()
            when {
                rowById != null -> {
                    val conflictingId = rowByName?.get(IngredientsTable.id)
                    require(conflictingId == null || conflictingId == item.id) {
                        "Normalized ingredient already exists: $normalized"
                    }
                    IngredientsTable.update({ IngredientsTable.id eq item.id }) {
                        it[name] = item.name
                        it[normalizedName] = normalized
                    }
                }
                rowByName != null -> Unit
                else ->
                    IngredientsTable.insert {
                        it[id] = item.id
                        it[name] = item.name
                        it[normalizedName] = normalized
                    }
            }
        }
    }

    private fun upsertIngredientAlias(item: IngredientAliasArchiveItemDto) {
        transaction {
            require(ingredientExistsInCurrentTransaction(item.ingredientId)) {
                "Missing ingredient: ${item.ingredientId}"
            }
            IngredientAliasesTable.deleteWhere {
                IngredientAliasesTable.normalizedName eq item.normalizedName
            }
            IngredientAliasesTable.insert {
                it[normalizedName] = item.normalizedName
                it[ingredientId] = item.ingredientId
            }
        }
    }

    private fun upsertMeasurementToken(token: MeasurementTokenDto) {
        val normalized = token.token.trim().trimEnd('.', ',').lowercase()
        require(normalized.isNotBlank()) { "Measurement token is required" }
        transaction {
            RecipeMeasurementTokensTable.deleteWhere {
                RecipeMeasurementTokensTable.token eq normalized
            }
            RecipeMeasurementTokensTable.insert {
                it[RecipeMeasurementTokensTable.token] = normalized
                it[isDefault] = token.isDefault
            }
        }
    }

    private fun upsertCookingSession(item: CookingSessionArchiveItemDto) {
        transaction {
            val exists =
                CookingSessionsTable.selectAll().where { CookingSessionsTable.id eq item.id }.any()
            if (exists) {
                CookingSessionsTable.update({ CookingSessionsTable.id eq item.id }) {
                    it[sourceType] = item.sourceType
                    it[sourceId] = item.sourceId
                    it[servings] = item.servings
                    it[activeRecipeIndex] = item.activeRecipeIndex
                    it[activeStepIndex] = item.activeStepIndex
                    it[progressJson] = json.encodeToString(item.progress)
                    it[startedAt] = item.startedAt
                    it[updatedAt] = item.updatedAt
                    it[completedAt] = item.completedAt
                }
            } else {
                CookingSessionsTable.insert {
                    it[id] = item.id
                    it[sourceType] = item.sourceType
                    it[sourceId] = item.sourceId
                    it[servings] = item.servings
                    it[activeRecipeIndex] = item.activeRecipeIndex
                    it[activeStepIndex] = item.activeStepIndex
                    it[progressJson] = json.encodeToString(item.progress)
                    it[startedAt] = item.startedAt
                    it[updatedAt] = item.updatedAt
                    it[completedAt] = item.completedAt
                }
            }
        }
    }

    private fun DinnerArchiveItemDto.missingDinnerReferences(summary: ImportAccumulator): String? {
        courses.forEach { course ->
            val recipeId = summary.recipeIds[course.recipeId] ?: course.recipeId
            if (recipeDao.getById(recipeId) == null) return "missing recipe: ${course.recipeId}"
            course.wineIds.forEach { wineId ->
                val mappedWineId = summary.wineIds[wineId] ?: wineId
                if (wineDao.getById(mappedWineId) == null) return "missing wine: $wineId"
            }
            course.drinkIds.forEach { drinkId ->
                val mappedDrinkId = summary.drinkIds[drinkId] ?: drinkId
                if (drinkDao.getById(mappedDrinkId) == null) return "missing drink: $drinkId"
            }
        }
        return null
    }

    private fun CookingSessionArchiveItemDto.missingCookingSource(): String? =
        when (sourceType) {
            "recipe" ->
                if (recipeDao.getById(sourceId) == null) "missing recipe: $sourceId" else null
            "dinner" ->
                if (dinnerDao.getById(sourceId) == null) "missing dinner: $sourceId" else null
            else -> "unsupported cooking source: $sourceType"
        }

    private fun CookingSessionArchiveItemDto.remapReferences(
        summary: ImportAccumulator,
        mode: ImportModeDto,
    ): CookingSessionArchiveItemDto {
        val mappedSourceId =
            when (sourceType) {
                "recipe" -> summary.recipeIds[sourceId] ?: sourceId
                "dinner" -> summary.dinnerIds[sourceId] ?: sourceId
                else -> sourceId
            }
        return copy(
            id = summary.importCookingSessionId(id.takeIf { it.isNotBlank() }, mode),
            sourceId = mappedSourceId,
        )
    }

    private fun ShoppingStateDto.filteredForExistingReferences(
        summary: ImportAccumulator
    ): ShoppingStateDto {
        val recipes =
            selectedRecipes
                .map { selection ->
                    selection.copy(
                        recipeId = summary.recipeIds[selection.recipeId] ?: selection.recipeId
                    )
                }
                .filter { selection ->
                    val exists = recipeDao.getById(selection.recipeId) != null
                    if (!exists) summary.skip("shopping", selection.recipeId, "missing recipe")
                    exists
                }
        val wines =
            selectedWines
                .map { selection ->
                    selection.copy(wineId = summary.wineIds[selection.wineId] ?: selection.wineId)
                }
                .filter { selection ->
                    val exists = wineDao.getById(selection.wineId) != null
                    if (!exists) summary.skip("shopping", selection.wineId, "missing wine")
                    exists
                }
        val cocktails =
            selectedCocktails
                .map { selection ->
                    selection.copy(
                        cocktailId =
                            summary.cocktailIds[selection.cocktailId] ?: selection.cocktailId
                    )
                }
                .filter { selection ->
                    val exists = cocktailDao.getById(selection.cocktailId) != null
                    if (!exists) summary.skip("shopping", selection.cocktailId, "missing cocktail")
                    exists
                }
        return copy(
            selectedRecipes = recipes,
            selectedCocktails = cocktails,
            selectedWines = wines,
            checkedItems = checkedItems.map { it.remapShoppingKey(summary) }.toSet(),
            removedItems = removedItems.map { it.remapShoppingKey(summary) }.toSet(),
        )
    }

    private fun String.remapShoppingKey(summary: ImportAccumulator): String {
        val parts = split("|")
        return when {
            parts.size >= 2 && parts[0] == "wine" -> {
                val mappedWineId = summary.wineIds[parts[1]] ?: parts[1]
                listOf("wine", mappedWineId).joinToString("|")
            }
            parts.size >= 2 && parts[0] == "cocktail" -> {
                val mappedCocktailId = summary.cocktailIds[parts[1]] ?: parts[1]
                parts.toMutableList().also { it[1] = mappedCocktailId }.joinToString("|")
            }
            parts.size >= 4 &&
                parts[0] == "ingredient" &&
                parts[1] !in setOf("merged", "removed") -> {
                val mappedSourceId =
                    summary.recipeIds[parts[1]] ?: summary.cocktailIds[parts[1]] ?: parts[1]
                parts.toMutableList().also { it[1] = mappedSourceId }.joinToString("|")
            }
            else -> this
        }
    }

    private fun ShoppingStateDto.mergeWith(imported: ShoppingStateDto): ShoppingStateDto =
        copy(
            selectedRecipes =
                (selectedRecipes + imported.selectedRecipes).distinctBy { it.recipeId },
            selectedCocktails =
                (selectedCocktails + imported.selectedCocktails).distinctBy { it.cocktailId },
            selectedWines = (selectedWines + imported.selectedWines).distinctBy { it.wineId },
            mode = imported.mode,
            checkedItems = checkedItems + imported.checkedItems,
            removedItems = removedItems + imported.removedItems,
            extraItems = (extraItems + imported.extraItems).distinctBy { it.name.lowercase() },
        )

    private fun resolveOrCreateIngredient(ingredientId: String, name: String): String =
        transaction {
            IngredientsTable.selectAll()
                .where { IngredientsTable.id eq ingredientId }
                .firstOrNull()
                ?.let {
                    return@transaction ingredientId
                }
            val normalized = IngredientNames.normalize(name)
            val existingByName =
                IngredientsTable.selectAll()
                    .where { IngredientsTable.normalizedName eq normalized }
                    .firstOrNull()
                    ?.get(IngredientsTable.id)
            if (existingByName != null) return@transaction existingByName
            IngredientsTable.insert {
                it[id] = ingredientId
                it[IngredientsTable.name] = name.trim()
                it[normalizedName] = normalized
            }
            ingredientId
        }

    private fun ingredientExists(id: String): Boolean = transaction {
        ingredientExistsInCurrentTransaction(id)
    }

    private fun ingredientExistsInCurrentTransaction(id: String): Boolean =
        IngredientsTable.selectAll().where { IngredientsTable.id eq id }.any()

    private fun recipeExists(id: String): Boolean = transaction {
        RecipesTable.selectAll().where { RecipesTable.id eq id }.any()
    }

    private fun wineExists(id: String): Boolean = transaction {
        WinesTable.selectAll().where { WinesTable.id eq id }.any()
    }

    private fun drinkExists(id: String): Boolean = transaction {
        DrinksTable.selectAll().where { DrinksTable.id eq id }.any()
    }

    private fun cocktailExists(id: String): Boolean = transaction {
        CocktailsTable.selectAll().where { CocktailsTable.id eq id }.any()
    }

    private fun dinnerExists(id: String): Boolean = transaction {
        DinnersTable.selectAll().where { DinnersTable.id eq id }.any()
    }

    private fun cookingSessionExists(id: String): Boolean = transaction {
        CookingSessionsTable.selectAll().where { CookingSessionsTable.id eq id }.any()
    }

    private fun imageExists(id: String): Boolean = transaction {
        ImagesTable.selectAll().where { ImagesTable.id eq id }.any()
    }

    private fun ImportAccumulator.toSummary(): ArchiveImportSummaryDto =
        ArchiveImportSummaryDto(
            createdRecipes = createdRecipes,
            createdWines = createdWines,
            createdDrinks = createdDrinks,
            createdCocktails = createdCocktails,
            createdDinners = createdDinners,
            restoredShoppingState = restoredShoppingState,
            importedIngredients = importedIngredients,
            importedIngredientAliases = importedIngredientAliases,
            importedMeasurementTokens = importedMeasurementTokens,
            importedCookingSessions = importedCookingSessions,
            skippedItems = skipped,
        )

    private inner class ImportAccumulator : ArchiveImportSink {
        var createdRecipes: Int = 0
        var createdWines: Int = 0
        var createdDrinks: Int = 0
        var createdCocktails: Int = 0
        var createdDinners: Int = 0
        var restoredShoppingState: Boolean = false
        var importedIngredients: Int = 0
        var importedIngredientAliases: Int = 0
        var importedMeasurementTokens: Int = 0
        var importedCookingSessions: Int = 0
        val skipped = mutableListOf<ArchiveImportSkippedItemDto>()
        val recipeIds = mutableMapOf<String, String>()
        val wineIds = mutableMapOf<String, String>()
        val drinkIds = mutableMapOf<String, String>()
        val cocktailIds = mutableMapOf<String, String>()
        val dinnerIds = mutableMapOf<String, String>()
        val cookingSessionIds = mutableMapOf<String, String>()
        override val imageIds = mutableMapOf<String, String>()

        fun importRecipeId(archiveId: String?, mode: ImportModeDto): String =
            importId(archiveId, mode, recipeIds, ::recipeExists)

        fun importWineId(archiveId: String?, mode: ImportModeDto): String =
            importId(archiveId, mode, wineIds, ::wineExists)

        fun importDrinkId(archiveId: String?, mode: ImportModeDto): String =
            importId(archiveId, mode, drinkIds, ::drinkExists)

        fun importCocktailId(archiveId: String?, mode: ImportModeDto): String =
            importId(archiveId, mode, cocktailIds, ::cocktailExists)

        fun importDinnerId(archiveId: String?, mode: ImportModeDto): String =
            importId(archiveId, mode, dinnerIds, ::dinnerExists)

        fun importCookingSessionId(archiveId: String?, mode: ImportModeDto): String =
            importId(archiveId, mode, cookingSessionIds, ::cookingSessionExists)

        override fun skip(type: String, name: String, reason: String) {
            skipped += ArchiveImportSkippedItemDto(type = type, name = name, reason = reason)
        }

        private fun importId(
            archiveId: String?,
            mode: ImportModeDto,
            map: MutableMap<String, String>,
            exists: (String) -> Boolean,
        ): String {
            val id = archiveId?.takeIf { it.isNotBlank() } ?: return UUID.randomUUID().toString()
            map[id]?.let {
                return it
            }
            val target =
                if (mode == ImportModeDto.Merge && exists(id)) UUID.randomUUID().toString() else id
            map[id] = target
            return target
        }
    }
}
