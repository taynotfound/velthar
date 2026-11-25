package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*

@Composable
fun CharacterEditor(vm: AppViewModel, id: String?, player: Boolean, back: () -> Unit) {
    var c by remember { mutableStateOf(id?.let { vm.character(it) } ?: Character(isPlayer = player)) }
    var idea by remember { mutableStateOf("") }
    var test by remember { mutableStateOf<Pair<List<AppViewModel.ProbeResult>, String>?>(null) }
    var catVersion by remember { mutableIntStateOf(0) }
    Scaffolded(if (player) tr("Spielfigur", "Player character") else if (id == null) tr("Neuer Begleiter", "New companion") else c.name, back, actions = {
        if (id != null) IconButton({ vm.deleteCharacter(id); back() }) { Icon(Icons.Default.Delete, tr("Löschen", "Delete")) }
        IconButton({ if (c.name.isNotBlank() && vm.saveCharacter(c)) back() }) { Icon(Icons.Default.Check, tr("Speichern", "Save")) }
    }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            BusyBar(vm)
            // Header: picture, name, one line – the rest folds into sections.
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                CharacterAvatar(c, 88.dp)
                Spacer(Modifier.width(16.dp))
                FilledTonalButton({ vm.generatePortraitFor(c) { name -> c = c.copy(portrait = name) } },
                    enabled = vm.imageJob == null && c.name.isNotBlank(), shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Default.Brush, null); Spacer(Modifier.width(8.dp)); Text(if (c.portrait == null) tr("Porträt malen", "Paint portrait") else tr("Neu malen", "Repaint"))
                }
            }
            OutlinedTextField(c.name, { c = c.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Name") })
            OutlinedTextField(c.tagline, { c = c.copy(tagline = it) }, Modifier.fillMaxWidth(), label = { Text(tr("Kurzbeschreibung", "Short description")) })
            if (id == null) {
                // Only for new characters: start from one idea.
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(idea, { idea = it }, Modifier.weight(1f), placeholder = { Text(tr("Idee, z. B. zynische Runenmeisterin mit Schwäche für Gebäck", "Idea, e.g. cynical rune mistress with a weakness for pastries")) },
                        shape = MaterialTheme.shapes.extraLarge, maxLines = 2)
                    Spacer(Modifier.width(8.dp))
                    FilledTonalIconButton({ vm.autoCreateCharacter(idea) { gen -> c = gen.copy(id = c.id, isPlayer = c.isPlayer); catVersion++ } },
                        enabled = idea.isNotBlank() && vm.busy == null, modifier = Modifier.size(56.dp)) { Icon(Icons.Default.AutoAwesome, tr("Mit KI ausfüllen", "Fill with AI")) }
                }
            }
            if (!player) Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ vm.interviewCharacter(c) { out -> c = c.copy(categories = c.categories + ("Interview" to out)); catVersion++ } }, modifier = Modifier.weight(1f),
                    enabled = vm.busy == null && c.name.isNotBlank(), shapes = ButtonDefaults.shapes()) { Text(tr("🎤 Interview", "🎤 Interview")) }
                FilledTonalButton({ vm.stressTest(c) { r, v -> test = r to v } }, modifier = Modifier.weight(1f),
                    enabled = vm.busy == null && c.name.isNotBlank(), shapes = ButtonDefaults.shapes()) { Text(tr("🧪 Testen", "🧪 Test")) }
            }
            Spacer(Modifier.height(8.dp))

            @Composable
            fun field(k: String, lines: Int = 1) = key(k, catVersion) {
                OutlinedTextField(c.categories[k].orEmpty(), { c = c.copy(categories = c.categories + (k to it)) },
                    Modifier.fillMaxWidth().padding(vertical = 2.dp), label = { Text(label(k)) }, minLines = lines)
            }
            val core = listOf("Kernkonzept", "Wunde & innerer Wunsch", "Persönliche Ziele", "Geheimnis", "Aussehen", "Sprechstil & Attitüde", "Marotten & Gesten", "Liebesstil & Bindung")
            val voice = listOf("Beispieldialoge", "Interview")
            ExpandableSection(tr("Kern", "Core"), c.categories["Kernkonzept"]?.takeIf { it.isNotBlank() } ?: tr("Wer, was will sie, was steht im Weg", "Who, what they want, what's in the way"), initiallyOpen = id == null) {
                core.forEach { field(it, if (it == "Kernkonzept" || it == "Aussehen") 2 else 1) }
                OutlinedTextField(c.outfit, { c = c.copy(outfit = it) }, Modifier.fillMaxWidth(), label = { Text("Outfit") })
            }
            ExpandableSection(tr("Stimme", "Voice"), tr("Wie sie klingt, Dialogproben, Interview", "How they sound, sample dialogue, interview")) {
                if (!player) CharacterVoicePicker(vm, c) { v -> c = c.copy(voice = v) }
                voice.forEach { field(it, 4) }
            }
            ExpandableSection(tr("Persönlichkeit", "Personality"), tr("${TRAITS.size} Regler", "${TRAITS.size} sliders")) {
                TRAITS.forEach { t -> LabeledSlider(t.label, c.traits[t.key] ?: 0, t.min, t.max) { v -> c = c.copy(traits = c.traits + (t.key to v)) } }
            }
            ExpandableSection(tr("Leben & Details", "Life & details"), tr("Job, Hobbys, Essen, Backstory …", "Job, hobbies, food, backstory …")) {
                CHARACTER_CATEGORIES.filter { it !in core && it !in voice }.forEach { field(it, if (it == "Backstory") 3 else 1) }
            }
            if (!player) {
                ExpandableSection(tr("Tasche & Beziehung", "Bag & relationship"), tr("${c.items.size} Gegenstände · ${c.playerFacts.size} Fakten über dich", "${c.items.size} items · ${c.playerFacts.size} facts about you")) {
                    InventoryGrid(c, Modifier.fillMaxWidth().padding(bottom = 8.dp))
                    var itemsText by remember { mutableStateOf(c.items.joinToString("\n")) }
                    OutlinedTextField(itemsText, { t -> itemsText = t; c = c.copy(inventory = t.lines().map { it.trim() }.filter { it.isNotEmpty() }) },
                        Modifier.fillMaxWidth(), label = { Text(tr("Gegenstände, einer pro Zeile", "Items, one per line")) }, minLines = 3)
                    var factsText by remember { mutableStateOf(c.playerFacts.joinToString("\n")) }
                    OutlinedTextField(factsText, { t -> factsText = t; c = c.copy(playerFacts = t.lines().map { it.trim() }.filter { it.isNotEmpty() }) },
                        Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(tr("Was die Figur über dich weiß – lösche, was sie vergessen soll", "What they know about you – delete what they should forget")) }, minLines = 2)
                    c.milestones.forEach { Text("✦ $it", style = MaterialTheme.typography.bodySmall) }
                    c.memories.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    SwitchRow(tr("Partnerperson", "Partner"), c.isPartner) { c = c.copy(isPartner = it) }
                    SwitchRow(tr("Verstorben (für Wiederbelebungs-Szenarien)", "Deceased (for resurrection scenarios)"), c.dead) { c = c.copy(dead = it) }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
    test?.let { (results, verdict) ->
        AlertDialog(onDismissRequest = { test = null }, confirmButton = { TextButton({ test = null }) { Text("OK") } },
            title = { Text(tr("🧪 Test: ${c.name}", "🧪 Test: ${c.name}")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    results.forEach { r ->
                        Text(r.probe, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                        Text(renderEmphasis(r.answer), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 10.dp))
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(verdict, style = MaterialTheme.typography.bodyMedium)
                }
            })
    }
}

@Composable
fun ChatScreen(vm: AppViewModel, id: String, back: () -> Unit, go: (Screen) -> Unit) {
    val c = vm.character(id) ?: run { back(); return }
    val chat = vm.chatFor(id)
    var input by remember { mutableStateOf("") }
    var hideChat by remember { mutableStateOf(false) }
    var showBag by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { vm.warmUp(); vm.greetOnReturn(id) }
    DisposableEffect(Unit) { onDispose { vm.stopSpeaking(); vm.scoreScene("chat:$id", null) } }
    LaunchedEffect(chat.messages.size, vm.data.settings.music) { vm.scoreScene("chat:$id", vm.moodForChat(id)) }
    LaunchedEffect(chat.messages.size, vm.typingFor) {
        val n = chat.messages.size + (if (vm.typingFor == id) 1 else 0)
        if (n > 0) listState.animateScrollToItem(n - 1)
    }

    Scaffolded(c.name, back, actions = {
        IconButton({ vm.generateChatScene(id) }, enabled = vm.imageJob == null) { Icon(Icons.Default.Brush, tr("Szene malen", "Paint scene")) }
        IconButton({ showBag = true }) {
            BadgedBox(badge = { if (c.items.isNotEmpty()) Badge { Text("${c.items.size}") } }) { Icon(Icons.Default.Backpack, tr("Inventar", "Inventory")) }
        }
        Box {
            var menu by remember { mutableStateOf(false) }
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text(if (hideChat) tr("Zurück zum Chat", "Back to chat") else tr("Charakterkarte", "Character card")) }, { menu = false; hideChat = !hideChat },
                    leadingIcon = { Icon(Icons.Default.Badge, null) })
                DropdownMenuItem({ Text(tr("Bearbeiten", "Edit")) }, { menu = false; go(Screen.EditCharacter(id)) }, leadingIcon = { Icon(Icons.Default.Edit, null) })
                DropdownMenuItem({ Text(if (vm.data.settings.autoRead) tr("Vorlesen aus", "Stop reading aloud") else tr("Automatisch vorlesen", "Read replies aloud")) },
                    { menu = false; vm.updateSettings { s -> s.copy(autoRead = !s.autoRead) } },
                    leadingIcon = { Icon(if (vm.data.settings.autoRead) Icons.Default.VolumeOff else Icons.Default.VolumeUp, null) })
                DropdownMenuItem({ Text(if (vm.data.settings.music) tr("Musik aus", "Music off") else tr("Musik an", "Music on")) },
                    { menu = false; vm.toggleMusic("chat:$id", vm.moodForChat(id)) }, leadingIcon = { Icon(if (vm.data.settings.music) Icons.Default.MusicOff else Icons.Default.MusicNote, null) })
                DropdownMenuItem({ Text(tr("Chronik", "Chronicle")) }, { menu = false; go(Screen.Chronicle(id)) }, leadingIcon = { Icon(Icons.Default.Timeline, null) })
                DropdownMenuItem({ Text(tr("Als Erinnerung speichern", "Save as memory")) }, { menu = false; vm.memorize(id) }, leadingIcon = { Icon(Icons.Default.Bookmark, null) })
                DropdownMenuItem({ Text(tr("Chat leeren", "Clear chat")) }, { menu = false; vm.clearChat(id) }, leadingIcon = { Icon(Icons.Default.DeleteSweep, null) })
            }
        }
    }, titleIcon = {
        // Profile picture: tap to flip between the chat and the character card.
        Box(Modifier.clickable { hideChat = !hideChat }) { CharacterAvatar(c, 38.dp) }
    }, bottom = {
        Column {
            if (vm.typingFor != id) BusyBar(vm)
            if (input.isBlank() && vm.busy == null) IdeaChips(chat.ideas, enabled = vm.busy == null, onSend = { vm.sendToCompanion(id, it) }, onEdit = { input = it })
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(tr("Schreib etwas… *Handlung*", "Write something… *action*")) }, maxLines = 4, shape = MaterialTheme.shapes.extraLarge,
                    trailingIcon = { VoiceInputButton { said -> input = (input.trimEnd() + " " + said).trim() } })
                Spacer(Modifier.width(8.dp))
                FilledIconButton({ vm.sendToCompanion(id, input.trim()); input = "" }, shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(56.dp), enabled = input.isNotBlank() && vm.busy == null) {
                    Icon(Icons.AutoMirrored.Filled.Send, tr("Senden", "Send"))
                }
            }
        }
    }) { pad ->
        if (hideChat) {
            Box(Modifier.padding(pad).fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    CharacterAvatar(c, 220.dp)
                    TextButton({ vm.generatePortrait(c.id) }, enabled = vm.imageJob == null) {
                        Text(if (c.portrait == null) tr("🎨 Porträt malen", "🎨 Paint portrait") else tr("🎨 Neu malen", "🎨 Repaint"))
                    }
                    Text(c.name, style = MaterialTheme.typography.headlineMedium)
                    Text(c.categories["Aussehen"].orEmpty().ifBlank { c.tagline }, fontStyle = FontStyle.Italic)
                    if (c.outfit.isNotBlank()) Text("Outfit: ${c.outfit}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(16.dp))
                    RelationshipCard(c, vm.profile.filters.romance, Modifier.fillMaxWidth())

                }
            }
        } else {
            LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp), state = listState) {
                if (chat.messages.isEmpty() && vm.typingFor != id) item { ChatOpener(c) }
                items(chat.messages) { m ->
                    val isLast = m === chat.messages.lastOrNull()
                    MessageBubble(m, them = c, me = vm.playerCharacter, onSpeak = { vm.speak(c, it.text) },
                        onReroll = if (isLast && vm.busy == null && vm.canReroll(id)) ({ vm.rerollCompanion(id) }) else null)
                }
                if (vm.typingFor == id) item { TypingBubble(c, tr("${shortName(c)} schreibt …", "${shortName(c)} is typing …")) }
            }
        }
    }
    if (showBag) InventorySheet(listOf(
        BagPage(shortName(c), bagTitle(shortName(c)), c.items, c, c.itemNotes),
        BagPage(tr("Du", "You"), tr("Deine Tasche", "Your bag"), vm.profile.bag, notes = vm.profile.itemNotes),
    )) { showBag = false }
}

@Composable
fun MessageBubble(m: ChatMessage, them: Character? = null, me: Character? = null, narrator: Boolean = false, onSpeak: ((ChatMessage) -> Unit)? = null, onReroll: (() -> Unit)? = null) {
    if (m.image != null) { ImageBubble(m.image, m.text); return }
    val mine = m.role == "user"
    var showThoughts by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!mine) {
            when {
                them != null -> CharacterAvatar(them, 34.dp)
                narrator -> Avatar("narrator", "📜", "N", 34.dp)
            }
            if (them != null || narrator) Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f, fill = false), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            if (!mine && m.thoughts != null) {
                Text(
                    if (showThoughts) "💭 ${m.thoughts}" else tr("💭 Gedanken anzeigen", "💭 Show thoughts"),
                    Modifier.clickable { showThoughts = !showThoughts }.padding(bottom = 2.dp),
                    style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            // Expressive bubbles: large radius, small "tail" corner on the speaker's side.
            Surface(
                // Tap a reply to hear it in the character's voice.
                onClick = { if (!mine) onSpeak?.invoke(m) }, enabled = !mine && onSpeak != null,
                shape = if (mine) RoundedCornerShape(26.dp, 26.dp, 6.dp, 26.dp) else RoundedCornerShape(26.dp, 26.dp, 26.dp, 6.dp),
                color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(max = 300.dp),
            ) {
                Text(renderEmphasis(m.text, if (mine) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant),
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
            }
            if (!mine && (onSpeak != null || onReroll != null || m.affection != 0) && m.text.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                // Visible read-aloud button (tapping the bubble works too).
                if (onSpeak != null) IconButton({ onSpeak(m) }, Modifier.size(36.dp)) {
                    Icon(Icons.Default.VolumeUp, tr("Vorlesen", "Read aloud"), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // Not quite right? Ask for another answer to the same message.
                if (onReroll != null) IconButton(onReroll, Modifier.size(36.dp)) {
                    Icon(Icons.Default.Refresh, tr("Andere Antwort", "Another reply"), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AffectionChip(m.affection)
            }
            ItemChanges(m, them?.let(::shortName))
            BondChanges(m.bond)
            TurnChips(m)
            m.milestone?.let { MilestoneBanner(it) }
        }
        if (mine && me != null) { Spacer(Modifier.width(8.dp)); CharacterAvatar(me, 34.dp) }
    }
}

/** *Aktionen* in italics, dezent im Hintergrund (in a colour that works in light and dark themes). */
fun renderEmphasis(s: String, action: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFF8E849C)) = androidx.compose.ui.text.buildAnnotatedString {
    val parts = s.split("*")
    parts.forEachIndexed { i, part ->
        if (i % 2 == 1) pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = FontStyle.Italic, color = action))
        append(part)
        if (i % 2 == 1) pop()
    }
}

/** An empty chat is a blank page: the character's card and a first line to break the ice. */
@Composable
private fun ChatOpener(c: Character) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CharacterAvatar(c, 96.dp)
        Text(c.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 10.dp))
        if (c.tagline.isNotBlank()) Text(c.tagline, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, fontStyle = FontStyle.Italic,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        Text(tr("Sag Hallo – oder beginn mit einer *Handlung*.", "Say hello – or start with an *action*."), style = MaterialTheme.typography.labelMedium,
            color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
}
