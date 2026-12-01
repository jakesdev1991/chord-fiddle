package com.jacob.chordfiddle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the pure-Kotlin chord detector.
 * Synthesizes clean triads in code (no audio files needed) and checks the
 * detector names them. Also verifies silence is never given a chord.
 */
class ChordDetectorTest {

    private fun synthChord(freqs: DoubleArray, seconds: Double, sampleRate: Int): FloatArray {
        val n = (seconds * sampleRate).toInt()
        return FloatArray(n) { i ->
            val t = i.toDouble() / sampleRate
            var s = 0.0
            for (f in freqs) s += kotlin.math.sin(2.0 * Math.PI * f * t)
            (s / freqs.size * 0.8).toFloat()
        }
    }

    private fun detect(freqs: DoubleArray, sampleRate: Int = 44100): List<ChordSegment> {
        return ChordDetector.analyze(synthChord(freqs, 3.0, sampleRate), sampleRate)
    }

    @Test
    fun detectsCMajor() {
        val segs = detect(doubleArrayOf(261.63, 329.63, 392.00))
        assertTrue(segs.isNotEmpty())
        assertEquals("C", segs[0].chord)
        assertTrue(segs[0].confidence > 0.5)
    }

    @Test
    fun detectsGMajor() {
        val segs = detect(doubleArrayOf(196.00, 246.94, 293.66))
        assertEquals("G", segs[0].chord)
    }

    @Test
    fun detectsAMinor() {
        val segs = detect(doubleArrayOf(220.00, 261.63, 329.63))
        assertEquals("Am", segs[0].chord)
    }

    @Test
    fun detectsFMajor() {
        val segs = detect(doubleArrayOf(174.61, 220.00, 261.63))
        assertEquals("F", segs[0].chord)
    }

    @Test
    fun detectsDMajor() {
        val segs = detect(doubleArrayOf(293.66, 369.99, 440.00))
        assertEquals("D", segs[0].chord)
    }

    @Test
    fun silenceGetsNoChord() {
        val silence = FloatArray(44100 * 3)
        val segs = ChordDetector.analyze(silence, 44100)
        assertTrue(segs.isNotEmpty())
        assertTrue(segs.all { it.chord == "-" })
    }

    @Test
    fun fiddlePositionsCoverChordTones() {
        val notes = ChordShapes.fiddlePositions("C")
        val tones = ChordShapes.chordTones("C").toSet()
        val shown = notes.map { it.midi % 12 }.toSet()
        assertTrue(shown.containsAll(tones))
    }

    @Test
    fun guitarShapesExistForCommonChords() {
        for (name in listOf("C", "G", "D", "A", "E", "F", "Am", "Em", "Dm", "Bm")) {
            assertTrue("missing shape for $name", ChordShapes.GUITAR.containsKey(name))
        }
    }
}
