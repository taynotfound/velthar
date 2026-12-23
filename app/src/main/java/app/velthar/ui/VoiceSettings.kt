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
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSetup(vm: AppViewModel) {
    val ctx = LocalContext.current
    val s = vm.data.settings
    val have = remember(vm.voicesVersion) { NaturalVoice.installed(ctx) }   // re-read after downloads/deletes
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text(tr("Stimmen", "Voices"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
    ChoiceGroup(listOf("auto" to "Auto", "natural" to tr("Natürlich", "Natural"), "phone" to tr("Handy", "Phone")), s.voiceEngine,
        { e -> vm.updateSettings { it.copy(voiceEngine = e) } })
    Text(
        tr("Zehn natürliche KI-Stimmen in einem Paket. Sie laufen offline auf dem Handy und sprechen auch jede Sprache, die du lernen kannst. Begleiter bekommen automatisch eine passende, im Editor kannst du sie ändern. „Handy“ nutzt die Sprachausgabe von Android.",
            "Ten natural AI voices in one package. They run offline on the phone and also speak every language you can learn. Companions get a fitting one automatically, you can change it in the editor. \"Phone\" uses Android's text-to-speech."),
        style = MaterialTheme.typography.bodySmall, color = muted,
    )
    Surface(Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Natürliche Stimmen", "Natural voices"), style = MaterialTheme.typography.bodyLarge)
                    Text(if (have) tr("Installiert. Tippe eine an, um sie zu hören.", "Installed. Tap one to hear it.") else "${NaturalVoice.SIZE_MB} MB", style = MaterialTheme.typography.labelMedium, color = muted)
                }
                if (have) TextButton({ vm.deleteVoices() }) { Text(tr("Löschen", "Delete")) }
                else if (vm.voiceInstall == null) FilledTonalIconButton({ vm.installVoices() }) { Icon(Icons.Default.Download, tr("Laden", "Download")) }
            }
            vm.voiceInstall?.let { f -> LinearWavyProgressIndicator({ f }, Modifier.fillMaxWidth().padding(vertical = 6.dp)) }
            if (have) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { NaturalVoice.VOICES.forEach { v -> AssistChip({ vm.preview(v) }, label = { Text(v.name) }, leadingIcon = { Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)) }) } }
        }
    }
    Text("Supertonic 3 · Supertone Inc. · OpenRAIL-M", style = MaterialTheme.typography.labelSmall, color = muted)
}

/** Editor: pick a natural voice for one character. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterVoicePicker(vm: AppViewModel, c: Character, onPick: (String?) -> Unit) {
    val ctx = LocalContext.current
    val have = remember(vm.voicesVersion) { NaturalVoice.installed(ctx) }
    Text(tr("Stimme", "Voice"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
    if (!have) {
        Text(tr("Lade unter System → Klang die natürlichen Stimmen, dann kannst du hier eine wählen.", "Download the natural voices under Settings → Sound to choose one here."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val picked = NaturalVoice.voice(c.voice)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(picked == null, { onPick(null) }, label = { Text(tr("Automatisch", "Automatic")) })
        NaturalVoice.VOICES.forEach { v -> FilterChip(picked == v, { onPick(v.id) }, label = { Text(v.label) },
            leadingIcon = if (picked == v) ({ Icon(Icons.Default.CheckCircle, null) }) else null) }
    }
    TextButton({ vm.speak(c, tr("*räuspert sich* So klinge ich. Gefällt es dir?", "*clears throat* This is how I sound. Do you like it?")) }) {
        Icon(Icons.Default.VolumeUp, null); Spacer(Modifier.width(6.dp)); Text(tr("Probehören", "Preview"))
    }
}
