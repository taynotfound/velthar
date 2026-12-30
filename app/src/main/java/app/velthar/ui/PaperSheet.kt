package app.velthar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.Sheet
import app.velthar.data.Story
import app.velthar.data.tr
import app.velthar.game.PenPaper
import app.velthar.game.PlayMode

/** The sheet a throw is made with; null where the rulebook does not apply. */
internal val LocalSheet = compositionLocalOf<Sheet?> { null }
/** The sheet of this story, if you play it by the rulebook. */
internal fun sheetOf(vm: AppViewModel, s: Story) = s.sheet.takeIf { PlayMode.of(vm.data.settings) == PlayMode.YES && s.learn.isBlank() && s.ending == null }

/** The question before an adventure, and any time later. */
@Composable
internal fun PlayModeChoice(vm: AppViewModel, modifier: Modifier = Modifier) { val mode = PlayMode.of(vm.data.settings)
    Column(modifier.fillMaxWidth()) {
        Text(tr("Willst du im Pen-&-Paper-Modus spielen?", "Do you want to play in pen & paper mode?"), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        ChoiceGroup(listOf(PlayMode.YES, PlayMode.LITTLE, PlayMode.NO).map { it to it.label }, mode, { m -> vm.updateSettings { m.set(it) } })
        Text(mode.what, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }

@Composable
internal fun PlayModeDialog(vm: AppViewModel, onClose: () -> Unit) = AlertDialog(onClose, text = { PlayModeChoice(vm) }, confirmButton = { TextButton(onClose) { Text(tr("Fertig", "Done")) } })

/** Above the choices: how you stand, and what you put into the next throw. */
@Composable
internal fun SheetBar(s: Sheet, enabled: Boolean, onOpen: () -> Unit, onSet: ((Sheet) -> Sheet) -> Unit) { val cs = MaterialTheme.colorScheme; val marks = PenPaper.marks(s)
    val said = tr("Bogen: ${s.sparks} Funken, Anspannung ${s.strain} von ${PenPaper.STRAIN}, Unheil ${s.doom} von ${PenPaper.DOOM}", "Sheet: ${s.sparks} sparks, strain ${s.strain} of ${PenPaper.STRAIN}, doom ${s.doom} of ${PenPaper.DOOM}") + marks.joinToString("") { ", ${it.label}" }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 4.dp)) {
        if (s.news.isNotEmpty()) Text(s.news.joinToString("  ·  "), Modifier.padding(start = 4.dp, bottom = 4.dp), style = MaterialTheme.typography.labelMedium, color = cs.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(onOpen, Modifier.weight(1f).heightIn(min = 40.dp), shape = MaterialTheme.shapes.medium, color = cs.surfaceContainerHigh, border = BorderStroke(1.dp, if (s.doom >= PenPaper.DOOM - 2 || s.strain >= PenPaper.STRAIN - 1) cs.error else cs.outlineVariant)) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp).clearAndSetSemantics { contentDescription = said }, verticalAlignment = Alignment.CenterVertically) {
                    Text("✨${s.sparks}  😰${s.strain}  ☄️${s.doom}" + if (marks.isEmpty()) "" else "  " + marks.joinToString("") { it.emoji }, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Default.ExpandMore, null, Modifier.size(18.dp), tint = cs.onSurfaceVariant) } }
            FilterChip(s.spark, { onSet { it.copy(spark = !it.spark) } }, { Text(tr("Funke", "Spark"), maxLines = 1) }, enabled = enabled && s.sparks > 0)
            FilterChip(s.push, { onSet { it.copy(push = !it.push) } }, { Text(tr("Alles geben", "All out"), maxLines = 1) }, enabled = enabled) } } }

@Composable
private fun Track(emoji: String, name: String, at: Int, of: Int, what: String, color: Color) { val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).semantics(mergeDescendants = true) { }) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("$emoji $name", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Text("$at / $of", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant) }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) { repeat(of) { i -> Box(Modifier.weight(1f).height(10.dp).background(if (i < at) color else cs.surfaceContainerHighest, CircleShape)) } }
        Text(what, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) } }

/** The whole sheet: what is counted, what sticks to you, the vow and the cards. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SheetPage(s: Story, enabled: Boolean, onSet: ((Sheet) -> Sheet) -> Unit, /** With friends: the doom belongs to all, and nobody swears alone. */ party: Boolean = false, onRest: () -> Unit) { val cs = MaterialTheme.colorScheme; val b = s.sheet; val at = s.messages.size; val marks = PenPaper.marks(b)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 28.dp)) {
        Text(tr("Dein Bogen", "Your sheet"), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmallEmphasized)
        Track("✨", tr("Funken", "Sparks"), b.sparks, PenPaper.SPARKS, tr("Setz einen vor dem Wurf ein: Zwei Würfel fallen, der bessere zählt. Neue gibt es für Meisterliches, für Patzer und für gezogene Karten.", "Spend one before a throw: two dice fall, the better one counts. You win new ones for masterful throws, for fumbles and for cards you turn."), cs.primary)
        Track("😰", tr("Anspannung", "Strain"), b.strain, PenPaper.STRAIN, tr("„Alles geben“ bringt +${PenPaper.PUSH} auf den Wurf und kostet Nerven. Ist die Leiste voll, reißen sie.", "Going all out adds +${PenPaper.PUSH} to the throw and costs nerves. When the bar is full, they snap."), cs.tertiary)
        Track("☄️", tr("Unheil", "Doom"), b.doom, PenPaper.DOOM, tr("Wächst mit jedem Preis, jedem Fehlschlag und jeder Rast. Voll heißt: Die Gegenseite bekommt, was sie wollte.", "Grows with every price, every failure and every rest. Full means the other side gets what it wanted.") + (if (party) tr(" Es gehört euch allen.", " It belongs to all of you.") else "") + if (b.struck > 0) tr(" Zugeschlagen: ${b.struck}×.", " Struck: ${b.struck}×.") else "", cs.error)
        Text(tr("Was dir nachhängt", "What sticks to you"), Modifier.padding(top = 18.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        if (marks.isEmpty()) Text(tr("Nichts. Genieß es.", "Nothing. Enjoy it."), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        else FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { marks.forEach { StatPill("${it.emoji} ${it.label}") } }
        Text(tr("Jeder Zustand macht passende Proben um ${PenPaper.HINDER} schwerer. Eine Rast nimmt den ältesten und zwei Punkte Anspannung.", "Each condition makes fitting checks harder by ${PenPaper.HINDER}. A rest takes away the oldest and two points of strain."), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        OutlinedButton(onRest, Modifier.padding(top = 6.dp).heightIn(min = 48.dp), enabled = enabled && (marks.isNotEmpty() || b.strain > 0)) { Text(tr("🔥 Rasten", "🔥 Rest")) }
        if (!party) Text(tr("Schwur", "Vow"), Modifier.padding(top = 18.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        if (party) Text(tr("Mit jedem Kapitel beginnt ein frischer Bogen.", "Every chapter starts with a fresh sheet."), Modifier.padding(top = 18.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        else if (b.vow.isNotBlank()) { Track("🕯️", b.vow, b.way, PenPaper.WAY, tr("Jeder gelungene Wurf bringt dich näher. Am Ziel sind alle Funken wieder da und die Nerven ruhig.", "Every throw that works out brings you closer. At the end all sparks are back and your nerves are calm."), cs.secondary)
            TextButton({ onSet { PenPaper.vow(it, "") } }, enabled = enabled) { Text(tr("Schwur brechen", "Break the vow")) } }
        else { Text(tr("Schwör dir etwas. Der Weg dahin hat zehn Schritte.", "Swear something. The way there has ten steps.") + if (b.kept > 0) tr(" Gehalten: ${b.kept}.", " Kept: ${b.kept}.") else "", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { (s.state.quests.takeLast(3) + listOf(tr("Ich bringe alle heil nach Hause", "I bring everyone home safe"), tr("Ich finde heraus, wer dahintersteckt", "I find out who is behind it"))).distinct().forEach { q ->
                AssistChip({ onSet { PenPaper.vow(it, q) } }, { Text(q, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 6.dp)) }, enabled = enabled) } } }
        Text(tr("Schicksalskarte", "Fate card"), Modifier.padding(top = 18.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        val card = PenPaper.card(b.card)
        if (card != null) Surface(Modifier.fillMaxWidth().padding(top = 6.dp), shape = MaterialTheme.shapes.large, color = cs.secondaryContainer) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Text(card.emoji, style = MaterialTheme.typography.displaySmall); Spacer(Modifier.width(14.dp))
            Column { Text(card.name, style = MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer); Text(tr("Liegt offen: Auf der nächsten Seite wird sie wahr.", "Face up: it comes true on the next page."), style = MaterialTheme.typography.bodySmall, color = cs.onSecondaryContainer) } } }
        else { val ready = PenPaper.ready(b, at); FilledTonalButton({ onSet { PenPaper.draw(it, s.id, at) } }, Modifier.padding(top = 6.dp).heightIn(min = 48.dp), enabled = enabled && ready) { Text(tr("🃏 Karte ziehen, Funke gewinnen", "🃏 Turn a card, win a spark")) }
            Text(if (ready) tr("Etwas Unerwartetes kommt in die nächste Szene. Ob es dir hilft, sagt dir vorher niemand.", "Something unexpected enters the next scene. Nobody tells you beforehand whether it helps.") else tr("Der Stapel ruht noch ein paar Seiten.", "The deck rests for a few pages."), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) } } }
