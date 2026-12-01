package com.jacob.chordfiddle

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

enum class Instrument { GUITAR, FIDDLE, UKULELE, MANDOLIN }

@Composable
fun InstrumentDiagram(
    instrument: Instrument,
    chord: String,
    tuning: Tuning? = null,
    capo: Int = 0,
    leftHanded: Boolean = false
) {
    when (instrument) {
        Instrument.GUITAR -> GuitarDiagram(chord = chord, tuning = tuning, capo = capo, leftHanded = leftHanded)
        Instrument.FIDDLE -> FiddleDiagram(chord = chord)
        Instrument.UKULELE -> UkuleleDiagram(chord = chord, leftHanded = leftHanded)
        Instrument.MANDOLIN -> MandolinDiagram(chord = chord, leftHanded = leftHanded)
    }
}

@Composable
fun GuitarDiagram(
    chord: String,
    tuning: Tuning? = null,
    capo: Int = 0,
    leftHanded: Boolean = false
) {
    val shape = ChordShapes.guitarShapeFor(chord)
    val fallback = if (shape == null) ChordShapes.fallbackFretboard(chord) else null
    val stringNames = tuning?.stringNames ?: listOf("E", "A", "D", "G", "B", "e")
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
        fun yOf(string: Int): Float =
            if (leftHanded) top + (5 - string) * stringGap else top + string * stringGap

        // Fret number label
        drawText(this, "$startFret", nutX - 26f, top + 14f, 26f, Color.DarkGray)
        // Capo label
        if (capo > 0) {
            drawText(this, "Capo $capo", nutX + 4f, top - 10f, 22f, Color(0xFFB71C1C))
        }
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
        // Capo bar
        if (capo > 0 && startFret == 1) {
            drawLine(Color(0xFFB71C1C), Offset(nutX, top), Offset(nutX, top + boardH), strokeWidth = 10f)
        }
        // Strings (low E at top, unless left-handed view)
        for (s in 0 until 6) {
            val y = yOf(s)
            drawLine(Color.Gray, Offset(nutX, y), Offset(nutX + boardW, y), strokeWidth = 2f)
            drawText(this, stringNames[s], 10f, y + 8f, 26f, Color.DarkGray)
        }
        // Dots
        fun drawDot(string: Int, fret: Int, label: String?) {
            val y = yOf(string)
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
                    drawText(this, "x", nutX - 22f, yOf(s) + 8f, 26f, Color.Black)
                } else if (barreFret != null && fret == barreFret && shape.fingers?.get(s) == 1) {
                    // drawn once below
                } else {
                    drawDot(s, fret, shape.fingers?.get(s)?.takeIf { it > 0 }?.toString())
                }
            }
            if (barreFret != null) {
                val barred = (0 until 6).filter { shape.frets[it] == barreFret && shape.fingers?.get(it) == 1 }
                val y0 = minOf(yOf(barred.min()), yOf(barred.max()))
                val y1 = maxOf(yOf(barred.min()), yOf(barred.max()))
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
fun FiddleDiagram(chord: String) {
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

@Composable
fun UkuleleDiagram(chord: String, leftHanded: Boolean = false) {
    val shape = ChordShapes.ukuleleShapeFor(chord)
    val stringNames = listOf("G", "C", "E", "A")
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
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
        val stringGap = boardH / 3f
        val dotR = 15f
        val nutX = left
        val fretted = shape?.frets?.filter { it > 0 } ?: emptyList()
        val startFret = if (fretted.isEmpty() || fretted.min() <= 1) 1 else fretted.min()
        fun yOf(string: Int): Float =
            if (leftHanded) top + (3 - string) * stringGap else top + string * stringGap
        drawText(this, "$startFret", nutX - 26f, top + 14f, 26f, Color.DarkGray)
        for (f in 0..fretsShown) {
            val x = nutX + f * fretW
            drawLine(Color.Black, Offset(x, top), Offset(x, top + boardH), strokeWidth = if (f == 0 && startFret == 1) 7f else 2f)
        }
        for (s in 0 until 4) {
            val y = yOf(s)
            drawLine(Color.Gray, Offset(nutX, y), Offset(nutX + boardW, y), strokeWidth = 2f)
            drawText(this, stringNames[s], 10f, y + 8f, 26f, Color.DarkGray)
        }
        if (shape != null) {
            for (s in 0 until 4) {
                val fret = shape.frets[s]
                val y = yOf(s)
                if (fret == -1) {
                    drawText(this, "x", nutX - 22f, y + 8f, 26f, Color.Black)
                } else if (fret == 0) {
                    drawText(this, "o", nutX - 22f, y + 8f, 26f, Color.Black)
                } else {
                    val x = nutX + (fret - startFret + 0.5f) * fretW
                    drawCircle(Color(0xFF1B5E20), dotR, Offset(x, y))
                    val label = shape.fingers?.get(s)?.takeIf { it > 0 }?.toString()
                    if (label != null) drawText(this, label, x, y + 8f, 24f, Color.White, centered = true)
                }
            }
        } else {
            drawText(this, "No shape for $chord", left, top + boardH / 2, 26f, Color.DarkGray)
        }
    }
}

@Composable
fun MandolinDiagram(chord: String, leftHanded: Boolean = false) {
    val shape = ChordShapes.mandolinShapeFor(chord)
    val stringNames = listOf("G", "D", "A", "E")
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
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
        val stringGap = boardH / 3f
        val dotR = 15f
        val nutX = left
        val fretted = shape?.frets?.filter { it > 0 } ?: emptyList()
        val startFret = if (fretted.isEmpty() || fretted.min() <= 1) 1 else fretted.min()
        fun yOf(string: Int): Float =
            if (leftHanded) top + (3 - string) * stringGap else top + string * stringGap
        drawText(this, "$startFret", nutX - 26f, top + 14f, 26f, Color.DarkGray)
        for (f in 0..fretsShown) {
            val x = nutX + f * fretW
            drawLine(Color.Black, Offset(x, top), Offset(x, top + boardH), strokeWidth = if (f == 0 && startFret == 1) 7f else 2f)
        }
        for (s in 0 until 4) {
            val y = yOf(s)
            drawLine(Color.Gray, Offset(nutX, y), Offset(nutX + boardW, y), strokeWidth = 2f)
            drawText(this, stringNames[s], 10f, y + 8f, 26f, Color.DarkGray)
        }
        if (shape != null) {
            for (s in 0 until 4) {
                val fret = shape.frets[s]
                val y = yOf(s)
                if (fret == -1) {
                    drawText(this, "x", nutX - 22f, y + 8f, 26f, Color.Black)
                } else if (fret == 0) {
                    drawText(this, "o", nutX - 22f, y + 8f, 26f, Color.Black)
                } else {
                    val x = nutX + (fret - startFret + 0.5f) * fretW
                    drawCircle(Color(0xFF1B5E20), dotR, Offset(x, y))
                    val label = shape.fingers?.get(s)?.takeIf { it > 0 }?.toString()
                    if (label != null) drawText(this, label, x, y + 8f, 24f, Color.White, centered = true)
                }
            }
        } else {
            drawText(this, "No shape for $chord", left, top + boardH / 2, 26f, Color.DarkGray)
        }
    }
}

/** Scale diagram on guitar (all scale notes, frets 0..12). */
@Composable
fun GuitarScaleDiagram(rootPc: Int, scale: Scale) {
    val notes = ChordShapes.scaleFretboard(rootPc, scale)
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
        val fretsShown = 12
        val fretW = boardW / fretsShown
        val stringGap = boardH / 5f
        val dotR = 10f
        val nutX = left
        for (f in 0..fretsShown) {
            val x = nutX + f * fretW
            drawLine(Color.Black, Offset(x, top), Offset(x, top + boardH), strokeWidth = if (f == 0) 7f else 1f)
        }
        val stringNames = arrayOf("E", "A", "D", "G", "B", "e")
        for (s in 0 until 6) {
            val y = top + s * stringGap
            drawLine(Color.Gray, Offset(nutX, y), Offset(nutX + boardW, y), strokeWidth = 2f)
            drawText(this, stringNames[s], 10f, y + 8f, 26f, Color.DarkGray)
        }
        for ((string, fret, note) in notes) {
            val y = top + string * stringGap
            val x = if (fret == 0) nutX - 22f else nutX + (fret - 0.5f) * fretW
            if (fret == 0) {
                drawText(this, note, x, y + 8f, 22f, Color(0xFF1B5E20))
            } else {
                drawCircle(Color(0xFF1B5E20), dotR, Offset(x, y))
                drawText(this, note, x, y + 7f, 20f, Color.White, centered = true)
            }
        }
    }
}

/** Chord theory + fingering info card. */
@Composable
fun ChordInfoCard(chord: String) {
    val info = MusicTheory.parseChord(chord)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            if (info == null) {
                Text("No theory info for $chord", fontSize = 13.sp)
            } else {
                Text(info.quality, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Notes: ${info.toneNames.joinToString(" · ")}", fontSize = 14.sp)
                Text("Difficulty: ${MusicTheory.difficultyLabel(info.difficulty)}", fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Text(info.description, fontSize = 13.sp)
            }
        }
    }
}

fun drawText(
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
