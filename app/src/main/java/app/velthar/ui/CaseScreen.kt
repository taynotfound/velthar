package app.velthar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.CaseFiles
import app.velthar.game.Cases
import app.velthar.ui.street.near3d

/** An evening of crime (game/Cases.kt): the house, the people, and the board where it all comes together. */
@Composable
fun CaseScreen(vm: AppViewModel, with: List<String>, back: () -> Unit) { var pick by rememberSaveable { mutableStateOf<String?>(null) }; val g = vm.profile.case; val f = Cases.file(g)
    if (g != null && f != null) { if (g.accused >= 0) LastAct(vm, g, f, back) else Investigate(vm, g, f, back) } else CaseFiles.of(pick.orEmpty())?.let { c -> Invite(vm, c, with) { pick = null } } ?: Files(vm, back) { pick = it } }

@Composable
private fun RoomPicture(c: CaseFiles.Case, room: Int, modifier: Modifier) = ScenePainting(remember(c.id, room) { View(roomFor(c.rooms[room].name, c.world) ?: Room.HALL, 0.85f, if (c.id == "uhr") app.velthar.ui.Weather.SNOW else app.velthar.ui.Weather.CLEAR, c.world, visualSeed(c.id + room)) }, modifier)

@Composable
private fun Files(vm: AppViewModel, back: () -> Unit, pick: (String) -> Unit) = Scaffolded(tr("Der Fall", "The case"), back) { pad -> val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Text(tr("Ein Krimiabend mit deinen Leuten. Fünf spielen die Verdächtigen, du ermittelst. Wer es war, ist jedes Mal jemand anderes.", "An evening of crime with your people. Five play the suspects, you investigate. Who did it is somebody else every time."), style = type.bodyLarge, color = cs.onSurfaceVariant)
        CaseFiles.ALL.forEach { c -> val n = Cases.solved(vm.profile, c.id).size; Surface(onClick = { pick(c.id) }, shape = RoundedCornerShape(24.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Column {
            Box(Modifier.fillMaxWidth().height(140.dp)) { RoomPicture(c, 0, Modifier.fillMaxSize()); Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))))
                Column(Modifier.align(Alignment.BottomStart).padding(Gap.m)) { Text(worldName(vm, c.world), style = type.labelMedium, color = OnImageDim); Text(c.title, style = type.headlineSmall, color = OnImage) }
                Text(shown(c.emoji), Modifier.align(Alignment.TopEnd).padding(Gap.m), fontSize = 34.sp) }
            Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) { Text(c.hook.substringBefore(". ") + ".", style = type.bodyLarge); Text(if (n == 0) tr("Noch ungelöst", "Not solved yet") else tr("$n von 5 Tätern überführt", "$n of 5 culprits caught"), style = type.labelLarge, color = cs.primary) } } } }
        Spacer(Modifier.height(Gap.l)) } }

@Composable
private fun Invite(vm: AppViewModel, c: CaseFiles.Case, with: List<String>, back: () -> Unit) { val type = MaterialTheme.typography; val cs = MaterialTheme.colorScheme; val folk = remember(vm.profile.characters) { vm.wolfFolk().sortedByDescending { it.affection } }
    var who by rememberSaveable { mutableStateOf((with.filter { id -> folk.any { it.id == id } } + folk.map { it.id }).distinct().take(Cases.SUSPECTS)) }; androidx.activity.compose.BackHandler { back() }
    Scaffolded(c.title, back, bottom = { Button({ vm.openCase(c.id, who) }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp)) { Text(tr("Rollen verteilen und ermitteln", "Hand out the parts and investigate"), textAlign = TextAlign.Center) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            RoomPicture(c, 0, Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(24.dp))); Text(c.hook, style = StoryText)
            Text(tr("Wer spielt mit? (${who.size} von 5)", "Who plays? (${who.size} of 5)"), Modifier.padding(top = Gap.s), style = type.titleMedium)
            if (who.size < Cases.SUSPECTS) Text(tr("Für freie Rollen springt jemand ein, der gerade vorbeikommt.", "Somebody who happens to pass by steps in for the free parts."), style = type.bodyMedium, color = cs.onSurfaceVariant)
            PickFolk(folk, who, Cases.SUSPECTS) { who = it }; Spacer(Modifier.height(Gap.l)) } } }

/** [caseTab], [caseTalk]: for the pictures. */
internal var caseTab = 0; internal var caseTalk: Int? = null

@Composable
private fun Investigate(vm: AppViewModel, g: CaseGame, f: CaseFiles.Case, back: () -> Unit) { var tab by rememberSaveable { mutableIntStateOf(caseTab) }; var talk by rememberSaveable { mutableStateOf(caseTalk) }; var drop by remember { mutableStateOf(false) }; var point by remember { mutableStateOf(false) }
    talk?.let { i -> Questioning(vm, g, f, i) { talk = null }; return }
    if (drop) SureDialog(tr("Ermittlung abbrechen?", "Drop the investigation?"), tr("Alle legen ihre Rollen ab, und der Fall bleibt ungelöst.", "Everybody drops their part, and the case stays unsolved."), tr("Abbrechen und schließen", "Drop it"), { drop = false }) { drop = false; vm.closeCase() }
    if (point) ModalBottomSheet({ point = false }) { Accuse(vm, g, f) { i -> point = false; vm.accuse(i) } }
    Scaffolded(f.title, back, actions = { IconButton({ drop = true }) { Icon(Icons.Default.DeleteOutline, tr("Ermittlung abbrechen", "Drop the investigation")) } }, bottom = { Button({ point = true }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 52.dp), enabled = !vm.isWaiting(Cases.KEY)) { Text(tr("Jemanden anklagen", "Accuse somebody")) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Calm(1.15f) { PrimaryTabRow(tab, containerColor = Color.Transparent) { listOf(tr("Haus", "House"), tr("Leute", "People"), tr("Pinnwand", "Board")).forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t, maxLines = 1) }) } } }
            Column(Modifier.fillMaxSize().verticalScroll(key(tab) { rememberScrollState() }).padding(horizontal = Gap.page, vertical = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.m)) { when (tab) { 0 -> House(vm, g, f); 1 -> People(vm, g, f) { talk = it }; else -> Board(vm, g, f) }; Spacer(Modifier.height(Gap.m)) } } } }

@Composable
private fun House(vm: AppViewModel, g: CaseGame, f: CaseFiles.Case) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val left = Cases.left(g); val hidden = remember(g.seed) { Cases.hidden(g) }
    Text(f.hook, style = type.bodyLarge, color = cs.onSurfaceVariant)
    Row(verticalAlignment = Alignment.CenterVertically) { Candle(left / Cases.HOURS.toFloat()); Text(if (left == 0) tr("Die Kerze ist heruntergebrannt. Jetzt zählt, was du hast.", "The candle has burnt down. What you have now has to do.") else if (left == 1) tr("Noch einmal suchen, dann ist die Kerze aus", "One more search, then the candle is out") else tr("Noch $left Mal suchen, dann ist die Kerze aus", "$left more searches, then the candle is out"), Modifier.padding(start = Gap.m), style = type.titleSmall) }
    f.rooms.forEachIndexed { r, room -> Surface(shape = RoundedCornerShape(22.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Column {
        Box(Modifier.fillMaxWidth().height(104.dp)) { RoomPicture(f, r, Modifier.fillMaxSize()); Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))); Text(room.name.substringBefore(" ("), Modifier.align(Alignment.BottomStart).padding(horizontal = Gap.m, vertical = Gap.s), style = type.titleLarge, color = OnImage) }
        Column(Modifier.padding(Gap.s), verticalArrangement = Arrangement.spacedBy(2.dp)) { room.spots.forEachIndexed { k, s -> val spot = r * Cases.SPOTS + k; val seen = spot in g.looked; val hit = hidden[spot]
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled = Cases.may(g, spot), onClickLabel = tr("Durchsuchen", "Search")) { vm.lookFor(spot) }.heightIn(min = 48.dp).padding(horizontal = Gap.s, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (!seen) Icons.Default.Search else if (hit != null) Icons.Default.PushPin else Icons.Default.Remove, null, Modifier.size(20.dp), tint = if (seen && hit != null) Color(0xFFE5574F) else if (seen || left == 0) cs.outline else cs.primary)
                Column(Modifier.padding(start = Gap.m)) { Text(s, style = type.bodyLarge, color = if (seen && hit == null) cs.onSurfaceVariant else cs.onSurface)
                    if (seen) Text(hit?.let { Cases.clue(g, it).replaceFirstChar(Char::uppercase) } ?: Cases.nothing(g, spot), style = if (hit != null) type.bodyMedium else type.bodySmall, color = if (hit != null) cs.primary else cs.onSurfaceVariant) } } } } } } } }

/** Burns down while you search. */
@Composable
private fun Candle(left: Float) = Canvas(Modifier.size(34.dp, 58.dp)) { val w = size.width; val h = size.height; val top = h * (0.34f + 0.46f * (1 - left)); drawOval(Color(0xFF8A6A34), Offset(0f, h * 0.84f), Size(w, h * 0.16f))
    drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFF7ECD0), Color(0xFFD8C49A))), Offset(w * 0.28f, top), Size(w * 0.44f, h * 0.92f - top), CornerRadius(4f, 4f)); drawLine(Color(0xFF3B2B1A), Offset(w / 2, top), Offset(w / 2, top - h * 0.06f), 2.dp.toPx())
    if (left > 0f) { val c = Offset(w / 2, top - h * 0.14f); drawCircle(Brush.radialGradient(listOf(Color(0x99FFC25A), Color.Transparent), c, w * 0.8f), w * 0.8f, c); drawPath(Path().apply { moveTo(c.x, c.y - h * 0.13f); cubicTo(c.x + w * 0.2f, c.y, c.x + w * 0.12f, c.y + h * 0.09f, c.x, c.y + h * 0.09f); cubicTo(c.x - w * 0.12f, c.y + h * 0.09f, c.x - w * 0.2f, c.y, c.x, c.y - h * 0.13f) }, Color(0xFFFFB63F)); drawCircle(Color(0xFFFFF3C9), w * 0.07f, c + Offset(0f, h * 0.04f)) }
    else drawCircle(Color(0x55AAAAAA), w * 0.08f, Offset(w / 2, top - h * 0.12f)) }

@Composable
private fun People(vm: AppViewModel, g: CaseGame, f: CaseFiles.Case, talk: (Int) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    g.cast.forEachIndexed { i, w -> val p = f.parts[i]; val n = g.talk[i].orEmpty().count { it.me }; Surface(onClick = { talk(i) }, shape = RoundedCornerShape(22.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
        vm.wolfFace(w.id)?.let { CharacterAvatar(it, 64.dp) }; Column(Modifier.weight(1f).padding(start = Gap.m)) { Text(w.name, style = type.titleLarge); Text(p.title, style = type.labelLarge, color = cs.primary); Text(p.trait, style = type.bodyMedium, color = cs.onSurfaceVariant)
            Text(if (Cases.cleared(g, i)) tr("Hat ein anderes Geheimnis gestanden", "Has owned up to a different secret") else if (n == 0) tr("Noch nicht verhört", "Not questioned yet") else tr(if (n == 1) "1 Frage gestellt" else "$n Fragen gestellt", if (n == 1) "1 question asked" else "$n questions asked"), Modifier.padding(top = 2.dp), style = type.labelMedium, color = if (Cases.cleared(g, i)) Color(0xFF7FC79A) else cs.onSurfaceVariant) }
        Icon(Icons.Default.Forum, null, tint = cs.primary) } } } }

@Composable
private fun Questioning(vm: AppViewModel, g: CaseGame, f: CaseFiles.Case, i: Int, back: () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val c = vm.wolfFace(g.cast[i].id); val p = f.parts[i]; val busy = vm.isWaiting(Cases.KEY); val said = g.talk[i].orEmpty(); val found = Cases.found(g)
    var words by rememberDraft(vm, Cases.KEY + i); var clue by rememberSaveable { mutableStateOf<String?>(null) }; var pick by remember { mutableStateOf(false) }; val scroll = rememberScrollState(); androidx.activity.compose.BackHandler { back() }
    LaunchedEffect(said.size, busy) { if (said.isNotEmpty()) { withFrameNanos {}; scroll.animateScrollTo(scroll.maxValue) } }
    if (pick) ModalBottomSheet({ pick = false }) { Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.m)) { Text(tr("Was legst du auf den Tisch?", "What do you put on the table?"), style = type.titleLarge)
        found.forEachIndexed { n, id -> Slip(Cases.clue(g, id), Modifier.fillMaxWidth().clickable { clue = id; pick = false }, tilt = if (n % 2 == 0) -0.6f else 0.5f) } } }
    fun send(t: String) { if (vm.askSuspect(i, t, clue)) { words = ""; clue = null } }
    Scaffolded(g.cast[i].name, back, subtitle = p.title, bottom = { Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Gap.page, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        clue?.let { id -> Row(verticalAlignment = Alignment.CenterVertically) { Slip(Cases.clue(g, id), Modifier.weight(1f), tilt = -0.5f); IconButton({ clue = null }) { Icon(Icons.Default.Close, tr("Wieder einstecken", "Put it back")) } } }
        Row(verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(words, { words = it.take(Cases.LONGEST) }, Modifier.weight(1f), enabled = !busy, placeholder = { Text(if (clue != null) tr("Was sagst du dazu?", "What do you say to this?") else tr("Deine Frage", "Your question")) }, maxLines = 4, shape = MaterialTheme.shapes.extraLarge,
                leadingIcon = if (found.isEmpty()) null else ({ IconButton({ pick = true }, enabled = !busy) { Icon(Icons.Default.PushPin, tr("Fundstück vorlegen", "Show a find"), tint = Color(0xFFE5574F)) } }), trailingIcon = { VoiceInputButton { x -> words = (words.trimEnd() + " " + x).trim().take(Cases.LONGEST) } })
            Spacer(Modifier.width(Gap.s)); FilledIconButton({ send(words) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp), enabled = (words.isNotBlank() || clue != null) && !busy) { Icon(Icons.AutoMirrored.Filled.Send, tr("Fragen", "Ask")) } } } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(scroll).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { c?.let { CharacterAvatar(it, 108.dp) }; Text(p.trait, Modifier.padding(top = Gap.s), style = type.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center) }
            if (said.isEmpty() && !busy) Column(verticalArrangement = Arrangement.spacedBy(Gap.s)) { listOf(tr("Wo warst du um die Tatzeit?", "Where were you at the time?"), tr("Ist dir in der Nacht etwas aufgefallen?", "Did you notice anything that night?"), tr("Wem traust du es zu?", "Who do you think could have done it?")).forEach { q -> SuggestionChip({ send(q) }, { Text(q, Modifier.padding(vertical = 6.dp)) }) } }
            said.forEach { l -> if (l.me) Column(Modifier.align(Alignment.End).padding(start = 48.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Gap.xs)) { l.clue?.let { Slip(Cases.clue(g, it), tilt = 0.6f) }; if (l.text.isNotBlank()) Surface(shape = RoundedCornerShape(20.dp, 6.dp, 20.dp, 20.dp), color = cs.primaryContainer) { Text(l.text, Modifier.padding(Gap.m), color = cs.onPrimaryContainer) } }
                else Surface(onClick = { c?.let { vm.speak(it, l.text) } }, shape = RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp), color = cs.surfaceContainerHigh, modifier = Modifier.padding(end = Gap.l)) { Text(renderEmphasis(l.text, cs.onSurfaceVariant), Modifier.padding(Gap.m), style = StoryText) } }
            if (busy) TypingBubble(c, tr("${g.cast[i].name} überlegt …", "${g.cast[i].name} is thinking …"))
            Spacer(Modifier.height(Gap.m)) } } }

/** Handwriting on a board only grows so far; the same words stand large elsewhere. */
@Composable
private fun Calm(most: Float, content: @Composable () -> Unit) { val d = androidx.compose.ui.platform.LocalDensity.current; CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, d.fontScale.coerceAtMost(most)), content = content) }
private val THREAD = Color(0xFFD5342F)

/** Cork, pictures, slips, and the red threads you tie yourself. */
@Composable
private fun Board(vm: AppViewModel, g: CaseGame, f: CaseFiles.Case) { val type = MaterialTheme.typography; val cs = MaterialTheme.colorScheme; val found = Cases.found(g); val notes = Cases.notes(g); var pick by remember { mutableStateOf<String?>(null) }
    val pins = remember { mutableStateMapOf<String, Offset>() }; var root by remember { mutableStateOf(Offset.Zero) }; fun Modifier.pin(k: String) = onGloballyPositioned { val o = it.positionInRoot(); pins[k] = Offset(o.x + it.size.width / 2f, o.y + 5f) }
    pick?.let { id -> ModalBottomSheet({ pick = null }) { Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) { Slip(Cases.clue(g, id), Modifier.fillMaxWidth()); Text(tr("Zu wem führt der Faden?", "Who does the thread lead to?"), Modifier.padding(top = Gap.s), style = type.titleLarge)
        g.cast.forEachIndexed { i, w -> val on = g.threads[id] == i; Surface(selected = on, onClick = { vm.tieThread(id, i); pick = null }, shape = RoundedCornerShape(18.dp), color = if (on) cs.secondaryContainer else cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.s), verticalAlignment = Alignment.CenterVertically) { vm.wolfFace(w.id)?.let { CharacterAvatar(it, 44.dp) }; Column(Modifier.padding(start = Gap.m)) { Text(w.name, style = type.titleMedium); Text(f.parts[i].trait, style = type.bodySmall, color = cs.onSurfaceVariant) } } } } } } }
    Calm(1.12f) { Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).drawBehind { cork() }.onGloballyPositioned { root = it.positionInRoot() }.padding(Gap.m)) {
        Column(verticalArrangement = Arrangement.spacedBy(Gap.l)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { g.cast.forEachIndexed { i, w -> Column(Modifier.weight(1f).padding(top = if (i % 2 == 0) 0.dp else 14.dp).pin("p$i").graphicsLayer { rotationZ = listOf(-3f, 2f, -1.5f, 3f, -2f)[i] }.background(Color(0xFFF6F0E2), RoundedCornerShape(2.dp)).padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) { vm.wolfFace(w.id)?.let { CharacterAvatar(it, 46.dp) } }; Text(w.name, style = TextStyle(fontFamily = HandFont, fontSize = 16.sp, color = Color(0xFF3B2B1A)), maxLines = 1, overflow = TextOverflow.Ellipsis) } } }
            if (found.isEmpty()) Slip(tr("Noch keine Spuren. Erst das Haus durchsuchen, dann Fäden spannen.", "No traces yet. Search the house first, then tie threads."), Modifier.padding(top = Gap.l), tilt = -1f)
            found.chunked(2).forEachIndexed { r, two -> Row(Modifier.fillMaxWidth().padding(top = if (r == 0) Gap.xl else 0.dp), horizontalArrangement = Arrangement.spacedBy(Gap.m), verticalAlignment = Alignment.Top) { two.forEachIndexed { k, id -> val to = g.threads[id]?.let { Cases.name(g, it) }; Slip(Cases.clue(g, id), Modifier.weight(1f).pin(id).clickable(onClickLabel = tr("Faden spannen", "Tie a thread")) { pick = id }.semantics { if (to != null) contentDescription = tr("Faden zu $to: ", "Thread to $to: ") + Cases.clue(g, id) }, tilt = if ((r + k) % 2 == 0) -1.2f else 1.4f) }; if (two.size == 1) Spacer(Modifier.weight(1f)) } } }
        Canvas(Modifier.matchParentSize()) { val d = Offset(12.dp.toPx(), 12.dp.toPx()); fun at(k: String) = pins[k]?.let { it - root - d }
            g.threads.forEach { (id, i) -> if (id in found) { val a = at(id) ?: return@forEach; val b = at("p$i") ?: return@forEach; val mid = (a + b) / 2f + Offset(0f, 16.dp.toPx()); val p = Path().apply { moveTo(a.x, a.y); quadraticTo(mid.x, mid.y, b.x, b.y) }
                translate(1.5.dp.toPx(), 3.dp.toPx()) { drawPath(p, Color.Black.copy(alpha = 0.35f), style = Stroke(2.dp.toPx())) }; drawPath(p, THREAD, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)) } }
            (found + g.cast.indices.map { "p$it" }).forEach { k -> at(k)?.let { o -> drawCircle(Color.Black.copy(alpha = 0.35f), 5.dp.toPx(), o + Offset(2.dp.toPx(), 3.dp.toPx())); drawCircle(if (k.startsWith("p")) Color(0xFF3C6FB0) else THREAD, 5.dp.toPx(), o); drawCircle(Color.White.copy(alpha = 0.6f), 1.6.dp.toPx(), o - Offset(1.4.dp.toPx(), 1.4.dp.toPx())) } } } } }
    if (found.isNotEmpty()) Text(tr("Tipp einen Zettel an und spann den Faden zu der Person, zu der er passt.", "Tap a slip and tie the thread to the person it fits."), style = type.bodyMedium, color = cs.onSurfaceVariant)
    Text(tr("Was gesagt wurde", "What was said"), Modifier.padding(top = Gap.s), style = type.titleLarge)
    if (notes.isEmpty()) Text(tr("Noch nichts. Fragt man alle nach der Nacht, hat jeder etwas bemerkt.", "Nothing yet. Ask everybody about the night: each of them has noticed something."), style = type.bodyMedium, color = cs.onSurfaceVariant)
    g.cast.indices.forEach { i -> val mine = notes.filter { it.who == i }; if (mine.isNotEmpty()) Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.m)) { vm.wolfFace(g.cast[i].id)?.let { CharacterAvatar(it, 40.dp) }; Column(Modifier.padding(start = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) { Text(g.cast[i].name, style = type.titleMedium)
        mine.forEach { n -> Column { Text(when (n.kind) { "cover" -> tr("Alibi", "Alibi"); "second" -> tr("Neue Ausrede", "New excuse"); "secret" -> tr("Gestanden", "Owned up"); else -> tr("Bemerkt", "Noticed") }, style = type.labelMedium, color = if (n.kind == "second") cs.error else cs.primary); Text(n.text, style = type.bodyMedium) } } } } } } }

private fun DrawScope.cork() { drawRect(Brush.radialGradient(listOf(Color(0xFFB98A55), Color(0xFF8E6237)), Offset(size.width * 0.4f, size.height * 0.3f), size.maxDimension * 0.9f)); val r = kotlin.random.Random(11); val n = (size.width * size.height / 900f).toInt().coerceAtMost(2600)
    repeat(n) { val o = Offset(r.nextFloat() * size.width, r.nextFloat() * size.height); drawCircle((if (r.nextBoolean()) Color(0xFF5E3D1E) else Color(0xFFE0B57E)).copy(alpha = 0.10f + r.nextFloat() * 0.18f), 1.dp.toPx() * (0.5f + r.nextFloat() * 1.1f), o) }
    drawRect(Color(0xFF4A2F18), style = Stroke(10.dp.toPx())); drawRect(Color(0xFF7A5230), Offset(2.dp.toPx(), 2.dp.toPx()), Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()), style = Stroke(1.5.dp.toPx())) }

@Composable
private fun Accuse(vm: AppViewModel, g: CaseGame, f: CaseFiles.Case, yes: (Int) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; var who by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) { Text(tr("Wer war es?", "Who was it?"), style = type.headlineSmall); Text(tr("Es zählt, was am roten Faden hängt. Danach gibt es kein Zurück.", "What counts is what hangs by the red thread. After this there is no way back."), style = type.bodyMedium, color = cs.onSurfaceVariant)
        g.cast.forEachIndexed { i, w -> val n = g.threads.count { it.value == i && it.key in Cases.found(g) }; Surface(selected = who == i, onClick = { who = i }, shape = RoundedCornerShape(18.dp), color = if (who == i) cs.secondaryContainer else cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) { vm.wolfFace(w.id)?.let { CharacterAvatar(it, 48.dp) }
            Column(Modifier.weight(1f).padding(start = Gap.m)) { Text(w.name, style = type.titleMedium); Text(f.parts[i].title, style = type.bodySmall, color = cs.onSurfaceVariant) }; Text(if (n == 0) tr("kein Faden", "no thread") else tr(if (n == 1) "1 Faden" else "$n Fäden", if (n == 1) "1 thread" else "$n threads"), style = type.labelLarge, color = if (n > 0) THREAD else cs.outline) } } }
        Button({ who?.let(yes) }, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = who != null) { Text(who?.let { tr("${Cases.name(g, it)} anklagen · 1 Nachricht", "Accuse ${Cases.name(g, it)} · 1 message") } ?: tr("Wähl jemanden aus", "Choose somebody"), textAlign = TextAlign.Center) } } }

@Composable
private fun LastAct(vm: AppViewModel, g: CaseGame, f: CaseFiles.Case, back: () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val grade = Cases.grade(g); val ctx = LocalContext.current; val busy = vm.isWaiting(Cases.KEY); var film by rememberSaveable(g.seed) { mutableStateOf(false) }; val real = vm.wolfFace(g.cast[g.culprit].id)
    val told = if (g.scene.isEmpty() && !busy) g.copy(scene = Cases.plain(g)) else g
    val set = remember(f.id) { if (near3d(ctx)) walkAs(roomFor(f.rooms[0].name, f.world), f.world) else null }
    if (film && set != null) { CaseFilm(vm, told, set) { film = false }; return }
    Scaffolded(f.title, back, bottom = { Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) { if (!busy && set != null) FilledTonalButton({ film = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Default.Movie, null); Text(tr("Als Filmszene ansehen", "Watch it as a film"), Modifier.padding(start = Gap.s)) }
        Button({ vm.closeCase() }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) { Text(tr("Akte schließen", "Close the file")) } } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            if (busy) { RoomPicture(f, 0, Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(24.dp))); Text(tr("Alle versammeln sich. Niemand setzt sich.", "Everybody gathers. Nobody sits down."), style = StoryText); LinearProgressIndicator(Modifier.fillMaxWidth()) } else {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Text(shown(grade.emoji), fontSize = 44.sp); Text(grade.title, style = type.headlineMedium, textAlign = TextAlign.Center); real?.let { Box(Modifier.padding(top = Gap.m).border(THREAD)) { CharacterAvatar(it, 112.dp) } }; Text(tr("Es war ${Cases.name(g, g.culprit)}", "It was ${Cases.name(g, g.culprit)}"), Modifier.padding(top = Gap.s), style = type.titleLarge); Text(f.parts[g.culprit].title, style = type.labelLarge, color = cs.primary) }
                Text(Cases.deed(g), style = StoryText)
                HorizontalDivider(color = cs.outlineVariant)
                told.scene.forEach { l -> val i = g.cast.indexOfFirst { it.id == l.who }; val c = if (i >= 0) vm.wolfFace(l.who) else null
                    if (l.who == Cases.ME) Surface(Modifier.align(Alignment.End).padding(start = 48.dp), shape = RoundedCornerShape(20.dp, 6.dp, 20.dp, 20.dp), color = cs.primaryContainer) { Text(l.text, Modifier.padding(Gap.m), color = cs.onPrimaryContainer) }
                    else if (c != null) Row(Modifier.padding(end = Gap.l)) { CharacterAvatar(c, 40.dp); Surface(onClick = { vm.speak(c, l.text) }, shape = RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp), color = cs.surfaceContainerHigh, modifier = Modifier.padding(start = Gap.s)) { Column(Modifier.padding(Gap.m)) { Text(g.cast[i].name, style = type.labelLarge, color = cs.primary); Text(renderEmphasis(l.text, cs.onSurfaceVariant)) } } } }
                Text(tr("Die Spuren", "The traces"), Modifier.padding(top = Gap.s), style = type.titleMedium); listOf("t0", "t1", "t2").forEach { t -> val got = t in Cases.found(g); Row(verticalAlignment = Alignment.Top) { Icon(if (got) Icons.Default.PushPin else Icons.Default.VisibilityOff, if (got) tr("Gefunden", "Found") else tr("Übersehen", "Missed"), Modifier.size(20.dp), tint = if (got) THREAD else cs.outline); Text(Cases.clue(g, t).replaceFirstChar(Char::uppercase), Modifier.padding(start = Gap.m), style = type.bodyMedium, color = if (got) cs.onSurface else cs.onSurfaceVariant) } } }
            Spacer(Modifier.height(Gap.l)) } } }
private fun Modifier.border(c: Color) = background(c, CircleShape).padding(4.dp)
