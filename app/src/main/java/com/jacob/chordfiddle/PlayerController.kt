package com.jacob.chordfiddle

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.io.File

/**
 * Wraps MediaPlayer with playback speed, A–B looping, and position polling.
 * All callbacks fire on the main thread.
 */
class PlayerController(
    private val onPosition: (positionMs: Long) -> Unit,
    private val onPlaying: (playing: Boolean) -> Unit,
    private val onDuration: (durationMs: Long) -> Unit,
    private val onCompletion: () -> Unit
) {
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var polling = false

    var speed: Float = 1.0f
        private set
    var loopEnabled: Boolean = false
        private set
    var loopStartMs: Long = -1
        private set
    var loopEndMs: Long = -1
        private set

    private val pollRunnable = object : Runnable {
        override fun run() {
            val mp = player ?: return
            try {
                if (mp.isPlaying) {
                    val pos = mp.currentPosition.toLong()
                    // A–B loop.
                    if (loopEnabled && loopStartMs >= 0 && loopEndMs > loopStartMs && pos >= loopEndMs) {
                        mp.seekTo(loopStartMs.toInt())
                        onPosition(loopStartMs)
                    } else {
                        onPosition(pos)
                    }
                }
            } catch (e: Exception) {
                // Player may have been released mid-poll.
            }
            if (polling) handler.postDelayed(this, 200)
        }
    }

    fun load(context: Context, uri: Uri) {
        releasePlayer()
        val mp = MediaPlayer()
        mp.setDataSource(context, uri)
        mp.prepare()
        mp.setOnCompletionListener {
            onPlaying(false)
            onPosition(mp.duration.toLong())
            onCompletion()
        }
        applySpeed(mp)
        player = mp
        onDuration(mp.duration.toLong())
        onPosition(0)
        onPlaying(false)
    }

    fun loadFile(file: File) {
        releasePlayer()
        val mp = MediaPlayer()
        mp.setDataSource(file.absolutePath)
        mp.prepare()
        mp.setOnCompletionListener {
            onPlaying(false)
            onPosition(mp.duration.toLong())
            onCompletion()
        }
        applySpeed(mp)
        player = mp
        onDuration(mp.duration.toLong())
        onPosition(0)
        onPlaying(false)
    }

    fun togglePlay() {
        val mp = player ?: return
        if (mp.isPlaying) {
            mp.pause()
            onPlaying(false)
        } else {
            mp.start()
            onPlaying(true)
            startPolling()
        }
    }

    fun play() {
        val mp = player ?: return
        if (!mp.isPlaying) {
            mp.start()
            onPlaying(true)
            startPolling()
        }
    }

    fun pause() {
        val mp = player ?: return
        if (mp.isPlaying) {
            mp.pause()
            onPlaying(false)
        }
    }

    fun seekTo(ms: Long) {
        val mp = player ?: return
        val duration = try { mp.duration.toLong() } catch (e: Exception) { ms }
        val clamped = ms.coerceIn(0, duration.coerceAtLeast(0))
        mp.seekTo(clamped.toInt())
        onPosition(clamped)
    }

    fun setSpeed(newSpeed: Float) {
        speed = newSpeed.coerceIn(0.5f, 1.5f)
        player?.let { applySpeed(it) }
    }

    private fun applySpeed(mp: MediaPlayer) {
        try {
            val params = mp.playbackParams
            params.speed = speed
            params.pitch = 1.0f // keep pitch natural when slowing down
            mp.playbackParams = params
        } catch (e: Exception) {
            // Older devices may not support playback params.
        }
    }

    fun setLoop(enabled: Boolean, startMs: Long = -1, endMs: Long = -1) {
        loopEnabled = enabled
        loopStartMs = startMs
        loopEndMs = endMs
    }

    fun clearLoop() {
        loopEnabled = false
        loopStartMs = -1
        loopEndMs = -1
    }

    val isLoaded: Boolean get() = player != null

    fun release() {
        polling = false
        handler.removeCallbacks(pollRunnable)
        releasePlayer()
    }

    private fun releasePlayer() {
        polling = false
        handler.removeCallbacks(pollRunnable)
        try { player?.release() } catch (e: Exception) { }
        player = null
    }

    private fun startPolling() {
        if (!polling) {
            polling = true
            handler.post(pollRunnable)
        }
    }
}
