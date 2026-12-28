package app.velthar.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*
import app.velthar.game.AskAll
import app.velthar.game.Telling

/** You tell, they play (game/Telling.kt). [with]: whom you came with. */
@Composable
fun TellScreen(vm: AppViewModel, with: List<String>, back: () -> Unit, go: (Screen) -> Unit) {
    var open by rememberSaveable { mutableStateOf(Telling.running(vm.profile)?.id) }; val t = vm.profile.told.firstOrNull { it.id == open }
    if (t == null) Begin(vm, with, back) { open = it } else Tale(vm, t, back, go) { open = null }
}

@Composable
private fun Begin(vm: AppViewModel, with: List<String>, back: () -> Unit, open: (String) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    val folk = remember(vm.profile.characters) { AskAll.folk(vm.profile) }; var who by rememberSaveable { mutableStateOf(with.filter { id -> folk.any { it.id == id } }.ifEmpty { folk.map { it.id } }.take(1)) }; var words by rememberDraft(vm, "tell:new")
    Scaffolded(tr("Du erzählst", "You tell the tale"), back, bottom = { Button({ who.firstOrNull()?.let { id -> vm.beginTelling(id, words)?.let { words = ""; open(it) } } }, Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp), enabled = who.isNotEmpty() && words.isNotBlank()) { Text(tr("Anfangen · 1 Nachricht", "Begin · 1 message")) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Text(tr("Diesmal bist du der Erzähler. Du sagst, was geschieht, und jemand anderes muss damit zurechtkommen. Wird es riskant, fällt der Würfel, und was daraus wird, bestimmst du.", "This time you are the narrator. You say what happens, and somebody else has to cope with it. When it gets risky the die is cast, and what comes of it is up to you."), style = type.bodyLarge, color = cs.onSurfaceVariant)
            Text(tr("Wie fängt es an?", "How does it begin?"), style = type.titleMedium)
            OutlinedTextField(words, { words = it.take(Telling.LONGEST) }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Du stehst vor …", "You are standing in front of …")) }, minLines = 3, maxLines = 8, textStyle = StoryText, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { x -> words = (words.trimEnd() + " " + x).trim().take(Telling.LONGEST) } })
            if (words.isBlank()) remember { Telling.beginnings(System.currentTimeMillis() / 86_400_000L) }.forEach { (title, first) -> val room = remember(first) { roomFor(first) ?: Room.LOOKOUT }
                Surface(onClick = { words = first }, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Row(Modifier.height(IntrinsicSize.Min)) {
                    ScenePainting(remember(first) { View(room, 0.7f, weatherFor(first), "velthar", visualSeed(title)) }, Modifier.width(92.dp).fillMaxHeight())
                    Column(Modifier.weight(1f).padding(Gap.m)) { Text(title, style = type.titleMedium); Text(first, Modifier.padding(top = Gap.xs), style = type.bodyMedium, color = cs.onSurfaceVariant) } } } }
            Text(tr("Wer spielt?", "Who plays?"), Modifier.padding(top = Gap.s), style = type.titleMedium); PickFolk(folk, who, 2) { who = it.takeLast(1) }
            val old = vm.profile.told.reversed(); if (old.isNotEmpty()) Text(tr("Schon erzählt", "Told before"), Modifier.padding(top = Gap.m), style = type.titleMedium)
            old.forEach { t -> val c = vm.character(t.who); Surface(onClick = { open(t.id) }, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) { if (c != null) CharacterAvatar(c, 40.dp)
                Column(Modifier.weight(1f).padding(start = Gap.m)) { Text(t.title, style = type.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(tr("mit ${t.name}", "with ${t.name}") + if (t.closing.isBlank()) tr(" · noch offen", " · still open") else "", style = type.bodySmall, color = cs.onSurfaceVariant) } } } }
            Spacer(Modifier.height(Gap.l)) } } }

@Composable
private fun Tale(vm: AppViewModel, t: ToldTale, back: () -> Unit, go: (Screen) -> Unit, leave: () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val c = vm.character(t.who)
    val busy = vm.isWaiting(Telling.key(t.id)); var words by rememberDraft(vm, "tell:${t.id}"); val scroll = rememberScrollState(); var drop by remember { mutableStateOf(false) }
    LaunchedEffect(t.lines.size, busy, t.closing) { withFrameNanos {}; scroll.animateScrollTo(scroll.maxValue) }
    if (drop) SureDialog(tr("Geschichte löschen?", "Delete the tale?"), tr("»${t.title}« ist dann weg. ${t.name} erinnert sich nur, wenn sie zu Ende erzählt war.", "\"${t.title}\" will be gone. ${t.name} only remembers it if it was told to the end."), tr("Löschen", "Delete"), { drop = false }) { drop = false; vm.dropTelling(t.id); leave() }
    // The picture follows what you tell.
    val told = remember(t.lines.size) { Telling.places(t) }; val room = remember(t.lines.size) { told.firstNotNullOfOrNull { roomFor(it) } ?: Room.WOODS }; val sky = remember(t.lines.size) { told.firstNotNullOfOrNull { x -> weatherFor(x).takeIf { it != Weather.CLEAR } } ?: Weather.CLEAR }; val night = remember(t.lines.size) { told.firstNotNullOfOrNull { nightFor(it) } ?: 0.45f }
    Scaffolded(t.title, back, actions = { IconButton({ drop = true }) { Icon(Icons.Default.DeleteOutline, tr("Geschichte löschen", "Delete the tale")) } }, bottom = {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            if (t.closing.isNotBlank()) { FilledTonalButton(leave, Modifier.fillMaxWidth().padding(horizontal = Gap.page).heightIn(min = 52.dp)) { Text(tr("Noch eine erzählen", "Tell another one")) } }
            else if (t.lines.lastOrNull()?.role == "user") Button({ vm.tellOn(t.id) }, Modifier.fillMaxWidth().padding(horizontal = Gap.page).heightIn(min = 52.dp), enabled = !busy) { Text(if (busy) tr("${t.name} überlegt …", "${t.name} is thinking …") else tr("Noch einmal fragen · 1 Nachricht", "Ask again · 1 message")) }
            else {
                if (words.isBlank()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                    t.ideas.forEach { i -> SuggestionChip({ words = i }, { Text(i, Modifier.widthIn(max = 230.dp).padding(vertical = Gap.s), maxLines = 3, overflow = TextOverflow.Ellipsis) }) } }
                Row(Modifier.padding(horizontal = Gap.page), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(words, { words = it.take(Telling.LONGEST) }, Modifier.weight(1f), placeholder = { Text(tr("Und dann …", "And then …")) }, maxLines = 6, enabled = !busy, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { x -> words = (words.trimEnd() + " " + x).trim().take(Telling.LONGEST) } })
                    Spacer(Modifier.width(Gap.s)); FilledIconButton({ if (vm.tellOn(t.id, words)) words = "" }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp), enabled = words.isNotBlank() && !busy) { Icon(Icons.AutoMirrored.Filled.Send, tr("Erzählen", "Tell")) } }
                if (Telling.mayEnd(t)) TextButton({ if (vm.endTelling(t.id, words)) words = "" }, Modifier.align(Alignment.CenterHorizontally), enabled = !busy) { Icon(Icons.AutoMirrored.Filled.MenuBook, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(if (words.isBlank()) tr("Hier endet es · 1 Nachricht", "It ends here · 1 message") else tr("Das ist der letzte Satz · 1 Nachricht", "That is the last sentence · 1 message")) }
            } } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Crossfade(Triple(room, sky, night), Modifier.fillMaxWidth().height(if (sideways()) 90.dp else 150.dp).padding(horizontal = Gap.s).clip(MaterialTheme.shapes.large), label = "place") { (r, w, n) -> RoomScene(r, listOfNotNull(c?.let { Figure(it.id, shortName(it), "", Figure.Kind.COMPANION, character = it, pet = it.kindOf == Kind.PET) }), Modifier.fillMaxSize(), seed = Math.floorMod(t.id.hashCode(), 10_000), night = n, weather = w, names = false) }
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = Gap.page, vertical = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
                t.lines.forEachIndexed { i, m -> if (m.role == "user") Text(renderEmphasis(m.text, cs.onSurfaceVariant), Modifier.fillMaxWidth(), style = StoryText) else TheirMove(vm, c, t.name, m) }
                if (busy) TypingBubble(c, tr("${t.name} überlegt …", "${t.name} is thinking …"))
                if (t.closing.isNotBlank()) Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Ornament(Modifier.padding(vertical = Gap.m), width = 160.dp, glyph = "❦"); Text(tr("ENDE, erzählt von dir", "THE END, told by you"), Modifier.padding(bottom = Gap.m), style = type.labelLarge, color = cs.primary, textAlign = TextAlign.Center)
                    TheirMove(vm, c, t.name, ChatMessage("assistant", t.closing)); if (c != null) TextButton({ go(Screen.Chat(c.id)) }, Modifier.padding(top = Gap.s)) { Text(tr("Mit ${t.name} darüber reden", "Talk about it with ${t.name}")) } } } } }
}

@Composable
private fun TheirMove(vm: AppViewModel, c: Character?, name: String, m: ChatMessage) { val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = Gap.l)) { if (c != null) CharacterAvatar(c, 40.dp)
        Surface(onClick = { vm.speak(c, m.text) }, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh, modifier = Modifier.weight(1f).padding(start = Gap.s)) { Column(Modifier.padding(Gap.m)) { Text(name, style = MaterialTheme.typography.labelLarge, color = cs.primary)
            Text(renderEmphasis(m.text, cs.onSurfaceVariant), Modifier.padding(top = Gap.xs), style = StoryText.copy(fontSize = 16.sp, lineHeight = 24.sp, fontStyle = FontStyle.Italic)); m.roll?.let { RollCard(it, fresh = System.currentTimeMillis() - m.time < 2500, Modifier.padding(top = Gap.s)) } } } } }
