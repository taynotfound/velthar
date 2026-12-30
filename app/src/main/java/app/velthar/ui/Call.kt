package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.ai.Sfx
import app.velthar.ai.Ear
import app.velthar.ai.Speech
import app.velthar.ai.Voice
import app.velthar.data.Character
import app.velthar.data.Kind
import app.velthar.data.kindOf
import app.velthar.data.callName
import app.velthar.data.tr
import app.velthar.game.Life
import app.velthar.ui.street.Gesture
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin
import kotlinx.coroutines.delay

/*
 * A video call: they pick up wherever their day has taken them, you see their face, they talk aloud and listen again.
 * Everything said is part of the ordinary chat with them.
 */

/** Where a call reaches somebody: the room, the world it is in, and how one says it. */
internal class CallPlace(val room: Room, val world: String, val at: String, val asleep: Boolean, val home: Boolean = false)
internal fun callPlace(c: Character, now: Long = System.currentTimeMillis()): CallPlace {
    val map = Life.mapOf(c); walkAs(meetingPlace(c, now), map.id)?.let { (r, w) -> return CallPlace(r, w, c.scene, false) }
    val w = Life.at(c, now); val home = w.place.id == map.home.id
    val (room, world) = walkAs(if (home) Room.CHAMBER else roomOf(w.place.id, lookOf(w.place)), map.id) ?: (Room.CHAMBER to map.id)
    return CallPlace(room, world, if (home) tr("zu Hause", "at home") else w.place.at, w.asleep, home)
}

/** The first words when they pick up. They cost nothing: nobody has to think about "Hello?". */
internal fun pickUp(c: Character, player: String, asleep: Boolean, turn: Int): String {
    if (c.kindOf == Kind.PET) return tr("*legt den Kopf schief und schnuppert am Bild*", "*tilts its head and sniffs at the picture*")
    val you = player.ifBlank { tr("du", "you") }
    val all = if (asleep) listOf(tr("*gähnt* … $you? Weißt du, wie spät es ist?", "*yawns* … $you? Do you know what time it is?"), tr("*reibt sich die Augen* Hm? Ist was passiert?", "*rubs their eyes* Hm? Did something happen?"))
        else if (c.affection < -20) listOf(tr("*verschränkt die Arme* Was willst du?", "*crosses their arms* What do you want?"), tr("*seufzt* Du. Fass dich kurz.", "*sighs* You. Make it short."))
        else if (c.affection > 40) listOf(tr("*winkt* $you! Ich hab gerade an dich gedacht.", "*waves* $you! I was just thinking of you."), tr("*lächelt* Da bist du ja. Erzähl.", "*smiles* There you are. Tell me."), tr("*lacht* Endlich rufst du an.", "*laughs* You finally called."))
        else listOf(tr("*winkt* Hallo, $you. Was gibt es?", "*waves* Hello, $you. What's up?"), tr("*nickt* $you. Ich höre dich gut.", "*nods* $you. I can hear you well."), tr("*lächelt* Ja? Ich bin da.", "*smiles* Yes? I'm here."))
    return all[Math.floorMod(turn, all.size)].let { if (player.isBlank()) it.replace(Regex("(?<=[*…] )(du|you)(?=[!?.])")) { m -> m.value.replaceFirstChar { c -> c.uppercase() } } else it }
}
/** The last words before the picture goes dark. They cost nothing either. */
internal fun farewell(c: Character, player: String, asleep: Boolean, turn: Int): String { val you = player.ifBlank { tr("du", "you") }
    val all = if (c.kindOf == Kind.PET) listOf(tr("*stupst mit der Nase gegen das Bild*", "*nudges the picture with its nose*"))
        else if (asleep) listOf(tr("*gähnt* Schlaf gut, $you.", "*yawns* Sleep well, $you."), tr("*zieht die Decke hoch* Bis morgen.", "*pulls up the blanket* Till tomorrow."))
        else if (c.affection < -20) listOf(tr("*nickt knapp* Na dann.", "*nods curtly* Right, then."), tr("*zuckt mit den Schultern* Mach's gut.", "*shrugs* Take care."))
        else if (c.affection > 40) listOf(tr("*winkt* Pass auf dich auf, $you. Und ruf wieder an.", "*waves* Take care of yourself, $you. And call again."), tr("*lächelt* Schön, dass du angerufen hast. Bis bald.", "*smiles* I'm glad you called. See you soon."))
        else listOf(tr("*winkt* Bis bald, $you.", "*waves* See you, $you."), tr("*nickt* Mach's gut.", "*nods* Take care."))
    return all[Math.floorMod(turn, all.size)] }
/** 125 seconds: "2:05". */
internal fun clock(s: Int) = "${s / 60}:${(s % 60).toString().padStart(2, '0')}"

/** Where a call stands in the chat: above the first thing said in it. */
internal fun callAbove(chat: app.velthar.data.PrivateChat, i: Int): app.velthar.data.CallNote? = chat.calls.lastOrNull { k -> chat.messages[i].time >= k.at && (i == 0 || chat.messages[i - 1].time < k.at) }
@Composable
internal fun CallLine(k: app.velthar.data.CallNote) = Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { val cs = MaterialTheme.colorScheme
    HorizontalDivider(Modifier.weight(1f), color = cs.outlineVariant); Icon(Icons.Default.Videocam, null, Modifier.size(18.dp), tint = cs.primary)
    Text(tr("Videoanruf", "Video call") + " · " + clock(k.secs), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant); HorizontalDivider(Modifier.weight(1f), color = cs.outlineVariant) }

/** For pictures: the call is already on. */
internal var callAtOnce = false

@Composable
internal fun CallScreen(vm: AppViewModel, c: Character, first: String? = null, come: ((String) -> Unit)? = null, close: () -> Unit) {
    val place = remember(c.id) { callPlace(c) }; val name = shortName(c); val began = rememberSaveable { System.currentTimeMillis() }
    var on by rememberSaveable { mutableStateOf(callAtOnce || first != null) }; var secs by remember { mutableIntStateOf(((System.currentTimeMillis() - began) / 1000).toInt()) }
    var words by rememberSaveable { mutableStateOf<String?>(null) }; var flat by remember { mutableStateOf(false) }      // flat: this phone cannot draw them, their portrait answers
    val hello = remember(c.id) { first ?: pickUp(c, vm.playerName?.callName().orEmpty(), place.asleep, (began / 1000).toInt()) }; val h = remember(c.id) { HandsFree() }
    val msgs = vm.chatFor(c.id).messages; val busy = vm.isWaiting(c.id)
    val answer = msgs.lastOrNull { it.role == "assistant" && it.image == null }?.takeIf { it.time >= began }; val mine = msgs.lastOrNull { it.role == "user" }?.takeIf { it.time >= began }
    var bye by remember { mutableStateOf<String?>(null) }
    val told = bye ?: answer?.text ?: hello
    val hangUp = { if (on) vm.noteCall(c.id, began, ((System.currentTimeMillis() - began) / 1000).toInt()); if (on) vm.celebrate("📞", tr("Aufgelegt · ${clock(secs)}", "Call ended · ${clock(secs)}")); close() }
    BackHandler { if (words != null) words = null else hangUp() }
    val view = LocalView.current
    DisposableEffect(c.id) { vm.onCall = c.id; vm.hello = began to hello; val was = view.keepScreenOn; view.keepScreenOn = true; onDispose { vm.onCall = null; vm.hello = null; view.keepScreenOn = was; vm.stopSpeaking() } }
    LaunchedEffect(Unit) { if (!on) { repeat(2) { vm.sfx(Sfx.RECEIVE); delay(1300) }; on = true; h.tell() } else if (first != null) h.tell() }
    LaunchedEffect(on) { while (on) { secs = ((System.currentTimeMillis() - began) / 1000).toInt(); delay(1000) } }
    val say = { t: String -> if (HandsFree.bye(t)) { bye = farewell(c, vm.playerName?.callName().orEmpty(), place.asleep, secs); true } else vm.sendToCompanion(c.id, t) }
    // A goodbye is answered, and then they hang up too.
    LaunchedEffect(h.left) { if (h.left && bye == null) say("bye") }
    LaunchedEffect(bye) { bye?.let { h.end(); vm.speak(c, it); delay(2600); var t = 0; while (Speech.speaking && t++ < 40) delay(150); hangUp() } }
    Turns(vm, h, name, busy, answer?.time ?: 0L, { vm.speak(c, told) }, say)

    Box(Modifier.fillMaxSize().background(Color(0xFF0E1018)).clickable(remember { MutableInteractionSource() }, null) {}) {
        if (on && !flat) {
            val doing = if (busy) mine?.let { Gesture.inside(it.text) } else null
            val here = remember(c, told, doing) { listOf(Figure(c.id, name, NEAR, Figure.Kind.COMPANION, character = c, pet = c.kindOf == Kind.PET, does = Gesture.inside(told), talks = Voice.spokenPart(told))) }
            RoomStreet(place.room, Math.floorMod(c.id.hashCode(), 10_000), place.world, here, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, {}, {}, {}, place = place.at, call = { flat = true })
        } else { ChatBackdrop(c, night = true); if (on) PortraitFill(c, Modifier.fillMaxSize()) }
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent))))
        if (on) Column(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(horizontal = Gap.page, vertical = Gap.m)) {
            Text(name, style = MaterialTheme.typography.headlineSmall, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(clock(secs) + " · " + place.at, style = MaterialTheme.typography.bodyMedium, color = OnImageDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else Ringing(c, name, if (sideways()) Modifier.align(Alignment.TopCenter).statusBarsPadding().graphicsLayer { scaleX = 0.72f; scaleY = 0.72f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f) } else Modifier.align(Alignment.Center))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.78f)))).navigationBarsPadding().padding(start = Gap.page, end = Gap.page, top = Gap.xl, bottom = Gap.l), horizontalAlignment = Alignment.CenterHorizontally) {
            if (on) {
                mine?.takeIf { it.time >= (answer?.time ?: 0L) || busy }?.let { Text("„" + it.text + "“", Modifier.padding(bottom = Gap.xs), style = MaterialTheme.typography.bodySmall, color = OnImageDim, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                if (!busy) Text(renderEmphasis(told, OnImageDim), Modifier.clip14().background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = Gap.m, vertical = Gap.s).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyLarge, color = OnImage, textAlign = TextAlign.Center, maxLines = 7, overflow = TextOverflow.Ellipsis)
                Text(when { busy || h.at == HandsFree.At.WAIT -> tr("$name überlegt …", "$name is thinking …"); h.at == HandsFree.At.LISTEN -> tr("$name hört dir zu …", "$name is listening …"); h.at == HandsFree.At.SPEAK -> tr("$name spricht …", "$name is speaking …"); else -> tr("Tippe auf das Mikrofon und sprich.", "Tap the microphone and speak.") },
                    Modifier.padding(top = Gap.s), style = MaterialTheme.typography.labelLarge, color = OnImageDim)
            }
            // What was only said can be done: hang up and go there. The first line is written, nothing is sent.
            val warm = on && !busy && bye == null && words == null && remember(msgs, vm.profile) { app.velthar.game.OverCall.warm(msgs, app.velthar.game.Grown.cast(vm.profile, listOf(c), msgs), c, began) }
            if (warm) androidx.compose.foundation.lazy.LazyRow(Modifier.padding(top = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { items(app.velthar.game.OverCall.lines(msgs, began).size) { i -> val l = app.velthar.game.OverCall.lines(msgs, began).getOrNull(i) ?: return@items
                Surface({ h.end(); Speech.stop(); if (say(l.says)) h.wrote(answer?.time ?: 0L) }, shape = CircleShape, color = Color.Black.copy(alpha = 0.55f), contentColor = OnImage, border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))) {
                    Box(Modifier.heightIn(min = 48.dp).padding(horizontal = Gap.l), Alignment.Center) { Text(l.title, style = MaterialTheme.typography.labelLarge) } } } }
            if (warm && come != null)
                FilledTonalButton({ hangUp(); come(app.velthar.game.OverCall.coming()) }, modifier = Modifier.padding(top = Gap.m).heightIn(min = 48.dp), shapes = ButtonDefaults.shapes()) { Text(tr("🌙 Auflegen und hingehen", "🌙 Hang up and go there")) }
            Row(Modifier.padding(top = Gap.l), horizontalArrangement = Arrangement.spacedBy(Gap.xl), verticalAlignment = Alignment.CenterVertically) {
                if (on) { CallButton(Icons.Default.Keyboard, tr("Schreiben", "Type"), Color.White.copy(alpha = 0.18f), OnImage, !busy) { h.end(); Speech.stop(); words = "" }
                    val hearing = h.at == HandsFree.At.LISTEN && Ear.open
                    Box(Modifier.loud()) { CallButton(if (hearing) Icons.Default.Check else Icons.Default.Mic, if (hearing) tr("Fertig gesprochen", "I have finished") else if (h.at == HandsFree.At.SPEAK) tr("Unterbrechen und sprechen", "Interrupt and speak") else tr("Sprechen", "Speak"), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, !busy, 76) { if (hearing) Ear.finish() else { Speech.stop(); h.listen() } } } }
                CallButton(Icons.Default.CallEnd, tr("Auflegen", "Hang up"), Color(0xFFD5383A), Color.White) { hangUp() }
            }
        }
        words?.let { SpeakBar(it, { w -> words = w }, emptyList(), "", {}, !busy, Modifier.align(Alignment.BottomCenter)) { t -> if (say(t)) { words = null; if (bye == null) h.wrote(answer?.time ?: 0L) } } }
    }
}
private fun Modifier.clip14() = graphicsLayer { shape = RoundedCornerShape(14.dp); clip = true }

@Composable
private fun CallButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color, on: Color, enabled: Boolean = true, size: Int = 60, onClick: () -> Unit) =
    FilledIconButton(onClick, Modifier.size(size.dp), enabled, CircleShape, IconButtonDefaults.filledIconButtonColors(containerColor = color, contentColor = on, disabledContainerColor = color.copy(alpha = 0.3f), disabledContentColor = on.copy(alpha = 0.5f))) { Icon(icon, label, Modifier.size((size * 0.44f).dp)) }

/** Their picture, and rings going out from it. */
@Composable
private fun Ringing(c: Character, name: String, modifier: Modifier, what: String = tr("Es klingelt …", "Ringing …")) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    val t by rememberInfiniteTransition(label = "ring").animateFloat(0f, 1f, infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "ring")
    Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
        repeat(3) { i -> Box(Modifier.size(140.dp).graphicsLayer { val k = (t + i / 3f) % 1f; scaleX = 1f + k * 0.85f; scaleY = scaleX; alpha = (1f - k) * 0.7f }.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)) }
        CharacterAvatar(c, 140.dp) }
    Text(name, style = MaterialTheme.typography.headlineMedium, color = OnImage); Text(what, Modifier.padding(top = Gap.xs), style = MaterialTheme.typography.bodyLarge, color = OnImageDim)
}

/** Whoever wakes you calls: their picture, what they have to say, and three ways to react. The alarm rings on until you do. */
@Composable
internal fun WakeCall(vm: AppViewModel) { val w = vm.waking ?: return; val c = w.who
    BackHandler { vm.snooze() }
    val view = LocalView.current; DisposableEffect(w) { val was = view.keepScreenOn; view.keepScreenOn = true; onDispose { view.keepScreenOn = was } }
    Box(Modifier.fillMaxSize().background(Color(0xFF0E1018)).clickable(remember { MutableInteractionSource() }, null) {}) {
        ChatBackdrop(c, night = true)
        // Sideways the clock stands on the left and whoever calls on the right.
        val side = sideways()
        Column((if (side) Modifier.align(Alignment.TopStart).fillMaxWidth(0.5f) else Modifier.align(Alignment.TopCenter)).statusBarsPadding().padding(top = if (side) 64.dp else Gap.page), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(rememberNow().let { java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(java.util.Date(it)) }, style = MaterialTheme.typography.displayLarge, color = OnImage)
            Text(if (w.trial) tr("Probe, es klingelt noch nicht", "Just a try, nothing rings yet") else if (w.snoozed > 0) tr("Dein Wecker, zum ${w.snoozed + 1}. Mal", "Your alarm, call no. ${w.snoozed + 1}") else tr("Dein Wecker", "Your alarm"), style = MaterialTheme.typography.titleMedium, color = OnImageDim)
            if (w.alarm.reason.isNotBlank()) Text(w.alarm.reason, Modifier.padding(horizontal = Gap.l, vertical = Gap.s), style = MaterialTheme.typography.titleLarge, color = OnImage, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        Ringing(c, shortName(c), if (side) Modifier.align(Alignment.TopEnd).fillMaxWidth(0.5f).statusBarsPadding().graphicsLayer { scaleX = 0.66f; scaleY = 0.66f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f) } else Modifier.align(Alignment.Center), tr("ruft an, um dich zu wecken", "is calling to wake you"))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(Gap.page), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(app.velthar.notify.Alarms.plain(w.line), (if (side) Modifier.fillMaxWidth(0.5f) else Modifier.fillMaxWidth()).padding(bottom = Gap.l), style = MaterialTheme.typography.titleMedium, color = OnImage, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 4)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Labelled(tr("Aus", "Stop")) { CallButton(Icons.Default.AlarmOff, tr("Wecker aus", "Stop the alarm"), Color(0xFFD5383A), Color.White, size = 68) { vm.wakeOff() } }
                Labelled(tr("Schlummern", "Snooze")) { CallButton(Icons.Default.Snooze, tr("Schlummern", "Snooze"), Color.White.copy(alpha = 0.2f), OnImage, size = 68) { vm.snooze() } }
                Labelled(tr("Rangehen", "Answer")) { CallButton(Icons.Default.Videocam, tr("Rangehen", "Answer"), Color(0xFF2E9E57), Color.White, size = 68) { vm.answerWake() } }
            } }
    } }
@Composable
private fun Labelled(label: String, button: @Composable () -> Unit) = Column(horizontalAlignment = Alignment.CenterHorizontally) { button(); Text(label, Modifier.padding(top = Gap.s), style = MaterialTheme.typography.labelLarge, color = OnImage) }
