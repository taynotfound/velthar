package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.geometry.Offset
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
import app.velthar.game.Embassies
import app.velthar.game.Quarrels
import app.velthar.ui.street.Climate
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin
import app.velthar.ui.street.Street
import app.velthar.ui.street.near3d
import kotlinx.coroutines.delay

/** Between two places (game/Embassies.kt): the letters, the talks, the treaty, and what came of it. */
@Composable
fun EmbassyScreen(vm: AppViewModel, back: () -> Unit) { val g = vm.profile.parley; if (g == null) Letters(vm, back) else if (g.grade != null) Signed(vm, g, back) else Table(vm, g, back) }

/** The long table stands away from you: one side of it each, and whoever came along beside you. */
internal fun parleySeat(who: String): String = Street.SEAT + when (who) { "a" -> "-1.35/-1.7/0.7"; "b" -> "1.35/-1.7/-0.7"; else -> "-1.6/0.7/2.4" }
private val INK = Color(0xFF3B2B1A); private val PAPER = Color(0xFFF4E7BE)

@Composable
private fun CouncilPicture(modifier: Modifier) = ScenePainting(remember { View(Room.COUNCIL, 0.35f, app.velthar.ui.Weather.CLEAR, "velthar", visualSeed("embassy")) }, modifier)

@Composable
private fun Letters(vm: AppViewModel, back: () -> Unit) = Scaffolded(tr("Gesandtschaft", "The embassy"), back) { pad -> val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val p = vm.profile; val letters = remember(p.villages.size) { vm.parleyLetters() }
    val folk = remember(p.characters) { vm.wolfFolk().sortedByDescending { it.affection } }; var mate by rememberSaveable { mutableStateOf(vm.partner?.id?.takeIf { x -> folk.any { it.id == x } } ?: folk.firstOrNull()?.id.orEmpty()) }
    Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        CouncilPicture(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(24.dp)))
        Text(tr("Man bittet dich, zu vermitteln. Was sie sagen, ist nicht immer, was sie meinen. Acht Gespräche hast du, dann muss ein Vertrag auf den Tisch.", "They ask you to go between them. What they say is not always what they mean. You have eight talks, then a treaty has to be on the table."), style = type.bodyLarge, color = cs.onSurfaceVariant)
        if (folk.isNotEmpty()) { Text(tr("Wer kommt mit?", "Who is coming along?"), style = type.titleMedium); Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { FilterChip(mate.isEmpty(), { mate = "" }, { Text(tr("Allein", "Alone")) }, Modifier.heightIn(min = 48.dp)); folk.forEach { c -> FilterChip(mate == c.id, { mate = c.id }, { Text(shortName(c)) }, Modifier.heightIn(min = 48.dp), leadingIcon = { CharacterAvatar(c, 28.dp) }) } } }
        letters.forEach { l -> val q = Quarrels.of(l.quarrel)!!; fun f(t: String) = Embassies.fill(t, l.a.town, l.b.town)
            Surface(onClick = { vm.openParley(l, mate) }, shape = RoundedCornerShape(6.dp), color = PAPER, contentColor = INK, shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(shown(q.emoji), fontSize = 34.sp); Column(Modifier.padding(start = Gap.m)) { Text(q.title, style = type.titleLarge, color = INK); Text("${l.a.town} · ${l.b.town}", style = type.labelLarge, color = INK.copy(alpha = 0.75f)) } }
                Text(f(q.hook), style = type.bodyLarge, color = INK); Text("${l.a.face} ${l.a.name}, ${l.a.job}\n${l.b.face} ${l.b.name}, ${l.b.job}", style = type.bodyMedium, color = INK.copy(alpha = 0.8f)) } } }
        if (p.treaties.isNotEmpty()) { Text(tr("Deine Verträge", "Your treaties"), Modifier.padding(top = Gap.s), style = type.titleMedium); p.treaties.takeLast(8).reversed().forEach { t -> Text((if (t.grade > 0) "📜 " else "🕯️ ") + "${t.aName} · ${t.bName}: " + Embassies.gradeName(t.grade), style = type.bodyMedium, color = cs.onSurfaceVariant) } }
        Spacer(Modifier.height(Gap.l)) } }

/** A side of the table: who it is, and how far they trust you. */
@Composable
private fun Side(vm: AppViewModel, g: Parley, id: String, modifier: Modifier) { val e = Embassies.side(g, id); val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val on = g.room == id; val busy = vm.isWaiting(Embassies.KEY)
    Surface(selected = on, onClick = { vm.parleyRoom(id) }, enabled = !busy, shape = RoundedCornerShape(18.dp), color = if (on) cs.secondaryContainer else cs.surfaceContainerHigh, modifier = modifier.semantics(mergeDescendants = true) { contentDescription = tr("${e.name} aus ${e.town}, Vertrauen ${e.trust} von ${Embassies.TRUST}", "${e.name} of ${e.town}, trust ${e.trust} of ${Embassies.TRUST}") }) { Column(Modifier.padding(horizontal = 6.dp, vertical = Gap.s), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(e.face, fontSize = 26.sp); Text(e.name.callName(), style = type.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(e.town, style = type.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) { repeat(Embassies.TRUST) { Icon(if (it < e.trust) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, Modifier.size(14.dp), tint = if (it < e.trust) cs.primary else cs.outline) } } } } }

@Composable
private fun Table(vm: AppViewModel, g: Parley, back: () -> Unit) { val e = Embassies; val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val busy = vm.isWaiting(e.KEY); var words by rememberDraft(vm, e.KEY); var paper by rememberSaveable { mutableStateOf(false) }; var quit by remember { mutableStateOf(false) }; val mate = vm.wolfFace(g.mate)?.takeIf { g.mate.isNotEmpty() }
    BackHandler { back() }
    if (quit) SureDialog(tr("Abreisen?", "Leave?"), tr("Der Streit bleibt, wie er ist, und deine Notizen wirfst du weg.", "The quarrel stays as it is, and you throw your notes away."), tr("Abreisen", "Leave"), { quit = false }) { quit = false; vm.closeParley() }
    if (paper) ModalBottomSheet({ paper = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { Draft(vm, g) { paper = false; vm.offerTreaty() } }
    val here = g.said.filter { it.room == g.room }; val turn = here.takeLastWhile { it.who != e.ME }.filter { it.who != e.NOTE }; var voice by remember(g.said.size, g.room) { mutableIntStateOf(0) }; LaunchedEffect(g.said.size, g.room) { if (!allThere && turn.size > 1) while (true) { delay(4600); voice = (voice + 1) % turn.size } }; val talking = turn.getOrNull(voice)
    GameTable(Modifier.fillMaxSize().background(cs.surface)) {
        Box(Modifier.fillMaxSize()) { val sit = (if (g.room == e.ALL) listOf("a", "b") else listOf(g.room)) + listOfNotNull(if (mate != null) e.MATE else null)
            val figures = remember(sit, talking, vm.profile.characters) { listOf(Figure(e.ME, vm.myName, "", Figure.Kind.ME, character = vm.playerCharacter)) + sit.mapNotNull { id -> (if (id == e.MATE) mate else vm.wolfFace(vm.ENVOY + id))?.let { c -> val t = talking?.takeIf { it.who == id }?.text
                Figure(if (id == e.MATE) g.mate else vm.ENVOY + id, shortName(c), parleySeat(id), Figure.Kind.COMPANION, character = c, does = t?.let(app.velthar.ui.street.Gesture::inside), says = t?.let(app.velthar.ai.Voice::spokenPart)?.takeIf { it.isNotBlank() }?.let { x -> if (x.length > 70) x.take(68).substringBeforeLast(' ') + " …" else x }) } } }
            if (vm.streetView) RoomStreet(Room.COUNCIL, Math.floorMod(g.seed.toInt(), 10_000), "velthar", figures, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, {}, {}, {}, playing = true, place = tr("Am runden Tisch", "At the table"), hour = 0.35f, sky = Climate.CLEAR, at = Offset(0f, 2f)) else CouncilPicture(Modifier.fillMaxSize())
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))).statusBarsPadding().padding(start = Gap.xs, end = Gap.xs, top = Gap.xs, bottom = Gap.l), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück, man wartet auf dich", "Back, they will wait"), tint = OnImage) }
                Column(Modifier.weight(1f)) { Text(e.quarrel(g).title, style = type.titleLarge, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis); val left = e.TALKS - g.talks; Text(if (left == 1) tr("Noch 1 Gespräch", "1 talk left") else if (left == 0) tr("Jetzt zählt der Vertrag", "Now it is down to the treaty") else tr("Noch $left Gespräche", "$left talks left"), style = type.bodyMedium, color = OnImageDim, maxLines = 1) }
                IconButton({ quit = true }) { Icon(Icons.Default.Close, tr("Abreisen", "Leave"), tint = OnImage) } } }
        Surface(Modifier.fillMaxWidth(), color = cs.surfaceContainerLow) { Column(Modifier.imePadding().navigationBarsPadding().inHand(0.7f).padding(vertical = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Side(vm, g, "a", Modifier.weight(1f).fillMaxHeight())
                Surface(selected = g.room == e.ALL, onClick = { vm.parleyRoom(e.ALL) }, enabled = !busy, shape = RoundedCornerShape(18.dp), color = if (g.room == e.ALL) cs.secondaryContainer else cs.surfaceContainerHigh, modifier = Modifier.weight(0.8f).fillMaxHeight()) { Column(Modifier.padding(horizontal = 4.dp, vertical = Gap.s), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Icon(Icons.Default.Groups, null, tint = cs.primary); Text(tr("Beide am Tisch", "Both at the table"), style = type.labelLarge, textAlign = TextAlign.Center) } }
                Side(vm, g, "b", Modifier.weight(1f).fillMaxHeight()) }
            // What is said gives way, so that the line you write in is always in sight.
            val conf = androidx.compose.ui.platform.LocalConfiguration.current; val room = (conf.screenHeightDp * 0.7f - 130f - 140f * conf.fontScale.coerceAtLeast(androidx.compose.ui.platform.LocalDensity.current.fontScale)).coerceIn(84f, 230f)
            val scroll = rememberScrollState(); LaunchedEffect(g.said.size, busy, g.room) { withFrameNanos {}; if (busy) scroll.animateScrollTo(scroll.maxValue) else scroll.scrollTo(if (here.isEmpty()) 0 else scroll.maxValue) }
            Column(Modifier.fillMaxWidth().heightIn(max = room.dp).verticalScroll(scroll).padding(horizontal = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                if (here.isEmpty()) { Text(e.fill(g, e.quarrel(g).hook), style = StoryText); Text(if (g.room == e.ALL) tr("Beide hören, was du sagst. Überleg, was du verrätst.", "Both hear what you say. Mind what you give away.") else tr("Unter vier Augen mit ${e.side(g, g.room).name}. Frag, was dahintersteckt.", "Alone with ${e.side(g, g.room).name}. Ask what is behind it."), style = type.bodyMedium, color = cs.onSurfaceVariant) }
                here.takeLast(14).forEach { Line(vm, g, it, mate) }; if (busy) TypingBubble(vm.wolfFace(vm.ENVOY + if (g.room == e.ALL) "a" else g.room), tr("Man überlegt …", "They are thinking …")) }
            if (e.mayTalk(g)) Row(Modifier.padding(horizontal = Gap.m), verticalAlignment = Alignment.CenterVertically) { FilledTonalIconButton({ paper = true }, Modifier.size(56.dp), enabled = !busy) { Icon(Icons.Default.HistoryEdu, tr("Vertrag und Notizen", "Treaty and notes")) }; Spacer(Modifier.width(Gap.s))
                OutlinedTextField(words, { words = it.take(e.LONGEST) }, Modifier.weight(1f), enabled = !busy, placeholder = { Text(if (g.room == e.ALL) tr("Zu beiden …", "To both …") else tr("Zu ${e.side(g, g.room).name.callName()} …", "To ${e.side(g, g.room).name.callName()} …"), maxLines = 1, overflow = TextOverflow.Ellipsis) }, maxLines = 5, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { x -> words = (words.trimEnd() + " " + x).trim().take(e.LONGEST) } })
                Spacer(Modifier.width(Gap.s)); FilledIconButton({ if (vm.parleyTalk(words)) words = "" }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp), enabled = words.isNotBlank() && !busy) { Icon(Icons.AutoMirrored.Filled.Send, tr("Sagen", "Say it")) } }
            else Button({ paper = true }, Modifier.fillMaxWidth().padding(horizontal = Gap.m).heightIn(min = 56.dp), enabled = !busy) { Text(tr("Den Vertrag aufsetzen", "Draw up the treaty")) } } } } }

@Composable
private fun Line(vm: AppViewModel, g: Parley, l: ParleySaid, mate: Character?) { val e = Embassies; val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    if (l.who == e.ME) Box(Modifier.fillMaxWidth().padding(start = 40.dp), contentAlignment = Alignment.CenterEnd) { Surface(shape = RoundedCornerShape(18.dp, 6.dp, 18.dp, 18.dp), color = cs.primaryContainer) { Text(l.text, Modifier.padding(Gap.m), color = cs.onPrimaryContainer) } }
    else if (l.who == e.NOTE) Slip(l.text, Modifier.fillMaxWidth(), tilt = -0.4f)
    else { val c = if (l.who == e.MATE) mate else vm.wolfFace(vm.ENVOY + l.who); Row(Modifier.fillMaxWidth()) { c?.let { CharacterAvatar(it, 34.dp) }; Column(Modifier.padding(start = Gap.s)) { Text((c?.let(::shortName) ?: "?") + if (l.who == e.MATE) tr(" · flüstert", " · whispers") else " · " + e.side(g, l.who).town, style = type.labelLarge, color = cs.primary); Text(renderEmphasis(l.text, cs.onSurfaceVariant), style = type.bodyLarge) } } } }

/** The treaty as it stands: four points, each to be settled one way or another, and what you know by now. */
@Composable
internal fun Draft(vm: AppViewModel, g: Parley, offer: () -> Unit) { val e = Embassies; val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val busy = vm.isWaiting(e.KEY)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Text(tr("Der Vertrag", "The treaty"), style = type.headlineSmall)
        val known = listOf("a", "b").flatMap { e.facts(g, it) }
        if (known.isEmpty()) Text(tr("Noch weißt du nur, was sie laut fordern: alles. Rede mit ihnen, dann füllt sich dein Notizbuch.", "So far you only know what they demand aloud: everything. Talk to them, and your notebook will fill."), style = type.bodyMedium, color = cs.onSurfaceVariant) else known.forEachIndexed { i, x -> Slip(x, Modifier.fillMaxWidth(), tilt = if (i % 2 == 0) -0.4f else 0.4f) }
        e.quarrel(g).points.forEachIndexed { i, p -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Text("${i + 1}. " + e.fill(g, p.name), style = type.titleMedium)
            e.choices(g, i).forEach { c -> val on = g.deal[i] == c; Surface(selected = on, onClick = { vm.parleyDeal(i, c) }, shape = RoundedCornerShape(14.dp), color = if (on) cs.secondaryContainer else cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Row(Modifier.padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) { Icon(if (on) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked, null, Modifier.size(20.dp), tint = if (on) cs.primary else cs.outline); Column(Modifier.padding(start = Gap.m)) { if (c == e.THIRD) Text(tr("Die dritte Lösung", "The third way"), style = type.labelLarge, color = cs.primary); Text(e.clause(g, i, c), style = type.bodyLarge) } } } } } }
        val left = e.OFFERS - g.offers; Button(offer, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = !busy) { Text(tr("Vertrag vorlegen · 1 Nachricht", "Put it on the table · 1 message")) }
        Text(if (left == 1) tr("Das ist der letzte Versuch. Sagt jemand Nein, reisen alle ab.", "This is the last try. If anybody says no, they all go home.") else tr("Noch $left Versuche.", "$left tries left."), Modifier.fillMaxWidth(), style = type.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center) } }

@Composable
private fun Signed(vm: AppViewModel, g: Parley, back: () -> Unit) { val e = Embassies; val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val busy = vm.isWaiting(e.KEY); val told = if (g.scene.isEmpty() && !busy) g.copy(scene = e.plain(g)) else g; val grade = g.grade ?: 0; var film by rememberSaveable(g.seed) { mutableStateOf(false) }; val ctx = androidx.compose.ui.platform.LocalContext.current; val mate = vm.wolfFace(g.mate)?.takeIf { g.mate.isNotEmpty() }
    if (film) { TreatyFilm(vm, told) { film = false }; return }
    Scaffolded(e.quarrel(g).title, back, bottom = { Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) { if (!busy && near3d(ctx)) FilledTonalButton({ film = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Default.Movie, null); Text(tr("Als Filmszene ansehen", "Watch it as a film"), Modifier.padding(start = Gap.s)) }
        Button({ vm.closeParley() }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) { Text(tr("Nach Hause", "Head home")) } } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            if (busy) { CouncilPicture(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(24.dp))); Text(tr("Sie lesen. Eine Feder kratzt, dann hört sie auf. Dann kratzt sie weiter.", "They read. A quill scratches, then stops. Then it goes on scratching."), style = StoryText); LinearProgressIndicator(Modifier.fillMaxWidth()) } else {
                Surface(shape = RoundedCornerShape(6.dp), color = PAPER, contentColor = INK, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(Gap.l), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                    Text("${g.a.town} · ${g.b.town}", style = type.labelLarge, color = INK.copy(alpha = 0.75f)); Text(e.gradeName(grade), style = type.headlineMedium, color = INK, textAlign = TextAlign.Center)
                    if (grade == 0) Text(tr("Alle sind abgereist. Der Streit geht weiter, bis jemand es noch einmal versucht.", "Everybody has gone home. The quarrel goes on until somebody tries again."), style = type.bodyLarge, color = INK, textAlign = TextAlign.Center)
                    else { g.deal.indices.forEach { Text("${it + 1}. " + e.article(g, it) + ".", Modifier.fillMaxWidth(), style = type.bodyLarge, color = INK) }
                        Row(Modifier.fillMaxWidth().padding(top = Gap.s), horizontalArrangement = Arrangement.SpaceEvenly) { listOf(g.a, g.b).forEach { x -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.size(52.dp).background(Color(0xFFA8322A), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) { Text(x.face, fontSize = 24.sp) }; Text(x.name, style = type.labelLarge, color = INK) } } } } } }
                if (grade > 0) Text(tr("Der Vertrag hängt jetzt in beiden Orten aus. Man wird dich dort darauf ansprechen.", "The treaty now hangs in both places. People there will talk to you about it."), style = type.bodyMedium, color = cs.onSurfaceVariant)
                if (grade in 1..2) Text(tr("Mit einer dritten Lösung wäre Freundschaft daraus geworden. Dafür muss man wissen, was beide verschweigen.", "With a third way it would have become friendship. For that one has to know what both keep quiet about.").takeIf { g.deal[0] != e.THIRD } ?: tr("Fast Freundschaft: Einer der kleinen Punkte lag noch quer.", "Almost friendship: one of the small points was still in the way."), style = type.bodyMedium, color = cs.onSurfaceVariant)
                told.scene.forEach { Line(vm, g, ParleySaid("", it.who, it.text), mate) } }
            Spacer(Modifier.height(Gap.l)) } } }
