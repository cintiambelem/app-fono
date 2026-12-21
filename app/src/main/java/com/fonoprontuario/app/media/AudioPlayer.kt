package com.fonoprontuario.app.media

import android.media.MediaPlayer
import java.io.File
import java.io.IOException

class AudioPlayer {
    private var player: MediaPlayer? = null

    @Throws(IOException::class)
    fun play(file: File, onFinished: () -> Unit) {
        stop()
        val newPlayer = MediaPlayer()
        try {
            newPlayer.setDataSource(file.path)
            newPlayer.setOnCompletionListener {
                stop()
                onFinished()
            }
            newPlayer.prepare()
            newPlayer.start()
        } catch (e: IOException) {
            newPlayer.release()
            throw e
        }
        player = newPlayer
    }

    fun stop() {
        player?.release()
        player = null
    }
}
