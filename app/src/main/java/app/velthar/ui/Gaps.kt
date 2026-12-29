package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*
import app.velthar.game.Gaps
import app.velthar.game.Grown
import kotlinx.coroutines.delay

private val Night = listOf(Color(0xFF2B1A3A), Color(0xFF14101F)); private val Paper = Color(0xFFF6EBD3); private val Ink = Color(0xFF2A1B12); private val Gold = Color(0xFFF3C877)

/** Lückenbüßer (game/Gaps.kt). */
@Composable
fun GapsScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) { val g = vm.gaps; if (g == null) Deal(vm, with, back) else Round(vm, g, back, go) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Deal(vm: AppViewModel, with: List<String>, back: () -> Unit) { val type = MaterialTheme.typography; val cs = MaterialTheme.colorScheme; val folk = remember(vm.profile.characters) { vm.wolfFolk().sortedByDescending { it.affection } }
    var asked by rememberSaveable { mutableStateOf(with.filter { id -> folk.any { it.id == id } }.ifEmpty { folk.map { it.id } }.take(3)) }; var friends by rememberSaveable { mutableStateOf(listOf<String>()) }; var name by rememberSaveable { mutableStateOf("") }; var bold by rememberSaveable { mutableStateOf(false) }
    val room = Gaps.MOST - 1; fun add() { val n = name.trim(); if (n.isNotEmpty() && friends.size < room && friends.none { it.equals(n, true) }) { friends = friends + n; name = ""; asked = asked.take(room - friends.size) } }
    Scaffolded(tr("Lückenbüßer", "Gap Fillers"), back, bottom = { Button({ vm.startGaps(asked, friends, bold) }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp)) { Text(tr("Karten geben", "Deal the cards")) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Text(tr("Auf dem Tisch liegt ein Satz mit einer Lücke. Jeder legt verdeckt eine Karte hinein, und reihum entscheidet einer, welche gewinnt. Wer zuerst ${Gaps.GOAL} Punkte hat, siegt. Tipp: Jeder lacht über etwas anderes.", "On the table lies a sentence with a gap. Everybody fills it with a card, face down, and one after the other decides which one wins. First to ${Gaps.GOAL} points. A hint: everybody laughs at something else."), style = type.bodyLarge)
            if (Grown.up(vm.profile) && vm.profile.filters.fsk >= 18) SwitchRow(tr("Derbe Karten (ab 18)", "Rude cards (18+)"), bold) { bold = it }
            Text(tr("Freunde an diesem Handy", "Friends at this phone"), style = type.titleMedium)
            if (friends.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { friends.forEach { f -> InputChip(true, { friends = friends - f }, { Text(f) }, trailingIcon = { Icon(Icons.Default.Close, tr("$f entfernen", "Remove $f"), Modifier.size(18.dp)) }) } }
            if (friends.size < room) Row(verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(name, { name = it.take(20) }, Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large, placeholder = { Text(tr("Name", "Name")) }); IconButton(::add, enabled = name.isNotBlank()) { Icon(Icons.Default.PersonAdd, tr("Dazusetzen", "Take a seat")) } }
            Text(tr("Das Handy geht dann im Kreis herum.", "The phone is then passed round."), style = type.bodySmall, color = cs.onSurfaceVariant)
            Text(tr("Und von deinen Leuten? (höchstens ${room - friends.size})", "And of your people? (${room - friends.size} at most)"), style = type.titleMedium); PickFolk(folk, asked, room - friends.size) { asked = it }; Spacer(Modifier.height(Gap.m)) } } }

@Composable
private fun Round(vm: AppViewModel, g: GapGame, back: () -> Unit, go: (Screen) -> Unit) { val type = MaterialTheme.typography; var quit by remember { mutableStateOf(false) }; BackHandler { back() }
    if (quit) SureDialog(tr("Vom Tisch aufstehen?", "Leave the table?"), tr("Das Spiel ist dann vorbei.", "The game will be over."), tr("Aufstehen", "Leave"), { quit = false }) { vm.quitGaps(); back() }
    val judge = g.seats.first { it.id == g.judge }; val turn = Gaps.hand(g); val many = g.seats.count { it.human } > 1; fun n(s: GapSeat?) = if (s?.id == Gaps.ME && !many) tr("Du", "You") else s?.name.orEmpty()
    LaunchedEffect(g.round, g.phase, g.seed) { if (!allThere && g.phase == GapPhase.JUDGE && !judge.human) { delay(2600); vm.playGaps(Gaps::judge) } }
    var pick by remember(g.round, g.phase, turn?.id) { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(Night)).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Gap.xs), verticalAlignment = Alignment.CenterVertically) { IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück, das Spiel wartet", "Back, the game waits"), tint = OnImage) }
            Column(Modifier.weight(1f)) { Text(tr("Lückenbüßer", "Gap Fillers"), style = type.titleLarge, color = OnImage); Text(tr("Runde ${g.round}", "Round ${g.round}") + (if (g.round == 1 && g.refused.isNotEmpty()) " · " + tr("Keine Lust: ", "Not in the mood: ") + g.refused.joinToString() else ""), style = type.bodyMedium, color = OnImageDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            IconButton({ quit = true }) { Icon(Icons.Default.Close, tr("Aufstehen", "Leave the table"), tint = OnImage) } }
        Row(Modifier.fillMaxWidth().padding(horizontal = Gap.s, vertical = Gap.xs), horizontalArrangement = Arrangement.SpaceEvenly) { g.seats.forEach { s -> val on = s.id == g.judge
            Column(Modifier.weight(1f).background(if (on) Gold.copy(alpha = 0.18f) else Color.Transparent, RoundedCornerShape(14.dp)).padding(vertical = 6.dp).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                vm.wolfFace(s.id)?.let { CharacterAvatar(it, 40.dp) } ?: Avatar(s.id, "", s.name, 40.dp); Text(n(s), style = type.labelMedium, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (on) tr("urteilt", "judges") else "★".repeat(s.points) + "☆".repeat((Gaps.GOAL - s.points).coerceAtLeast(0)), style = type.labelSmall, color = Gold, maxLines = 1); if (on && s.points > 0) Text("★".repeat(s.points), style = type.labelSmall, color = Gold) } } }
        val shown = if (g.phase == GapPhase.SHOWN || g.phase == GapPhase.OVER) g.laid[g.best] else pick
        if (Gaps.covered(g)) Column(Modifier.weight(1f).fillMaxWidth().padding(Gap.page), Arrangement.Center, Alignment.CenterHorizontally) { Text("🤫", fontSize = 72.sp); Text(tr("Gib das Handy an ${turn!!.name}", "Pass the phone to ${turn.name}"), Modifier.padding(top = Gap.l), style = type.headlineMedium, color = OnImage, textAlign = TextAlign.Center)
            Text(tr("Alle anderen schauen weg.", "Everybody else looks away."), Modifier.padding(top = Gap.s, bottom = Gap.xl), style = type.bodyLarge, color = OnImageDim); Button({ vm.playGaps { it.copy(passed = true) } }, Modifier.heightIn(min = 56.dp)) { Text(tr("Ich bin ${turn.name}", "I am ${turn.name}")) } }
        else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Gap.page, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Sentence(g.gap, shown)
            Text(when (g.phase) { GapPhase.LAY -> if (many) tr("${turn?.name}, was passt? ${n(judge)} urteilt.", "${turn?.name}, what fits? ${n(judge)} judges.") else tr("Was passt? ${n(judge)} urteilt.", "What fits? ${n(judge)} judges.")
                GapPhase.JUDGE -> if (judge.human) (if (many) tr("${judge.name} entscheidet: Welche ist die beste?", "${judge.name} decides: which is the best?") else tr("Du entscheidest: Welche ist die beste?", "You decide: which is the best?")) else tr("${judge.name} liest alle Karten vor …", "${judge.name} reads out all the cards …")
                GapPhase.SHOWN -> g.seats.first { it.id == g.best }.let { if (it.id == Gaps.ME && !many) tr("Das war deine. Ein Punkt für dich!", "That was yours. A point for you!") else tr("Das war ${it.name}.", "That was ${it.name}.") }
                GapPhase.OVER -> Gaps.winner(g).let { if (it?.id == Gaps.ME && !many) tr("Gewonnen! Niemand ist so unmöglich wie du.", "You win! Nobody is as impossible as you.") else tr("${it?.name} gewinnt das Spiel.", "${it?.name} wins the game.") } }, style = type.titleMedium, color = OnImage)
            if (g.line.isNotEmpty() && !judge.human) Row(verticalAlignment = Alignment.CenterVertically) { vm.wolfFace(judge.id)?.let { CharacterAvatar(it, 44.dp) } ?: Avatar(judge.id, "", judge.name, 44.dp); Spacer(Modifier.width(Gap.m)); Surface(shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = 0.1f)) { Text(renderEmphasis(g.line, OnImageDim), Modifier.padding(Gap.m), style = type.bodyLarge, color = OnImage) } }
            val able = turn != null
            when (g.phase) { GapPhase.LAY -> Hand(g.hands[turn?.id].orEmpty(), pick, able) { pick = it }
                GapPhase.JUDGE -> Hand(Gaps.table(g), pick, able) { pick = it }
                else -> Hand(Gaps.table(g), g.laid[g.best], false, { c -> g.laid.entries.first { it.value == c }.key.let { id -> n(g.seats.first { it.id == id }) } }) {} } }
        Box(Modifier.fillMaxWidth().padding(horizontal = Gap.page, vertical = Gap.s)) { when { Gaps.covered(g) -> {}
            g.phase == GapPhase.OVER -> { val folk = g.seats.map { it.id }.filter { it != Gaps.ME && vm.character(it) != null }; Column(verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
                Button({ val real = g.seats.filter { it.human && it.id != Gaps.ME }.map { it.name }; val rude = g.level == 2; vm.quitGaps(); vm.startGaps(folk, real, rude) }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(tr("Noch ein Spiel", "Another game")) }
                Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { if (folk.size >= 2) TextButton({ val t = Gaps.memory(g); vm.quitGaps(); back(); go(Screen.Group(vm.afterWolf(folk, t))) }, Modifier.weight(1f)) { Text(tr("Weiterreden", "Keep talking"), color = Gold) }; TextButton({ vm.quitGaps(); back() }, Modifier.weight(1f)) { Text(tr("Schluss", "Done"), color = Gold) } } } }
            g.phase == GapPhase.SHOWN -> Button({ vm.playGaps(Gaps::again) }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(tr("Nächste Runde", "Next round")) }
            turn != null -> Button({ pick?.let { c -> vm.playGaps { if (g.phase == GapPhase.LAY) Gaps.lay(it, c) else Gaps.choose(it, c) } } }, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = pick != null, colors = ButtonDefaults.buttonColors(disabledContainerColor = Color.White.copy(alpha = 0.12f), disabledContentColor = OnImageDim)) { Text(if (g.phase == GapPhase.LAY) tr("Verdeckt hinlegen", "Lay it face down") else tr("Die gewinnt", "This one wins")) }
            else -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = Gap.l), color = Gold, trackColor = Color.White.copy(alpha = 0.15f)) } } } }

/** The sentence, with the card in its gap as soon as one is up. */
@Composable
private fun Sentence(gap: Int, card: Int?) { val all = Gaps.whole(gap, card); val part = Gaps.filled(gap, card).let { (upTo, c) -> upTo.length - c.length }; val end = Gaps.filled(gap, card).first.length.coerceAtMost(all.length)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Color(0xFF0D0A14), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.5f))) { Text(buildAnnotatedString { append(all.take(part)); withStyle(SpanStyle(color = Gold, fontWeight = FontWeight.Bold)) { append(all.substring(part, end)) }; append(all.substring(end)) },
        Modifier.padding(Gap.l).heightIn(min = 84.dp), style = MaterialTheme.typography.headlineSmall, color = OnImage) } }

@Composable
private fun Hand(cards: List<Int>, on: Int?, able: Boolean, whose: ((Int) -> String)? = null, tap: (Int) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Gap.s)) { cards.chunked(2).forEach { two -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { two.forEach { c -> val up by animateFloatAsState(if (c == on) 1f else 0f, label = "card")
    Surface(selected = c == on, onClick = { tap(c) }, enabled = able, shape = RoundedCornerShape(16.dp), color = Paper, contentColor = Ink, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 92.dp).graphicsLayer { translationY = -6.dp.toPx() * up; rotationZ = if (c % 2 == 0) -0.5f else 0.5f }.border((3 * up).dp, Gold.copy(alpha = up), RoundedCornerShape(16.dp))) {
        Column(Modifier.padding(Gap.m), Arrangement.SpaceBetween) { Text(Gaps.CARDS[c].text.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleSmall, color = Ink); if (whose != null) Text(whose(c), Modifier.padding(top = Gap.xs), style = MaterialTheme.typography.labelMedium, color = Color(0xFF8A4B2A)) } } }
    if (two.size == 1) Spacer(Modifier.weight(1f)) } } }
