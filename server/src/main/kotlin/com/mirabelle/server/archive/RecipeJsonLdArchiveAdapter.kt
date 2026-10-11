package com.mirabelle.server.archive

import com.mirabelle.shared.dto.ImportModeDto
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.RecipeIngredientDto
import com.mirabelle.shared.dto.RecipeMutationDto
import com.mirabelle.shared.dto.RecipeStepMutationDto
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal class RecipeJsonLdArchiveAdapter(
    private val mediaStore: ArchiveMediaStore,
    private val ingredientExists: (String) -> Boolean,
    private val resolveOrCreateIngredient: (ingredientId: String, name: String) -> String,
) {
    fun export(
        recipe: RecipeDto,
        zip: ZipOutputStream,
        mediaCounter: ArchiveMediaCounter,
    ): JsonObject {
        val heroPath =
            mediaStore.addMedia(
                zip,
                recipe.image,
                "media/recipes/${recipe.id}/hero.webp",
                mediaCounter,
            )
        val stepImagePaths =
            recipe.steps.mapIndexed { stepIndex, step ->
                step.images.mapIndexedNotNull { imageIndex, image ->
                    mediaStore.addMedia(
                        zip,
                        image,
                        "media/recipes/${recipe.id}/steps/${stepIndex + 1}-${imageIndex + 1}.webp",
                        mediaCounter,
                    )
                }
            }
        return buildJsonObject {
            put(
                "@context",
                buildJsonArray {
                    add(JsonPrimitive("https://schema.org"))
                    add(
                        buildJsonObject {
                            put("mirabelle", JsonPrimitive("https://mirabelle.app/ns#"))
                        }
                    )
                },
            )
            put("@type", "Recipe")
            put("@id", "mirabelle:recipe:${recipe.id}")
            put("name", recipe.name)
            recipe.sourceUrl?.let { put("url", it) }
            recipe.imageSourceUrl?.let { put("mirabelle:imageSourceUrl", it) }
            recipe.imageOriginalUrl?.let { put("mirabelle:imageOriginalUrl", it) }
            put("totalTime", "PT${recipe.time}M")
            put("recipeYield", "${recipe.servings} servings")
            heroPath?.let { put("image", it) }
            put(
                "recipeIngredient",
                buildJsonArray { recipe.ingredients.forEach { add(JsonPrimitive(it.toText())) } },
            )
            put(
                "recipeInstructions",
                buildJsonArray {
                    recipe.steps.forEachIndexed { index, step ->
                        add(
                            buildJsonObject {
                                put("@type", "HowToStep")
                                put("position", index + 1)
                                put("text", step.text)
                                val images = stepImagePaths[index]
                                when (images.size) {
                                    0 -> Unit
                                    1 -> put("image", images.first())
                                    else ->
                                        put("image", JsonArray(images.map { JsonPrimitive(it) }))
                                }
                            }
                        )
                    }
                },
            )
            put("mirabelle:id", recipe.id)
            recipe.image?.id?.let { put("mirabelle:imageId", it) }
            recipe.rating?.let { put("mirabelle:rating", it) }
            if (recipe.winePairingNotes.isNotBlank()) {
                put("mirabelle:winePairingNotes", recipe.winePairingNotes)
            }
            put(
                "mirabelle:ingredients",
                buildJsonArray {
                    recipe.ingredients.forEach {
                        add(
                            buildJsonObject {
                                it.ingredientId?.let { id -> put("ingredientId", id) }
                                put("name", it.name)
                                put("qty", it.qty)
                                put("unit", it.unit)
                            }
                        )
                    }
                },
            )
            put(
                "mirabelle:steps",
                buildJsonArray {
                    recipe.steps.forEachIndexed { index, step ->
                        add(
                            buildJsonObject {
                                put("text", step.text)
                                put(
                                    "images",
                                    JsonArray(stepImagePaths[index].map { JsonPrimitive(it) }),
                                )
                            }
                        )
                    }
                },
            )
        }
    }

    fun validateMediaReferences(recipeJson: JsonObject, entries: Map<String, ByteArray>) {
        recipeJson.text("image")?.let { mediaStore.validateMediaReference(it, entries) }
        recipeJson["mirabelle:steps"]?.jsonArrayOrNull()?.forEach { step ->
            step.jsonObjectOrNull()?.get("images")?.jsonArrayOrNull()?.forEach { image ->
                image.primitiveText()?.let { mediaStore.validateMediaReference(it, entries) }
            }
        }
    }

    fun recipeId(recipeJson: JsonObject): String? =
        recipeJson.text("mirabelle:id")
            ?: recipeJson
                .text("@id")
                ?.substringAfter("mirabelle:recipe:", missingDelimiterValue = "")
                ?.takeIf { it.isNotBlank() }

    fun toMutation(
        recipeJson: JsonObject,
        entries: Map<String, ByteArray>,
        sink: ArchiveImportSink,
        ownerName: String,
        mode: ImportModeDto,
    ): RecipeMutationDto {
        val mirabelleIngredients = recipeJson["mirabelle:ingredients"]?.jsonArrayOrNull()
        val ingredients =
            mirabelleIngredients
                ?.mapNotNull { it.jsonObjectOrNull()?.toIngredient(sink, ownerName) }
                ?.takeIf { it.isNotEmpty() }
                ?: recipeJson.textList("recipeIngredient").map { parseIngredientText(it) }
        val mirabelleSteps = recipeJson["mirabelle:steps"]?.jsonArrayOrNull()
        val steps =
            mirabelleSteps
                ?.mapNotNull { step ->
                    step.jsonObjectOrNull()?.let { item ->
                        RecipeStepMutationDto(
                            text = item.text("text").orEmpty(),
                            images =
                                item["images"]
                                    ?.jsonArrayOrNull()
                                    ?.mapNotNull { image ->
                                        image.primitiveText()?.let {
                                            mediaStore.restoreMedia(
                                                path = it,
                                                entries = entries,
                                                preferredId = null,
                                                mode = mode,
                                                sink = sink,
                                                ownerType = "recipe_step_image",
                                                ownerName = ownerName,
                                            )
                                        }
                                    }
                                    .orEmpty(),
                        )
                    }
                }
                ?.filter { it.text.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
                ?: recipeJson.instructionTexts("recipeInstructions").map {
                    RecipeStepMutationDto(it)
                }

        return RecipeMutationDto(
            sourceUrl = recipeJson.text("url"),
            imageSourceUrl = recipeJson.text("mirabelle:imageSourceUrl"),
            imageOriginalUrl = recipeJson.text("mirabelle:imageOriginalUrl"),
            name = recipeJson.text("name") ?: throw IllegalArgumentException("Missing recipe name"),
            time = durationMinutes(recipeJson.text("totalTime")).takeIf { it > 0 } ?: 1,
            servings =
                recipeJson
                    .text("recipeYield")
                    ?.let { Regex("""\d+""").find(it)?.value?.toIntOrNull() }
                    ?.takeIf { it > 0 } ?: 1,
            rating = recipeJson["mirabelle:rating"]?.jsonPrimitive?.intOrNull,
            image =
                recipeJson.text("image")?.let {
                    mediaStore.restoreMedia(
                        path = it,
                        entries = entries,
                        preferredId = recipeJson.text("mirabelle:imageId"),
                        mode = mode,
                        sink = sink,
                        ownerType = "recipe_image",
                        ownerName = ownerName,
                    )
                },
            winePairingNotes = recipeJson.text("mirabelle:winePairingNotes").orEmpty(),
            ingredients = ingredients,
            steps = steps,
        )
    }

    private fun JsonObject.toIngredient(
        sink: ArchiveImportSink,
        recipeName: String,
    ): RecipeIngredientDto {
        val name = text("name") ?: throw IllegalArgumentException("Missing ingredient name")
        val archivedIngredientId = text("ingredientId")
        val ingredientId =
            archivedIngredientId?.let {
                if (!ingredientExists(it)) {
                    sink.skip("ingredient", it, "missing ingredient; recreated from $recipeName")
                }
                resolveOrCreateIngredient(it, name)
            }
        return RecipeIngredientDto(
            ingredientId = ingredientId,
            name = name,
            qty = this["qty"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
            unit = text("unit").orEmpty(),
        )
    }
}

private fun RecipeIngredientDto.toText(): String =
    listOf(qty.takeIf { it > 0.0 }?.formatQuantity(), unit.takeIf { it.isNotBlank() }, name)
        .filterNotNull()
        .joinToString(" ")

private fun Double.formatQuantity(): String =
    if (this == roundToInt().toDouble()) roundToInt().toString()
    else toString().trimEnd('0').trimEnd('.')

internal fun JsonObject.text(key: String): String? =
    get(key)?.textValue()?.trim()?.takeIf(String::isNotBlank)

private fun JsonObject.textList(key: String): List<String> =
    when (val value = get(key)) {
        is JsonArray -> value.mapNotNull { it.textValue()?.trim()?.takeIf(String::isNotBlank) }
        else -> listOfNotNull(value?.textValue()?.trim()?.takeIf(String::isNotBlank))
    }

private fun JsonObject.instructionTexts(key: String): List<String> =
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
                ?: instructionTexts("itemListElement")
    }

private fun JsonElement.textValue(): String? =
    when (this) {
        is JsonPrimitive -> contentOrNull
        is JsonObject -> text("text") ?: text("name")
        else -> null
    }

private fun JsonElement.primitiveText(): String? = (this as? JsonPrimitive)?.contentOrNull

private fun JsonElement.jsonArrayOrNull(): JsonArray? = this as? JsonArray

private fun JsonElement.jsonObjectOrNull(): JsonObject? = this as? JsonObject

private fun durationMinutes(value: String?): Int {
    if (value.isNullOrBlank()) return 0
    val hours =
        Regex("""(\d+)\s*H""", RegexOption.IGNORE_CASE).find(value)?.groupValues?.getOrNull(1)
    val minutes =
        Regex("""(\d+)\s*M""", RegexOption.IGNORE_CASE).find(value)?.groupValues?.getOrNull(1)
    val total = (hours?.toIntOrNull() ?: 0) * 60 + (minutes?.toIntOrNull() ?: 0)
    if (total > 0) return total
    return Regex("""(\d+)""").find(value)?.value?.toIntOrNull() ?: 0
}

private fun parseIngredientText(text: String): RecipeIngredientDto {
    val match =
        Regex("""^\s*(\d+(?:[.,]\d+)?|\d+/\d+)\s*([^\d\s,.;()]+)?\s*(.+)$""").find(text)
            ?: return RecipeIngredientDto(name = text.trim(), qty = 0.0, unit = "")
    val qty = match.groupValues.getOrNull(1).orEmpty().toQuantity()
    val unit = match.groupValues.getOrNull(2).orEmpty()
    val name = match.groupValues.getOrNull(3)?.ifBlank { text } ?: text
    return RecipeIngredientDto(name = name.trim(), qty = qty, unit = unit)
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
