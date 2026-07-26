package com.mirabelle.server.routes

import io.ktor.http.content.PartData
import io.ktor.utils.io.readAvailable
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun PartData.FileItem.readBytesWithLimit(
    maxBytes: Long,
    tempPrefix: String,
    tempSuffix: String,
    tooLargeMessage: String,
): ByteArray =
    withContext(Dispatchers.IO) {
        val temp = File.createTempFile(tempPrefix, tempSuffix)
        try {
            val channel = provider()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            temp.outputStream().use { output ->
                while (true) {
                    val read = channel.readAvailable(buffer, 0, buffer.size)
                    if (read == -1) break
                    total += read
                    if (total > maxBytes) {
                        throw IllegalArgumentException(tooLargeMessage)
                    }
                    output.write(buffer, 0, read)
                }
            }
            temp.readBytes()
        } finally {
            temp.delete()
        }
    }
