package app.velthar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*

/** What you would have written down on the way: where you are, how far the story is, what is still open, who stands how to you. */
@Composable
internal fun JournalSheet(vm: AppViewModel, s: Story, onDismiss: () -> Unit, talk: (String) -> Unit, onFollow: ((String) -> Unit)? = null, onAside: ((String) -> Unit)? = null, onPage: ((Int) -> Unit)? = null, onPath: (String) -> Unit = {}, onBag: () -> Unit) =
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), dragHandle = null) { StoryJournal(vm, s, talk, onFollow, onAside, onPage, onPath, onBag) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StoryJournal(vm: AppViewModel, s: Story, talk: (String) -> Unit, onFollow: ((String) -> Unit)? = null, onAside: ((String) -> Unit)? = null, onPage: ((Int) -> Unit)? = null, onPath: (String) -> Unit = {}, onBag: () -> Unit) {
    val st = s.state; val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    val v = remember(st.location, st.time, st.weather) { viewOf(s) }; val with = s.companionIds.mapNotNull { vm.character(it) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            ScenePainting(v, Modifier.matchParentSize())
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.82f)))).padding(horizontal = Gap.page).padding(top = Gap.xl, bottom = Gap.m)) {
                Text(st.location.ifBlank { s.title }, style = type.headlineSmall, color = OnImage, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOf(st.time, st.weather).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { label(s.genre) }, style = type.bodyMedium, color = Gilt)
            }
        }
        Column(Modifier.padding(horizontal = Gap.page).padding(top = Gap.l, bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.l)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                Fact(Icons.Default.Favorite, tr("Zustand", "Health"), st.health.ifBlank { tr("unverletzt", "unhurt") }, Modifier.weight(1.4f))
                Fact(Icons.Default.Toll, tr("Gold", "Gold"), "${st.gold}", Modifier.weight(1f))
            }
            if (st.conflict.isNotBlank() || st.beat.isNotBlank()) Part(tr("Worum es geht", "What it's about")) {
                if (st.conflict.isNotBlank()) Text(st.conflict, style = StoryText.copy(fontSize = 17.sp, lineHeight = 25.sp))
                Acts(st.act.coerceIn(1, 3))
                if (st.beat.isNotBlank()) Text(tr("Gerade: ${st.beat}", "Right now: ${st.beat}"), style = type.bodyMedium, color = cs.onSurfaceVariant)
            }
            if (remember(s.messages) { app.velthar.game.Journey.drawn(s).stops.size } > 1) Part(tr("Euer Weg", "Your way so far")) { JourneyMap(s, onPage = onPage)
                if (onPage != null) Text(tr("Tippe einen Ort an, um dort nachzulesen.", "Tap a place to read what happened there."), style = type.bodySmall, color = cs.onSurfaceVariant) }
            val finds = remember(s.messages) { app.velthar.game.Finds.of(s) }
            var sheet by remember { mutableStateOf<Pair<Int, app.velthar.data.Written>?>(null) }; sheet?.let { (i, p) -> PaperView(p, { vm.sharing = it }, onPage?.let { go -> { sheet = null; go(i) } }) { sheet = null }; ShareWhenDone(vm) }
            if (finds.isNotEmpty()) Part(tr("Gefunden und gelesen", "Found and read")) { finds.takeLast(12).asReversed().forEach { (i, p) -> PaperCard(p, small = true, onClick = { sheet = i to p }) } }
            val back = remember(s.messages) { app.velthar.game.Echoes.all(s) }
            if (back.isNotEmpty()) Part(tr("Was auf dich zurückkam", "What came back to you")) { back.takeLast(8).asReversed().forEach { (i, e) ->
                Surface({ onPage?.invoke(i) }, Modifier.fillMaxWidth(), enabled = onPage != null, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Column(Modifier.heightIn(min = 52.dp).padding(horizontal = Gap.m, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("„${e.did}“", style = StoryText.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontSize = 14.sp, lineHeight = 20.sp), color = cs.onSurfaceVariant)
                    if (e.back.isNotBlank()) Text(e.back.replaceFirstChar { it.uppercase() }, style = type.bodyMedium) } } } }
            val ways = remember(s.messages) { app.velthar.game.Manner.of(s) }
            if (ways.isNotEmpty()) Part(tr("So spielst du", "How you play")) { ways.take(4).forEach { (w, n) -> WayLine(w, n, ways.first().second) } }
            val paths = remember(vm.profile.stories) { app.velthar.game.Paths.of(s, vm.profile.stories) }
            if (paths.size > 1) Part(tr("Wege dieser Geschichte", "Paths of this tale")) { paths.forEachIndexed { i, q -> PathRow(q, i + 1, q.id == s.id) { onPath(q.id) } } }
            val open = (st.quests + st.threads).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (open.isNotEmpty()) Part(tr("Noch offen", "Still open")) { open.forEach { t ->
                if (onFollow == null) Line("✦", t)
                else Surface({ onFollow(t) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Row(Modifier.heightIn(min = 52.dp).padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Line("✦", t) }; Icon(Icons.AutoMirrored.Filled.ArrowForward, tr("Dem nachgehen", "Look into it"), Modifier.size(18.dp), tint = cs.primary) } } } }
            if (app.velthar.game.Hunches.may(s)) Part(tr("Dein Verdacht", "Your hunch")) { HunchNotes(s, { vm.addHunch(s.id, it) }) { vm.dropHunch(s.id, it) } }
            if (st.settled.isNotEmpty()) Part(tr("Was feststeht", "What is settled")) { st.settled.asReversed().take(16).forEach { t -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Line("✦", t) }
                if (onFollow != null) IconButton({ vm.unsettle(s.id, t) }, Modifier.size(48.dp)) { Icon(Icons.Default.Close, tr("Stimmt nicht: $t", "Not true: $t"), Modifier.size(18.dp), tint = cs.onSurfaceVariant) } } }
                Text(tr("Das gilt auch in Fortsetzungen und in anderen Abenteuern dieser Welt.", "This holds in sequels and in other adventures of this world, too."), style = type.bodySmall, color = cs.onSurfaceVariant) }
            if (st.obligations.isNotEmpty()) Part(tr("Was du versprochen hast", "What you promised")) { st.obligations.forEach { Line("✦", it) } }
            if (with.isNotEmpty()) Part(tr("Mit dir unterwegs", "Travelling with you")) { with.forEach { c -> Row(verticalAlignment = Alignment.CenterVertically) {
                CharacterAvatar(c, 44.dp); Column(Modifier.weight(1f).padding(start = Gap.m)) { Text(c.name, style = type.titleSmall)
                    val has = listOfNotNull(c.petOf?.let { tr("mit ${it.name}", "with ${it.name}") + (if (it.species.isNotBlank()) " (${it.species})" else "") }, c.items.takeIf { it.isNotEmpty() }?.joinToString { itemLabel(it) }, tr("tot", "dead").takeIf { c.dead }).joinToString(" · ")
                    if (has.isNotEmpty()) Text(has, style = type.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                if (onAside != null && !c.dead) FilledTonalIconButton({ onAside(c.id) }, Modifier.size(48.dp)) { Icon(Icons.Default.Hearing, tr("${shortName(c)} beiseite nehmen", "Take ${shortName(c)} aside")) } } } }
            MetPeople(vm, s, 12, talk)
            if (st.reputation.isNotEmpty()) Part(tr("Dein Ruf", "Your standing")) { st.reputation.forEach { (n, r) -> Standing(n, r) } }
            if (st.factions.isNotEmpty()) Part(tr("Was sich zusammenbraut", "What is brewing")) { st.factions.forEach { (n, d) -> Brewing(n, d) } }
            val known = st.relations.map { "${it.key}: ${it.value}" } + st.knowledge
            if (known.isNotEmpty()) Part(tr("Was du weißt", "What you know")) { known.forEach { Line("·", it) } }
            Part(tr("In deiner Tasche", "In your bag")) {
                val bag = vm.profile.bag
                if (bag.isEmpty()) Text(tr("Noch nichts. Wer fragt, handelt oder die Augen offen hält, findet etwas.", "Nothing yet. Ask, trade or keep your eyes open, and you'll find something."), style = type.bodyMedium, color = cs.onSurfaceVariant)
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) { bag.take(8).forEach { Surface(shape = CircleShape, color = cs.surfaceContainerHighest) { Text(itemEmoji(it) + " " + itemLabel(it), Modifier.padding(horizontal = Gap.m, vertical = 6.dp), style = type.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) } } }
                OutlinedButton(onBag, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Icon(Icons.Default.Backpack, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(if (bag.size > 8) tr("Alle ${bag.size} Dinge ansehen", "See all ${bag.size} things") else tr("Taschen öffnen", "Open the bags")) }
                Text(tr("Kaufen, handeln und tauschen geht immer: „Selbst schreiben“, zum Beispiel „Ich kaufe die Kräuter für 3 Gold“.", "You can always buy, haggle and trade: “Write it yourself”, for example “I buy the herbs for 3 gold”."), style = type.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable private fun Part(title: String, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap.s)) { Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary); content() }

@Composable private fun Line(mark: String, text: String) = Row { Text(mark, Modifier.width(22.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge); Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge) }

@Composable private fun Fact(icon: ImageVector, title: String, value: String, modifier: Modifier) = Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary); Column(Modifier.padding(start = Gap.m)) { Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis) } } }

/** The three acts as a road: walked, standing on it, ahead. */
@Composable private fun Acts(act: Int) { val cs = MaterialTheme.colorScheme; val names = listOf(tr("Auftakt", "Setup"), tr("Zuspitzung", "Confrontation"), tr("Auflösung", "Resolution"))
    Column(Modifier.fillMaxWidth().padding(vertical = Gap.xs).semantics(mergeDescendants = true) { contentDescription = tr("Akt $act von 3", "Act $act of 3") }) {
        Canvas(Modifier.fillMaxWidth().height(24.dp)) { val y = size.height / 2; fun x(i: Int) = size.width * (i * 2 - 1) / 6f
            val r = 6.dp.toPx()
            drawLine(cs.outlineVariant, Offset(x(1), y), Offset(x(3), y), 2.dp.toPx()); if (act > 1) drawLine(cs.primary, Offset(x(1), y), Offset(x(act), y), 2.dp.toPx())
            for (i in 1..3) { drawCircle(cs.surfaceContainerLow, r * 1.5f, Offset(x(i), y)); if (i <= act) drawCircle(cs.primary, r, Offset(x(i), y)) else drawCircle(cs.outline, r, Offset(x(i), y), style = Stroke(2.dp.toPx())); if (i == act) drawCircle(cs.primary.copy(alpha = 0.5f), r * 1.8f, Offset(x(i), y), style = Stroke(1.5.dp.toPx())) } }
        Row { names.forEachIndexed { i, n -> Text(n, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = if (i + 1 == act) cs.primary else cs.onSurfaceVariant) } } } }

internal fun standingWord(r: Int) = when { r <= -50 -> tr("verhasst", "hated"); r < -10 -> tr("misstrauisch beäugt", "distrusted"); r < 10 -> tr("unbekannt", "unknown"); r < 50 -> tr("geschätzt", "liked"); else -> tr("verehrt", "revered") }

/** Standing from the middle: to the right they like you, to the left they don't. */
@Composable private fun Standing(name: String, r: Int) { val cs = MaterialTheme.colorScheme; val c = if (r < 0) cs.error else cs.primary
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) { Row { Text(name, Modifier.weight(1f).padding(end = Gap.s), style = MaterialTheme.typography.bodyLarge); Text(standingWord(r), style = MaterialTheme.typography.labelLarge, color = c) }
        Canvas(Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp)) { val m = size.width / 2; val w = m * r.coerceIn(-100, 100) / 100f; val round = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
            drawRoundRect(cs.surfaceContainerHighest, cornerRadius = round); drawRoundRect(c, Offset(minOf(m, m + w), 0f), Size(kotlin.math.abs(w), size.height), round); drawRect(cs.outline, Offset(m - 1.dp.toPx(), -2.dp.toPx()), Size(2.dp.toPx(), size.height + 4.dp.toPx())) } } }

/** "will den Zoll verdoppeln · 2/6" → the plan and the clock beside it. */
internal fun clockOf(d: String): Pair<String, Pair<Int, Int>?> { val m = Regex("\\(?(\\d{1,2})\\s*/\\s*(\\d{1,2})\\)?").find(d); val n = m?.groupValues?.get(2)?.toInt() ?: 0
    return if (m == null || n !in 2..12) d.trim() to null else d.removeRange(m.range).trim().trim('·', ',', ';', ':', '–', '-', ' ') to (m.groupValues[1].toInt().coerceIn(0, n) to n) }

/** A plan of theirs, and how near it is: a clock that fills up slice by slice. */
@Composable private fun Brewing(name: String, d: String) { val (plan, clock) = remember(d) { clockOf(d) }; val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(name, style = MaterialTheme.typography.titleSmall); if (plan.isNotBlank()) Text(plan, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
        if (clock != null) { val (at, of) = clock; val hot = at * 3 >= of * 2; Canvas(Modifier.padding(start = Gap.m).size(40.dp).semantics { contentDescription = tr("$at von $of", "$at of $of") }) { val sweep = 360f / of
            for (i in 0 until of) drawArc(if (i < at) (if (hot) cs.error else cs.primary) else cs.surfaceContainerHighest, -90f + i * sweep + 2f, sweep - 4f, true) } } } }

/** One of your ways, and how often you went it. */
@Composable
internal fun WayLine(w: app.velthar.game.Manner.Way, n: Int, most: Int) { val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Text(w.emoji, Modifier.width(34.dp), style = MaterialTheme.typography.titleMedium)
        Column(Modifier.weight(1f)) { Row { Text(w.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium); Text(if (n == 1) tr("1 Zug", "1 move") else tr("$n Züge", "$n moves"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant) }
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(cs.surfaceContainerHighest)) { Box(Modifier.fillMaxWidth(n.toFloat() / most).fillMaxHeight().clip(CircleShape).background(cs.primary)) } } } }
