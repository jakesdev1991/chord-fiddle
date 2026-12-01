package com.jacob.chordfiddle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the pure-Kotlin music theory + chord detection code.
 * Synthesizes clean triads in code (no audio files needed) and checks the
 * detector names them. Also verifies silence is never given a chord,
 * plus coverage for the theory helpers the UI leans on.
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
    fun detectsEMinorSeventh() {
        // E-G-B-D = Em7
        val segs = detect(doubleArrayOf(164.81, 196.00, 246.94, 293.66))
        assertTrue(segs.isNotEmpty())
        assertTrue(segs[0].chord.startsWith("Em"))
    }

    @Test
    fun silenceGetsNoChord() {
        val silence = FloatArray(44100 * 3)
        val segs = ChordDetector.analyze(silence, 44100)
        assertTrue(segs.isNotEmpty())
        assertTrue(segs.all { it.chord == "-" })
    }

    @Test
    fun analyzeDetailedReturnsKeyAndDuration() {
        // C major triad, a few seconds long.
        val pcm = synthChord(doubleArrayOf(261.63, 329.63, 392.00), 4.0, 44100)
        val result = ChordDetector.analyzeDetailed(pcm, 44100)
        assertTrue(result.segments.isNotEmpty())
        assertEquals(4.0, result.durationSec, 0.01)
        assertTrue(result.key.isNotBlank())
    }

    @Test
    fun parsesCommonChords() {
        assertEquals(0, MusicTheory.parseChord("C")!!.rootPc)
        assertEquals("m", MusicTheory.parseChord("Am")!!.suffix)
        assertEquals("maj7", MusicTheory.parseChord("Fmaj7")!!.suffix)
        assertEquals("7", MusicTheory.parseChord("G7")!!.suffix)
        assertEquals("sus4", MusicTheory.parseChord("Dsus4")!!.suffix)
        assertEquals("m7b5", MusicTheory.parseChord("Bm7b5")!!.suffix)
        // Accidentals
        assertEquals(1, MusicTheory.parseChord("C#")!!.rootPc)
        assertEquals(3, MusicTheory.parseChord("Eb")!!.rootPc)
        // Garbage
        assertNull(MusicTheory.parseChord("not a chord"))
        assertNull(MusicTheory.parseChord("H"))
    }

    @Test
    fun transpilesChords() {
        assertEquals("D", MusicTheory.transposeChord("C", 2))
        assertEquals("E", MusicTheory.transposeChord("Am", 2))
        assertEquals("A", MusicTheory.transposeChord("E", 5))
        assertEquals("C", MusicTheory.transposeChord("C", 12))
        assertEquals("F", MusicTheory.transposeChord("G", -2))
    }

    @Test
    fun segmentsRoundTripThroughTranspose() {
        val segs = listOf(
            ChordSegment(0.0, 1.0, "C", 0.9),
            ChordSegment(1.0, 2.0, "G", 0.8),
            ChordSegment(2.0, 3.0, "Am", 0.7)
        )
        val up = MusicTheory.transposeSegments(segs, 2)
        assertEquals(listOf("D", "A", "Bm"), up.map { it.chord })
        val back = MusicTheory.transposeSegments(up, -2)
        assertEquals(listOf("C", "G", "Am"), back.map { it.chord })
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
            assertTrue("missing shape for $name", ChordShapes.guitarShapeFor(name) != null)
        }
    }

    @Test
    fun everyScaleHasExpectedNoteCount() {
        for (scale in MusicTheory.SCALES) {
            val notes = MusicTheory.scaleNotes(0, scale)
            assertEquals("scale ${scale.name}", scale.intervals.size, notes.size)
        }
    }

    @Test
    fun diatonicChordsForCMajor() {
        val chords = MusicTheory.diatonicChords(0, true) // C major
        assertEquals(7, chords.size)
        assertEquals(listOf("C", "Dm", "Em", "F", "G", "Am", "Bdim"), chords)
    }
}
