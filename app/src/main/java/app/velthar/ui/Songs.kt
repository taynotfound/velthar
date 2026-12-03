package app.velthar.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.velthar.AppViewModel
import app.velthar.ai.Chiptune
import app.velthar.ai.SongPlayer
import app.velthar.data.Character
import app.velthar.data.Song
import app.velthar.data.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun clock(ms: Long) = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)

/** A song in the chat: title, play/pause, a progress bar you can drag, and the lyrics. */
@Composable
fun SongCard(song: Song, modifier: Modifier = Modifier, compact: Boolean = false, actions: (@Composable RowScope.() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val mine = SongPlayer.playing == song.id
    val playing = mine && !SongPlayer.paused
    val total = if (mine && SongPlayer.durationMs > 0) SongPlayer.durationMs else Chiptune.durationMs(song)
    Card(modifier.widthIn(max = 300.dp).fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = if (mine) cs.tertiaryContainer else cs.surfaceContainerHighest)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledIconButton({ SongPlayer.toggle(song) }) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) tr("Pause", "Pause") else tr("Abspielen", "Play"))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("🎵 " + song.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOf(song.byName.substringBefore(' '), Chiptune.moodOf(song).let { tr(it.de, it.en) }, clock(total)).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
                if (mine) IconButton({ SongPlayer.stop() }) { Icon(Icons.Default.Stop, tr("Stopp", "Stop")) }
                actions?.invoke(this)
            }
            if (mine) {
                Slider(SongPlayer.positionMs.toFloat().coerceIn(0f, total.toFloat()), { SongPlayer.seek(it.toLong()) }, valueRange = 0f..total.toFloat().coerceAtLeast(1f))
                Text("${clock(SongPlayer.positionMs)} / ${clock(total)}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
            if (!compact && song.lyrics.isNotBlank()) Text(song.lyrics, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic,
                color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

private fun safeName(s: Song) = s.title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifBlank { "lied" }

/** Shares a song as a WAV file (messengers, Drive, …). */
private suspend fun shareSong(ctx: android.content.Context, song: Song) {
    val f = withContext(Dispatchers.Default) {
        File(ctx.cacheDir, "songs").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            .resolve(safeName(song) + ".wav").apply { writeBytes(Chiptune.wav(SongPlayer.pcm(song))) }
    }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.updates", f)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("audio/wav").putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, song.title).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), song.title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** ⋮ → "Junas Lieder": every song a musician wrote for you – play, save, share, delete, or ask for a new one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongsSheet(vm: AppViewModel, c: Character, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val songs = vm.songsBy(c.id).reversed()
    var saving by remember { mutableStateOf<Song?>(null) }
    var deleting by remember { mutableStateOf<Song?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        val s = saving ?: return@rememberLauncherForActivityResult
        saving = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(Chiptune.wav(SongPlayer.pcm(s))) } != null }.getOrDefault(false) }
            vm.celebrate(if (ok) "💾" else "⚠️", if (ok) tr("„${s.title}“ gespeichert", "Saved \"${s.title}\"") else tr("Speichern fehlgeschlagen", "Couldn't save"))
        }
    }
    deleting?.let { s ->
        AlertDialog({ deleting = null }, confirmButton = { TextButton({ vm.deleteSong(s.id); deleting = null }) { Text(tr("Löschen", "Delete")) } },
            dismissButton = { TextButton({ deleting = null }) { Text(tr("Abbrechen", "Cancel")) } },
            title = { Text(tr("„${s.title}“ löschen?", "Delete \"${s.title}\"?")) })
    }
    ModalBottomSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text(tr("${c.name.substringBefore(' ')}s Lieder", "${c.name.substringBefore(' ')}'s songs"), style = MaterialTheme.typography.titleLarge)
            Text(tr("Lieder, die ${c.name.substringBefore(' ')} für dich geschrieben hat – im 8-Bit-Klang.", "Songs ${c.name.substringBefore(' ')} wrote for you – in 8-bit."),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp))
            Button({ onDismiss(); vm.requestSong(c.id) }, enabled = !vm.isWaiting(c.id), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.MusicNote, null); Spacer(Modifier.width(8.dp)); Text(tr("Neues Lied wünschen", "Ask for a new song"))
            }
            if (songs.isEmpty()) Text(tr("Noch keine Lieder. Bitte ${c.name.substringBefore(' ')} um eins – oder wartet auf einen besonderen Moment.",
                "No songs yet. Ask ${c.name.substringBefore(' ')} for one – or wait for a special moment."),
                fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
            LazyColumn(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(songs, key = { it.id }) { s ->
                    var more by remember { mutableStateOf(false) }
                    SongCard(s, compact = true) {
                        Box {
                            IconButton({ more = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
                            DropdownMenu(more, { more = false }) {
                                DropdownMenuItem({ Text(tr("Herunterladen (.wav)", "Download (.wav)")) }, { more = false; saving = s; save.launch(safeName(s) + ".wav") },
                                    leadingIcon = { Icon(Icons.Default.Download, null) })
                                DropdownMenuItem({ Text(tr("Teilen", "Share")) }, { more = false; scope.launch { runCatching { shareSong(ctx, s) } } },
                                    leadingIcon = { Icon(Icons.Default.Share, null) })
                                DropdownMenuItem({ Text(tr("Löschen", "Delete")) }, { more = false; deleting = s },
                                    leadingIcon = { Icon(Icons.Default.Delete, null) })
                            }
                        }
                    }
                }
            }
        }
    }
}
