package app.velthar.ui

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
import app.velthar.data.Preferences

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
    val pages = remember { buildPages(vm) }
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
                    Text("Restliche Fragen überspringen – später im Profil")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (index > 0) {
                    FilledTonalIconButton({ go(index - 1) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück")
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
                            isLast -> "Los geht's"
                            index == 0 -> "Starten"
                            page.isQuestion && page.key.let { k -> questionEmpty(vm, k) } -> "Überspringen"
                            else -> "Weiter"
                        },
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    if (!isLast) { Spacer(Modifier.width(8.dp)); Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }
                }
            }
        }
    }
}

private val QUESTIONS: List<Question> =
    Prompts.ONBOARDING_QUESTIONS.map { q -> Question(q, "", { it.answers[q].orEmpty() }, { p, v -> p.copy(answers = p.answers + (q to v)) }) } + listOf(
        Question("Welche Charaktere aus Büchern, Filmen oder Spielen magst du am meisten?", "Sprechstil & Attitüde dienen als Inspiration",
            { it.favCharacters }, { p, v -> p.copy(favCharacters = v) }),
        Question("Welche fiktiven Charaktere findest du heiß?", "Hilft beim Gestalten deiner Begleiter",
            { it.hotCharacters }, { p, v -> p.copy(hotCharacters = v) }),
        Question("Welche Charaktere hättest du gern als Freunde?", "", { it.friendCharacters }, { p, v -> p.copy(friendCharacters = v) }),
    )

private fun questionEmpty(vm: AppViewModel, key: String): Boolean {
    val i = key.removePrefix("q").toIntOrNull() ?: return false
    return QUESTIONS[i].get(vm.profile.prefs).isBlank()
}

private fun buildPages(vm: AppViewModel): List<Page> {
    fun updPrefs(f: (Preferences) -> Preferences) = vm.updateProfile { it.copy(prefs = f(it.prefs)) }
    val pages = mutableListOf<Page>()

    pages += Page("welcome", Icons.Default.AutoAwesome, MaterialShapes.SoftBurst, "Willkommen in Velthar",
        "Begleiter, Geschichten und eine Welt, in der die Schönheit Zähne hat.\n\nWir richten alles Schritt für Schritt ein – ein Thema pro Seite, alles optional, alles bleibt auf deinem Handy.") {}

    pages += Page("name", Icons.Default.Bookmark, MaterialShapes.Cookie9Sided, "Wie heißt dein Spielstand?",
        "Du kannst später weitere Spielstände anlegen.") {
        var name by remember { mutableStateOf(vm.profile.name) }
        OutlinedTextField(name, { name = it; vm.updateProfile { p -> p.copy(name = it.ifBlank { "Spieler" }) } },
            Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.large, label = { Text("Name") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
        AnimatedContent(name.isNotBlank(), label = "greet") { has ->
            if (has) Text("Schön, dich kennenzulernen, ${name.trim()} ✨", style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))
        }
    }

    pages += Page("device", Icons.Default.PhoneAndroid, MaterialShapes.Gem, "Dein Handy",
        "Wir prüfen, ob dein Handy selbst eine KI ausführen kann. Das ist kostenlos, offline und privat.") {
        var checking by remember { mutableStateOf(!vm.data.settings.deviceSetupDone) }
        LaunchedEffect(Unit) {
            if (checking) { kotlinx.coroutines.delay(1600); vm.runDeviceSetup(); checking = false }
        }
        AnimatedContent(checking, label = "check") { busy ->
            if (busy) Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                ContainedLoadingIndicator(Modifier.size(56.dp))
                Spacer(Modifier.width(14.dp))
                Text("Prüfe Speicher, Arbeitsspeicher und Chip …", style = MaterialTheme.typography.titleMedium)
            } else DeviceCheckCard(vm)
        }
        val rec = DeviceCheck.recommended(vm.deviceInfo)
        val installed = rec != null && rec.file in vm.installedModels
        vm.downloads.forEach { d ->
            Text(if (d.waitingForWifi) "Wartet auf WLAN …" else "Lädt: ${(d.progress * 100).toInt()} % – läuft im Hintergrund weiter",
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
            WavyProgress(d.progress)
            if (d.waitingForWifi) TextButton({ vm.downloadNowOverMobile(d.file) }) { Text("Jetzt über mobile Daten laden") }
        }
        when {
            installed -> Text("✓ Modell ist installiert.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            rec != null && vm.downloads.isEmpty() -> Button({ vm.requestDownload(rec) }, shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp)) { Text("${rec.label} laden") }
        }
    }

    pages += Page("ai", Icons.Default.Cloud, MaterialShapes.Clover4Leaf, "KI für die Antworten",
        "Für richtig gute Antworten brauchst du eine Cloud-KI. Das geht kostenlos – z. B. mit OpenRouter.") {
        OpenRouterQuickSetup(vm)
        if (vm.deviceTier != Tier.NONE) {
            SwitchRow("Hauptantworten auf dem Handy statt in der Cloud (gratis, aber schwächer)", vm.data.settings.localMain) { v ->
                vm.updateSettings { it.copy(localMain = v) }
            }
        }
        var more by remember { mutableStateOf(false) }
        TextButton({ more = !more }) { Text(if (more) "Weniger anzeigen" else "Andere Anbieter (Gemini, Groq, Claude, eigener Server)") }
        AnimatedVisibility(more) { Column { ProvidersSection(vm) } }
        Text("Fällt ein Anbieter aus oder ist sein Gratis-Limit voll, springt automatisch der nächste ein. Du kannst das auch später unter System einrichten.",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    pages += Page("player", Icons.Default.Person, MaterialShapes.Puffy, "Wer bist du in der Geschichte?",
        "Deine Spielfigur. Name genügt – Details kannst du später ergänzen.") {
        val existing = vm.playerCharacter
        var name by remember { mutableStateOf(existing?.name.orEmpty()) }
        var tag by remember { mutableStateOf(existing?.tagline.orEmpty()) }
        fun save() {
            if (name.isBlank()) return
            val base = vm.playerCharacter ?: Character(isPlayer = true)
            vm.saveCharacter(base.copy(name = name.trim(), tagline = tag.trim(), isPlayer = true))
        }
        OutlinedTextField(name, { name = it; save() }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.large, label = { Text("Name deiner Figur") })
        OutlinedTextField(tag, { tag = it; save() }, Modifier.fillMaxWidth().padding(top = 8.dp), shape = MaterialTheme.shapes.large,
            label = { Text("In einem Satz (optional)") }, placeholder = { Text("z. B. verschuldete Kartografin mit losem Mundwerk") })
    }

    pages += Page("experiences", Icons.Default.Favorite, MaterialShapes.Heart, "Was möchtest du erleben?",
        "Wähle so viel du willst.") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Prompts.EXPERIENCES.forEach { e ->
                val on = e in vm.profile.prefs.experiences
                val scale by androidx.compose.animation.core.animateFloatAsState(if (on) 1.08f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "chip")
                FilterChip(on, { updPrefs { p -> p.copy(experiences = if (on) p.experiences - e else p.experiences + e) } },
                    label = { Text("${EMOJI[e] ?: "✨"} $e", style = MaterialTheme.typography.labelLarge) }, shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.heightIn(min = 40.dp),
                    leadingIcon = if (on) { { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) } } else null)
            }
        }
    }

    pages += Page("style", Icons.Default.TheaterComedy, MaterialShapes.Flower, "Wie soll erzählt werden?", "") {
        val p = vm.profile.prefs
        Text("Einstieg in Szenen", style = MaterialTheme.typography.titleMedium)
        ChoiceGroup(listOf(2 to "Sanft", 5 to "Mittel", 8 to "Direkt"), listOf(2, 5, 8).minBy { kotlin.math.abs(it - p.entrySoftness) },
            { v -> updPrefs { it.copy(entrySoftness = v) } })
        SwitchRow("Harte, direkte Sprache", p.hardLanguage) { v -> updPrefs { it.copy(hardLanguage = v) } }
        var dialect by remember { mutableStateOf(p.dialect) }
        OutlinedTextField(dialect, { dialect = it; updPrefs { pr -> pr.copy(dialect = it) } }, Modifier.fillMaxWidth(),
            singleLine = true, shape = MaterialTheme.shapes.large, label = { Text("Dialekt (optional)") })
    }

    pages += Page("aboutyou", Icons.Default.Psychology, MaterialShapes.Sunny, "Ein paar Fragen über dich",
        "Damit Figuren dich dort abholen, wo du stehst. Eine Frage pro Seite – jede lässt sich überspringen, und mit einem Tipp unten überspringst du den Rest.") {}

    QUESTIONS.forEachIndexed { i, q ->
        pages += Page("q$i", Icons.Default.ChatBubble, if (i % 2 == 0) MaterialShapes.Cookie6Sided else MaterialShapes.Pill,
            q.text, q.hint, isQuestion = true) {
            var a by remember { mutableStateOf(q.get(vm.profile.prefs)) }
            OutlinedTextField(a, { a = it; updPrefs { p -> q.set(p, it) } }, Modifier.fillMaxWidth().heightIn(min = 120.dp),
                shape = MaterialTheme.shapes.large, placeholder = { Text("Deine Antwort …") })
        }
    }

    pages += Page("filters", Icons.Default.Tune, MaterialShapes.Arch, "Deine Grenzen", "Kannst du jederzeit unter System ändern.") {
        val f = vm.profile.filters
        fun filt(t: (app.velthar.data.Filters) -> app.velthar.data.Filters) = vm.updateProfile { it.copy(filters = t(it.filters)) }
        Text("Altersfreigabe", style = MaterialTheme.typography.titleMedium)
        ChoiceGroup(listOf(12, 16, 18).map { it to "FSK $it" }, f.fsk, { a -> filt { it.copy(fsk = a) } })
        Text("Romantik", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        ChoiceGroup(listOf(0 to "Keine", 1 to "Flirt", 2 to "Romantik"), f.romance, { i -> filt { it.copy(romance = i) } })
        LabeledSlider("Gewalt (0 keine – 3 drastisch)", f.violence, 0, 3) { v -> filt { it.copy(violence = v) } }
    }

    pages += Page("notify", Icons.Default.NotificationsActive, MaterialShapes.Bun, "Sollen wir uns melden?",
        "Kurze Erinnerungen statt Spam – alles einzeln abschaltbar.") {
        NotificationSettings(vm)
    }

    pages += Page("done", Icons.Default.Celebration, MaterialShapes.Cookie12Sided, "Alles bereit!", "") {
        val ready = vm.anyProviderReady
        val local = vm.localReady || vm.downloads.isNotEmpty()
        DoneRow(ready, if (ready) "KI eingerichtet" else "Noch keine KI – später unter System")
        DoneRow(local, if (vm.localReady) "Modell auf dem Handy bereit" else if (vm.downloads.isNotEmpty()) "Modell lädt im Hintergrund" else "Kein Handy-Modell")
        DoneRow(vm.notificationsAllowed, if (vm.notificationsAllowed) "Benachrichtigungen an (${vm.data.settings.notifyHour} Uhr)" else "Benachrichtigungen aus")
        DoneRow(vm.playerCharacter != null, vm.playerCharacter?.let { "Spielfigur: ${it.name}" } ?: "Keine Spielfigur – später unter Begleiter")
        Text("Tipp: Jeden Tag gibt es zwei kurze Fragen auf dem Startbildschirm – für Münzen und bessere Geschichten.",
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
                Text("OpenRouter · kostenlos", Modifier.weight(1f), style = MaterialTheme.typography.titleMediumEmphasized)
                if (cfg.enabled && cfg.apiKey.isNotBlank()) Icon(Icons.Default.CheckCircle, "Eingerichtet", tint = MaterialTheme.colorScheme.primary)
            }
            Text("1. Konto anlegen und Schlüssel erstellen\n2. Schlüssel hier einfügen", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
            FilledTonalButton({ uri.openUri(def.keyUrl) }, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Default.OpenInNew, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Schlüssel holen")
            }
            OutlinedTextField(
                key, { key = it.trim(); vm.setProviderConfig(def.id, cfg.copy(apiKey = key, enabled = key.isNotBlank())) },
                Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, shape = MaterialTheme.shapes.large,
                label = { Text("Schlüssel einfügen (sk-or-…)") }, visualTransformation = PasswordVisualTransformation(),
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
        key == "welcome" -> "Ich bin Pip. Anstandsdame, Wegweiserin, gelegentlich Schnabelbeißerin. Ich begleite dich durch die Einrichtung."
        key == "name" -> "Ein Name hat in Velthar Macht. Wähl ihn mit Bedacht – oder tipp einfach irgendwas, ich verrat's keinem."
        key == "device" -> "Mal sehen, was dein Handy so draufhat …"
        key == "ai" -> "Ohne Köpfchen keine Geschichten. Der Schlüssel ist kostenlos – ich hab nachgesehen."
        key == "player" -> "${name?.let { "$it, " } ?: ""}wer bist du, wenn niemand hinsieht?"
        key == "experiences" -> "Keine Scham. Ich bin eine Eule, ich hab schon alles gesehen."
        key == "style" -> "Sanft oder mit der Tür ins Haus? Beides hat seinen Reiz."
        key == "aboutyou" -> "Jetzt wird's persönlich. Du darfst jederzeit „Weiter“ sagen – ich bin nicht beleidigt. Meistens."
        key.startsWith("q") -> null
        key == "filters" -> "Grenzen sind keine Schwäche. Auch Drachen haben welche."
        key == "notify" -> "Ich gurre höchstens einmal am Tag. Versprochen."
        key == "done" -> "${name?.let { "Willkommen, $it! " } ?: "Willkommen! "}Die Schönheit hat Zähne – pass auf deine Finger auf."
        else -> null
    }
}
