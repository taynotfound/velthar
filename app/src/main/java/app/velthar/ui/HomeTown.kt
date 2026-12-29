package app.velthar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.ui.street.RoomTown
import app.velthar.Screen
import app.velthar.Tab
import app.velthar.ai.Multiplayer
import app.velthar.data.Character
import app.velthar.data.Kind
import app.velthar.data.LifeEntry
import app.velthar.data.kindOf
import app.velthar.data.tr
import app.velthar.game.Blueprint
import app.velthar.game.Build
import app.velthar.game.Life
import app.velthar.game.LifeMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Home is a town (CONCEPT.md 4b). Your own town fills the screen: your house, one house for every companion,
 * the places of their day, an empty lot where the town grows. Tapping a building steps inside; what the app
 * can do lives behind those doors instead of in menus.
 */

/** Your town on one map, right now: who lives there, where each of them is, where the houses stand. */
internal class HomeTown(val map: LifeMap, val residents: List<Character>, val spots: List<Spot>, private val lots: List<Pair<Float, Float>>) {
    /** Where resident [i]'s house stands; null once the town has run out of room. */
    fun house(i: Int) = lots.getOrNull(i)
    /** The empty lot that waits for whoever or whatever comes next. */
    val lot get() = lots.getOrNull(residents.size)

    /** Where a scene you play with resident [i] is set, if it names a place on this map. */
    private fun sceneSite(i: Int) = residents[i].scene.takeIf { spots[i].place == null && it.isNotBlank() }
        ?.let { sc -> map.places.firstOrNull { it.id != map.home.id && it.inText(sc) }?.id }
    /** Where you stand: at the place of the scene you're playing, else at home. */
    val mySite: String get() = residents.indices.firstNotNullOfOrNull { sceneSite(it) } ?: ME

    /** The site resident [i] stands at: a place, their own door, or wherever you are while they are with you. */
    fun siteOf(i: Int): String {
        val place = spots[i].place
        return when {
            place == null -> sceneSite(i) ?: ME
            place.id == map.home.id -> if (house(i) != null) HOUSE + residents[i].id else ME
            else -> place.id
        }
    }
    /** Which residents (by index) stand at [site]. */
    fun at(site: String) = residents.indices.filter { siteOf(it) == site }

    fun sites(): List<Site> = buildList {
        val velthar = map.id == Life.VELTHAR.id
        map.places.forEach { pl ->
            if (pl.id == map.home.id) add(Site(ME, pl.x, pl.y, if (velthar) Look.MANOR else lookOf(pl), tr("Dein Haus", "Your house"), scale = if (velthar) 1f else 1.25f))
            else add(Site(pl.id, pl.x, pl.y, lookOf(pl), pl.name))
        }
        residents.forEachIndexed { i, c ->
            house(i)?.let { (x, y) -> add(Site(HOUSE + c.id, x, y, houseLook(map.id, c), shortName(c), seed = c.id.hashCode(), scale = 0.92f, lit = spots[i].place?.id == map.home.id)) }
        }
        lot?.let { (x, y) -> add(Site(LOT, x, y, Look.LOT, tr("Bauplatz", "Building lot"))) }
        // Pip's treehouse stands in every town of yours: the place to ask where things are.
        Build.layout(map).pip?.let { (x, y) -> add(Site(PIP, x, y, Look.TREEHOUSE, tr("Pips Baumhaus", "Pip's treehouse"), scale = 1.1f, badge = "❓")) }
        // The town hall: the way to every village and city beyond this one.
        Build.layout(map).hall?.let { (x, y) -> add(Site(HALL, x, y, Look.TOWNHALL, tr("Rathaus", "Town hall"), scale = 0.95f)) }
    }

    companion object {
        const val ME = "me"
        const val LOT = "lot"
        const val PIP = "pip"
        const val HALL = "townhall"
        const val HOUSE = "house:"
    }
}

/** Fields and a mill on the farthest free spots, as long as nobody needs them for a house. */
private fun outskirts(town: HomeTown): List<Site> {
    if (town.map.id == Life.CITY.id) return emptyList()
    val free = Build.houses(town.map, Build.layout(town.map).buildings.size, 999).drop(town.residents.size + 4)
    return free.takeLast(3).mapIndexed { i, (x, y) -> Site("land$i", x, y, if (i == 0 && town.map.id == Life.VELTHAR.id) Look.WINDMILL else Look.FIELD, "", seed = i, scale = 0.95f) }
}

/** The ways a house can be built; the player picks one inside the house. */
private val HOUSE_STYLES = listOf(Look.COTTAGE, Look.STONE, Look.HUT)
private fun styleName(l: Look) = when (l) { Look.COTTAGE -> tr("Fachwerk", "Timber frame"); Look.STONE -> tr("Stein", "Stone"); else -> tr("Hütte", "Hut") }

/** The model a companion's house is built from: as the player chose, else by the world they live in – and no two neighbours quite alike. */
internal fun houseLook(world: String, c: Character): Look = HOUSE_STYLES.firstOrNull { it.name == c.house } ?: when (world) {
    Life.ASH.id -> Look.HUT
    Life.CITY.id -> if (Math.floorMod(c.id.hashCode(), 3) == 0) Look.COTTAGE else Look.STONE
    else -> if (Math.floorMod(c.id.hashCode(), 3) == 0) Look.STONE else Look.COTTAGE
}

internal fun AppViewModel.homeTown(mapId: String, now: Long): HomeTown {
    val map = Life.map(mapId)
    val residents = lifeMates.filter { Life.mapOf(it).id == mapId }
    return HomeTown(map, residents, residents.map { spotOf(it, now) }, Build.houses(map, profile.built.count { it.map == mapId }, residents.size))
}

/**
 * The home screen: your town from above, larger than the screen – drag to look around, pinch to come closer.
 * Over it only what you need at a glance: who you are, what you have, who lives here, and "Today".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, go: (Screen) -> Unit, switchTab: (Tab) -> Unit) {
    val p = vm.profile
    val cs = MaterialTheme.colorScheme
    val now = rememberNow()
    val people = remember(p.characters) { vm.lifeMates }
    val worlds = remember(people) { people.groupBy { Life.mapOf(it).id } }
    // The town most of them live in, until you pick another.
    val mapId = vm.homeMap?.takeIf { m -> Life.MAPS.any { it.id == m } } ?: worlds.maxByOrNull { it.value.size }?.key ?: Life.VELTHAR.id
    // One you travelled to from the town hall may still be empty.
    val towns = Life.MAPS.filter { it.id in worlds || it.id == mapId }
    // Not on every recomposition: each spot plays out the whole cast's day plan.
    val town = remember(now, people, p.chats, p.built, mapId) { vm.homeTown(mapId, now) }
    val feast = remember(town.map, now) { Life.feast(town.map, now) }; val square = Life.square(town.map).id
    FeastTune(vm, feast != null)
    val sites = remember(town, feast) { town.sites().map { if (feast != null && it.id == square) it.copy(feast = true) else it } + outskirts(town) }
    val walker = vm.walker(mapId)
    val roads = remember(town.map) { roadsOf(town.map) }
    var sheet by remember { mutableStateOf<String?>(null) }      // "today" | "build" | "gate" | "pip"
    var picked by remember { mutableStateOf<String?>(null) }
    var jump by remember { mutableStateOf<Offset?>(null) }
    var turn by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(4_500); turn++ } }   // every few seconds another one shows what they're doing
    val giftFrom = p.lastGift.substringBefore('|', "")
    // Whoever is out with you walks beside you here as well, not only on journeys.
    val townName = town.map.name.substringBefore(" –")
    val beside = besideYou(vm, "home:$mapId", null) { vm.strollTogether(mapId, townName, null, null, town.spots.filter { it.place != null && it.c.id != p.partner }.map { shortName(it.c) to it.doing }) }
    val talk = rememberTalk()
    var mate by remember { mutableStateOf(false) }
    if (mate) PartnerSheet(vm, vm.remarkAt("home:$mapId", null), { mate = false }, go) { beside?.let(talk::to) }
    val guest = remember(p.unlocks, p.characters, now / 3_600_000L) { vm.guest() }
    val figures = buildList {
        add(Figure(HomeTown.ME, p.name, town.mySite, Figure.Kind.ME, character = vm.playerCharacter, about = tr("das bist du", "that's you")))
        beside?.let(::add)
        town.spots.forEachIndexed { i, s ->
            if (s.c.id == beside?.id) return@forEachIndexed
            add(Figure(s.c.id, shortName(s.c), town.siteOf(i), Figure.Kind.COMPANION, character = s.c, about = s.line(), pet = s.c.kindOf == Kind.PET,
                says = if (picked == s.c.id || (picked == null && turn % (town.spots.size + 1) == i)) s.doing else null,
                badge = if (giftFrom == s.c.id) "🎁" else null))
        }
        guest?.let { g -> val c = g.t.toCharacter().copy(id = GUEST); add(Figure(GUEST, shortName(c), square, Figure.Kind.COMPANION, character = c, about = tr("ist zu Gast in der Stadt", "is visiting the town"), badge = "🧳", body = g.t.id)) }
    }
    val gatherings = remember(now, p.characters, p.chats) { vm.gatherings(now).size }
    val waiting = (if (vm.anyProviderReady) 0 else 1) + (if (p.lastGift.isNotBlank()) 1 else 0) + (if (p.awayNews.isNotBlank()) 1 else 0) + (if (vm.dailyQuestionsPending) 1 else 0) +
        (if (p.talks.any { !it.seen && now - it.time < 3 * 86_400_000L }) 1 else 0) + gatherings.coerceAtMost(2)

    val street = vm.streetView
    val sel = if (street) -1 else town.residents.indexOfFirst { it.id == picked }
    Box(Modifier.fillMaxSize()) {
        key(mapId) {
            // What lies over the town (header above; buttons, residents and the picked one's card below) must never hide a building for good.
            val onSite = { s: Site ->
                when (s.id) {
                    HomeTown.LOT -> sheet = "build"
                    HomeTown.PIP -> sheet = "pip"
                    // Your town's gate: the road to Velthar, where the other players are, or out into a story.
                    "gate", "caravan" -> sheet = "gate"
                    else -> go(Screen.Inside(mapId, s.id))
                }
            }
            if (street) app.velthar.ui.street.StreetScreen(sites, roads, figures.talking(vm, talk), mapId, walker, null, Modifier.fillMaxSize(), app.velthar.ui.street.Skin.of(p.skin), vm.data.settings.sfx, onSite, townName) { f -> if (f.id == GUEST) { talk.end(); sheet = GUEST } else if (f.id == talk.id) talk.to(f) else if (f.place == WITH_ME) { talk.end(); mate = true } else if (f.kind == Figure.Kind.COMPANION) talk.to(f) }
            else PanZoom(DpSize(Build.W.dp, Build.H.dp), vm.homeCam, Offset(town.map.home.x, town.map.home.y - 84f / Build.H),   // a little lower, so the library doesn't start out under the header
                Modifier.fillMaxSize(), jump,
                top = if (towns.size > 1) 198.dp else 150.dp, bottom = if (sel >= 0) 236.dp else 140.dp, walker = walker) {
                TownScene(sites, roads, figures, Modifier.fillMaxSize(), mapId, picked, framed = false, scale = 1.3f, walker = walker, longest = 1.1f,   // this town is also the menu: never a long way
                    onSite = onSite,
                    onFigure = { f -> if (f.id == GUEST) sheet = GUEST else if (f.place == WITH_ME) mate = true else if (f.kind == Figure.Kind.ME) go(Screen.Inside(mapId, HomeTown.ME)) else picked = f.id.takeIf { it != picked } })
            }
        }

        // ---- above the town: who you are and what you have, or whoever you talk to in the street
        if (street && talk.id != null) TalkOver(vm, talk, townName, if (talk.place == WITH_ME) "" else tr("unterwegs ", "out and about ") + (town.spots.firstOrNull { it.c.id == talk.id }?.place?.at ?: "in $townName")) { go(Screen.Chat(it)) }
        else Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to cs.surface.copy(alpha = 0.97f), 0.5f to cs.surface.copy(alpha = 0.88f), 1f to Color.Transparent)).padding(bottom = Gap.xxl)) {
            Row(Modifier.fillMaxWidth().padding(start = Gap.page, end = Gap.page, top = Gap.l), verticalAlignment = Alignment.CenterVertically) {
                val greet = when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
                    in 5..10 -> tr("Guten Morgen", "Good morning")
                    in 11..17 -> tr("Hallo", "Hello")
                    in 18..22 -> tr("Guten Abend", "Good evening")
                    else -> tr("Noch wach", "Still awake")
                }
                Column(Modifier.weight(1f)) {
                    val big = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f
                    Text("$greet, ${p.name}", style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(13.sp, MaterialTheme.typography.headlineSmallEmphasized.fontSize, 0.5.sp))
                    val out = town.spots.count { it.place != null && it.place.id != town.map.home.id }
                    Text(Life.clock(now) + " · " + when {
                        people.isEmpty() -> if (big) tr("noch leer", "still empty") else tr("deine Stadt wartet auf Bewohner", "your town is waiting for residents")
                        out == 0 -> if (big) tr("alle daheim", "all at home") else tr("alle sind zu Hause", "everyone is at home")
                        else -> if (big) tr("$out unterwegs", "$out out") else tr("$out unterwegs in der Stadt", "$out out in town")
                    }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                ViewSwitch(vm); Spacer(Modifier.width(Gap.s))
                // Profile (player, preferences, saves, settings) is one tap away behind your own face; your house holds the same doors.
                Box(Modifier.size(48.dp).clip(CircleShape).border(1.5.dp, cs.primary.copy(alpha = 0.7f), CircleShape)
                    .clickable(onClickLabel = tr("Profil öffnen", "Open profile")) { go(Screen.Profile) }, contentAlignment = Alignment.Center) {
                    vm.playerCharacter?.let { CharacterAvatar(it, 42.dp) }
                        ?: Text(p.name.take(1).uppercase(), style = MaterialTheme.typography.titleLargeEmphasized, color = cs.primary)
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(top = Gap.s), horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalAlignment = Alignment.CenterVertically) {
                // Tap a number: Pip explains what it is and what it's good for.
                var explain by remember { mutableStateOf<PipTopic?>(null) }
                IconPill(Icons.Default.Toll, "${p.coins}", tr("Münzen", "Coins")) { explain = PipTopic.COINS }
                IconPill(Icons.AutoMirrored.Filled.Chat, "${p.freeMessagesLeft}", tr("Freinachrichten heute", "Free messages today")) { explain = PipTopic.MESSAGES }
                IconPill(Icons.Default.Star, "Lv ${p.level}", "Level") { explain = PipTopic.LEVEL }
                if (p.streak >= 2) IconPill(Icons.Default.LocalFireDepartment, "${p.streak}", tr("Tage in Folge – ein verpasster Tag pro Woche zählt nicht", "Days in a row – one missed day a week doesn't count")) { explain = PipTopic.STREAK }
                explain?.let { PipExplainDialog(it, vm) { explain = null } }
            }
            if (feast != null) FeastBar(feast, Modifier.padding(horizontal = Gap.page).padding(top = Gap.xs)) { go(Screen.Inside(mapId, square)) }
            else guest?.let { g -> GuestBar(g, Modifier.padding(horizontal = Gap.page).padding(top = Gap.xs)) { sheet = GUEST } }
            // Companions from other worlds have a town of their own.
            if (towns.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(top = Gap.xs), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                towns.forEach { m ->
                    FilterChip(m.id == mapId, { vm.homeMap = m.id; vm.homeCam[0] = Float.NaN; picked = null }, label = { Text(m.name.substringBefore(" –") + " · " + worlds[m.id].orEmpty().size) })
                }
            }
        }

        // ---- below the town: the one you picked, building and "Today", everyone who lives here
        if (street) Quietly(vm, "street", tr("Links schieben zum Gehen, rechts wischen zum Umsehen. Tipp jemanden an, um zu reden.", "Push on the left to walk, swipe on the right to look around. Tap somebody to talk."), sheet, done = vm.profile.chats.any { it.messages.size > 40 }, wait = 6_000, modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 132.dp, start = Gap.page, end = Gap.page))
        if (!street) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, cs.surface.copy(alpha = 0.9f)))).padding(top = Gap.xxl, bottom = Gap.s),
            verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            if (sel >= 0) Picked(town.spots[sel], onVisit = { go(Screen.Inside(mapId, town.siteOf(sel))) }, onTalk = { go(Screen.Chat(town.residents[sel].id)) })
            else if (town.residents.isEmpty()) Surface(onClick = { sheet = "build" }, modifier = Modifier.fillMaxWidth().padding(horizontal = Gap.page), shape = MaterialTheme.shapes.large, color = cs.surface,
                shadowElevation = 3.dp, border = BorderStroke(1.dp, cs.outlineVariant)) {
                Text(if (people.isEmpty()) tr("🦉 Noch wohnt hier niemand. Tippe auf den Bauplatz: Dort zieht dein erster Begleiter ein und bekommt ein Haus.",
                    "🦉 Nobody lives here yet. Tap the building lot: your first companion moves in there and gets a house.")
                    else tr("🦉 Noch wohnt hier niemand. Wer hierher ziehen soll, legst du beim Bearbeiten eines Begleiters unter „Lebt in“ fest.",
                    "🦉 Nobody lives here yet. Edit a companion and set “Lives in” to move them here."), Modifier.padding(Gap.m), style = MaterialTheme.typography.bodyMedium)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = Gap.page), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton({ sheet = "build"; town.lot?.let { jump = Offset(it.first, it.second) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Construction, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Bauen", "Build"))
                }
                Spacer(Modifier.weight(1f))
                Button({ sheet = "today" }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.WbSunny, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text(if (waiting > 0) tr("Heute · $waiting", "Today · $waiting") else tr("Heute", "Today"))
                }
            }
            if (town.residents.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                items(town.residents.size, key = { town.residents[it].id }) { i ->
                    val s = town.spots[i]
                    Resident(s, picked == s.c.id) {
                        picked = s.c.id.takeIf { it != picked }
                        sites.firstOrNull { it.id == town.siteOf(i) }?.let { jump = Offset(it.x, it.y) }
                    }
                }
            }
        }
    }

    when (sheet) {
        "today" -> ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Today(vm, { sheet = null; go(it) }) { sheet = null; switchTab(it) }
        }
        "gate" -> ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                Text(tr("Am Stadttor", "At the town gate"), style = MaterialTheme.typography.headlineSmall)
                Text(tr("Wohin geht's?", "Where to?"), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                NoticeRow(Icons.Default.LocationCity, tr("Nach Velthar", "To Velthar"), tr("Die Stadt aller Spieler: reden, Freunde finden, gemeinsam losziehen.", "Everyone's city: talk, find friends, set out together."), cs.primary) {
                    sheet = null; vm.enterCity(); switchTab(Tab.TOWN) }
                NoticeRow(Icons.Default.AutoStories, tr("In eine Story", "Into a story"), tr("Deine laufenden Abenteuer – oder ein neues beginnen.", "Your running adventures – or start a new one."), cs.tertiary) {
                    sheet = null; switchTab(Tab.STORIES) }
                NoticeRow(Icons.Default.Castle, tr("In ein anderes Dorf", "To another village"), tr("Im Rathaus hängt die Karte: Dörfer und Städte zum Hineingehen.", "The map hangs in the town hall: villages and cities to walk through."), cs.secondary) {
                    sheet = null; go(Screen.Inside(mapId, HomeTown.HALL)) }
            }
        }
        GUEST -> guest?.let { g -> GuestSheet(g, { sheet = null }) { sheet = null; go(Screen.Chat(vm.welcome(g, mapId))) } }
        "build" -> BuildSheet(vm, mapId, onClose = { sheet = null }, onBuilt = { jump = it }, go = go, switchTab = switchTab)
        "pip" -> ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { PipHelp(vm) }
    }
}

/** The one you tapped: where they are, what they do; go there or talk. */
@Composable
private fun Picked(s: Spot, onVisit: () -> Unit, onTalk: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().padding(horizontal = Gap.page), shape = MaterialTheme.shapes.large, color = cs.surface, shadowElevation = 4.dp, border = BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.padding(start = Gap.m, top = Gap.s, bottom = Gap.s, end = Gap.s), verticalAlignment = Alignment.CenterVertically) {
            CharacterAvatar(s.c, 44.dp)
            Spacer(Modifier.width(Gap.m))
            Column(Modifier.weight(1f)) {
                Text(s.c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.line(), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onVisit) { Icon(Icons.Default.MeetingRoom, tr("Hingehen", "Go there")) }
            FilledTonalButton(onTalk) { Text(tr("Reden", "Talk")) }
        }
    }
}

/** One resident in the strip under the town: a face, a name, where they are. The list for everyone who'd rather not hunt on a map. */
@Composable
private fun Resident(s: Spot, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.extraLarge, color = if (selected) cs.primaryContainer else cs.surfaceContainerHigh, modifier = Modifier.heightIn(min = 48.dp)) {
        Row(Modifier.padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            CharacterAvatar(s.c, 40.dp)
            Spacer(Modifier.width(Gap.s))
            Column {
                Text(shortName(s.c), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Text(s.place?.label ?: tr("💬 bei dir", "💬 with you"), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** The empty lot: someone moves in, or the town gets a building where companions will spend part of their day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BuildSheet(vm: AppViewModel, mapId: String, onClose: () -> Unit, onBuilt: (Offset) -> Unit, go: (Screen) -> Unit, switchTab: (Tab) -> Unit) {
    val p = vm.profile
    val cs = MaterialTheme.colorScheme
    val built = p.built.filter { it.map == mapId }
    val spots = remember(mapId) { Build.layout(Life.base(mapId)).buildings }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Text(tr("Bauplatz", "Building lot"), style = MaterialTheme.typography.headlineSmall)
            Text(tr("Hier wächst deine Stadt. Jemand zieht ein und bekommt ein Haus – oder du baust einen Ort, an dem sich deine Begleiter treffen.",
                "This is where your town grows. Someone moves in and gets a house – or you build a place where your companions meet."), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            SectionTitle(tr("Ein Haus bauen: Wer zieht ein?", "Build a house: who moves in?"))
            NoticeRow(Icons.Default.PersonAdd, tr("Begleiter erschaffen", "Create a companion"), tr("In sieben Schritten, ganz nach deiner Vorstellung.", "In seven steps, just as you imagine them."), cs.tertiary) { onClose(); go(Screen.CompanionWizard()) }
            NoticeRow(Icons.Default.Groups, tr("Fertige Figur einladen", "Invite a ready-made character"), tr("Aus dem Register der Begleiter.", "From the companions register."), cs.secondary) { onClose(); switchTab(Tab.COMPANIONS) }
            NoticeRow(Icons.Default.TheaterComedy, tr("Aus dem Maskenhaus", "From the House of Masks"), tr("Figuren, die andere Spieler geteilt haben.", "Characters other players have shared."), cs.primary) { onClose(); go(Screen.Community) }
            Row(Modifier.fillMaxWidth().padding(top = Gap.xl), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Für die Stadt bauen", "Build for the town"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                Icon(Icons.Default.Toll, tr("Münzen", "Coins"), Modifier.size(18.dp), tint = cs.primary); Spacer(Modifier.width(4.dp)); Text("${p.coins}", style = MaterialTheme.typography.titleMedium)
            }
            Text(tr("Jedes Gebäude ist ein neuer Ort im Tag deiner Begleiter: Sie gehen hin, treffen sich dort und erzählen dir davon.",
                "Every building is a new place in your companions' day: they go there, meet there and tell you about it."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            if (built.size >= spots.size) Text(tr("Mehr passt in diese Stadt nicht hinein.", "This town has no room for more."), color = cs.primary)
            Build.CATALOGUE.forEach { bp ->
                val have = built.any { it.kind == bp.id }
                BlueprintRow(bp, mapId, have, enabled = !have && p.coins >= bp.cost && built.size < spots.size) {
                    val spot = spots.getOrNull(built.size)
                    if (vm.build(mapId, bp.id)) { onClose(); spot?.let { onBuilt(Offset(it.first, it.second)) } }
                }
            }
            Spacer(Modifier.height(Gap.xl))
        }
    }
}

@Composable
private fun BlueprintRow(bp: Blueprint, world: String, have: Boolean, enabled: Boolean, onBuild: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
            Model(remember(bp) { lookOf(bp.place(0f, 0f)) }, Modifier.size(64.dp), bp.id.hashCode(), world)
            Spacer(Modifier.width(Gap.m))
            Column(Modifier.weight(1f)) {
                Text(bp.name, style = MaterialTheme.typography.titleSmall)
                Text(bp.why, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Spacer(Modifier.width(Gap.s))
            if (have) Text(tr("steht ✓", "built ✓"), style = MaterialTheme.typography.labelLarge, color = cs.primary)
            else FilledTonalButton(onBuild, enabled = enabled, contentPadding = PaddingValues(horizontal = 14.dp)) {
                Icon(Icons.Default.Toll, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("${bp.cost}")
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------- inside

private class Door(val icon: ImageVector, val title: String, val open: () -> Unit)

/** What you can do at a place of your town besides meeting who is there: the fixed doors (CONCEPT.md 4b, "Wo ist was?"). */
private fun doorsOf(map: String, site: String, go: (Screen) -> Unit, switchTab: (Tab) -> Unit): List<Door> = when (site) {
    "gate", "caravan" -> listOf(
        Door(Icons.Default.LocationCity, tr("Hinüber nach Velthar", "Over to Velthar")) { switchTab(Tab.TOWN) },
        Door(Icons.Default.Public, tr("Zu anderen Dörfern & Städten", "To other villages & cities")) { go(Screen.Inside(map, HomeTown.HALL)) },
        Door(Icons.Default.AutoStories, tr("Zu einer neuen Story aufbrechen", "Set out on a new story")) { go(Screen.NewStory) })
    "library", "uni" -> listOf(
        Door(Icons.Default.AutoStories, tr("Das Story-Regal", "The story shelf")) { switchTab(Tab.STORIES) },
        Door(Icons.Default.Book, tr("Bücher & Quellen", "Books & sources")) { go(Screen.Library) },
        Door(Icons.Default.School, tr("Lernen", "Learn")) { go(Screen.Learn) })
    "market", "scrap", "spaeti" -> listOf(Door(Icons.Default.Backpack, tr("Deine Tasche", "Your bag")) { go(Screen.Bag) })
    "workshop", "studio" -> listOf(
        Door(Icons.Default.PersonAdd, tr("Begleiter erschaffen", "Create a companion")) { go(Screen.CompanionWizard()) },
        Door(Icons.Default.Brush, tr("Bilder & Erinnerungen", "Pictures & memories")) { go(Screen.Gallery) },
        Door(Icons.Default.EmojiEmotions, tr("Sticker machen", "Make stickers")) { go(Screen.Stickers) },
        Door(Icons.Default.AccountTree, "Skills") { go(Screen.SkillsScreen) })
    "temple", "church" -> listOf(Door(Icons.Default.HistoryEdu, tr("Die Chronik", "The chronicle")) { go(Screen.Chronicle()) })
    "tavern", "cafe", "club" -> listOf(Door(Icons.Default.Groups, tr("Abenteuer mit anderen Spielern", "Adventures with other players")) { switchTab(Tab.TOWN) })
    "forest", "park", "ruins" -> listOf(Door(Icons.Default.AutoStories, tr("Hier ein Abenteuer beginnen", "Start an adventure here")) { go(Screen.NewStory) })
    "river" -> listOf(Door(Icons.Default.Castle, tr("Flussabwärts zu den Dörfern", "Downriver to the villages")) { go(Screen.Inside(map, HomeTown.HALL)) })
    else -> emptyList()
}

@Composable
private fun Doors(doors: List<Door>) {
    val cs = MaterialTheme.colorScheme
    doors.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            pair.forEach { d ->
                Surface(onClick = d.open, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 56.dp), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = BorderStroke(1.dp, cs.outlineVariant)) {
                    Row(Modifier.padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) {
                        Icon(d.icon, null, Modifier.size(22.dp), tint = cs.primary)
                        Spacer(Modifier.width(Gap.s))
                        Text(d.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** A few lines from the companions' own life, as the walls remember them. */
@Composable
private fun Memories(title: String, entries: List<LifeEntry>, where: Boolean) {
    if (entries.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    Text(title, Modifier.padding(top = Gap.s), style = MaterialTheme.typography.labelLarge, color = cs.primary)
    entries.forEach { e -> Text((if (where) "${e.place} · " else "") + e.text, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
}

/** Someone who is in the room with you: tap to talk. */
@Composable
private fun Present(s: Spot, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClickLabel = tr("${shortName(s.c)} schreiben", "Write to ${shortName(s.c)}"), onClick = onClick).heightIn(min = 56.dp).padding(vertical = Gap.xs),
        verticalAlignment = Alignment.CenterVertically) {
        CharacterAvatar(s.c, 44.dp)
        Spacer(Modifier.width(Gap.m))
        Column(Modifier.weight(1f)) {
            Text(s.c.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.doing, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(20.dp), tint = cs.primary)
    }
}

/**
 * Inside a building of your town: the room as a picture with whoever is there, and under it what this place is for.
 * [site] is "me" (your house), "house:<id>" (a companion's house) or the id of a place on the map.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsideScreen(vm: AppViewModel, mapId: String, site: String, back: () -> Unit, go: (Screen) -> Unit, switchTab: (Tab) -> Unit) {
    val p = vm.profile
    val cs = MaterialTheme.colorScheme
    val now = rememberNow()
    val town = remember(now, p.characters, p.chats, p.built, mapId) { vm.homeTown(mapId, now) }
    val here = town.at(site)
    val owner = if (site.startsWith(HomeTown.HOUSE)) town.residents.indexOfFirst { it.id == site.removePrefix(HomeTown.HOUSE) } else -1
    val place = town.map.places.firstOrNull { it.id == site }
    val model = remember(town, site) { town.sites().firstOrNull { it.id == site } }
    var turn by remember { mutableIntStateOf(0) }
    var wardrobe by remember { mutableStateOf<String?>(null) }   // whose wardrobe is open
    LaunchedEffect(Unit) { while (true) { delay(4_500); turn++ } }
    fun where(): String? = when { site == HomeTown.ME -> tr("zu Hause beim Spieler", "at the player's home"); site == HomeTown.HALL -> tr("im Rathaus", "in the town hall")
            owner >= 0 -> town.residents[owner].let { if (it.id == p.partner) tr("bei ${shortName(it)} zu Hause", "at ${shortName(it)}'s home") else tr("zu Besuch bei ${shortName(it)}", "visiting ${shortName(it)}") }; else -> place?.at }
    val talk = rememberTalk()   // whoever you walk up to talks with you right there
    val beside = besideYou(vm, "home:$mapId", site, if (vm.streetView) WITH_ME else site) {
        val at = where()
        vm.strollTogether(mapId, town.map.name.substringBefore(" –"), site, at, here.map { town.spots[it] }.filter { it.c.id != p.partner }.map { shortName(it.c) to it.doing })
    }
    var mate by remember { mutableStateOf(false) }
    if (mate) PartnerSheet(vm, vm.remarkAt("home:$mapId", site), { mate = false }, go) { beside?.let(talk::to) }
    val figures = buildList {
        add(Figure(HomeTown.ME, p.name, site, Figure.Kind.ME, character = vm.playerCharacter, about = tr("das bist du", "that's you")))
        beside?.let(::add)
        here.forEachIndexed { n, i ->
            val s = town.spots[i]; if (s.c.id == beside?.id) return@forEachIndexed
            add(Figure(s.c.id, shortName(s.c), site, Figure.Kind.COMPANION, character = s.c, about = s.doing, pet = s.c.kindOf == Kind.PET, says = if (turn % (here.size + 1) == n) s.doing else null))
        }
    }
    wardrobe?.let { id -> ModalBottomSheet(onDismissRequest = { wardrobe = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { WardrobeSheet(vm, id) } }
    val title = when {
        site == HomeTown.ME -> tr("Dein Haus", "Your house")
        site == HomeTown.HALL -> tr("Rathaus", "Town hall")
        owner >= 0 -> shortName(town.residents[owner]).let { n -> tr(if (n.endsWith("s") || n.endsWith("x") || n.endsWith("z")) "$n’ Haus" else "${n}s Haus", "$n's house") }
        else -> place?.label ?: tr("Hier steht nichts mehr", "Nothing stands here any more")
    }
    val subtitle = when {
        site == HomeTown.ME -> tr("Alles, was dir gehört, unter einem Dach.", "Everything that is yours under one roof.")
        site == HomeTown.HALL -> tr("An der Wand hängt die große Karte. Wohin soll es gehen?", "The big map hangs on the wall. Where to?")
        owner >= 0 -> town.residents[owner].tagline
        place != null -> Build.blueprint(site)?.why ?: when (here.size) {
            0 -> tr("Gerade ist niemand hier.", "Nobody is here right now.")
            1 -> tr("${shortName(town.residents[here[0]])} ist hier.", "${shortName(town.residents[here[0]])} is here.")
            else -> tr("${here.size} sind gerade hier.", "${here.size} are here right now.")
        }
        else -> ""
    }

    val feast = Life.feast(town.map, now).takeIf { site == Life.square(town.map).id }; FeastTune(vm, feast != null)
    if (feast != null) LaunchedEffect(mapId, feast) { vm.keepMemory("feast:home:$mapId:$feast", feast.emoji, feast.title + " · " + town.map.name.substringBefore(" –"), app.velthar.stickers.Mood.COOL) }
    val rest: @Composable () -> Unit = {
        when {
            site == HomeTown.ME -> {
                here.forEach { i -> Present(town.spots[i]) { go(Screen.Chat(town.residents[i].id)) } }
                Doors(listOfNotNull(
                    Door(Icons.Default.Person, tr("Profil & Spielfigur", "Profile & player character")) { go(Screen.Profile) },
                    vm.playerCharacter?.let { me -> Door(Icons.Default.Checkroom, tr("Kleiderschrank", "Wardrobe")) { wardrobe = me.id } },
                    Door(Icons.Default.Backpack, tr("Tasche", "Bag")) { go(Screen.Bag) },
                    Door(Icons.Default.Brush, tr("Bilder & Erinnerungen", "Pictures & memories")) { go(Screen.Gallery) },
                    Door(Icons.Default.EmojiEmotions, tr("Sticker machen", "Make stickers")) { go(Screen.Stickers) },
                    Door(Icons.Default.HistoryEdu, tr("Chronik", "Chronicle")) { go(Screen.Chronicle()) },
                    Door(Icons.Default.EditNote, tr("Lebensbuch", "Life book")) { go(Screen.LifeBook) },
                    Door(Icons.Default.Favorite, tr("Vorlieben", "Preferences")) { go(Screen.Preferences) },
                    Door(Icons.Default.Settings, tr("Einstellungen", "Settings")) { go(Screen.Settings) },
                    Door(Icons.Default.Groups, tr("Alle Bewohner", "All residents")) { switchTab(Tab.COMPANIONS) },
                    Door(Icons.Default.WbSunny, tr("Tagesplan der Stadt", "The town's day plan")) { go(Screen.LifeMap()) },
                ))
            }
            site == HomeTown.HALL -> TravelBoard(vm, mapId, go) { vm.homeMap = it; vm.homeCam[0] = Float.NaN; switchTab(Tab.START) }
            owner >= 0 -> {
                val c = town.residents[owner]; val s = town.spots[owner]; val where = town.siteOf(owner)
                if (where == site) Present(s) { go(Screen.Chat(c.id)) }
                else Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("${shortName(c)} ist gerade nicht da: ", "${shortName(c)} is out right now: ") + s.line(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton({ go(Screen.Inside(mapId, where)) }) { Text(tr("Hingehen", "Go there")) }
                }
                Button({ go(Screen.Chat(c.id)) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Mit ${shortName(c)} reden", "Talk to ${shortName(c)}"))
                }
                val scope = rememberCoroutineScope()
                var note by remember { mutableStateOf<String?>(null) }
                Doors(buildList {
                    if (p.partner == c.id) add(Door(Icons.Default.Hiking, tr("Allein weitergehen", "Go on alone")) { vm.travelWith("") })
                    else add(Door(Icons.Default.Hiking, tr("Zusammen losgehen", "Head out together")) { vm.travelWith(c.id); vm.homeMap = mapId; switchTab(Tab.START) })
                    add(Door(Icons.Default.WbSunny, tr("Tagesplan", "Day plan")) { go(Screen.LifeMap(c.id)) })
                    add(Door(Icons.Default.HistoryEdu, tr("Chronik", "Chronicle")) { go(Screen.Chronicle(c.id)) })
                    add(Door(Icons.Default.Checkroom, tr("Kleiderschrank", "Wardrobe")) { wardrobe = c.id })
                    add(Door(Icons.Default.Edit, tr("Bearbeiten", "Edit")) { go(Screen.EditCharacter(c.id)) })
                    // Only first name and emoji leave the phone (CONCEPT.md 4a).
                    if (vm.data.settings.mpToken.isNotBlank()) add(Door(Icons.Default.Hiking, tr("Mit nach Velthar nehmen", "Take along to Velthar")) {
                        scope.launch {
                            note = runCatching {
                                val me = Multiplayer.lobby().me
                                Multiplayer.updateProfile(me.name, me.bio, me.lfg, vm.profile.prefs.experiences, buddy = Multiplayer.Buddy(shortName(c).take(30), c.emoji))
                                tr("${shortName(c)} läuft jetzt in Velthar neben dir.", "${shortName(c)} now walks beside you in Velthar.")
                            }.getOrElse { it.message ?: tr("Das hat nicht geklappt.", "That didn't work.") }
                        }
                    })
                })
                note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.primary) }
                // How the house is built is yours to say; the town outside shows it at once.
                Text(tr("Bauweise", "Built as"), Modifier.padding(top = Gap.s), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                    HOUSE_STYLES.forEach { look ->
                        val on = houseLook(mapId, c) == look
                        Surface(selected = on, onClick = { vm.updateProfile { pr -> pr.copy(characters = pr.characters.map { if (it.id == c.id) it.copy(house = look.name) else it }) } },
                            modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.large, color = if (on) cs.primaryContainer else cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (on) cs.primary else cs.outlineVariant)) {
                            Column(Modifier.padding(Gap.s), horizontalAlignment = Alignment.CenterHorizontally) {
                                Model(look, Modifier.size(56.dp), c.id.hashCode(), mapId)
                                Text(styleName(look), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                Memories(tr("Zuletzt erlebt", "Lately"), c.lifeLog.takeLast(3).reversed(), where = true)
            }
            place != null -> {
                if (site == Life.square(town.map).id || site in setOf("tavern", "cafe", "club")) OutlinedButton({ go(Screen.Games(here.map { town.residents[it].id })) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("🎲"); Spacer(Modifier.width(8.dp)); Text(if (here.isEmpty()) tr("Etwas spielen", "Play a game") else tr("Mit denen hier etwas spielen", "Play a game with those here")) }
                feast?.let { f -> FeastTold(f) { go(Screen.Play(vm.playHomeFeast(mapId, f))) } }
                here.forEach { i -> Present(town.spots[i]) { go(Screen.Chat(town.residents[i].id)) } }
                // Two or more who sit together: sit down with them.
                val together = remember(now, p.characters, p.chats, site) { vm.gatherings(now).firstOrNull { it.first.id == site } }
                together?.let { (pl, people) ->
                    Button({ go(Screen.Play(vm.joinGathering(pl, people))) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Icon(Icons.Default.Groups, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Dazusetzen", "Join them"))
                    }
                }
                if (here.isEmpty()) {
                    // Who is still coming by today, by their day plan.
                    val later = remember(now, town, site) {
                        town.residents.mapNotNull { c -> Life.plan(c, now).firstOrNull { it.place.id == site && it.from > now }?.let { c to it.from } }.sortedBy { it.second }.take(3)
                    }
                    Text(if (later.isEmpty()) tr("Heute kommt wohl niemand mehr vorbei.", "Nobody else seems to be coming by today.")
                        else tr("Kommt heute noch: ", "Still coming today: ") + later.joinToString { (c, at) -> "${shortName(c)} (${Life.clock(at)})" },
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                Doors(doorsOf(mapId, site, go, switchTab))
                Memories(tr("Was hier geschah", "What happened here"),
                    remember(p.characters, site) { town.residents.flatMap { it.lifeLog }.filter { it.place == place.label }.sortedByDescending { it.time }.distinctBy { it.text }.take(3) }, where = false)
            }
            else -> Text(tr("Wer hier wohnte, ist fortgezogen.", "Whoever lived here has moved away."), style = MaterialTheme.typography.bodyMedium)
        }
    }
    var sheet by remember { mutableStateOf(false) }
    val room = model?.let { roomOf(site, it.look) }
    val mine = site == HomeTown.ME; val whose = town.residents.getOrNull(owner)?.id
    if (vm.streetView && model != null && room != null) RoomPage(vm, title, subtitle, back, room, model.seed, mapId, figures,
        remember(site, whose, app.velthar.data.Lang.en) {
            when {
                mine -> buildMap { if (vm.playerCharacter != null) put(RoomTown.WARDROBE, tr("Kleiderschrank", "Wardrobe")); put(RoomTown.CHEST, tr("Tasche", "Bag")); put(RoomTown.BOOKS, tr("Chronik", "Chronicle")) }
                site == HomeTown.HALL -> mapOf(RoomTown.MAP to tr("Die große Karte", "The big map"))
                whose != null -> mapOf(RoomTown.WARDROBE to tr("Kleiderschrank", "Wardrobe"), RoomTown.BOOKS to tr("Chronik", "Chronicle"))
                else -> emptyMap()
            }
        }, sheet, { sheet = it },
        onThing = { when (it) {
            RoomTown.WARDROBE -> wardrobe = if (mine) vm.playerCharacter?.id else whose
            RoomTown.CHEST -> go(Screen.Bag)
            RoomTown.BOOKS -> go(if (whose != null) Screen.Chronicle(whose) else Screen.Chronicle())
            else -> sheet = true
        } }, onFigure = { f -> if (f.id == talk.id) talk.to(f) else if (f.place == WITH_ME) { talk.end(); mate = true } else if (f.kind == Figure.Kind.COMPANION) talk.to(f) }, feast = feast != null, talk = talk, scene = where().orEmpty(), go = go, more = rest)
    else Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = Gap.xs, end = Gap.page, top = Gap.s), verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück in die Stadt", "Back to town")) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            model?.let { Model(it.look, Modifier.size(56.dp), it.seed, mapId) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Spacer(Modifier.height(Gap.xs))
            if (model != null) RoomScene(roomOf(site, model.look), figures, Modifier.fillMaxWidth().aspectRatio(1.45f), seed = model.seed, world = mapId, walk = true) { f -> if (f.id == beside?.id) mate = true else if (f.kind == Figure.Kind.COMPANION) go(Screen.Chat(f.id)) }
            rest()
            Spacer(Modifier.height(Gap.xl))
        }
    }
}

private const val GUEST = "guest"
private fun guestStays(): String { val n = app.velthar.data.Guests.daysLeft(app.velthar.data.localDay()); return if (n <= 1) tr("zieht morgen weiter", "moves on tomorrow") else tr("bleibt noch $n Tage", "stays $n more days") }

/** Somebody is passing through: a face, a name and how long you have. */
@Composable
private fun GuestBar(g: app.velthar.data.Guests.Guest, modifier: Modifier, onClick: () -> Unit) = Surface(onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = 52.dp), shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
    Row(Modifier.padding(start = Gap.s, end = Gap.m, top = Gap.xs, bottom = Gap.xs), verticalAlignment = Alignment.CenterVertically) {
        PortraitAvatar(g.t.id, app.velthar.ai.Portraits.forTemplate(g.t.id), g.t.emoji, g.t.name, 42.dp); Spacer(Modifier.width(Gap.m))
        Column(Modifier.weight(1f)) { Text(tr("Zu Gast: ${g.t.name}", "Visiting: ${g.t.name}"), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(guestStays(), style = MaterialTheme.typography.bodySmall) }
        Text(tr("Ansehen", "Meet"), style = MaterialTheme.typography.labelLarge) } }

/** Who they are, what brings them – and the one thing that keeps them here. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuestSheet(g: app.velthar.data.Guests.Guest, close: () -> Unit, speak: () -> Unit) = ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { GuestTold(g, speak) }
@Composable
internal fun GuestTold(g: app.velthar.data.Guests.Guest, speak: () -> Unit) = Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
    val cs = MaterialTheme.colorScheme
    rememberStoredImage(app.velthar.ai.Portraits.forTemplate(g.t.id), 1000)?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxWidth().height(320.dp).clip(MaterialTheme.shapes.extraLarge), contentScale = androidx.compose.ui.layout.ContentScale.Crop, alignment = androidx.compose.ui.BiasAlignment(0f, -0.6f)) }
    Text(g.t.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = Gap.s))
    Text(g.t.tagline, style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant)
    Text("🧳 " + guestStays(), style = MaterialTheme.typography.labelLarge, color = cs.primary)
    Text(g.why, style = MaterialTheme.typography.bodyLarge)
    g.t.pet?.let { Text(tr("${it.emoji} Mit dabei: ${it.name} (${it.species})", "${it.emoji} Comes with ${it.name} (${it.species.lowercase()})"), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
    Button(speak, Modifier.fillMaxWidth().padding(top = Gap.s).heightIn(min = 56.dp)) { Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Ansprechen", "Speak to them")) }
    Text(tr("Wen du ansprichst, der bleibt für immer in deiner Stadt.", "Whoever you speak to stays in your town for good."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
}
