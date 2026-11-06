package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.ai.NaturalVoice
import app.velthar.data.Character
import app.velthar.data.tr

/** Settings → Sound: which voice engine, and the natural voices to download. */
@Composable
fun VoiceSetup(vm: AppViewModel) {
    val ctx = LocalContext.current
    val s = vm.data.settings
    val v = vm.voicesVersion            // re-read install state after downloads/deletes
    val installed = remember(v) { NaturalVoice.installedPacks(ctx).map { it.id }.toSet() }
    Text(tr("Stimmen", "Voices"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
    ChoiceGroup(listOf("auto" to "Auto", "natural" to tr("Natürlich", "Natural"), "phone" to tr("Handy", "Phone")), s.voiceEngine,
        { e -> vm.updateSettings { it.copy(voiceEngine = e) } })
    Text(
        tr("Natürliche Stimmen laufen offline auf dem Handy (Piper). Lade mindestens eine (die erste lädt zusätzlich ~30 MB Aussprache-Daten) – Begleiter bekommen automatisch eine passende, im Editor kannst du sie ändern. „Handy“ nutzt die Sprachausgabe von Android.",
            "Natural voices run offline on the phone (Piper). Download at least one (the first also fetches ~30 MB of pronunciation data) – companions get a fitting one automatically, you can change it in the editor. \"Phone\" uses Android's text-to-speech."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    NaturalVoice.PACKS.forEach { p ->
        val have = p.id in installed
        val loading = vm.voiceInstall?.takeIf { it.first == p.id }
        Surface(Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.label, style = MaterialTheme.typography.bodyLarge)
                        Text(if (have) tr("Installiert", "Installed") else "${p.sizeMb} MB", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    when {
                        loading != null -> {}
                        have -> {
                            IconButton({ vm.speakWith(p, tr("Hallo! Pim hat einen neuen Knopf gefunden. Willst du ihn sehen?", "Hello! Pim found a new button.")) }) { Icon(Icons.Default.VolumeUp, tr("Probehören", "Preview")) }
                            TextButton({ vm.deleteVoice(p) }) { Text(tr("Löschen", "Delete")) }
                        }
                        else -> FilledTonalIconButton({ vm.installVoice(p) }, enabled = vm.voiceInstall == null) { Icon(Icons.Default.Download, tr("Laden", "Download")) }
                    }
                }
                if (loading != null) LinearWavyProgressIndicator({ loading.second }, Modifier.fillMaxWidth().padding(top = 6.dp))
            }
        }
    }
}

/** Editor: pick a natural voice for one character. */
@Composable
fun CharacterVoicePicker(vm: AppViewModel, c: Character, onPick: (String?) -> Unit) {
    val ctx = LocalContext.current
    val installed = remember(vm.voicesVersion) { NaturalVoice.installedPacks(ctx) }
    Text(tr("Stimme", "Voice"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
    if (installed.isEmpty()) {
        Text(tr("Lade unter System → Klang eine natürliche Stimme, dann kannst du sie hier wählen.", "Download a natural voice under Settings → Sound to choose one here."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(c.voice == null, { onPick(null) }, label = { Text(tr("Automatisch", "Automatic")) })
        installed.forEach { p -> FilterChip(c.voice == p.id, { onPick(p.id) }, label = { Text(p.label.substringBefore(" (")) },
            leadingIcon = if (c.voice == p.id) ({ Icon(Icons.Default.CheckCircle, null) }) else null) }
    }
    TextButton({ vm.speak(c, tr("*räuspert sich* So klinge ich. Gefällt es dir?", "*clears throat* This is how I sound. Do you like it?")) }) {
        Icon(Icons.Default.VolumeUp, null); Spacer(Modifier.width(6.dp)); Text(tr("Probehören", "Preview"))
    }
}
