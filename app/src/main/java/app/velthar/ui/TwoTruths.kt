package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.ai.Prompts
import app.velthar.ai.Voice
import app.velthar.data.*
import app.velthar.game.Truths
import app.velthar.game.Truths.now
import app.velthar.ui.street.Climate
import app.velthar.ui.street.Gesture
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin

/** Two truths and a lie, face to face in the tavern (game/Truths.kt). */
@Composable
fun TruthsScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) { val g = vm.truths; if (g == null) WithWhom(vm, with, back) else FaceToFace(vm, g, back, go) }

@Composable
private fun WithWhom(vm: AppViewModel, with: List<String>, back: () -> Unit) { val type = MaterialTheme.typography; val folk = remember(vm.profile.characters) { vm.wolfFolk().sortedByDescending { it.affection } }
    var who by rememberSaveable { mutableStateOf((with.filter { id -> folk.any { it.id == id } }.ifEmpty { folk.map { it.id } }).take(1)) }
    Scaffolded(tr("Zwei Wahrheiten, eine Lüge", "Two truths and a lie"), back, bottom = { Button({ who.firstOrNull()?.let { vm.startTruths(it) } }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp), enabled = who.isNotEmpty()) { Text(tr("Fangen wir an", "Let's begin")) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Text(tr("Ihr erzählt euch abwechselnd drei Dinge über euch. Zwei stimmen, eines ist erfunden. Wer findet die Lüge des anderen?", "You take turns telling three things about yourselves. Two are true, one is made up. Who finds the other's lie?"), style = type.bodyLarge)
            Text(tr("Zwei Runden. Was stimmt, merkt ihr euch: Es kann später im Gespräch wieder auftauchen.", "Two rounds. What is true will be remembered and may come up again when you talk."), style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tr("Mit wem?", "With whom?"), style = type.titleMedium); PickFolk(folk, who, 2) { now -> who = now.takeLast(1) }; Spacer(Modifier.height(Gap.m)) } } }

private val LIE = Color(0xFFE0566B); private val TRUE = Color(0xFF4FA977)
private val LIE_INK @Composable get() = if (isDarkScheme()) Color(0xFFF08A9A) else Color(0xFF9B2437); private val TRUE_INK @Composable get() = if (isDarkScheme()) Color(0xFF7FD0A2) else Color(0xFF1F6340)

@Composable
private fun FaceToFace(vm: AppViewModel, g: TruthGame, back: () -> Unit, go: (Screen) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val busy = vm.truthsBusy; val c = vm.character(g.who)
    var quit by remember { mutableStateOf(false) }; var pick by remember(g.round, g.phase) { mutableIntStateOf(-1) }; var flat by remember { mutableStateOf(false) }
    var said by rememberSaveable(g.seed, g.round) { mutableStateOf(listOf("", "", "")) }; var lie by rememberSaveable(g.seed, g.round) { mutableIntStateOf(-1) }
    LaunchedEffect(c == null) { if (c == null) { vm.quitTruths(); back() } }; BackHandler { back() }
    if (quit) SureDialog(tr("Aufhören?", "Stop?"), tr("Das Spiel ist dann vorbei. Was ihr euch schon verraten habt, bleibt.", "The game will be over. What you have already told each other stays."), tr("Aufhören", "Stop"), { quit = false }) { vm.quitTruths(); back() }
    val s = g.now(); val line = when { busy -> ""; g.phase == TruthPhase.SHOWN && s != null -> if (g.pick == s.lie) s.caught else s.fooled; g.phase == TruthPhase.GUESSED -> g.line; else -> "" }
    Column(Modifier.fillMaxSize().background(cs.surface).imePadding()) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (c != null && vm.streetView && !flat) { val here = remember(c, line) { listOf(Figure(c.id, g.name, NEAR, Figure.Kind.COMPANION, character = c, does = Gesture.inside(line), talks = Voice.spokenPart(line))) }
                RoomStreet(Room.TAVERN, Math.floorMod(g.seed.toInt(), 10_000), "velthar", here, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, {}, {}, {}, place = tr("Taverne", "Tavern"), hour = 1f, sky = Climate.CLEAR, call = { flat = true })
            } else if (c != null) PortraitFill(c, Modifier.fillMaxSize())
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))).statusBarsPadding().padding(start = Gap.xs, end = Gap.xs, top = Gap.xs, bottom = Gap.l), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück, das Spiel wartet", "Back, the game waits"), tint = OnImage) }
                Column(Modifier.weight(1f)) { Text(tr("Zwei Wahrheiten, eine Lüge", "Two truths and a lie"), style = type.titleMedium, color = OnImage); Text(tr("Du ${g.mine} : ${g.theirs} ${g.name}", "You ${g.mine} : ${g.theirs} ${g.name}"), style = type.bodyMedium, color = OnImageDim) }
                IconButton({ quit = true }) { Icon(Icons.Default.Close, tr("Aufhören", "Stop"), tint = OnImage) } }
            if (line.isNotBlank()) Text(renderEmphasis(line, OnImageDim), Modifier.align(Alignment.BottomCenter).padding(Gap.m).background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(16.dp)).padding(horizontal = Gap.m, vertical = Gap.s).semantics { liveRegion = LiveRegionMode.Polite }, style = type.bodyLarge, color = OnImage, textAlign = TextAlign.Center) }
        Surface(Modifier.fillMaxWidth(), color = cs.surfaceContainerLow) { Column(Modifier.navigationBarsPadding().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.62f).dp).verticalScroll(rememberScrollState()).padding(horizontal = Gap.page, vertical = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            @Composable fun head(t: String) = Text(t, Modifier.fillMaxWidth(), style = type.titleMedium, textAlign = TextAlign.Center)
            @Composable fun wide(t: String, on: Boolean = true, click: () -> Unit) = Button(click, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = on, colors = tellingButton()) { Text(t) }
            when (g.phase) {
                TruthPhase.THINK -> { head(if (busy) tr("${g.name} überlegt sich etwas …", "${g.name} is thinking of something …") else tr("${g.name} ist noch nichts eingefallen.", "${g.name} hasn't thought of anything yet.")); if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = Gap.m)) else wide(tr("Noch einmal fragen", "Ask again")) { vm.thinkOfTruths() } }
                TruthPhase.GUESS -> { head(tr("Was davon ist gelogen?", "Which one is a lie?")); s?.lines?.forEachIndexed { i, t -> Said(t, i == pick, null) { pick = i } }; wide(tr("Das ist die Lüge", "That is the lie"), pick >= 0) { vm.pickTruth(pick) } }
                TruthPhase.SHOWN -> { head(if (g.pick == s?.lie) tr("Erwischt!", "Caught!") else tr("Reingefallen!", "Fooled!")); s?.lines?.forEachIndexed { i, t -> Said(t, i == g.pick, i != s.lie) }; wide(tr("Jetzt bin ich dran", "Now it's my turn")) { vm.nextTruth() } }
                TruthPhase.TELL -> { head(if (busy) tr("${g.name} mustert dich …", "${g.name} looks you up and down …") else tr("Erzähl drei Dinge über dich", "Tell three things about yourself"))
                    if (busy) { g.said.forEach { Said(it, false, null) }; LinearProgressIndicator(Modifier.fillMaxWidth()) } else {
                        Text(tr("Tipp die an, die gelogen ist. ${g.name} erfährt es nicht.", "Tap the one that is a lie. ${g.name} won't be told."), Modifier.fillMaxWidth(), style = type.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                        said.forEachIndexed { i, t -> Row(verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(t, { v -> said = said.mapIndexed { k, o -> if (k == i) v.take(Truths.LONG) else o } }, Modifier.weight(1f), label = { Text(listOf(tr("Ich habe schon einmal …", "I have once …"), tr("Ich kann …", "I can …"), tr("Bei mir zu Hause …", "At my place …"))[i]) }, shape = RoundedCornerShape(16.dp), maxLines = 3)
                            FilterChip(lie == i, { lie = i }, { Text(tr("Lüge", "Lie")) }, Modifier.padding(start = Gap.s)) } }
                        wide(tr("Rate mal, ${g.name}", "Guess, ${g.name}"), Truths.fits(said, lie)) { if (said.any { Prompts.signal(it, vm.profile.filters.safeword) > 1 }) { vm.quitTruths(); vm.celebrate("🫂", tr("Wir hören auf. Alles gut.", "We stop here. All is well.")); back() } else vm.tellTruths(said, lie) } } }
                TruthPhase.GUESSED -> { head(if (g.pick == g.lie) tr("${g.name} hat dich durchschaut.", "${g.name} saw through you.") else tr("${g.name} ist dir auf den Leim gegangen!", "${g.name} fell for it!")); g.said.forEachIndexed { i, t -> Said(t, i == g.pick, i != g.lie) }; wide(if (g.round < minOf(Truths.ROUNDS, g.sets.size)) tr("Nächste Runde", "Next round") else tr("Wie steht es?", "What's the score?")) { vm.nextTruth() } }
                TruthPhase.OVER -> { head(if (Truths.won(g)) tr("Gewonnen, ${g.mine} zu ${g.theirs}!", "You win, ${g.mine} to ${g.theirs}!") else if (g.mine == g.theirs) tr("Unentschieden, ${g.mine} zu ${g.theirs}", "A draw, ${g.mine} to ${g.theirs}") else tr("${g.name} gewinnt, ${g.theirs} zu ${g.mine}", "${g.name} wins, ${g.theirs} to ${g.mine}"))
                    Text(tr("Das weißt du jetzt über ${g.name}:", "What you now know about ${g.name}:"), style = type.titleSmall); Truths.learned(g).forEach { Said(it, false, true) }
                    wide(tr("Weiterreden", "Keep talking")) { val id = g.who; vm.quitTruths(); back(); go(Screen.Chat(id)) }
                    Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { OutlinedButton({ val id = g.who; vm.quitTruths(); vm.startTruths(id) }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Noch einmal", "Again")) }; TextButton({ vm.quitTruths(); back() }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Aufstehen", "Leave the table")) } } } } } } } }

/** One thing somebody said. [true1]: whether it was true, null while nobody knows. */
@Composable
private fun Said(text: String, on: Boolean, true1: Boolean?, click: (() -> Unit)? = null) { val cs = MaterialTheme.colorScheme; val shape = RoundedCornerShape(18.dp)
    val color = when (true1) { true -> TRUE.copy(alpha = 0.22f); false -> LIE.copy(alpha = 0.26f); null -> if (on) cs.secondaryContainer else cs.surfaceContainerHigh }
    val inside: @Composable () -> Unit = { Column(Modifier.fillMaxWidth().padding(horizontal = Gap.m, vertical = 12.dp)) { Text(text, style = MaterialTheme.typography.bodyLarge)
        if (true1 != null) Text((if (true1) tr("Wahr", "True") else tr("Gelogen", "A lie")) + if (on) tr(" · getippt", " · picked") else "", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (true1) TRUE_INK else LIE_INK) } }
    if (click != null) Surface(on, click, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = shape, color = color) { inside() } else Surface(Modifier.fillMaxWidth(), shape = shape, color = color) { inside() } }
