package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*
import app.velthar.game.Backgammon
import app.velthar.game.Boards
import app.velthar.game.Chess
import app.velthar.game.Draw
import app.velthar.game.Four
import app.velthar.game.Halma
import app.velthar.game.Life
import app.velthar.game.Ludo
import app.velthar.game.Mill
import app.velthar.game.Pos
import app.velthar.game.Thrown
import app.velthar.ui.street.Climate
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin
import kotlinx.coroutines.delay
import kotlin.math.abs

/** Board games against a companion (game/Boards.kt). */
@Composable
fun BoardScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) { val g = vm.board; if (g == null) SetUp(vm, with, back) else AtTheBoard(vm, g, back, go) }

@Composable
private fun SetUp(vm: AppViewModel, with: List<String>, back: () -> Unit) { val type = MaterialTheme.typography; val folk = remember(vm.profile.characters) { vm.wolfFolk().sortedWith(compareBy({ Life.at(it).asleep }, { -it.affection })) }
    var kind by rememberSaveable { mutableStateOf(Boards.KINDS[0]) }; var who by rememberSaveable { mutableStateOf(with.firstOrNull { id -> folk.any { it.id == id } } ?: folk.firstOrNull()?.id.orEmpty()) }; var more by rememberSaveable { mutableStateOf(emptyList<String>()) }; val asked = (listOf(who) + more).filter { it.isNotEmpty() }.take(Boards.most(kind)); var level by rememberSaveable { mutableIntStateOf(1) }; var first by rememberSaveable { mutableStateOf(true) }
    Scaffolded(tr("Brettspiele", "Board games"), back, bottom = { Button({ vm.startBoard(kind, asked, level, first) }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp), enabled = who.isNotEmpty()) { Text(tr("Ans Brett", "To the board")) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Boards.KINDS.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { row.forEach { k -> val on = k == kind; val start = remember(k) { sample(k) }
                Surface(selected = on, onClick = { kind = k }, modifier = Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(20.dp), color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh) { Column(Modifier.padding(Gap.s), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
                    Canvas(Modifier.fillMaxWidth().aspectRatio(1.5f)) { withTransform({ clipRect(0f, 0f, size.width, size.height) }) { drawBoard(k, start, false, emptyList(), emptyList(), emptyList(), size.width, null, 1f) } }
                    Text(Boards.name(k), style = type.titleSmall, textAlign = TextAlign.Center) } } }; if (row.size == 1) Spacer(Modifier.weight(1f)) } }
            Text(Boards.how(kind), style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tr("Wie gut soll dein Gegenüber spielen?", "How well should they play?"), style = type.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { (0..2).forEach { n -> FilterChip(level == n, { level = n }, { Text(Boards.level(n), maxLines = 1) }) } }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) { Text(tr("Ich fange an", "I begin"), Modifier.weight(1f), style = type.bodyLarge); Switch(first, { first = it }, Modifier.semantics { contentDescription = tr("Ich fange an", "I begin") }) }
            Text(if (Boards.most(kind) > 1) tr("Mit wem? (bis zu ${Boards.most(kind)})", "With whom? (up to ${Boards.most(kind)})") else tr("Mit wem?", "With whom?"), style = type.titleMedium); if (folk.isEmpty()) Text(tr("Dafür brauchst du erst einen Begleiter.", "You need a companion for this first."), style = type.bodyMedium)
            PickFolk(folk, asked, Boards.most(kind) + if (Boards.most(kind) == 1) 1 else 0) { now -> if (Boards.most(kind) == 1) now.lastOrNull { it != who }?.let { who = it } else if (now.isNotEmpty()) { who = now[0]; more = now.drop(1) } }; Spacer(Modifier.height(Gap.m)) } } }

/** A lively moment of each game for its card. */
private fun sample(kind: String): Pos { val r = Boards.rules(kind); val moves = when (kind) { "four" -> listOf(38, 31, 37, 39, 36, 30, 24); else -> emptyList() }; var p = moves.fold(r.start()) { p, t -> r.play(p, Draw(listOf(t))) }; if (kind == "ludo" || kind == "backgammon" || kind == "halma") { val rnd = kotlin.random.Random(6); p = r.start(5, 4); repeat(if (kind == "ludo") 90 else 14) { p = r.play(p, Boards.think(r, p, 0, rnd)!!) } }; if (kind == "mill") { val rnd = kotlin.random.Random(4); repeat(11) { p = r.play(p, r.moves(p).random(rnd)) } }; return p }

@Composable
private fun AtTheBoard(vm: AppViewModel, g: BoardGame, back: () -> Unit, go: (Screen) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; var quit by remember { mutableStateOf(false) }; var help by remember { mutableStateOf(false) }; BackHandler { back() }
    if (quit) SureDialog(tr("Vom Brett aufstehen?", "Leave the board?"), tr("Die Partie ist dann vorbei.", "The game will be over."), tr("Aufstehen", "Leave"), { quit = false }) { vm.quitBoard(); back() }
    if (help) AlertDialog({ help = false }, { TextButton({ help = false }) { Text("OK") } }, title = { Text(Boards.name(g.kind)) }, text = { Text(Boards.how(g.kind)) })
    val rules = remember(g.kind) { Boards.rules(g.kind) }; val pos = remember(g.moves, g.kind) { Boards.at(g) }; val may = remember(pos, g.winner) { if (g.winner == null && pos.turn == g.mine) rules.moves(pos) else emptyList() }
    var taps by remember(g.moves) { mutableStateOf(emptyList<Int>()) }; val turned = g.mine == 1 && g.kind in setOf("chess", "draughts"); val mine = g.winner == null && pos.turn == g.mine
    LaunchedEffect(g.moves.size, g.winner, g.seed) { if (allThere || g.winner != null || pos.turn == g.mine) return@LaunchedEffect; delay(if (rules is Thrown) 900 else 650); vm.boardAnswer() }
    // The last piece slides to where it went.
    val slide = remember { Animatable(1f) }; LaunchedEffect(g.moves.size) { if (allThere || g.moves.isEmpty() || g.moves.last().taps[0] < 0) return@LaunchedEffect; slide.snapTo(0f); slide.animateTo(1f, tween(if (g.kind == "four") 420 else 260)) }
    fun tap(at: Int) { if (!mine) return; val f = if (g.kind == "four") may.firstOrNull { it.taps[0] % 7 == at % 7 }?.taps?.get(0) ?: return else at
        val next = taps + f; val fits = may.filter { it.taps.size >= next.size && it.taps.subList(0, next.size) == next }
        val whole = fits.firstOrNull { it.taps.size == next.size } ?: fits.singleOrNull()?.takeIf { rules is Thrown }; if (whole != null) vm.playBoard(whole) else taps = if (fits.isNotEmpty()) next else if (may.any { it.taps[0] == f } && f != taps.firstOrNull()) listOf(f) else emptyList() }
    val tapNow by rememberUpdatedState<(Int) -> Unit> { tap(it) }
    val open = if (!mine) emptyList() else may.filter { it.taps.size > taps.size && it.taps.subList(0, taps.size) == taps }.map { it.taps[taps.size] }.distinct()
    val throws = open.firstOrNull() == Boards.ROLL; val passes = open.firstOrNull() == Boards.PASS
    val takes = taps.isNotEmpty() && may.any { it.gone.isNotEmpty() && it.taps.size == taps.size + 1 && it.taps.subList(0, taps.size) == taps && it.taps.last() == it.gone[0] } && g.kind == "mill"
    val other = remember(g.by, g.who, pos.turn) { Boards.seat(g, if (g.more.isNotEmpty() && g.winner == null && pos.turn != g.mine) pos.turn else g.by) ?: DiceSeat(g.who, g.name) }; val c = vm.wolfFace(other.id); fun n(side: Int) = Boards.seat(g, side)?.name ?: tr("Du", "You")
    GameTable(Modifier.fillMaxSize().background(cs.surface)) {
        Box(Modifier.fillMaxSize()) { val figures = remember(g.line, g.winner, vm.profile.characters) { listOf(Figure("me", "", "", Figure.Kind.ME, character = vm.wolfFace("me"))) + (listOf(DiceSeat(g.who, g.name)) + g.more).mapNotNull { s -> val talks = g.line.isNotEmpty() && Boards.seat(g, g.by)?.id == s.id; vm.wolfFace(s.id)?.let { Figure(s.id, s.name, NEAR, Figure.Kind.COMPANION, character = it, says = if (talks) app.velthar.ai.Voice.spokenPart(g.line) else null, does = if (talks) app.velthar.ui.street.Gesture.inside(g.line) else null) } } }
            if (vm.streetView) RoomStreet(Room.TAVERN, Math.floorMod(g.seed.toInt(), 10_000), "velthar", figures, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, {}, {}, {}, playing = true, place = tr("Taverne", "Tavern"), hour = 1f, sky = Climate.CLEAR)
            else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A2212), Color(0xFF1C120C)))), contentAlignment = Alignment.Center) { c?.let { PortraitFill(it, Modifier.fillMaxSize()) } }
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))).statusBarsPadding().padding(start = Gap.xs, end = Gap.xs, top = Gap.xs, bottom = Gap.l), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück, das Spiel wartet", "Back, the game waits"), tint = OnImage) }
                Column(Modifier.weight(1f)) { Text(Boards.name(g.kind), style = type.titleLarge, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(tr("gegen ", "against ") + (listOf(g.name) + g.more.map { it.name }).joinToString() + " · " + Boards.level(g.level), style = type.bodyMedium, color = OnImageDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                IconButton({ help = true }) { Icon(Icons.AutoMirrored.Filled.HelpOutline, tr("Regeln", "Rules"), tint = OnImage) }
                IconButton({ quit = true }) { Icon(Icons.Default.Close, tr("Aufstehen", "Leave the table"), tint = OnImage) } } }
        Surface(Modifier.fillMaxWidth(), color = cs.surfaceContainerLow) { Column(Modifier.navigationBarsPadding().inHand().padding(vertical = Gap.s), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            if (g.line.isNotEmpty()) Text(renderEmphasis((if (g.more.isEmpty()) "" else n(g.by) + ": ") + g.line, cs.onSurfaceVariant), Modifier.padding(horizontal = Gap.page), style = type.bodyMedium, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
            val last = g.moves.lastOrNull(); val from = if (last != null && last.taps[0] >= 0 && last.taps.size - (if (g.kind == "mill") last.gone.size else 0) == 2) last.taps[0] else null
            Box(Modifier.padding(horizontal = Gap.s).widthIn(max = 520.dp).fillMaxWidth().aspectRatio(ratio(g.kind))) { val dots = open.filter { it >= 0 }
                Canvas(Modifier.fillMaxSize().semantics { contentDescription = tr("Spielbrett", "Board") }.pointerInput(g.kind, turned) { detectTapGestures { near(g.kind, it, size.width.toFloat(), turned)?.let { i -> tapNow(i) } } }) {
                    drawBoard(g.kind, pos, turned, last?.let { l -> l.taps.dropLast(if (g.kind == "mill") l.gone.size else 0).filter { it >= 0 } }.orEmpty(), taps, dots, size.width, from ?: if (g.kind == "four" && last != null) last.taps[0] % 7 - 7 else null, slide.value, takes) }
                // The same board for those who listen: every field a button.
                Fields(g.kind, pos, turned, (open + taps).filter { it >= 0 }, ::tap) }
            val text = when { g.winner == Boards.DRAW -> tr("Unentschieden.", "A draw."); g.winner == g.mine -> tr("Gewonnen!", "You win!"); g.winner != null -> tr("${n(g.winner)} gewinnt.", "${n(g.winner)} wins."); !mine -> if (rules is Thrown) tr("${n(pos.turn)} ist dran.", "${n(pos.turn)}'s turn.") else tr("${g.name} überlegt …", "${g.name} is thinking …"); throws -> if (g.kind == "ludo" && last?.taps?.get(0) != Boards.PASS && g.moves.size > 1 && Boards.at(g, g.moves.size - 1).turn == g.mine) tr("Sechs! Du darfst noch einmal.", "Six! You go again.") else tr("Du bist dran. Würfle!", "Your turn. Throw!"); passes -> tr("Damit geht nichts.", "Nothing to be done with that."); g.kind == "backgammon" && pos.c[24] > 0 -> tr("Erst muss dein geschlagener Stein zurück ins Spiel.", "Your hit man has to come back in first."); takes -> tr("Mühle! Welchen Stein nimmst du?", "A mill! Which man do you take?")
                g.kind == "chess" && Chess.check(pos) -> tr("Schach! Rette deinen König.", "Check! Save your king."); g.kind == "draughts" && may.any { it.gone.isNotEmpty() } -> tr("Du musst schlagen.", "You have to capture."); g.kind == "mill" && pos.x[g.mine] > 0 -> tr("Du bist dran. Noch ${pos.x[g.mine]} zu setzen.", "Your turn. ${pos.x[g.mine]} left to place."); else -> tr("Du bist dran.", "Your turn.") }
            Row(Modifier.fillMaxWidth().padding(horizontal = Gap.page).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) { if (rules is Thrown) Dice(rules.dice(pos)); Text(text, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = type.titleMedium)
                if (mine && (throws || passes)) Button({ vm.playBoard(may[0]) }, Modifier.heightIn(min = 48.dp)) { Text(if (throws) tr("🎲 Würfeln", "🎲 Throw") else tr("Weiter", "Go on")) }
                if (g.winner == null && g.moves.size >= 2 && rules !is Thrown) IconButton({ vm.boardBack() }, enabled = mine) { Icon(Icons.AutoMirrored.Filled.Undo, tr("Zug zurücknehmen", "Take the move back")) } }
            if (g.winner != null) Row(Modifier.fillMaxWidth().padding(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Button({ vm.startBoard(g.kind, listOf(g.who) + g.more.map { it.id }, g.level, if (Boards.fixed(g.kind)) g.begins != 0 else g.mine == 1) }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Revanche", "Rematch")) }
                OutlinedButton({ vm.quitBoard(); back(); if (vm.character(g.who) != null) go(Screen.Chat(g.who)) }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Weiterreden", "Keep talking")) } }
        } } } }
/** What lies on the table and is not used yet. */
@Composable
private fun Dice(d: List<Int>) = Row(Modifier.padding(end = if (d.isEmpty()) 0.dp else Gap.m).semantics(mergeDescendants = true) { if (d.isNotEmpty()) contentDescription = tr("Gewürfelt: ", "Thrown: ") + d.joinToString() }, horizontalArrangement = Arrangement.spacedBy(6.dp)) { d.forEachIndexed { i, v -> Canvas(Modifier.size(34.dp)) { die(v, center, size.width * 0.84f, if (i % 2 == 0) -6f else 7f) } } }

private fun ratio(kind: String) = when (kind) { "four" -> 7f / 6f; "halma" -> 1f / 1.1f; "backgammon" -> 1.12f; else -> 1f }
/** Backgammon: the column of a field, counted from the left with the bar in the middle and the tray on the right, and whether it is in the lower half. */
private fun column(i: Int): Pair<Int, Boolean> = when (i) { 24 -> 6 to true; 25 -> 6 to false; 26 -> 13 to true; 27 -> 13 to false; in 0..5 -> 12 - i to true; in 6..11 -> 11 - i to true; in 12..17 -> i - 12 to false; else -> i - 11 to false }
/** The middle of field [i], on a board that is [w] wide. */
private fun spot(kind: String, i: Int, w: Float, turned: Boolean): Offset = when (kind) { "four" -> Offset((i % 7 + 0.5f) * w / 7, (i / 7 + 0.5f) * w / 7); "halma" -> Halma.SPOT[i].let { (r, x) -> Offset(w / 2 + x * w / 28.5f, w * 0.062f + r * w / 16.45f) }; "ludo" -> Ludo.SPOT[i].let { (x, y) -> Offset((x + 0.75f) * w / 11.5f, (y + 0.75f) * w / 11.5f) }; "backgammon" -> column(i).let { (c, low) -> val h = w / 1.12f; Offset((c + 0.5f) * w / 14, if (low) h * 0.78f else h * 0.22f) }
    "mill" -> Mill.SPOT[i].let { (x, y) -> Offset((x + 0.7f) * w / 7.4f, (y + 0.7f) * w / 7.4f) }; else -> { val at = if (turned) 63 - i else i; val e = w * 0.03f; val f = (w - 2 * e) / 8; Offset(e + (at % 8 + 0.5f) * f, e + (at / 8 + 0.5f) * f) } }
private fun fields(kind: String) = when (kind) { "four" -> 42; "mill" -> 24; "halma" -> 121; "ludo" -> 72; "backgammon" -> 28; else -> 64 }
private fun near(kind: String, at: Offset, w: Float, turned: Boolean): Int? = if (kind == "backgammon") (0..27).first { val (c, low) = column(it); c == (at.x / w * 14).toInt().coerceIn(0, 13) && low == (at.y > w / 1.12f / 2) } else (0 until fields(kind)).minByOrNull { (spot(kind, it, w, turned) - at).getDistance() }?.takeIf { (spot(kind, it, w, turned) - at).getDistance() < w / 8 }

/** Fields you can use now, as things a screen reader finds. */
@Composable
private fun Fields(kind: String, p: Pos, turned: Boolean, use: List<Int>, tap: (Int) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) { val w = constraints.maxWidth.toFloat(); val d = androidx.compose.ui.platform.LocalDensity.current; use.distinct().forEach { i -> val o = spot(kind, i, w, turned); val s = with(d) { (w / 8).toDp() }
    Box(Modifier.offset(with(d) { o.x.toDp() } - s / 2, with(d) { o.y.toDp() } - s / 2).size(s).semantics { role = Role.Button; contentDescription = called(kind, i) + (piece(kind, p.c[i])?.let { ", $it" } ?: ""); onClick { tap(i); true } }) } }
private fun called(kind: String, i: Int) = when (kind) { "four" -> tr("Spalte ${i % 7 + 1}", "Column ${i % 7 + 1}"); "mill", "halma", "ludo" -> tr("Feld ${i + 1}", "Field ${i + 1}"); "backgammon" -> when (i) { 24, 25 -> tr("Bar", "Bar"); 26, 27 -> tr("Abtragen", "Bear off"); else -> tr("Punkt ${i + 1}", "Point ${i + 1}") }; else -> "${'A' + i % 8}${8 - i / 8}" }
private fun piece(kind: String, q: Int): String? = if (q == 0) null else (if (q > 0) tr("hell: ", "light: ") else tr("dunkel: ", "dark: ")) + if (kind == "chess") when (abs(q)) { 1 -> tr("Bauer", "pawn"); 2 -> tr("Springer", "knight"); 3 -> tr("Läufer", "bishop"); 4 -> tr("Turm", "rook"); 5 -> tr("Dame", "queen"); else -> tr("König", "king") } else if (kind == "draughts" && abs(q) == 2) tr("Dame", "king") else tr("Stein", "piece")

private val Glow = Color(0xFFF0B84A)
/** The whole board. [from]: where the last piece came from, it is [t] of the way; for four in a row a field above the column. */
private fun DrawScope.drawBoard(kind: String, p: Pos, turned: Boolean, last: List<Int>, taps: List<Int>, open: List<Int>, w: Float, from: Int?, t: Float, takes: Boolean = false) {
    fun at(i: Int) = spot(kind, i, w, turned)
    val moved = last.lastOrNull()
    fun place(i: Int): Offset = if (i != moved || from == null || t >= 1f) at(i) else if (kind == "four") Offset(at(i).x, at(i).y - (1 - t * t) * (at(i).y + w / 14)) else at(from) + (at(i) - at(from)) * t
    val order = (0 until fields(kind)).filter { p.c[it] != 0 }.sortedBy { it == moved }
    when (kind) {
        "halma" -> star(p, last, taps, open, w, order, ::at, ::place); "ludo" -> ludo(p, last, taps, open, w, order, ::at, ::place); "backgammon" -> points(p, last, taps, open, w, from, t)
        "four" -> { val r = w / 14; val h = w * 6 / 7; drawRoundRect(Color(0xFF14100D), size = Size(w, h), cornerRadius = CornerRadius(w * 0.04f)); order.forEach { disc(place(it), r * 0.86f, if (p.c[it] > 0) Color(0xFFE8B33C) else Color(0xFFC23B3F)) }
            val front = Path().apply { fillType = PathFillType.EvenOdd; addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, CornerRadius(w * 0.04f))); for (i in 0..41) addOval(Rect(at(i), r * 0.78f)) }
            drawPath(front, Brush.verticalGradient(listOf(Color(0xFF3D6FB0), Color(0xFF274C80)), 0f, h)); for (i in 0..41) drawCircle(Color.Black.copy(alpha = 0.35f), r * 0.78f, at(i), style = Stroke(w * 0.006f))
            Four.row(p.c)?.forEach { drawCircle(Color.White, r * 0.6f, at(it), style = Stroke(w * 0.012f)) }; open.forEach { drawCircle(Glow.copy(alpha = 0.55f), r * 0.2f, at(it)) } }
        "mill" -> { wood(w); val line = Color(0xFF3B2412); Mill.LINES.forEach { l -> drawLine(line, at(l[0]), at(l[2]), w * 0.009f) }; for (i in 0..23) drawCircle(line, w * 0.016f, at(i))
            open.forEach { if (takes) drawCircle(Color(0xFFD8453B), w * 0.062f, at(it), style = Stroke(w * 0.014f)) else if (p.c[it] == 0) drawCircle(Glow, w * 0.024f, at(it)) }
            // The man you are about to place or move already lies there while you choose what to take.
            order.forEach { if (!(takes && taps.size == 2 && it == taps[0])) disc(place(it), w * 0.052f, if (p.c[it] > 0) Ivory else Walnut) }; if (takes) disc(at(taps.last()), w * 0.052f, if (p.turn == 0) Ivory else Walnut)
            taps.forEach { drawCircle(Glow, w * 0.062f, at(it), style = Stroke(w * 0.012f)) }; if (taps.isEmpty()) last.forEach { drawCircle(Glow.copy(alpha = 0.7f), w * 0.06f, at(it), style = Stroke(w * 0.007f)) } }
        else -> { wood(w); val e = w * 0.03f; val f = (w - 2 * e) / 8
            for (i in 0..63) { val o = at(i) - Offset(f / 2, f / 2); val dark = (i / 8 + i % 8) % 2 == 1; drawRect(if (dark) Color(0xFF8A5A34) else Color(0xFFE9CFA2), o, Size(f, f)); if (i in last) drawRect(Glow.copy(alpha = 0.34f), o, Size(f, f)); if (i in taps) drawRect(Glow.copy(alpha = 0.7f), o, Size(f, f)) }
            if (kind == "chess") { val k = p.c.indexOf(if (p.turn == 0) 6 else -6); if (Chess.check(p)) drawCircle(Brush.radialGradient(listOf(Color(0xFFE0392F), Color.Transparent), at(k), f * 0.62f), f * 0.62f, at(k)) }
            order.forEach { i -> val q = p.c[i]; if (kind == "chess") figure(abs(q), q > 0, place(i), f) else { disc(place(i), f * 0.38f, if (q > 0) Ivory else Walnut); if (abs(q) == 2) crown(place(i), f * 0.4f, if (q > 0) Color(0xFF9A6A1C) else Color(0xFFF0C766)) } }
            open.forEach { if (taps.isEmpty()) { if (kind == "draughts") drawCircle(Glow, f * 0.42f, at(it), style = Stroke(f * 0.05f)) } else if (p.c[it] != 0) drawCircle(Glow, f * 0.45f, at(it), style = Stroke(f * 0.08f)) else drawCircle(Color(0xCC2E1A0C), f * 0.14f, at(it)) } } } }
private val Ivory = Color(0xFFF3E6CC); private val Walnut = Color(0xFF3A2318)
private fun DrawScope.wood(w: Float) { drawRoundRect(Brush.linearGradient(listOf(Color(0xFFB07A45), Color(0xFF8F5D31), Color(0xFFA87242)), Offset.Zero, Offset(w, w)), size = Size(w, w), cornerRadius = CornerRadius(w * 0.025f)); for (i in 0..13) drawLine(Color(0x18200F04), Offset(0f, w * (i * 0.073f + 0.02f)), Offset(w, w * (i * 0.073f + 0.02f + (i % 3 - 1) * 0.012f)), w * 0.004f) }
/** A turned wooden piece: an edge, a shine, two grooves. */
private fun DrawScope.disc(o: Offset, r: Float, c: Color) { drawCircle(Color.Black.copy(alpha = 0.32f), r * 1.03f, o + Offset(r * 0.06f, r * 0.14f)); drawCircle(lerp(c, Color.Black, 0.42f), r, o); drawCircle(Brush.radialGradient(listOf(lerp(c, Color.White, 0.32f), c), o - Offset(r * 0.3f, r * 0.4f), r * 1.5f), r * 0.93f, o - Offset(0f, r * 0.05f)); for (k in listOf(0.7f, 0.4f)) drawCircle(lerp(c, if (c.luminance() > 0.4f) Color.Black else Color.White, 0.24f), r * k, o - Offset(0f, r * 0.05f), style = Stroke(r * 0.06f)) }
private fun DrawScope.crown(o: Offset, r: Float, c: Color) { val p = Path().apply { moveTo(o.x - r * 0.5f, o.y + r * 0.3f); lineTo(o.x - r * 0.58f, o.y - r * 0.28f); lineTo(o.x - r * 0.24f, o.y); lineTo(o.x, o.y - r * 0.44f); lineTo(o.x + r * 0.24f, o.y); lineTo(o.x + r * 0.58f, o.y - r * 0.28f); lineTo(o.x + r * 0.5f, o.y + r * 0.3f); close() }; drawPath(p, c) }

/** The chess pieces, drawn on a 100 by 100 field; index 1 pawn … 6 king. */
private val SHAPES: List<Path> by lazy { listOf(
    "M50 17 a13 13 0 0 1 9 22 q-1 3 3 4 v5 h-6 q0 16 12 26 h-36 q12 -10 12 -26 h-6 v-5 q4 -1 3 -4 a13 13 0 0 1 9 -22 z M27 77 h46 v10 h-46 z",
    "M31 74 q0 -17 14 -27 q-8 0 -13 5 q-4 5 -9 1 q-5 -4 -1 -10 l12 -17 q3 -5 10 -7 l1 -9 l8 7 q22 5 22 38 q0 11 -2 19 z M25 77 h52 v10 h-52 z",
    "M50 9 a5 5 0 0 1 3 9 q15 13 15 26 q0 8 -7 13 v5 h-5 q1 8 9 12 h-30 q8 -4 9 -12 h-5 v-5 q-7 -5 -7 -13 q0 -13 15 -26 a5 5 0 0 1 3 -9 z M26 77 h48 v10 h-48 z",
    "M27 17 h10 v7 h8 v-7 h10 v7 h8 v-7 h10 v17 l-8 7 v24 l6 9 h-42 l6 -9 v-24 l-8 -7 z M24 77 h52 v10 h-52 z",
    "M50 11 a5 5 0 0 1 3 9 l8 22 l11 -18 a5 5 0 1 1 5 2 l-8 37 l2 11 h-42 l2 -11 l-8 -37 a5 5 0 1 1 5 -2 l11 18 l8 -22 a5 5 0 0 1 3 -9 z M25 77 h50 v10 h-50 z",
    "M46 6 h8 v7 h7 v7 h-7 v8 q6 2 8 8 q14 -7 19 4 q4 12 -12 25 l2 9 h-42 l2 -9 q-16 -13 -12 -25 q5 -11 19 -4 q2 -6 8 -8 v-8 h-7 v-7 h7 z M25 77 h50 v10 h-50 z",
).map { androidx.compose.ui.graphics.vector.PathParser().parsePathString(it).toPath() } }
private fun DrawScope.figure(kind: Int, light: Boolean, o: Offset, f: Float) { val s = f * 0.94f / 100; val body = if (light) listOf(Color(0xFFFFF8E8), Color(0xFFDDC6A0)) else listOf(Color(0xFF5B3A2A), Color(0xFF22130C)); val edge = if (light) Color(0xFF3B2412) else Color(0xFFE7C894); val p = SHAPES[kind - 1]
    drawOval(Color.Black.copy(alpha = 0.28f), Offset(o.x - f * 0.27f, o.y + f * 0.27f), Size(f * 0.58f, f * 0.16f))
    withTransform({ translate(o.x - 50 * s, o.y - 50 * s); scale(s, s, Offset.Zero) }) { drawPath(p, Color(if (light) 0xFF3B2412 else 0xFF160B06), style = Stroke(if (light) 7f else 9f, join = StrokeJoin.Round)); if (!light) drawPath(p, edge, style = Stroke(4.5f, join = StrokeJoin.Round)); drawPath(p, Brush.horizontalGradient(body, 24f, 78f))
        if (kind == 2) drawCircle(edge, 3f, Offset(44f, 33f)); if (kind == 3) drawLine(edge, Offset(50f, 30f), Offset(58f, 42f), 4f); if (kind == 5 || kind == 6) drawLine(edge, Offset(33f, 65f), Offset(67f, 65f), 3f); if (kind == 4) drawLine(edge, Offset(36f, 40f), Offset(64f, 40f), 3f) } }

/** Halma: a star of holes in the wood, its two points in the colours of the players. */
private fun DrawScope.star(p: Pos, last: List<Int>, taps: List<Int>, open: List<Int>, w: Float, order: List<Int>, at: (Int) -> Offset, place: (Int) -> Offset) { val r = w * 0.029f
    fun tri(a: Int, b: Int, c: Int, col: Color) { val m = (at(a) + at(b) + at(c)) / 3f; fun out(i: Int) = m + (at(i) - m) * if (col == WoodLight) 1.1f else 1.2f
        val q = Path().apply { out(a).let { moveTo(it.x, it.y) }; out(b).let { lineTo(it.x, it.y) }; out(c).let { lineTo(it.x, it.y) }; close() }
        drawPath(q, col); drawPath(q, Color(0xFF3B2412), style = Stroke(w * 0.006f, join = StrokeJoin.Round)) }
    tri(0, 98, 110, WoodLight); tri(120, 10, 22, WoodLight); tri(0, 6, 9, Color(0xFF7D4A33)); tri(120, 111, 114, Color(0xFFDDBB86))
    for (i in 0..120) drawCircle(Color(0x66301A0A), r * 0.62f, at(i)); (if (taps.isEmpty()) last else emptyList()).forEach { drawCircle(Glow.copy(alpha = 0.45f), r * 1.15f, at(it)) }
    open.forEach { if (taps.isNotEmpty()) drawCircle(Glow, r * 0.66f, at(it)) }; order.forEach { disc(place(it), r, if (p.c[it] > 0) Ivory else Color(0xFF7E2E33)) }; taps.forEach { drawCircle(Glow, r * 1.2f, at(it), style = Stroke(w * 0.01f)) } }

private val WoodLight = Color(0xFFB98149)
private val Four4 = listOf(Color(0xFFE5B13A), Color(0xFF3C8F5A), Color(0xFFC8433F), Color(0xFF3B6FB6))
private fun DrawScope.ludo(p: Pos, last: List<Int>, taps: List<Int>, open: List<Int>, w: Float, order: List<Int>, at: (Int) -> Offset, place: (Int) -> Offset) { val r = w * 0.036f; drawRoundRect(Color(0xFFF1DFB8), size = Size(w, w), cornerRadius = CornerRadius(w * 0.03f)); drawRoundRect(Color(0xFF8F5D31), size = Size(w, w), cornerRadius = CornerRadius(w * 0.03f), style = Stroke(w * 0.02f))
    for (i in 0..39) drawLine(Color(0xFF3B2412), at(i), at((i + 1) % 40), w * 0.005f)
    for (i in 0..71) { val c = if (i < 40) (if (i % 10 == 0) Four4[i / 10] else Color(0xFFFFFAEE)) else lerp(Four4[(i - 40) / 4 % 4], Color.White, 0.45f); drawCircle(if (i in last && taps.isEmpty()) lerp(c, Glow, 0.6f) else c, r, at(i)); drawCircle(Color(0xFF3B2412), r, at(i), style = Stroke(w * 0.005f)) }
    order.forEach { pawn(place(it), r * 1.28f, Four4[p.c[it] - 1]) }; open.forEach { if (it !in taps) drawCircle(Color(0xFF22130C), r * 1.32f, at(it), style = Stroke(w * 0.011f)) } }
/** The little cone with a head that everybody knows. */
private fun DrawScope.pawn(o: Offset, r: Float, c: Color) { drawOval(Color.Black.copy(alpha = 0.3f), Offset(o.x - r * 0.72f, o.y + r * 0.3f), Size(r * 1.6f, r * 0.62f)); val q = Path().apply { moveTo(o.x - r * 0.68f, o.y + r * 0.55f); quadraticTo(o.x, o.y + r * 0.95f, o.x + r * 0.68f, o.y + r * 0.55f); lineTo(o.x + r * 0.16f, o.y - r * 0.6f); lineTo(o.x - r * 0.16f, o.y - r * 0.6f); close() }; val edge = lerp(c, Color.Black, 0.55f)
    drawPath(q, Brush.horizontalGradient(listOf(lerp(c, Color.White, 0.3f), c, lerp(c, Color.Black, 0.3f)), o.x - r * 0.7f, o.x + r * 0.7f)); drawPath(q, edge, style = Stroke(r * 0.09f)); val h = Offset(o.x, o.y - r * 0.62f); drawCircle(Brush.radialGradient(listOf(lerp(c, Color.White, 0.55f), c), h - Offset(r * 0.14f, r * 0.16f), r * 0.6f), r * 0.42f, h); drawCircle(edge, r * 0.42f, h, style = Stroke(r * 0.09f)) }

private fun DrawScope.points(p: Pos, last: List<Int>, taps: List<Int>, open: List<Int>, w: Float, from: Int?, t: Float) { val h = w / 1.12f; val u = w / 14; val r = u * 0.44f; val e = h * 0.025f; drawRoundRect(Color(0xFF5A3420), size = Size(w, h), cornerRadius = CornerRadius(w * 0.02f)); drawRect(Color(0xFF2F4A3C), Offset(0f + e / 2, e), Size(u * 6 - e / 2, h - 2 * e)); drawRect(Color(0xFF2F4A3C), Offset(u * 7, e), Size(u * 6, h - 2 * e)); drawRect(Color(0xFF3B2114), Offset(u * 13 + e / 2, e), Size(u - e, h - 2 * e))
    for (i in 0..23) { val (c, low) = column(i); val x = c * u; val y = if (low) h - e else e; val tip = if (low) h * 0.57f else h * 0.43f; val q = Path().apply { moveTo(x + u * 0.04f, y); lineTo(x + u * 0.96f, y); lineTo(x + u / 2, tip); close() }; drawPath(q, if (i % 2 == 0) Color(0xFFD9B27C) else Color(0xFF9A4A36)); if (i in last && taps.isEmpty()) drawPath(q, Glow.copy(alpha = 0.35f)) }
    /** Where the [n]th man on field [i] lies when [all] lie there. */
    fun lie(i: Int, n: Int, all: Int): Offset { val (c, low) = column(i); val room = h * 0.4f - r * 2; val step = if (all > 1) minOf(r * 1.96f, room / (all - 1)) else 0f; val y = e + r * 1.06f + n * step + if (i == 24 || i == 25) h * 0.1f else 0f; return Offset((c + 0.5f) * u, if (low) h - y else y) }
    val to = last.lastOrNull(); fun tint(side: Boolean) = if (side) Ivory else Color(0xFF3A2318)
    for (i in 0..27) { val q = p.c[i]; val n = abs(q); if (i > 25) { repeat(n) { k -> val y = e * 1.6f + k * h * 0.0275f; drawRoundRect(tint(q > 0), Offset(u * 13 + e, if (i == 26) h - y - h * 0.022f else y), Size(u - 2 * e, h * 0.022f), CornerRadius(3f)) }; continue }
        repeat(n) { k -> val end = lie(i, k, n); val o = if (i == to && k == n - 1 && from != null && t < 1f) lie(from, abs(p.c[from]), abs(p.c[from]) + 1).let { it + (end - it) * t } else end; disc(o, r, tint(q > 0)) } }
    open.forEach { i -> val n = abs(p.c[i]); val (c, low) = column(i); if (taps.isEmpty()) drawCircle(Glow, r * 1.02f, lie(i, n - 1, n), style = Stroke(w * 0.007f)) else drawCircle(Glow, r * 0.42f, if (i > 25) Offset((c + 0.5f) * u, if (low) h * 0.55f else h * 0.45f) else lie(i, n, n + 1)) }
    taps.forEach { i -> val n = abs(p.c[i]); if (n > 0) drawCircle(Glow, r * 1.05f, lie(i, n - 1, n), style = Stroke(w * 0.011f)) } }
