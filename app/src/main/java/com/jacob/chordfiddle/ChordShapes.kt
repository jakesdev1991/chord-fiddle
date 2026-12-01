package com.jacob.chordfiddle

/**
 * Chord shapes for guitar and finger positions for fiddle (violin).
 * Guitar: frets per string from low E to high e. -1 = muted, 0 = open.
 * Fiddle: strings G-D-A-E, fretless, 1st position.
 *   finger 0 = open string, 1 = whole step above open, 2 = two whole steps
 *   (high 2nd), 3 = two-and-a-half steps, 4 = three-and-a-half steps.
 */
data class GuitarShape(val frets: IntArray, val fingers: IntArray? = null)

data class FiddleNote(
    val string: Int,   // 0=G, 1=D, 2=A, 3=E
    val finger: Int,   // 0=open, 1..4
    val midi: Int,
    val name: String
)

object ChordShapes {

    val GUITAR: Map<String, GuitarShape> = mapOf(
        "C" to GuitarShape(intArrayOf(-1, 3, 2, 0, 1, 0), intArrayOf(0, 3, 2, 0, 1, 0)),
        "G" to GuitarShape(intArrayOf(3, 2, 0, 0, 0, 3), intArrayOf(2, 1, 0, 0, 0, 3)),
        "D" to GuitarShape(intArrayOf(-1, -1, 0, 2, 3, 2), intArrayOf(0, 0, 0, 1, 3, 2)),
        "A" to GuitarShape(intArrayOf(-1, 0, 2, 2, 2, 0), intArrayOf(0, 0, 1, 2, 3, 0)),
        "E" to GuitarShape(intArrayOf(0, 2, 2, 1, 0, 0), intArrayOf(0, 2, 3, 1, 0, 0)),
        "F" to GuitarShape(intArrayOf(1, 3, 3, 2, 1, 1), intArrayOf(1, 3, 4, 2, 1, 1)),
        "Am" to GuitarShape(intArrayOf(-1, 0, 2, 2, 1, 0), intArrayOf(0, 0, 2, 3, 1, 0)),
        "Em" to GuitarShape(intArrayOf(0, 2, 2, 0, 0, 0), intArrayOf(0, 2, 3, 0, 0, 0)),
        "Dm" to GuitarShape(intArrayOf(-1, -1, 0, 2, 3, 1), intArrayOf(0, 0, 0, 2, 3, 1)),
        "Bm" to GuitarShape(intArrayOf(-1, 2, 4, 4, 3, 2), intArrayOf(0, 1, 3, 4, 2, 1)),
        "C7" to GuitarShape(intArrayOf(-1, 3, 2, 3, 1, 0), intArrayOf(0, 3, 2, 4, 1, 0)),
        "G7" to GuitarShape(intArrayOf(3, 2, 0, 0, 0, 1), intArrayOf(3, 2, 0, 0, 0, 1)),
        "D7" to GuitarShape(intArrayOf(-1, -1, 0, 2, 1, 2), intArrayOf(0, 0, 0, 2, 1, 3)),
        "A7" to GuitarShape(intArrayOf(-1, 0, 2, 0, 2, 0), intArrayOf(0, 0, 1, 0, 2, 0)),
        "E7" to GuitarShape(intArrayOf(0, 2, 0, 1, 0, 0), intArrayOf(0, 2, 0, 1, 0, 0)),
        "B7" to GuitarShape(intArrayOf(-1, 2, 1, 2, 0, 2), intArrayOf(0, 2, 1, 3, 0, 4)),
        "F#m" to GuitarShape(intArrayOf(2, 4, 4, 2, 2, 2), intArrayOf(1, 3, 4, 1, 1, 1)),
        "Cm" to GuitarShape(intArrayOf(-1, 3, 5, 5, 4, 3), intArrayOf(0, 1, 3, 4, 2, 1)),
        "Gm" to GuitarShape(intArrayOf(3, 5, 5, 3, 3, 3), intArrayOf(1, 3, 4, 1, 1, 1)),
        "Bb" to GuitarShape(intArrayOf(-1, 1, 3, 3, 3, 1), intArrayOf(0, 1, 2, 3, 4, 1)),
        "Eb" to GuitarShape(intArrayOf(-1, -1, 1, 3, 4, 3), intArrayOf(0, 0, 1, 2, 3, 4)),
        "Am7" to GuitarShape(intArrayOf(-1, 0, 2, 0, 1, 0), intArrayOf(0, 0, 2, 0, 1, 0)),
        "Em7" to GuitarShape(intArrayOf(0, 2, 0, 0, 0, 0), intArrayOf(0, 2, 0, 0, 0, 0)),
        "Dm7" to GuitarShape(intArrayOf(-1, -1, 0, 2, 1, 1), intArrayOf(0, 0, 0, 2, 1, 1))
    )

    val FIDDLE_STRINGS = arrayOf("G", "D", "A", "E")
    private val FIDDLE_OPEN_MIDI = intArrayOf(55, 62, 69, 76) // G3 D4 A4 E5
    // 1st-position semitone offset per finger (0 = open).
    private val FIDDLE_OFFSETS = intArrayOf(0, 2, 4, 5, 7)

    /** Parse "C", "Am", "G7" -> (root pitch class, intervals). Null for "-". */
    fun parseChord(chord: String): Pair<Int, IntArray>? {
        if (chord == "-") return null
        val rootName: String
        val rest: String
        if (chord.length >= 2 && (chord[1] == '#' || chord[1] == 'b')) {
            rootName = chord.substring(0, 2)
            rest = chord.substring(2)
        } else {
            rootName = chord.substring(0, 1)
            rest = chord.substring(1)
        }
        val root = when (rootName) {
            "C" -> 0; "C#" -> 1; "Db" -> 1; "D" -> 2; "D#" -> 3; "Eb" -> 3
            "E" -> 4; "F" -> 5; "F#" -> 6; "Gb" -> 6; "G" -> 7; "G#" -> 8
            "Ab" -> 8; "A" -> 9; "A#" -> 10; "Bb" -> 10; "B" -> 11
            else -> return null
        }
        val intervals = when (rest) {
            "" -> intArrayOf(0, 4, 7)
            "m" -> intArrayOf(0, 3, 7)
            "7" -> intArrayOf(0, 4, 7, 10)
            "m7" -> intArrayOf(0, 3, 7, 10)
            else -> intArrayOf(0, 4, 7)
        }
        return root to intervals
    }

    /** Pitch classes of a chord's tones. */
    fun chordTones(chord: String): List<Int> {
        val parsed = parseChord(chord) ?: return emptyList()
        val (root, intervals) = parsed
        return intervals.map { (root + it) % 12 }
    }

    /**
     * Fallback fretboard: for chords with no stored shape, show the lowest
     * fret on each string that sounds a chord tone (frets 0..12).
     * Returns (string index 0=low E .. 5=high e, fret, note name).
     */
    fun fallbackFretboard(chord: String): List<Triple<Int, Int, String>> {
        val tones = chordTones(chord).toSet()
        if (tones.isEmpty()) return emptyList()
        val openMidi = intArrayOf(40, 45, 50, 55, 59, 64) // E2 A2 D3 G3 B3 E4
        val out = ArrayList<Triple<Int, Int, String>>()
        for (s in 0 until 6) {
            for (fret in 0..12) {
                val pc = (openMidi[s] + fret) % 12
                if (pc in tones) {
                    out.add(Triple(s, fret, ChordDetector.NOTE_NAMES[pc]))
                    break
                }
            }
        }
        return out
    }

    /**
     * Fiddle finger positions for a chord in 1st position.
     * One note per string where possible, preferring low fingers.
     */
    fun fiddlePositions(chord: String): List<FiddleNote> {
        val tones = chordTones(chord)
        if (tones.isEmpty()) return emptyList()
        // All candidates: (tone, string, finger, midi)
        data class Cand(val tone: Int, val string: Int, val finger: Int, val midi: Int)
        val candidates = ArrayList<Cand>()
        for (tone in tones) {
            for (s in 0 until 4) {
                for (f in FIDDLE_OFFSETS.indices) {
                    val midi = FIDDLE_OPEN_MIDI[s] + FIDDLE_OFFSETS[f]
                    if (midi % 12 == tone) candidates.add(Cand(tone, s, f, midi))
                }
            }
        }
        // Greedy: lowest finger first, avoid reusing a string.
        val usedStrings = HashSet<Int>()
        val usedTones = HashSet<Int>()
        val picked = ArrayList<FiddleNote>()
        for (cand in candidates.sortedWith(compareBy({ it.finger }, { it.string }))) {
            if (cand.tone in usedTones) continue
            if (cand.string in usedStrings) continue
            usedTones.add(cand.tone)
            usedStrings.add(cand.string)
            picked.add(FiddleNote(cand.string, cand.finger, cand.midi, ChordDetector.NOTE_NAMES[cand.tone]))
            if (picked.size == tones.size) break
        }
        // Any tone that could not get its own string: add its lowest-finger spot anyway.
        for (tone in tones) {
            if (tone !in usedTones) {
                val cand = candidates.filter { it.tone == tone }.minByOrNull { it.finger } ?: continue
                picked.add(FiddleNote(cand.string, cand.finger, cand.midi, ChordDetector.NOTE_NAMES[tone]))
            }
        }
        return picked.sortedBy { it.string }
    }
}
