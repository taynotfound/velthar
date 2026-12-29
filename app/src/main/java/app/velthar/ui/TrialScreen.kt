package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Charges
import app.velthar.game.Trials
import app.velthar.game.Trials.ME
import app.velthar.ui.street.Climate
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin
import app.velthar.ui.street.Street
import app.velthar.ui.street.near3d
import kotlinx.coroutines.delay

/** In court (game/Trials.kt): the list of charges, the courtroom, and the verdict. */
@Composable
fun TrialScreen(vm: AppViewModel, with: List<String>, back: () -> Unit) { var pick by rememberSaveable { mutableStateOf<String?>(null) }; val g = vm.profile.trial
    if (g != null) { if (g.won != null) Sentence(vm, g, back) else Hearing(vm, g, back) } else pick?.let { c -> TakeSides(vm, c, with) { pick = null } } ?: Docket(vm, back) { pick = it } }

/** Where everybody has their place in the courtroom (RoomTown.court). */
internal fun courtSeat(g: TrialGame, id: String): String = Street.SEAT + when (id) { g.judge -> "0/-5.05/0"; g.other -> "3.25/-1.5/-1.3"; g.accused -> "2.75/-3.9/-0.6"; g.jury.getOrNull(0) -> "-2.4/-4.58/0.7"; g.jury.getOrNull(1) -> "-3.17/-3.9/0.7"; g.jury.getOrNull(2) -> "-3.97/-3.22/0.7"; else -> "1/-2.9/0.15" }

@Composable
private fun CourtPicture(modifier: Modifier) = ScenePainting(remember { View(Room.COURT, 0.35f, app.velthar.ui.Weather.CLEAR, "velthar", visualSeed("court")) }, modifier)

@Composable
private fun Docket(vm: AppViewModel, back: () -> Unit, pick: (String) -> Unit) = Scaffolded(tr("Vor Gericht", "In court"), back) { pad -> val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val done = vm.profile.trialsDone
    Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        CourtPicture(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(24.dp)))
        Text(tr("Heute wird verhandelt. Du redest, wie du willst, und musst drei Geschworene überzeugen. Jeder von ihnen fällt auf etwas anderes herein.", "The court is in session. You talk any way you like and have to convince three jurors. Each of them falls for something different."), style = type.bodyLarge, color = cs.onSurfaceVariant)
        Surface(onClick = { pick(Charges.OWN) }, shape = RoundedCornerShape(22.dp), color = cs.primaryContainer, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Edit, null, tint = cs.onPrimaryContainer); Column(Modifier.padding(start = Gap.m)) { Text(tr("Eigene Anklage", "A charge of your own"), style = type.titleLarge, color = cs.onPrimaryContainer); Text(tr("Schreib selbst, was jemand angestellt haben soll.", "Write down yourself what somebody is supposed to have done."), style = type.bodyMedium, color = cs.onPrimaryContainer) } } }
        Charges.ALL.forEach { c -> val won = done.count { it.charge == c.id && it.won }; Surface(onClick = { pick(c.id) }, shape = RoundedCornerShape(22.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) { Text(shown(c.emoji), fontSize = 40.sp)
            Column(Modifier.padding(start = Gap.m)) { Text(c.title, style = type.titleLarge); Text(c.hook.replace("{A}", tr("Jemand", "Somebody")), style = type.bodyMedium, color = cs.onSurfaceVariant); if (won > 0) Text(tr("$won-mal gewonnen", if (won == 1) "won once" else "won $won times"), Modifier.padding(top = 2.dp), style = type.labelLarge, color = cs.primary) } } } }
        Spacer(Modifier.height(Gap.l)) } }

/** Who is accused, and which side you take. */
@Composable
private fun TakeSides(vm: AppViewModel, id: String, with: List<String>, back: () -> Unit) { val type = MaterialTheme.typography; val cs = MaterialTheme.colorScheme; val c = Charges.of(id); BackHandler { back() }
    val folk = remember(vm.profile.characters) { vm.wolfFolk().sortedByDescending { it.affection } }; var who by rememberSaveable { mutableStateOf(with.firstOrNull { w -> folk.any { it.id == w } } ?: folk.firstOrNull()?.id ?: ME) }; var defend by rememberSaveable { mutableStateOf(true) }; var own by rememberDraft(vm, Trials.KEY + "own")
    val name = if (who == ME) vm.myName.callName() else folk.firstOrNull { it.id == who }?.let(::shortName) ?: "?"
    Scaffolded(c?.title ?: tr("Eigene Anklage", "A charge of your own"), back, bottom = { Button({ if (vm.openTrial(id, own, who, defend)) own = "" }, Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp), enabled = c != null || own.trim().length >= 8) { Text(tr("Die Sitzung ist eröffnet", "Open the hearing")) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            if (c != null) { Text(shown(c.emoji), Modifier.fillMaxWidth(), fontSize = 64.sp, textAlign = TextAlign.Center); Text(c.hook.replace("{A}", name), style = StoryText) }
            else OutlinedTextField(own, { own = it.take(Trials.OWN_LONGEST) }, Modifier.fillMaxWidth(), label = { Text(tr("Was ist passiert?", "What happened?")) }, placeholder = { Text(tr("$name soll meine Socken versteckt haben, immer nur die linken.", "$name is said to have hidden my socks, only ever the left ones.")) }, minLines = 3, shape = RoundedCornerShape(20.dp), trailingIcon = { VoiceInputButton { x -> own = (own.trimEnd() + " " + x).trim().take(Trials.OWN_LONGEST) } })
            Text(tr("Wer sitzt auf der Anklagebank?", "Who is in the dock?"), Modifier.padding(top = Gap.s), style = type.titleMedium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { (listOf(ME) + folk.map { it.id }).let { l -> l.sortedByDescending { it in with } }.forEach { f -> val on = f == who; val face = vm.wolfFace(f)
                Column(Modifier.width(84.dp).clip(RoundedCornerShape(18.dp)).background(if (on) cs.secondaryContainer else Color.Transparent).clickable { who = f }.semantics { contentDescription = (if (f == ME) tr("Du", "You") else face?.name.orEmpty()) + if (on) tr(", ausgewählt", ", selected") else "" }.padding(vertical = Gap.s), horizontalAlignment = Alignment.CenterHorizontally) {
                    face?.let { CharacterAvatar(it, 60.dp) } ?: Avatar(f, "", vm.myName, 60.dp); Text(if (f == ME) tr("Du", "You") else shortName(face!!), Modifier.padding(top = 4.dp), style = type.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) } } }
            if (who == ME) Text(tr("Du verteidigst dich selbst. Mutig.", "You defend yourself. Brave."), style = type.bodyLarge, color = cs.onSurfaceVariant)
            else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Gap.m)) { listOf(true, false).forEach { d -> Surface(selected = defend == d, onClick = { defend = d }, shape = RoundedCornerShape(20.dp), color = if (defend == d) cs.secondaryContainer else cs.surfaceContainerHigh, modifier = Modifier.weight(1f).fillMaxHeight()) { Column(Modifier.padding(Gap.m), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (d) Icons.Default.Shield else Icons.Default.Gavel, null, Modifier.size(34.dp), tint = cs.primary); Text(if (d) tr("Verteidigen", "Defend") else tr("Anklagen", "Accuse"), Modifier.padding(top = 4.dp), style = type.titleMedium); Text(if (d) tr("$name war es nicht. Oder doch, aber zu Recht.", "It wasn't $name. Or it was, and rightly so.") else tr("$name kommt damit nicht durch.", "$name won't get away with it."), style = type.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center) } } } }
            Text(tr("Fünf Plädoyers und das Urteil, je eine Nachricht.", "Five pleas and the verdict, one message each."), style = type.bodyMedium, color = cs.onSurfaceVariant); Spacer(Modifier.height(Gap.l)) } } }

private val FOR = Color(0xFF6FBF8B); private val AGAINST = Color(0xFFE5574F)

/** One juror: the face, a little pair of scales that tips, and what you have found out about them. */
@Composable
private fun Juror(vm: AppViewModel, g: TrialGame, i: Int, modifier: Modifier) { val type = MaterialTheme.typography; val cs = MaterialTheme.colorScheme; val id = g.jury[i]; val mood = g.moods[i]; val (likes, hates) = Trials.taste(g, i); val seen = i in g.known; val at by animateFloatAsState(mood / Trials.MOST.toFloat(), tween(900), label = "mood"); val by = g.moved.getOrNull(i) ?: 0
    val lean = if (mood > 0) tr("für dich", "for you") else if (mood < 0) tr("gegen dich", "against you") else tr("unentschieden", "undecided")
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = "${Trials.name(g, id)}, $lean" + if (seen) ", ${likes.likes}, ${hates.hates}" else "" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box { vm.wolfFace(id)?.let { Box(Modifier.background(if (mood > 0) FOR else if (mood < 0) AGAINST else cs.outlineVariant, CircleShape).padding(3.dp)) { CharacterAvatar(it, 48.dp) } }
            if (by != 0) Text(if (by > 0) "+$by" else "$by", Modifier.align(Alignment.TopEnd).offset(14.dp, (-4).dp).background(if (by > 0) FOR else AGAINST, CircleShape).padding(horizontal = 6.dp, vertical = 1.dp), style = type.labelMedium, color = Color(0xFF15110C)) }
        Text(Trials.name(g, id), style = type.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Canvas(Modifier.fillMaxWidth(0.82f).height(8.dp)) { val h = size.height; drawRoundRect(cs.surfaceContainerHighest, cornerRadius = CornerRadius(h, h)); val mid = size.width / 2; val x = mid + at * (mid - h / 2); drawRoundRect(if (at >= 0) FOR else AGAINST, Offset(minOf(mid, x), 0f), Size(kotlin.math.abs(x - mid), h), CornerRadius(h, h)); drawRect(cs.onSurfaceVariant, Offset(mid - 1.dp.toPx() / 2, -2f), Size(1.dp.toPx(), h + 4f)) }
        Text(if (seen) shown(likes.emoji) + " " + likes.name1 else tr("mag: ?", "likes: ?"), style = type.labelMedium, color = if (seen) cs.primary else cs.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)
        if (seen) Text(tr("nicht: ", "not: ") + hates.name1, style = type.labelSmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2) } }

@Composable
private fun Hearing(vm: AppViewModel, g: TrialGame, back: () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val busy = vm.isWaiting(Trials.KEY); val ready = Trials.ready(g)
    var words by rememberDraft(vm, Trials.KEY); var show by rememberSaveable { mutableStateOf<Int?>(null) }; var call by rememberSaveable { mutableStateOf<String?>(null) }; var object1 by rememberSaveable { mutableStateOf(false) }; var pick by remember { mutableStateOf<String?>(null) }; var quit by remember { mutableStateOf(false) }
    val folk = remember(vm.profile.characters, g.heard, g.names) { Trials.witnesses(g, vm.profile.characters.filter { !it.isPlayer && !it.dead }) }
    BackHandler { back() }
    if (quit) SureDialog(tr("Verhandlung abbrechen?", "Drop the hearing?"), tr("Der Saal wird geräumt, und niemand erfährt, wie es ausgegangen wäre.", "The court is cleared, and nobody learns how it would have ended."), tr("Abbrechen", "Drop it"), { quit = false }) { quit = false; vm.closeTrial() }
    if (pick != null) ModalBottomSheet({ pick = null }) { Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        if (pick == "exhibit") { Text(tr("Was legst du dem Gericht vor?", "What do you show the court?"), style = type.titleLarge); Text(tr("Jedes Stück geht nur einmal. Sag dazu, was es beweist.", "Each piece works only once. Say what it proves."), style = type.bodyMedium, color = cs.onSurfaceVariant); Trials.exhibits(g).forEachIndexed { i, x -> val can = Trials.mayShow(g, i); Slip(x, Modifier.fillMaxWidth().clickable(enabled = can) { show = i; pick = null }, spent = !can, tilt = if (i % 2 == 0) -0.6f else 0.5f) } }
        else { Text(tr("Wen rufst du auf?", "Whom do you call?"), style = type.titleLarge); Text(tr("Zeugen sagen, was sie wollen. Tiere auch, auf ihre Art.", "Witnesses say what they like. So do animals, in their way."), style = type.bodyMedium, color = cs.onSurfaceVariant)
            folk.forEach { c -> Surface(onClick = { call = c.id; pick = null }, shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.s), verticalAlignment = Alignment.CenterVertically) { CharacterAvatar(c, 48.dp); Column(Modifier.padding(start = Gap.m)) { Text(c.name, style = type.titleMedium); if (c.tagline.isNotBlank()) Text(c.tagline, style = type.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) } } } } } } }
    fun send() { if (vm.plead(words, show, call, object1)) { words = ""; show = null; call = null; object1 = false } }
    val turn = g.said.takeLastWhile { it.who != ME }; var voice by remember(g.said.size) { mutableIntStateOf(0) }; LaunchedEffect(g.said.size) { if (!allThere && turn.size > 1) while (true) { delay(4600); voice = (voice + 1) % turn.size } }; val talking = turn.getOrNull(voice)
    GameTable(Modifier.fillMaxSize().background(cs.surface)) {
        Box(Modifier.fillMaxSize()) { val here = (listOf(g.judge, g.other, g.accused) + g.jury + listOfNotNull(call ?: g.said.lastOrNull { it.who == ME }?.witness)).distinct()
            val figures = remember(here, talking, vm.profile.characters) { listOf(Figure(ME, vm.myName, "", Figure.Kind.ME, character = vm.playerCharacter)) + here.filter { it != ME }.mapNotNull { id -> vm.wolfFace(id)?.let { c -> val t = talking?.takeIf { it.who == id }?.text
                Figure(id, g.names[id] ?: shortName(c), courtSeat(g, id), Figure.Kind.COMPANION, character = c, does = t?.let(app.velthar.ui.street.Gesture::inside), says = t?.let(app.velthar.ai.Voice::spokenPart)?.takeIf { it.isNotBlank() }?.let { x -> if (x.length > 70) x.take(68).substringBeforeLast(' ') + " …" else x }, badge = when (id) { g.judge -> "⚖️"; g.accused -> "⛓️"; else -> null }) } } }
            if (vm.streetView) RoomStreet(Room.COURT, Math.floorMod(g.seed.toInt(), 10_000), "velthar", figures, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, {}, {}, {}, playing = true, place = tr("Gerichtssaal", "Courtroom"), hour = 0.35f, sky = Climate.CLEAR, at = Offset(0f, 1.5f)) else CourtPicture(Modifier.fillMaxSize())
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))).statusBarsPadding().padding(start = Gap.xs, end = Gap.xs, top = Gap.xs, bottom = Gap.l), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück, der Saal wartet", "Back, the court waits"), tint = OnImage) }
                Column(Modifier.weight(1f)) { Text(Trials.title(g), style = type.titleLarge, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(if (ready) tr("Alles ist gesagt", "All has been said") else "${Trials.roundName(g.round)} · ${g.round}/${Trials.ROUNDS}", style = type.bodyMedium, color = OnImageDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                IconButton({ quit = true }) { Icon(Icons.Default.Close, tr("Verhandlung abbrechen", "Drop the hearing"), tint = OnImage) } } }
        Surface(Modifier.fillMaxWidth(), color = cs.surfaceContainerLow) { Column(Modifier.imePadding().navigationBarsPadding().inHand(0.7f).padding(vertical = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Gap.m)) { g.jury.indices.forEach { Juror(vm, g, it, Modifier.weight(1f)) } }
            // What is said gives way, so that the line you write in is always in sight: on a small phone, and with large letters.
            val conf = androidx.compose.ui.platform.LocalConfiguration.current; val room = (conf.screenHeightDp * 0.7f - 150f - 130f * conf.fontScale.coerceAtLeast(androidx.compose.ui.platform.LocalDensity.current.fontScale) - if (show != null) 70f else 0f).coerceIn(84f, 230f)
            val scroll = rememberScrollState(); LaunchedEffect(g.said.size, busy) { withFrameNanos {}; if (busy) scroll.animateScrollTo(scroll.maxValue) else if (g.said.isNotEmpty()) scroll.scrollTo(scroll.maxValue) }
            Column(Modifier.fillMaxWidth().heightIn(max = room.dp).verticalScroll(scroll).padding(horizontal = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                if (g.said.isEmpty()) { Text(Trials.hook(g), style = StoryText); Text(if (g.defend) (if (g.accused == ME) tr("Du verteidigst dich selbst. ${Trials.name(g, g.other)} klagt an.", "You defend yourself. ${Trials.name(g, g.other)} accuses.") else tr("Du verteidigst ${Trials.name(g, g.accused)}. ${Trials.name(g, g.other)} klagt an.", "You defend ${Trials.name(g, g.accused)}. ${Trials.name(g, g.other)} accuses.")) else tr("Du klagst an. ${Trials.name(g, g.other)} verteidigt.", "You accuse. ${Trials.name(g, g.other)} defends."), style = type.bodyMedium, color = cs.onSurfaceVariant) }
                g.said.takeLast(14).forEach { SaidInCourt(vm, g, it) }; if (busy) TypingBubble(vm.wolfFace(g.other), if (ready) tr("Die Geschworenen beraten …", "The jury is out …") else tr("Der Saal hört zu …", "The court is listening …")) }
            if (ready) Button({ vm.hearVerdict() }, Modifier.fillMaxWidth().padding(horizontal = Gap.m).heightIn(min = 56.dp), enabled = !busy) { Text(tr("Das Urteil hören · 1 Nachricht", "Hear the verdict · 1 message")) }
            else { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                    if (Trials.exhibits(g).indices.any { Trials.mayShow(g, it) }) FilterChip(show != null, { if (show != null) show = null else pick = "exhibit" }, { Text(show?.let { tr("Beweis dabei", "With exhibit") } ?: tr("Beweis vorlegen", "Show an exhibit")) }, enabled = !busy, leadingIcon = { Icon(Icons.Default.PushPin, null, Modifier.size(18.dp)) })
                    if (folk.isNotEmpty()) FilterChip(call != null, { if (call != null) call = null else pick = "witness" }, { Text(call?.let { id -> tr("Zeuge: ", "Witness: ") + folk.firstOrNull { it.id == id }?.let(::shortName).orEmpty() } ?: tr("Zeugen rufen", "Call a witness")) }, enabled = !busy, leadingIcon = { Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(18.dp)) })
                    if (Trials.mayObject(g)) FilterChip(object1, { object1 = !object1 }, { Text(tr("Einspruch!", "Objection!")) }, enabled = !busy, leadingIcon = { Icon(Icons.Default.Gavel, null, Modifier.size(18.dp)) }) }
                show?.let { Slip(Trials.exhibits(g)[it], Modifier.fillMaxWidth().padding(horizontal = Gap.m), tilt = -0.5f) }
                Row(Modifier.padding(horizontal = Gap.m), verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(words, { words = it.take(Trials.LONGEST) }, Modifier.weight(1f), enabled = !busy, placeholder = { Text(if (object1) tr("Warum Einspruch?", "Why do you object?") else if (g.round == Trials.ROUNDS) tr("Dein Schlusswort", "Your closing words") else tr("Hohes Gericht …", "Your honour …")) }, maxLines = 5, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { x -> words = (words.trimEnd() + " " + x).trim().take(Trials.LONGEST) } })
                    Spacer(Modifier.width(Gap.s)); FilledIconButton({ send() }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp), enabled = words.isNotBlank() && !busy) { Icon(Icons.AutoMirrored.Filled.Send, tr("Plädieren", "Plead")) } } } } } } }

@Composable
private fun SaidInCourt(vm: AppViewModel, g: TrialGame, l: TrialSaid) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val c = if (l.who == ME) null else vm.wolfFace(l.who)
    if (l.who == ME) Column(Modifier.fillMaxWidth().padding(start = 40.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) { l.exhibit?.let { Slip(Trials.exhibits(g).getOrNull(it).orEmpty(), tilt = 0.6f) }
        Surface(shape = RoundedCornerShape(18.dp, 6.dp, 18.dp, 18.dp), color = cs.primaryContainer) { Column(Modifier.padding(Gap.m)) { val head = listOfNotNull(if (l.objection) tr("Einspruch!", "Objection!") else null, l.witness?.let { tr("Ruft ${Trials.name(g, it)} auf", "Calls ${Trials.name(g, it)}") }); if (head.isNotEmpty()) Text(head.joinToString(" · "), style = type.labelLarge, color = cs.onPrimaryContainer); Text(l.text, color = cs.onPrimaryContainer) } } }
    else Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled = c != null, onClickLabel = tr("Vorlesen", "Read aloud")) { vm.speak(c, l.text) }.padding(vertical = 2.dp)) { c?.let { CharacterAvatar(it, 34.dp) }; Column(Modifier.padding(start = Gap.s)) { Text(Trials.name(g, l.who) + when (l.who) { g.judge -> tr(" · Gericht", " · bench"); g.accused -> tr(" · Anklagebank", " · dock"); g.other -> if (g.defend) tr(" · Anklage", " · prosecution") else tr(" · Verteidigung", " · defence"); in g.jury -> tr(" · Jury", " · jury"); else -> tr(" · Zeugenstand", " · witness") }, style = type.labelLarge, color = cs.primary); Text(renderEmphasis(l.text, cs.onSurfaceVariant), style = type.bodyLarge) } } }

@Composable
private fun Sentence(vm: AppViewModel, g: TrialGame, back: () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val busy = vm.isWaiting(Trials.KEY); val told = if (g.scene.isEmpty() && !busy) g.copy(scene = Trials.plain(g)) else g; var film by rememberSaveable(g.seed) { mutableStateOf(false) }; val ctx = androidx.compose.ui.platform.LocalContext.current; val votes = Trials.votes(g)
    if (film) { TrialFilm(vm, told) { film = false }; return }
    Scaffolded(Trials.title(g), back, bottom = { Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) { if (!busy && near3d(ctx)) FilledTonalButton({ film = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Default.Movie, null); Text(tr("Als Filmszene ansehen", "Watch it as a film"), Modifier.padding(start = Gap.s)) }
        Button({ vm.closeTrial() }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) { Text(tr("Sitzung geschlossen", "Court adjourned")) } } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            if (busy) { CourtPicture(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(24.dp))); Text(tr("Die Geschworenen stecken die Köpfe zusammen. Jemand lacht. Das kann alles bedeuten.", "The jury put their heads together. Somebody laughs. That can mean anything."), style = StoryText); LinearProgressIndicator(Modifier.fillMaxWidth()) } else {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Text(if (g.won == true) tr("Gewonnen", "You won") else tr("Verloren", "You lost"), style = type.titleMedium, color = if (g.won == true) FOR else AGAINST); Text(if (Trials.convicted(g)) tr("Schuldig", "Guilty") else tr("Freispruch", "Not guilty"), style = type.displaySmall)
                    (if (g.accused == ME) vm.playerCharacter else vm.wolfFace(g.accused))?.let { Box(Modifier.padding(top = Gap.s).background(if (Trials.convicted(g)) AGAINST else FOR, CircleShape).padding(4.dp)) { CharacterAvatar(it, 104.dp) } }; Text(Trials.name(g, g.accused), Modifier.padding(top = Gap.s), style = type.titleLarge) }
                Trials.sentence(g)?.let { Text(it, Modifier.fillMaxWidth(), style = StoryText, textAlign = TextAlign.Center) }
                Row(Modifier.fillMaxWidth()) { g.jury.forEachIndexed { i, id -> val (likes, hates) = Trials.taste(g, i); Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { vm.wolfFace(id)?.let { Box(Modifier.background(if (votes[i]) FOR else AGAINST, CircleShape).padding(3.dp)) { CharacterAvatar(it, 52.dp) } }; Text(Trials.name(g, id), style = type.labelLarge); Text(if (votes[i]) tr("für dich", "for you") else tr("gegen dich", "against you"), style = type.labelMedium, color = if (votes[i]) FOR else AGAINST); Text(shown(likes.emoji) + " " + likes.likes, style = type.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center); Text(hates.hates, style = type.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center) } } }
                HorizontalDivider(color = cs.outlineVariant); told.scene.forEach { SaidInCourt(vm, g, TrialSaid(it.who, it.text)) } }
            Spacer(Modifier.height(Gap.l)) } } }
