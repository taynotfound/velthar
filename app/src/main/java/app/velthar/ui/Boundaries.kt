package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.velthar.data.*

/** Common triggers to tap, plus anything the player types. Stored in German like other prompt words. */
private val TRIGGER_PRESETS get() = listOf(
    "Spinnen" to tr("Spinnen", "Spiders"), "Insekten" to tr("Insekten", "Insects"), "Ertrinken" to tr("Ertrinken", "Drowning"),
    "Enge Räume" to tr("Enge Räume", "Tight spaces"), "Feuer" to tr("Feuer", "Fire"), "Tod von Tieren" to tr("Tod von Tieren", "Animals dying"),
    "Selbstverletzung" to tr("Selbstverletzung", "Self-harm"), "Suizid" to tr("Suizid", "Suicide"), "Sucht" to tr("Sucht", "Addiction"),
    "Krankheit & Krankenhaus" to tr("Krankheit & Krankenhaus", "Illness & hospitals"), "Body Horror" to "Body Horror",
    "Häusliche Gewalt" to tr("Häusliche Gewalt", "Domestic violence"), "Verlust eines Kindes" to tr("Verlust eines Kindes", "Loss of a child"),
    "Essstörungen" to tr("Essstörungen", "Eating disorders"), "Nadeln" to tr("Nadeln", "Needles"), "Clowns" to "Clowns",
)

/** "What must never come up": chips for common triggers and a field for own ones. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TriggerEditor(vm: app.velthar.AppViewModel) {
    val f = vm.profile.filters
    fun set(list: List<String>) = vm.updateProfile { it.copy(filters = it.filters.copy(triggers = list.distinct())) }
    Text(tr("Bitte nie: deine Trigger", "Never, please: your triggers"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
    Text(tr("Was hier steht, kommt in keiner Story und keinem Chat vor – auch nicht angedeutet.", "Whatever is listed here never comes up in any story or chat – not even hinted at."),
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 6.dp)) {
        TRIGGER_PRESETS.forEach { (key, shown) ->
            val on = key in f.triggers
            FilterChip(on, { set(if (on) f.triggers - key else f.triggers + key) }, label = { Text(shown) }, shape = MaterialTheme.shapes.medium)
        }
        f.triggers.filter { t -> TRIGGER_PRESETS.none { it.first == t } }.forEach { t ->
            InputChip(true, { set(f.triggers - t) }, label = { Text("$t  ✕") })
        }
    }
    var own by remember { mutableStateOf("") }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        OutlinedTextField(own, { own = it }, Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large,
            placeholder = { Text(tr("Eigenes, z. B. Zahnarzt", "Your own, e.g. dentists")) })
        TextButton({ set(f.triggers + own.split(',').map { it.trim() }.filter { it.isNotEmpty() }); own = "" }, enabled = own.isNotBlank()) { Text(tr("Hinzufügen", "Add")) }
    }
    Text(tr("🚦 Ampel & Safeword", "🚦 Traffic light & safeword"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
    Text(tr("Schreib in jedem Chat oder jeder Story einfach 🟢/grün (weiter so), 🟡/gelb (langsamer, nachfragen) oder 🔴/rot (sofort stopp). Dein Safeword wirkt wie Rot – auch mitten im Satz. Genauso eines, das ihr direkt im Gespräch ausmacht („Unser Safeword ist Mango“). Kostet keine Nachricht.",
        "In any chat or story just write 🟢/green (keep going), 🟡/yellow (slow down, check in) or 🔴/red (stop right now). Your safeword works like red – even mid-sentence. So does one you agree on right in the chat (“our safeword is mango”). Costs no message."),
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    var word by remember(f.safeword) { mutableStateOf(f.safeword) }
    OutlinedTextField(word, { word = it; vm.setSafeword(it) }, Modifier.fillMaxWidth().padding(top = 6.dp), singleLine = true, shape = MaterialTheme.shapes.large,
        label = { Text(tr("Eigenes Safeword (optional)", "Own safeword (optional)")) }, placeholder = { Text(tr("z. B. Ananas", "e.g. pineapple")) })
}

/** The age rating explained: it controls detail, not romance. */
@Composable
fun FskHint() = Text(
    tr("Die FSK bestimmt, wie detailliert Horror, Gefahr und düstere Themen beschrieben werden – unabhängig von der Romantik.",
        "The age rating sets how detailed horror, danger and dark themes get – independent of romance."),
    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Relation and origin chips (+ free text): how you know this companion. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OriginPicker(relation: String, origin: String, onRelation: (String) -> Unit, onOrigin: (String) -> Unit, showRomance: Boolean = true) {
    Text(tr("Was seid ihr füreinander?", "What are you to each other?"), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Origins.RELATIONS.filter { showRomance || (it.de != "Partner*in" && it.de != "Ex") }.forEach { r ->
            FilterChip(relation == r.label, { onRelation(r.label) }, label = { Text(r.label) }, shape = MaterialTheme.shapes.medium)
        }
    }
    Text(tr("Woher kennt ihr euch?", "Where do you know each other from?"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Origins.ORIGINS.filter { showRomance || !it.de.startsWith("Waren mal") }.forEach { o ->
            FilterChip(origin == o.label, { onOrigin(o.label) }, label = { Text(o.label) }, shape = MaterialTheme.shapes.medium)
        }
    }
    OutlinedTextField(origin, onOrigin, Modifier.fillMaxWidth().padding(top = 6.dp), shape = MaterialTheme.shapes.large,
        label = { Text(tr("…oder eigene Geschichte", "…or your own story")) }, placeholder = { Text(tr("z. B. Wir haben zusammen einen Drachen um Geld betrogen", "e.g. We once conned a dragon out of its money together")) })
}

/** Before a template companion joins: pick your shared history (or skip – then you're strangers). */
@Composable
fun OriginDialog(name: String, romance: Int, onDismiss: () -> Unit, onDone: (relation: String, origin: String) -> Unit) {
    var relation by remember { mutableStateOf("") }
    var origin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Du und $name", "You and $name")) },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                OriginPicker(relation, origin, { relation = it }, { origin = it }, showRomance = romance > 0)
                if (relation.isNotBlank() || origin.isNotBlank()) {
                    val a = Origins.startAffection(relation, origin)
                    Text(tr("Startet bei Zuneigung $a", "Starts at affection $a"), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Start, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = { Button({ onDone(relation, origin) }) { Text(tr("Mitnehmen", "Take along")) } },
        dismissButton = { TextButton({ onDone("", "") }) { Text(tr("Überspringen", "Skip")) } },
    )
}
