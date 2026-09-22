package com.mirabelle.brand.export

import com.mirabelle.brand.BrandColor
import com.mirabelle.brand.BrandFont
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.util.TimeZone
import java.util.zip.ZipFile
import kotlin.io.path.createDirectories
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

class BrandAssetExporterTest {
    private val metadata = BrandExportMetadata("1.0.0", "a".repeat(40), true)

    @Test
    fun `archive is deterministic across output paths source mtimes and time zones`() =
        withFixture { root ->
            val originalZone = TimeZone.getDefault()
            try {
                TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Honolulu"))
                val first = root.resolve("first/brand.zip")
                exportBrandAssets(root, first, metadata)
                brandAssetSources().values.forEach {
                    Files.setLastModifiedTime(
                        root.resolve(it),
                        FileTime.fromMillis(1_800_000_000_000),
                    )
                }
                TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
                val second = root.resolve("second/brand.zip")
                exportBrandAssets(root, second, metadata)
                assertContentEquals(first.readBytes(), second.readBytes())
                assertEquals(
                    "${sha256(first.readBytes())}  brand.zip\n",
                    first.resolveSibling("brand.zip.sha256").readText(),
                )
            } finally {
                TimeZone.setDefault(originalZone)
            }
        }

    @Test
    fun `manifest covers every payload and preserves approved asset bytes only`() =
        withFixture { root ->
            root
                .resolve("composeApp/src/commonMain/composeResources/font/do-not-export.txt")
                .writeText("unrelated")
            val archive = root.resolve("brand.zip")
            exportBrandAssets(root, archive, metadata)
            ZipFile(archive.toFile()).use { zip ->
                val names = zip.entries().asSequence().map { it.name }.toList()
                assertEquals(names.sorted(), names)
                assertEquals(
                    brandAssetSources().keys + setOf("tokens.css", "fonts.css", "manifest.json"),
                    names.toSet(),
                )
                val manifest =
                    Json.parseToJsonElement(
                            zip.getInputStream(zip.getEntry("manifest.json")).reader().readText()
                        )
                        .jsonObject
                assertEquals("1", manifest.getValue("formatVersion").jsonPrimitive.content)
                assertEquals(
                    metadata.packageVersion,
                    manifest.getValue("packageVersion").jsonPrimitive.content,
                )
                assertEquals(
                    metadata.sourceRevision,
                    manifest.getValue("sourceRevision").jsonPrimitive.content,
                )
                assertEquals("true", manifest.getValue("sourceDirty").jsonPrimitive.content)
                val files = manifest.getValue("files").jsonArray
                assertEquals(
                    names.toSet() - "manifest.json",
                    files.map { it.jsonObject.getValue("path").jsonPrimitive.content }.toSet(),
                )
                files.forEach {
                    val file = it.jsonObject
                    val bytes =
                        zip.getInputStream(
                                zip.getEntry(file.getValue("path").jsonPrimitive.content)
                            )
                            .readBytes()
                    assertEquals(sha256(bytes), file.getValue("sha256").jsonPrimitive.content)
                    assertEquals(bytes.size.toLong(), file.getValue("sizeBytes").jsonPrimitive.long)
                }
                brandAssetSources().forEach { (name, source) ->
                    assertContentEquals(
                        root.resolve(source).readBytes(),
                        zip.getInputStream(zip.getEntry(name)).readBytes(),
                    )
                }
            }
        }

    @Test
    fun `generated CSS retains every shared palette value and resolvable font weight`() {
        val declarations =
            Regex("--mirabelle-([a-z-]+): (#([0-9a-f]{6}));").findAll(brandTokensCss()).toList()
        assertEquals(BrandColor.entries.size, declarations.size)
        assertEquals(
            BrandColor.entries.map { it.argb and 0xFFFFFF }.sorted(),
            declarations.map { it.groupValues[3].toLong(16) }.sorted(),
        )
        assertTrue(brandTokensCss().contains("--mirabelle-radius-card: 18px;"))
        assertTrue(brandTokensCss().contains("--mirabelle-type-body-large-line-height: 22px;"))
        BrandFont.entries.forEach {
            assertTrue(brandFontsCss().contains("url('fonts/${it.fileName}')"))
            assertTrue(brandFontsCss().contains("font-weight: ${it.weight};"))
            assertTrue("fonts/${it.fileName}" in brandAssetSources())
        }
    }

    @Test
    fun `missing licensed assets and unsafe metadata fail before archive creation`() =
        withFixture { root ->
            Files.delete(root.resolve("brandTokens/licenses/DM-Sans-OFL.txt"))
            val archive = root.resolve("brand.zip")
            assertFailsWith<IllegalArgumentException> { exportBrandAssets(root, archive, metadata) }
            assertFalse(Files.exists(archive))
            assertFailsWith<IllegalArgumentException> {
                BrandExportMetadata("../latest", "a".repeat(40), false)
            }
            assertFailsWith<IllegalArgumentException> {
                BrandExportMetadata("1.0.0", "unknown", false)
            }
        }

    private fun withFixture(block: (Path) -> Unit) {
        val root = Files.createTempDirectory("mirabelle-brand-test-")
        try {
            brandAssetSources().forEach { (entry, source) ->
                root
                    .resolve(source)
                    .apply { parent.createDirectories() }
                    .writeText("fixture:$entry\n")
            }
            block(root)
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
