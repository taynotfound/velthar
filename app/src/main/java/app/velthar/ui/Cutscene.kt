package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.ai.RadioPlay
import app.velthar.ai.Speech
import app.velthar.data.*
import app.velthar.game.Film
import app.velthar.ui.street.Cam
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin
import app.velthar.ui.street.Street
import app.velthar.ui.street.near3d
import kotlinx.coroutines.flow.first

/** A film while it runs: which shot, how far into it. [ids] turns the names of the page into the figures of the scene. */
@Stable
internal class Reel(val shots: List<Film.Shot>, private val ids: Map<String, String>, private val page: String = "") {
    var at by mutableIntStateOf(0); private set
    var over by mutableStateOf(false); private set
    /** How much of the picture is black. */
    var dark by mutableFloatStateOf(1f); private set
    /** The words of this shot are still being read aloud: it waits for them. */
    var held = false
    private var shown = -1; private var t = 0f; private var path: ((Float) -> Cam)? = null
    val shot get() = shots[at.coerceIn(shots.indices)]
    /** Stopped by a finger; the picture goes on living. */
    var paused by mutableStateOf(false)
    /** Counts every start of a shot, also of the same one: the voices listen to it. */
    var run by mutableIntStateOf(0); private set
    /** Back to the start of this shot, or to the one before when it has only just begun. */
    fun back() { if (t < 1.4f && at > 0) at--; shown = -1; jumped = true; run++; paused = false }
    fun again() { at = 0; dark = 1f; shown = -1; jumped = true; over = false; run++; paused = false }
    private var jumped = false
    fun next() { paused = false; run++; if (at < shots.lastIndex) { if (at == 0) dark = 0f; at++ } else over = true }
    fun tick(dt: Float, s: Street) {
        val now = shot; val len = now.seconds
        if (shown != at) {
            fun before(i: Int) = shots.take(i).lastOrNull { it.who != null && it.who != shots[i].who }?.who?.let(ids::get)
            fun cue(i: Int) = shots[i].let { s.cue(ids[it.seen ?: it.who], if (it.who == null) it.text else Film.how(page, it.text), before(i)) }
            // After a jump everybody stands as if one had seen what lies between.
            s.stars = true; if (jumped) { s.loose(); shown = -1; jumped = false }; for (i in shown + 1..at) cue(i); val before = before(at); shown = at; t = 0f; s.seesYou = now.you; path = s.shoot(now.cut, ids[now.seen], before, now.side) }
        if (!paused) t += dt; path?.let { s.stand(it((t / len).coerceAtMost(1.15f))) }
        s.voice = if (now.who != null && !paused && (held || t < len - 0.7f)) ids[now.who].orEmpty() else ""
        dark = when { now.cut == Film.Cut.RISE && at == 0 -> 1f - (t / 1.3f); now.cut == Film.Cut.LEAVE -> (t - len + 1.3f) / 1.2f; else -> 0f }.coerceIn(0f, 1f)
        if (t >= len && !held && !paused) next()
    }
}

/** Can this page be shown as a film? There has to be a place for it, and a phone that can draw it. */
@Composable
internal fun filmable(s: Story, m: ChatMessage): Pair<Room, String>? { val ctx = LocalContext.current; val able = remember { near3d(ctx) }
    return if (!able || m.role != "assistant" || s.learn.isNotBlank() || m.text.length < 40) null else remember(m, s.worldId) { walkAs(roomFor(m.place?.place?.ifBlank { null } ?: s.state.location, s.worldId), s.worldId) } }

/** For pictures: this shot, this far into it. */
internal var filmAt: Int? = null

/** A page of the story as a film, with the people of the page in the place where it happens. A tap goes on, the button leaves. */
@Composable
internal fun Cutscene(vm: AppViewModel, s: Story, m: ChatMessage, room: Pair<Room, String>, faces: Map<String, String> = emptyMap(), seed: Int? = null, voice: MutableState<Boolean>? = null, short: Boolean = false, skip: (() -> Unit)? = null, close: () -> Unit) {
    val leave = skip ?: close; BackHandler(onBack = leave)
    val then = m.place ?: Where(s.state.location, s.state.time, s.state.weather); val where = then.place.ifBlank { s.state.location }; val lines = remember(m) { RadioPlay.cast(app.velthar.game.Finds.aloud(m), vm.rolesOf(s)) }
    val mates = remember(s.companionIds) { s.companionIds.mapNotNull { vm.character(it) } }; val mine = vm.myName
    // Everybody the page names stands in the scene; a voice without a face gets one.
    val figures = remember(m) { val all = sceneFigures(s.state, vm.playerCharacter, vm.myName, mates, m.text, faces, most = 5).bleeding(m.text, "", vm.profile); val known = all.map { (it.character?.name ?: it.id.removePrefix("npc:")).lowercase() }.toSet()
        val more = lines.mapNotNull { it.role }.distinctBy { it.name }.filter { it.name.lowercase() !in known && !it.name.equals(mine, true) }.take(3).map { Figure("npc:${it.name}", it.name, "", Figure.Kind.FOLK) }
        val mate = all.firstOrNull { it.kind == Figure.Kind.COMPANION }?.id; (all + more).map { it.copy(place = if (it.id == mate) app.velthar.ui.WITH_ME else app.velthar.ui.NEAR, says = null, talks = null) } }
    val reel = remember(m) { val ids = figures.associate { (if (it.kind == Figure.Kind.ME) mine else it.character?.name ?: it.id.removePrefix("npc:")) to it.id }
        val there = ids.filter { it.value != "me" }.keys.toList() + mine; Reel(if (short) Film.short(lines, there) else Film.of(lines, there), ids, m.text).also { r -> filmAt?.let { n -> repeat(n) { r.next() } } } }
    // The music of this page, and afterwards that of the story again.
    DisposableEffect(m) { vm.scoreScene("story:${s.id}", app.velthar.ai.MusicSynth.moodOf(m.text, where, then.weather)); onDispose { vm.scoreScene("story:${s.id}", vm.moodForStory(s)) } }
    Stage(vm, reel, lines, m.text, figures, room, seed ?: Math.floorMod(where.hashCode(), 10_000), where, nightFor(then.time), weatherFor(then.weather),
        m.opens?.let { actHead(it) to actName(it) } ?: (tr("Ein Traum", "A dream") to s.title).takeIf { app.velthar.game.Dreams.isDream(s) && s.messages.firstOrNull { it.role == "assistant" } === m } ?: ((if (s.messages.firstOrNull { it.role == "assistant" } === m) s.title else "") to where), listOf(where.takeIf { m.opens != null }.orEmpty(), then.time, then.weather).filter { it.isNotBlank() }.joinToString(" · "), voice, leave, close, dream = app.velthar.game.Dreams.isDream(s))
}
/** The same for an adventure with friends: whoever plays along stands there under the name of their hero. */
@Composable
internal fun PartyFilm(vm: AppViewModel, r: app.velthar.ai.Multiplayer.Room, msgs: List<app.velthar.ai.Multiplayer.Msg>, m: app.velthar.ai.Multiplayer.Msg, me: String, close: () -> Unit) {
    BackHandler(onBack = close); val (room, night, weather) = remember(m.seq) { filmPlace(r, msgs, m) } ?: return close(); val set = walkAs(room, "velthar") ?: return close()
    val (head, page) = remember(m.seq) { app.velthar.game.Chapters.read(app.velthar.game.Finds.read(m.text).first) }; val lines = remember(m.seq) { RadioPlay.cast(page, vm.rolesOf(r)) }
    val (figures, ids) = remember(m.seq) { val all = partyFigures(r, msgs, me, vm.playerCharacter, vm.profile.characters).map { it.copy(place = NEAR, badge = null) }
        val names = r.members.flatMap { p -> val (hero, along) = app.velthar.ai.Multiplayer.heroOf(r.heroes[p.handle].orEmpty()); listOfNotNull(hero.substringBefore(',').trim().ifBlank { p.name } to p.handle, along?.let { it.substringBefore(',').trim() to "${p.handle}+" }) }.toMap()
        val more = lines.mapNotNull { it.role }.distinctBy { it.name }.filter { it.name !in names }.take(3).map { Figure("npc:${it.name}", it.name, NEAR, Figure.Kind.FOLK) }
        (all + more) to names.mapValues { if (it.value == me) "me" else it.value } + more.associate { it.name to it.id } }
    val reel = remember(m.seq) { Reel(Film.of(lines, ids.keys.toList()), ids, page).also { r -> filmAt?.let { n -> repeat(n) { r.next() } } } }
    Stage(vm, reel, lines, page, figures, set, Math.floorMod(r.id.hashCode(), 10_000), r.title, night, weather, head?.let { actHead(it) to actName(it) } ?: ("" to r.title), if (head != null) r.title else "", null, close, close)
}
/** A piece of a meeting as a film: the two of you, where the talk has led you. */
@Composable
internal fun TalkFilm(vm: AppViewModel, c: Character, m: ChatMessage, room: Pair<Room, String>, title: String? = null, close: () -> Unit) {
    BackHandler(onBack = close); val where = (m.place?.place?.ifBlank { null } ?: c.scene.takeIf { meetingPlace(c) != null } ?: tr("Ihr zwei", "The two of you")).replaceFirstChar { it.uppercase() }; val mine = vm.myName
    val (lines, does) = remember(m) { val l = Film.talk(Film.exchange(vm.chatFor(c.id).messages, m).map { it.copy(text = app.velthar.game.Finds.aloud(it)) }, { if (it.role == "user") RadioPlay.Role(mine, vm.playerCharacter?.let(app.velthar.ai.NaturalVoice::voiceFor), who = vm.playerCharacter) else RadioPlay.Role(c.name, app.velthar.ai.NaturalVoice.voiceFor(c), who = c) }) { shortName(c) }
        l.map { it.first } to java.util.IdentityHashMap(l.associate { it.first to it.second }) }
    val figures = remember(c.id) { listOf(Figure("me", mine, "", Figure.Kind.ME, character = vm.playerCharacter), Figure(c.id, shortName(c), WITH_ME, Figure.Kind.COMPANION, character = c, pet = c.kindOf == Kind.PET)) }
    val reel = remember(m) { Reel(Film.of(lines, listOf(c.name, mine), if (title == null) 2.8f else 3.6f, { does[it] }), mapOf(c.name to c.id, mine to "me")).also { r -> filmAt?.let { n -> repeat(n) { r.next() } } } }
    Stage(vm, reel, lines, m.text, figures, room, Math.floorMod(where.hashCode(), 10_000), where, m.place?.time?.let(::nightFor), weatherFor(where), title.orEmpty() to where, tr("mit ${shortName(c)}", "with ${shortName(c)}"), null, close, close)
}
/** Where the two stood while you listened. */
@Composable
internal fun heardSet(s: Story, a: Aside): Pair<Room, String>? { val ctx = LocalContext.current; val able = remember { near3d(ctx) }
    return if (!able || a.lines.isEmpty() && !a.eyes) null else remember(a, s.worldId) { walkAs(roomFor(heardAt(s, a).place, s.worldId), s.worldId) } }
private fun heardAt(s: Story, a: Aside) = s.messages.getOrNull(a.at - 1)?.place?.takeIf { it.place.isNotBlank() } ?: Where(s.state.location, s.state.time, s.state.weather)
/** What you overheard as a film. You are not in the picture: you are the one who looks. */
@Composable
internal fun HeardFilm(vm: AppViewModel, s: Story, a: Aside, room: Pair<Room, String>, close: () -> Unit) {
    BackHandler(onBack = close); val at = heardAt(s, a); val two = remember(a) { a.lines.map { it.who }.distinct().mapNotNull(vm::character) }; if (two.size < 2) { LaunchedEffect(Unit) { close() }; return }
    val (lines, does) = remember(a) { val l = Film.talk(a.lines.mapIndexed { i, x -> ChatMessage("assistant", x.text, time = i.toLong()) }, { m -> two.first { it.id == a.lines[m.time.toInt()].who }.let { RadioPlay.Role(it.name, app.velthar.ai.NaturalVoice.voiceFor(it), who = it) } }, { m -> shortName(two.first { it.id == a.lines[m.time.toInt()].who }) })
        l.map { it.first } to java.util.IdentityHashMap(l.associate { it.first to it.second }) }
    // The first of them stands where you would stand, so that the camera finds both.
    val figures = remember(a) { listOf(Figure("me", shortName(two[0]), "", Figure.Kind.ME, character = two[0])) + two.drop(1).map { Figure(it.id, shortName(it), NEAR, Figure.Kind.COMPANION, character = it) } }
    val reel = remember(a) { Reel(Film.of(lines, two.map { it.name }, 2.8f, { does[it] }).let { if (a.noticed) Film.caught(it) else it }, two.mapIndexed { i, c -> c.name to if (i == 0) "me" else c.id }.toMap()).also { r -> filmAt?.let { n -> repeat(n) { r.next() } } } }
    Stage(vm, reel, lines, a.told, figures, room, Math.floorMod(at.place.hashCode(), 10_000), at.place, nightFor(at.time), weatherFor(at.weather), tr("Belauscht", "Overheard") to a.name, at.place, null, close, close)
}
/** A page through the eyes of somebody who was there (game/Eyes.kt): you see yourself, and their voice tells it. They are not in the picture; the camera is where they stood. */
@Composable
internal fun EyesFilm(vm: AppViewModel, s: Story, a: Aside, room: Pair<Room, String>, close: () -> Unit) {
    BackHandler(onBack = close); val at = heardAt(s, a); val c = vm.character(a.who); val mine = vm.myName; val page = s.messages.getOrNull(a.at - 1)?.text.orEmpty()
    val figures = remember(a) { sceneFigures(s.state, vm.playerCharacter, mine, s.companionIds.filter { it != a.who }.mapNotNull(vm::character).filter { app.velthar.game.Met.named(page, it.name.callName()) }, page, emptyMap(), most = 4).map { it.copy(place = NEAR, says = null, talks = null) } }
    val lines = remember(a) { val role = RadioPlay.Role(c?.name ?: a.name, c?.let(app.velthar.ai.NaturalVoice::voiceFor), who = c); app.velthar.game.Eyes.sentences(a.told).map { RadioPlay.Line(it, role, a.told) } }
    val reel = remember(a) { val ids = figures.associate { (if (it.kind == Figure.Kind.ME) mine else it.character?.name ?: it.id.removePrefix("npc:")) to it.id }
        Reel(Film.of(lines, ids.keys.toList(), 3f) { if (app.velthar.game.Eyes.ofYou(it.text)) mine else null }, ids).also { r -> filmAt?.let { n -> repeat(n) { r.next() } } } }
    Stage(vm, reel, lines, a.told, figures, room, Math.floorMod(at.place.hashCode(), 10_000), at.place, nightFor(at.time), weatherFor(at.weather), app.velthar.game.Eyes.title(a.name) to at.place, listOf(at.time, at.weather).filter { it.isNotBlank() }.joinToString(" · "), null, close, close, dream = app.velthar.game.Dreams.isDream(s))
}
/** The last act of a case (game/Cases.kt): you accuse, they answer, and then it comes out how it was. */
@Composable
internal fun CaseFilm(vm: AppViewModel, g: CaseGame, room: Pair<Room, String>, close: () -> Unit) {
    val e = app.velthar.game.Cases; val f = e.file(g) ?: return close()
    TalkFilm(vm, g.scene, listOf(g.cast[g.accused].id, g.cast[g.culprit].id), 4, e.deed(g), room, f.rooms[0].name, if (f.id == "uhr") Weather.SNOW else Weather.CLEAR, tr("Der letzte Akt", "The last act") to f.title, tr("Angeklagt: ${e.name(g, g.accused)}", "Accused: ${e.name(g, g.accused)}"), close = close)
}
/** The verdict of a trial (game/Trials.kt), everybody in their seats. */
@Composable
internal fun TrialFilm(vm: AppViewModel, g: TrialGame, close: () -> Unit) { val e = app.velthar.game.Trials
    TalkFilm(vm, g.scene, listOf(g.judge, g.accused), 6, e.sentence(g).orEmpty(), Room.COURT to "velthar", tr("Gerichtssaal", "Courtroom"), Weather.CLEAR, tr("Das Urteil", "The verdict") to e.title(g), tr("Angeklagt: ${e.name(g, g.accused)}", "Accused: ${e.name(g, g.accused)}"), 0.35f, { courtSeat(g, it) }, close)
}
/** The treaty on the table (game/Embassies.kt). */
@Composable
internal fun TreatyFilm(vm: AppViewModel, g: Parley, close: () -> Unit) { val e = app.velthar.game.Embassies; fun id(w: String) = when (w) { "a", "b" -> vm.ENVOY + w; e.MATE -> g.mate; else -> w }
    val scene = remember(g.scene) { g.scene.map { it.copy(who = id(it.who)) } }
    TalkFilm(vm, scene, listOf(id("a"), id("b")), 3, if ((g.grade ?: 0) > 0) e.article(g, 0) + "." else "", Room.COUNCIL to "velthar", tr("Am runden Tisch", "At the table"), Weather.CLEAR, e.gradeName(g.grade ?: 0) to e.fill(g, e.quarrel(g).title), "${g.a.town} · ${g.b.town}", 0.35f, { parleySeat(it.removePrefix(vm.ENVOY)) }, close) }
/** People talking, as a film: [first] are shown in any case, then whoever speaks, [most] in all. [after] is read by the narrator. */
@Composable
private fun TalkFilm(vm: AppViewModel, scene: List<TalkLine>, first: List<String>, most: Int, after: String, room: Pair<Room, String>, where: String, weather: Weather, title: Pair<String, String>, about: String, hour: Float = 1f, seat: (String) -> String = { NEAR }, close: () -> Unit) {
    BackHandler(onBack = close); val mine = vm.myName; val me = "me"
    val cast = remember(scene) { (first + scene.map { it.who }).distinct().filter { it != me }.mapNotNull { id -> vm.wolfFace(id)?.let { id to it } }.toMap() }
    val (lines, does) = remember(scene) { val said = scene.filter { it.who == me || it.who in cast }; fun of(m: ChatMessage) = cast[said[m.time.toInt()].who]
        val l = Film.talk(said.mapIndexed { i, x -> ChatMessage(if (x.who == me) "user" else "assistant", x.text, time = i.toLong()) }, { m -> of(m)?.let { RadioPlay.Role(it.name, app.velthar.ai.NaturalVoice.voiceFor(it), who = it) } ?: RadioPlay.Role(mine, vm.playerCharacter?.let(app.velthar.ai.NaturalVoice::voiceFor), who = vm.playerCharacter) }) { m -> of(m)?.let(::shortName) ?: mine }
        (l.map { it.first } + app.velthar.game.Eyes.sentences(after).map { RadioPlay.Line(it, null, "") }) to java.util.IdentityHashMap(l.associate { it.first to it.second }) }
    val there = remember(scene) { (first + scene.map { it.who }).distinct().filter { it in cast }.take(most) }
    val figures = remember(scene) { listOf(Figure(me, mine, "", Figure.Kind.ME, character = vm.playerCharacter)) + there.map { Figure(it, shortName(cast.getValue(it)), seat(it), Figure.Kind.COMPANION, character = cast.getValue(it)) } }
    val reel = remember(scene) { Reel(Film.of(lines, there.map { cast.getValue(it).name } + mine, 3.4f, { does[it] }), there.associateBy { cast.getValue(it).name } + (mine to me)).also { r -> filmAt?.let { n -> repeat(n) { r.next() } } } }
    Stage(vm, reel, lines, after, figures, room, Math.floorMod(where.hashCode(), 10_000), where, hour, weather, title, about, null, close, close)
}
/** Where a meeting played: null when the two of you only wrote to each other. */
internal fun talkPlace(c: Character, m: ChatMessage): Pair<Room, String>? = (m.place?.place?.ifBlank { null }?.let(::roomFor) ?: m.place?.let { meetingPlace(c) })?.let { walkAs(it, app.velthar.game.Life.mapOf(c).id) }

/** The same for a film somebody asks for: what you only wrote to each other plays where they are now, or at the fire. */
internal fun filmSet(c: Character, m: ChatMessage): Pair<Room, String> = talkPlace(c, m) ?: walkAs(meetingPlace(c), app.velthar.game.Life.mapOf(c).id) ?: (Room.TAVERN to "velthar")

/** Where a page of an adventure with friends plays: what it says itself, else where they were last. */
internal fun filmPlace(r: app.velthar.ai.Multiplayer.Room, msgs: List<app.velthar.ai.Multiplayer.Msg>, m: app.velthar.ai.Multiplayer.Msg) = placeOf(r.premise, msgs.filter { it.seq <= m.seq })

/** The film itself: the place, the people, the words, and the voices if one wants them. */
@Composable
private fun Stage(vm: AppViewModel, reel: Reel, lines: List<RadioPlay.Line>, text: String, figures: List<Figure>, room: Pair<Room, String>, seed: Int, where: String, hour: Float?, weather: Weather, title: Pair<String, String>, about: String, voice: MutableState<Boolean>?, leave: () -> Unit, close: () -> Unit, dream: Boolean = false) {
    LaunchedEffect(reel.over) { if (reel.over) close() }
    val view = androidx.compose.ui.platform.LocalView.current; DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false; Speech.stop() } }
    val own = remember { mutableStateOf(vm.data.settings.autoRead) }; var aloud by (voice ?: own)
    // Read aloud, a shot lasts as long as its words; when no voice comes, the film goes on by itself.
    LaunchedEffect(reel.run, reel.paused, aloud) { val shot = reel.shot; reel.held = false; if (reel.paused) Speech.stop(); if (!aloud || reel.paused || shot.text.isEmpty()) return@LaunchedEffect
        reel.held = true; Speech.stop(); vm.listen(listOf(RadioPlay.Line(shot.text, lines.firstOrNull { it.role?.name == shot.who && shot.who != null }?.role, text)))
        try { kotlinx.coroutines.withTimeoutOrNull(6_000) { snapshotFlowOf { Speech.speaking } }; kotlinx.coroutines.withTimeoutOrNull(30_000) { snapshotFlowOf { !Speech.speaking } } } finally { reel.held = false } }
    Box(Modifier.fillMaxSize().background(Color.Black)
        .pointerInput(reel) { detectTapGestures(onLongPress = { reel.paused = !reel.paused }) { o -> if (reel.paused) reel.paused = false else if (o.x < size.width * 0.3f) reel.back() else reel.next() } }
        .semantics { onClick(tr("Weiter", "Continue")) { reel.next(); true } }) {
        RoomStreet(room.first, seed, room.second, figures, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, {}, {}, {}, place = where, hour = hour, sky = skyOf(weather), film = reel)
        if (dream) DreamVeil()
        FilmFrame(reel, title, about, { name -> name.callName() }, aloud, { aloud = !aloud; if (!aloud) Speech.stop() }, leave)
    }
}
private suspend fun snapshotFlowOf(ok: () -> Boolean) { snapshotFlow(ok).first { it } }

/** What lies over the picture: two black bars, the title at the start, the words below, and the way out. */
@Composable
internal fun BoxScope.FilmFrame(reel: Reel, title: Pair<String, String>, about: String, short: (String) -> String, aloud: Boolean, sound: () -> Unit, close: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val shot = reel.shot; val low = sideways(); val bar = if (low) 34.dp else 74.dp
    Box(Modifier.fillMaxWidth().height(bar).background(Color.Black)); Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bar).background(Color.Black))
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = bar).height(if (low) 110.dp else 190.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))))
    if (reel.dark > 0f) Canvas(Modifier.fillMaxSize()) { drawRect(Color.Black, alpha = reel.dark) }
    if (reel.at == 0) Box(Modifier.fillMaxSize().padding(vertical = bar).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.36f), Color.Black.copy(alpha = 0.26f), Color.Transparent), endY = Float.POSITIVE_INFINITY)))
    if (reel.at == 0) Column(Modifier.align(androidx.compose.ui.BiasAlignment(0f, if (low) -0.35f else -0.55f)).padding(horizontal = Gap.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        val shade = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.8f), blurRadius = 18f)
        if (title.first.isNotBlank()) Text(title.first, style = MaterialTheme.typography.titleMedium.copy(shadow = shade), color = Color(0xFFF2B863), textAlign = TextAlign.Center)
        Text(title.second, Modifier.padding(top = Gap.xs), style = MaterialTheme.typography.headlineLarge.copy(shadow = shade), color = OnImage, textAlign = TextAlign.Center)
        if (about.isNotBlank()) Text(about, Modifier.padding(top = Gap.s), style = MaterialTheme.typography.bodyMedium.copy(shadow = shade), color = OnImage, textAlign = TextAlign.Center) }
    AnimatedContent(shot, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = Gap.l).padding(bottom = bar + Gap.m), transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "words") { now ->
        Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
            if (now.who != null) Text(short(now.who), style = MaterialTheme.typography.labelLarge, color = Color(0xFFF2B863))
            if (now.text.isNotEmpty()) Text(if (now.who != null) now.text.trim('»', '«', '"', '„', '“', '”') else now.text, style = MaterialTheme.typography.titleMedium.copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 8f)), fontStyle = if (now.who == null) FontStyle.Italic else null, color = OnImage, textAlign = TextAlign.Center) } }
    Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = Gap.s), verticalAlignment = Alignment.CenterVertically) {
        IconButton(sound) { Icon(if (aloud) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, if (aloud) tr("Stimmen aus", "Voices off") else tr("Mit Stimmen", "With voices"), tint = if (aloud) Color(0xFFF2B863) else OnImage) }
        IconButton({ reel.paused = !reel.paused }) { Icon(if (reel.paused) Icons.Default.PlayArrow else Icons.Default.Pause, if (reel.paused) tr("Weiterspielen", "Play on") else tr("Anhalten", "Pause"), tint = OnImage) }
        Spacer(Modifier.weight(1f)); TextButton(close) { Text(tr("Überspringen", "Skip"), color = OnImage) } }
    // While the camera leaves there is time to want it once more.
    if (reel.shot.cut == Film.Cut.LEAVE && reel.shot.seconds > 2f) FilledTonalButton({ reel.again() }, Modifier.align(Alignment.BottomCenter).padding(bottom = bar + Gap.m)) { Icon(Icons.Default.Replay, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Noch einmal", "Once more")) }
    // How far the film is.
    Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp)) { drawRect(cs.primary, size = size.copy(width = size.width * (reel.at + 1f) / reel.shots.size)) }
}
