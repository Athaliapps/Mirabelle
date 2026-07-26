package com.mirabelle.server.importer

import com.mirabelle.server.db.dao.RecipeImportSettingsDao
import com.mirabelle.server.network.OutboundUrlGuard
import com.mirabelle.server.network.SafeUrlFetcher
import com.mirabelle.shared.dto.CocktailImportResultDto
import com.mirabelle.shared.dto.CocktailIngredientDto
import com.mirabelle.shared.dto.CocktailMutationDto
import com.mirabelle.shared.dto.CocktailStepDto
import java.net.URI
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jsoup.nodes.Document

class CocktailImporter(private val measurementTokens: () -> Set<String>) {
    constructor(
        importSettingsDao: RecipeImportSettingsDao
    ) : this(importSettingsDao::measurementTokenValues)

    private val json = Json { ignoreUnknownKeys = true }

    fun import(url: String): CocktailImportResultDto {
        val uri = url.toHttpUri()
        val document =
            SafeUrlFetcher.fetchHtmlDocument(uri.toString(), "Mirabelle cocktail importer")
        val recipe =
            extractJsonLdRecipe(document)
                ?: throw IllegalArgumentException("No recipe metadata found at this URL")
        return recipe.toCocktailImportResult(baseUri = document.baseUri().toImportBaseUri() ?: uri)
            ?: throw IllegalArgumentException("Recipe metadata is missing ingredients or steps")
    }

    internal fun importJsonLd(jsonLd: String, baseUrl: String? = null): CocktailImportResultDto {
        val recipe =
            runCatching { json.parseToJsonElement(jsonLd) }
                .getOrElse { throw IllegalArgumentException("Malformed JSON-LD") }
                .recipeCandidates()
                .firstOrNull { it.isRecipe() }
                ?: throw IllegalArgumentException("No recipe metadata found")
        return recipe.toCocktailImportResult(baseUri = baseUrl.toImportBaseUri())
            ?: throw IllegalArgumentException("Recipe metadata is missing ingredients or steps")
    }

    private fun String.toHttpUri(): URI {
        return OutboundUrlGuard.validateHttpUrl(this)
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

    private fun JsonObject.toCocktailImportResult(baseUri: URI? = null): CocktailImportResultDto? {
        val name = text("name") ?: return null
        val ingredients = textList("recipeIngredient").map(::parseIngredient)
        val steps = instructions("recipeInstructions").map { CocktailStepDto(it) }
        if (ingredients.isEmpty() || steps.isEmpty()) return null
        val imageUrl = firstImageUrl(baseUri)

        return CocktailImportResultDto(
            cocktail =
                CocktailMutationDto(
                    name = name,
                    description = text("description").orEmpty(),
                    ingredients = ingredients,
                    steps = steps,
                ),
            imageUrl = imageUrl,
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
            is JsonObject -> text("text") ?: text("name") ?: text("url")
            else -> null
        }

    private fun JsonElement.primitiveText(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.firstImageUrl(baseUri: URI?): String? =
        when (val value = get("image")) {
                is JsonPrimitive -> value.contentOrNull
                is JsonArray -> value.firstOrNull()?.textValue()
                is JsonObject -> value.text("url") ?: value.text("contentUrl")
                else -> null
            }
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?.toAbsoluteImageUrl(baseUri)

    private fun String?.toImportBaseUri(): URI? =
        this?.trim()?.takeIf(String::isNotBlank)?.let { value ->
            runCatching { URI(value) }.getOrNull()
        }

    private fun String.toAbsoluteImageUrl(baseUri: URI?): String {
        if (startsWith("//")) {
            return "${baseUri?.scheme ?: "https"}:$this"
        }
        val uri = runCatching { URI(this) }.getOrNull() ?: return this
        if (uri.isAbsolute) return this
        return baseUri?.resolve(uri)?.toString() ?: this
    }

    private fun parseIngredient(text: String): CocktailIngredientDto {
        val match =
            Regex("""^\s*(\d+(?:[.,]\d+)?|\d+/\d+)\s*([^\d\s,.;()]+)?\s+(.+)$""").find(text)
                ?: return CocktailIngredientDto(qty = 0.0, unit = "", name = text.trim())
        val qty = match.groupValues.getOrNull(1)?.toQuantity() ?: 0.0
        val candidateUnit = match.groupValues.getOrNull(2).orEmpty()
        val rawName = match.groupValues.getOrNull(3)?.ifBlank { text } ?: text
        val (unit, name) =
            if (candidateUnit.isMeasurementToken(measurementTokens())) {
                candidateUnit to rawName
            } else {
                "" to listOf(candidateUnit, rawName).filter(String::isNotBlank).joinToString(" ")
            }
        return CocktailIngredientDto(qty = qty, unit = unit, name = name.trim())
    }

    private fun String.isMeasurementToken(measurementTokens: Set<String>): Boolean {
        val token = trim().trimEnd('.', ',').lowercase()
        return token in measurementTokens
    }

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
}
