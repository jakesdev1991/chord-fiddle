package com.jacob.chordfiddle

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.sqrt

/**
 * Live microphone analysis: tuner pitch + chord detection in real time.
 * Requires RECORD_AUDIO permission (requested by the UI).
 *
 * Callbacks are delivered on the main thread.
 */
class LiveMic(
    private val onPitch: (freqHz: Double) -> Unit,
    private val onChord: (chord: String, confidence: Double) -> Unit
) {
    private var record: AudioRecord? = null
    private var thread: Thread? = null
    @Volatile var isRunning = false
        private set

    @SuppressLint("MissingPermission")
    fun start() {
        if (isRunning) return
        val sampleRate = 44100
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) return
        val rec = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuffer * 2
        )
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            try { rec.release() } catch (e: Exception) { }
            return
        }
        record = rec
        isRunning = true
        thread = Thread {
            rec.startRecording()
            // Ring buffer of the last ~2 seconds of mono float audio.
            val capacity = sampleRate * 2
            val ring = FloatArray(capacity)
            var ringPos = 0
            val chunk = ShortArray(4096)
            var lastChordTime = 0L
            while (isRunning) {
                val read = rec.read(chunk, 0, chunk.size)
                if (read <= 0) continue
                for (i in 0 until read) {
                    ring[ringPos] = chunk[i] / 32768f
                    ringPos = (ringPos + 1) % capacity
                }
                // Pitch every chunk (fast).
                val pitchWindow = FloatArray(minOf(read * 4, sampleRate / 2))
                // Copy the most recent samples for pitch.
                val copyLen = minOf(pitchWindow.size, capacity)
                for (i in 0 until copyLen) {
                    val idx = (ringPos - copyLen + i + capacity) % capacity
                    pitchWindow[i] = ring[idx]
                }
                val freq = PitchDetector.detectPitch(pitchWindow, sampleRate)
                postPitch(freq)
                // Chord every ~500 ms over the last 1.5 s.
                val now = System.currentTimeMillis()
                if (now - lastChordTime >= 500) {
                    lastChordTime = now
                    val windowLen = (1.5 * sampleRate).toInt()
                    val window = FloatArray(windowLen)
                    for (i in 0 until windowLen) {
                        val idx = (ringPos - windowLen + i + capacity) % capacity
                        window[i] = ring[idx]
                    }
                    var sum = 0.0
                    for (v in window) sum += v * v
                    val rms = sqrt(sum / window.size)
                    if (rms >= 0.01) {
                        val chroma = ChordDetector.chromaOf(window, 0, window.size, sampleRate)
                        val (chord, conf) = ChordDetector.bestChord(chroma)
                        postChord(chord, conf)
                    } else {
                        postChord("-", 0.0)
                    }
                }
            }
            try { rec.stop() } catch (e: Exception) { }
        }.apply { isDaemon = true; start() }
    }

    fun stop() {
        isRunning = false
        thread?.interrupt()
        thread = null
        try { record?.stop() } catch (e: Exception) { }
        try { record?.release() } catch (e: Exception) { }
        record = null
    }

    private fun postPitch(freq: Double) {
        android.os.Handler(android.os.Looper.getMainLooper()).post { onPitch(freq) }
    }

    private fun postChord(chord: String, conf: Double) {
        android.os.Handler(android.os.Looper.getMainLooper()).post { onChord(chord, conf) }
    }
}
