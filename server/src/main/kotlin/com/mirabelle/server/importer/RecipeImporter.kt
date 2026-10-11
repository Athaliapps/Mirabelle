package com.mirabelle.server.importer

import com.mirabelle.server.db.dao.RecipeImportSettingsDao
import com.mirabelle.server.network.SafeUrlFetcher
import com.mirabelle.shared.dto.RecipeIngredientDto
import com.mirabelle.shared.dto.RecipeMutationDto
import com.mirabelle.shared.dto.RecipeStepMutationDto
import java.time.Duration
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jsoup.nodes.Document

class RecipeImporter(
    private val importSettingsDao: RecipeImportSettingsDao,
    private val imageSearch: com.mirabelle.server.images.RecipeImageSearchService? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun import(url: String): RecipeMutationDto {
        val document = SafeUrlFetcher.fetchHtmlDocument(url, "Mirabelle recipe importer")

        return fromDocument(document)
    }

    internal fun fromDocument(document: Document): RecipeMutationDto {
        val metadata = extractJsonLdRecipe(document)
        val recipe =
            metadata?.toRecipeMutation()
                ?: document.toOpenGraphRecipe()
                ?: throw IllegalArgumentException("No recipe metadata found at this URL")
        val source =
            document.location().takeIf { it.startsWith("https://") || it.startsWith("http://") }
        val image = publishedImageUrl(document, metadata?.get("image"))
        val candidate =
            if (source != null && image != null)
                imageSearch?.register(
                    com.mirabelle.server.images.RecipeImageSearchService.IMPORT_OWNER,
                    com.mirabelle.shared.dto.ImageSearchHitDto(recipe.name, source, image, image),
                )
            else null
        return recipe.copy(
            sourceUrl = source,
            importedCover = candidate,
            imageSourceUrl = source.takeIf { candidate != null },
            imageOriginalUrl = image.takeIf { candidate != null },
        )
    }

    private fun extractJsonLdRecipe(document: Document): JsonObject? =
        document
            .select("script[type=application/ld+json]")
            .asSequence()
            .mapNotNull { script ->
                runCatching { json.parseToJsonElement(script.data()) }.getOrNull()
            }
            .flatMap { it.recipeCandidates() }
            .firstOrNull { it.isRecipe() }

    private fun JsonElement.recipeCandidates(): Sequence<JsonObject> =
        when (this) {
            is JsonArray -> asSequence().flatMap { it.recipeCandidates() }
            is JsonObject ->
                sequence {
                    yield(this@recipeCandidates)
                    get("@graph")?.let { graph -> yieldAll(graph.recipeCandidates()) }
                    get("itemListElement")?.let { items -> yieldAll(items.recipeCandidates()) }
                }
            else -> emptySequence()
        }

    private fun JsonObject.isRecipe(): Boolean {
        val type = this["@type"] ?: return false
        return when (type) {
            is JsonPrimitive -> type.contentOrNull == "Recipe"
            is JsonArray -> type.any { it.primitiveText() == "Recipe" }
            else -> false
        }
    }

    private fun JsonObject.toRecipeMutation(): RecipeMutationDto? {
        val name = text("name") ?: return null
        val ingredients = textList("recipeIngredient").map(::parseIngredient)
        val steps = instructions("recipeInstructions").map { RecipeStepMutationDto(it) }
        if (ingredients.isEmpty() || steps.isEmpty()) return null

        return RecipeMutationDto(
            name = name,
            time = totalMinutes(),
            servings = servings(),
            ingredients = ingredients,
            steps = steps,
        )
    }

    private fun JsonObject.text(key: String): String? =
        get(key)?.textValue()?.trim()?.takeIf(String::isNotBlank)

    private fun JsonObject.textList(key: String): List<String> =
        when (val value = get(key)) {
            is JsonArray -> value.mapNotNull { it.textValue()?.trim()?.takeIf(String::isNotBlank) }
            else -> listOfNotNull(value?.textValue()?.trim()?.takeIf(String::isNotBlank))
        }

    private fun JsonObject.instructions(key: String): List<String> =
        when (val value = get(key)) {
            is JsonArray -> value.flatMap { it.instructionTexts() }
            else -> value?.instructionTexts().orEmpty()
        }

    private fun JsonElement.instructionTexts(): List<String> =
        when (this) {
            is JsonPrimitive -> listOfNotNull(contentOrNull?.trim()?.takeIf(String::isNotBlank))
            is JsonArray -> flatMap { it.instructionTexts() }
            is JsonObject ->
                text("text")?.let(::listOf)
                    ?: text("name")?.let(::listOf)
                    ?: instructions("itemListElement")
        }

    private fun JsonElement.textValue(): String? =
        when (this) {
            is JsonPrimitive -> contentOrNull
            is JsonObject -> text("text") ?: text("name")
            else -> null
        }

    private fun JsonElement.primitiveText(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.totalMinutes(): Int {
        val total = durationMinutes(text("totalTime"))
        if (total > 0) return total
        val prep = durationMinutes(text("prepTime"))
        val cook = durationMinutes(text("cookTime"))
        return (prep + cook).takeIf { it > 0 } ?: 1
    }

    private fun durationMinutes(value: String?): Int =
        value?.let {
            runCatching { Duration.parse(it).toMinutes().toInt() }.getOrNull()
                ?: Regex("""(\d+)""").find(it)?.value?.toIntOrNull()
        } ?: 0

    private fun JsonObject.servings(): Int =
        text("recipeYield")
            ?.let { Regex("""\d+""").find(it)?.value?.toIntOrNull() }
            ?.takeIf { it > 0 } ?: 1

    private fun parseIngredient(text: String): RecipeIngredientDto {
        val match =
            Regex("""^\s*(\d+(?:[.,]\d+)?|\d+/\d+)\s*([^\d\s,.;()]+)?\s+(.+)$""").find(text)
                ?: return RecipeIngredientDto(
                    qty = 0.0,
                    unit = "",
                    name = text.cleanIngredientName(),
                )
        val qty = match.groupValues.getOrNull(1)?.toQuantity() ?: 0.0
        val candidateUnit = match.groupValues.getOrNull(2).orEmpty()
        val rawName = match.groupValues.getOrNull(3)?.ifBlank { text } ?: text
        val (unit, name) =
            if (candidateUnit.isMeasurementToken(importSettingsDao.measurementTokenValues())) {
                candidateUnit to rawName
            } else {
                "" to listOf(candidateUnit, rawName).filter(String::isNotBlank).joinToString(" ")
            }
        return RecipeIngredientDto(qty = qty, unit = unit, name = name.cleanIngredientName())
    }

    private fun String.isMeasurementToken(measurementTokens: Set<String>): Boolean {
        val token = trim().trimEnd('.', ',').lowercase()
        return token in measurementTokens
    }

    private fun String.cleanIngredientName(): String =
        trim()
            .replace(
                Regex("""^(de la\s+|de l'|de\s+|du\s+|des\s+|d')""", RegexOption.IGNORE_CASE),
                "",
            )

    private fun String.toQuantity(): Double =
        replace(',', '.').let { value ->
            if ('/' in value) {
                val parts = value.split('/')
                val numerator = parts.getOrNull(0)?.toDoubleOrNull() ?: return 0.0
                val denominator = parts.getOrNull(1)?.toDoubleOrNull() ?: return 0.0
                if (denominator == 0.0) 0.0 else numerator / denominator
            } else {
                value.toDoubleOrNull() ?: 0.0
            }
        }

    private fun Document.toOpenGraphRecipe(): RecipeMutationDto? {
        val title = og("title") ?: title().takeIf(String::isNotBlank) ?: return null
        val ingredients =
            og("description")
                ?.split(',', ';')
                ?.map { it.trim() }
                ?.filter(String::isNotBlank)
                ?.map(::parseIngredient)
                .orEmpty()
        if (ingredients.isEmpty()) return null
        return RecipeMutationDto(
            name = title,
            time = 1,
            servings = 1,
            ingredients = ingredients,
            steps = listOf(RecipeStepMutationDto("See original recipe for instructions.")),
        )
    }

    private fun Document.og(name: String): String? =
        selectFirst("meta[property='og:$name'], meta[name='og:$name']")
            ?.attr("content")
            ?.trim()
            ?.takeIf(String::isNotBlank)
}
