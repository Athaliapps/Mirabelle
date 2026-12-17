package com.mirabelle.app.video

import android.content.res.AssetManager
import android.os.ParcelFileDescriptor
import androidx.annotation.Keep
import java.io.RandomAccessFile

@Keep
internal class AndroidWhisper(
    private val cancelled: () -> Boolean,
    private val progress: (Float) -> Unit,
    private val emit: (Long, String) -> Unit,
) {
    init {
        System.loadLibrary("mirabelle_video")
    }

    fun isCancelled() = cancelled()

    fun onProgress(value: Float) = progress(value)

    fun onSegment(startMs: Long, bytes: ByteArray) = emit(startMs, bytes.decodeToString())

    fun run(assets: AssetManager, audio: RandomAccessFile): Boolean =
        ParcelFileDescriptor.dup(audio.fd).use {
            transcribe(assets, it.fd, (audio.length() / Float.SIZE_BYTES).toInt())
        }

    private external fun transcribe(assets: AssetManager, descriptor: Int, samples: Int): Boolean
}
