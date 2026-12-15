package com.mirabelle.app.video

import java.io.File
import java.io.RandomAccessFile
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DownloadedVideoTest {
    private val context
        get() = RuntimeEnvironment.getApplication()

    private val directory
        get() = File(context.cacheDir, "download-test").apply { mkdirs() }

    private lateinit var file: RandomAccessFile

    private fun open(): RandomAccessFile = openTemporaryVideoFile(directory).also { file = it }

    @Test
    fun keepsOnlyTheWrittenBytesAndReleasesFileOnClose() = runBlocking {
        val video =
            downloadAndroidVideo(context, ::open) { append ->
                val bytes = byteArrayOf(1, 2, 3)
                append(bytes, bytes.size)
                bytes[0] = 4
                append(bytes, 1)
            }
        try {
            assertTrue(directory.listFiles()!!.isEmpty())
            assertEquals(4L, file.length())
            val result = ByteArray(4)
            file.readFully(result)
            assertContentEquals(byteArrayOf(1, 2, 3, 4), result)
        } finally {
            video.close()
            video.close()
        }
        assertFalse(file.fd.valid())
        assertFailsWith<CancellationException> { video.analyze {} }
        Unit
    }

    @Test
    fun invalidWritesCannotLeaveOpenFiles() = runBlocking {
        for (count in listOf(-1, 0, 3)) {
            val failure =
                assertFailsWith<LocalVideoError> {
                    downloadAndroidVideo(context, ::open) { append -> append(ByteArray(2), count) }
                }
            assertEquals("video_unavailable", failure.code)
            assertFalse(file.fd.valid())
        }
        val error =
            assertFailsWith<LocalVideoError> {
                downloadAndroidVideo(context, ::open) { append ->
                    append(ByteArray(4), 4)
                    throw LocalVideoError("video_too_long")
                }
            }
        assertEquals("video_too_long", error.code)
        assertFalse(file.fd.valid())
    }

    @Test
    fun unreadableVideoReleasesItsFileAfterAnalysis() = runBlocking {
        val video = downloadAndroidVideo(context, ::open) { append -> append(ByteArray(8), 8) }
        try {
            assertFailsWith<LocalVideoError> { video.analyze {} }
            assertFalse(file.fd.valid())
        } finally {
            video.close()
        }
    }

    @Test
    fun cancellationClosesAPartialDownload() = runBlocking {
        val writing = CompletableDeferred<Unit>()
        val download = launch {
            downloadAndroidVideo(context, ::open) { append ->
                append(ByteArray(8), 8)
                writing.complete(Unit)
                awaitCancellation()
            }
        }
        writing.await()
        assertTrue(file.fd.valid())
        download.cancelAndJoin()
        assertFalse(file.fd.valid())
        assertTrue(directory.listFiles()!!.isEmpty())
    }

    @Test
    fun rejectsTheFirstByteOverTheLimit() = runBlocking {
        val chunk = ByteArray(1_000_000)
        val error =
            assertFailsWith<LocalVideoError> {
                downloadAndroidVideo(context, ::open) { append ->
                    repeat(100) { append(chunk, chunk.size) }
                    assertEquals(100_000_000L, file.length())
                    append(chunk, 1)
                }
            }
        assertEquals("source_too_large", error.code)
        assertFalse(file.fd.valid())
    }
}
