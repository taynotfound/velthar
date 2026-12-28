package app.velthar.ui

import app.velthar.data.Lang
import app.velthar.data.label
import app.velthar.data.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    var wipe by remember { mutableStateOf<app.velthar.game.Village?>(null) }
    wipe?.let { v -> SureDialog(tr("${v.name} löschen?", "Delete ${v.name}?"), tr("Das Dorf verschwindet mit allen Leuten und Geheimnissen. Geschichten, die dort spielen, bleiben, aber der Erzähler kennt den Ort dann nicht mehr.", "The village goes, with everyone and every secret in it. Stories set there stay, but the narrator will no longer know the place."), tr("Löschen", "Delete"), { wipe = null }) { vm.deleteVillage(v.id) } }
    Scaffolded(tr("Dörfer", "Villages"), back) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(horizontal = Gap.page, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            item {
                Text(tr("Jedes Dorf hat eigene Leute, Familien, Läden, Geheimnisse und Aufträge, und der Erzähler hält sich daran. Welche Sorte soll es sein?", "Every village has its own people, families, shops, secrets and errands, and the narrator sticks to them. Which kind shall it be?"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.padding(top = Gap.m), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Morality.entries.forEach { m -> FilledTonalButton({ vm.generateVillage(m) }, modifier = Modifier.weight(1f), shapes = ButtonDefaults.shapes(), contentPadding = PaddingValues(horizontal = 8.dp)) { FitText(m.label, MaterialTheme.typography.labelMedium) } }
                }
            }
            // The newest on top: that is where you look after pressing the button.
            items(vm.profile.villages.asReversed(), key = { it.id }) { v -> VillageCard(v, Modifier.animateItem(), { go(Screen.Visit(v.id)) }) { wipe = v } }
        }
    }
}

/** A village as you see it from the road: a painting of what it is known for, in the light that suits its people. */
@Composable
private fun VillageCard(v: app.velthar.game.Village, modifier: Modifier, onOpen: () -> Unit, onWipe: () -> Unit) { val m = Morality.valueOf(v.morality)
    val view = remember(v.id) { val seed = visualSeed(v.id); View(roomFor(v.landmark)?.takeIf { r -> r !in setOf(Room.WATERSIDE, Room.SHIP, Room.HARBOUR) || !Regex("weit weg|far from").containsMatchIn(v.landmark) }?.takeIf { it.ordinal >= Room.MARKET.ordinal && it != Room.DUNGEON } ?: listOf(Room.PLAZA, Room.GATEWAY, Room.MARKET, Room.WATERSIDE, Room.LOOKOUT)[seed.mod(5)],
        when (m) { Morality.SKRUPEL -> 0.1f; Morality.NEUTRAL -> 0.28f; Morality.SKRUPELLOS -> 0.9f }, if (m == Morality.SKRUPELLOS) Weather.FOG else Weather.CLEAR, "velthar", seed) }
    Surface(onOpen, modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { Column {
        Box(Modifier.fillMaxWidth().height(132.dp)) { ScenePainting(view, Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.35f to androidx.compose.ui.graphics.Color.Transparent, 1f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.78f))))
            Text(v.name, Modifier.align(Alignment.BottomStart).padding(horizontal = Gap.l, vertical = Gap.m), style = MaterialTheme.typography.headlineSmallEmphasized, color = OnImage, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        Row(Modifier.padding(start = Gap.l, top = Gap.s, bottom = Gap.s, end = Gap.xs), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("${v.population} Einwohner · ${m.label} · ${v.quests.size} Aufträge", "${v.population} residents · ${m.label} · ${v.quests.size} errands"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (v.landmark.isNotBlank()) Text(v.landmark, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            IconButton(onWipe) { Icon(Icons.Default.DeleteOutline, tr("Löschen", "Delete"), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        } } }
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
                // What makes this place itself – the narrator gets the same, plus which rumors are true.
                if (v.landmark.isNotBlank()) ElevatedCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = MaterialTheme.shapes.extraLarge) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        @Composable fun line(icon: String, title: String, text: String) = Row {
                            Text(icon, Modifier.width(28.dp)); Column { Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary); Text(text, style = MaterialTheme.typography.bodyMedium) }
                        }
                        line("🏛️", tr("Wahrzeichen", "Landmark"), v.landmark)
                        line("🎎", tr("Brauch", "Custom"), v.custom)
                        line("🍲", tr("Spezialität", "Local dish"), v.specialty)
                        line("📖", tr("Legende", "Legend"), v.legend)
                        line("⚠️", tr("Aktuelle Sorge", "Current trouble"), v.trouble)
                        v.leaderId?.let { id -> byId[id] }?.let { line("👑", tr("Dorfvorsteher", "Village head"), "${it.name} (${label(it.role)}, ${it.age})") }
                    }
                }
                if (v.rumors.isNotEmpty()) {
                    SectionTitle(tr("Gerüchte", "Rumors"))
                    Text(tr("Antippen, um nachzusehen, ob es stimmt (Spoiler!).", "Tap to check whether it's true (spoiler!)."), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    v.rumors.forEach { ru ->
                        var shown by remember { mutableStateOf(false) }
                        Row(Modifier.fillMaxWidth().clickable { shown = !shown }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("🗣️ " + app.velthar.data.quoted(ru.text), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(if (!shown) "?" else if (ru.isTrue) tr("wahr", "true") else tr("gelogen", "false"), style = MaterialTheme.typography.labelLarge,
                                color = if (!shown) MaterialTheme.colorScheme.onSurfaceVariant else if (ru.isTrue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Text(tr("Orte: ", "Places: ") + v.venues.groupingBy { it }.eachCount().entries.joinToString { "${it.value}× ${label(it.key)}" }, style = MaterialTheme.typography.bodySmall)
                Text(tr("Rollen: ", "Roles: ") + v.counts.entries.joinToString { "${label(it.key)} ${it.value}" }, style = MaterialTheme.typography.bodySmall)
                SectionTitle("Quests")
                // Numbered and selectable: a name from quest 13 can be copied into the search below.
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Column { v.quests.forEachIndexed { i, q -> Text("${i + 1}. ${q.title}${if (q.secret) tr(" (geheim)", " (secret)") else ""}: ${q.description}", style = MaterialTheme.typography.bodySmall) } }
                }
                SectionTitle(tr("Einwohner (${v.npcs.size})", "Residents (${v.npcs.size})"))
                OutlinedTextField(filter, { filter = it }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Suche nach Name oder Rolle", "Search by name or role")) }, singleLine = true)
            }
            // Every word must fit somewhere: "Lifis Laternenschmied" finds the lantern smith called Lifis.
            val words = filter.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            items(v.npcs.filter { n -> words.all { w -> n.name.contains(w, true) || n.role.contains(w, true) || label(n.role).contains(w, true) } }.take(300), key = { it.id }) { n ->
                Column(Modifier.fillMaxWidth().clickable { open = if (open == n.id) null else n.id }.padding(vertical = 6.dp)) {
                    Text("${n.name} · ${label(n.role)} · ${n.age}", fontWeight = FontWeight.Medium)
                    if (open == n.id) {
                        Text(tr("${n.gender}${if (n.age >= 18) ", ${n.sexuality}" else ""}. ${n.background}. Ziel: ${n.goal}${if (n.needsHelp) " (braucht Hilfe)" else ""}", "${label(n.gender)}${if (n.age >= 18) ", ${label(n.sexuality)}" else ""}. ${n.background}. Goal: ${n.goal}${if (n.needsHelp) " (needs help)" else ""}"), style = MaterialTheme.typography.bodySmall)
                        n.partnerId?.let { Text("Partner: ${byId[it]?.name}", style = MaterialTheme.typography.bodySmall) }
                        if (n.childrenIds.isNotEmpty()) Text(tr("Kinder: ${n.childrenIds.mapNotNull { byId[it]?.name }.joinToString()}", "Children: ${n.childrenIds.mapNotNull { byId[it]?.name }.joinToString()}"), style = MaterialTheme.typography.bodySmall)
                        n.pet?.let { Text(tr("Haustier: $it", "Pet: $it"), style = MaterialTheme.typography.bodySmall) }
                        Text("Skills: ${n.skills.joinToString()}", style = MaterialTheme.typography.bodySmall)
                        if (n.forSale.isNotEmpty()) Text(tr("Verkauft: ${n.forSale.joinToString()}", "Sells: ${n.forSale.joinToString()}"), style = MaterialTheme.typography.bodySmall)
                        n.secret?.let { Text(tr("Geheimnis: $it", "Secret: $it"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
                        Text(tr("Beziehungen: ", "Relations: ") + n.relations.take(8).joinToString { "${byId[it.targetId]?.name} (${label(it.kind)})" }, style = MaterialTheme.typography.labelSmall)
                    }
                    HorizontalDivider(Modifier.padding(top = 6.dp))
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
            item { Text(tr("Jeder Skill max. Stufe ${Skills.MAX_LEVEL}. Alle 5 Stufen eine neue Fähigkeit. Für Crossover brauchst du die Skilltrees beider Welten.", "Each skill goes up to level ${Skills.MAX_LEVEL}. A new ability every 5 levels. Crossovers need the skill trees of both worlds."), style = MaterialTheme.typography.bodySmall) }
            Skills.trees.forEach { (world, defs) ->
                item { SectionTitle(if (world == "lernen") tr("Lernen", "Learning") else world.replaceFirstChar { it.uppercase() }) }
                items(defs) { d ->
                    val p = mine.firstOrNull { it.skill == d.name }
                    val lvl = p?.level ?: 0
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text(label(d.name), Modifier.weight(1f), fontWeight = FontWeight.Medium); if (world != "lernen") DiceBonus(mine, d.name); Text("Lv $lvl/${Skills.MAX_LEVEL}") }
                        WavyProgress(lvl / Skills.MAX_LEVEL.toFloat())
                        Text(d.milestones.mapIndexed { i, m -> ((if (lvl >= (i + 1) * 5) "✓ " else "· ") + label(m)).replace(' ', '\u00A0') }.joinToString("   "), style = MaterialTheme.typography.labelSmall)
                        Text(tr("Lernen bei: ", "Learn from: ") + label(d.teachers), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
            val extra = mine.filter { Skills.def(it.skill) == null }
            if (extra.isNotEmpty()) {
                item { SectionTitle(tr("Im Spiel erlernt", "Learned in play")) }
                items(extra) { Column(Modifier.padding(vertical = 6.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Text(label(it.skill), Modifier.weight(1f), fontWeight = FontWeight.Medium); DiceBonus(mine, it.skill); Text("Lv ${it.level}/${Skills.MAX_LEVEL}") }; WavyProgress(it.level / Skills.MAX_LEVEL.toFloat()) } }
            }
        }
    }
}

/** What a skill adds to a roll in the adventures (game/Checks.kt). */
@Composable
private fun DiceBonus(skills: List<app.velthar.data.SkillProgress>, skill: String) { val b = app.velthar.game.Checks.bonus(skills, skill); if (b > 0) tr("+$b beim Würfeln", "+$b on rolls").let { said -> Text("🎲 +$b", Modifier.padding(start = 8.dp, end = 10.dp).semantics { contentDescription = said }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false) } }

// ------------------------------------------------------------------ worlds

@Composable
fun WorldsScreen(vm: AppViewModel, back: () -> Unit, go: (Screen) -> Unit) {
    var editing by remember { mutableStateOf<World?>(null) }
    Scaffolded(tr("Welten & Quellen", "Worlds & sources"), back, actions = {
        IconButton({ editing = World() }) { Icon(Icons.Default.Add, tr("Neue Welt", "New world")) }
    }) { pad ->
        val e = editing
        if (e != null) {
            Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
                var w by remember(e.id) { mutableStateOf(e) }
                OutlinedTextField(w.name, { w = w.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Name") })
                OutlinedTextField(w.genre, { w = w.copy(genre = it) }, Modifier.fillMaxWidth(), label = { Text(tr("Genre/Ton", "Genre/tone")) })
                OutlinedTextField(w.lore, { w = w.copy(lore = it) }, Modifier.fillMaxWidth(), label = { Text(tr("Weltbibel / Quellen-Auszüge / Backgroundstory", "World bible / source excerpts / background story")) }, minLines = 10)
                Text(tr("Der Erzähler nutzt NUR diesen Text als Quelle – keine spontane Internet-Recherche.", "The narrator uses ONLY this text as a source – no spontaneous web research."), style = MaterialTheme.typography.labelSmall)
                Row {
                    TextButton({ editing = null }) { Text(tr("Abbrechen", "Cancel")) }
                    Button({ if (w.name.isNotBlank()) { vm.saveWorld(w); editing = null } }) { Text(tr("Speichern", "Save")) }
                }
            }
        } else LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            val open = app.velthar.game.Cities.ids(vm.profile.filters.fsk)   // these worlds have a city you can walk through (game/Cities.kt)
            items(vm.worlds) { w ->
                Card(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable(enabled = !w.builtIn) { editing = w }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(w.name + if (w.builtIn) tr(" (eingebaut)", " (built-in)") else "", fontWeight = FontWeight.SemiBold)
                        Text(w.genre, style = MaterialTheme.typography.bodySmall)
                        Text(w.lore.take(160) + "…", style = MaterialTheme.typography.labelSmall)
                        if (w.id in open) TextButton({ go(Screen.Visit(w.id)) }) { Text(tr("Hingehen", "Go there")) }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ settings

@OptIn(ExperimentalLayoutApi::class)
/** The rooms of the settings. [key]: what a hint elsewhere names to lead straight there. */
private enum class SetPage(val key: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, private val de: String, private val en: String) {
    LOOK("look", Icons.Default.Palette, "Sprache und Aussehen", "Language and appearance"), SOUND("sound", Icons.Default.MusicNote, "Klang", "Sound"), AI("ai", Icons.Default.Bolt, "KI-Anbieter", "AI providers"),
    FILTER("filter", Icons.Default.Tune, "Filter", "Filters"), NOTES("notes", Icons.Default.Notifications, "Benachrichtigungen", "Notifications"), SAFE("safe", Icons.Default.Lock, "Sicherung und Code", "Backup and code"), UPDATE("update", Icons.Default.SystemUpdate, "Updates", "Updates");
    val title get() = tr(de, en)
}

/** What is set there right now, so that you often need not open it. */
private fun state(p: SetPage, vm: AppViewModel): String { val s = vm.data.settings; val f = vm.profile.filters
    return when (p) {
        SetPage.LOOK -> (if (Lang.en) "English" else "Deutsch") + " · " + when (s.themeMode) { "light" -> tr("Hell", "Light"); "dark" -> tr("Dunkel", "Dark"); else -> tr("wie das Handy", "same as the phone") }
        SetPage.SOUND -> (if (s.music) tr("Musik an", "Music on") else tr("Musik aus", "Music off")) + " · " + if (s.autoRead) tr("liest vor", "reads aloud") else tr("Stimmen und Geräusche", "voices and effects")
        SetPage.AI -> if (vm.anyProviderReady) tr("Bereit", "Ready") + " · " + app.velthar.ai.ProviderDefs.byId(vm.providerOrder.first()).label else tr("Noch nicht eingerichtet", "Not set up yet")
        SetPage.FILTER -> "FSK ${f.fsk} · " + when (f.romance) { 0 -> tr("keine Romantik", "no romance"); 1 -> "Flirt"; else -> tr("Romantik", "Romance") }
        SetPage.NOTES -> tr("Wer dich wann anschreiben darf", "Who may write to you, and when")
        SetPage.SAFE -> if (s.pinHash != null) tr("Mit Code gesichert", "Protected with a code") else tr("Kein Code gesetzt", "No code set")
        SetPage.UPDATE -> vm.update?.let { tr("Neu: Version ${it.version}", "New: version ${it.version}") } ?: "Version ${vm.appVersion}" } }

@Composable
fun SettingsScreen(vm: AppViewModel, back: () -> Unit) {
    // Led here by a hint: back goes to where the hint was.
    val led = remember { vm.settingsAt?.let { k -> SetPage.entries.firstOrNull { it.key == k } }.also { vm.settingsAt = null } }
    var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(led) }
    val up = { if (page == null || page == led) back() else page = null }
    androidx.activity.compose.BackHandler(page != null) { up() }
    val at = page
    Scaffolded(at?.title ?: "System", up) { pad -> key(at) {
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            if (at == null) SetPage.entries.forEach { p -> SetDoor(p.icon, p.title, state(p, vm), alert = p == SetPage.AI && !vm.anyProviderReady || p == SetPage.UPDATE && vm.update != null) { page = p } }
            else SettingsPage(vm, at)
            Spacer(Modifier.height(40.dp))
        } }
    }
}

@Composable
private fun SetDoor(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, state: String, alert: Boolean, onOpen: () -> Unit) { val cs = MaterialTheme.colorScheme
    Surface(onOpen, Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Row(Modifier.heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(24.dp), tint = cs.primary); Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium); Text(state, style = MaterialTheme.typography.bodySmall, color = if (alert) cs.error else cs.onSurfaceVariant) }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant) } } }

@Composable
private fun SettingsPage(vm: AppViewModel, page: SetPage) {
    val s = vm.data.settings
    val f = vm.profile.filters
    fun filt(t: (app.velthar.data.Filters) -> app.velthar.data.Filters) = vm.updateProfile { it.copy(filters = t(it.filters)) }
    when (page) {
        SetPage.LOOK -> {
            SectionTitle(tr("Sprache", "Language"))
            ChoiceGroup(listOf(false to "Deutsch", true to "English"), Lang.en, { vm.setLanguage(it) })
            SectionTitle(tr("Aussehen", "Appearance"))
            ChoiceGroup(listOf("system" to "System", "light" to tr("Hell", "Light"), "dark" to tr("Dunkel", "Dark")), s.themeMode, { m -> vm.updateSettings { it.copy(themeMode = m) } })
            SwitchRow(tr("Farben vom Hintergrundbild (Material You)", "Colours from the wallpaper (Material You)"), s.dynamicColor) { v -> vm.updateSettings { it.copy(dynamicColor = v) } }
            Text(tr("Textgröße", "Text size"), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
            ChoiceGroup(listOf(0.9f to "A−", 1f to "A", 1.15f to "A+", 1.3f to "A++"), s.textScale, { v -> vm.updateSettings { it.copy(textScale = v) } })
            SectionTitle(tr("Ansicht", "View"))
            SwitchRow(tr("Klassische Leiste unten (Zuhause · Stadt · Begleiter · Storys) statt nur der Stadt", "Classic bar at the bottom (Home · Town · Companions · Stories) instead of the town only"), s.tabBar) { v ->
                vm.updateSettings { it.copy(tabBar = v) }
            }
        }
        SetPage.SOUND -> {
            SwitchRow(tr("Hintergrundmusik, die zur Szene passt", "Background music that fits the scene"), s.music) { v ->
                vm.updateSettings { it.copy(music = v) }
                // Switching it on plays right away, so you hear that it works.
                if (v) vm.scoreScene("menu", vm.menuMood()) else app.velthar.ai.Music.stopAll()
            }
            if (s.music) LabeledSlider(tr("Lautstärke", "Volume"), kotlin.math.round(s.musicVolume * 10).toInt(), 0, 10, tr("aus", "off") to tr("laut", "loud")) { v -> vm.updateSettings { it.copy(musicVolume = v / 10f) }; app.velthar.ai.Music.setVolume(v / 10f) }
            SwitchRow(tr("Soundeffekte (Senden, Antworten, Münzen … und Geräusche in der 3D-Stadt)", "Sound effects (send, replies, coins … and what you hear in the 3D town)"), s.sfx) { v ->
                vm.updateSettings { it.copy(sfx = v) }; if (v) vm.sfx(app.velthar.ai.Sfx.WARMER)
            }
            SwitchRow(tr("Geräusche des Orts in Abenteuern und am Lagerfeuer (Meer, Regen, Feuer …)", "Sounds of the place in adventures and by the campfire (sea, rain, fire …)"), s.sceneSound) { v -> vm.updateSettings { it.copy(sceneSound = v) } }
            SwitchRow(tr("Leichtes Vibrieren bei schönen Momenten", "Light vibration for good moments"), s.haptics) { v -> vm.updateSettings { it.copy(haptics = v) } }
            SwitchRow(tr("Antworten automatisch vorlesen", "Read replies aloud automatically"), s.autoRead) { v -> vm.updateSettings { it.copy(autoRead = v) } }
            SwitchRow(tr("Neue Lieder sofort abspielen", "Play new songs right away"), s.autoPlaySongs) { v -> vm.updateSettings { it.copy(autoPlaySongs = v) } }
            VoiceSetup(vm)
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ vm.speak(null, tr("Willkommen in Velthar. Die Schönheit hat Zähne.", "Welcome to Velthar. Beauty has teeth.")) }, shapes = ButtonDefaults.shapes()) {
                    Text(tr("🔊 Erzähler testen", "🔊 Test narrator"))
                }
                OutlinedButton({
                    runCatching { ctx.startActivity(android.content.Intent("com.android.settings.TTS_SETTINGS").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { vm.error = tr("Öffne Android-Einstellungen → System → Sprache → Sprachausgabe.", "Open Android Settings → System → Language → Text-to-speech.") }
                }, shapes = ButtonDefaults.shapes()) { Text(tr("Handy-Stimmen", "Phone voices")) }
            }
            Text(tr("„Handy-Stimmen“ öffnet die Android-Sprachausgabe (nur für die Einstellung „Android“).",
                "\"Phone voices\" opens Android's text-to-speech settings (only for the \"Android\" setting)."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tr("Die Musik entsteht live auf dem Handy – offline, ohne Download. Sie wechselt mit der Stimmung: Taverne, Wald, Nacht, Gefahr, Kampf, Trauer, Romantik, Lagerfeuer …",
                "The music is generated live on the phone – offline, no download. It follows the mood: tavern, forest, night, danger, battle, sorrow, romance, campfire …"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SetPage.AI -> {
            ProvidersSection(vm)
            SectionTitle(tr("Antworten", "Replies"))
            Text(tr("Antworttiefe (nur Claude)", "Reply depth (Claude only)"), style = MaterialTheme.typography.labelMedium)
            ChoiceGroup(listOf("low" to tr("Schnell", "Fast"), "medium" to "Normal", "high" to tr("Gründlich", "Thorough")), s.effort, { k -> vm.updateSettings { it.copy(effort = k) } })
            SwitchRow(tr("Multi-KI-Pipeline (Drehbuch → Autor → Stil/Abgleich, 3 Aufrufe)", "Multi-AI pipeline (script → author → style/review, 3 calls)"), s.pipeline) { v -> vm.updateSettings { it.copy(pipeline = v) } }
            SwitchRow(tr("Datensparmodus (kürzere Antworten)", "Data saver (shorter replies)"), s.dataSaver) { v -> vm.updateSettings { it.copy(dataSaver = v) } }

        }
        SetPage.FILTER -> {
            Text(tr("Altersfreigabe", "Age rating"), style = MaterialTheme.typography.labelMedium)
            ChoiceGroup(listOf(12, 16, 18).map { it to "FSK $it" }, f.fsk, { a -> filt { it.copy(fsk = a) } })
            FskHint()
            Text(tr("Romantik", "Romance"), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelMedium)
            ChoiceGroup(listOf(0 to tr("Keine", "None"), 1 to "Flirt", 2 to tr("Romantik", "Romance")), f.romance, { i -> filt { it.copy(romance = i) } })
            Text(tr("Romantik blendet bei Intimität ab (Fade-to-black).", "Romance fades to black at intimate moments."), Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LabeledSlider(tr("Gewalt", "Violence"), f.violence, 0, 3, tr("keine", "none") to tr("drastisch", "graphic")) { v -> filt { it.copy(violence = v) } }
            SwitchRow(tr("Blut", "Blood"), f.blood) { v -> filt { it.copy(blood = v) } }
            SwitchRow(tr("Organe / Gore", "Organs / gore"), f.gore) { v -> filt { it.copy(gore = v) } }
            SwitchRow(tr("Beleidigungen", "Insults"), f.insults) { v -> filt { it.copy(insults = v) } }
            TriggerEditor(vm)
            SwitchRow(tr("Selbstgeschriebene Antworten", "Write your own replies"), f.freeText) { v -> filt { it.copy(freeText = v) } }
            SwitchRow(tr("Crossover zwischen Welten", "Crossover between worlds"), f.crossover) { v -> filt { it.copy(crossover = v) } }
            LabeledSlider(tr("Zeitfenster der Weltgeschichte (Jahre)", "World history time window (years)"), f.timeWindowYears, 50, 150, tr("50 Jahre", "50 years") to tr("150 Jahre", "150 years")) { v -> filt { it.copy(timeWindowYears = v) } }

        }
        SetPage.NOTES -> NotificationSettings(vm)
        SetPage.SAFE -> {
            var pin by remember { mutableStateOf("") }
            SectionTitle(tr("Sicherung", "Backup"))
            val saveLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { vm.exportBackup(it) } }
            val loadLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.importBackup(it) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ saveLauncher.launch("velthar-sicherung-${java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date())}.json") }, shapes = ButtonDefaults.shapes()) { Text(tr("💾 Sichern", "💾 Back up")) }
                OutlinedButton({ loadLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, shapes = ButtonDefaults.shapes()) { Text(tr("📦 Wiederherstellen", "📦 Restore")) }
            }
            Text(tr("Alle Spielstände, Chats und Storys in einer Datei – für ein neues Handy. API-Schlüssel und PIN werden nicht gesichert, Bilder auch nicht.",
                "All saves, chats and stories in one file – for a new phone. API keys and PIN are not included, nor are pictures."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SectionTitle(tr("Privatsphäre", "Privacy"))
            Text(if (s.pinHash != null) tr("Startbildschirm ist mit Code gesichert.", "Start screen is protected with a code.") else tr("Kein Code gesetzt.", "No code set."), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(12) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(tr("Neuer Code", "New code")) }, supportingText = { Text(tr("Mindestens 4 Ziffern", "At least 4 digits")) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ vm.setPin(pin); pin = "" }, enabled = pin.length >= 4) { Text(if (s.pinHash != null) tr("Code ändern", "Change code") else tr("Code setzen", "Set code")) }
                if (s.pinHash != null) TextButton({ vm.setPin(null) }) { Text(tr("Entfernen", "Remove")) }
            }
            SectionTitle(tr("Neu anfangen", "Start over"))
            var resetAll by remember { mutableStateOf(false) }
            Text(tr("Alle Chats und Storys auf Anfang – zum Testen oder für einen frischen Start. Einzelne Chats und Storys setzt du über ihr ⋮-Menü zurück.",
                "Every chat and story back to the start – for testing or a fresh start. Single chats and stories reset from their ⋮ menu."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton({ resetAll = true }, Modifier.padding(top = 6.dp)) { Text(tr("Alles auf Anfang …", "Everything back to the start …"), color = MaterialTheme.colorScheme.error) }
            if (resetAll) ResetAllDialog(vm) { resetAll = false }
        }
        SetPage.UPDATE -> UpdateSection(vm)
    }
}
