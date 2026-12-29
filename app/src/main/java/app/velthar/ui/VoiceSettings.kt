package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.ai.Ear
import app.velthar.ai.NaturalVoice
import app.velthar.ai.OnlineVoice
import app.velthar.ai.VoicePacks
import app.velthar.data.Character
import app.velthar.data.Lang
import app.velthar.data.tr
import app.velthar.game.Course

/** Settings → Sound: who reads aloud. On the phone, on the internet, or Android itself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSetup(vm: AppViewModel) {
    val ctx = LocalContext.current
    val s = vm.data.settings
    val have = remember(vm.voicesVersion) { VoicePacks.installed(ctx).map { it.id }.toSet() }   // re-read after downloads/deletes
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val own = if (Lang.en) "en" else "de"
    Text(tr("Zuhören", "Listening"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
    val ear = remember(vm.voicesVersion, own) { VoicePacks.installed(ctx, Ear.pack()) }
    Panel { PackRow(vm, Ear.pack(), ear, tr("Velthar hört selbst zu", "Velthar listens itself"), if (ear) tr("Anrufe, freihändig und das Mikrofon im Chat", "Calls, hands-free and the microphone in the chat") else tr("Bis dahin hört Android zu.", "Until then Android listens.")) }
    Text(tr("Anrufe und Gespräche ohne Googles Diktierfenster. Was du sagst, wird auf deinem Handy verstanden und als Ton nirgendwohin geschickt.", "Calls and talks without Google's dictation window. What you say is understood on your phone, and the sound is sent nowhere."), style = MaterialTheme.typography.bodySmall, color = muted)
    Text(tr("Stimmen", "Voices"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
    ChoiceGroup(listOf("auto" to "Auto", "online" to "Online", "natural" to "Offline", "phone" to "Android"), s.voiceEngine, { e -> vm.stopSpeaking(); vm.updateSettings { it.copy(voiceEngine = e) } })
    Text(when (s.voiceEngine) {
        "online" -> tr("Die ausdrucksstärksten Stimmen, Gemini und Fish Audio flüstern sogar, wenn dein Begleiter flüstert. Der vorgelesene Text geht dafür über den Velthar-Server an den gewählten Dienst, mit eigenem Schlüssel direkt dorthin. Gratis-Dienste dürfen ihn teils zur Verbesserung nutzen, wir speichern ihn nicht. Ist gerade nichts frei, spricht die Stimme auf dem Handy.",
            "The most expressive voices, Gemini and Fish Audio even whisper when your companion whispers. For that the text read aloud goes through the Velthar server to the chosen service, with your own key straight there. Free services may partly use it to improve, we don't store it. When none is free, the voice on the phone speaks.")
        "natural" -> tr("Nur die natürlichen Stimmen auf dem Handy. Nichts verlässt dein Handy.", "Only the natural voices on the phone. Nothing leaves your phone.")
        "phone" -> tr("Die Sprachausgabe von Android.", "Android's own text-to-speech.")
        else -> tr("Die natürlichen Stimmen auf dem Handy, sobald sie geladen sind, sonst die von Android. Nichts verlässt dein Handy.", "The natural voices on the phone once they are downloaded, Android's until then. Nothing leaves your phone.")
    }, style = MaterialTheme.typography.bodySmall, color = muted)

    if (s.voiceEngine == "online") {
        val choice = OnlineVoice.CHOICES.firstOrNull { it.id == s.voiceOnline } ?: OnlineVoice.CHOICES.first()
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OnlineVoice.CHOICES.forEach { c -> FilterChip(c.id == choice.id, { vm.stopSpeaking(); vm.updateSettings { it.copy(voiceOnline = c.id) } }, label = { Text(c.label) },
                leadingIcon = if (c.id == choice.id) ({ Icon(Icons.Default.CheckCircle, null) }) else null) }
        }
        Text(choice.note, style = MaterialTheme.typography.bodySmall, color = muted)
        if (choice.key != null && s.providers[choice.key]?.apiKey.isNullOrBlank())
            Text(tr("Trag dafür zuerst deinen Schlüssel unter System → KI-Anbieter ein. Bis dahin spricht die Stimme auf dem Handy.", "Enter your key under Settings → AI providers first. Until then the voice on the phone speaks."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }

    SwitchRow(tr("Mit verteilten Rollen vorlesen", "Read with different voices"), s.voiceCast) { v -> vm.stopSpeaking(); vm.updateSettings { it.copy(voiceCast = v) } }
    Text(if (s.voiceEngine == "online") tr("Im Abenteuer spricht jede Figur selbst, wie im Hörspiel. Online-Stimmen lesen weiterhin allein, sonst wäre das Kontingent schnell leer.", "In adventures everybody speaks for themselves, like in a radio play. Online voices still read alone, or the quota would soon be empty.")
        else tr("Im Abenteuer spricht jede Figur selbst, wie im Hörspiel.", "In adventures everybody speaks for themselves, like in a radio play."), style = MaterialTheme.typography.bodySmall, color = muted)

    if (s.voiceEngine != "phone") Panel {
        Text(tr("Auf dem Handy", "On the phone"), style = MaterialTheme.typography.bodyLarge)
        val small = VoicePacks.of(ctx, own, false); val big = VoicePacks.of(ctx, own, true)
        val fits = remember(vm.voicesVersion) { VoicePacks.Pace.bigFits(ctx) }
        small?.let { PackRow(vm, it, it.id in have, tr("Kleines Modell", "Small model"), tr("Läuft auf den meisten Handys flüssig.", "Runs smoothly on most phones.")) }
        big?.let { PackRow(vm, it, it.id in have, tr("Großes Modell", "Big model"), when {
            fits == true -> tr("Die schönste Satzmelodie. Dein Handy ist schnell genug dafür.", "The finest melody of speech. Your phone is fast enough for it.")
            fits == false && it.id in have && small?.id in have && s.voiceSize == "auto" -> tr("Zu langsam auf diesem Handy, deshalb spricht das kleine.", "Too slow on this phone, so the small one speaks.")
            fits == false -> tr("Für dieses Handy vermutlich zu groß, es würde zwischen den Sätzen stocken.", "Probably too big for this phone, it would pause between sentences.")
            else -> tr("Die schönste Satzmelodie, braucht ein starkes Handy. Lade zuerst das kleine: Danach steht hier, ob deins mitkommt.", "The finest melody of speech, needs a strong phone. Get the small one first: then you'll see here whether yours keeps up.")
        }) }
        if (small?.id in have && big?.id in have) ChoiceGroup(listOf("auto" to tr("Automatisch", "Automatic"), "small" to tr("Klein", "Small"), "big" to tr("Groß", "Big")), s.voiceSize, { v -> vm.updateSettings { it.copy(voiceSize = v) } })

        var more by remember { mutableStateOf(false) }
        TextButton({ more = !more }, contentPadding = PaddingValues(0.dp)) {
            Text(tr("Stimmen für Lernsprachen", "Voices for languages you learn")); Icon(if (more) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
        }
        if (more) {
            Course.offered().forEach { l -> VoicePacks.of(ctx, l.code, false)?.let { PackRow(vm, it, it.id in have, "${l.flag} ${l.name}", "") } }
            PackRow(vm, VoicePacks.pack(ctx, VoicePacks.LIGHT), VoicePacks.LIGHT in have, tr("Alle Sprachen, leicht", "All languages, light"),
                tr("Ein kleines Modell für alles, auch Russisch und Japanisch. Klingt flacher.", "One small model for everything, Russian and Japanese too. Sounds flatter."))
        }
    }
    if (s.voiceEngine == "online" || (s.voiceEngine != "phone" && have.any { it == VoicePacks.LIGHT || it.startsWith(own) })) {
        Text(tr("Tippe eine Stimme an, um sie zu hören. Begleiter bekommen automatisch eine passende, im Editor kannst du sie ändern.", "Tap a voice to hear it. Companions get a fitting one automatically, you can change it in the editor."), style = MaterialTheme.typography.bodySmall, color = muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { NaturalVoice.VOICES.forEach { v -> AssistChip({ vm.preview(v) }, label = { Text(v.name) }, leadingIcon = { Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)) }) } }
    }
    Text(tr("Pocket TTS von Kyutai (CC BY 4.0), für sherpa-onnx umgebaut. Stimmen: VCTK, CSTR Edinburgh (CC BY 4.0), und freiwillige Spenden (CC0). Leichtes Modell: Supertonic 3, Supertone Inc. (OpenRAIL-M). Zuhören: NVIDIA FastConformer (CC BY 4.0), Moonshine (MIT), Silero VAD (MIT).",
        "Pocket TTS by Kyutai (CC BY 4.0), converted for sherpa-onnx. Voices: VCTK, CSTR Edinburgh (CC BY 4.0), and volunteers' donations (CC0). Light model: Supertonic 3, Supertone Inc. (OpenRAIL-M). Listening: NVIDIA FastConformer (CC BY 4.0), Moonshine (MIT), Silero VAD (MIT)."), style = MaterialTheme.typography.labelSmall, color = muted)
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) =
    Surface(Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) { Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), content = content) }

@Composable
private fun PackRow(vm: AppViewModel, p: VoicePacks.Pack, have: Boolean, title: String, note: String) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(listOf(if (have) tr("Installiert", "Installed") + ", ${p.mb} MB" else "${p.mb} MB", note).filter { it.isNotEmpty() }.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = muted)
        }
        if (have) IconButton({ vm.deleteVoices(p) }) { Icon(Icons.Default.Delete, tr("$title löschen", "Delete $title")) }
        else if (vm.voiceInstall == null) FilledTonalIconButton({ vm.installVoices(p) }) { Icon(Icons.Default.Download, tr("$title laden", "Download $title")) }
    }
    vm.voiceInstall?.takeIf { it.first == p.id }?.let { (_, f) -> LinearWavyProgressIndicator({ f }, Modifier.fillMaxWidth().padding(vertical = 6.dp)) }
}

/** Editor: pick a natural voice for one character. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterVoicePicker(vm: AppViewModel, c: Character, onPick: (String?) -> Unit) {
    val ctx = LocalContext.current
    val have = remember(vm.voicesVersion) { VoicePacks.best(ctx, if (Lang.en) "en" else "de", "auto") != null } || vm.data.settings.voiceEngine == "online"
    Text(tr("Stimme", "Voice"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
    if (!have) {
        Text(tr("Lade unter System → Klang die natürlichen Stimmen oder schalte dort „Online“ ein, dann kannst du hier eine wählen.", "Download the natural voices under Settings → Sound or switch on \"Online\" there to choose one here."),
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
