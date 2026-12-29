package app.velthar.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.ai.Ear
import app.velthar.ai.Speech
import app.velthar.data.ChatMessage
import app.velthar.data.Lang
import app.velthar.data.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * A talk without hands: you speak, they answer aloud, and then it is your turn again, until you say "stop" or say nothing.
 * Only the turns are in here; the ear is Velthar's own (ai/Ear.kt) or Android's, the voice belongs to the phone.
 */
@Stable
internal class HandsFree {
    enum class At { OFF, LISTEN, WAIT, SPEAK }
    var at by mutableStateOf(At.OFF); private set
    /** Counts the times it is your turn, so that the phone starts to listen anew each time. */
    var round by mutableIntStateOf(0); private set
    val on get() = at != At.OFF
    /** You said goodbye. */
    var left by mutableStateOf(false); private set
    private var before: Long? = null; private var t = 0f; private var began = false; private var still = 0f; private var aloud = false

    fun listen() { at = At.LISTEN; round++ }
    /** Begin with what was written last (a page of a story), then listen. */
    fun tell() { at = At.SPEAK; aloud = false; begin() }
    fun end() { at = At.OFF }
    /** You typed instead of speaking; the answer is still read. */
    fun wrote(last: Long?) { before = last; at = At.WAIT; t = 0f }
    private fun begin() { t = 0f; began = false; still = 0f }

    /** What the phone understood; null or blank when nobody said anything. [last]: when the latest answer was written. */
    fun heard(text: String?, last: Long?, say: (String) -> Boolean) {
        if (at != At.LISTEN) return
        if (text != null && bye(text)) { end(); left = true; return }
        if (text.isNullOrBlank() || STOP.matches(text.trim())) { end(); return }
        before = last; if (say(text.trim())) { at = At.WAIT; t = 0f } else end() }

    /** Called a few times a second. True: read the latest answer aloud now. */
    fun tick(dt: Float, busy: Boolean, last: Long?, speaking: Boolean): Boolean { t += dt
        when (at) {
            At.WAIT -> if (!busy && last != null && last != before) { at = At.SPEAK; begin(); aloud = true; return true } else if (busy) t = 0f else if (t > 5f) end()      // no answer came: an error is on the screen already
            At.SPEAK -> { if (!aloud) { aloud = true; t = 0f; return true }
                // A voice from the internet takes a moment; an answer without a spoken word never begins.
                if (speaking) { began = true; still = 0f } else { still += dt; if (began && still > 0.45f || !began && t > WAIT_FOR_VOICE) listen() } }
            else -> {} }
        return false }

    companion object {
        const val WAIT_FOR_VOICE = 9f
        private val STOP = Regex("""(stopp?|sto|ende|schluss|aufhören|genug|das war'?s|tschü(?:ss|ß|s)?|stop it|the end|end|quit|enough|good ?bye|bye)[.!]?""", RegexOption.IGNORE_CASE)
        private val BYE = Regex("""(?:(?:ok(?:ay)?|gut|also|na dann|dann|ja|well|alright)[, ]+)?(?:tschü(?:ss|ß|s)?(?:i|chen)?|tschau|ciao|servus|mach'?s gut|auf wiederhören|auf wiedersehen|bis (?:bald|später|dann|morgen|gleich)|gute nacht|schlaf (?:gut|schön)|ich (?:leg|lege) (?:jetzt )?auf|(?:good ?)?bye(?:[- ]bye)?|good ?night|see you(?: (?:soon|later|tomorrow))?|talk to you later|take care)(?:[, ]+\p{L}+){0,2}[.! ]*""", RegexOption.IGNORE_CASE)
        /** Nothing but a goodbye. "Bis morgen muss das fertig sein" is none. */
        fun bye(text: String) = BYE.matches(text.trim())
        private val NUMBERS = listOf(Regex("""(1|eins|ein|erste[nrs]?|one|first)"""), Regex("""(2|zwei|zwo|zweite[nrs]?|two|second)"""), Regex("""(3|drei|dritte[nrs]?|three|third)"""), Regex("""(4|vier|vierte[nrs]?|four|fourth)"""))
        /** "Zwei", "die zweite", "Option 2": which of [count] moves is meant; null when it is a sentence of its own. */
        fun choice(text: String, count: Int): Int? { val words = text.lowercase().replace(Regex("[.!,]"), " ").trim().split(Regex("\\s+")).filterNot { it in setOf("die", "das", "ich", "nehme", "option", "möglichkeit", "nummer", "the", "number", "i", "take", "bitte", "please") }
            return (if (words.size == 2 && words[1] == "one") words.take(1) else words).singleOrNull()?.let { w -> NUMBERS.take(count).indexOfFirst { it.matches(w) }.takeIf { it >= 0 } } }
        /** The moves of a page, as one says them. */
        fun offers(moves: List<String>): String = if (moves.isEmpty()) "" else tr("Du könntest: ", "You could: ") + moves.mapIndexed { i, m -> listOf(tr("Eins", "One"), tr("Zwei", "Two"), tr("Drei", "Three"), tr("Vier", "Four"))[i] + ": " + m.trimEnd('.', '!') + "." }.joinToString(" ")
    }
}

/** For tests: answers in place of the phone's ear. */
internal var earStandIn: ((heard: (String?) -> Unit) -> Unit)? = null

/** Keeps a [HandsFree] going. [last]: when the latest answer was written; [speak] reads it, [say] sends what you said. */
@Composable
internal fun Turns(vm: AppViewModel, h: HandsFree, name: String, busy: Boolean, last: Long?, speak: () -> Unit, say: (String) -> Boolean) {
    val lastNow by rememberUpdatedState(last); val busyNow by rememberUpdatedState(busy); val sayNow by rememberUpdatedState(say); val speakNow by rememberUpdatedState(speak)
    val heard = { t: String? -> h.heard(t, lastNow, sayNow) }
    val ctx = LocalContext.current; var offer by remember { mutableStateOf(false) }; var again by remember { mutableIntStateOf(0) }; var refused by remember { mutableStateOf(false) }
    val phone = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> heard(r.data?.takeIf { r.resultCode == Activity.RESULT_OK }?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()) }
    val permit = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> refused = !ok; again++ }
    if (!h.on) return
    /** Android's own window, usually Google's: only as long as Velthar has no ear of its own. */
    fun askAndroid() = try { phone.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.en) "en-US" else "de-DE")
            putExtra(RecognizerIntent.EXTRA_PROMPT, tr("$name hört zu … („Stopp“ beendet)", "$name is listening … (“stop” ends it)")) }) }
        catch (_: ActivityNotFoundException) { h.end(); vm.celebrate("🎙️", tr("Dein Handy hat keine Spracherkennung. Unter Einstellungen → Klang kannst du Velthars eigenes Zuhören laden.", "Your phone has no speech recognition. Under Settings → Sound you can download Velthar's own.")) }
    val view = LocalView.current
    // While you talk like this nothing else reads aloud, and the screen stays on.
    DisposableEffect(h) { vm.handsFree = true; val was = view.keepScreenOn; view.keepScreenOn = true; onDispose { Thread { Ear.release() }.start(); vm.handsFree = false; view.keepScreenOn = was; Speech.stop(); h.end() } }
    LaunchedEffect(h) { if (earStandIn == null) withContext(Dispatchers.IO) { Ear.warm(ctx) } }
    LaunchedEffect(h.round, again) { if (h.at == HandsFree.At.LISTEN) { Speech.stop(); val stand = earStandIn
        when {
            stand != null -> stand(heard)
            !Ear.ready(ctx) -> if (vm.data.settings.earAsked) askAndroid() else offer = true
            !Ear.allowed(ctx) -> if (refused) askAndroid() else permit.launch(android.Manifest.permission.RECORD_AUDIO)
            else -> { val t = try { Ear.listen(ctx) } catch (_: Ear.Deaf) { askAndroid(); return@LaunchedEffect }; heard(t) } } } }
    if (offer) EarOffer(vm) { offer = false; again++ }
    LaunchedEffect(h) { while (h.on) { delay(150); if (h.tick(0.15f, busyNow, lastNow, Speech.speaking)) speakNow() } }
}

/** Offered once, before the first talk. */
@Composable
internal fun EarOffer(vm: AppViewModel, done: () -> Unit) { fun answer(load: Boolean) { vm.updateSettings { it.copy(earAsked = true) }; if (load) vm.installVoices(Ear.pack()); done() }
    AlertDialog({ answer(false) }, icon = { Icon(Icons.Default.Mic, null) }, title = { Text(tr("Soll Velthar selbst zuhören?", "Should Velthar listen itself?")) },
        text = { Text(tr("Dann redest du einfach los, ohne Googles Diktierfenster. Alles wird auf deinem Handy verstanden, der Ton verlässt es nicht. Dafür lädt Velthar einmal ${Ear.pack().mb} MB, am besten im WLAN. Bis das fertig ist, hört Android zu.",
            "Then you simply talk, without Google's dictation window. Everything is understood on your phone, the sound never leaves it. For that Velthar downloads ${Ear.pack().mb} MB once, best on Wi-Fi. Until that is done, Android listens.")) },
        confirmButton = { Button({ answer(true) }) { Text(tr("Laden", "Download")) } }, dismissButton = { TextButton({ answer(false) }) { Text(tr("Später", "Later")) } }) }

/** A microphone that grows with your voice. */
@Composable
internal fun Modifier.loud(): Modifier { val by by androidx.compose.animation.core.animateFloatAsState(if (Ear.open) 1f + Ear.level * 0.35f else 1f, label = "loud"); return graphicsLayer { scaleX = by; scaleY = by } }

/** The same with a bar that shows whose turn it is. */
@Composable
internal fun HandsFreeBar(vm: AppViewModel, h: HandsFree, name: String, busy: Boolean, last: ChatMessage?, speak: () -> Unit, say: (String) -> Boolean) {
    Turns(vm, h, name, busy, last?.time, speak, say); if (!h.on) return
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize()) { Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp), color = cs.surfaceContainerHigh, shadowElevation = 8.dp) {
        Row(Modifier.navigationBarsPadding().padding(start = Gap.l, end = Gap.m, top = Gap.m, bottom = Gap.m), verticalAlignment = Alignment.CenterVertically) {
            when (h.at) { HandsFree.At.LISTEN -> Icon(Icons.Default.Mic, null, Modifier.size(28.dp).loud(), tint = cs.primary); HandsFree.At.SPEAK -> Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(28.dp), tint = cs.primary); else -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp) }
            Column(Modifier.weight(1f).padding(horizontal = Gap.m).semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }) {
                Text(when (h.at) { HandsFree.At.LISTEN -> tr("Du bist dran", "Your turn"); HandsFree.At.SPEAK -> tr("$name spricht …", "$name is speaking …"); else -> tr("$name überlegt …", "$name is thinking …") }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tr("Freihändig: Sag „Stopp“ zum Beenden.", "Hands-free: say “stop” to end."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
            if (h.at == HandsFree.At.LISTEN && Ear.open) TextButton({ Ear.finish() }, Modifier.heightIn(min = 48.dp)) { Text(tr("Fertig", "Done")) }
            if (h.at == HandsFree.At.SPEAK) TextButton({ Speech.stop(); h.listen() }, Modifier.heightIn(min = 48.dp)) { Text(tr("Ich", "Me now")) }
            FilledTonalButton({ h.end() }, Modifier.heightIn(min = 48.dp)) { Text(tr("Beenden", "End")) }
        } } }
}

/** The way in, next to "Say something". */
@Composable
internal fun HandsFreeChip(onClick: () -> Unit) = FilledTonalButton(onClick, Modifier.heightIn(min = 48.dp)) { Icon(Icons.Default.Headphones, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Freihändig", "Hands-free")) }
