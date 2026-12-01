package com.jacob.chordfiddle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.delay

@Composable
fun PracticeTab(
    instrument: Instrument,
    leftHanded: Boolean = false,
    onHearChord: (String) -> Unit,
    hasSong: Boolean,
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    onGoToPlay: () -> Unit
) {
    var section by remember { mutableStateOf("Metronome") }

    // Metronome state
    var bpm by remember { mutableIntStateOf(100) }
    var beatsPerBar by remember { mutableIntStateOf(4) }
    var subdivision by remember { mutableIntStateOf(1) }
    var metronomeRunning by remember { mutableStateOf(false) }
    var currentBeat by remember { mutableIntStateOf(-1) }
    var tapTimes by remember { mutableStateOf<List<Long>>(emptyList()) }
    val metronome = remember {
        MetronomeEngine { beatIndex, _ ->
            currentBeat = beatIndex
        }
    }
    DisposableEffect(Unit) {
        onDispose { metronome.stop() }
    }

    // Chord trainer state
    var trainerChord by remember { mutableStateOf("C") }
    var trainerScore by remember { mutableIntStateOf(0) }
    var trainerStreak by remember { mutableIntStateOf(0) }
    var trainerDifficulty by remember { mutableStateOf("Easy") }
    var trainerTimer by remember { mutableIntStateOf(0) }
    var trainerRunning by remember { mutableStateOf(false) }

    // Ear trainer state
    var earChord by remember { mutableStateOf("C") }
    var earOptions by remember { mutableStateOf<List<String>>(emptyList()) }
    var earScore by remember { mutableIntStateOf(0) }
    var earStreak by remember { mutableIntStateOf(0) }
    var earFeedback by remember { mutableStateOf("") }
    var earAnswered by remember { mutableStateOf(false) }

    fun newTrainerChord() {
        val pool = when (trainerDifficulty) {
            "Easy" -> listOf("C", "G", "D", "A", "E", "Am", "Em", "Dm")
            "Medium" -> listOf("C", "G", "D", "A", "E", "F", "Am", "Em", "Dm", "Bm", "G7", "D7", "A7", "C7")
            else -> listOf("F#m", "Bm", "Cmaj7", "Dm7", "G7", "B7", "Csus4", "G6", "Cadd9", "Fmaj7", "Am7", "Em7")
        }
        trainerChord = pool.random()
        trainerTimer = 0
    }

    fun newEarQuestion() {
        val pool = listOf("C", "G", "D", "A", "E", "F", "Am", "Em", "Dm", "Bm", "G7", "C7", "D7", "A7", "Cmaj7", "Dm7")
        val answer = pool.random()
        earChord = answer
        earOptions = (pool.filter { it != answer }.shuffled().take(3) + answer).shuffled()
        earAnswered = false
        earFeedback = ""
        onHearChord(answer)
    }

    // Trainer timer, ticking once per second while running.
    LaunchedEffect(trainerRunning) {
        while (trainerRunning) {
            delay(1000)
            trainerTimer++
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Text("Practice", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Drill the skills that make songs easy.", fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = section == "Metronome", onClick = { section = "Metronome" }, label = { Text("Metronome") })
            FilterChip(selected = section == "Chord trainer", onClick = { section = "Chord trainer" }, label = { Text("Chord trainer") })
            FilterChip(selected = section == "Ear trainer", onClick = { section = "Ear trainer" }, label = { Text("Ear trainer") })
            FilterChip(selected = section == "Loop practice", onClick = { section = "Loop practice" }, label = { Text("Loop practice") })
        }
        Spacer(Modifier.height(12.dp))

        when (section) {
            "Metronome" -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$bpm BPM", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                        // Beat dots
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (b in 0 until beatsPerBar) {
                                val active = metronomeRunning && (currentBeat / subdivision) % beatsPerBar == b
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .background(
                                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Slider(
                            value = bpm.toFloat(),
                            onValueChange = { bpm = it.toInt() },
                            valueRange = 40f..200f,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (b in listOf(2, 3, 4, 6)) {
                                FilterChip(selected = beatsPerBar == b, onClick = { beatsPerBar = b }, label = { Text("$b/4") })
                            }
                            Spacer(Modifier.weight(1f))
                            for (s in listOf(1, 2, 3, 4)) {
                                FilterChip(selected = subdivision == s, onClick = { subdivision = s }, label = { Text("x$s") })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                if (metronomeRunning) {
                                    metronome.stop()
                                    metronomeRunning = false
                                    currentBeat = -1
                                } else {
                                    metronome.start(bpm, beatsPerBar, subdivision)
                                    metronomeRunning = true
                                }
                            }) { Text(if (metronomeRunning) "Stop" else "Start") }
                            OutlinedButton(onClick = {
                                val now = System.currentTimeMillis()
                                val times = (tapTimes + now).takeLast(5)
                                tapTimes = times
                                if (times.size >= 2) {
                                    val intervals = times.zipWithNext { a, b -> b - a }
                                    val avg = intervals.average()
                                    if (avg > 250) bpm = (60000.0 / avg).toInt().coerceIn(40, 200)
                                }
                            }) { Text("Tap tempo") }
                        }
                        Text("Tap the button in time with the beat to set the tempo.", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Practice tip: set the metronome to 60 BPM and change chords on beat 1. Slow and steady wins.", fontSize = 13.sp)
            }

            "Chord trainer" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (level in listOf("Easy", "Medium", "Hard")) {
                        FilterChip(selected = trainerDifficulty == level, onClick = { trainerDifficulty = level; newTrainerChord() }, label = { Text(level) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Score: $trainerScore  •  Streak: $trainerStreak", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Play this chord:", fontSize = 14.sp)
                        Text(trainerChord, fontSize = 56.sp, fontWeight = FontWeight.Bold)
                        if (trainerRunning) Text("Time: ${trainerTimer}s", fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                InstrumentDiagram(instrument = instrument, chord = trainerChord, leftHanded = leftHanded)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (trainerRunning) {
                            trainerRunning = false
                        } else {
                            trainerTimer = 0
                            trainerRunning = true
                        }
                    }) { Text(if (trainerRunning) "Stop timer" else "Start timer") }
                    OutlinedButton(onClick = { onHearChord(trainerChord) }) { Text("Hear it") }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        trainerScore++
                        trainerStreak++
                        trainerRunning = false
                        newTrainerChord()
                    }) { Text("I played it! ✓") }
                    OutlinedButton(onClick = {
                        trainerStreak = 0
                        newTrainerChord()
                    }) { Text("Skip") }
                }
                Text("Play the chord, then tap \"I played it\" when it rings clean. Beat your streak!", fontSize = 12.sp)
            }

            "Ear trainer" -> {
                Text("Listen to the chord, then pick its name.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Text("Score: $earScore  •  Streak: $earStreak", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { newEarQuestion() }, modifier = Modifier.fillMaxWidth()) { Text("Play a chord") }
                Spacer(Modifier.height(8.dp))
                if (earOptions.isNotEmpty()) {
                    for (option in earOptions) {
                        OutlinedButton(
                            onClick = {
                                if (earAnswered) return@OutlinedButton
                                earAnswered = true
                                if (option == earChord) {
                                    earScore++
                                    earStreak++
                                    earFeedback = "Correct! It was $earChord. 🎉"
                                } else {
                                    earStreak = 0
                                    earFeedback = "It was $earChord — you picked $option."
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) { Text(option) }
                    }
                }
                if (earFeedback.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(earFeedback, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Text("Start with major vs minor (happy vs sad). The extra note in 7th chords is the bluesy one.", fontSize = 12.sp)
            }

            "Loop practice" -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Practice the hard part on repeat", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "1. Load a song in the Play tab.\n" +
                                "2. Seek to the tricky section.\n" +
                                "3. Tap \"Set A\", play a few seconds, tap \"Set B\".\n" +
                                "4. Turn Loop ON — that section repeats forever.\n" +
                                "5. Slow it down with the Speed slider (try 0.75x).\n" +
                                "6. Play along until it's automatic, then speed up.",
                            fontSize = 14.sp
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (hasSong) {
                    Text("Speed: ${"%.2f".format(speed)}x", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Slider(value = speed, onValueChange = onSpeedChange, valueRange = 0.5f..1.5f, steps = 9, modifier = Modifier.fillMaxWidth())
                    Button(onClick = onGoToPlay, modifier = Modifier.fillMaxWidth()) { Text("Go to Play tab (loop controls)") }
                } else {
                    Text("Load a song in the Play tab first — then come back here to slow it down.", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onGoToPlay, modifier = Modifier.fillMaxWidth()) { Text("Go to Play tab") }
                }
            }
        }
    }
}
