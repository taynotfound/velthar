package app.velthar.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Reading

/** Lend a companion one of your own books, see how far they are, take it back. */
@Composable
internal fun LendSheet(vm: AppViewModel, c: Character, close: () -> Unit) = ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { LendBook(vm, c) }

@Composable
internal fun LendBook(vm: AppViewModel, c: Character) {
    val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val l = vm.lentTo(c.id); val name = shortName(c)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.lend(c.id, it) } }
    val choose = { pick.launch(arrayOf("application/epub+zip", "text/plain", "text/markdown", "application/pdf", "application/octet-stream")) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Text(if (l == null) tr("Leih $name ein Buch", "Lend $name a book") else tr("$name liest", "$name is reading"), style = type.headlineSmall)
        if (l == null) {
            Cover(tr("Dein Buch", "Your book"), "", 0f)
            Text(tr("$name liest es über die nächsten Tage und redet mit dir darüber, immer nur so weit, wie $name gekommen ist.", "$name reads it over the next days and talks with you about it, never further than $name has got."), style = type.bodyMedium, textAlign = TextAlign.Center)
        } else { val p = Reading.percent(l); val done = Reading.done(l)
            Cover(l.title, l.author, p / 100f)
            Text(if (done) tr("Ausgelesen. Frag, wie es war.", "Finished. Ask how it was.") else tr("Bei $p Prozent", "At $p per cent"), style = type.titleMedium, color = cs.primary)
            if (!done) LinearProgressIndicator({ p / 100f }, Modifier.fillMaxWidth(0.7f)) }
        if (vm.opening) CircularProgressIndicator(Modifier.size(32.dp))
        else if (l == null) Button(choose, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("Buch aussuchen", "Choose a book")) }
        else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            OutlinedButton({ vm.takeBackBook(c.id) }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Zurücknehmen", "Take back")) }
            FilledTonalButton(choose, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Ein anderes", "Another one")) } }
        Text(tr("EPUB ohne Kopierschutz oder Textdatei. Das Buch bleibt auf deinem Handy; redet ihr darüber, gehen ein paar kurze Stellen mit an die KI.", "EPUB without copy protection, or a text file. The book stays on your phone; when you talk about it, a few short passages go to the AI."), style = type.labelMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** A cloth-bound book with a ribbon that shows how far the reader has got. */
@Composable
private fun Cover(title: String, author: String, read: Float) { val seed = Math.floorMod(title.hashCode(), COLOURS.size); val c = COLOURS[seed]
    Box(Modifier.size(150.dp, 212.dp)) {
        Canvas(Modifier.matchParentSize()) { val w = size.width; val h = size.height; val r = androidx.compose.ui.geometry.CornerRadius(w * 0.03f)
            drawRoundRect(Color(0xFFE9DFC8), Offset(w * 0.05f, h * 0.02f), Size(w * 0.95f, h * 0.975f), r)
            for (i in 1..4) drawLine(Color(0x33000000), Offset(w * (0.965f + i * 0.007f), h * 0.03f), Offset(w * (0.965f + i * 0.007f), h * 0.985f), 1f)
            drawRoundRect(Brush.horizontalGradient(0f to c.copy(red = c.red * 0.55f, green = c.green * 0.55f, blue = c.blue * 0.55f), 0.09f to c, 0.12f to c.copy(red = c.red * 0.7f, green = c.green * 0.7f, blue = c.blue * 0.7f), 0.16f to c, 1f to c), Offset.Zero, Size(w * 0.96f, h * 0.975f), r)
            drawRoundRect(Color(0xFFD9B565), Offset(w * 0.2f, h * 0.05f), Size(w * 0.7f, h * 0.875f), r, style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.008f))
            if (read > 0f) drawRect(Color(0xFFB3202E), Offset(w * 0.865f, 0f), Size(w * 0.05f, h * (0.08f + 0.86f * read))) }
        Column(Modifier.matchParentSize().padding(start = 38.dp, end = 28.dp, top = 30.dp, bottom = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = StoryText.copy(fontSize = 16.sp, lineHeight = 20.sp), color = Color(0xFFF3E3B8), textAlign = TextAlign.Center, maxLines = 5, overflow = TextOverflow.Ellipsis); Spacer(Modifier.weight(1f))
            Text(author, style = MaterialTheme.typography.labelSmall, color = Color(0xFFF3E3B8), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis) } } }
private val COLOURS = listOf(0xFF6B2B2E, 0xFF2C4A3B, 0xFF2B3E5E, 0xFF5A3F6B, 0xFF7A4E24, 0xFF33555A).map { Color(it) }
