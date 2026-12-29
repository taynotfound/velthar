package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*
import app.velthar.game.Blush
import app.velthar.game.Rounds
import app.velthar.game.Strip

private val Felt = listOf(Color(0xFF3A0F22), Color(0xFF150A14)); private val Gold = Color(0xFFF3C877); private val Paper = Color(0xFFF8F0DE); private val Ink = Color(0xFF231A1A); private val Red = Color(0xFFB3202E)

@Composable
private fun Top(name: String, about: String, back: () -> Unit, leave: () -> Unit) = Row(Modifier.fillMaxWidth().padding(horizontal = Gap.xs), verticalAlignment = Alignment.CenterVertically) { IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück, das Spiel wartet", "Back, the game waits"), tint = OnImage) }
    Column(Modifier.weight(1f)) { Text(name, style = MaterialTheme.typography.titleLarge, color = OnImage); Text(about, style = MaterialTheme.typography.bodyMedium, color = OnImageDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    IconButton(leave) { Icon(Icons.Default.Close, tr("Aufhören", "Stop"), tint = OnImage) } }
@Composable
private fun Nobody() = Text(tr("Dafür brauchst du erwachsene Begleiter, die dich mögen, und in den Filtern mindestens Romantik 2 ab 18.", "For this you need grown-up companions who like you, and at least romance 2 at 18+ in the filters."), style = MaterialTheme.typography.bodyLarge)
@Composable
private fun Bubble(vm: AppViewModel, id: String?, text: String) = Row(verticalAlignment = Alignment.CenterVertically) { id?.let(vm::character)?.let { CharacterAvatar(it, 44.dp); Spacer(Modifier.width(Gap.m)) }
    Surface(shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = 0.1f)) { Text(renderEmphasis(text, OnImageDim), Modifier.padding(Gap.m), style = MaterialTheme.typography.bodyLarge, color = OnImage) } }
@Composable
private fun Wide(text: String, on: Boolean = true, click: () -> Unit) = Button(click, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = on) { Text(text) }

/** Strip poker (game/Strip.kt): told, not shown. */
@Composable
fun StripScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) { val g = vm.strip; if (g != null) { StripTable(vm, g, back, go); return }
    val folk = remember(vm.profile.characters) { vm.hotFolk().sortedByDescending { it.affection } }; var asked by rememberSaveable { mutableStateOf(with.filter { id -> folk.any { it.id == id } }.ifEmpty { folk.map { it.id }.take(2) }) }
    Scaffolded(tr("Strip-Poker", "Strip poker"), back, bottom = { Button({ vm.startStrip(asked) }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp), enabled = asked.isNotEmpty()) { Text(tr("Karten geben", "Deal the cards")) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) { HowtoCard(vm, Rounds.STRIP)
            Text(tr("Wer nicht will, sagt nein. Aufhören kann jeder jederzeit.", "Whoever doesn't want to says no. Anybody can stop at any time."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tr("Wer spielt mit? (höchstens ${Strip.MOST})", "Who plays? (${Strip.MOST} at most)"), style = MaterialTheme.typography.titleMedium); if (folk.isEmpty()) Nobody(); PickFolk(folk, asked, Strip.MOST) { asked = it }; Spacer(Modifier.height(Gap.m)) } } }

@Composable
private fun StripTable(vm: AppViewModel, g: StripGame, back: () -> Unit, go: (Screen) -> Unit) { val type = MaterialTheme.typography; var quit by remember { mutableStateOf(false) }; BackHandler { back() }; var away by remember(g.round, g.phase) { mutableStateOf(emptySet<Int>()) }
    if (quit) SureDialog(tr("Aufhören?", "Stop?"), tr("Stopp heißt Stopp. Niemand ist böse.", "Stop means stop. Nobody minds."), tr("Aufhören", "Stop"), { quit = false }) { vm.quitStrip(); back() }
    val open = g.phase != StripPhase.SWAP; val leaves = Strip.leaves(g); val folk = g.seats.map { it.id }.filter { it != Strip.ME && vm.character(it) != null }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(Felt)).safeDrawingPadding()) { Top(tr("Strip-Poker", "Strip poker"), tr("Runde ${g.round}", "Round ${g.round}") + if (g.round == 1 && g.refused.isNotEmpty()) " · " + tr("Keine Lust: ", "Not in the mood: ") + g.refused.joinToString() else "", back) { quit = true }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Gap.page, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            g.seats.filter { it.id != Strip.ME }.forEach { s -> Seat(vm, g, s, open) }
            if (g.line.isNotEmpty()) Bubble(vm, g.loser.takeIf { it != Strip.ME }, g.line)
            leaves?.let { Text(tr("${it.name} legt die Karten hin: „Bis hierher und nicht weiter. Aber es war lustig.“", "${it.name} puts down the cards: “This far and no further. But it was fun.”"), style = type.bodyLarge, color = Gold) }
            if (g.phase == StripPhase.OVER) Text(if (g.friendly) tr("Decken und Kakao für alle.", "Blankets and cocoa for all.") else Strip.winner(g).let { if (it?.id == Strip.ME) tr("Du hast gewonnen. Und noch etwas an.", "You win. And you are still wearing something.") else tr("${it?.name} gewinnt.", "${it?.name} wins.") }, style = type.headlineSmall, color = OnImage)
            val me = g.seats.first { it.id == Strip.ME }; val hand = g.hands[Strip.ME].orEmpty()
            Row(verticalAlignment = Alignment.CenterVertically) { Text(tr("Deine Karten", "Your cards"), Modifier.weight(1f), style = type.titleMedium, color = OnImage); Worn(me) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { hand.forEach { c -> PlayingCard(c, c in away, Modifier.weight(1f), !open) { away = if (c in away) away - c else if (away.size < 3) away + c else away } } }
            Text(if (open) Strip.hand(hand).replaceFirstChar { it.uppercase() } else if (away.isEmpty()) tr("Du hast ${Strip.hand(hand)}. Tipp an, was weg soll.", "You have ${Strip.hand(hand)}. Tap what should go.") else tr("${away.size} von höchstens 3 zum Tauschen", "${away.size} of at most 3 to swap"), style = type.bodyLarge, color = OnImageDim) }
        Column(Modifier.fillMaxWidth().padding(horizontal = Gap.page, vertical = Gap.s)) { when {
            g.phase == StripPhase.SWAP -> Wide(if (away.isEmpty()) tr("Behalten und aufdecken", "Keep them and show") else tr("Tauschen und aufdecken", "Swap and show")) { vm.playStrip { Strip.swap(it, away) } }
            leaves != null -> Wide(tr("Klar. Hier, eine Decke.", "Of course. Here, a blanket.")) { vm.playStrip { it.copy(phase = StripPhase.OVER, friendly = true) } }
            g.phase == StripPhase.SHOWN -> Wide(tr("Nächste Runde", "Next round")) { vm.playStrip(Strip::again) }
            else -> { Wide(tr("Noch ein Spiel", "Another game")) { vm.quitStrip(); vm.startStrip(folk) }; Row { if (folk.size == 1) TextButton({ vm.quitStrip(); back(); go(Screen.Chat(folk[0])) }, Modifier.weight(1f)) { Text(tr("Weiterreden", "Keep talking"), color = Gold) }; TextButton({ vm.quitStrip(); back() }, Modifier.weight(1f)) { Text(tr("Schluss", "Done"), color = Gold) } } } } } } }

@Composable
private fun Worn(s: StripSeat) = Text("●".repeat(s.on.coerceAtLeast(0)) + "○".repeat((Strip.LAYERS.size - s.on).coerceAtLeast(0)), Modifier.semantics { contentDescription = Strip.state(s) }, color = Gold, style = MaterialTheme.typography.titleSmall)
@Composable
private fun Seat(vm: AppViewModel, g: StripGame, s: StripSeat, open: Boolean) { val lost = open && g.loser == s.id; Row(Modifier.fillMaxWidth().background(if (lost) Red.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp)).padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
    vm.character(s.id)?.let { CharacterAvatar(it, 48.dp) }; Column(Modifier.weight(1f).padding(start = Gap.m), verticalArrangement = Arrangement.spacedBy(6.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = OnImage); Worn(s) }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { g.hands[s.id].orEmpty().forEach { c -> if (open) Box(Modifier.background(Paper, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 5.dp)) { Text(Strip.card(c), color = if (Strip.red(c)) Red else Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1) } else Box(Modifier.size(30.dp, 32.dp).background(Color(0xFF6A1F3C), RoundedCornerShape(6.dp)).border(1.dp, Gold.copy(alpha = 0.5f), RoundedCornerShape(6.dp))) } }
        if (open) Text(Strip.hand(g.hands[s.id].orEmpty()), style = MaterialTheme.typography.bodySmall, color = OnImageDim) } } }
@Composable
private fun PlayingCard(c: Int, away: Boolean, modifier: Modifier, able: Boolean, tap: () -> Unit) { val up by animateFloatAsState(if (away) 1f else 0f, label = "card"); val ink = if (Strip.red(c)) Red else Ink
    Surface(selected = away, onClick = tap, enabled = able, shape = RoundedCornerShape(12.dp), color = Paper, modifier = modifier.aspectRatio(0.66f).graphicsLayer { translationY = -12.dp.toPx() * up; alpha = 1f - 0.35f * up }.border((3 * up).dp, Gold.copy(alpha = up), RoundedCornerShape(12.dp)).semantics { contentDescription = Strip.card(c); stateDescription = if (away) tr("wird getauscht", "will be swapped") else tr("bleibt", "stays") }) {
        val s = Strip.card(c); Column(Modifier.padding(6.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) { Text(s.dropLast(1), Modifier.fillMaxWidth(), color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1); Text(s.takeLast(1), color = ink, fontSize = 30.sp) } } }

/** Don't blush (game/Blush.kt), our own game for two. */
@Composable
fun BlushScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) { val g = vm.blush; if (g != null) { EyeToEye(vm, g, back, go); return }
    val folk = remember(vm.profile.characters) { vm.hotFolk().sortedByDescending { it.affection } }; var who by rememberSaveable { mutableStateOf(with.filter { id -> folk.any { it.id == id } }.ifEmpty { folk.map { it.id } }.take(1)) }
    Scaffolded(tr("Nicht rot werden", "Don't blush"), back, bottom = { Button({ who.firstOrNull()?.let { vm.startBlush(it) } }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp), enabled = who.isNotEmpty()) { Text(tr("Schau mich an", "Look at me")) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) { HowtoCard(vm, Rounds.BLUSH)
            Text(tr("Mit wem?", "With whom?"), style = MaterialTheme.typography.titleMedium); if (folk.isEmpty()) Nobody(); PickFolk(folk, who, 2) { now -> who = now.takeLast(1) }; Spacer(Modifier.height(Gap.m)) } } }

@Composable
private fun Heat(name: String, red: Int) { val v by animateFloatAsState(red / 100f, tween(if (allThere) 0 else 500), label = "red"); Column(Modifier.semantics(mergeDescendants = true) {}) { Row { Text(name, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = OnImage); Text("$red %", style = MaterialTheme.typography.labelLarge, color = OnImageDim) }
    Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(14.dp).clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = 0.14f))) { Box(Modifier.fillMaxWidth(v).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFFF6B7A8), Color(0xFFE0304A))))) } } }

@Composable
private fun EyeToEye(vm: AppViewModel, g: BlushGame, back: () -> Unit, go: (Screen) -> Unit) { val type = MaterialTheme.typography; var quit by remember { mutableStateOf(false) }; BackHandler { back() }; val c = vm.character(g.who)
    if (quit) SureDialog(tr("Aufhören?", "Stop?"), tr("Ihr seht beide weg, und gut ist.", "You both look away, and that's that."), tr("Aufhören", "Stop"), { quit = false }) { vm.quitBlush(); back() }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(Felt)).safeDrawingPadding()) { Top(tr("Nicht rot werden", "Don't blush"), g.name, back) { quit = true }
        Column(Modifier.padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.s)) { Heat(g.name, g.theirs); Heat(tr("Du", "You"), g.mine) }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page, vertical = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            // Their face goes red with them.
            c?.let { Box(Modifier.align(Alignment.CenterHorizontally)) { CharacterAvatar(it, 128.dp); Box(Modifier.size(128.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Brush.radialGradient(listOf(Color(0xFFE0304A).copy(alpha = g.theirs / 220f), Color.Transparent)))) } }
            g.said.lastOrNull { it.mine }?.let { Text(tr("Du: ", "You: ") + Blush.LINES[it.line].text, style = type.bodyLarge, color = OnImageDim) }
            val theirs = g.said.lastOrNull()?.takeIf { !it.mine }; Bubble(vm, g.who, listOfNotNull(Blush.face(g), theirs?.let { Blush.LINES[it.line].text }).joinToString(" "))
            if (!g.over && g.coming == 0) g.hand.forEach { i -> val l = Blush.LINES[i]; Surface(onClick = { vm.playBlush { Blush.say(it, i) } }, shape = RoundedCornerShape(18.dp), color = Paper, contentColor = Ink, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(shown(l.kind.emoji), fontSize = 24.sp); Text(l.kind.label, style = type.labelSmall, maxLines = 1) }; Text(l.text, Modifier.padding(start = Gap.s), style = type.bodyLarge) } } } }
        Column(Modifier.fillMaxWidth().padding(horizontal = Gap.page, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            if (g.over) { Wide(tr("Revanche", "Rematch")) { vm.quitBlush(); vm.startBlush(g.who) }; Row { TextButton({ vm.quitBlush(); back(); go(Screen.Chat(g.who)) }, Modifier.weight(1f)) { Text(tr("Weiterreden", "Keep talking"), color = Gold) }; TextButton({ vm.quitBlush(); back() }, Modifier.weight(1f)) { Text(tr("Schluss", "Done"), color = Gold) } } }
            else if (g.coming > 0) Steady(g) { at -> vm.playBlush { Blush.steady(it, at) } } } } }

/** Keep a straight face: stop the needle in the middle. */
@Composable
private fun Steady(g: BlushGame, stop: (Float) -> Unit) { val t = rememberInfiniteTransition(label = "steady"); val run by t.animateFloat(0f, 1f, infiniteRepeatable(tween((1150 - g.turn * 45).coerceAtLeast(620), easing = LinearEasing), RepeatMode.Reverse), label = "needle"); val at = if (allThere) 0.42f else run
    Text(tr("Miene halten! Triff die Mitte.", "Keep a straight face! Hit the middle."), style = MaterialTheme.typography.titleMedium, color = OnImage)
    BoxWithConstraints(Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(13.dp)).background(Brush.horizontalGradient(listOf(Color(0xFFE0304A), Color(0xFFF2B84B), Color(0xFF58B98A), Color(0xFFF2B84B), Color(0xFFE0304A))))) { Box(Modifier.offset(x = (maxWidth - 6.dp) * at).width(6.dp).fillMaxHeight().background(Color.White, RoundedCornerShape(3.dp))) }
    Wide(tr("Jetzt", "Now")) { stop(at) } }
