package app.velthar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.velthar.data.*
import app.velthar.game.Dates

/** Where to tonight: a picture of the place, an invitation to change as you like, and off it goes. */
@Composable
internal fun DateCard(c: Character, me: Character?, myName: String, plans: List<Dates.Plan>, plays: List<Dates.Plan> = emptyList(), start: Int = Math.floorMod(localDay() + c.id.hashCode(), plans.size.toLong()).toInt(), playing: Boolean = false, overview: Boolean = false, onKeep: ((String, String) -> Boolean)? = null, onDrop: (String) -> Unit = {}, been: (Dates.Plan) -> Boolean = { false }, both: List<String> = emptyList(), own: List<String> = emptyList(), onOwn: ((List<String>) -> Unit)? = null, wishes: Filters = Filters(), onDice: ((OwnDice) -> Unit)? = null, onAsk: (Dates.Plan, String) -> Unit) {
    var at by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableIntStateOf(start) }; var play by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableStateOf(playing && plays.isNotEmpty()) }; val deck = if (play) plays else plans; val base = deck[Math.floorMod(at, deck.size)]; var around by androidx.compose.runtime.saveable.rememberSaveable(base.id) { mutableStateOf(false) }; val other = Dates.turned(base); var mood by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableIntStateOf(0) }; val plan = if (around && other != null) other else base; var mine by androidx.compose.runtime.saveable.rememberSaveable(plan.id, plan.ask) { mutableStateOf(plan.ask) }; val cs = MaterialTheme.colorScheme; var writing by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableStateOf(at < 0) }; /* the own play being changed, "" = a new one */ var old by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableStateOf(if (at < -1) plays.last().id.removePrefix("own:") else "") }; var all by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableStateOf(overview) }; val scroll = rememberScrollState(); LaunchedEffect(all, play) { scroll.scrollTo(0) }
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).imePadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        if (plays.isNotEmpty()) ChoiceGroup(listOf(false to tr("Ausgehen", "Go out"), true to tr("Rollenspiel", "Role play")), play, { play = it })
        if (play && onKeep != null && writing) { val was = remember(old) { Dates.cast(plays.firstOrNull { old.isNotEmpty() && it.id == "own:$old" }?.ask.orEmpty()) }; var name by androidx.compose.runtime.saveable.rememberSaveable(old) { mutableStateOf(old) }; var words by androidx.compose.runtime.saveable.rememberSaveable(old) { mutableStateOf(was.third) }; var no by remember { mutableStateOf(false) }; var iAm by androidx.compose.runtime.saveable.rememberSaveable(old) { mutableStateOf(was.first) }; var youAre by androidx.compose.runtime.saveable.rememberSaveable(old) { mutableStateOf(was.second) }
            OutlinedTextField(name, { name = it.take(40); no = false }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Wie heißt es?", "What is it called?")) }, shape = MaterialTheme.shapes.large)
            OutlinedTextField(iAm, { iAm = it.take(80); no = false }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Ich bin …", "I am …")) }, placeholder = { Text(tr("die gestrandete Kapitänin", "the stranded captain")) }, shape = MaterialTheme.shapes.large)
            OutlinedTextField(youAre, { youAre = it.take(80); no = false }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("${shortName(c)} ist …", "${shortName(c)} is …")) }, placeholder = { Text(tr("wer im Leuchtturm wohnt", "whoever lives in the lighthouse")) }, shape = MaterialTheme.shapes.large)
            OutlinedTextField(words, { words = it.take(maxOf(400, was.third.length)); no = false }, Modifier.fillMaxWidth(), label = { Text(tr("Wo seid ihr, wie fängt es an?", "Where are you, how does it begin?")) }, minLines = 3, maxLines = 9, shape = MaterialTheme.shapes.large, isError = no,
                supportingText = { Text(if (no) tr("Das geht nicht: In Rollenspielen sind alle erwachsen.", "That won't do: everybody in a role play is an adult.") else tr("Alle darin sind erwachsen. Es bleibt gespeichert, für jede Figur.", "Everybody in it is an adult. It is kept, for every companion.")) })
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { FilledTonalButton({ writing = false }, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shapes = ButtonDefaults.shapes()) { FitText(tr("Zurück", "Back"), LocalTextStyle.current) }
                Button({ if (onKeep(name, Dates.written(iAm, youAre, words))) { if (old.isNotEmpty() && old != name.trim()) onDrop(old); writing = false; at = (plays.count { it.id != "own:$old" && it.id != "own:${name.trim()}" }).coerceAtLeast(0) } else no = true }, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shapes = ButtonDefaults.shapes(), enabled = name.isNotBlank() && (words.isNotBlank() || iAm.isNotBlank() && youAre.isNotBlank())) { FitText(tr("Behalten", "Keep it"), LocalTextStyle.current) } }
            return@Column }
        if (deck.size > 3) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap.s, androidx.compose.ui.Alignment.CenterHorizontally)) { TextButton({ all = !all }) { Text(if (all) tr("Zurück zur Karte", "Back to the card") else tr("Alle ${deck.size} ansehen", "See all ${deck.size}")) }
            TextButton({ Dates.surprise(deck, wishes, c, base, been)?.let { at = deck.indexOf(it); all = false } }) { Text(tr("🎲 Überrasch mich", "🎲 Surprise me")) } }
        if (all) { PlanShelves(deck, plan = base, been = been, suits = { Dates.suits(it, wishes, c) > 0 && c.affection >= 40 }) { at = deck.indexOf(it); all = false }; return@Column }
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerHigh, border = BorderStroke(1.dp, Gilt.copy(alpha = 0.6f))) { Column {
            val both = listOf(Figure("me", myName, "", Figure.Kind.ME, character = me), Figure(c.id, shortName(c), "", Figure.Kind.COMPANION, character = c))
            RoomScene(roomFor(plan.place) ?: Room.LOOKOUT, both, Modifier.fillMaxWidth().height(190.dp).clip(MaterialTheme.shapes.extraLarge), seed = visualSeed(plan.id), world = app.velthar.game.Life.mapOf(c).id, night = if (plan.id == "kitchen") 0.5f else 0.9f, names = false)
            Column(Modifier.fillMaxWidth().padding(Gap.m)) {
                Text("${plan.emoji} ${plan.title.removePrefix("🎭 ")}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
                Text(tr("Mit ${shortName(c)}", "With ${shortName(c)}"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = cs.primary, textAlign = TextAlign.Center)
                if (plan.id != app.velthar.game.Dares.ID && plan.id != app.velthar.game.Jar.ID && plan.id != app.velthar.game.Dice.ID && plan.id != app.velthar.game.Menu.ID && been(plan)) Text(tr("Schon einmal erlebt: Es geht da weiter, wo ihr wart.", "You've done this before: it goes on where you were."), Modifier.fillMaxWidth().padding(top = Gap.xs), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center) } } }
        if (plan.id == app.velthar.game.Dice.ID) { DiceCup(app.velthar.game.Embers.never(wishes, c), wishes.dice) { mine = plan.ask + " " + app.velthar.game.Dice.said(it) }; if (onDice != null) DiceSides(wishes.dice, onDice) }
        if (plan.id == app.velthar.game.Menu.ID) MenuCard(app.velthar.game.Embers.never(wishes, c)) { mine = it }
        if (plan.id == app.velthar.game.Jar.ID) JarGlass(c, own, wishes, onOwn) { mine = it }
        if (other != null) TextButton({ around = !around }, Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally)) { Text(if (around) tr("⇄ Wieder wie vorher", "⇄ Back to before") else tr("⇄ Rollen tauschen", "⇄ Swap roles")) }
        OutlinedTextField(mine, { mine = it.take(600) }, Modifier.fillMaxWidth(), label = { Text(tr("Deine Einladung", "Your invitation")) }, minLines = 2, maxLines = 6, shape = MaterialTheme.shapes.large)
        if (app.velthar.game.Embers.moodable(wishes, c, plan)) { Text(tr("Stimmung heute Abend", "Mood tonight"), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { app.velthar.game.Embers.MOOD_NAMES.forEachIndexed { i, n -> FilterChip(mood == i, { mood = i }, label = { Text(if (i == 0) tr("Wie immer", "As usual") else n) }, shape = MaterialTheme.shapes.medium) } } }
        Text(if (plan.id == app.velthar.game.Dares.ID) tr("Reihum, im Chat. Passen darf jeder. Es fängt harmlos an und wird wärmer.", "By turns, in the chat. Everybody may pass. It starts harmless and gets warmer.") else if (plan.id == app.velthar.game.Dice.ID) tr("Wer würfelt, bekommt es vom anderen. Passen geht immer, 🔴 oder dein Safeword beendet es.", "Whoever rolls gets it from the other. You can always pass; 🔴 or your safeword ends it.") else if (plan.id == app.velthar.game.Menu.ID) tr("Tipp einen Gang an, um ihn zu tauschen, oder schreib deinen eigenen in die Einladung. Aufhören geht jederzeit: 🔴 oder dein Safeword.", "Tap a course to swap it, or write your own into the invitation. You can stop any time: 🔴 or your safeword.") else if (plan.id == app.velthar.game.Jar.ID) tr("Ein Zettel ist ein Vorschlag, kein Befehl. Aufhören geht jederzeit: 🔴 oder dein Safeword.", "A slip is a suggestion, not an order. You can stop any time: 🔴 or your safeword.") else if (play) tr("Ihr spielt beide eine Rolle. Aussteigen geht jederzeit: 🔴 oder dein Safeword.", "You both play a part. You can stop any time: 🔴 or your safeword.") else tr("${shortName(c)} darf auch Nein sagen. Unterwegs passiert etwas, das keiner geplant hat.", "${shortName(c)} may also say no. On the way something happens that nobody planned."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        // Only what both said yes to is ever told; a no stays between the scene and the one who said it.
        if (play && both.isNotEmpty()) Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainer) { Column(Modifier.padding(Gap.m)) {
            Text(tr("♥ Das mögt ihr beide", "♥ You both like this"), style = MaterialTheme.typography.titleSmall, color = cs.primary); Text(both.joinToString(" · "), style = MaterialTheme.typography.bodyMedium) } }
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            FilledTonalButton({ at++ }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { FitText(if (play) tr("Etwas anderes", "Something else") else tr("Woandershin", "Elsewhere"), LocalTextStyle.current) }
            Button({ onAsk(plan, (mine.trim() + " " + (if (app.velthar.game.Embers.moodable(wishes, c, plan)) app.velthar.game.Embers.moodWords(mood) else "")).trim()) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp), enabled = mine.isNotBlank()) { FitText(if (play) tr("Vorschlagen", "Suggest") else tr("Einladen", "Invite"), LocalTextStyle.current) }
        }
        if (play && onKeep != null) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { TextButton({ old = ""; writing = true }) { Text(tr("Eigenes schreiben", "Write your own")) }
            if (plan.id.startsWith("own:")) TextButton({ old = plan.id.removePrefix("own:"); writing = true }) { Text(tr("Ändern", "Change")) }
            if (plan.id.startsWith("own:")) TextButton({ onDrop(plan.id.removePrefix("own:")); at = 0 }) { Text(tr("Löschen", "Delete"), color = cs.error) } }
    }
}

/** Every evening there is, two next to each other, so that nobody has to leaf through all of them. */
@Composable
private fun PlanShelves(deck: List<Dates.Plan>, plan: Dates.Plan, been: (Dates.Plan) -> Boolean, suits: (Dates.Plan) -> Boolean, onPick: (Dates.Plan) -> Unit) { val cs = MaterialTheme.colorScheme; val shelves = remember(deck) { Dates.shelves(deck) }; val done = remember(deck) { deck.filter(been).map { it.id }.toSet() }; val liked = remember(deck) { deck.filter(suits).map { it.id }.toSet() }
    if (liked.isNotEmpty() || done.isNotEmpty()) Text(listOfNotNull(if (liked.isEmpty()) null else tr("♥ passt zu euch beiden", "♥ suits you both"), if (done.isEmpty()) null else tr("✓ schon erlebt", "✓ done before")).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    shelves.forEach { (head, plans) -> Column(verticalArrangement = Arrangement.spacedBy(Gap.s)) { Text(head, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = cs.primary)
        plans.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { pair.forEach { p -> val on = p.id == plan.id
            Surface({ onPick(p) }, Modifier.weight(1f).fillMaxHeight().heightIn(min = 60.dp), shape = MaterialTheme.shapes.large, color = if (on) cs.secondaryContainer else cs.surfaceContainerHigh, border = if (on) BorderStroke(1.dp, Gilt) else null) { Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(p.emoji, style = MaterialTheme.typography.titleLarge); Column(Modifier.weight(1f)) { Text(p.title.removePrefix("🎭 "), style = MaterialTheme.typography.labelLarge, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    listOfNotNull("♥".takeIf { p.id in liked }, "✓".takeIf { p.id in done }).takeIf { it.isNotEmpty() }?.let { Text(it.joinToString(" "), style = MaterialTheme.typography.labelMedium, color = cs.primary) } } } } }
            if (pair.size == 1) Spacer(Modifier.weight(1f)) } } } } }

/** The card with the three courses: a tap turns to the next dish. */
@Composable
private fun MenuCard(never: Collection<String>, written: (String) -> Unit) { val m = app.velthar.game.Menu; val cards = remember(never) { (0..2).map { m.card(it, never) } }; var on by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(listOf(0, 0, 0)) }; val now = cards.mapIndexed { i, l -> l[on[i] % l.size] }
    LaunchedEffect(on, never) { written(m.said(now)) }
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = Color(0xFFF8EED6), contentColor = Color(0xFF3A2A1C), border = BorderStroke(1.dp, Gilt), shadowElevation = 6.dp) { Column(Modifier.padding(vertical = Gap.s)) {
        now.forEachIndexed { i, d -> if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 40.dp), color = Color(0x55A07A3C))
            Column(Modifier.fillMaxWidth().clickable(onClickLabel = tr("Anderen Gang wählen", "Choose another course")) { on = on.mapIndexed { k, v -> if (k == i) (v + 1) % cards[i].size else v } }.heightIn(min = 64.dp).padding(horizontal = Gap.m, vertical = Gap.s), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(m.HEADS[i], style = MaterialTheme.typography.labelLarge, color = Color(0xFF6B4A2E)); androidx.compose.animation.Crossfade(d.name, label = "course") { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) } } } } }
    FilledTonalButton({ on = cards.map { kotlin.random.Random.nextInt(it.size) } }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shapes = ButtonDefaults.shapes()) { FitText(tr("🍽️ Überrasch mich", "🍽️ Surprise me"), LocalTextStyle.current) } }

/** Two dice on the table: what they show goes into the invitation. */
@Composable
private fun DiceCup(never: Collection<String>, own: OwnDice, rolled: (app.velthar.game.Dice.Throw) -> Unit) { var a by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("?") }; var b by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("?") }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Gap.m)) { listOf(tr("Was", "What") to a, tr("Wo", "Where") to b).forEachIndexed { i, (label, v) ->
        Surface(Modifier.weight(1f).fillMaxHeight().heightIn(min = 104.dp).rotate(if (v == "?") 0f else if (i == 0) -2.5f else 2f), shape = MaterialTheme.shapes.extraLarge, color = Color(0xFFF8EED6), contentColor = Color(0xFF3A2A1C), border = BorderStroke(1.dp, Gilt), shadowElevation = 6.dp) {
            Column(Modifier.padding(Gap.m), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Text(label, style = MaterialTheme.typography.labelLarge, color = Color(0xFF6B4A2E)); androidx.compose.animation.Crossfade(v, label = "side") { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) } } } } }
    FilledTonalButton({ app.velthar.game.Dice.roll(kotlin.random.Random.Default, 0, never, own).let { a = it.what; b = it.where; rolled(it) } }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shapes = ButtonDefaults.shapes()) { FitText(if (a == "?") tr("🎲 Würfeln", "🎲 Roll") else tr("🎲 Noch einmal würfeln", "🎲 Roll again"), LocalTextStyle.current) } }

/** Sides in the player's own words. */
@Composable
private fun DiceSides(own: OwnDice, onDice: (OwnDice) -> Unit) { var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(own.what.isNotEmpty() || own.where.isNotEmpty()) }; var where by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }; var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }; var no by remember { mutableStateOf(false) }
    if (!open) { TextButton({ open = true }) { Text(tr("✍️ Eigene Würfelseiten schreiben", "✍️ Write sides of your own")) }; return }
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) { Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Text(tr("Eigene Würfelseiten", "Sides of your own"), style = MaterialTheme.typography.titleSmall)
        ChoiceGroup(listOf(false to tr("Was", "What"), true to tr("Wo", "Where")), where, { where = it; no = false })
        val mine = if (where) own.where else own.what; fun set(l: List<String>) = onDice(if (where) own.copy(where = l) else own.copy(what = l))
        OutlinedTextField(text, { text = it.take(40); no = false }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.large, isError = no, placeholder = { Text(if (where) tr("hinter dem Knie", "back of the knee") else tr("mit einer Feder", "with a feather")) },
            supportingText = { Text(if (no) tr("Das geht nicht: Hier sind alle erwachsen.", "That won't do: everybody here is an adult.") else if (where) tr("Eigene Orte kommen ab dem vierten Wurf dazu.", "Your own places join from the fourth throw on.") else tr("Gilt für alle Figuren.", "Counts for every companion.")) },
            trailingIcon = { TextButton({ app.velthar.game.Dice.with(mine, text)?.let { set(it); text = "" } ?: run { no = true } }, enabled = text.trim().length >= 2) { Text(tr("Dazu", "Add")) } })
        if (mine.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { mine.forEach { s -> InputChip(true, { set(mine - s) }, label = { Text(s) }, shape = MaterialTheme.shapes.medium, trailingIcon = { Text("✕", Modifier.semantics { contentDescription = tr("$s entfernen", "Remove $s") }) }) } } } } }

/** The jar: put your own wishes in, draw one. Theirs stay hidden until they are drawn. */
@Composable
private fun JarGlass(c: Character, own: List<String>, f: Filters, onOwn: ((List<String>) -> Unit)?, drawn: (String) -> Unit) {
    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }; var no by remember { mutableStateOf(false) }; var last by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableStateOf<String?>(null) }; val cs = MaterialTheme.colorScheme
    val all = remember(own, f, c) { app.velthar.game.Jar.slips(own, f, c) }
    if (onOwn != null) { OutlinedTextField(text, { text = it.take(160); no = false }, Modifier.fillMaxWidth(), label = { Text(tr("Dein Wunsch auf einen Zettel", "Your wish on a slip")) }, maxLines = 3, shape = MaterialTheme.shapes.large, isError = no,
            supportingText = if (no) ({ Text(tr("Das geht nicht: Hier sind alle erwachsen.", "That won't do: everybody here is an adult.")) }) else null,
            trailingIcon = { TextButton({ app.velthar.game.Jar.with(own, text)?.let { onOwn(it); text = "" } ?: run { no = true } }, enabled = text.trim().length >= 3) { Text(tr("Hinein", "Put in")) } })
        own.forEach { s -> Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Text("✍️ $s", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium); TextButton({ onOwn(own - s) }) { Text(tr("Raus", "Remove")) } } } }
    FilledTonalButton({ app.velthar.game.Jar.draw(all, last, kotlin.random.Random.Default)?.let { last = it.text; drawn(app.velthar.game.Jar.said(it, shortName(c))) } }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shapes = ButtonDefaults.shapes(), enabled = all.isNotEmpty()) { FitText(if (last == null) tr("🏺 Einen Zettel ziehen", "🏺 Draw a slip") else tr("🏺 Noch einmal ziehen", "🏺 Draw again"), LocalTextStyle.current) }
    Text(tr("Im Krug: ${own.size} von dir, ${all.size - own.size} von ${shortName(c)}.", "In the jar: ${own.size} of yours, ${all.size - own.size} from ${shortName(c)}."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
}

/** In a love scene: what the next answer should do. It costs nothing, and it is gone after that answer. */
@Composable
internal fun CueBar(vm: app.velthar.AppViewModel, chosen: String?, who: Character? = null, pinned: String? = null, onPin: (String) -> Unit = {}, ways: List<PairWay> = emptyList(), onChoose: (String?) -> Unit) { var all by remember { mutableStateOf(false) }; var writing by remember { mutableStateOf(false) }; val e = app.velthar.game.Embers; val on = e.chosen(chosen); val own = e.ownCue(chosen); val cues = e.cues(vm.profile.filters, who); var more by remember { mutableStateOf(false) }; var pair by remember { mutableStateOf(false) }
    if (pair) ModalBottomSheet({ pair = false }, sheetState = rememberModalBottomSheetState(true)) { PairSheet(ways, { if (who != null) OrderSlips(who.name.callName(), vm.profile.filters.orders) { l -> vm.updateProfile { p -> p.copy(filters = p.filters.copy(orders = l)) } } }) { pair = false } }
    if (more) ModalBottomSheet({ more = false }, sheetState = rememberModalBottomSheetState(true)) { CueSheet(cues, on, { onChoose(e.toggled(chosen, it)) }) { more = false } }
    if (writing) ModalBottomSheet({ writing = false }, sheetState = rememberModalBottomSheetState(true)) { OwnCue(own, vm.profile.staging, { l -> vm.updateProfile { it.copy(staging = l) } }) { t -> val (ok, k) = e.directed(chosen, t); if (ok) { onChoose(k); writing = false }; ok } }
    if (all) ModalBottomSheet({ all = false }, sheetState = rememberModalBottomSheetState(true)) { SceneWishes(vm, who) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { FilledTonalIconButton({ all = true }) { Icon(androidx.compose.material.icons.Icons.Default.Tune, tr("Wie es weitergeht: Tempo, Länge, Grenzen", "How it goes on: pace, length, limits")) }; if (ways.isNotEmpty()) AssistChip({ pair = true }, label = { Text(tr("🎲 Zu zweit", "🎲 The two of you")) }, shape = MaterialTheme.shapes.medium, colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, labelColor = MaterialTheme.colorScheme.onSurface)); AssistChip({ more = true }, label = { Text(tr("Alle", "All")) }, shape = MaterialTheme.shapes.medium, colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, labelColor = MaterialTheme.colorScheme.onSurface)); FilterChip(own.isNotEmpty(), { writing = true }, label = { Text(if (own.isEmpty()) tr("✍️ Eigene Regie", "✍️ Your own") else "✍️ " + (if (own.length > 24) own.take(23).trimEnd() + "…" else own)) }, shape = MaterialTheme.shapes.medium, colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, labelColor = MaterialTheme.colorScheme.onSurface))
            e.chosen(pinned).mapNotNull { k -> cues.firstOrNull { it.key == k } }.forEach { q -> InputChip(true, { onPin(q.key) }, label = { Text("📌 " + q.name) }, shape = MaterialTheme.shapes.medium, trailingIcon = { Text("✕", Modifier.semantics { contentDescription = tr("${q.name} nicht mehr beibehalten", "Stop keeping ${q.name}") }) }) }
            e.handy(cues.filter { it.key !in e.chosen(pinned) || it.key in on }, on).forEach { q -> FilterChip(q.key in on, { onChoose(e.toggled(chosen, q.key)) }, label = { Text(q.name) }, shape = MaterialTheme.shapes.medium, colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, labelColor = MaterialTheme.colorScheme.onSurface)) } }
        val stay = e.chosen(e.lasting(chosen)).filter { it !in e.chosen(pinned) }
        if (stay.isNotEmpty()) TextButton({ stay.forEach(onPin) }, Modifier.padding(horizontal = Gap.s)) { Text(stay.mapNotNull { k -> cues.firstOrNull { it.key == k }?.name }.joinToString(" + ").let { tr("📌 „$it“ für die ganze Szene", "📌 “$it” for the whole scene") }) }
        if (chosen != null) Text(if (on.size == 1 && "after" !in on) tr("Gilt für die nächste Antwort. Eins geht noch dazu.", "Counts for the next answer. You can add one more.") else tr("Gilt für die nächste Antwort. Schreib einfach weiter.", "Counts for the next answer. Just go on writing.").let { t -> if (who != null && vm.canReroll(who.id)) t + tr(" Oder ↻ an der letzten: dann wird sie damit neu erzählt.", " Or ↻ at the last one: it is told anew with it.") else t }, Modifier.padding(horizontal = Gap.m), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** From the next answer on it is about how the evening ends: said beforehand, so that it can be put off. */
@Composable
internal fun LateBar(line: String, says: String = tr("🌙 Der Abend neigt sich dem Ende.", "🌙 The evening is drawing to a close."), does: String = tr("Noch nicht", "Not yet"), onWrite: (String) -> Unit) = Row(Modifier.fillMaxWidth().padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
    Text(says, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FilledTonalButton({ onWrite(line) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(does) } }

/** A quiet night on the road: whom to sit down with. A tap writes the line; it is sent by the player. */
@Composable
internal fun CampBar(lines: List<app.velthar.game.Camp.Line>, folk: List<Character>, onWrite: (String) -> Unit) = Column(Modifier.fillMaxWidth().padding(bottom = Gap.xs)) {
    Text(tr("🏕️ Die Nacht ist ruhig. Zu wem setzt du dich?", "🏕️ The night is quiet. Whom do you sit down with?"), Modifier.padding(horizontal = Gap.m), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
        lines.forEach { l -> val c = folk.firstOrNull { it.id == l.who } ?: return@forEach; val n = shortName(c)
            AssistChip({ onWrite(l.text) }, { Text(if (l.tent) tr("Zelt teilen mit $n", "Share the tent with $n") else n) }, Modifier.heightIn(min = 48.dp), leadingIcon = { if (l.tent) Text("🌙") else CharacterAvatar(c, 28.dp) }, shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)) } } }

/** The morning after a shared tent: how much the others get to see. */
@Composable
internal fun DawnBar(ways: List<Pair<app.velthar.game.Camp.Dawn, String>>, onWrite: (String) -> Unit) = Ways(if (ways.size > 1) tr("☀️ Die anderen sind schon wach. Und ihr?", "☀️ The others are up already. And you two?") else tr("☀️ Der Morgen gehört noch euch.", "☀️ The morning is still yours."),
    ways.map { (d, line) -> when (d) { app.velthar.game.Camp.Dawn.OPEN -> tr("Hand in Hand", "Hand in hand"); app.velthar.game.Camp.Dawn.OURS -> tr("Bleibt unter uns", "Just between us"); app.velthar.game.Camp.Dawn.TEA -> tr("Frühstück ans Zelt", "Breakfast at the tent") } to line }, onWrite)

/** Somebody has noticed, and asks. */
@Composable
internal fun SecretBar(asks: String, with: String, ways: List<Pair<app.velthar.game.Camp.Reply, String>>, onWrite: (String) -> Unit) = Ways(tr("🤫 $asks will es wissen. Was sagst du?", "🤫 $asks wants to know. What do you say?"),
    ways.map { (r, line) -> when (r) { app.velthar.game.Camp.Reply.TELL -> tr("Zugeben", "Admit it"); app.velthar.game.Camp.Reply.DENY -> tr("Abstreiten", "Deny it"); app.velthar.game.Camp.Reply.THEIRS -> tr("$with entscheidet", "$with decides") } to line }, onWrite)

/** Looking for the one place where a touch does most: cold, warm, hot; or they are looking for the player's. Only while it goes on. */
@Composable
internal fun SpotBar(c: Character, turns: List<ChatMessage>, hunt: app.velthar.game.Spot.Hunt?, book: Boolean = false, onWrite: (String) -> Unit) { val s = app.velthar.game.Spot; val n = c.name.callName(); val who = if (book) n else ""; val tried = remember(turns) { s.tried(turns, who) }; val write = { l: String -> onWrite(if (book) s.tale(l, n) else l) }
    if (hunt != null) Ways(tr("🔎 $n sucht deine Stelle: ${hunt.at.name}. Und?", "🔎 $n is looking for your spot: ${hunt.at.name}. Well?"), app.velthar.game.Spot.Heat.entries.map { h -> "${h.emoji} " + h.word.replaceFirstChar { it.uppercase() } to s.answer(h) }, write)
    else Ways(if (tried.isEmpty()) tr("🔎 Wo ist $n am empfindlichsten? Fang irgendwo an.", "🔎 Where is $n most sensitive? Begin anywhere.") else s.says(c, turns, who), s.left(turns, who).map { it.name to s.line(it, tried.isEmpty()) }, write) }

/** Whoever kisses first loses: what one could try next, and how much composure they have left; then what the winner asks for. */
@Composable
internal fun HoldBar(c: Character, s: app.velthar.game.Hold.State, book: Boolean = false, onWrite: (String) -> Unit) { val h = app.velthar.game.Hold; val n = c.name.callName(); val write = { l: String -> onWrite(if (book) app.velthar.game.Spot.tale(l, n) else l) }
    Column(Modifier.fillMaxWidth()) {
        Ways(h.says(s, n), when (s.end) { app.velthar.game.Hold.End.THEY -> h.prizes().take(1) + app.velthar.game.Owe.chips(c) + h.prizes().drop(1); app.velthar.game.Hold.End.PLAYER -> app.velthar.game.Owe.promises(c) + h.prizes().takeLast(1); else -> h.moves(s).map { it.title to it.line } + (tr("😘 Aufgeben und küssen", "😘 Give in and kiss") to h.give()) }, write)
        if (s.end == app.velthar.game.Hold.End.OPEN) { val part = s.left / s.of.toFloat(); val told = tr("Fassung von $n: ${s.left} von ${s.of}", "$n's composure: ${s.left} of ${s.of}")
            androidx.compose.material3.LinearProgressIndicator({ part }, Modifier.fillMaxWidth().padding(horizontal = Gap.m, vertical = Gap.xs).semantics { contentDescription = told }, color = if (part <= 0.34f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) } } }

/** The ways into it, as buttons between the stage directions: a row of their own would take the words their room. */
internal fun spotWays(c: Character, open: () -> Unit, never: Set<String> = emptySet(), onWrite: (String) -> Unit): List<PairWay> { val s = app.velthar.game.Spot; val n = c.name.callName(); val e = app.velthar.game.Embers; val h = app.velthar.game.Hold
    val word = PairWay("✍️", tr("Ein Wort auf den Rücken", "A word on the back"), tr("$n schreibt mit dem Finger, du rätst. Danach schreibst du.", "$n writes with a finger, you guess. Then it is your turn.")) { onWrite(app.velthar.game.Trace.start()) }
    val hold = PairWay("😏", tr("Wer zuerst küsst, verliert", "Whoever kisses first loses"), if (c.holds.isEmpty()) tr("Komm $n immer näher, aber küss nicht.", "Come closer and closer to $n, but do not kiss.") else tr("Bisher: du ${h.won(c)}, $n ${h.lost(c)}.", "So far: you ${h.won(c)}, $n ${h.lost(c)}.")) { onWrite(h.start()) }
    val truth = PairWay("🗝️", tr("Wahrheit oder Kuss", "Truth or kiss"), tr("Reihum eine Frage. Wer nicht antworten will, küsst. $n merkt sich, was du sagst.", "One question each. Whoever will not answer kisses. $n remembers what you say.")) { onWrite(app.velthar.game.Candor.start()) }
    val find = if (!c.spotKnown) PairWay("🔎", tr("Empfindlichste Stelle", "Most sensitive spot"), tr("Such sie mit Küssen. $n sagt kalt, warm oder heiß.", "Look for it with kisses. $n says cold, warm or hot."), go = open) else PairWay("✨", tr("Genau da: ${s.of(c).name}", "Right there: ${s.of(c).name}"), tr("Du kennst die Stelle. $n weiß, dass du sie kennst.", "You know the spot. $n knows that you know.")) { onWrite(s.again(c)) }
    val mine = PairWay("🔎", if (c.mineKnown.isEmpty()) tr("Jetzt sucht $n deine", "Now $n looks for yours") else tr("$n noch einmal suchen lassen", "Let $n look again"), tr("Du sagst kalt, warm oder heiß.", "You say cold, warm or hot.")) { onWrite(s.seek()) }
    val ask = if (c.nights.isEmpty() || (e.secrets(c) - e.found(c)).isEmpty()) emptyList() else listOf(PairWay("💬", tr("Was magst du?", "What do you like?"), tr("$n verrät dir etwas, das du noch nicht weißt.", "$n tells you something you do not know yet.")) { onWrite(app.velthar.game.Knows.ask()) })
    val blind = PairWay("🙈", tr("Augen zu", "Eyes shut"), tr("$n berührt dich mit etwas, du errätst womit. Danach ist $n dran.", "$n touches you with something, you guess what it is. Then it is $n's turn.")) { onWrite(app.velthar.game.Blind.start()) }
    val dice = PairWay("🎲", tr("Zwei Würfel", "Two dice"), tr("Einer sagt, was, der andere, wo. Ihr seid abwechselnd dran.", "One says what, the other one where. You take turns.")) { onWrite(app.velthar.game.Tumble.start()) }
    val waltz = PairWay("🎶", tr("Ein Tanz", "A dance"), tr("Du führst Schritt für Schritt, oder du lässt dich führen und musst spüren, wohin.", "You lead step by step, or you let yourself be led and have to feel where to.")) { onWrite(app.velthar.game.Waltz.start()) }
    val reign = PairWay("👑", tr("Eine Stunde bestimmen", "An hour of orders"), tr("Eine Münze entscheidet, wer befiehlt. Jeder Befehl lässt sich streichen.", "A coin decides who gives the orders. Any order can be struck.")) { onWrite(app.velthar.game.Reign.start()) }
    fun day(at: Long) = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern(tr("d. MMMM", "d MMMM"), if (app.velthar.data.Lang.en) java.util.Locale.ENGLISH else java.util.Locale.GERMAN))
    val notes = app.velthar.game.Owe.open(c).sortedByDescending { it.at }.map { o -> PairWay(n.take(1), o.what, tr("$n schuldet dir", "$n owes you"), tr("${day(o.at)} · Antippen zum Einlösen", "${day(o.at)} · tap to call it in")) { onWrite(app.velthar.game.Owe.call(o.i)) } } +
        app.velthar.game.Owe.debts(c).sortedBy { it.at }.map { o -> PairWay(tr("Ich", "Me"), o.what, tr("Du schuldest $n", "You owe $n"), tr("${day(o.at)} · Antippen, um Wort zu halten", "${day(o.at)} · tap to keep your word"), true) { onWrite(app.velthar.game.Owe.keep(o.i)) } }
    return notes + listOf(truth, reign, waltz, dice, blind, word, hold, find).filter { it !== blind || "verbundene Augen" !in never } + (if (c.spotKnown) listOf(mine) else emptyList()) + ask }

/** Something for the two of them, with the rules in one line: nobody has to try a button to find out what it does. */
internal class PairWay(val icon: String, val title: String, val what: String, val signed: String? = null, val mine: Boolean = false, val go: () -> Unit)

/** Orders in the player's own words: the ones they like to give, and the ones they would like to hear. */
@Composable
internal fun OrderSlips(n: String, own: app.velthar.data.OwnOrders, start: Boolean = false, onOwn: (app.velthar.data.OwnOrders) -> Unit) { var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(start) }; var hers by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(start) }; var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }; var no by remember { mutableStateOf(false) }; val r = app.velthar.game.Reign
    if (!open) { TextButton({ open = true }, Modifier.heightIn(min = 48.dp)) { Text(tr("👑 Eigene Befehle schreiben", "👑 Write orders of your own") + (own.mine.size + own.theirs.size).let { if (it == 0) "" else " ($it)" }) }; return }
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) { Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Text(tr("👑 Eigene Befehle", "👑 Orders of your own"), style = MaterialTheme.typography.titleMedium)
        ChoiceGroup(listOf(false to tr("Du befiehlst", "You order"), true to tr("$n befiehlt", "$n orders")), hers, { hers = it; no = false })
        val mine = if (hers) own.theirs else own.mine; fun set(l: List<String>) = onOwn(if (hers) own.copy(theirs = l) else own.copy(mine = l))
        OutlinedTextField(text, { text = it.take(r.LONG); no = false }, Modifier.fillMaxWidth(), maxLines = 3, shape = MaterialTheme.shapes.large, isError = no, placeholder = { Text(if (hers) tr("Sag mir, was du gerade denkst", "Tell me what you're thinking") else tr("Bleib, wo du bist, und sieh mich an", "Stay where you are and look at me")) },
            supportingText = { Text(if (no) tr("Das geht nicht: Hier sind alle erwachsen.", "That won't do: everybody here is an adult.") else if (hers) tr("So, wie es zu dir gesagt werden soll. $n streut ihn ein, streichen kannst du ihn trotzdem.", "Just as it should be said to you. $n slips it in, and you can still strike it.") else tr("Steht dann unter deinen Befehlen. Geht er zu weit, sagt $n das.", "Will be among your orders. If it goes too far, $n will say so.")) },
            trailingIcon = { TextButton({ r.with(mine, text)?.let { set(it); text = "" } ?: run { no = true } }, enabled = text.trim().length >= 3) { Text(tr("Dazu", "Add")) } })
        if (mine.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { mine.forEach { s -> InputChip(true, { set(mine - s) }, label = { Text(s, Modifier.padding(vertical = 6.dp)) }, shape = MaterialTheme.shapes.medium, trailingIcon = { Text("✕", Modifier.semantics { contentDescription = tr("$s entfernen", "Remove $s") }) }) } } } } }

/** A note of hand as it was written: paper, their handwriting, and a seal with their initial. */
@Composable
private fun PaperNote(w: PairWay, tilt: Float, onTap: () -> Unit) { val ink = Color(0xFF3B2A1E)
    Surface(onTap, Modifier.fillMaxWidth().padding(horizontal = Gap.xs).graphicsLayer { rotationZ = tilt }, shape = androidx.compose.foundation.shape.RoundedCornerShape(3.dp), color = if (w.mine) Color(0xFFDDE3E6) else Color(0xFFF2E6CB), contentColor = ink, shadowElevation = 4.dp) {
        Row(Modifier.drawBehind { val x = size.width * 0.5f; val l = 1.5.dp.toPx(); drawLine(Color(0x22000000), Offset(x, 0f), Offset(x, size.height), l); drawLine(Color(0x55FFFFFF), Offset(x + l, 0f), Offset(x + l, size.height), l) }.padding(horizontal = Gap.m, vertical = Gap.s), horizontalArrangement = Arrangement.spacedBy(Gap.m), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(w.what, style = MaterialTheme.typography.labelLarge, color = ink); Text(w.title, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = HandFont), color = ink); Text(w.signed.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ink) }
            Box(Modifier.size(44.dp).drawBehind { drawCircle(if (w.mine) Color(0xFF1F4456) else Color(0xFF7E1F24)); drawCircle(if (w.mine) Color(0xFF2F5C70) else Color(0xFF9C2F33), radius = size.minDimension * 0.36f) }.clearAndSetSemantics {}, contentAlignment = androidx.compose.ui.Alignment.Center) { Text(w.icon, style = MaterialTheme.typography.titleLarge.copy(fontFamily = HandFont), color = Color(0xFFF6DCC8)) } } } }

@Composable
internal fun PairSheet(ways: List<PairWay>, foot: @Composable () -> Unit = {}, onDone: () -> Unit) = Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
    Text(tr("Zu zweit", "For the two of you"), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
    Text(tr("Ein Tipp schreibt dir den ersten Satz. Abgeschickt wird er erst von dir.", "A tap writes the first line. It is only sent when you send it."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    ways.filter { it.signed != null }.forEachIndexed { i, w -> PaperNote(w, if (i % 2 == 0) -0.8f else 0.7f) { onDone(); w.go() } }
    ways.filter { it.signed == null }.forEach { w -> Surface({ onDone(); w.go() }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) { Row(Modifier.padding(Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.m), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(w.icon, style = MaterialTheme.typography.headlineSmall); Column(Modifier.weight(1f)) { Text(w.title, style = MaterialTheme.typography.titleMedium); Text(w.what, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } } } }
    foot() }

/** A word on the back: the finger draws it, one letter after the other, and what was drawn fades again; below, what it could have been. */
@Composable
internal fun TraceBar(c: Character, s: app.velthar.game.Trace.State, haptics: Boolean, book: Boolean = false, onWrite: (String) -> Unit) { val t = app.velthar.game.Trace; val n = c.name.callName(); val write = { l: String -> onWrite(if (book) app.velthar.game.Spot.tale(l, n) else l) }; val at = app.velthar.game.Trace.At.FEEL
    Column(Modifier.fillMaxWidth()) {
        if (s.at == at) { var run by remember(s.word, s.key, s.wrong.size) { mutableIntStateOf(0) }; Traced(s.word, run, haptics, tr("$n schreibt dir mit dem Finger ein Wort mit ${s.word.length} Buchstaben auf den Rücken.", "$n draws a word of ${s.word.length} letters on your back."))
            Row(Modifier.fillMaxWidth().padding(horizontal = Gap.m), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Text(if (s.wrong.isEmpty()) tr("✍️ Was schreibt $n da?", "✍️ What is $n writing?") else tr("✍️ Nicht »${s.wrong.last()}«. Es beginnt mit ${s.word.first()}.", "✍️ Not “${s.wrong.last()}”. It starts with ${s.word.first()}."), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); TextButton({ run++ }) { Text(tr("Noch mal spüren", "Feel it again")) } }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { t.choices(s, c).forEach { w -> AssistChip({ write(t.guess(w)) }, { Text(w) }, Modifier.heightIn(min = 48.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)) } } }
        else { val mis = s.at == app.velthar.game.Trace.At.MISREAD
            Ways(if (mis) tr("✍️ $n hat »${s.said}« gelesen.", "✍️ $n read “${s.said}”.") else tr("✍️ Es war »${s.word}«. Und jetzt?", "✍️ It was “${s.word}”. And now?"), (if (mis) listOf(tr("Noch einmal, langsamer", "Once more, slowly") to t.again(s.word)) else emptyList()) + (tr("Noch ein Wort für mich", "Another word for me") to t.start()) + t.words().filter { it != s.word }.map { w -> tr("✍️ „$w“ schreiben", "✍️ Write “$w”") to t.write(w) }, write) } } }

/** Two dice that tumble and come to rest; the throw counts once it is taken, and until then it can be thrown again. */
@Composable
internal fun TumbleBar(vm: app.velthar.AppViewModel, c: Character, s: app.velthar.game.Tumble.State, book: Boolean = false, onWrite: (String) -> Unit) { val t = app.velthar.game.Tumble; val never = remember(c, vm.profile.filters) { app.velthar.game.Embers.never(vm.profile.filters, c) }; val n = c.name.callName(); val write = { l: String -> onWrite(if (book) app.velthar.game.Spot.tale(l, n) else l) }
    var got by remember(s.count, s.at) { mutableStateOf<app.velthar.game.Tumble.Throw?>(null) }; var mine by remember(s.count, s.at) { mutableStateOf(false) }; var run by remember(s.count, s.at) { mutableIntStateOf(0) }; var rolling by remember { mutableStateOf(false) }; val turn = remember { androidx.compose.animation.core.Animatable(0f) }; val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(run) { if (run > 0) { rolling = true; turn.snapTo(0f); for (i in 1..7) { got = t.roll(vm.profile, got, never = never); if (vm.data.settings.haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove); turn.animateTo(i * 90f, androidx.compose.animation.core.tween(50 + i * 14)) }; got = t.roll(vm.profile, s.last, never = never); turn.animateTo(720f, androidx.compose.animation.core.tween(180)); rolling = false } }
    fun go(me: Boolean) { mine = me; run++ }
    val show = got ?: s.last; Column(Modifier.fillMaxWidth().padding(horizontal = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Text(if (rolling) tr("🎲 Sie rollen …", "🎲 They are rolling …") else if (got != null) (if (mine) tr("🎲 Du bist dran. $n hält still.", "🎲 Your turn. $n holds still.") else tr("🎲 $n ist dran.", "🎲 It is $n's turn.")) else if (show == null) tr("🎲 Wer ist zuerst dran?", "🎲 Who goes first?") else tr("🎲 Wer ist jetzt dran?", "🎲 Whose turn is it now?"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { @Composable fun die(icon: String, label: String, way: Float) = Surface(Modifier.weight(1f).heightIn(min = 64.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, border = androidx.compose.foundation.BorderStroke(1.dp, if (got != null && !rolling) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                Row(Modifier.padding(Gap.s), horizontalArrangement = Arrangement.spacedBy(Gap.s, androidx.compose.ui.Alignment.CenterHorizontally), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Text(icon, Modifier.graphicsLayer { rotationZ = turn.value * way }, style = MaterialTheme.typography.headlineSmall); Text(label, style = MaterialTheme.typography.titleSmall) } }
            die(show?.what?.icon ?: "🎲", show?.what?.name ?: tr("Was?", "What?"), 1f); die(show?.spot?.icon ?: "🎲", show?.spot?.name ?: tr("Wo?", "Where?"), -1f) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalArrangement = Arrangement.spacedBy(6.dp)) { val chip = androidx.compose.foundation.shape.RoundedCornerShape(24.dp); @Composable fun way(label: String, does: () -> Unit) = AssistChip(does, { Text(label) }, Modifier.heightIn(min = 48.dp), enabled = !rolling, shape = chip)
            val take = got; if (take != null) { Button({ write(t.line(take, mine)) }, Modifier.heightIn(min = 48.dp), enabled = !rolling) { Text(tr("Gilt", "It counts")) }; way(tr("Neu würfeln", "Throw again")) { run++ } }
            else { val me = tr("Ich", "Me"); val them = n; if (s.at == app.velthar.game.Tumble.At.THEIRS) { way(me) { go(true) }; way(them) { go(false) } } else { way(them) { go(false) }; way(me) { go(true) } }; if (s.last != null) way(tr("Noch mal, langsamer", "Again, but slower")) { write(t.slower()) } } } } }

/** An hour of orders: the candle, and beside it whose word counts. Every order can be struck, and that is as easy as obeying. */
@Composable
internal fun ReignBar(c: Character, s: app.velthar.game.Reign.State, book: Boolean = false, onWrite: (String) -> Unit) { val r = app.velthar.game.Reign; val n = c.name.callName(); val write = { l: String -> onWrite(if (book) app.velthar.game.Spot.tale(l, n) else l) }; val end = s.at == app.velthar.game.Reign.At.END
    Row(Modifier.fillMaxWidth().padding(horizontal = Gap.m), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Candle(s.left / r.ORDERS.toFloat())
        Column(Modifier.weight(1f).padding(start = Gap.m), verticalArrangement = Arrangement.spacedBy(6.dp)) { val left = if (s.coin) (if (s.mine) tr("Kopf gewinnt", "heads wins") else tr("Zahl gewinnt", "tails wins")) else if (s.left == 1) tr("letzter Befehl", "last order") else tr("noch ${s.left} Befehle", "${s.left} orders left")
            Text(if (end) tr("Die Kerze ist aus. Jetzt befiehlt niemand mehr.", "The candle is out. Nobody gives orders any more.") else if (s.mine) tr("Du bestimmst · $left", "You decide · $left") else tr("$n bestimmt · $left", "$n decides · $left"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            s.next?.let { Text(tr("„${s.says(it)}“", "“${s.says(it)}”"), style = MaterialTheme.typography.titleMedium) } } }
    if (end) Ways("", r.ends(), write) else if (s.mine) Ways("", listOf(tr("✍️ Eigener Befehl", "✍️ An order of my own") to r.free()) + s.ownOrders.map { "✍️ $it" to r.free() + it } + r.choices(s).map { r.MINE[it].name to r.order(it) }) { l -> write(l) } else Ways("", listOf(tr("Gehorchen", "Obey") to s.aye(s.next!!), tr("Den streichen", "Strike that one") to r.strike()), write) }

/** The dance from above: two pairs of feet, and how much floor is left between them. Below it the steps, or what a hand has just said. */
@Composable
internal fun WaltzBar(vm: app.velthar.AppViewModel, c: Character, s: app.velthar.game.Waltz.State, book: Boolean = false, onWrite: (String) -> Unit) { val w = app.velthar.game.Waltz; val n = c.name.callName(); val write = { l: String -> onWrite(if (book) app.velthar.game.Spot.tale(l, n) else l) }
    var taking by remember(s.count, s.at) { mutableStateOf(false) }; val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val end = app.velthar.game.Waltz.At.END; val led = s.at == app.velthar.game.Waltz.At.FOLLOW && !taking
    LaunchedEffect(s.count) { if (s.next != null && s.fresh && vm.data.settings.haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DanceFloor(s, tr("Zwischen euch: ${w.room(s.close)}", "Between you: ${w.room(s.close)}"))
        Text("🎶 " + (if (s.at == end) tr("Wange an Wange. Ihr tanzt eigentlich gar nicht mehr.", "Cheek to cheek. You aren't really dancing any more.") else if (led) (if (s.wrong) tr("Autsch, falsche Richtung. ", "Ouch, wrong way. ") else "") + w.STEPS[s.next!!].hint(n) + tr(" Wohin?", " Where to?")
            else tr("Du führst. Zwischen euch: ${w.room(s.close)}.", "You lead. Between you: ${w.room(s.close)}.")), Modifier.padding(horizontal = Gap.m), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        @Composable fun way(icon: String, label: String, does: () -> Unit) = AssistChip(does, { Text(label.replaceFirstChar { it.uppercase() }) }, Modifier.heightIn(min = 48.dp), leadingIcon = if (icon.isEmpty()) null else ({ Text(icon) }), shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
        val ways: @Composable () -> Unit = { if (s.at == end) w.ends().forEach { (l, x) -> way("", l) { write(x) } }
            else if (led) { w.choices(s).forEach { i -> way("", w.STEPS[i].follow) { write(w.follow(i)) } }; way("🤚", tr("Ich will führen", "Let me lead")) { taking = true } }
            else { way("🤝", tr("Du führst", "You lead")) { write(w.yields()) }; w.STEPS.forEachIndexed { i, x -> if (i != s.last) way(x.icon, x.lead) { write(w.lead(i)) } } } }
        // Where there is something to find out, every answer is in sight; only a low screen has to scroll.
        if (led && androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenHeightDp / it.fontScale >= 700 }) FlowRow(Modifier.fillMaxWidth().padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalArrangement = Arrangement.spacedBy(6.dp)) { ways() }
        else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { ways() } } }

@Composable
private fun DanceFloor(s: app.velthar.game.Waltz.State, told: String) { val move = remember(s.count, s.since) { androidx.compose.animation.core.Animatable(0f) }; LaunchedEffect(s.count, s.since) { move.animateTo(1f, androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    val you = MaterialTheme.colorScheme.primary; val them = MaterialTheme.colorScheme.onSurface; val floor = MaterialTheme.colorScheme.surfaceContainerHigh; val line = MaterialTheme.colorScheme.outlineVariant
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().padding(horizontal = Gap.m).height(92.dp).clip(MaterialTheme.shapes.large).semantics { contentDescription = told }) { val t = move.value; val h = size.height; val mid = androidx.compose.ui.geometry.Offset(size.width / 2, h / 2)
        drawRect(floor); val plank = 14.dp.toPx(); var y = plank; while (y < h) { drawLine(line.copy(alpha = 0.35f), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1f); y += plank }
        drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(you.copy(alpha = 0.22f), androidx.compose.ui.graphics.Color.Transparent), mid, h * 1.5f), h * 1.5f, mid)
        // The two face each other from left and right; every step leaves less floor between them.
        val was = if (s.count == 0 || s.wrong) s.close else maxOf(1, s.close - 1); val near = was + (s.close - was) * t; val gap = h * (1.55f - 0.29f * near); val arc = kotlin.math.sin(t * Math.PI).toFloat(); val i = s.last
        val dx = when (i) { 0 -> 1f; 1 -> -1f; else -> 0f } * arc * h * 0.35f; val dy = (if (i == 2) arc else 0f) * h * 0.16f; val spin = if (i == 3) 360f * t else 0f; val lean = if (i == 4) arc * 18f else 0f; val sway = if (i == 5 || s.close >= app.velthar.game.Waltz.CLOSE) kotlin.math.sin(t * Math.PI * 4).toFloat() * h * 0.05f else 0f
        fun feet(x: Float, turn: Float, tint: androidx.compose.ui.graphics.Color) { val at = androidx.compose.ui.geometry.Offset(mid.x + x + dx, mid.y + dy + sway); val long = h * 0.46f; val wide = h * 0.17f
            // A sole and a heel each, the toes a little outwards.
            withTransform({ rotate(turn, at) }) { for (side in listOf(-1, 1)) { val foot = androidx.compose.ui.geometry.Offset(at.x, at.y + side * h * 0.16f); withTransform({ rotate(side * 9f, foot) }) {
                drawOval(tint, androidx.compose.ui.geometry.Offset(foot.x - long * 0.12f, foot.y - wide / 2), androidx.compose.ui.geometry.Size(long * 0.66f, wide)); drawRoundRect(tint, androidx.compose.ui.geometry.Offset(foot.x - long * 0.17f, foot.y - wide * 0.34f), androidx.compose.ui.geometry.Size(long * 0.3f, wide * 0.68f))
                drawRoundRect(tint, androidx.compose.ui.geometry.Offset(foot.x - long * 0.48f, foot.y - wide * 0.42f), androidx.compose.ui.geometry.Size(long * 0.27f, wide * 0.84f), androidx.compose.ui.geometry.CornerRadius(wide * 0.36f)) } } } }
        // Whoever is led is the one who turns and leans.
        val theyMove = s.meant == null; feet(-gap / 2 - h * 0.25f, if (theyMove) 0f else spin - lean, you); feet(gap / 2 + h * 0.25f, 180f + if (theyMove) spin + lean else 0f, them) } }

/** Eyes shut: what it feels like, drawn and in words, and below what it could be; then everything one could touch them with. */
@Composable
internal fun BlindBar(c: Character, s: app.velthar.game.Blind.State, haptics: Boolean, book: Boolean = false, onWrite: (String) -> Unit) { val b = app.velthar.game.Blind; val n = c.name.callName(); val write = { l: String -> onWrite(if (book) app.velthar.game.Spot.tale(l, n) else l) }
    if (s.at == app.velthar.game.Blind.At.FEEL) Column(Modifier.fillMaxWidth()) { var run by remember(s.key, s.wrong.size) { mutableIntStateOf(0) }; Stroked(s.thing, run, haptics, s.thing.feel)
        Row(Modifier.fillMaxWidth().padding(horizontal = Gap.m), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Text("🙈 " + (if (s.wrong.isEmpty()) tr("Womit berührt $n dich?", "What is $n touching you with?") else tr("Nicht: ${b.THINGS[s.wrong.last()].name}. ${s.thing.more}. ", "Not the ${b.THINGS[s.wrong.last()].name}. ${s.thing.more}. ") + s.thing.feel + "."), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); TextButton({ run++ }) { Text(tr("Noch mal", "Again")) } }
        // All the answers at once: the right one must not hide behind the edge. Only a low screen has to scroll.
        val chips: @Composable () -> Unit = { b.choices(s, c).forEach { t -> AssistChip({ write(b.guess(t)) }, { Text(t.name.replaceFirstChar { it.uppercase() }) }, Modifier.heightIn(min = 48.dp), leadingIcon = { Text(t.icon) }, shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)) } }
        if (androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenHeightDp / it.fontScale < 700 }) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { chips() }
        else FlowRow(Modifier.fillMaxWidth().padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalArrangement = Arrangement.spacedBy(6.dp)) { chips() } }
    else if (b.wishes(s).isNotEmpty()) Ways(tr("🎁 Auf Anhieb: ${s.thing.name}! Du hast einen Wunsch frei.", "🎁 Right away: ${s.thing.name}! You get a wish."), b.wishes(s).map { it.name to it.ask } + app.velthar.game.Owe.chips(c, 1) + b.THINGS.filter { it !== s.thing }.take(3).map { t -> "${t.icon} ${t.name.replaceFirstChar { it.uppercase() }}" to b.touch(t) }, write)
    else { val theirs = s.at == app.velthar.game.Blind.At.READ || s.at == app.velthar.game.Blind.At.MISREAD; val again = tr("🙈 Ich mache die Augen zu", "🙈 I shut my eyes") to b.start(); val mine = b.THINGS.filter { it !== s.thing }.map { t -> "${t.icon} ${t.name.replaceFirstChar { it.uppercase() }}" to b.touch(t) }
        Ways(if (theirs) (if (s.at == app.velthar.game.Blind.At.READ) tr("🙈 $n hat es erraten.", "🙈 $n guessed it.") else tr("🙈 $n tippt auf: ${b.THINGS[s.said].name}. Es war: ${s.thing.name}.", "🙈 $n says ${b.THINGS[s.said].name}. It was: ${s.thing.name}.")) else tr("🙈 Es war: ${s.thing.name}. Womit berührst du jetzt $n?", "🙈 It was: ${s.thing.name}. What do you touch $n with?"), if (theirs) listOf(again) + mine else mine + again, write) } }

/** The touch itself: a feather is a few thin lines that tremble, ice one broad stroke with drops behind it. Like the finger, it does not follow the system's animation scale. */
@Composable
private fun Stroked(t: app.velthar.game.Blind.Thing, run: Int, haptics: Boolean, told: String) { val whole = 2_800f; var now by remember(t, run) { mutableFloatStateOf(0f) }; val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current; val ink = MaterialTheme.colorScheme.primary; val skin = MaterialTheme.colorScheme.surfaceContainerHigh
    LaunchedEffect(t, run) { val first = withFrameMillis { it }; var felt = -1; while (now < whole) { now = withFrameMillis { it - first }.toFloat(); val i = (now / t.beat).toInt(); if (i != felt) { felt = i; if (haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) } } }
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().padding(horizontal = Gap.m, vertical = Gap.xs).height(64.dp).clip(MaterialTheme.shapes.large).semantics { contentDescription = told }) {
        drawRect(skin); val part = (now / whole).coerceIn(0f, 1f); val steps = 90; val from = 20.dp.toPx(); val w = size.width - 2 * from
        fun at(i: Int, k: Int): androidx.compose.ui.geometry.Offset { val x = i / steps.toFloat(); val off = (k - (t.strands - 1) / 2f) * (if (t.strands > 1) 30f / t.strands else 0f); return androidx.compose.ui.geometry.Offset(from + w * x, size.height / 2 + (kotlin.math.sin(x * 9.0).toFloat() * 9f + off * (0.55f + 0.45f * kotlin.math.sin(x * 14.0 + k).toFloat()) + t.shake * 5f * kotlin.math.sin(i * 1.9 + k * 2.3).toFloat()).dp.toPx()) }
        val upto = (part * steps).toInt(); for (k in 0 until t.strands) for (i in 0 until upto) { val age = (upto - i) / steps.toFloat(); val fade = (1f - age * 0.85f).coerceIn(0.12f, 1f) * (if (t.wide > 8f) 0.5f else 0.9f)
            if (t.drops && t.strands == 1 && t.beat > 200) { if (i % 12 == 0) drawCircle(ink.copy(alpha = fade), t.wide.dp.toPx() / 2, at(i, k)) } else drawLine(ink.copy(alpha = fade), at(i, k), at(i + 1, k), t.wide.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Butt)
            if (t.drops && t.beat < 200 && i % 9 == 4) drawCircle(ink.copy(alpha = fade), 2.2.dp.toPx(), at(i, k).let { androidx.compose.ui.geometry.Offset(it.x, it.y + (t.wide * 0.5f + 5f + i % 4 * 2f).dp.toPx()) }) }
        if (upto in 1 until steps) drawCircle(ink, (t.wide * 0.5f).coerceIn(5f, 12f).dp.toPx(), at(upto, (t.strands - 1) / 2)) } }

/** Truth or kiss: the question that is waiting, or the ones to ask. */
@Composable
internal fun CandorBar(c: Character, s: app.velthar.game.Candor.State, book: Boolean = false, onWrite: (String) -> Unit) { val t = app.velthar.game.Candor; val n = c.name.callName(); val at = app.velthar.game.Candor.At.ASKED; val write = { l: String -> onWrite(if (book) app.velthar.game.Spot.tale(l, n) else l) }
    if (s.at == at) Column(Modifier.fillMaxWidth()) { Text("🗝️ „${s.q.text}“".let { if (app.velthar.data.Lang.en) "🗝️ “${s.q.text}”" else it }, Modifier.padding(horizontal = Gap.m, vertical = Gap.xs), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton({ onWrite(t.honest(if (book) n else "")) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Ehrlich antworten", "Answer honestly")) }
            FilledTonalButton({ write(t.kiss()) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("💋 Lieber küssen", "💋 Rather kiss")) }
            FilledTonalButton({ write(t.mum()) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("🤐 Für mich behalten", "🤐 Keep it to myself")) } } }
    else { val mine = s.at == app.velthar.game.Candor.At.TOLD || s.at == app.velthar.game.Candor.At.DODGED
        Ways(if (mine) tr("🗝️ Jetzt ist $n wieder dran.", "🗝️ Now it is $n's turn again.") else tr("🗝️ Du darfst $n etwas fragen.", "🗝️ You may ask $n something."), (if (mine) listOf(tr("Frag mich was", "Ask me something") to t.next()) else emptyList()) + t.questions(s, c).map { q -> q.text to t.ask(q) }, write) } }

/** The finger itself. It does not follow the system's animation scale: without the movement there would be nothing to feel. */
@Composable
private fun Traced(word: String, run: Int, haptics: Boolean, told: String) { val each = 1_050f; val stay = 900f; var now by remember(word, run) { mutableFloatStateOf(0f) }; val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current; val ink = MaterialTheme.colorScheme.primary; val skin = MaterialTheme.colorScheme.surfaceContainerHigh
    LaunchedEffect(word, run) { val first = withFrameMillis { it }; var felt = -1; while (now < word.length * each + stay) { now = withFrameMillis { it - first }.toFloat(); val i = (now / each * 3).toInt(); if (i != felt && i < word.length * 3) { felt = i; if (haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) } } }
    val lines = remember(word) { word.map { app.velthar.game.Trace.strokes(it) } }
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().padding(horizontal = Gap.m, vertical = Gap.xs).height(76.dp).clip(MaterialTheme.shapes.large).semantics { contentDescription = told }) {
        drawRect(skin); val u = minOf(size.height * 0.68f / 14f, size.width / (word.length * 14f)); val top = (size.height - 14f * u) / 2; val left = (size.width - (word.length * 14f - 4f) * u) / 2
        lines.forEachIndexed { k, strokes -> val began = k * each; val whole = strokes.sumOf { l -> l.zipWithNext { a, b -> kotlin.math.hypot(b.first - a.first, b.second - a.second).toDouble() }.sum() }.toFloat(); var way = 0f
            strokes.forEach { l -> l.zipWithNext { a, b -> val len = kotlin.math.hypot(b.first - a.first, b.second - a.second); val t0 = began + way / whole * each * 0.85f; val t1 = began + (way + len) / whole * each * 0.85f; way += len
                if (now > t0) { val part = if (t1 <= t0) 1f else ((now - t0) / (t1 - t0)).coerceIn(0f, 1f); val fade = (1f - (now - t1).coerceAtLeast(0f) / (each + stay * 0.6f)).coerceIn(0f, 1f)
                    fun at(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(left + (k * 14f + x) * u, top + y * u)
                    val from = at(a.first, a.second); val to = at(a.first + (b.first - a.first) * part, a.second + (b.second - a.second) * part)
                    if (fade > 0f) { drawLine(ink.copy(alpha = fade * 0.22f), from, to, 11.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round); drawLine(ink.copy(alpha = fade), from, to, 4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round) }
                    if (part < 1f) drawCircle(ink, 7.dp.toPx(), to) } } } } } }

/** What is going on in secret at this fire and could go on now. */
@Composable
internal fun hushAt(vm: app.velthar.AppViewModel, g: GroupChat, members: List<Character>) = remember(g.messages, vm.profile) { app.velthar.game.Hush.state(g.messages, app.velthar.game.Grown.cast(vm.profile, members, g.messages), members) }?.takeIf { !it.answered && g.messages.lastOrNull()?.role == "assistant" }

/** Something secret at the fire: how much the others have noticed, and what one could dare next. Until it has begun it is one small button. */
@Composable
internal fun HushBar(s: app.velthar.game.Hush.State, onLeave: () -> Unit, onWrite: (String) -> Unit) { val h = app.velthar.game.Hush; val n = s.who.name.callName(); var open by remember(s.who.id) { mutableStateOf(false) }
    if (!s.on && !open) { AssistChip({ open = true }, { Text(tr("Heimlich mit $n …", "In secret with $n …")) }, Modifier.padding(horizontal = Gap.m).heightIn(min = 48.dp), leadingIcon = { Text("🤫") }, shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)); return }
    Column(Modifier.fillMaxWidth()) {
        Ways(h.says(s), when { s.caught -> app.velthar.game.Hush.Reply.entries.map { it.title to it.line(n) }
            else -> h.moves(s).map { it.title + " " + "●".repeat(it.risk) to it.line(n) } + if (s.seen > 0 && !s.won) listOf(tr("Harmlos tun", "Look innocent") to h.calm()) else emptyList() }.let { l -> if (s.seen >= 3 && !s.caught) l.takeLast(1) + l.dropLast(1) else l }, onWrite)
        if (s.won) FilledTonalButton(onLeave, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(horizontal = Gap.m).heightIn(min = 48.dp)) { Text(tr("Unbemerkt zu zweit weggehen", "Slip away unnoticed")) }
        val part = s.seen / h.CAUGHT.toFloat(); val told = tr("Aufgefallen: ${s.seen} von ${h.CAUGHT}", "Noticed: ${s.seen} of ${h.CAUGHT}")
        androidx.compose.material3.LinearProgressIndicator({ part }, Modifier.fillMaxWidth().padding(horizontal = Gap.m, vertical = Gap.xs).semantics { contentDescription = told }, color = if (s.seen >= 3) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) } }

/** Before an evening for two: this one or that one? */
@Composable
internal fun WearBar(name: String, ways: List<Pair<String, String>>, onWrite: (String) -> Unit) = Ways(tr("👗 Was soll $name an eurem Abend tragen?", "👗 What should $name wear for your evening?"), ways, onWrite)

@Composable
internal fun Ways(asks: String, ways: List<Pair<String, String>>, onWrite: (String) -> Unit) = Column(Modifier.fillMaxWidth().padding(bottom = Gap.xs)) {
    if (asks.isNotEmpty()) Text(asks, Modifier.padding(horizontal = Gap.m), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    @Composable fun way(label: String, line: String) = AssistChip({ onWrite(line) }, { Text(label, Modifier.widthIn(max = 232.dp).padding(vertical = if (label.length > 28) 6.dp else 0.dp)) }, Modifier.heightIn(min = 48.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
    // The last of two or three answers is the no: it must not lie beyond the edge of a small phone.
    if (ways.size <= 3 && ways.none { it.first.length > 28 }) FlowRow(Modifier.fillMaxWidth().padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { ways.forEach { (label, line) -> way(label, line) } }
    else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        // A whole question goes on two lines: otherwise a single one fills a small phone, and nobody sees that there are more.
        ways.forEach { (label, line) -> way(label, line) } } }

/** What has happened to coats and candles so far; a tap writes the line that changes it. */
@Composable
internal fun SofarBar(s: app.velthar.game.Sofar.State, name: String, tale: Boolean = false, onWrite: (String) -> Unit) { if (s.nothing) return; val z = app.velthar.game.Sofar
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        @Composable fun chip(label: String, does: String, line: String) = AssistChip({ onWrite(line) }, label = { Text(label, Modifier.semantics { contentDescription = "$label. $does" }) }, shape = MaterialTheme.shapes.medium, colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, labelColor = MaterialTheme.colorScheme.onSurfaceVariant))
        if (s.dark) chip(tr("🌙 Licht aus", "🌙 Light out"), tr("Kerze anzünden", "Light a candle"), if (tale) z.lit().trim('*') else z.lit())
        if (s.yours.isNotEmpty() || s.hers.isNotEmpty()) Text(tr("Abgelegt:", "Taken off:"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        s.yours.forEach { chip(tr("du · $it", "you · $it"), tr("Wieder anziehen", "Put it back on"), if (tale) z.again(it, true, name) else z.again(it, true)) }
        s.hers.forEach { chip("$name · $it", tr("Wieder anziehen", "Put it back on"), if (tale) z.again(it, false, name) else z.again(it, false)) } } }

/** Everything that can be directed, on one page. Stays open: two go together. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CueSheet(cues: List<app.velthar.game.Embers.Cue>, on: List<String>, tap: (String) -> Unit, done: () -> Unit) = Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.l).padding(bottom = Gap.l).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
    Text(tr("Regie", "Directing"), style = MaterialTheme.typography.headlineSmall)
    Text(tr("Für die nächste Antwort. Zwei gehen zusammen, wenn sie sich nicht widersprechen.", "For the next answer. Two go together, unless they pull in opposite directions."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    app.velthar.game.Embers.sorted(cues).forEach { (name, l) -> Text(name, Modifier.padding(top = Gap.s), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { l.forEach { q -> FilterChip(q.key in on, { tap(q.key) }, label = { Text(q.name) }, shape = MaterialTheme.shapes.medium) } } }
    Button(done, modifier = Modifier.fillMaxWidth().padding(top = Gap.s).heightIn(min = 52.dp), shapes = ButtonDefaults.shapes()) { Text(tr("Fertig", "Done")) } }

/** What should happen next, in the player's own words: for whoever tells it, not for the companion. What was good can be kept and tapped next time. */
@Composable
internal fun OwnCue(was: String, kept: List<String> = emptyList(), onKept: (List<String>) -> Unit = {}, take: (String) -> Boolean) = Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.l).padding(bottom = Gap.l).imePadding().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(Gap.m)) { var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(was) }; var no by remember { mutableStateOf(false) }
    Text(tr("Was soll als Nächstes passieren?", "What should happen next?"), style = MaterialTheme.typography.titleLarge)
    OutlinedTextField(text, { text = it.take(app.velthar.game.Embers.OWN_MOST); no = false }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 5, shape = MaterialTheme.shapes.large, isError = no,
        placeholder = { Text(tr("Das Licht geht aus, und keiner macht es wieder an", "The light goes out, and nobody turns it on again")) },
        supportingText = { Text(if (no) tr("Das geht nicht: Hier sind alle erwachsen.", "That won't do: everybody here is an adult.") else tr("Nur für die nächste Antwort. Die Figur erfährt nichts davon, und ihr Nein gilt weiter.", "Only for the next answer. They never learn of it, and their no still counts.")) })
    val known = kept.any { it.equals(text.trim(), true) }
    if (text.isNotBlank()) FilterChip(known, { if (known) onKept(kept.filterNot { it.equals(text.trim(), true) }) else app.velthar.game.Embers.kept(kept, text).let { if (it == kept) no = true else onKept(it) } }, label = { Text(if (known) tr("★ Gemerkt", "★ Kept") else tr("☆ Für später merken", "☆ Keep for later")) }, shape = MaterialTheme.shapes.medium)
    Button({ if (!take(text)) no = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shapes = ButtonDefaults.shapes(), enabled = text.isNotBlank() || was.isNotEmpty()) { FitText(if (text.isBlank()) tr("Weglassen", "Leave it out") else tr("So machen", "Do it"), LocalTextStyle.current) }
    if (kept.isNotEmpty()) { Text(tr("Deine gemerkten", "The ones you kept"), Modifier.padding(top = Gap.s), style = MaterialTheme.typography.titleSmall)
        kept.forEach { k -> Surface({ if (!take(k)) no = true }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) { Row(Modifier.padding(start = Gap.m), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(k, Modifier.weight(1f).padding(vertical = Gap.s), style = MaterialTheme.typography.bodyMedium)
            IconButton({ onKept(kept - k) }) { Text("✕", Modifier.semantics { contentDescription = tr("„$k“ vergessen", "Forget “$k”") }) } } } } } }

/** Under a play: the way out of it, and afterwards what of it should be remembered. Nothing is kept without a tap. */
@Composable
internal fun PlayBar(running: Dates.Plan?, over: Dates.Plan?, likes: Map<String, Boolean>, onLikes: (Map<String, Boolean>) -> Unit, onOver: () -> Unit) {
    if (over != null) LearnBar(tr("Fürs nächste Mal merken? Einmal tippen: gern. Zweimal: nie.", "Remember for next time? Tap once: gladly. Twice: never."), Dates.made(over), likes, onLikes)
    else if (running != null) TextButton(onOver, Modifier.padding(horizontal = Gap.s)) { Text(tr("🎭 Maske ab: Spiel beenden und reden", "🎭 Masks off: end the game and talk")) }
}

/** What was part of it: a yes or a no for the next time. */
@Composable
internal fun LearnBar(ask: String, keys: List<String>, likes: Map<String, Boolean>, onLikes: (Map<String, Boolean>) -> Unit) { val names = app.velthar.game.Embers.WISHES.toMap(); val cs = MaterialTheme.colorScheme
        Column(Modifier.fillMaxWidth().padding(horizontal = Gap.m, vertical = Gap.xs)) { Text(ask, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { keys.forEach { k -> val v = likes[k]
                FilterChip(v != null, { onLikes(app.velthar.game.Embers.tapped(likes, k)) }, label = { Text(when (v) { true -> "♥ "; false -> "✕ "; null -> "" } + (names[k] ?: k)) }, shape = MaterialTheme.shapes.medium,
                    colors = if (v == false) FilterChipDefaults.filterChipColors(selectedContainerColor = cs.errorContainer, selectedLabelColor = cs.onErrorContainer) else FilterChipDefaults.filterChipColors()) } } } }

/** Which moment was the best: asked once it has grown quiet, right there, and answered on the page of the evening. */
@Composable
private fun HeartBar(vm: app.velthar.AppViewModel, turns: List<ChatMessage>, p: Profile, who: List<Character>, book: String) { var open by remember { mutableStateOf<String?>(null) }
    val quiet = remember(turns, p.filters) { app.velthar.game.Grown.sensual(p) && app.velthar.game.Embers.at(turns, p.filters.safeword) == app.velthar.game.Embers.At.AFTER }
    val c = who.firstOrNull { it.id == open } ?: (if (quiet) who.firstOrNull { app.velthar.game.Nights.tonight(it, turns, book) != null } else null) ?: return; val n = app.velthar.game.Nights.tonight(c, turns, book) ?: return
    if (quiet) AssistChip({ open = c.id }, { Text(if (n.best.isEmpty()) tr("♡ Dein liebster Augenblick?", "♡ Your favourite moment?") else tr("♥ Liebster Augenblick gemerkt", "♥ Favourite moment kept")) }, Modifier.padding(horizontal = Gap.m), shape = MaterialTheme.shapes.medium)
    if (open != null) NightSheet(vm, c, n) { open = null } }

/** The same after any love scene. The chips stay while one taps, so a yes can still become a no. */
@Composable
internal fun AfterBar(vm: app.velthar.AppViewModel, turns: List<ChatMessage>, p: Profile, who: List<Character> = emptyList(), book: String = "") { val keys = remember(turns.size) { app.velthar.game.Embers.wasPart(turns, p) }
    HeartBar(vm, turns, p, who, book)
    if (keys.isNotEmpty()) LearnBar(tr("Das war heute dabei. Einmal tippen: gern wieder. Zweimal: nie.", "This was part of tonight. Tap once: gladly again. Twice: never."), keys, vm.profile.filters.likes) { m -> vm.updateProfile { it.copy(filters = it.filters.copy(likes = m)) } } }

/** The evening the two of you agreed on. Until then you can get something ready; they don't know. */
@Composable
internal fun TrystBar(line: String, t: app.velthar.data.Plan, preps: List<Pair<String, String>>, name: String, open: Boolean = false, onPrep: ((app.velthar.data.Plan) -> Unit)?, onOff: () -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = Gap.m)) {
    var on by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(open) }; var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }; var no by remember { mutableStateOf(false) }; val cs = MaterialTheme.colorScheme; val names = preps.toMap()
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Text("🌙 $line", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
        Row { if (onPrep != null) TextButton({ on = !on }) { Text(if (on) tr("Fertig", "Done") else if (t.bring.isEmpty()) tr("Vorbereiten", "Get ready") else tr("Vorbereitet: ${t.bring.size}", "Ready: ${t.bring.size}")) }; TextButton(onOff) { Text(tr("Absagen", "Call off")) } } }
    if (on && onPrep != null) Column {
        Text(tr("Bis zu ${app.velthar.game.Tryst.MOST} Dinge. $name weiß nichts davon, bis es so weit ist.", "Up to ${app.velthar.game.Tryst.MOST} things. $name won't know until it's time."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        FlowRow(Modifier.heightIn(max = 210.dp).verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { (t.bring.filter { it !in names } + preps.map { it.first }).forEach { k -> FilterChip(k in t.bring, { onPrep(app.velthar.game.Tryst.tapped(t, k)) }, label = { Text(names[k] ?: k) }, shape = MaterialTheme.shapes.medium, colors = FilterChipDefaults.filterChipColors(containerColor = cs.surfaceContainer, labelColor = cs.onSurface)) } }
        OutlinedTextField(text, { text = it.take(80); no = false }, Modifier.fillMaxWidth(), label = { Text(tr("Etwas Eigenes", "Something of your own")) }, singleLine = true, shape = MaterialTheme.shapes.large, isError = no, supportingText = if (no) ({ Text(tr("Das geht nicht: Hier sind alle erwachsen.", "That won't do: everybody here is an adult.")) }) else null,
            trailingIcon = { TextButton({ app.velthar.game.Tryst.own(t, text)?.let { onPrep(it); text = "" } ?: run { no = true } }, enabled = text.trim().length >= 2) { Text(tr("Dazu", "Add")) } }) } }

/** The evening has come: what you got ready, to bring out when you like. */
@Composable
internal fun HandBar(things: List<String>, names: Map<String, String>, onShow: (String) -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = Gap.m)) {
    Text(tr("Das hast du dabei. Tippen, um es hervorzuholen.", "This is what you brought. Tap to bring it out."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { things.forEach { k -> AssistChip({ onShow(app.velthar.game.Tryst.shown(k)) }, label = { Text(names[k] ?: k) }, shape = MaterialTheme.shapes.medium, colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) } } }

/** Fills in closeness and limits from the sliders. What somebody wrote themselves is never written over: then there is no button. */
@Composable
internal fun CloseDraft(c: Character, onDraft: (String) -> Unit) {
    var n by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableIntStateOf(-1) }; val now = c.categories[app.velthar.data.CLOSE_KEY].orEmpty()
    if (now.isNotBlank() && (n < 0 || now != app.velthar.game.Embers.draft(c, n))) return
    TextButton({ n++; onDraft(app.velthar.game.Embers.draft(c, n)) }) { Text(if (now.isBlank()) tr("✨ Vorschlag aus den Reglern", "✨ Suggest from the sliders") else tr("✨ Anderer Vorschlag", "✨ Another suggestion")) }
}
