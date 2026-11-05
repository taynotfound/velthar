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

private val PERSONALITY_PRESETS: List<Pair<String, Map<String, Int>>> = listOf(
    "💗 Zärtlich" to mapOf("liebevoll" to 9, "fuersorge" to 8, "aggression" to -7, "initiative" to 4),
    "😏 Frech" to mapOf("liebevoll" to 4, "impulsiv" to 7, "extro" to 15, "initiative" to 12),
    "🧊 Kühl" to mapOf("liebevoll" to -6, "extro" to -12, "stratege" to 8, "initiative" to -6),
    "👑 Dominant" to mapOf("dominant" to 9, "unterwuerfig" to 0, "initiative" to 16, "stratege" to 6),
    "🕊️ Hingebungsvoll" to mapOf("unterwuerfig" to 8, "dominant" to 1, "fuersorge" to 7, "initiative" to -4),
    "🗺️ Abenteuerlich" to mapOf("abenteuer" to 10, "impulsiv" to 8, "extro" to 10, "aggression" to 2),
    "🦉 Weise" to mapOf("stratege" to 9, "intuitiv" to 8, "impulsiv" to 0, "extro" to -4),
    "🌑 Geheimnisvoll" to mapOf("extro" to -8, "intuitiv" to 9, "stratege" to 7, "initiative" to 2),
)

private val BONDS = listOf("Freund*in", "Partner*in", "Rivale/Rivalin", "Mentor*in", "Schützling", "Verbündete*r", "Fremde*r")

/** Short human description of a character's strongest traits. */
fun traitWords(t: Map<String, Int>): List<String> = buildList {
    val v = { k: String -> t[k] ?: 0 }
    if (v("liebevoll") >= 5) add("liebevoll") else if (v("liebevoll") <= -5) add("abweisend")
    if (v("fuersorge") >= 6) add("fürsorglich")
    if (v("dominant") >= 6) add("dominant")
    if (v("unterwuerfig") >= 6) add("hingebungsvoll")
    if (v("extro") >= 10) add("gesellig") else if (v("extro") <= -10) add("verschlossen")
    if (v("abenteuer") >= 6) add("abenteuerlustig")
    if (v("stratege") >= 7) add("strategisch")
    if (v("intuitiv") >= 8) add("intuitiv")
    if (v("impulsiv") >= 7) add("impulsiv")
    if (v("aggression") >= 5) add("hitzig") else if (v("aggression") <= -6) add("friedlich")
}.take(4)

@Composable
fun CompanionWizard(vm: AppViewModel, templateId: String?, onClose: () -> Unit, onCreated: (String) -> Unit) =
    CompanionWizardAt(vm, templateId, null, onClose, onCreated)

/** [startPage] is only for previews/tests. */
@Composable
fun CompanionWizardAt(vm: AppViewModel, templateId: String?, startPage: Int?, onClose: () -> Unit = {}, onCreated: (String) -> Unit = {}) {
    val template = templateId?.let { Templates.companion(it) }
    var c by remember { mutableStateOf(template?.toCharacter() ?: Character()) }
    var startChoice by remember { mutableStateOf(if (template != null) "template" else "") }
    fun cat(k: String) = c.categories[k].orEmpty()
    fun setCat(k: String, v: String) { c = c.copy(categories = c.categories + (k to v)) }

    val pages = listOf(
        WizPage("start", Icons.Default.AutoAwesome, MaterialShapes.SoftBurst, "Neuer Begleiter",
            "Wie möchtest du anfangen?", "Vorlage, leeres Blatt oder eine Idee, aus der die KI jemanden formt – alles lässt sich danach anpassen.") {
            StartOption("📚", "Mit einer Vorlage", "Elf fertige Figuren aus Velthar", startChoice == "template") { startChoice = "template" }
            AnimatedVisibility(startChoice == "template") {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Templates.COMPANIONS.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                            row.forEach { t ->
                                val selected = c.fromTemplate == t.id
                                val scale by animateFloatAsState(if (selected) 1.06f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "t")
                                Column(
                                    Modifier.weight(1f).graphicsLayer { scaleX = scale; scaleY = scale }.clip(MaterialTheme.shapes.large)
                                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .clickable { c = t.toCharacter().copy(id = c.id) }.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Avatar(t.id, t.emoji, t.name, 44.dp)
                                    Text(t.name.substringBefore(' '), style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            StartOption("✍️", "Leeres Blatt", "Du gestaltest alles selbst", startChoice == "blank") {
                startChoice = "blank"; c = Character(id = c.id)
            }
            StartOption("✨", "Aus einer Idee", "Ein Satz genügt – die KI schreibt den Rest", startChoice == "idea") { startChoice = "idea" }
            AnimatedVisibility(startChoice == "idea") {
                var idea by remember { mutableStateOf("") }
                Column(Modifier.padding(vertical = 8.dp)) {
                    OutlinedTextField(idea, { idea = it }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                        placeholder = { Text("z. B. zynische Leuchtturmwärterin, die mit Geistern Karten spielt") })
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Button({ vm.autoCreateCharacter(idea) { gen -> c = gen.copy(id = c.id, emoji = c.emoji.ifBlank { "✨" }) } },
                            enabled = idea.isNotBlank() && vm.busy == null, shapes = ButtonDefaults.shapes()) { Text("Erschaffen") }
                        Spacer(Modifier.width(12.dp))
                        if (vm.busy != null) LoadingIndicator(Modifier.size(36.dp))
                        else if (c.name.isNotBlank() && startChoice == "idea") Text("✓ ${c.name}", color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },

        WizPage("look", Icons.Default.Face, MaterialShapes.Cookie9Sided, "Name & Aussehen", pip = "Ein Gesicht braucht einen Namen. Und einen Grund, warum man es nicht vergisst.") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CharacterAvatar(c, 96.dp)
                if (vm.imageReady) {
                    Spacer(Modifier.width(16.dp))
                    FilledTonalButton({ vm.generatePortraitFor(c) { name -> c = c.copy(portrait = name) } },
                        enabled = vm.imageJob == null && c.name.isNotBlank(), shapes = ButtonDefaults.shapes()) {
                        Icon(Icons.Default.Brush, null); Spacer(Modifier.width(6.dp)); Text(if (c.portrait == null) "Porträt malen" else "Neu malen")
                    }
                }
            }
            OutlinedTextField(c.name, { c = c.copy(name = it) }, Modifier.fillMaxWidth().padding(top = 12.dp), singleLine = true,
                shape = MaterialTheme.shapes.large, label = { Text("Name *") })
            Text("Symbol", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EMOJIS.forEach { e ->
                    val sel = c.emoji == e
                    Box(Modifier.size(44.dp).clip(if (sel) MaterialShapes.Cookie6Sided.toShape() else MaterialTheme.shapes.medium)
                        .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { c = c.copy(emoji = e) }, contentAlignment = Alignment.Center) { Text(e, fontSize = 22.sp) }
                }
            }
            OutlinedTextField(cat("Aussehen"), { setCat("Aussehen", it) }, Modifier.fillMaxWidth().padding(top = 12.dp),
                shape = MaterialTheme.shapes.large, label = { Text("Aussehen") }, minLines = 2)
            OutlinedTextField(c.outfit, { c = c.copy(outfit = it) }, Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.large, label = { Text("Outfit") })
        },

        WizPage("personality", Icons.Default.Psychology, MaterialShapes.Clover4Leaf, "Persönlichkeit", "Wähl einen Grundton – fein justieren kannst du darunter.") {
            var preset by remember { mutableStateOf<String?>(null) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PERSONALITY_PRESETS.forEach { (label, values) ->
                    FilterChip(preset == label, { preset = label; c = c.copy(traits = c.traits + values) },
                        label = { Text(label) }, shape = MaterialTheme.shapes.medium, modifier = Modifier.heightIn(min = 40.dp))
                }
            }
            val words = traitWords(c.traits)
            if (words.isNotEmpty()) Text("Wirkt: ${words.joinToString(" · ")}", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))
            var fine by remember { mutableStateOf(false) }
            TextButton({ fine = !fine }) { Text(if (fine) "Feinabstimmung ausblenden" else "Feinabstimmung (alle Regler)") }
            AnimatedVisibility(fine) {
                Column { TRAITS.forEach { t -> LabeledSlider(t.label, c.traits[t.key] ?: 0, t.min, t.max) { v -> c = c.copy(traits = c.traits + (t.key to v)) } } }
            }
        },

        WizPage("life", Icons.Default.Work, MaterialShapes.Sunny, "Ein eigenes Leben", pip = "Wer nur auf dich wartet, ist langweilig. Gib ihr oder ihm einen Alltag.") {
            listOf("Job" to "Was macht sie/er den ganzen Tag?", "Hobbys" to "", "Hasst" to "", "Lieblingsessen / Rezepte" to "").forEach { (k, hint) ->
                OutlinedTextField(cat(k), { setCat(k, it) }, Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.large,
                    label = { Text(k) }, placeholder = if (hint.isNotBlank()) { { Text(hint) } } else null)
            }
        },

        WizPage("bond", Icons.Default.Favorite, MaterialShapes.Heart, "Ihr beiden", "Wie steht ihr zueinander?") {
            val bond = cat("Wie steht ihr zueinander?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BONDS.forEach { b -> FilterChip(bond == b, { setCat("Wie steht ihr zueinander?", b); if (b == "Partner*in") c = c.copy(isPartner = true) },
                    label = { Text(b) }, shape = MaterialTheme.shapes.medium) }
            }
            SwitchRow("Partnerperson (meldet sich zuerst, wenn du lange weg warst)", c.isPartner) { c = c.copy(isPartner = it) }
            OutlinedTextField(cat("Möchte gerne beibringen"), { setCat("Möchte gerne beibringen", it) }, Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.large, label = { Text("Möchte dir beibringen …") })
            OutlinedTextField(cat("Persönliche Ziele"), { setCat("Persönliche Ziele", it) }, Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.large, label = { Text("Eigene Ziele") })
        },

        WizPage("voice", Icons.Default.RecordVoiceOver, MaterialShapes.Flower, "Stimme & Vergangenheit", pip = "Wie jemand redet, verrät mehr als was er sagt.") {
            OutlinedTextField(cat("Sprechstil & Attitüde"), { setCat("Sprechstil & Attitüde", it) }, Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = MaterialTheme.shapes.large, label = { Text("Sprechstil & Attitüde") }, minLines = 2)
            OutlinedTextField(cat("Vorbild-Charaktere (Buch/Film/Spiel)"), { setCat("Vorbild-Charaktere (Buch/Film/Spiel)", it) },
                Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.large, label = { Text("Inspiriert von … (optional)") })
            OutlinedTextField(cat("Backstory"), { setCat("Backstory", it) }, Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = MaterialTheme.shapes.large, label = { Text("Backstory") }, minLines = 3)
        },

        WizPage("done", Icons.Default.Celebration, MaterialShapes.Cookie12Sided, if (c.name.isBlank()) "Fast fertig" else "${c.name} ist bereit",
            pip = if (c.name.isBlank()) "Ohne Namen kann ich niemanden vorstellen. Geh noch mal zurück." else "Sei nett. Oder zumindest interessant.") {
            ElevatedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
                Column(Modifier.fillMaxWidth().background(artBrush(visualSeed(c.fromTemplate ?: c.id))).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    CharacterAvatar(c, 96.dp)
                    Text(c.name.ifBlank { "Namenlos" }, style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(top = 10.dp))
                    OutlinedTextField(c.tagline, { c = c.copy(tagline = it) }, Modifier.fillMaxWidth().padding(top = 8.dp), shape = MaterialTheme.shapes.large,
                        label = { Text("In einem Satz") })
                    val words = traitWords(c.traits)
                    if (words.isNotEmpty()) Text(words.joinToString(" · "), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    cat("Wie steht ihr zueinander?").takeIf { it.isNotBlank() }?.let {
                        Text("Für dich: $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (c.fromTemplate == null) Text("Eigene Kreationen: ${vm.profile.createdCount}/$MAX_CHARACTER_CREATIONS · Vorlagen zählen nicht mit.",
                style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        },
    )

    WizardFrame(
        pages = pages,
        finishLabel = "Begleiter erschaffen",
        canFinish = c.name.isNotBlank(),
        onClose = onClose,
        onFinish = { if (vm.saveCharacter(c)) onCreated(c.id) },
        startIndex = startPage ?: if (template != null) 1 else 0,
    )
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
