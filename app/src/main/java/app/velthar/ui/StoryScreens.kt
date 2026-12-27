package app.velthar.ui

import app.velthar.game.Checks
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.Story
import app.velthar.data.Character
import app.velthar.data.items
import app.velthar.data.petOf

private val GENRES = listOf("Dark Fantasy", "Romantasy", "Horror", "Intrige & Hof", "Abenteuer", "Piraten", "Mystery", "Slice of Life")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewStoryScreen(vm: AppViewModel, back: () -> Unit, onCreated: (String) -> Unit) {
    var title by remember { mutableStateOf(tr("Die Schönheit hat Zähne", "Beauty Has Teeth")) }
    var worldId by remember { mutableStateOf("velthar") }
    var genre by remember { mutableStateOf(GENRES.first()) }
    var hook by remember {
        mutableStateOf(tr("Ein altes Gasthaus am Rand des Flüsterwaldes. Leuchtende Tierchen auf der Fensterbank, eines trägt einen menschlichen Ring im Maul. Eine Lieferung ist verschwunden, niemand ist sich einig, was eigentlich fehlt. Eine Runenmeisterin flirtet offen, ein verletzter Jäger schweigt, eine Händlerin hat seltsame Ausrüstung, ein höflicher Fremder fragt zu viel.", "An old inn on the edge of the Whisperwood. Glowing little creatures on the windowsill, one with a human ring in its mouth. A delivery has vanished and nobody agrees on what's actually missing. A rune mistress flirts openly, a wounded hunter stays silent, a merchant carries strange gear, a polite stranger asks too much."))
    }
    var companions by remember { mutableStateOf(setOf<String>()) }
    var villageId by remember { mutableStateOf<String?>(null) }
    val p = vm.profile
    Scaffolded(tr("Neues Szenario", "New scenario"), back) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(tr("Titel", "Title")) })
            SectionTitle(tr("Welt", "World"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                vm.worlds.forEach { w -> FilterChip(shape = MaterialTheme.shapes.medium, selected = worldId == w.id, onClick = { worldId = w.id }, label = { Text(w.name) }) }
            }
            SectionTitle("Genre")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GENRES.forEach { g -> FilterChip(shape = MaterialTheme.shapes.medium, selected = genre == g, onClick = { genre = g }, label = { Text(label(g)) }) }
            }
            OutlinedTextField(hook, { hook = it }, Modifier.fillMaxWidth(), label = { Text(tr("Einstiegsszene", "Opening scene")) }, minLines = 4)
            SectionTitle(tr("Begleiter", "Companions"))
            if (p.characters.none { !it.isPlayer }) Text(tr("Keine Begleiter angelegt.", "No companions created."), style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                p.characters.filter { !it.isPlayer }.forEach { c ->
                    FilterChip(shape = MaterialTheme.shapes.medium, selected = c.id in companions, onClick = { companions = if (c.id in companions) companions - c.id else companions + c.id },
                        label = { Text(c.name + if (c.dead) " ✝" else "") })
                }
            }
            SectionTitle(tr("Vorgeneriertes Dorf (optional)", "Pre-generated village (optional)"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(shape = MaterialTheme.shapes.medium, selected = villageId == null, onClick = { villageId = null }, label = { Text(tr("Keins", "None")) })
                p.villages.forEach { v -> FilterChip(shape = MaterialTheme.shapes.medium, selected = villageId == v.id, onClick = { villageId = v.id }, label = { Text(v.name) }) }
            }
            Text(tr("Filter (FSK, Gewalt, Romantik …) kommen aus System → Filter.", "Filters (age rating, violence, romance …) come from System → Filters."), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
            Button(shapes = ButtonDefaults.shapes(), onClick = {
                val s = Story(title = title, worldId = worldId, genre = genre, hook = hook, companionIds = companions.toList(), villageId = villageId)
                vm.createStory(s)
                vm.storyAction(s.id, tr("(Starte die erste Szene.)", "(Start the first scene.)"))
                onCreated(s.id)
            }, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).heightIn(min = 64.dp), enabled = title.isNotBlank()) {
                Text(tr("Szene starten", "Start scene"), style = MaterialTheme.typography.titleLargeEmphasized)
            }
        }
    }
}

@Composable
fun PlayScreen(vm: AppViewModel, id: String, open: (String) -> Unit = {}, talk: (String) -> Unit = {}, back: () -> Unit) {
    val s = vm.story(id) ?: run { back(); return }
    var showState by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var showBag by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf<ChatMessage?>(null) }   // a page under the finger
    val clipboard = LocalClipboardManager.current
    val ctx = androidx.compose.ui.platform.LocalContext.current; val book = { f: java.io.File -> BookPrint.share(ctx, f) }
    val listState = rememberLazyListState()
    val visible = remember(s.messages) { s.messages.filterNot { it.role == "user" && it.text.startsWith("(") } }
    LaunchedEffect(Unit) { vm.warmUp() }
    // A new story whose first scene couldn't start yet (another reply was running): start it as soon as the AI is free.
    LaunchedEffect(s.messages.isEmpty()) { if (s.messages.isEmpty() && !vm.isWaiting("story:$id")) vm.retryStory(id) }
    DisposableEffect(Unit) { vm.focus = "story:$id"; onDispose { if (vm.focus == "story:$id") vm.focus = null; vm.stopSpeaking() } }
    // Music follows the scene: re-read the mood after every turn, fade out when leaving.
    LaunchedEffect(s.messages.size, vm.data.settings.music) { vm.scoreScene("story:$id", vm.moodForStory(s)) }
    // A song the scene just earned plays by itself (once); older ones wait for a tap.
    val newest = s.messages.lastOrNull()?.takeIf { it.song != null && System.currentTimeMillis() - it.time < 60_000 }
    LaunchedEffect(newest?.song) { if (vm.data.settings.autoPlaySongs) vm.song(newest?.song)?.let { app.velthar.ai.SongPlayer.play(it) } }
    DisposableEffect(Unit) { onDispose { vm.scoreScene("story:$id", null) } }
    // Back after a break: a short "previously on …" so you're in the story again in seconds.
    var recap by remember { mutableStateOf(System.currentTimeMillis() - s.lastPlayed > 12 * 3_600_000L && s.messages.size > 2) }
    // Opened from the search: go to that place and stay there.
    val place = remember { vm.jump?.takeIf { it.first == id }?.second?.let { s.messages.getOrNull(it) }.also { vm.jump = null } }; var arrived by remember { mutableStateOf(place == null) }
    LaunchedEffect(visible.size, s.ending != null) { if (!arrived) { listState.scrollToItem(visible.indexOf(place).coerceAtLeast(0)); arrived = true } else if (visible.isNotEmpty()) listState.animateScrollToItem(if (s.ending != null) visible.size else visible.lastIndex) }

    var showRestart by remember { mutableStateOf(false) }
    if (showRestart) RestartStoryDialog(vm, id) { showRestart = false }
    // On a visit the people of the place keep the faces they have in the street.
    val faces = remember(s.tags, vm.profile.villages) { s.tags.firstOrNull { it.startsWith(app.velthar.game.Travel.tag("")) }?.let { app.velthar.game.Travel.find(it.removePrefix(app.velthar.game.Travel.tag("")), vm.profile.villages) }
        ?.staysAt(System.currentTimeMillis())?.associate { it.who.name to it.who.face }.orEmpty() }
    // Which act the story is in and where it stands, so that you are back in it at a glance.
    val stand = s.state.takeIf { it.beat.isNotBlank() }?.let { listOf(tr("Akt ", "Act ") + listOf("I", "II", "III")[it.act.coerceIn(1, 3) - 1], it.beat).joinToString(" · ") }
    Scaffolded(s.title, back, subtitle = stand, actions = {
        IconButton({ vm.generateStoryScene(id) }, enabled = vm.imageJob == null) { Icon(Icons.Default.Brush, tr("Szene malen", "Paint scene")) }
        IconButton({ showBag = true }) { Icon(Icons.Default.Backpack, tr("Inventar", "Inventory")) }
        IconButton({ showState = !showState }) { Icon(if (showState) Icons.Default.Info else Icons.Outlined.Info, tr("Zustand", "Status")) }
        Box {
            var menu by remember { mutableStateOf(false) }
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text(if (vm.data.settings.music) tr("Musik aus (${vm.moodForStory(s).let { m -> tr(m.de, m.en) }})", "Music off (${vm.moodForStory(s).let { m -> tr(m.de, m.en) }})") else tr("Musik an", "Music on")) },
                    { menu = false; vm.toggleMusic("story:$id", vm.moodForStory(s)) }, leadingIcon = { Icon(if (vm.data.settings.music) Icons.Default.MusicOff else Icons.Default.MusicNote, null) })
                // David's idea: one call that brings the whole crew over – whether each one follows is theirs to decide.
                // Only with someone alive to call, and not while a turn is pending (it would stack behind it).
                if (s.companionIds.any { vm.character(it)?.dead == false }) DropdownMenuItem({ Text(tr("Signal an die Crew", "Signal the crew")) }, enabled = !vm.isWaiting("story:$id") && s.messages.lastOrNull()?.role != "user", onClick = {
                    menu = false
                    vm.storyAction(id, tr("*Ich gebe das Signal der Crew und rufe alle zu mir.* (Jeder Begleiter entscheidet selbst nach Bindung, Laune und Lage, ob und wie schnell er folgt – manche vielleicht gar nicht.)",
                        "*I give the crew signal and call everyone to me.* (Each companion decides by bond, mood and situation whether and how fast to follow – some maybe not at all.)"))
                }, leadingIcon = { Icon(Icons.Default.Campaign, null) })
                DropdownMenuItem({ Text(if (vm.data.settings.sceneBanner) tr("Szenenbild oben ausblenden", "Hide the scene at the top") else tr("Szenenbild oben zeigen", "Show the scene at the top")) },
                    { menu = false; vm.updateSettings { it.copy(sceneBanner = !it.sceneBanner) } }, leadingIcon = { Icon(Icons.Default.Landscape, null) })
                DropdownMenuItem({ Text(if (vm.data.settings.dice) tr("Ohne Würfel spielen", "Play without dice") else tr("Mit Würfeln spielen", "Play with dice")) },
                    { menu = false; vm.updateSettings { it.copy(dice = !it.dice) } }, leadingIcon = { Icon(Icons.Default.Casino, null) })
                if (app.velthar.game.Endings.may(s)) DropdownMenuItem({ Text(tr("Zum Ende bringen", "Bring it to an end")) }, enabled = !vm.isWaiting("story:$id") && s.messages.lastOrNull()?.role != "user", onClick = { menu = false; vm.endStory(id) }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, null) })
                DropdownMenuItem({ Text(tr("Chat importieren", "Import chat")) }, { menu = false; showImport = true }, leadingIcon = { Icon(Icons.Default.ContentPaste, null) })
                if (app.velthar.game.StoryBook.may(s)) DropdownMenuItem({ Text(tr("Als Buch (PDF)", "As a book (PDF)")) }, { menu = false; vm.makeBook(id, book) }, enabled = !vm.binding, leadingIcon = { Icon(Icons.Default.ImportContacts, null) })
                DropdownMenuItem({ Text(tr("Spielstand exportieren", "Export save")) }, {
                    menu = false; clipboard.setText(AnnotatedString(vm.exportStory(s))); vm.error = tr("Spielstand in die Zwischenablage kopiert.", "Save copied to clipboard.")
                }, leadingIcon = { Icon(Icons.Default.Share, null) })
                DropdownMenuItem({ Text(tr("Von vorn beginnen", "Start over"), color = MaterialTheme.colorScheme.error) }, { menu = false; showRestart = true },
                    leadingIcon = { Icon(Icons.Default.RestartAlt, null, tint = MaterialTheme.colorScheme.error) })
            }
        }
    }, bottom = {
        Column {
            SpeechBar(vm)
            BusyBar(vm)
            val queued = vm.isWaiting("story:$id")
            if ("story:$id" in vm.waitingFor) Text(tr("⏳ Der Erzähler ist gleich dran – noch ${vm.queuePosition("story:$id")} in der Warteschlange.", "⏳ The narrator is up next – ${vm.queuePosition("story:$id")} in the queue."),
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            // The scene is waiting for the narrator (start blocked or last turn failed): "Weiter" retries it for free.
            val waiting = s.messages.lastOrNull()?.role.let { it == null || it == "user" }
            if (app.velthar.game.Endings.ripe(s) && !waiting) CloseBook(!queued) { vm.endStory(id) }
            if (s.ending != null) EndChoices(s.ending.next, { vm.startSequel(id)?.let(open) }) { vm.reopenStory(id) }
            else StoryChoices(if (waiting) emptyList() else s.options, freeText = vm.profile.filters.freeText, enabled = !queued, skills = vm.profile.skills.takeIf { vm.data.settings.dice }) { it, check ->
                if (waiting && it == tr("(Fahre fort.)", "(Continue.)")) vm.retryStory(id) else vm.storyAction(id, it, check = check)
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (showState) StatePanel(s, s.companionIds.mapNotNull { vm.character(it) }, vm.profile.bag) { MetPeople(vm, s, 12, talk, Modifier.padding(top = Gap.s)) }
            if (recap) RecapCard(s) { recap = false }
            // Where the scene plays; out of the way while you type.
            if (vm.data.settings.sceneBanner && WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) == 0 && !showState)
                SceneBanner(s.state, s.worldId, vm.playerCharacter, vm.profile.name, s.companionIds.mapNotNull { vm.character(it) }, Modifier.fillMaxWidth().padding(horizontal = Gap.s).padding(bottom = Gap.xs).height(150.dp),
                    told = visible.lastOrNull { it.role == "assistant" }?.text.orEmpty(), faces = faces)
            // The story is a page: a sheet of paper (by night, dark vellum) the narrator writes on.
            Surface(Modifier.fillMaxSize().padding(horizontal = Gap.s), shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = Gap.l), contentPadding = PaddingValues(vertical = Gap.m), state = listState) {
                    items(visible) { m -> Box(Modifier.found(m === place)) { StoryTurn(m, vm.song(m.song), onHold = { held = m }, drill = { m.fix?.let { FixCard(vm, it) }; DrillCard(vm, m) }) { vm.speak(null, m.text, narrator = true, learn = s.learn) } } }
                    if (app.velthar.game.Retell.mayRetell(s) && !vm.isWaiting("story:$id")) item(key = "again") { TurnBack(app.velthar.game.Retell.mayTakeBack(s), { vm.takeBack(id) }) { vm.retellStory(id) } }
                    if (s.ending != null) item(key = "end") { EndPage(s, s.companionIds.mapNotNull { vm.character(it) }) { TakeBook(vm.binding) { vm.makeBook(id, book) }; MetPeople(vm, s, 4, talk, Modifier.padding(top = Gap.l)) } }
                }
            }
        }
    }
    held?.let { m -> MessageMenu(m, { held = null }, { vm.speak(null, m.text, narrator = true, learn = s.learn) }, null, { vm.celebrate("📋", tr("Kopiert", "Copied")) }, onShare = { vm.shareCard { PageCard.ofStory(it, s, m) } }) }
    ShareWhenDone(vm)
    if (showBag) {
        val comps = s.companionIds.mapNotNull { vm.character(it) }
        InventorySheet(listOf(BagPage(tr("Du", "You"), tr("Deine Tasche (dieselbe wie in den Chats)", "Your bag (the same as in chats)"), vm.profile.bag, notes = vm.profile.itemNotes)) +
            comps.map { BagPage(shortName(it), bagTitle(shortName(it)), it.items, it) }) { showBag = false }
    }
    if (showImport) ImportDialog(onDismiss = { showImport = false }) { speaker, text ->
        showImport = false; vm.importChat(id, speaker, text)
    }
}

@Composable
private fun StatePanel(s: Story, companions: List<Character>, bag: List<String>, people: @Composable () -> Unit) {
    val st = s.state
    Card(Modifier.fillMaxWidth().padding(8.dp).heightIn(max = 420.dp), shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState())) {
            // At a glance: how you are, what you can pay, where you are.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatTile("❤", tr("Zustand", "Health"), st.health.ifBlank { tr("unverletzt", "unhurt") }, Modifier.weight(1f))
                StatTile(shown("🪙"), tr("Gold", "Gold"), "${st.gold}", Modifier.weight(1f))
                StatTile("📍", tr("Ort", "Place"), st.location.ifBlank { "–" }, Modifier.weight(1f))
            }
            listOf(st.time, st.weather).filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { Text("🕰 " + it.joinToString(" · "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
            Text(tr("Deine Tasche", "Your bag"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
            Text(if (bag.isEmpty()) tr("leer", "empty") else bag.joinToString("  ") { itemEmoji(it) + " " + itemLabel(it) }, style = MaterialTheme.typography.bodySmall)
            if (companions.isNotEmpty()) {
                Text(tr("Begleiter", "Companions"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                companions.forEach { c ->
                    Text(buildString {
                        append("${c.emoji.ifBlank { "•" }} ${c.name.substringBefore(' ')}")
                        c.petOf?.let { append(tr(" · mit ", " · with ") + it.line()) }
                        if (c.items.isNotEmpty()) append("\n   🎒 " + c.items.joinToString("  ") { itemEmoji(it) + " " + itemLabel(it) })
                    }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Text(tr("💡 Kaufen, handeln, tauschen geht immer: tippe „Selbst schreiben“, z. B. „Ich kaufe die Kräuter für 3 Gold“. Händler haben nur, was zu ihrem Stand passt – und Gold reicht nicht für alles.",
                "💡 Buying, haggling and trading always work: tap \"Write it yourself\", e.g. \"I buy the herbs for 3 gold\". Merchants only have what fits their stall – and gold doesn't stretch to everything."),
                style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
            if (st.conflict.isNotBlank()) {
                Text("⚔️ ${st.conflict}", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(tr("Auftakt", "Setup"), tr("Konfrontation", "Confrontation"), tr("Auflösung", "Resolution")).forEachIndexed { i, n ->
                        val on = i + 1 <= st.act
                        Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.small,
                            color = if (i + 1 == st.act) MaterialTheme.colorScheme.primary else if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (i + 1 == st.act) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant) {
                            Text("${i + 1} · $n", Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
                if (st.beat.isNotBlank()) Text("➜ ${st.beat}", style = MaterialTheme.typography.bodySmall)
            }
            if (st.threads.isNotEmpty()) {
                Text(tr("Offene Fäden", "Open threads"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                st.threads.forEach { Text("🧵 $it", style = MaterialTheme.typography.bodySmall) }
            }
            if (st.reputation.isNotEmpty()) {
                Text(tr("Ruf", "Reputation"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                st.reputation.forEach { (n, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("$n", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Text(when { v <= -50 -> tr("verhasst", "hated"); v < -10 -> tr("misstrauisch", "wary"); v < 10 -> tr("neutral", "neutral"); v < 50 -> tr("geschätzt", "liked"); else -> tr("verehrt", "revered") } + " ($v)",
                            style = MaterialTheme.typography.labelMedium, color = if (v < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    }
                }
            }
            people()
            if (st.factions.isNotEmpty()) {
                Text(tr("Fraktionen", "Factions"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                st.factions.forEach { (n, d) ->
                    val clock = Regex("(\\d+)\\s*/\\s*(\\d+)").find(d)?.destructured?.let { (a, b) -> a.toFloat() / b.toFloat().coerceAtLeast(1f) }
                    Text("🏴 $n – $d", style = MaterialTheme.typography.bodySmall)
                    if (clock != null) LinearProgressIndicator({ clock.coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(vertical = 2.dp))
                }
            }
            if (st.quests.isNotEmpty()) Text("Quests: ${st.quests.joinToString(" | ")}", style = MaterialTheme.typography.bodySmall)
            if (st.relations.isNotEmpty()) Text(tr("Beziehungen: ${st.relations.entries.joinToString { "${it.key}: ${it.value}" }}", "Relations: ${st.relations.entries.joinToString { "${it.key}: ${it.value}" }}"), style = MaterialTheme.typography.bodySmall)
            if (st.obligations.isNotEmpty()) Text(tr("Verpflichtungen: ${st.obligations.joinToString()}", "Obligations: ${st.obligations.joinToString()}"), style = MaterialTheme.typography.bodySmall)
            if (st.knowledge.isNotEmpty()) Text(tr("Wissen: ${st.knowledge.joinToString()}", "Knowledge: ${st.knowledge.joinToString()}"), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun StatTile(icon: String, label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text("$icon $label", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
            Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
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
private fun TurnBack(back: Boolean, onBack: () -> Unit, onAgain: () -> Unit) = FlowRow(Modifier.fillMaxWidth().padding(top = Gap.xs), horizontalArrangement = Arrangement.End) {
    val quiet = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant); val tight = PaddingValues(horizontal = 10.dp)
    if (back) TextButton(onBack, contentPadding = tight, colors = quiet) { Icon(Icons.AutoMirrored.Filled.Undo, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Zurücknehmen", "Take back")) }
    TextButton(onAgain, contentPadding = tight, colors = quiet) { Icon(Icons.Default.Refresh, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Neu erzählen · 1 Nachricht", "Tell it anew · 1 message")) }
}

/**
 * What can I do now? Three prewritten moves as numbered cards plus "write it yourself".
 * While writing, the cards fold away so the keyboard has room.
 */
@Composable
fun StoryChoices(options: List<String>, freeText: Boolean, enabled: Boolean, skills: List<app.velthar.data.SkillProgress>? = null, act: (String, Checks.Check?) -> Unit) {
    var writing by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }; var drafted by remember { mutableStateOf<Checks.Check?>(null) }
    val cs = MaterialTheme.colorScheme
    val numerals = listOf("I", "II", "III", "IV")
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())) {
        if (!writing) {
            options.take(4).forEachIndexed { i, raw -> val (found, o) = Checks.split(raw); val check = found.takeIf { skills != null }
                // A choice is a gilded card with a roman numeral, like an entry in an old gamebook.
                Surface(
                    onClick = { act(o, check) }, enabled = enabled,
                    shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerHigh.copy(alpha = 0.92f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).hairline(RoundedCornerShape(14.dp), strong = i == 0),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(numerals[i % numerals.size], Modifier.width(30.dp), style = MaterialTheme.typography.titleMediumEmphasized, color = cs.primary)
                        Column(Modifier.weight(1f)) { Text(o, style = MaterialTheme.typography.bodyMedium); check?.let { Odds(it, skills.orEmpty(), Modifier.padding(top = 4.dp)) } }
                        // Take a move as a draft: it lands in the text field to be changed before it is sent.
                        if (freeText) IconButton({ input = o; drafted = check; writing = true }, Modifier.size(36.dp), enabled = enabled) {
                            Icon(Icons.Default.Edit, tr("Anpassen", "Adjust"), Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (options.isEmpty()) FilledTonalButton({ act(tr("(Fahre fort.)", "(Continue.)"), null) }, modifier = Modifier.weight(1f), enabled = enabled, shapes = ButtonDefaults.shapes()) {
                    Text(tr("Weiter", "Continue"))
                }
                if (freeText) OutlinedButton({ drafted = null; writing = true }, modifier = Modifier.weight(1f), enabled = enabled, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Default.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Selbst schreiben", "Write it yourself"))
                }
            }
        } else {
            drafted?.let { Odds(it, skills.orEmpty(), Modifier.padding(start = 52.dp, bottom = 4.dp)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ writing = false }) { Icon(Icons.Default.Close, tr("Zurück zu den Optionen", "Back to options")) }
                OutlinedTextField(input, { input = it; if (it.isBlank()) drafted = null }, Modifier.weight(1f), placeholder = { Text(tr("Was tust du?", "What do you do?")) },
                    maxLines = 7, shape = MaterialTheme.shapes.extraLarge,
                    trailingIcon = { VoiceInputButton { said -> input = (input.trimEnd() + " " + said).trim() } })
                Spacer(Modifier.width(8.dp))
                FilledIconButton({ act(input.trim(), drafted); input = ""; drafted = null; writing = false }, shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(56.dp), enabled = input.isNotBlank() && enabled) {
                    Icon(Icons.AutoMirrored.Filled.Send, tr("Senden", "Send"))
                }
            }
        }
    }
}


@Composable
private fun RecapCard(s: Story, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val text = s.summary.ifBlank { s.messages.filter { it.role == "assistant" }.takeLast(2).joinToString(" ") { it.text.replace("*", "") } }.take(420)
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f))) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("📜 Bisher in „${s.title}“", "📜 Previously in “${s.title}”"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClose, Modifier.size(32.dp)) { Icon(Icons.Default.Close, tr("Schließen", "Close"), Modifier.size(18.dp)) }
            }
            if (s.state.conflict.isNotBlank()) Text("⚔️ ${s.state.conflict}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 4.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
            // What's still unanswered: the reason to read on.
            s.state.threads.take(3).forEach { Text("🧵 $it", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp)) }
        }
    }
}

private val SPOKEN = Regex("„[^“”\"„]{1,800}[“”\"]|»[^«»]{1,800}«|“[^”“]{1,800}”|(?<![\\p{L}\\d])\"[^\"\\n]{1,800}\"")
/** Where somebody speaks in [text]. [opened]: the first quotation mark stands before the text. */
internal fun spokenIn(text: String, opened: Boolean = false): List<IntRange> {
    val first = if (opened) text.indexOfFirst { it in "“”\"«" }.takeIf { it >= 0 } else null
    return listOfNotNull(first?.let { 0..it }) + SPOKEN.findAll(text, first?.plus(1) ?: 0).map { it.range }
}
/** The narrator in the page's ink, what people say in a warmer one: a glance finds the voices. */
private fun renderSpoken(s: String, cs: ColorScheme, opened: Boolean = false): AnnotatedString {
    val page = renderEmphasis(s, cs.onSurfaceVariant)
    return androidx.compose.ui.text.buildAnnotatedString { append(page); spokenIn(page.text, opened).forEach { r -> addStyle(androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.lerp(cs.onSurface, cs.primary, 0.62f)), r.first, r.last + 1) } }
}


/**
 * Story mode reads like a book: the narrator writes full-width pages in Literata with a gilded initial,
 * your moves are short italic margin notes, pictures are plates. Turns are separated by a small ornament.
 */
@Composable
fun StoryTurn(m: ChatMessage, song: app.velthar.data.Song? = null, onHold: (() -> Unit)? = null, drill: @Composable () -> Unit = {}, onSpeak: () -> Unit) {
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
            val text = m.text.trimStart()
            val first = text.firstOrNull { it.isLetter() }
            val idx = first?.let { text.indexOf(it) } ?: -1
            val page = androidx.compose.ui.text.buildAnnotatedString {
                if (idx >= 0 && idx < 3) {
                    if (idx > 0) { pushStyle(androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.lerp(cs.onSurface, cs.primary, 0.62f))); append(text.substring(0, idx)); pop() }
                    // Gilded initial: the first letter in the display face, larger and gold.
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = cs.primary))
                    append(text[idx]); pop()
                    append(renderSpoken(text.substring(idx + 1), cs, opened = idx > 0 && text[idx - 1] in "„“\"»"))
                } else append(renderSpoken(text, cs))
            }
            Text(page, style = StoryText, color = cs.onSurface, modifier = Modifier.combinedClickable(onLongClick = onHold, onLongClickLabel = tr("Mehr mit dieser Seite", "More with this page"), onClick = onSpeak))
            song?.let { SongCard(it, Modifier.padding(top = 10.dp)) }
            drill()
            ItemChanges(m, null)
            BondChanges(m.bond)
            TurnChips(m)
            m.milestone?.let { MilestoneBanner(it) }
        }
    }
}
