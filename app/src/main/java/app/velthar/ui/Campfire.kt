package app.velthar.ui

import app.velthar.data.callName
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.Character
import app.velthar.data.canDm
import app.velthar.data.tr

/** Games and questions to start a round with; a tap puts the words into the line, to be changed or sent. */
@Composable
private fun Rounds(rounds: List<app.velthar.game.Fireside.Round>, onPick: (String) -> Unit) = androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    items(rounds) { r -> AssistChip({ onPick(r.say) }, { Text(r.title) }, leadingIcon = { Text(r.emoji) }, shape = RoundedCornerShape(18.dp)) }
}

@Composable
fun GroupChatScreen(vm: AppViewModel, id: String, back: () -> Unit, go: (Screen) -> Unit) {
    val g = vm.group(id) ?: run { back(); return }
    val members = g.memberIds.mapNotNull { vm.character(it) }
    var input by remember { mutableStateOf(vm.drafts["fire:$id"].orEmpty()) }; LaunchedEffect(input) { vm.draft("fire:$id", input) }
    var wipe by remember { mutableStateOf<Boolean?>(null) }   // true = the whole campfire goes, false = only what was said
    wipe?.let { all -> SureDialog(if (all) tr("Lagerfeuer löschen?", "Delete the campfire?") else tr("Feuer neu entfachen?", "Rekindle the fire?"), tr("Alles, was hier gesagt wurde, ist dann weg. Deine Begleiter selbst bleiben.", "Everything said here will be gone. Your companions themselves stay."),
        if (all) tr("Löschen", "Delete") else tr("Leeren", "Clear"), { wipe = null }) { if (all) { vm.draft("fire:$id", ""); vm.deleteGroup(id); back() } else vm.clearGroup(id) } }
    var within by androidx.compose.runtime.saveable.rememberSaveable(id) { mutableStateOf(withinAtOnce) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { vm.warmUp() }
    // Opened from the search: go to that place and stay there.
    val place = remember { vm.jump?.takeIf { it.first == id }?.second.also { vm.jump = null } }; var arrived by remember { mutableStateOf(place == null) }
    var quote by remember { mutableStateOf<app.velthar.data.ChatMessage?>(null) }; var menuFor by remember { mutableStateOf<app.velthar.data.ChatMessage?>(null) }
    fun whose(m: app.velthar.data.ChatMessage) = if (m.role == "user") tr("Du", "You") else m.speaker.orEmpty().callName()
    menuFor?.let { m -> val who = members.firstOrNull { it.name == m.speaker }
        MessageMenu(m, { menuFor = null }, { vm.speak(who, m.text) }, null, { vm.celebrate("📋", tr("Kopiert", "Copied")) }, onQuote = { quote = m }, onShare = who?.let { c -> { vm.shareCard { PageCard.ofWords(it, c, m) } } },
            onListen = { vm.listen(vm.linesOf(g.messages, m) { x -> members.firstOrNull { it.name == x.speaker } }) }) }
    ShareWhenDone(vm); ReadAlong(listState) { page -> g.messages.indexOfFirst { it.text == page } }
    val talking = vm.isWaiting("group:$id")
    LaunchedEffect(g.messages.size, talking) {
        if (g.messages.isEmpty()) return@LaunchedEffect
        if (!arrived) { listState.scrollToItem(place!!.coerceIn(0, g.messages.lastIndex)); arrived = true; return@LaunchedEffect }
        listState.animateScrollToItem(g.messages.lastIndex + if (talking) 1 else 0)
    }
    DisposableEffect(Unit) { onDispose { vm.stopSpeaking(); vm.scoreScene("fire:$id", null) } }
    if (!within) HearScene(vm, Room.CAMP, "velthar", Weather.CLEAR, 1f)
    LaunchedEffect(g.messages.size, vm.data.settings.music) {
        val recent = g.messages.takeLast(3).joinToString("\n") { it.text }
        vm.scoreScene("fire:$id", app.velthar.ai.MusicSynth.moodOf(recent).let { if (it == app.velthar.ai.Mood.CALM) app.velthar.ai.Mood.CAMPFIRE else it })
    }

    Scaffolded(g.title, back, actions = {
        Box {
            var menu by remember { mutableStateOf(false) }
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text(if (vm.data.settings.music) tr("Musik aus", "Music off") else tr("Musik an", "Music on")) },
                    { menu = false; vm.toggleMusic("fire:$id", app.velthar.ai.Mood.CAMPFIRE) }, leadingIcon = { Icon(if (vm.data.settings.music) Icons.Default.MusicOff else Icons.Default.MusicNote, null) })
                SceneSoundItem(vm) { menu = false }
                DropdownMenuItem({ Text(tr("Etwas spielen", "Play a game")) }, { menu = false; go(Screen.Games(g.memberIds)) }, leadingIcon = { Text("🎲") })
                DropdownMenuItem({ Text(tr("Feuer neu entfachen (leeren)", "Rekindle (clear)")) }, { menu = false; wipe = false }, enabled = g.messages.isNotEmpty(), leadingIcon = { Icon(Icons.Default.DeleteSweep, null) })
                DropdownMenuItem({ Text(tr("Lagerfeuer löschen", "Delete campfire")) }, { menu = false; wipe = true }, leadingIcon = { Icon(Icons.Default.Delete, null) })
            }
        }
    }, bottom = {
        Column {
            SpeechBar(vm)
            BusyBar(vm)
            val waiting = talking; val hush = remember(g.messages, vm.profile) { app.velthar.game.Hush.state(g.messages, app.velthar.game.Grown.cast(vm.profile, members, g.messages), members) }?.takeIf { !it.answered && g.messages.lastOrNull()?.role == "assistant" }
            if (vm.missingRound(id)) FilledTonalButton({ vm.fetchRound(id) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Default.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Antwort der Runde holen", "Get the round's reply")) }
            else if (input.isBlank() && !waiting && hush?.on != true) Rounds(remember(g.messages.size) { app.velthar.game.Fireside.offered(g, System.currentTimeMillis() / 86_400_000) }) { input = it }
            // Close to one of them? What goes further belongs to two; the talk under four eyes knows about this evening.
            if (input.isBlank() && !waiting && hush != null) HushBar(hush, { vm.draft(hush.who.id, app.velthar.game.Embers.away()); go(Screen.Chat(hush.who.id)) }) { input = it }
            if (input.isBlank() && !waiting && hush?.on != true) remember(g.messages, vm.profile) { app.velthar.game.Embers.aside(g.messages, app.velthar.game.Grown.cast(vm.profile, members, g.messages), members) }?.let { c ->
                LateBar(app.velthar.game.Embers.away(), tr("🌙 ${shortName(c)} sitzt dicht bei dir.", "🌙 ${shortName(c)} is sitting close to you."), tr("Zu zweit weggehen", "Slip away together")) { vm.draft(c.id, it); go(Screen.Chat(c.id)) } }
            quote?.let { q -> QuoteBar(whose(q), app.velthar.game.Reacts.quoteOf(q)) { quote = null } }
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(tr("Sag etwas in die Runde…", "Say something to the group…")) },
                    maxLines = 4, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { said -> input = (input.trimEnd() + " " + said).trim() } })
                Spacer(Modifier.width(8.dp))
                // Nothing to say? Then lean back and let them talk among themselves.
                val listen = input.isBlank() && quote == null && g.messages.lastOrNull()?.role == "assistant"
                FilledIconButton({ if (listen) vm.letThemTalk(id) else { vm.sendToGroup(id, input.trim(), quote = quote?.let { whose(it) + ": " + app.velthar.game.Reacts.quoteOf(it) }); if (vm.group(id)?.messages?.size != g.messages.size) { input = ""; quote = null } } }, shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(56.dp), enabled = (input.isNotBlank() || listen) && !waiting) {
                    if (listen) Icon(Icons.Default.FastForward, tr("Lass sie weiterreden", "Let them go on talking")) else Icon(Icons.AutoMirrored.Filled.Send, tr("Senden", "Send"))
                }
            }
        }
    }) { pad ->
        // The fire itself; out of the way while you type.
        // The words come first: once there is talk, the picture takes less of a low screen.
        val tight = g.messages.isNotEmpty() && androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenHeightDp / it.fontScale < 560 }
        Beside(Modifier.padding(pad).fillMaxSize(), if (tight) 150.dp else 210.dp, if (WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) == 0) ({ size -> Box { FireScene(members, g.messages.lastOrNull { it.role == "assistant" }?.speaker, Modifier.fillMaxWidth().padding(horizontal = 12.dp).then(size))
            StepInButton({ within = true }, Modifier.align(Alignment.TopEnd).padding(end = 12.dp), tr("Dazusetzen", "Sit with them")) } }) else null) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), contentPadding = PaddingValues(vertical = 8.dp), state = listState) {
            if (g.messages.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = Gap.l), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tr("Das Feuer knistert. ${app.velthar.game.StoryBook.people(members.map(::shortName))} sitzen schon da.",
                        "The fire crackles. ${app.velthar.game.StoryBook.people(members.map(::shortName))} are already sitting there."),
                        style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Text(tr("Erzähl etwas, stell eine Frage – oder lass sie streiten.", "Tell them something, ask a question – or let them argue."),
                        Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            itemsIndexed(g.messages) { i, m ->
                val speaker = members.firstOrNull { it.name == m.speaker }
                SwipeToQuote(true, { quote = m }, Modifier.found(i == place)) { Column {
                    if (m.role == "assistant" && speaker != null)
                        Text(speaker.name.callName(), Modifier.padding(start = 46.dp, top = 6.dp), style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.tertiary)
                    MessageBubble(m, them = speaker, me = vm.playerCharacter, onSpeak = { vm.speak(speaker, it.text) }, onLongPress = { menuFor = m })
                } }
            }
            if (!talking && vm.canAgain(g.id)) item(key = "again") { Row(Modifier.padding(start = 46.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ vm.roundAgain(g.id) }, contentPadding = PaddingValues(horizontal = 10.dp), colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)) { Icon(Icons.Default.Refresh, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Andere Runde · 1 Nachricht", "Another round · 1 message")) }
                if (g.rounds.size > 1) TakeTurner(g.round, g.rounds.size) { k -> vm.showRound(g.id, k) } } }
            if (talking) item { TypingBubble(null, tr("Am Feuer wird geredet …", "Talk around the fire …")) }
        }
        }
    }
    if (within) FireInside(vm, g, members) { within = false }
}

/** Pick 2–4 companions for a new campfire. */
@Composable
fun NewCampfireDialog(vm: AppViewModel, with: List<String> = emptyList(), onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val all = vm.profile.characters.filter { !it.isPlayer && !it.dead && it.canDm }
    var picked by remember { mutableStateOf(with.filter { id -> all.any { it.id == id } }.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("💬 Gruppenchat", "💬 Group chat")) },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                Text(tr("Wer ist dabei? Such 2 bis 4 aus. Ihr trefft euch am Lagerfeuer, und alle reden durcheinander.", "Who is in? Pick 2 to 4. You meet round the campfire, and everybody talks at once."), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                all.forEach { c ->
                    val on = c.id in picked
                    Surface(onClick = { picked = if (on) picked - c.id else if (picked.size < 4) picked + c.id else picked },
                        shape = RoundedCornerShape(16.dp), color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CharacterAvatar(c, 36.dp); Spacer(Modifier.width(10.dp))
                            Text(c.name, Modifier.weight(1f))
                            if (on) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (all.size < 2) Text(tr("Du brauchst mindestens zwei Begleiter.", "You need at least two companions."), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton({ onCreated(vm.profile.groups.firstOrNull { !it.auto && it.memberIds.toSet() == picked }?.id ?: vm.createGroup(picked.toList())) }, enabled = picked.size >= 2) { Text(tr("Los geht’s", "Let’s go")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Abbrechen", "Cancel")) } },
    )
}
