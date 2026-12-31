package app.velthar.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import app.velthar.game.Checks
import app.velthar.game.Helpers
import app.velthar.game.Helpers.with
import app.velthar.data.callName
import app.velthar.data.ChatMessage
import androidx.compose.ui.unit.sp
import app.velthar.data.label
import app.velthar.data.tr

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import app.velthar.AppViewModel
import app.velthar.ai.spokenIn
import app.velthar.Screen
import app.velthar.data.Story
import app.velthar.data.Character
import app.velthar.data.items
import app.velthar.data.petOf
import app.velthar.data.kindOf

private val GENRES = listOf("Dark Fantasy", "Romantasy", "Horror", "Intrige & Hof", "Abenteuer", "Piraten", "Mystery", "Slice of Life")

/** An adventure of one's own: the picture shows what you write, the dice know a beginning, and the start stays in reach. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewStoryScreen(vm: AppViewModel, back: () -> Unit, onCreated: (String) -> Unit) {
    val first = androidx.compose.runtime.saveable.rememberSaveable { app.velthar.game.Ideas.roll("velthar").let { listOf(it.title, it.hook) } }
    var title by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(first[0]) }
    var hook by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(first[1]) }
    var worldId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("velthar") }
    var genre by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(GENRES.first()) }
    var companions by remember { mutableStateOf(setOf<String>()) }
    var villageId by remember { mutableStateOf<String?>(null) }
    var over by remember { mutableStateOf(false) }
    val p = vm.profile; val people = p.characters.filter { !it.isPlayer && !it.dead }
    fun roll() { val i = app.velthar.game.Ideas.roll(worldId, not = title); title = i.title; hook = i.hook }
    if (over) AlertDialog({ over = false }, title = { Text(tr("Deinen Text ersetzen?", "Replace your text?")) }, text = { Text(tr("Was du geschrieben hast, geht dabei verloren.", "What you wrote will be lost.")) },
        confirmButton = { TextButton({ over = false; roll() }) { Text(tr("Ersetzen", "Replace")) } }, dismissButton = { TextButton({ over = false }) { Text(tr("Behalten", "Keep")) } })
    Scaffolded(tr("Eigene Story", "Your own story"), back) { pad ->
        Column(Modifier.padding(pad).imePadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                val v = remember(hook, worldId) { View(roomFor(hook, worldId) ?: Room.LOOKOUT, nightFor(hook) ?: 0.5f, weatherFor(hook), worldId, visualSeed(worldId)) }
                RoomScene(v.room, listOf(Figure("me", vm.playerCharacter?.name ?: p.name, "", Figure.Kind.ME, character = vm.playerCharacter)) + people.filter { it.id in companions }.take(4).map { Figure(it.id, shortName(it), "", Figure.Kind.COMPANION, character = it, pet = it.kindOf == app.velthar.data.Kind.PET) },
                    Modifier.fillMaxWidth().padding(horizontal = Gap.page).height(170.dp), seed = v.seed, world = v.world, night = v.night, weather = v.weather)
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth().padding(horizontal = Gap.page).padding(top = Gap.m), label = { Text(tr("Titel", "Title")) }, placeholder = { Text(app.velthar.game.Ideas.titleFor(hook)) }, singleLine = true, textStyle = MaterialTheme.typography.titleMedium, shape = MaterialTheme.shapes.large)
                OutlinedTextField(hook, { hook = it }, Modifier.fillMaxWidth().padding(horizontal = Gap.page).padding(top = Gap.s), label = { Text(tr("So fängt es an", "How it begins")) }, minLines = 3, textStyle = StoryText.copy(fontSize = 16.sp, lineHeight = 24.sp), shape = MaterialTheme.shapes.large)
                FilledTonalButton({ if (app.velthar.game.Ideas.ours(hook)) roll() else over = true }, modifier = Modifier.padding(horizontal = Gap.page).padding(top = Gap.s).heightIn(min = 48.dp), shapes = ButtonDefaults.shapes()) { Text(tr("🎲 Andere Idee", "🎲 Another idea")) }
                Shelf(tr("Welt", "World")) { vm.worlds.forEach { w -> FilterChip(worldId == w.id, { val fresh = app.velthar.game.Ideas.ours(hook) && worldId != w.id; worldId = w.id; if (fresh) roll() }, label = { Text(worldName(vm, w.id)) }, shape = MaterialTheme.shapes.medium) } }
                Shelf("Genre") { GENRES.forEach { g -> FilterChip(genre == g, { genre = g }, label = { Text(label(g)) }, shape = MaterialTheme.shapes.medium) } }
                if (people.isNotEmpty()) Shelf(tr("Wer kommt mit?", "Who comes along?")) { people.forEach { c -> val on = c.id in companions
                    FilterChip(on, { companions = if (on) companions - c.id else companions + c.id }, label = { Text(shortName(c), Modifier.padding(vertical = Gap.s)) }, leadingIcon = { CharacterAvatar(c, 32.dp) }, shape = MaterialTheme.shapes.medium) } }
                if (p.villages.isNotEmpty()) Shelf(tr("In einem deiner Dörfer?", "In one of your villages?")) {
                    FilterChip(villageId == null, { villageId = null }, label = { Text(tr("Nein", "No")) }, shape = MaterialTheme.shapes.medium)
                    p.villages.forEach { v2 -> FilterChip(villageId == v2.id, { villageId = v2.id }, label = { Text(v2.name) }, shape = MaterialTheme.shapes.medium) } }
                PlayModeChoice(vm, Modifier.padding(horizontal = Gap.page).padding(top = Gap.l))
                Text(tr("Was in Geschichten vorkommen darf, stellst du unter System → Filter ein.", "What may appear in stories is set under System → Filters."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Gap.page, vertical = Gap.l))
            }
            Button({
                val s = Story(title = title.trim().ifBlank { app.velthar.game.Ideas.titleFor(hook) }, worldId = worldId, genre = genre, hook = hook.trim(), companionIds = companions.toList(), villageId = villageId)
                vm.createStory(s); vm.storyAction(s.id, tr("(Starte die erste Szene.)", "(Start the first scene.)")); onCreated(s.id)
            }, modifier = Modifier.fillMaxWidth().padding(horizontal = Gap.page, vertical = Gap.m).heightIn(min = 56.dp), enabled = hook.isNotBlank(), shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Default.PlayArrow, null, Modifier.size(20.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Abenteuer starten", "Start the adventure"), style = MaterialTheme.typography.titleMediumEmphasized)
            }
        }
    }
}

/** A heading, and below it one row to swipe through. */
@Composable
private fun Shelf(title: String, content: @Composable RowScope.() -> Unit) {
    Text(title, style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.padding(horizontal = Gap.page).padding(top = Gap.l, bottom = Gap.xs))
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun PlayScreen(vm: AppViewModel, id: String, open: (String) -> Unit = {}, talk: (String) -> Unit = {}, share: (String) -> Unit = {}, back: () -> Unit) {
    val s = vm.story(id) ?: run { back(); return }
    var showState by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var modes by remember { mutableStateOf(false) }; var onSheet by remember { mutableStateOf(false) }
    var showBag by remember { mutableStateOf(false) }; var follow by remember { mutableStateOf<String?>(null) }
    var aside by remember { mutableStateOf<String?>(null) }   // whom you take aside; "" = whoever is first
    var eared by remember { mutableStateOf<app.velthar.data.Aside?>(null) }   // what you overheard, as a film
    val asides = remember(s.asides, s.messages) { s.asides.groupBy { s.messages.getOrNull(it.at - 1) } }
    var fork by remember { mutableStateOf<Int?>(null) }; val roads = remember(s.ending, s.messages) { if (s.ending == null) emptyList() else app.velthar.game.Paths.crossroads(s) }   // where it could have gone otherwise
    var eyes by remember { mutableStateOf<Int?>(null) }
    var held by remember { mutableStateOf<ChatMessage?>(null) }   // a page under the finger
    val clipboard = LocalClipboardManager.current
    val ctx = androidx.compose.ui.platform.LocalContext.current; val book = { f: java.io.File -> BookPrint.share(ctx, f) }
    val listState = rememberLazyListState()
    val visible = remember(s.messages) { s.messages.filterNot { it.role == "user" && it.text.startsWith("(") } }
    val arrivals = remember(s.messages) { app.velthar.game.Journey.arrivals(s) }; val turning = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.warmUp() }
    // A new story whose first scene couldn't start yet (another reply was running): start it as soon as the AI is free.
    LaunchedEffect(s.messages.isEmpty()) { if (s.messages.isEmpty() && !vm.isWaiting("story:$id")) vm.retryStory(id) }
    DisposableEffect(Unit) { vm.focus = "story:$id"; onDispose { if (vm.focus == "story:$id") vm.focus = null; vm.stopSpeaking() } }
    // Music follows the scene: re-read the mood after every turn, fade out when leaving.
    LaunchedEffect(s.messages.size, vm.data.settings.music) { vm.scoreScene("story:$id", vm.moodForStory(s)) }
    // … and so does what one hears there.
    var within by androidx.compose.runtime.saveable.rememberSaveable(id) { mutableStateOf(withinAtOnce || vm.stepInto == id) }
    val hands = remember(id) { HandsFree() }
    // The first page, a new act and the end arrive as a film, once, while one is here to see it.
    var film by remember { mutableStateOf<ChatMessage?>(null) }; var whole by remember { mutableStateOf(false) }; var closed by remember(id) { mutableStateOf(s.ending != null) }; val able = remember { app.velthar.ui.street.near3d(ctx) }; var pages by remember(id) { mutableIntStateOf(s.messages.size) }
    // Whoever listens sees them, too: the film opens as soon as they talk.
    val whispers = s.asides.count { it.lines.isNotEmpty() }; var heardOf by remember { mutableIntStateOf(whispers) }; val fresh = app.velthar.game.Eavesdrop.here(s); val stage = fresh?.let { heardSet(s, it) }
    LaunchedEffect(whispers) { if (whispers > heardOf && fresh != null && stage != null && vm.data.settings.films && film == null && !hands.on) { vm.stopSpeaking(); aside = null; eared = fresh }; heardOf = whispers }
    LaunchedEffect(s.messages.size, s.ending != null) { val new = s.messages.lastOrNull(); if (s.messages.size > pages && new?.role == "assistant" && vm.data.settings.films && !hands.on && (new.opens != null || s.messages.count { it.role == "assistant" } == 1)) film = new; pages = s.messages.size
        if (s.ending != null && !closed && able && vm.data.settings.films && !hands.on && s.learn.isBlank()) { vm.stopSpeaking(); film = null; whole = true }; closed = s.ending != null }
    val direct = androidx.compose.runtime.saveable.rememberSaveable(id) { (vm.stepInto == id).also { if (it) vm.stepInto = null } }   // came in from the street and goes back there
    // On a visit the scene plays in the very room you know from walking through the place.
    val trip = remember(s.tags, vm.profile.villages) { s.tags.firstOrNull { it.startsWith(app.velthar.game.Travel.tag("")) }?.let { app.velthar.game.Travel.find(it.removePrefix(app.velthar.game.Travel.tag("")), vm.profile.villages) } }
    val site = remember(trip, s.state.location) { trip?.let { siteNamed(it, s.state.location) } }
    val ground = remember(s.state.location, s.worldId, site) { site?.let { walkAs(roomAt(trip!!, it), trip.id) } ?: walkAs(roomFor(s.state.location, s.worldId), s.worldId) }
    if (!within && film == null && !whole) HearScene(vm, remember(s.state.location) { roomFor(s.state.location, s.worldId) }, s.worldId, weatherFor(s.state.weather), nightFor(s.state.time), s.companionIds.size + 1)
    // A song the scene just earned plays by itself (once); older ones wait for a tap.
    val newest = s.messages.lastOrNull()?.takeIf { it.song != null && System.currentTimeMillis() - it.time < 60_000 }
    LaunchedEffect(newest?.song) { if (vm.data.settings.autoPlaySongs) vm.song(newest?.song)?.let { app.velthar.ai.SongPlayer.play(it) } }
    DisposableEffect(Unit) { onDispose { vm.scoreScene("story:$id", null) } }
    // Back after a break: a short "previously on …" so you're in the story again in seconds.
    var recap by remember { mutableStateOf(app.velthar.game.Recap.due(s)) }
    // Opened from the search: go to that place and stay there.
    val place = remember { vm.jump?.takeIf { it.first == id }?.second?.let { s.messages.getOrNull(it) }.also { vm.jump = null } }; var arrived by remember { mutableStateOf(place == null) }
    LaunchedEffect(visible.size, s.ending != null) { if (!arrived) { listState.scrollToItem(visible.indexOf(place).coerceAtLeast(0)); arrived = true } else if (visible.isNotEmpty()) listState.animateScrollToItem(if (s.ending != null) visible.size else visible.lastIndex) }

    var casting by remember { mutableStateOf(false) }
    var hunch by remember { mutableStateOf(false) }; if (hunch) HunchSheet(s, { hunch = false }, { vm.addHunch(id, it) }) { vm.dropHunch(id, it) }
    var showRestart by remember { mutableStateOf(false) }
    if (showRestart) RestartStoryDialog(vm, id) { showRestart = false }
    // On a visit the people of the place keep the faces they have in the street.
    val faces = remember(trip) { trip?.staysAt(System.currentTimeMillis())?.associate { it.who.name to it.who.face }.orEmpty() }
    // Which act the story is in and where it stands, so that you are back in it at a glance.
    val stand = s.state.takeIf { it.beat.isNotBlank() }?.let { listOf(tr("Akt ", "Act ") + listOf("I", "II", "III")[it.act.coerceIn(1, 3) - 1], it.beat).joinToString(" · ") }
    // Held sideways the page lies on the left and what you can do on the right, as in an open book.
    val side = sideways()
    val below: @Composable () -> Unit = {
        Column {
            SpeechBar(vm)
            BusyBar(vm)
            val queued = vm.isWaiting("story:$id")
            if ("story:$id" in vm.waitingFor) Text(tr("⏳ Der Erzähler ist gleich dran – noch ${vm.queuePosition("story:$id")} in der Warteschlange.", "⏳ The narrator is up next – ${vm.queuePosition("story:$id")} in the queue."),
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            // The scene is waiting for the narrator (start blocked or last turn failed): "Weiter" retries it for free.
            val waiting = s.messages.lastOrNull()?.role.let { it == null || it == "user" }
            if (s.coup != null && !recap) CoupBar(vm, s, !queued && !waiting)
            if (recap) Unit   // first read where you were, then the choices
            else { if (app.velthar.game.Endings.ripe(s) && !waiting) CloseBook(!queued, app.velthar.game.Dreams.isDream(s)) { vm.endStory(id) }
            if (s.ending != null) EndChoices(s.ending.next, app.velthar.game.Dreams.isDream(s), { vm.startSequel(id)?.let(open) }) { vm.reopenStory(id) }
            else { val f = remember(vm.profile, s.messages) { app.velthar.game.Grown.cast(vm.profile, s.companionIds.mapNotNull { vm.character(it) }, listOf(app.velthar.data.ChatMessage("system", s.hook)) + s.messages) }
            if (!waiting && !queued) AfterBar(vm, s.messages, f, s.companionIds.mapNotNull { vm.character(it) }, app.velthar.game.Nights.book(s.title))
            if (!waiting && !queued) remember(s.messages, s.companionIds) { app.velthar.game.Amends.hurt(s.messages, s.companionIds.mapNotNull(vm::character)) }?.let { Ways(app.velthar.game.Amends.says(it), app.velthar.game.Amends.ways(it, true)) { l -> follow = l } }
            // Hot and cold on the road as well: in the words of a tale, and only while the two of them are close.
            val scene = !waiting && !queued && remember(s.messages, f.filters) { app.velthar.game.Embers.underway(s.messages, f) }; val spot = app.velthar.game.Spot; var seeking by remember(id) { mutableStateOf(false) }
            val dear = (if (waiting || queued) null else remember(s.messages, vm.profile) { app.velthar.game.Nights.near(s.companionIds.mapNotNull(vm::character), s.messages) })?.takeIf { spot.may(f, it) }
            val hunt = if (dear == null) null else remember(s.messages, dear.id) { spot.hunt(s.messages, dear, f.filters.safeword)?.takeIf { !it.over } }
            val held = if (dear == null) null else remember(s.messages, dear.id) { app.velthar.game.Hold.state(s.messages, dear, f.filters.safeword, dear.name.callName()) }
            val traced = if (dear == null) null else remember(s.messages, dear.id) { app.velthar.game.Trace.state(s.messages, dear, f.filters.safeword) }
            val candid = if (dear == null) null else remember(s.messages, dear.id) { app.velthar.game.Candor.state(s.messages, dear, f.filters.safeword) }
            val blind = if (dear == null) null else remember(s.messages, dear.id) { app.velthar.game.Blind.state(s.messages, dear, f.filters.safeword) }
            val dice = if (dear == null) null else remember(s.messages, dear.id) { app.velthar.game.Tumble.state(s.messages, f.filters.safeword) }
            val waltz = if (dear == null) null else remember(s.messages, dear.id) { app.velthar.game.Waltz.state(s.messages, f.filters.safeword) }
            val reign = if (dear == null) null else remember(s.messages, dear.id) { app.velthar.game.Reign.state(s.messages, f.filters.safeword, app.velthar.game.Reign.own(f, dear)) }
            val looking = dear != null && (reign != null || waltz != null || dice != null || blind != null || candid != null || traced != null || held != null || hunt != null || !dear.spotKnown && (scene && seeking || remember(s.messages, dear.id) { spot.tried(s.messages, dear.name.callName()).isNotEmpty() }))
            if (reign != null && dear != null) { if (s.messages.last().role != "user") ReignBar(dear, reign, book = true) { follow = it } }
            else if (waltz != null && dear != null) WaltzBar(vm, dear, waltz, book = true) { follow = it }
            else if (dice != null && dear != null) TumbleBar(vm, dear, dice, book = true) { follow = it }
            else if (blind != null && dear != null) BlindBar(dear, blind, vm.data.settings.haptics, book = true) { follow = it }
            else if (traced != null && dear != null) TraceBar(dear, traced, vm.data.settings.haptics, book = true) { follow = it }
            else if (candid != null && dear != null) CandorBar(dear, candid, book = true) { follow = it }
            else if (held == null && dear != null && s.messages.lastOrNull()?.role == "assistant" && app.velthar.game.Owe.due(dear, s.messages) != null) app.velthar.game.Owe.due(dear, s.messages)?.let { o -> Ways(tr("📜 ${shortName(dear)} löst deinen Schuldschein ein.", "📜 ${shortName(dear)} is calling in your note."), app.velthar.game.Owe.replies(o)) { follow = spot.tale(it, dear.name.callName()) } }
            else if (held == null && dear != null && s.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Blind.offered(it.text) } == true) Ways(tr("🙈 ${shortName(dear)} versteckt etwas hinter dem Rücken.", "🙈 ${shortName(dear)} is hiding something."), app.velthar.game.Blind.replies()) { follow = spot.tale(it, dear.name.callName()) }
            else if (held == null && dear != null && s.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Tumble.offered(it.text) } == true) Ways(tr("🎲 ${shortName(dear)} hat zwei Würfel dabei.", "🎲 ${shortName(dear)} has brought two dice."), app.velthar.game.Tumble.replies()) { follow = spot.tale(it, dear.name.callName()) }
            else if (held == null && dear != null && s.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Waltz.offered(it.text) } == true) Ways(tr("🎶 ${shortName(dear)} will mit dir tanzen.", "🎶 ${shortName(dear)} wants to dance with you."), app.velthar.game.Waltz.replies()) { follow = spot.tale(it, dear.name.callName()) }
            else if (held == null && dear != null && s.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Reign.offered(it.text) } == true) Ways(tr("👑 ${shortName(dear)} hat eine Münze in der Hand.", "👑 ${shortName(dear)} is holding a coin."), app.velthar.game.Reign.replies()) { follow = spot.tale(it, dear.name.callName()) }
            else if (held == null && dear != null && s.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Candor.offered(it.text) } == true) Ways(tr("🗝️ ${shortName(dear)} will etwas wissen.", "🗝️ ${shortName(dear)} wants to know something."), app.velthar.game.Candor.replies()) { follow = spot.tale(it, dear.name.callName()) }
            else if (held == null && dear != null && s.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Hold.dared(it.text) } == true) Ways(tr("😏 ${shortName(dear)} fordert dich heraus.", "😏 ${shortName(dear)} dares you."), app.velthar.game.Hold.replies(shortName(dear))) { follow = spot.tale(it, dear.name.callName()) }
            else if (held == null && dear != null && !looking && remember(s.messages, dear.id) { app.velthar.game.Nights.roadRematch(dear, s.messages, f, s.title) } != null) app.velthar.game.Nights.roadRematch(dear, s.messages, f, s.title)?.let { (says, ways) -> Ways(says, ways) { follow = spot.tale(it, dear.name.callName()) } }
            else if (held != null && dear != null) HoldBar(dear, held, book = true) { follow = it } else if (looking && dear != null) SpotBar(dear, s.messages, hunt, book = true) { follow = it; seeking = false }
            val low = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenHeightDp / it.fontScale < 700 }   // a small phone keeps room for the page
            if (scene && !(looking && low)) CueBar(vm, vm.steering[id], s.companionIds.mapNotNull(vm::character).filter { !it.isPlayer && it.kindOf == app.velthar.data.Kind.HUMAN }.singleOrNull(), vm.pinned[id], { vm.pin(id, it) }, if (dear != null && !looking) spotWays(dear, { seeking = true }, app.velthar.game.Embers.never(f.filters, dear)) { follow = spot.tale(it, dear.name.callName()) } else emptyList()) { k -> if (k == null) vm.steering.remove(id) else vm.steering[id] = k }
            if (!waiting && !queued) remember(s.messages, f.filters) { if (app.velthar.game.Embers.tender(s.messages, f) == app.velthar.game.Embers.At.NONE) null else app.velthar.game.Nights.withWhom(s.companionIds.mapNotNull(vm::character).filter { !it.isPlayer }, s.messages.takeLast(3).joinToString(" ") { it.text })?.takeIf { it.affection >= 40 } }?.let { w -> val n = shortName(w)
                SofarBar(remember(s.messages) { app.velthar.game.Sofar.read(app.velthar.game.Sofar.since(s.messages), n) }, n, tale = true) { follow = it }
                if (remember(s.messages, f.filters) { app.velthar.game.Embers.ending(s.messages, f.filters) }) LateBar(app.velthar.game.Sofar.notYet(n)) { follow = it } }
            if (!waiting && !queued) { var sat by remember(s.messages.size) { mutableStateOf(false) }; val folk = s.companionIds.mapNotNull(vm::character); val night = remember(s.messages, s.state.time, f.filters) { app.velthar.game.Camp.lines(s, f, folk) }; if (night.isNotEmpty() && !sat) CampBar(night, folk) { follow = it; sat = true }
                val dawn = remember(s.messages, s.state.time, f.filters) { app.velthar.game.Camp.mornings(s, f, folk) }; if (dawn.isNotEmpty() && !sat) DawnBar(dawn) { follow = it; sat = true }
                val out = remember(s.messages, f.filters) { app.velthar.game.Camp.replies(s, f, folk) }; if (out.isNotEmpty() && !sat) app.velthar.game.Camp.secret(s.messages, f, folk)?.let { x -> SecretBar(shortName(x.asks), shortName(x.c), out) { follow = it; sat = true } } }
            val sheet = sheetOf(vm, s); if (sheet != null && !waiting) SheetBar(sheet, !queued, { onSheet = true }) { f -> vm.setSheet(id, f) }
            CompositionLocalProvider(LocalSheet provides sheet) { StoryChoices(if (waiting) emptyList() else s.options, freeText = vm.profile.filters.freeText, enabled = !queued, skills = vm.profile.skills.takeIf { vm.data.settings.dice }, draft = follow, onDraft = { follow = null }, onBag = if (vm.profile.bag.isNotEmpty() || s.companionIds.isNotEmpty()) ({ showBag = true }) else null, onCast = if (!waiting && s.learn.isBlank()) ({ casting = true }) else null, onAside = if (!waiting && app.velthar.game.Asides.may(s, vm.profile)) ({ aside = "" }) else null, kept = vm.drafts["story:$id"].orEmpty(), onKeep = { vm.draft("story:$id", it) }, with = if (s.learn.isBlank()) s.companionIds.mapNotNull { vm.character(it) } else emptyList(), told = s.messages, duty = remember(s.messages) { app.velthar.game.Coups.duty(s, s.companionIds.mapNotNull(vm::character)) }, tight = s.coup != null) { it, check ->
                // Not taken (no messages left today): what you wrote stays where it is.
                if (waiting && it == tr("(Fahre fort.)", "(Continue.)")) { vm.retryStory(id); true } else { val before = vm.story(id)?.messages?.size; vm.storyAction(id, it, check = check); vm.story(id)?.messages?.size != before }
            } } } }
        }
    }
    // Where the scene plays; out of the way while you type.
    val scene: @Composable (Modifier) -> Unit = { size ->
            if (vm.data.settings.sceneBanner && WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) == 0)
                SceneBanner(s.state, s.worldId, vm.playerCharacter, vm.myName, s.companionIds.mapNotNull { vm.character(it) }, Modifier.fillMaxWidth().padding(horizontal = Gap.s).padding(bottom = Gap.xs).then(size),
                    told = visible.lastOrNull { it.role == "assistant" }?.text.orEmpty(), faces = faces, dream = app.velthar.game.Dreams.isDream(s), onEnter = if (ground != null) ({ within = true }) else null,
                    // Everyone in the picture can be spoken to: those at your side quietly, the others out loud.
                    onFigure = { f -> when { f.kind == Figure.Kind.ME -> showState = true
                        vm.isWaiting("story:$id") || !app.velthar.game.Asides.between(s) -> {}
                        f.kind == Figure.Kind.COMPANION -> aside = f.id
                        vm.profile.filters.freeText -> follow = tr("Ich spreche ${f.name} an: ", "I speak to ${f.name}: ") } })
    }
    Scaffolded(s.title, back, subtitle = stand, actions = {
        IconButton({ vm.generateStoryScene(id) }, enabled = vm.imageJob == null) { Icon(Icons.Default.Brush, tr("Szene malen", "Paint scene")) }
        IconButton({ showState = true }) { Icon(Icons.AutoMirrored.Filled.MenuBook, tr("Reisetagebuch", "Travel journal")) }
        Box {
            var menu by remember { mutableStateOf(false) }
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
            DropdownMenu(menu, { menu = false }) {
                if (s.ending == null) DropdownMenuItem({ Column { Text(tr("Freihändig spielen", "Play hands-free")); Text(tr("Seite hören, sagen, was du tust", "Hear the page, say what you do"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, { menu = false; hands.tell() }, enabled = !vm.isWaiting("story:$id") && s.messages.lastOrNull()?.role == "assistant", leadingIcon = { Icon(Icons.Default.Headphones, null) })
                DropdownMenuItem({ Text(tr("Taschen", "Bags")) }, { menu = false; showBag = true }, leadingIcon = { Icon(Icons.Default.Backpack, null) })
                DropdownMenuItem({ Text(if (vm.data.settings.music) tr("Musik aus (${vm.moodForStory(s).let { m -> tr(m.de, m.en) }})", "Music off (${vm.moodForStory(s).let { m -> tr(m.de, m.en) }})") else tr("Musik an", "Music on")) },
                    { menu = false; vm.toggleMusic("story:$id", vm.moodForStory(s)) }, leadingIcon = { Icon(if (vm.data.settings.music) Icons.Default.MusicOff else Icons.Default.MusicNote, null) })
                SceneSoundItem(vm) { menu = false }
                // One call that brings the whole crew over – whether each one follows is theirs to decide.
                // Only with someone alive to call, and not while a turn is pending (it would stack behind it).
                if (s.companionIds.any { vm.character(it)?.dead == false }) DropdownMenuItem({ Text(tr("Signal an die Crew", "Signal the crew")) }, enabled = !vm.isWaiting("story:$id") && s.messages.lastOrNull()?.role != "user", onClick = {
                    menu = false
                    vm.storyAction(id, tr("*Ich gebe das Signal der Crew und rufe alle zu mir.* (Jeder Begleiter entscheidet selbst nach Bindung, Laune und Lage, ob und wie schnell er folgt – manche vielleicht gar nicht.)",
                        "*I give the crew signal and call everyone to me.* (Each companion decides by bond, mood and situation whether and how fast to follow – some maybe not at all.)"))
                }, leadingIcon = { Icon(Icons.Default.Campaign, null) })
                DropdownMenuItem({ Text(if (vm.data.settings.sceneBanner) tr("Szenenbild oben ausblenden", "Hide the scene at the top") else tr("Szenenbild oben zeigen", "Show the scene at the top")) },
                    { menu = false; vm.updateSettings { it.copy(sceneBanner = !it.sceneBanner) } }, leadingIcon = { Icon(Icons.Default.Landscape, null) })
                visible.lastOrNull { it.role == "assistant" }?.let { m -> if (filmable(s, m) != null) { DropdownMenuItem({ Text(tr("Letzte Seite als Film", "Last page as a film")) }, { menu = false; vm.stopSpeaking(); film = m }, leadingIcon = { Icon(Icons.Default.Movie, null) })
                    DropdownMenuItem({ Text(if (vm.data.settings.films) tr("Zwischenszenen aus", "Cutscenes off") else tr("Zwischenszenen an", "Cutscenes on")) }, { menu = false; vm.updateSettings { it.copy(films = !it.films) } }, leadingIcon = { Icon(Icons.Default.Theaters, null) }) } }
                DropdownMenuItem({ Column { Text(tr("Pen-&-Paper-Modus", "Pen & paper mode")); Text(app.velthar.game.PlayMode.of(vm.data.settings).label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                    { menu = false; modes = true }, leadingIcon = { Icon(Icons.Default.Casino, null) })
                if (app.velthar.game.Endings.may(s)) DropdownMenuItem({ Text(if (app.velthar.game.Dreams.isDream(s)) tr("Aufwachen", "Wake up") else tr("Zum Ende bringen", "Bring it to an end")) }, enabled = !vm.isWaiting("story:$id") && s.messages.lastOrNull()?.role != "user", onClick = { menu = false; vm.endStory(id) }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, null) })
                DropdownMenuItem({ Text(tr("Chat importieren", "Import chat")) }, { menu = false; showImport = true }, leadingIcon = { Icon(Icons.Default.ContentPaste, null) })
                if (app.velthar.game.StoryBook.may(s)) DropdownMenuItem({ Text(tr("Als Buch (PDF)", "As a book (PDF)")) }, { menu = false; vm.makeBook(id, book) }, enabled = !vm.binding, leadingIcon = { Icon(Icons.Default.ImportContacts, null) })
                if (app.velthar.game.Hub.may(s) || s.shared != null) DropdownMenuItem({ Column { Text(tr("Teilen & freigeben", "Share & release")); Text(if (s.shared == null) tr("Für andere Spieler oder das Velthar-Team", "For other players or the Velthar team") else tr("Ist freigegeben, hier änderbar", "Is released, change it here"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, { menu = false; share(id) }, leadingIcon = { Icon(Icons.Default.Public, null) })
                DropdownMenuItem({ Text(tr("Spielstand exportieren", "Export save")) }, {
                    menu = false; clipboard.setText(AnnotatedString(vm.exportStory(s))); vm.error = tr("Spielstand in die Zwischenablage kopiert.", "Save copied to clipboard.")
                }, leadingIcon = { Icon(Icons.Default.Share, null) })
                DropdownMenuItem({ Text(tr("Von vorn beginnen", "Start over"), color = MaterialTheme.colorScheme.error) }, { menu = false; showRestart = true },
                    leadingIcon = { Icon(Icons.Default.RestartAlt, null, tint = MaterialTheme.colorScheme.error) })
            }
        }
    }, bottom = { if (!side) below() }) { pad ->
        Row(Modifier.padding(pad).fillMaxSize()) { Column(Modifier.weight(1.2f).fillMaxHeight()) {
            if (recap) RecapCard(remember(s.id, s.messages.size) { app.velthar.game.Recap.of(s) }, { p -> recap = false; visible.indexOf(s.messages.getOrNull(p)).takeIf { it >= 0 }?.let { listState.requestScrollToItem(it) } }, { recap = false }) { ScenePainting(remember(s.state.location, s.state.time) { viewOf(s) }, Modifier.matchParentSize()) }
            if (!side) scene(Modifier.height(if (s.coup != null) 112.dp else 150.dp))
            // The story is a page: a sheet of paper (by night, dark vellum) the narrator writes on.
            Surface(Modifier.fillMaxSize().padding(horizontal = Gap.s), shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                LazyColumn(Modifier.fillMaxSize().fadeBelow(listState).padding(horizontal = Gap.l), contentPadding = PaddingValues(vertical = Gap.m), state = listState) {
                    items(visible) { m -> Column { if (m === visible.firstOrNull()) app.velthar.game.Laws.motto(s.worldId)?.let { LawOfTheLand(it) }; m.opens?.let { ActOpens(it) }; arrivals[m]?.let { Arrival(it, s.worldId, picture = it.place != s.state.location || !vm.data.settings.sceneBanner) }; Box(Modifier.found(m === place)) { StoryTurn(m, vm.song(m.song), onHold = { held = m }, onKnown = if (m.known != null && vm.story(m.known.story) != null) open else null, onEcho = { e -> app.velthar.game.Echoes.page(s, e)?.let { i -> val to = visible.indexOf(s.messages[i]); if (to >= 0) turning.launch { listState.animateScrollToItem(to) } } }, drill = { m.fix?.let { FixCard(vm, it) }; DrillCard(vm, m) }) { vm.speak(null, app.velthar.game.Finds.aloud(m), narrator = true, learn = s.learn, roles = vm.rolesOf(s)) } }
                        asides[m]?.forEach { a -> if (a.eyes) EyesNote(a, vm.character(a.who), if (heardSet(s, a) != null) ({ vm.stopSpeaking(); eared = a }) else null) { vm.speak(vm.character(a.who), a.told) } else if (a.lines.isNotEmpty()) HeardNote(vm, s, a) { vm.stopSpeaking(); eared = it } else AsideNote(a, vm.character(a.who)) { vm.speak(vm.character(a.who), a.told) } } } }
                    if (app.velthar.game.Retell.mayRetell(s) && !vm.isWaiting("story:$id")) item(key = "again") { TurnBack(app.velthar.game.Retell.mayTakeBack(s), { vm.takeBack(id) }, if (s.tellings.size > 1) ({ TakeTurner(s.telling, s.tellings.size) { k -> vm.showTelling(id, k) } }) else null) { vm.retellStory(id) } }
                    // The last page once more, seen by somebody who was there.
                    if (s.ending == null && !vm.isWaiting("story:$id")) s.messages.indexOfLast { it.role == "assistant" }.takeIf { app.velthar.game.Eyes.may(s, vm.profile, it) }?.let { i -> val mates = app.velthar.game.Eyes.order(s, vm.profile, i)
                        item(key = "eyes") { TextButton({ eyes = i }, contentPadding = PaddingValues(horizontal = 10.dp)) { Icon(Icons.Default.Visibility, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(if (mates.size == 1) app.velthar.game.Eyes.title(shortName(mates[0])) else tr("Mit anderen Augen", "Through other eyes")) } } }
                    // From the third move on there is something to suspect.
                    if (app.velthar.game.Hunches.may(s) && !app.velthar.game.Dreams.isDream(s) && app.velthar.game.Endings.turns(s) >= 3) item(key = "hunch") { TextButton({ hunch = true }, contentPadding = PaddingValues(horizontal = 10.dp)) { Icon(Icons.Default.Lightbulb, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                        Text(if (s.hunches.isEmpty()) tr("Hast du einen Verdacht?", "Do you have a hunch?") else tr("Dein Verdacht", "Your hunch") + " (${s.hunches.size})") } }
                    if (s.ending != null) item(key = "end") { EndPage(s, s.companionIds.mapNotNull { vm.character(it) }) { WatchAll(s) { vm.stopSpeaking(); whole = true }; Crossroads(s, roads) { fork = it }; TakeBook(vm.binding) { vm.makeBook(id, book) }; MetPeople(vm, s, 4, talk, Modifier.padding(top = Gap.l)) } }
                }
            }
        }
        if (side && !recap) Column(Modifier.weight(1f).fillMaxHeight()) { BoxWithConstraints(Modifier.weight(1f)) { if (maxHeight >= 90.dp) scene(Modifier.fillMaxHeight()) }; below() } }
    }
    LaunchedEffect(ground == null) { if (ground == null) within = false }     // the story went where nobody has built anything yet: back to the page
    film?.let { m -> val set = filmable(s, m); if (set == null) film = null else Cutscene(vm, s, m, set, faces, site?.takeIf { m.place == null || m.place.place == s.state.location }?.let { (trip!!.id + it).hashCode() }) { film = null } }
    eared?.let { a -> val set = heardSet(s, a); if (set == null) eared = null else if (a.eyes) EyesFilm(vm, s, a, set) { eared = null } else HeardFilm(vm, s, a, set) { eared = null } }
    if (whole) FilmOfAll(vm, s, faces) { whole = false }
    if (within && ground != null && film == null && !whole && eared == null) { val page = visible.lastOrNull { it.role == "assistant" }?.text.orEmpty(); val busy = vm.isWaiting("story:$id")
        StepIn(vm, s, ground, remember(s.state, vm.profile, page, faces) { sceneFigures(s.state, vm.playerCharacter, vm.myName, s.companionIds.mapNotNull { vm.character(it) }, page, faces, most = 5).bleeding(page, s.state.health, vm.profile) }.asKnownIn(trip), page, busy, seed = site?.let { (trip!!.id + it).hashCode() }, leave = if (direct) back else null, hands = { hands.tell() }, listen = if (!busy && app.velthar.game.Eavesdrop.may(s, vm.profile)) ({ aside = EARS }) else null,
            onFigure = { f -> when { f.kind == Figure.Kind.ME -> {}
                busy || !app.velthar.game.Asides.between(s) -> {}
                f.kind == Figure.Kind.COMPANION -> aside = f.id
                else -> {} } },
            onRetry = if (!busy && s.messages.lastOrNull()?.role == "user") ({ vm.retryStory(id) }) else null, act = { t, check -> vm.storyAction(id, t, check = check) }) { within = false } }
    // Hands-free the page and the moves are read, and you say what you do: "two" takes the second one.
    val offers = s.options.take(4).map { Checks.split(it) }; val lastPage = visible.lastOrNull { it.role == "assistant" }
    HandsFreeBar(vm, hands, tr("Der Erzähler", "The narrator"), vm.isWaiting("story:$id"), lastPage, { lastPage?.let { vm.speak(null, it.text + (if (s.ending == null && offers.isNotEmpty()) "\n\n" + HandsFree.offers(offers.map { o -> o.second }) else ""), narrator = true, learn = s.learn, roles = vm.rolesOf(s)) } }) { said ->
        val pick = HandsFree.choice(said, offers.size)?.let(offers::get); val before = vm.story(id)?.messages?.size
        if (s.ending != null) false else if (pick == null && !vm.profile.filters.freeText) { vm.celebrate("🎙️", tr("Sag die Nummer der Möglichkeit, zum Beispiel „zwei“.", "Say the number of a move, for example “two”.")); false }
        else { vm.storyAction(id, pick?.second ?: said, check = pick?.first?.takeIf { vm.data.settings.dice }); vm.story(id)?.messages?.size != before } }
    ReadAlong(listState) { page -> visible.indexOfFirst { it.text == page } }
    var sheet by remember { mutableStateOf<app.velthar.data.Written?>(null) }; sheet?.let { PaperView(it, { b -> vm.sharing = b }) { sheet = null } }
    held?.let { m -> MessageMenu(m, { held = null }, { vm.speak(null, app.velthar.game.Finds.aloud(m), narrator = true, learn = s.learn, roles = vm.rolesOf(s)) }, null, { vm.celebrate("📋", tr("Kopiert", "Copied")) }, onFilm = if (filmable(s, m) != null) ({ vm.stopSpeaking(); film = m }) else null, onEyes = s.messages.indexOfFirst { it === m }.takeIf { app.velthar.game.Eyes.may(s, vm.profile, it) }?.let { i -> { eyes = i } }, onPaper = m.paper?.let { p -> { sheet = p } }, onShare = { vm.shareCard { PageCard.ofStory(it, s, m) } }, onListen = if (s.learn.isBlank()) ({ vm.listen(vm.linesOf(s, m)) }) else null,
        onFork = s.messages.indexOfFirst { it === m }.takeIf { app.velthar.game.Paths.may(s, it) }?.let { i -> { fork = i } }) }
    fork?.let { i -> ForkDialog(s, i, { fork = null }) { fork = null; vm.forkStory(id, i)?.let(open) } }
    ShareWhenDone(vm)
    if (casting) CastSheet(vm, s, !vm.isWaiting("story:$id"), { casting = false }) { t, check -> casting = false; vm.storyAction(id, t, check = check) }
    eyes?.let { i -> EyesSheet(vm, s, i, { x -> eyes = null; vm.stopSpeaking(); eared = x }) { eyes = null } }
    aside?.let { who -> AsideSheet(vm, s, who, { a -> aside = null; vm.stopSpeaking(); eared = a }) { aside = null } }
    if (showState) JournalSheet(vm, s, { showState = false }, { showState = false; talk(it) },
        onFollow = if (vm.profile.filters.freeText && s.ending == null) ({ t -> showState = false; follow = tr("Ich gehe dem nach: $t", "I look into this: $t") }) else null,
        onAside = if (app.velthar.game.Asides.may(s, vm.profile) && !vm.isWaiting("story:$id")) ({ showState = false; aside = it }) else null,
        onPath = { showState = false; open(it) }, onPage = { i -> showState = false; s.messages.getOrNull(i)?.let { m -> visible.indexOfFirst { it === m }.takeIf { it >= 0 }?.let { k -> turning.launch { listState.animateScrollToItem(k) } } } }) { showState = false; showBag = true }
    if (modes) PlayModeDialog(vm) { modes = false }
    if (onSheet) ModalBottomSheet({ onSheet = false }, shape = MaterialTheme.shapes.extraLarge, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { SheetPage(s, !vm.isWaiting("story:$id"), { f -> vm.setSheet(id, f) }) { onSheet = false; vm.storyAction(id, tr("Ich suche einen sicheren Platz und raste, bis es wieder geht.", "I find a safe place and rest until I can go on.")) } }
    if (showBag) {
        val comps = s.companionIds.mapNotNull { vm.character(it) }; val mayUse = vm.profile.filters.freeText && s.ending == null && !vm.isWaiting("story:$id")   // a tap puts it into the line you are writing
        InventorySheet(listOf(BagPage(tr("Du", "You"), tr("Deine Tasche (dieselbe wie in den Chats)", "Your bag (the same as in chats)"), vm.profile.bag, notes = vm.profile.itemNotes,
                use = if (mayUse) ItemUse(tr("Benutzen", "Use")) { x -> showBag = false; follow = tr("Ich nehme aus meiner Tasche: $x. ", "I take from my bag: $x. ") } else null)) +
            comps.map { BagPage(shortName(it), bagTitle(shortName(it)), it.items, it, use = if (mayUse) ItemUse(tr("Erbitten", "Ask for it")) { x -> showBag = false; follow = tr("Ich bitte ${shortName(it)} um: $x. ", "I ask ${shortName(it)} for: $x. ") } else null) }) { showBag = false }
    }
    if (showImport) ImportDialog(onDismiss = { showImport = false }) { speaker, text ->
        showImport = false; vm.importChat(id, speaker, text)
    }
}

@Composable
private fun ImportDialog(onDismiss: () -> Unit, onImport: (String, String) -> Unit) {
    var speaker by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Chat importieren", "Import chat")) },
        text = {
            Column {
                Text(tr("Füge ein, wer was gesagt hat. Die Person taucht dann in deiner Story auf.", "Paste who said what. That person then shows up in your story."), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(speaker, { speaker = it }, label = { Text(tr("Name der Figur", "Character name")) }, singleLine = true)
                OutlinedTextField(text, { text = it }, label = { Text(tr("Verlauf", "Transcript")) }, minLines = 5, maxLines = 10)
            }
        },
        confirmButton = { TextButton({ onImport(speaker.trim(), text.trim()) }, enabled = speaker.isNotBlank() && text.isNotBlank()) { Text(tr("Einbetten", "Embed")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Abbrechen", "Cancel")) } },
    )
}


/** At the foot of the last scene: one step back, or the same move told another way. */
@Composable
private fun TurnBack(back: Boolean, onBack: () -> Unit, turner: (@Composable () -> Unit)? = null, onAgain: () -> Unit) = FlowRow(Modifier.fillMaxWidth().padding(top = Gap.xs), horizontalArrangement = Arrangement.End) {
    val quiet = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant); val tight = PaddingValues(horizontal = 10.dp)
    if (back) TextButton(onBack, contentPadding = tight, colors = quiet) { Icon(Icons.AutoMirrored.Filled.Undo, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Zurücknehmen", "Take back")) }
    TextButton(onAgain, contentPadding = tight, colors = quiet) { Icon(Icons.Default.Refresh, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Neu erzählen · 1 Nachricht", "Tell it anew · 1 message")) }
    if (turner != null) Row(verticalAlignment = Alignment.CenterVertically) { turner() }
}

/**
 * What can I do now? Three prewritten moves as numbered cards plus "write it yourself".
 * While writing, the cards fold away so the keyboard has room.
 */
@Composable
fun StoryChoices(options: List<String>, freeText: Boolean, enabled: Boolean, skills: List<app.velthar.data.SkillProgress>? = null, draft: String? = null, onDraft: () -> Unit = {}, onBag: (() -> Unit)? = null, onAside: (() -> Unit)? = null, onCast: (() -> Unit)? = null, kept: String = "", onKeep: (String) -> Unit = {}, with: List<app.velthar.data.Character> = emptyList(), told: List<ChatMessage> = emptyList(), duty: Pair<String, Helpers.Helper>? = null, tight: Boolean = false, act: (String, Checks.Check?) -> Boolean) {
    var helped by remember(options) { mutableStateOf(emptySet<Int>()) }
    var writing by remember { mutableStateOf(kept.isNotBlank()) }
    var input by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(kept, androidx.compose.ui.text.TextRange(kept.length))) }; LaunchedEffect(input.text) { onKeep(input.text) }; var drafted by remember { mutableStateOf<Checks.Check?>(null) }
    // Something picked up elsewhere (an open thread in the journal) lands here as a draft, behind what is already written.
    fun put(t: String) { input = androidx.compose.ui.text.input.TextFieldValue(t, androidx.compose.ui.text.TextRange(t.length)) }   // the cursor waits at the end
    val field = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(draft) { if (draft != null) { put((input.text.trimEnd() + " " + draft).trimStart()); drafted = null; writing = true; onDraft(); withFrameNanos {}; runCatching { field.requestFocus() } } }
    val cs = MaterialTheme.colorScheme
    val numerals = listOf("I", "II", "III", "IV")
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())) {
        if (!writing) {
            // The tale comes first: with very large type the cards scroll in their part of the screen instead of pushing the page away.
            val room = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * if (sideways()) 0.5f else if (tight) 0.30f else 0.44f).dp
            val more = remember(options) { androidx.compose.foundation.ScrollState(0) }; val scope = rememberCoroutineScope()
            Box { Column(Modifier.fillMaxWidth().heightIn(max = room).verticalScroll(more)) {
            options.take(4).forEachIndexed { i, raw -> val (found, o) = Checks.split(raw); val help = remember(raw, told.size, with) { found?.takeIf { skills == null || Checks.chance(it, skills) < 95 }?.let { duty?.takeIf { d -> d.first.equals(it.skill, true) }?.second ?: Helpers.of(it, with, told) } }; val agreed = help != null && help === duty?.second; val yes = (i in helped) != agreed; val check = found.takeIf { skills != null }?.with(help.takeIf { yes })
                // A choice is a gilded card with a roman numeral, like an entry in an old gamebook.
                Surface(
                    onClick = { act(o, check) }, enabled = enabled,
                    shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerHigh.copy(alpha = 0.92f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).hairline(RoundedCornerShape(14.dp), strong = i == 0),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(numerals[i % numerals.size], Modifier.width(with(androidx.compose.ui.platform.LocalDensity.current) { maxOf(30.dp, 26.sp.toDp() + 10.dp) }), style = MaterialTheme.typography.titleMediumEmphasized, color = cs.primary)
                        Column(Modifier.weight(1f)) { Text(o, style = MaterialTheme.typography.bodyMedium); check?.let { c -> Odds(c, skills.orEmpty(), Modifier.padding(top = 4.dp)); help?.let { h -> HelpChip(h, with.firstOrNull { it.name == h.name }, yes, enabled) { on -> helped = if (on != agreed) helped + i else helped - i } } } }
                        // Take a move as a draft: it lands in the text field to be changed before it is sent.
                        if (freeText) IconButton({ put(o); drafted = check; writing = true }, Modifier.size(36.dp), enabled = enabled) {
                            Icon(Icons.Default.Edit, tr("Anpassen", "Adjust"), Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                        }
                    }
                }
            }
            }
                if (more.canScrollForward) SmallFloatingActionButton({ scope.launch { more.animateScrollTo(more.maxValue) } }, Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 4.dp), containerColor = cs.primary, contentColor = cs.onPrimary) { Icon(Icons.Default.ExpandMore, tr("Weitere Möglichkeiten", "More choices")) } }
            Row(Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Three words side by side on a narrow phone: then without the little pictures, so that each can be read.
                val tight = options.isEmpty() && freeText && onAside != null; val pad = PaddingValues(horizontal = if (tight) 6.dp else 12.dp)
                if (options.isEmpty()) FilledTonalButton({ act(tr("(Fahre fort.)", "(Continue.)"), null) }, modifier = Modifier.weight(1f), enabled = enabled, shapes = ButtonDefaults.shapes(), contentPadding = pad) {
                    Text(tr("Weiter", "Continue"), maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (freeText) OutlinedButton({ drafted = null; writing = true }, modifier = Modifier.weight(1f), enabled = enabled, shapes = ButtonDefaults.shapes(), contentPadding = pad) {
                    if (!tight) { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }; Text(if (onAside != null) tr("Schreiben", "Write") else tr("Selbst schreiben", "Write it yourself"), maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (onAside != null) OutlinedButton(onAside, modifier = Modifier.weight(1f), enabled = enabled, shapes = ButtonDefaults.shapes(), contentPadding = pad) {
                    if (!tight) { Icon(Icons.Default.Hearing, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }; Text(tr("Beiseite", "Aside"), Modifier.semantics { contentDescription = tr("Beiseite nehmen", "Take aside") }, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (onCast != null) FilledTonalIconButton(onCast, enabled = enabled) { Icon(Icons.Default.AutoFixHigh, tr("Zauber und Tiere", "Spells and animals"), Modifier.size(20.dp)) }
            }
        } else {
            drafted?.let { Odds(it, skills.orEmpty(), Modifier.padding(start = 52.dp, bottom = 4.dp)) }
            // With large letters the tools stand above the line, so that there is room to write.
            val roomy = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f
            if (roomy) Row { IconButton({ writing = false }) { Icon(Icons.Default.Close, tr("Zurück zu den Optionen", "Back to options")) }; Spacer(Modifier.weight(1f)); onBag?.let { BagButton(it) }; VoiceInputButton { said -> put((input.text.trimEnd() + " " + said).trim()) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!roomy) IconButton({ writing = false }) { Icon(Icons.Default.Close, tr("Zurück zu den Optionen", "Back to options")) }
                OutlinedTextField(input, { input = it; if (it.text.isBlank()) drafted = null }, Modifier.weight(1f).focusRequester(field), placeholder = { Text(tr("Was tust du?", "What do you do?")) },
                    maxLines = 7, shape = MaterialTheme.shapes.extraLarge, leadingIcon = onBag?.takeIf { !roomy }?.let { b -> { BagButton(b) } },
                    trailingIcon = if (roomy) null else ({ VoiceInputButton { said -> put((input.text.trimEnd() + " " + said).trim()) } }))
                Spacer(Modifier.width(8.dp))
                FilledIconButton({ if (act(input.text.trim(), drafted)) { put(""); drafted = null; writing = false } }, shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(56.dp), enabled = input.text.isNotBlank() && enabled) {
                    Icon(Icons.AutoMirrored.Filled.Send, tr("Senden", "Send"))
                }
            }
        }
    }
}


/** Back after a break: what you did, where the tale stopped, what is still open. */
@Composable
internal fun RecapCard(told: app.velthar.game.Recap.Told, onPage: (Int) -> Unit, onClose: () -> Unit, picture: @Composable BoxScope.() -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    val room = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.84f).dp
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerHigh, border = androidx.compose.foundation.BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f))) { Column(Modifier.heightIn(max = room)) {
        Box(Modifier.fillMaxWidth().height(92.dp)) { picture(); Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.25f), androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.72f)))))
            Text(tr("Was bisher geschah", "Previously"), Modifier.align(Alignment.BottomStart).padding(horizontal = Gap.l, vertical = Gap.m), style = type.titleLargeEmphasized, color = OnImage) }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Gap.l).padding(top = Gap.m)) {
            told.moments.forEach { m -> Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClickLabel = tr("Dort nachlesen", "Read it there")) { onPage(m.page) }.heightIn(min = 48.dp).padding(vertical = 5.dp)) {
                Text(listOfNotNull(m.place.ifBlank { null }, m.end?.let { if (it.good) tr("gelungen", "worked out") else tr("misslungen", "failed") }).joinToString(" · ").ifBlank { tr("Unterwegs", "On the way") }, style = type.labelMedium, color = cs.primary)
                Text(m.did, style = StoryText.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontSize = 15.sp, lineHeight = 21.sp)) } }
            if (told.last.isNotBlank()) Text(told.last, Modifier.padding(top = Gap.s), style = StoryText.copy(fontSize = 16.sp, lineHeight = 24.sp))
            if (told.open.isNotBlank()) Text(tr("Noch offen: ", "Still open: ") + told.open, Modifier.padding(top = Gap.s), style = type.bodySmall, color = cs.onSurfaceVariant) }
        Button(onClose, Modifier.fillMaxWidth().padding(horizontal = Gap.l, vertical = Gap.m).heightIn(min = 48.dp)) { Text(tr("Weiterspielen", "Play on")) } } } }

/** The narrator in the page's ink, what people say in a warmer one: a glance finds the voices. */
private fun renderSpoken(s: String, cs: ColorScheme, opened: Boolean = false): AnnotatedString {
    val page = renderEmphasis(s, cs.onSurfaceVariant)
    return androidx.compose.ui.text.buildAnnotatedString { append(page); spokenIn(page.text, opened).forEach { r -> addStyle(androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.lerp(cs.onSurface, cs.primary, 0.62f)), r.first, r.last + 1) }
        // Sung lines, as the people of Liedmark cannot help it.
        Regex("(?m)^.*♪.*$").findAll(page.text).forEach { addStyle(androidx.compose.ui.text.SpanStyle(color = cs.tertiary, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), it.range.first, it.range.last + 1) } }
}


/** A page as the narrator wrote it: a gilded initial, voices in a warmer ink. */
@Composable
internal fun storyPage(told: String): AnnotatedString { val cs = MaterialTheme.colorScheme
    val text = told.trimStart()
    val first = text.firstOrNull { it.isLetter() }
    val idx = first?.let { text.indexOf(it) } ?: -1
    return androidx.compose.ui.text.buildAnnotatedString {
        if (idx >= 0 && idx < 3) {
            if (idx > 0) { pushStyle(androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.lerp(cs.onSurface, cs.primary, 0.62f))); append(text.substring(0, idx)); pop() }
            // Gilded initial: the first letter in the display face, larger and gold.
            pushStyle(androidx.compose.ui.text.SpanStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = cs.primary))
            append(text[idx]); pop()
            append(renderSpoken(text.substring(idx + 1), cs, opened = idx > 0 && text[idx - 1] in "„“\"»"))
        } else append(renderSpoken(text, cs))
    }
}

/** A line above a page that says where something on it comes from. A tap leads there. */
@Composable
private fun FromBefore(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String, does: String, italic: Boolean, tap: (() -> Unit)?) { val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(12.dp)).then(if (tap == null) Modifier else Modifier.clickable(onClickLabel = does, onClick = tap)).heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(22.dp), tint = cs.primary); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.labelLarge, color = cs.primary)
            Text(text, style = StoryText.copy(fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else null, fontSize = 14.sp, lineHeight = 20.sp), color = cs.onSurfaceVariant, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } } }
/** An older move returns: what you did back then. */
@Composable
private fun EchoLine(e: app.velthar.data.Echo, onEcho: ((app.velthar.data.Echo) -> Unit)?) = FromBefore(androidx.compose.material.icons.Icons.Default.History, tr("Das kommt auf dich zurück", "This comes back to you"), "„${e.did}“", tr("Dort nachlesen", "Read it there"), true, onEcho?.let { { it(e) } })
/** Somebody from an earlier adventure is here. */
@Composable
private fun KnownLine(k: app.velthar.data.Acquaintance, onKnown: ((String) -> Unit)?) = FromBefore(androidx.compose.material.icons.Icons.Default.Handshake, tr("${k.name} kennst du", "You know ${k.name}"), tr("aus »${k.title}«", "from »${k.title}«"), tr("Das alte Abenteuer aufschlagen", "Open the old adventure"), false, onKnown?.let { { it(k.story) } })

/**
 * Story mode reads like a book: the narrator writes full-width pages in Literata with a gilded initial,
 * your moves are short italic margin notes, pictures are plates. Turns are separated by a small ornament.
 */
@Composable
fun StoryTurn(m: ChatMessage, song: app.velthar.data.Song? = null, onHold: (() -> Unit)? = null, onEcho: ((app.velthar.data.Echo) -> Unit)? = null, onKnown: ((String) -> Unit)? = null, drill: @Composable () -> Unit = {}, onSpeak: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    when {
        m.image != null -> MessageBubble(m)
        m.role == "user" -> Column(Modifier.fillMaxWidth().padding(start = 48.dp, top = 6.dp, bottom = 2.dp), horizontalAlignment = Alignment.End) {
            Text("— " + m.text.replace("*", ""), style = StoryText.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontSize = 15.sp, lineHeight = 22.sp),
                color = Heart.color, textAlign = androidx.compose.ui.text.style.TextAlign.End)
            m.roll?.let { RollCard(it, fresh = System.currentTimeMillis() - m.time < 2500, Modifier.padding(top = 6.dp)) }
        }
        else -> Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp)) {
            Ornament(Modifier.padding(bottom = 10.dp), width = 80.dp)
            m.echo?.let { EchoLine(it, onEcho) }
            m.known?.let { KnownLine(it, onKnown) }
            PageWith(storyPage(m.text), m.paper, StoryText, cs.onSurface, onPaper = onSpeak, modifier = Modifier.combinedClickable(onLongClick = onHold, onLongClickLabel = tr("Mehr mit dieser Seite", "More with this page"), onClick = onSpeak))
            song?.let { SongCard(it, Modifier.padding(top = 10.dp)) }
            drill()
            ItemChanges(m, null)
            BondChanges(m.bond)
            TurnChips(m)
            m.milestone?.let { MilestoneBanner(it) }
        }
    }
}

/** While there is more to read below, the page fades out instead of cutting a line in half. */
private fun Modifier.fadeBelow(state: androidx.compose.foundation.lazy.LazyListState): Modifier = graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithContent {
    drawContent(); if (!state.canScrollForward) return@drawWithContent; val h = 44.dp.toPx().coerceAtMost(size.height / 3)
    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Black, androidx.compose.ui.graphics.Color.Transparent), size.height - h, size.height),
        androidx.compose.ui.geometry.Offset(0f, size.height - h), androidx.compose.ui.geometry.Size(size.width, h), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn) }

/** „Akt II“, or „Kapitel 3“ with friends. */
internal fun actHead(o: app.velthar.data.ActOpening) = if (o.act == 0 && o.sunday > 0) tr("Wieder Sonntag", "Sunday again") else if (o.chapter) tr("Kapitel ", "Chapter ") + o.act else tr("Akt ", "Act ") + listOf("I", "II", "III")[o.act.coerceIn(1, 3) - 1]
internal fun actName(o: app.velthar.data.ActOpening) = o.beat.ifBlank { if (o.sunday > 0) (if (app.velthar.data.Lang.en) "The ${ordinal(o.sunday)} time" else "Zum ${o.sunday}. Mal") else if (o.chapter) tr("Es geht weiter", "The tale goes on") else if (o.act == 2) tr("Es spitzt sich zu", "Things come to a head") else tr("Die Entscheidung", "The reckoning") }.replaceFirstChar { it.uppercase() }
private fun ordinal(n: Int) = "$n" + if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
/** Over the very first page: the one law that is different here. */
@Composable
private fun LawOfTheLand(law: String) { val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = Gap.m, bottom = Gap.l, start = Gap.l, end = Gap.l).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(tr("Das Gesetz dieser Welt", "The law of this world"), style = MaterialTheme.typography.labelLarge, color = cs.primary)
        Text(law, Modifier.padding(top = Gap.xs), style = StoryText.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
/** The first page of a new act: like the leaf between two parts of a book. */
@Composable
internal fun ActOpens(o: app.velthar.data.ActOpening, modifier: Modifier = Modifier) { val cs = MaterialTheme.colorScheme
    val name = actName(o)
    Column(modifier.fillMaxWidth().padding(top = Gap.l, bottom = Gap.m).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth(0.8f).height(14.dp)) { val y = size.height / 2; val m = size.width / 2; val gap = 30.dp.toPx(); val r = 4.dp.toPx(); val line = 1.dp.toPx()
            for (q in listOf(-1f, 1f)) drawLine(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(cs.primary.copy(alpha = 0f), cs.primary).let { if (q < 0) it else it.reversed() }, minOf(m + q * gap, m + q * m), maxOf(m + q * gap, m + q * m)),
                androidx.compose.ui.geometry.Offset(m + q * m, y), androidx.compose.ui.geometry.Offset(m + q * gap, y), line)
            if (o.chapter || o.act == 0) drawCircle(cs.primary, r, center) else for (i in 1..3) { val at = androidx.compose.ui.geometry.Offset(m + (i - 2) * 16.dp.toPx(), y); if (i <= o.act) drawCircle(cs.primary, r, at) else drawCircle(cs.outline, r, at, style = androidx.compose.ui.graphics.drawscope.Stroke(line)) } }
        Text(actHead(o), Modifier.padding(top = Gap.m), style = MaterialTheme.typography.titleMedium, color = cs.primary)
        Text(name, Modifier.padding(top = Gap.xs), style = MaterialTheme.typography.headlineMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
}
