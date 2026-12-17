package com.mirabelle.app.video

import android.content.ClipData
import android.content.Intent
import android.media.AudioFormat
import android.net.Uri
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidVideoTest {
    private val context
        get() = RuntimeEnvironment.getApplication()

    private val uri = Uri.parse("content://gallery/recipe.mp4")
    private val caption = "Recipe https://youtu.be/123456789ab"

    @Test
    fun acceptsTextAndVideoSharesButLeavesAuthCallbacksAlone() {
        val auth = Intent(Intent.ACTION_VIEW, Uri.parse("app://oauth/callback"))
        assertNull(readVideoShare(auth))
        val text =
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, caption)
        assertEquals(AndroidVideoShare(caption), readVideoShare(text))
        val stream = Intent(text).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri)
        assertEquals(AndroidVideoShare(caption, uri, true), readVideoShare(stream))
        val clip = Intent(Intent.ACTION_SEND).setType("video/*")
        clip.clipData = ClipData.newRawUri("recipe", uri)
        assertEquals(AndroidVideoShare("", uri, true), readVideoShare(clip))
        clip.addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        assertNull(readVideoShare(clip))
    }

    @Test
    fun combinesSeparateCaptionLinkAndMovieItemsWithoutLabelsOrDuplicates() {
        val link = "https://youtu.be/123456789ab"
        val data = ClipData.newPlainText("App label", "Mix 200 g flour")
        data.addItem(ClipData.Item(Uri.parse(link)))
        data.addItem(ClipData.Item(uri))
        data.addItem(ClipData.Item("Bake for 25 min."))
        val share =
            Intent(Intent.ACTION_SEND)
                .setType("video/mp4")
                .putExtra(Intent.EXTRA_TEXT, "Mix 200 g flour")
                .putExtra(Intent.EXTRA_TITLE, "App title")
        share.clipData = data
        val expected = AndroidVideoShare("Mix 200 g flour\n$link\nBake for 25 min.", uri, true)
        assertEquals(expected, readVideoShare(share))
        share.putExtra(Intent.EXTRA_TEXT, "Mix 200 g flour\n$link")
        assertEquals(expected, readVideoShare(share))
        share.removeExtra(Intent.EXTRA_TEXT)
        assertEquals(expected, readVideoShare(share))
    }

    @Test
    fun newSharesHaveSeparateOwnersAndAccountChangesReleasePendingVideo() = runBlocking {
        VideoShares.clear()
        val share =
            Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri)
        receiveAndroidVideoShare(context, share)
        val first = requireNotNull(VideoShares.pending.value)
        receiveAndroidVideoShare(context, share)
        assertEquals(first, VideoShares.take(first.id))
        val second = requireNotNull(VideoShares.pending.value)
        assertTrue(first.id != second.id)
        first.video?.close()
        VideoShares.clear()
        assertNull(VideoShares.pending.value)
        val video = requireNotNull(second.video)
        assertFailsWith<CancellationException> { video.analyze {} }
        Unit
    }

    @Test
    fun invalidSharesCannotOpenFilesOrNetworkUrls() = runBlocking {
        for (invalid in listOf("file:///private", "https://example.com/recipe.mp4", "")) {
            val video = AndroidVideo(context, Uri.parse(invalid))
            assertEquals(
                "video_unavailable",
                assertFailsWith<LocalVideoError> { video.analyze {} }.code,
            )
            video.close()
        }
    }

    @Test
    fun closingBeforeAnalysisRevokesAccess() = runBlocking {
        val video = AndroidVideo(context, uri)
        video.close()
        assertFailsWith<CancellationException> { video.analyze {} }
        Unit
    }

    @Test
    fun copyEnforcesLimitForUnknownLengthsAndLeavesNoFiles() {
        val directory = File(context.cacheDir, "copy-test").apply { mkdirs() }
        withTemporaryVideoFile(directory) { file ->
            copyVideo(ByteArrayInputStream(ByteArray(8)), file, 8) {}
            assertEquals(8L, file.length())
            assertTrue(directory.listFiles()!!.isEmpty())
        }
        val error =
            assertFailsWith<LocalVideoError> {
                withTemporaryVideoFile(directory) { file ->
                    copyVideo(ByteArrayInputStream(ByteArray(9)), file, 8) {}
                }
            }
        assertEquals("source_too_large", error.code)
        assertTrue(directory.listFiles()!!.isEmpty())
        assertFailsWith<CancellationException> {
            withTemporaryVideoFile(directory) { file ->
                copyVideo(ByteArrayInputStream(ByteArray(10)), file, 10) {
                    throw CancellationException()
                }
            }
        }
        assertTrue(directory.listFiles()!!.isEmpty())
    }

    @Test
    fun durationAndFrameSamplesAreBounded() {
        assertEquals(1_200_000L, checkedDurationMillis("1200000"))
        assertEquals(
            "video_too_long",
            assertFailsWith<LocalVideoError> { checkedDurationMillis("1200001") }.code,
        )
        for (value in listOf(null, "0", "-1", "unknown")) {
            assertEquals(
                "duration_unavailable",
                assertFailsWith<LocalVideoError> { checkedDurationMillis(value) }.code,
            )
        }
        assertEquals(1, frameOffsets(1).size)
        val offsets = frameOffsets(1_200_000)
        assertEquals(12, offsets.size)
        assertTrue(offsets.zipWithNext().all { (a, b) -> a < b })
        assertTrue(offsets.all { it in 0 until 1_200_000L })
    }

    @Test
    fun transcriptKeepsTimestampsAndRemovesRepeatedFrameText() {
        val transcript = VideoTranscript(3500L)
        transcript.add(" Stir ", 3000L, "speech")
        transcript.add("200 g farine", 1500L, "visual")
        transcript.add("200 g farine", 2500L, "visual")
        transcript.add("  ", 100L, "visual")
        transcript.add("too late", 4000L, "speech")
        val result = transcript.result()
        assertEquals(3.5, result.durationSeconds)
        assertEquals(listOf<Long?>(1500L, 3000L), result.segments.map { it.offsetMs })
        assertEquals(listOf("visual", "speech"), result.segments.map { it.kind })
        assertEquals(listOf("200 g farine", "Stir"), result.segments.map { it.text })
    }

    @Test
    fun transcriptRejectsExcessContent() {
        val transcript = VideoTranscript(3500L)
        assertTrue(transcript.result().segments.isEmpty())
        transcript.add("a".repeat(100_000), 0, "speech")
        assertEquals(
            "source_too_large",
            assertFailsWith<LocalVideoError> { transcript.add("x", 1, "visual") }.code,
        )
        val many = VideoTranscript(3500L)
        repeat(2000) { many.add("x", it.toLong(), "speech") }
        assertEquals(
            "source_too_large",
            assertFailsWith<LocalVideoError> { many.add("x", 2000L, "speech") }.code,
        )
    }

    @Test
    fun convertsStereoPcmAcrossBuffersWithoutRateDrift() {
        val result = mutableListOf<Float>()
        val pcm = MonoPcm(44100, 2, AudioFormat.ENCODING_PCM_16BIT) { result.add(it) }
        val input = ByteBuffer.allocate(441 * 4).order(ByteOrder.nativeOrder())
        repeat(441) { input.putShort(16384).putShort(0) }
        repeat(100) {
            input.rewind()
            pcm.accept(input)
        }
        assertEquals(16_000, result.size)
        assertTrue(result.all { it == .25f })
    }

    @Test
    fun supportsFloatPcmAndUpsampling() {
        val result = mutableListOf<Float>()
        val pcm = MonoPcm(8000, 1, AudioFormat.ENCODING_PCM_FLOAT) { result.add(it) }
        val input = ByteBuffer.allocate(8).order(ByteOrder.nativeOrder())
        input.putFloat(.5f).putFloat(-.5f).flip()
        pcm.accept(input)
        assertEquals(listOf(.5f, .5f, -.5f, -.5f), result)
    }
}
