package app.velthar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.ai.ClaudeClient
import app.velthar.data.World
import app.velthar.game.Morality
import app.velthar.game.Skills

// ------------------------------------------------------------------ villages

@Composable
fun VillagesScreen(vm: AppViewModel, go: (Screen) -> Unit, back: () -> Unit) {
    Scaffolded("Dorf-Generator", back) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            item {
                Text("Erzeugt ein festes Dorf mit Einwohnern, Familien, Händlerinventar, Kriminellen, Geheimnissen und Quests. Der Erzähler muss sich daran halten.", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Morality.entries.forEach { m -> OutlinedButton({ vm.generateVillage(m) }) { Text(m.label, style = MaterialTheme.typography.labelSmall) } }
                }
            }
            items(vm.profile.villages, key = { it.id }) { v ->
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { go(Screen.VillageDetail(v.id)) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(v.name, fontWeight = FontWeight.SemiBold)
                            Text("${v.population} Einwohner · ${Morality.valueOf(v.morality).label} · ${v.quests.size} Quests", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton({ vm.deleteVillage(v.id) }) { Icon(Icons.Default.Delete, "Löschen") }
                    }
                }
            }
        }
    }
}

@Composable
fun VillageDetailScreen(vm: AppViewModel, id: String, back: () -> Unit) {
    val v = vm.profile.villages.firstOrNull { it.id == id } ?: run { back(); return }
    var filter by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    val byId = v.npcs.associateBy { it.id }
    Scaffolded(v.name, back) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            item {
                Text("Orte: " + v.venues.groupingBy { it }.eachCount().entries.joinToString { "${it.value}× ${it.key}" }, style = MaterialTheme.typography.bodySmall)
                Text("Rollen: " + v.counts.entries.joinToString { "${it.key} ${it.value}" }, style = MaterialTheme.typography.bodySmall)
                SectionTitle("Quests")
                v.quests.forEach { q -> Text("• ${q.title}${if (q.secret) " (geheim)" else ""}: ${q.description}", style = MaterialTheme.typography.bodySmall) }
                SectionTitle("Einwohner (${v.npcs.size})")
                OutlinedTextField(filter, { filter = it }, Modifier.fillMaxWidth(), placeholder = { Text("Suche nach Name oder Rolle") }, singleLine = true)
            }
            items(v.npcs.filter { filter.isBlank() || it.name.contains(filter, true) || it.role.contains(filter, true) }.take(300), key = { it.id }) { n ->
                Column(Modifier.fillMaxWidth().clickable { open = if (open == n.id) null else n.id }.padding(vertical = 6.dp)) {
                    Text("${n.name} · ${n.role} · ${n.age}", fontWeight = FontWeight.Medium)
                    if (open == n.id) {
                        Text("${n.gender}, ${n.sexuality}. ${n.background}. Ziel: ${n.goal}${if (n.needsHelp) " (braucht Hilfe)" else ""}", style = MaterialTheme.typography.bodySmall)
                        n.partnerId?.let { Text("Partner: ${byId[it]?.name}", style = MaterialTheme.typography.bodySmall) }
                        if (n.childrenIds.isNotEmpty()) Text("Kinder: ${n.childrenIds.mapNotNull { byId[it]?.name }.joinToString()}", style = MaterialTheme.typography.bodySmall)
                        n.pet?.let { Text("Haustier: $it", style = MaterialTheme.typography.bodySmall) }
                        Text("Skills: ${n.skills.joinToString()}", style = MaterialTheme.typography.bodySmall)
                        if (n.forSale.isNotEmpty()) Text("Verkauft: ${n.forSale.joinToString()}", style = MaterialTheme.typography.bodySmall)
                        n.secret?.let { Text("Geheimnis: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
                        Text("Beziehungen: " + n.relations.take(8).joinToString { "${byId[it.targetId]?.name} (${it.kind})" }, style = MaterialTheme.typography.labelSmall)
                    }
                    HorizontalDivider(Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ learning

@Composable
fun LearnScreen(vm: AppViewModel, back: () -> Unit) {
    var topic by remember { mutableStateOf("Italienisch – Vokabeln") }
    var skill by remember { mutableStateOf("Sprachkenntnisse") }
    var answers by remember { mutableStateOf(listOf<String>()) }
    var result by remember { mutableStateOf<Int?>(null) }
    val q = vm.quiz
    Scaffolded("Lerneinheiten", back) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            BusyBar(vm)
            Text("Lerneinheiten erhöhen deinen Skill und bringen Münzen und XP. 4/5 richtig = +1 Skillstufe.", style = MaterialTheme.typography.bodySmall)
            if (q == null) {
                OutlinedTextField(topic, { topic = it }, Modifier.fillMaxWidth(), label = { Text("Thema") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Skills.trees.getValue("lernen").forEach { s -> FilterChip(skill == s.name, { skill = s.name }, label = { Text(s.name) }) }
                }
                Button({ result = null; answers = List(5) { "" }; vm.startQuiz(topic, skill) }, enabled = vm.busy == null) { Text("Einheit starten") }
                result?.let { Text("Ergebnis: $it/5 richtig (+${it * 6} 🪙)", Modifier.padding(top = 12.dp), fontWeight = FontWeight.SemiBold) }
            } else {
                SectionTitle(q.topic)
                if (answers.size != q.items.size) answers = List(q.items.size) { "" }
                q.items.forEachIndexed { i, item ->
                    Text("${i + 1}. ${item.first}", Modifier.padding(top = 8.dp))
                    OutlinedTextField(answers[i], { v -> answers = answers.toMutableList().also { it[i] = v } }, Modifier.fillMaxWidth(), singleLine = true)
                    if (result != null) Text("Lösung: ${item.second}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
                if (result == null) Button({ result = vm.finishQuiz(skill, answers) }, Modifier.padding(top = 12.dp)) { Text("Abgeben") }
                else {
                    Text("Ergebnis: $result/${q.items.size}", fontWeight = FontWeight.SemiBold)
                    TextButton({ vm.quiz = null }) { Text("Neue Einheit") }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ skills

@Composable
fun SkillsScreen(vm: AppViewModel, back: () -> Unit) {
    val mine = vm.profile.skills
    Scaffolded("Skilltrees", back) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            item { Text("Jeder Skill max. Stufe ${Skills.MAX_LEVEL}. Alle 5 Stufen eine neue Fähigkeit. Für Crossover brauchst du die Skilltrees beider Welten.", style = MaterialTheme.typography.bodySmall) }
            Skills.trees.forEach { (world, defs) ->
                item { SectionTitle(if (world == "lernen") "Lernen" else world.replaceFirstChar { it.uppercase() }) }
                items(defs) { d ->
                    val p = mine.firstOrNull { it.skill == d.name }
                    val lvl = p?.level ?: 0
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Row { Text(d.name, Modifier.weight(1f), fontWeight = FontWeight.Medium); Text("Lv $lvl/${Skills.MAX_LEVEL}") }
                        LinearProgressIndicator({ lvl / Skills.MAX_LEVEL.toFloat() }, Modifier.fillMaxWidth().padding(vertical = 2.dp))
                        Text(d.milestones.mapIndexed { i, m -> if (lvl >= (i + 1) * 5) "✓ $m" else "· $m" }.joinToString("   "), style = MaterialTheme.typography.labelSmall)
                        Text("Lernen bei: ${d.teachers}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
            val extra = mine.filter { Skills.def(it.skill) == null }
            if (extra.isNotEmpty()) {
                item { SectionTitle("Im Spiel erlernt") }
                items(extra) { Text("${it.skill}: Lv ${it.level}") }
            }
        }
    }
}

// ------------------------------------------------------------------ worlds

@Composable
fun WorldsScreen(vm: AppViewModel, back: () -> Unit) {
    var editing by remember { mutableStateOf<World?>(null) }
    Scaffolded("Welten & Quellen", back, actions = {
        IconButton({ editing = World() }) { Icon(Icons.Default.Add, "Neue Welt") }
    }) { pad ->
        val e = editing
        if (e != null) {
            Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
                var w by remember(e.id) { mutableStateOf(e) }
                OutlinedTextField(w.name, { w = w.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Name") })
                OutlinedTextField(w.genre, { w = w.copy(genre = it) }, Modifier.fillMaxWidth(), label = { Text("Genre/Ton") })
                OutlinedTextField(w.lore, { w = w.copy(lore = it) }, Modifier.fillMaxWidth(), label = { Text("Weltbibel / Quellen-Auszüge / Backgroundstory") }, minLines = 10)
                Text("Der Erzähler nutzt NUR diesen Text als Quelle – keine spontane Internet-Recherche.", style = MaterialTheme.typography.labelSmall)
                Row {
                    TextButton({ editing = null }) { Text("Abbrechen") }
                    Button({ if (w.name.isNotBlank()) { vm.saveWorld(w); editing = null } }) { Text("Speichern") }
                }
            }
        } else LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            items(vm.worlds) { w ->
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable(enabled = !w.builtIn) { editing = w }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(w.name + if (w.builtIn) " (eingebaut)" else "", fontWeight = FontWeight.SemiBold)
                        Text(w.genre, style = MaterialTheme.typography.bodySmall)
                        Text(w.lore.take(160) + "…", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ profile

@Composable
fun ProfileScreen(vm: AppViewModel, back: () -> Unit, go: (Screen) -> Unit) {
    var newName by remember { mutableStateOf("") }
    Scaffolded("Profil & Spielstände", back) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            SectionTitle("Spielstände")
            vm.data.profiles.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(p.id == vm.profile.id, { vm.switchProfile(p.id) })
                    Text("${p.name} · Lv ${p.level} · 🪙 ${p.coins}", Modifier.weight(1f))
                    if (vm.data.profiles.size > 1) IconButton({ vm.deleteProfile(p.id) }) { Icon(Icons.Default.Delete, "Löschen") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newName, { newName = it }, Modifier.weight(1f), placeholder = { Text("Neuer Spielstand") }, singleLine = true)
                TextButton({ vm.addProfile(newName); newName = "" }) { Text("Anlegen") }
            }
            OutlinedButton({ go(Screen.EditCharacter(vm.playerCharacter?.id, player = true)) }, Modifier.padding(top = 8.dp)) { Text("Eigene Spielfigur bearbeiten") }
            PreferencesEditor(vm)
            Spacer(Modifier.height(40.dp))
        }
    }
}

// ------------------------------------------------------------------ settings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, back: () -> Unit) {
    val s = vm.data.settings
    val f = vm.profile.filters
    fun filt(t: (app.velthar.data.Filters) -> app.velthar.data.Filters) = vm.updateProfile { it.copy(filters = t(it.filters)) }
    var key by remember { mutableStateOf(s.apiKey) }
    var pin by remember { mutableStateOf("") }
    Scaffolded("System", back) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            SectionTitle("Claude verbinden")
            OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("Anthropic API-Schlüssel") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
            TextButton({ vm.updateSettings { it.copy(apiKey = key.trim()) }; vm.error = "Schlüssel gespeichert." }) { Text("Schlüssel speichern") }
            Text("Modell", style = MaterialTheme.typography.labelMedium)
            ClaudeClient.MODELS.forEach { (id, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(s.model == id, { vm.updateSettings { it.copy(model = id) } }); Text(label)
                }
            }
            Text("Antworttiefe (Effort)", style = MaterialTheme.typography.labelMedium)
            Row { listOf("low" to "Schnell", "medium" to "Normal", "high" to "Gründlich").forEach { (k, l) -> FilterChip(s.effort == k, { vm.updateSettings { it.copy(effort = k) } }, label = { Text(l) }, modifier = Modifier.padding(end = 6.dp)) } }
            Text("Tipp: Haiku + Schnell + Pipeline aus + Datensparmodus = günstigste Einstellung.", style = MaterialTheme.typography.labelSmall)
            SwitchRow("Multi-KI-Pipeline (Drehbuch → Autor → Stil/Abgleich, ~3× Kosten, Helfer laufen auf Haiku)", s.pipeline) { v -> vm.updateSettings { it.copy(pipeline = v) } }
            SwitchRow("Datensparmodus (kürzere Antworten)", s.dataSaver) { v -> vm.updateSettings { it.copy(dataSaver = v) } }

            SectionTitle("Filter")
            Text("Altersfreigabe", style = MaterialTheme.typography.labelMedium)
            Row { listOf(12, 16, 18).forEach { a -> FilterChip(f.fsk == a, { filt { it.copy(fsk = a) } }, label = { Text("FSK $a") }, modifier = Modifier.padding(end = 6.dp)) } }
            Text("Romantik", style = MaterialTheme.typography.labelMedium)
            FlowRow { listOf("Keine", "Flirt", "Romantik (Fade-to-black)").forEachIndexed { i, l -> FilterChip(f.romance == i, { filt { it.copy(romance = i) } }, label = { Text(l) }, modifier = Modifier.padding(end = 6.dp)) } }
            LabeledSlider("Gewalt (0 keine – 3 drastisch)", f.violence, 0, 3) { v -> filt { it.copy(violence = v) } }
            SwitchRow("Blut", f.blood) { v -> filt { it.copy(blood = v) } }
            SwitchRow("Organe / Gore", f.gore) { v -> filt { it.copy(gore = v) } }
            SwitchRow("Beleidigungen", f.insults) { v -> filt { it.copy(insults = v) } }
            SwitchRow("Selbstgeschriebene Antworten", f.freeText) { v -> filt { it.copy(freeText = v) } }
            SwitchRow("Crossover zwischen Welten", f.crossover) { v -> filt { it.copy(crossover = v) } }
            LabeledSlider("Zeitfenster der Weltgeschichte (Jahre)", f.timeWindowYears, 50, 150) { v -> filt { it.copy(timeWindowYears = v) } }

            SectionTitle("Privatsphäre")
            Text(if (s.pinHash != null) "Startbildschirm ist mit Code gesichert." else "Kein Code gesetzt.", style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(pin, { pin = it.filter(Char::isDigit) }, Modifier.weight(1f), placeholder = { Text("Neuer Code (min. 4)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                TextButton({ vm.setPin(pin); pin = "" }, enabled = pin.length >= 4) { Text("Setzen") }
                TextButton({ vm.setPin(null) }) { Text("Entfernen") }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}
