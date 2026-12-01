package com.jacob.chordfiddle

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.concurrent.Executors
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val worker = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialUri: Uri? = try {
            if (intent?.action == Intent.ACTION_VIEW) intent.data else null
        } catch (e: Exception) {
            null
        }
        setContent {
            // Theme is applied inside ChordFiddleApp so the Settings tab can
            // change it live (it owns the themeSetting state).
            ChordFiddleApp(initialUri = initialUri)
        }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun displayNameFor(uri: Uri): String {
        return try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) ?: uri.lastPathSegment ?: "audio file"
                else uri.lastPathSegment ?: "audio file"
            } ?: uri.lastPathSegment ?: "audio file"
        } catch (e: Exception) {
            uri.lastPathSegment ?: "audio file"
        }
    }

    @Composable
    private fun ChordFiddleApp(initialUri: Uri?) {
        val context: Context = this
        val prefs = remember { getSharedPreferences("chordfiddle_prefs", Context.MODE_PRIVATE) }

        // Settings (persisted)
        var instrument by remember {
            mutableStateOf(
                try { Instrument.valueOf(prefs.getString("instrument", "GUITAR") ?: "GUITAR") }
                catch (e: Exception) { Instrument.GUITAR }
            )
        }
        var tuningIndex by remember { mutableIntStateOf(prefs.getInt("tuningIndex", 0)) }
        var leftHanded by remember { mutableStateOf(prefs.getBoolean("leftHanded", false)) }
        var themeSetting by remember { mutableStateOf(prefs.getString("theme", "System") ?: "System") }
        var checkedLessons by remember { mutableStateOf(prefs.getStringSet("checkedLessons", emptySet())?.toSet() ?: emptySet()) }

        fun saveSettings() {
            prefs.edit()
                .putString("instrument", instrument.name)
                .putInt("tuningIndex", tuningIndex)
                .putBoolean("leftHanded", leftHanded)
                .putString("theme", themeSetting)
                .putStringSet("checkedLessons", checkedLessons)
                .apply()
        }

        // Song / playback state
        var fileName by remember { mutableStateOf<String?>(null) }
        var status by remember { mutableStateOf("Load an MP3 to detect its chords — or try a demo song.") }
        var analyzing by remember { mutableStateOf(false) }
        var segments by remember { mutableStateOf<List<ChordSegment>>(emptyList()) }
        var isPlaying by remember { mutableStateOf(false) }
        var positionMs by remember { mutableLongStateOf(0L) }
        var durationMs by remember { mutableLongStateOf(0L) }
        var speed by remember { mutableFloatStateOf(1.0f) }
        var loopEnabled by remember { mutableStateOf(false) }
        var loopStartMs by remember { mutableLongStateOf(-1L) }
        var loopEndMs by remember { mutableLongStateOf(-1L) }
        var capo by remember { mutableIntStateOf(0) }
        var transpose by remember { mutableIntStateOf(0) }
        var keyLabel by remember { mutableStateOf("Unknown") }
        var bpm by remember { mutableStateOf(0.0) }
        var currentUri by remember { mutableStateOf<Uri?>(null) }
        var currentFile by remember { mutableStateOf<java.io.File?>(null) }
        var currentIsDemo by remember { mutableStateOf(false) }
        var currentDemo by remember { mutableStateOf<DemoSongs.DemoSong?>(null) }
        var currentSongId by remember { mutableStateOf<String?>(null) }

        // Demo playback state
        var demoPlayer by remember { mutableStateOf<ChordSynth.ProgressionPlayer?>(null) }
        var demoElapsedMs by remember { mutableLongStateOf(0L) }
        var demoStartWall by remember { mutableLongStateOf(0L) }

        // Learn-tab progression player
        var learnPlayer by remember { mutableStateOf<ChordSynth.ProgressionPlayer?>(null) }
        var learnPlaying by remember { mutableStateOf(false) }
        var learnChord by remember { mutableStateOf<String?>(null) }

        // Library
        var librarySongs by remember { mutableStateOf(SongLibrary.load(context)) }
        fun refreshLibrary() {
            librarySongs = SongLibrary.load(context)
        }

        // Mic permission
        var micGranted by remember {
            mutableStateOf(
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            )
        }
        val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            micGranted = granted
        }

        // Player controller (callbacks write to the Compose state above)
        val player = remember {
            PlayerController(
                onPosition = { pos -> positionMs = pos },
                onPlaying = { playing -> isPlaying = playing },
                onDuration = { dur -> durationMs = dur },
                onCompletion = { isPlaying = false }
            )
        }
        DisposableEffect(player) {
            onDispose { player.release() }
        }

        fun stopDemo() {
            demoPlayer?.stop()
            demoPlayer = null
            learnPlayer?.stop()
            learnPlayer = null
            learnPlaying = false
            learnChord = null
        }

        fun stopAllPlayback() {
            player.pause()
            stopDemo()
            isPlaying = false
        }

        // Demo position polling
        LaunchedEffect(isPlaying, currentIsDemo) {
            if (isPlaying && currentIsDemo) {
                while (isPlaying) {
                    val elapsed = demoElapsedMs + (System.currentTimeMillis() - demoStartWall)
                    positionMs = elapsed.coerceAtMost(durationMs)
                    if (elapsed >= durationMs) {
                        isPlaying = false
                        demoElapsedMs = durationMs
                        demoPlayer?.stop()
                        demoPlayer = null
                        break
                    }
                    delay(200)
                }
            }
        }

        fun startDemoFrom(startMs: Long) {
            val demo = currentDemo ?: return
            stopDemo()
            player.pause()
            demoElapsedMs = startMs
            demoStartWall = System.currentTimeMillis()
            // Find the chord index to start from.
            val startSec = startMs / 1000.0
            val idx = segments.indexOfFirst { startSec >= it.startSec && startSec < it.endSec }
            val startIndex = if (idx >= 0) idx else 0
            val remaining = demo.chords.drop(startIndex.coerceAtLeast(0))
            if (remaining.isEmpty()) {
                isPlaying = false
                return
            }
            isPlaying = true
            demoPlayer = ChordSynth.playProgression(
                chords = remaining,
                bpm = demo.bpm,
                beatsPerChord = demo.beatsPerChord,
                onChord = { _, _ -> }
            )
        }

        fun loadDemo(demo: DemoSongs.DemoSong) {
            stopAllPlayback()
            currentIsDemo = true
            currentDemo = demo
            currentUri = null
            currentFile = null
            currentSongId = null
            fileName = "${demo.title} (demo)"
            segments = demo.toSegments()
            durationMs = (demo.durationSec() * 1000).toLong()
            keyLabel = demo.key
            bpm = demo.bpm.toDouble()
            capo = 0
            transpose = 0
            positionMs = 0
            demoElapsedMs = 0
            status = "Demo: ${demo.description} Press Play to hear it with chords."
            startDemoFrom(0)
        }

        fun loadUri(uri: Uri) {
            val name = displayNameFor(uri)
            stopAllPlayback()
            currentIsDemo = false
            currentDemo = null
            currentUri = uri
            currentFile = null
            currentSongId = null
            fileName = name
            status = "Decoding…"
            analyzing = true
            segments = emptyList()
            positionMs = 0
            durationMs = 0
            isPlaying = false
            worker.execute {
                try {
                    runOnUiThread { status = "Decoding audio…" }
                    val decoded = AudioDecoder.decode(context, uri)
                    runOnUiThread { status = "Detecting chords, key and tempo…" }
                    val result = ChordDetector.analyzeDetailed(decoded.pcm, decoded.sampleRate)
                    player.load(context, uri)
                    runOnUiThread {
                        segments = result.segments
                        keyLabel = result.key
                        bpm = result.bpm
                        durationMs = (decoded.durationSec * 1000).toLong()
                        analyzing = false
                        val chordCount = result.segments.count { it.chord != "-" }
                        status = "Found $chordCount chord segments in ${ChordDetector.formatTime(decoded.durationSec)} " +
                            "(key ${result.key}, ${ChordDetector.formatBpm(result.bpm)} BPM). " +
                            "First-draft analysis — busy mixes may be off. Tap Edit to fix any chord."
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        analyzing = false
                        status = "Could not analyze this file: ${e.message}"
                    }
                }
            }
        }

        fun loadFile(file: java.io.File, displayName: String) {
            stopAllPlayback()
            currentIsDemo = false
            currentDemo = null
            currentUri = null
            currentFile = file
            currentSongId = null
            fileName = displayName
            status = "Decoding…"
            analyzing = true
            segments = emptyList()
            positionMs = 0
            durationMs = 0
            isPlaying = false
            worker.execute {
                try {
                    runOnUiThread { status = "Decoding audio…" }
                    val decoded = AudioDecoder.decode(context, Uri.fromFile(file))
                    runOnUiThread { status = "Detecting chords, key and tempo…" }
                    val result = ChordDetector.analyzeDetailed(decoded.pcm, decoded.sampleRate)
                    player.loadFile(file)
                    runOnUiThread {
                        segments = result.segments
                        keyLabel = result.key
                        bpm = result.bpm
                        durationMs = (decoded.durationSec * 1000).toLong()
                        analyzing = false
                        val chordCount = result.segments.count { it.chord != "-" }
                        status = "Found $chordCount chord segments in ${ChordDetector.formatTime(decoded.durationSec)} " +
                            "(key ${result.key}, ${ChordDetector.formatBpm(result.bpm)} BPM)."
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        analyzing = false
                        status = "Could not analyze this file: ${e.message}"
                    }
                }
            }
        }

        fun loadLibrarySong(song: SavedSong) {
            if (song.isDemo) {
                // Rebuild a demo from its saved segments.
                val demo = DemoSongs.DemoSong(
                    title = song.title,
                    description = "Saved demo",
                    chords = song.segments.map { it.chord },
                    bpm = if (song.bpm > 0) song.bpm.toInt() else 100,
                    beatsPerChord = 4,
                    key = song.key
                )
                loadDemo(demo)
                currentSongId = song.id
                SongLibrary.touchPlayed(context, song.id)
                refreshLibrary()
                return
            }
            val file = song.file(context)
            if (!file.exists()) {
                status = "Audio file for \"${song.title}\" is missing. Try re-importing it."
                return
            }
            stopAllPlayback()
            currentIsDemo = false
            currentDemo = null
            currentUri = null
            currentFile = file
            currentSongId = song.id
            fileName = song.title
            segments = song.segments
            durationMs = (song.durationSec * 1000).toLong()
            keyLabel = song.key
            bpm = song.bpm
            capo = song.capo
            positionMs = 0
            player.loadFile(file)
            status = "Loaded \"${song.title}\" from your Library."
            SongLibrary.touchPlayed(context, song.id)
            refreshLibrary()
        }

        fun saveToLibrary() {
            if (segments.isEmpty()) {
                status = "Nothing to save yet — load a song first."
                return
            }
            // If this song is already in the library, update it instead of duplicating.
            val existingId = currentSongId
            if (existingId != null) {
                val existing = SongLibrary.load(context).firstOrNull { it.id == existingId }
                if (existing != null) {
                    SongLibrary.updateSong(
                        context,
                        existing.copy(segments = segments, key = keyLabel, bpm = bpm, capo = capo)
                    )
                    refreshLibrary()
                    status = "Updated \"${existing.title}\" in your Library."
                    return
                }
            }
            worker.execute {
                try {
                    val (title, artist) = SongLibrary.titleFromFileName(fileName ?: "song")
                    val saved = when {
                        currentIsDemo -> {
                            val demo = currentDemo
                            SongLibrary.addSong(
                                context = context,
                                title = demo?.title ?: title,
                                artist = "Demo song",
                                fileName = "",
                                durationSec = durationMs / 1000.0,
                                bpm = bpm,
                                key = keyLabel,
                                capo = capo,
                                segments = segments,
                                isDemo = true
                            )
                        }
                        currentFile != null -> {
                            // Already an internal file (download or library) — reference it directly.
                            val internal = SongLibrary.copyFileToInternal(context, currentFile!!, fileName ?: "song.mp3")
                            SongLibrary.addSong(
                                context = context,
                                title = title,
                                artist = artist,
                                fileName = internal.name,
                                durationSec = durationMs / 1000.0,
                                bpm = bpm,
                                key = keyLabel,
                                capo = capo,
                                segments = segments
                            )
                        }
                        currentUri != null -> {
                            val internal = SongLibrary.copyUriToInternal(context, currentUri!!, fileName ?: "song.mp3")
                            SongLibrary.addSong(
                                context = context,
                                title = title,
                                artist = artist,
                                fileName = internal.name,
                                durationSec = durationMs / 1000.0,
                                bpm = bpm,
                                key = keyLabel,
                                capo = capo,
                                segments = segments
                            )
                        }
                        else -> null
                    }
                    runOnUiThread {
                        if (saved != null) {
                            currentSongId = saved.id
                            refreshLibrary()
                            status = "Saved \"${saved.title}\" to your Library."
                        } else {
                            status = "Could not save — no audio source found."
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread { status = "Could not save to Library: ${e.message}" }
                }
            }
        }

        fun togglePlay() {
            if (currentIsDemo) {
                if (isPlaying) {
                    demoElapsedMs = positionMs
                    demoPlayer?.stop()
                    demoPlayer = null
                    isPlaying = false
                } else {
                    // If the demo had finished, restart from the top.
                    if (positionMs >= durationMs) {
                        positionMs = 0
                        demoElapsedMs = 0
                    }
                    startDemoFrom(positionMs)
                }
            } else {
                player.togglePlay()
            }
        }

        fun seekTo(ms: Long) {
            if (currentIsDemo) {
                val clamped = ms.coerceIn(0, durationMs)
                positionMs = clamped
                demoElapsedMs = clamped
                if (isPlaying) startDemoFrom(clamped)
            } else {
                player.seekTo(ms)
            }
        }

        // File pickers
        val singlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) loadUri(uri)
        }
        val multiplePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) {
                status = "Importing ${uris.size} file(s) to your Library…"
                analyzing = true
                worker.execute {
                    var savedCount = 0
                    for (uri in uris) {
                        try {
                            val name = displayNameFor(uri)
                            val decoded = AudioDecoder.decode(context, uri)
                            val result = ChordDetector.analyzeDetailed(decoded.pcm, decoded.sampleRate)
                            val internal = SongLibrary.copyUriToInternal(context, uri, name)
                            val (title, artist) = SongLibrary.titleFromFileName(name)
                            SongLibrary.addSong(
                                context = context,
                                title = title,
                                artist = artist,
                                fileName = internal.name,
                                durationSec = decoded.durationSec,
                                bpm = result.bpm,
                                key = result.key,
                                capo = 0,
                                segments = result.segments
                            )
                            savedCount++
                        } catch (e: Exception) {
                            // Skip unreadable files, keep going.
                        }
                    }
                    runOnUiThread {
                        analyzing = false
                        refreshLibrary()
                        status = "Imported $savedCount file(s) to your Library. Open one from the Library tab to play it."
                    }
                }
                // Also load the first file into the player.
                loadUri(uris.first())
            }
        }
        val chartFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                worker.execute {
                    try {
                        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
                        val imported = ChartIO.importText(text)
                        runOnUiThread {
                            if (imported.isNotEmpty()) {
                                segments = imported
                                durationMs = (imported.last().endSec * 1000).toLong()
                                status = "Imported ${imported.size} chords from chart file."
                            } else {
                                status = "No chords found in that file. Expected lines like \"0.0s C\"."
                            }
                        }
                    } catch (e: Exception) {
                        runOnUiThread { status = "Could not read chart file: ${e.message}" }
                    }
                }
            }
        }
        var exportText by remember { mutableStateOf<String?>(null) }
        val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            val text = exportText
            if (uri != null && text != null) {
                worker.execute {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            output.write(text.toByteArray(Charsets.UTF_8))
                        }
                        runOnUiThread { status = "Chart exported." }
                    } catch (e: Exception) {
                        runOnUiThread { status = "Could not export chart: ${e.message}" }
                    }
                }
            }
            exportText = null
        }
        fun exportCurrentChart() {
            val title = fileName ?: "Chord chart"
            exportText = ChartIO.exportText(title, keyLabel, bpm, capo, segments)
            exportLauncher.launch("${title.replace(Regex("[^A-Za-z0-9]+"), "-")}-chords.txt")
        }
        fun exportLibrarySong(song: SavedSong) {
            exportText = ChartIO.exportText(song)
            exportLauncher.launch("${song.title.replace(Regex("[^A-Za-z0-9]+"), "-")}-chords.txt")
        }

        fun downloadFromUrl(url: String) {
            val trimmed = url.trim()
            if (trimmed.isBlank()) return
            status = "Downloading…"
            analyzing = true
            worker.execute {
                try {
                    val downloaded = Downloader.downloadToInternal(context, trimmed) { _, _ -> }
                    runOnUiThread { status = "Downloaded ${downloaded.name} — analyzing…" }
                    loadFile(downloaded, downloaded.name)
                } catch (e: Exception) {
                    runOnUiThread {
                        analyzing = false
                        status = "Download failed: ${e.message}"
                    }
                }
            }
        }

        // Handle "open with Chord Fiddle" intents.
        LaunchedEffect(initialUri) {
            if (initialUri != null) loadUri(initialUri)
        }

        var tab by remember { mutableStateOf("Play") }
        val tabs = listOf("Play", "Library", "Learn", "Practice", "Tools")
        val scroll = rememberScrollState()

        val tunings = when (instrument) {
            Instrument.GUITAR -> ChordShapes.GUITAR_TUNINGS
            Instrument.UKULELE -> ChordShapes.UKULELE_TUNINGS
            Instrument.MANDOLIN -> ChordShapes.MANDOLIN_TUNINGS
            Instrument.FIDDLE -> ChordShapes.FIDDLE_TUNINGS
        }
        val currentTuning = tunings.getOrNull(tuningIndex)

        val useDark = when (themeSetting) {
            "Dark" -> true
            "Light" -> false
            else -> isSystemInDarkTheme()
        }
        MaterialTheme(colorScheme = if (useDark) darkColorScheme() else lightColorScheme()) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    for (name in tabs) {
                        NavigationBarItem(
                            selected = tab == name,
                            onClick = { tab = name },
                            label = { Text(name) }
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(padding)
                    .padding(16.dp)
            ) {
                Text("Chord Fiddle", fontSize = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text("MP3 in — chords out, for guitar, fiddle, ukulele and mandolin.", fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))

                when (tab) {
                    "Play" -> PlayTab(
                        fileName = fileName,
                        leftHanded = leftHanded,
                        status = status,
                        analyzing = analyzing,
                        segments = segments,
                        instrument = instrument,
                        onInstrumentChange = { instrument = it; tuningIndex = 0; saveSettings() },
                        tuning = currentTuning,
                        capo = capo,
                        onCapoChange = { capo = it },
                        transpose = transpose,
                        onTransposeChange = { transpose = it },
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        speed = speed,
                        onSpeedChange = { speed = it; player.setSpeed(it) },
                        loopEnabled = loopEnabled,
                        loopStartMs = loopStartMs,
                        loopEndMs = loopEndMs,
                        onLoopChange = { enabled, startMs, endMs ->
                            loopEnabled = enabled
                            loopStartMs = startMs
                            loopEndMs = endMs
                            player.setLoop(enabled, startMs, endMs)
                        },
                        keyLabel = keyLabel,
                        bpm = bpm,
                        onLoadClick = { singlePicker.launch(arrayOf("audio/*")) },
                        onLoadMultipleClick = { multiplePicker.launch(arrayOf("audio/*")) },
                        onDownloadClick = { downloadFromUrl(it) },
                        onDemoClick = { loadDemo(it) },
                        onTogglePlay = { togglePlay() },
                        onSeek = { seekTo(it) },
                        onSaveToLibrary = { saveToLibrary() },
                        onExportClick = { exportCurrentChart() },
                        onEditChord = { index, newChord ->
                            val updated = segments.toMutableList()
                            if (index in updated.indices) {
                                // The Play tab shows chords transposed for display;
                                // store the raw (untransposed) name.
                                val typed = newChord.ifBlank { "-" }
                                val rawChord = if (typed == "-" || transpose == 0) typed
                                    else MusicTheory.transposeChord(typed, -transpose)
                                updated[index] = updated[index].copy(chord = rawChord, confidence = 1.0)
                                segments = updated
                                status = "Fixed chord at ${"%.1f".format(updated[index].startSec)}s to ${typed}. Save to Library to keep it."
                            }
                        },
                        onHearChord = { ChordSynth.playChord(it, 1.5, strum = true) }
                    )

                    "Library" -> LibraryTab(
                        songs = librarySongs,
                        onPlaySong = { song ->
                            loadLibrarySong(song)
                            tab = "Play"
                        },
                        onDelete = { song ->
                            SongLibrary.deleteSong(context, song)
                            refreshLibrary()
                        },
                        onToggleFavorite = { song ->
                            SongLibrary.updateSong(context, song.copy(favorite = !song.favorite))
                            refreshLibrary()
                        },
                        onRename = { song, newTitle ->
                            SongLibrary.updateSong(context, song.copy(title = newTitle))
                            refreshLibrary()
                        },
                        onExport = { exportLibrarySong(it) },
                        onLoadClick = { singlePicker.launch(arrayOf("audio/*")) },
                        onDemoClick = { loadDemo(it); tab = "Play" }
                    )

                    "Learn" -> LearnTab(
                        instrument = instrument,
                        leftHanded = leftHanded,
                        onHearChord = { ChordSynth.playChord(it, 1.5, strum = true) },
                        onPlayProgression = { chords, progBpm, beats ->
                            learnPlayer?.stop()
                            learnPlaying = true
                            learnPlayer = ChordSynth.playProgression(chords, progBpm, beats) { _, chord ->
                                learnChord = chord
                            }
                        },
                        onStopProgression = {
                            learnPlayer?.stop()
                            learnPlayer = null
                            learnPlaying = false
                            learnChord = null
                        },
                        progressionPlaying = learnPlaying,
                        progressionChord = learnChord,
                        checkedLessons = checkedLessons,
                        onToggleLessonStep = { lessonId, stepIndex ->
                            val key = "$lessonId-$stepIndex"
                            checkedLessons = if (checkedLessons.contains(key)) checkedLessons - key else checkedLessons + key
                            saveSettings()
                        }
                    )

                    "Practice" -> PracticeTab(
                        instrument = instrument,
                        leftHanded = leftHanded,
                        onHearChord = { ChordSynth.playChord(it, 1.5, strum = true) },
                        hasSong = segments.isNotEmpty(),
                        speed = speed,
                        onSpeedChange = { speed = it; player.setSpeed(it) },
                        onGoToPlay = { tab = "Play" }
                    )

                    "Tools" -> ToolsTab(
                        instrument = instrument,
                        leftHanded = leftHanded,
                        onInstrumentChange = { instrument = it; tuningIndex = 0; saveSettings() },
                        tuningIndex = tuningIndex,
                        onTuningChange = { tuningIndex = it; saveSettings() },
                        onLeftHandedChange = { leftHanded = it; saveSettings() },
                        darkTheme = themeSetting,
                        onDarkThemeChange = { themeSetting = it; saveSettings() },
                        micPermissionGranted = micGranted,
                        onRequestMicPermission = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        hasSong = segments.isNotEmpty(),
                        segments = segments,
                        onTransposeAll = { delta ->
                            segments = segments.map { it.copy(chord = MusicTheory.transposeChord(it.chord, delta)) }
                            status = "Transposed all chords by ${if (delta > 0) "+" else ""}$delta semitone(s)."
                        },
                        onImportChartText = { text ->
                            val imported = ChartIO.importText(text)
                            if (imported.isNotEmpty()) {
                                segments = imported
                                durationMs = (imported.last().endSec * 1000).toLong()
                                status = "Imported ${imported.size} chords from text."
                            } else {
                                status = "No chords found. Expected lines like \"0.0s C\"."
                            }
                        },
                        onExportChart = { exportCurrentChart() },
                        onImportChartFile = { chartFilePicker.launch(arrayOf("text/*", "application/json", "*/*")) },
                        onClearLibrary = {
                            for (song in librarySongs) {
                                if (!song.isDemo && song.fileName.isNotBlank()) {
                                    try { song.file(context).delete() } catch (e: Exception) { }
                                }
                            }
                            SongLibrary.save(context, emptyList())
                            refreshLibrary()
                        }
                    )
                }
            }
        }
        }
    }
}
