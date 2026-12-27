package app.velthar.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import app.velthar.AppViewModel
import app.velthar.ai.Chiptune
import app.velthar.ai.Notation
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
    var book by remember { mutableStateOf<Song?>(null) }
    // The Notenbuch opens over this sheet; its play button pauses the background music like the chat does.
    book?.let { s -> NotationBook(s) { book = null } }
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
                                DropdownMenuItem({ Text(tr("Notenbuch – Noten & Text", "Sheet music – notes & lyrics")) }, { more = false; book = s },
                                    leadingIcon = { Icon(Icons.Default.LibraryMusic, null) })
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

// ---------------------------------------------------------------- the Notenbuch

/**
 * The Notenbuch: a song written down. Chord over each bar, the lead line on a real five-line staff (drawn
 * from the same notes the 8-bit player uses), and the lyrics underneath – so a song can be read and played
 * by a person, not only listened to.
 */
@Composable
fun NotationBook(song: Song, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(10.dp), shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow) {
            NotationPage(song, onClose = onDismiss)
        }
    }
}

/** The page itself, without the dialog around it. */
@Composable
fun NotationPage(song: Song, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val plain = remember(song.id, song.seed) { Chiptune.normalize(song) }
    val mood = remember(song.id, song.seed) { Chiptune.moodOf(song) }
    val phrases = remember(song.id, song.seed) { Notation.phrases(song) }
    val playing = SongPlayer.playing == song.id && !SongPlayer.paused
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🎼 " + song.title, style = MaterialTheme.typography.headlineSmall, fontFamily = DisplayFont)
                Text(listOf(
                    song.byName.substringBefore(' '),
                    tr("Tonart", "Key") + " " + Notation.keyName(song),
                    "${plain.tempo} bpm",
                    tr(mood.de, mood.en),
                ).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            }
            FilledIconButton({ SongPlayer.toggle(song) }) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, tr("Abspielen", "Play"))
            }
            IconButton(onClose) { Icon(Icons.Default.Close, tr("Schließen", "Close")) }
        }
        Ornament(Modifier.padding(vertical = 10.dp), width = 90.dp)
        phrases.forEach { p ->
            val verse = p.part == Chiptune.Part.VERSE
            Text(tr(if (verse) "Strophe" else "Refrain", if (verse) "Verse" else "Chorus"),
                style = MaterialTheme.typography.titleSmall, color = cs.primary, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
            LeadSheet(p)
        }
        if (song.situation.isNotBlank()) Text(app.velthar.data.quoted(song.situation), style = MaterialTheme.typography.bodyMedium,
            fontStyle = FontStyle.Italic, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp))
        if (song.lyrics.isNotBlank()) {
            SectionTitle(tr("Text", "Lyrics"))
            Text(song.lyrics, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
        }
    }
}

/** One part of the song, four bars per line: the chords above, the notes on the staff below. */
@Composable
private fun LeadSheet(phrase: Notation.Phrase) {
    val cs = MaterialTheme.colorScheme
    val barsPerLine = 4
    phrase.chords.chunked(barsPerLine).forEachIndexed { line, chords ->
        val from = line * barsPerLine * 8
        val notes = phrase.notes.filter { it.at in from until from + barsPerLine * 8 }.map { it.copy(at = it.at - from) }
        Column(Modifier.padding(bottom = 6.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 14.dp)) {
                chords.forEach { c -> Text(c, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = cs.primary) }
            }
            StaffLine(notes, chords.size)
        }
    }
}

/**
 * Five lines, a treble staff from E4 (bottom line) to F5 (top line). Note heads sit on their line or in the
 * space between; sharps get a ♯, ledger lines appear above and below, stems point up below the middle line.
 * No music font needed – drawn from the pitch, so it always matches what the song plays.
 */
@Composable
private fun StaffLine(notes: List<Chiptune.Note>, bars: Int) {
    val cs = MaterialTheme.colorScheme
    val staffLine = cs.onSurfaceVariant.copy(alpha = 0.45f)
    val barLine = cs.onSurfaceVariant.copy(alpha = 0.22f)
    val ink = cs.onSurface
    val spacing = 8.dp
    Canvas(Modifier.fillMaxWidth().height(96.dp)) {
        val sp = spacing.toPx()
        val half = sp / 2
        val left = 14.dp.toPx()
        val right = size.width - 2.dp.toPx()
        val noteLeft = left + 26.dp.toPx()               // the clef gets its own gutter, the bars stay aligned
        val w = right - noteLeft
        val bottom = size.height - 26.dp.toPx()          // bottom line = E4
        val eighth = bars * 8
        for (i in 0 until 5) drawLine(staffLine, Offset(left, bottom - i * sp), Offset(right, bottom - i * sp), 1.dp.toPx())
        for (b in 0..bars) {
            val x = noteLeft + w * b / bars
            drawLine(if (b == 0 || b == bars) staffLine else barLine, Offset(x, bottom - 4 * sp), Offset(x, bottom), 1.dp.toPx())
        }
        drawContext.canvas.nativeCanvas.drawText("𝄞", left + 13.dp.toPx(), bottom + 11.dp.toPx(), android.graphics.Paint().apply {
            color = cs.onSurfaceVariant.toArgb(); textSize = 44.dp.toPx(); textAlign = android.graphics.Paint.Align.CENTER; isAntiAlias = true
        })
        val accidentals = android.graphics.Paint().apply {
            color = cs.onSurfaceVariant.toArgb(); textSize = 11.dp.toPx(); textAlign = android.graphics.Paint.Align.CENTER; isAntiAlias = true
        }
        notes.forEach { n ->
            val x = noteLeft + w * n.at.toFloat() / eighth + 6.dp.toPx()
            val step = Notation.diatonic(n.midi) - Notation.BOTTOM_LINE
            val y = bottom - step * half
            if (step < 0) for (s in -2 downTo step step -2)
                drawLine(staffLine, Offset(x - 7.dp.toPx(), bottom - s * half), Offset(x + 7.dp.toPx(), bottom - s * half), 1.dp.toPx())
            if (step > 8) for (s in 10..step step 2)
                drawLine(staffLine, Offset(x - 7.dp.toPx(), bottom - s * half), Offset(x + 7.dp.toPx(), bottom - s * half), 1.dp.toPx())
            if (Notation.isSharp(n.midi)) drawContext.canvas.nativeCanvas.drawText("♯", x - 11.dp.toPx(), y + 4.dp.toPx(), accidentals)
            val rx = 4.4.dp.toPx(); val ry = 3.1.dp.toPx()
            // Half and longer notes are hollow, quarters and eighths filled – like the written original.
            if (n.len >= 2) drawOval(ink, Offset(x - rx, y - ry), Size(rx * 2, ry * 2), style = Stroke(1.2.dp.toPx()))
            else drawOval(ink, Offset(x - rx, y - ry), Size(rx * 2, ry * 2))
            val up = step < 5                                   // above the middle line: stems point down
            val sx = if (up) x + rx - 1.dp.toPx() else x - rx + 1.dp.toPx()
            drawLine(ink, Offset(sx, y), Offset(sx, if (up) y - 3.1f * sp else y + 3.1f * sp), 1.2.dp.toPx())
        }
    }
}
