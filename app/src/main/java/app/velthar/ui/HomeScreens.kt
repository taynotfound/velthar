package app.velthar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.ai.Prompts

@Composable
fun LockScreen(vm: AppViewModel) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Lock, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text("Velthar", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text("Die Schönheit hat Zähne.", color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            pin, { pin = it; wrong = false }, label = { Text("Code") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), isError = wrong,
        )
        Spacer(Modifier.height(12.dp))
        Button({ wrong = !vm.tryUnlock(pin) }) { Text("Entsperren") }
    }
}

private data class AppTile(val label: String, val icon: ImageVector, val screen: Screen)

private val MASCOT_TIPS = listOf(
    "Pip räuspert sich: »Ein Geschenk in Velthar ist selten nur ein Geschenk. Lies erst das Kleingedruckte.«",
    "Pip zupft an deinem Ärmel: »Der Händler hat nicht alles. Wirklich nicht. Hör auf zu fragen.«",
    "Pip: »Lerneinheiten bringen Münzen. Und Bildung. Hauptsächlich Münzen.«",
    "Pip, streng: »Benimm dich bei der Runenmeisterin. Oder zumindest… stilvoll.«",
    "Pip: »Ein niedliches Tier ist keine Sicherheitsgarantie. Ich zum Beispiel beiße.«",
)

@Composable
fun HomeScreen(vm: AppViewModel, go: (Screen) -> Unit) {
    val p = vm.profile
    val tiles = listOf(
        AppTile("Begleiter", Icons.Default.Favorite, Screen.Companions),
        AppTile("Storys", Icons.Default.AutoStories, Screen.Stories),
        AppTile("Dörfer", Icons.Default.Castle, Screen.Villages),
        AppTile("Lernen", Icons.Default.School, Screen.Learn),
        AppTile("Skills", Icons.Default.AccountTree, Screen.SkillsScreen),
        AppTile("Welten", Icons.Default.Public, Screen.Worlds),
        AppTile("Profil", Icons.Default.Person, Screen.Profile),
        AppTile("System", Icons.Default.Settings, Screen.Settings),
    )
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Level ${p.level} · ${p.xp % 100}/100 XP", color = MaterialTheme.colorScheme.secondary)
            }
            StatPill("🪙 ${p.coins}")
            Spacer(Modifier.width(6.dp))
            StatPill("✉ ${p.freeMessagesLeft}")
        }
        if (!vm.anyProviderReady) {
            Card(Modifier.fillMaxWidth().padding(top = 12.dp).clickable { go(Screen.Settings) }) {
                Text("⚠ Noch keine KI eingerichtet. Tippe hier – kostenlos per OpenRouter-Schlüssel oder mit einem Modell direkt auf dem Handy.", Modifier.padding(12.dp))
            }
        }
        vm.downloads.firstOrNull()?.let { d ->
            Text(if (d.waitingForWifi) "KI-Modell wartet auf WLAN" else "KI-Modell lädt: ${(d.progress * 100).toInt()} %",
                style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
            LinearProgressIndicator({ d.progress }, Modifier.fillMaxWidth())
        }
        vm.lastProvider?.let { Text("Letzte Antwort von: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary) }
        if (vm.dailyQuestionsPending) DailyQuestionsCard(vm)
        Card(Modifier.fillMaxWidth().padding(top = 12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🦉", fontSize = 28.sp)
                Spacer(Modifier.width(10.dp))
                Text(remember { MASCOT_TIPS.random() }, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(GridCells.Fixed(4), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(tiles) { t ->
                Column(
                    Modifier.clickable { go(t.screen) }.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(60.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(t.icon, t.label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp)) }
                    }
                    Text(t.label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun DailyQuestionsCard(vm: AppViewModel) {
    val (q1, q2) = vm.dailyQuestions()
    var a1 by remember { mutableStateOf("") }
    var a2 by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text("Tagesfragen (+20 🪙)", fontWeight = FontWeight.SemiBold)
            Text(q1, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(a1, { a1 = it }, Modifier.fillMaxWidth(), singleLine = true)
            Text(q2, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            OutlinedTextField(a2, { a2 = it }, Modifier.fillMaxWidth(), singleLine = true)
            TextButton({ vm.answerDaily(a1, a2) }, enabled = a1.isNotBlank() || a2.isNotBlank()) { Text("Antworten") }
        }
    }
}

@Composable
fun OnboardingScreen(vm: AppViewModel) {
    var step by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("Willkommen in Velthar", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Ein paar Fragen, damit wir dich dort abholen, wo du wirklich stehst. Alles optional, alles nur lokal gespeichert.", color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(12.dp))
        if (step == 0) {
            var name by remember { mutableStateOf(vm.profile.name) }
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Spielstand-Name") }, singleLine = true)
            SectionTitle("1 · Handy prüfen")
            LaunchedEffect(Unit) { vm.runDeviceSetup() }
            DeviceCheckCard(vm)
            vm.downloads.forEach { d ->
                Text(if (d.waitingForWifi) "${d.file}: wartet auf WLAN" else "${d.file}: ${(d.progress * 100).toInt()} % (läuft im Hintergrund)", style = MaterialTheme.typography.labelSmall)
                LinearProgressIndicator({ d.progress }, Modifier.fillMaxWidth())
            }
            SectionTitle("2 · KI-Anbieter (kostenlos möglich)")
            Text("Richte mindestens eine KI ein. Fällt eine aus (z. B. Tageslimit erreicht), springt automatisch die nächste ein.", style = MaterialTheme.typography.bodySmall)
            ProvidersSection(vm)
            Button({ vm.updateProfile { it.copy(name = name.ifBlank { "Spieler" }) }; step = 1 }, Modifier.padding(top = 12.dp)) {
                Text(if (vm.anyProviderReady) "Weiter" else "Später einrichten")
            }
        } else {
            PreferencesEditor(vm)
            Button({ vm.updateProfile { it.copy(onboarded = true) } }, Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("Los geht's") }
        }
    }
}

/** Questionnaire + preference settings; used in onboarding and profile screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreferencesEditor(vm: AppViewModel) {
    val prefs = vm.profile.prefs
    fun upd(f: (app.velthar.data.Preferences) -> app.velthar.data.Preferences) = vm.updateProfile { it.copy(prefs = f(it.prefs)) }

    SectionTitle("Was möchtest du mit Charakteren erleben?")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Prompts.EXPERIENCES.forEach { e ->
            FilterChip(e in prefs.experiences, { upd { p -> p.copy(experiences = if (e in p.experiences) p.experiences - e else p.experiences + e) } }, label = { Text(e) })
        }
    }
    SectionTitle("Stil")
    LabeledSlider("Einstieg: sanft (0) ↔ ruckartig (10)", prefs.entrySoftness, 0, 10) { v -> upd { it.copy(entrySoftness = v) } }
    SwitchRow("Harte, direkte Sprache", prefs.hardLanguage) { v -> upd { it.copy(hardLanguage = v) } }
    var dialect by remember { mutableStateOf(prefs.dialect) }
    OutlinedTextField(dialect, { dialect = it; upd { p -> p.copy(dialect = it) } }, Modifier.fillMaxWidth(), label = { Text("Dialekt (optional)") })
    var fav by remember { mutableStateOf(prefs.favCharacters) }
    OutlinedTextField(fav, { fav = it; upd { p -> p.copy(favCharacters = it) } }, Modifier.fillMaxWidth(), label = { Text("Coolste Charaktere aus Buch/Film/Spiel") })
    var hot by remember { mutableStateOf(prefs.hotCharacters) }
    OutlinedTextField(hot, { hot = it; upd { p -> p.copy(hotCharacters = it) } }, Modifier.fillMaxWidth(), label = { Text("Heißeste Charaktere") })
    var fr by remember { mutableStateOf(prefs.friendCharacters) }
    OutlinedTextField(fr, { fr = it; upd { p -> p.copy(friendCharacters = it) } }, Modifier.fillMaxWidth(), label = { Text("Charaktere, die du gern als Freunde hättest") })

    SectionTitle("Persönlichkeit, Liebe & Beziehungen")
    Prompts.ONBOARDING_QUESTIONS.forEach { q ->
        var a by remember(q) { mutableStateOf(prefs.answers[q].orEmpty()) }
        OutlinedTextField(a, { a = it; upd { p -> p.copy(answers = p.answers + (q to it)) } }, Modifier.fillMaxWidth().padding(vertical = 2.dp), label = { Text(q) })
    }
}
