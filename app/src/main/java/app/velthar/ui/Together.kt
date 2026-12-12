package app.velthar.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.ai.Multiplayer
import app.velthar.ai.VeltharApi
import app.velthar.data.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// "Together": the multiplayer part. An account, a lobby (public chat, who is online, open adventures),
// direct messages and shared adventures with an AI narrator. Everything polls while it is on screen.

private enum class TogetherTab { LOBBY, PLAYERS, ADVENTURES, CHATS }

@Composable
fun TogetherScreen(vm: AppViewModel, back: () -> Unit, open: (String) -> Unit) {
    val st = vm.data.settings
    var tab by rememberSaveable { mutableStateOf(TogetherTab.LOBBY) }
    var rooms by remember { mutableStateOf<List<Multiplayer.Room>>(emptyList()) }
    var lobby by remember { mutableStateOf<Multiplayer.Lobby?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var dialog by remember { mutableStateOf<String?>(null) }   // "dm" | "adventure" | "delete" | "profile"
    var player by remember { mutableStateOf<Multiplayer.Player?>(null) }
    var friends by remember { mutableStateOf(Multiplayer.Friends()) }
    var me by remember { mutableStateOf<Multiplayer.Me?>(null) }
    val scope = rememberCoroutineScope()
    val myTags = vm.profile.prefs.experiences

    if (st.mpToken.isNotBlank()) LaunchedEffect(st.mpToken) {
        var n = 0
        while (true) {
            try {
                rooms = Multiplayer.rooms(); lobby = Multiplayer.lobby(); friends = Multiplayer.friends(); failed = null
                if (n++ % 6 == 0) me = Multiplayer.me()   // warnings and mutes change rarely
                // Interests come from the app's preferences, so matching needs no extra setup.
                lobby?.me?.let { p -> if (myTags.isNotEmpty() && p.tags.toSet() != Multiplayer.serverTags(myTags)) runCatching { Multiplayer.updateProfile(p.name, p.bio, p.lfg, myTags) } }
            }
            catch (e: Exception) {
                failed = e.message
                if ((e as? VeltharApi.ApiException)?.code == 401) vm.mpSignOut()   // account gone on the server
            }
            delay(5_000)
        }
    }

    Scaffolded(tr("Gemeinsam", "Together"), back, actions = {
        if (st.mpToken.isNotBlank()) {
            IconButton({ dialog = "profile" }) { Icon(Icons.Default.AccountCircle, tr("Profil", "Profile")) }
            IconButton({ dialog = "delete" }) { Icon(Icons.Default.PersonRemove, tr("Konto löschen", "Delete account")) }
        }
    }) { pad ->
        if (st.mpToken.isBlank()) { SignUp(vm, Modifier.padding(pad)); return@Scaffolded }
        Column(Modifier.padding(pad).fillMaxSize()) {
            val unread = rooms.count { r -> r.seq > (st.mpSeen[r.id] ?: 0) && r.last?.from != st.mpHandle }
            PrimaryTabRow(tab.ordinal) {
                TogetherTab.entries.forEach { t ->
                    Tab(tab == t, { tab = t }, text = {
                        Text(when (t) {
                            TogetherTab.LOBBY -> tr("Lobby", "Lobby")
                            TogetherTab.PLAYERS -> tr("Spieler", "Players") + (lobby?.let { " ${it.online}" } ?: "") + if (friends.incoming.isNotEmpty()) " •${friends.incoming.size}" else ""
                            TogetherTab.ADVENTURES -> tr("Abenteuer", "Quests")
                            TogetherTab.CHATS -> tr("Chats", "Chats") + if (unread > 0) " •$unread" else ""
                        }, maxLines = 1)
                    })
                }
            }
            failed?.let { Text("📡 $it", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            me?.let { m -> ModerationBanner(m) { scope.launch { runCatching { Multiplayer.ackWarning() }; me = m.copy(warning = "") } } }
            when (tab) {
                TogetherTab.LOBBY -> RoomChat(vm, Multiplayer.LOBBY, Modifier.weight(1f), onMessage = { h -> scope.launch { runCatching { open(Multiplayer.dm(h).id) }.onFailure { failed = it.message } } })
                TogetherTab.PLAYERS -> PlayersTab(lobby, friends, myTags, Modifier.weight(1f), onPick = { player = it },
                    onAnswer = { h, yes -> scope.launch { runCatching { if (yes) Multiplayer.accept(h) else Multiplayer.decline(h); friends = Multiplayer.friends() }.onFailure { failed = it.message } } })
                TogetherTab.ADVENTURES -> AdventuresTab(lobby, rooms.filter { it.adventure }, Modifier.weight(1f), onNew = { dialog = "adventure" }, open = open)
                TogetherTab.CHATS -> ChatsTab(vm, rooms, Modifier.weight(1f), onNew = { dialog = "dm" }, open = open)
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
    when (dialog) {
        "dm" -> {
            var handle by remember { mutableStateOf("") }
            AlertDialog(close, title = { Text(tr("Wem schreiben?", "Message whom?")) },
                text = { Column {
                    OutlinedTextField(handle, { handle = it }, singleLine = true, label = { Text("@handle") })
                    err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                } },
                confirmButton = { TextButton({ run { open(Multiplayer.dm(handle).id) } }, enabled = !busy && handle.isNotBlank()) { Text(tr("Öffnen", "Open")) } },
                dismissButton = { TextButton(close) { Text(tr("Abbrechen", "Cancel")) } })
        }
        "adventure" -> {
            var title by remember { mutableStateOf("") }
            var premise by remember { mutableStateOf("") }
            var invite by remember { mutableStateOf(player?.let { "@" + it.handle } ?: "") }
            var public by remember { mutableStateOf(true) }
            AlertDialog(close, title = { Text(tr("Neues Abenteuer", "New adventure")) },
                text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, singleLine = true, label = { Text(tr("Titel", "Title")) })
                    OutlinedTextField(premise, { premise = it }, minLines = 2, label = { Text(tr("Worum geht's? (optional)", "What's it about? (optional)")) })
                    OutlinedTextField(invite, { invite = it }, singleLine = true, label = { Text(tr("Einladen: @ana, @ben", "Invite: @ana, @ben")) })
                    SwitchRow(tr("Offen in der Lobby (jeder kann beitreten)", "Open in the lobby (anyone can join)"), public) { public = it }
                    err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                } },
                confirmButton = { TextButton({ run { open(Multiplayer.adventure(title.trim(), premise.trim(), Multiplayer.handles(invite), public).id) } }, enabled = !busy && title.isNotBlank()) { Text(tr("Los", "Start")) } },
                dismissButton = { TextButton(close) { Text(tr("Abbrechen", "Cancel")) } })
        }
        "profile" -> {
            val me = lobby?.me
            var name by remember { mutableStateOf(me?.name ?: st.mpName) }
            var bio by remember { mutableStateOf(me?.bio ?: "") }
            var lfg by remember { mutableStateOf(me?.lfg ?: false) }
            AlertDialog(close, title = { Text("@" + st.mpHandle) },
                text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(40) }, singleLine = true, label = { Text(tr("Anzeigename", "Display name")) })
                    OutlinedTextField(bio, { bio = it.take(160) }, minLines = 2, label = { Text(tr("Über dich (was spielst du gern?)", "About you (what do you like to play?)")) })
                    SwitchRow(tr("Suche Gruppe", "Looking for a group"), lfg) { lfg = it }
                    err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                } },
                confirmButton = { TextButton({ run {
                    val p = Multiplayer.updateProfile(name.trim(), bio.trim(), lfg, myTags)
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
        AlertDialog({ player = null; err = null }, title = { Text(p.name + "  @" + p.handle) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (p.bio.isNotBlank()) Text(p.bio, fontStyle = FontStyle.Italic)
                if (p.lfg) Text(tr("🎲 Sucht eine Gruppe", "🎲 Looking for a group"), color = MaterialTheme.colorScheme.primary)
                Multiplayer.shared(myTags, p.tags).takeIf { it.isNotEmpty() }?.let { Text(tr("Ihr mögt beide: ", "You both like: ") + it.joinToString { t -> app.velthar.data.label(t) }) }
                when {
                    friends.friends.any { it.handle == p.handle } -> TextButton({ run { Multiplayer.unfriend(p.handle); friends = Multiplayer.friends() } }, enabled = !busy) { Text(tr("Freundschaft beenden", "Remove friend")) }
                    p.handle in friends.outgoing -> Text(tr("✉️ Freundschaftsanfrage gesendet", "✉️ Friend request sent"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> TextButton({ run { Multiplayer.befriend(p.handle); friends = Multiplayer.friends() } }, enabled = !busy) { Text(tr("🤝 Als Freund hinzufügen", "🤝 Add friend")) }
                }
                if (mine.isNotEmpty()) Text(tr("In ein Abenteuer einladen:", "Invite to an adventure:"), style = MaterialTheme.typography.labelLarge)
                mine.take(4).forEach { r -> TextButton({ run { Multiplayer.invite(r.id, p.handle) } }, enabled = !busy) { Text("⚔️ " + r.title, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
                TextButton({ dialog = "adventure" }) { Text(tr("➕ Neues Abenteuer mit ${p.name}", "➕ New adventure with ${p.name}")) }
                TextButton({ run { Multiplayer.block(p.handle) } }, enabled = !busy) { Text(tr("Blockieren", "Block"), color = MaterialTheme.colorScheme.error) }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } },
            confirmButton = { TextButton({ run { open(Multiplayer.dm(p.handle).id) } }, enabled = !busy) { Text(tr("Schreiben", "Message")) } },
            dismissButton = { TextButton({ player = null }) { Text(tr("Schließen", "Close")) } })
    }
}

@Composable
private fun SignUp(vm: AppViewModel, modifier: Modifier) {
    var handle by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(vm.profile.name) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("🤝", fontSize = 44.sp)
        Text(tr("Spiel mit anderen", "Play with others"), style = MaterialTheme.typography.headlineSmall)
        Text(tr("Mit einem Konto triffst du andere Velthar-Spieler in der Lobby, schreibst ihnen und erlebst gemeinsam Abenteuer, die eine KI erzählt. Kein E-Mail, kein Passwort: das Konto lebt in dieser App.",
            "With an account you meet other Velthar players in the lobby, message them and go on adventures together, told by an AI narrator. No e-mail, no password: the account lives in this app."),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(handle, { handle = it.lowercase().filter { c -> c in 'a'..'z' || c in '0'..'9' || c == '_' }.take(20) }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(tr("Handle (a–z, 0–9, _)", "Handle (a–z, 0–9, _)")) }, prefix = { Text("@") })
        OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Anzeigename", "Display name")) })
        Text(tr("Sei freundlich. Gemeldete Nachrichten prüft eine KI sofort; wer wiederholt gegen die Regeln verstößt, wird gesperrt.",
            "Be kind. Reported messages are checked by an AI at once; repeated rule breaking gets an account banned."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button({
            scope.launch {
                busy = true; err = null
                try { vm.mpSignIn(Multiplayer.register(handle, name.ifBlank { handle })) } catch (e: Exception) { err = e.message }
                busy = false
            }
        }, enabled = !busy && handle.length >= 3, modifier = Modifier.fillMaxWidth()) { Text(tr("Konto erstellen", "Create account")) }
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
        item { SectionTitle(tr("Gerade online", "Online now")) }
        if (lobby == null) item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { LoadingIndicator() } }
        else if (others.isEmpty()) item {
            Text(tr("Gerade ist sonst niemand online. Schreib in die Lobby oder starte ein offenes Abenteuer, dann finden dich andere.",
                "Nobody else is online right now. Say hi in the lobby or start an open adventure so others can find you."), style = MaterialTheme.typography.bodyMedium)
        }
        items(others, key = { it.handle }) { p -> PlayerCard(p, myTags, { onPick(p) }) }
    }
}

@Composable
private fun PlayerCard(p: Multiplayer.Player, myTags: Set<String>, onClick: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    val shared = Multiplayer.shared(myTags, p.tags)
    Card(onClick = onClick, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Avatar(p.name, cs.secondaryContainer)
                if (p.online) Box(Modifier.size(12.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color(0xFF3FA34D)))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("@" + p.handle + if (p.bio.isNotBlank()) " · " + p.bio else "", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (shared.isNotEmpty()) Text("✨ " + shared.take(3).joinToString { app.velthar.data.label(it) }, style = MaterialTheme.typography.labelMedium, color = cs.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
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
            Text(tr("Noch keine Gespräche. Finde Leute in der Lobby oder unter Spieler.", "No conversations yet. Find people in the lobby or under Players."),
                Modifier.padding(vertical = 24.dp), style = MaterialTheme.typography.bodyMedium)
        }
        items(rooms, key = { it.id }) { r ->
            val last = r.last?.let { m -> when { m.role == "narrator" -> "📜 "; m.role == "system" -> ""; m.from == st.mpHandle -> tr("Du: ", "You: "); r.adventure -> r.nameOf(m.from) + ": "; else -> "" } + m.text }
            RoomRow(r, unread = r.seq > (st.mpSeen[r.id] ?: 0) && r.last?.from != st.mpHandle, subtitle = last) { open(r.id) }
        }
    }
}

@Composable
private fun Avatar(name: String, bg: androidx.compose.ui.graphics.Color, text: String = name.take(1).uppercase()) =
    Box(Modifier.size(44.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { Text(text, fontSize = 20.sp) }

@Composable
private fun RoomRow(r: Multiplayer.Room, unread: Boolean, subtitle: String? = null, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(onClick = onClick, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(r.title, if (r.adventure) cs.tertiaryContainer else cs.secondaryContainer, if (r.adventure) "⚔️" else r.nameOf(r.title).take(1).uppercase())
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
fun RoomScreen(vm: AppViewModel, id: String, back: () -> Unit) {
    var title by remember { mutableStateOf("…") }
    var room by remember { mutableStateOf<Multiplayer.Room?>(null) }
    var inviting by remember { mutableStateOf(false) }
    var heroing by remember { mutableStateOf(false) }
    var recap by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val me = vm.data.settings.mpHandle
    val r = room
    Scaffolded(title, back, actions = {
        if (r?.adventure == true && r.members.any { it.handle == me }) {
            IconButton({ heroing = true }) { Icon(Icons.Default.Shield, tr("Deine Figur", "Your hero")) }
            IconButton({
                recap = "…"
                scope.launch { recap = runCatching { vm.catchUp(id) }.getOrElse { tr("Klappte nicht: ", "Didn't work: ") + it.message } }
            }) { Icon(Icons.Default.History, tr("Was ist passiert?", "Catch me up")) }
            IconButton({ inviting = true }) { Icon(Icons.Default.PersonAdd, tr("Einladen", "Invite")) }
            IconButton({ scope.launch { runCatching { Multiplayer.leave(id) }.onSuccess { back() } } }) { Icon(Icons.AutoMirrored.Filled.ExitToApp, tr("Verlassen", "Leave")) }
        }
    }) { pad ->
        RoomChat(vm, id, Modifier.padding(pad).fillMaxSize(), onRoom = { room = it; title = if (it.adventure) it.title else it.nameOf(it.title) })
    }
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
        var hero by remember { mutableStateOf(r.heroes[me] ?: pc?.let { listOf(it.name, it.tagline).filter(String::isNotBlank).joinToString(", ") } ?: "") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog({ heroing = false }, title = { Text(tr("Wen spielst du?", "Who do you play?")) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Der Erzähler kennt dann deine Figur.", "The narrator will know your character."), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(hero, { hero = it.take(300) }, minLines = 2, label = { Text(tr("Name, Art, Besonderheit", "Name, kind, what stands out")) })
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } },
            confirmButton = { TextButton({ scope.launch { try { room = Multiplayer.hero(id, hero.trim()); heroing = false } catch (e: Exception) { err = e.message } } }) { Text(tr("Speichern", "Save")) } },
            dismissButton = { TextButton({ heroing = false }) { Text(tr("Abbrechen", "Cancel")) } })
    }
    recap?.let { text ->
        AlertDialog({ recap = null }, title = { Text(tr("Bisher …", "So far …")) },
            text = { if (text == "…") LoadingIndicator() else Text(text) },
            confirmButton = { TextButton({ recap = null }) { Text("OK") } })
    }
}

/**
 * One room's lines plus the input bar: used by the lobby tab and by every chat and adventure.
 * Long-press someone else's line to report it, block them or (in the lobby) message them.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoomChat(vm: AppViewModel, id: String, modifier: Modifier, onRoom: (Multiplayer.Room) -> Unit = {}, onMessage: ((String) -> Unit)? = null) {
    val me = vm.data.settings.mpHandle
    var room by remember { mutableStateOf<Multiplayer.Room?>(null) }
    val msgs = remember(id) { mutableStateListOf<Multiplayer.Msg>() }
    var input by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<Multiplayer.Msg?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val narrating = id in vm.mpNarrating

    suspend fun poll() {
        val p = Multiplayer.room(id, msgs.lastOrNull()?.seq ?: 0)
        room = p.room; onRoom(p.room)
        // A line removed by moderation after we got it comes back changed only on a full reload; new lines are appended.
        p.msgs.filter { m -> msgs.none { it.seq == m.seq } }.let { if (it.isNotEmpty()) { msgs.addAll(it); msgs.sortBy { m -> m.seq } } }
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
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.lastIndex) }

    val r = room
    val member = r == null || r.kind != "adventure" || r.members.any { it.handle == me }
    Column(modifier) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (r?.kind == "lobby" && msgs.isEmpty()) item {
                Text(tr("Willkommen in der Lobby! Sag Hallo, such dir Mitspieler und verabredet euch zu Abenteuern.", "Welcome to the lobby! Say hi, find people to play with and team up for adventures."),
                    Modifier.fillMaxWidth().padding(16.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (r?.adventure == true && r.premise.isNotBlank()) item {
                Text(r.premise, Modifier.fillMaxWidth().padding(8.dp), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            items(msgs, key = { it.seq }) { m ->
                val mine = m.from == me && m.role == "player"
                Box(Modifier.combinedClickable(onClick = {}, onLongClick = { if (m.from != me && m.role != "system" && !m.removed) picked = m })) {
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
        Surface(tonalElevation = 3.dp) {
            if (!member) Button({ scope.launch { runCatching { Multiplayer.join(id) }.onSuccess { poll() }.onFailure { failed = it.message } } },
                Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp)) { Text(tr("Mitspielen", "Join this adventure")) }
            else Row(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), maxLines = 4, shape = MaterialTheme.shapes.extraLarge,
                    placeholder = { Text(when { r?.adventure == true -> tr("Was tust du?", "What do you do?"); r?.kind == "lobby" -> tr("In die Lobby schreiben", "Say something to everyone"); else -> tr("Nachricht", "Message") }) })
                IconButton({
                    val text = input.trim()
                    input = ""
                    scope.launch {
                        try {
                            Multiplayer.say(id, text); poll()
                            // The narrator answers once everyone has made a move; otherwise the bar above offers "narrate now".
                            room?.takeIf { it.adventure && Multiplayer.waitingFor(it, msgs).isEmpty() }?.let { vm.narrateTogether(it) }
                        } catch (e: Exception) { failed = e.message; input = text }
                    }
                }, enabled = input.isNotBlank()) { Icon(Icons.AutoMirrored.Filled.Send, tr("Senden", "Send")) }
            }
        }
    }

    picked?.let { m ->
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

@Composable
private fun RoomLine(m: Multiplayer.Msg, mine: Boolean, name: String, showName: Boolean) {
    val cs = MaterialTheme.colorScheme
    when (m.role) {
        "system" -> Text(m.text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        "narrator" -> Surface(shape = RoundedCornerShape(16.dp), color = cs.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(tr("📜 Erzähler", "📜 Narrator"), style = MaterialTheme.typography.labelMedium, color = cs.onTertiaryContainer)
                Text(m.text, style = MaterialTheme.typography.bodyLarge, color = cs.onTertiaryContainer)
            }
        }
        else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
            Surface(shape = RoundedCornerShape(18.dp), color = if (mine) cs.primaryContainer else cs.surfaceContainerHigh, modifier = Modifier.widthIn(max = 300.dp)) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (!mine && showName) Text(name, style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    Text(m.text, style = MaterialTheme.typography.bodyLarge, fontStyle = if (m.removed) FontStyle.Italic else null, color = if (m.removed) cs.onSurfaceVariant else androidx.compose.ui.graphics.Color.Unspecified)
                }
            }
        }
    }
}
