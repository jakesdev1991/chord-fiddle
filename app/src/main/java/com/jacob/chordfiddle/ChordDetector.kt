package com.jacob.chordfiddle

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin chord detection: radix-2 FFT -> 12-bin chromagram -> template match.
 * No Android APIs, so it can be unit-tested on a plain JVM.
 *
 * Honest by design: silence and low-confidence windows are reported as "-"
 * instead of inventing a chord.
 */
data class ChordSegment(
    val startSec: Double,
    val endSec: Double,
    val chord: String,      // e.g. "C", "Am", "G7", or "-" for silence / uncertain
    val confidence: Double  // 0.0 - 1.0, cosine similarity with the winning template
)

object ChordDetector {

    val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    private const val FFT_SIZE = 4096
    private const val MIN_FREQ_HZ = 65.0   // C2
    private const val MAX_FREQ_HZ = 2093.0 // C7
    private const val SILENCE_RMS = 0.004
    private const val MIN_CONFIDENCE = 0.50

    // Chord templates: root -> intervals (semitones) with weights.
    private val TEMPLATES: List<Triple<Int, IntArray, DoubleArray>> = buildList {
        for (root in 0 until 12) {
            add(Triple(root, intArrayOf(0, 4, 7), doubleArrayOf(1.0, 0.85, 0.85)))      // major
            add(Triple(root, intArrayOf(0, 3, 7), doubleArrayOf(1.0, 0.85, 0.85)))      // minor
            add(Triple(root, intArrayOf(0, 4, 7, 10), doubleArrayOf(1.0, 0.85, 0.85, 0.6))) // dominant 7th
        }
    }

    /** Iterative radix-2 Cooley-Tukey FFT, in place. Length must be a power of two. */
    fun fft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wr = cos(ang)
            val wi = sin(ang)
            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until len / 2) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + len / 2] * wRe - im[i + k + len / 2] * wIm
                    val vIm = re[i + k + len / 2] * wIm + im[i + k + len / 2] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + len / 2] = uRe - vRe
                    im[i + k + len / 2] = uIm - vIm
                    val nWr = wRe * wr - wIm * wi
                    wIm = wRe * wi + wIm * wr
                    wRe = nWr
                }
                i += len
            }
            len = len shl 1
        }
    }

    /** 12-bin chromagram (L2-normalized) for one PCM slice. */
    fun chromaOf(pcm: FloatArray, offset: Int, length: Int, sampleRate: Int): DoubleArray {
        val chroma = DoubleArray(12)
        val re = DoubleArray(FFT_SIZE)
        val im = DoubleArray(FFT_SIZE)
        val frames = maxOf(1, (length - FFT_SIZE) / 2048 + 1)
        for (f in 0 until frames) {
            val start = offset + f * 2048
            if (start + FFT_SIZE > offset + length) break
            for (i in 0 until FFT_SIZE) {
                // Hann window
                val w = 0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))
                re[i] = pcm[start + i].toDouble() * w
                im[i] = 0.0
            }
            fft(re, im)
            val binHz = sampleRate.toDouble() / FFT_SIZE
            for (k in 1 until FFT_SIZE / 2) {
                val freq = k * binHz
                if (freq < MIN_FREQ_HZ || freq > MAX_FREQ_HZ) continue
                val mag = sqrt(re[k] * re[k] + im[k] * im[k])
                if (mag <= 0.0) continue
                val midi = 69 + 12.0 * (ln(freq / 440.0) / ln(2.0))
                val pc = ((midi.toInt().let { if (midi - it >= 0.5) it + 1 else it }) % 12 + 12) % 12
                chroma[pc] += mag
            }
        }
        var norm = 0.0
        for (v in chroma) norm += v * v
        norm = sqrt(norm)
        if (norm > 0.0) for (i in chroma.indices) chroma[i] /= norm
        return chroma
    }

    /** Best matching chord for a normalized chroma vector. Returns (name, confidence). */
    fun bestChord(chroma: DoubleArray): Pair<String, Double> {
        var bestName = "-"
        var bestScore = 0.0
        for ((root, intervals, weights) in TEMPLATES) {
            val template = DoubleArray(12)
            for (i in intervals.indices) template[(root + intervals[i]) % 12] = weights[i]
            var norm = 0.0
            for (v in template) norm += v * v
            norm = sqrt(norm)
            var dot = 0.0
            for (i in 0 until 12) dot += chroma[i] * template[i] / norm
            if (dot > bestScore) {
                bestScore = dot
                val suffix = when (intervals.size) {
                    4 -> "7"
                    else -> if (intervals[1] == 3) "m" else ""
                }
                bestName = NOTE_NAMES[root] + suffix
            }
        }
        return if (bestScore >= MIN_CONFIDENCE) bestName to bestScore else "-" to bestScore
    }

    /** RMS of a PCM slice. */
    fun rms(pcm: FloatArray, offset: Int, length: Int): Double {
        var sum = 0.0
        val end = minOf(offset + length, pcm.size)
        for (i in offset until end) {
            val v = pcm[i].toDouble()
            sum += v * v
        }
        val n = (end - offset).coerceAtLeast(1)
        return sqrt(sum / n)
    }

    /**
     * Analyze a whole mono PCM buffer. Sliding windows of [windowSec] every [hopSec].
     * Consecutive windows with the same chord merge into one segment.
     */
    fun analyze(
        pcm: FloatArray,
        sampleRate: Int,
        windowSec: Double = 1.5,
        hopSec: Double = 0.75
    ): List<ChordSegment> {
        val duration = pcm.size.toDouble() / sampleRate
        val windowSamples = (windowSec * sampleRate).toInt()
        val hopSamples = (hopSec * sampleRate).toInt()
        val results = ArrayList<Triple<Double, String, Double>>()
        var start = 0
        while (start < pcm.size) {
            val len = minOf(windowSamples, pcm.size - start)
            if (len < sampleRate / 2) break // ignore a tail shorter than 0.5s
            val startSec = start.toDouble() / sampleRate
            val chord: String
            val conf: Double
            if (rms(pcm, start, len) < SILENCE_RMS) {
                chord = "-"; conf = 0.0
            } else {
                val chroma = chromaOf(pcm, start, len, sampleRate)
                val (name, score) = bestChord(chroma)
                chord = name; conf = score
            }
            results.add(Triple(startSec, chord, conf))
            start += hopSamples
        }
        // Merge consecutive windows with the same chord.
        val segments = ArrayList<ChordSegment>()
        for ((startSec, chord, conf) in results) {
            val endSec = minOf(startSec + windowSec, duration)
            val last = segments.lastOrNull()
            if (last != null && last.chord == chord) {
                segments[segments.lastIndex] = last.copy(endSec = endSec, confidence = (last.confidence + conf) / 2.0)
            } else {
                segments.add(ChordSegment(startSec, endSec, chord, conf))
            }
        }
        return segments
    }
}
