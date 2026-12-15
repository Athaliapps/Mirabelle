package com.mirabelle.app.video

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val SAMPLE_RATE = 16_000
private const val TIMEOUT_US = 10_000L

internal fun decodeAudio(
    source: RandomAccessFile,
    output: RandomAccessFile,
    durationMs: Long,
    active: () -> Unit,
    progress: (Float) -> Unit,
): Long {
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(source.fd, 0, source.length())
        val track =
            (0 until extractor.trackCount).firstOrNull {
                extractor
                    .getTrackFormat(it)
                    .getString(MediaFormat.KEY_MIME)
                    ?.startsWith("audio/") == true
            } ?: return 0L
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        val mime = requireNotNull(format.getString(MediaFormat.KEY_MIME))
        val codec = MediaCodec.createDecoderByType(mime)
        try {
            codec.configure(format, null, null, 0)
            codec.start()
            return AudioDecoder(extractor, codec, output, durationMs).decode(active, progress)
        } finally {
            codec.release()
        }
    } finally {
        extractor.release()
    }
}

private class AudioDecoder(
    private val source: MediaExtractor,
    private val codec: MediaCodec,
    private val output: RandomAccessFile,
    private val durationMs: Long,
) {
    private val bytes = ByteBuffer.allocate(64 * 1024).order(ByteOrder.nativeOrder())
    private var startMs: Long? = null
    private var samples = 0
    private var inputEnded = false
    private var converter: MonoPcm? = null

    fun decode(active: () -> Unit, progress: (Float) -> Unit): Long {
        val info = MediaCodec.BufferInfo()
        var attempts = 0
        var percent = 0
        while (true) {
            active()
            if (!inputEnded && feedInput()) attempts = 0
            val index = codec.dequeueOutputBuffer(info, TIMEOUT_US)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) converter = null
            if (index < 0) {
                if (++attempts > 500) throw LocalVideoError("processing_failed")
                continue
            }
            attempts = 0
            try {
                if (info.size > 0) readOutput(index, info)
            } finally {
                codec.releaseOutputBuffer(index, false)
            }
            val next = (info.presentationTimeUs / (durationMs * 10)).coerceIn(0, 100).toInt()
            if (next > percent) {
                progress(next / 100f)
                percent = next
            }
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
        }
        flush()
        return startMs ?: 0L
    }

    private fun feedInput(): Boolean {
        val index = codec.dequeueInputBuffer(TIMEOUT_US)
        if (index < 0) return false
        val buffer = requireNotNull(codec.getInputBuffer(index))
        val count = source.readSampleData(buffer, 0)
        if (count < 0) {
            codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            inputEnded = true
        } else {
            if (source.sampleTime > MAX_DURATION_MS * 1000) throw LocalVideoError("video_too_long")
            codec.queueInputBuffer(index, 0, count, source.sampleTime, 0)
            source.advance()
        }
        return true
    }

    private fun readOutput(index: Int, info: MediaCodec.BufferInfo) {
        if (startMs == null) startMs = (info.presentationTimeUs / 1000).coerceAtLeast(0)
        val buffer = requireNotNull(codec.getOutputBuffer(index))
        buffer.position(info.offset)
        buffer.limit(info.offset + info.size)
        val pcm = converter ?: createConverter(codec.outputFormat).also { converter = it }
        pcm.accept(buffer)
    }

    private fun createConverter(format: MediaFormat): MonoPcm {
        val encoding =
            if (format.containsKey(MediaFormat.KEY_PCM_ENCODING))
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            else AudioFormat.ENCODING_PCM_16BIT
        return MonoPcm(
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE),
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
            encoding,
        ) { sample ->
            if (++samples > MAX_DURATION_MS * SAMPLE_RATE / 1000)
                throw LocalVideoError("video_too_long")
            bytes.putFloat(sample)
            if (!bytes.hasRemaining()) flush()
        }
    }

    private fun flush() {
        output.write(bytes.array(), 0, bytes.position())
        bytes.clear()
    }
}

internal fun interface SampleWriter {
    fun write(value: Float)
}

internal class MonoPcm(
    private val rate: Int,
    private val channels: Int,
    private val encoding: Int,
    private val output: SampleWriter,
) {
    private var remaining = rate
    private var sum = 0f

    init {
        require(rate in 1_000..384_000 && channels in 1..32)
        require(
            encoding == AudioFormat.ENCODING_PCM_16BIT || encoding == AudioFormat.ENCODING_PCM_FLOAT
        )
    }

    fun accept(buffer: ByteBuffer) {
        buffer.order(ByteOrder.nativeOrder())
        while (buffer.hasRemaining()) {
            var mono = 0f
            repeat(channels) {
                val sample =
                    if (encoding == AudioFormat.ENCODING_PCM_FLOAT) buffer.float.coerceIn(-1f, 1f)
                    else buffer.short / 32768f
                if (sample.isFinite()) mono += sample
            }
            resample(mono / channels)
        }
    }

    private fun resample(sample: Float) {
        // Keep the fractional sample position across codec buffers.
        var span = SAMPLE_RATE
        while (span > 0) {
            val weight = minOf(span, remaining)
            sum += weight * sample
            remaining -= weight
            span -= weight
            if (remaining == 0) {
                output.write(sum / rate)
                remaining = rate
                sum = 0f
            }
        }
    }
}
