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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.graphics.shapes.RoundedPolygon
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
        Box(Modifier.size(96.dp).clip(MaterialShapes.Cookie12Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Lock, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(20.dp))
        Text("Velthar", style = MaterialTheme.typography.displayMediumEmphasized)
        Text("Die Schönheit hat Zähne.", color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            pin, { pin = it; wrong = false }, label = { Text("Code") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), shape = MaterialTheme.shapes.extraLarge,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), isError = wrong,
        )
        Spacer(Modifier.height(12.dp))
        Button({ wrong = !vm.tryUnlock(pin) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 56.dp)) { Text("Entsperren", style = MaterialTheme.typography.titleMedium) }
    }
}

private data class AppTile(val label: String, val icon: ImageVector, val screen: Screen, val shape: RoundedPolygon)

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
        AppTile("Begleiter", Icons.Default.Favorite, Screen.Companions, MaterialShapes.Cookie9Sided),
        AppTile("Storys", Icons.Default.AutoStories, Screen.Stories, MaterialShapes.Clover4Leaf),
        AppTile("Dörfer", Icons.Default.Castle, Screen.Villages, MaterialShapes.Arch),
        AppTile("Lernen", Icons.Default.School, Screen.Learn, MaterialShapes.Sunny),
        AppTile("Skills", Icons.Default.AccountTree, Screen.SkillsScreen, MaterialShapes.Gem),
        AppTile("Welten", Icons.Default.Public, Screen.Worlds, MaterialShapes.SoftBurst),
        AppTile("Profil", Icons.Default.Person, Screen.Profile, MaterialShapes.Puffy),
        AppTile("System", Icons.Default.Settings, Screen.Settings, MaterialShapes.Flower),
    )
    val cs = MaterialTheme.colorScheme
    val containers = listOf(cs.primaryContainer to cs.onPrimaryContainer, cs.secondaryContainer to cs.onSecondaryContainer, cs.tertiaryContainer to cs.onTertiaryContainer)
    LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 16.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.displaySmallEmphasized)
                        Text("Level ${p.level}", style = MaterialTheme.typography.titleMediumEmphasized, color = cs.primary)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatPill("🪙 ${p.coins}")
                        StatPill("✉ ${p.freeMessagesLeft}")
                    }
                }
                LinearWavyProgressIndicator(progress = { (p.xp % 100) / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Text("${p.xp % 100}/100 XP bis Level ${p.level + 1}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                if (!vm.anyProviderReady) {
                    Card(
                        Modifier.fillMaxWidth().padding(top = 12.dp).clickable { go(Screen.Settings) },
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = cs.errorContainer, contentColor = cs.onErrorContainer),
                    ) {
                        Text("Noch keine KI eingerichtet. Tippe hier – kostenlos per OpenRouter-Schlüssel oder mit einem Modell direkt auf dem Handy.", Modifier.padding(16.dp))
                    }
                }
                vm.downloads.firstOrNull()?.let { d ->
                    Text(if (d.waitingForWifi) "KI-Modell wartet auf WLAN" else "KI-Modell lädt: ${(d.progress * 100).toInt()} %",
                        style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 10.dp))
                    WavyProgress(d.progress)
                }
                vm.lastProvider?.let { Text("Letzte Antwort von: $it", style = MaterialTheme.typography.labelSmall, color = cs.secondary, modifier = Modifier.padding(top = 4.dp)) }
                if (vm.dailyQuestionsPending) DailyQuestionsCard(vm)
                Card(
                    Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(MaterialShapes.Ghostish.toShape()).background(cs.tertiaryContainer), contentAlignment = Alignment.Center) {
                            Text("🦉", fontSize = 24.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(remember { MASCOT_TIPS.random() }, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        itemsIndexed(tiles) { i, t -> ShapeTile(t, containers[i % containers.size]) { go(t.screen) } }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
    }
}

/** Launcher tile in a Material shape that squishes on press with the expressive spring. */
@Composable
private fun ShapeTile(t: AppTile, colors: Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color>, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "tile")
    val rotation by animateFloatAsState(if (pressed) 18f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "spin")
    Column(
        Modifier.clickable(interaction, indication = null, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(68.dp).graphicsLayer { scaleX = scale; scaleY = scale; rotationZ = rotation }
                .clip(t.shape.toShape()).background(colors.first),
            contentAlignment = Alignment.Center,
        ) {
            Icon(t.icon, t.label, tint = colors.second, modifier = Modifier.size(28.dp).graphicsLayer { rotationZ = -rotation })
        }
        Spacer(Modifier.height(6.dp))
        Text(t.label, style = MaterialTheme.typography.labelLargeEmphasized, textAlign = TextAlign.Center)
    }
}

@Composable
private fun DailyQuestionsCard(vm: AppViewModel) {
    val (q1, q2) = vm.dailyQuestions()
    var a1 by remember { mutableStateOf("") }
    var a2 by remember { mutableStateOf("") }
    ElevatedCard(Modifier.fillMaxWidth().padding(top = 12.dp), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp)) {
            Text("Tagesfragen · +20 🪙", style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.primary)
            Text(q1, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
            OutlinedTextField(a1, { a1 = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium)
            Text(q2, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
            OutlinedTextField(a2, { a2 = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium)
            Button({ vm.answerDaily(a1, a2) }, modifier = Modifier.padding(top = 12.dp).align(Alignment.End),
                enabled = a1.isNotBlank() || a2.isNotBlank(), shapes = ButtonDefaults.shapes()) { Text("Antworten") }
        }
    }
}

@Composable
fun OnboardingScreen(vm: AppViewModel) {
    var step by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("Willkommen in Velthar", style = MaterialTheme.typography.displaySmallEmphasized)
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
                WavyProgress(d.progress)
            }
            SectionTitle("2 · KI-Anbieter (kostenlos möglich)")
            Text("Richte mindestens eine KI ein. Fällt eine aus (z. B. Tageslimit erreicht), springt automatisch die nächste ein.", style = MaterialTheme.typography.bodySmall)
            ProvidersSection(vm)
            Button({ vm.updateProfile { it.copy(name = name.ifBlank { "Spieler" }) }; step = 1 }, modifier = Modifier.padding(top = 12.dp).heightIn(min = 56.dp), shapes = ButtonDefaults.shapes()) {
                Text(if (vm.anyProviderReady) "Weiter" else "Später einrichten")
            }
        } else {
            PreferencesEditor(vm)
            Button({ vm.updateProfile { it.copy(onboarded = true) } }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 64.dp), shapes = ButtonDefaults.shapes()) {
                Text("Los geht's", style = MaterialTheme.typography.titleLargeEmphasized)
            }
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
            FilterChip(e in prefs.experiences, shape = MaterialTheme.shapes.medium, onClick = { upd { p -> p.copy(experiences = if (e in p.experiences) p.experiences - e else p.experiences + e) } }, label = { Text(e) })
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
