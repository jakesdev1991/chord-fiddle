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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
fun LibraryTab(
    songs: List<SavedSong>,
    onPlaySong: (SavedSong) -> Unit,
    onDelete: (SavedSong) -> Unit,
    onToggleFavorite: (SavedSong) -> Unit,
    onRename: (SavedSong, String) -> Unit,
    onExport: (SavedSong) -> Unit,
    onLoadClick: () -> Unit,
    onDemoClick: (DemoSongs.DemoSong) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var sortBy by remember { mutableStateOf("Recent") }
    var renamingId by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    val filtered = remember(songs, search, favoritesOnly, sortBy) {
        var list = songs.filter {
            (!favoritesOnly || it.favorite) &&
                (search.isBlank() || it.title.contains(search, ignoreCase = true) ||
                    it.artist.contains(search, ignoreCase = true) ||
                    it.segments.any { seg -> seg.chord.contains(search, ignoreCase = true) })
        }
        list = when (sortBy) {
            "Title" -> list.sortedBy { it.title.lowercase() }
            "Favorite" -> list.sortedWith(compareByDescending<SavedSong> { it.favorite }.thenByDescending { it.lastPlayedAt })
            else -> list.sortedByDescending { it.lastPlayedAt }
        }
        list
    }

    Column(Modifier.fillMaxWidth()) {
        Text("Library", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Your saved songs live here — even after you close the app.", fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search title, artist, or chord…") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Favorites") })
            Spacer(Modifier.weight(1f))
            Text("Sort:", fontSize = 13.sp)
            FilterChip(selected = sortBy == "Recent", onClick = { sortBy = "Recent" }, label = { Text("Recent") })
            FilterChip(selected = sortBy == "Title", onClick = { sortBy = "Title" }, label = { Text("Title") })
            FilterChip(selected = sortBy == "Favorite", onClick = { sortBy = "Favorite" }, label = { Text("Fav") })
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onLoadClick, modifier = Modifier.fillMaxWidth()) { Text("Import audio file") }
        Spacer(Modifier.height(6.dp))
        Text("Or try a demo:", fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (demo in DemoSongs.DEMOS.take(3)) {
                OutlinedButton(onClick = { onDemoClick(demo) }) { Text(demo.title) }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Nothing here yet", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Load an MP3 in the Play tab, then tap \"Save to Library\". " +
                            "You can also import audio files directly here. " +
                            "Saved songs keep their chord charts, key, tempo and capo.",
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            Text("${filtered.size} song(s)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (song in filtered) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(song.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    if (song.artist.isNotBlank()) Text(song.artist, fontSize = 13.sp)
                                    Text(
                                        "${ChordDetector.formatTime(song.durationSec)}  •  Key ${song.key}  •  ${ChordDetector.formatBpm(song.bpm)} BPM" +
                                            if (song.capo > 0) "  •  Capo ${song.capo}" else "",
                                        fontSize = 12.sp
                                    )
                                    val progression = song.segments.map { it.chord }.distinct().take(8).joinToString(" · ")
                                    if (progression.isNotBlank()) Text(progression, fontSize = 12.sp)
                                }
                                OutlinedButton(onClick = { onToggleFavorite(song) }) {
                                    Text(if (song.favorite) "★ Fav" else "☆ Fav")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onPlaySong(song) }) { Text("Play") }
                                OutlinedButton(onClick = { onExport(song) }) { Text("Export") }
                                OutlinedButton(onClick = {
                                    renamingId = song.id
                                    renameText = song.title
                                }) { Text("Rename") }
                                OutlinedButton(onClick = { onDelete(song) }) { Text("Delete") }
                            }
                            if (renamingId == song.id) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = renameText,
                                    onValueChange = { renameText = it },
                                    label = { Text("New title") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        onRename(song, renameText.trim())
                                        renamingId = null
                                    }) { Text("Save") }
                                    OutlinedButton(onClick = { renamingId = null }) { Text("Cancel") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
