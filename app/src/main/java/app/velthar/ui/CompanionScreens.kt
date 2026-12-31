package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.border
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*

@Composable
fun CharacterEditor(vm: AppViewModel, id: String?, player: Boolean, back: () -> Unit) {
    var c by androidx.compose.runtime.saveable.rememberSaveable(saver = DraftSaver) { mutableStateOf(id?.let { vm.character(it) } ?: Character(isPlayer = player)) }
    var was by androidx.compose.runtime.saveable.rememberSaveable(saver = DraftSaver) { mutableStateOf(c) }; var leaving by remember { mutableStateOf(false) }
    val leave = { if (c != was) leaving = true else back() }; androidx.activity.compose.BackHandler(c != was) { leaving = true }
    if (leaving) LeaveDialog(if (c.name.isBlank()) null else ({ leaving = false; if (vm.saveCharacter(c)) back() }), { leaving = false; back() }) { leaving = false }
    var idea by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var test by remember { mutableStateOf<Pair<List<AppViewModel.ProbeResult>, String>?>(null) }
    var catVersion by remember { mutableIntStateOf(0) }
    var picking by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    Scaffolded(if (player) tr("Spielfigur", "Player character") else if (id == null) tr("Neuer Begleiter", "New companion") else c.name, leave, actions = {
        if (id != null) Box {
            var menu by remember { mutableStateOf(false) }
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
            DropdownMenu(menu, { menu = false }) {
                if (vm.canShare(c)) {
                    val shared = vm.character(id)?.sharedAs != null
                    DropdownMenuItem({ Text(if (shared) tr("Aus der Community entfernen", "Remove from community") else tr("In der Community teilen", "Share with the community")) },
                        { menu = false; if (shared) vm.unshareCharacter(c) else { if (vm.saveCharacter(c)) was = c; sharing = true } }, leadingIcon = { Icon(Icons.Default.Public, null) })
                }
                DropdownMenuItem({ Text(tr("Als Text kopieren (Export)", "Copy as text (export)")) }, { menu = false; vm.copyCharacter(c) }, leadingIcon = { Icon(Icons.Default.ContentCopy, null) })
                DropdownMenuItem({ Text(tr("Löschen", "Delete")) }, { menu = false; confirmDelete = true }, leadingIcon = { Icon(Icons.Default.Delete, null) })
            }
        }
        IconButton({ if (c.name.isNotBlank() && vm.saveCharacter(c)) back() }) { Icon(Icons.Default.Check, tr("Speichern", "Save")) }
    }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            BusyBar(vm)
            // Header: picture, name, one line – the rest folds into sections.
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                CharacterAvatar(c, 88.dp)
                Spacer(Modifier.width(16.dp))
                FilledTonalButton({ picking = true }, enabled = vm.imageJob == null, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Default.AddAPhoto, null); Spacer(Modifier.width(8.dp)); Text(if (c.portrait == null) tr("Porträt wählen", "Choose portrait") else tr("Porträt ändern", "Change portrait"))
                }
            }
            OutlinedTextField(c.name, { c = c.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Name") })
            OutlinedTextField(c.tagline, { c = c.copy(tagline = it) }, Modifier.fillMaxWidth(), label = { Text(tr("Kurzbeschreibung", "Short description")) })
            if (id == null) {
                // Only for new characters: start from one idea.
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(idea, { idea = it }, Modifier.weight(1f), placeholder = { Text(tr("Idee, z. B. zynische Runenmeisterin mit Schwäche für Gebäck", "Idea, e.g. cynical rune mistress with a weakness for pastries")) },
                        shape = MaterialTheme.shapes.extraLarge, maxLines = 2)
                    Spacer(Modifier.width(8.dp))
                    FilledTonalIconButton({ vm.autoCreateCharacter(idea) { gen -> c = gen.copy(id = c.id, isPlayer = c.isPlayer); catVersion++ } },
                        enabled = idea.isNotBlank() && vm.busy == null, modifier = Modifier.size(56.dp)) { Icon(Icons.Default.AutoAwesome, tr("Mit KI ausfüllen", "Fill with AI")) }
                }
            }
            if (!player) Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ vm.interviewCharacter(c) { out -> c = c.copy(categories = c.categories + ("Interview" to out)); catVersion++ } }, modifier = Modifier.weight(1f),
                    enabled = vm.busy == null && c.name.isNotBlank(), shapes = ButtonDefaults.shapes()) { Text(tr("🎤 Interview", "🎤 Interview")) }
                FilledTonalButton({ vm.stressTest(c) { r, v -> test = r to v } }, modifier = Modifier.weight(1f),
                    enabled = vm.busy == null && c.name.isNotBlank(), shapes = ButtonDefaults.shapes()) { Text(tr("🧪 Testen", "🧪 Test")) }
            }
            Spacer(Modifier.height(8.dp))

            @Composable
            fun field(k: String, lines: Int = 1) = key(k, catVersion) {
                OutlinedTextField(c.categories[k].orEmpty(), { c = c.copy(categories = c.categories + (k to it)) },
                    Modifier.fillMaxWidth().padding(vertical = 2.dp), label = { Text(label(k)) }, minLines = lines)
            }
            val core = listOf("Kernkonzept", "Wunde & innerer Wunsch", "Persönliche Ziele", "Geheimnis", "Aussehen", "Sprechstil & Attitüde", "Marotten & Gesten", "Liebesstil & Bindung")
            val voice = listOf("Beispieldialoge", "Interview")
            ExpandableSection(tr("Kern", "Core"), c.categories["Kernkonzept"]?.takeIf { it.isNotBlank() } ?: tr("Wer, was will sie, was steht im Weg", "Who, what they want, what's in the way"), initiallyOpen = id == null) {
                core.forEach { field(it, if (it == "Kernkonzept" || it == "Aussehen") 2 else 1) }
                if (app.velthar.game.Grown.open && !player && c.kindOf == Kind.HUMAN && !app.velthar.game.Grown.young(c) && !app.velthar.game.Grown.family(c)) { field(CLOSE_KEY, 2)
                    Text(tr("Was sie mag, wenn es nah wird, wie schnell es gehen darf und was tabu ist.", "What they like when it gets close, how fast it may go, and what is off limits.") + Templates.close(c.fromTemplate).let { if (it.isBlank() || c.categories[CLOSE_KEY].orEmpty().isNotBlank()) "" else tr("\nBisher: ", "\nSo far: ") + it }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CloseDraft(c) { c = c.copy(categories = c.categories + (CLOSE_KEY to it)) } }
                OutlinedTextField(c.outfit, { c = c.copy(outfit = it) }, Modifier.fillMaxWidth(), label = { Text("Outfit") })
                if (c.kindOf == Kind.HUMAN) ModPicker(c, vm.profile) { c = it }
                if (!player && c.kindOf == Kind.HUMAN) OwnTaste(c.ownTaste) { on -> c = c.copy(ownTaste = on) }
            }
            ExpandableSection(tr("Stimme", "Voice"), tr("Wie sie klingt, Dialogproben, Interview", "How they sound, sample dialogue, interview")) {
                if (!player) CharacterVoicePicker(vm, c) { v -> c = c.copy(voice = v) }
                if (!player && c.kindOf != Kind.PET) TonguePicker(vm, c.tongue, c.tongueHelp) { g, h -> c = c.copy(tongue = g, tongueHelp = h) }
                if (!player && c.kindOf != Kind.PET && app.velthar.game.Tongues.of(c) == null) DialectPicker(c.speech, c.speechHow) { s, how -> c = c.copy(speech = s, speechHow = how) }
                voice.forEach { field(it, 4) }
            }
            ExpandableSection(tr("Persönlichkeit", "Personality"), tr("${TRAITS.size} Regler", "${TRAITS.size} sliders")) {
                if (!player && c.kindOf != Kind.PET) ShamePicker(c) { n -> c = c.copy(shame = n) }
                TRAITS.forEach { t -> LabeledSlider(t.label, c.traits[t.key] ?: 0, t.min, t.max) { v -> c = c.copy(traits = c.traits + (t.key to v)) } }
            }
            ExpandableSection(tr("Leben & Details", "Life & details"), tr("Job, Hobbys, Essen, Backstory …", "Job, hobbies, food, backstory …")) {
                if (!player) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Kind.ALL.forEach { k -> FilterChip(c.kindOf == k, { c = c.copy(kind = k) }, label = { Text(Kind.emoji(k) + " " + Kind.one(k)) }) }
                    }
                    if (c.kindOf != Kind.PET) PetEditor(c.petOf) { c = c.copy(pet = it) }
                    HomeWorldPicker(c) { c = c.copy(homeWorld = it) }
                }
                key(catVersion) { VicePicker(c.categories[VICES_KEY].orEmpty()) { v -> c = c.copy(categories = c.categories + (VICES_KEY to v)) } }
                CHARACTER_CATEGORIES.filter { it !in core && it !in voice && it != VICES_KEY }.forEach { field(it, if (it == "Backstory") 3 else 1) }
            }
            if (!player) {
                ExpandableSection(tr("Tasche & Beziehung", "Bag & relationship"), tr("${c.items.size} Gegenstände · ${c.playerFacts.size} Fakten über dich", "${c.items.size} items · ${c.playerFacts.size} facts about you")) {
                    InventoryGrid(c, Modifier.fillMaxWidth().padding(bottom = 8.dp))
                    var itemsText by remember { mutableStateOf(c.items.joinToString("\n")) }
                    OutlinedTextField(itemsText, { t -> itemsText = t; c = c.copy(inventory = t.lines().map { it.trim() }.filter { it.isNotEmpty() }) },
                        Modifier.fillMaxWidth(), label = { Text(tr("Gegenstände, einer pro Zeile", "Items, one per line")) }, minLines = 3)
                    var factsText by remember { mutableStateOf(c.playerFacts.joinToString("\n")) }
                    OutlinedTextField(factsText, { t -> factsText = t; c = c.copy(playerFacts = t.lines().map { it.trim() }.filter { it.isNotEmpty() }) },
                        Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(tr("Was die Figur über dich weiß – lösche, was sie vergessen soll", "What they know about you – delete what they should forget")) }, minLines = 2)
                    c.milestones.forEach { Text("✦ $it", style = MaterialTheme.typography.bodySmall) }
                    c.memories.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    SwitchRow(tr("Partnerperson", "Partner"), c.isPartner) { c = c.copy(isPartner = it) }
                    SwitchRow(tr("Verstorben (für Wiederbelebungs-Szenarien)", "Deceased (for resurrection scenarios)"), c.dead) { c = c.copy(dead = it) }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
    if (picking) PortraitPickerSheet(vm, canPaint = vm.canPaint && c.name.isNotBlank(),
        onPaint = { vm.generatePortraitFor(c) { name -> c = c.copy(portrait = name, portraitSource = "generated") } },
        onPick = { name, src -> c = c.copy(portrait = name, portraitSource = src) }, onDismiss = { picking = false })
    if (sharing) ShareCharacterDialog(vm, c) { sharing = false }
    if (confirmDelete && id != null) AlertDialog(onDismissRequest = { confirmDelete = false },
        title = { Text(tr("${c.name} löschen?", "Delete ${c.name}?")) },
        text = { Text(tr("Der Chat und alles, was ihr erlebt habt, geht verloren.", "The chat and everything you shared will be lost.")) },
        confirmButton = { TextButton({ confirmDelete = false; vm.deleteCharacter(id); back() }) { Text(tr("Löschen", "Delete"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text(tr("Abbrechen", "Cancel")) } })
    test?.let { (results, verdict) ->
        AlertDialog(onDismissRequest = { test = null }, confirmButton = { TextButton({ test = null }) { Text("OK") } },
            title = { Text(tr("🧪 Test: ${c.name}", "🧪 Test: ${c.name}")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    results.forEach { r ->
                        Text(r.probe, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                        Text(renderEmphasis(r.answer), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 10.dp))
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(verdict, style = MaterialTheme.typography.bodyMedium)
                }
            })
    }
}

/** For screenshots: a menu that is open right away. */
internal var moreAtOnce = false; internal var handAtOnce = false
/** A quiet line above a group of entries. */
@Composable
private fun MenuHead(text: String) = Text(text, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp).semantics { heading() }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)

@Composable
fun ChatScreen(vm: AppViewModel, id: String, back: () -> Unit, go: (Screen) -> Unit) {
    val c = vm.character(id) ?: run { back(); return }
    val chat = vm.chatFor(id)
    val vowed = remember(chat.messages, c.vows) { app.velthar.game.Promises.lines(chat.messages, c.vows, "assistant") }
    val given = remember(chat.messages, c.promises) { app.velthar.game.Promises.lines(chat.messages, c.promises) }
    var input by remember { mutableStateOf(vm.drafts[id].orEmpty()) }
    var photo by remember { mutableStateOf<String?>(null) }
    val pickPhoto = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.importShown(uri) { photo = it } }
    DisposableEffect(id) { onDispose { photo?.let(vm::forgetPhoto) } }   // chosen but never sent
    LaunchedEffect(input) { vm.draft(id, input) }
    var menuFor by remember { mutableStateOf<Int?>(null) }
    var quote by remember(id) { mutableStateOf<ChatMessage?>(null) }   // the line you are answering
    var hideChat by remember { mutableStateOf(false) }
    var showBag by remember { mutableStateOf(false) }
    var showAlarms by remember { mutableStateOf(false) }
    if (showAlarms) AlarmDialog(vm, c) { showAlarms = false }
    var showReset by remember { mutableStateOf(false) }
    if (showReset) ResetCompanionDialog(vm, id) { showReset = false }
    var clearing by remember { mutableStateOf(false) }
    if (clearing) SureDialog(tr("Chat leeren?", "Clear the chat?"), tr("Alle ${chat.messages.size} Nachrichten verschwinden, auch die Fotos darin. Zuneigung, Erinnerungen und Lieblingsmomente bleiben.", "All ${chat.messages.size} messages go, and the photos in them. Affection, memories and favourite moments stay."), tr("Leeren", "Clear"), { clearing = false }) { vm.clearChat(id) }
    var showSongs by remember { mutableStateOf(false) }
    if (showSongs) SongsSheet(vm, c) { showSongs = false }
    // A song that just arrived plays by itself (once); older ones wait for a tap.
    val newest = chat.messages.lastOrNull()?.takeIf { it.song != null && System.currentTimeMillis() - it.time < 60_000 }
    LaunchedEffect(newest?.song) { if (vm.data.settings.autoPlaySongs) vm.song(newest?.song)?.let { app.velthar.ai.SongPlayer.play(it) } }
    val listState = rememberLazyListState()
    // Opened from the search: go to that place and stay there.
    val place = remember { vm.jump?.takeIf { it.first == id }?.second.also { vm.jump = null } }; var arrived by remember { mutableStateOf(place == null) }
    LaunchedEffect(Unit) { vm.warmUp(); if (place == null) vm.greetOnReturn(id) }
    DisposableEffect(Unit) { vm.focus = id; onDispose { if (vm.focus == id) vm.focus = null; vm.stopSpeaking(); vm.scoreScene("chat:$id", null) } }
    LaunchedEffect(chat.messages.size, vm.data.settings.music) { vm.scoreScene("chat:$id", vm.moodForChat(id)) }
    LaunchedEffect(chat.messages.size, vm.typingFor) {
        if (!arrived) { listState.scrollToItem(place!!.coerceAtMost(chat.messages.size)); arrived = true; return@LaunchedEffect }
        val n = chat.messages.size + 1 + (if (vm.typingFor == id) 1 else 0)
        if (n > 0) listState.animateScrollToItem(n - 1)
    }

    val meeting = remember(c.scene, c.sceneAt) { meetingPlace(c) }; val meetings = remember(chat.messages) { app.velthar.game.Journey.meetings(chat.messages) }
    var within by androidx.compose.runtime.saveable.rememberSaveable(id) { mutableStateOf(withinAtOnce) }; val ground = remember(meeting, c.id, c.homeWorld) { walkAs(meeting, app.velthar.game.Life.mapOf(c).id) }; LaunchedEffect(ground == null) { if (ground == null) within = false }
    val hands = remember(id) { HandsFree() }; var calling by androidx.compose.runtime.saveable.rememberSaveable(id) { mutableStateOf(false) }
    var film by remember(id) { mutableStateOf<ChatMessage?>(null) }
    if (meeting != null && !within && film == null) HearScene(vm, meeting, "velthar", weatherFor(c.scene), rememberNight(), 2)

    // The chat happens in front of them: their portrait fills the screen behind the words, blurred and dimmed.
    Box(Modifier.fillMaxSize()) {
    ChatBackdrop(c, sharp = hideChat)
    var round by remember { mutableStateOf(false) }; if (round) NewCampfireDialog(vm, listOf(id), { round = false }) { g -> round = false; go(Screen.Group(g)) }
    var writing by remember { mutableStateOf(false) }; var letter by rememberDraft(vm, "letter:$id")
    var card by remember { mutableStateOf(false) }; var out by remember { mutableStateOf(false) }; var asPlay by remember { mutableStateOf(false) }
    if (out) ModalBottomSheet({ out = false }, sheetState = rememberModalBottomSheetState(true)) { DateCard(c, vm.playerCharacter, vm.myName, app.velthar.game.Dates.open(app.velthar.game.Grown.cast(vm.profile, listOf(c), vm.chatFor(id).messages)), app.velthar.game.Dates.suited(app.velthar.game.Dates.plays(app.velthar.game.Grown.cast(vm.profile, listOf(c), vm.chatFor(id).messages)), vm.profile.filters, c), playing = asPlay, overview = asPlay, onKeep = vm::keepPlay, onDrop = { vm.dropPlay(it) }, been = { app.velthar.game.Dates.before(vm.chatFor(id).messages, it) != null }, both = if (c.affection >= 40) app.velthar.game.Embers.sharedNames(vm.profile.filters, c) else emptyList(), own = vm.profile.jar, onOwn = { l -> vm.updateProfile { it.copy(jar = l) } }, wishes = vm.profile.filters, onDice = { d -> vm.updateProfile { it.copy(filters = it.filters.copy(dice = d)) } }) { plan, words -> if (vm.askOut(id, plan, words)) out = false } }
    var tale by remember { mutableStateOf(false) }; if (tale) ModalBottomSheet({ tale = false }, sheetState = rememberModalBottomSheetState(true)) { TaleCard(vm.profile, c) { input = it; tale = false } }
    if (card) ModalBottomSheet({ card = false }, sheetState = rememberModalBottomSheetState(true)) { QuestionCard(c) { q, a -> if (vm.sendToCompanion(id, a, quote = q)) card = false } }
    if (writing) ModalBottomSheet({ writing = false }, sheetState = rememberModalBottomSheetState(true)) { LetterDesk(shortName(c), vm.playerName.orEmpty(), letter, { letter = it }, remember { app.velthar.game.Embers.starts(app.velthar.game.Grown.cast(vm.profile, listOf(c)), c, vm.chatFor(id).messages, java.time.LocalDate.now().toEpochDay()) }) { if (vm.sendToCompanion(id, tr("*Ich gebe dir einen Brief.*", "*I hand you a letter.*"), letter = letter)) { letter = ""; writing = false } } }
    var spells by remember { mutableStateOf(false) }; if (spells) LearnSpellSheet(vm, c) { spells = false }
    var lending by remember { mutableStateOf(false) }; if (lending) LendSheet(vm, c) { lending = false }
    Scaffolded(shortName(c), back, actions = {
        if (c.canDm && !c.dead) IconButton({ calling = true }, enabled = !vm.isWaiting(id)) { Icon(Icons.Default.Videocam, tr("Anrufen", "Call")) }
        IconButton({ showBag = true }) {
            BadgedBox(badge = { if (c.items.isNotEmpty()) Badge { Text("${c.items.size}") } }) { Icon(Icons.Default.Backpack, tr("Inventar", "Inventory")) }
        }
        Box {
            var menu by remember { mutableStateOf(moreAtOnce) }
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
            DropdownMenu(menu, { menu = false }) {
                // The two that must be quick come first and never scroll away.
                Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("🟡" to tr("Langsamer", "Slower"), "🔴" to tr("Stopp", "Stop")).forEach { (s, n) -> FilledTonalButton({ menu = false; vm.sendToCompanion(id, s) }, contentPadding = PaddingValues(horizontal = 14.dp), shapes = ButtonDefaults.shapes()) { Text("$s $n") } } }
                MenuHead(tr("Zusammen", "Together"))
                if (c.canDm) { val may = app.velthar.game.Venture.may(chat.messages)
                    DropdownMenuItem({ Column { Text(tr("Zusammen aufbrechen", "Set out together")); Text(if (may) tr("Aus eurem Gespräch wird ein Abenteuer · 1 Nachricht", "Your talk becomes an adventure · 1 message") else tr("Redet erst ein bisschen miteinander", "Talk a little first"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                        { menu = false; vm.startVenture(id) }, enabled = may && !vm.isWaiting(id) && !vm.isWaiting(app.velthar.game.Venture.key(id)), leadingIcon = { Icon(Icons.Default.Explore, null) }) }
                if (c.canDm && !c.dead && c.kindOf != app.velthar.data.Kind.PET) DropdownMenuItem({ Text(tr("Etwas spielen", "Play a game")) }, { menu = false; go(Screen.Games(listOf(id))) }, leadingIcon = { Text("🎲") })
                if (c.canDm) DropdownMenuItem({ Column { Text(tr("Freihändig reden", "Talk hands-free")); Text(tr("Sprechen statt tippen", "Speak instead of typing"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, { menu = false; hands.listen() }, enabled = !vm.isWaiting(id), leadingIcon = { Icon(Icons.Default.Headphones, null) })
                if (c.canDm && !c.dead && c.kindOf != app.velthar.data.Kind.PET) DropdownMenuItem({ Column { Text(tr("Zauber lernen", "Learn magic")); Text(tr("Ein Spruch für deine Abenteuer", "A spell for your adventures"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, { menu = false; spells = true }, leadingIcon = { Icon(Icons.Default.AutoFixHigh, null) })
                if (c.canDm && !c.dead && c.kindOf != app.velthar.data.Kind.PET) DropdownMenuItem({ Column { Text(tr("Buch verleihen", "Lend a book")); Text(vm.lentTo(id)?.let { l -> tr("Liest »${l.title}«: ${app.velthar.game.Reading.percent(l)} %", "Reading \"${l.title}\": ${app.velthar.game.Reading.percent(l)} %") } ?: tr("Und dann redet ihr darüber", "And then you talk about it"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } }, { menu = false; lending = true }, leadingIcon = { Icon(Icons.Default.MenuBook, null) })
                DropdownMenuItem({ Text(tr("Szene malen", "Paint scene")) }, { menu = false; vm.generateChatScene(id) }, enabled = vm.imageJob == null, leadingIcon = { Icon(Icons.Default.Brush, null) })
                MenuHead(shortName(c))
                DropdownMenuItem({ Text(if (hideChat) tr("Zurück zum Chat", "Back to chat") else tr("Charakterkarte", "Character card")) }, { menu = false; hideChat = !hideChat },
                    leadingIcon = { Icon(Icons.Default.Badge, null) })
                DropdownMenuItem({ Text(tr("Wo ist ${shortName(c)}? (Karte)", "Where is ${shortName(c)}? (map)")) }, { menu = false; go(Screen.LifeMap(id)) }, leadingIcon = { Icon(Icons.Default.Map, null) })
                if (app.velthar.ai.Chiptune.canCompose(c) || vm.songsBy(id).isNotEmpty())
                    DropdownMenuItem({ Text(tr("${shortName(c)}s Lieder", "${shortName(c)}'s songs") + vm.songsBy(id).size.takeIf { it > 0 }?.let { " ($it)" }.orEmpty()) },
                        { menu = false; showSongs = true }, leadingIcon = { Icon(Icons.Default.MusicNote, null) })
                DropdownMenuItem({ Text(tr("Chronik", "Chronicle")) }, { menu = false; go(Screen.Chronicle(id)) }, leadingIcon = { Icon(Icons.Default.Timeline, null) })
                if (c.canDm && c.kindOf != app.velthar.data.Kind.PET) DropdownMenuItem({ Text(tr("Lebensbuch", "Life book")) }, { menu = false; if (vm.profile.lifeBook?.keeper == id) vm.lifeBookListens(true) else go(Screen.LifeBook) }, leadingIcon = { Icon(Icons.Default.EditNote, null) })
                if (c.canDm && !c.dead) DropdownMenuItem({ Text(tr("Wecker", "Wake-up alarm")) }, { menu = false; showAlarms = true }, leadingIcon = { Icon(Icons.Default.Alarm, null) })
                DropdownMenuItem({ Text(tr("Bearbeiten", "Edit")) }, { menu = false; go(Screen.EditCharacter(id)) }, leadingIcon = { Icon(Icons.Default.Edit, null) })
                MenuHead(tr("Dieser Chat", "This chat"))
                DropdownMenuItem({ Text(if (vm.data.settings.autoRead) tr("Vorlesen aus", "Stop reading aloud") else tr("Automatisch vorlesen", "Read replies aloud")) },
                    { menu = false; if (vm.data.settings.autoRead) vm.stopSpeaking(); vm.updateSettings { s -> s.copy(autoRead = !s.autoRead) } },
                    leadingIcon = { Icon(if (vm.data.settings.autoRead) Icons.Default.VolumeOff else Icons.Default.VolumeUp, null) })
                DropdownMenuItem({ Text(if (vm.data.settings.music) tr("Musik aus", "Music off") else tr("Musik an", "Music on")) },
                    { menu = false; vm.toggleMusic("chat:$id", vm.moodForChat(id)) }, leadingIcon = { Icon(if (vm.data.settings.music) Icons.Default.MusicOff else Icons.Default.MusicNote, null) })
                if (meeting != null) { SceneSoundItem(vm) { menu = false }; val shows = vm.data.settings.sceneBanner
                    DropdownMenuItem({ Text(if (shows) tr("Bild des Orts ausblenden", "Hide the picture of the place") else tr("Bild des Orts zeigen", "Show the picture of the place")) }, { menu = false; vm.updateSettings { it.copy(sceneBanner = !shows) } }, leadingIcon = { Icon(Icons.Default.Landscape, null) }) }
                DropdownMenuItem({ Text(tr("Als Erinnerung speichern", "Save as memory")) }, { menu = false; vm.memorize(id) }, leadingIcon = { Icon(Icons.Default.Bookmark, null) })
                DropdownMenuItem({ Text(tr("Chat leeren", "Clear chat")) }, { menu = false; clearing = true }, enabled = chat.messages.isNotEmpty(), leadingIcon = { Icon(Icons.Default.DeleteSweep, null) })
                DropdownMenuItem({ Text(tr("Ganz von vorn (alles vergessen)", "Start over (forget everything)"), color = MaterialTheme.colorScheme.error) }, { menu = false; showReset = true },
                    leadingIcon = { Icon(Icons.Default.RestartAlt, null, tint = MaterialTheme.colorScheme.error) })
            }
        }
    }, titleIcon = {
        // Profile picture: tap to flip between the chat and the character card.
        Box(Modifier.clickable { hideChat = !hideChat }) { CharacterAvatar(c, 38.dp) }
    }, bottom = {
        // The character card is for looking, not typing: the chat bar only belongs to the chat.
        if (hideChat) Unit else if (!c.canDm) Surface(Modifier.fillMaxWidth().padding(12.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            // Met in a story: no texting strangers. The way in is adventures together.
            Column(Modifier.padding(16.dp)) {
                Text(tr("🌫️ ${shortName(c)} kennt dich noch kaum", "🌫️ ${shortName(c)} barely knows you yet"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Ihr habt euch in »${c.metIn ?: "einer Story"}« getroffen. Nimm ${shortName(c)} auf Abenteuer mit – ab Zuneigung $DM_UNLOCK_AFFECTION schreibt ${shortName(c)} dir (jetzt: ${c.affection}).",
                    "You met in \"${c.metIn ?: "a story"}\". Take ${shortName(c)} on adventures – from affection $DM_UNLOCK_AFFECTION on, ${shortName(c)} will text you (now: ${c.affection})."),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        } else Column(Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(androidx.compose.ui.graphics.Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.92f)), endY = 120f))) {
            SpeechBar(vm)
            BusyBar(vm, compact = vm.typingFor == id)
            // A live lesson runs in this chat: say so, and offer the way out.
            vm.profile.lesson?.takeIf { it.charId == id }?.let { l ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("📚 Lerneinheit: ${l.topic}", "📚 Lesson: ${l.topic}"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    TextButton({ vm.endLesson() }) { Text(tr("Beenden", "End")) }
                }
            }
            PracticeBar(vm, c, chat)
            LifeBookBar(vm, id) { go(Screen.LifeBook) }
            VentureBar(vm, c, chat, calm = input.isBlank() && photo == null) { go(Screen.Play(it)) }
            TrainingAsk(vm, id) { go(Screen.Training) }
            val waiting = vm.isWaiting(id)
            // The last message got no answer (error, cancel, app closed): fetch it – free, and gone once it's there.
            if (vm.missingReply(id)) FilledTonalButton({ vm.fetchMissingReply(id) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Default.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                Text(tr("Antwort von ${shortName(c)} holen", "Get ${shortName(c)}'s reply"))
            }
            // Talk turned to another companion: they can drop in – a group pops up and fades again when it's quiet.
            if (!waiting) vm.pullInCandidates(id).takeIf { it.isNotEmpty() }?.let { others ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    others.forEach { o ->
                        AssistChip({ vm.pullIn(id, o.id)?.let { g -> go(Screen.Group(g)) } },
                            label = { Text(tr("🔥 ${shortName(o)} dazuholen", "🔥 Bring ${shortName(o)} in")) }, shape = RoundedCornerShape(18.dp))
                    }
                }
            }
            // An empty chat gets three ways in, so the first line isn't a blank page.
            val ideas = chat.ideas.ifEmpty { if (chat.messages.isEmpty()) if (c.kindOf == Kind.PET) listOf(tr("*Ich gehe in die Hocke und halte dir die Hand hin.*", "*I crouch down and hold out my hand.*"), tr("*Ich lege dir etwas Leckeres hin.*", "*I put down something tasty for you.*"), tr("Na, wer bist du denn?", "Well, who are you?")) else listOf(
                tr("*Ich setze mich zu dir.* Hi. Was machst du gerade?", "*I sit down next to you.* Hi. What are you up to?"),
                tr("Erzähl mir was über dich, ${shortName(c)}.", "Tell me something about you, ${shortName(c)}."),
                tr("*Ich winke dir von weitem zu.*", "*I wave at you from afar.*")) else emptyList() }
            if (input.isBlank() && !waiting && app.velthar.game.Grown.sensual(vm.profile) && remember(chat.messages) { !app.velthar.game.Grown.barred(chat.messages) }) { val safe = vm.profile.filters.safeword; val on = remember(chat.messages, safe) { app.velthar.game.Dates.running(chat.messages, safe) }; val over = remember(chat.messages) { app.velthar.game.Dates.justOver(chat.messages) }
                PlayBar(on, over, vm.profile.filters.likes, { m -> vm.updateProfile { it.copy(filters = it.filters.copy(likes = m)) } }) { vm.sendToCompanion(id, app.velthar.game.Dates.OVER) }
                if (remember(chat.messages, safe) { app.velthar.game.Dates.running(chat.messages, safe, least = 2) }?.id == app.velthar.game.Menu.ID) FilledTonalButton({ vm.sendToCompanion(id, app.velthar.game.Menu.NEXT) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(horizontal = Gap.m).heightIn(min = 48.dp)) { Text(tr("🍽️ Nächster Gang", "🍽️ Next course")) }
                if (remember(chat.messages, safe) { app.velthar.game.Dates.running(chat.messages, safe, least = 1) }?.id == app.velthar.game.Dice.ID) FilledTonalButton({ vm.rollDice(id) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(horizontal = Gap.m).heightIn(min = 48.dp)) { Text(tr("🎲 Würfeln", "🎲 Roll")) } }
            // Stays while something is being written: it belongs to the message that is on its way.
            if (!waiting) { val f = remember(vm.profile, chat.messages) { app.velthar.game.Grown.cast(vm.profile, listOf(c), chat.messages) }; val scene = remember(chat.messages, f.filters, c.affection) { app.velthar.game.Embers.scene(chat.messages, f, c) }
                // One game at a time: while somebody is looking for something on somebody's skin, the presents wait, and on a low screen the coats do, too.
                var seeking by remember(id) { mutableStateOf(false) }; val near = app.velthar.game.Spot.may(f, c); val hunt = remember(chat.messages, near) { if (near) app.velthar.game.Spot.hunt(chat.messages, c, f.filters.safeword)?.takeIf { !it.over } else null }
                val held = remember(chat.messages, near) { if (near) app.velthar.game.Hold.state(chat.messages, c, f.filters.safeword) else null }
                val traced = remember(chat.messages, near) { if (near) app.velthar.game.Trace.state(chat.messages, c, f.filters.safeword) else null }
                val candid = remember(chat.messages, near) { if (near) app.velthar.game.Candor.state(chat.messages, c, f.filters.safeword) else null }
                val blind = remember(chat.messages, near) { if (near) app.velthar.game.Blind.state(chat.messages, c, f.filters.safeword) else null }
                val dice = remember(chat.messages, near) { if (near) app.velthar.game.Tumble.state(chat.messages, f.filters.safeword) else null }
                val waltz = remember(chat.messages, near) { if (near) app.velthar.game.Waltz.state(chat.messages, f.filters.safeword) else null }
                val reign = remember(chat.messages, near) { if (near) app.velthar.game.Reign.state(chat.messages, f.filters.safeword, app.velthar.game.Reign.own(f, c)) else null }
                val looking = reign != null || waltz != null || dice != null || blind != null || candid != null || traced != null || held != null || near && (hunt != null || !c.spotKnown && (scene && seeking || remember(chat.messages) { app.velthar.game.Spot.tried(chat.messages).isNotEmpty() })); val low = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenHeightDp / it.fontScale < 700 }
                if (!scene && app.velthar.game.Tryst.may(f, c)) app.velthar.game.Tryst.line(c.tryst, java.time.LocalDate.now().toEpochDay(), vm.hourNow())?.let { l -> TrystBar(l, c.tryst!!, app.velthar.game.Tryst.preps(vm.profile, c), shortName(c), onPrep = { vm.prepare(id, it) }) { vm.callOff(id) } }
                if (!scene && app.velthar.game.Tryst.may(f, c)) app.velthar.game.Wear.line(c.tryst, shortName(c), java.time.LocalDate.now().toEpochDay(), vm.hourNow())?.let { Text(it, Modifier.padding(horizontal = Gap.m, vertical = Gap.xs), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (!scene && input.isBlank() && c.nights.isNotEmpty()) remember(chat.messages, c.nights, c.tryst) { app.velthar.game.Nights.rematch(c, chat.messages, f, vm.hourNow()) }?.let { (says, ways) -> Ways(says, ways) { input = it } }
                if (!scene && input.isBlank() && app.velthar.game.Tryst.may(f, c)) app.velthar.game.Wear.kept(c.tryst, java.time.LocalDate.now().toEpochDay(), vm.hourNow()).let { w -> if (w.isNotEmpty()) Ways(tr("🤝 Und die Bedingung von ${shortName(c)}?", "🤝 And the condition ${shortName(c)} made?"), w) { input = it } }
                if (!scene && input.isBlank()) app.velthar.game.Wear.asks(c.tryst, vm.profile, c, java.time.LocalDate.now().toEpochDay(), vm.hourNow()).let { w -> if (w.isNotEmpty()) WearBar(shortName(c), w) { input = it } }
                if (input.isBlank() && !looking && app.velthar.game.Tryst.may(f, c)) app.velthar.game.Tryst.secret(c.tryst, shortName(c), java.time.LocalDate.now().toEpochDay(), vm.hourNow())?.let { (l, b, w) -> LateBar(w, l, b) { input = it } }
                if (input.isBlank() && !looking && app.velthar.game.Tryst.may(f, c)) app.velthar.game.Tryst.hand(c.tryst, java.time.LocalDate.now().toEpochDay(), vm.hourNow()).takeIf { it.isNotEmpty() }?.let { h -> HandBar(h, app.velthar.game.Tryst.preps(vm.profile, c).toMap()) { input = it } }
                if (input.isBlank()) remember(chat.messages, c.dead) { app.velthar.game.Amends.hurt(chat.messages, c) }?.let { Ways(app.velthar.game.Amends.says(it), app.velthar.game.Amends.ways(it)) { l -> input = l } }
                if (input.isBlank() && remember(chat.messages) { app.velthar.game.Dates.justOver(chat.messages) } == null) AfterBar(vm, remember(chat.messages) { app.velthar.game.Embers.sitting(chat.messages) }, f, listOf(c))
                if (input.isBlank() && !(looking && low) && remember(chat.messages, f.filters, c.affection) { c.affection >= 40 && app.velthar.game.Embers.tender(app.velthar.game.Embers.sitting(chat.messages), f) != app.velthar.game.Embers.At.NONE }) SofarBar(remember(chat.messages) { app.velthar.game.Sofar.read(app.velthar.game.Embers.sitting(chat.messages)) }, shortName(c)) { input = it }
                if (reign != null) { if (input.isBlank() && chat.messages.last().role != "user") ReignBar(c, reign) { input = it } }
                else if (waltz != null) { if (input.isBlank()) WaltzBar(vm, c, waltz) { input = it } }
                else if (dice != null) { if (input.isBlank()) TumbleBar(vm, c, dice) { input = it } }
                else if (blind != null) { if (input.isBlank()) BlindBar(c, blind, vm.data.settings.haptics) { input = it } }
                else if (traced != null) { if (input.isBlank()) TraceBar(c, traced, vm.data.settings.haptics) { input = it } }
                else if (candid != null) { if (input.isBlank()) CandorBar(c, candid) { input = it } }
                else if (held == null && near && input.isBlank() && remember(chat.messages, c.owed) { chat.messages.lastOrNull()?.role == "assistant" && app.velthar.game.Owe.due(c, chat.messages) != null }) app.velthar.game.Owe.due(c, chat.messages)?.let { o -> Ways(tr("📜 ${shortName(c)} löst deinen Schuldschein ein.", "📜 ${shortName(c)} is calling in your note."), app.velthar.game.Owe.replies(o)) { input = it } }
                else if (held == null && near && input.isBlank() && remember(chat.messages) { chat.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Blind.offered(it.text) } == true }) Ways(tr("🙈 ${shortName(c)} versteckt etwas hinter dem Rücken.", "🙈 ${shortName(c)} is hiding something."), app.velthar.game.Blind.replies()) { input = it }
                else if (held == null && near && input.isBlank() && remember(chat.messages) { chat.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Tumble.offered(it.text) } == true }) Ways(tr("🎲 ${shortName(c)} hat zwei Würfel dabei.", "🎲 ${shortName(c)} has brought two dice."), app.velthar.game.Tumble.replies()) { input = it }
                else if (held == null && near && input.isBlank() && remember(chat.messages) { chat.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Waltz.offered(it.text) } == true }) Ways(tr("🎶 ${shortName(c)} will mit dir tanzen.", "🎶 ${shortName(c)} wants to dance with you."), app.velthar.game.Waltz.replies()) { input = it }
                else if (held == null && near && input.isBlank() && remember(chat.messages) { chat.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Reign.offered(it.text) } == true }) Ways(tr("👑 ${shortName(c)} hat eine Münze in der Hand.", "👑 ${shortName(c)} is holding a coin."), app.velthar.game.Reign.replies()) { input = it }
                else if (held == null && near && input.isBlank() && remember(chat.messages) { chat.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Candor.offered(it.text) } == true }) Ways(tr("🗝️ ${shortName(c)} will etwas wissen.", "🗝️ ${shortName(c)} wants to know something."), app.velthar.game.Candor.replies()) { input = it }
                else if (held == null && near && input.isBlank() && remember(chat.messages) { chat.messages.lastOrNull()?.let { it.role == "assistant" && app.velthar.game.Hold.dared(it.text) } == true }) Ways(tr("😏 ${shortName(c)} fordert dich heraus.", "😏 ${shortName(c)} dares you."), app.velthar.game.Hold.replies(shortName(c))) { input = it }
                else if (held != null) { if (input.isBlank()) HoldBar(c, held) { input = it } } else if (looking && input.isBlank()) SpotBar(c, chat.messages, hunt) { input = it; seeking = false }
                if (scene && input.isBlank() && "after" !in app.velthar.game.Embers.chosen(vm.steering[id]) && remember(chat.messages, f.filters) { app.velthar.game.Embers.ending(app.velthar.game.Embers.sitting(chat.messages), f.filters) }) LateBar(app.velthar.game.Sofar.notYet()) { input = it }
                if (scene) CueBar(vm, vm.steering[id], c, vm.pinned[id], { vm.pin(id, it) }, if (near && !looking) spotWays(c, { seeking = true }, app.velthar.game.Embers.never(f.filters, c)) { input = it } else emptyList()) { k -> if (k == null) vm.steering.remove(id) else vm.steering[id] = k } }
            if (input.isBlank() && !waiting && remember(chat.messages, vm.profile) { app.velthar.game.Pickup.open(chat.messages, app.velthar.game.Grown.cast(vm.profile, listOf(c), chat.messages), c) }) FilledTonalButton({ vm.sendToCompanion(id, app.velthar.game.Pickup.LINE) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(horizontal = Gap.m).heightIn(min = 48.dp)) { Text(tr("🌙 Da weitermachen, wo ihr wart", "🌙 Go on where you left off")) }
            if (input.isBlank() && !waiting) remember(chat.messages, vm.profile) { vm.offeredBy(id) }?.let { o -> FilledTonalButton({ vm.askOut(id, o, app.velthar.game.Dates.yes(o)) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(horizontal = Gap.m).heightIn(min = 48.dp)) { Text(tr("Ja: ", "Yes: ") + o.title) } }
            if (input.isBlank() && !waiting && c.canDm && remember(chat.messages) { app.velthar.game.Embers.wrote(chat.messages, c) }) FilledTonalButton({ writing = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(horizontal = Gap.m).heightIn(min = 48.dp)) { Icon(Icons.Default.Mail, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Zurückschreiben", "Write back")) }
            if (input.isBlank() && !waiting) remember(chat.messages.size, vm.profile.rounds.size, vm.profile.wishOff) { vm.gameWish(id)?.takeIf { app.velthar.game.Nights.rematch(c, chat.messages, app.velthar.game.Grown.cast(vm.profile, listOf(c), chat.messages), vm.hourNow()) == null } }?.let { g -> WishBar(c, g, java.time.LocalDate.now().toEpochDay(), { vm.notNow(id) }) { vm.notNow(id); go(wished(g, id)) } }
            Quietly(vm, "chat", tr("Du kannst einfach drauflosschreiben. *Sternchen* machen aus Worten eine Handlung, und unter ＋ liegt noch mehr.", "Just write whatever comes to mind. *Asterisks* turn words into an action, and there is more under ＋."), chat.messages.size to input, done = chat.messages.count { it.role == "user" } >= 3, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            if (input.isBlank() && !waiting) IdeaChips(ideas, enabled = !waiting, onSend = { vm.sendToCompanion(id, it) }, onEdit = { input = it })
            // A photo to show: it waits above the line until it's sent, with a word on where it goes.
            quote?.let { q -> QuoteBar(if (q.role == "user") tr("Du", "You") else shortName(c), app.velthar.game.Reacts.quoteOf(q)) { quote = null } }
            photo?.let { name -> PhotoToShow(name, shortName(c)) { vm.forgetPhoto(name); photo = null } }
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(tr("Schreib etwas… *Handlung*", "Write something… *action*")) }, maxLines = 7, shape = MaterialTheme.shapes.extraLarge,
                    colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f), unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant),
                    leadingIcon = if (photo == null) ({ Box { var hand by remember { mutableStateOf(handAtOnce) }
                        IconButton({ hand = true }) { Icon(Icons.Default.Add, tr("Etwas geben", "Hand something over"), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        DropdownMenu(hand, { hand = false }) {
                            DropdownMenuItem({ Text(tr("Brief schreiben", "Write a letter")) }, { hand = false; writing = true }, leadingIcon = { Icon(Icons.Default.Mail, null) }, enabled = !waiting)
                            if (c.kindOf != app.velthar.data.Kind.PET && vm.profile.lesson?.charId != id) DropdownMenuItem({ Column { Text(tr("Zusammen ausgehen", "Go out together")); Text(tr("Du suchst den Ort aus", "You pick the place"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, { hand = false; asPlay = false; out = true }, leadingIcon = { Text("🏮") })
                            if (c.kindOf != app.velthar.data.Kind.PET && vm.profile.lesson?.charId != id && remember(vm.profile, chat.messages) { app.velthar.game.Dates.plays(app.velthar.game.Grown.cast(vm.profile, listOf(c), chat.messages)).isNotEmpty() }) DropdownMenuItem({ Column { Text(tr("Rollenspiel für zwei", "Role play for two")); Text(tr("Ab 18: Spiele, Rollen, eigene Ideen", "From 18: games, roles, your own ideas"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, { hand = false; asPlay = true; out = true }, leadingIcon = { Text("🎭") })
                            if (c.kindOf != app.velthar.data.Kind.PET && vm.profile.lesson?.charId != id) DropdownMenuItem({ Column { Text(tr("Eine Frage für uns beide", "A question for us both")); Text(tr("Ihr beantwortet sie euch gegenseitig", "You answer it for each other"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, { hand = false; card = true }, leadingIcon = { Icon(Icons.Default.QuestionAnswer, null) }, enabled = !waiting)
                            if (vm.profile.lesson?.charId != id && remember(vm.profile.stories) { app.velthar.game.Tales.open(vm.profile).isNotEmpty() }) DropdownMenuItem({ Column { Text(tr("Von einem Abenteuer erzählen", "Tell of an adventure")); Text(tr("Was du erlebt hast, in deinen Worten", "What you lived through, in your words"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, { hand = false; tale = true }, leadingIcon = { Text("📖") })
                            if (c.canDm && !c.dead && c.kindOf != app.velthar.data.Kind.PET && vm.profile.characters.count { !it.isPlayer && !it.dead && it.canDm } >= 2) DropdownMenuItem({ Column { Text(tr("Andere dazuholen", "Bring in others")); Text(tr("Gruppenchat mit bis zu vier", "Group chat with up to four"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, { hand = false; round = true }, leadingIcon = { Icon(Icons.Default.Groups, null) })
                            if (vm.canShowPhotos) DropdownMenuItem({ Text(tr("Foto zeigen", "Show a photo")) }, { hand = false; pickPhoto.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }, leadingIcon = { Icon(Icons.Default.AddAPhoto, null) }) } }
                    }) else null,
                    trailingIcon = { VoiceInputButton { said -> input = (input.trimEnd() + " " + said).trim() } })
                Spacer(Modifier.width(8.dp))
                // Empty field + a conversation going: the button lets the character carry on by themselves.
                val carryOn = input.isBlank() && photo == null && quote == null && chat.messages.lastOrNull { it.role != "image" }?.role == "assistant"
                FilledIconButton({ if (carryOn) vm.continueCompanion(id) else if (vm.sendToCompanion(id, input.trim(), photo, quote?.let(app.velthar.game.Reacts::quoteOf))) { input = ""; photo = null; quote = null } }, shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(56.dp), enabled = (input.isNotBlank() || carryOn || photo != null) && !waiting) {
                    if (carryOn) Icon(Icons.Default.FastForward, tr("Weiter erzählen lassen", "Let them go on"))
                    else Icon(Icons.AutoMirrored.Filled.Send, tr("Senden", "Send"))
                }
            }
        }
    }) { pad ->
        if (hideChat) {
            Box(Modifier.padding(pad).fillMaxSize().padding(horizontal = Gap.l), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    var picking by remember { mutableStateOf(false) }
                    // The card opens on them: the portrait as a tall window, name and look written on it.
                    PortraitWindow(c, Modifier.fillMaxWidth().height(400.dp)) {
                        Text(c.name, style = MaterialTheme.typography.headlineMediumEmphasized, color = OnImage)
                        Text(c.categories["Aussehen"].orEmpty().ifBlank { c.tagline }, style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp, fontStyle = FontStyle.Italic),
                            color = OnImageDim, maxLines = 4, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        if (c.outfit.isNotBlank()) Text("Outfit: ${c.outfit}", style = MaterialTheme.typography.bodySmall, color = OnImageDim, maxLines = 2)
                    }
                    TextButton({ picking = true }, enabled = vm.imageJob == null) { Icon(Icons.Default.AddAPhoto, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Porträt ändern", "Change portrait")) }
                    if (picking) PortraitPickerSheet(vm, vm.canPaint, onPaint = { vm.generatePortrait(c.id) },
                        onPick = { name, src -> vm.setPortrait(c.id, name, src) }, onDismiss = { picking = false })
                    Spacer(Modifier.height(8.dp))
                    RelationshipCard(c, vm.profile.filters.romance, Modifier.fillMaxWidth(), visitPet = if (c.isPlayer || c.kindOf == Kind.PET) null else ({ vm.fetchPet(c)?.let { go(Screen.Chat(it)) } }), drop = { vm.forgetPlan(c.id, it) }, letters = vm.chatFor(c.id).messages.filter { it.role == "assistant" }.mapNotNull { it.paper }, forget = { vm.forgetFact(c.id, it) },
                        words = remember(c.id, vm.chatFor(c.id).messages.size) { app.velthar.game.OurWords.of(vm.chatFor(c.id).messages, vm.profile.characters.map { it.name } + vm.myName + vm.playerCharacter?.name.orEmpty(), serious = vm::isSafety) })
                    PlacesTogether(vm, c, Modifier.fillMaxWidth().padding(top = Gap.l)) { b -> if (b.id == id) { hideChat = false; listState.requestScrollToItem(b.at) } else reread(vm, b, go) }
                    // Their life with the others: who they meet on the map and how that's going.
                    val bonds = c.bonds.filter { b -> vm.character(b.id)?.dead == false }.sortedByDescending { it.score }
                    if (bonds.isNotEmpty()) Surface(Modifier.fillMaxWidth().padding(top = 12.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(tr("Freundschaften", "Friendships"), style = MaterialTheme.typography.titleLargeEmphasized)
                            Text(tr("Wenn sich ihre Wege auf der Karte kreuzen – auch ohne dich.", "When their paths cross on the map – even without you."),
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            bonds.forEach { b ->
                                val o = vm.character(b.id) ?: return@forEach
                                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CharacterAvatar(o, 36.dp); Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(shortName(o), style = MaterialTheme.typography.titleSmall)
                                        Text(app.velthar.game.Bonds.line(b), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        val told = app.velthar.ai.Facts.tellable(b.heard); if (told.isNotEmpty()) Text(tr("weiß von ${shortName(o)}: ", "heard from ${shortName(o)}: ") + told.last(),
                                            style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                    }
                                }
                            }
                        }
                    }

                }
            }
        } else {
            // The talk has gone somewhere: there you both are. Out of the way while you type.
            Beside(Modifier.padding(pad).fillMaxSize(), 132.dp, if (meeting != null && vm.data.settings.sceneBanner && WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) == 0) ({ size ->
                MeetingBanner(c, meeting, vm.playerCharacter, vm.myName, Modifier.fillMaxWidth().padding(horizontal = Gap.s).padding(bottom = Gap.xs).then(size), onEnter = if (ground != null) ({ within = true }) else null) { f -> if (f.id == id) hideChat = true } }) else null) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), state = listState) {
                if (chat.messages.isEmpty() && vm.typingFor != id) item { ChatOpener(c) }
                itemsIndexed(chat.messages) { i, m ->
                    callAbove(chat, i)?.let { CallLine(it) }
                    val isLast = i == chat.messages.lastIndex
                    if (i == 0 || dayOf(chat.messages[i - 1].time) != dayOf(m.time)) DayHeader(m.time)
                    meetings[m]?.let { w -> Arrival(w, app.velthar.game.Life.mapOf(c).id, picture = w.place != c.scene || meeting == null || !vm.data.settings.sceneBanner, Modifier.padding(horizontal = 40.dp).padding(bottom = Gap.s)) }
                    SwipeToQuote(c.canDm && m.role != "image", { quote = m }, Modifier.found(i == place)) { MessageBubble(m, them = c, me = vm.playerCharacter, onSpeak = { vm.speak(c, app.velthar.game.Finds.aloud(it)) },
                        onReroll = if (isLast && !vm.isWaiting(id) && vm.canReroll(id)) ({ vm.rerollCompanion(id) }) else null, onTake = if (isLast && !vm.isWaiting(id) && vm.canReroll(id)) ({ k -> vm.showTake(id, k) }) else null,
                        onLongPress = { menuFor = i }, song = vm.song(m.song), drill = { m.fix?.let { FixCard(vm, it) }; DrillCard(vm, m) }) }
                    if (i in vowed) TheirWord(c)
                    given[i]?.let { w -> GivenWord(w, { vm.keepWord(id, w) }) { vm.dropWord(id, w) } }
                }
                if (vm.typingFor == id) item { TypingBubble(c, tr("${shortName(c)} schreibt …", "${shortName(c)} is typing …")) }
                else if (id in vm.waitingFor) item { TypingBubble(c, tr("${shortName(c)} antwortet gleich – noch ${vm.queuePosition(id)} in der Warteschlange", "${shortName(c)} replies soon – ${vm.queuePosition(id)} in the queue")) }
                // Eigenleben: after a pause, where they are now (empty while you're together in the scene). Always the last item.
                item { if (vm.typingFor != id && chat.messages.isNotEmpty()) Column {
                    if (!vm.isWaiting(id)) remember(chat.messages, dayOf(System.currentTimeMillis())) { app.velthar.game.BackThen.of(chat.messages, vm::isSafety) }?.let { b -> BackThenCard(c, b, { listState.requestScrollToItem(b.at) }) { quote = b.message } }
                    WhereaboutsStrip(vm, c) { go(Screen.LifeMap(id)) } } }
            }
            }
        }
    }
    }
    var first by remember { mutableStateOf<String?>(null) }; LaunchedEffect(vm.answered) { vm.answered?.takeIf { it.first == id }?.let { first = it.second; calling = true; vm.answered = null } }
    if (calling && vm.answered == null) CallScreen(vm, c, first, { input = it }) { calling = false; first = null }
    // A milestone between you plays as a film, once; any other moment of a meeting when one asks for it.
    var seen by remember(id) { mutableIntStateOf(chat.messages.size) }; val able = androidx.compose.ui.platform.LocalContext.current.let { x -> remember { app.velthar.ui.street.near3d(x) } }
    LaunchedEffect(chat.messages.size) { val new = chat.messages.lastOrNull(); if (chat.messages.size > seen && new?.role == "assistant" && new.milestone != null && able && vm.data.settings.films && !hands.on && !calling && vm.profile.lesson?.charId != id && talkPlace(c, new) != null) { vm.stopSpeaking(); film = new }; seen = chat.messages.size }
    film?.let { m -> TalkFilm(vm, c, m, remember(m) { filmSet(c, m) }, m.milestone) { film = null } }
    if (within && ground != null && film == null) MeetInside(vm, c, ground, chat.ideas, { hands.listen() }) { within = false }
    HandsFreeBar(vm, hands, shortName(c), vm.isWaiting(id), chat.messages.lastOrNull { it.role == "assistant" && it.image == null }, { chat.messages.lastOrNull { it.role == "assistant" && it.image == null }?.let { vm.speak(c, app.velthar.game.Finds.aloud(it)) } }) { vm.sendToCompanion(id, it) }
    ShareWhenDone(vm); ReadAlong(listState) { page -> chat.messages.indexOfFirst { it.text == page } }
    var sheet by remember { mutableStateOf<app.velthar.data.Written?>(null) }; sheet?.let { PaperView(it, { b -> vm.sharing = b }) { sheet = null } }
    menuFor?.let { i -> chat.messages.getOrNull(i)?.let { m -> MessageMenu(m, onDismiss = { menuFor = null }, onAgain = if (m.role == "user" && m.photo == null && !vm.isWaiting(id) && i == chat.messages.indexOfLast { it.role == "user" }) ({ input = listOf(m.text, input.trim()).filter { it.isNotBlank() }.joinToString("\n"); vm.deleteFrom(id, i) }) else null,
        onSpeak = { vm.speak(c, app.velthar.game.Finds.aloud(m)) }, onDelete = { vm.deleteFrom(id, i) }, onCopied = { vm.celebrate("📋", tr("Kopiert", "Copied")) },
        onQuote = if (c.canDm && m.role != "image") ({ quote = m }) else null, onMark = if (m.role == "assistant") ({ vm.markMessage(c.id, m, it) }) else null,
        onFilm = if (able && m.role == "assistant" && m.image == null && m.text.isNotBlank()) ({ vm.stopSpeaking(); film = m }) else null,
        onPaper = m.paper?.let { p -> { sheet = p } }, onShare = if (m.role == "assistant") ({ vm.shareCard { app.velthar.ui.PageCard.ofWords(it, c, m) } }) else null,
        onListen = if (vm.profile.lesson?.charId == c.id) null else ({ vm.listen(vm.linesOf(chat.messages, m) { c }) }),
        pinned = vm.momentOf(c, m) in c.moments, onPin = { vm.toggleMoment(c.id, m) }) } }
    if (showBag) InventorySheet(listOf(
        BagPage(shortName(c), bagTitle(shortName(c)), c.items, c, c.itemNotes, top = if (c.kindOf != Kind.HUMAN) null else ({ GearSlots(c, c.items) { vm.wear(c.id, it) } }), use = ItemUse(tr("Fragen", "Ask")) { x -> showBag = false; input = (input.trimEnd() + " " + tr("Was hat es mit „$x“ auf sich?", "What's the story behind “$x”?")).trimStart() }),
        BagPage(tr("Du", "You"), tr("Deine Tasche", "Your bag"), vm.profile.bag, notes = vm.profile.itemNotes, use = ItemUse(tr("Zeigen", "Show")) { x -> showBag = false; input = (input.trimEnd() + " " + tr("*Ich zeige dir: $x.* ", "*I show you: $x.* ")).trimStart() }),
    )) { showBag = false }
}

@Composable
fun MessageBubble(m: ChatMessage, them: Character? = null, me: Character? = null, narrator: Boolean = false, onSpeak: ((ChatMessage) -> Unit)? = null,
                  onReroll: (() -> Unit)? = null, onTake: ((Int) -> Unit)? = null, onLongPress: (() -> Unit)? = null, song: app.velthar.data.Song? = null, drill: @Composable () -> Unit = {}) {
    if (m.image != null) { ImageBubble(m.image, m.text); return }
    val mine = m.role == "user"
    var showThoughts by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!mine) {
            when {
                them != null -> CharacterAvatar(them, 34.dp)
                narrator -> Avatar("narrator", "📜", "N", 34.dp)
            }
            if (them != null || narrator) Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f, fill = false), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            if (!mine && m.thoughts != null) {
                Text(
                    if (showThoughts) "💭 ${m.thoughts}" else tr("💭 Gedanken anzeigen", "💭 Show thoughts"),
                    Modifier.clickable { showThoughts = !showThoughts }.padding(bottom = 2.dp),
                    style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            // Expressive bubbles: large radius, small "tail" corner on the speaker's side.
            Surface(
                // Tap a reply to hear it in the character's voice; long-press for copy / delete.
                modifier = Modifier.widthIn(max = 300.dp)
                    .then(if (mine) Modifier else Modifier.hairline(RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)))
                    .clip(if (mine) RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
                    .combinedClickable(enabled = onLongPress != null || (!mine && onSpeak != null),
                        onLongClick = onLongPress, onClick = { if (!mine) onSpeak?.invoke(m) }),
                shape = if (mine) RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp),
                // You write in blood-red ink; they answer on dark vellum with a gilded edge.
                // Slightly see-through, so the scene behind (the portrait backdrop) still shows at the edges.
                color = if (mine) Heart.container.copy(alpha = 0.94f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                contentColor = if (mine) Heart.onContainer else MaterialTheme.colorScheme.onSurface,
            ) {
                // Their lines are spoken: the book face. Yours stay in the plain face you type in.
                Column {
                m.quote?.let { QuotedWords(it, if (mine) Heart.onContainer else MaterialTheme.colorScheme.onSurface) }
                if (m.photo != null) ShownPhoto(m.photo, m.seen.orEmpty())
                Text(renderEmphasis(if (them?.tongueHelp == false) app.velthar.game.Tongues.aloud(m.text) else m.text, if (mine) Heart.onContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant),
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = if (mine) MaterialTheme.typography.bodyLarge else StoryText.copy(fontSize = 16.sp, lineHeight = 25.sp))
                }
            }
            m.paper?.let { PaperCard(it, Modifier.padding(top = Gap.s, bottom = Gap.xs), onClick = onSpeak?.takeIf { !mine }?.let { say -> { say(m) } }) }
            m.mark?.let { PinnedMark(it, mine) }
            if (!mine && (onSpeak != null || onReroll != null || m.affection != 0) && m.text.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                // Visible read-aloud button (tapping the bubble works too).
                // While this message is being read, the same button stops it.
                if (onSpeak != null) {
                    val reading = app.velthar.ai.Speech.isReading(app.velthar.game.Finds.aloud(m))
                    IconButton({ if (reading) app.velthar.ai.Speech.stop() else onSpeak(m) }, Modifier.size(40.dp)) {
                        Icon(if (reading) Icons.Default.Stop else Icons.Default.VolumeUp, if (reading) tr("Vorlesen stoppen", "Stop reading") else tr("Vorlesen", "Read aloud"),
                            Modifier.size(20.dp), tint = if (reading) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                // Not quite right? Ask for another answer to the same message.
                if (onReroll != null) IconButton(onReroll, Modifier.size(40.dp)) {
                    Icon(Icons.Default.Refresh, tr("Andere Antwort", "Another reply"), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (onTake != null && m.takes.size > 1) TakeTurner(m.take, m.takes.size, onTake)
                AffectionChip(m.affection)
            }
            song?.let { SongCard(it, Modifier.padding(top = 6.dp)) }
            drill()
            ItemChanges(m, them?.let(::shortName))
            BondChanges(m.bond)
            TurnChips(m)
            m.milestone?.let { MilestoneBanner(it) }
        }
        if (mine && me != null) { Spacer(Modifier.width(8.dp)); CharacterAvatar(me, 34.dp) }
    }
}

/** Between the versions of the last answer. */
@Composable
internal fun TakeTurner(at: Int, of: Int, onTake: (Int) -> Unit) { val cs = MaterialTheme.colorScheme
    @Composable fun turn(to: Int, sign: String, says: String) = IconButton({ onTake(to) }, Modifier.size(40.dp), enabled = to in 0 until of) { Text(sign, Modifier.semantics { contentDescription = says }, style = MaterialTheme.typography.titleLarge) }
    turn(at - 1, "‹", tr("Fassung davor", "Version before")); Text("${at + 1}/$of", Modifier.semantics { contentDescription = tr("Fassung ${at + 1} von $of", "Version ${at + 1} of $of") }, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant); turn(at + 1, "›", tr("Fassung danach", "Next version")) }

/** The picture the player shows, in their own bubble; a tap opens it large. */
@Composable
private fun ShownPhoto(name: String, seen: String) {
    val img = rememberStoredImage(name, 800)
    var full by remember { mutableStateOf(false) }
    if (img != null) androidx.compose.foundation.Image(img, seen.ifBlank { tr("Dein Foto", "Your photo") },
        Modifier.padding(4.dp).fillMaxWidth().aspectRatio((img.width.toFloat() / img.height).coerceIn(0.7f, 1.9f)).clip(RoundedCornerShape(16.dp)).clickable { full = true },
        contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    if (full) FullscreenImage(name, "") { full = false }
}

/** The chosen photo above the input line. */
@Composable
fun PhotoToShow(name: String, who: String, onRemove: () -> Unit) {
    val img = rememberStoredImage(name, 256)
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                if (img != null) androidx.compose.foundation.Image(img, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(tr("$who bekommt das zu sehen · kostet ${app.velthar.data.PHOTO_MESSAGES} Freinachrichten", "$who will see this · costs ${app.velthar.data.PHOTO_MESSAGES} free messages"), style = MaterialTheme.typography.titleSmall)
                Text(tr("Zum Ansehen geht es über den Velthar-Server an Claude (Anthropic). Der Server speichert es nicht.", "To be looked at, it goes through the Velthar server to Claude (Anthropic). The server doesn't store it."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onRemove) { Icon(Icons.Default.Close, tr("Foto weglassen", "Leave the photo out")) }
        }
    }
}

/** *Aktionen* in italics, dezent im Hintergrund (in a colour that works in light and dark themes). */
fun renderEmphasis(s: String, action: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFF8E849C)) = androidx.compose.ui.text.buildAnnotatedString {
    val parts = s.split("*")
    parts.forEachIndexed { i, part ->
        if (i % 2 == 1) pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = FontStyle.Italic, color = action))
        append(part)
        if (i % 2 == 1) pop()
    }
    // Sung lines stand apart: in Liedmark even a whisper can turn into one.
    if ('♪' in s) Regex("(?m)^.*♪.*$").findAll(toAnnotatedString().text).forEach { addStyle(androidx.compose.ui.text.SpanStyle(fontStyle = FontStyle.Italic, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), it.range.first, it.range.last + 1) }
}

/** An empty chat is a blank page: the character's card and a first line to break the ice. */
@Composable
private fun ChatOpener(c: Character) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(120.dp).border(2.dp, cs.primary.copy(alpha = 0.6f), androidx.compose.foundation.shape.CircleShape).padding(4.dp)) { CharacterAvatar(c, 112.dp) }
        Text(c.name, style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(top = 12.dp))
        if (c.tagline.isNotBlank()) Text(c.tagline, style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp), color = cs.onSurfaceVariant, fontStyle = FontStyle.Italic,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        Text(tr("Sag Hallo – oder beginn mit einer *Handlung*. Unten warten drei Ideen.", "Say hello – or start with an *action*. Three ideas wait below."), style = MaterialTheme.typography.labelMedium,
            color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
}

fun dayOf(t: Long) = app.velthar.data.localDay(t)

/** "Heute" / "Gestern" / "Mo., 23. Nov." between messages of different days. */
@Composable
fun DayHeader(t: Long) {
    val d = dayOf(t); val today = dayOf(System.currentTimeMillis())
    val text = when (d) {
        today -> tr("Heute", "Today")
        today - 1 -> tr("Gestern", "Yesterday")
        else -> java.text.SimpleDateFormat(tr("EEE, d. MMM", "EEE, MMM d"), if (app.velthar.data.Lang.en) java.util.Locale.ENGLISH else java.util.Locale.GERMAN).format(java.util.Date(t))
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f)) {
            Text(text, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Long-press on a message: copy, read aloud, delete it and everything after. */
@Composable
fun MessageMenu(m: ChatMessage, onDismiss: () -> Unit, onSpeak: (() -> Unit)?, onDelete: (() -> Unit)?, onCopied: () -> Unit,
                pinned: Boolean = false, onPin: (() -> Unit)? = null, onQuote: (() -> Unit)? = null, onAgain: (() -> Unit)? = null, onFilm: (() -> Unit)? = null, onEyes: (() -> Unit)? = null, onMark: ((String) -> Unit)? = null, onShare: (() -> Unit)? = null, onPaper: (() -> Unit)? = null, onReport: (() -> Unit)? = null, onListen: (() -> Unit)? = null, onFork: (() -> Unit)? = null) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var confirm by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(m.text.replace("*", "").take(140), Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
            if (onMark != null) MarkRow(m.mark) { onMark(it); onDismiss() }
            if (onQuote != null) ListItem({ Text(tr("Darauf antworten", "Reply to this")) }, Modifier.clickable { onQuote(); onDismiss() },
                supportingContent = { Text(tr("Oder die Nachricht nach rechts wischen.", "Or swipe the message to the right.")) }, leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, null) })
            if (onFilm != null) ListItem({ Text(tr("Als Film ansehen", "Watch as a film")) }, Modifier.clickable { onFilm(); onDismiss() },
                supportingContent = { Text(tr("Diese Seite als kurze Szene, mit allen, die darin vorkommen.", "This page as a short scene, with everybody in it.")) }, leadingContent = { Icon(Icons.Default.Movie, null) })
            if (onEyes != null) ListItem({ Text(tr("Mit anderen Augen", "Through other eyes")) }, Modifier.clickable { onEyes(); onDismiss() },
                supportingContent = { Text(tr("Diese Seite, gesehen von jemandem, der dabei war.", "This page, seen by somebody who was there.")) }, leadingContent = { Icon(Icons.Default.Visibility, null) })
            if (onAgain != null) ListItem({ Text(tr("Anders sagen", "Say it differently")) }, Modifier.clickable { onAgain(); onDismiss() },
                supportingContent = { Text(tr("Nimmt die Nachricht und die Antwort darauf zurück; dein Text steht wieder in der Zeile. Neu senden zählt als neue Nachricht.", "Takes back the message and the reply to it; your words are back in the line. Sending again counts as a new message.")) }, leadingContent = { Icon(Icons.Default.Edit, null) })
            ListItem({ Text(tr("Kopieren", "Copy")) }, Modifier.clickable { clipboard.setText(androidx.compose.ui.text.AnnotatedString(m.text)); onCopied(); onDismiss() },
                leadingContent = { Icon(Icons.Default.ContentCopy, null) })
            if (onPin != null && m.role != "image") ListItem({ Text(if (pinned) tr("Kein Lieblingsmoment mehr", "Unpin favourite moment") else tr("Als Lieblingsmoment merken", "Save as favourite moment")) },
                Modifier.clickable { onPin(); onDismiss() },
                supportingContent = { if (!pinned) Text(tr("Steht dann in der Chronik – und die Figur erinnert sich daran.", "Shows in the chronicle – and the character remembers it.")) },
                leadingContent = { Icon(if (pinned) Icons.Default.StarOutline else Icons.Default.Star, null) })
            if (onShare != null) ListItem({ Text(tr("Als Bild teilen", "Share as a picture")) }, Modifier.clickable { onShare(); onDismiss() }, leadingContent = { Icon(Icons.Default.Image, null) })
            if (onPaper != null) ListItem({ Text(tr("Schriftstück ansehen und teilen", "Look at the letter and share it")) }, Modifier.clickable { onPaper(); onDismiss() }, leadingContent = { Icon(Icons.Default.Mail, null) })
            if (onSpeak != null && m.role != "user") ListItem({ Text(tr("Vorlesen", "Read aloud")) }, Modifier.clickable { onSpeak(); onDismiss() },
                leadingContent = { Icon(Icons.Default.VolumeUp, null) })
            if (onListen != null) ListItem({ Text(tr("Ab hier vorlesen", "Read aloud from here")) }, Modifier.clickable { onListen(); onDismiss() },
                supportingContent = { Text(tr("Wie ein Hörspiel: alles bis zum Ende, jede Figur mit ihrer Stimme.", "Like a radio play: all of it to the end, everybody in their own voice.")) }, leadingContent = { Icon(Icons.Default.Headphones, null) })
            if (onFork != null) ListItem({ Text(tr("Hier anders entscheiden", "Decide differently here")) }, Modifier.clickable { onFork(); onDismiss() },
                supportingContent = { Text(tr("Was wäre gewesen, wenn …? Ein eigener Weg zweigt ab, der alte bleibt.", "What if …? Another path branches off, the old one stays.")) }, leadingContent = { Icon(Icons.AutoMirrored.Filled.CallSplit, null) })
            if (onReport != null) ListItem({ Text(tr("Melden oder blockieren", "Report or block")) }, Modifier.clickable { onReport(); onDismiss() }, leadingContent = { Icon(Icons.Default.Flag, null, tint = MaterialTheme.colorScheme.error) })
            if (onDelete != null) ListItem({ Text(if (confirm) tr("Wirklich? Tippen zum Löschen", "Sure? Tap to delete") else tr("Ab hier löschen", "Delete from here")) },
                Modifier.clickable { if (confirm) { onDelete(); onDismiss() } else confirm = true },
                supportingContent = { Text(tr("Diese Nachricht und alles danach; Herzänderungen werden zurückgenommen.", "This message and everything after; heart changes are undone.")) },
                leadingContent = { Icon(Icons.Default.DeleteSweep, null, tint = MaterialTheme.colorScheme.error) })
        }
    }
}

/**
 * Behind the chat: their portrait, full-bleed, blurred and washed with the page colour so the words stay
 * readable (blur needs Android 12; older phones get the wash only). On the character card it stays sharper.
 */
@Composable
fun ChatBackdrop(c: Character, sharp: Boolean = false, night: Boolean = false) {
    // A call is a dark screen with light words on it, whatever the theme.
    val bg = if (night) androidx.compose.ui.graphics.Color(0xFF101218) else MaterialTheme.colorScheme.background; val day = !night && !isDarkScheme()
    val blur by androidx.compose.animation.core.animateDpAsState(if (sharp) 40.dp else 6.dp, label = "blur")
    Box(Modifier.fillMaxSize()) {
        PortraitFill(c, Modifier.fillMaxSize().blur(blur), maxPx = 480, letter = false)
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
            // Name and buttons lie right on the picture: by day it needs more of the page over it than by night.
            0f to bg.copy(alpha = if (day) 0.86f else 0.6f), 0.16f to bg.copy(alpha = if (day) 0.6f else 0.34f), 0.45f to bg.copy(alpha = 0.62f), 1f to bg.copy(alpha = 0.88f))))
    }
}
