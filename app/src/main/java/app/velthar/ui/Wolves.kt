package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*
import app.velthar.game.*
import app.velthar.game.Werewolf.ME
import app.velthar.game.Werewolf.living
import app.velthar.game.Werewolf.me
import app.velthar.game.Werewolf.seat
import app.velthar.ui.street.Climate
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin
import app.velthar.ui.street.Street
import kotlinx.coroutines.delay

/** For pictures: how many have already come. */
internal var allThere = false

/** A round of Werewolf with your companions (game/Werewolf.kt): ask around, meet, sleep, argue, point fingers. */
@Composable
fun WolfScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) {
    val g = vm.wolf
    if (g == null) AskAround(vm, with, back) else WolfRound(vm, g, back, go)
}

/** Whom do you ask, and where do you meet? */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskAround(vm: AppViewModel, with: List<String>, back: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val folk = remember(vm.profile.characters) { vm.wolfFolk().sortedByDescending { it.affection } }
    var place by rememberSaveable { mutableStateOf("CAMP") }; val most = Werewolf.MOST - 1; var asked by rememberSaveable { mutableStateOf(with.filter { id -> folk.any { it.id == id } }.ifEmpty { folk.map { it.id } }.take(most)) }
    Scaffolded(tr("Werwolf", "Werewolf"), back, bottom = {
        Button({ vm.askForWolf(place, asked) }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp)) { Text(if (asked.isEmpty()) tr("Mit Fremden spielen", "Play with strangers") else tr("Herumfragen", "Ask around")) }
    }) { pad -> Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Text(tr("Einer von euch ist kein Mensch. Nachts verschwindet jemand, am Tag redet ihr, und am Ende zeigen alle auf jemanden. Frag, wer Lust hat; wer mag, kommt zum Treffpunkt.", "One of you is not human. By night somebody vanishes, by day you talk, and in the end everybody points at someone. Ask who's up for it; whoever is comes to the meeting place."), style = type.bodyLarge)
        if (vm.profile.wolfPlayed > 0) Text(tr("Bisher ${vm.profile.wolfPlayed} gespielt, ${vm.profile.wolfWon} gewonnen.", "Played ${vm.profile.wolfPlayed}, won ${vm.profile.wolfWon} so far."), style = type.labelLarge, color = cs.primary)
        Text(tr("Wo trefft ihr euch?", "Where do you meet?"), style = type.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Werewolf.PLACES.forEach { p -> FilterChip(p.id == place, { place = p.id }, { Text(p.name) }, leadingIcon = { Text(shown(p.emoji)) }) } }
        Text(tr("Wen fragst du?", "Whom do you ask?"), style = type.titleMedium)
        PickFolk(folk, asked, most) { asked = it }
        Text(tr("Ihr braucht mindestens ${Werewolf.LEAST} Leute. Fehlen welche, setzen sich Reisende dazu. Alle zusammen einzuladen kostet eine einzige Nachricht, danach jeder Satz von dir eine. Nächte und Abstimmungen sind frei.", "You need at least ${Werewolf.LEAST} people. If some are missing, travellers join in. Inviting everybody together costs a single message, then each line of yours costs one. Nights and votes are free."), Modifier.padding(bottom = Gap.l), style = type.bodySmall, color = cs.onSurfaceVariant)
    } }
}

/** Your companions as a list to tick, at most [most]. */
@Composable
internal fun PickFolk(folk: List<Character>, asked: List<String>, most: Int, change: (List<String>) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
        folk.forEach { c -> val on = c.id in asked
            Surface(selected = on, onClick = { change(if (on) asked - c.id else if (asked.size < most) asked + c.id else asked) }, shape = RoundedCornerShape(18.dp), color = if (on) cs.secondaryContainer else cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Row(Modifier.padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) { CharacterAvatar(c, 40.dp); Spacer(Modifier.width(Gap.m)); val w = remember(c.id) { Life.at(c) }
                    Column(Modifier.weight(1f)) { Text(shortName(c), style = type.titleMedium); Text(if (w.asleep) tr("schläft gerade", "is asleep") else w.doing, style = type.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    if (on) Icon(Icons.Default.CheckCircle, null, tint = cs.primary) } } }
}

@Composable
private fun WolfRound(vm: AppViewModel, g: WolfGame, back: () -> Unit, go: (Screen) -> Unit) {
    val cs = MaterialTheme.colorScheme; var quit by remember { mutableStateOf(false) }; var target by remember(g.phase, g.day, g.hunt) { mutableStateOf<String?>(null) }; val busy = vm.wolfBusy
    BackHandler { back() }
    if (quit) SureDialog(tr("Runde abbrechen?", "Leave the round?"), tr("Das Spiel ist dann vorbei.", "The game will be over."), tr("Abbrechen", "Leave"), { quit = false }) { vm.quitWolf(); back() }
    // They come one after the other.
    val yes = g.seats.filter { it.yes }; var come by remember(g.seed) { mutableIntStateOf(if (allThere || g.phase != WolfPhase.GATHER) 99 else 1) }
    LaunchedEffect(g.seed, busy) { if (!busy) while (come < yes.size) { delay(900); come++; vm.sfx(app.velthar.ai.Sfx.CHOICE) } }
    val here = if (g.phase == WolfPhase.GATHER) yes.take(come) else g.living
    val night = g.phase == WolfPhase.NIGHT; val hour by animateFloatAsState(when (g.phase) { WolfPhase.NIGHT, WolfPhase.ROLE -> 1f; WolfPhase.DAY -> 0.12f; WolfPhase.GATHER -> 0.75f; else -> 0.55f }, tween(2500), label = "hour")
    val may = pickable(g); val last = g.log.takeLastWhile { it.who != ME }.filter { it.who.isNotEmpty() && it.day == g.day }
    // One bubble at a time: whoever has just come, then by day one voice after the other.
    var voice by remember(g.phase, last.size) { mutableIntStateOf(0) }; LaunchedEffect(g.phase, last.size) { if (!allThere && g.phase == WolfPhase.DAY && last.size > 1) while (true) { delay(4200); voice = (voice + 1) % last.size } }
    val talking = if (g.phase == WolfPhase.GATHER) here.lastOrNull()?.takeIf { it.id != ME && !busy }?.id else last.getOrNull(voice)?.who
    Column(Modifier.fillMaxSize().background(cs.surface)) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            val ring = g.seats.filter { it.id != ME && (g.phase != WolfPhase.GATHER || it.yes) }.map { it.id }; val count = g.votes.values.groupingBy { it }.eachCount()
            val figures = remember(here, last, talking, g.phase, target, g.votes, vm.profile.characters) { here.mapNotNull { s -> val c = vm.wolfFace(s.id); if (s.id == ME) Figure(ME, s.name, "", Figure.Kind.ME, character = c) else c?.let { val said = if (s.id != talking) null else if (g.phase == WolfPhase.DAY) last.lastOrNull { it.who == s.id }?.text else if (g.phase == WolfPhase.GATHER) s.line else null
                Figure(s.id, s.name, "${Street.RING}${ring.indexOf(s.id)}/${ring.size}/${if (g.place == "PLAZA") 4.4f else 2.9f}", Figure.Kind.COMPANION, character = it, does = said?.let(app.velthar.ui.street.Gesture::inside), says = said?.let(app.velthar.ai.Voice::spokenPart)?.takeIf { t -> t.isNotBlank() }?.let { t -> if (t.length > 70) t.take(68).substringBeforeLast(' ') + " …" else t }, badge = if (target == s.id) "👉" else count[s.id]?.takeIf { g.phase == WolfPhase.VERDICT }?.let { n -> "👉$n" }) } } }
            if (vm.streetView) RoomStreet(Room.valueOf(g.place), Math.floorMod(g.seed.toInt(), 10_000), "velthar", figures, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, {}, {}, { f -> if (f.id in may) target = f.id }, playing = true, place = Werewolf.place(g.place).name, hour = hour, sky = Climate.CLEAR, at = androidx.compose.ui.geometry.Offset(0f, if (g.place == "PLAZA") 2.2f else 0.6f))
            else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(if (night) listOf(Color(0xFF0B1030), Color(0xFF1C1836)) else listOf(Color(0xFF3B2A4A), Color(0xFF8A5030)))), contentAlignment = Alignment.Center) { Text(if (night) "🌕" else "🔥", fontSize = 96.sp) }
            // Night lies over everything.
            val dark by animateFloatAsState(if (night) 0.42f else 0f, tween(1800), label = "dark"); if (dark > 0f) Box(Modifier.fillMaxSize().background(Color(0xFF050818).copy(alpha = dark)))
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))).statusBarsPadding().padding(start = Gap.xs, end = Gap.xs, top = Gap.xs, bottom = Gap.l), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück, das Spiel wartet", "Back, the game waits"), tint = OnImage) }
                Column(Modifier.weight(1f)) { Text(heading(g), style = MaterialTheme.typography.titleLarge, color = OnImage)
                    Text(if (g.phase == WolfPhase.GATHER || g.phase == WolfPhase.ROLE) Werewolf.place(g.place).name else (if (g.me.alive) tr("Du bist ", "You are ") + g.me.role.emoji + " " + g.me.role.title else tr("Du bist draußen und siehst zu", "You are out and watching")), style = MaterialTheme.typography.bodyMedium, color = OnImageDim) }
                IconButton({ quit = true }) { Icon(Icons.Default.Close, tr("Runde abbrechen", "Leave the round"), tint = OnImage) } }
        }
        Surface(Modifier.fillMaxWidth(), color = cs.surfaceContainerLow) { Column(Modifier.imePadding().navigationBarsPadding().padding(vertical = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            if (g.phase != WolfPhase.GATHER && g.phase != WolfPhase.ROLE) Seats(vm, g, may, target) { target = if (target == it) null else it }
            when (g.phase) { WolfPhase.GATHER -> Gathering(vm, g, come >= yes.size && !busy, busy); WolfPhase.ROLE -> Card(vm, g); WolfPhase.NIGHT -> Night(vm, g, target)
                WolfPhase.DAY -> if (g.hunt) Hunt(vm, target, g) else Day(vm, g, target, busy); WolfPhase.VERDICT -> if (g.hunt) Hunt(vm, target, g) else Verdict(vm, g); WolfPhase.OVER -> Over(vm, g, back, go) }
        } }
    }
}

private fun heading(g: WolfGame) = when (g.phase) { WolfPhase.GATHER -> tr("Wer kommt?", "Who's coming?"); WolfPhase.ROLE -> tr("Deine Karte", "Your card"); WolfPhase.NIGHT -> tr("Nacht ${g.day}", "Night ${g.day}"); WolfPhase.DAY -> tr("Tag ${g.day - 1}", "Day ${g.day - 1}"); WolfPhase.VERDICT -> tr("Die Abstimmung", "The vote"); WolfPhase.OVER -> if (Werewolf.won(g)) tr("Gewonnen!", "You won!") else tr("Verloren", "Lost") }
/** Whom a finger, a look or a potion can be meant for right now. */
private fun pickable(g: WolfGame): Set<String> { val others = g.living.filter { it.id != ME }; return when { g.hunt -> others; !g.me.alive -> emptyList(); g.phase == WolfPhase.DAY -> others; g.phase != WolfPhase.NIGHT -> emptyList(); g.me.role == WolfRole.WOLF -> others.filter { it.role != WolfRole.WOLF }
    g.me.role == WolfRole.SEER -> if (g.saw == null) others.filter { it.id !in g.known } else emptyList(); g.me.role == WolfRole.WITCH && g.poison -> others; else -> emptyList() }.map { it.id }.toSet() }
/** Do you know what they are? Your pack, whom you saw as the seer, whoever is out; and once you are out yourself, or at the end, everything. */
internal fun shows(g: WolfGame, s: WolfSeat): Boolean = s.id == ME || !s.alive || !g.me.alive && !g.hunt || g.phase == WolfPhase.OVER || g.me.role == WolfRole.WOLF && s.role == WolfRole.WOLF

@Composable
private fun Seats(vm: AppViewModel, g: WolfGame, may: Set<String>, target: String?, pick: (String) -> Unit) { val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(2.dp)) { g.seats.forEach { s -> val on = s.id == target; val can = s.id in may
        val seen = if (g.me.role == WolfRole.SEER) (g.known + (g.saw?.let { mapOf(it to (g.seat(it)?.role == WolfRole.WOLF)) } ?: emptyMap()))[s.id] else null; val sign = if (shows(g, s)) s.role.emoji else if (seen == true) "🐺" else if (seen == false) "✓" else null
        Column(Modifier.width(68.dp).clip(RoundedCornerShape(14.dp)).background(if (on) cs.primaryContainer else Color.Transparent).then(if (can) Modifier.clickable { pick(s.id) } else Modifier).semantics { selected = on; contentDescription = s.name + (if (!s.alive) tr(", ausgeschieden", ", out") else "") + (if (shows(g, s)) ", " + s.role.title else "") }.padding(vertical = 6.dp).alpha(if (s.alive) 1f else 0.45f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box { val ring = Modifier.border(if (on) 3.dp else 1.dp, if (on) cs.primary else if (can) cs.outline else Color.Transparent, CircleShape).padding(3.dp); Box(ring) { vm.wolfFace(s.id)?.let { CharacterAvatar(it, 46.dp) } ?: Avatar(s.id, "", s.name, 46.dp) }
                if (sign != null) Text(shown(sign), Modifier.align(Alignment.BottomEnd).background(cs.surfaceContainerHighest, CircleShape).padding(3.dp), fontSize = 13.sp) }
            Text(if (s.id == ME) tr("Du", "You") else s.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) } } } }

@Composable
private fun Say(vm: AppViewModel, g: WolfGame, m: WolfSay) { val cs = MaterialTheme.colorScheme; val s = g.seat(m.who)
    if (s == null) Text(m.text, Modifier.fillMaxWidth().padding(vertical = 2.dp), style = StoryText.copy(fontSize = 15.sp, lineHeight = 21.sp), color = cs.primary, textAlign = TextAlign.Center)
    else Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = tr("Vorlesen", "Read aloud")) { vm.speak(vm.wolfFace(s.id), m.text) }.padding(vertical = 3.dp)) { vm.wolfFace(s.id)?.let { CharacterAvatar(it, 28.dp) } ?: Avatar(s.id, "", s.name, 28.dp); Spacer(Modifier.width(Gap.s))
        Column { Text(if (s.id == ME) tr("Du", "You") else s.name, style = MaterialTheme.typography.labelMedium, color = cs.tertiary); Text(renderEmphasis(m.text, cs.onSurfaceVariant), style = MaterialTheme.typography.bodyMedium) } } }

@Composable
private fun Big(text: String, enabled: Boolean = true, click: () -> Unit) = Button(click, Modifier.fillMaxWidth().padding(horizontal = Gap.page).heightIn(min = 54.dp), enabled = enabled, colors = tellingButton()) { Text(text) }
@Composable
private fun Told(text: String) = Text(text, Modifier.fillMaxWidth().padding(horizontal = Gap.page), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)

@Composable
private fun Gathering(vm: AppViewModel, g: WolfGame, ready: Boolean, busy: Boolean) { val cs = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.s)) { items(g.seats.filter { it.id != ME }) { s ->
        Row(verticalAlignment = Alignment.CenterVertically) { vm.wolfFace(s.id)?.let { CharacterAvatar(it, 38.dp) }; Spacer(Modifier.width(Gap.m)); Column(Modifier.weight(1f)) { Text(s.name, style = MaterialTheme.typography.titleSmall); if (busy && !s.id.startsWith("guest:")) Text("…", color = cs.onSurfaceVariant) else Text(renderEmphasis(s.line, cs.onSurfaceVariant), style = MaterialTheme.typography.bodyMedium) }
            if (!busy || s.id.startsWith("guest:")) Icon(if (s.yes) Icons.Default.CheckCircle else Icons.Default.Cancel, if (s.yes) tr("kommt", "is coming") else tr("kommt nicht", "is not coming"), tint = if (s.yes) cs.primary else cs.outline) } } }
    Big(if (ready) tr("Karten austeilen", "Deal the cards") else tr("Sie kommen …", "They're coming …"), ready) { vm.dealWolf() } }

/** Your card, face down until you turn it. */
@Composable
private fun Card(vm: AppViewModel, g: WolfGame) { val cs = MaterialTheme.colorScheme; var up by rememberSaveable(g.seed) { mutableStateOf(allThere) }; val r = g.me.role
    AnimatedContent(up, label = "card") { open -> Surface(onClick = { up = true }, modifier = Modifier.fillMaxWidth().padding(horizontal = Gap.xl), shape = RoundedCornerShape(24.dp), color = if (open) cs.surfaceContainerHighest else Color(0xFF3A2440), border = BorderStroke(2.dp, cs.primary)) {
        Column(Modifier.padding(Gap.l), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            if (!open) { Text("🌕", fontSize = 56.sp); Text(tr("Tippe, um sie umzudrehen", "Tap to turn it over"), style = MaterialTheme.typography.titleMedium, color = OnImage) }
            else { Text(shown(r.emoji), fontSize = 56.sp); Text(r.title, style = MaterialTheme.typography.headlineSmall, color = cs.primary); Text(r.does, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                if (r == WolfRole.WOLF) g.seats.filter { it.role == WolfRole.WOLF && it.id != ME }.takeIf { it.isNotEmpty() }?.let { p -> Text(tr("Mit dir im Rudel: ", "In your pack: ") + p.joinToString { it.name }, style = MaterialTheme.typography.titleSmall) } } } } }
    Text(tr("${g.seats.size} in der Runde, ${Werewolf.wolves(g.seats.size)} ${if (Werewolf.wolves(g.seats.size) == 1) "Werwolf" else "Werwölfe"}.", "${g.seats.size} in the round, ${Werewolf.wolves(g.seats.size)} ${if (Werewolf.wolves(g.seats.size) == 1) "werewolf" else "werewolves"}."), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
    Big(tr("Die Nacht beginnt", "Night falls"), up) { vm.wolfNight() } }

@Composable
private fun Night(vm: AppViewModel, g: WolfGame, target: String?) { val name = target?.let { g.seat(it)?.name }; val role = g.me.role
    when { !g.me.alive || role == WolfRole.VILLAGER || role == WolfRole.HUNTER -> { Told(if (g.me.alive) tr("Du schläfst. Irgendwo knackt ein Ast.", "You sleep. Somewhere a twig snaps.") else tr("Du siehst alles und darfst nichts sagen.", "You see everything and may say nothing.")); Big(tr("Bis zum Morgen", "Until morning")) { vm.wolfDawn() } }
        role == WolfRole.WOLF -> { Told(tr("Dein Magen knurrt. Wen holst du?", "Your stomach growls. Whom do you take?")); Big(if (name == null) tr("Tippe jemanden an", "Tap somebody") else tr("$name holen", "Take $name"), name != null) { vm.wolfDawn(target) } }
        role == WolfRole.SEER -> { val seen = g.saw?.let { g.seat(it) }; if (seen == null) { val nobody = g.living.none { it.id != ME && it.id !in g.known }; Told(tr("Wen willst du durchschauen?", "Whom will you see through?")); Big(if (nobody) tr("Bis zum Morgen", "Until morning") else if (name == null) tr("Tippe jemanden an", "Tap somebody") else tr("$name ansehen", "Look at $name"), nobody || name != null) { if (nobody) vm.wolfDawn() else vm.wolfLook(target!!) } }
            else { Told(if (seen.role == WolfRole.WOLF) tr("🐺 ${seen.name} ist ein Werwolf!", "🐺 ${seen.name} is a werewolf!") else tr("${seen.name} ist kein Werwolf.", "${seen.name} is no werewolf.")); Big(tr("Bis zum Morgen", "Until morning")) { vm.wolfDawn() } } }
        else -> { val hit = g.victim?.let { g.seat(it) }; Told(if (hit != null && g.heal) (if (hit.id == ME) tr("Die Wölfe stehen vor deiner Tür. Trinkst du deinen Heiltrank?", "The wolves are at your door. Do you drink your healing potion?") else tr("Die Wölfe holen ${hit.name}. Hilfst du?", "The wolves are taking ${hit.name}. Will you help?")) else tr("Es ist still. Zu still.", "It is quiet. Too quiet."))
            if (hit != null && g.heal) Big(if (hit.id == ME) tr("🧪 Heiltrank trinken", "🧪 Drink the potion") else tr("🧪 ${hit.name} retten", "🧪 Save ${hit.name}")) { vm.wolfDawn(save = true) }
            Row(Modifier.fillMaxWidth().padding(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                if (g.poison) OutlinedButton({ vm.wolfDawn(poison = target) }, Modifier.weight(1f).heightIn(min = 52.dp), enabled = name != null) { Text(if (name == null) tr("Gift: tippe jemanden an", "Poison: tap somebody") else tr("$name vergiften", "Poison $name"), textAlign = TextAlign.Center) }
                FilledTonalButton({ vm.wolfDawn() }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Nichts tun", "Do nothing")) } } } } }

@Composable
private fun Day(vm: AppViewModel, g: WolfGame, target: String?, busy: Boolean) { val cs = MaterialTheme.colorScheme; val today = g.log.filter { it.day == g.day }; val list = rememberLazyListState(); LaunchedEffect(today.size, busy) { if (today.isNotEmpty()) list.animateScrollToItem(today.lastIndex + if (busy) 1 else 0) }
    var words by rememberSaveable(g.day) { mutableStateOf("") }; val left = Werewolf.WORDS - g.talks; val name = target?.let { g.seat(it)?.name }
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 230.dp).padding(horizontal = Gap.page), state = list) { items(today) { Say(vm, g, it) }; if (busy) item { Text(tr("Alle reden durcheinander …", "Everybody talks at once …"), Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant) } }
    if (g.me.alive) { if (left > 0) Row(Modifier.fillMaxWidth().padding(horizontal = Gap.m), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(words, { words = it.take(400) }, Modifier.weight(1f), maxLines = 3, shape = MaterialTheme.shapes.extraLarge, placeholder = { Text(if (name != null) tr("Sag etwas zu $name …", "Say something about $name …") else tr("Verteidige dich, klag an, bluffe …", "Defend yourself, accuse, bluff …")) }, trailingIcon = { VoiceInputButton { words = (words.trimEnd() + " " + it).trim() } })
            Spacer(Modifier.width(Gap.s)); FilledIconButton({ val t = if (name != null && !words.contains(name, true)) "$name, $words" else words; if (vm.wolfSay(t)) words = "" }, Modifier.size(52.dp), enabled = words.isNotBlank() && !busy) { Icon(Icons.AutoMirrored.Filled.Send, tr("Senden", "Send")) } }
        Text(if (left > 0) tr("Du kannst heute noch $left-mal etwas sagen.", "You can speak $left more ${if (left == 1) "time" else "times"} today.") else tr("Es dämmert. Zeit, auf jemanden zu zeigen.", "Dusk is falling. Time to point at somebody."), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        Big(if (name == null) tr("Abstimmen: tippe jemanden an", "Vote: tap somebody") else tr("Auf $name zeigen", "Point at $name"), name != null && !busy) { vm.wolfVote(target) } }
    else Big(tr("Zur Abstimmung", "On to the vote"), !busy) { vm.wolfVote(null) } }

@Composable
private fun Hunt(vm: AppViewModel, target: String?, g: WolfGame) { val name = target?.let { g.seat(it)?.name }; Told(tr("Du musst gehen, aber dein Bogen ist gespannt. Wen nimmst du mit?", "You have to go, but your bow is drawn. Whom do you take along?")); Big(if (name == null) tr("Tippe jemanden an", "Tap somebody") else tr("🏹 $name", "🏹 $name"), name != null) { vm.wolfShoot(target!!) } }

/** Who pointed at whom. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Fingers(g: WolfGame) { val cs = MaterialTheme.colorScheme; fun n(id: String) = if (id == ME) tr("Du", "You") else g.seat(id)?.name.orEmpty()
    g.votes.entries.groupBy({ it.value }, { it.key }).entries.sortedByDescending { it.value.size }.forEach { (t, by) -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${by.size}", Modifier.width(28.dp), style = MaterialTheme.typography.titleLarge, color = cs.primary); Text(n(t), Modifier.width(92.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("👈 " + by.joinToString { n(it) }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) } } }

@Composable
private fun Verdict(vm: AppViewModel, g: WolfGame) { Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(horizontal = Gap.page)) { Fingers(g); g.log.takeLastWhile { it.who.isEmpty() }.forEach { Say(vm, g, it) } }
    Big(tr("Die Nacht beginnt", "Night falls")) { vm.wolfNight() } }

@Composable
private fun Over(vm: AppViewModel, g: WolfGame, back: () -> Unit, go: (Screen) -> Unit) { val folk = g.seats.map { it.id }.filter { id -> id != ME && vm.character(id) != null }.take(4)
    Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(horizontal = Gap.page)) { g.log.takeLast(3).forEach { Say(vm, g, it) }; g.seats.groupBy { it.role }.entries.sortedByDescending { it.key == WolfRole.WOLF }.forEach { (r, who) -> Row(Modifier.padding(vertical = 3.dp)) { Text(shown(r.emoji), Modifier.width(32.dp)); Text(r.title + ": ", style = MaterialTheme.typography.titleSmall); Text(who.joinToString { if (it.id == ME) tr("Du", "You") else it.name }, style = MaterialTheme.typography.bodyMedium) } } }
    Big(tr("Noch eine Runde", "Another round")) { vm.quitWolf() }
    Row(Modifier.fillMaxWidth().padding(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
        if (folk.size >= 2) OutlinedButton({ val told = Werewolf.memory(g); vm.quitWolf(); back(); go(Screen.Group(vm.afterWolf(folk, told))) }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Am Feuer weiterreden", "Talk by the fire")) }
        TextButton({ vm.quitWolf(); back() }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Gute Nacht", "Good night")) } } }
