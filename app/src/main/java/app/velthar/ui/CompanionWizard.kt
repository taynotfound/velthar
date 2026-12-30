package app.velthar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*

private val EMOJIS = listOf("🔮", "🏹", "🧭", "🎭", "🐾", "🛡️", "🌿", "🔔", "🔥", "🎻", "⚒️", "🌙", "🦊", "🐺", "🦉", "🐉", "🌹", "🗡️", "📜", "💀", "👑", "🍄", "⭐", "☕")

private val PERSONALITY_PRESETS: List<Pair<String, Map<String, Int>>> get() = listOf(
    tr("💗 Zärtlich", "💗 Tender") to mapOf("liebevoll" to 9, "fuersorge" to 8, "aggression" to -7, "initiative" to 4),
    tr("😏 Frech", "😏 Cheeky") to mapOf("liebevoll" to 4, "impulsiv" to 7, "extro" to 15, "initiative" to 12),
    tr("🧊 Kühl", "🧊 Cool") to mapOf("liebevoll" to -6, "extro" to -12, "stratege" to 8, "initiative" to -6),
    tr("👑 Dominant", "👑 Dominant") to mapOf("dominant" to 9, "unterwuerfig" to 0, "initiative" to 16, "stratege" to 6, "intim" to 7),
    tr("🕊️ Hingebungsvoll", "🕊️ Devoted") to mapOf("unterwuerfig" to 8, "dominant" to 1, "fuersorge" to 7, "initiative" to -4, "intim" to -6),
    tr("🗺️ Abenteuerlich", "🗺️ Adventurous") to mapOf("abenteuer" to 10, "impulsiv" to 8, "extro" to 10, "aggression" to 2),
    tr("🦉 Weise", "🦉 Wise") to mapOf("stratege" to 9, "intuitiv" to 8, "impulsiv" to 0, "extro" to -4),
    tr("🌑 Geheimnisvoll", "🌑 Mysterious") to mapOf("extro" to -8, "intuitiv" to 9, "stratege" to 7, "initiative" to 2),
)


/** Short human description of a character's strongest traits. */
fun traitWords(t: Map<String, Int>): List<String> = buildList {
    val v = { k: String -> t[k] ?: 0 }
    if (v("liebevoll") >= 5) add("liebevoll") else if (v("liebevoll") <= -5) add(tr("abweisend", "cold"))
    if (v("fuersorge") >= 6) add(tr("fürsorglich", "caring"))
    if (v("dominant") >= 6) add("dominant")
    if (v("unterwuerfig") >= 6) add(tr("hingebungsvoll", "devoted"))
    if (v("extro") >= 10) add(tr("gesellig", "sociable")) else if (v("extro") <= -10) add(tr("verschlossen", "reserved"))
    if (v("abenteuer") >= 6) add(tr("abenteuerlustig", "adventurous"))
    if (v("stratege") >= 7) add(tr("strategisch", "strategic"))
    if (v("intuitiv") >= 8) add("intuitiv")
    if (v("impulsiv") >= 7) add("impulsiv")
    if (v("aggression") >= 5) add(tr("hitzig", "hot-headed")) else if (v("aggression") <= -6) add(tr("friedlich", "peaceful"))
}.take(4)

@Composable
fun CompanionWizard(vm: AppViewModel, templateId: String?, onClose: () -> Unit, onCreated: (String) -> Unit) =
    CompanionWizardAt(vm, templateId, null, onClose, onCreated)

/** [startPage] is only for previews/tests. */
@Composable
fun CompanionWizardAt(vm: AppViewModel, templateId: String?, startPage: Int?, onClose: () -> Unit = {}, onCreated: (String) -> Unit = {}) {
    val template = templateId?.let { Templates.companion(it) }
    var c by androidx.compose.runtime.saveable.rememberSaveable(saver = DraftSaver) { mutableStateOf(template?.toCharacter() ?: Character()) }
    var was by androidx.compose.runtime.saveable.rememberSaveable(saver = DraftSaver) { mutableStateOf(c) }; var leaving by remember { mutableStateOf(false) }
    if (leaving) LeaveDialog(null, { leaving = false; onClose() }) { leaving = false }
    var startChoice by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(if (template != null) "template" else "") }
    fun cat(k: String) = c.categories[k].orEmpty()
    fun setCat(k: String, v: String) { c = c.copy(categories = c.categories + (k to v)) }

    val pages = listOf(
        WizPage("start", Icons.Default.AutoAwesome, MaterialShapes.SoftBurst, tr("Neuer Begleiter", "New companion"),
            tr("Wie möchtest du anfangen?", "How would you like to start?"), tr("Vorlage, leeres Blatt oder eine Idee, aus der die KI jemanden formt – alles lässt sich danach anpassen.", "A template, a blank sheet or an idea the AI shapes into someone – you can adjust everything afterwards.")) {
            StartOption("📚", tr("Mit einer Vorlage", "From a template"), Templates.available(vm.profile.unlocks).size.let { tr("$it fertige Figuren aus Velthar", "$it ready-made characters from Velthar") }, startChoice == "template") { startChoice = "template" }
            AnimatedVisibility(startChoice == "template") {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Templates.available(vm.profile.unlocks).chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                            row.forEach { t ->
                                val selected = c.fromTemplate == t.id
                                val scale by animateFloatAsState(if (selected) 1.06f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "t")
                                Column(
                                    Modifier.weight(1f).graphicsLayer { scaleX = scale; scaleY = scale }.clip(MaterialTheme.shapes.large)
                                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .clickable { c = t.toCharacter().copy(id = c.id); was = c }.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Avatar(t.id, t.emoji, t.name, 44.dp)
                                    Text(t.name.callName(), style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            StartOption("✍️", tr("Leeres Blatt", "Blank sheet"), tr("Du gestaltest alles selbst", "You design everything yourself"), startChoice == "blank") {
                startChoice = "blank"; c = Character(id = c.id); was = c
            }
            StartOption("✨", tr("Aus einer Idee", "From an idea"), tr("Ein Satz genügt – die KI schreibt den Rest", "One sentence is enough – the AI writes the rest"), startChoice == "idea") { startChoice = "idea" }
            AnimatedVisibility(startChoice == "idea") {
                var idea by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
                Column(Modifier.padding(vertical = 8.dp)) {
                    OutlinedTextField(idea, { idea = it }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                        placeholder = { Text(tr("z. B. zynische Leuchtturmwärterin, die mit Geistern Karten spielt", "e.g. cynical lighthouse keeper who plays cards with ghosts")) })
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Button({ vm.autoCreateCharacter(idea) { gen -> c = gen.copy(id = c.id, emoji = c.emoji.ifBlank { "✨" }) } },
                            enabled = idea.isNotBlank() && vm.busy == null, shapes = ButtonDefaults.shapes()) { Text(tr("Erschaffen", "Create")) }
                        Spacer(Modifier.width(12.dp))
                        if (vm.busy != null) LoadingIndicator(Modifier.size(36.dp))
                        else if (c.name.isNotBlank() && startChoice == "idea") Text("✓ ${c.name}", color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },

        WizPage("look", Icons.Default.Face, MaterialShapes.Cookie9Sided, tr("Name & Aussehen", "Name & looks"), pip = tr("Ein Gesicht braucht einen Namen. Und einen Grund, warum man es nicht vergisst.", "A face needs a name. And a reason nobody forgets it.")) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CharacterAvatar(c, 96.dp)
                if (vm.canPaint) {
                    Spacer(Modifier.width(16.dp))
                    FilledTonalButton({ vm.generatePortraitFor(c) { name -> c = c.copy(portrait = name) } },
                        enabled = vm.imageJob == null && c.name.isNotBlank(), shapes = ButtonDefaults.shapes()) {
                        Icon(Icons.Default.Brush, null); Spacer(Modifier.width(6.dp)); Text(if (c.portrait == null) tr("Porträt malen", "Paint portrait") else tr("Neu malen", "Repaint"))
                    }
                }
            }
            OutlinedTextField(c.name, { c = c.copy(name = it) }, Modifier.fillMaxWidth().padding(top = 12.dp), singleLine = true,
                shape = MaterialTheme.shapes.large, label = { Text("Name *") })
            Text(tr("Was ist es?", "What is it?"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kind.ALL.forEach { k -> FilterChip(c.kindOf == k, { c = c.copy(kind = k) }, label = { Text(Kind.emoji(k) + " " + Kind.one(k)) }, shape = MaterialTheme.shapes.medium) }
            }
            Text(Kind.hint(c.kindOf), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tr("Symbol", "Icon"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EMOJIS.forEach { e ->
                    val sel = c.emoji == e
                    Box(Modifier.size(44.dp).clip(if (sel) androidx.compose.foundation.shape.CircleShape else MaterialTheme.shapes.medium)
                        .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { c = c.copy(emoji = e) }, contentAlignment = Alignment.Center) { Text(e, fontSize = 22.sp) }
                }
            }
            OutlinedTextField(cat("Aussehen"), { setCat("Aussehen", it) }, Modifier.fillMaxWidth().padding(top = 12.dp),
                shape = MaterialTheme.shapes.large, label = { Text(label("Aussehen")) }, minLines = 2)
            OutlinedTextField(c.outfit, { c = c.copy(outfit = it) }, Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.large, label = { Text("Outfit") })
        },

        WizPage("personality", Icons.Default.Psychology, MaterialShapes.Clover4Leaf, tr("Persönlichkeit", "Personality"), tr("Wähl einen Grundton – fein justieren kannst du darunter.", "Pick a base tone – you can fine-tune below.")) {
            var preset by remember { mutableStateOf<String?>(null) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PERSONALITY_PRESETS.forEach { (label, values) ->
                    FilterChip(preset == label, { preset = label; c = c.copy(traits = TRAITS.associate { it.key to 0 } + values) },
                        label = { Text(label) }, shape = MaterialTheme.shapes.medium, modifier = Modifier.heightIn(min = 40.dp))
                }
            }
            val words = traitWords(c.traits)
            if (words.isNotEmpty()) Text(tr("Wirkt: ${words.joinToString(" · ")}", "Comes across as: ${words.joinToString(" · ")}"), style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))
            var fine by remember { mutableStateOf(false) }
            // A real button (the plain text link was easy to miss); a preset resets all sliders, then you fine-tune.
            OutlinedButton({ fine = !fine }, modifier = Modifier.padding(top = 8.dp), shapes = ButtonDefaults.shapes()) {
                Icon(if (fine) Icons.Default.ExpandLess else Icons.Default.Tune, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                Text(if (fine) tr("Regler ausblenden", "Hide sliders") else tr("Feinabstimmung: ${TRAITS.size} Regler", "Fine-tuning: ${TRAITS.size} sliders"))
            }
            if (!fine) Text(tr("Ein Grundton setzt alle Regler neu. Danach kannst du jeden einzeln verschieben.", "A base tone resets all sliders. Then you can move each one."),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedVisibility(fine) {
                Column { TRAITS.forEach { t -> LabeledSlider(t.label, c.traits[t.key] ?: 0, t.min, t.max) { v -> c = c.copy(traits = c.traits + (t.key to v)) } } }
            }
        },

        WizPage("life", Icons.Default.Work, MaterialShapes.Sunny, tr("Ein eigenes Leben", "A life of their own"), pip = tr("Wer nur auf dich wartet, ist langweilig. Gib ihr oder ihm einen Alltag.", "Someone who only waits for you is boring. Give them a daily life.")) {
            listOf("Job" to tr("Was macht sie/er den ganzen Tag?", "What do they do all day?"), "Hobbys" to "", "Hasst" to "", "Lieblingsessen / Rezepte" to "",
                "Humor & Running Gag" to tr("z. B. trocken; nennt jede Katastrophe »eine kleine Unannehmlichkeit«", "e.g. dry; calls every disaster \"a minor inconvenience\"")).forEach { (k, hint) ->
                OutlinedTextField(cat(k), { setCat(k, it) }, Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.large,
                    label = { Text(label(k)) }, placeholder = if (hint.isNotBlank()) { { Text(hint) } } else null)
            }
            VicePicker(cat(VICES_KEY)) { setCat(VICES_KEY, it) }
            if (c.kindOf != Kind.PET) PetEditor(c.petOf) { c = c.copy(pet = it) }
        },

        WizPage("bond", Icons.Default.Favorite, MaterialShapes.Heart, tr("Ihr beiden", "You two"), label("Wie steht ihr zueinander?")) {
            OriginPicker(cat(Origins.RELATION), cat(Origins.ORIGIN),
                { b -> setCat(Origins.RELATION, b); if (b == tr("Partner*in", "Partner")) c = c.copy(isPartner = true) },
                { setCat(Origins.ORIGIN, it) }, showRomance = vm.profile.filters.romance > 0)
            SwitchRow(tr("Partnerperson (meldet sich zuerst, wenn du lange weg warst)", "Partner (reaches out first when you've been away long)"), c.isPartner) { c = c.copy(isPartner = it) }
            OutlinedTextField(cat("Möchte gerne beibringen"), { setCat("Möchte gerne beibringen", it) }, Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.large, label = { Text(tr("Möchte dir beibringen …", "Wants to teach you …")) })
            OutlinedTextField(cat("Persönliche Ziele"), { setCat("Persönliche Ziele", it) }, Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.large, label = { Text(tr("Eigene Ziele", "Own goals")) })
        },

        WizPage("voice", Icons.Default.RecordVoiceOver, MaterialShapes.Flower, tr("Stimme & Vergangenheit", "Voice & past"), pip = tr("Wie jemand redet, verrät mehr als was er sagt.", "How someone talks reveals more than what they say.")) {
            OutlinedTextField(cat("Sprechstil & Attitüde"), { setCat("Sprechstil & Attitüde", it) }, Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = MaterialTheme.shapes.large, label = { Text(label("Sprechstil & Attitüde")) }, minLines = 2)
            if (c.kindOf != Kind.PET) TonguePicker(vm, c.tongue, c.tongueHelp) { g, h -> c = c.copy(tongue = g, tongueHelp = h) }
            if (c.kindOf != Kind.PET && app.velthar.game.Tongues.of(c) == null) DialectPicker(c.speech, c.speechHow) { s, how -> c = c.copy(speech = s, speechHow = how) }
            OutlinedTextField(cat("Vorbild-Charaktere (Buch/Film/Spiel)"), { setCat("Vorbild-Charaktere (Buch/Film/Spiel)", it) },
                Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.large, label = { Text(tr("Inspiriert von … (optional)", "Inspired by … (optional)")) })
            OutlinedTextField(cat("Backstory"), { setCat("Backstory", it) }, Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = MaterialTheme.shapes.large, label = { Text("Backstory") }, minLines = 3)
        },

        WizPage("done", Icons.Default.Celebration, MaterialShapes.Cookie12Sided, if (c.name.isBlank()) tr("Fast fertig", "Almost done") else tr("${c.name} ist bereit", "${c.name} is ready"),
            pip = if (c.name.isBlank()) tr("Ohne Namen kann ich niemanden vorstellen. Geh noch mal zurück.", "I can't introduce someone without a name. Go back once more.") else tr("Sei nett. Oder zumindest interessant.", "Be nice. Or at least interesting.")) {
            ElevatedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
                Column(Modifier.fillMaxWidth().background(artBrush(visualSeed(c.fromTemplate ?: c.id))).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    CharacterAvatar(c, 96.dp)
                    Text(c.name.ifBlank { tr("Namenlos", "Nameless") }, style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(top = 10.dp))
                    OutlinedTextField(c.tagline, { c = c.copy(tagline = it) }, Modifier.fillMaxWidth().padding(top = 8.dp), shape = MaterialTheme.shapes.large,
                        label = { Text(tr("In einem Satz", "In one sentence")) })
                    val words = traitWords(c.traits)
                    if (words.isNotEmpty()) Text(words.joinToString(" · "), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    cat("Wie steht ihr zueinander?").takeIf { it.isNotBlank() }?.let {
                        Text(tr("Für dich: $it", "To you: $it"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (c.fromTemplate == null) Text(tr("Eigene Kreationen: ${vm.profile.createdCount}/$MAX_CHARACTER_CREATIONS · Vorlagen zählen nicht mit.", "Own creations: ${vm.profile.createdCount}/$MAX_CHARACTER_CREATIONS · templates don't count."),
                style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        },
    )

    WizardFrame(
        pages = pages,
        finishLabel = tr("Begleiter erschaffen", "Create companion"),
        canFinish = c.name.isNotBlank(),
        onClose = { if (c != was) leaving = true else onClose() },
        onFinish = {
            // New companions start where your shared history says (old friends don't start at zero).
            val start = if (vm.character(c.id) == null) c.copy(affection = Origins.startAffection(cat(Origins.RELATION), cat(Origins.ORIGIN))) else c
            if (vm.saveCharacter(start)) onCreated(c.id)
        },
        startIndex = startPage ?: if (template != null) 1 else 0,
    )
}

/**
 * Little everyday sins as tap-to-toggle chips, plus free text for anything else ("raucht nur, wenn sie lügt").
 * Stored as one comma-separated line, so the prompt and older saves need nothing new.
 */
@Composable
fun VicePicker(value: String, onChange: (String) -> Unit) {
    val parts = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    Text(tr("😈 Laster & kleine Sünden", "😈 Vices & little sins"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
    Text(tr("Niemand ist nur edel. Was sie/er heimlich (oder ganz offen) nicht lassen kann.", "Nobody is only noble. What they can't quit, secretly or openly."),
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 4.dp)) {
        VICES.forEach { (emoji, vice) ->
            val on = parts.any { it.startsWith(vice, ignoreCase = true) }
            FilterChip(on, {
                onChange((if (on) parts.filterNot { it.startsWith(vice, ignoreCase = true) } else parts + vice).joinToString(", "))
            }, label = { Text("$emoji $vice") }, shape = MaterialTheme.shapes.medium)
        }
    }
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth().padding(top = 4.dp), shape = MaterialTheme.shapes.large,
        label = { Text(label(VICES_KEY)) }, placeholder = { Text(tr("oder selbst: raucht nur, wenn sie lügt …", "or your own: only smokes when lying …")) })
}

/** Optional own pet: a name, what it is and the one thing it always does. */
@Composable
fun PetEditor(pet: Pet?, onChange: (Pet?) -> Unit) {
    val p = pet ?: Pet()
    Text(tr("🐾 Eigenes Haustier (optional)", "🐾 Own pet (optional)"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
    Text(tr("Ein Rabe, eine Kampfziege, ein faustgroßer Dämon – zieht gleich mit ein und wird ein eigener Begleiter.", "A raven, a war goat, a fist-sized demon – moves in right away as a companion of its own."),
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    fun set(q: Pet) = onChange(q.takeIf { !it.isBlank })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        OutlinedTextField(p.name, { set(p.copy(name = it)) }, Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large, label = { Text("Name") })
        OutlinedTextField(p.species, { set(p.copy(species = it)) }, Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large, label = { Text(tr("Tierart", "Species")) })
    }
    OutlinedTextField(p.quirk, { set(p.copy(quirk = it)) }, Modifier.fillMaxWidth().padding(top = 4.dp), shape = MaterialTheme.shapes.large,
        label = { Text(tr("Macht immer …", "Always …")) }, placeholder = { Text(tr("zündet Dinge an, wenn ihm langweilig ist", "sets things on fire when bored")) })
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
        listOf("🐾", "🐈", "🐕", "🪶", "🦜", "🐸", "🦔", "🐐", "😈", "🦎", "🐉").forEach { e ->
            Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(if (p.emoji == e) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable { set(p.copy(emoji = e)) }, contentAlignment = Alignment.Center) { Text(e, fontSize = 20.sp) }
        }
    }
}

@Composable
private fun StartOption(emoji: String, title: String, text: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = bg)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 28.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
            if (selected) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}
