package app.velthar.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.velthar.data.*
import app.velthar.game.Dialects

/** Where somebody comes from, to be heard: a dialect, an accent, or in the player's own words; and how much of it. */
@Composable
internal fun DialectPicker(speech: String, how: Int, onPick: (String, Int) -> Unit) = Column(Modifier.fillMaxWidth().padding(vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
    val own = Dialects.own(speech); val at = Dialects.of(speech); val all = Dialects.offered()
    @Composable fun row(title: String, ways: List<Dialects.Way>, first: Boolean) { Text(title, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (first) FilterChip(at == null && own == null, { onPick("", how) }, label = { Text(tr("Keiner", "None")) }, shape = MaterialTheme.shapes.medium)
            ways.forEach { w -> FilterChip(at == w, { onPick(if (at == w) "" else w.key, how) }, label = { Text(w.name) }, shape = MaterialTheme.shapes.medium) }
            if (!first) FilterChip(own != null, { onPick(if (own != null) "" else Dialects.ownOf(""), how) }, label = { Text(tr("✍️ Eigener", "✍️ Your own")) }, shape = MaterialTheme.shapes.medium) } }
    row(tr("Dialekt", "Dialect"), all.filter { it.lang.isNotEmpty() && it.key != "english" && it.key != "german" }, true)
    row(tr("Akzent & Sprechweise", "Accent & manner of speech"), all.filter { it.lang.isEmpty() || it.key == "english" || it.key == "german" }, false)
    if (own != null) OutlinedTextField(own, { onPick(Dialects.ownOf(it), how) }, Modifier.fillMaxWidth(), label = { Text(tr("Wie klingt es?", "What does it sound like?")) }, placeholder = { Text(tr("rollt das R, sagt „halt“ in jedem Satz", "rolls the r, says “ye” instead of you")) }, maxLines = 3, shape = MaterialTheme.shapes.large)
    if (at != null) Text(quoted(at.say), style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (at != null || own != null) ChoiceGroup(Dialects.HOW.mapIndexed { i, n -> i to n }, how.coerceIn(0, 2), { onPick(speech, it) })
}
