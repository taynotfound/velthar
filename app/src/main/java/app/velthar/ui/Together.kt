package app.velthar.ui

import app.velthar.data.callName
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.data.canDm
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.ai.Multiplayer
import app.velthar.ai.VeltharApi
import app.velthar.game.Checks
import app.velthar.data.tr
import app.velthar.game.Town
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Velthar, the town of all players: the multiplayer part. An account, the painted town with everyone who is online,
// the town chat, letters (direct messages) and shared adventures with an AI narrator. Everything polls while it is on screen.

/** How big the houses of Velthar are drawn, against the home town's 1.3: the city is wider, its streets narrower. */
private const val CITY_SCALE = 1.15f

/** Faces a player can wear in town. */
private val FACES = listOf("🦊", "🐺", "🦉", "🐉", "🦄", "🐈", "🧙", "🧝", "🧛", "🧚", "🗡️", "🛡️", "🏹", "🎻", "🌙", "🔥", "🍄", "💀")

/**
 * Velthar, the town every player stands in (CONCEPT.md 4a): the painted town on top with everyone who is online,
 * the town chat below. Tapping a place walks you there and opens what the place is for: tables in the tavern,
 * letters at the raven tower, setting out at the gate, the way home.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TownScreen(vm: AppViewModel, go: (Screen) -> Unit, back: (() -> Unit)?, goHome: () -> Unit) {
    val st = vm.data.settings
    val cs = MaterialTheme.colorScheme
    val signedIn = st.mpToken.isNotBlank()
    val open: (String) -> Unit = { go(Screen.Room(it)) }
    var rooms by remember { mutableStateOf<List<Multiplayer.Room>>(emptyList()) }
    var lobby by remember { mutableStateOf<Multiplayer.Lobby?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var dialog by remember { mutableStateOf<String?>(null) }   // "dm" | "adventure" | "delete" | "profile"
    var player by remember { mutableStateOf<Multiplayer.Player?>(null) }
    var friends by remember { mutableStateOf(Multiplayer.Friends()) }
    var me by remember { mutableStateOf<Multiplayer.Me?>(null) }
    var at by vm::cityAt                                             // where I stand: you come in through the gate
    var jump by remember { mutableStateOf<Offset?>(null) }            // where the camera should go
    var talkOpen by rememberSaveable { mutableStateOf(false) }
    var people by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<String?>(null) }         // the place whose sheet is open
    val bubbles = remember { mutableStateMapOf<String, Pair<String, Long>>() }   // handle → what they just said, and when
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val scope = rememberCoroutineScope()
    val myTags = vm.profile.prefs.experiences

    // The town's clock: bubbles fade, the townsfolk take turns talking.
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000); now = System.currentTimeMillis()
            bubbles.keys.filter { now - (bubbles[it]?.second ?: 0) > 7_000 }.forEach { bubbles.remove(it) }
        }
    }
    if (signedIn) LaunchedEffect(st.mpToken) {
        var n = 0
        while (true) {
            try {
                rooms = Multiplayer.rooms(); lobby = Multiplayer.lobby(at); friends = Multiplayer.friends(); failed = null
                if (n++ % 6 == 0) me = Multiplayer.me().also { vm.payRecommendations(it) }   // warnings and mutes change rarely
                // Interests come from the app's preferences, so matching needs no extra setup.
                lobby?.me?.let { p -> if (myTags.isNotEmpty() && p.tags.toSet() != Multiplayer.serverTags(myTags)) runCatching { Multiplayer.updateProfile(p.name, p.bio, p.lfg, myTags) } }
            } catch (e: Exception) {
                failed = e.message
                if ((e as? VeltharApi.ApiException)?.code == 401) {   // account gone on the server
                    vm.mpSignOut(); failed = tr("Dein Konto gibt es auf dem Server nicht mehr. Leg unten ein neues an.", "Your account no longer exists on the server. Create a new one below.")
                }
            }
            delay(4_000)
        }
    }

    val unreadOf = { r: Multiplayer.Room -> r.seq > (st.mpSeen[r.id] ?: 0) && r.last?.from != st.mpHandle }
    val post = rooms.count { !it.adventure && unreadOf(it) } + friends.incoming.size   // letters and friend requests
    val calls = rooms.count { it.adventure && unreadOf(it) }                           // my adventures went on without me
    val friendHandles = friends.friends.map { it.handle }.toSet()
    // Velthar grows with its players and, once grown, stays that size while you are here: nobody's district closes under their feet.
    var ring by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(lobby?.online) { ring = maxOf(ring, Town.ring(lobby?.online ?: 0)) }
    val city = remember(ring) { Town.city(ring) }
    val opened = remember(city) { city.plan.places.map { it.id }.toSet() }
    val spot = { id: String -> if (id in opened) id else Town.SQUARE.id }   // someone in a district this city doesn't have yet stands on the square
    val speaking = Town.speaking(now)
    val figures = buildList {
        Town.FOLK.filter { it.place in opened }.forEach { f -> add(Figure("folk:" + f.id, f.name, f.place, Figure.Kind.FOLK, face = f.emoji, about = f.job, says = speaking?.takeIf { it.first == f }?.second)) }
        if (signedIn) add(Figure("me", st.mpName, at, Figure.Kind.ME, face = lobby?.me?.emoji.orEmpty(), buddy = lobby?.me?.buddy?.let { it.emoji.ifBlank { "🐾" } },
            says = bubbles[st.mpHandle]?.first, about = tr("das bist du", "that's you")))
        lobby?.players.orEmpty().forEach { p ->
            add(Figure(p.handle, p.name, spot(Town.place(p.at).id), if (p.handle in friendHandles) Figure.Kind.FRIEND else Figure.Kind.PLAYER, face = p.emoji,
                buddy = p.buddy?.let { it.emoji.ifBlank { "🐾" } }, says = bubbles[p.handle]?.first, about = Town.place(p.at).at))
        }
    }
    /** Walk to a place: the others see it at once, its talk is the one you hear. At the place you stand already, a tap opens what it is for. */
    fun walk(place: String) {
        if (place == at) { sheet = place; return }
        at = place; jump = city.plan.byId(place).let { Offset(it.x, it.y) }
        if (signedIn) scope.launch { runCatching { lobby = Multiplayer.lobby(place) } }
    }

    // While the keyboard is up the talk takes the screen; the city waits behind it.
    val typing = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    val tables = lobby?.adventures?.size ?: 0
    val counts = lobby?.places.orEmpty().entries.groupingBy { spot(it.key) }.fold(0) { n, e -> n + e.value }
    val houses = remember(city) { cityHouses(city, 34f * CITY_SCALE) }
    val sites = remember(city, tables, post, calls, counts) {
        city.plan.places.map { p ->
            val n = counts[p.id] ?: 0
            Site(p.id, p.x, p.y, lookOf(p), if (n > 0) "${p.name} · $n" else p.name, scale = DISTRICT, badge = when (p.id) {
                Town.TAVERN.id -> tables.takeIf { it > 0 }?.toString()
                Town.RAVEN.id -> post.takeIf { it > 0 }?.toString()
                Town.GATE.id -> calls.takeIf { it > 0 }?.toString()
                else -> null
            })
        } + houses
    }
    if (at !in opened) at = Town.SQUARE.id
    val here = city.plan.byId(at)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val talkHeight = when { !signedIn -> 0.dp; typing -> maxHeight - 88.dp; talkOpen -> maxHeight * 0.56f; else -> 214.dp }
        key(ring) { PanZoom(DpSize(city.w.dp, city.h.dp), vm.cityCam, Offset(here.x, here.y), Modifier.fillMaxSize(), jump, top = 112.dp, bottom = talkHeight) {
            TownScene(sites, remember(city) { roadsOf(city.plan) }, figures, Modifier.fillMaxSize(), framed = false, scale = CITY_SCALE,
                walls = remember(city) { androidx.compose.ui.geometry.Rect(city.left, city.top, city.right, city.bottom) },
                onSite = { walk(it.id) },
                onFigure = { f ->
                    when (f.kind) {
                        Figure.Kind.FOLK -> walk(f.place)
                        Figure.Kind.ME -> dialog = "profile"
                        else -> player = lobby?.players?.firstOrNull { it.handle == f.id }
                    }
                })
        } }

        // ---- above the city: where you are, who is here
        Column(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(cs.surface.copy(alpha = 0.96f), cs.surface.copy(alpha = 0.78f), androidx.compose.ui.graphics.Color.Transparent))).padding(bottom = Gap.xl)) {
            Row(Modifier.fillMaxWidth().padding(start = if (back != null) Gap.xs else Gap.page, end = Gap.s, top = Gap.m), verticalAlignment = Alignment.CenterVertically) {
                if (back != null) IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück", "Back")) }
                Column(Modifier.weight(1f)) {
                    Text("Velthar", style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1)
                    Text(when {
                        !signedIn -> tr("Die Stadt aller Spieler", "The city of all players")
                        lobby == null -> tr("Du gehst durchs Tor …", "Walking in through the gate …")
                        else -> tr("${lobby?.online} in der Stadt · du bist ${here.at}", "${lobby?.online} in the city · you are ${here.at}")
                    }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (signedIn) {
                    IconButton({ people = true }) { Icon(Icons.Default.Groups, tr("Wer ist in der Stadt", "Who is in the city")) }
                    IconButton({ walk(Town.RAVEN.id); if (at == Town.RAVEN.id) sheet = Town.RAVEN.id }) {
                        BadgedBox({ if (post > 0) Badge { Text("$post") } }) { Icon(Icons.Default.Mail, tr("Briefe und Freunde", "Letters and friends")) }
                    }
                    IconButton({ dialog = "profile" }) { Icon(Icons.Default.AccountCircle, tr("Dein Auftritt", "Your look")) }
                }
            }
            failed?.let { Text("📡 $it", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = cs.error, style = MaterialTheme.typography.bodySmall) }
            me?.let { m -> ModerationBanner(m) { scope.launch { runCatching { Multiplayer.ackWarning() }; me = m.copy(warning = "") } } }
        }

        // ---- below: the talk where you stand
        Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().then(if (signedIn) Modifier.height(talkHeight) else Modifier.heightIn(max = maxHeight * 0.62f)),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = cs.surfaceContainer, shadowElevation = 8.dp) {
            if (!signedIn) SignUp(vm, Modifier.fillMaxWidth())
            else Column {
                Row(Modifier.fillMaxWidth().clickable(onClickLabel = if (talkOpen) tr("Kleiner", "Smaller") else tr("Größer", "Larger")) { talkOpen = !talkOpen }
                    .padding(start = Gap.page, end = Gap.xs, top = Gap.xs), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(here.emoji + " " + here.name + ((counts[here.id] ?: 0).takeIf { it > 1 }?.let { tr(" · $it hier", " · $it here") } ?: ""),
                            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (here.id == Town.SQUARE.id) tr("Was du sagst, hört die ganze Stadt.", "The whole city hears what you say.")
                            else tr("Was du sagst, hören alle, die hier stehen.", "Everyone standing here hears what you say."),
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton({ sheet = here.id }, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(tr("Was gibt's hier?", "What's here?"), maxLines = 1) }
                    Icon(if (talkOpen) Icons.Default.ExpandMore else Icons.Default.ExpandLess, null, Modifier.padding(horizontal = 8.dp))
                }
                RoomChat(vm, Multiplayer.talk(here.id), Modifier.weight(1f),
                    onMessage = { h -> scope.launch { runCatching { open(Multiplayer.dm(h).id) }.onFailure { failed = it.message } } },
                    onLine = { m -> if (m.role == "player") bubbles[m.from] = m.text to System.currentTimeMillis() })
            }
        }
    }

    // ---- who is in the city: find someone, walk over
    if (people) ModalBottomSheet({ people = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        var q by remember { mutableStateOf("") }
        val all = lobby?.players.orEmpty().filter { q.isBlank() || it.name.contains(q, true) || it.handle.contains(q, true) }
        Column(Modifier.fillMaxWidth().padding(horizontal = Gap.page)) {
            Text(tr("${lobby?.online ?: 0} in der Stadt", "${lobby?.online ?: 0} in the city"), style = MaterialTheme.typography.headlineSmall)
            Town.RINGS.getOrNull(ring + 1)?.let { next ->
                Text(tr("Velthar wächst mit: ab ${next.from} Spielern öffnen ", "Velthar grows with you: at ${next.from} players ") + next.places.joinToString { it.name } + tr(".", " open up."),
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(vertical = Gap.s), singleLine = true, leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text(tr("Name oder @handle", "Name or @handle")) }, shape = MaterialTheme.shapes.extraLarge)
        }
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = Gap.page, end = Gap.page, bottom = Gap.xl)) {
            // Your district first, then the rest by how full they are.
            val groups = all.groupBy { spot(Town.place(it.at).id) }.toList().sortedWith(compareBy({ it.first != at }, { -(counts[it.first] ?: it.second.size) }))
            if (groups.isEmpty()) item {
                Text(if (q.isBlank()) tr("Gerade ist außer dir niemand da. Sag auf dem Marktplatz Hallo, man hört dich in der ganzen Stadt.", "Nobody else is here right now. Say hi on the market square, the whole city hears it.")
                    else tr("Niemand mit diesem Namen in der Stadt.", "Nobody by that name in the city."), Modifier.padding(vertical = Gap.l), color = cs.onSurfaceVariant)
            }
            groups.forEach { (id, list) ->
                val p = city.plan.byId(id)
                item(key = "h$id") {
                    Row(Modifier.fillMaxWidth().padding(top = Gap.m), verticalAlignment = Alignment.CenterVertically) {
                        Text("${p.emoji} ${p.name} · ${counts[id] ?: list.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        if (id != at) TextButton({ people = false; walk(id) }) { Text(tr("Hingehen", "Go there")) }
                    }
                }
                items(list, key = { it.handle }) { pl ->
                    val friend = pl.handle in friendHandles
                    ListItem(headlineContent = { Text((pl.emoji + " " + pl.name).trim(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text("@" + pl.handle + (if (pl.lfg) tr(" · sucht eine Gruppe", " · looking for a group") else "") + (pl.buddy?.let { tr(" · mit ", " · with ") + (it.emoji + " " + it.name).trim() } ?: ""), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = if (friend) ({ Text(tr("Freund", "Friend"), color = cs.tertiary, style = MaterialTheme.typography.labelMedium) }) else null,
                        modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable { people = false; player = pl })
                }
            }
        }
    }

    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    fun run(block: suspend () -> Unit) = scope.launch {
        busy = true; err = null
        try { block(); dialog = null; player = null } catch (e: Exception) { err = e.message }
        busy = false
    }
    val close = { dialog = null; err = null }

    // ---- what a place is for
    sheet?.let { id ->
        val place = Town.place(id)
        val here = lobby?.players.orEmpty().filter { spot(Town.place(it.at).id) == id }
        ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                // The place from within: the townsfolk who work here and everyone who stands here right now.
                RoomScene(if (id == Town.HOME.id) Room.WOODS else roomOf(id, lookOf(place)), figures.filter { it.place == id }.map { it.copy(says = null) },
                    Modifier.fillMaxWidth().height(156.dp), seed = id.hashCode())
                Text(place.label, style = MaterialTheme.typography.headlineSmall)
                Text(Town.purpose(id), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                Town.folkAt(id).forEach { f ->
                    Text("${f.emoji} ${f.name}, ${f.job}: " + tr("„", "“") + f.line(now / 60_000) + tr("“", "”"), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                }
                if (here.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Gerade hier:", "Here now:"), style = MaterialTheme.typography.labelLarge)
                    here.forEach { p -> AssistChip({ sheet = null; player = p }, label = { Text((p.emoji + " " + p.name).trim(), maxLines = 1) }) }
                }
                if (!signedIn && id !in setOf(Town.MASKS.id, Town.HOME.id, Town.GARDEN.id))
                    Text(tr("Um mitzumachen, brauchst du ein Konto. Leg es unten an, das dauert zehn Sekunden.", "To join in you need an account. Create one below, it takes ten seconds."), color = cs.primary)
                when (id) {
                    Town.TAVERN.id -> if (signedIn) SwitchRow(tr("Ich suche eine Gruppe", "I'm looking for a group"), lobby?.me?.lfg == true) { v ->
                        scope.launch { runCatching { lobby?.me?.let { p -> lobby = lobby?.copy(me = Multiplayer.updateProfile(p.name, p.bio, v, myTags)) } }.onFailure { failed = it.message } }
                    }
                    Town.GATE.id -> {
                        if (signedIn) Button({ sheet = null; dialog = "adventure" }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Groups, null); Spacer(Modifier.width(6.dp)); Text(tr("Gemeinsames Abenteuer beginnen", "Start a shared adventure")) }
                        FilledTonalButton({ sheet = null; go(Screen.NewStory) }, Modifier.fillMaxWidth()) { Icon(Icons.Default.AutoStories, null); Spacer(Modifier.width(6.dp)); Text(tr("Eigene Story beginnen", "Start a story of your own")) }
                        rooms.filter { it.adventure }.take(4).forEach { r -> RoomRow(r, unread = unreadOf(r)) { sheet = null; open(r.id) } }
                    }
                    Town.RAVEN.id -> if (signedIn) {
                        friends.incoming.forEach { p ->
                            PlayerCard(p, myTags, { sheet = null; player = p }) {
                                TextButton({ scope.launch { runCatching { Multiplayer.decline(p.handle); friends = Multiplayer.friends() } } }) { Text(tr("Nein", "Decline")) }
                                FilledTonalButton({ scope.launch { runCatching { Multiplayer.accept(p.handle); friends = Multiplayer.friends() } } }) { Text(tr("Annehmen", "Accept")) }
                            }
                        }
                        if (friends.friends.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Freunde:", "Friends:"), style = MaterialTheme.typography.labelLarge)
                            friends.friends.forEach { p -> AssistChip({ sheet = null; player = p }, label = { Text((if (p.online) "🟢 " else "") + p.name, maxLines = 1) }) }
                        }
                    }
                    Town.MASKS.id -> Button({ sheet = null; go(Screen.Community) }, Modifier.fillMaxWidth()) { Text(tr("Figuren ansehen", "Browse characters")) }
                    Town.HOME.id -> {
                        val mates = vm.lifeMates.size
                        if (mates > 0) Text(tr("$mates Begleiter leben dort ihren Tag.", "$mates companions are living their day there."), style = MaterialTheme.typography.bodyMedium)
                        Button({ sheet = null; goHome() }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Home, null); Spacer(Modifier.width(6.dp)); Text(tr("Nach Hause gehen", "Go home")) }
                    }
                }
            }
            // The lists bring their own padding and take the room that is left.
            if (signedIn) when (id) {
                Town.SQUARE.id -> PlayersTab(lobby, friends, myTags, Modifier.weight(1f, fill = false), onPick = { sheet = null; player = it },
                    onAnswer = { h, yes -> scope.launch { runCatching { if (yes) Multiplayer.accept(h) else Multiplayer.decline(h); friends = Multiplayer.friends() }.onFailure { failed = it.message } } })
                Town.TAVERN.id -> AdventuresTab(lobby, rooms.filter { it.adventure }, Modifier.weight(1f, fill = false), onNew = { sheet = null; dialog = "adventure" }, open = { sheet = null; open(it) })
                Town.RAVEN.id -> ChatsTab(vm, rooms.filter { !it.adventure }, Modifier.weight(1f, fill = false), onNew = { sheet = null; dialog = "dm" }, open = { sheet = null; open(it) })
            }
            Spacer(Modifier.height(Gap.xl))
        }
    }

    when (dialog) {
        "dm" -> {
            var handle by remember { mutableStateOf("") }
            AlertDialog(close, title = { Text(tr("Wem schreiben?", "Message whom?")) },
                text = { Column {
                    OutlinedTextField(handle, { handle = it }, singleLine = true, label = { Text("@handle") })
                    err?.let { Text(it, color = cs.error) }
                } },
                confirmButton = { TextButton({ run { open(Multiplayer.dm(handle).id) } }, enabled = !busy && handle.isNotBlank()) { Text(tr("Öffnen", "Open")) } },
                dismissButton = { TextButton(close) { Text(tr("Abbrechen", "Cancel")) } })
        }
        "adventure" -> {
            var title by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
            var premise by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
            var invite by remember { mutableStateOf(player?.let { "@" + it.handle } ?: "") }
            var public by remember { mutableStateOf(true) }
            AlertDialog(close, title = { Text(tr("Neues Abenteuer", "New adventure")) },
                text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PartyBooks(title) { title = it.title; premise = it.hook }
                    OutlinedTextField(title, { title = it }, singleLine = true, label = { Text(tr("Titel", "Title")) })
                    OutlinedTextField(premise, { premise = it }, minLines = 2, maxLines = 6, label = { Text(tr("Worum geht's? (optional)", "What's it about? (optional)")) })
                    OutlinedTextField(invite, { invite = it }, singleLine = true, label = { Text(tr("Einladen: @ana, @ben", "Invite: @ana, @ben")) })
                    SwitchRow(tr("Offener Tisch in der Taverne (jeder kann dazu)", "Open table in the tavern (anyone can join)"), public) { public = it }
                    err?.let { Text(it, color = cs.error) }
                } },
                confirmButton = { TextButton({ run { open(Multiplayer.adventure(title.trim(), premise.trim(), Multiplayer.handles(invite), public).id) } }, enabled = !busy && title.isNotBlank()) { Text(tr("Los", "Start")) } },
                dismissButton = { TextButton(close) { Text(tr("Abbrechen", "Cancel")) } })
        }
        "profile" -> {
            val card = lobby?.me
            val mates = vm.lifeMates
            var name by remember { mutableStateOf(card?.name ?: st.mpName) }
            var bio by remember { mutableStateOf(card?.bio ?: "") }
            var lfg by remember { mutableStateOf(card?.lfg ?: false) }
            var face by remember { mutableStateOf(card?.emoji ?: "") }
            var buddyId by remember { mutableStateOf(mates.firstOrNull { it.name.callName() == card?.buddy?.name }?.id) }
            AlertDialog(close, title = { Text("@" + st.mpHandle) },
                text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(40) }, singleLine = true, label = { Text(tr("Anzeigename", "Display name")) })
                    OutlinedTextField(bio, { bio = it.take(160) }, minLines = 2, label = { Text(tr("Über dich (was spielst du gern?)", "About you (what do you like to play?)")) })
                    Text(tr("Dein Gesicht in der Stadt", "Your face in town"), style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FACES.forEach { e -> FilterChip(face == e, { face = if (face == e) "" else e }, label = { Text(e, fontSize = 18.sp) }) }
                    }
                    if (mates.isNotEmpty()) {
                        Text(tr("Wer begleitet dich? Alle sehen Vorname und Emoji, sonst nichts.", "Who walks with you? Everyone sees first name and emoji, nothing else."), style = MaterialTheme.typography.labelLarge)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(buddyId == null, { buddyId = null }, label = { Text(tr("Niemand", "Nobody")) })
                            mates.forEach { c -> FilterChip(buddyId == c.id, { buddyId = c.id }, label = { Text((c.emoji + " " + c.name.callName()).trim()) }) }
                        }
                    }
                    SwitchRow(tr("Suche Gruppe", "Looking for a group"), lfg) { lfg = it }
                    err?.let { Text(it, color = cs.error) }
                    TextButton({ err = null; dialog = "delete" }) { Text(tr("Konto löschen", "Delete account"), color = cs.error) }
                } },
                confirmButton = { TextButton({ run {
                    val b = mates.firstOrNull { it.id == buddyId }
                    val p = Multiplayer.updateProfile(name.trim(), bio.trim(), lfg, myTags, emoji = face,
                        buddy = b?.let { Multiplayer.Buddy(it.name.callName().take(30), it.emoji) }, noBuddy = b == null)
                    vm.updateSettings { it.copy(mpName = p.name) }
                    lobby = lobby?.copy(me = p)
                } }, enabled = !busy) { Text(tr("Speichern", "Save")) } },
                dismissButton = { TextButton(close) { Text(tr("Abbrechen", "Cancel")) } })
        }
        "delete" -> AlertDialog(close, title = { Text(tr("Konto löschen?", "Delete account?")) },
            text = { Text(tr("Du verlässt alle Gespräche und Abenteuer. @${st.mpHandle} wird wieder frei. Das lässt sich nicht rückgängig machen.",
                "You leave every conversation and adventure, and @${st.mpHandle} becomes free again. This can't be undone.") + (err?.let { "\n\n$it" } ?: "")) },
            confirmButton = { TextButton({ run { Multiplayer.deleteAccount(); vm.mpSignOut() } }, enabled = !busy) { Text(tr("Löschen", "Delete")) } },
            dismissButton = { TextButton(close) { Text(tr("Abbrechen", "Cancel")) } })
    }
    player?.takeIf { dialog == null }?.let { p ->
        val mine = rooms.filter { it.adventure && it.members.none { m -> m.handle == p.handle } }
        AlertDialog({ player = null; err = null }, title = { Text((p.emoji + " " + p.name).trim() + "  @" + p.handle) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (p.bio.isNotBlank()) Text(p.bio, fontStyle = FontStyle.Italic)
                Text("${Town.place(p.at).emoji} " + Town.place(p.at).at + (p.buddy?.let { tr(" · mit ", " · with ") + (it.emoji + " " + it.name).trim() } ?: ""), color = cs.onSurfaceVariant)
                if (p.lfg) Text(tr("🎲 Sucht eine Gruppe", "🎲 Looking for a group"), color = cs.primary)
                Multiplayer.shared(myTags, p.tags).takeIf { it.isNotEmpty() }?.let { Text(tr("Ihr mögt beide: ", "You both like: ") + it.joinToString { t -> app.velthar.data.label(t) }) }
                when {
                    friends.friends.any { it.handle == p.handle } -> TextButton({ run { Multiplayer.unfriend(p.handle); friends = Multiplayer.friends() } }, enabled = !busy) { Text(tr("Freundschaft beenden", "Remove friend")) }
                    p.handle in friends.outgoing -> Text(tr("✉️ Freundschaftsanfrage gesendet", "✉️ Friend request sent"), color = cs.onSurfaceVariant)
                    else -> TextButton({ run { Multiplayer.befriend(p.handle); friends = Multiplayer.friends() } }, enabled = !busy) { Text(tr("🤝 Als Freund hinzufügen", "🤝 Add friend")) }
                }
                Liking(p.name, app.velthar.game.Regard.of(vm.profile, p.handle)) { vm.setRegard(p.handle, p.name, it) }
                Text(tr("Nur für dich und deine Begleiter.", "Only for you and your companions."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                if (mine.isNotEmpty()) Text(tr("In ein Abenteuer einladen:", "Invite to an adventure:"), style = MaterialTheme.typography.labelLarge)
                mine.take(4).forEach { r -> TextButton({ run { Multiplayer.invite(r.id, p.handle) } }, enabled = !busy) { Text("⚔️ " + r.title, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
                TextButton({ dialog = "adventure" }) { Text(tr("➕ Neues Abenteuer mit ${p.name}", "➕ New adventure with ${p.name}")) }
                TextButton({ run { Multiplayer.block(p.handle) } }, enabled = !busy) { Text(tr("Blockieren", "Block"), color = cs.error) }
                err?.let { Text(it, color = cs.error) }
            } },
            confirmButton = { TextButton({ run { open(Multiplayer.dm(p.handle).id) } }, enabled = !busy) { Text(tr("Schreiben", "Message")) } },
            dismissButton = { TextButton({ player = null }) { Text(tr("Schließen", "Close")) } })
    }
}

/** A handle made of a name: "Jörg Müßig" becomes joerg_muessig. Empty when nothing of the name can be used. */
internal fun handleFrom(name: String): String { val h = listOf("ä" to "ae", "ö" to "oe", "ü" to "ue", "ß" to "ss").fold(name.trim().lowercase()) { a, (x, y) -> a.replace(x, y) }
    val plain = java.text.Normalizer.normalize(h, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), "_").trim('_').take(20).trim('_')
    return if (plain.length in 1..2) plain + "_velthar" else plain }

@Composable
private fun SignUp(vm: AppViewModel, modifier: Modifier) {
    var name by remember { mutableStateOf(vm.profile.name) }
    var own by remember { mutableStateOf<String?>(null) }; val handle = own ?: handleFrom(name)   // follows the name until somebody writes one of their own
    var asked by remember { mutableStateOf(false) }
    var from by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr("🤝 Komm in die Stadt", "🤝 Step into town"), style = MaterialTheme.typography.headlineSmall)
        listOf("💬" to tr("Auf dem Marktplatz reden", "Talk on the square"), "⚔️" to tr("Zusammen auf Abenteuer", "Shared adventures"), "✉️" to tr("Briefe an Freunde", "Letters to friends")).forEach { (e, t) ->
            Row(verticalAlignment = Alignment.CenterVertically) { Text(e, fontSize = 20.sp); Spacer(Modifier.width(12.dp)); Text(t, style = MaterialTheme.typography.bodyLarge) } }
        OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Dein Name in der Stadt", "Your name in town")) }, shape = MaterialTheme.shapes.large)
        OutlinedTextField(handle, { own = it.lowercase().filter { c -> c in 'a'..'z' || c in '0'..'9' || c == '_' }.take(20) }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.large,
            label = { Text(tr("So finden dich Freunde", "How friends find you")) }, prefix = { Text("@") }, supportingText = { Text(tr("Kleine Buchstaben, Zahlen und _, mindestens 3", "Small letters, numbers and _, at least 3")) })
        if (!asked) TextButton({ asked = true }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(tr("Hat dich jemand geschickt?", "Did somebody send you?")) }
        else OutlinedTextField(from, { from = it.trim().take(21) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Wer hat dich geschickt?", "Who sent you?")) }, shape = MaterialTheme.shapes.large,
            placeholder = { Text("@name") }, supportingText = { Text(tr("Diese Person bekommt dafür ${app.velthar.data.RECOMMEND_COINS} Münzen.", "That player gets ${app.velthar.data.RECOMMEND_COINS} coins for it.")) })
        err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button({
            scope.launch {
                busy = true; err = null
                try {
                    vm.mpSignIn(Multiplayer.register(handle, name.ifBlank { handle }))
                    // The account stands either way; a wrong name can be corrected under the coins.
                    if (from.length >= 3) sentBy(from)?.let { vm.error = tr("Dein Konto steht. Die Empfehlung ging nicht durch: $it Du kannst sie bei den Münzen nachtragen.", "Your account is ready. The recommendation didn't go through: $it You can add it later under coins.") }
                } catch (e: Exception) { err = e.message }
                busy = false
            }
        }, enabled = !busy && handle.length >= 3, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("In die Stadt gehen", "Enter the town"), style = MaterialTheme.typography.titleMedium) }
        Text(tr("Ohne E-Mail und ohne Passwort: Dein Konto lebt in dieser App.", "No e-mail, no password: your account lives in this app."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(tr("Sei freundlich. Gemeldete Nachrichten prüft eine KI sofort; wer wiederholt gegen die Regeln verstößt, wird gesperrt.",
            "Be kind. Reported messages are checked by an AI at once; repeated rule breaking gets an account banned."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ModerationBanner(me: Multiplayer.Me, onOk: () -> Unit) {
    val muted = me.mutedUntil > System.currentTimeMillis()
    if (me.warning.isBlank() && !muted) return
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("⚠️ Hinweis der Moderation", "⚠️ From the moderators"), style = MaterialTheme.typography.labelLarge)
                if (me.warning.isNotBlank()) Text(me.warning, style = MaterialTheme.typography.bodyMedium)
                if (muted) Text(tr("Du kannst bis ", "You can't write until ") + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(me.mutedUntil)) +
                    tr(" nicht schreiben.", "."), style = MaterialTheme.typography.bodyMedium)
            }
            if (me.warning.isNotBlank()) TextButton(onOk) { Text("OK") }
        }
    }
}

@Composable
private fun PlayersTab(lobby: Multiplayer.Lobby?, friends: Multiplayer.Friends, myTags: Set<String>, modifier: Modifier,
                       onPick: (Multiplayer.Player) -> Unit, onAnswer: (String, Boolean) -> Unit) {
    val friendHandles = friends.friends.map { it.handle }.toSet()
    // People who like what you like come first; then whoever is looking for a group.
    val others = lobby?.players.orEmpty().filter { it.handle !in friendHandles }
        .sortedWith(compareByDescending<Multiplayer.Player> { Multiplayer.shared(myTags, it.tags).size }.thenByDescending { it.lfg })
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (friends.incoming.isNotEmpty()) {
            item { SectionTitle(tr("Freundschaftsanfragen", "Friend requests")) }
            items(friends.incoming, key = { "r" + it.handle }) { p ->
                PlayerCard(p, myTags, { onPick(p) }) {
                    TextButton({ onAnswer(p.handle, false) }) { Text(tr("Nein", "Decline")) }
                    FilledTonalButton({ onAnswer(p.handle, true) }) { Text(tr("Annehmen", "Accept")) }
                }
            }
        }
        if (friends.friends.isNotEmpty()) {
            item { SectionTitle(tr("Freunde", "Friends")) }
            items(friends.friends, key = { "f" + it.handle }) { p -> PlayerCard(p, myTags, { onPick(p) }) }
        }
        item { SectionTitle(tr("Gerade in der Stadt", "In town now")) }
        if (lobby == null) item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { LoadingIndicator() } }
        else if (others.isEmpty()) item {
            Text(tr("Gerade ist sonst niemand in der Stadt. Sag etwas auf dem Marktplatz oder mach in der Taverne einen offenen Tisch auf, dann finden dich andere.",
                "Nobody else is in town right now. Say something on the square or open a table in the tavern so others can find you."), style = MaterialTheme.typography.bodyMedium)
        }
        items(others, key = { it.handle }) { p -> PlayerCard(p, myTags, { onPick(p) }) }
    }
}

@Composable
private fun PlayerCard(p: Multiplayer.Player, myTags: Set<String>, onClick: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    val shared = Multiplayer.shared(myTags, p.tags); val liked = LocalRegard.current[p.handle] ?: 0
    Card(onClick = onClick, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Avatar(p.name, cs.secondaryContainer, p.emoji.ifBlank { p.name.take(1).uppercase() })
                if (p.online) Box(Modifier.size(12.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color(0xFF3FA34D)))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("@" + p.handle + (if (p.online) " · " + Town.place(p.at).label else "") + if (p.bio.isNotBlank()) " · " + p.bio else "", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (shared.isNotEmpty()) Text("✨ " + shared.take(3).joinToString { app.velthar.data.label(it) }, style = MaterialTheme.typography.labelMedium, color = cs.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (liked != 0) Text(app.velthar.game.Regard.face(liked), Modifier.padding(horizontal = Gap.xs), style = MaterialTheme.typography.titleMedium)
            if (p.lfg) StatPill(tr("🎲 sucht Gruppe", "🎲 LFG"))
            actions()
        }
    }
}

@Composable
private fun AdventuresTab(lobby: Multiplayer.Lobby?, mine: List<Multiplayer.Room>, modifier: Modifier, onNew: () -> Unit, open: (String) -> Unit) {
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Button(onNew, Modifier.fillMaxWidth()) { Icon(Icons.Default.Explore, null); Spacer(Modifier.width(6.dp)); Text(tr("Neues Abenteuer", "New adventure")) } }
        item { SectionTitle(tr("Offen – mach mit", "Open – join in")) }
        val open2 = lobby?.adventures.orEmpty()
        if (open2.isEmpty()) item { Text(tr("Gerade sucht kein Abenteuer Mitspieler. Starte selbst eins und lass es offen.", "No adventure is looking for players right now. Start one and leave it open."), style = MaterialTheme.typography.bodyMedium) }
        items(open2, key = { "o" + it.id }) { r -> RoomRow(r, unread = false, subtitle = "${r.members.size}/6 · " + r.members.joinToString { it.name } + if (r.premise.isNotBlank()) " · " + r.premise else "") { open(r.id) } }
        if (mine.isNotEmpty()) item { SectionTitle(tr("Deine Abenteuer", "Your adventures")) }
        items(mine, key = { "m" + it.id }) { r -> RoomRow(r, unread = false) { open(r.id) } }
    }
}

@Composable
private fun ChatsTab(vm: AppViewModel, rooms: List<Multiplayer.Room>, modifier: Modifier, onNew: () -> Unit, open: (String) -> Unit) {
    val st = vm.data.settings
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(tr("Du bist ", "You are ") + "${st.mpName} · @${st.mpHandle}", style = MaterialTheme.typography.titleMedium)
            FilledTonalButton(onNew, Modifier.padding(top = 8.dp)) { Icon(Icons.Default.Chat, null); Spacer(Modifier.width(6.dp)); Text(tr("Jemandem schreiben", "Message someone")) }
        }
        if (rooms.isEmpty()) item {
            Text(tr("Noch keine Briefe. Tipp in der Stadt jemanden an und schreib ihm.", "No letters yet. Tap someone in town and write to them."),
                Modifier.padding(vertical = 24.dp), style = MaterialTheme.typography.bodyMedium)
        }
        items(rooms, key = { it.id }) { r ->
            val last = r.last?.let { m -> when { m.role == "narrator" -> "📜 "; m.role == "system" -> ""; m.from == st.mpHandle -> tr("Du: ", "You: "); r.adventure -> r.nameOf(m.from) + ": "; else -> "" } + (if (m.role == "player") Checks.lineOf(m.text).first else m.text) }
            RoomRow(r, unread = r.seq > (st.mpSeen[r.id] ?: 0) && r.last?.from != st.mpHandle, subtitle = last) { open(r.id) }
        }
    }
}

@Composable
private fun Avatar(name: String, bg: androidx.compose.ui.graphics.Color, text: String = name.take(1).uppercase()) =
    Box(Modifier.size(44.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { Text(text, fontSize = 20.sp) }

@Composable
internal fun RoomRow(r: Multiplayer.Room, unread: Boolean, subtitle: String? = null, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(onClick = onClick, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (r.adventure) Box(Modifier.size(56.dp, 64.dp).clip(RoundedCornerShape(12.dp))) { ScenePainting(remember(r.title, r.premise) { viewOf(r) }, Modifier.fillMaxSize()) }
            else Avatar(r.title, cs.secondaryContainer, r.nameOf(r.title).take(1).uppercase())
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (r.adventure) r.title else r.nameOf(r.title), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (unread) FontWeight.Bold else null)
                Text(subtitle ?: r.members.joinToString { it.name }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (unread) Box(Modifier.size(10.dp).clip(CircleShape).background(cs.primary))
        }
    }
}

@Composable
fun RoomScreen(vm: AppViewModel, id: String, back: () -> Unit, go: (Screen) -> Unit = {}) {
    var met by remember { mutableStateOf<Pair<app.velthar.data.Story, String>?>(null) }; var asking by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("…") }
    var room by remember { mutableStateOf<Multiplayer.Room?>(null) }
    var inviting by remember { mutableStateOf(false) }
    var heroing by remember { mutableStateOf(false) }
    var recap by remember { mutableStateOf<String?>(null) }; var menu by remember { mutableStateOf(false) }; var leaving by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current; var here by remember { mutableStateOf(true) }; DisposableEffect(id) { onDispose { here = false } }   // a book that is ready after you left stays shut
    val scope = rememberCoroutineScope()
    val me = vm.data.settings.mpHandle
    val r = room; var stage by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    Scaffolded(title, back, actions = {
        if (r?.adventure == true && r.members.any { it.handle == me }) {
            IconButton({ heroing = true }) { Icon(Icons.Default.Shield, tr("Deine Figur", "Your hero")) }
            IconButton({ inviting = true }) { Icon(Icons.Default.PersonAdd, tr("Einladen", "Invite")) }
            Box { IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text(tr("Was ist passiert?", "Catch me up")) }, { menu = false; recap = "…"
                        scope.launch { recap = runCatching { vm.catchUp(id) }.getOrElse { tr("Klappte nicht: ", "Didn't work: ") + it.message } } }, leadingIcon = { Icon(Icons.Default.History, null) })
                    DropdownMenuItem({ Text(tr("Wen ihr getroffen habt", "Who you met")) }, { menu = false; asking = true
                        scope.launch { try { met = vm.mpMet(id) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { if (asking) recap = tr("Klappte nicht: ", "Didn't work: ") + e.message; asking = false } } }, enabled = !asking, leadingIcon = { Icon(Icons.Default.Groups, null) })
                    val music = vm.data.settings.music; val scene = vm.data.settings.sceneBanner
                    DropdownMenuItem({ Text(if (music) tr("Musik aus", "Music off") else tr("Musik an", "Music on")) }, { menu = false; vm.updateSettings { it.copy(music = !music) } }, leadingIcon = { Icon(if (music) Icons.Default.MusicOff else Icons.Default.MusicNote, null) })
                    SceneSoundItem(vm) { menu = false }
                    DropdownMenuItem({ Text(if (scene) tr("Szenenbild oben ausblenden", "Hide the scene at the top") else tr("Szenenbild oben zeigen", "Show the scene at the top")) }, { menu = false; vm.updateSettings { it.copy(sceneBanner = !scene) } }, leadingIcon = { Icon(Icons.Default.Landscape, null) })
                    DropdownMenuItem({ Text(tr("Als Buch (PDF)", "As a book (PDF)")) }, { menu = false
                        scope.launch { runCatching { vm.bookOf(id, { here }) { BookPrint.share(ctx, it) } }.onFailure { recap = tr("Klappte nicht: ", "Didn't work: ") + it.message } } }, enabled = !vm.binding, leadingIcon = { Icon(Icons.Default.ImportContacts, null) })
                    DropdownMenuItem({ Text(tr("Verlassen", "Leave")) }, { menu = false; leaving = true }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, null, tint = MaterialTheme.colorScheme.error) })
                } }
        }
    }) { pad ->
        RoomChat(vm, id, Modifier.padding(pad).fillMaxSize(), onRoom = { room = it; title = if (it.adventure) it.title else it.nameOf(it.title) }, onStage = { stage = it })
    }
    stage?.invoke()
    if (leaving) AlertDialog({ leaving = false }, title = { Text(tr("Abenteuer verlassen?", "Leave the adventure?")) },
        text = { Text(if ((r?.members?.size ?: 2) <= 1) tr("Du bist die letzte Person hier. Mit dir verschwindet auch die Geschichte.", "You are the last one here. The story goes when you go.") else tr("Die anderen spielen ohne dich weiter. Zurück kommst du nur, wenn das Abenteuer offen ist oder dich jemand einlädt.", "The others play on without you. You can only come back if the adventure is open or somebody invites you.")) },
        confirmButton = { TextButton({ leaving = false; scope.launch { runCatching { Multiplayer.leave(id) }.onSuccess { back() }.onFailure { recap = tr("Klappte nicht: ", "Didn't work: ") + it.message } } }) { Text(tr("Verlassen", "Leave"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ leaving = false }) { Text(tr("Bleiben", "Stay")) } })
    if (inviting) {
        var handle by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog({ inviting = false }, title = { Text(tr("Mitspieler einladen", "Invite a player")) },
            text = { Column { OutlinedTextField(handle, { handle = it }, singleLine = true, label = { Text("@handle") }); err?.let { Text(it, color = MaterialTheme.colorScheme.error) } } },
            confirmButton = { TextButton({ scope.launch { try { room = Multiplayer.invite(id, handle); inviting = false } catch (e: Exception) { err = e.message } } }) { Text(tr("Einladen", "Invite")) } },
            dismissButton = { TextButton({ inviting = false }) { Text(tr("Abbrechen", "Cancel")) } })
    }
    if (heroing && r != null) {
        // Your own player character is the natural hero; you can write anything else instead.
        val pc = vm.playerCharacter
        var hero by remember { mutableStateOf(r.heroes[me]?.let { Multiplayer.heroOf(it).first } ?: pc?.let { listOf(it.name, it.tagline).filter(String::isNotBlank).joinToString(", ") } ?: "") }
        val friends = vm.profile.characters.filter { !it.isPlayer && !it.dead && it.canDm }
        var along by remember { mutableStateOf(r.heroes[me]?.let { Multiplayer.heroOf(it).second }?.let { l -> friends.firstOrNull { l == it.name || l.startsWith(it.name + ",") } }?.id) }
        var err by remember { mutableStateOf<String?>(null) }
        var feels by remember { mutableStateOf(r.members.filter { it.handle != me }.associate { it.handle to app.velthar.game.Regard.of(vm.profile, it.handle) }) }
        var show by remember { mutableStateOf(app.velthar.game.Regard.shown(r.heroes[me].orEmpty()).isNotEmpty()) }
        AlertDialog({ heroing = false }, title = { Text(tr("Wen spielst du?", "Who do you play?")) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Der Erzähler kennt dann deine Figur.", "The narrator will know your character."), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(hero, { hero = it.take(300) }, minLines = 2, label = { Text(tr("Name, Art, Besonderheit", "Name, kind, what stands out")) })
                if (friends.isNotEmpty()) TakeAlong(friends, along) { along = it }
                PlayModeChoice(vm)
                HeroFeelings(r, me, feels, show, { show = it }) { h, v -> feels = feels + (h to v) }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } },
            confirmButton = { TextButton({ scope.launch { try { feels.forEach { (h, v) -> if (v != app.velthar.game.Regard.of(vm.profile, h)) vm.setRegard(h, r.nameOf(h), v) }
                room = Multiplayer.hero(id, Multiplayer.heroLine(hero, friends.firstOrNull { it.id == along }, if (show) app.velthar.game.Regard.tail(vm.profile, feels.keys.toList()) else "")); heroing = false } catch (e: Exception) { err = e.message } } }) { Text(tr("Speichern", "Save")) } },
            dismissButton = { TextButton({ heroing = false }) { Text(tr("Abbrechen", "Cancel")) } })
    }
    if (asking) AlertDialog({ asking = false; met = null }, title = { Text(tr("Wen ihr getroffen habt", "Who you met")) },
        text = { val m = met; if (m == null) LoadingIndicator() else if (app.velthar.game.Met.people(m.first, vm.profile).isEmpty()) Text(tr("Bisher hat sich hier noch niemand vorgestellt.", "Nobody has introduced themselves here yet."))
            else Column(Modifier.verticalScroll(rememberScrollState())) { MetPeople(vm, m.first, 6, { asking = false; met = null; go(Screen.Chat(it)) }, me = m.second, title = false) } },
        confirmButton = { TextButton({ asking = false; met = null }) { Text(tr("Schließen", "Close")) } })
    recap?.let { text ->
        AlertDialog({ recap = null }, title = { Text(tr("Bisher …", "So far …")) },
            text = { if (text == "…") LoadingIndicator() else Text(text) },
            confirmButton = { TextButton({ recap = null }) { Text("OK") } })
    }
}

/** "Previously", for everybody in the adventure: whose move it was stands in front of it. */
@Composable
internal fun RoomRecap(r: Multiplayer.Room, msgs: List<Multiplayer.Msg>, onLine: (Int) -> Unit, onClose: () -> Unit) { val kept = remember(msgs.size) { app.velthar.game.StoryBook.kept(msgs) }
    val place = remember(r.premise, msgs.size) { placeOf(r.premise, msgs) }
    RecapCard(remember(msgs.size) { app.velthar.game.Recap.of(app.velthar.game.StoryBook.ofRoom(r, msgs)) }, { p -> kept.getOrNull(p)?.let { onLine(it.seq) } }, onClose) {
        place?.let { (room, night, weather) -> RoomScene(room, emptyList(), Modifier.matchParentSize(), seed = Math.floorMod(r.id.hashCode(), 10_000), night = night, weather = weather) } } }

/**
 * One room's lines plus the input bar: the town chat under the map, and every letter and adventure.
 * Long-press someone else's line to report it, block them or (in the town chat) message them.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoomChat(vm: AppViewModel, id: String, modifier: Modifier, onRoom: (Multiplayer.Room) -> Unit = {}, onMessage: ((String) -> Unit)? = null,
                     onLine: ((Multiplayer.Msg) -> Unit)? = null, onStage: (((@Composable () -> Unit)?) -> Unit)? = null) {
    val me = vm.data.settings.mpHandle
    var room by remember { mutableStateOf<Multiplayer.Room?>(null) }
    val msgs = remember(id) { mutableStateListOf<Multiplayer.Msg>() }
    val key = if (onMessage != null) "town" else "room:$id"   // in town the line you are writing walks along
    var bag by remember { mutableStateOf(false) }; var input by remember(key) { mutableStateOf(vm.drafts[key].orEmpty()) }; LaunchedEffect(key, input) { vm.draft(key, input) }
    // Dice for a risky move: chosen by the player, thrown when the line is sent. A line that didn't get through keeps its roll.
    var check by remember { mutableStateOf<Checks.Check?>(null) }; var thrown by remember { mutableStateOf<app.velthar.data.Roll?>(null) }; var choosing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<Multiplayer.Msg?>(null) }; var reporting by remember { mutableStateOf(true) }   // a page of the story first offers what one does with a page
    var ideas by remember { mutableStateOf<List<String>>(emptyList()) }; var musing by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current; ShareWhenDone(vm)
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val narrating = id in vm.mpNarrating

    suspend fun poll() {
        val p = Multiplayer.room(id, msgs.lastOrNull()?.seq ?: 0)
        val known = room != null   // everything after the first load is new
        room = p.room; onRoom(p.room)
        // A line removed by moderation after we got it comes back changed only on a full reload; new lines are appended.
        p.msgs.filter { m -> msgs.none { it.seq == m.seq } }.let { fresh ->
            if (fresh.isNotEmpty()) { msgs.addAll(fresh); msgs.sortBy { m -> m.seq } }
            if (known && fresh.any { it.role == "narrator" }) vm.sfx(app.velthar.ai.Sfx.PAGE)
            if (known) fresh.forEach { onLine?.invoke(it) }   // lines that arrive while you watch: speech bubbles in town
        }
        vm.mpSeen(id, p.room.seq)
    }
    LaunchedEffect(id) {
        var first = true
        while (true) {
            try {
                poll(); failed = null
                // A fresh adventure: the one who started it gets the opening scene written.
                val r = room
                if (first && r != null && r.adventure && msgs.none { it.role == "narrator" } && msgs.firstOrNull()?.from == me) vm.narrateTogether(r)
            } catch (e: Exception) { failed = e.message }
            first = false
            delay(2_500)
        }
    }
    // The newest line stays in view, also when the keyboard or the town above changes how much room the chat has.
    val viewport by remember { derivedStateOf { list.layoutInfo.viewportSize.height } }
    LaunchedEffect(msgs.size, viewport) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.lastIndex) }

    LaunchedEffect(msgs.lastOrNull { it.role == "narrator" }?.seq) { ideas = emptyList() }   // moves for a scene that has passed

    val r = room; val adventure = r?.adventure == true
    fun mine() = msgs.filter { it.role == "player" && it.from == me }.map { app.velthar.data.ChatMessage("user", it.text) }
    var casting by remember { mutableStateOf(false) }
    // By the rulebook, if you want: your sheet is worked out from the lines everybody sees.
    val byBook = adventure && app.velthar.game.PlayMode.of(vm.data.settings) == app.velthar.game.PlayMode.YES; var put by remember(id) { mutableStateOf(app.velthar.game.Party.Put()) }; var sheetOpen by remember { mutableStateOf(false) }
    val table = remember(id, byBook, msgs.size) { if (byBook) app.velthar.game.Party.table(id, msgs.toList()) else null }
    val bow = table?.let { app.velthar.game.Party.with(it.of(me), put, id, me, it.at(me)) }
    fun setBow(f: (app.velthar.data.Sheet) -> app.velthar.data.Sheet) { bow?.let(f)?.let { put = app.velthar.game.Party.Put(it.spark, it.push, it.card.isNotBlank()) } }
    fun send(plain: String) {
        val magic = if (r?.adventure == true && check == null) app.velthar.game.Spells.castIn(plain, vm.profile)?.let { app.velthar.game.Spells.check(it, mine()) } else null; // Whether somebody wants to be close is never thrown for.
        val roll = thrown ?: (check ?: magic)?.takeIf { r?.adventure == true && !app.velthar.game.Embers.near(plain) }?.let { app.velthar.game.PenPaper.on(it, bow) }?.let { c -> Checks.roll(c, vm.profile.skills, on = vm.worn).let { if (c.twice) it.copy(die = maxOf(it.die, kotlin.random.Random.nextInt(1, 21))) else it } }
        val text = (roll?.let { Checks.line(plain, it) } ?: plain).let { if (byBook) app.velthar.game.Party.mark(it, put) else it }
        input = ""; thrown = roll
        scope.launch {
            try {
                Multiplayer.say(id, text); if (roll != null) vm.sfx(app.velthar.ai.Sfx.DICE); thrown = null; check = null; put = app.velthar.game.Party.Put(); poll()
                room?.takeIf { it.adventure }?.let { vm.mpPlayed(it, msgs.lastOrNull { m -> m.role == "narrator" }?.text.orEmpty()) }
                // The narrator answers once everyone has made a move; otherwise the bar above offers "narrate now".
                room?.takeIf { it.adventure && Multiplayer.waitingFor(it, msgs).isEmpty() }?.let { vm.narrateTogether(it) }
            } catch (e: Exception) { failed = e.message; input = plain }
        }
    }
    fun muse() { val r = room ?: return
        musing = true; val at = msgs.lastOrNull { it.role == "narrator" }?.seq
        scope.launch { try { val found = vm.mpIdeas(r, msgs.toList()); if (at == msgs.lastOrNull { it.role == "narrator" }?.seq) { ideas = found; if (found.isEmpty()) notice = tr("Gerade fiel niemandem etwas ein.", "Nobody had an idea just now.") } }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { notice = e.message } finally { musing = false } }
    }
    // Inside the story: laid over the whole screen by whoever shows this room.
    var within by androidx.compose.runtime.saveable.rememberSaveable(id) { mutableStateOf(withinAtOnce) }
    var film by remember(id) { mutableStateOf<Multiplayer.Msg?>(null) }; val able = androidx.compose.ui.platform.LocalContext.current.let { c -> remember { app.velthar.ui.street.near3d(c) } }
    // A new chapter opens with a film, for whoever is watching and not in the middle of a sentence.
    var heard by remember(id) { mutableStateOf<Int?>(null) }; val page = msgs.lastOrNull { it.role == "narrator" }
    LaunchedEffect(page?.seq, room != null) { val r = room ?: return@LaunchedEffect; val was = heard; heard = page?.seq ?: 0
        if (was != null && page != null && page.seq > was && able && onStage != null && vm.data.settings.films && film == null && input.isBlank() && thrown == null && app.velthar.game.Chapters.read(page.text).first != null && filmPlace(r, msgs, page)?.let { walkAs(it.first, "velthar") } != null) { vm.stopSpeaking(); film = page } }
    DisposableEffect(within, onStage, film) {
        onStage?.invoke(if (film != null) ({ val m = film; val r = room; if (m != null && r != null) PartyFilm(vm, r, msgs.toList(), m, me) { film = null } }) else if (!within) null else { { room?.let { r -> if (r.adventure && msgs.isNotEmpty()) PartyInside(vm, r, msgs.toList(), me, id in vm.mpNarrating, ideas, musing, ::muse, { vm.narrateTogether(r) }, ::send, input.takeIf { failed != null }.orEmpty()) { within = false } } } })
        onDispose { onStage?.invoke(null) }
    }
    // Music follows the scene, as when you play alone. It fades when you leave, and nobody goes on reading.
    LaunchedEffect(adventure, msgs.size, vm.data.settings.music) { if (r != null && adventure) vm.scoreScene("room:$id", vm.moodForStory(app.velthar.game.StoryBook.ofRoom(r, msgs))) }
    DisposableEffect(id, adventure) { onDispose { if (adventure) { vm.scoreScene("room:$id", null); vm.stopSpeaking() } } }
    if (r != null && adventure) remember(r.premise, msgs.size) { placeOf(r.premise, msgs) }?.let { (at, night, sky) -> if (!within && film == null) HearScene(vm, at, "velthar", sky, night, r.members.size) }
    // Back after a break: first where you all were. Asked once, when the pages are there.
    var before by androidx.compose.runtime.saveable.rememberSaveable(id) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(adventure, msgs.isNotEmpty()) { if (before == null && adventure && msgs.isNotEmpty()) before = app.velthar.game.Recap.due(msgs, me) }
    val member = r == null || r.kind != "adventure" || r.members.any { it.handle == me }
    if (before == true && r != null) Box(modifier) { RoomRecap(r, msgs.toList(), { seq -> before = false; scope.launch { delay(120); msgs.indexOfFirst { it.seq == seq }.takeIf { it >= 0 }?.let { list.scrollToItem(it) } } }) { before = false } }
    else Beside(modifier, 170.dp, if (r?.adventure == true && vm.data.settings.sceneBanner && WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) == 0) ({ size ->
            PartyScene(r, msgs, me, vm.playerCharacter, Modifier.fillMaxWidth().padding(horizontal = Gap.s).then(size), vm.profile.characters, onEnter = if (onStage != null && member && msgs.any { it.role == "narrator" }) ({ within = true }) else null) }) else null) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (r?.kind == "lobby" && msgs.isEmpty()) item {
                Text(if (r.id == Multiplayer.LOBBY) tr("Noch ist es still auf dem Marktplatz. Sag Hallo – oder geh zu einem anderen Ort der Stadt.", "The square is quiet so far. Say hi – or walk to another place in the city.")
                    else tr("Hier ist es noch still. Fang an – wer vorbeikommt, hört dich.", "It's quiet here so far. Start – whoever comes by will hear you."),
                    Modifier.fillMaxWidth().padding(16.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (r?.adventure == true && r.premise.isNotBlank()) item {
                Text(r.premise, Modifier.fillMaxWidth().padding(8.dp), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            items(msgs, key = { it.seq }) { m ->
                val mine = m.from == me && m.role == "player"
                Box(Modifier.combinedClickable(onClick = { if (m.role == "narrator") vm.speak(null, app.velthar.game.Finds.read(m.text).let { (page, p) -> app.velthar.game.Finds.aloud(app.velthar.data.ChatMessage("assistant", page, paper = p)) }, narrator = true, roles = vm.rolesOf(room)) }, onLongClick = { if ((m.from != me || m.role == "narrator") && m.role != "system" && m.role != "staff" && !m.removed) { picked = m; reporting = m.role != "narrator" } })) {
                    RoomLine(m, mine = mine, name = r?.members?.firstOrNull { it.handle == m.from }?.name ?: m.name.ifBlank { m.from }, showName = r?.kind != "dm")
                }
            }
            if (narrating) item { Row(verticalAlignment = Alignment.CenterVertically) { LoadingIndicator(Modifier.size(32.dp)); Text(tr("Der Erzähler schreibt …", "The narrator is writing …")) } }
            failed?.let { item { Text("📡 $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) } }
        }
        val waiting = r?.takeIf { it.adventure && member && !narrating }?.let { Multiplayer.waitingFor(it, msgs) }.orEmpty()
        val stalled = r?.adventure == true && member && !narrating && waiting.isEmpty() && msgs.lastOrNull()?.role == "player"
        if ((waiting.isNotEmpty() && waiting.none { it.handle == me }) || stalled) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (stalled) tr("📜 Der Erzähler ist dran", "📜 The narrator's turn") else tr("⏳ Warten auf ", "⏳ Waiting for ") + waiting.joinToString { it.name }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton({ r?.let { vm.narrateTogether(it) } }) { Text(tr("Jetzt erzählen", "Narrate now")) }
        }
        if (adventure) SpeechBar(vm)
        Surface(tonalElevation = 3.dp) {
            if (!member) Button({ scope.launch { runCatching { Multiplayer.join(id) }.onSuccess { poll() }.onFailure { failed = it.message } } },
                Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp)) { Text(tr("Mitspielen", "Join this adventure")) }
            else Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(8.dp)) {
              if (bow != null) SheetBar(bow, thrown == null, { sheetOpen = true }, ::setBow)
              check?.let { c -> Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) { CompositionLocalProvider(LocalSheet provides bow) { Odds(c, vm.profile.skills) }; IconButton({ check = null }, enabled = thrown == null) { Icon(Icons.Default.Close, tr("Doch nicht würfeln", "Don't roll"), Modifier.size(18.dp)) } } }
              if (r?.adventure == true && input.isBlank() && waiting.any { it.handle == me }) MoveIdeas(ideas, musing, { input = it }) {
                  muse()
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (r?.adventure == true && vm.data.settings.dice) IconButton({ choosing = true }, enabled = thrown == null) { Icon(Icons.Default.Casino, tr("Würfeln", "Roll the dice")) }
                if (r?.adventure == true && vm.profile.spells.isNotEmpty()) IconButton({ casting = true }, enabled = thrown == null) { Icon(Icons.Default.AutoFixHigh, tr("Zaubern", "Cast a spell")) }
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), maxLines = 4, shape = MaterialTheme.shapes.extraLarge, leadingIcon = if (r?.adventure == true && vm.profile.bag.isNotEmpty()) ({ BagButton { bag = true } }) else null,
                    placeholder = { Text(when { r?.adventure == true -> tr("Was tust du?", "What do you do?"); r?.id == Multiplayer.LOBBY -> tr("Auf dem Marktplatz etwas sagen", "Say something on the square"); r?.kind == "lobby" -> tr("Hier etwas sagen", "Say something here"); else -> tr("Nachricht", "Message") }) })
                IconButton({ send(input.trim()) }, enabled = input.isNotBlank()) { Icon(Icons.AutoMirrored.Filled.Send, tr("Senden", "Send")) }
              }
            }
        }
    }
    if (casting) CastSheet(vm, app.velthar.data.Story(messages = mine()), thrown == null, { casting = false }) { words, c -> casting = false; check = c; send(words) }
    if (bag) InventorySheet(listOf(BagPage(tr("Du", "You"), tr("Deine Tasche", "Your bag"), vm.profile.bag, notes = vm.profile.itemNotes, use = ItemUse(tr("Benutzen", "Use")) { x -> bag = false; input = (input.trimEnd() + " " + tr("Ich nehme aus meiner Tasche: $x. ", "I take from my bag: $x. ")).trimStart() }))) { bag = false }
    if (sheetOpen && bow != null && table != null) ModalBottomSheet({ sheetOpen = false }) { SheetPage(app.velthar.data.Story(id = app.velthar.game.Party.seed(id, me), sheet = bow, messages = List(table.at(me)) { app.velthar.data.ChatMessage("user", "") }), thrown == null, ::setBow, party = true) { sheetOpen = false; input = tr("Ich suche einen sicheren Platz und raste.", "I look for a safe place and rest.") } }
    if (choosing) RollDialog(vm.profile.skills, { choosing = false }) { check = it; choosing = false }

    var sheet by remember { mutableStateOf<app.velthar.data.Written?>(null) }; sheet?.let { PaperView(it, { b -> vm.sharing = b }) { sheet = null } }
    picked?.takeIf { !reporting }?.let { m ->
        MessageMenu(app.velthar.data.ChatMessage("assistant", m.text), { if (!reporting) picked = null }, onSpeak = { vm.speak(null, m.text, narrator = true, roles = vm.rolesOf(room)) }, onDelete = null, onCopied = {},
            onPaper = app.velthar.game.Finds.read(m.text).second?.let { p -> { sheet = p } },
            onFilm = r?.takeIf { able && adventure && onStage != null && m.role == "narrator" && m.text.length >= 40 && filmPlace(it, msgs, m)?.let { p -> walkAs(p.first, "velthar") } != null }?.let { { vm.stopSpeaking(); picked = null; film = m } },
            onReport = if (m.from != me) ({ reporting = true }) else null,
            onShare = { val (place, night, weather) = placeOf(r?.premise.orEmpty(), listOf(m)) ?: placeOf(r?.premise.orEmpty(), msgs) ?: Triple(Room.WOODS, 0.35f, Weather.CLEAR)
                val title = r?.title.orEmpty(); val with = r?.members.orEmpty().joinToString(" · ") { it.name }
                vm.shareCard { app -> PageCard.make(app, PageCard.paint(View(place, night, weather, "velthar", visualSeed(title)), PageCard.W, PageCard.ART), title, with, m.text) } })
    }
    picked?.takeIf { reporting }?.let { m ->
        var reason by remember { mutableStateOf("") }
        val who = m.name.ifBlank { r?.nameOf(m.from) ?: m.from }
        AlertDialog({ picked = null }, title = { Text(who + "  @" + m.from) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("“${m.text.take(200)}”", fontStyle = FontStyle.Italic)
                if (onMessage != null) TextButton({ picked = null; onMessage(m.from) }) { Text(tr("💬 Privat schreiben", "💬 Message privately")) }
                OutlinedTextField(reason, { reason = it.take(300) }, label = { Text(tr("Was ist los? (optional)", "What's wrong? (optional)")) })
            } },
            confirmButton = {
                TextButton({
                    picked = null
                    scope.launch {
                        notice = try {
                            when (Multiplayer.report(id, m.seq, reason.trim(), block = false)) {
                                "removed" -> { msgs.replaceAll { if (it.seq == m.seq) it.copy(text = "[removed by moderation]", removed = true) else it }; tr("Danke. Die Nachricht wurde entfernt.", "Thanks. The message was removed.") }
                                "kept" -> tr("Danke. Die Prüfung fand keinen Regelverstoß; du kannst die Person trotzdem blockieren.", "Thanks. The check found no rule broken; you can still block them.")
                                else -> tr("Danke. Ein Mensch schaut es sich an.", "Thanks. A person will look at it.")
                            }
                        } catch (e: Exception) { e.message }
                    }
                }) { Text(tr("Melden", "Report"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                Row {
                    TextButton({ picked = null; scope.launch { notice = runCatching { Multiplayer.block(m.from); tr("$who ist blockiert.", "$who is blocked.") }.getOrElse { it.message } } }) { Text(tr("Blockieren", "Block")) }
                    TextButton({ picked = null }) { Text(tr("Abbrechen", "Cancel")) }
                }
            })
    }
    notice?.let { n -> AlertDialog({ notice = null }, text = { Text(n) }, confirmButton = { TextButton({ notice = null }) { Text("OK") } }) }
}

/** Scenarios that suit a table of friends or strangers: the romantic ones stay between you and your companions. */
internal fun partyStories() = app.velthar.data.Templates.STORIES.filter { t -> !t.adult && t.tags.none { it in setOf("Romantik", "Flirt", "Zuneigung") } }

/** The story shelf inside the "new adventure" dialog: a tap fills in title and premise, both stay editable. */
@Composable
internal fun PartyBooks(picked: String, onPick: (app.velthar.data.StoryTemplate) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
    val cs = MaterialTheme.colorScheme; val books = remember(app.velthar.data.Lang.en) { partyStories().shuffled() }
    Text(tr("Nimm ein Buch aus dem Regal oder denk dir selbst etwas aus.", "Take a book off the shelf or make something up."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { items(books, key = { it.id }) { t -> val on = t.title == picked
        Column(Modifier.width(92.dp).clip(MaterialTheme.shapes.medium).background(if (on) cs.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) { onPick(t) }.padding(Gap.xs), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
            SmallBook(t.id, remember(t.id) { viewOf(t) }, t.emoji, 76.dp)
            Text(t.title, style = MaterialTheme.typography.labelSmall, color = if (on) cs.onSecondaryContainer else cs.onSurface, maxLines = 3, minLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        } } }
}

/** Who of your own people comes into an adventure with friends. The others see their name and what they are, nothing else. */
@Composable
internal fun TakeAlong(friends: List<app.velthar.data.Character>, along: String?, onPick: (String?) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
    Text(tr("Wer kommt mit?", "Who comes along?"), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { FilterChip(along == null, { onPick(null) }, { Text(tr("Allein", "Alone")) })
        friends.take(12).forEach { c -> FilterChip(along == c.id, { onPick(c.id) }, { Text(shortName(c)) }, leadingIcon = { CharacterAvatar(c, 22.dp) }) } }
    Text(tr("Der Erzähler spricht für die Figur. Die anderen sehen nur Name und Kurzbeschreibung, nichts aus euren Chats.", "The narrator speaks for them. The others only see the name and short description, nothing from your chats."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** What you think of the other players, by handle (game/Regard.kt). */
internal val LocalRegard = androidx.compose.runtime.compositionLocalOf<Map<String, Int>> { emptyMap() }
private fun Modifier.labelled(what: String) = this.then(Modifier.semantics { this[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription] = listOf(what) })
/** How much you like somebody, from arch enemy to through thick and thin; the middle is neutral. */
@Composable
internal fun Liking(name: String, value: Int, onChange: (Int) -> Unit) { var v by remember(value) { mutableFloatStateOf(value.toFloat()) }; val now = Math.round(v / 10f) * 10; val cs = MaterialTheme.colorScheme; val tint = if (now < 0) cs.error else cs.primary
    Column(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Text(app.velthar.game.Regard.face(now), style = MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f)) { Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(app.velthar.game.Regard.word(now), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
            Text((if (now > 0) "+" else "") + now, style = MaterialTheme.typography.titleMedium, color = if (now == 0) cs.onSurfaceVariant else tint) }
        val state = remember { androidx.compose.material3.SliderState(value.toFloat(), trackRange = -100f..100f) }; if (state.value != v) state.value = v; val tints = androidx.compose.material3.SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint)
        // Neutral is in the middle: the bar grows from there to either side.
        androidx.compose.material3.Slider(state = state, onValueChange = { v = it }, onValueChangeFinished = { onChange(Math.round(v / 10f) * 10) }, colors = tints, track = { androidx.compose.material3.SliderDefaults.CenteredTrack(it, colors = tints) },
            modifier = Modifier.labelled(tr("Wie sehr magst du $name?", "How much do you like $name?"))) } }
/** In a shared adventure: how your hero stands with the others, and whether they get to see it. */
@Composable
internal fun HeroFeelings(r: Multiplayer.Room, me: String, feels: Map<String, Int>, show: Boolean, onShow: (Boolean) -> Unit, onFeel: (String, Int) -> Unit) { val others = r.members.filter { it.handle != me }; if (others.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Gap.xs)) { Text(tr("Wie stehst du zu den anderen?", "How do you feel about the others?"), style = MaterialTheme.typography.titleSmall)
        others.forEach { m -> Liking(m.name, feels[m.handle] ?: 0) { onFeel(m.handle, it) }
            app.velthar.game.Regard.shown(r.heroes[m.handle].orEmpty())[me]?.let { Text(app.velthar.game.Regard.face(it) + " " + tr("So steht ${m.name} zu dir: ", "How ${m.name} feels about you: ") + app.velthar.game.Regard.word(it) + (if (it > 0) " (+$it)" else " ($it)"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        Row(verticalAlignment = Alignment.CenterVertically) { Text(tr("Im Abenteuer zeigen: Der Erzähler spielt damit, und die anderen sehen es.", "Show it in the adventure: the narrator plays with it, and the others see it."), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall); Switch(show, onShow) } } }

/** Under a fresh page: a light bulb, and what it came up with. A tap puts the move into the line, to send or to change. */
@Composable
internal fun MoveIdeas(ideas: List<String>, musing: Boolean, onPick: (String) -> Unit, onAsk: () -> Unit) { Column(Modifier.fillMaxWidth().padding(bottom = Gap.xs).animateContentSize()) {
    if (ideas.isEmpty()) TextButton(onAsk, enabled = !musing) { if (musing) LoadingIndicator(Modifier.size(20.dp)) else Icon(Icons.Default.Lightbulb, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Was könnte ich tun?", "What could I do?")) }
    else ideas.forEach { i -> Surface({ onPick(i) }, Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))) {
        Text(i, Modifier.padding(horizontal = Gap.l, vertical = Gap.m), style = MaterialTheme.typography.bodyMedium) } } } }

/** Where the narrator last put you, for a story that keeps no state of its own: the newest page that names a place, else the premise. */
internal fun placeOf(premise: String, msgs: List<Multiplayer.Msg>): Triple<Room, Float, Weather>? { val told = msgs.filter { it.role == "narrator" }.takeLast(6).map { it.text }.reversed()
    val room = (told + premise).firstNotNullOfOrNull(::roomFor) ?: return null; val near = told.take(3).ifEmpty { listOf(premise) }
    return Triple(room, near.firstNotNullOfOrNull(::nightFor) ?: 0.35f, near.firstOrNull()?.let(::weatherFor) ?: Weather.CLEAR) }

/** Everyone who plays along and whoever they brought. Whoever the others are waiting for has an hourglass. */
internal fun partyFigures(r: Multiplayer.Room, msgs: List<Multiplayer.Msg>, me: String, my: app.velthar.data.Character?, mates: List<app.velthar.data.Character> = emptyList()): List<Figure> {
    val moved = msgs.lastOrNull()?.role == "player"; val late = if (moved) Multiplayer.waitingFor(r, msgs).map { it.handle } else emptyList()
    return r.members.sortedBy { it.handle != me }.flatMap { m -> val along = r.heroes[m.handle]?.let { Multiplayer.heroOf(it).second }?.substringBefore(","); listOfNotNull(Figure(m.handle, m.name, "", if (m.handle == me) Figure.Kind.ME else Figure.Kind.FRIEND, character = my.takeIf { m.handle == me }, badge = "⏳".takeIf { m.handle in late },
        about = if (m.handle in late) tr("ist noch am Zug", "still to move") else ""), along?.let { n -> Figure("${m.handle}+", n.callName(), "", Figure.Kind.COMPANION, character = mates.firstOrNull { it.name == n && m.handle == me }, about = tr("kommt mit ${m.name}", "comes with ${m.name}")) }) }
}
/** Everyone who plays along, standing where the story is. Whoever the others are waiting for has an hourglass. */
@Composable
internal fun PartyScene(r: Multiplayer.Room, msgs: List<Multiplayer.Msg>, me: String, my: app.velthar.data.Character?, modifier: Modifier, mates: List<app.velthar.data.Character> = emptyList(), onEnter: (() -> Unit)? = null) {
    val (room, night, weather) = remember(r.premise, msgs.size) { placeOf(r.premise, msgs) } ?: return
    val figures = partyFigures(r, msgs, me, my, mates)
    Box(modifier) { RoomScene(room, figures, Modifier.fillMaxSize(), seed = Math.floorMod(r.id.hashCode(), 10_000), night = night, weather = weather)
        if (onEnter != null && walkAs(room, "velthar") != null) StepInButton(onEnter, Modifier.align(Alignment.TopEnd)) } }

@Composable
internal fun RoomLine(m: Multiplayer.Msg, mine: Boolean, name: String, showName: Boolean) {
    val cs = MaterialTheme.colorScheme; val (said, roll) = remember(m.text) { if (m.role == "player") Checks.lineOf(m.text) else m.text to null }
    when (m.role) {
        "system" -> Text(m.text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        "staff" -> Surface(shape = RoundedCornerShape(16.dp), color = cs.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(tr("🛡️ Stadtwache · ", "🛡️ Town watch · ") + m.name, style = MaterialTheme.typography.labelMedium, color = cs.onSecondaryContainer)
                Text(m.text, style = MaterialTheme.typography.bodyLarge, color = cs.onSecondaryContainer)
            }
        }
        // The same book as when you play alone.
        "narrator" -> Column(Modifier.fillMaxWidth().padding(horizontal = Gap.xs, vertical = Gap.xs)) { val (all, paper) = remember(m.text) { app.velthar.game.Finds.read(m.text) }; val (head, page) = remember(all) { app.velthar.game.Chapters.read(all) }; head?.let { ActOpens(it) }; Ornament(Modifier.padding(bottom = 10.dp), width = 80.dp); PageWith(storyPage(page), paper, StoryText, cs.onSurface) }
        else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Bottom) {
            if (!mine && showName) { Avatar(m.from, "", name, 32.dp); Spacer(Modifier.width(Gap.s)) }
            Surface(shape = if (mine) RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp), color = if (mine) Heart.container else cs.surfaceContainerHigh, contentColor = if (mine) Heart.onContainer else cs.onSurface, modifier = Modifier.widthIn(max = 300.dp)) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (!mine && showName) Text(name, style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    Text(said, style = MaterialTheme.typography.bodyLarge, fontStyle = if (m.removed) FontStyle.Italic else null, color = if (m.removed) cs.onSurfaceVariant else androidx.compose.ui.graphics.Color.Unspecified)
                    roll?.let { RollCard(it, fresh = System.currentTimeMillis() - m.at < 8000, Modifier.padding(top = 6.dp).align(Alignment.End), on = LocalContentColor.current) }
                }
            }
        }
    }
}
