package com.mirabelle.server.images

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ImageStorageTest {
    @Test
    fun rejectsPathsThatEscapeImageRoot() {
        val root = createTempDirectory(prefix = "mirabelle-images-").toFile()
        val storage = ImageStorage(root = root)

        listOf("../outside.webp", "/tmp/outside.webp", "nested/image.webp", "nested\\image.webp")
            .forEach { path ->
                assertFailsWith<IllegalArgumentException> { storage.fileFor(path) }
                assertFailsWith<IllegalArgumentException> { storage.delete(path) }
            }

        root.deleteRecursively()
    }

    @Test
    fun resolvesNormalImagePathsInsideRoot() {
        val root = createTempDirectory(prefix = "mirabelle-images-").toFile()
        val storage = ImageStorage(root = root)

        val file = storage.fileFor("00000000-0000-0000-0000-000000000000.webp")

        assertTrue(file.canonicalPath.startsWith(root.canonicalPath + File.separator))
        root.deleteRecursively()
    }
}
