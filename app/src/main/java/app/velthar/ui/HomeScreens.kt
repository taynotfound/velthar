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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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

private val MASCOT_TIPS = listOf(
    "Pip räuspert sich: »Ein Geschenk in Velthar ist selten nur ein Geschenk. Lies erst das Kleingedruckte.«",
    "Pip zupft an deinem Ärmel: »Der Händler hat nicht alles. Wirklich nicht. Hör auf zu fragen.«",
    "Pip: »Lerneinheiten bringen Münzen. Und Bildung. Hauptsächlich Münzen.«",
    "Pip, streng: »Benimm dich bei der Runenmeisterin. Oder zumindest… stilvoll.«",
    "Pip: »Ein niedliches Tier ist keine Sicherheitsgarantie. Ich zum Beispiel beiße.«",
)

/** Calm start page: what matters now, one tap to continue. Navigation lives in the bottom tabs. */
@Composable
fun HomeScreen(vm: AppViewModel, go: (Screen) -> Unit, switchTab: (app.velthar.Tab) -> Unit) {
    val p = vm.profile
    val cs = MaterialTheme.colorScheme
    var showDaily by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Text("Hallo, ${p.name}", style = MaterialTheme.typography.displaySmallEmphasized)
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconPill(Icons.Default.Toll, "${p.coins}", "Münzen")
            IconPill(Icons.AutoMirrored.Filled.Chat, "${p.freeMessagesLeft}", "Freinachrichten heute")
            IconPill(Icons.Default.Star, "Lv ${p.level}", "Level")
        }

        // Only what needs attention right now.
        if (!vm.anyProviderReady) {
            AttentionCard(Icons.Default.Bolt, "KI einrichten", "Kostenlos mit OpenRouter oder direkt auf dem Handy.", cs.errorContainer, cs.onErrorContainer) { go(Screen.Settings) }
        }
        vm.downloads.firstOrNull()?.let { d ->
            DownloadCard(vm, d)
        }

        // Continue where you left off
        val lastChat = p.chats.filter { it.messages.isNotEmpty() }.maxByOrNull { it.messages.last().time }
        val lastStory = p.stories.maxByOrNull { it.lastPlayed }
        val chatTime = lastChat?.messages?.last()?.time ?: 0L
        val storyTime = lastStory?.lastPlayed ?: 0L
        SectionTitle("Weitermachen")
        when {
            lastChat != null && chatTime >= storyTime -> vm.character(lastChat.characterId)?.let { c ->
                ContinueCard(MaterialShapes.Cookie9Sided, c.name.take(1), c.name, lastChat.messages.last().text.replace("*", "").take(90), cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.Chat(c.id)) }
            }
            lastStory != null -> ContinueCard(MaterialShapes.Clover4Leaf, "📖", lastStory.title, lastStory.state.location.ifBlank { lastStory.genre }, cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.Play(lastStory.id)) }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StartCard(Modifier.weight(1f), MaterialShapes.Cookie9Sided, Icons.Default.PersonAdd, "Begleiter erschaffen", cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.CompanionWizard()) }
                StartCard(Modifier.weight(1f), MaterialShapes.Clover4Leaf, Icons.Default.AutoStories, "Story starten", cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.NewStory) }
            }
        }

        if (vm.dailyQuestionsPending) {
            AttentionCard(Icons.Default.QuestionAnswer, "2 Tagesfragen warten", "Eine Minute, +20 Münzen.", cs.primaryContainer, cs.onPrimaryContainer) { showDaily = true }
        }

        Row(Modifier.padding(top = 20.dp, bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(MaterialShapes.Ghostish.toShape()).background(cs.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                Text("🦉", fontSize = 20.sp)
            }
            Spacer(Modifier.width(10.dp))
            Text(remember { MASCOT_TIPS.random() }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
    }
    if (showDaily) DailyQuestionsDialog(vm) { showDaily = false }
}

@Composable
fun IconPill(icon: ImageVector, text: String, description: String) =
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, description, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }

@Composable
private fun AttentionCard(icon: ImageVector, title: String, text: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = bg, contentColor = fg)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
    }
}

@Composable
private fun DownloadCard(vm: AppViewModel, d: app.velthar.ai.DownloadStatus) {
    Card(Modifier.fillMaxWidth().padding(top = 12.dp), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Download, null)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (d.file == app.velthar.ai.ImageGen.PRESET.file) "Bildmodell fürs Handy" else "KI-Modell fürs Handy", style = MaterialTheme.typography.titleMediumEmphasized)
                    Text(d.label.ifBlank { "Wird vorbereitet …" }, style = MaterialTheme.typography.bodyMedium)
                }
            }
            WavyProgress(d.progress)
            Row {
                if (d.waitingForWifi || d.bytes == 0L) TextButton({ vm.downloadNowOverMobile(d.file) }) { Text("Über mobile Daten") }
                Spacer(Modifier.weight(1f))
                TextButton({ vm.cancelDownload(d.file) }) { Text("Abbrechen") }
            }
        }
    }
}

@Composable
private fun ContinueCard(shape: RoundedPolygon, initial: String, title: String, text: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(shape.toShape()).background(bg), contentAlignment = Alignment.Center) {
                Text(initial, style = MaterialTheme.typography.titleLargeEmphasized, color = fg)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledIconButton(onClick, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Default.PlayArrow, "Weiter") }
        }
    }
}

@Composable
private fun StartCard(modifier: Modifier, shape: RoundedPolygon, icon: ImageVector, label: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp).clip(shape.toShape()).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = fg) }
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        }
    }
}

/** Daily questions, one at a time. */
@Composable
private fun DailyQuestionsDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val (q1, q2) = vm.dailyQuestions()
    var step by remember { mutableIntStateOf(0) }
    var a1 by remember { mutableStateOf("") }
    var a2 by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text("🦉", fontSize = 28.sp) },
        title = { Text("Frage ${step + 1} von 2", style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Column {
                Text(if (step == 0) q1 else q2, style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(if (step == 0) a1 else a2, { if (step == 0) a1 = it else a2 = it },
                    Modifier.fillMaxWidth().padding(top = 12.dp), shape = MaterialTheme.shapes.large, placeholder = { Text("Deine Antwort …") })
            }
        },
        confirmButton = {
            Button({
                if (step == 0) step = 1 else { vm.answerDaily(a1, a2); onDismiss() }
            }, shapes = ButtonDefaults.shapes(), enabled = (if (step == 0) a1 else a2).isNotBlank() || step == 1 && a1.isNotBlank()) {
                Text(if (step == 0) "Weiter" else "Fertig · +20")
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Später") } },
    )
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
