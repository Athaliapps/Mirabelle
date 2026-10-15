package com.mirabelle.shared.repository

import io.ktor.http.Url
import kotlin.test.Test
import kotlin.test.assertEquals

class ImageUrlsTest {
    @Test
    fun remotePreviewUsesApiOriginAndPreservesSourceQuery() {
        val source =
            "https://img.thewhiskyexchange.com/1400/obnob.non3.jpg?v=202407241&token=a%2Bb#image"
        for (base in listOf("https://mirabelle.test", "https://mirabelle.test/")) {
            val preview = Url(imagePreviewUrl(base, source))
            assertEquals("mirabelle.test", preview.host)
            assertEquals("/api/images/preview", preview.encodedPath)
            assertEquals(source, preview.parameters["url"])
            assertEquals(setOf("url"), preview.parameters.names())
            assertEquals("", preview.fragment)
        }
    }
}
