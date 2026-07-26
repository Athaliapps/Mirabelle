package com.mirabelle.server.archive

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal fun ZipOutputStream.writeJson(path: String, content: String) {
    putNextEntry(ZipEntry(path))
    write(content.encodeToByteArray())
    closeEntry()
}

internal fun ByteArray.readArchiveEntries(): Map<String, ByteArray> {
    val maxArchiveBytes =
        System.getenv("MIRABELLE_MAX_IMPORT_BYTES")?.toLongOrNull() ?: 104_857_600L
    val maxEntryBytes =
        System.getenv("MIRABELLE_MAX_IMPORT_ENTRY_BYTES")?.toLongOrNull() ?: 25_165_824L
    require(size.toLong() <= maxArchiveBytes) { "Archive is too large" }
    val entries = linkedMapOf<String, ByteArray>()
    var totalBytes = 0L
    ZipInputStream(ByteArrayInputStream(this)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            if (!entry.isDirectory) {
                require(entry.name.isSafeArchiveEntryPath()) { "Archive contains an unsafe path" }
                val bytes = zip.readEntryBytes(maxEntryBytes)
                totalBytes += bytes.size
                require(totalBytes <= maxArchiveBytes) { "Archive is too large" }
                entries[entry.name] = bytes
            }
            zip.closeEntry()
        }
    }
    return entries
}

private fun String.isSafeArchiveEntryPath(): Boolean =
    isNotBlank() &&
        !startsWith("/") &&
        !startsWith("\\") &&
        !contains("\\") &&
        split('/').none { it.isBlank() || it == "." || it == ".." }

private fun ZipInputStream.readEntryBytes(maxEntryBytes: Long): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val read = read(buffer)
        if (read == -1) break
        total += read
        require(total <= maxEntryBytes) { "Archive entry is too large" }
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}
