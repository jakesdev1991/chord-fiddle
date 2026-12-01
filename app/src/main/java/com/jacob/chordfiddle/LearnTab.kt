package com.jacob.chordfiddle

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LearnTab(
    instrument: Instrument,
    leftHanded: Boolean = false,
    onHearChord: (String) -> Unit,
    onPlayProgression: (chords: List<String>, bpm: Int, beatsPerChord: Int) -> Unit,
    onStopProgression: () -> Unit,
    progressionPlaying: Boolean,
    progressionChord: String?,
    checkedLessons: Set<String>,
    onToggleLessonStep: (lessonId: String, stepIndex: Int) -> Unit
) {
    var section by remember { mutableStateOf("Start here") }
    var selectedChord by remember { mutableStateOf("C") }
    var chordSearch by remember { mutableStateOf("") }
    var selectedProgression by remember { mutableStateOf<Progression?>(null) }
    var progBpm by remember { mutableIntStateOf(100) }
    var progTranspose by remember { mutableIntStateOf(0) }
    var scaleRoot by remember { mutableIntStateOf(0) } // C
    var scaleName by remember { mutableStateOf("Major") }
    var expandedLesson by remember { mutableStateOf<String?>(null) }

    // Quiz state
    var quizMode by remember { mutableStateOf("Flashcards") }
    var quizScore by remember { mutableIntStateOf(0) }
    var quizStreak by remember { mutableIntStateOf(0) }
    var quizQuestion by remember { mutableStateOf("C") }
    var quizOptions by remember { mutableStateOf<List<String>>(emptyList()) }
    var quizFeedback by remember { mutableStateOf("") }
    var quizAnswered by remember { mutableStateOf(false) }

    fun newQuizQuestion() {
        val pool = listOf("C", "G", "D", "A", "E", "F", "Am", "Em", "Dm", "Bm", "G7", "C7", "D7", "A7", "Cmaj7", "Dm7")
        val answer = pool.random()
        quizQuestion = answer
        val others = pool.filter { it != answer }.shuffled().take(3)
        quizOptions = (others + answer).shuffled()
        quizAnswered = false
        quizFeedback = ""
        if (quizMode == "Ear training") onHearChord(answer)
    }

    Column(Modifier.fillMaxWidth()) {
        Text("Learn", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("From your first chord to playing full songs.", fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Start here", "Chord dictionary", "Progressions", "Scales & keys", "Lessons", "Quiz")) { name ->
                FilterChip(selected = section == name, onClick = { section = name }, label = { Text(name) })
            }
        }
        Spacer(Modifier.height(12.dp))

        when (section) {
            "Start here" -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Welcome to Chord Fiddle!", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "1. Pick your instrument above (Guitar, Fiddle, Ukulele, Mandolin).\n" +
                                "2. Go to Play and load an MP3 — or tap \"Try a demo song\" to start instantly.\n" +
                                "3. Follow the big chord as the song plays. Tap the timeline to jump around.\n" +
                                "4. Slow the song down (Speed slider) and loop a tricky part (Loop A–B).\n" +
                                "5. Save songs to your Library so you can practice them anytime.\n" +
                                "6. Use Practice for the metronome, chord trainer and ear training.\n" +
                                "7. Use Tools to tune up and see chords live from your microphone.",
                            fontSize = 14.sp
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Your first 3 chords", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Tap a chord to see it on your instrument and hear it.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (chord in listOf("G", "C", "D")) {
                        Button(onClick = { selectedChord = chord }) { Text(chord) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(selectedChord, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                InstrumentDiagram(instrument = instrument, chord = selectedChord, leftHanded = leftHanded)
                Spacer(Modifier.height(8.dp))
                ChordInfoCard(chord = selectedChord)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { onHearChord(selectedChord) }) { Text("Hear $selectedChord") }
                Spacer(Modifier.height(12.dp))
                Text("Strumming patterns to try", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                for (pattern in MusicTheory.STRUMMING_PATTERNS) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("${pattern.name} — ${pattern.pattern}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(pattern.description, fontSize = 13.sp)
                            Text("Best for: ${pattern.bestFor}  •  ${MusicTheory.difficultyLabel(pattern.difficulty)}", fontSize = 12.sp)
                        }
                    }
                }
            }

            "Chord dictionary" -> {
                OutlinedTextField(
                    value = chordSearch,
                    onValueChange = { chordSearch = it },
                    label = { Text("Search chords (e.g. Am, G7, Cmaj7)…") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                val all = remember(chordSearch) {
                    MusicTheory.allChordNames().filter {
                        chordSearch.isBlank() || it.contains(chordSearch, ignoreCase = true)
                    }.take(60)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(all) { name ->
                        FilterChip(
                            selected = selectedChord == name,
                            onClick = { selectedChord = name },
                            label = { Text(name) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(selectedChord, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                InstrumentDiagram(instrument = instrument, chord = selectedChord, leftHanded = leftHanded)
                Spacer(Modifier.height(8.dp))
                ChordInfoCard(chord = selectedChord)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onHearChord(selectedChord) }) { Text("Hear chord") }
                    OutlinedButton(onClick = { onHearChord(selectedChord) }) { Text("Strum it") }
                }
                Text("Every chord works on every instrument — barre shapes are generated automatically.", fontSize = 12.sp)
            }

            "Progressions" -> {
                Text("Tap a progression to play along. Change tempo and key to practice in any key.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                for (prog in MusicTheory.PROGRESSIONS) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { selectedProgression = prog; progBpm = prog.suggestedBpm },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedProgression?.name == prog.name) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(prog.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(prog.description, fontSize = 13.sp)
                            Text("${prog.chordsInC.joinToString(" · ")}  •  ${prog.genre}  •  ${MusicTheory.difficultyLabel(prog.difficulty)}", fontSize = 12.sp)
                        }
                    }
                }
                val prog = selectedProgression
                if (prog != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(prog.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(prog.tip, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Roman numerals: ${prog.romanNumerals.joinToString(" · ")}", fontSize = 13.sp)
                    Text("Suggested strumming: ${prog.strumming}", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Tempo: $progBpm BPM", fontSize = 13.sp)
                    Slider(value = progBpm.toFloat(), onValueChange = { progBpm = it.toInt() }, valueRange = 50f..180f, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Transpose:", fontSize = 13.sp)
                        OutlinedButton(onClick = { progTranspose-- }) { Text("-") }
                        Text(" ${if (progTranspose > 0) "+" else ""}$progTranspose ", fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { progTranspose++ }) { Text("+") }
                    }
                    val transposed = prog.chordsInC.map { MusicTheory.transposeChord(it, progTranspose) }
                    Text("Chords: ${transposed.joinToString(" · ")}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    if (progressionChord != null && progressionPlaying) {
                        Text("Now: $progressionChord", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        InstrumentDiagram(instrument = instrument, chord = progressionChord, leftHanded = leftHanded)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onPlayProgression(transposed, progBpm, 4) }) { Text("Play along") }
                        OutlinedButton(onClick = onStopProgression) { Text("Stop") }
                    }
                }
            }

            "Scales & keys" -> {
                Text("Pick a key and a scale. See every note on your instrument.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MusicTheory.NOTE_NAMES_SHARP.toList()) { note ->
                        val pc = MusicTheory.noteToPc(note) ?: 0
                        FilterChip(selected = scaleRoot == pc, onClick = { scaleRoot = pc }, label = { Text(note) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MusicTheory.SCALES.map { it.name }) { name ->
                        FilterChip(selected = scaleName == name, onClick = { scaleName = name }, label = { Text(name) })
                    }
                }
                val scale = MusicTheory.SCALES.firstOrNull { it.name == scaleName } ?: MusicTheory.SCALES[0]
                Spacer(Modifier.height(12.dp))
                Text("${MusicTheory.NOTE_NAMES_SHARP[scaleRoot]} ${scale.name}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(scale.description, fontSize = 13.sp)
                Text("Mood: ${scale.mood}  •  Common use: ${scale.commonUse}", fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Text("Notes: ${MusicTheory.scaleNotes(scaleRoot, scale).joinToString(" · ")}", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (instrument == Instrument.GUITAR) {
                    GuitarScaleDiagram(rootPc = scaleRoot, scale = scale)
                } else if (instrument == Instrument.FIDDLE) {
                    Text("Fiddle 1st-position scale notes:", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    val notes = ChordShapes.fiddleScale(scaleRoot, scale)
                    for (note in notes) {
                        Text("${ChordShapes.FIDDLE_STRINGS[note.string]} string — finger ${note.finger} — ${note.name}", fontSize = 13.sp)
                    }
                } else {
                    Text("Scale notes: ${MusicTheory.scaleNotes(scaleRoot, scale).joinToString(" · ")}", fontSize = 14.sp)
                    Text("Tip: play these notes in order, then try them as arpeggios of the diatonic chords below.", fontSize = 13.sp)
                }
                Spacer(Modifier.height(8.dp))
                val isMajor = scaleName.contains("Major") && !scaleName.contains("Minor")
                Text("Chords in this key (diatonic):", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(MusicTheory.diatonicChords(scaleRoot, isMajor).joinToString(" · "), fontSize = 14.sp)
                if (isMajor) Text("Roman numerals: ${MusicTheory.ROMAN_NUMERALS.joinToString(" · ")}", fontSize = 12.sp)
            }

            "Lessons" -> {
                Text("Work through these in order. Tick off each step as you go.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                for (lesson in MusicTheory.LESSONS) {
                    val expanded = expandedLesson == lesson.id
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable {
                            expandedLesson = if (expanded) null else lesson.id
                        },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(lesson.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(lesson.subtitle, fontSize = 13.sp)
                            if (expanded) {
                                Spacer(Modifier.height(8.dp))
                                for ((index, step) in lesson.steps.withIndex()) {
                                    val key = "${lesson.id}-$index"
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = checkedLessons.contains(key),
                                            onCheckedChange = { onToggleLessonStep(lesson.id, index) }
                                        )
                                        Text(step, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Practice: ${lesson.practice}", fontSize = 13.sp)
                                Text("Tip: ${lesson.tip}", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            "Quiz" -> {
                Text("Test yourself. Flashcards show a chord — pick its name. Ear training plays a chord — pick what you heard.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = quizMode == "Flashcards", onClick = { quizMode = "Flashcards"; newQuizQuestion() }, label = { Text("Flashcards") })
                    FilterChip(selected = quizMode == "Ear training", onClick = { quizMode = "Ear training"; newQuizQuestion() }, label = { Text("Ear training") })
                }
                Spacer(Modifier.height(8.dp))
                Text("Score: $quizScore  •  Streak: $quizStreak", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (quizMode == "Flashcards") {
                    Text("Which chord is this shape?", fontSize = 14.sp)
                    InstrumentDiagram(instrument = instrument, chord = quizQuestion, leftHanded = leftHanded)
                } else {
                    Text("Listen, then pick the chord you heard.", fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { onHearChord(quizQuestion) }) { Text("Play chord again") }
                }
                Spacer(Modifier.height(8.dp))
                if (quizOptions.isEmpty()) {
                    Button(onClick = { newQuizQuestion() }) { Text("Start quiz") }
                } else {
                    for (option in quizOptions) {
                        OutlinedButton(
                            onClick = {
                                if (quizAnswered) return@OutlinedButton
                                quizAnswered = true
                                if (option == quizQuestion) {
                                    quizScore++
                                    quizStreak++
                                    quizFeedback = "Correct! 🎉"
                                } else {
                                    quizStreak = 0
                                    quizFeedback = "Not quite — it was $quizQuestion."
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) { Text(option) }
                    }
                }
                if (quizFeedback.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(quizFeedback, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { newQuizQuestion() }) { Text("Next question") }
                }
            }
        }
    }
}
