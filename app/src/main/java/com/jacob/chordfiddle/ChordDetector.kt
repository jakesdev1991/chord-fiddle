package com.jacob.chordfiddle

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin chord detection: radix-2 FFT -> 12-bin chromagram -> template match.
 * No Android APIs, so it can be unit-tested on a plain JVM.
 *
 * Honest by design: silence and low-confidence windows are reported as "-"
 * instead of inventing a chord.
 *
 * v2: expanded chord vocabulary (maj7, m7, sus, dim, aug, 6, add9, 9, ...),
 * plus key detection (Krumhansl-Schmuckler) and BPM estimation
 * (onset envelope + autocorrelation).
 */
data class ChordSegment(
    val startSec: Double,
    val endSec: Double,
    val chord: String,      // e.g. "C", "Am", "G7", "Cmaj7", or "-" for silence / uncertain
    val confidence: Double  // 0.0 - 1.0, cosine similarity with the winning template
)

/** Full analysis result: chord segments plus estimated key and tempo. */
data class AnalysisResult(
    val segments: List<ChordSegment>,
    val key: String,        // e.g. "C major", "A minor", or "Unknown"
    val keyConfidence: Double,
    val bpm: Double,        // 0.0 if no reliable tempo found
    val durationSec: Double
)

object ChordDetector {

    val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    private const val FFT_SIZE = 4096
    private const val MIN_FREQ_HZ = 65.0   // C2
    private const val MAX_FREQ_HZ = 2093.0 // C7
    private const val SILENCE_RMS = 0.004
    private const val MIN_CONFIDENCE = 0.50

    // Chord templates: (root, intervals, weights, suffix).
    // Order matters only for ties: triads come first so a plain triad is not
    // "explained away" by a 7th-chord template that shares its notes.
    private data class Template(
        val root: Int,
        val intervals: IntArray,
        val weights: DoubleArray,
        val suffix: String
    )

    private val TEMPLATES: List<Template> = buildList {
        for (root in 0 until 12) {
            add(Template(root, intArrayOf(0, 4, 7), doubleArrayOf(1.0, 0.85, 0.85), ""))                 // major
            add(Template(root, intArrayOf(0, 3, 7), doubleArrayOf(1.0, 0.85, 0.85), "m"))                 // minor
            add(Template(root, intArrayOf(0, 4, 7, 10), doubleArrayOf(1.0, 0.85, 0.85, 0.6), "7"))        // dominant 7th
            add(Template(root, intArrayOf(0, 3, 7, 10), doubleArrayOf(1.0, 0.85, 0.85, 0.6), "m7"))       // minor 7th
            add(Template(root, intArrayOf(0, 4, 7, 11), doubleArrayOf(1.0, 0.85, 0.85, 0.6), "maj7"))     // major 7th
            add(Template(root, intArrayOf(0, 5, 7), doubleArrayOf(1.0, 0.85, 0.85), "sus4"))              // sus4
            add(Template(root, intArrayOf(0, 2, 7), doubleArrayOf(1.0, 0.85, 0.85), "sus2"))              // sus2
            add(Template(root, intArrayOf(0, 4, 7, 9), doubleArrayOf(1.0, 0.85, 0.85, 0.55), "6"))        // major 6th
            add(Template(root, intArrayOf(0, 3, 7, 9), doubleArrayOf(1.0, 0.85, 0.85, 0.55), "m6"))       // minor 6th
            add(Template(root, intArrayOf(0, 3, 6, 10), doubleArrayOf(1.0, 0.85, 0.85, 0.6), "m7b5"))     // half-dim
            add(Template(root, intArrayOf(0, 3, 6), doubleArrayOf(1.0, 0.85, 0.85), "dim"))               // diminished
            add(Template(root, intArrayOf(0, 4, 8), doubleArrayOf(1.0, 0.85, 0.85), "aug"))               // augmented
            add(Template(root, intArrayOf(0, 4, 7, 14), doubleArrayOf(1.0, 0.85, 0.85, 0.5), "add9"))     // add9
            add(Template(root, intArrayOf(0, 3, 7, 14), doubleArrayOf(1.0, 0.85, 0.85, 0.5), "madd9"))    // madd9
            add(Template(root, intArrayOf(0, 4, 7, 10, 14), doubleArrayOf(1.0, 0.85, 0.85, 0.55, 0.45), "9"))  // dominant 9th
            add(Template(root, intArrayOf(0, 3, 7, 10, 14), doubleArrayOf(1.0, 0.85, 0.85, 0.55, 0.45), "m9")) // minor 9th
            add(Template(root, intArrayOf(0, 4, 7, 11, 14), doubleArrayOf(1.0, 0.85, 0.85, 0.55, 0.45), "maj9")) // major 9th
            add(Template(root, intArrayOf(0, 3, 6, 9), doubleArrayOf(1.0, 0.85, 0.85, 0.6), "dim7"))      // dim7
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
        for (t in TEMPLATES) {
            val template = DoubleArray(12)
            for (i in t.intervals.indices) template[(t.root + t.intervals[i]) % 12] = t.weights[i]
            var norm = 0.0
            for (v in template) norm += v * v
            norm = sqrt(norm)
            var dot = 0.0
            for (i in 0 until 12) dot += chroma[i] * template[i] / norm
            if (dot > bestScore) {
                bestScore = dot
                bestName = NOTE_NAMES[t.root] + t.suffix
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

    /** Full analysis: segments + key + BPM. */
    fun analyzeDetailed(
        pcm: FloatArray,
        sampleRate: Int,
        windowSec: Double = 1.5,
        hopSec: Double = 0.75
    ): AnalysisResult {
        val segments = analyze(pcm, sampleRate, windowSec, hopSec)
        val duration = pcm.size.toDouble() / sampleRate
        val (key, keyConf) = detectKey(pcm, sampleRate)
        val bpm = detectBpm(pcm, sampleRate)
        return AnalysisResult(segments, key, keyConf, bpm, duration)
    }

    // Krumhansl-Schmuckler key profiles (major, minor).
    private val MAJOR_PROFILE = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
    private val MINOR_PROFILE = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)

    /**
     * Estimate the key from the overall chroma of the whole buffer.
     * Returns (e.g. "C major", confidence 0..1). "Unknown" if too quiet/short.
     */
    fun detectKey(pcm: FloatArray, sampleRate: Int): Pair<String, Double> {
        if (pcm.size < sampleRate) return "Unknown" to 0.0 // need >= 1s
        // Average chroma over non-silent 1.5s windows.
        val avg = DoubleArray(12)
        var windows = 0
        val windowSamples = (1.5 * sampleRate).toInt()
        val hopSamples = (0.75 * sampleRate).toInt()
        var start = 0
        while (start + windowSamples <= pcm.size) {
            if (rms(pcm, start, windowSamples) >= SILENCE_RMS) {
                val c = chromaOf(pcm, start, windowSamples, sampleRate)
                for (i in 0 until 12) avg[i] += c[i]
                windows++
            }
            start += hopSamples
        }
        if (windows == 0) return "Unknown" to 0.0
        for (i in 0 until 12) avg[i] /= windows
        // Pearson correlation with each rotated profile.
        var bestKey = "Unknown"
        var bestCorr = -2.0
        for (root in 0 until 12) {
            for (major in listOf(true, false)) {
                val profile = if (major) MAJOR_PROFILE else MINOR_PROFILE
                val rotated = DoubleArray(12) { profile[(it - root + 12) % 12] }
                val corr = pearson(avg, rotated)
                if (corr > bestCorr) {
                    bestCorr = corr
                    bestKey = NOTE_NAMES[root] + if (major) " major" else " minor"
                }
            }
        }
        // Map correlation (-1..1) to a 0..1 confidence.
        val confidence = ((bestCorr + 1.0) / 2.0).coerceIn(0.0, 1.0)
        return bestKey to confidence
    }

    private fun pearson(a: DoubleArray, b: DoubleArray): Double {
        val n = a.size
        var meanA = 0.0; var meanB = 0.0
        for (i in 0 until n) { meanA += a[i]; meanB += b[i] }
        meanA /= n; meanB /= n
        var num = 0.0; var denA = 0.0; var denB = 0.0
        for (i in 0 until n) {
            val da = a[i] - meanA
            val db = b[i] - meanB
            num += da * db; denA += da * da; denB += db * db
        }
        val den = sqrt(denA * denB)
        return if (den > 0.0) num / den else 0.0
    }

    /**
     * Estimate BPM from an onset (energy-increase) envelope + autocorrelation.
     * Returns 0.0 when no reliable pulse is found (e.g. very short / quiet audio).
     * Result is folded into the 60..180 BPM range.
     */
    fun detectBpm(pcm: FloatArray, sampleRate: Int): Double {
        val durationSec = pcm.size.toDouble() / sampleRate
        if (durationSec < 8.0) return 0.0
        // Energy envelope at ~100 Hz (10 ms hop, 20 ms window).
        val hop = sampleRate / 100
        val win = sampleRate / 50
        if (hop <= 0 || win <= 0) return 0.0
        val frames = (pcm.size - win) / hop
        if (frames < 200) return 0.0
        val energy = DoubleArray(frames)
        for (f in 0 until frames) {
            val start = f * hop
            var sum = 0.0
            for (i in start until start + win) {
                val v = pcm[i].toDouble()
                sum += v * v
            }
            energy[f] = sum / win
        }
        // Onset envelope: positive energy differences only.
        val onset = DoubleArray(frames)
        for (f in 1 until frames) {
            val d = energy[f] - energy[f - 1]
            onset[f] = if (d > 0.0) d else 0.0
        }
        // Autocorrelation over lags for 50..200 BPM (envelope rate = 100 Hz).
        val minLag = (100.0 * 60.0 / 200.0).toInt() // 30
        val maxLag = (100.0 * 60.0 / 50.0).toInt()  // 120
        var bestLag = -1
        var bestScore = 0.0
        for (lag in minLag..maxLag) {
            var score = 0.0
            var count = 0
            for (f in 0 until frames - lag) {
                score += onset[f] * onset[f + lag]
                count++
            }
            if (count > 0) score /= count
            // Slight preference for common tempos to break octave ties.
            val bpm = 6000.0 / lag
            val preference = when {
                bpm in 90.0..140.0 -> 1.05
                bpm in 70.0..90.0 || bpm in 140.0..170.0 -> 1.0
                else -> 0.92
            }
            val adjusted = score * preference
            if (adjusted > bestScore) {
                bestScore = adjusted
                bestLag = lag
            }
        }
        if (bestLag <= 0 || bestScore <= 0.0) return 0.0
        var bpm = 6000.0 / bestLag
        // Fold into 60..180.
        while (bpm < 60.0) bpm *= 2.0
        while (bpm > 180.0) bpm /= 2.0
        return bpm
    }

    /** Format a BPM value for display, e.g. 120.0 -> "120". */
    fun formatBpm(bpm: Double): String =
        if (bpm <= 0.0) "—" else "%.0f".format(bpm)

    /** Human-readable time, e.g. 75.0 -> "1:15". */
    fun formatTime(sec: Double): String {
        val total = sec.toLong()
        val m = total / 60
        val s = total % 60
        return "%d:%02d".format(m, s)
    }

    /** Round a frequency to the nearest equal-tempered note (for synth helpers). */
    fun midiForFreq(freqHz: Double): Int =
        (69.0 + 12.0 * (ln(freqHz / 440.0) / ln(2.0))).toInt()

    /** Frequency in Hz for a MIDI note number. */
    fun freqForMidi(midi: Int): Double = 440.0 * pow(2.0, (midi - 69) / 12.0)
}
