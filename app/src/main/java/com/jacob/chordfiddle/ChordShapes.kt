package com.jacob.chordfiddle

/**
 * Chord shapes for guitar, ukulele and mandolin, plus finger positions for
 * fiddle (violin).
 *
 * Guitar: frets per string from low E to high e. -1 = muted, 0 = open.
 * Ukulele: frets per string from G to A (G-C-E-A tuning).
 * Mandolin: frets per string from G to E (G-D-A-E tuning, fretted).
 * Fiddle: strings G-D-A-E, fretless, 1st position.
 *   finger 0 = open string, 1 = whole step above open, 2 = two whole steps
 *   (high 2nd), 3 = two-and-a-half steps, 4 = three-and-a-half steps.
 *
 * Every instrument also has a generator: for chords without a curated shape
 * it builds a playable barre shape (guitar/ukulele/mandolin) or a 1st-position
 * fingering (fiddle), so the dictionary covers all 12 roots x all qualities.
 */
data class GuitarShape(val frets: IntArray, val fingers: IntArray? = null) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is GuitarShape && frets.contentEquals(other.frets) &&
            (fingers == null && other.fingers == null || fingers?.contentEquals(other.fingers ?: IntArray(0)) == true))

    override fun hashCode(): Int = 31 * frets.contentHashCode() + (fingers?.contentHashCode() ?: 0)
}

data class FiddleNote(
    val string: Int,   // 0=G, 1=D, 2=A, 3=E
    val finger: Int,   // 0=open, 1..4
    val midi: Int,
    val name: String
)

/** A tuning: display names + open-string MIDI notes, low to high. */
data class Tuning(
    val name: String,
    val stringNames: List<String>,
    val openMidi: IntArray
) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is Tuning && name == other.name && openMidi.contentEquals(other.openMidi))

    override fun hashCode(): Int = 31 * name.hashCode() + openMidi.contentHashCode()
}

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
        "Dm7" to GuitarShape(intArrayOf(-1, -1, 0, 2, 1, 1), intArrayOf(0, 0, 0, 2, 1, 1)),
        "Cmaj7" to GuitarShape(intArrayOf(-1, 3, 2, 0, 0, 0), intArrayOf(0, 3, 2, 0, 0, 0)),
        "Gmaj7" to GuitarShape(intArrayOf(3, 2, 0, 0, 0, 2), intArrayOf(3, 2, 0, 0, 0, 1)),
        "Fmaj7" to GuitarShape(intArrayOf(1, 3, 2, 2, 1, 0), intArrayOf(1, 3, 2, 4, 1, 0)),
        "Csus4" to GuitarShape(intArrayOf(-1, 3, 3, 0, 1, 0), intArrayOf(0, 3, 4, 0, 1, 0)),
        "Dsus4" to GuitarShape(intArrayOf(-1, -1, 0, 2, 3, 3), intArrayOf(0, 0, 0, 1, 3, 4)),
        "Asus4" to GuitarShape(intArrayOf(-1, 0, 2, 2, 3, 0), intArrayOf(0, 0, 1, 2, 3, 0)),
        "G6" to GuitarShape(intArrayOf(3, 2, 0, 0, 0, 0), intArrayOf(3, 2, 0, 0, 0, 0)),
        "Cadd9" to GuitarShape(intArrayOf(-1, 3, 2, 0, 3, 0), intArrayOf(0, 3, 2, 0, 4, 0)),
        "Gadd9" to GuitarShape(intArrayOf(3, 2, 0, 0, 0, 5), intArrayOf(3, 2, 0, 0, 0, 4))
    )

    // Ukulele (G-C-E-A). Frets per string G, C, E, A.
    val UKULELE: Map<String, GuitarShape> = mapOf(
        "C" to GuitarShape(intArrayOf(0, 0, 0, 3), intArrayOf(0, 0, 0, 3)),
        "G" to GuitarShape(intArrayOf(0, 2, 3, 2), intArrayOf(0, 2, 3, 1)),
        "D" to GuitarShape(intArrayOf(2, 2, 2, 0), intArrayOf(1, 2, 3, 0)),
        "A" to GuitarShape(intArrayOf(2, 1, 0, 0), intArrayOf(2, 1, 0, 0)),
        "F" to GuitarShape(intArrayOf(2, 0, 1, 0), intArrayOf(2, 0, 1, 0)),
        "Am" to GuitarShape(intArrayOf(2, 0, 0, 0), intArrayOf(1, 0, 0, 0)),
        "Em" to GuitarShape(intArrayOf(0, 4, 3, 2), intArrayOf(0, 3, 2, 1)),
        "Dm" to GuitarShape(intArrayOf(2, 2, 1, 0), intArrayOf(2, 3, 1, 0)),
        "Bm" to GuitarShape(intArrayOf(2, 2, 2, 2), intArrayOf(1, 1, 1, 1)),
        "C7" to GuitarShape(intArrayOf(0, 0, 0, 1), intArrayOf(0, 0, 0, 1)),
        "G7" to GuitarShape(intArrayOf(0, 2, 1, 2), intArrayOf(0, 2, 1, 3)),
        "D7" to GuitarShape(intArrayOf(2, 0, 2, 0), intArrayOf(1, 0, 2, 0)),
        "A7" to GuitarShape(intArrayOf(0, 1, 0, 0), intArrayOf(0, 1, 0, 0)),
        "E7" to GuitarShape(intArrayOf(1, 2, 0, 2), intArrayOf(1, 2, 0, 3)),
        "F#m" to GuitarShape(intArrayOf(2, 1, 2, 0), intArrayOf(2, 1, 3, 0)),
        "Bb" to GuitarShape(intArrayOf(1, 2, 1, 1), intArrayOf(1, 2, 3, 4)),
        "Am7" to GuitarShape(intArrayOf(0, 0, 0, 0), intArrayOf(0, 0, 0, 0)),
        "Cmaj7" to GuitarShape(intArrayOf(0, 0, 0, 2), intArrayOf(0, 0, 0, 2)),
        "Fmaj7" to GuitarShape(intArrayOf(2, 0, 0, 0), intArrayOf(1, 0, 0, 0))
    )

    // Mandolin (G-D-A-E). Frets per string G, D, A, E.
    val MANDOLIN: Map<String, GuitarShape> = mapOf(
        "C" to GuitarShape(intArrayOf(0, 0, 2, 3), intArrayOf(0, 0, 1, 2)),
        "G" to GuitarShape(intArrayOf(0, 0, 2, 3), intArrayOf(0, 0, 1, 2)),
        "D" to GuitarShape(intArrayOf(2, 0, 2, 2), intArrayOf(1, 0, 2, 3)),
        "A" to GuitarShape(intArrayOf(2, 0, 2, 0), intArrayOf(1, 0, 2, 0)),
        "E" to GuitarShape(intArrayOf(2, 2, 1, 0), intArrayOf(2, 3, 1, 0)),
        "F" to GuitarShape(intArrayOf(3, 0, 1, 1), intArrayOf(2, 0, 1, 3)),
        "Am" to GuitarShape(intArrayOf(2, 2, 1, 0), intArrayOf(2, 3, 1, 0)),
        "Em" to GuitarShape(intArrayOf(2, 2, 0, 0), intArrayOf(1, 2, 0, 0)),
        "Dm" to GuitarShape(intArrayOf(2, 0, 0, 1), intArrayOf(2, 0, 0, 1)),
        "Bm" to GuitarShape(intArrayOf(2, 4, 4, 2), intArrayOf(1, 3, 4, 2)),
        "G7" to GuitarShape(intArrayOf(0, 0, 2, 1), intArrayOf(0, 0, 1, 2)),
        "D7" to GuitarShape(intArrayOf(2, 0, 2, 1), intArrayOf(1, 0, 2, 3)),
        "A7" to GuitarShape(intArrayOf(2, 0, 2, 0), intArrayOf(1, 0, 2, 0)),
        "E7" to GuitarShape(intArrayOf(2, 2, 1, 0), intArrayOf(2, 3, 1, 0))
    )

    val FIDDLE_STRINGS = arrayOf("G", "D", "A", "E")
    private val FIDDLE_OPEN_MIDI = intArrayOf(55, 62, 69, 76) // G3 D4 A4 E5
    // 1st-position semitone offset per finger (0 = open).
    private val FIDDLE_OFFSETS = intArrayOf(0, 2, 4, 5, 7)

    // ---- Tunings ----

    val GUITAR_TUNINGS: List<Tuning> = listOf(
        Tuning("Standard (EADGBE)", listOf("E", "A", "D", "G", "B", "e"), intArrayOf(40, 45, 50, 55, 59, 64)),
        Tuning("Drop D (DADGBE)", listOf("D", "A", "D", "G", "B", "e"), intArrayOf(38, 45, 50, 55, 59, 64)),
        Tuning("Open G (DGDGBD)", listOf("D", "G", "D", "G", "B", "D"), intArrayOf(38, 43, 50, 55, 59, 62)),
        Tuning("DADGAD", listOf("D", "A", "D", "G", "A", "D"), intArrayOf(38, 45, 50, 55, 57, 62)),
        Tuning("Half-Step Down (EbAbDbGbBbEb)", listOf("Eb", "Ab", "Db", "Gb", "Bb", "Eb"), intArrayOf(39, 44, 49, 54, 58, 63)),
        Tuning("Whole-Step Down (DGCFAD)", listOf("D", "G", "C", "F", "A", "D"), intArrayOf(38, 43, 48, 53, 57, 62))
    )

    val UKULELE_TUNINGS: List<Tuning> = listOf(
        Tuning("Standard (GCEA)", listOf("G", "C", "E", "A"), intArrayOf(67, 60, 64, 69)),
        Tuning("Low G (GCEA, low)", listOf("G", "C", "E", "A"), intArrayOf(55, 60, 64, 69))
    )

    val MANDOLIN_TUNINGS: List<Tuning> = listOf(
        Tuning("Standard (GDAE)", listOf("G", "D", "A", "E"), intArrayOf(55, 62, 69, 76))
    )

    val FIDDLE_TUNINGS: List<Tuning> = listOf(
        Tuning("Standard (GDAE)", listOf("G", "D", "A", "E"), intArrayOf(55, 62, 69, 76)),
        Tuning("Cross A (AEAE)", listOf("A", "E", "A", "E"), intArrayOf(57, 64, 69, 76))
    )

    /** Parse "C", "Am", "G7" -> (root pitch class, intervals). Null for "-". */
    fun parseChord(chord: String): Pair<Int, IntArray>? {
        val info = MusicTheory.parseChord(chord) ?: return null
        return info.rootPc to info.intervals
    }

    /** Pitch classes of a chord's tones. */
    fun chordTones(chord: String): List<Int> {
        val parsed = parseChord(chord) ?: return emptyList()
        val (root, intervals) = parsed
        return intervals.map { (root + it) % 12 }
    }

    /**
     * Best guitar shape for a chord: curated shape if present, otherwise a
     * generated barre shape (E-shape or A-shape) at the lowest playable fret.
     */
    fun guitarShapeFor(chord: String): GuitarShape? {
        GUITAR[chord]?.let { return it }
        val info = MusicTheory.parseChord(chord) ?: return null
        // Open-string pitch classes (standard tuning): E=4, A=9, D=2, G=7, B=11, e=4.
        val openPc = intArrayOf(4, 9, 2, 7, 11, 4)
        // Try E-shape barre (root on low E string) then A-shape barre (root on A string).
        for (rootString in listOf(0, 1)) {
            val rootFret = ((info.rootPc - openPc[rootString]) % 12 + 12) % 12
            val base = if (rootString == 0) intArrayOf(0, 2, 2, 1, 0, 0) else intArrayOf(-1, 0, 2, 2, 2, 0)
            val shape = generateBarreShape(info, base, rootFret)
            if (shape != null) return shape
        }
        return null
    }

    private fun generateBarreShape(info: ChordInfo, base: IntArray, rootFret: Int): GuitarShape? {
        val tones = info.intervals.map { (info.rootPc + it) % 12 }.toSet()
        val openPc = intArrayOf(4, 9, 2, 7, 11, 4)
        val frets = IntArray(6)
        val fingers = IntArray(6)
        for (s in 0 until 6) {
            if (base[s] == -1) {
                frets[s] = -1
                fingers[s] = 0
                continue
            }
            val fret = rootFret + base[s]
            val pc = (openPc[s] + fret) % 12
            if (pc !in tones) return null // this base shape doesn't fit the chord quality
            frets[s] = fret
            fingers[s] = when {
                fret == rootFret -> 1
                base[s] == 0 -> 0
                else -> base[s] + 1
            }
        }
        // A barre shape needs at least one fretted string at the root fret.
        if (frets.none { it == rootFret && rootFret > 0 }) {
            // Root fret is 0 (open position) — still valid, fingers already set.
            if (rootFret == 0) return GuitarShape(frets, fingers)
            return null
        }
        return GuitarShape(frets, fingers)
    }

    /** Best ukulele shape for a chord (curated or generated barre). */
    fun ukuleleShapeFor(chord: String): GuitarShape? {
        UKULELE[chord]?.let { return it }
        val info = MusicTheory.parseChord(chord) ?: return null
        val openPc = intArrayOf(7, 0, 4, 9) // G C E A
        // Try barre on the A string (index 3) with a C-shape base, and on G.
        for (rootString in listOf(3, 0)) {
            val rootFret = ((info.rootPc - openPc[rootString]) % 12 + 12) % 12
            val base = intArrayOf(0, 0, 0, 3) // C shape relative to root on A string
            val tones = info.intervals.map { (info.rootPc + it) % 12 }.toSet()
            val frets = IntArray(4)
            val fingers = IntArray(4)
            var ok = true
            for (s in 0 until 4) {
                val fret = rootFret + base[s]
                val pc = (openPc[s] + fret) % 12
                if (pc !in tones) { ok = false; break }
                frets[s] = fret
                fingers[s] = if (fret == rootFret && rootFret > 0) 1 else if (base[s] == 0) 0 else base[s]
            }
            if (ok) return GuitarShape(frets, fingers)
        }
        return null
    }

    /** Best mandolin shape for a chord (curated or generated barre). */
    fun mandolinShapeFor(chord: String): GuitarShape? {
        MANDOLIN[chord]?.let { return it }
        val info = MusicTheory.parseChord(chord) ?: return null
        val openPc = intArrayOf(7, 2, 9, 4) // G D A E
        for (rootString in listOf(0, 1)) {
            val rootFret = ((info.rootPc - openPc[rootString]) % 12 + 12) % 12
            val base = intArrayOf(0, 0, 2, 3) // G shape
            val tones = info.intervals.map { (info.rootPc + it) % 12 }.toSet()
            val frets = IntArray(4)
            val fingers = IntArray(4)
            var ok = true
            for (s in 0 until 4) {
                val fret = rootFret + base[s]
                val pc = (openPc[s] + fret) % 12
                if (pc !in tones) { ok = false; break }
                frets[s] = fret
                fingers[s] = when {
                    fret == rootFret && rootFret > 0 -> 1
                    base[s] == 0 -> 0
                    else -> base[s]
                }
            }
            if (ok) return GuitarShape(frets, fingers)
        }
        return null
    }

    /** Apply a capo: every fretted note moves up by [capo] frets. */
    fun applyCapo(shape: GuitarShape, capo: Int): GuitarShape {
        if (capo == 0) return shape
        val frets = shape.frets.map { if (it > 0) it + capo else it }.toIntArray()
        return GuitarShape(frets, shape.fingers)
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

    /** Scale notes on a standard-tuning guitar fretboard (frets 0..12). */
    fun scaleFretboard(rootPc: Int, scale: Scale): List<Triple<Int, Int, String>> {
        val tones = scale.intervals.map { (rootPc + it) % 12 }.toSet()
        val openMidi = intArrayOf(40, 45, 50, 55, 59, 64)
        val out = ArrayList<Triple<Int, Int, String>>()
        for (s in 0 until 6) {
            for (fret in 0..12) {
                val pc = (openMidi[s] + fret) % 12
                if (pc in tones) out.add(Triple(s, fret, ChordDetector.NOTE_NAMES[pc]))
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

    /** Fiddle 1st-position notes for a scale (all playable notes, frets 0..7 semitones). */
    fun fiddleScale(rootPc: Int, scale: Scale): List<FiddleNote> {
        val tones = scale.intervals.map { (rootPc + it) % 12 }.toSet()
        val out = ArrayList<FiddleNote>()
        for (s in 0 until 4) {
            for (f in FIDDLE_OFFSETS.indices) {
                val midi = FIDDLE_OPEN_MIDI[s] + FIDDLE_OFFSETS[f]
                if (midi % 12 in tones) {
                    out.add(FiddleNote(s, f, midi, ChordDetector.NOTE_NAMES[midi % 12]))
                }
            }
        }
        return out
    }
}
