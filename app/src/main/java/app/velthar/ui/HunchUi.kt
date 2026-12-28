package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.data.*
import app.velthar.game.Hunches

/** In the travel journal: what you suspect, for nobody's eyes but yours. */
@Composable
internal fun HunchNotes(s: Story, add: (String) -> Unit, drop: (Hunch) -> Unit) { val cs = MaterialTheme.colorScheme; var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Text(tr("Wer steckt dahinter? Der Erzähler sieht das nicht. Auf der letzten Seite erfährst du, ob du recht hattest.", "Who is behind it? The narrator can't see this. The last page tells you whether you were right."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        s.hunches.forEach { h -> Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Row(Modifier.padding(start = Gap.m), verticalAlignment = Alignment.CenterVertically) {
            Text(h.text, Modifier.weight(1f).padding(vertical = Gap.s), style = StoryText.copy(fontStyle = FontStyle.Italic, fontSize = 16.sp, lineHeight = 23.sp)); IconButton({ drop(h) }) { Icon(Icons.Default.Close, tr("Verdacht streichen", "Strike this hunch"), Modifier.size(18.dp), tint = cs.onSurfaceVariant) } } } }
        if (s.hunches.size < Hunches.MOST) OutlinedTextField(text, { text = it.take(Hunches.LONG) }, Modifier.fillMaxWidth(), label = { Text(tr("Ich glaube, …", "I think …")) }, maxLines = 4, shape = MaterialTheme.shapes.large,
            trailingIcon = { IconButton({ add(text); text = "" }, enabled = text.trim().length >= 3) { Icon(Icons.Default.Check, tr("Notieren", "Write it down")) } })
    } }

/** The same notes, straight from the page. */
@Composable
internal fun HunchSheet(s: Story, onDismiss: () -> Unit, add: (String) -> Unit, drop: (Hunch) -> Unit) = ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { Column(Modifier.fillMaxWidth().padding(horizontal = Gap.page).padding(bottom = Gap.xl).imePadding(), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
    Text(tr("Dein Verdacht", "Your hunch"), style = MaterialTheme.typography.titleLarge); HunchNotes(s, add, drop) } }

/** On the last page: how close you were. */
@Composable
internal fun HunchVerdicts(all: List<Verdict>) { if (all.isEmpty()) return; val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = Gap.l), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Text(tr("Dein Verdacht", "Your hunch"), Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        all.forEach { v -> Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh, border = if (v.hit == 2) androidx.compose.foundation.BorderStroke(1.dp, cs.primary) else null) { Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(app.velthar.game.Known.inQuotes(v.text), style = StoryText.copy(fontStyle = FontStyle.Italic, fontSize = 16.sp, lineHeight = 23.sp))
            Text((if (v.hit == 2) "✓ " else if (v.hit == 1) "◐ " else "✗ ") + Hunches.word(v.hit), style = MaterialTheme.typography.labelLarge, color = if (v.hit == 0) cs.onSurfaceVariant else cs.primary)
            if (v.why.isNotBlank()) Text(v.why, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) } } } } }
