package com.mirabelle.server.importer

import kotlin.test.*
import kotlinx.serialization.json.Json
import org.jsoup.Jsoup

class RecipeImageMetadataTest {
    @Test
    fun `JSON LD variants resolve against fetched page`() {
        val document =
            Jsoup.parse(
                "<meta property='og:image' content='/fallback.png'>",
                "https://example.org/recipes/tart",
            )
        for (json in
            listOf(
                "\"/cover.jpg\"",
                "[\"/cover.jpg\"]",
                "{\"url\":\"/cover.jpg\"}",
                "{\"contentUrl\":\"/cover.jpg\"}",
            )) {
            assertEquals(
                "https://example.org/cover.jpg",
                publishedImageUrl(document, Json.parseToJsonElement(json)),
            )
        }
        assertEquals("https://example.org/fallback.png", publishedImageUrl(document, null))
        assertEquals(
            "https://example.org/fallback.png",
            publishedImageUrl(document, Json.parseToJsonElement("\"javascript:bad\"")),
        )
        assertNull(publishedImageUrl(Jsoup.parse("", "https://example.org"), null))
    }
}
