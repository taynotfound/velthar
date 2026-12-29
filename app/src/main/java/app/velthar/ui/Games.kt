package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*
import app.velthar.game.Liars
import app.velthar.game.Liars.ME
import app.velthar.game.Liars.at
import app.velthar.ui.street.Climate
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin
import kotlinx.coroutines.delay

/** What you can play with your companions. */
@Composable
fun GamesScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) = Scaffolded(tr("Spielen", "Play"), back) { pad ->
    Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        val p = vm.profile
        GameCard("📜", tr("Gesandtschaft", "The embassy"), tr("Zwei Orte sind zerstritten, und du vermittelst. Rede mit beiden, auch unter vier Augen, finde heraus, worum es wirklich geht, und setz den Vertrag auf.", "Two places have fallen out, and you go between them. Talk to both, alone if you like, find out what it is really about, and draw up the treaty."), listOf(Color(0xFF1F4A4A), Color(0xFF2A2350)), p.treaties.count { it.grade > 0 }, p.parley?.let { it.grade == null } == true, tr("Am Verhandlungstisch wartet man auf dich", "They are waiting for you at the table")) { go(Screen.Embassy) }
        GameCard("⚖️", tr("Vor Gericht", "In court"), tr("Wer hat die Festtorte gegessen? Verteidige oder klag an, ganz in deinen Worten, und bring drei Geschworene auf deine Seite. Eine Nachricht je Plädoyer.", "Who ate the festival cake? Defend or accuse, all in your own words, and win over three jurors. One message a plea."), listOf(Color(0xFF5A3A16), Color(0xFF3A1626)), p.trialsDone.count { it.won }, p.trial?.let { it.won == null } == true, tr("Die Verhandlung läuft noch", "The hearing is still on")) { go(Screen.Court(with)) }
        GameCard("🕵️", tr("Der Fall", "The case"), tr("Ein Krimiabend: Deine Leute spielen fünf Verdächtige. Verhör sie, durchsuch das Haus, spann rote Fäden und klag an. Eine Nachricht je Frage.", "An evening of crime: your people play five suspects. Question them, search the house, tie red threads and accuse. One message a question."), listOf(Color(0xFF4A1620), Color(0xFF2B2A1E)), p.casesDone.count { it.grade != app.velthar.game.Cases.Grade.WRONG.name }, p.case?.let { it.accused < 0 } == true, tr("Die Ermittlungen laufen noch", "The investigation is still on")) { go(Screen.Mystery(with)) }
        GameCard("🗝️", tr("Der große Coup", "The big job"), tr("Plant zusammen einen Raubzug, streitet über dem Grundriss und zieht ihn durch. Ein Abenteuer mit Würfeln, Alarm und Rückblenden.", "Plan a burglary together, argue over the blueprint and pull it off. An adventure with dice, alarms and looks back."), listOf(Color(0xFF173A5E), Color(0xFF5A2A20)), p.stories.count { it.coup != null && it.ending != null && app.velthar.game.Coups.haul(it) != app.velthar.game.Coups.Haul.EMPTY }, p.coup != null, tr("Der Plan liegt noch auf dem Tisch", "The plan is still on the table")) { go(Screen.Heist(with)) }
        GameCard("🖋️", tr("Du erzählst", "You tell the tale"), tr("Verkehrte Rollen: Du bist der Erzähler, und jemand anderes muss dein Abenteuer bestehen. Kostet eine Nachricht je Zug.", "The other way round: you are the narrator, and somebody else has to survive your adventure. Costs one message a turn."), listOf(Color(0xFF3A2A5E), Color(0xFF7A4A1E)), 0, app.velthar.game.Telling.running(p) != null, tr("Eure Geschichte ist noch offen", "Your tale is still open")) { go(Screen.Tell(with)) }
        GameCard("🐺", tr("Werwolf", "Werewolf"), tr("Einer lügt um sein Leben. Reden, verdächtigen, abstimmen, mit sechs bis neun Leuten am Feuer.", "Somebody is lying for their life. Talk, suspect, vote, with six to nine people round the fire."), listOf(Color(0xFF1B1F4A), Color(0xFF5A2A3C)), p.wolfWon, vm.wolf != null) { go(Screen.Werewolf(with)) }
        GameCard("♟️", tr("Brettspiele", "Board games"), tr("Schach, Dame, Raus mit dir, Backgammon, Mühle, Sternhalma und Vier in einer Reihe gegen deine Leute, von locker bis ehrgeizig. Kostet keine Nachrichten und geht auch ohne Netz.", "Chess, draughts, ludo, backgammon, nine men’s morris, star halma and four in a row against your people, from easy-going to ambitious. Costs no messages and works without a net."), listOf(Color(0xFF5B3A1E), Color(0xFF1F3A4A)), p.boardsWon, vm.board != null, vm.board?.let { tr("Eine Partie ${app.velthar.game.Boards.name(it.kind)} ist offen", "A game of ${app.velthar.game.Boards.name(it.kind)} is still on") }.orEmpty()) { go(Screen.Board(with)) }
        GameCard("🃏", tr("Lückenbüßer", "Gap Fillers"), tr("Ein Satz mit einer Lücke und eine Hand voll unmöglicher Karten. Wer die schönste Antwort legt, bekommt den Punkt, und jeder lacht über etwas anderes. Auch mit Freunden an einem Handy. Kostet keine Nachrichten.", "A sentence with a gap and a hand full of impossible cards. The finest answer gets the point, and everybody laughs at something else. With friends round one phone, too. Costs no messages."), listOf(Color(0xFF2B1A3A), Color(0xFF7A3320)), p.gapsWon, vm.gaps != null) { go(Screen.Gaps(with)) }
        if (app.velthar.game.Grown.up(p) && p.filters.fsk >= 18 && p.filters.romance >= 2) { val R = app.velthar.game.Rounds
            GameCard("♠️", R.name(R.STRIP), tr("Ab 18. Fünf Karten, einmal tauschen, und das schlechteste Blatt zieht etwas aus. Erzählt, nicht gezeigt, und aufhören darf jeder jederzeit. Kostet keine Nachrichten.", "18+. Five cards, one swap, and the worst hand takes something off. Told, not shown, and anybody may stop at any time. Costs no messages."), listOf(Color(0xFF5A1230), Color(0xFF1C0E1A)), p.stripWon, vm.strip != null) { go(Screen.StripPoker(with)) }
            GameCard("😳", R.name(R.BLUSH), tr("Ab 18. Seht euch an und sagt euch Dinge ins Gesicht: lieb, frech, absurd oder heiß. Wer zuerst rot wird, verliert. Kostet keine Nachrichten.", "18+. Look at each other and say things: sweet, cheeky, absurd or hot. Whoever blushes first loses. Costs no messages."), listOf(Color(0xFF7A2A3A), Color(0xFF3A1A3E)), p.blushWon, vm.blush != null) { go(Screen.DontBlush(with)) } }
        GameCard("🎲", tr("Mäxchen", "Mäxchen"), tr("Lügenwürfeln in der Taverne. Wer lügt, hat eine Angewohnheit: Lern deine Leute lesen. Kostet keine Nachrichten.", "Liar's dice in the tavern. Whoever lies has a habit: learn to read your people. Costs no messages."), listOf(Color(0xFF5A3414), Color(0xFF2A1A2E)), p.diceWon, vm.dice != null) { go(Screen.Dice(with)) }
        GameCard("🤥", tr("Zwei Wahrheiten, eine Lüge", "Two truths and a lie"), tr("Zu zweit. Lern jemanden kennen und verrat etwas von dir. Was stimmt, wird nicht vergessen. Kostet drei Nachrichten.", "For two. Get to know somebody and give something away about yourself. What is true won't be forgotten. Costs three messages."), listOf(Color(0xFF124A46), Color(0xFF3A1F4E)), p.truthsWon, vm.truths != null) { go(Screen.TwoTruths(with)) }
        GameCard("🔎", tr("Zehn Gesichter", "Ten Faces"), tr("Zehn Gesichter, eines davon ist gemeint. Frag in deinen eigenen Worten, bis du weißt, wer. Kostet höchstens vier Nachrichten.", "Ten faces, one of them is meant. Ask in your own words until you know who. Costs four messages at most."), listOf(Color(0xFF5B2B52), Color(0xFF16324F)), p.guessWon, vm.guess != null) { go(Screen.WhoIsIt(with)) }
    }
}

@Composable
private fun GameCard(emoji: String, name: String, about: String, colors: List<Color>, won: Int, on: Boolean, onIs: String = tr("Die Runde läuft noch", "Your round is still on"), open: () -> Unit) = Surface(onClick = open, shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
    Row(Modifier.background(Brush.linearGradient(colors)).padding(Gap.l), verticalAlignment = Alignment.CenterVertically) { Text(shown(emoji), fontSize = 52.sp); Spacer(Modifier.width(Gap.l))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(name, style = MaterialTheme.typography.headlineSmall, color = OnImage); Text(about, style = MaterialTheme.typography.bodyMedium, color = OnImageDim)
            val more = listOfNotNull(if (on) onIs else null, if (won > 0) tr("$won-mal gewonnen", if (won == 1) "won once" else "won $won times") else null); if (more.isNotEmpty()) Text(more.joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = Color(0xFFF3C877)) } }
}

/** Mäxchen at a table in the tavern (game/Liars.kt). */
@Composable
fun DiceScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) { val g = vm.dice; if (g == null) SitDown(vm, with, back) else Table(vm, g, back, go) }

@Composable
private fun SitDown(vm: AppViewModel, with: List<String>, back: () -> Unit) { val type = MaterialTheme.typography; val folk = remember(vm.profile.characters) { vm.wolfFolk().sortedByDescending { it.affection } }
    var asked by rememberSaveable { mutableStateOf(with.filter { id -> folk.any { it.id == id } }.ifEmpty { folk.map { it.id } }.take(Liars.MOST)) }
    Scaffolded(tr("Mäxchen", "Mäxchen"), back, bottom = { Button({ vm.startDice(asked) }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp)) { Text(tr("An den Tisch", "To the table")) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            HowtoCard(vm, app.velthar.game.Rounds.DICE)
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) { Column(Modifier.fillMaxWidth().padding(Gap.m), verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(tr("Was zählt mehr?", "What counts more?"), style = type.titleSmall)
                Text(tr("31 bis 65, der größere Würfel zuerst. Darüber die Pasche von 1 bis 6. Ganz oben 21: das Mäxchen.", "31 to 65, the larger die first. Above them the pairs from 1 to 6. At the very top 21: the Mäxchen."), style = type.bodyMedium)
                Text(tr("Jeder hat ${Liars.LIVES} Leben. Wer beim Mäxchen umsonst nachsieht, verliert zwei.", "Everybody has ${Liars.LIVES} lives. Whoever doubts a true Mäxchen loses two."), style = type.bodyMedium) } }
            Text(tr("Wer spielt mit? (höchstens ${Liars.MOST})", "Who plays? (${Liars.MOST} at most)"), style = type.titleMedium); PickFolk(folk, asked, Liars.MOST) { asked = it }; Spacer(Modifier.height(Gap.m)) } } }

@Composable
private fun Table(vm: AppViewModel, g: DiceGame, back: () -> Unit, go: (Screen) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; var quit by remember { mutableStateOf(false) }; BackHandler { back() }
    if (quit) SureDialog(tr("Vom Tisch aufstehen?", "Leave the table?"), tr("Das Spiel ist dann vorbei.", "The game will be over."), tr("Aufstehen", "Leave"), { quit = false }) { vm.quitDice(); back() }
    val out = (g.at(ME)?.lives ?: 0) <= 0; fun n(id: String?) = if (id == ME) tr("Du", "You") else g.at(id)?.name.orEmpty()
    // The others think for a moment; once you are out the rounds go on by themselves.
    LaunchedEffect(g.step, g.phase, g.seed) { if (allThere) return@LaunchedEffect; if (g.phase == DicePhase.SHOWN && out) { delay(2600); vm.playDice(Liars::again) } else if (g.turn != ME && (g.phase == DicePhase.ROLL || g.phase == DicePhase.JUDGE)) { delay(if (g.phase == DicePhase.JUDGE) 2300 else 1500); vm.playDice(Liars::move) } }
    val talks = g.by.takeIf { g.phase == DicePhase.JUDGE && it != ME }
    GameTable(Modifier.fillMaxSize().background(cs.surface)) {
        Box(Modifier.fillMaxSize()) {
            val figures = remember(g, vm.profile.characters) { g.seats.filter { it.id == ME || it.lives > 0 || g.loser == it.id }.mapNotNull { s -> val c = vm.wolfFace(s.id); if (s.id == ME) Figure(ME, s.name, "", Figure.Kind.ME, character = c) else c?.let { Figure(s.id, s.name, NEAR, Figure.Kind.COMPANION, character = it,
                says = if (talks == s.id) app.velthar.ai.Voice.spokenPart(g.line) else null, does = if (talks == s.id) app.velthar.ui.street.Gesture.inside(g.line) else null, badge = if (g.turn == s.id && (g.phase == DicePhase.ROLL || g.phase == DicePhase.JUDGE)) "🎲" else if (g.loser == s.id) "💔" else null) } } }
            if (vm.streetView) RoomStreet(Room.TAVERN, Math.floorMod(g.seed.toInt(), 10_000), "velthar", figures, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, {}, {}, {}, playing = true, place = tr("Taverne", "Tavern"), hour = 1f, sky = Climate.CLEAR)
            else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A2212), Color(0xFF1C120C)))), contentAlignment = Alignment.Center) { Text("🍺", fontSize = 96.sp) }
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))).statusBarsPadding().padding(start = Gap.xs, end = Gap.xs, top = Gap.xs, bottom = Gap.l), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück, das Spiel wartet", "Back, the game waits"), tint = OnImage) }
                Column(Modifier.weight(1f)) { Text("Mäxchen", style = type.titleLarge, color = OnImage); Text(tr("Runde ${g.round}", "Round ${g.round}") + (if (g.round == 1 && g.refused.isNotEmpty()) " · " + tr("Keine Lust: ", "Not in the mood: ") + g.refused.joinToString() else ""), style = type.bodyMedium, color = OnImageDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                IconButton({ quit = true }) { Icon(Icons.Default.Close, tr("Aufstehen", "Leave the table"), tint = OnImage) } } }
        Surface(Modifier.fillMaxWidth(), color = cs.surfaceContainerLow) { Column(Modifier.navigationBarsPadding().inHand().padding(vertical = Gap.m), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Gap.s), horizontalArrangement = Arrangement.SpaceEvenly) { g.seats.forEach { s -> Column(Modifier.weight(1f).background(if (s.id == g.turn && g.phase != DicePhase.OVER && g.phase != DicePhase.SHOWN) cs.secondaryContainer else Color.Transparent, RoundedCornerShape(14.dp)).padding(vertical = 6.dp).alpha(if (s.lives > 0) 1f else 0.4f).semantics(mergeDescendants = true) { contentDescription = "${n(s.id)}: " + tr("${s.lives} Leben", "${s.lives} lives") }, horizontalAlignment = Alignment.CenterHorizontally) {
                vm.wolfFace(s.id)?.let { CharacterAvatar(it, 42.dp) } ?: Avatar(s.id, "", s.name, 42.dp); Text(n(s.id), style = type.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row { repeat(Liars.LIVES) { i -> Box(Modifier.padding(2.dp).size(8.dp).background(if (i < s.lives) Color(0xFFE0566B) else cs.surfaceContainerHighest, CircleShape)) } } } } }
            Cup(g, open = g.phase == DicePhase.SAY && g.turn == ME || (g.phase == DicePhase.SHOWN || g.phase == DicePhase.OVER) && g.seen)
            Text(told(g, ::n), Modifier.padding(horizontal = Gap.page), style = type.titleMedium, textAlign = TextAlign.Center); if (talks != null) Text(renderEmphasis(g.line, cs.onSurfaceVariant), Modifier.padding(horizontal = Gap.page), style = type.bodyMedium, textAlign = TextAlign.Center)
            when { g.phase == DicePhase.OVER -> { val folk = g.seats.map { it.id }.filter { it != ME && vm.character(it) != null }
                    Wide(tr("Noch ein Spiel", "Another game")) { val ids = folk; vm.quitDice(); vm.startDice(ids) }
                    Row(Modifier.fillMaxWidth().padding(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { if (folk.size >= 2) OutlinedButton({ val t = Liars.memory(g); vm.quitDice(); back(); go(Screen.Group(vm.afterWolf(folk, t))) }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Weiterreden", "Keep talking")) }; TextButton({ vm.quitDice(); back() }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Aufstehen", "Leave the table")) } } }
                g.phase == DicePhase.SHOWN -> Wide(tr("Nächste Runde", "Next round")) { vm.playDice(Liars::again) }
                g.turn != ME -> Text(tr("${n(g.turn)} überlegt …", "${n(g.turn)} is thinking …"), Modifier.heightIn(min = 54.dp).padding(top = Gap.m), style = type.labelLarge, color = cs.onSurfaceVariant)
                g.phase == DicePhase.ROLL -> Wide(tr("🎲 Würfeln", "🎲 Roll")) { vm.playDice(Liars::shake) }
                g.phase == DicePhase.JUDGE -> Row(Modifier.fillMaxWidth().padding(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { FilledTonalButton({ vm.playDice { Liars.judge(it, true) } }, Modifier.weight(1f).heightIn(min = 54.dp)) { Text(if (g.claim == Liars.MAX) tr("Verneigen (−1)", "Bow (−1)") else tr("Glauben", "Believe")) }; Button({ vm.playDice { Liars.judge(it, false) } }, Modifier.weight(1f).heightIn(min = 54.dp)) { Text(tr("Lüge! Aufdecken", "Liar! Lift it")) } }
                else -> Announce(g) { v -> vm.playDice { Liars.say(it, v) } } }
        } } } }

private fun told(g: DiceGame, n: (String?) -> String): String { val c = g.claim?.let(Liars::said); val me = g.by == ME; return when (g.phase) {
    DicePhase.OVER -> if (g.winner == ME) tr("Du bist als Letzter übrig. Gewonnen!", "You are the last one left. You win!") else tr("${n(g.winner)} gewinnt.", "${n(g.winner)} wins.")
    DicePhase.SHOWN -> (if (g.seen) tr("Darunter liegt ${Liars.said(g.dice)}. ", "Under it lies ${Liars.said(g.dice)}. ") + (if (g.loser == g.by) (if (me) tr("Erwischt! ", "Caught! ") else tr("${n(g.by)} hat gelogen! ", "${n(g.by)} lied! ")) else tr("Es war die Wahrheit. ", "It was the truth. ")) else tr("Vor dem Mäxchen wird sich verneigt. ", "One bows to the Mäxchen. ")) + (if (g.seen && g.claim == Liars.MAX) tr("zwei Leben", "two lives") else tr("ein Leben", "a life")).let { l -> if (g.loser == ME) tr("Du verlierst $l.", "You lose $l.") else tr("${n(g.loser)} verliert $l.", "${n(g.loser)} loses $l.") }
    DicePhase.JUDGE -> if (me) tr("Du sagst: $c", "You say: $c") else tr("${n(g.by)} sagt: $c", "${n(g.by)} says: $c")
    DicePhase.SAY -> if (Liars.rank(g.dice) > Liars.rank(g.claim)) tr("Du hast ${Liars.said(g.dice)}. Sag es, oder mehr.", "You have ${Liars.said(g.dice)}. Say so, or more.") else tr("Nur ${Liars.said(g.dice)}, und $c musst du schlagen. Lüg gut!", "Only ${Liars.said(g.dice)}, and you have to beat $c. Lie well!")
    DicePhase.ROLL -> if (c == null) tr("Neue Runde, der Becher ist leer.", "A new round, the cup is empty.") else if (g.turn == ME) tr("Du glaubst es. Jetzt musst du über $c kommen.", "You believe it. Now you have to beat $c.") else tr("${n(g.turn)} glaubt es und muss über $c kommen.", "${n(g.turn)} believes it and has to beat $c.") } }

@Composable
private fun Wide(text: String, click: () -> Unit) = Button(click, Modifier.fillMaxWidth().padding(horizontal = Gap.page).heightIn(min = 54.dp)) { Text(text) }

/** What do you claim? The truth is marked; everything higher than the last claim is allowed. */
@Composable
private fun Announce(g: DiceGame, say: (Int) -> Unit) { val may = Liars.higher(g.claim); var pick by remember(g.step) { mutableIntStateOf(if (g.dice in may) g.dice else may.firstOrNull() ?: Liars.MAX) }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(6.dp)) { may.forEach { v -> FilterChip(v == pick, { pick = v }, { Text((if (v == Liars.MAX) "👑 " else "") + Liars.said(v) + if (v == g.dice) " ✓" else "") }) } }
    Wide((if (pick == g.dice) tr("Sagen: ", "Say: ") else tr("Bluffen: ", "Bluff: ")) + Liars.said(pick)) { say(pick) } }

/** The leather cup and the two dice; it shakes when somebody throws and lifts when one looks. */
@Composable
private fun Cup(g: DiceGame, open: Boolean) { val up by animateFloatAsState(if (open) 1f else 0f, tween(if (allThere) 0 else 420), label = "cup"); val shake = remember { Animatable(0f) }
    LaunchedEffect(g.dice, g.phase) { if (!allThere && g.dice > 0 && (g.phase == DicePhase.SAY || g.phase == DicePhase.JUDGE)) { shake.snapTo(0f); shake.animateTo(0f, keyframes { durationMillis = 480; -13f at 80; 12f at 170; -9f at 260; 7f at 350 }) } }
    val seen = if (open) tr("Unter dem Becher: ${Liars.said(g.dice)}", "Under the cup: ${Liars.said(g.dice)}") else tr("Der Becher steht auf dem Tisch", "The cup is on the table")
    Canvas(Modifier.size(width = 220.dp, height = 116.dp).semantics { contentDescription = seen }.graphicsLayer { rotationZ = shake.value }) { val u = size.height / 116f; val cx = size.width / 2
        drawOval(Color.Black.copy(alpha = 0.35f), Offset(cx - 92 * u, 92 * u), Size(184 * u, 20 * u))
        if (up > 0.02f && g.dice > 0) { die(g.dice / 10, Offset(cx - 34 * u, 72 * u), 40 * u, -9f); die(g.dice % 10, Offset(cx + 16 * u, 78 * u), 40 * u, 14f) }
        val dx = up * 78 * u; rotate(up * 62f, Offset(cx + dx, 60 * u)) { val c = cx + dx; val top = 14 * u; val bottom = 102 * u
            val body = Path().apply { moveTo(c - 30 * u, top); lineTo(c + 30 * u, top); lineTo(c + 42 * u, bottom); lineTo(c - 42 * u, bottom); close() }
            drawPath(body, Brush.horizontalGradient(listOf(Color(0xFF4A2812), Color(0xFFA9683A), Color(0xFF6B3D1D), Color(0xFF341A0B)), c - 42 * u, c + 42 * u)); drawOval(Color(0xFF7C4824), Offset(c - 30 * u, top - 6 * u), Size(60 * u, 12 * u))
            for (y in listOf(0.24f, 0.8f)) { val w = (30 + 12 * y) * u; drawRect(Color(0xFFE2B45C), Offset(c - w, top + (bottom - top) * y), Size(w * 2, 5 * u)); drawRect(Color(0x55000000), Offset(c - w, top + (bottom - top) * y + 4 * u), Size(w * 2, 2 * u)) } } } }

internal fun DrawScope.die(n: Int, at: Offset, s: Float, turn: Float) = rotate(turn, at) { val o = Offset(at.x - s / 2, at.y - s / 2); drawRoundRect(Color(0x66000000), o + Offset(s * 0.05f, s * 0.09f), Size(s, s), CornerRadius(s * 0.2f)); drawRoundRect(Brush.linearGradient(listOf(Color(0xFFFFF8E8), Color(0xFFDCC9A2)), o, o + Offset(s, s)), o, Size(s, s), CornerRadius(s * 0.2f))
    val q = 0.27f; val dots = buildList { if (n % 2 == 1) add(0f to 0f); if (n >= 2) { add(-q to -q); add(q to q) }; if (n >= 4) { add(q to -q); add(-q to q) }; if (n == 6) { add(-q to 0f); add(q to 0f) } }
    dots.forEach { (x, y) -> drawCircle(if (n == 1) Color(0xFFB3263A) else Color(0xFF2A1A12), s * (if (n == 1) 0.13f else 0.095f), Offset(at.x + x * s, at.y + y * s)) } }
