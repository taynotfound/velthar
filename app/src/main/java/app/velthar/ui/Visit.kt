package app.velthar.ui

import app.velthar.data.callName
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.ui.street.RoomTown
import app.velthar.Screen
import app.velthar.data.tr
import app.velthar.ui.street.Skin
import app.velthar.game.Build
import app.velthar.game.Cities
import app.velthar.game.Destination
import app.velthar.game.Errands
import app.velthar.game.Known
import app.velthar.data.Kind
import app.velthar.data.kindOf
import app.velthar.game.Life
import app.velthar.game.Local
import app.velthar.game.Morality
import app.velthar.game.Stay
import app.velthar.game.Travel
import kotlinx.coroutines.delay

/*
 * Visiting (CONCEPT.md 4d): the map in the town hall, and the villages and cities it leads to. They are painted
 * with the same models, rooms and light as your own town; walking around costs nothing, only a scene does.
 */

/** The model of a place in a village or city. */
private fun modelOf(d: Destination, site: String): Look = when {
    site.startsWith("home:") -> if (Math.floorMod(site.hashCode(), 3) == 0) Look.STONE else Look.COTTAGE
    else -> d.plan.places.firstOrNull { it.id == site }?.let { lookOf(it.copy(id = d.kind(site))) } ?: Look.COTTAGE
}
internal fun roomAt(d: Destination, site: String): Room = roomOf(d.kind(site), modelOf(d, site))

internal fun visitSites(d: Destination, stays: List<Stay>, feast: Boolean = false): List<Site> {
    val busy = stays.filter { !it.asleep }.map { it.site }.toSet()
    val taken = d.homes.map { it.x to it.y }.toSet()
    val city = d.villageId == null
    val filler = Build.freeSpots(d.plan).filter { it !in taken && (!city || it.second < d.plan.byId("gate").y - 0.085f && it.second > 0.13f) }.mapIndexed { i, (x, y) ->
        val seed = Math.floorMod((d.id + i).hashCode() / 3, 9973); val rim = maxOf(kotlin.math.abs(x - 0.5f), kotlin.math.abs(y - 0.5f)) > 0.36f
        // Nobody lives there for you, but a village has more roofs than names. Farmland lies at the rim, houses inside.
        val look = when {
            d.id == "neonia" -> if (seed % 5 == 0) Look.STONE else Look.BLOCK
            city -> if (seed % 3 == 0) Look.COTTAGE else Look.STONE
            rim && seed % 3 != 0 -> Look.FIELD
            rim && seed % 2 == 0 -> Look.WINDMILL
            else -> if (seed % 4 == 0) Look.HUT else Look.COTTAGE
        }
        Site("extra$i", x, y, look, "", seed, scale = if (look == Look.BLOCK) 0.95f + seed % 3 * 0.12f else 0.8f, lit = seed % 3 != 0)
    }.let { all -> val mills = all.filter { it.look == Look.WINDMILL }.drop(1).toSet(); all.filter { it !in mills } }
    return filler + d.plan.places.map { Site(it.id, it.x, it.y, modelOf(d, it.id), it.name, seed = (d.id + it.id).hashCode(), feast = feast && it.id == d.square) } +
        d.homes.map { Site(it.id, it.x, it.y, modelOf(d, it.id), it.name, sign = it.name.removePrefix("Haus ").removeSuffix(" house"), scale = 0.85f, lit = it.id in busy) }
}

/** The cities of other worlds have walls, with the gate in the south; a village lies open. */
internal fun wallsOf(d: Destination): androidx.compose.ui.geometry.Rect? =
    if (d.villageId != null) null else androidx.compose.ui.geometry.Rect(0.035f, 0.075f, 0.965f, d.plan.byId("gate").y)

/** The house or square a visit's scene plays in, by the name the story gives it; null when the narrator went somewhere else. */
internal fun siteNamed(d: Destination, location: String): String? = location.removePrefix("${d.name} · ").trim().let { n -> d.plan.places.firstOrNull { it.name.equals(n, true) }?.id ?: d.homes.firstOrNull { it.name.equals(n, true) }?.id }
/** Whoever stands about in a story here has the body you know from the street. */
internal fun List<Figure>.asKnownIn(d: Destination?): List<Figure> { val all = d?.staysAt(System.currentTimeMillis())?.associateBy { it.who.name } ?: return this
    return map { f -> val s = all[f.id.removePrefix("npc:")].takeIf { f.kind == Figure.Kind.FOLK } ?: return@map f; f.copy(body = s.who.id, face = s.who.face, about = s.who.job + ", " + s.doing) } }

private fun figure(s: Stay, says: String? = null, badge: String? = null) = Figure(s.who.id, s.who.name.callName(), s.site, Figure.Kind.FOLK, face = s.who.face, about = s.who.job + ", " + s.doing, says = says, badge = badge)

/** Whoever travels with you, and for a while after arriving what they think of the place. */
@Composable
private fun partnerFigure(vm: AppViewModel, d: Destination, site: String?, place: String): Figure? = besideYou(vm, d.id, site, place) { vm.arriveTogether(d, site) }
/** The same anywhere: [id] and [site] say where, [arrive] tells them that you two are there. */
@Composable
internal fun besideYou(vm: AppViewModel, id: String, site: String?, place: String = WITH_ME, arrive: () -> Unit): Figure? {
    val c = vm.partner
    LaunchedEffect(c?.id, id, site) { arrive() }
    val said = c?.let { vm.remarkAt(id, site) }
    var fresh by remember(said) { mutableStateOf(true) }
    LaunchedEffect(said) { if (said != null) { delay(14_000); fresh = false } }
    return c?.let { Figure(it.id, shortName(it), place, Figure.Kind.COMPANION, character = it, face = it.emoji, says = said.takeIf { fresh }, pet = it.kindOf == Kind.PET, about = tr("ist mit dir unterwegs", "is out with you")) }
}

/** Your companion on the road: talk to them, or go on alone. */
@Composable
internal fun PartnerSheet(vm: AppViewModel, said: String?, close: () -> Unit, go: (Screen) -> Unit, here: (() -> Unit)? = null) = ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    val c = vm.partner
    if (c != null) Column(Modifier.fillMaxWidth().padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) { CharacterAvatar(c, 60.dp); Spacer(Modifier.width(Gap.m))
            Column { Text(c.name, style = MaterialTheme.typography.headlineSmall); Text(tr("ist mit dir unterwegs", "is out with you"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        if (said != null) Text(tr("„$said“", "“$said”"), style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
        Button({ close(); if (here != null && vm.streetView) here() else go(Screen.Chat(c.id)) }, Modifier.fillMaxWidth().padding(top = Gap.s).heightIn(min = 52.dp)) { Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Mit ${shortName(c)} reden", "Talk to ${shortName(c)}")) }
        OutlinedButton({ close(); vm.travelWith("") }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("Allein weitergehen", "Go on alone")) }
    }
}

/** A sign over the heads that matter: where the errand leads, and who would like a hand. */
private fun signOf(vm: AppViewModel, d: Destination, s: Stay, known: Set<String> = emptySet()): String? { val e = vm.profile.errand
    return if (s.who.id in known && !(e?.place == d.id && Errands.next(e, vm.profile)?.first == s.who.id)) "💬" else if (e != null) "❗".takeIf { e.place == d.id && Errands.next(e, vm.profile)?.first == s.who.id || e.kind == app.velthar.data.Errand.FETCH && e.place == d.id && e.item !in vm.profile.bag && e.item in s.who.wares }
        else "🤝".takeIf { s.who.needs && !s.asleep && vm.errandsLeft > 0 && !vm.helpedThisWeek(s.who.id) } }

/** In the town hall: every place you can travel to. [toTown] opens one of the own towns. */
@Composable
internal fun TravelBoard(vm: AppViewModel, mapId: String, go: (Screen) -> Unit, toTown: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val p = vm.profile
    if (vm.lifeMates.isNotEmpty()) {
        SectionTitle(tr("Wer kommt mit?", "Who is coming along?"))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            item { FilterChip(vm.partner == null, { vm.travelWith("") }, { Text(tr("Allein", "Alone")) }, Modifier.heightIn(min = 48.dp)) }
            items(vm.lifeMates, key = { it.id }) { c -> FilterChip(p.partner == c.id, { vm.travelWith(c.id) }, { Text(shortName(c)) }, Modifier.heightIn(min = 48.dp), leadingIcon = { CharacterAvatar(c, 28.dp) }) }
        }
        Text(vm.partner?.let { tr("${shortName(it)} läuft neben dir her und ist bei Gesprächen und Szenen dabei.", "${shortName(it)} walks beside you and takes part in conversations and scenes.") }
            ?: tr("Nimm jemanden mit: Zu zweit gibt es mehr zu erzählen.", "Take someone along: two have more to tell."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
    Surface(onClick = { go(Screen.Embassy) }, modifier = Modifier.fillMaxWidth().padding(top = Gap.s), shape = MaterialTheme.shapes.large, color = cs.primaryContainer) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) { Text("📜", fontSize = 30.sp); Column(Modifier.padding(start = Gap.m)) {
        Text(if (p.parley?.grade == null && p.parley != null) tr("Die Gesandtschaft wartet", "The embassy awaits you") else tr("Post für dich: Zwei Orte streiten", "Post for you: two places have fallen out"), style = MaterialTheme.typography.titleMedium, color = cs.onPrimaryContainer); Text(tr("Vermittle zwischen ihnen. Der Vertrag bleibt.", "Go between them. The treaty stays."), style = MaterialTheme.typography.bodyMedium, color = cs.onPrimaryContainer) } } }
    SectionTitle(tr("Dörfer", "Villages"))
    if (p.villages.isEmpty()) Text(tr("Auf der Karte ist hier noch alles weiß. Schick einen Kundschafter los, er findet ein Dorf mit Familien, Händlern und Geheimnissen.",
        "This part of the map is still blank. Send out a scout to find a village with families, merchants and secrets."), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
    p.villages.asReversed().forEach { v ->
        val d = app.velthar.game.VillageTown.of(v)
        Journey(v.name, soon(d) + app.velthar.game.Embassies.board(d.id, p.treaties) + tr("${v.population} Einwohner · ${Morality.valueOf(v.morality).label}", "${v.population} residents · ${Morality.valueOf(v.morality).label}"), Look.COTTAGE, v.id.hashCode(), v.id) { go(Screen.Visit(v.id)) }
    }
    Text(tr("Kundschafter aussenden. Was für ein Dorf soll er suchen?", "Send out a scout. What kind of village should they look for?"), Modifier.padding(top = Gap.s), style = MaterialTheme.typography.labelLarge, color = cs.primary)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
        Morality.entries.forEach { m ->
            FilledTonalButton({ go(Screen.Visit(vm.generateVillage(m))) }, Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                FitText(m.label, MaterialTheme.typography.labelMedium)
            }
        }
    }
    SectionTitle(tr("Städte anderer Welten", "Cities of other worlds"))
    Cities.ids(p.filters.fsk).mapNotNull { Cities.of(it) }.forEach { d ->
        Journey(d.name, soon(d) + app.velthar.game.Embassies.board(d.id, p.treaties) + d.about, modelOf(d, d.plan.places.first().id), d.id.hashCode(), d.id) { go(Screen.Visit(d.id)) }
    }
    SectionTitle(tr("Deine anderen Städte", "Your other towns"))
    Life.MAPS.filter { it.id != mapId }.forEach { m ->
        val n = vm.lifeMates.count { Life.mapOf(it).id == m.id }
        Journey(m.name, if (n == 0) tr("Hier wohnt noch niemand.", "Nobody lives here yet.") else if (n == 1) tr("1 Begleiter lebt hier.", "1 companion lives here.") else tr("$n Begleiter leben hier.", "$n companions live here."),
            lookOf(m.home), m.id.hashCode(), m.id) { toTown(m.id) }
    }
}

@Composable
private fun Journey(name: String, about: String, look: Look, seed: Int, world: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) {
            Model(look, Modifier.size(56.dp), seed, world)
            Spacer(Modifier.width(Gap.m))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(about, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
        }
    }
}

/** For the travel board: what is celebrated there today or tomorrow. */
private fun soon(d: Destination): String { val day = app.velthar.game.Feast.day(System.currentTimeMillis())
    return d.feastOn(day)?.let { tr("${it.emoji} Heute: ${it.title}\n", "${it.emoji} Today: ${it.title}\n") } ?: d.feastOn(day.plusDays(1))?.let { tr("${it.emoji} Morgen: ${it.title}\n", "${it.emoji} Tomorrow: ${it.title}\n") } ?: "" }

/** Music that belongs to a feast, as long as you are there. */
@Composable
internal fun FeastTune(vm: AppViewModel, on: Boolean) { if (on) DisposableEffect(vm.data.settings.music) { vm.scoreScene("menu", app.velthar.ai.Mood.TAVERN); onDispose { vm.scoreScene("menu", vm.menuMood()) } } }

@Composable
internal fun FeastBar(f: app.velthar.game.Feast, modifier: Modifier, onClick: () -> Unit) = Surface(onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = 48.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
    Row(Modifier.padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) {
        Text(f.emoji, style = MaterialTheme.typography.titleLarge); Spacer(Modifier.width(Gap.s))
        Text(tr("Heute ist hier ${f.title}!", "It's the ${f.title} here today!"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Text(tr("Mitfeiern", "Join in"), style = MaterialTheme.typography.labelLarge); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) } }

/** What is celebrated, what people whisper, and the way into the adventure. */
@Composable
internal fun FeastTold(f: app.velthar.game.Feast, play: () -> Unit) {
    Text(f.emoji + " " + f.title, style = MaterialTheme.typography.titleLargeEmphasized, color = MaterialTheme.colorScheme.primary); Text(f.about, style = MaterialTheme.typography.bodyLarge)
    Text(tr("Man erzählt sich: ${f.rumor}.", "Word is: ${f.rumor}."), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
    Button(play, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Default.AutoStories, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Der Sache nachgehen", "Look into it")) }
}

/** A deleted village (or a link from an older version) leads back instead of to an empty screen. */
@Composable
private fun rememberDestination(vm: AppViewModel, id: String, back: () -> Unit): Destination? {
    val villages = vm.profile.villages
    val d = remember(id, villages, app.velthar.data.Lang.en) { Travel.find(id, villages) }
    if (d == null) LaunchedEffect(id) { back() }
    return d
}

/** A village or city from above: walk around by dragging, tap a building to go in, tap someone to meet them. */
@Composable
fun VisitScreen(vm: AppViewModel, id: String, back: () -> Unit, go: (Screen) -> Unit) {
    val d = rememberDestination(vm, id, back) ?: return
    val cs = MaterialTheme.colorScheme
    val now = rememberNow()
    val stays = remember(d, now) { d.staysAt(now) }
    val feast = d.feast(now)
    val sites = remember(d, stays) { visitSites(d, stays, feast != null) }
    val roads = remember(d) { roadsOf(d.plan) }
    val counts = remember(stays) { stays.groupingBy { it.site }.eachCount() }
    val story = vm.visitOf(d); val known = remember(story?.messages?.size, d) { Known.people(story, d.staysAt(now).map { it.who }) }
    // A market with fifty people would hide itself: the first few stand outside, the rest are met inside. Sleepers stay in bed.
    val shown = remember(stays, vm.profile.errand, known) { stays.filter { !it.asleep }.sortedBy { when (signOf(vm, d, it, known)) { "❗" -> 0; "💬" -> 1; else -> 2 } }.groupBy { it.site }.flatMap { (site, all) -> all.take(if (site.startsWith("home:")) 1 else if (feast != null && site == d.square) 9 else if (modelOf(d, site).wide) 4 else 2) } }
    var meet by remember { mutableStateOf<String?>(null) }; val talk = rememberTalk()
    var jump by remember { mutableStateOf<Offset?>(null) }
    var turn by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(4_500); turn++ } }
    val walker = vm.walker(d.id)
    val signs = shown.associate { it.who.id to signOf(vm, d, it, known) }.let { all -> val first = shown.filter { all[it.who.id] == "🤝" }.distinctBy { it.site }.map { it.who.id }.toSet(); all.filter { (id, sign) -> sign != "🤝" || id in first } }   // one per place, or the whole town would be waving
    val figures = shown.mapIndexed { i, s -> figure(s, s.doing.takeIf { i == turn * 5 % shown.size }, signs[s.who.id]) } + Figure("me", vm.myName, "", Figure.Kind.ME, character = vm.playerCharacter, about = tr("das bist du", "that's you")) + listOfNotNull(partnerFigure(vm, d, null, WITH_ME))
    val running = vm.visitOf(d)
    LaunchedEffect(d.id) { vm.keepMemory("visit:${d.id}", "🗺️", tr("Ich war in ${d.name}!", "I was in ${d.name}!"), app.velthar.stickers.Mood.COOL) }
    FeastTune(vm, feast != null)
    val street = vm.streetView
    Box(Modifier.fillMaxSize()) {
        key(d.id) {
            val gate = d.plan.byId("gate")
            val onSite = { it: Site -> go(Screen.VisitInside(d.id, it.id)) }; val onFigure = { it: Figure -> if (it.id == talk.id) talk.to(it) else if (it.kind != Figure.Kind.ME) { talk.end(); meet = it.id } }
            if (street) app.velthar.ui.street.StreetScreen(sites, roads, figures.talking(vm, talk), d.look, walker, wallsOf(d), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, onSite, d.name, onFigure)
            else PanZoom(DpSize(Build.W.dp, Build.H.dp), vm.visitCam(d.id), Offset(gate.x, gate.y), Modifier.fillMaxSize(), jump, top = 110.dp, bottom = 130.dp, walker = walker) {
                TownScene(sites, roads, figures, Modifier.fillMaxSize(), d.id, meet, framed = false, scale = 1.3f, walker = walker, greet = true, walls = wallsOf(d),

                    onSite = onSite, onFigure = onFigure)
            }
        }
        if (street && talk.id != null) TalkOver(vm, talk, d.name, "") { go(Screen.Chat(it)) }
        else Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to cs.surface.copy(alpha = 0.97f), 0.62f to cs.surface.copy(alpha = 0.9f), 1f to Color.Transparent)).padding(bottom = if (vm.profile.errand?.place == d.id) Gap.l else Gap.xxl)) {
        Row(Modifier.fillMaxWidth().padding(start = Gap.xs, end = Gap.page, top = Gap.s), verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück", "Back")) }
            Column(Modifier.weight(1f)) {
                Text(d.name, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Life.clock(now) + " · " + d.about, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = if (street) 1 else 2, overflow = TextOverflow.Ellipsis)
            }
            ViewSwitch(vm)
        }
        if (feast != null) FeastBar(feast, Modifier.padding(horizontal = Gap.page).padding(top = Gap.xs)) { go(Screen.VisitInside(d.id, d.square!!)) }
        ErrandBar(vm, d, now, Modifier.padding(horizontal = Gap.page).padding(top = Gap.xs)) { site -> if (street) go(Screen.VisitInside(d.id, site)) else (d.plan.places.firstOrNull { it.id == site }?.let { it.x to it.y } ?: d.homes.firstOrNull { it.id == site }?.let { it.x to it.y })?.let { (x, y) -> jump = Offset(x, y) } }
        // In the streets the way back into the running adventure hangs up here; on the map it lies above the places.
        if (street && running != null) FilledTonalButton({ go(Screen.Play(running.id)) }, Modifier.padding(start = Gap.page, end = Gap.page, top = Gap.xs).heightIn(min = 48.dp)) {
            Icon(Icons.Default.AutoStories, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
            Text(Known.open(running).firstOrNull() ?: tr("Deine Szene hier weiterspielen", "Continue your scene here"), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        }
        // Whoever or whatever you stand next to: one button to go in or say hello.
        val near by remember(sites, stays) { derivedStateOf { walker.at?.takeIf { !walker.moving || walker.stick != Offset.Zero }?.let { at ->
            sites.filter { it.name.isNotBlank() }.map { it to Walker.dist(at, Offset(it.x * Build.W, it.y * Build.H + 22f)) }.minByOrNull { it.second }?.takeIf { it.second < 85f }?.first } } }
        if (!street) WalkStick(walker, Modifier.align(Alignment.BottomEnd).padding(end = Gap.page, bottom = if (running != null) 150.dp else 92.dp))
        if (!street) near?.let { n -> Button({ go(Screen.VisitInside(d.id, n.id)) }, Modifier.align(Alignment.BottomStart).padding(start = Gap.page, bottom = if (running != null) 150.dp else 92.dp).widthIn(max = 220.dp).heightIn(min = 52.dp)) {
            Icon(Icons.AutoMirrored.Filled.Login, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(n.name, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
        if (!street) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, cs.surface.copy(alpha = 0.9f)))).padding(top = Gap.xxl, bottom = Gap.s),
            verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            if (running != null) FilledTonalButton({ go(Screen.Play(running.id)) }, Modifier.padding(horizontal = Gap.page).heightIn(min = 48.dp)) {
                Icon(Icons.Default.AutoStories, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Column(Modifier.weight(1f, fill = false)) { Text(tr("Deine Szene hier weiterspielen", "Continue your scene here"))
                    Known.open(running).firstOrNull()?.let { Text(tr("Offen: ", "Open: ") + it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
            }
            // The same places as a list, for everyone who'd rather not hunt on a map.
            LazyRow(contentPadding = PaddingValues(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                items(d.plan.places, key = { it.id }) { pl ->
                    AssistChip({ jump = Offset(pl.x, pl.y); go(Screen.VisitInside(d.id, pl.id)) }, { Text(pl.label + (counts[pl.id]?.let { " · $it" } ?: "")) },
                        Modifier.heightIn(min = 48.dp), colors = AssistChipDefaults.assistChipColors(containerColor = cs.surfaceContainerHigh))
                }
            }
        }
    }
    if (meet != null && meet == vm.partner?.id) PartnerSheet(vm, vm.remarkAt(d.id, null), { meet = null }, go) { figures.firstOrNull { it.place == WITH_ME }?.let(talk::to) }
    stays.firstOrNull { it.who.id == meet }?.let { s -> MeetSheet(vm, d, s, { meet = null }, { id -> meet = null; go(Screen.Chat(id)) }) { help -> meet = null; val id = vm.playVisit(d, s.site, s.who, help); if (vm.streetView) vm.stepInto = id; go(Screen.Play(id)) } }
}

/** Inside a building of a village or city: who is there, what there is to find out, and the way into a scene. */
@Composable
fun VisitInsideScreen(vm: AppViewModel, id: String, site: String, back: () -> Unit, go: (Screen) -> Unit) {
    val d = rememberDestination(vm, id, back) ?: return
    val cs = MaterialTheme.colorScheme
    val now = rememberNow()
    val story = vm.visitOf(d); val known = remember(story?.messages?.size, d) { Known.people(story, d.staysAt(now).map { it.who }) }
    val here = remember(d, now, site, vm.profile.errand, known) { d.staysAt(now).filter { it.site == site }.sortedBy { when (signOf(vm, d, it, known)) { "❗" -> 0; "💬" -> 1; else -> 2 } } }
    val look = remember(d, site) { modelOf(d, site) }
    var meet by remember { mutableStateOf<String?>(null) }; val talk = rememberTalk()
    // Who walks through the place goes on walking: the scene opens from within, not as a page.
    val play = { id: String -> if (vm.streetView) vm.stepInto = id; go(Screen.Play(id)) }
    var all by remember(site) { mutableStateOf(false) }
    var turn by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(4_500); turn++ } }
    val feast = d.feast(now).takeIf { site == d.square }; FeastTune(vm, feast != null)
    if (feast != null) LaunchedEffect(d.id, feast) { vm.keepMemory("feast:${d.id}:$feast", feast.emoji, feast.title + " · " + d.name, app.velthar.stickers.Mood.COOL) }
    val front = here.take(if (feast != null) 12 else 6)
    val figures = front.mapIndexed { i, s -> figure(s, s.doing.takeIf { turn % (front.size + 1) == i }, signOf(vm, d, s, known).takeIf { it != "🤝" || s === front.firstOrNull { f -> signOf(vm, d, f) == "🤝" } }) } + Figure("me", vm.myName, site, Figure.Kind.ME, character = vm.playerCharacter) + listOfNotNull(partnerFigure(vm, d, site, if (vm.streetView) WITH_ME else site))
    val rest: @Composable () -> Unit = {
        if (feast != null) {
            FeastTold(feast) { play(vm.playVisit(d, site, feast = feast)) }
        }
        (d.notesAt(site) + app.velthar.game.Embassies.notes(d, site, vm.profile.treaties)).forEach { n ->
            Column(Modifier.padding(top = Gap.xs)) {
                Text(n.title, style = MaterialTheme.typography.labelLarge, color = cs.primary)
                Text(n.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Button({ play(vm.playVisit(d, site)) }, Modifier.fillMaxWidth().padding(top = Gap.xs).heightIn(min = 52.dp)) {
            Icon(Icons.Default.AutoStories, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Hier eine Szene spielen", "Play a scene here"))
        }
        if (d.villageId != null && site == "townhall") NoticeRow(Icons.Default.MenuBook, tr("Das Einwohnerregister", "The residents' register"),
            tr("Alle Leute, Aufträge und Gerüchte zum Nachlesen. Vorsicht: Es kennt auch Geheimnisse.", "Everyone, every job and rumour to look up. Careful: it knows secrets too."), cs.secondary) { go(Screen.VillageDetail(d.villageId)) }
        if (here.isNotEmpty()) SectionTitle(tr("Wer ist hier?", "Who is here?"))
        (if (all) here else here.take(12)).forEach { s -> Person(s, signOf(vm, d, s, known)) { meet = s.who.id } }
        if (!all && here.size > 12) TextButton({ all = true }, Modifier.heightIn(min = 48.dp)) { Text(tr("${here.size - 12} weitere zeigen", "Show ${here.size - 12} more")) }
    }
    var sheet by remember { mutableStateOf(false) }
    val room = roomAt(d, site)
    if (vm.streetView) Box { RoomPage(vm, d.nameOf(site) ?: d.name, d.name, back, room, (d.id + site).hashCode(), d.look, figures,
        remember(d.villageId, site, app.velthar.data.Lang.en) { if (d.villageId != null && site == "townhall") mapOf(RoomTown.BOOKS to tr("Einwohnerregister", "Residents' register")) else emptyMap() },
        sheet, { sheet = it }, onThing = { d.villageId?.let { v -> go(Screen.VillageDetail(v)) } }, onFigure = { if (it.id == talk.id) talk.to(it) else { talk.end(); meet = it.id } }, feast = feast != null, talk = talk, go = go, more = rest)
        if (talk.id == null) ErrandBar(vm, d, now, Modifier.padding(horizontal = Gap.page).padding(top = 84.dp)) { if (it != site) back() } }
    else Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = Gap.xs, end = Gap.page, top = Gap.s), verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück nach ${d.name}", "Back to ${d.name}")) }
            Column(Modifier.weight(1f)) {
                Text(d.nameOf(site) ?: d.name, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(d.name + " · " + when (here.size) { 0 -> tr("gerade ist niemand hier", "nobody is here right now"); 1 -> tr("eine Person ist hier", "one person is here"); else -> tr("${here.size} sind hier", "${here.size} are here") },
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Model(look, Modifier.size(56.dp), (d.id + site).hashCode(), d.id)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            ErrandBar(vm, d, now) { if (it != site) back() }
            RoomScene(roomAt(d, site), figures, Modifier.fillMaxWidth().aspectRatio(1.45f),
                seed = Math.floorMod((d.id + site).hashCode(), 10_000), world = d.id, walk = true) { meet = it.id }
            rest()
            Spacer(Modifier.height(Gap.xl))
        }
    }
    if (meet != null && meet == vm.partner?.id) PartnerSheet(vm, vm.remarkAt(d.id, site), { meet = null }, go) { figures.firstOrNull { it.place == WITH_ME }?.let(talk::to) }
    here.firstOrNull { it.who.id == meet }?.let { s -> MeetSheet(vm, d, s, { meet = null }, { id -> meet = null; go(Screen.Chat(id)) }) { help -> meet = null; play(vm.playVisit(d, site, s.who, help)) } }
}

@Composable
private fun Face(who: Local, size: androidx.compose.ui.unit.Dp) = Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
    Text(who.face, style = if (size > 50.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge)
}

@Composable
private fun Person(s: Stay, sign: String?, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).heightIn(min = 56.dp).padding(vertical = Gap.xs), verticalAlignment = Alignment.CenterVertically) {
        Face(s.who, 44.dp)
        Spacer(Modifier.width(Gap.m))
        Column(Modifier.weight(1f)) {
            Text(s.who.name + (sign?.let { " $it" } ?: ""), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOf(s.who.job, s.doing).distinct().joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
    }
}

/** Someone up close: their first words, what one hears about them, what they sell. */
@Composable
private fun MeetSheet(vm: AppViewModel, d: Destination, s: Stay, onClose: () -> Unit, onWrite: (String) -> Unit, onTalk: (Boolean) -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { Meet(vm, d, s, onWrite, onTalk) }
}

@Composable
internal fun Meet(vm: AppViewModel, d: Destination, s: Stay, onWrite: (String) -> Unit = {}, onTalk: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val who = s.who
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(top = Gap.s, bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Face(who, 60.dp)
            Spacer(Modifier.width(Gap.m))
            Column {
                Text(tr(who.name, who.name.replace('„', '“').replace(Regex("“$"), "”")), style = MaterialTheme.typography.headlineSmall)
                Text(listOf(who.job, s.doing).distinct().joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
        }
        var reply by remember(who.id) { mutableStateOf<String?>(null) }   // what they say to what you just did for them
        val story = vm.visitOf(d); val last = remember(story?.messages?.size, who.id) { story?.takeIf { who.id in Known.people(it, d.staysAt(System.currentTimeMillis()).map { l -> l.who }) }?.let { Known.last(it, who) } }
        val line = reply ?: if (last != null && who.talk && !s.asleep) Known.greeting(story, who, System.currentTimeMillis() / 86_400_000L) else (if (who.talk && !s.asleep) System.currentTimeMillis().let { Known.rumour(story, who, it / 86_400_000L, it) } else null) ?: who.line
        Text(app.velthar.game.Known.inQuotes(line), style = StoryText.copy(fontSize = 19.sp, lineHeight = 28.sp), fontStyle = FontStyle.Italic, modifier = Modifier.padding(vertical = Gap.xs))
        // Talking comes first with everyone; their trouble can become a text adventure; the errand is the small thing beside it.
        if (who.talk) Button({ onTalk(false) }, Modifier.fillMaxWidth().padding(top = Gap.s).heightIn(min = 52.dp)) {
            Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (s.asleep) tr("Wecken", "Wake them") else if (last != null) tr("Weiterreden", "Go on talking") else tr("Ansprechen", "Talk to them"))
        }
        if (who.trouble.isNotEmpty() && !s.asleep) FilledTonalButton({ onTalk(true) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Icon(Icons.Default.AutoStories, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Dabei helfen: Abenteuer beginnen", "Help with it: begin an adventure"))
        }
        if (who.talk && last != null && story != null) StayInTouch(vm, story, who.name, onWrite)
        if (last != null) Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = cs.surfaceContainerHigh) { Column(Modifier.padding(Gap.m)) {
            Text(tr("Zuletzt in deiner Geschichte", "Last in your story"), style = MaterialTheme.typography.labelLarge, color = cs.primary)
            Text(last, style = MaterialTheme.typography.bodyMedium)
        } }
        who.about.forEach { (title, text) -> Column {
            Text(title, style = MaterialTheme.typography.labelLarge, color = cs.primary)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        } }
        ErrandCard(vm, d, s) { reply = it }
        if (who.wares.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Im Angebot", "For sale"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                Text(tr("Du hast ${vm.profile.coins} Münzen", "You have ${vm.profile.coins} coins"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            who.wares.distinct().forEach { ware ->
                val cost = app.velthar.game.Shop.price(ware); val mine = ware in vm.profile.bag
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).background(cs.surfaceContainerHigh, MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) { Text(itemEmoji(ware), fontSize = 20.sp) }
                    Text(ware, Modifier.weight(1f).padding(horizontal = Gap.m), style = MaterialTheme.typography.bodyLarge)
                    if (mine) Text(tr("In deiner Tasche", "In your bag"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    else FilledTonalButton({ vm.buyWare(ware, who.name) }, enabled = !s.asleep && vm.profile.coins >= cost, colors = ButtonDefaults.filledTonalButtonColors(disabledContentColor = cs.onSurfaceVariant)) { Icon(Icons.Default.Toll, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("$cost", Modifier.semantics { contentDescription = tr("Für $cost Münzen kaufen", "Buy for $cost coins") }) }
                }
            }
        }
    }
}

/** What this person would like done, or what you came to them for. */
@Composable
private fun ErrandCard(vm: AppViewModel, d: Destination, s: Stay, onReply: (String?) -> Unit) {
    val cs = MaterialTheme.colorScheme; val p = vm.profile; val e = p.errand
    val act = e?.takeIf { it.place == d.id }?.let { Errands.action(it, p, s.who.id) }
    val offer = if (e == null && act == null) remember(d, s.who.id, p.errandsDone) { vm.errandOffer(d, s.who) } else null
    if (act == null && offer == null) {
        if (vm.helpedThisWeek(s.who.id)) Text(tr("🤝 Du hast hier schon geholfen.", "🤝 You've already helped here."), style = MaterialTheme.typography.bodyMedium, color = cs.secondary)
        return
    }
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer) {
        Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            if (act != null) {
                Text(tr("❗ Dein Auftrag", "❗ Your errand"), style = MaterialTheme.typography.labelLarge)
                Button({ onReply(vm.doErrand(s.who.id)) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !s.asleep, colors = tellingButton()) { Text(if (s.asleep) tr("Schläft gerade", "Asleep right now") else act, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            } else if (offer != null) {
                Text(tr("🤝 Kleiner Auftrag", "🤝 A small errand"), style = MaterialTheme.typography.labelLarge)
                Text(tr("„${Errands.plea(offer)}“", "“${Errands.plea(offer)}”"), style = MaterialTheme.typography.bodyMedium)
                if (vm.errandsLeft <= 0) Text(tr("Für heute hast du genug geholfen. Morgen wieder.", "You've helped enough for today. Tomorrow again."), style = MaterialTheme.typography.labelMedium)
                else OutlinedButton({ vm.takeErrand(offer); onReply(tr("Wusste ich doch, dass du ein gutes Gesicht hast.", "I knew you had a kind face.")) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !s.asleep,
                    border = BorderStroke(1.dp, cs.onSecondaryContainer.copy(alpha = 0.6f)), colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.onSecondaryContainer, disabledContentColor = cs.onSecondaryContainer.copy(alpha = 0.75f))) {
                    Text(if (s.asleep) tr("Schläft gerade", "Asleep right now") else tr("Mache ich · ${offer.reward} Münzen", "I'll do it · ${offer.reward} coins")) }
            }
        }
    }
}

/** The running errand as a line under the title: what to do and where that person is right now. */
@Composable
internal fun ErrandBar(vm: AppViewModel, d: Destination, now: Long, modifier: Modifier = Modifier, onShow: (String) -> Unit) {
    val p = vm.profile; val e = p.errand?.takeIf { it.place == d.id } ?: return
    val cs = MaterialTheme.colorScheme
    val who = Errands.next(e, p)?.first
    val at = remember(d, now, e, p.inventory) { d.staysAt(now).firstOrNull { if (who != null) it.who.id == who else e.item in it.who.wares } }
    val where = at?.let { (d.nameOf(it.site) ?: d.name) + if (it.asleep) tr(" (schläft)", " (asleep)") else "" }
    var ask by remember { mutableStateOf(false) }
    Surface({ at?.let { onShow(it.site) } }, modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.secondaryContainer.copy(alpha = 0.95f), contentColor = cs.onSecondaryContainer) {
        Row(Modifier.padding(start = Gap.m), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = Gap.s)) {
                Text("❗ " + Errands.task(e, p), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (where != null) Text(tr("Jetzt hier: $where", "Right now: $where") + if (who == null && at != null) " · ${at.who.name}" else "", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton({ ask = true }) { Icon(Icons.Default.Close, tr("Auftrag abgeben", "Give up the errand")) }
        }
    }
    if (ask) AlertDialog({ ask = false }, title = { Text(tr("Auftrag abgeben?", "Give up the errand?")) }, text = { Text(tr("${e.giverName} nimmt es dir nicht übel. Du kannst später wieder fragen.", "${e.giverName} won't hold it against you. You can ask again later.")) },
        confirmButton = { TextButton({ vm.dropErrand(); ask = false }) { Text(tr("Abgeben", "Give up")) } }, dismissButton = { TextButton({ ask = false }) { Text(tr("Weitermachen", "Keep going")) } })
}

/** From above, or in the middle of it; there also how it is drawn. */
@Composable
internal fun ViewSwitch(vm: AppViewModel, modifier: Modifier = Modifier, looks: Boolean = true) {
    val on = vm.streetView; var skins by rememberSaveable { mutableStateOf(false) }
    Row(modifier) {
        if (on && looks) { FilledTonalIconButton({ skins = true }, Modifier.size(48.dp)) { Icon(Icons.Default.Palette, tr("Aussehen der Welt", "Look of the world")) }; Spacer(Modifier.width(Gap.xs)) }
        FilledTonalIconButton({ vm.updateSettings { it.copy(streetView = !on) } }, Modifier.size(48.dp)) {
            Icon(if (on) Icons.Default.Map else Icons.Default.DirectionsWalk, if (on) tr("Karte von oben", "Map from above") else tr("Selbst durch die Straßen gehen", "Walk the streets yourself"))
        }
    }
    if (skins) SkinSheet(vm) { skins = false }
}

/** The ways a world can look in third person. What costs something is bought once, with coins you earn in the game. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SkinSheet(vm: AppViewModel, close: () -> Unit) = ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { SkinList(vm) }

@Composable
internal fun SkinList(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme; val worn = Skin.of(vm.profile.skin); var ask by remember { mutableStateOf<Skin?>(null) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text(tr("Weltenskins", "World skins"), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmallEmphasized); Text(tr("${vm.profile.coins} Münzen", "${vm.profile.coins} coins"), style = MaterialTheme.typography.titleMedium) }
        Text(tr("So sehen alle Orte in der dritten Person aus. Einmal freigeschaltet, wechselst du, so oft du magst.", "This is how every place looks in third person. Once unlocked, switch as often as you like."), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        Skin.entries.chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(Gap.m)) { row.forEach { k ->
            val on = k == worn; val own = vm.ownsSkin(k)
            Surface({ if (own) vm.wearSkin(k) else ask = k }, Modifier.weight(1f), shape = MaterialTheme.shapes.large, color = if (on) cs.primaryContainer else cs.surfaceContainerHigh, border = if (on) androidx.compose.foundation.BorderStroke(2.dp, cs.primary) else null) {
                Column {
                    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(when (k) { Skin.REAL -> app.velthar.R.drawable.skin_real; Skin.TOY -> app.velthar.R.drawable.skin_toy; Skin.ANIME -> app.velthar.R.drawable.skin_anime; Skin.PIXEL -> app.velthar.R.drawable.skin_pixel }), null, Modifier.fillMaxWidth().aspectRatio(1f), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    Column(Modifier.padding(Gap.m)) {
                        Text(k.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(k.about, style = MaterialTheme.typography.bodySmall, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(if (on) tr("Ausgewählt", "Selected") else if (own) tr("Auswählen", "Select") else tr("${k.cost} Münzen", "${k.cost} coins"), Modifier.padding(top = Gap.xs), style = MaterialTheme.typography.labelLarge, color = if (on) cs.onPrimaryContainer else cs.primary)
                    }
                }
            }
        } } }
        Text(tr("Figuren und Möbel: KayKit von Kay Lousberg (CC0). Tiere und Echsenkopf: Quaternius (CC0) und Polyfork, polyfork.dev (CC BY 4.0, verändert)", "Figures and furniture: KayKit by Kay Lousberg (CC0). Animals and lizard head: Quaternius (CC0) and Polyfork, polyfork.dev (CC BY 4.0, changed)"), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
    }
    ask?.let { k -> val enough = vm.profile.coins >= k.cost
        AlertDialog({ ask = null }, title = { Text(tr("${k.title} freischalten?", "Unlock ${k.title}?")) },
            text = { Text(if (enough) tr("Kostet einmal ${k.cost} Münzen. Dir bleiben ${vm.profile.coins - k.cost}.", "Costs ${k.cost} coins, once. You keep ${vm.profile.coins - k.cost}.") else tr("Dir fehlen noch ${k.cost - vm.profile.coins} Münzen. Es gibt welche für jeden Tag in Velthar, die Tagesfragen und fürs Lernen.", "You need ${k.cost - vm.profile.coins} more coins. You earn them every day in Velthar, with the daily questions and by learning.")) },
            confirmButton = { if (enough) TextButton({ vm.wearSkin(k); ask = null }) { Text(tr("Freischalten", "Unlock")) } else TextButton({ ask = null }) { Text("OK") } },
            dismissButton = { if (enough) TextButton({ ask = null }) { Text(tr("Abbrechen", "Cancel")) } }) }
}

/** Third person behind a door: the room fills the screen; everything else the place offers opens from "Mehr". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoomPage(vm: AppViewModel, title: String, subtitle: String, back: () -> Unit, room: Room, seed: Int, world: String, figures: List<Figure>, things: Map<String, String>, sheet: Boolean, onSheet: (Boolean) -> Unit,
    onThing: (String) -> Unit, onFigure: (Figure) -> Unit, feast: Boolean = false, talk: Talk? = null, scene: String = "", go: (Screen) -> Unit = {}, more: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    // An inn plays its own tune.
    if (room == Room.TAVERN) DisposableEffect(vm.data.settings.music) { vm.scoreScene("menu", app.velthar.ai.Mood.TAVERN); onDispose { vm.scoreScene("menu", vm.menuMood()) } }
    Box(Modifier.fillMaxSize()) {
        app.velthar.ui.street.RoomStreet(room, seed, world, if (talk != null) figures.talking(vm, talk) else figures, things, Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, back, onThing, onFigure, feast, place = title)
        if (talk?.id != null) TalkOver(vm, talk, title, if (talk.place == WITH_ME) "" else scene) { go(Screen.Chat(it)) }
        else Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(cs.surface.copy(alpha = 0.92f), cs.surface.copy(alpha = 0.6f), Color.Transparent))).padding(start = Gap.xs, end = Gap.page, top = Gap.s, bottom = Gap.xl), verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Hinaus", "Outside")) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton({ onSheet(true) }, Modifier.heightIn(min = 48.dp)) { Text(if (feast) tr("Zum Fest", "The feast") else tr("Mehr", "More")) }
            Spacer(Modifier.width(Gap.s)); ViewSwitch(vm, looks = false)   // the place's name needs the room
        }
    }
    if (sheet) ModalBottomSheet(onDismissRequest = { onSheet(false) }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) { more() }
    }
}
