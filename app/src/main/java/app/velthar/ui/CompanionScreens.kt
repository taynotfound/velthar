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
fun CompanionsScreen(vm: AppViewModel, go: (Screen) -> Unit, back: (() -> Unit)?) {
    val p = vm.profile
    Scaffolded("Begleiter", back, actions = {
        IconButton({ go(Screen.EditCharacter(null)) }) { Icon(Icons.Default.PersonAdd, "Neu") }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            item {
                val pc = vm.playerCharacter
                Card(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { go(Screen.EditCharacter(pc?.id, player = true)) }) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Deine Spielfigur", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        Text(pc?.name ?: "Noch keine – tippen zum Erstellen", fontWeight = FontWeight.SemiBold)
                    }
                }
                Text("Kreationen: ${p.createdCount}/$MAX_CHARACTER_CREATIONS", style = MaterialTheme.typography.labelSmall)
            }
            items(p.characters.filter { !it.isPlayer }, key = { it.id }) { c ->
                Card(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { go(Screen.Chat(c.id)) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.tertiaryContainer), contentAlignment = Alignment.Center) {
                            Text(c.name.take(1), color = MaterialTheme.colorScheme.onTertiaryContainer, style = MaterialTheme.typography.titleLargeEmphasized)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name + if (c.isPartner) " ♥" else "" + if (c.dead) " ✝" else "", fontWeight = FontWeight.SemiBold)
                            Text(c.tagline, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            Text("Zuneigung ${c.affection} · Lv ${c.level}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton({ go(Screen.EditCharacter(c.id)) }) { Icon(Icons.Default.Edit, "Bearbeiten") }
                    }
                }
            }
        }
    }
}

@Composable
fun CharacterEditor(vm: AppViewModel, id: String?, player: Boolean, back: () -> Unit) {
    var c by remember { mutableStateOf(id?.let { vm.character(it) } ?: Character(isPlayer = player)) }
    var idea by remember { mutableStateOf("") }
    Scaffolded(if (player) "Spielfigur" else if (id == null) "Neuer Begleiter" else c.name, back, actions = {
        if (id != null) IconButton({ vm.deleteCharacter(id); back() }) { Icon(Icons.Default.Delete, "Löschen") }
        IconButton({ if (c.name.isNotBlank() && vm.saveCharacter(c)) back() }) { Icon(Icons.Default.Check, "Speichern") }
    }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            BusyBar(vm)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Automatisch erstellen", fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(idea, { idea = it }, Modifier.fillMaxWidth(), placeholder = { Text("z. B. zynische Runenmeisterin mit Schwäche für Gebäck") })
                    TextButton({ vm.autoCreateCharacter(idea) { gen -> c = gen.copy(id = c.id, isPlayer = c.isPlayer) } }, enabled = idea.isNotBlank() && vm.busy == null) { Text("Mit Claude generieren") }
                }
            }
            OutlinedTextField(c.name, { c = c.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Name") })
            OutlinedTextField(c.tagline, { c = c.copy(tagline = it) }, Modifier.fillMaxWidth(), label = { Text("Kurzbeschreibung") })
            OutlinedTextField(c.outfit, { c = c.copy(outfit = it) }, Modifier.fillMaxWidth(), label = { Text("Outfit") })
            if (!player) {
                SwitchRow("Partnerperson", c.isPartner) { c = c.copy(isPartner = it) }
                SwitchRow("Verstorben (für Wiederbelebungs-Szenarien)", c.dead) { c = c.copy(dead = it) }
            }
            SectionTitle("Charakterdesign")
            TRAITS.forEach { t ->
                LabeledSlider(t.label, c.traits[t.key] ?: 0, t.min, t.max) { v -> c = c.copy(traits = c.traits + (t.key to v)) }
            }
            SectionTitle("Leben einhauchen")
            CHARACTER_CATEGORIES.forEach { k ->
                OutlinedTextField(
                    c.categories[k].orEmpty(), { c = c.copy(categories = c.categories + (k to it)) },
                    Modifier.fillMaxWidth().padding(vertical = 2.dp), label = { Text(k) },
                    minLines = if (k == "Backstory" || k.startsWith("Lieblingsessen")) 3 else 1,
                )
            }
            if (c.memories.isNotEmpty()) {
                SectionTitle("Erinnerungen")
                c.memories.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
fun ChatScreen(vm: AppViewModel, id: String, back: () -> Unit, go: (Screen) -> Unit) {
    val c = vm.character(id) ?: run { back(); return }
    val chat = vm.chatFor(id)
    var input by remember { mutableStateOf("") }
    var hideChat by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { vm.warmUp() }
    LaunchedEffect(chat.messages.size) { if (chat.messages.isNotEmpty()) listState.animateScrollToItem(chat.messages.lastIndex) }

    Scaffolded(c.name, back, actions = {
        IconButton({ hideChat = !hideChat }) { Icon(if (hideChat) Icons.Default.Visibility else Icons.Default.VisibilityOff, "Chat wegwischen") }
        IconButton({ vm.memorize(id) }) { Icon(Icons.Default.Bookmark, "Als Erinnerung speichern") }
        IconButton({ vm.clearChat(id) }) { Icon(Icons.Default.DeleteSweep, "Chat leeren") }
    }, bottom = {
        Column {
            BusyBar(vm)
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Schreib etwas… *Handlung*") }, maxLines = 4, shape = MaterialTheme.shapes.extraLarge)
                Spacer(Modifier.width(8.dp))
                FilledIconButton({ vm.sendToCompanion(id, input.trim()); input = "" }, shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(56.dp), enabled = input.isNotBlank() && vm.busy == null) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Senden")
                }
            }
        }
    }) { pad ->
        if (hideChat) {
            Box(Modifier.padding(pad).fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(c.name, style = MaterialTheme.typography.headlineMedium)
                    Text(c.categories["Aussehen"].orEmpty().ifBlank { c.tagline }, fontStyle = FontStyle.Italic)
                    if (c.outfit.isNotBlank()) Text("Outfit: ${c.outfit}", style = MaterialTheme.typography.bodySmall)
                    Text("Zuneigung: ${c.affection}", color = MaterialTheme.colorScheme.secondary)
                }
            }
        } else {
            LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp), state = listState) {
                items(chat.messages) { m -> MessageBubble(m) }
            }
        }
    }
}

@Composable
fun MessageBubble(m: ChatMessage) {
    val mine = m.role == "user"
    var showThoughts by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        if (!mine && m.thoughts != null) {
            Text(
                if (showThoughts) "💭 ${m.thoughts}" else "💭 Gedanken anzeigen",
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
            modifier = Modifier.widthIn(max = 340.dp),
        ) {
            Text(renderEmphasis(m.text), Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
        }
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
