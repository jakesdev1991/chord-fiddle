package com.jacob.chordfiddle

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Audio helpers: pitch detection (tuner), chord synthesis (hear chords,
 * demo songs, ear training) and a metronome engine.
 *
 * No external libraries — built on AudioTrack / ToneGenerator.
 */

/** Autocorrelation pitch detector for the tuner. Pure Kotlin, testable. */
object PitchDetector {

    /**
     * Detect the fundamental frequency in a mono float buffer.
     * Returns Hz, or 0.0 if the buffer looks silent / unvoiced.
     */
    fun detectPitch(pcm: FloatArray, sampleRate: Int): Double {
        if (pcm.size < sampleRate / 10) return 0.0 // need >= 100 ms
        // RMS gate: ignore silence.
        var sum = 0.0
        for (v in pcm) sum += v * v
        val rms = sqrt(sum / pcm.size)
        if (rms < 0.01) return 0.0

        // Autocorrelation over 50 Hz .. 1000 Hz.
        val minLag = (sampleRate / 1000.0).toInt().coerceAtLeast(1)
        val maxLag = (sampleRate / 50.0).toInt().coerceAtMost(pcm.size / 2)
        if (maxLag <= minLag) return 0.0
        var bestLag = -1
        var bestScore = 0.0
        for (lag in minLag..maxLag) {
            var score = 0.0
            val n = pcm.size - lag
            for (i in 0 until n) score += pcm[i] * pcm[i + lag]
            score /= n
            if (score > bestScore) {
                bestScore = score
                bestLag = lag
            }
        }
        if (bestLag <= 0 || bestScore <= 0.0) return 0.0
        // Parabolic interpolation for a finer estimate.
        fun autocorr(lag: Int): Double {
            if (lag < 0 || lag >= pcm.size) return 0.0
            var s = 0.0
            val n = pcm.size - lag
            for (i in 0 until n) s += pcm[i] * pcm[i + lag]
            return s / n
        }
        val y0 = autocorr(bestLag - 1)
        val y1 = autocorr(bestLag)
        val y2 = autocorr(bestLag + 1)
        val denom = (y0 - 2 * y1 + y2)
        val shift = if (denom != 0.0) 0.5 * (y0 - y2) / denom else 0.0
        val refinedLag = bestLag + shift
        if (refinedLag <= 0.0) return 0.0
        return sampleRate / refinedLag
    }

    /** Cents deviation from the nearest note, in -50..+50. */
    fun centsFromNearest(freqHz: Double): Int {
        val note = MusicTheory.freqToNote(freqHz) ?: return 0
        return note.second
    }
}

/** Synthesizes chord tones and plays them through AudioTrack. */
object ChordSynth {

    private const val SAMPLE_RATE = 44100

    /** Frequencies for a chord, rooted near middle C. */
    fun frequencies(chord: String): List<Double> = MusicTheory.chordFrequencies(chord)

    /**
     * Render [seconds] of a chord as mono float PCM (-1..1).
     * Sine + soft harmonics with a gentle attack/release envelope.
     * [strum] spreads note onsets slightly, like a strum.
     */
    fun renderChord(chord: String, seconds: Double, strum: Boolean = false): FloatArray {
        val freqs = frequencies(chord)
        val n = (seconds * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val out = FloatArray(n)
        if (freqs.isEmpty()) return out
        val strumDelay = if (strum) 0.03 else 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            var sample = 0.0
            for ((index, freq) in freqs.withIndex()) {
                val noteT = t - index * strumDelay
                if (noteT < 0.0) continue
                // Fundamental + 2nd harmonic (quieter) + 3rd (quietest).
                var note = sin(2 * PI * freq * noteT)
                note += 0.35 * sin(2 * PI * freq * 2 * noteT)
                note += 0.12 * sin(2 * PI * freq * 3 * noteT)
                // Envelope: 30 ms attack, 80 ms release.
                val attack = (noteT / 0.03).coerceIn(0.0, 1.0)
                val release = ((seconds - noteT) / 0.08).coerceIn(0.0, 1.0)
                sample += note * attack * release
            }
            out[i] = (sample / freqs.size * 0.7).toFloat().coerceIn(-1f, 1f)
        }
        return out
    }

    /** Play a chord once. Returns immediately; audio plays in the background. */
    fun playChord(chord: String, seconds: Double = 1.5, strum: Boolean = false) {
        val pcm = renderChord(chord, seconds, strum)
        Thread {
            playPcm(pcm)
        }.apply { isDaemon = true; start() }
    }

    /** Play a single sine beep (for metronome / UI feedback). */
    fun playBeep(freqHz: Double = 880.0, seconds: Double = 0.07) {
        val n = (seconds * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val pcm = FloatArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val envelope = (1.0 - t / seconds).coerceIn(0.0, 1.0)
            (sin(2 * PI * freqHz * t) * 0.5 * envelope).toFloat()
        }
        Thread { playPcm(pcm) }.apply { isDaemon = true; start() }
    }

    private fun playPcm(pcm: FloatArray) {
        val shorts = ShortArray(pcm.size) { (pcm[it] * 32767).toInt().coerceIn(-32768, 32767).toShort() }
        val minBuffer = AudioTrack.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSize = maxOf(minBuffer, shorts.size * 2)
        val track = AudioTrack(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
            AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
            bufferSize,
            AudioTrack.MODE_STATIC,
            AudioManager.AUDIO_SESSION_ID_GENERATE
        )
        try {
            track.write(shorts, 0, shorts.size)
            track.play()
            Thread.sleep((pcm.size.toDouble() / SAMPLE_RATE * 1000).toLong() + 100)
        } catch (e: Exception) {
            // Best effort — audio failures should never crash the app.
        } finally {
            try { track.stop() } catch (e: Exception) { }
            try { track.release() } catch (e: Exception) { }
        }
    }

    /**
     * Play a chord progression with a metronome pulse.
     * Calls [onChord] on the main thread at each chord change.
     * Returns a handle whose [stop] ends playback.
     */
    fun playProgression(
        chords: List<String>,
        bpm: Int,
        beatsPerChord: Int,
        onChord: (index: Int, chord: String) -> Unit
    ): ProgressionPlayer {
        val player = ProgressionPlayer(chords, bpm, beatsPerChord, onChord)
        player.start()
        return player
    }

    class ProgressionPlayer(
        private val chords: List<String>,
        private val bpm: Int,
        private val beatsPerChord: Int,
        private val onChord: (index: Int, chord: String) -> Unit
    ) {
        @Volatile var isPlaying = false
            private set
        private var thread: Thread? = null
        private val mainHandler = Handler(Looper.getMainLooper())

        fun start() {
            if (isPlaying) return
            isPlaying = true
            thread = Thread {
                val beatMs = (60000.0 / bpm.coerceIn(30, 300)).toLong()
                var index = 0
                while (isPlaying && index < chords.size) {
                    val chord = chords[index]
                    val current = index
                    mainHandler.post { onChord(current, chord) }
                    // Play the chord for the whole bar, then tick the beats.
                    val chordSeconds = beatsPerChord * beatMs / 1000.0
                    val pcm = renderChord(chord, chordSeconds, strum = true)
                    playPcmBlocking(pcm)
                    index++
                }
                isPlaying = false
            }.apply { isDaemon = true; start() }
        }

        fun stop() {
            isPlaying = false
            thread?.interrupt()
            thread = null
        }

        private fun playPcmBlocking(pcm: FloatArray) {
            val shorts = ShortArray(pcm.size) { (pcm[it] * 32767).toInt().coerceIn(-32768, 32767).toShort() }
            val minBuffer = AudioTrack.getMinBufferSize(
                SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferSize = maxOf(minBuffer, shorts.size * 2)
            val track = AudioTrack(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
                bufferSize,
                AudioTrack.MODE_STATIC,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )
            try {
                track.write(shorts, 0, shorts.size)
                track.play()
                // Wait in small slices so stop() is responsive.
                var waited = 0L
                val totalMs = (pcm.size.toDouble() / SAMPLE_RATE * 1000).toLong()
                while (waited < totalMs && isPlaying) {
                    Thread.sleep(50)
                    waited += 50
                }
            } catch (e: Exception) {
                // Ignore.
            } finally {
                try { track.stop() } catch (e: Exception) { }
                try { track.release() } catch (e: Exception) { }
            }
        }
    }
}

/** Metronome engine with visual + audible beats. */
class MetronomeEngine(
    private val onBeat: (beatIndex: Int, isAccent: Boolean) -> Unit
) {
    @Volatile var isRunning = false
        private set
    private var thread: Thread? = null
    private var toneGenerator: ToneGenerator? = null

    fun start(bpm: Int, beatsPerBar: Int, subdivision: Int = 1) {
        stop()
        isRunning = true
        val safeBpm = bpm.coerceIn(30, 300)
        val safeBeats = beatsPerBar.coerceIn(1, 12)
        val safeSub = subdivision.coerceIn(1, 4)
        val intervalMs = (60000.0 / (safeBpm * safeSub)).toLong().coerceAtLeast(50)
        thread = Thread {
            val mainHandler = Handler(Looper.getMainLooper())
            var tick = 0
            var nextTime = System.currentTimeMillis()
            while (isRunning) {
                val beatInBar = (tick / safeSub) % safeBeats
                val isAccent = beatInBar == 0 && tick % safeSub == 0
                val isSubdivision = tick % safeSub != 0
                val tickSnapshot = tick
                mainHandler.post { if (isRunning) onBeat(tickSnapshot, isAccent) }
                if (!isSubdivision) {
                    try {
                        val tg = toneGenerator ?: ToneGenerator(AudioManager.STREAM_MUSIC, 80).also { toneGenerator = it }
                        tg.startTone(
                            if (isAccent) ToneGenerator.TONE_CDMA_ANSWER else ToneGenerator.TONE_CDMA_KEYPAD_VOLUME_KEY_LITE,
                            60
                        )
                    } catch (e: Exception) {
                        // Fall back to synth beep.
                        ChordSynth.playBeep(if (isAccent) 1320.0 else 880.0, 0.05)
                    }
                }
                tick++
                nextTime += intervalMs
                val sleepMs = nextTime - System.currentTimeMillis()
                if (sleepMs > 0) {
                    try { Thread.sleep(sleepMs) } catch (e: InterruptedException) { break }
                } else {
                    nextTime = System.currentTimeMillis()
                }
            }
        }.apply { isDaemon = true; start() }
    }

    fun stop() {
        isRunning = false
        thread?.interrupt()
        thread = null
        try { toneGenerator?.release() } catch (e: Exception) { }
        toneGenerator = null
    }
}

/** Built-in demo songs: synthesized chord progressions you can play instantly. */
object DemoSongs {

    data class DemoSong(
        val title: String,
        val description: String,
        val chords: List<String>,
        val bpm: Int,
        val beatsPerChord: Int,
        val key: String
    ) {
        fun toSegments(): List<ChordSegment> {
            val secondsPerChord = beatsPerChord * 60.0 / bpm
            return chords.mapIndexed { index, chord ->
                ChordSegment(index * secondsPerChord, (index + 1) * secondsPerChord, chord, 1.0)
            }
        }

        fun durationSec(): Double = chords.size * beatsPerChord * 60.0 / bpm
    }

    val DEMOS: List<DemoSong> = listOf(
        DemoSong(
            "Four-Chord Pop", "C – G – Am – F, the most-used progression in pop. Loop it forever.",
            listOf("C", "G", "Am", "F", "C", "G", "Am", "F"), 100, 4, "C major"
        ),
        DemoSong(
            "12-Bar Blues in A", "A7 – D7 – E7. The classic blues shuffle.",
            listOf("A7", "A7", "A7", "A7", "D7", "D7", "A7", "A7", "E7", "D7", "A7", "E7"), 110, 4, "A major"
        ),
        DemoSong(
            "50s Doo-Wop", "C – Am – F – G. Sweet and bouncy.",
            listOf("C", "Am", "F", "G", "C", "Am", "F", "G"), 120, 4, "C major"
        ),
        DemoSong(
            "Folk Fingerpicking", "G – C – D – Em. Gentle acoustic feel.",
            listOf("G", "C", "D", "Em", "G", "C", "D", "Em"), 90, 4, "G major"
        ),
        DemoSong(
            "Jazz ii–V–I in C", "Dm7 – G7 – Cmaj7. Smooth and jazzy.",
            listOf("Dm7", "G7", "Cmaj7", "Dm7", "G7", "Cmaj7"), 130, 4, "C major"
        ),
        DemoSong(
            "Andalusian Cadence", "Am – G – F – E. Dark and dramatic.",
            listOf("Am", "G", "F", "E", "Am", "G", "F", "E"), 90, 4, "A minor"
        )
    )
}
