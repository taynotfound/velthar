package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.ai.Prompts
import app.velthar.ai.Voice
import app.velthar.data.*
import app.velthar.game.Guess
import app.velthar.ui.street.Climate
import app.velthar.ui.street.Gesture
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin

/** Who is it? Ten faces on the table, and you ask your way to the right one (game/Guess.kt). */
@Composable
fun GuessScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) { val g = vm.guess; if (g == null) AskWhom(vm, with, back) else AtTheBoard(vm, g, back, go) }

@Composable
private fun AskWhom(vm: AppViewModel, with: List<String>, back: () -> Unit) { val type = MaterialTheme.typography; val folk = remember(vm.profile.characters) { vm.wolfFolk().sortedByDescending { it.affection } }
    var who by rememberSaveable { mutableStateOf((with.filter { id -> folk.any { it.id == id } }.ifEmpty { folk.map { it.id } }).take(1)) }
    Scaffolded(tr("Wer ist es?", "Who is it?"), back, bottom = { Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
        Button({ who.firstOrNull()?.let { vm.startGuess(it) } }, Modifier.weight(1f).heightIn(min = 56.dp), enabled = who.isNotEmpty()) { Text(tr("Ich rate", "I guess")) }
        FilledTonalButton({ who.firstOrNull()?.let { vm.startGuess(it, mine = true) } }, Modifier.weight(1f).heightIn(min = 56.dp), enabled = who.isNotEmpty()) { Text(tr("Ich denke mir wen", "I think of one")) } } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Text(tr("Zehn Gesichter liegen auf dem Tisch, und dein Gegenüber denkt an eines davon. Frag, was du willst, solange Ja oder Nein passt, und dreh um, wer ausscheidet.", "Ten faces lie on the table and the other one thinks of one of them. Ask whatever you like as long as yes or no fits, and turn over whoever is out."), style = type.bodyLarge)
            Text(tr("${Guess.ASKS} Fragen, ${Guess.TRIES} Versuche. Zwei Fragen kosten eine Nachricht. Oder umgekehrt: Du denkst an jemanden, und dein Gegenüber hat ${Guess.THEIRS} Fragen.", "${Guess.ASKS} questions, ${Guess.TRIES} tries. Two questions cost one message. Or the other way round: you think of somebody and they have ${Guess.THEIRS} questions."), style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tr("Mit wem?", "With whom?"), style = type.titleMedium); PickFolk(folk, who, 2) { now -> who = now.takeLast(1) }; Spacer(Modifier.height(Gap.m)) } } }

private val IDEAS get() = listOf(tr("Ist es eine Frau?", "Is it a woman?"), tr("Ist es ein Mensch?", "Are they human?"), tr("Kann die Person zaubern?", "Can they do magic?"), tr("Magst du die Person?", "Do you like them?"), tr("Würde die Person etwas stehlen?", "Would they steal something?"), tr("Trägt die Person Waffen?", "Do they carry weapons?"), tr("Redet die Person viel?", "Do they talk a lot?"))
private val GOOD = Color(0xFF4FA977); private val BAD = Color(0xFFE0566B); private val HALF = Color(0xFFD9A441)

@Composable
private fun AtTheBoard(vm: AppViewModel, g: GuessGame, back: () -> Unit, go: (Screen) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val busy = vm.guessBusy; val c = vm.character(g.who); val left = Guess.left(g)
    var quit by remember { mutableStateOf(false) }; var flat by remember { mutableStateOf(false) }; var naming by rememberSaveable(g.seed) { mutableStateOf(false) }; var chosen by rememberSaveable(g.seed, g.missed.size) { mutableStateOf<String?>(null) }
    var text by rememberSaveable(g.seed) { mutableStateOf("") }; var about by remember { mutableStateOf<Character?>(null) }
    LaunchedEffect(c == null) { if (c == null) { vm.quitGuess(); back() } }; BackHandler { back() }
    if (quit) SureDialog(tr("Aufhören?", "Stop?"), tr("Das Spiel ist dann vorbei.", "The game will be over."), tr("Aufhören", "Stop"), { quit = false }) { vm.quitGuess(); back() }
    about?.let { a -> AlertDialog({ about = null }, confirmButton = { TextButton({ about = null }) { Text(tr("Gut", "OK")) } }, icon = { CharacterAvatar(a, 96.dp) }, title = { Text(a.name, textAlign = TextAlign.Center) }, text = { Text(a.categories["Aussehen"].orEmpty().ifBlank { a.tagline }) }) }
    val secret = vm.face(g.secret); val last = g.asked.lastOrNull()
    val line = when { busy -> ""; g.mine -> if (g.over) g.line.ifBlank { secret?.name.orEmpty() } else if (g.secret.isBlank()) tr("*verschränkt die Arme* Denk an jemanden. Ich finde es heraus.", "*folds arms* Think of somebody. I will find out.") else listOf(g.line, g.ask.takeIf { it.isNotBlank() }?.let { "**$it**" }.orEmpty()).filter { it.isNotBlank() }.joinToString(" "); g.over -> if (g.won) tr("*klatscht* Ja! ${secret?.name}. Wie hast du das gemacht?", "*claps* Yes! ${secret?.name}. How did you do that?") else tr("*grinst* Es war ${secret?.name}.", "*grins* It was ${secret?.name}.")
        last == null -> tr("*lehnt sich zurück* Ich denke an jemanden. Frag.", "*leans back* I am thinking of somebody. Ask."); else -> last.says.ifBlank { Guess.word(last.a) + "." } }
    fun ask(q: String) { if (q.isBlank() || busy) return; if (Prompts.signal(q, vm.profile.filters.safeword) > 1) { vm.quitGuess(); vm.celebrate("🫂", tr("Wir hören auf. Alles gut.", "We stop here. All is well.")); back(); return }; vm.askGuess(q); text = "" }
    Column(Modifier.fillMaxSize().background(cs.surface).imePadding()) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (c != null && vm.streetView && !flat) { val here = remember(c, line) { listOf(Figure(c.id, g.name, NEAR, Figure.Kind.COMPANION, character = c, does = Gesture.inside(line), talks = Voice.spokenPart(line))) }
                RoomStreet(Room.TAVERN, Math.floorMod(g.seed.toInt(), 10_000), "velthar", here, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, {}, {}, {}, place = tr("Taverne", "Tavern"), hour = 1f, sky = Climate.CLEAR, call = { flat = true })
            } else if (c != null) PortraitFill(c, Modifier.fillMaxSize())
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))).statusBarsPadding().padding(start = Gap.xs, end = Gap.xs, top = Gap.xs, bottom = Gap.l), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück, das Spiel wartet", "Back, the game waits"), tint = OnImage) }
                Column(Modifier.weight(1f)) { Text(tr("Wer ist es?", "Who is it?"), style = type.titleMedium, color = OnImage)
                    Text(if (g.mine && !g.over) (if (g.secret.isBlank()) tr("Du denkst dir jemanden", "You think of somebody") else tr("${g.name} hat noch $left Fragen", "${g.name} has $left questions left")) else if (left == 1 && !g.over) tr("Noch eine Frage", "One question left") else if (g.over) (if (g.asked.size == 1) tr("Nach einer Frage", "After one question") else tr("Nach ${g.asked.size} Fragen", "After ${g.asked.size} questions")) else tr("Noch $left Fragen", "$left questions left"), style = type.bodyMedium, color = OnImageDim) }
                IconButton({ quit = true }) { Icon(Icons.Default.Close, tr("Aufhören", "Stop"), tint = OnImage) } }
            if (line.isNotBlank()) Text(renderEmphasis(line, OnImageDim), Modifier.align(Alignment.BottomCenter).padding(Gap.m).background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(16.dp)).padding(horizontal = Gap.m, vertical = Gap.s).semantics { liveRegion = LiveRegionMode.Polite }, style = type.bodyLarge, color = OnImage, textAlign = TextAlign.Center) }
        Surface(Modifier.fillMaxWidth(), color = cs.surfaceContainerLow) { Column(Modifier.navigationBarsPadding().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.64f).dp).verticalScroll(rememberScrollState()).padding(vertical = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Text(when { g.mine && !g.over -> if (g.secret.isBlank()) tr("Tipp an, an wen du denkst. Halten: Wer ist das?", "Tap whom you are thinking of. Hold: who is that?") else tr("Nur du weißt, wer es ist", "Only you know who it is"); g.over -> tr("Aufgedeckt", "Revealed"); naming -> tr("Tipp an, wer es ist", "Tap who it is"); else -> tr("Tipp an, wer ausscheidet. Halten: Wer ist das?", "Tap whoever is out. Hold: who is that?") }, Modifier.fillMaxWidth().padding(horizontal = Gap.page), style = type.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            Column(Modifier.padding(horizontal = Gap.m), verticalArrangement = Arrangement.spacedBy(6.dp)) { g.board.chunked(5).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { id -> val p = remember(id) { vm.face(id) }
                if (p == null) Spacer(Modifier.weight(1f)) else Card(p, Modifier.weight(1f), down = if (g.over) id != g.secret else id in g.down, on = if (g.over || g.mine && g.secret.isNotBlank()) id == g.secret else if (g.mine) chosen == id else naming && chosen == id, hold = { about = p }) { if (g.over || g.mine && g.secret.isNotBlank()) about = p else if (g.mine) chosen = id else if (naming) { if (id !in g.missed) chosen = id } else vm.flipGuess(id) } }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) } } } }
            Column(Modifier.padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                if (g.over) { Button({ val id = g.who; vm.quitGuess(); back(); go(Screen.Chat(id)) }, Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text(tr("Weiterreden", "Keep talking")) }
                    Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { OutlinedButton({ val id = g.who; val mine = g.mine; vm.quitGuess(); vm.startGuess(id, mine) }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Noch einmal", "Again")) }; TextButton({ vm.quitGuess(); back() }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Aufstehen", "Leave the table")) } } }
                else if (g.mine) { val who = chosen?.let(vm::face)
                    if (g.secret.isBlank()) Button({ chosen?.let(vm::chooseGuess) }, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = who != null, colors = tellingButton()) { Text(if (who == null) tr("An wen denkst du?", "Whom are you thinking of?") else tr("Ich denke an ${who.name.callName()}", "I am thinking of ${who.name.callName()}")) }
                    else if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = Gap.m))
                    else if (g.ask.isNotBlank()) { Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Button({ vm.replyGuess(GuessTurn.YES) }, Modifier.weight(1f).heightIn(min = 54.dp)) { Text(tr("Ja", "Yes")) }; Button({ vm.replyGuess(GuessTurn.NO) }, Modifier.weight(1f).heightIn(min = 54.dp)) { Text(tr("Nein", "No")) } }
                        Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { FilledTonalButton({ vm.replyGuess(GuessTurn.PARTLY) }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Teils", "Partly")) }; FilledTonalButton({ vm.replyGuess(GuessTurn.UNSURE) }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Weiß nicht", "Not sure")) } } }
                    else { if (g.missed.isNotEmpty()) Text(tr("Falsch! ${vm.face(g.missed.last())?.name.orEmpty()} ist es nicht.", "Wrong! It isn't ${vm.face(g.missed.last())?.name.orEmpty()}."), Modifier.fillMaxWidth(), style = type.titleMedium, textAlign = TextAlign.Center)
                        Button({ vm.theirGuess() }, Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text(tr("Weiter, ${g.name}", "Go on, ${g.name}")) } } }
                else if (naming || left <= 0) { LaunchedEffect(Unit) { naming = true }; val who = chosen?.let(vm::face)
                    Button({ chosen?.let(vm::nameGuess) }, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = who != null && !busy, colors = tellingButton()) { Text(if (who == null) tr("Wer ist es?", "Who is it?") else tr("Es ist ${who.name.callName()}!", "It is ${who.name.callName()}!")) }
                    if (left > 0) TextButton({ naming = false }, Modifier.fillMaxWidth()) { Text(tr("Doch noch eine Frage", "One more question")) } }
                else { if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    OutlinedTextField(text, { text = it.take(Guess.LONG) }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Hat die Person …?", "Does the person …?")) }, shape = RoundedCornerShape(24.dp), maxLines = 3, enabled = !busy, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { ask(text) }),
                        trailingIcon = { IconButton({ ask(text) }, enabled = text.isNotBlank() && !busy) { Icon(Icons.AutoMirrored.Filled.Send, tr("Fragen", "Ask")) } })
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { IDEAS.filter { i -> g.asked.none { it.q == i } }.forEach { i -> SuggestionChip({ ask(i) }, { Text(i) }, enabled = !busy) } }
                    FilledTonalButton({ naming = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) { Text(tr("Ich weiß es!", "I know!")) } }
                g.asked.asReversed().forEach { t -> Row(verticalAlignment = Alignment.CenterVertically) { val color = when (t.a) { GuessTurn.YES -> GOOD; GuessTurn.NO -> BAD; GuessTurn.PARTLY -> HALF; else -> cs.outline }
                    Text(Guess.word(t.a), Modifier.widthIn(min = 56.dp).background(color.copy(alpha = 0.24f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp), style = type.labelLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center); Spacer(Modifier.width(Gap.s)); Text(t.q, style = type.bodyMedium) } } } } } } }

/** A face on the table; turned over, only the back is left. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Card(c: Character, modifier: Modifier, down: Boolean, on: Boolean, hold: () -> Unit, click: () -> Unit) { val turn by animateFloatAsState(if (down) 180f else 0f, label = "card"); val shape = RoundedCornerShape(12.dp); val name = c.name.callName(); val cs = MaterialTheme.colorScheme
    val state = if (down) tr("umgedreht", "turned over") else if (on) tr("gewählt", "chosen") else tr("offen", "open")
    Box(modifier.aspectRatio(0.72f).graphicsLayer { rotationY = turn; cameraDistance = 14f * density }.clip(shape).then(if (on) Modifier.border(3.dp, cs.primary, shape) else Modifier).combinedClickable(onLongClickLabel = tr("Wer ist das?", "Who is that?"), onLongClick = hold, onClick = click).semantics(mergeDescendants = true) { contentDescription = name; stateDescription = state }) {
        if (turn < 90f) { PortraitFill(c, Modifier.fillMaxSize(), 220); Text(name, Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))).padding(start = 3.dp, end = 3.dp, top = 12.dp, bottom = 3.dp), style = MaterialTheme.typography.labelMedium, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
        else Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }.background(Brush.linearGradient(listOf(Color(0xFF3B2A4A), Color(0xFF1C2338)))).padding(6.dp).border(1.dp, Color(0x55F3C877), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) { Text(name, style = MaterialTheme.typography.labelSmall, color = Color(0xFFBFB3CF), maxLines = 1, overflow = TextOverflow.Ellipsis) } } }
