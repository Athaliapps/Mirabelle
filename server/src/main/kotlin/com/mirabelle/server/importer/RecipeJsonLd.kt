package com.mirabelle.server.importer

import kotlinx.serialization.json.*
import org.jsoup.nodes.Document

internal fun extractJsonLdRecipe(document: Document): JsonObject? =
    document.select("script[type=application/ld+json]").asSequence().firstNotNullOfOrNull { script
        ->
        runCatching { Json.parseToJsonElement(script.data()) }.getOrNull()?.firstRecipe()
    }

internal fun JsonElement.firstRecipe(): JsonObject? =
    when (this) {
        is JsonArray -> firstNotNullOfOrNull { it.firstRecipe() }
        is JsonObject ->
            if (isRecipe()) this
            else get("@graph")?.firstRecipe() ?: get("itemListElement")?.firstRecipe()
        else -> null
    }

private fun JsonObject.isRecipe(): Boolean =
    when (val type = get("@type")) {
        is JsonPrimitive -> type.contentOrNull == "Recipe"
        is JsonArray -> type.any { (it as? JsonPrimitive)?.contentOrNull == "Recipe" }
        else -> false
    }
