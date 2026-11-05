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
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(tr("Automatisch erstellen", "Create automatically"), fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(idea, { idea = it }, Modifier.fillMaxWidth(), placeholder = { Text(tr("z. B. zynische Runenmeisterin mit Schwäche für Gebäck", "e.g. cynical rune mistress with a weakness for pastries")) })
                    TextButton({ vm.autoCreateCharacter(idea) { gen -> c = gen.copy(id = c.id, isPlayer = c.isPlayer) } }, enabled = idea.isNotBlank() && vm.busy == null) { Text(tr("Mit Claude generieren", "Generate with AI")) }
                }
            }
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
            OutlinedTextField(c.outfit, { c = c.copy(outfit = it) }, Modifier.fillMaxWidth(), label = { Text("Outfit") })
            if (!player) {
                SwitchRow(tr("Partnerperson", "Partner"), c.isPartner) { c = c.copy(isPartner = it) }
                SwitchRow(tr("Verstorben (für Wiederbelebungs-Szenarien)", "Deceased (for resurrection scenarios)"), c.dead) { c = c.copy(dead = it) }
            }
            if (!player) Card(Modifier.fillMaxWidth().padding(top = 8.dp), shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Column(Modifier.padding(16.dp)) {
                    Text(tr("Figur vertiefen", "Deepen the character"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(tr("Interview: die Figur beantwortet Fragen zu Angst, Wunsch und Schwäche in eigener Stimme. Test: vier unbequeme Situationen plus Bewertung, ob sie in der Rolle bleibt.",
                        "Interview: the character answers questions about fear, wish and weakness in their own voice. Test: four awkward situations plus a verdict on whether they stay in character."),
                        style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton({ vm.interviewCharacter(c) { out -> c = c.copy(categories = c.categories + ("Interview" to out)); catVersion++ } },
                            enabled = vm.busy == null && c.name.isNotBlank(), shapes = ButtonDefaults.shapes()) { Text(tr("🎤 Interview", "🎤 Interview")) }
                        FilledTonalButton({ vm.stressTest(c) { r, v -> test = r to v } },
                            enabled = vm.busy == null && c.name.isNotBlank(), shapes = ButtonDefaults.shapes()) { Text(tr("🧪 Figur testen", "🧪 Test character")) }
                    }
                }
            }
            SectionTitle(tr("Charakterdesign", "Character design"))
            TRAITS.forEach { t ->
                LabeledSlider(t.label, c.traits[t.key] ?: 0, t.min, t.max) { v -> c = c.copy(traits = c.traits + (t.key to v)) }
            }
            SectionTitle(tr("Leben einhauchen", "Breathe life into them"))
            CHARACTER_CATEGORIES.forEach { k -> key(k, catVersion) {
                OutlinedTextField(
                    c.categories[k].orEmpty(), { c = c.copy(categories = c.categories + (k to it)) },
                    Modifier.fillMaxWidth().padding(vertical = 2.dp), label = { Text(label(k)) },
                    minLines = if (k == "Backstory" || k.startsWith("Lieblingsessen") || k == "Beispieldialoge" || k == "Interview") 3 else 1,
                )
            } }
            if (!player) {
                SectionTitle(tr("Inventar", "Inventory"))
                InventoryGrid(c, Modifier.fillMaxWidth().padding(bottom = 8.dp))
                SectionTitle(tr("Was ${c.name.ifBlank { "die Figur" }} über dich weiß", "What ${c.name.ifBlank { "they" }} know about you"))
                var factsText by remember { mutableStateOf(c.playerFacts.joinToString("\n")) }
                OutlinedTextField(factsText, { t -> factsText = t; c = c.copy(playerFacts = t.lines().map { it.trim() }.filter { it.isNotEmpty() }) },
                    Modifier.fillMaxWidth(), label = { Text(tr("Ein Fakt pro Zeile – lösche, was sie vergessen soll", "One fact per line – delete what they should forget")) }, minLines = 2)
                if (c.milestones.isNotEmpty()) {
                    SectionTitle(tr("Meilensteine", "Milestones"))
                    c.milestones.forEach { Text("✦ $it", style = MaterialTheme.typography.bodySmall) }
                }
                var itemsText by remember { mutableStateOf(c.items.joinToString("\n")) }
                OutlinedTextField(
                    itemsText, { t -> itemsText = t; c = c.copy(inventory = t.lines().map { it.trim() }.filter { it.isNotEmpty() }) },
                    Modifier.fillMaxWidth(), label = { Text(tr("Was trägt die Figur bei sich? (eine Zeile pro Gegenstand)", "What does the character carry? (one item per line)")) },
                    minLines = 3,
                )
            }
            if (c.memories.isNotEmpty()) {
                SectionTitle(tr("Erinnerungen", "Memories"))
                c.memories.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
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
    LaunchedEffect(Unit) { vm.warmUp() }
    LaunchedEffect(chat.messages.size) { if (chat.messages.isNotEmpty()) listState.animateScrollToItem(chat.messages.lastIndex) }

    Scaffolded(c.name, back, actions = {
        IconButton({ vm.generateChatScene(id) }, enabled = vm.imageJob == null) { Icon(Icons.Default.Brush, tr("Szene malen", "Paint scene")) }
        IconButton({ showBag = true }) {
            BadgedBox(badge = { if (c.items.isNotEmpty()) Badge { Text("${c.items.size}") } }) { Icon(Icons.Default.Backpack, tr("Inventar", "Inventory")) }
        }
        IconButton({ hideChat = !hideChat }) { Icon(if (hideChat) Icons.Default.Visibility else Icons.Default.VisibilityOff, tr("Chat wegwischen", "Hide chat")) }
        Box {
            var menu by remember { mutableStateOf(false) }
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text(tr("Als Erinnerung speichern", "Save as memory")) }, { menu = false; vm.memorize(id) }, leadingIcon = { Icon(Icons.Default.Bookmark, null) })
                DropdownMenuItem({ Text(tr("Chat leeren", "Clear chat")) }, { menu = false; vm.clearChat(id) }, leadingIcon = { Icon(Icons.Default.DeleteSweep, null) })
            }
        }
    }, titleIcon = {
        // Profile picture: tap to flip between the chat and the character card.
        Box(Modifier.clickable { hideChat = !hideChat }) { CharacterAvatar(c, 38.dp) }
    }, bottom = {
        Column {
            BusyBar(vm)
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(tr("Schreib etwas… *Handlung*", "Write something… *action*")) }, maxLines = 4, shape = MaterialTheme.shapes.extraLarge)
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
                    if (c.portrait == null) TextButton({ vm.generatePortrait(c.id) }, enabled = vm.imageJob == null) { Text(tr("🎨 Porträt malen", "🎨 Paint portrait")) }
                    Text(c.name, style = MaterialTheme.typography.headlineMedium)
                    Text(c.categories["Aussehen"].orEmpty().ifBlank { c.tagline }, fontStyle = FontStyle.Italic)
                    if (c.outfit.isNotBlank()) Text("Outfit: ${c.outfit}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(16.dp))
                    RelationshipCard(c, vm.profile.filters.romance, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(20.dp))
                    InventoryGrid(c, Modifier.fillMaxWidth())
                }
            }
        } else {
            LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp), state = listState) {
                items(chat.messages) { m -> MessageBubble(m, them = c, me = vm.playerCharacter) }
            }
        }
    }
    if (showBag) InventorySheet(listOf(
        BagPage(shortName(c), bagTitle(shortName(c)), c.items, c, c.itemNotes),
        BagPage(tr("Du", "You"), tr("Deine Tasche", "Your bag"), vm.profile.bag, notes = vm.profile.itemNotes),
    )) { showBag = false }
}

@Composable
fun MessageBubble(m: ChatMessage, them: Character? = null, me: Character? = null, narrator: Boolean = false) {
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
                shape = if (mine) RoundedCornerShape(26.dp, 26.dp, 6.dp, 26.dp) else RoundedCornerShape(26.dp, 26.dp, 26.dp, 6.dp),
                color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(max = 300.dp),
            ) {
                Text(renderEmphasis(m.text), Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
            }
            ItemChanges(m, them?.let(::shortName))
            m.milestone?.let { MilestoneBanner(it) }
        }
        if (mine && me != null) { Spacer(Modifier.width(8.dp)); CharacterAvatar(me, 34.dp) }
    }
}

/** *Aktionen* in italics, dezent im Hintergrund. */
fun renderEmphasis(s: String) = androidx.compose.ui.text.buildAnnotatedString {
    val parts = s.split("*")
    parts.forEachIndexed { i, part ->
        if (i % 2 == 1) pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = FontStyle.Italic, color = androidx.compose.ui.graphics.Color(0xFFB9AFC6)))
        append(part)
        if (i % 2 == 1) pop()
    }
}
