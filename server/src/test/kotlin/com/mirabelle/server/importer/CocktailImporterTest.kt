package com.mirabelle.server.importer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CocktailImporterTest {
    private val importer = CocktailImporter { setOf("oz", "ml", "dash", "dashes") }

    @Test
    fun importsDirectRecipeJsonLd() {
        val result =
            importer.importJsonLd(
                """
                {
                  "@context": "https://schema.org",
                  "@type": "Recipe",
                  "name": "Negroni",
                  "description": "Bittersweet aperitivo.",
                  "totalTime": "PT5M",
                  "recipeYield": "1 cocktail",
                  "keywords": "gin, aperitivo",
                  "recipeCategory": "Cocktail",
                  "image": "https://example.com/negroni.jpg",
                  "recipeIngredient": ["1 oz gin", "1 oz sweet vermouth", "1 oz Campari"],
                  "recipeInstructions": [
                    {"@type": "HowToStep", "text": "Stir with ice."},
                    {"@type": "HowToStep", "text": "Strain into a rocks glass."}
                  ]
                }
                """
                    .trimIndent()
            )

        assertEquals("Negroni", result.cocktail.name)
        assertEquals("Bittersweet aperitivo.", result.cocktail.description)
        assertEquals("https://example.com/negroni.jpg", result.imageUrl)
        assertEquals(3, result.cocktail.ingredients.size)
        assertEquals("oz", result.cocktail.ingredients.first().unit)
        assertEquals("Stir with ice.", result.cocktail.steps.first().text)
    }

    @Test
    fun importsRecipeFromArrayGraphAndTypeArray() {
        val result =
            importer.importJsonLd(
                """
                [
                  {
                    "@graph": [
                      {"@type": "WebPage", "name": "Not a recipe"},
                      {
                        "@type": ["Thing", "Recipe"],
                        "name": "Margarita",
                        "prepTime": "PT7M",
                        "recipeYield": "2 drinks",
                        "image": {"url": "https://example.com/margarita.webp"},
                        "recipeIngredient": ["60 ml tequila", "30 ml lime juice"],
                        "recipeInstructions": {"text": "Shake and strain."}
                      }
                    ]
                  }
                ]
                """
                    .trimIndent()
            )

        assertEquals("Margarita", result.cocktail.name)
        assertEquals("https://example.com/margarita.webp", result.imageUrl)
        assertEquals("ml", result.cocktail.ingredients.first().unit)
        assertEquals("Shake and strain.", result.cocktail.steps.single().text)
    }

    @Test
    fun resolvesImportedImageUrlAgainstSourcePage() {
        val result =
            importer.importJsonLd(
                """
                {
                  "@type": "Recipe",
                  "name": "Daiquiri",
                  "image": "/assets/daiquiri.jpg",
                  "recipeIngredient": ["60 ml rum", "30 ml lime juice"],
                  "recipeInstructions": ["Shake with ice."]
                }
                """
                    .trimIndent(),
                baseUrl = "https://example.com/cocktails/daiquiri",
            )

        assertEquals("https://example.com/assets/daiquiri.jpg", result.imageUrl)
    }

    @Test
    fun resolvesProtocolRelativeImportedImageUrl() {
        val result =
            importer.importJsonLd(
                """
                {
                  "@type": "Recipe",
                  "name": "Highball",
                  "image": "//cdn.example.com/highball.webp",
                  "recipeIngredient": ["60 ml whisky", "120 ml soda"],
                  "recipeInstructions": ["Build over ice."]
                }
                """
                    .trimIndent(),
                baseUrl = "https://example.com/drinks/highball",
            )

        assertEquals("https://cdn.example.com/highball.webp", result.imageUrl)
    }

    @Test
    fun rejectsMalformedOrIncompleteJsonLd() {
        assertFailsWith<IllegalArgumentException> { importer.importJsonLd("{") }

        assertFailsWith<IllegalArgumentException> {
            importer.importJsonLd(
                """
                {"@type": "Recipe", "name": "Empty", "recipeIngredient": [], "recipeInstructions": []}
                """
                    .trimIndent()
            )
        }
    }
}
