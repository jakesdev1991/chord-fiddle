package com.jacob.chordfiddle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ToolsTab(
    instrument: Instrument,
    leftHanded: Boolean,
    onInstrumentChange: (Instrument) -> Unit,
    tuningIndex: Int,
    onTuningChange: (Int) -> Unit,
    onLeftHandedChange: (Boolean) -> Unit,
    darkTheme: String,
    onDarkThemeChange: (String) -> Unit,
    micPermissionGranted: Boolean,
    onRequestMicPermission: () -> Unit,
    hasSong: Boolean,
    segments: List<ChordSegment>,
    onTransposeAll: (Int) -> Unit,
    onImportChartText: (String) -> Unit,
    onExportChart: () -> Unit,
    onImportChartFile: () -> Unit,
    onClearLibrary: () -> Unit
) {
    var section by remember { mutableStateOf("Tuner") }
    var chartText by remember { mutableStateOf("") }

    // Tuner state
    var tunerFreq by remember { mutableStateOf(0.0) }
    var tunerRunning by remember { mutableStateOf(false) }
    val tunerMic = remember {
        LiveMic(
            onPitch = { freq -> tunerFreq = freq },
            onChord = { _, _ -> }
        )
    }
    DisposableEffect(Unit) {
        onDispose { tunerMic.stop() }
    }

    // Live chord state
    var liveChord by remember { mutableStateOf("-") }
    var liveConf by remember { mutableStateOf(0.0) }
    var liveFreq by remember { mutableStateOf(0.0) }
    var liveRunning by remember { mutableStateOf(false) }
    val liveMic = remember {
        LiveMic(
            onPitch = { freq -> liveFreq = freq },
            onChord = { chord, conf -> liveChord = chord; liveConf = conf }
        )
    }
    DisposableEffect(Unit) {
        onDispose { liveMic.stop() }
    }

    val tunings = when (instrument) {
        Instrument.GUITAR -> ChordShapes.GUITAR_TUNINGS
        Instrument.UKULELE -> ChordShapes.UKULELE_TUNINGS
        Instrument.MANDOLIN -> ChordShapes.MANDOLIN_TUNINGS
        Instrument.FIDDLE -> ChordShapes.FIDDLE_TUNINGS
    }

    Column(Modifier.fillMaxWidth()) {
        Text("Tools", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Tune up, play live, fix charts, and tweak settings.", fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = section == "Tuner", onClick = { section = "Tuner" }, label = { Text("Tuner") })
            FilterChip(selected = section == "Live chords", onClick = { section = "Live chords" }, label = { Text("Live chords") })
            FilterChip(selected = section == "Chart editor", onClick = { section = "Chart editor" }, label = { Text("Chart editor") })
            FilterChip(selected = section == "Settings", onClick = { section = "Settings" }, label = { Text("Settings") })
        }
        Spacer(Modifier.height(12.dp))

        when (section) {
            "Tuner" -> {
                Text("Play a string and see if it's in tune. Green = in tune, flat/sharp shows how far off.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                if (!micPermissionGranted) {
                    Button(onClick = onRequestMicPermission, modifier = Modifier.fillMaxWidth()) { Text("Allow microphone") }
                    Text("The tuner needs microphone access to hear your instrument.", fontSize = 12.sp)
                } else {
                    Button(onClick = {
                        if (tunerRunning) {
                            tunerMic.stop()
                            tunerRunning = false
                            tunerFreq = 0.0
                        } else {
                            tunerMic.start()
                            tunerRunning = true
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (tunerRunning) "Stop tuner" else "Start tuner") }
                }
                Spacer(Modifier.height(12.dp))
                if (tunerFreq > 0.0) {
                    val note = MusicTheory.freqToNote(tunerFreq)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(note?.first ?: "—", fontSize = 56.sp, fontWeight = FontWeight.Bold)
                            Text("${"%.1f".format(tunerFreq)} Hz", fontSize = 16.sp)
                            val cents = note?.second ?: 0
                            val status = when {
                                cents in -5..5 -> "In tune ✓"
                                cents < 0 -> "Flat by ${-cents} cents — tighten the string"
                                else -> "Sharp by $cents cents — loosen the string"
                            }
                            Text(status, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            // Needle: -50..+50 cents.
                            val needlePos = ((cents + 50) / 100f).coerceIn(0f, 1f)
                            Spacer(Modifier.height(8.dp))
                            Slider(value = needlePos, onValueChange = {}, enabled = false, modifier = Modifier.fillMaxWidth())
                            Text("Flat ← → Sharp", fontSize = 12.sp)
                        }
                    }
                } else {
                    Text(if (tunerRunning) "Listening… play a note." else "Press Start tuner, then play a string.", fontSize = 14.sp)
                }
                Spacer(Modifier.height(12.dp))
                Text("Open strings to check:", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                val openNotes = tunings.getOrNull(tuningIndex)?.openMidi?.map { MusicTheory.midiToName(it) } ?: emptyList()
                val stringNames = tunings.getOrNull(tuningIndex)?.stringNames ?: emptyList()
                for (i in stringNames.indices) {
                    Text("${stringNames[i]} string — ${openNotes.getOrNull(i) ?: ""}", fontSize = 13.sp)
                }
            }

            "Live chords" -> {
                Text("Point your phone at your playing — chords appear live. Great for practicing without a recording.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                if (!micPermissionGranted) {
                    Button(onClick = onRequestMicPermission, modifier = Modifier.fillMaxWidth()) { Text("Allow microphone") }
                } else {
                    Button(onClick = {
                        if (liveRunning) {
                            liveMic.stop()
                            liveRunning = false
                        } else {
                            liveMic.start()
                            liveRunning = true
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (liveRunning) "Stop listening" else "Start listening") }
                }
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Hearing:", fontSize = 13.sp)
                        Text(liveChord, fontSize = 64.sp, fontWeight = FontWeight.Bold)
                        if (liveChord != "-") {
                            Text("Confidence ${"%.0f".format(liveConf * 100)}%", fontSize = 13.sp)
                            InstrumentDiagram(instrument = instrument, chord = liveChord, leftHanded = leftHanded)
                        }
                        if (liveFreq > 0.0) {
                            Text("Pitch: ${MusicTheory.freqToNote(liveFreq)?.first ?: ""} (${"%.0f".format(liveFreq)} Hz)", fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Tip: play clean chords and hold them for a second. Busy mixes and single notes can confuse any detector.", fontSize = 12.sp)
            }

            "Chart editor" -> {
                if (!hasSong) {
                    Text("Load a song in the Play tab first — its chord chart will appear here for editing.", fontSize = 13.sp)
                } else {
                    Text("Fix wrong chords in the Play tab (Edit button), or transpose the whole chart here:", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onTransposeAll(-1) }) { Text("Transpose -1") }
                        OutlinedButton(onClick = { onTransposeAll(1) }) { Text("Transpose +1") }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Import a chart from text (one chord per line, like \"0.0s C\"):", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = chartText,
                        onValueChange = { chartText = it },
                        label = { Text("Paste chart text…") },
                        modifier = Modifier.fillMaxWidth().height(140.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onImportChartText(chartText) }, enabled = chartText.isNotBlank()) { Text("Import text") }
                        OutlinedButton(onClick = onImportChartFile) { Text("Open chart file") }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onExportChart, modifier = Modifier.fillMaxWidth()) { Text("Export current chart as file") }
                    Text("Exports a readable .txt chart you can share or edit in any notes app.", fontSize = 12.sp)
                }
            }

            "Settings" -> {
                Text("Instrument", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = instrument == Instrument.GUITAR, onClick = { onInstrumentChange(Instrument.GUITAR) }, label = { Text("Guitar") })
                    FilterChip(selected = instrument == Instrument.FIDDLE, onClick = { onInstrumentChange(Instrument.FIDDLE) }, label = { Text("Fiddle") })
                    FilterChip(selected = instrument == Instrument.UKULELE, onClick = { onInstrumentChange(Instrument.UKULELE) }, label = { Text("Ukulele") })
                    FilterChip(selected = instrument == Instrument.MANDOLIN, onClick = { onInstrumentChange(Instrument.MANDOLIN) }, label = { Text("Mandolin") })
                }
                Spacer(Modifier.height(12.dp))
                Text("Tuning", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                for ((index, tuning) in tunings.withIndex()) {
                    FilterChip(
                        selected = tuningIndex == index,
                        onClick = { onTuningChange(index) },
                        label = { Text(tuning.name) },
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("Left-handed diagrams", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !leftHanded, onClick = { onLeftHandedChange(false) }, label = { Text("Right-handed") })
                    FilterChip(selected = leftHanded, onClick = { onLeftHandedChange(true) }, label = { Text("Left-handed") })
                }
                Spacer(Modifier.height(12.dp))
                Text("Theme", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (theme in listOf("System", "Light", "Dark")) {
                        FilterChip(selected = darkTheme == theme, onClick = { onDarkThemeChange(theme) }, label = { Text(theme) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Data", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Your library and settings are stored on this device only.", fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = onClearLibrary) { Text("Clear library") }
                Spacer(Modifier.height(12.dp))
                Text("About", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Chord Fiddle 2.0 — MP3 in, chords out, for guitar, fiddle, ukulele and mandolin. " +
                        "Chord detection is a first draft: busy mixes may be off, and you can fix any chord with Edit. " +
                        "Free for personal and non-profit use.",
                    fontSize = 13.sp
                )
            }
        }
    }
}
