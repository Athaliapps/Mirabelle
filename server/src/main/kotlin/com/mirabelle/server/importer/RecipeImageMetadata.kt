package com.mirabelle.server.importer

import java.net.URI
import kotlinx.serialization.json.*
import org.jsoup.nodes.Document

internal fun publishedImageUrl(document: Document, value: JsonElement?): String? {
    fun values(element: JsonElement?): List<String> =
        when (element) {
            is JsonPrimitive -> listOfNotNull(element.contentOrNull)
            is JsonArray -> element.flatMap(::values)
            is JsonObject -> values(element["contentUrl"]) + values(element["url"])
            else -> emptyList()
        }
    val options =
        values(value) + document.select("meta[property=og:image]").map { it.attr("content") }
    return options.firstNotNullOfOrNull { raw ->
        runCatching { URI(document.location()).resolve(raw.trim()) }
            .getOrNull()
            ?.takeIf {
                it.scheme in setOf("http", "https") && it.host != null && it.userInfo == null
            }
            ?.toString()
    }
}
