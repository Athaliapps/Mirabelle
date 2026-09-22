package com.mirabelle.brand.export

import com.mirabelle.brand.BrandColor
import com.mirabelle.brand.BrandFont
import com.mirabelle.brand.BrandRadius
import com.mirabelle.brand.BrandSize
import com.mirabelle.brand.BrandSpacing
import com.mirabelle.brand.BrandTextStyle
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.security.MessageDigest
import java.time.LocalDateTime
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createDirectories
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.writeText

data class BrandExportMetadata(
    val packageVersion: String,
    val sourceRevision: String,
    val sourceDirty: Boolean,
) {
    init {
        require(packageVersion.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+(?:[-+][A-Za-z0-9.-]+)?"))) {
            "Brand package version must be a semantic version."
        }
        require(sourceRevision.matches(Regex("[a-fA-F0-9]{40}|[a-fA-F0-9]{64}"))) {
            "Source revision must be a complete Git commit hash."
        }
    }
}

/**
 * Only these presentation assets cross the OSS/Cloud boundary. Never export an entire directory.
 */
fun brandAssetSources(): Map<String, String> = buildMap {
    BrandFont.entries.forEach { font ->
        put(
            "fonts/${font.fileName}",
            "composeApp/src/commonMain/composeResources/font/${font.fileName}",
        )
    }
    listOf("favicon.svg", "favicon-16.png", "favicon-32.png", "apple-touch-icon.png").forEach { icon
        ->
        put("icons/$icon", "composeApp/src/wasmJsMain/resources/$icon")
    }
    put(
        "icons/mirabelle_icon.png",
        "composeApp/src/commonMain/composeResources/drawable/mirabelle_icon.png",
    )
    put("licenses/LICENSE", "LICENSE")
    put("licenses/THIRD_PARTY_NOTICES.md", "THIRD_PARTY_NOTICES.md")
    put("licenses/DM-Sans-OFL.txt", "brandTokens/licenses/DM-Sans-OFL.txt")
}

/**
 * CSS lengths use px: Compose converts the same logical values to dp/sp at its renderer boundary.
 */
fun brandTokensCss(): String = buildString {
    appendLine("/* Generated from Mirabelle brand tokens. Do not edit. */")
    appendLine(":root {")
    BrandColor.entries.forEach { color ->
        require(color.argb ushr 24 == 0xFFL) { "Exported brand colors must be opaque." }
        val hex = (color.argb and 0xFFFFFF).toString(16).padStart(6, '0')
        appendLine("  --mirabelle-${cssName(color.name)}: #$hex;")
    }
    BrandSpacing.entries.forEach { appendLength("spacing-${cssName(it.name)}", it.value) }
    BrandRadius.entries.forEach { appendLength("radius-${cssName(it.name)}", it.value) }
    BrandSize.entries.forEach { appendLength("size-${cssName(it.name)}", it.value) }
    BrandTextStyle.entries.forEach {
        val prefix = "type-${cssName(it.name)}"
        appendLength("$prefix-size", it.fontSize)
        appendLength("$prefix-line-height", it.lineHeight)
        appendLine("  --mirabelle-$prefix-weight: ${it.fontWeight};")
    }
    appendLine("  --mirabelle-font-sans: 'DM Sans', system-ui, sans-serif;")
    appendLine("  --mirabelle-font-editorial: Georgia, serif;")
    appendLine("}")
}

fun brandFontsCss(): String = buildString {
    appendLine("/* Bundled DM Sans, SIL Open Font License 1.1. See licenses/DM-Sans-OFL.txt. */")
    BrandFont.entries.forEach {
        appendLine("@font-face {")
        appendLine("  font-family: 'DM Sans';")
        appendLine("  src: url('fonts/${it.fileName}') format('truetype');")
        appendLine("  font-style: normal;")
        appendLine("  font-weight: ${it.weight};")
        appendLine("  font-display: swap;")
        appendLine("}")
    }
}

fun exportBrandAssets(repositoryRoot: Path, archive: Path, metadata: BrandExportMetadata) {
    val entries = sortedMapOf<String, ByteArray>()
    brandAssetSources().forEach { (entry, source) ->
        val input = repositoryRoot.resolve(source)
        require(Files.isRegularFile(input, LinkOption.NOFOLLOW_LINKS)) {
            "Missing brand asset: $source"
        }
        entries[entry] = input.readBytes()
    }
    entries["tokens.css"] = brandTokensCss().toByteArray(Charsets.UTF_8)
    entries["fonts.css"] = brandFontsCss().toByteArray(Charsets.UTF_8)
    entries["manifest.json"] = manifest(metadata, entries).toByteArray(Charsets.UTF_8)

    archive.toAbsolutePath().parent.createDirectories()
    ZipOutputStream(Files.newOutputStream(archive)).use { zip ->
        entries.forEach { (name, contents) ->
            val entry =
                ZipEntry(name).apply {
                    // Stored entries avoid compressor-version differences; local DOS time avoids
                    // zones.
                    method = ZipEntry.STORED
                    // Avoid the 1980-01-01 DOS sentinel, which adds zone-dependent extra fields.
                    timeLocal = LocalDateTime.of(2000, 1, 1, 0, 0)
                    size = contents.size.toLong()
                    compressedSize = contents.size.toLong()
                    crc = CRC32().apply { update(contents) }.value
                }
            zip.putNextEntry(entry)
            zip.write(contents)
            zip.closeEntry()
        }
    }
    archive
        .resolveSibling("${archive.name}.sha256")
        .writeText("${sha256(archive.readBytes())}  ${archive.name}\n", Charsets.UTF_8)
}

private fun manifest(metadata: BrandExportMetadata, entries: Map<String, ByteArray>): String =
    buildString {
        appendLine("{")
        appendLine("  \"formatVersion\": 1,")
        appendLine("  \"packageVersion\": \"${metadata.packageVersion}\",")
        appendLine("  \"sourceRevision\": \"${metadata.sourceRevision}\",")
        appendLine("  \"sourceDirty\": ${metadata.sourceDirty},")
        appendLine("  \"files\": [")
        entries.entries.forEachIndexed { index, (path, bytes) ->
            val comma = if (index == entries.size - 1) "" else ","
            appendLine(
                "    {\"path\": \"$path\", \"sha256\": \"${sha256(bytes)}\", \"sizeBytes\": ${bytes.size}}$comma"
            )
        }
        appendLine("  ]")
        appendLine("}")
    }

private fun StringBuilder.appendLength(name: String, value: Int) {
    require(value > 0) { "Brand lengths must be positive." }
    appendLine("  --mirabelle-$name: ${value}px;")
}

private fun cssName(value: String): String =
    value.replace(Regex("([a-z0-9])([A-Z])"), "$1-$2").lowercase()

fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

fun main(args: Array<String>) {
    require(args.size == 5) {
        "Usage: <repository-root> <archive> <version> <source-revision> <source-dirty>"
    }
    exportBrandAssets(
        Path.of(args[0]),
        Path.of(args[1]),
        BrandExportMetadata(args[2], args[3], args[4].toBooleanStrict()),
    )
    println("Exported ${args[1]}")
}
