package com.jacob.chordfiddle

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.concurrent.Executors

enum class Instrument { GUITAR, FIDDLE }

class MainActivity : ComponentActivity() {

    private var mediaPlayer: MediaPlayer? = null
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var progressRunning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ChordFiddleApp()
                }
            }
        }
    }

    override fun onDestroy() {
        progressRunning = false
        mediaPlayer?.release()
        mediaPlayer = null
        worker.shutdownNow()
        super.onDestroy()
    }

    @Composable
    private fun ChordFiddleApp() {
        var fileName by remember { mutableStateOf<String?>(null) }
        var status by remember { mutableStateOf("Load an MP3 to detect its chords.") }
        var analyzing by remember { mutableStateOf(false) }
        var segments by remember { mutableStateOf<List<ChordSegment>>(emptyList()) }
        var instrument by remember { mutableStateOf(Instrument.GUITAR) }
        var selectedIndex by remember { mutableIntStateOf(-1) }
        var isPlaying by remember { mutableStateOf(false) }
        var positionMs by remember { mutableLongStateOf(0L) }
        var durationMs by remember { mutableLongStateOf(0L) }

        fun currentChord(): ChordSegment? {
            if (segments.isEmpty()) return null
            val posSec = positionMs / 1000.0
            val idx = segments.indexOfFirst { posSec >= it.startSec && posSec < it.endSec }
            val i = if (idx >= 0) idx else segments.lastIndex
            if (selectedIndex != i) selectedIndex = i
            return segments[i]
        }

        fun startProgressLoop() {
            progressRunning = true
            worker.execute {
                while (progressRunning) {
                    val mp = mediaPlayer
                    if (mp != null && mp.isPlaying) {
                        val pos = mp.currentPosition.toLong()
                        runOnUiThread { positionMs = pos }
                    }
                    try { Thread.sleep(200) } catch (e: InterruptedException) { break }
                }
            }
        }

        fun loadFile(uri: Uri) {
            val ctx: Context = this
            fileName = uri.lastPathSegment ?: "audio file"
            status = "Decoding…"
            analyzing = true
            segments = emptyList()
            selectedIndex = -1
            positionMs = 0
            durationMs = 0
            isPlaying = false
            mediaPlayer?.release()
            mediaPlayer = null
            worker.execute {
                try {
                    runOnUiThread { status = "Decoding audio…" }
                    val decoded = AudioDecoder.decode(ctx, uri)
                    runOnUiThread { status = "Detecting chords…" }
                    val found = ChordDetector.analyze(decoded.pcm, decoded.sampleRate)
                    val mp = MediaPlayer()
                    mp.setDataSource(ctx, uri)
                    mp.prepare()
                    mp.setOnCompletionListener {
                        runOnUiThread { isPlaying = false; positionMs = durationMs }
                    }
                    runOnUiThread {
                        mediaPlayer = mp
                        durationMs = (decoded.durationSec * 1000).toLong()
                        segments = found
                        analyzing = false
                        status = "Found ${found.count { it.chord != "-" }} chord segments " +
                            "in ${"%.0f".format(decoded.durationSec)}s of audio. " +
                            "First-draft analysis — busy mixes may be off."
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        analyzing = false
                        status = "Could not analyze this file: ${e.message}"
                    }
                }
            }
        }

        fun togglePlay() {
            val mp = mediaPlayer ?: return
            if (mp.isPlaying) {
                mp.pause()
                isPlaying = false
            } else {
                mp.start()
                isPlaying = true
                startProgressLoop()
            }
        }

        fun seekTo(ms: Long) {
            mediaPlayer?.seekTo(ms.toInt())
            positionMs = ms
        }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) loadFile(uri)
        }

        val current = currentChord()
        val scroll = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Text("Chord Fiddle", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("MP3 in — chords out, for guitar and fiddle.", fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))

            // Instrument toggle
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { instrument = Instrument.GUITAR },
                    enabled = instrument != Instrument.GUITAR
                ) { Text("Guitar") }
                Button(
                    onClick = { instrument = Instrument.FIDDLE },
                    enabled = instrument != Instrument.FIDDLE
                ) { Text("Fiddle") }
            }
            Spacer(Modifier.height(12.dp))

            Button(onClick = { picker.launch(arrayOf("audio/*")) }) {
                Text("Load MP3")
            }
            if (fileName != null) {
                Spacer(Modifier.height(8.dp))
                Text("File: $fileName", fontSize = 13.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(status, fontSize = 13.sp)
            if (analyzing) {
                Spacer(Modifier.height(8.dp))
                CircularProgressIndicator()
            }

            if (segments.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))

                // Playback controls
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { togglePlay() }) {
                        Text(if (isPlaying) "Pause" else "Play")
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${positionMs / 1000}s / ${durationMs / 1000}s",
                        fontSize = 13.sp
                    )
                }
                Slider(
                    value = positionMs.toFloat(),
                    onValueChange = { seekTo(it.toLong()) },
                    valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                    modifier = Modifier.fillMaxWidth()
                )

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
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                // Chord timeline
                Text("Chord timeline — tap a chord to jump to it", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    modifier = Modifier.height(48.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(segments) { index, seg ->
                        val selected = index == selectedIndex
                        Box(
                            modifier = Modifier
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.medium
                                )
                                .clickable { seekTo((seg.startSec * 1000).toLong()) }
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
                        if (instrument == Instrument.GUITAR) "Guitar — finger placement"
                        else "Fiddle — 1st position finger placement",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    if (instrument == Instrument.GUITAR) {
                        GuitarDiagram(chord = current.chord)
                    } else {
                        FiddleDiagram(chord = current.chord)
                    }
                    if (ChordShapes.GUITAR[current.chord] == null && instrument == Instrument.GUITAR) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "No stored shape for ${current.chord} — showing its chord tones on the fretboard instead.",
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuitarDiagram(chord: String) {
    val shape = ChordShapes.GUITAR[chord]
    val fallback = if (shape == null) ChordShapes.fallbackFretboard(chord) else null
    // Fret range: start at 1 for open shapes, at the lowest fretted fret otherwise.
    val fretted = shape?.frets?.filter { it > 0 } ?: fallback?.map { it.second }?.filter { it > 0 } ?: emptyList()
    val startFret = if (fretted.isEmpty() || fretted.min() <= 1) 1 else fretted.min()
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .background(Color(0xFFFAF6EF))
    ) {
        val w = size.width
        val h = size.height
        val left = 44f
        val top = 34f
        val boardW = w - left - 16f
        val boardH = h - top - 16f
        val fretsShown = 5
        val fretW = boardW / fretsShown
        val stringGap = boardH / 5f
        val dotR = 15f
        val nutX = left

        // Fret number label
        drawText(this, "$startFret", nutX - 26f, top + 14f, 26f, Color.DarkGray)
        // Frets
        for (f in 0..fretsShown) {
            val x = nutX + f * fretW
            drawLine(
                Color.Black,
                Offset(x, top),
                Offset(x, top + boardH),
                strokeWidth = if (f == 0 && startFret == 1) 7f else 2f
            )
        }
        // Strings (low E at top)
        val stringNames = arrayOf("E", "A", "D", "G", "B", "e")
        for (s in 0 until 6) {
            val y = top + s * stringGap
            drawLine(Color.Gray, Offset(nutX, y), Offset(nutX + boardW, y), strokeWidth = 2f)
            drawText(this, stringNames[s], 10f, y + 8f, 26f, Color.DarkGray)
        }
        // Dots
        fun drawDot(string: Int, fret: Int, label: String?) {
            val y = top + string * stringGap
            if (fret == 0) {
                drawText(this, "o", nutX - 22f, y + 8f, 26f, Color.Black)
                return
            }
            val x = nutX + (fret - startFret + 0.5f) * fretW
            drawCircle(Color(0xFF1B5E20), dotR, Offset(x, y))
            if (label != null) drawText(this, label, x, y + 8f, 24f, Color.White, centered = true)
        }
        if (shape != null) {
            // Barre: finger 1 on 3+ strings at the same fret -> draw a bar.
            val fingerOneFrets = (0 until 6).mapNotNull { i ->
                val f = shape.frets[i]
                if (shape.fingers?.get(i) == 1 && f > 0) f else null
            }
            val barreFret = fingerOneFrets.groupingBy { it }.eachCount()
                .entries.firstOrNull { it.value >= 3 }?.key
            for (s in 0 until 6) {
                val fret = shape.frets[s]
                if (fret == -1) {
                    drawText(this, "x", nutX - 22f, top + s * stringGap + 8f, 26f, Color.Black)
                } else if (barreFret != null && fret == barreFret && shape.fingers?.get(s) == 1) {
                    // drawn once below
                } else {
                    drawDot(s, fret, shape.fingers?.get(s)?.takeIf { it > 0 }?.toString())
                }
            }
            if (barreFret != null) {
                val barred = (0 until 6).filter { shape.frets[it] == barreFret && shape.fingers?.get(it) == 1 }
                val y0 = top + barred.min() * stringGap
                val y1 = top + barred.max() * stringGap
                val x = nutX + (barreFret - startFret + 0.5f) * fretW
                drawLine(Color(0xFF1B5E20), Offset(x, y0), Offset(x, y1), strokeWidth = dotR * 2)
                drawText(this, "1", x, y0 + 8f, 24f, Color.White, centered = true)
            }
        } else if (fallback != null) {
            for ((string, fret, note) in fallback) {
                drawDot(string, fret, note)
            }
        }
    }
}

@Composable
private fun FiddleDiagram(chord: String) {
    val notes = ChordShapes.fiddlePositions(chord)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .background(Color(0xFFFAF6EF))
    ) {
        val w = size.width
        val h = size.height
        val left = 44f
        val top = 34f
        val boardW = w - left - 16f
        val boardH = h - top - 40f
        val stringGap = boardH / 3f
        val semitoneW = boardW / 8f // show 0..7 semitones (open to 4th finger)
        val dotR = 15f

        // Finger position guide lines (semitones 2, 4, 5, 7)
        for (semi in intArrayOf(2, 4, 5, 7)) {
            val x = left + semi * semitoneW
            drawLine(Color(0xFFBBBBBB), Offset(x, top), Offset(x, top + boardH), strokeWidth = 1f)
        }
        // Nut
        drawLine(Color.Black, Offset(left, top), Offset(left, top + boardH), strokeWidth = 7f)
        // Strings
        for (s in 0 until 4) {
            val y = top + s * stringGap
            drawLine(Color.Gray, Offset(left, y), Offset(left + boardW, y), strokeWidth = 2f)
            drawText(this, ChordShapes.FIDDLE_STRINGS[s], 10f, y + 8f, 26f, Color.DarkGray)
        }
        // Finger labels above the board
        drawText(this, "open", left + 2f, top - 10f, 22f, Color.DarkGray)
        drawText(this, "1st", left + 2 * semitoneW, top - 10f, 22f, Color.DarkGray, centered = true)
        drawText(this, "2nd", left + 4 * semitoneW, top - 10f, 22f, Color.DarkGray, centered = true)
        drawText(this, "3rd", left + 5 * semitoneW, top - 10f, 22f, Color.DarkGray, centered = true)
        drawText(this, "4th", left + 7 * semitoneW, top - 10f, 22f, Color.DarkGray, centered = true)

        val offsets = intArrayOf(0, 2, 4, 5, 7)
        for (note in notes) {
            val y = top + note.string * stringGap
            val semi = offsets[note.finger]
            val x = if (note.finger == 0) left - 22f else left + semi * semitoneW
            if (note.finger == 0) {
                drawText(this, "o", x, y + 8f, 26f, Color.Black)
            } else {
                drawCircle(Color(0xFF1B5E20), dotR, Offset(x, y))
                drawText(this, note.finger.toString(), x, y + 8f, 24f, Color.White, centered = true)
            }
            // Note name under the string
            drawText(this, note.name, x, top + boardH + 26f, 24f, Color.Black, centered = true)
        }
        if (notes.isEmpty()) {
            drawText(this, "No 1st-position notes for $chord", left, top + boardH / 2, 26f, Color.DarkGray)
        }
    }
}

private fun drawText(
    scope: DrawScope,
    text: String,
    x: Float,
    y: Float,
    sizeSp: Float,
    color: Color,
    centered: Boolean = false
) {
    scope.drawIntoCanvas { canvas ->
        val paint = android.graphics.Paint().apply {
            this.color = color.toArgb()
            textSize = sizeSp * 2f
            isAntiAlias = true
            textAlign = if (centered) android.graphics.Paint.Align.CENTER
            else android.graphics.Paint.Align.LEFT
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        canvas.nativeCanvas.drawText(text, x, y, paint)
    }
}
