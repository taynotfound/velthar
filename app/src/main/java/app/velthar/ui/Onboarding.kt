package app.velthar.ui

import app.velthar.data.tr

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.graphics.shapes.RoundedPolygon
import app.velthar.AppViewModel
import app.velthar.ai.DeviceCheck
import app.velthar.ai.ProviderDefs
import app.velthar.ai.Prompts
import app.velthar.ai.Tier
import app.velthar.data.Character
import app.velthar.data.Lang
import app.velthar.data.label
import app.velthar.data.Preferences
import app.velthar.data.Identity

/** One page of the walk-through. */
private class Page(
    val key: String,
    val icon: ImageVector,
    val shape: RoundedPolygon,
    val title: String,
    val subtitle: String,
    val isQuestion: Boolean = false,
    val content: @Composable () -> Unit,
)

private class Question(val text: String, val hint: String, val get: (Preferences) -> String, val set: (Preferences, String) -> Preferences)

/**
 * Guided first-start walk-through: one topic per screen, everything optional,
 * personal questions one at a time with "skip" and "skip the rest".
 */
@Composable
fun OnboardingScreen(vm: AppViewModel, startPage: Int = 0) {
    val pages = remember(Lang.en) { buildPages(vm) }
    var index by rememberSaveable { mutableIntStateOf(startPage) }
    var forward by remember { mutableStateOf(true) }
    val page = pages[index]
    val isLast = index == pages.lastIndex
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    fun go(to: Int) {
        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
        forward = to > index; index = to.coerceIn(0, pages.lastIndex)
    }
    val firstAfterQuestions = pages.indexOfLast { it.isQuestion } + 1
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    androidx.activity.compose.BackHandler(index > 0) { go(index - 1) }
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        // Progress + skip
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            LinearWavyProgressIndicator(progress = { (index + 1f) / pages.size }, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text("${index + 1}/${pages.size}", style = MaterialTheme.typography.labelLargeEmphasized)
        }

        AnimatedContent(
            targetState = index,
            transitionSpec = {
                val d = if (forward) 1 else -1
                (slideInHorizontally(spatial) { it / 3 * d } + fadeIn(effects)) togetherWith
                    (slideOutHorizontally(spatial) { -it / 3 * d } + fadeOut(effects))
            },
            modifier = Modifier.weight(1f),
            label = "walkthrough",
        ) { i ->
            val p = pages[i]
            val accents = listOf(
                MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer,
                MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer,
                MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer,
            )
            val (container, onContainer) = accents[i % accents.size]
            Box(Modifier.fillMaxSize()) {
                LivingBackground(container)
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(16.dp))
                    HeroShape(p.shape, p.icon, container, onContainer, key = p.key)
                    Spacer(Modifier.height(20.dp))
                    Text(p.title, style = MaterialTheme.typography.headlineMediumEmphasized, textAlign = TextAlign.Center)
                    if (p.subtitle.isNotBlank()) Text(
                        p.subtitle, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                    )
                    pipLine(p.key, vm)?.let { PipBubble(it, Modifier.padding(top = 16.dp)) }
                    Spacer(Modifier.height(20.dp))
                    StaggeredReveal(p.key) { Column(Modifier.fillMaxWidth()) { p.content() } }
                    Spacer(Modifier.height(24.dp))
                }
                if (p.key == "done") Confetti()
            }
        }

        // Navigation
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            if (page.isQuestion) {
                TextButton({ go(firstAfterQuestions) }, Modifier.align(Alignment.CenterHorizontally)) {
                    Text(tr("Restliche Fragen überspringen – später im Profil", "Skip the remaining questions – later in your profile"))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (index > 0) {
                    FilledTonalIconButton({ go(index - 1) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück", "Back"))
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Button(
                    onClick = {
                        if (isLast) {
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                            vm.updateProfile { it.copy(onboarded = true) }
                        } else go(index + 1)
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                ) {
                    Text(
                        when {
                            isLast -> tr("Los geht's", "Let's go")
                            index == 0 -> tr("Starten", "Start")
                            page.isQuestion && page.key.let { k -> questionEmpty(vm, k) } -> tr("Überspringen", "Skip")
                            else -> tr("Weiter", "Next")
                        },
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    if (!isLast) { Spacer(Modifier.width(8.dp)); Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }
                }
            }
        }
    }
}

private val QUESTIONS: List<Question> get() =
    Prompts.ONBOARDING_QUESTIONS.map { q -> Question(q, "", { it.answers[q].orEmpty() }, { p, v -> p.copy(answers = p.answers + (q to v)) }) } + listOf(
        Question(tr("Welche Charaktere aus Büchern, Filmen oder Spielen magst du am meisten?", "Which characters from books, films or games do you like most?"), tr("Sprechstil & Attitüde dienen als Inspiration", "Their speech & attitude serve as inspiration"),
            { it.favCharacters }, { p, v -> p.copy(favCharacters = v) }),
        Question(tr("Welche fiktiven Charaktere findest du heiß?", "Which fictional characters do you find hot?"), tr("Hilft beim Gestalten deiner Begleiter", "Helps shape your companions"),
            { it.hotCharacters }, { p, v -> p.copy(hotCharacters = v) }),
        Question(tr("Welche Charaktere hättest du gern als Freunde?", "Which characters would you like as friends?"), "", { it.friendCharacters }, { p, v -> p.copy(friendCharacters = v) }),
    )

private fun questionEmpty(vm: AppViewModel, key: String): Boolean {
    val i = key.removePrefix("q").toIntOrNull() ?: return false
    return QUESTIONS[i].get(vm.profile.prefs).isBlank()
}

private fun buildPages(vm: AppViewModel): List<Page> {
    fun updPrefs(f: (Preferences) -> Preferences) = vm.updateProfile { it.copy(prefs = f(it.prefs)) }
    val pages = mutableListOf<Page>()

    pages += Page("welcome", Icons.Default.AutoAwesome, MaterialShapes.SoftBurst, tr("Willkommen in Velthar", "Welcome to Velthar"),
        tr("Begleiter, Geschichten und eine Welt, in der die Schönheit Zähne hat.\n\nWir richten alles Schritt für Schritt ein – ein Thema pro Seite, alles optional, alles bleibt auf deinem Handy.", "Companions, stories and a world where beauty has teeth.\n\nWe'll set everything up step by step – one topic per page, all optional, everything stays on your phone.")) {
        ChoiceGroup(listOf(false to "Deutsch", true to "English"), Lang.en, { vm.setLanguage(it) })
    }

    pages += Page("name", Icons.Default.Bookmark, MaterialShapes.Cookie9Sided, tr("Wie heißt dein Spielstand?", "What should your save be called?"),
        tr("Du kannst später weitere Spielstände anlegen.", "You can create more saves later.")) {
        var name by remember { mutableStateOf(vm.profile.name) }
        OutlinedTextField(name, { name = it; vm.updateProfile { p -> p.copy(name = it.ifBlank { "Spieler" }) } },
            Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.large, label = { Text("Name") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
        AnimatedContent(name.isNotBlank(), label = "greet") { has ->
            if (has) Text(tr("Schön, dich kennenzulernen, ${name.trim()} ✨", "Nice to meet you, ${name.trim()} ✨"), style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))
        }
    }

    pages += Page("device", Icons.Default.PhoneAndroid, MaterialShapes.Gem, tr("Dein Handy", "Your phone"),
        tr("Wir prüfen, ob dein Handy selbst eine KI ausführen kann. Das ist kostenlos, offline und privat.", "We'll check whether your phone can run an AI itself. That's free, offline and private.")) {
        var checking by remember { mutableStateOf(!vm.data.settings.deviceSetupDone) }
        LaunchedEffect(Unit) {
            if (checking) { kotlinx.coroutines.delay(1600); vm.runDeviceSetup(); checking = false }
        }
        AnimatedContent(checking, label = "check") { busy ->
            if (busy) Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                ContainedLoadingIndicator(Modifier.size(56.dp))
                Spacer(Modifier.width(14.dp))
                Text(tr("Prüfe Speicher, Arbeitsspeicher und Chip …", "Checking storage, memory and chip …"), style = MaterialTheme.typography.titleMedium)
            } else DeviceCheckCard(vm)
        }
        if (vm.deviceTier != Tier.NONE) AiTradeoffNote("local")
        val rec = DeviceCheck.recommended(vm.deviceInfo)
        val installed = rec != null && rec.file in vm.installedModels
        vm.downloads.forEach { d ->
            Text(if (d.waitingForWifi) tr("Wartet auf WLAN …", "Waiting for Wi-Fi …") else tr("Lädt: ${(d.progress * 100).toInt()} % – läuft im Hintergrund weiter", "Downloading: ${(d.progress * 100).toInt()} % – keeps running in the background"),
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
            WavyProgress(d.progress)
            if (d.waitingForWifi) TextButton({ vm.downloadNowOverMobile(d.file) }) { Text(tr("Jetzt über mobile Daten laden", "Download over mobile data now")) }
        }
        when {
            installed -> Text(tr("✓ Modell ist installiert.", "✓ Model is installed."), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            rec != null && vm.downloads.isEmpty() -> Button({ vm.requestDownload(rec) }, shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp)) { Text(tr("${rec.label} laden", "Download ${rec.label}")) }
        }
    }

    pages += Page("ai", Icons.Default.Cloud, MaterialShapes.Clover4Leaf, tr("KI für die Antworten", "AI for the replies"),
        tr("Läuft sofort über den Velthar-Server – ohne Konto, ohne Schlüssel. Ein eigener Schlüssel ist nur optional.", "Works right away through the Velthar server – no account, no key. An own key is optional.")) {
        ElevatedCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(tr("Velthar-Server ist bereit", "Velthar server is ready"), style = MaterialTheme.typography.titleMediumEmphasized)
                    Text(tr("Kostenlos mit fairem Tageslimit. Chats werden nicht gespeichert.", "Free with a fair daily limit. Chats aren't stored."), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        AiTradeoffNote("velthar")
        ExpandableSection(tr("Für Fortgeschrittene: eigenes KI-Konto", "Advanced: your own AI account"), tr("Brauchst du nicht – die App läuft schon. Nur falls dir das Tageslimit nicht reicht.", "You don't need this – the app already works. Only if the daily limit isn't enough.")) {
            OpenRouterQuickSetup(vm)
        }
        if (vm.deviceTier == Tier.LARGE) {
            SwitchRow(tr("Offline-Modus: Hauptantworten auf dem Handy (gratis, aber deutlich schwächer)", "Offline mode: main replies on the phone (free, but clearly weaker)"), vm.data.settings.localMain) { v ->
                vm.updateSettings { it.copy(localMain = v) }
            }
        }
        var more by remember { mutableStateOf(false) }
        TextButton({ more = !more }) { Text(if (more) tr("Weniger anzeigen", "Show less") else tr("Andere Anbieter (Gemini, Groq, Claude, eigener Server)", "Other providers (Gemini, Groq, Claude, own server)")) }
        AnimatedVisibility(more) { Column { ProvidersSection(vm) } }
        Text(tr("Fällt ein Anbieter aus oder ist sein Gratis-Limit voll, springt automatisch der nächste ein. Du kannst das auch später unter System einrichten.", "If a provider fails or its free limit is used up, the next one steps in automatically. You can also set this up later under System."),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    pages += Page("player", Icons.Default.Person, MaterialShapes.Puffy, tr("Wer bist du in der Geschichte?", "Who are you in the story?"),
        tr("Deine Spielfigur. Name genügt – Details kannst du später ergänzen.", "Your player character. A name is enough – you can add details later.")) {
        val existing = vm.playerCharacter
        var name by remember { mutableStateOf(existing?.name.orEmpty()) }
        var tag by remember { mutableStateOf(existing?.tagline.orEmpty()) }
        fun save() {
            if (name.isBlank()) return
            val base = vm.playerCharacter ?: Character(isPlayer = true)
            vm.saveCharacter(base.copy(name = name.trim(), tagline = tag.trim(), isPlayer = true))
        }
        OutlinedTextField(name, { name = it; save() }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.large, label = { Text(tr("Name deiner Figur", "Your character's name")) })
        OutlinedTextField(tag, { tag = it; save() }, Modifier.fillMaxWidth().padding(top = 8.dp), shape = MaterialTheme.shapes.large,
            label = { Text(tr("In einem Satz (optional)", "In one sentence (optional)")) }, placeholder = { Text(tr("z. B. verschuldete Kartografin mit losem Mundwerk", "e.g. indebted cartographer with a loose tongue")) })
        // So companions address you right and only flirt in a way that fits you.
        val pr = vm.profile.prefs
        Text(tr("Geschlecht", "Gender"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Identity.GENDERS.forEach { (k, l) -> FilterChip(pr.gender == k, { updPrefs { it.copy(gender = k) } }, label = { Text(l) }, shape = MaterialTheme.shapes.medium) }
        }
        TransChip(pr.trans) { v -> updPrefs { it.copy(trans = v) } }
        Text(tr("Fühlt sich hingezogen zu", "Attracted to"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Identity.ATTRACTION.forEach { (k, l) -> FilterChip(pr.attraction == k, { updPrefs { it.copy(attraction = k) } }, label = { Text(l) }, shape = MaterialTheme.shapes.medium) }
        }
        Text(tr("Kannst du jederzeit im Profil ändern.", "You can change this any time in your profile."), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    pages += Page("experiences", Icons.Default.Favorite, MaterialShapes.Heart, tr("Was möchtest du erleben?", "What do you want to experience?"),
        tr("Wähle so viel du willst.", "Pick as many as you like.")) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Prompts.EXPERIENCES.forEach { e ->
                val on = e in vm.profile.prefs.experiences
                val scale by androidx.compose.animation.core.animateFloatAsState(if (on) 1.08f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "chip")
                FilterChip(on, { updPrefs { p -> p.copy(experiences = if (on) p.experiences - e else p.experiences + e) } },
                    label = { Text("${EMOJI[e] ?: "✨"} ${label(e)}", style = MaterialTheme.typography.labelLarge) }, shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.heightIn(min = 40.dp),
                    leadingIcon = if (on) { { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) } } else null)
            }
        }
    }

    pages += Page("style", Icons.Default.TheaterComedy, MaterialShapes.Flower, tr("Wie soll erzählt werden?", "How should stories be told?"), "") {
        val p = vm.profile.prefs
        Text(tr("Einstieg in Szenen", "Scene entry"), style = MaterialTheme.typography.titleMedium)
        ChoiceGroup(listOf(2 to tr("Sanft", "Gentle"), 5 to tr("Mittel", "Medium"), 8 to tr("Direkt", "Direct")), listOf(2, 5, 8).minBy { kotlin.math.abs(it - p.entrySoftness) },
            { v -> updPrefs { it.copy(entrySoftness = v) } })
        SwitchRow(tr("Harte, direkte Sprache", "Harsh, direct language"), p.hardLanguage) { v -> updPrefs { it.copy(hardLanguage = v) } }
        var dialect by remember { mutableStateOf(p.dialect) }
        OutlinedTextField(dialect, { dialect = it; updPrefs { pr -> pr.copy(dialect = it) } }, Modifier.fillMaxWidth(),
            singleLine = true, shape = MaterialTheme.shapes.large, label = { Text(tr("Dialekt (optional)", "Dialect (optional)")) })
    }

    pages += Page("aboutyou", Icons.Default.Psychology, MaterialShapes.Sunny, tr("Ein paar Fragen über dich", "A few questions about you"),
        tr("Damit Figuren dich dort abholen, wo du stehst. Eine Frage pro Seite – jede lässt sich überspringen, und mit einem Tipp unten überspringst du den Rest.", "So characters can meet you where you are. One question per page – each can be skipped, and one tap at the bottom skips the rest.")) {}

    QUESTIONS.forEachIndexed { i, q ->
        pages += Page("q$i", Icons.Default.ChatBubble, if (i % 2 == 0) MaterialShapes.Cookie6Sided else MaterialShapes.Pill,
            q.text, q.hint, isQuestion = true) {
            var a by remember { mutableStateOf(q.get(vm.profile.prefs)) }
            OutlinedTextField(a, { a = it; updPrefs { p -> q.set(p, it) } }, Modifier.fillMaxWidth().heightIn(min = 120.dp),
                shape = MaterialTheme.shapes.large, placeholder = { Text(tr("Deine Antwort …", "Your answer …")) })
        }
    }

    pages += Page("filters", Icons.Default.Tune, MaterialShapes.Arch, tr("Deine Grenzen", "Your limits"), tr("Kannst du jederzeit unter System ändern.", "You can change this any time under System.")) {
        val f = vm.profile.filters
        fun filt(t: (app.velthar.data.Filters) -> app.velthar.data.Filters) = vm.updateProfile { it.copy(filters = t(it.filters)) }
        Text(tr("Altersfreigabe", "Age rating"), style = MaterialTheme.typography.titleMedium)
        ChoiceGroup(listOf(12, 16, 18).map { it to "FSK $it" }, f.fsk, { a -> filt { it.copy(fsk = a) } })
        FskHint()
        Text(tr("Romantik", "Romance"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        ChoiceGroup(listOf(0 to tr("Keine", "None"), 1 to "Flirt", 2 to tr("Romantik", "Romance")), f.romance, { i -> filt { it.copy(romance = i) } })
        LabeledSlider(tr("Gewalt (0 keine – 3 drastisch)", "Violence (0 none – 3 graphic)"), f.violence, 0, 3) { v -> filt { it.copy(violence = v) } }
        TriggerEditor(vm)
    }

    pages += Page("notify", Icons.Default.NotificationsActive, MaterialShapes.Bun, tr("Sollen wir uns melden?", "Should we check in?"),
        tr("Kurze Erinnerungen statt Spam – alles einzeln abschaltbar.", "Short reminders, not spam – each can be switched off.")) {
        NotificationSettings(vm)
    }

    pages += Page("done", Icons.Default.Celebration, MaterialShapes.Cookie12Sided, tr("Alles bereit!", "All set!"), "") {
        val ready = vm.anyProviderReady
        val local = vm.localReady || vm.downloads.isNotEmpty()
        DoneRow(ready, if (ready) tr("KI eingerichtet", "AI set up") else tr("Noch keine KI – später unter System", "No AI yet – later under System"))
        DoneRow(local, if (vm.localReady) tr("Modell auf dem Handy bereit", "Model ready on the phone") else if (vm.downloads.isNotEmpty()) tr("Modell lädt im Hintergrund", "Model downloading in the background") else tr("Kein Handy-Modell", "No phone model"))
        DoneRow(vm.notificationsAllowed, if (vm.notificationsAllowed) tr("Benachrichtigungen an (${vm.data.settings.notifyHour} Uhr)", "Notifications on (${vm.data.settings.notifyHour}:00)") else tr("Benachrichtigungen aus", "Notifications off"))
        DoneRow(vm.playerCharacter != null, vm.playerCharacter?.let { tr("Spielfigur: ${it.name}", "Player character: ${it.name}") } ?: tr("Keine Spielfigur – später unter Begleiter", "No player character – later under Companions"))
        Text(tr("Tipp: Jeden Tag gibt es zwei kurze Fragen auf dem Startbildschirm – für Münzen und bessere Geschichten.", "Tip: every day there are two short questions on the home screen – for coins and better stories."),
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp))
    }
    return pages
}

@Composable
private fun DoneRow(ok: Boolean, text: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (ok) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Minimal OpenRouter setup: open the key page, paste, done. */
@Composable
private fun OpenRouterQuickSetup(vm: AppViewModel) {
    val def = ProviderDefs.OPENROUTER
    val cfg = vm.providerConfig(def.id)
    var key by remember { mutableStateOf(cfg.apiKey) }
    val uri = LocalUriHandler.current
    ElevatedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("OpenRouter · kostenlos", "OpenRouter · free"), Modifier.weight(1f), style = MaterialTheme.typography.titleMediumEmphasized)
                if (cfg.enabled && cfg.apiKey.isNotBlank()) Icon(Icons.Default.CheckCircle, tr("Eingerichtet", "Set up"), tint = MaterialTheme.colorScheme.primary)
            }
            Text(tr("Ein „Schlüssel“ ist eine Art Passwort für dein eigenes, kostenloses Konto bei OpenRouter (ein KI-Dienst). Damit laufen deine Antworten über dein Konto statt über unseres – und unser Tageslimit gilt nicht mehr für dich.",
                "A “key” is a kind of password for your own free account at OpenRouter (an AI service). Your replies then run through your account instead of ours – and our daily limit no longer applies to you."),
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
            Text(tr("So geht's:\n1. Tippe auf „Schlüssel holen“ und melde dich an (z. B. mit Google).\n2. Tippe dort auf „Create Key“, gib irgendeinen Namen ein und bestätige.\n3. Kopiere den langen Code (fängt mit sk-or- an).\n4. Komm zurück und füge ihn unten ins Feld ein. Fertig.",
                "How it works:\n1. Tap “Get key” and sign in (e.g. with Google).\n2. Tap “Create Key” there, enter any name and confirm.\n3. Copy the long code (starts with sk-or-).\n4. Come back and paste it into the field below. Done."),
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
            FilledTonalButton({ uri.openUri(def.keyUrl) }, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Default.OpenInNew, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Schlüssel holen", "Get key"))
            }
            OutlinedTextField(
                key, { key = it.trim(); vm.setProviderConfig(def.id, cfg.copy(apiKey = key, enabled = key.isNotBlank())) },
                Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, shape = MaterialTheme.shapes.large,
                label = { Text(tr("Schlüssel einfügen (sk-or-…)", "Paste key (sk-or-…)")) }, visualTransformation = PasswordVisualTransformation(),
                supportingText = {
                    when {
                        key.isBlank() -> Text(tr("Leer lassen = alles bleibt wie es ist.", "Leave empty = nothing changes."))
                        !key.startsWith("sk-or-") -> Text(tr("Das sieht nicht nach einem OpenRouter-Schlüssel aus – er beginnt mit sk-or-.", "That doesn't look like an OpenRouter key – it starts with sk-or-."), color = MaterialTheme.colorScheme.error)
                        else -> Text(tr("✓ Gespeichert – ab jetzt über dein eigenes Konto.", "✓ Saved – now running through your own account."), color = MaterialTheme.colorScheme.primary)
                    }
                },
            )
        }
    }
}

private val EMOJI = mapOf(
    "Romantik" to "🌹", "Machtspiel (Dom/Sub)" to "⛓️", "Freundschaft" to "🤝", "Abenteuer" to "🗺️", "Mentoring" to "📜",
    "Flirt" to "😏", "Zuneigung" to "🫶", "Zuhören" to "👂", "Reden" to "💬", "Horror" to "🕯️", "Intrige" to "🗡️",
)

/** What Pip says on each page. */
private fun pipLine(key: String, vm: AppViewModel): String? {
    val name = vm.profile.name.takeIf { it.isNotBlank() && it != "Spieler" }
    return when {
        key == "welcome" -> tr("Ich bin Pip. Anstandsdame, Wegweiserin, gelegentlich Schnabelbeißerin. Ich begleite dich durch die Einrichtung.", "I'm Pip. Chaperone, guide, occasional beak-biter. I'll walk you through the setup.")
        key == "name" -> tr("Ein Name hat in Velthar Macht. Wähl ihn mit Bedacht – oder tipp einfach irgendwas, ich verrat's keinem.", "A name has power in Velthar. Choose it wisely – or just type anything, I won't tell.")
        key == "device" -> tr("Mal sehen, was dein Handy so draufhat …", "Let's see what your phone can do …")
        key == "ai" -> tr("Ohne Köpfchen keine Geschichten. Gute Nachricht: Ich hab schon alles angeschlossen.", "No brains, no stories. Good news: I've already plugged everything in.")
        key == "player" -> (name?.let { "$it, " } ?: "") + tr("wer bist du, wenn niemand hinsieht?", "who are you when no one's watching?")
        key == "experiences" -> tr("Keine Scham. Ich bin eine Eule, ich hab schon alles gesehen.", "No shame. I'm an owl, I've seen it all.")
        key == "style" -> tr("Sanft oder mit der Tür ins Haus? Beides hat seinen Reiz.", "Gentle or straight to the point? Both have their charm.")
        key == "aboutyou" -> tr("Jetzt wird's persönlich. Du darfst jederzeit „Weiter“ sagen – ich bin nicht beleidigt. Meistens.", "Now it gets personal. You can say “Next” any time – I won't be offended. Mostly.")
        key.startsWith("q") -> null
        key == "filters" -> tr("Grenzen sind keine Schwäche. Auch Drachen haben welche.", "Limits aren't weakness. Even dragons have them.")
        key == "notify" -> tr("Ich gurre höchstens einmal am Tag. Versprochen.", "I'll coo once a day at most. Promise.")
        key == "done" -> "${name?.let { tr("Willkommen, $it! ", "Welcome, $it! ") } ?: tr("Willkommen! ", "Welcome! ")}" + tr("Die Schönheit hat Zähne – pass auf deine Finger auf.", "Beauty has teeth – mind your fingers.")
        else -> null
    }
}

/** "Trans" is independent of the gender choice above (trans woman, trans man, trans non-binary …). */
@Composable
fun TransChip(selected: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(selected, { onChange(!selected) }, label = { Text(tr("Trans", "Trans")) }, shape = MaterialTheme.shapes.medium,
            leadingIcon = if (selected) { { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) } } else null)
        Spacer(Modifier.width(8.dp))
        Text(tr("zusätzlich wählbar", "can be combined"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
