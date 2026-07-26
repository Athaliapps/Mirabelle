package com.mirabelle.server.routes

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class ImageRoutesTest {
    @Test
    fun imageUrlImportOnlyAdvertisesServerSupportedImageFormats() {
        assertContains(SUPPORTED_IMAGE_IMPORT_ACCEPT_HEADER, "image/jpeg")
        assertContains(SUPPORTED_IMAGE_IMPORT_ACCEPT_HEADER, "image/png")
        assertContains(SUPPORTED_IMAGE_IMPORT_ACCEPT_HEADER, "image/webp")
        assertFalse(SUPPORTED_IMAGE_IMPORT_ACCEPT_HEADER.contains("image/avif"))
        assertFalse(SUPPORTED_IMAGE_IMPORT_ACCEPT_HEADER.contains("image/apng"))
        assertFalse(SUPPORTED_IMAGE_IMPORT_ACCEPT_HEADER.contains("*/*"))
    }
}
