package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.data.Story
import app.velthar.data.tr
import app.velthar.game.Paths

private fun plain(t: String) = t.replace("*", "").replace(Regex("\\s+"), " ").trim()

/** Under the last page: the decisions that weighed most, each with a way back to it. */
@Composable
internal fun Crossroads(s: Story, at: List<Int>, onPick: (Int) -> Unit) { if (at.isEmpty()) return; val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    Column(Modifier.fillMaxWidth().padding(top = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Text(tr("Was wäre gewesen, wenn …?", "What if …?"), Modifier.fillMaxWidth(), style = type.titleLargeEmphasized, color = cs.primary, textAlign = TextAlign.Center)
        Text(tr("Hier hätte es anders kommen können. Ein neuer Weg zweigt ab, dieser bleibt, wie er ist.", "It could have gone another way here. A new path branches off, this one stays as it is."), Modifier.fillMaxWidth().padding(bottom = Gap.xs), style = type.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        at.forEach { i -> val did = Paths.chosen(s, i) ?: return@forEach; val place = s.messages.take(i + 1).lastOrNull { it.place != null }?.place?.place
            Surface({ onPick(i) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { if (!place.isNullOrBlank()) Text(place.replaceFirstChar { it.uppercase() }, style = type.labelMedium, color = cs.primary)
                    Text(plain(did.text), style = type.bodyLarge, fontStyle = FontStyle.Italic, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    did.roll?.let { r -> Text(app.velthar.game.Checks.end(r).let { e -> if (e.good) tr("${r.skill}: gelungen", "${r.skill}: worked out") else tr("${r.skill}: misslungen", "${r.skill}: failed") }, style = type.labelMedium, color = cs.onSurfaceVariant) } }
                Icon(Icons.AutoMirrored.Filled.CallSplit, tr("Hier anders entscheiden", "Decide differently here"), Modifier.padding(start = Gap.m).size(24.dp), tint = cs.primary) } } } } }

@Composable
internal fun ForkDialog(s: Story, page: Int, onDismiss: () -> Unit, onGo: () -> Unit) = AlertDialog(onDismiss, { Button(onGo) { Text(tr("Anderen Weg gehen", "Take another path")) } }, dismissButton = { TextButton(onDismiss) { Text(tr("Abbrechen", "Cancel")) } },
    icon = { Icon(Icons.AutoMirrored.Filled.CallSplit, null) }, title = { Text(tr("Hier anders entscheiden?", "Decide differently here?")) },
    text = { Column(verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Paths.chosen(s, page)?.takeIf { !it.text.startsWith("(") }?.let { Text(tr("Damals: ", "Back then: ") + plain(it.text).take(160), fontStyle = FontStyle.Italic) }
        Text(tr("Ab dieser Seite beginnt ein eigenes Abenteuer. Das alte bleibt, wie es ist. Deine Tasche und deine Freundschaften bleiben, wie sie jetzt sind.", "From this page on it is an adventure of its own. The old one stays as it is. Your bag and your friendships stay as they are now.")) } })

/** One path of a tale in the travel journal: what was done differently, and how far it has come. */
@Composable
internal fun PathRow(s: Story, n: Int, here: Boolean, onOpen: () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    val first = s.from?.let { b -> s.messages.drop(b.at).firstOrNull { it.role == "user" && !it.text.startsWith("(") } }
    Surface(onOpen, Modifier.fillMaxWidth(), enabled = !here, shape = MaterialTheme.shapes.large, color = if (here) cs.primaryContainer else cs.surfaceContainerHigh) { Row(Modifier.heightIn(min = 56.dp).padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) {
        Text("$n", Modifier.width(28.dp), style = type.titleLargeEmphasized, color = if (here) cs.onPrimaryContainer else cs.primary)
        Column(Modifier.weight(1f)) { Text(s.ending?.title ?: first?.let { plain(it.text) } ?: if (s.from == null) tr("Der erste Weg", "The first path") else tr("Noch nicht entschieden", "Not decided yet"), style = type.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val where = listOfNotNull(tr("du bist hier", "you are here").takeIf { here }, if (s.ending != null) tr("zu Ende erzählt", "told to the end") else s.state.location.takeIf { it.isNotBlank() }).joinToString(" · ")
            if (where.isNotEmpty()) Text(where, style = type.bodySmall, color = if (here) cs.onPrimaryContainer else cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) } } } }
