package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.ai.Multiplayer
import app.velthar.data.*
import app.velthar.game.Checks
import app.velthar.ui.street.Climate
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin
import app.velthar.ui.street.indoors

/** For pictures: an adventure opens from within. */
internal var withinAtOnce = false
private val OPEN_AIR = setOf(Room.MARKET, Room.WOODS, Room.WATERSIDE, Room.GARDEN, Room.GATEWAY, Room.PLAZA, Room.CAMP, Room.RUINS, Room.STAGE, Room.LOOKOUT, Room.ALLEY, Room.GRAVEYARD, Room.BRIDGE, Room.SHIP, Room.DESERT, Room.PLATFORM, Room.HARBOUR, Room.PASS)
/** The place to walk in for this view, and in which world it is built; null where nobody has built one yet. */
internal fun walkAs(room: Room?, world: String): Pair<Room, String>? = when {
    room == null -> null
    // As tall as a thumb you stand on a kitchen floor or between stalks of grass; only the mice have rooms of your size.
    world == "winzig" && room != Room.SHOP -> (if (room in OPEN_AIR && room != Room.PLAZA && room != Room.MARKET) Room.GARDEN else Room.PLAZA) to world
    room.indoors || room in OPEN_AIR -> room to world; room == Room.NEON -> Room.PLAZA to "neonia"; else -> null
}
/** The narrator's weather, as it falls there. */
internal fun skyOf(w: Weather) = when (w) { Weather.RAIN -> Climate(rain = 0.8f); Weather.STORM -> Climate(rain = 1f); Weather.SNOW -> Climate(cover = 0.9f, flakes = 0.8f); Weather.FOG -> Climate(rain = 0.05f); Weather.CLEAR -> Climate.CLEAR }

/** For pictures: the scene opens with these words already typed. */
internal var wordsAtOnce: String? = null
/** Words for someone in the scene, as a move the narrator understands. */
internal fun spokenTo(who: String, words: String) = tr("Ich sage zu $who: ", "I say to $who: ") + "»" + words.trim().trim('»', '«', '"', '„', '“', '”') + "«"

/** The last thing everyone says on a page, for the bubble over their head: name (as the page knows it) to words. */
internal fun saidOn(page: String, roles: List<app.velthar.ai.RadioPlay.Role>): Map<String, String> =
    app.velthar.ai.RadioPlay.cast(page, roles).mapNotNull { l -> l.role?.let { it.name to app.velthar.ai.RadioPlay.whole(l.text.trim().trim('»', '«', '"', '„', '“', '”')) } }.toMap()

/**
 * The adventure from within: you stand where the page plays, with everyone who is there. The page lies at the top, the moves
 * beneath it; whoever you walk up to can be spoken to. When the story moves on, so does the place.
 */
@Composable
internal fun StepIn(vm: AppViewModel, s: Story, room: Pair<Room, String>, figures: List<Figure>, page: String, waiting: Boolean, seed: Int? = null, leave: (() -> Unit)? = null, hands: () -> Unit = {}, listen: (() -> Unit)? = null, onFigure: (Figure) -> Unit, onRetry: (() -> Unit)? = null, act: (String, Checks.Check?) -> Unit, close: () -> Unit) {
    val free = vm.profile.filters.freeText; var words by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(wordsAtOnce) }; var to by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }   // what you are about to say, and to whom
    val out = leave ?: close; BackHandler { if (words != null) words = null else out() }
    val cs = MaterialTheme.colorScheme; val roles = remember(s.companionIds, s.state.npcs) { vm.rolesOf(s) }; val said = remember(page, roles) { saidOn(page, roles) }
    val mate = figures.firstOrNull { it.kind == Figure.Kind.COMPANION }?.id
    var open by remember(page) { mutableStateOf(true) }; val paper = s.messages.lastOrNull { it.role == "assistant" }?.takeIf { it.text == page }?.paper
    // On a visit whoever you came to talk to stands before you, not behind their counter; the first to speak in this place.
    val first = remember(s.state.location, said.isEmpty()) { figures.firstOrNull { f -> seed != null && f.kind == Figure.Kind.FOLK && said.keys.any { it.equals(f.id.removePrefix("npc:"), true) } }?.id }
    // Whoever speaks here, and every animal of the story, stands before you and stays there as long as you are in this place.
    val met = remember(s.state.location) { LinkedHashSet<String>() }; figures.forEach { f -> if (f.kind == Figure.Kind.FOLK && (f.beast != null || said.keys.any { it.equals(f.id.removePrefix("npc:"), true) })) met += f.id }
    // While the page is open, whoever walks beside you does not say it twice.
    val here = remember(figures, said, open, first, waiting) { figures.sortedBy { f -> if (f.kind != Figure.Kind.FOLK) -1 else met.indexOf(f.id).let { if (it < 0) 99 else if (f.beast != null) it + 20 else it } }.map { f -> val words = said.entries.firstOrNull { (n, _) -> n.equals(f.character?.name ?: f.id.removePrefix("npc:"), true) }?.value?.let { if (it.length > 110) it.take(108).substringBeforeLast(' ') + " …" else it }
        f.copy(place = if (f.id == mate) WITH_ME else if (f.kind == Figure.Kind.COMPANION || f.id == first || f.id in met) NEAR else f.place, says = words.takeIf { !open || f.id != mate }, talks = words,
            does = if (f.kind == Figure.Kind.ME) (if (waiting) s.messages.lastOrNull { it.role == "user" }?.text else null) else app.velthar.ui.street.Gesture.about(page, f.character?.name ?: f.id.removePrefix("npc:"))) } }
    Box(Modifier.fillMaxSize().background(cs.surface).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}) {
        key(room, s.state.location) { RoomStreet(room.first, seed ?: Math.floorMod(s.state.location.hashCode(), 10_000), room.second, here, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, out, {}, { f -> if (f.kind == Figure.Kind.FOLK) { if (free && !waiting && onRetry == null && s.ending == null) { if (f.beast != null) { to = ""; if (words.isNullOrBlank()) words = tr("Ich gehe langsam auf ${f.name} zu und strecke die Hand aus.", "I walk slowly towards ${f.name} and hold out my hand.") } else { to = f.id.removePrefix("npc:"); if (words == null) words = "" } } } else onFigure(f) }, place = s.state.location, hour = nightFor(s.state.time), sky = skyOf(weatherFor(s.state.weather))) }
        if (app.velthar.game.Dreams.isDream(s)) DreamVeil()
        InsideTop(s.state.location.let { if (seed != null) it.substringAfter(" · ") else it }, listOf(if (seed != null) s.title else "", s.state.time, s.state.weather).filter { it.isNotBlank() }.joinToString(" · "), if (leave != null) Icons.AutoMirrored.Filled.ArrowBack else Icons.AutoMirrored.Filled.MenuBook, if (leave != null) tr("Weitergehen", "Walk on") else tr("Zurück ins Buch", "Back to the book"), page, storyPage(page), open, { open = !open }, out, { vm.speak(null, app.velthar.game.Finds.aloud(app.velthar.data.ChatMessage("assistant", page, paper = paper)), narrator = true, learn = s.learn, roles = roles) }, paper = paper,
            also = if (leave != null) Triple(Icons.AutoMirrored.Filled.MenuBook, tr("Als Buch lesen", "Read as a book"), close) else null) {
            // How the dice fell for the move that led here.
            s.messages.lastOrNull { it.role == "user" }?.let { m -> m.roll?.let { r -> key(m.time) { RollCard(r, fresh = System.currentTimeMillis() - m.time < 2500, Modifier.padding(start = Gap.m, end = Gap.m, top = Gap.s)) } } }
            if (onRetry != null) Row(Modifier.padding(start = Gap.m, top = Gap.s, end = Gap.m), verticalAlignment = Alignment.CenterVertically) { FilledTonalButton(onRetry, Modifier.heightIn(min = 48.dp)) { Icon(Icons.Default.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Der Erzähler ist verstummt. Nochmal", "The narrator fell silent. Try again")) } }
            else if (waiting) Going(tr("Die Geschichte geht weiter …", "The story goes on …"))
            else if (s.ending == null) CompositionLocalProvider(LocalSheet provides sheetOf(vm, s)) { LazyRow(Modifier.fillMaxWidth().padding(top = Gap.s), contentPadding = PaddingValues(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                itemsIndexed(s.options.take(4)) { i, raw -> val (found, text) = Checks.split(raw); val dice = vm.data.settings.dice; val help = remember(raw, s.messages.size) { found?.takeIf { dice && s.learn.isBlank() && Checks.chance(it, vm.profile.skills) < 95 }?.let { c -> val crew = s.companionIds.mapNotNull(vm::character); app.velthar.game.Coups.duty(s, crew)?.takeIf { it.first.equals(c.skill, true) }?.second ?: app.velthar.game.Helpers.of(c, crew, s.messages) } }; var yes by remember(raw, s.messages.size) { mutableStateOf(s.coup != null && found != null && app.velthar.game.Coups.duty(s, s.companionIds.mapNotNull(vm::character))?.first.equals(found.skill, true)) }
                    val check = found?.let { c -> with(app.velthar.game.Helpers) { c.with(help.takeIf { yes }) } }
                    Surface({ act(text, check.takeIf { vm.data.settings.dice }) }, Modifier.width(232.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerHigh.copy(alpha = 0.98f)) {
                        Row(Modifier.padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) { Text(listOf("I", "II", "III", "IV")[i], Modifier.padding(end = Gap.s), style = MaterialTheme.typography.titleMediumEmphasized, color = cs.primary); Column { Text(text, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis); if (dice) check?.let { Odds(it, vm.profile.skills, Modifier.padding(top = 2.dp)) }; help?.let { h -> HelpChip(h, vm.profile.characters.firstOrNull { it.name == h.name }, yes, true) { yes = it } } } } } }
                if (s.options.isEmpty()) item { FilledTonalButton({ act(tr("(Fahre fort.)", "(Continue.)"), null) }, Modifier.heightIn(min = 52.dp)) { Text(tr("Weiter", "Continue")) } }
                item { FilledTonalButton({ act(tr("Ich sehe mich hier genau um.", "I take a close look around."), null) }, Modifier.heightIn(min = 52.dp)) { Icon(Icons.Default.Search, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Umsehen", "Look around")) } }
                if (listen != null) item { FilledTonalButton(listen, Modifier.heightIn(min = 52.dp)) { Icon(Icons.Default.Hearing, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Lauschen", "Listen in")) } }
                if (free) item { FilledTonalButton({ to = ""; if (words == null) words = "" }, Modifier.heightIn(min = 52.dp)) { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Selbst schreiben", "Write it yourself")) } }
                item { HandsFreeChip(hands) }
            } }
        }
        words?.let { SpeakBar(it, { w -> words = w }, figures.filter { f -> f.kind == Figure.Kind.FOLK || f.kind == Figure.Kind.COMPANION }.map { f -> f.name to (f.character?.name ?: f.id.removePrefix("npc:")) }, to, { n -> to = n }, !waiting, Modifier.align(Alignment.BottomCenter)) { t -> act(if (to.isEmpty()) t else spokenTo(to, t), null); words = null; to = "" } }
    }
}

/** What you say or do, typed or spoken, at the lower edge of a scene. [folk]: whom you can turn to, short and full name; [set] to null closes it. */
@Composable
internal fun SpeakBar(words: String, set: (String?) -> Unit, folk: List<Pair<String, String>>, to: String, choose: (String) -> Unit, ready: Boolean, modifier: Modifier, send: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme; val field = remember { androidx.compose.ui.focus.FocusRequester() }; LaunchedEffect(Unit) { withFrameNanos {}; runCatching { field.requestFocus() } }
    Surface(modifier.fillMaxWidth().imePadding(), shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp), color = cs.surface.copy(alpha = 0.96f)) {
        Column(Modifier.navigationBarsPadding().padding(Gap.m)) {
            // Whoever is here can be spoken to; or you simply do something.
            if (folk.isNotEmpty()) LazyRow(Modifier.padding(bottom = Gap.xs), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { item { FilterChip(to.isEmpty(), { choose("") }, { Text(tr("Etwas tun", "Do something")) }) }
                items(folk.size) { i -> FilterChip(to == folk[i].second, { choose(folk[i].second) }, { Text(tr("Zu ${folk[i].first}", "To ${folk[i].first}")) }) } }
            OutlinedTextField(words, { set(it) }, Modifier.fillMaxWidth().focusRequester(field), placeholder = { Text(if (folk.isNotEmpty() && to.isEmpty()) tr("Was tust du?", "What do you do?") else tr("Was sagst du?", "What do you say?")) }, maxLines = 4, shape = MaterialTheme.shapes.extraLarge,
                leadingIcon = { IconButton({ set(null) }) { Icon(Icons.Default.Close, tr("Schließen", "Close")) } },
                trailingIcon = { if (words.isBlank()) VoiceInputButton { said -> set(said) } else IconButton({ if (ready) send(words.trim()) }, enabled = ready) { Icon(Icons.AutoMirrored.Filled.Send, tr("Senden", "Send"), tint = cs.primary) } })
        }
    }
}

/** The place, the hour and what was last written there, over the picture; [below] comes under the page. */
@Composable
private fun InsideTop(place: String, about: String, icon: androidx.compose.ui.graphics.vector.ImageVector, back: String, page: String, text: androidx.compose.ui.text.AnnotatedString, open: Boolean, fold: () -> Unit, close: () -> Unit, read: () -> Unit = {}, also: Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>? = null, paper: app.velthar.data.Written? = null, below: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme; val edge = with(androidx.compose.ui.platform.LocalDensity.current) { Gap.xl.roundToPx() }; val covered = app.velthar.ui.street.Covered; DisposableEffect(Unit) { onDispose { covered.px = 0 } }
    Column(Modifier.fillMaxWidth().onSizeChanged { covered.px = it.height - edge }.background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.4f), Color.Transparent))).statusBarsPadding().padding(bottom = Gap.xl)) {
        Row(Modifier.fillMaxWidth().padding(start = Gap.xs, end = Gap.page, top = Gap.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(close) { Icon(icon, back, tint = OnImage) }
            Column(Modifier.weight(1f)) {
                Text(place, style = MaterialTheme.typography.titleMedium, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (about.isNotEmpty()) Text(about, style = MaterialTheme.typography.labelMedium, color = OnImageDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            also?.let { (pic, what, go) -> IconButton(go) { Icon(pic, what, tint = OnImage) } }
            if (page.isNotBlank()) { val on = app.velthar.ai.Speech.speaking; val view = androidx.compose.ui.platform.LocalView.current; DisposableEffect(on) { if (on) view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
                IconButton({ if (on) app.velthar.ai.Speech.stop() else read() }) { Icon(if (on) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp, if (on) tr("Vorlesen beenden", "Stop reading") else tr("Vorlesen", "Read aloud"), tint = if (on) cs.primary else OnImage) } }
            if (page.isNotBlank()) IconButton(fold) { Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) tr("Text einklappen", "Fold the page") else tr("Text ausklappen", "Unfold the page"), tint = OnImage) }
        }
        if (page.isNotBlank()) Surface(Modifier.fillMaxWidth().padding(horizontal = Gap.m).animateContentSize(), shape = RoundedCornerShape(16.dp), color = cs.surface.copy(alpha = 0.97f)) {
            val scroll = rememberScrollState(); LaunchedEffect(page) { scroll.scrollTo(0) }
            Column(Modifier.clickable(onClick = fold).heightIn(max = if (open) (if (paper == null) 176 else 300).dp else 62.dp).then(if (open) Modifier.verticalScroll(scroll) else Modifier).padding(horizontal = Gap.m, vertical = Gap.s)) {
                if (open) PageWith(text, paper, MaterialTheme.typography.bodyMedium, cs.onSurface, gap = Gap.m) else Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        below()
    }
}

@Composable
private fun Going(what: String) = Row(Modifier.padding(start = Gap.l, top = Gap.s), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(16.dp), color = OnImage, strokeWidth = 2.dp); Spacer(Modifier.width(Gap.s)); Text(what, style = MaterialTheme.typography.labelLarge, color = OnImage) }

/** Whom you are talking to while you walk about in 3D: the scene stays as it is, the words lie over it. */
@androidx.compose.runtime.Stable
internal class Talk(id: String? = null, place: String = "", since: Long = 0L) {
    var id by mutableStateOf(id); var place by mutableStateOf(place); var since by mutableLongStateOf(since); var words by mutableStateOf<String?>(null)
    /** What was said in the last twenty minutes still belongs to it; anything older stays in the chat. */
    fun to(f: Figure) { if (id == f.id) { if (words == null) words = "" } else { id = f.id; place = f.place; since = System.currentTimeMillis() - 20 * 60_000L; words = null } }
    fun end() { id = null; words = null }
    fun last(vm: AppViewModel): String = id?.let { vm.chatFor(it).messages }?.lastOrNull { it.role == "assistant" && it.image == null }?.takeIf { it.time >= since }?.text.orEmpty()
}
@Composable
internal fun rememberTalk() = androidx.compose.runtime.saveable.rememberSaveable(saver = androidx.compose.runtime.saveable.listSaver({ listOf(it.id.orEmpty(), it.place, it.since) }, { Talk((it[0] as String).ifEmpty { null }, it[1] as String, it[2] as Long) })) { Talk(talkAtOnce) }
/** For pictures: whom you talk to from the first moment on. */
internal var talkAtOnce: String? = null

/** The figures of a scene in which you talk to one of them: that one turns to you, stays where they are and does what they say; the others are quiet. */
internal fun List<Figure>.talking(vm: AppViewModel, t: Talk): List<Figure> { val c = t.id?.let { vm.character(it) } ?: return this
    val last = t.last(vm); val mine = if (vm.isWaiting(c.id)) vm.chatFor(c.id).messages.lastOrNull { it.role == "user" }?.let { app.velthar.ui.street.Gesture.inside(it.text) } else null
    // A chat takes them out of their day plan, and the town would put them somewhere else.
    val one = (firstOrNull { it.id == c.id } ?: Figure(c.id, shortName(c), t.place, Figure.Kind.COMPANION, character = c, pet = c.kindOf == Kind.PET)).let { f -> f.copy(place = t.place.ifEmpty { f.place }, talks = app.velthar.ai.Voice.spokenPart(last), does = app.velthar.ui.street.Gesture.inside(last), says = f.about.takeIf { last.isBlank() && f.place != WITH_ME }, badge = null) }
    return map { if (it.id == c.id) one else if (it.kind == Figure.Kind.ME) it.copy(does = mine) else it.copy(says = null) } + listOfNotNull(one.takeIf { none { f -> f.id == c.id } }) }

/** The words over the scene. [scene]: where you two are, for the chat; blank when it knows already. */
@Composable
internal fun TalkOver(vm: AppViewModel, t: Talk, place: String, scene: String, toChat: (String) -> Unit) {
    val c = t.id?.let { vm.character(it) } ?: return; val last = t.last(vm); val busy = vm.isWaiting(c.id); var open by remember(last) { mutableStateOf(true) }
    BackHandler { if (t.words != null) t.words = null else t.end() }
    DisposableEffect(c.id) { vm.focus = c.id; onDispose { if (vm.focus == c.id) vm.focus = null; vm.stopSpeaking() } }
    val h = remember(c.id) { HandsFree() }
    val say = { words: String -> vm.meetHere(c.id, scene); vm.sendToCompanion(c.id, words) }
    Box(Modifier.fillMaxSize()) {
        InsideTop(shortName(c), place, Icons.AutoMirrored.Filled.ArrowBack, tr("Weitergehen", "Walk on"), last, renderEmphasis(last, MaterialTheme.colorScheme.onSurfaceVariant), open, { open = !open }, { t.end() }, { vm.speak(c, last) }, paper = handed(vm, c, last), also = Triple(Icons.AutoMirrored.Filled.Chat, tr("Zum ganzen Chat", "To the whole chat"), { t.end(); toChat(c.id) })) {
            Answers(c, busy, if (last.isBlank()) emptyList() else vm.chatFor(c.id).ideas, false, { t.words = "" }, { t.words = null; h.listen() }) { say(it) } }
        t.words?.let { SpeakBar(it, { w -> t.words = w }, emptyList(), "", {}, !busy, Modifier.align(Alignment.BottomCenter)) { w -> if (say(w)) t.words = null } }
        HandsFreeBar(vm, h, shortName(c), busy, vm.chatFor(c.id).messages.lastOrNull { it.role == "assistant" && it.image == null }, { vm.speak(c, t.last(vm)) }) { say(it) }
    }
}
/** What you could say next, or that they are about to. */
@Composable
private fun Answers(c: Character, busy: Boolean, ideas: List<String>, touch: Boolean, write: () -> Unit, hands: () -> Unit, say: (String) -> Unit) {
    if (busy) Going(tr("${shortName(c)} antwortet …", "${shortName(c)} is answering …"))
    else if (c.canDm) LazyRow(Modifier.fillMaxWidth().padding(top = Gap.s), contentPadding = PaddingValues(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
        item { FilledTonalButton(write, Modifier.heightIn(min = 48.dp)) { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Etwas sagen", "Say something")) } }
        if (touch && c.kindOf != Kind.PET) item { Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { listOf(Triple("🤗", tr("Umarmen", "Hug"), tr("*Ich umarme dich.*", "*I put my arms around you.*")), Triple("💛", tr("Ankuscheln", "Cuddle up"), tr("*Ich kuschle mich an dich und lege den Kopf an deine Schulter.*", "*I snuggle up to you and put my head on your shoulder.*")), Triple("🤝", tr("Hände nehmen", "Take hands"), tr("*Ich nehme deine Hände.*", "*I take your hands.*"))).forEach { (e, l, t) -> OutlinedButton({ say(t) }, Modifier.heightIn(min = 48.dp), colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.98f))) { Text("$e $l") } } } }
        item { HandsFreeChip(hands) }
        items(ideas.size) { i -> Surface({ say(ideas[i]) }, Modifier.widthIn(max = 260.dp).heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.98f)) { Box(Modifier.padding(horizontal = Gap.m, vertical = Gap.s), contentAlignment = Alignment.CenterStart) { Text(renderEmphasis(ideas[i], MaterialTheme.colorScheme.onSurfaceVariant), style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis) } } }
    }
}

/** What they gave you to read with the words that are on screen. */
private fun handed(vm: AppViewModel, c: Character, last: String) = vm.chatFor(c.id).messages.lastOrNull { it.role == "assistant" && it.image == null }?.takeIf { it.text == last }?.paper

/** A meeting from within: the two of you walk where your talk has led you, and go on talking there. */
@Composable
internal fun MeetInside(vm: AppViewModel, c: Character, room: Pair<Room, String>, ideas: List<String>, hands: () -> Unit = {}, close: () -> Unit) {
    var words by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(wordsAtOnce) }; BackHandler { if (words != null) words = null else close() }
    val last = vm.chatFor(c.id).messages.lastOrNull { it.role == "assistant" && it.image == null }?.text.orEmpty(); var open by remember(last) { mutableStateOf(true) }; val busy = vm.isWaiting(c.id)
        // Until they answer you do what you wrote: "*Ich verbeuge mich.*"
    val mine = if (busy) vm.chatFor(c.id).messages.lastOrNull { it.role == "user" }?.let { app.velthar.ui.street.Gesture.inside(it.text) } else null
    val here = remember(c, last, open, mine) { listOf(Figure("me", vm.myName, "", Figure.Kind.ME, character = vm.playerCharacter, does = mine), Figure(c.id, shortName(c), WITH_ME, Figure.Kind.COMPANION, character = c, pet = c.kindOf == Kind.PET, does = app.velthar.ui.street.Gesture.inside(last), talks = app.velthar.ai.Voice.spokenPart(last),
        says = app.velthar.ai.Voice.spokenPart(last).takeIf { !open && it.isNotBlank() }?.let { if (it.length > 110) it.take(108).substringBeforeLast(' ') + " …" else it })) }
    val talk = { if (!busy && c.canDm && words == null) words = "" }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}) {
        key(room, c.scene) { RoomStreet(room.first, Math.floorMod(c.scene.hashCode(), 10_000), room.second, here, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, close, {}, { talk() }, place = c.scene, sky = weatherFor(c.scene).takeIf { it != Weather.CLEAR }?.let(::skyOf)) }
        InsideTop(c.scene.replaceFirstChar { it.uppercase() }, tr("mit ${shortName(c)}", "with ${shortName(c)}"), Icons.AutoMirrored.Filled.Chat, tr("Zurück zum Chat", "Back to the chat"), last, renderEmphasis(last, MaterialTheme.colorScheme.onSurfaceVariant), open, { open = !open }, close, { vm.speak(c, last) }, paper = handed(vm, c, last)) {
            Answers(c, busy, ideas, true, { talk() }, hands) { vm.sendToCompanion(c.id, it) }
        }
        words?.let { SpeakBar(it, { w -> words = w }, emptyList(), "", {}, !busy, Modifier.align(Alignment.BottomCenter)) { t -> if (vm.sendToCompanion(c.id, t)) words = null } }
    }
}

/** The campfire from within: everybody has found a place round it, and what they last said hangs over their heads. */
@Composable
internal fun FireInside(vm: AppViewModel, g: GroupChat, members: List<Character>, leave: (Character) -> Unit = {}, close: () -> Unit) {
    var words by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(wordsAtOnce) }; BackHandler { if (words != null) words = null else close() }
    val busy = vm.isWaiting("group:${g.id}"); val round = remember(g.messages) { lastRound(g.messages) }; var open by remember(round) { mutableStateOf(false) }; val cs = MaterialTheme.colorScheme
    val here = remember(members, round) { listOf(Figure("me", vm.myName, "", Figure.Kind.ME, character = vm.playerCharacter)) + members.filter { !it.dead }.map { c -> Figure(c.id, shortName(c), "", Figure.Kind.COMPANION, character = c, pet = c.kindOf == Kind.PET,
        does = round.lastOrNull { it.speaker == c.name }?.let { app.velthar.ui.street.Gesture.inside(it.text) },
        says = round.lastOrNull { it.speaker == c.name }?.let { app.velthar.ai.Voice.spokenPart(it.text) }?.takeIf { it.isNotBlank() }?.let { if (it.length > 90) it.take(88).substringBeforeLast(' ') + " …" else it }) } }
    val page = round.joinToString("\n\n") { (it.speaker?.callName()?.let { n -> "$n: " } ?: "") + it.text }
    Box(Modifier.fillMaxSize().background(cs.surface).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}) {
        RoomStreet(Room.CAMP, Math.floorMod(g.id.hashCode(), 10_000), "velthar", here, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, close, {}, { f -> if (!busy && f.kind == Figure.Kind.COMPANION && words == null) words = "${f.name}, " }, place = g.title, hour = 1f, sky = Climate.CLEAR, at = androidx.compose.ui.geometry.Offset(0.95f, 3f))
        InsideTop(g.title, app.velthar.game.StoryBook.people(members.map(::shortName)), Icons.AutoMirrored.Filled.Chat, tr("Zurück zum Chat", "Back to the chat"), page, renderEmphasis(page, cs.onSurfaceVariant), open, { open = !open }, close, { round.firstOrNull()?.let { f -> vm.listen(vm.linesOf(round, f) { m -> members.firstOrNull { it.name == m.speaker } }) } }) {
            if (busy) Going(tr("Am Feuer wird geredet …", "Talk around the fire …"))
            else if (vm.missingRound(g.id)) FilledTonalButton({ vm.fetchRound(g.id) }, Modifier.padding(start = Gap.m, top = Gap.s).heightIn(min = 48.dp)) { Icon(Icons.Default.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Antwort der Runde holen", "Get the round's reply")) }
            else { val hush = hushAt(vm, g, members)
                if (hush != null && words == null) Surface(Modifier.padding(start = Gap.s, end = Gap.s, top = Gap.s), shape = MaterialTheme.shapes.large, color = if (hush.on) cs.surface.copy(alpha = 0.88f) else Color.Transparent) { Box(Modifier.padding(vertical = if (hush.on) Gap.s else 0.dp)) { HushBar(hush, { leave(hush.who) }) { words = it } } }
                LazyRow(Modifier.fillMaxWidth().padding(top = Gap.s), contentPadding = PaddingValues(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                item { FilledTonalButton({ if (words == null) words = "" }, Modifier.heightIn(min = 48.dp)) { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Etwas sagen", "Say something")) } }
                if (round.isNotEmpty()) item { FilledTonalButton({ vm.letThemTalk(g.id) }, Modifier.heightIn(min = 48.dp)) { Icon(Icons.Default.FastForward, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Zuhören", "Just listen")) } }
                val games = if (hush?.on == true) emptyList() else app.velthar.game.Fireside.offered(g, System.currentTimeMillis() / 86_400_000); items(games.size) { i -> FilledTonalButton({ words = games[i].say }, Modifier.heightIn(min = 48.dp)) { Text(games[i].emoji + " " + games[i].title) } }
            } }
        }
        words?.let { SpeakBar(it, { w -> words = w }, emptyList(), "", {}, !busy, Modifier.align(Alignment.BottomCenter)) { t -> val before = vm.group(g.id)?.messages?.size; vm.sendToGroup(g.id, t); if (vm.group(g.id)?.messages?.size != before) words = null } }
    }
}
/** What was said since you last spoke. */
internal fun lastRound(all: List<ChatMessage>): List<ChatMessage> = all.takeLastWhile { it.role != "user" }.filter { it.role == "assistant" && it.image == null }.takeLast(6)

/** What a player's move looks like over their head: their words, without the dice, not too long. */
internal fun moveOf(m: Multiplayer.Msg): String = Checks.lineOf(m.text).first.trim().let { if (it.length > 90) it.take(88).substringBeforeLast(' ') + " …" else it }

/** An adventure with friends from within: everyone who plays along stands there, with their move over their head; an hourglass where one is still missing. */
@Composable
internal fun PartyInside(vm: AppViewModel, r: Multiplayer.Room, msgs: List<Multiplayer.Msg>, me: String, writing: Boolean, ideas: List<String>, musing: Boolean, ask: () -> Unit, narrate: () -> Unit, send: (String) -> Unit, unsent: String = "", close: () -> Unit) {
    val (room, night, weather) = remember(r.premise, msgs.size) { placeOf(r.premise, msgs) } ?: return close(); val at = walkAs(room, "velthar") ?: return close()
    var words by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(wordsAtOnce) }; BackHandler { if (words != null) words = null else close() }; val cs = MaterialTheme.colorScheme
    val told = msgs.lastOrNull { it.role == "narrator" }; val (all, paper) = remember(told?.text) { app.velthar.game.Finds.read(told?.text.orEmpty()) }; val (head, page) = remember(all) { app.velthar.game.Chapters.read(all) }; var open by remember(told?.seq) { mutableStateOf(true) }; val moves = msgs.filter { it.role == "player" && !it.removed && it.seq > (told?.seq ?: 0) }
    val late = if (writing) emptyList() else Multiplayer.waitingFor(r, msgs); val mine = late.any { it.handle == me }; val stalled = !writing && late.isEmpty() && msgs.lastOrNull()?.role == "player"
    val here = partyFigures(r, msgs, me, vm.playerCharacter, vm.profile.characters).map { f -> f.copy(place = NEAR, talks = moves.lastOrNull { it.from == f.id }?.let(::moveOf), does = moves.lastOrNull { it.from == f.id }?.text, says = moves.lastOrNull { it.from == f.id && f.id != me }?.let(::moveOf)) }
    Box(Modifier.fillMaxSize().background(cs.surface).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}) {
        key(at) { RoomStreet(at.first, Math.floorMod(r.id.hashCode(), 10_000), at.second, here, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, close, {}, { f -> if (!writing && words == null && f.kind != Figure.Kind.ME) words = spokenTo(f.name, "").dropLast(1) }, place = r.title, hour = night, sky = skyOf(weather)) }
        InsideTop(r.title, head?.let { h -> listOf(actHead(h), h.beat).filter { it.isNotBlank() }.joinToString(" · ") } ?: app.velthar.game.StoryBook.people(r.members.map { it.name }), Icons.AutoMirrored.Filled.MenuBook, tr("Zurück ins Buch", "Back to the book"), page, storyPage(page), open, { open = !open }, close, { vm.speak(null, page, narrator = true, roles = vm.rolesOf(r)) }, paper = paper) {
            moves.lastOrNull { it.from == me }?.let { m -> Checks.lineOf(m.text).second?.let { roll -> key(m.seq) { RollCard(roll, fresh = System.currentTimeMillis() - m.at < 4000, Modifier.padding(start = Gap.m, end = Gap.m, top = Gap.s)) } } }
            if (writing) Going(tr("Der Erzähler schreibt …", "The narrator is writing …"))
            // The line stays with you until it got through.
            else if (unsent.isNotBlank()) FilledTonalButton({ send(unsent) }, Modifier.padding(start = Gap.m, top = Gap.s).heightIn(min = 48.dp)) { Icon(Icons.Default.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Nicht angekommen. Nochmal senden", "Didn't get through. Send again")) }
            else { if (!mine && late.isNotEmpty() || stalled) Row(Modifier.padding(start = Gap.l, end = Gap.m, top = Gap.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (stalled) tr("Der Erzähler ist dran", "The narrator's turn") else tr("⏳ Warten auf ", "⏳ Waiting for ") + late.joinToString { it.name }, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    FilledTonalButton(narrate, Modifier.heightIn(min = 48.dp)) { Text(tr("Jetzt erzählen", "Narrate now")) } }
                LazyRow(Modifier.fillMaxWidth().padding(top = Gap.s), contentPadding = PaddingValues(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                    item { FilledTonalButton({ if (words == null) words = "" }, Modifier.heightIn(min = 52.dp)) { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(if (mine) tr("Dein Zug", "Your move") else tr("Etwas sagen", "Say something")) } }
                    if (mine && ideas.isEmpty()) item { FilledTonalButton(ask, Modifier.heightIn(min = 52.dp), enabled = !musing) { if (musing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.Lightbulb, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Was könnte ich tun?", "What could I do?")) } }
                    if (mine) items(ideas.size) { i -> Surface({ words = ideas[i] }, Modifier.width(232.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerHigh.copy(alpha = 0.98f)) { Text(ideas[i], Modifier.padding(horizontal = Gap.m, vertical = Gap.s), style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis) } }
                } }
        }
        words?.let { SpeakBar(it, { w -> words = w }, emptyList(), "", {}, !writing, Modifier.align(Alignment.BottomCenter)) { t -> send(t); words = null } }
    }
}
