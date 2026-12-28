package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.data.*
import app.velthar.game.BackThen

/** At the end of the chat on a day like that one: what [c] said back then. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackThenCard(c: Character, m: BackThen.Moment, onRead: () -> Unit, onAnswer: () -> Unit) { val cs = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().padding(vertical = Gap.s), shape = MaterialTheme.shapes.large, color = cs.surfaceContainer.copy(alpha = 0.92f), border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) { Column(Modifier.padding(start = Gap.m, end = Gap.m, top = Gap.m, bottom = Gap.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.History, null, Modifier.size(18.dp), tint = cs.primary); Spacer(Modifier.width(Gap.s)); Text(m.since, style = MaterialTheme.typography.labelLarge, color = cs.primary) }
        Text(app.velthar.game.Known.inQuotes(BackThen.spoken(m.message.text)), Modifier.padding(top = Gap.xs), style = StoryText.copy(fontStyle = FontStyle.Italic), maxLines = 5, overflow = TextOverflow.Ellipsis)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onRead) { Text(tr("Nachlesen", "Read it again")) }
            if (c.canDm && !c.dead) TextButton(onAnswer) { Text(tr("Darauf antworten", "Reply to this")) } } } } }
