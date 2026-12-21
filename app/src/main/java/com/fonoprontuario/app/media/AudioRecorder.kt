package com.fonoprontuario.app.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.io.IOException

class AudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var target: File? = null

    @Throws(IOException::class)
    fun start(file: File) {
        val newRecorder = createRecorder()
        try {
            newRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            newRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            newRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            newRecorder.setAudioSamplingRate(44_100)
            newRecorder.setAudioEncodingBitRate(96_000)
            newRecorder.setOutputFile(file.path)
            newRecorder.prepare()
            newRecorder.start()
        } catch (e: RuntimeException) {
            newRecorder.release()
            file.delete()
            throw IOException("Cannot start recording", e)
        } catch (e: IOException) {
            newRecorder.release()
            file.delete()
            throw e
        }
        recorder = newRecorder
        target = file
    }

    /** Returns the finished file, or null when nothing usable was recorded. */
    fun stop(): File? {
        val activeRecorder = recorder ?: return null
        val file = target
        recorder = null
        target = null
        return try {
            activeRecorder.stop()
            file
        } catch (_: RuntimeException) {
            // MediaRecorder throws when stopped before receiving any audio.
            file?.delete()
            null
        } finally {
            activeRecorder.release()
        }
    }

    @Suppress("DEPRECATION")
    private fun createRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
}
