package com.jacob.chordfiddle

/**
 * Music theory data: chord parsing, scales, keys, progressions, strumming.
 * Pure Kotlin (no Android APIs) so it can be unit-tested on a plain JVM.
 *
 * Pitch classes: 0 = C, 1 = C#/Db, ... 11 = B.
 */

data class ChordInfo(
    val name: String,            // canonical display name, e.g. "Cmaj7"
    val rootPc: Int,             // 0..11
    val rootName: String,        // e.g. "C", "F#"
    val suffix: String,          // e.g. "", "m", "7", "maj7"
    val intervals: IntArray,     // semitones above root
    val toneNames: List<String>, // note names of the chord tones
    val quality: String,         // "Major", "Minor", "Dominant 7th", ...
    val description: String,     // one-sentence theory blurb
    val difficulty: Int          // 1 = beginner, 2 = intermediate, 3 = advanced
) {
    // IntArray breaks data-class equals/hashCode; provide value semantics.
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChordInfo) return false
        return name == other.name && rootPc == other.rootPc && suffix == other.suffix &&
            intervals.contentEquals(other.intervals)
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + rootPc
        result = 31 * result + suffix.hashCode()
        result = 31 * result + intervals.contentHashCode()
        return result
    }
}

data class Scale(
    val name: String,
    val intervals: IntArray,     // semitones above root, ascending within one octave
    val description: String,
    val mood: String,            // e.g. "Bright, happy"
    val commonUse: String
) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is Scale && name == other.name && intervals.contentEquals(other.intervals))

    override fun hashCode(): Int = 31 * name.hashCode() + intervals.contentHashCode()
}

data class Progression(
    val name: String,
    val description: String,
    val genre: String,
    val difficulty: Int,         // 1..3
    val suggestedBpm: Int,
    val chordsInC: List<String>, // example chords in C major / A minor
    val romanNumerals: List<String>,
    val strumming: String,       // suggested strumming pattern name
    val tip: String
)

data class StrummingPattern(
    val name: String,
    val pattern: String,         // e.g. "D DU UDU"
    val description: String,
    val difficulty: Int,
    val bestFor: String
)

data class Lesson(
    val id: String,
    val title: String,
    val subtitle: String,
    val steps: List<String>,
    val practice: String,
    val tip: String
)

object MusicTheory {

    val NOTE_NAMES_SHARP = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val NOTE_NAMES_FLAT = arrayOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")

    // suffix -> (intervals, quality, description, difficulty)
    private data class SuffixDef(
        val intervals: IntArray,
        val quality: String,
        val description: String,
        val difficulty: Int
    )

    private val SUFFIXES: Map<String, SuffixDef> = mapOf(
        "" to SuffixDef(intArrayOf(0, 4, 7), "Major", "Root, major 3rd and perfect 5th. Bright and stable — the sound of happy songs.", 1),
        "m" to SuffixDef(intArrayOf(0, 3, 7), "Minor", "Root, minor 3rd and perfect 5th. Softer and moodier than major.", 1),
        "7" to SuffixDef(intArrayOf(0, 4, 7, 10), "Dominant 7th", "Major triad plus a minor 7th. Bluesy, jazzy, wants to move to the next chord.", 2),
        "maj7" to SuffixDef(intArrayOf(0, 4, 7, 11), "Major 7th", "Major triad plus a major 7th. Dreamy and smooth — very common in jazz and soul.", 2),
        "m7" to SuffixDef(intArrayOf(0, 3, 7, 10), "Minor 7th", "Minor triad plus a minor 7th. Warm and mellow; the workhorse of jazz and R&B.", 2),
        "m7b5" to SuffixDef(intArrayOf(0, 3, 6, 10), "Half-diminished 7th", "Minor triad with a flattened 5th plus a minor 7th. Dark, tense, very jazzy.", 3),
        "dim" to SuffixDef(intArrayOf(0, 3, 6), "Diminished", "Root, minor 3rd and flattened 5th. Unstable — usually a passing chord.", 3),
        "dim7" to SuffixDef(intArrayOf(0, 3, 6, 9), "Diminished 7th", "Two stacked diminished triads. Symmetrical and very tense; resolves strongly.", 3),
        "aug" to SuffixDef(intArrayOf(0, 4, 8), "Augmented", "Root, major 3rd and augmented 5th. Dreamy and unstable; divides the octave evenly.", 3),
        "sus2" to SuffixDef(intArrayOf(0, 2, 7), "Suspended 2nd", "Root, 2nd and 5th — no 3rd, so neither major nor minor. Open and floating.", 2),
        "sus4" to SuffixDef(intArrayOf(0, 5, 7), "Suspended 4th", "Root, 4th and 5th — no 3rd. Often resolves to the major or minor triad.", 2),
        "6" to SuffixDef(intArrayOf(0, 4, 7, 9), "Major 6th", "Major triad plus a major 6th. Sweet and vintage, like 1950s pop.", 2),
        "m6" to SuffixDef(intArrayOf(0, 3, 7, 9), "Minor 6th", "Minor triad plus a major 6th. Bittersweet and jazzy.", 3),
        "add9" to SuffixDef(intArrayOf(0, 4, 7, 14), "Major add9", "Major triad plus a 9th (2nd an octave up). Open and shimmery.", 2),
        "madd9" to SuffixDef(intArrayOf(0, 3, 7, 14), "Minor add9", "Minor triad plus a 9th. Moody with a bright shimmer on top.", 3),
        "9" to SuffixDef(intArrayOf(0, 4, 7, 10, 14), "Dominant 9th", "Dominant 7th plus a 9th. Big, funky, bluesy.", 3),
        "m9" to SuffixDef(intArrayOf(0, 3, 7, 10, 14), "Minor 9th", "Minor 7th plus a 9th. Lush and modern.", 3),
        "maj9" to SuffixDef(intArrayOf(0, 4, 7, 11, 14), "Major 9th", "Major 7th plus a 9th. Very dreamy and spacious.", 3),
        "5" to SuffixDef(intArrayOf(0, 7), "Power chord", "Root and 5th only. No 3rd, so it works in major or minor contexts. Rock staple.", 1)
    )

    // Longest-first so "maj7" wins over "m", "m7b5" over "m7", etc.
    private val SUFFIXES_BY_LENGTH: List<String> =
        SUFFIXES.keys.sortedByDescending { it.length }

    /** Parse any supported chord name. Returns null for "-" or unknown names. */
    fun parseChord(chord: String): ChordInfo? {
        val trimmed = chord.trim()
        if (trimmed.isEmpty() || trimmed == "-") return null
        val rootName: String
        val rest: String
        if (trimmed.length >= 2 && (trimmed[1] == '#' || trimmed[1] == 'b')) {
            rootName = trimmed.substring(0, 2)
            rest = trimmed.substring(2)
        } else {
            rootName = trimmed.substring(0, 1)
            rest = trimmed.substring(1)
        }
        val rootPc = when (rootName) {
            "C" -> 0; "C#", "Db" -> 1; "D" -> 2; "D#", "Eb" -> 3; "E" -> 4
            "F" -> 5; "F#", "Gb" -> 6; "G" -> 7; "G#", "Ab" -> 8; "A" -> 9
            "A#", "Bb" -> 10; "B" -> 11
            else -> return null
        }
        // Try longest suffix match; fall back to major triad for unknown suffixes.
        var matchedSuffix = ""
        var def: SuffixDef = SUFFIXES.getValue("")
        for (candidate in SUFFIXES_BY_LENGTH) {
            if (candidate.isNotEmpty() && rest == candidate) {
                matchedSuffix = candidate
                def = SUFFIXES.getValue(candidate)
                break
            }
        }
        if (matchedSuffix.isEmpty() && rest.isNotEmpty()) {
            // Unknown suffix: treat as major triad but keep the name.
            def = SUFFIXES.getValue("")
        }
        val canonicalRoot = NOTE_NAMES_SHARP[rootPc]
        val toneNames = def.intervals.map { NOTE_NAMES_SHARP[(rootPc + it) % 12] }
        return ChordInfo(
            name = canonicalRoot + matchedSuffix,
            rootPc = rootPc,
            rootName = canonicalRoot,
            suffix = matchedSuffix,
            intervals = def.intervals,
            toneNames = toneNames,
            quality = def.quality,
            description = def.description,
            difficulty = def.difficulty
        )
    }

    /** All chord names for the dictionary: every root x every suffix. */
    fun allChordNames(): List<String> {
        val out = ArrayList<String>()
        for (root in 0 until 12) {
            for (suffix in SUFFIXES_BY_LENGTH) {
                out.add(NOTE_NAMES_SHARP[root] + suffix)
            }
        }
        return out
    }

    /** Transpose a chord name by [semitones] (may be negative). "-" stays "-". */
    fun transposeChord(chord: String, semitones: Int): String {
        if (chord == "-") return "-"
        val info = parseChord(chord) ?: return chord
        val newRoot = ((info.rootPc + semitones) % 12 + 12) % 12
        return NOTE_NAMES_SHARP[newRoot] + info.suffix
    }

    /** Transpose a whole list of segments (used for capo / display transposition). */
    fun transposeSegments(segments: List<ChordSegment>, semitones: Int): List<ChordSegment> {
        if (semitones == 0) return segments
        return segments.map { it.copy(chord = transposeChord(it.chord, semitones)) }
    }

    /** Pitch class of a note name like "F#", "Bb", "C". Null if unknown. */
    fun noteToPc(note: String): Int? {
        val n = note.trim()
        return when (n) {
            "C" -> 0; "C#", "Db" -> 1; "D" -> 2; "D#", "Eb" -> 3; "E" -> 4
            "F" -> 5; "F#", "Gb" -> 6; "G" -> 7; "G#", "Ab" -> 8; "A" -> 9
            "A#", "Bb" -> 10; "B" -> 11
            else -> null
        }
    }

    /** MIDI note number -> name with octave, e.g. 60 -> "C4". */
    fun midiToName(midi: Int): String {
        val pc = ((midi % 12) + 12) % 12
        val octave = midi / 12 - 1
        return NOTE_NAMES_SHARP[pc] + octave
    }

    /** Frequency in Hz -> nearest note name + cents deviation (-50..+50). */
    fun freqToNote(freqHz: Double): Pair<String, Int>? {
        if (freqHz <= 0.0 || freqHz.isNaN() || freqHz.isInfinite()) return null
        val midiFloat = 69.0 + 12.0 * (kotlin.math.ln(freqHz / 440.0) / kotlin.math.ln(2.0))
        val midi = kotlin.math.round(midiFloat).toInt()
        val cents = kotlin.math.round((midiFloat - midi) * 100.0).toInt()
        return midiToName(midi) to cents
    }

    // ---- Scales ----

    val SCALES: List<Scale> = listOf(
        Scale("Major", intArrayOf(0, 2, 4, 5, 7, 9, 11), "The familiar happy scale. Every white key on a piano.", "Bright, happy", "Pop, folk, rock, country"),
        Scale("Natural Minor", intArrayOf(0, 2, 3, 5, 7, 8, 10), "The sadder cousin of major; same notes, different starting point.", "Moody, sad", "Rock, metal, blues, ballads"),
        Scale("Harmonic Minor", intArrayOf(0, 2, 3, 5, 7, 8, 11), "Minor scale with a raised 7th — dramatic and exotic sounding.", "Dramatic, exotic", "Classical, metal, flamenco"),
        Scale("Major Pentatonic", intArrayOf(0, 2, 4, 7, 9), "Five notes from major. Almost impossible to sound bad.", "Bright, safe", "Rock solos, pop, country"),
        Scale("Minor Pentatonic", intArrayOf(0, 3, 5, 7, 10), "Five notes from minor. The classic blues/rock solo scale.", "Bluesy, gritty", "Blues, rock, metal"),
        Scale("Blues", intArrayOf(0, 3, 5, 6, 7, 10), "Minor pentatonic plus the 'blue note' (flattened 5th).", "Bluesy, soulful", "Blues, jazz, rock"),
        Scale("Dorian", intArrayOf(0, 2, 3, 5, 7, 9, 10), "Minor with a raised 6th — minor but hopeful.", "Hopeful, funky", "Funk, jazz, folk, rock"),
        Scale("Mixolydian", intArrayOf(0, 2, 4, 5, 7, 9, 10), "Major with a flattened 7th — dominant and bluesy.", "Bluesy, dominant", "Blues, rock, country"),
        Scale("Lydian", intArrayOf(0, 2, 4, 6, 7, 9, 11), "Major with a raised 4th — dreamy and floating.", "Dreamy, magical", "Film scores, jazz, pop"),
        Scale("Phrygian", intArrayOf(0, 1, 3, 5, 7, 8, 10), "Minor with a flattened 2nd — dark and Spanish-sounding.", "Dark, exotic", "Metal, flamenco, film"),
        Scale("Major Arpeggio", intArrayOf(0, 4, 7, 11), "Just the notes of a major 7th chord, in order.", "Sweet, jazzy", "Jazz, soul, neo-soul"),
        Scale("Minor Arpeggio", intArrayOf(0, 3, 7, 10), "Just the notes of a minor 7th chord, in order.", "Mellow, jazzy", "Jazz, R&B, lo-fi")
    )

    fun scaleNotes(rootPc: Int, scale: Scale): List<String> =
        scale.intervals.map { NOTE_NAMES_SHARP[((rootPc + it) % 12 + 12) % 12] }

    /** Diatonic triads of a major key, e.g. C major -> C Dm Em F G Am Bdim. */
    fun diatonicChords(rootPc: Int, major: Boolean): List<String> {
        val scaleIntervals = if (major) intArrayOf(0, 2, 4, 5, 7, 9, 11) else intArrayOf(0, 2, 3, 5, 7, 8, 10)
        val out = ArrayList<String>()
        for (degree in 0 until 7) {
            val root = (rootPc + scaleIntervals[degree]) % 12
            val third = scaleIntervals[(degree + 2) % 7] + if (degree + 2 >= 7) 12 else 0
            val fifth = scaleIntervals[(degree + 4) % 7] + if (degree + 4 >= 7) 12 else 0
            val thirdInterval = third - scaleIntervals[degree]
            val fifthInterval = fifth - scaleIntervals[degree]
            val suffix = when {
                thirdInterval == 3 && fifthInterval == 6 -> "dim"
                thirdInterval == 3 -> "m"
                else -> ""
            }
            out.add(NOTE_NAMES_SHARP[root] + suffix)
        }
        return out
    }

    /** Roman numerals for the 7 diatonic chords of a major key. */
    val ROMAN_NUMERALS = listOf("I", "ii", "iii", "IV", "V", "vi", "vii°")

    // ---- Progressions ----

    val PROGRESSIONS: List<Progression> = listOf(
        Progression(
            "The Four-Chord Song", "I–V–vi–IV. The most-used progression in pop history.",
            "Pop", 1, 100, listOf("C", "G", "Am", "F"), listOf("I", "V", "vi", "IV"),
            "D DU UDU", "If you learn these four chords you can play thousands of songs."
        ),
        Progression(
            "50s Doo-Wop", "I–vi–IV–V. Sweet, simple, and instantly nostalgic.",
            "Rock & Roll", 1, 120, listOf("C", "Am", "F", "G"), listOf("I", "vi", "IV", "V"),
            "D D U U D U", "Keep it bouncy — this one lives on the backbeat."
        ),
        Progression(
            "12-Bar Blues", "I–I–I–I–IV–IV–I–I–V–IV–I–V. The backbone of blues and rock.",
            "Blues", 1, 110, listOf("A", "A", "A", "A", "D", "D", "A", "A", "E", "D", "A", "E"),
            listOf("I", "I", "I", "I", "IV", "IV", "I", "I", "V", "IV", "I", "V"),
            "Shuffle: D DU UDU", "Use 7th chords (A7, D7, E7) for the classic blues sound."
        ),
        Progression(
            "Folk / Country I–IV–V", "I–IV–V. The three-chord foundation of folk and country.",
            "Folk", 1, 95, listOf("G", "C", "D"), listOf("I", "IV", "V"),
            "D DU UDU", "Add a walk-up bass note between chords once you're comfortable."
        ),
        Progression(
            "Pachelbel's Canon", "I–V–vi–iii–IV–I–IV–V. The famous classical progression.",
            "Classical / Pop", 2, 72, listOf("D", "A", "Bm", "F#m", "G", "D", "G", "A"),
            listOf("I", "V", "vi", "iii", "IV", "I", "IV", "V"),
            "Slow arpeggio", "Try fingerpicking each chord one note at a time."
        ),
        Progression(
            "Jazz ii–V–I", "ii–V–I. The most important progression in jazz.",
            "Jazz", 3, 130, listOf("Dm7", "G7", "Cmaj7"), listOf("ii", "V", "I"),
            "Brush / comping", "Play the 7th chords — they are what make it sound jazzy."
        ),
        Progression(
            "Andalusian Cadence", "i–VII–VI–V. Dark, dramatic, instantly 'Spanish'.",
            "Flamenco / Film", 2, 90, listOf("Am", "G", "F", "E"), listOf("i", "VII", "VI", "V"),
            "Strummed, strong", "The E major (not Em) gives it the dramatic pull."
        ),
        Progression(
            "I–vi–IV–V (Soul)", "I–vi–IV–V with 7th chords. Warm soul and R&B feel.",
            "Soul / R&B", 2, 85, listOf("Cmaj7", "Am7", "Fmaj7", "G7"), listOf("I", "vi", "IV", "V"),
            "D DU UDU (laid back)", "Let the chords ring — don't rush the changes."
        ),
        Progression(
            "Minor i–VI–III–VII", "i–VI–III–VII. The 'epic' minor progression of rock and pop.",
            "Rock / Pop", 2, 105, listOf("Am", "F", "C", "G"), listOf("i", "VI", "III", "VII"),
            "Power strums", "Works great with power chords (root + 5th)."
        ),
        Progression(
            "I–IV–I–V (Gospel / Hymn)", "I–IV–I–V. Big, singable, church-and-choir energy.",
            "Gospel", 1, 80, listOf("G", "C", "G", "D"), listOf("I", "IV", "I", "V"),
            "Steady D D U U D U", "Sing the melody over it — this progression loves a voice."
        ),
        Progression(
            "Turnaround", "I–VI–ii–V. A classic way to end a verse and loop back.",
            "Jazz / Blues", 2, 120, listOf("C", "A7", "Dm7", "G7"), listOf("I", "VI", "ii", "V"),
            "D DU UDU", "Use it to finish a 12-bar blues and start again."
        ),
        Progression(
            "Modal / Dreamy", "I–VII–VI–IV. Floating, modern, indie-film sound.",
            "Indie / Alt", 2, 90, listOf("C", "Bb", "Ab", "F"), listOf("I", "VII", "VI", "IV"),
            "Slow arpeggio", "Capo on the 3rd fret and let it ring."
        )
    )

    // ---- Strumming ----

    val STRUMMING_PATTERNS: List<StrummingPattern> = listOf(
        StrummingPattern("Beginner Down", "D D D D", "Four down-strums, one per beat. Start here.", 1, "Slow songs, first practice"),
        StrummingPattern("Classic Pop", "D DU UDU", "The most common pop strum. Count 1-2-3-4.", 1, "Pop, folk, country"),
        StrummingPattern("Rock Backbeat", "D D U U D U", "Emphasize beats 2 and 4. Feels like a drum kit.", 2, "Rock, punk"),
        StrummingPattern("Folk Fingerpick", "Arpeggio: bass + 3 strings", "Pick the bass note, then roll across the strings.", 2, "Folk, acoustic ballads"),
        StrummingPattern("Blues Shuffle", "D DU UDU (swung)", "Swing the 8th notes — play 'long-short, long-short'.", 2, "Blues, rock & roll"),
        StrummingPattern("Reggae Skank", "U D U D U", "Up-strums on the off-beats. Light and bouncy.", 2, "Reggae, ska"),
        StrummingPattern("Jazz Comping", "Short chords on 2 & 4", "Short, rhythmic chord stabs. Leave space.", 3, "Jazz, swing"),
        StrummingPattern("Arpeggio", "1-2-3-4-3-2", "Pick individual notes in a pattern. Very expressive.", 2, "Ballads, fingerstyle")
    )

    // ---- Lessons ----

    val LESSONS: List<Lesson> = listOf(
        Lesson(
            "lesson-1", "Lesson 1: Your First 3 Chords", "G, C and D — enough to play real songs today.",
            listOf(
                "Tune your instrument (use the Tuner in the Tools tab).",
                "Learn the G chord shape. Strum slowly: 4 down-strums per chord.",
                "Learn the C chord shape. Practice switching G → C without stopping.",
                "Learn the D chord shape. Practice G → C → D in a loop.",
                "Play the Folk I–IV–V progression (G–C–D) with the play-along in Learn."
            ),
            "Play the G–C–D loop for 5 minutes without stopping. Slow is smooth, smooth is fast.",
            "If a chord sounds buzzy, press closer to the fret and use your fingertips."
        ),
        Lesson(
            "lesson-2", "Lesson 2: Add Em and Am", "Now you have the five chords of the Four-Chord Song.",
            listOf(
                "Learn Em (two fingers) and Am (like C but different fingers).",
                "Practice G → Em → C → D (I–vi–IV–V).",
                "Practice C → G → Am → F once you know F (Lesson 3).",
                "Use the Chord Trainer in Practice to drill switches."
            ),
            "Set the metronome to 80 BPM and switch chords on beat 1.",
            "Em and Am are your friends — they are easier than they look."
        ),
        Lesson(
            "lesson-3", "Lesson 3: The F Chord and Barre Chords", "F is a mini-barre. Barre chords unlock every key.",
            listOf(
                "Learn the F mini-barre (index finger bars the top two strings).",
                "Practice C → G → Am → F (the Four-Chord Song).",
                "Understand the idea: a barre chord is an open shape moved up the neck.",
                "Try a full barre: move the E shape up to play F, G, A..."
            ),
            "Play the Four-Chord Song loop until F feels automatic.",
            "Barre pressure comes from the index finger's side, not the fingertip."
        ),
        Lesson(
            "lesson-4", "Lesson 4: Strumming Patterns", "Rhythm is half the song.",
            listOf(
                "Master 'D DU UDU' at 80 BPM with the metronome.",
                "Try the Rock Backbeat pattern — emphasize 2 and 4.",
                "Try a blues shuffle (swung 8ths).",
                "Pick one pattern per song — don't change mid-verse."
            ),
            "Strum along with the metronome for 5 minutes daily.",
            "Your strumming hand should keep moving even when you skip a string."
        ),
        Lesson(
            "lesson-5", "Lesson 5: Reading Chord Charts", "How to turn a chart into a song.",
            listOf(
                "Find a chord chart (this app can export one from any song).",
                "Read left to right, top to bottom. Each chord = one bar (usually).",
                "Count 4 beats per chord. Use the metronome.",
                "Mark the hard changes with a pencil / note in the app."
            ),
            "Take any song in your Library and play its first 8 bars.",
            "If you get lost, just keep strumming — the song will come back around."
        ),
        Lesson(
            "lesson-6", "Lesson 6: Ear Training Basics", "Learn to hear chords, not just see them.",
            listOf(
                "Use Ear Trainer in Practice: hear a chord, pick its name.",
                "Start with major vs minor — can you hear 'happy' vs 'sad'?",
                "Then add 7th chords — can you hear the bluesy extra note?",
                "Hum the root note of each chord you hear."
            ),
            "Do 10 ear-training rounds a day. It gets easier fast.",
            "Don't worry about perfect pitch — relative pitch (comparing notes) is what matters."
        )
    )

    /** Difficulty label for a 1..3 rating. */
    fun difficultyLabel(level: Int): String = when (level) {
        1 -> "Beginner"
        2 -> "Intermediate"
        3 -> "Advanced"
        else -> "Unknown"
    }

    /** Frequencies (Hz) of a chord's tones, rooted near middle C. */
    fun chordFrequencies(chord: String): List<Double> {
        val info = parseChord(chord) ?: return emptyList()
        // Root in octave 3 (MIDI 48 + rootPc), tones within ~2 octaves.
        val rootMidi = 48 + info.rootPc
        return info.intervals.map { interval ->
            val midi = rootMidi + interval
            440.0 * kotlin.math.pow(2.0, (midi - 69) / 12.0)
        }
    }
}
