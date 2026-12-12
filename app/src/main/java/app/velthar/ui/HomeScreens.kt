package app.velthar.ui

import app.velthar.data.label
import app.velthar.data.tr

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
import androidx.compose.animation.core.animateFloat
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
        Text(tr("Die Schönheit hat Zähne.", "Beauty has teeth."), color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            pin, { pin = it; wrong = false }, label = { Text("Code") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), shape = MaterialTheme.shapes.extraLarge,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), isError = wrong,
        )
        Spacer(Modifier.height(12.dp))
        Button({ wrong = !vm.tryUnlock(pin) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 56.dp)) { Text(tr("Entsperren", "Unlock"), style = MaterialTheme.typography.titleMedium) }
    }
}

private val MASCOT_TIPS get() = listOf(
    tr("Pip räuspert sich: »Ein Geschenk in Velthar ist selten nur ein Geschenk. Lies erst das Kleingedruckte.«", "Pip clears his throat: “A gift in Velthar is rarely just a gift. Read the fine print first.”"),
    tr("Pip zupft an deinem Ärmel: »Der Händler hat nicht alles. Wirklich nicht. Hör auf zu fragen.«", "Pip tugs at your sleeve: “The merchant doesn't have everything. Really not. Stop asking.”"),
    tr("Pip: »Lerneinheiten bringen Münzen. Und Bildung. Hauptsächlich Münzen.«", "Pip: “Lessons bring coins. And education. Mostly coins.”"),
    tr("Pip, streng: »Benimm dich bei der Runenmeisterin. Oder zumindest… stilvoll.«", "Pip, sternly: “Behave around the rune mistress. Or at least… with style.”"),
    tr("Pip: »Ein niedliches Tier ist keine Sicherheitsgarantie. Ich zum Beispiel beiße.«", "Pip: “A cute animal is no guarantee of safety. I, for one, bite.”"),
)

/** Calm start page: what matters now, one tap to continue. Navigation lives in the bottom tabs. */
@Composable
fun HomeScreen(vm: AppViewModel, go: (Screen) -> Unit, switchTab: (app.velthar.Tab) -> Unit) {
    val p = vm.profile
    val cs = MaterialTheme.colorScheme
    var showDaily by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The app greets the person, not a save file: daypart + name.
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            val greet = when (hour) {
                in 5..10 -> tr("Guten Morgen", "Good morning")
                in 11..17 -> tr("Hallo", "Hello")
                in 18..22 -> tr("Guten Abend", "Good evening")
                else -> tr("Noch wach", "Still awake")
            }
            // A long name broke mid-word in display size ("Teste/r"): smaller type, never more than two lines.
            Text("$greet, ${p.name}", style = if (p.name.length > 10) MaterialTheme.typography.headlineMediumEmphasized else MaterialTheme.typography.displaySmallEmphasized,
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            // Profile (player, preferences, saves, settings) lives behind your own face now, not in a tab.
            Box(Modifier.size(52.dp).clip(androidx.compose.foundation.shape.CircleShape).hairline(androidx.compose.foundation.shape.CircleShape, strong = true)
                .clickable { go(Screen.Profile) }, contentAlignment = Alignment.Center) {
                vm.playerCharacter?.let { CharacterAvatar(it, 50.dp) }
                    ?: Text(p.name.take(1).uppercase(), style = MaterialTheme.typography.titleLargeEmphasized, color = cs.primary)
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // Tap a number: Pip explains what it is and what it's good for.
            var explain by remember { mutableStateOf<PipTopic?>(null) }
            IconPill(Icons.Default.Toll, "${p.coins}", tr("Münzen", "Coins")) { explain = PipTopic.COINS }
            IconPill(Icons.AutoMirrored.Filled.Chat, "${p.freeMessagesLeft}", tr("Freinachrichten heute", "Free messages today")) { explain = PipTopic.MESSAGES }
            IconPill(Icons.Default.Star, "Lv ${p.level}", "Level") { explain = PipTopic.LEVEL }
            if (p.streak >= 2) IconPill(Icons.Default.LocalFireDepartment, "${p.streak}", tr("Tage in Folge – ein verpasster Tag pro Woche zählt nicht", "Days in a row – one missed day a week doesn't count")) { explain = PipTopic.STREAK }
            explain?.let { PipExplainDialog(it) { explain = null } }
        }

        // Today's gift from a companion: a small surprise that says "someone thought of you".
        p.lastGift.takeIf { it.isNotBlank() }?.let { g ->
            val (cid, text) = g.substringBefore('|') to g.substringAfter('|')
            vm.character(cid)?.let { c -> GiftCard(c, text, onOpen = { vm.dismissGift(); go(Screen.Chat(c.id)) }, onDismiss = { vm.dismissGift() }) }
        }

        // Back after a few days: the companions got up to things without you.
        p.awayNews.takeIf { it.isNotBlank() }?.let { news ->
            Surface(onClick = { vm.dismissAwayNews(); go(Screen.Chronicle(null)) }, modifier = Modifier.fillMaxWidth().padding(top = 14.dp), shape = RoundedCornerShape(28.dp),
                color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🗺️", fontSize = 26.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr("Ohne dich war was los", "Things happened without you"), style = MaterialTheme.typography.labelMedium)
                        Text(news, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
                        Text(tr("Antippen für die Chronik · frag sie selbst", "Tap for the chronicle · ask them yourself"), style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton({ vm.dismissAwayNews() }) { Icon(Icons.Default.Close, tr("Schließen", "Close")) }
                }
            }
        }

        // The game can only feel personal if it knows something about this player.
        if (p.prefs.lifeNow.isBlank() && p.prefs.lifeLoves.isBlank() && p.prefs.lifeHeavy.isBlank() && p.prefs.lifeNotes.isEmpty()) {
            AttentionCard(Icons.Default.Favorite, tr("Erzähl Velthar von dir", "Tell Velthar about you"),
                tr("Zwei Zeilen über dein echtes Leben – Figuren reagieren auf den Ton, nicht auf die Fakten.", "Two lines about your real life – characters respond to the tone, not the facts."),
                cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.Profile) }
        }

        // Only what needs attention right now.
        if (!vm.anyProviderReady) {
            AttentionCard(Icons.Default.Bolt, tr("KI einrichten", "Set up AI"), tr("Kostenlos mit OpenRouter oder direkt auf dem Handy.", "Free with OpenRouter or right on the phone."), cs.errorContainer, cs.onErrorContainer) { go(Screen.Settings) }
        }
        vm.downloads.firstOrNull()?.let { d ->
            DownloadCard(vm, d)
        }
        UpdateBanner(vm)

        // Continue where you left off: the last companion with what they want to tell you, the last story at its cliffhanger.
        val lastChat = remember(p.chats) { p.chats.filter { it.messages.isNotEmpty() }.maxByOrNull { it.messages.last().time } }
        val lastStory = remember(p.stories) { p.stories.filter { it.messages.isNotEmpty() }.maxByOrNull { it.lastPlayed } }
        SectionTitle(tr("Weitermachen", "Continue"))
        if (lastChat == null && lastStory == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StartCard(Modifier.weight(1f), MaterialShapes.Cookie9Sided, Icons.Default.PersonAdd, tr("Begleiter erschaffen", "Create companion"), cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.CompanionWizard()) }
                StartCard(Modifier.weight(1f), MaterialShapes.Clover4Leaf, Icons.Default.AutoStories, tr("Story starten", "Start story"), cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.NewStory) }
            }
        }
        lastChat?.let { ch -> vm.character(ch.characterId) }?.let { c ->
            val teaser = c.nextNudge.takeIf { it.isNotBlank() && System.currentTimeMillis() - (lastChat.messages.last().time) > 3_600_000L }
                ?: lastChat.messages.last().text.replace("*", "")
            ContinueCard(MaterialShapes.Cookie9Sided, c.emoji.ifBlank { c.name.take(1) }, c.name, teaser.take(110), cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.Chat(c.id)) }
        }
        lastStory?.let { st ->
            val hook = remember(st.messages) { app.velthar.notify.Notify.cliffhanger(st.messages.lastOrNull { it.role == "assistant" }?.text.orEmpty()) }
            ContinueCard(MaterialShapes.Clover4Leaf, "📖", st.title, hook.ifBlank { st.state.location.ifBlank { st.genre } }, cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.Play(st.id)) }
        }

        // Group chats pop up when companions happen to meet on the map, and vanish once they part.
        val now = rememberNow()
        val groups = remember(now, p.characters, p.chats) { vm.gatherings(now) }
        groups.take(2).forEach { (place, people) ->
            val names = people.joinToString(" & ") { it.name.substringBefore(' ') }
            ContinueCard(MaterialShapes.Clover4Leaf, place.emoji, tr("$names · ${place.at}", "$names · ${place.at}"),
                tr("Sie sind gerade zusammen – setz dich dazu.", "They're together right now – join them."), cs.primaryContainer, cs.onPrimaryContainer) {
                go(Screen.Play(vm.joinGathering(place, people)))
            }
        }

        if (vm.dailyQuestionsPending) {
            AttentionCard(Icons.Default.QuestionAnswer, tr("2 Tagesfragen warten", "2 daily questions waiting"), tr("Eine Minute, +20 Münzen.", "One minute, +20 coins."), cs.primaryContainer, cs.onPrimaryContainer) { showDaily = true }
        }

        Row(Modifier.padding(top = 20.dp, bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(MaterialShapes.Ghostish.toShape()).background(cs.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                Text("🦉", fontSize = 20.sp)
            }
            Spacer(Modifier.width(10.dp))
            Text(remember(p) { vm.mascotLine() ?: MASCOT_TIPS.random() }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
    }
    if (showDaily) DailyQuestionsDialog(vm) { showDaily = false }
}

@Composable
fun IconPill(icon: ImageVector, text: String, description: String, onClick: () -> Unit = {}) =
    Surface(onClick = onClick, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.secondaryContainer) {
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
                    Text(if (d.file == app.velthar.ai.ImageGen.PRESET.file) tr("Bildmodell fürs Handy", "Image model for the phone") else tr("KI-Modell fürs Handy", "AI model for the phone"), style = MaterialTheme.typography.titleMediumEmphasized)
                    Text(d.label.ifBlank { tr("Wird vorbereitet …", "Preparing …") }, style = MaterialTheme.typography.bodyMedium)
                }
            }
            WavyProgress(d.progress)
            Row {
                if (d.waitingForWifi || d.bytes == 0L) TextButton({ vm.downloadNowOverMobile(d.file) }) { Text(tr("Über mobile Daten", "Over mobile data")) }
                Spacer(Modifier.weight(1f))
                TextButton({ vm.cancelDownload(d.file) }) { Text(tr("Abbrechen", "Cancel")) }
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
            FilledIconButton(onClick, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Default.PlayArrow, tr("Weiter", "Next")) }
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
        title = { Text(tr("Frage ${step + 1} von 2", "Question ${step + 1} of 2"), style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Column {
                Text(if (step == 0) q1 else q2, style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(if (step == 0) a1 else a2, { if (step == 0) a1 = it else a2 = it },
                    Modifier.fillMaxWidth().padding(top = 12.dp), shape = MaterialTheme.shapes.large, placeholder = { Text(tr("Deine Antwort …", "Your answer …")) })
            }
        },
        confirmButton = {
            Button({
                if (step == 0) step = 1 else { vm.answerDaily(a1, a2); onDismiss() }
            }, shapes = ButtonDefaults.shapes(), enabled = (if (step == 0) a1 else a2).isNotBlank() || step == 1 && a1.isNotBlank()) {
                Text(if (step == 0) tr("Weiter", "Next") else tr("Fertig · +20", "Done · +20"))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr("Später", "Later")) } },
    )
}

/** Questionnaire + preference settings; used in onboarding and profile screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreferencesEditor(vm: AppViewModel) {
    val prefs = vm.profile.prefs
    fun upd(f: (app.velthar.data.Preferences) -> app.velthar.data.Preferences) = vm.updateProfile { it.copy(prefs = f(it.prefs)) }

    SectionTitle(tr("Dein Leben (bleibt auf deinem Handy)", "Your life (stays on your phone)"))
    Text(tr("Velthar nutzt das für Ton, Themen und Nähe – nie als Weltwissen. Figuren sprechen es nicht aus, sie reagieren darauf.", "Velthar uses this for tone, themes and closeness – never as world knowledge. Characters don't say it out loud, they respond to it."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    var lifeNow by remember { mutableStateOf(prefs.lifeNow) }
    OutlinedTextField(lifeNow, { lifeNow = it; upd { p -> p.copy(lifeNow = it) } }, Modifier.fillMaxWidth().padding(top = 6.dp),
        label = { Text(tr("Was ist gerade los? (Arbeit, Schule, Menschen, Pläne)", "What's going on? (work, school, people, plans)")) })
    var lifeLoves by remember { mutableStateOf(prefs.lifeLoves) }
    OutlinedTextField(lifeLoves, { lifeLoves = it; upd { p -> p.copy(lifeLoves = it) } }, Modifier.fillMaxWidth(),
        label = { Text(tr("Was dir gerade Freude macht", "What's bringing you joy right now")) })
    var lifeHeavy by remember { mutableStateOf(prefs.lifeHeavy) }
    OutlinedTextField(lifeHeavy, { lifeHeavy = it; upd { p -> p.copy(lifeHeavy = it) } }, Modifier.fillMaxWidth(),
        label = { Text(tr("Was dich gerade belastet (dann ist Velthar sanfter)", "What's weighing on you (Velthar will be gentler)")) })
    if (prefs.lifeNotes.isNotEmpty()) {
        Text(tr("Aus deinen Tagesfragen", "From your daily questions"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
        prefs.lifeNotes.takeLast(3).forEach { n -> Text("• $n", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        TextButton({ upd { p -> p.copy(lifeNotes = emptyList()) } }) { Text(tr("Notizen löschen", "Clear notes")) }
    }

    SectionTitle(tr("Deine Figur", "Your character"))
    Text(tr("Geschlecht", "Gender"), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        app.velthar.data.Identity.GENDERS.forEach { (k, l) -> FilterChip(prefs.gender == k, shape = MaterialTheme.shapes.medium, onClick = { upd { it.copy(gender = k) } }, label = { Text(l) }) }
    }
    TransChip(prefs.trans) { v -> upd { it.copy(trans = v) } }
    Text(tr("Fühlt sich hingezogen zu", "Attracted to"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        app.velthar.data.Identity.ATTRACTION.forEach { (k, l) -> FilterChip(prefs.attraction == k, shape = MaterialTheme.shapes.medium, onClick = { upd { it.copy(attraction = k) } }, label = { Text(l) }) }
    }
    SectionTitle(tr("Was möchtest du mit Charakteren erleben?", "What do you want to experience with characters?"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Prompts.EXPERIENCES.forEach { e ->
            FilterChip(e in prefs.experiences, shape = MaterialTheme.shapes.medium, onClick = { upd { p -> p.copy(experiences = if (e in p.experiences) p.experiences - e else p.experiences + e) } }, label = { Text(label(e)) })
        }
    }
    SectionTitle(tr("Stil", "Style"))
    LabeledSlider(tr("Einstieg: sanft (0) ↔ ruckartig (10)", "Scene entry: gentle (0) ↔ abrupt (10)"), prefs.entrySoftness, 0, 10) { v -> upd { it.copy(entrySoftness = v) } }
    SwitchRow(tr("Harte, direkte Sprache", "Harsh, direct language"), prefs.hardLanguage) { v -> upd { it.copy(hardLanguage = v) } }
    var dialect by remember { mutableStateOf(prefs.dialect) }
    OutlinedTextField(dialect, { dialect = it; upd { p -> p.copy(dialect = it) } }, Modifier.fillMaxWidth(), label = { Text(tr("Dialekt (optional)", "Dialect (optional)")) })
    var fav by remember { mutableStateOf(prefs.favCharacters) }
    OutlinedTextField(fav, { fav = it; upd { p -> p.copy(favCharacters = it) } }, Modifier.fillMaxWidth(), label = { Text(tr("Coolste Charaktere aus Buch/Film/Spiel", "Coolest characters from books/films/games")) })
    var hot by remember { mutableStateOf(prefs.hotCharacters) }
    OutlinedTextField(hot, { hot = it; upd { p -> p.copy(hotCharacters = it) } }, Modifier.fillMaxWidth(), label = { Text(tr("Heißeste Charaktere", "Hottest characters")) })
    var fr by remember { mutableStateOf(prefs.friendCharacters) }
    OutlinedTextField(fr, { fr = it; upd { p -> p.copy(friendCharacters = it) } }, Modifier.fillMaxWidth(), label = { Text(tr("Charaktere, die du gern als Freunde hättest", "Characters you'd like as friends")) })

    SectionTitle(tr("Persönlichkeit, Liebe & Beziehungen", "Personality, love & relationships"))
    Prompts.ONBOARDING_QUESTIONS.forEach { q ->
        var a by remember(q) { mutableStateOf(prefs.answers[q].orEmpty()) }
        OutlinedTextField(a, { a = it; upd { p -> p.copy(answers = p.answers + (q to it)) } }, Modifier.fillMaxWidth().padding(vertical = 2.dp), label = { Text(q) })
    }
}


@Composable
private fun GiftCard(c: app.velthar.data.Character, text: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "gift")
    val wob by t.animateFloat(-6f, 6f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "wob")
    Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(top = 14.dp), shape = RoundedCornerShape(28.dp), color = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).graphicsLayer { rotationZ = wob }.clip(MaterialShapes.Cookie9Sided.toShape()).background(cs.tertiary.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Text("🎁", fontSize = 26.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Für dich", "For you"), style = MaterialTheme.typography.labelMedium)
                Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(tr("Liegt in deiner Tasche · Bedank dich bei ${c.name.substringBefore(' ')}", "It's in your bag · Thank ${c.name.substringBefore(' ')}"), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onDismiss) { Icon(Icons.Default.Close, tr("Schließen", "Close")) }
        }
    }
}
