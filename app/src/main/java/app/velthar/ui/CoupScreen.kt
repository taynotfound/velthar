package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*
import app.velthar.game.AskAll
import app.velthar.game.CoupTargets
import app.velthar.game.Coups

/** The big job (game/Coups.kt): choose what to steal, get the people together, argue over the plan. The job itself is an adventure. */
@Composable
fun CoupScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) { var pick by rememberSaveable { mutableStateOf<String?>(null) }; val c = vm.profile.coup
    if (c != null && Coups.target(c) != null) TableTalk(vm, c, back) { go(Screen.Play(it)) } else CoupTargets.of(pick.orEmpty())?.let { t -> Gather(vm, t, with) { pick = null } } ?: Jobs(vm, back) { pick = it } }

@Composable
private fun Jobs(vm: AppViewModel, back: () -> Unit, pick: (String) -> Unit) = Scaffolded(tr("Der große Coup", "The big job"), back) { pad -> val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Text(tr("Ihr holt etwas zurück, das jemand nicht verdient hat. Erst planen, dann streiten, dann einbrechen.", "You take back something that somebody doesn't deserve. First you plan, then you argue, then you break in."), style = type.bodyLarge, color = cs.onSurfaceVariant)
        val done = vm.profile.stories.filter { it.coup != null && it.ending != null }.associate { it.coup!!.target to Coups.haul(it) }
        CoupTargets.ALL.forEach { t -> Surface(onClick = { pick(t.id) }, shape = RoundedCornerShape(24.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Column {
            Box(Modifier.fillMaxWidth().height(132.dp)) { ScenePainting(remember(t.id) { View(roomFor(t.stages[Coups.VAULT].place, t.world) ?: Room.HALL, 0.85f, app.velthar.ui.Weather.CLEAR, t.world, visualSeed(t.id)) }, Modifier.fillMaxSize())
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))))
                Column(Modifier.align(Alignment.BottomStart).padding(Gap.m)) { Text(worldName(vm, t.world), style = type.labelMedium, color = OnImageDim); Text(t.title, style = type.headlineSmall, color = OnImage) }
                Text(shown(t.emoji), Modifier.align(Alignment.TopEnd).padding(Gap.m), fontSize = 34.sp) }
            Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.xs)) { Text(tr("Beute: ", "Loot: ") + t.loot, style = type.bodyLarge)
                Text(listOf(listOf(tr("Für den Anfang", "For a start"), tr("Knifflig", "Tricky"), tr("Für Könner", "For experts"))[t.hard - 1]).plus(listOfNotNull(done[t.id]?.let { "${it.emoji} ${it.title}" })).joinToString(" · "), style = type.labelLarge, color = cs.primary) } } } }
        Spacer(Modifier.height(Gap.l)) } }

@Composable
private fun Gather(vm: AppViewModel, t: CoupTargets.Target, with: List<String>, back: () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val folk = remember(vm.profile.characters) { AskAll.folk(vm.profile) }
    var who by rememberSaveable { mutableStateOf(with.filter { id -> folk.any { it.id == id } }.ifEmpty { folk.take(3).map { it.id } }.take(Coups.MOST)) }
    androidx.activity.compose.BackHandler { back() }
    Scaffolded(t.title, back, bottom = { Button({ vm.planCoup(t.id, who) }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp), enabled = who.isNotEmpty()) { Text(tr("Alle an den Tisch · 1 Nachricht", "Everybody to the table · 1 message"), textAlign = TextAlign.Center) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Blueprint(t); Text(t.hook, style = StoryText); Text(tr("Wer ist dabei? (${who.size} von höchstens ${Coups.MOST})", "Who is in? (${who.size} of ${Coups.MOST} at most)"), Modifier.padding(top = Gap.s), style = type.titleMedium)
            PickFolk(folk, who, Coups.MOST) { who = it }; Spacer(Modifier.height(Gap.l)) } } }

@Composable
private fun TableTalk(vm: AppViewModel, c: Coup, back: () -> Unit, play: (String) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val t = Coups.target(c)!!; val crew = c.crew.mapNotNull { vm.character(it) }
    val busy = vm.isWaiting(Coups.TABLE); var words by rememberDraft(vm, Coups.TABLE); var role by remember { mutableStateOf<Coups.Role?>(null) }; var drop by remember { mutableStateOf(false) }; val scroll = rememberScrollState()
    LaunchedEffect(c.talk.size, busy) { if (c.talk.size > 1) { withFrameNanos {}; scroll.animateScrollTo(scroll.maxValue) } }
    if (drop) SureDialog(tr("Coup abblasen?", "Call the job off?"), tr("Der Zettel wird verbrannt, und alle gehen nach Hause.", "The note gets burnt and everybody goes home."), tr("Abblasen", "Call it off"), { drop = false }) { drop = false; vm.dropCoup() }
    role?.let { r -> ModalBottomSheet({ role = null }) { Column(Modifier.padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) { Text("${r.emoji} ${r.title}", style = type.headlineSmall); Text(r.does, color = cs.onSurfaceVariant)
        (crew.map { it.id to it } + (Coups.ME to null)).forEach { (id, who) -> val on = c.roles[r.name] == id; Surface(selected = on, onClick = { vm.giveCoupRole(r, id); role = null }, shape = RoundedCornerShape(18.dp), color = if (on) cs.secondaryContainer else cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
            if (who != null) CharacterAvatar(who, 40.dp) else vm.playerCharacter?.let { CharacterAvatar(it, 40.dp) }; Column(Modifier.weight(1f).padding(start = Gap.m)) { Text(who?.let(::shortName) ?: tr("Ich selbst", "I do it myself"), style = type.titleMedium)
                Text(if (who == null) tr("Ohne Hilfe, dafür mit Stil", "Without help, but in style") else when (Coups.fit(who, r)) { 3 -> tr("Wie gemacht dafür · +5", "Made for it · +5"); 2 -> tr("Kann das ganz gut · +4", "Quite good at it · +4"); else -> tr("Hat das noch nie gemacht · +3", "Has never done this · +3") }, style = type.bodySmall, color = cs.onSurfaceVariant) } } } } } } }
    Scaffolded(t.title, back, actions = { IconButton({ drop = true }) { Icon(Icons.Default.DeleteOutline, tr("Coup abblasen", "Call the job off")) } }, bottom = { Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Gap.page, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(words, { words = it.take(Coups.LONGEST) }, Modifier.weight(1f), enabled = !busy, placeholder = { Text(tr("Was schlägst du vor?", "What do you suggest?")) }, maxLines = 4, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { x -> words = (words.trimEnd() + " " + x).trim().take(Coups.LONGEST) } })
            Spacer(Modifier.width(Gap.s)); FilledIconButton({ if (vm.coupTalk(words)) words = "" }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp), enabled = words.isNotBlank() && !busy) { Icon(Icons.AutoMirrored.Filled.Send, tr("Sagen", "Say")) } }
        Button({ vm.startCoup()?.let(play) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) { Text(tr("Los geht's · 1 Nachricht", "Let's go · 1 message")) } } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(scroll).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Blueprint(t)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Coups.Role.entries.forEach { r -> val who = crew.firstOrNull { it.id == c.roles[r.name] }
                Surface(onClick = { role = r }, shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerHigh) { Row(Modifier.padding(Gap.s).padding(end = Gap.s), verticalAlignment = Alignment.CenterVertically) { (who ?: vm.playerCharacter)?.let { CharacterAvatar(it, 40.dp) } ?: Text(shown(r.emoji), fontSize = 26.sp)
                    Column(Modifier.padding(start = Gap.s)) { Text("${shown(r.emoji)} ${r.title}", style = type.labelLarge, color = cs.primary); Text(who?.let(::shortName) ?: tr("du", "you"), style = type.bodyMedium) } } } } }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap.s)) { Text(tr("Auf dem Zettel", "On the note"), style = type.titleMedium)
                if (c.notes.isEmpty()) Text(tr("Noch nichts. Was ihr hier ausmacht, zahlt sich drinnen aus: Jede Zeile ist eine Rückblende, wenn es eng wird.", "Nothing yet. What you agree on here pays off inside: every line is a look back when things get tight."), style = type.bodyMedium, color = cs.onSurfaceVariant)
                c.notes.forEachIndexed { i, n -> Row(verticalAlignment = Alignment.CenterVertically) { Slip(n, Modifier.weight(1f, fill = false), tilt = if (i % 2 == 0) -0.8f else 0.7f); IconButton({ vm.dropCoupNote(n) }) { Icon(Icons.Default.Close, tr("Streichen", "Strike out"), Modifier.size(18.dp), tint = cs.onSurfaceVariant) } } } }
            HorizontalDivider(Modifier.padding(vertical = Gap.xs), color = cs.outlineVariant)
            c.talk.forEach { l -> val who = crew.firstOrNull { it.id == l.who }
                if (l.who == Coups.ME) Surface(Modifier.align(Alignment.End).padding(start = 48.dp), shape = RoundedCornerShape(20.dp, 6.dp, 20.dp, 20.dp), color = cs.primaryContainer) { Text(renderEmphasis(l.text, cs.onPrimaryContainer.copy(alpha = 0.75f)), Modifier.padding(Gap.m), color = cs.onPrimaryContainer) }
                else if (who != null) Row(Modifier.padding(end = Gap.l)) { CharacterAvatar(who, 40.dp); Surface(onClick = { vm.speak(who, l.text) }, shape = RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp), color = cs.surfaceContainerHigh, modifier = Modifier.padding(start = Gap.s)) { Column(Modifier.padding(Gap.m)) { Text(shortName(who), style = type.labelLarge, color = cs.primary); Text(renderEmphasis(l.text, cs.onSurfaceVariant)) } } } }
            if (busy) TypingBubble(crew.firstOrNull(), tr("Alle reden durcheinander …", "Everybody is talking at once …"))
            Spacer(Modifier.height(Gap.m)) } } }

/** Above the choices while a job is on: how far you are and how loud it was. Opens the plan. */
@Composable
internal fun CoupBar(vm: AppViewModel, s: Story, enabled: Boolean) { val t = Coups.target(s.coup) ?: return; val cs = MaterialTheme.colorScheme; val at = remember(s.messages) { Coups.stand(s) }; var open by remember { mutableStateOf(false) }
    Surface(onClick = { open = true }, shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().padding(horizontal = Gap.m, vertical = Gap.xs)) { Row(Modifier.padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = Gap.m)) { Text(if (at.done) Coups.haul(s).let { "${shown(it.emoji)} ${it.title}" } else if (at.blown) tr("Raus hier!", "Get out!") else "${at.stage + 1}/${t.stages.size} · ${t.stages[at.stage].place.substringBefore(',')}", style = MaterialTheme.typography.labelLarge, color = if (at.blown && !at.done) cs.error else cs.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) { t.stages.indices.forEach { i -> Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i < at.stage || at.done) cs.primary else if (i == at.stage) cs.primary.copy(alpha = 0.45f) else cs.outlineVariant)) } } }
        AlarmLamps(at.alarm); Icon(Icons.Default.Map, tr("Grundriss ansehen", "Look at the plan"), Modifier.padding(start = Gap.m).size(20.dp), tint = cs.onSurfaceVariant) } }
    if (open) CoupSheet(vm, s, t, at, enabled) { open = false } }

@Composable
internal fun CoupSheet(vm: AppViewModel, s: Story, t: CoupTargets.Target, at: Coups.Stand, enabled: Boolean, close: () -> Unit) = ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(true)) { CoupPlan(vm, s, t, at, enabled, close) }
@Composable
internal fun CoupPlan(vm: AppViewModel, s: Story, t: CoupTargets.Target, at: Coups.Stand, enabled: Boolean, close: () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.m)) { Blueprint(t, stand = at)
        Row(verticalAlignment = Alignment.CenterVertically) { Text(tr("Alarm", "Alarm"), Modifier.padding(end = Gap.m), style = type.titleMedium); AlarmLamps(at.alarm, size = 14) }
        if (!at.done) { val stage = t.stages[at.stage]; val who = s.companionIds.mapNotNull { vm.character(it) }.firstOrNull { it.id == s.coup?.roles?.get(stage.role.name) }
            Text(stage.snag + ".", style = StoryText); Row(verticalAlignment = Alignment.CenterVertically) { (who ?: vm.playerCharacter)?.let { CharacterAvatar(it, 36.dp); Spacer(Modifier.width(Gap.s)) }; Text(if (who != null) tr("${stage.role.title}: ${shortName(who)} hilft hier bei „${label(stage.role.skill)}“", "${stage.role.title}: ${shortName(who)} helps here with \"${label(stage.role.skill)}\"") else tr("${stage.role.title}: Das machst du selbst", "${stage.role.title}: you do it yourself"), style = type.bodyMedium, color = cs.onSurfaceVariant) } }
        val left = remember(s.messages) { Coups.left(s) }; val notes = s.coup?.notes.orEmpty()
        if (notes.isNotEmpty()) { Text(tr("Rückblende", "Look back"), style = type.titleMedium); Text(tr("„Zum Glück haben wir daran gedacht.“ Jede Zeile löst einmal ein Hindernis, ganz ohne Würfel.", "\"Luckily we thought of that.\" Every line solves one obstacle, without any dice."), style = type.bodyMedium, color = cs.onSurfaceVariant)
            notes.forEachIndexed { i, n -> val free = n in left && enabled && !at.done; Slip(n, Modifier.fillMaxWidth().clickable(enabled = free, onClickLabel = tr("Rückblende spielen", "Play this look back")) { close(); vm.storyAction(s.id, Coups.BACK + n) }, spent = n !in left, tilt = if (i % 2 == 0) -0.6f else 0.5f) } } } }
