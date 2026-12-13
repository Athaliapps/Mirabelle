package com.mirabelle.server.importer

import kotlin.test.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.Jsoup

class RecipeImageMetadataTest {
    @Test
    fun `importers skip broken scripts and take the first nested recipe`() {
        val document =
            Jsoup.parse(
                """
                <script type="application/ld+json">{</script>
                <script type="application/ld+json">
                [{"@type":"WebPage"},{"@graph":[{"itemListElement":[
                    {"@type":["Article","Recipe"],"name":"First"},
                    {"@type":"Recipe","name":"Second"}
                ]}]}]
                </script>
                """
                    .trimIndent()
            )
        assertEquals(JsonPrimitive("First"), extractJsonLdRecipe(document)?.get("name"))
    }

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
