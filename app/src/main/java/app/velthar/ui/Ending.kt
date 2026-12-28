package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.ImportContacts
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.velthar.data.Character
import app.velthar.data.Story
import app.velthar.data.tr
import app.velthar.game.Endings

/** The last page of an adventure. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EndPage(s: Story, companions: List<Character>, people: @Composable () -> Unit = {}) {
    val e = s.ending ?: return; val dream = app.velthar.game.Dreams.isDream(s); val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = Gap.l, bottom = Gap.l), horizontalAlignment = Alignment.CenterHorizontally) {
        Ornament(Modifier.padding(bottom = Gap.m), width = 160.dp, glyph = if (dream) "☾" else "❦")
        Text(if (dream) tr("AUFGEWACHT", "AWAKE") else tr("ENDE", "THE END"), style = MaterialTheme.typography.labelLarge, color = cs.primary)
        Text(e.title, Modifier.padding(vertical = Gap.s), style = MaterialTheme.typography.headlineMediumEmphasized, textAlign = TextAlign.Center)
        Text(e.text, Modifier.fillMaxWidth().padding(vertical = Gap.s), style = StoryText, color = cs.onSurface)
        if (e.epithet.isNotBlank()) { Text(tr("Man nennt dich jetzt", "They now call you"), Modifier.padding(top = Gap.m), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant); Text(e.epithet, style = MaterialTheme.typography.titleLargeEmphasized, fontStyle = FontStyle.Italic, color = cs.primary, textAlign = TextAlign.Center) }
        HunchVerdicts(e.verdicts)
        app.velthar.game.Manner.line(s).takeIf { it.isNotEmpty() }?.let { Text(tr("So hast du gespielt", "How you played"), Modifier.padding(top = Gap.l), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant); Text(it, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
        FlowRow(Modifier.padding(top = Gap.l), horizontalArrangement = Arrangement.spacedBy(Gap.xl)) { Endings.numbers(s).forEach { (n, what) -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(n, style = MaterialTheme.typography.headlineSmallEmphasized); Text(what, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant) } } }
        if (companions.isNotEmpty()) Row(Modifier.padding(top = Gap.l), verticalAlignment = Alignment.CenterVertically) { AvatarStack(companions, 34.dp, ring = cs.surfaceContainerLow); Spacer(Modifier.width(Gap.s)); Text(if (dream) tr("erinnert sich verschwommen", "remembers it dimly") else tr("war dabei und erinnert sich", "was there and remembers").takeIf { companions.size == 1 } ?: tr("waren dabei und erinnern sich", "were there and remember"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
        people()
    }
}

/** The adventure as a printed book, to keep or to show around. */
@Composable
internal fun TakeBook(busy: Boolean, onTake: () -> Unit) = OutlinedButton(onTake, Modifier.fillMaxWidth().padding(top = Gap.l).heightIn(min = 52.dp), enabled = !busy) {
    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.ImportContacts, null, Modifier.size(20.dp))
    Spacer(Modifier.width(8.dp)); Text(if (busy) tr("Wird gebunden …", "Being bound …") else tr("Als Buch mitnehmen (PDF)", "Take it as a book (PDF)")) }

/** In place of the choices once the book is closed. */
@Composable
internal fun EndChoices(next: String, dream: Boolean = false, onSequel: () -> Unit, onGoOn: () -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
    if (next.isNotBlank()) Text(next, Modifier.padding(horizontal = Gap.s).padding(bottom = Gap.s), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button(onSequel, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Default.AutoStories, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(if (dream) tr("Weiterträumen", "Dream on") else tr("Fortsetzung beginnen", "Begin the sequel")) }
    TextButton(onGoOn, Modifier.fillMaxWidth()) { Text(if (dream) tr("Noch einmal die Augen schließen", "Close your eyes once more") else tr("Doch hier weiterspielen", "Play on here after all")) }
}

/** In the last act: the way to the last page. */
@Composable
internal fun CloseBook(enabled: Boolean, dream: Boolean = false, onEnd: () -> Unit) = FilledTonalButton(onEnd, Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 4.dp).heightIn(min = 44.dp), enabled = enabled) { Icon(if (dream) Icons.Default.WbTwilight else Icons.AutoMirrored.Filled.MenuBook, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(if (dream) tr("Aufwachen", "Wake up") else tr("Zum Ende bringen", "Bring it to an end")) }
