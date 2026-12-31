package app.velthar.ui

import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.Icons
import app.velthar.data.callName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.Character
import app.velthar.data.items
import app.velthar.data.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Entry(val emoji: String, val title: String, val detail: String? = null, val accent: Boolean = false, val forget: (() -> Unit)? = null, val talk: String? = null, val again: (() -> String)? = null, val read: app.velthar.data.Night? = null, val dear: Boolean = false, val star: (() -> Unit)? = null)

/** Everything you two have been through, gathered from what the app already remembers. */
private fun chronicleOf(vm: AppViewModel, c: Character): List<Pair<String, List<Entry>>> {
    val p = vm.profile
    val first = c.name.callName()
    val fmt = SimpleDateFormat(app.velthar.data.tr("d. MMMM yyyy", "MMMM d, yyyy"), if (app.velthar.data.Lang.en) Locale.ENGLISH else Locale.GERMAN)
    val chat = vm.chatFor(c.id)
    val met = chat.messages.firstOrNull()?.time
    val sections = mutableListOf<Pair<String, List<Entry>>>()
    sections += tr("Anfang", "Beginning") to listOfNotNull(
        met?.let { Entry("🤝", tr("Kennengelernt", "First met"), fmt.format(Date(it))) },
        chat.messages.count { it.role == "user" }.let { n -> Entry("💬", if (n == 1) tr("1 Nachricht von dir", "1 message from you") else tr("$n Nachrichten von dir", "$n messages from you")) },
    )
    if (c.milestones.isNotEmpty()) sections += tr("Meilensteine", "Milestones") to c.milestones.map { m ->
        val secret = app.velthar.game.Bonds.secret(m)
        Entry(if (secret) "🔓" else "✦", m, accent = secret)
    }
    val fromThem = p.itemNotes.filter { (_, note) -> note.contains(first, true) }.filterKeys { it in p.bag }
    val fromYou = c.itemNotes.filter { (_, note) -> note.startsWith("von dir") || note.startsWith("from you") }.filterKeys { it in c.items }
    if (fromThem.isNotEmpty() || fromYou.isNotEmpty()) sections += tr("Geschenke & Tausch", "Gifts & trades") to
        fromThem.map { (item, note) -> Entry(itemEmoji(item), item, note) } + fromYou.map { (item, note) -> Entry(itemEmoji(item), item, tr("$first hat es noch – $note", "$first still has it – $note")) }
    val adventures = app.velthar.game.Paths.lived(p.stories).filter { c.id in it.companionIds && it.messages.isNotEmpty() }.sortedBy { it.lastPlayed }
    if (adventures.isNotEmpty()) sections += tr("Gemeinsame Abenteuer", "Adventures together") to adventures.map { s ->
        Entry("📖", s.title, listOfNotNull(s.state.conflict.takeIf { it.isNotBlank() }, tr("Akt ${s.state.act}", "Act ${s.state.act}"), s.state.location.takeIf { it.isNotBlank() }).joinToString(" · "))
    }
    if (c.lifeLog.isNotEmpty()) sections += tr("Eigenleben – während du weg warst", "Their own life – while you were away") to c.lifeLog.reversed().map { e ->
        Entry(e.place.substringBefore(' '), e.text, listOfNotNull(fmt.format(Date(e.time)),
            e.with.takeIf { it.isNotEmpty() }?.joinToString(", ", tr("mit ", "with ")) { it.callName() },
            e.by.takeIf { it.isNotBlank() && !it.equals(first, true) }?.let { tr("erzählt von $it", "told by $it") }).joinToString(" · "))
    }
    val tales = p.stories.filter { c.id in it.companionIds }.map { it.title to it.messages }
    if (c.nights.isNotEmpty() && app.velthar.game.Grown.open) sections += tr("Zu zweit", "The two of you") to c.nights.reversed().map { n -> Entry(if (n.made) "🕊️" else "🌙", n.title.ifBlank { n.said }.ifBlank { tr("Ein Abend für euch", "An evening of your own") }, listOf(fmt.format(Date(n.at)), n.place, n.why, if (n.made) app.velthar.game.Amends.after() else "").filter { it.isNotBlank() }.joinToString(" · ") + (if (n.title.isBlank() || n.said.isBlank()) "" else tr("\n»${n.said}«", "\n“${n.said}”")) + (if (n.next.isBlank()) "" else tr("\nDu: »${n.next}«", "\nYou: “${n.next}”")) + (if (n.hers.isBlank()) "" else "\n$first: " + tr("»${n.hers}«", "“${n.hers}”")) + app.velthar.game.Nights.games(c, n).joinToString("") { "\n$it" }, forget = { vm.forgetNight(c.id, n.at) }, dear = n.dear, accent = n.dear, star = { vm.dearNight(c.id, n.at) }, read = n.takeIf { app.velthar.game.Nights.readable(it, chat.messages, tales) }, talk = app.velthar.game.Nights.ask(n).takeIf { !n.stopped && !c.dead && app.velthar.game.Grown.sensual(p) }, again = { app.velthar.game.Nights.again(n, vm.hourNow()) }.takeIf { !n.stopped && app.velthar.game.Grown.sensual(p) && app.velthar.game.Tryst.may(p, c) }) }
    if (c.moments.isNotEmpty()) sections += tr("Lieblingsmomente", "Favourite moments") to c.moments.reversed().map { Entry("⭐", it, accent = true) }
    if (c.memories.isNotEmpty()) sections += tr("Erinnerungen", "Memories") to c.memories.map { Entry("📝", it) }
    if (c.limits.isNotEmpty()) sections += tr("Darum hast du gebeten", "What you asked for") to c.limits.reversed().mapIndexed { i, l -> Entry("✋", l, if (i > 0) null else tr("$first hält sich daran, auch unterwegs und am Feuer.", "$first keeps to it, on the road and around the fire as well."), forget = { vm.dropLimit(c.id, l) }) }
    if (c.dislikes.isNotEmpty()) sections += tr("Darum hat $first dich gebeten", "What $first asked of you") to c.dislikes.reversed().map { l -> Entry("🙅", l, forget = { vm.dropLimit(c.id, l) }) }
    if (c.playerFacts.isNotEmpty()) sections += tr("Was $first über dich weiß", "What $first knows about you") to c.playerFacts.map { Entry("💭", it) }
    return sections
}

@Composable
fun ChronicleScreen(vm: AppViewModel, charId: String?, back: () -> Unit, go: (Screen) -> Unit) {
    val c = charId?.let { vm.character(it) }
    if (c == null) {
        // Overview: one card per companion.
        val all = vm.profile.characters.filter { !it.isPlayer }
        Scaffolded(tr("Chronik", "Chronicle"), back) { pad ->
            LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
                if (all.isEmpty()) item { Text(tr("Noch keine Geschichten. Sprich mit einem Begleiter.", "No stories yet. Talk to a companion."), Modifier.padding(24.dp)) }
                items(all, key = { it.id }) { ch ->
                    Surface(onClick = { go(Screen.Chronicle(ch.id)) }, modifier = Modifier.fillMaxWidth().padding(vertical = Gap.xs),
                        shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
                            CharacterAvatar(ch, 52.dp); Spacer(Modifier.width(Gap.m))
                            Column(Modifier.weight(1f)) {
                                Text(ch.name, style = MaterialTheme.typography.titleLarge)
                                // Zero counts say nothing: show the bond, then only what is there.
                                Text((listOf(app.velthar.ai.Prompts.stageEmoji(ch.affection) + " " + app.velthar.ai.Prompts.stageName(ch.affection, vm.profile.filters.romance)) +
                                    listOfNotNull(ch.milestones.size.takeIf { it > 0 }?.let { tr("$it Meilensteine", "$it milestones") },
                                        ch.memories.size.takeIf { it > 0 }?.let { tr("$it Erinnerungen", "$it memories") })).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        return
    }
    val sections = remember(c, vm.profile.stories, vm.profile.itemNotes) { chronicleOf(vm, c) }
    val cs = MaterialTheme.colorScheme
    var reading by remember { mutableStateOf<app.velthar.data.Night?>(null) }
    reading?.let { was -> NightSheet(vm, c, was) { reading = null } }
    Scaffolded(tr("Chronik", "Chronicle"), back, titleIcon = { CharacterAvatar(c, 38.dp) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = Gap.l)) {
                    PortraitWindow(c, Modifier.fillMaxWidth().height(240.dp)) {
                        Text(tr("Du & ${c.name}", "You & ${c.name}"), style = MaterialTheme.typography.headlineMedium, color = OnImage)
                    }
                    RelationshipCard(c, vm.profile.filters.romance, Modifier.fillMaxWidth().padding(top = 12.dp), details = false)
                    YourWord(vm, c, Modifier.fillMaxWidth().padding(top = Gap.l))
                    TheirVows(c, Modifier.fillMaxWidth().padding(top = Gap.l))
                    FoundOut(vm, c, Modifier.fillMaxWidth().padding(top = Gap.l))
                    LetterBox(vm, c, Modifier.fillMaxWidth().padding(top = Gap.l))
                    WhatYouTold(c, Modifier.fillMaxWidth().padding(top = Gap.l))
                    PlacesTogether(vm, c, Modifier.fillMaxWidth().padding(top = Gap.l)) { reread(vm, it, go) }
                }
            }
            sections.forEach { (title, entries) ->
                item(key = "h_$title") { SectionTitle(title) }
                items(entries.size, key = { "${title}_$it" }) { i ->
                    val e = entries[i]
                    // Timeline row: dot on a vertical line, then the entry.
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(Modifier.width(36.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.width(2.dp).fillMaxHeight().background(if (i == entries.lastIndex) Color.Transparent else cs.outlineVariant))
                            Box(Modifier.padding(top = 6.dp).size(28.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                .background(if (e.accent) Heart.container else cs.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                                Text(e.emoji, fontSize = 13.sp)
                            }
                        }
                        Surface(Modifier.weight(1f).padding(start = 6.dp, bottom = 8.dp), shape = MaterialTheme.shapes.medium,
                            color = cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, if (e.accent) Heart.color.copy(alpha = 0.5f) else cs.outlineVariant)) {
                            // An evening uses the whole width: the star beside the title, "Forget" down with the other buttons.
                            val wide = e.star != null
                            Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f).padding(start = 14.dp, end = if (wide) 6.dp else 14.dp, top = if (wide) 4.dp else 10.dp, bottom = if (wide) 4.dp else 10.dp)) {
                                Row(verticalAlignment = Alignment.Top) { Text(e.title, Modifier.weight(1f).padding(top = if (wide) 10.dp else 0.dp), style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp), fontWeight = if (e.accent) FontWeight.SemiBold else FontWeight.Normal)
                                    e.star?.let { tap -> IconToggleButton(e.dear, { tap() }) { Text(if (e.dear) "★" else "☆", Modifier.semantics { contentDescription = tr("Lieblingsabend", "Favourite evening") }, fontSize = 22.sp, color = if (e.dear) cs.primary else cs.onSurfaceVariant) } } }
                                e.detail?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                                if (e.talk != null || e.again != null || e.read != null || wide) Column { fun say(t: String) { vm.draft(c.id, t); go(Screen.Chat(c.id)) }
                                    // Two by two, not in a FlowRow: the row is as high as its smallest guess, and whatever wrapped was cut off.
                                    val acts = listOfNotNull(e.read?.let { n -> tr("Nachlesen", "Read it again") to { reading = n } }, e.talk?.let { x -> tr("Weißt du noch?", "Do you remember?") to { say(x) } }, e.again?.let { x -> tr("Nochmal so ein Abend", "Another evening like that") to { say(x()) } }, e.forget?.takeIf { wide }?.let { tr("Vergessen", "Forget") to it })
                                    acts.chunked(2).forEach { two -> Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) { two.forEach { (label, tap) -> TextButton(tap, shape = androidx.compose.ui.graphics.RectangleShape, contentPadding = PaddingValues(0.dp)) { Text(label, color = if (tap === e.forget) cs.onSurfaceVariant else cs.primary) } } } } }
                            }
                                if (!wide) e.forget?.let { gone -> TextButton(gone) { Text(tr("Vergessen", "Forget")) } } }
                        }
                    }
                }
            }
        }
    }
}

/** The page of an evening, from the chronicle or from the chat it has just happened in. */
@Composable
internal fun NightSheet(vm: AppViewModel, c: Character, was: app.velthar.data.Night, done: () -> Unit) { val n = c.nights.firstOrNull { it.at == was.at } ?: was; val page = remember(was.at) { vm.nightPage(c, was) }; val e = app.velthar.game.Nights
        ModalBottomSheet(done, sheetState = rememberModalBottomSheetState(true)) { NightPage(n, page, c.name.callName(), vm.isWaiting(e.eyesKey(c.id)), if (e.mayTell(n, page, c, vm.profile)) ({ vm.seeNight(c.id, n.at) }) else null, { vm.hearNight(c, n) }, app.velthar.ai.Speech.current.takeIf { app.velthar.ai.Speech.speaking }, { t -> e.lines(t, c, n.why.startsWith("»")) }, { vm.titleNight(c.id, n.at, it) }, if (n.stopped || n.quit) null else ({ t -> vm.loveNight(c.id, n.at, t) })) { vm.nameNight(c.id, n.at, it) } }
        DisposableEffect(was.at) { onDispose { vm.stopSpeaking() } } }

/** One evening, told on a page of its own instead of far up in the chat. */
@Composable
internal fun NightPage(n: app.velthar.data.Night, page: List<app.velthar.data.ChatMessage>, name: String, busy: Boolean = false, onEyes: (() -> Unit)? = null, onHear: (() -> Unit)? = null, now: String? = null, lines: ((String) -> List<String>)? = null, onTitle: ((String) -> Unit)? = null, onBest: ((String) -> Unit)? = null, onName: (String) -> Unit = {}) { val cs = MaterialTheme.colorScheme; val fmt = remember { SimpleDateFormat(tr("d. MMMM yyyy", "MMMM d, yyyy"), if (app.velthar.data.Lang.en) Locale.ENGLISH else Locale.GERMAN) }
    // Read aloud, the page turns itself: what is being said is lit, the rest steps back.
    val list = androidx.compose.foundation.lazy.rememberLazyListState(); val at = page.indexOfFirst { it.text == now }; LaunchedEffect(now) { if (at >= 0) list.animateScrollToItem(at + 1, -120) else if (now != null && now == n.eyes) list.animateScrollToItem(page.size + 1, -120) }
    fun lit(t: String) = if (now == null || t == now) 1f else 0.45f
    LazyColumn(Modifier.fillMaxWidth(), list, contentPadding = PaddingValues(start = Gap.l, end = Gap.l, bottom = 40.dp)) {
        item { var naming by remember { mutableStateOf(false) }; var typed by remember(n.title) { mutableStateOf(n.title) }
            Row(verticalAlignment = Alignment.CenterVertically) { Text(n.title.ifBlank { n.place }.ifBlank { tr("Ein Abend für euch", "An evening of your own") }.replaceFirstChar { it.uppercase() }, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                if (onTitle != null && !naming) TextButton({ naming = true }) { Text(if (n.title.isBlank()) tr("Benennen", "Name it") else tr("Umbenennen", "Rename")) } }
            if (naming && onTitle != null) { var odd by remember { mutableStateOf(false) }; OutlinedTextField(typed, { typed = it.take(app.velthar.game.Nights.TITLE_MOST); odd = false }, isError = odd, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.large, label = { Text(tr("Wie heißt dieser Abend bei euch?", "What do you two call this evening?")) }, supportingText = { Text(if (odd) tr("Diesen Namen kann ich nicht nehmen. Versuch einen anderen.", "I can't take that name. Try another one.") else tr("$name kennt den Namen dann auch. Leer lassen heißt: ohne Namen.", "$name will know the name, too. Leave it empty for none.")) })
                Row { TextButton({ if (app.velthar.game.Nights.nameable(typed)) { onTitle(typed); naming = false } else odd = true }) { Text(tr("Merken", "Keep")) }; TextButton({ typed = n.title; naming = false }) { Text(tr("Abbrechen", "Cancel")) } } }
            Text(listOfNotNull(fmt.format(Date(n.at)), n.place.takeIf { n.title.isNotBlank() }, n.why, if (n.made) "🕊️ " + app.velthar.game.Amends.after() else null).filter { it.isNotBlank() }.joinToString(" · "), Modifier.padding(bottom = Gap.s), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            if (n.things.isNotEmpty()) Text("🎁 " + app.velthar.game.Tryst.came(n.things, name).joinToString(" · "), Modifier.padding(bottom = Gap.s), style = MaterialTheme.typography.bodyMedium)
            if (onHear != null && page.isNotEmpty()) FilledTonalButton(onHear, Modifier.heightIn(min = 48.dp)) { Icon(if (now == null) Icons.AutoMirrored.Filled.VolumeUp else Icons.Default.Stop, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(if (now == null) tr("Vorlesen", "Read aloud") else tr("Aufhören", "Stop")) }
            // The sentence this evening hangs on: chosen by the player from what was really said.
            if (lines != null) { val all = remember(page) { page.filter { it.role == "assistant" }.flatMap { lines(it.text) }.distinct().let { l -> val top = l.sortedByDescending { it.length }.take(12); l.filter { it in top || it == n.said } } }; if (all.isNotEmpty()) { var pick by remember { mutableStateOf(false) }
                Surface({ pick = !pick }, Modifier.fillMaxWidth().padding(top = Gap.s), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Column(Modifier.padding(Gap.m)) {
                    Text(if (pick) tr("Welcher Satz soll bleiben?", "Which sentence should stay?") else tr("Der Satz dieses Abends", "The sentence of this evening"), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                    if (!pick) { Text(n.said.ifBlank { tr("Noch keiner", "None yet") }.let { if (n.said.isBlank()) it else tr("»$it«", "“$it”") }, Modifier.padding(top = 4.dp), style = StoryText.copy(fontSize = 17.sp, lineHeight = 25.sp)); Text(tr("Antippen, um einen anderen zu wählen", "Tap to choose another"), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                    else { Text(tr("$name erinnert sich daran, wenn ihr davon sprecht.", "$name remembers it when you talk about that evening."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        all.forEach { s -> Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(s == n.said, role = androidx.compose.ui.semantics.Role.RadioButton) { onName(s); pick = false }, verticalAlignment = Alignment.CenterVertically) { RadioButton(s == n.said, null); Text(s, Modifier.padding(start = Gap.s).padding(vertical = 6.dp), style = MaterialTheme.typography.bodyMedium) } } } } } } } }
        items(page.size) { i -> val m = page[i]; val mine = m.role == "user"
            if (i == 0 || page[i - 1].role != m.role) Text(if (mine) tr("Du", "You") else if (n.why.startsWith("»")) tr("Erzähler", "Narrator") else name, Modifier.padding(top = Gap.m), style = MaterialTheme.typography.labelLarge, color = if (mine) cs.onSurfaceVariant else cs.primary)
            val best = !mine && n.best.isNotEmpty() && app.velthar.game.Nights.moment(m.text) == n.best
            @Composable fun told(mod: Modifier) = Text(renderEmphasis(m.text, cs.onSurfaceVariant), mod.graphicsLayer { alpha = lit(m.text) }, style = StoryText.copy(fontSize = 16.sp, lineHeight = 24.sp), color = cs.onSurface)
            if (mine || onBest == null) told(Modifier.padding(top = 4.dp))
            else Surface(Modifier.fillMaxWidth().padding(top = 4.dp), shape = if (best) MaterialTheme.shapes.large else androidx.compose.ui.graphics.RectangleShape, color = if (best) cs.secondaryContainer.copy(alpha = 0.55f) else androidx.compose.ui.graphics.Color.Transparent) { Row(Modifier.padding(start = if (best) Gap.m else 0.dp)) { Column(Modifier.weight(1f).padding(vertical = if (best) Gap.s else 0.dp)) { told(Modifier)
                if (best) Text(tr("Dein liebster Augenblick. $name kommt darauf zurück.", "Your favourite moment. $name will come back to it."), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                IconToggleButton(best, { onBest(m.text) }) { Text(if (best) "♥" else "♡", Modifier.semantics { contentDescription = tr("Liebster Augenblick", "Favourite moment") }, fontSize = 20.sp, color = if (best) cs.primary else cs.onSurfaceVariant) } } } }
        if (n.eyes.isNotBlank()) item { Surface(Modifier.fillMaxWidth().padding(top = Gap.l), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Column(Modifier.padding(Gap.m)) {
            Text(app.velthar.game.Eyes.title(name), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = cs.primary)
            Text(n.eyes, Modifier.padding(top = Gap.s), style = StoryText.copy(fontSize = 16.sp, lineHeight = 24.sp), color = cs.onSurface) } } }
        else if (onEyes != null || busy) item { FilledTonalButton({ onEyes?.invoke() }, Modifier.fillMaxWidth().padding(top = Gap.l).heightIn(min = 52.dp), enabled = !busy) {
            Text(if (busy) tr("$name denkt zurück …", "$name thinks back …") else tr("Wie war es für $name? · 1 Nachricht", "What was it like for $name? · 1 message")) } } } }

/** What you found out about them on your evenings, and how much there still is. What you both like carries a second heart. */
@Composable
private fun FoundOut(vm: AppViewModel, c: Character, modifier: Modifier) { val e = app.velthar.game.Embers; val f = vm.profile.filters
    if (c.nights.isEmpty() || !app.velthar.game.Grown.open || !app.velthar.game.Grown.sensual(vm.profile)) return
    val hers = e.hers(c); val names = e.WISHES.toMap(); val all = e.secrets(c); val known = e.found(c).filter { it in hers }; val left = (all - known.toSet()).size; val cs = MaterialTheme.colorScheme; if (all.isEmpty() && known.isEmpty()) return
    Surface(modifier, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) { Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text(tr("Was ${shortName(c)} mag", "What ${shortName(c)} likes"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); Text(tr("${known.size} von ${known.size + left}", "${known.size} of ${known.size + left}"), style = MaterialTheme.typography.labelLarge, color = cs.primary) }
        if (known.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { known.forEach { k -> val yes = hers[k] == true; val both = yes && f.likes[k] == true
            Surface(shape = MaterialTheme.shapes.medium, color = if (yes) cs.secondaryContainer else cs.errorContainer, contentColor = if (yes) cs.onSecondaryContainer else cs.onErrorContainer) { Text((if (both) "♥♥ " else if (yes) "♥ " else "✕ ") + (names[k] ?: k), Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelLarge) } } }
        if (c.spotKnown) app.velthar.game.Spot.of(c).let { s -> Text(tr("✨ Am empfindlichsten ${s.where}", "✨ Most sensitive ${s.where}"), style = MaterialTheme.typography.bodyMedium) }
        if (app.velthar.game.Hold.weakKnown(c)) Text(tr("😏 Schwach wird ${shortName(c)} bei: ${app.velthar.game.Hold.weak(c).title}", "😏 ${shortName(c)} goes weak at: ${app.velthar.game.Hold.weak(c).title}"), style = MaterialTheme.typography.bodyMedium)
        if (c.holds.isNotEmpty()) Text(tr("💋 Wer zuerst küsst, verliert: du ${app.velthar.game.Hold.won(c)}, ${shortName(c)} ${app.velthar.game.Hold.lost(c)}", "💋 Whoever kisses first loses: you ${app.velthar.game.Hold.won(c)}, ${shortName(c)} ${app.velthar.game.Hold.lost(c)}"), style = MaterialTheme.typography.bodyMedium)
        if (c.traced.isNotEmpty()) Text(app.velthar.game.Trace.let { t -> listOfNotNull(t.theirs(c).takeIf { it.isNotEmpty() }?.let { l -> tr("✍️ Auf deinem Rücken stand schon: ${l.joinToString()}", "✍️ Your back has read: ${l.joinToString()}") }, t.players(c).takeIf { it.isNotEmpty() }?.let { l -> tr("✍️ Und auf dem von ${shortName(c)}: ${l.joinToString()}", "✍️ And ${shortName(c)}'s: ${l.joinToString()}") }).joinToString("\n") }, style = MaterialTheme.typography.bodyMedium)
        app.velthar.game.Blind.let { b -> listOf(b.players(c) to tr("🙈 Mit geschlossenen Augen erkannt: ", "🙈 Recognized with your eyes shut: "), b.theirs(c) to tr("🙈 Und ${shortName(c)}: ", "🙈 And ${shortName(c)}: ")).filter { it.first.isNotEmpty() }.joinToString("\n") { (l, t) -> t + l.joinToString { it.name } } }.let { if (it.isNotEmpty()) Text(it, style = MaterialTheme.typography.bodyMedium) }
        app.velthar.game.Candor.told(c).takeLast(3).let { l -> if (l.isNotEmpty()) { Text(tr("🗝️ Was du ${shortName(c)} verraten hast", "🗝️ What you told ${shortName(c)}"), style = MaterialTheme.typography.titleSmall); l.forEach { (q, a) -> Text(q.text, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant); Text(tr("„$a“", "“$a”"), style = MaterialTheme.typography.bodyMedium, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic) } } }
        app.velthar.game.Spot.mine(c)?.let { s -> Text(tr("🔎 ${shortName(c)} kennt auch deine: ${s.name}", "🔎 ${shortName(c)} knows yours, too: ${s.name}"), style = MaterialTheme.typography.bodyMedium) }
        e.habits(c, f).let { l -> if (l.isNotEmpty()) { Text(tr("💛 Was ${shortName(c)} über dich weiß", "💛 What ${shortName(c)} knows about you"), style = MaterialTheme.typography.titleSmall)
            Text(tr("Das hast du dir oft gewünscht. Es kommt jetzt manchmal von selbst.", "You have often asked for this. Now and then it comes by itself."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { l.forEach { h -> InputChip(true, { vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(wished = it.wished - h.key) else it }) } }, label = { Text(h.name) }, shape = MaterialTheme.shapes.medium, trailingIcon = { Text("✕", Modifier.semantics { contentDescription = tr("${h.name} vergessen", "Forget ${h.name}") }) }) } } } }
        Text(if (left == 0) tr("Du kennst alles, was ${shortName(c)} dir zeigen wollte.", "You know everything ${shortName(c)} wanted to show you.") else if (known.isEmpty()) tr("Noch weißt du es nicht. An euren Abenden kommt es nach und nach heraus.", "You don't know yet. It comes out bit by bit on your evenings.") else tr("Der Rest zeigt sich an euren Abenden.", "The rest shows on your evenings."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        if (known.any { hers[it] == true && f.likes[it] == true }) Text(tr("♥♥ mögt ihr beide", "♥♥ you both like"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) } } }

/** The letters between you, both ways: what is buried far up in the chat lies here on top. */
@Composable
private fun LetterBox(vm: AppViewModel, c: Character, modifier: Modifier) {
    val chat = vm.chatFor(c.id).messages; val all = remember(chat) { app.velthar.game.Finds.letters(chat) }; if (all.isEmpty()) return
    var open by remember { mutableStateOf<app.velthar.data.Written?>(null) }; open?.let { PaperView(it, { b -> vm.sharing = b }) { open = null }; ShareWhenDone(vm) }
    val cs = MaterialTheme.colorScheme; val fmt = remember { SimpleDateFormat(tr("d. MMM", "MMM d"), if (app.velthar.data.Lang.en) Locale.ENGLISH else Locale.GERMAN) }
    Column(modifier) {
        Text(tr("✉️ Eure Briefe", "✉️ Your letters"), style = MaterialTheme.typography.titleMedium)
        androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth().padding(top = Gap.s), horizontalArrangement = Arrangement.spacedBy(Gap.m)) {
            items(all.size) { i -> val m = all[i]; val p = m.paper!!; Column(Modifier.width(190.dp)) {
                PaperCard(p, Modifier.fillMaxWidth(), small = true, onClick = { open = p })
                Text((if (m.role == "user") tr("von dir", "from you") else tr("von ${shortName(c)}", "from ${shortName(c)}")) + " · " + fmt.format(Date(m.time)), Modifier.padding(top = Gap.xs), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) } }
        } }
}

/** What you gave them your word on: a tap says you kept it, the cross lets it go without a word. */
@Composable
private fun YourWord(vm: AppViewModel, c: Character, modifier: Modifier) {
    val open = c.promises.filter { it.kept == 0L }.asReversed(); val kept = c.promises.count { it.kept > 0 }; if (open.isEmpty() && kept == 0) return
    val cs = MaterialTheme.colorScheme
    Surface(modifier, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
        Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("🤝", fontSize = 20.sp); Spacer(Modifier.width(Gap.s)); Text(tr("Dein Wort", "Your word"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (kept > 0) Text(tr("$kept gehalten", "$kept kept"), style = MaterialTheme.typography.labelLarge, color = cs.primary) }
            open.forEach { w -> Column {
                Text(app.velthar.game.Known.inQuotes(w.what), style = StoryText.copy(fontSize = 16.sp, lineHeight = 23.sp))
                Text(app.velthar.game.Promises.ago(w).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                    FilledTonalButton({ vm.keepWord(c.id, w) }, shapes = ButtonDefaults.shapes()) { Text(tr("Gehalten", "Kept")) }
                    TextButton({ vm.dropWord(c.id, w) }, shapes = ButtonDefaults.shapes()) { Text(tr("Hat sich erledigt", "Let it go")) } } } }
            if (open.isEmpty()) Text(tr("Gerade ist nichts offen.", "Nothing is open right now."), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
    }
}

/** Under the line in the chat with which it was given: open, or kept. A tap offers the same two ways as the chronicle. */
@Composable
internal fun GivenWord(w: app.velthar.data.Promise, keep: () -> Unit, drop: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val done = w.kept > 0; var ask by remember(w) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(bottom = 4.dp), contentAlignment = Alignment.CenterEnd) {
        Surface(onClick = { ask = true }, enabled = !done, shape = androidx.compose.foundation.shape.CircleShape, color = if (done) cs.primaryContainer else cs.surfaceContainerHigh, contentColor = if (done) cs.onPrimaryContainer else cs.onSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, if (done) cs.primary else cs.outlineVariant)) {
            Text(if (done) tr("🤝 Wort gehalten", "🤝 Word kept") else tr("🤝 Dein Wort", "🤝 Your word"), Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium) }
        DropdownMenu(ask, { ask = false }) {
            DropdownMenuItem({ Text(tr("Gehalten", "Kept")) }, { ask = false; keep() }); DropdownMenuItem({ Text(tr("Hat sich erledigt", "Let it go")) }, { ask = false; drop() }) }
    }
}

/** Under a line of theirs in which they gave you their word. */
@Composable
internal fun TheirWord(c: Character) = Surface(Modifier.padding(start = 42.dp, bottom = 6.dp), shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Text("🤝 " + tr("Versprochen von ${c.name.callName()}", "Promised by ${c.name.callName()}"), Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium) }

/** What they promised you: open, or already told what became of it. */
@Composable
private fun TheirVows(c: Character, modifier: Modifier) { if (c.vows.isEmpty()) return; val cs = MaterialTheme.colorScheme
    Surface(modifier, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
        Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Text(tr("Versprochen von ${c.name.callName()}", "Promised by ${c.name.callName()}"), style = MaterialTheme.typography.titleMedium)
            c.vows.takeLast(4).asReversed().forEach { w -> Column { Text(app.velthar.game.Known.inQuotes(w.what), style = StoryText.copy(fontSize = 16.sp, lineHeight = 23.sp))
                Text(app.velthar.game.Promises.ago(w).replaceFirstChar { it.uppercase() } + (if (w.kept > 0) tr(" · hat davon erzählt", " · told you about it") else tr(" · steht noch aus", " · still open")), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) } } } } }
