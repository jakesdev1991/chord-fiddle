package com.jacob.chordfiddle

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Saved-song library: copies imported audio into internal storage so songs
 * survive reboots and permission changes, and persists chord charts as JSON.
 *
 * Uses only org.json (built into Android) — no extra dependencies.
 */
data class SavedSong(
    val id: String,
    val title: String,
    val artist: String,
    val fileName: String,          // file inside filesDir/songs/, "" for demo songs
    val durationSec: Double,
    val bpm: Double,
    val key: String,
    val capo: Int,
    val favorite: Boolean,
    val notes: String,
    val createdAt: Long,
    val lastPlayedAt: Long,
    val segments: List<ChordSegment>,
    val isDemo: Boolean = false
) {
    fun file(context: Context): File = File(File(context.filesDir, "songs"), fileName)
}

object SongLibrary {

    private const val LIBRARY_FILE = "library.json"
    private const val SONGS_DIR = "songs"

    fun songsDir(context: Context): File {
        val dir = File(context.filesDir, SONGS_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun load(context: Context): List<SavedSong> {
        val file = File(context.filesDir, LIBRARY_FILE)
        if (!file.exists()) return emptyList()
        return try {
            val text = file.readText()
            if (text.isBlank()) return emptyList()
            val arr = JSONArray(text)
            val out = ArrayList<SavedSong>()
            for (i in 0 until arr.length()) {
                out.add(songFromJson(arr.getJSONObject(i)))
            }
            out.sortedByDescending { it.lastPlayedAt }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, songs: List<SavedSong>) {
        val arr = JSONArray()
        for (song in songs) arr.put(songToJson(song))
        File(context.filesDir, LIBRARY_FILE).writeText(arr.toString())
    }

    /** Copy an audio Uri into internal storage and return the new file. */
    fun copyUriToInternal(context: Context, uri: Uri, displayName: String): File {
        val safeName = sanitizeFileName(displayName).ifBlank { "song.mp3" }
        val uniqueName = "${UUID.randomUUID().toString().take(8)}_$safeName"
        val dest = File(songsDir(context), uniqueName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Could not read this file")
        return dest
    }

    /** Copy an existing file (e.g. a download) into the songs dir. */
    fun copyFileToInternal(context: Context, source: File, displayName: String): File {
        val safeName = sanitizeFileName(displayName).ifBlank { source.name }
        val uniqueName = "${UUID.randomUUID().toString().take(8)}_$safeName"
        val dest = File(songsDir(context), uniqueName)
        source.copyTo(dest, overwrite = false)
        return dest
    }

    fun addSong(
        context: Context,
        title: String,
        artist: String,
        fileName: String,
        durationSec: Double,
        bpm: Double,
        key: String,
        capo: Int,
        segments: List<ChordSegment>,
        isDemo: Boolean = false
    ): SavedSong {
        val now = System.currentTimeMillis()
        val song = SavedSong(
            id = UUID.randomUUID().toString(),
            title = title.ifBlank { "Untitled song" },
            artist = artist,
            fileName = fileName,
            durationSec = durationSec,
            bpm = bpm,
            key = key,
            capo = capo,
            favorite = false,
            notes = "",
            createdAt = now,
            lastPlayedAt = now,
            segments = segments,
            isDemo = isDemo
        )
        val songs = load(context).toMutableList()
        songs.add(0, song)
        save(context, songs)
        return song
    }

    fun updateSong(context: Context, updated: SavedSong) {
        val songs = load(context).map { if (it.id == updated.id) updated else it }
        save(context, songs)
    }

    fun deleteSong(context: Context, song: SavedSong) {
        if (song.fileName.isNotBlank() && !song.isDemo) {
            try { song.file(context).delete() } catch (e: Exception) { /* best effort */ }
        }
        save(context, load(context).filterNot { it.id == song.id })
    }

    fun touchPlayed(context: Context, id: String) {
        val songs = load(context).map {
            if (it.id == id) it.copy(lastPlayedAt = System.currentTimeMillis()) else it
        }
        save(context, songs)
    }

    fun sanitizeFileName(name: String): String {
        val base = name.substringAfterLast('/').substringAfterLast('\\').trim()
        return base.replace(Regex("[^A-Za-z0-9._\\- ]"), "_").take(120)
    }

    /** Guess a display title from a file name: "Artist - Title.mp3" -> ("Title", "Artist"). */
    fun titleFromFileName(fileName: String): Pair<String, String> {
        val noExt = fileName.substringBeforeLast('.')
        val parts = noExt.split(" - ", " – ", limit = 2)
        return if (parts.size == 2) parts[1].trim() to parts[0].trim()
        else noExt.trim() to ""
    }

    private fun songToJson(song: SavedSong): JSONObject {
        val segs = JSONArray()
        for (seg in song.segments) {
            segs.put(JSONObject().apply {
                put("start", seg.startSec)
                put("end", seg.endSec)
                put("chord", seg.chord)
                put("conf", seg.confidence)
            })
        }
        return JSONObject().apply {
            put("id", song.id)
            put("title", song.title)
            put("artist", song.artist)
            put("file", song.fileName)
            put("duration", song.durationSec)
            put("bpm", song.bpm)
            put("key", song.key)
            put("capo", song.capo)
            put("fav", song.favorite)
            put("notes", song.notes)
            put("created", song.createdAt)
            put("played", song.lastPlayedAt)
            put("demo", song.isDemo)
            put("segments", segs)
        }
    }

    private fun songFromJson(obj: JSONObject): SavedSong {
        val segs = ArrayList<ChordSegment>()
        val arr = obj.optJSONArray("segments")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                segs.add(
                    ChordSegment(
                        startSec = s.optDouble("start", 0.0),
                        endSec = s.optDouble("end", 0.0),
                        chord = s.optString("chord", "-"),
                        confidence = s.optDouble("conf", 0.0)
                    )
                )
            }
        }
        return SavedSong(
            id = obj.optString("id", UUID.randomUUID().toString()),
            title = obj.optString("title", "Untitled song"),
            artist = obj.optString("artist", ""),
            fileName = obj.optString("file", ""),
            durationSec = obj.optDouble("duration", 0.0),
            bpm = obj.optDouble("bpm", 0.0),
            key = obj.optString("key", "Unknown"),
            capo = obj.optInt("capo", 0),
            favorite = obj.optBoolean("fav", false),
            notes = obj.optString("notes", ""),
            createdAt = obj.optLong("created", System.currentTimeMillis()),
            lastPlayedAt = obj.optLong("played", System.currentTimeMillis()),
            segments = segs,
            isDemo = obj.optBoolean("demo", false)
        )
    }
}

/**
 * Chord-chart export / import.
 *
 * Text format (human-readable, easy to edit in any notes app):
 *
 *   Title: My Song
 *   Artist: Someone
 *   Key: C major
 *   BPM: 120
 *   Capo: 0
 *
 *   0.0s C
 *   2.0s G
 *   4.0s Am
 *   ...
 */
object ChartIO {

    fun exportText(song: SavedSong): String {
        val sb = StringBuilder()
        sb.appendLine("Title: ${song.title}")
        if (song.artist.isNotBlank()) sb.appendLine("Artist: ${song.artist}")
        sb.appendLine("Key: ${song.key}")
        sb.appendLine("BPM: ${ChordDetector.formatBpm(song.bpm)}")
        sb.appendLine("Capo: ${song.capo}")
        if (song.notes.isNotBlank()) sb.appendLine("Notes: ${song.notes}")
        sb.appendLine()
        sb.appendLine("Chords (time in seconds):")
        for (seg in song.segments) {
            sb.appendLine("${"%.1f".format(seg.startSec)}s ${seg.chord}")
        }
        sb.appendLine()
        sb.appendLine("Progression summary:")
        sb.appendLine(song.segments.map { it.chord }.distinct().joinToString("  "))
        return sb.toString()
    }

    fun exportText(title: String, key: String, bpm: Double, capo: Int, segments: List<ChordSegment>): String {
        val song = SavedSong(
            id = "", title = title, artist = "", fileName = "", durationSec = segments.lastOrNull()?.endSec ?: 0.0,
            bpm = bpm, key = key, capo = capo, favorite = false, notes = "",
            createdAt = 0, lastPlayedAt = 0, segments = segments
        )
        return exportText(song)
    }

    /** Parse an exported chart (or any "0.0s C" list) back into segments. */
    fun importText(text: String): List<ChordSegment> {
        val segments = ArrayList<ChordSegment>()
        val lineRegex = Regex("""^(\d+(?:\.\d+)?)\s*s?\s+(\S+)\s*$""")
        val times = ArrayList<Pair<Double, String>>()
        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            val match = lineRegex.matchEntire(line) ?: continue
            val time = match.groupValues[1].toDoubleOrNull() ?: continue
            val chord = match.groupValues[2]
            if (chord == "-") continue
            times.add(time to chord)
        }
        times.sortBy { it.first }
        for (i in times.indices) {
            val start = times[i].first
            val end = if (i + 1 < times.size) times[i + 1].first else start + 2.0
            segments.add(ChordSegment(start, end, times[i].second, 1.0))
        }
        return segments
    }

    /** Parse "C G Am F" style progression text into evenly spaced segments. */
    fun importProgressionText(text: String, secondsPerChord: Double = 2.0): List<ChordSegment> {
        val chords = text.trim().split(Regex("[\\s,]+")).filter { it.isNotBlank() && it != "-" }
        return chords.mapIndexed { index, chord ->
            ChordSegment(index * secondsPerChord, (index + 1) * secondsPerChord, chord, 1.0)
        }
    }

    /** Full JSON export (lossless, includes confidence + metadata). */
    fun exportJson(song: SavedSong): String {
        val segs = JSONArray()
        for (seg in song.segments) {
            segs.put(JSONObject().apply {
                put("start", seg.startSec)
                put("end", seg.endSec)
                put("chord", seg.chord)
                put("conf", seg.confidence)
            })
        }
        return JSONObject().apply {
            put("app", "ChordFiddle")
            put("version", 1)
            put("title", song.title)
            put("artist", song.artist)
            put("key", song.key)
            put("bpm", song.bpm)
            put("capo", song.capo)
            put("segments", segs)
        }.toString(2)
    }
}
