package com.jacob.chordfiddle

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
fun PlayTab(
    fileName: String?,
    leftHanded: Boolean = false,
    status: String,
    analyzing: Boolean,
    segments: List<ChordSegment>,
    instrument: Instrument,
    onInstrumentChange: (Instrument) -> Unit,
    tuning: Tuning?,
    capo: Int,
    onCapoChange: (Int) -> Unit,
    transpose: Int,
    onTransposeChange: (Int) -> Unit,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    loopEnabled: Boolean,
    loopStartMs: Long,
    loopEndMs: Long,
    onLoopChange: (enabled: Boolean, startMs: Long, endMs: Long) -> Unit,
    keyLabel: String,
    bpm: Double,
    onLoadClick: () -> Unit,
    onLoadMultipleClick: () -> Unit,
    onDownloadClick: (url: String) -> Unit,
    onDemoClick: (DemoSongs.DemoSong) -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onSaveToLibrary: () -> Unit,
    onExportClick: () -> Unit,
    onEditChord: (index: Int, newChord: String) -> Unit,
    onHearChord: (String) -> Unit
) {
    var showDownload by remember { mutableStateOf(false) }
    var downloadUrl by remember { mutableStateOf("") }
    var showDemos by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editText by remember { mutableStateOf("") }

    val displaySegments = remember(segments, transpose) {
        MusicTheory.transposeSegments(segments, transpose)
    }
    val currentIndex = remember(positionMs, displaySegments) {
        if (displaySegments.isEmpty()) -1
        else {
            val posSec = positionMs / 1000.0
            val idx = displaySegments.indexOfFirst { posSec >= it.startSec && posSec < it.endSec }
            if (idx >= 0) idx else displaySegments.lastIndex
        }
    }
    val current = if (currentIndex >= 0) displaySegments[currentIndex] else null
    val listState = rememberLazyListState()

    // Auto-scroll the chord list to the current chord.
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) {
            try { listState.animateScrollToItem(currentIndex) } catch (e: Exception) { }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Text("Play", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Load a song — chords appear as it plays.", fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))

        // Instrument picker
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = instrument == Instrument.GUITAR, onClick = { onInstrumentChange(Instrument.GUITAR) }, label = { Text("Guitar") })
            FilterChip(selected = instrument == Instrument.FIDDLE, onClick = { onInstrumentChange(Instrument.FIDDLE) }, label = { Text("Fiddle") })
            FilterChip(selected = instrument == Instrument.UKULELE, onClick = { onInstrumentChange(Instrument.UKULELE) }, label = { Text("Ukulele") })
            FilterChip(selected = instrument == Instrument.MANDOLIN, onClick = { onInstrumentChange(Instrument.MANDOLIN) }, label = { Text("Mandolin") })
        }
        Spacer(Modifier.height(10.dp))

        // Import row
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onLoadClick) { Text("Load audio") }
            OutlinedButton(onClick = onLoadMultipleClick) { Text("Load many") }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showDownload = !showDownload }) { Text("Download from link") }
            OutlinedButton(onClick = { showDemos = !showDemos }) { Text("Try a demo song") }
        }
        if (showDownload) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = downloadUrl,
                onValueChange = { downloadUrl = it },
                label = { Text("Audio file link (MP3, M4A, WAV…)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(6.dp))
            Button(onClick = { onDownloadClick(downloadUrl) }, enabled = downloadUrl.isNotBlank()) {
                Text("Download & analyze")
            }
            Text("Paste a direct link to an audio file. It downloads to this app only.", fontSize = 12.sp)
        }
        if (showDemos) {
            Spacer(Modifier.height(8.dp))
            for (demo in DemoSongs.DEMOS) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(demo.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${demo.chords.joinToString(" · ")}  •  ${demo.bpm} BPM", fontSize = 12.sp)
                        }
                        Button(onClick = { onDemoClick(demo) }) { Text("Play") }
                    }
                }
            }
        }

        if (fileName != null) {
            Spacer(Modifier.height(8.dp))
            Text("File: $fileName", fontSize = 13.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(status, fontSize = 13.sp)
        if (analyzing) {
            Spacer(Modifier.height(8.dp))
            CircularProgressIndicator()
        }

        if (displaySegments.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            // Meta row
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Key: $keyLabel", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("BPM: ${ChordDetector.formatBpm(bpm)}", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))

            // Playback controls
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onTogglePlay) { Text(if (isPlaying) "Pause" else "Play") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { onSeek((positionMs - 10000).coerceAtLeast(0)) }) { Text("-10s") }
                OutlinedButton(onClick = { onSeek(positionMs + 10000) }) { Text("+10s") }
                Spacer(Modifier.width(8.dp))
                Text("${positionMs / 1000}s / ${durationMs / 1000}s", fontSize = 13.sp)
            }
            Slider(
                value = positionMs.toFloat(),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                modifier = Modifier.fillMaxWidth()
            )
            // Speed
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Speed: ${"%.2f".format(speed)}x", fontSize = 13.sp)
                Spacer(Modifier.width(8.dp))
                Slider(
                    value = speed,
                    onValueChange = onSpeedChange,
                    valueRange = 0.5f..1.5f,
                    steps = 9,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("Slow down to learn tricky changes — pitch stays natural.", fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            // Loop + transpose + capo
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = {
                    if (loopEnabled) onLoopChange(false, -1, -1)
                    else onLoopChange(true, positionMs, (positionMs + 8000).coerceAtMost(durationMs))
                }) { Text(if (loopEnabled) "Loop: ON" else "Loop: OFF") }
                OutlinedButton(onClick = {
                    // Set A and keep a sane B after it.
                    val newEnd = if (loopEndMs > positionMs) loopEndMs else (positionMs + 4000).coerceAtMost(durationMs)
                    onLoopChange(true, positionMs, newEnd)
                }) { Text("Set A") }
                OutlinedButton(onClick = {
                    val newStart = if (loopStartMs in 0 until positionMs) loopStartMs else 0L
                    onLoopChange(true, newStart, positionMs)
                }) { Text("Set B") }
            }
            if (loopEnabled && loopStartMs >= 0 && loopEndMs > loopStartMs) {
                Text("Looping ${loopStartMs / 1000}s – ${loopEndMs / 1000}s", fontSize = 12.sp)
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Transpose:", fontSize = 13.sp)
                OutlinedButton(onClick = { onTransposeChange(transpose - 1) }) { Text("-") }
                Text("${if (transpose > 0) "+" else ""}$transpose", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { onTransposeChange(transpose + 1) }) { Text("+") }
                Spacer(Modifier.width(8.dp))
                Text("Capo:", fontSize = 13.sp)
                OutlinedButton(onClick = { onCapoChange((capo - 1).coerceIn(0, 12)) }) { Text("-") }
                Text("$capo", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { onCapoChange((capo + 1).coerceIn(0, 12)) }) { Text("+") }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSaveToLibrary) { Text("Save to Library") }
                OutlinedButton(onClick = onExportClick) { Text("Export chart") }
            }

            Spacer(Modifier.height(12.dp))
            // Current chord, big
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Now playing", fontSize = 13.sp)
                    Text(
                        current?.chord ?: "—",
                        fontSize = 56.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (current != null && current.chord != "-") {
                        Text(
                            "Confidence ${"%.0f".format(current.confidence * 100)}%  •  " +
                                "${"%.1f".format(current.startSec)}s – ${"%.1f".format(current.endSec)}s",
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onHearChord(current.chord) }) { Text("Hear chord") }
                            if (currentIndex > 0) {
                                OutlinedButton(onClick = { onSeek((displaySegments[currentIndex - 1].startSec * 1000).toLong()) }) { Text("Prev chord") }
                            }
                            if (currentIndex < displaySegments.lastIndex) {
                                OutlinedButton(onClick = { onSeek((displaySegments[currentIndex + 1].startSec * 1000).toLong()) }) { Text("Next chord") }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // Chord timeline
            Text("Chord timeline — tap to jump", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyRow(
                modifier = Modifier.height(48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(displaySegments) { index, seg ->
                    val selected = index == currentIndex
                    Box(
                        modifier = Modifier
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium
                            )
                            .clickable { onSeek((seg.startSec * 1000).toLong()) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            seg.chord,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            // Finger diagram for the current chord
            if (current != null && current.chord != "-") {
                Text(
                    when (instrument) {
                        Instrument.GUITAR -> "Guitar — finger placement"
                        Instrument.FIDDLE -> "Fiddle — 1st position finger placement"
                        Instrument.UKULELE -> "Ukulele — finger placement"
                        Instrument.MANDOLIN -> "Mandolin — finger placement"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                InstrumentDiagram(
                    instrument = instrument,
                    chord = current.chord,
                    tuning = tuning,
                    capo = capo,
                    leftHanded = leftHanded
                )
                Spacer(Modifier.height(8.dp))
                ChordInfoCard(chord = current.chord)
                Spacer(Modifier.height(16.dp))
            }

            // Full chord list (editable)
            Text("All chords — tap time to jump, Edit to fix a wrong guess", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().height(300.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(displaySegments) { index, seg ->
                    val selected = index == currentIndex
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${"%.1f".format(seg.startSec)}s",
                                modifier = Modifier.width(64.dp),
                                fontSize = 12.sp
                            )
                            Text(
                                seg.chord,
                                modifier = Modifier.weight(1f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(onClick = { onSeek((seg.startSec * 1000).toLong()) }) { Text("Jump") }
                            Spacer(Modifier.width(6.dp))
                            OutlinedButton(onClick = {
                                editingIndex = index
                                editText = seg.chord
                            }) { Text("Edit") }
                        }
                    }
                }
            }
            // Edit dialog (inline)
            val editIdx = editingIndex
            if (editIdx != null && editIdx in displaySegments.indices) {
                Spacer(Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Fix chord at ${"%.1f".format(displaySegments[editIdx].startSec)}s", fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = editText,
                            onValueChange = { editText = it },
                            label = { Text("Chord name (e.g. Am, G7, Cmaj7)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                onEditChord(editIdx, editText.trim())
                                editingIndex = null
                            }) { Text("Save") }
                            OutlinedButton(onClick = { editingIndex = null }) { Text("Cancel") }
                        }
                        Text("Tip: type \"-\" for silence / no chord.", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
