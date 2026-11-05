package app.velthar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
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

@Composable
fun StoriesScreen(vm: AppViewModel, go: (Screen) -> Unit, back: (() -> Unit)?) {
    Scaffolded("Storys & Szenarien", back, actions = {
        IconButton({ go(Screen.NewStory) }) { Icon(Icons.Default.Add, "Neu") }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            if (vm.profile.stories.isEmpty()) item {
                Text("Noch keine Story. Wähle ein Szenario und starte eine Szene (+).", Modifier.padding(16.dp))
            }
            items(vm.profile.stories.sortedByDescending { it.lastPlayed }, key = { it.id }) { s ->
                Card(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { go(Screen.Play(s.id)) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, fontWeight = FontWeight.SemiBold)
                            Text("${s.genre} · ${s.state.location.ifBlank { "Anfang" }}", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton({ vm.deleteStory(s.id) }) { Icon(Icons.Default.Delete, "Löschen") }
                    }
                }
            }
            item { Text("Nicht gespielte eigene Storys löschen sich nach 4 Monaten.", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp)) }
        }
    }
}

private val GENRES = listOf("Dark Fantasy", "Romantasy", "Horror", "Intrige & Hof", "Abenteuer", "Piraten", "Mystery", "Slice of Life")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewStoryScreen(vm: AppViewModel, back: () -> Unit, onCreated: (String) -> Unit) {
    var title by remember { mutableStateOf("Die Schönheit hat Zähne") }
    var worldId by remember { mutableStateOf("velthar") }
    var genre by remember { mutableStateOf(GENRES.first()) }
    var hook by remember {
        mutableStateOf("Ein altes Gasthaus am Rand des Flüsterwaldes. Leuchtende Tierchen auf der Fensterbank, eines trägt einen menschlichen Ring im Maul. Eine Lieferung ist verschwunden, niemand ist sich einig, was eigentlich fehlt. Eine Runenmeisterin flirtet offen, ein verletzter Jäger schweigt, eine Händlerin hat seltsame Ausrüstung, ein höflicher Fremder fragt zu viel.")
    }
    var companions by remember { mutableStateOf(setOf<String>()) }
    var villageId by remember { mutableStateOf<String?>(null) }
    val p = vm.profile
    Scaffolded("Neues Szenario", back) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Titel") })
            SectionTitle("Welt")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                vm.worlds.forEach { w -> FilterChip(shape = MaterialTheme.shapes.medium, selected = worldId == w.id, onClick = { worldId = w.id }, label = { Text(w.name) }) }
            }
            SectionTitle("Genre")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GENRES.forEach { g -> FilterChip(shape = MaterialTheme.shapes.medium, selected = genre == g, onClick = { genre = g }, label = { Text(g) }) }
            }
            OutlinedTextField(hook, { hook = it }, Modifier.fillMaxWidth(), label = { Text("Einstiegsszene") }, minLines = 4)
            SectionTitle("Begleiter")
            if (p.characters.none { !it.isPlayer }) Text("Keine Begleiter angelegt.", style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                p.characters.filter { !it.isPlayer }.forEach { c ->
                    FilterChip(shape = MaterialTheme.shapes.medium, selected = c.id in companions, onClick = { companions = if (c.id in companions) companions - c.id else companions + c.id },
                        label = { Text(c.name + if (c.dead) " ✝" else "") })
                }
            }
            SectionTitle("Vorgeneriertes Dorf (optional)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(shape = MaterialTheme.shapes.medium, selected = villageId == null, onClick = { villageId = null }, label = { Text("Keins") })
                p.villages.forEach { v -> FilterChip(shape = MaterialTheme.shapes.medium, selected = villageId == v.id, onClick = { villageId = v.id }, label = { Text(v.name) }) }
            }
            Text("Filter (FSK, Gewalt, Romantik …) kommen aus System → Filter.", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
            Button(shapes = ButtonDefaults.shapes(), onClick = {
                val s = Story(title = title, worldId = worldId, genre = genre, hook = hook, companionIds = companions.toList(), villageId = villageId)
                vm.createStory(s)
                vm.storyAction(s.id, "(Starte die erste Szene.)")
                onCreated(s.id)
            }, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).heightIn(min = 64.dp), enabled = title.isNotBlank()) {
                Text("Szene starten", style = MaterialTheme.typography.titleLargeEmphasized)
            }
        }
    }
}

@Composable
fun PlayScreen(vm: AppViewModel, id: String, back: () -> Unit) {
    val s = vm.story(id) ?: run { back(); return }
    var input by remember { mutableStateOf("") }
    var showState by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val visible = s.messages.filterNot { it.role == "user" && it.text.startsWith("(") }
    LaunchedEffect(Unit) { vm.warmUp() }
    LaunchedEffect(visible.size) { if (visible.isNotEmpty()) listState.animateScrollToItem(visible.lastIndex) }

    Scaffolded(s.title, back, actions = {
        IconButton({ showState = !showState }) { Icon(Icons.Default.Backpack, "Zustand") }
        IconButton({ showImport = true }) { Icon(Icons.Default.ContentPaste, "Chat importieren") }
        IconButton({ clipboard.setText(AnnotatedString(vm.exportStory(s))); vm.error = "Spielstand in die Zwischenablage kopiert." }) {
            Icon(Icons.Default.Share, "Spielstand exportieren")
        }
    }, bottom = {
        Column {
            BusyBar(vm)
            s.options.forEach { o ->
                FilledTonalButton({ vm.storyAction(id, o) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).heightIn(min = 48.dp),
                    enabled = vm.busy == null, shapes = ButtonDefaults.shapes()) {
                    Text(o, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (vm.profile.filters.freeText) Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Eigene Handlung…") }, maxLines = 3, shape = MaterialTheme.shapes.extraLarge)
                Spacer(Modifier.width(8.dp))
                FilledIconButton({ vm.storyAction(id, input.trim()); input = "" }, shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(56.dp), enabled = input.isNotBlank() && vm.busy == null) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Senden")
                }
            }
            if (s.options.isEmpty() && vm.busy == null && !vm.profile.filters.freeText) {
                TextButton({ vm.storyAction(id, "(Fahre fort.)") }, Modifier.fillMaxWidth()) { Text("Weiter") }
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (showState) StatePanel(s)
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), state = listState) {
                items(visible) { m -> MessageBubble(m) }
            }
        }
    }
    if (showImport) ImportDialog(onDismiss = { showImport = false }) { speaker, text ->
        showImport = false; vm.importChat(id, speaker, text)
    }
}

@Composable
private fun StatePanel(s: Story) {
    val st = s.state
    Card(Modifier.fillMaxWidth().padding(8.dp), shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp)) {
            Text("📍 ${st.location} · ${st.time} · ${st.weather}")
            Text("❤ ${st.health} · 🪙 ${st.gold}")
            if (st.inventory.isNotEmpty()) Text("Inventar: ${st.inventory.joinToString()}", style = MaterialTheme.typography.bodySmall)
            if (st.quests.isNotEmpty()) Text("Quests: ${st.quests.joinToString(" | ")}", style = MaterialTheme.typography.bodySmall)
            if (st.relations.isNotEmpty()) Text("Beziehungen: ${st.relations.entries.joinToString { "${it.key}: ${it.value}" }}", style = MaterialTheme.typography.bodySmall)
            if (st.obligations.isNotEmpty()) Text("Verpflichtungen: ${st.obligations.joinToString()}", style = MaterialTheme.typography.bodySmall)
            if (st.knowledge.isNotEmpty()) Text("Wissen: ${st.knowledge.joinToString()}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ImportDialog(onDismiss: () -> Unit, onImport: (String, String) -> Unit) {
    var speaker by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chat importieren") },
        text = {
            Column {
                Text("Füge ein, wer was gesagt hat. Die Person taucht dann in deiner Story auf.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(speaker, { speaker = it }, label = { Text("Name der Figur") }, singleLine = true)
                OutlinedTextField(text, { text = it }, label = { Text("Verlauf") }, minLines = 5, maxLines = 10)
            }
        },
        confirmButton = { TextButton({ onImport(speaker.trim(), text.trim()) }, enabled = speaker.isNotBlank() && text.isNotBlank()) { Text("Einbetten") } },
        dismissButton = { TextButton(onDismiss) { Text("Abbrechen") } },
    )
}
