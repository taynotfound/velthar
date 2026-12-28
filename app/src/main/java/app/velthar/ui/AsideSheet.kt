package app.velthar.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Asides

/** A quiet word with one of those at your side; the scene waits behind it. [first]: whom you took aside. */
@Composable
internal fun AsideSheet(vm: AppViewModel, s: Story, first: String, onDismiss: () -> Unit) =
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { AsideTalk(vm, s, first, Modifier.imePadding()) }

@Composable
internal fun AsideTalk(vm: AppViewModel, s: Story, first: String, modifier: Modifier = Modifier) {
    val mates = Asides.mates(s, vm.profile); var who by remember { mutableStateOf(first.ifEmpty { s.asides.lastOrNull()?.who.orEmpty() }) }
    val c = mates.firstOrNull { it.id == who } ?: mates.firstOrNull() ?: return
    val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val writing = vm.isWaiting(Asides.key(s.id, c.id)); var input by rememberDraft(vm, "aside:${s.id}:${c.id}"); var sent by remember(c.id) { mutableStateOf<String?>(null) }
    val said = Asides.with(s, c.id).takeLast(4); val scroll = rememberScrollState()
    LaunchedEffect(said.size, writing) { if (!writing) sent = null; scroll.animateScrollTo(scroll.maxValue) }
    fun say(t: String) { if (t.isBlank()) return; vm.whisper(s.id, c.id, t.trim()); if (vm.isWaiting(Asides.key(s.id, c.id))) { sent = t.trim(); input = "" } }
    Column(modifier.fillMaxWidth().padding(horizontal = Gap.page).padding(bottom = Gap.l), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CharacterAvatar(c, 56.dp)
            Column(Modifier.weight(1f).padding(start = Gap.m)) { Text(tr("Leise mit ${shortName(c)}", "Quietly with ${shortName(c)}"), style = type.headlineSmall); Text(tr("Die Szene wartet. Niemand sonst hört zu.", "The scene waits. Nobody else is listening."), style = type.bodyMedium, color = cs.onSurfaceVariant) }
        }
        if (mates.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { mates.forEach { m -> val on = m.id == c.id
            FilterChip(on, { who = m.id }, { Text(shortName(m)) }, leadingIcon = { CharacterAvatar(m, 24.dp) }, modifier = Modifier.heightIn(min = 48.dp)) } }
        if (said.isNotEmpty() || writing) Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            said.forEach { a -> MessageBubble(ChatMessage("user", a.asked)); MessageBubble(ChatMessage("assistant", a.told), them = c, onSpeak = { vm.speak(c, a.told) }) }
            if (writing) { sent?.let { MessageBubble(ChatMessage("user", it)) }; TypingBubble(c, tr("${shortName(c)} beugt sich zu dir …", "${shortName(c)} leans in …")) }
        }
        if (!writing && input.isBlank()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            remember(s.messages.size) { Asides.openers(s) }.filter { o -> said.none { it.asked == o } }.forEach { o -> SuggestionChip({ input = o }, { Text(o) }, Modifier.heightIn(min = 48.dp)) } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(tr("Flüstere etwas …", "Whisper something …")) }, maxLines = 4, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { t -> input = (input.trimEnd() + " " + t).trim() } })
            Spacer(Modifier.width(Gap.s))
            FilledIconButton({ say(input) }, modifier = Modifier.size(56.dp), enabled = input.isNotBlank() && !writing, shapes = IconButtonDefaults.shapes()) { Icon(Icons.AutoMirrored.Filled.Send, tr("Flüstern", "Whisper")) }
        }
    }
}

/** What was whispered, kept on the page where it happened. */
@Composable
internal fun AsideNote(a: Aside, c: Character?, onSpeak: () -> Unit) { val cs = MaterialTheme.colorScheme; val shape = MaterialTheme.shapes.large
    Row(Modifier.fillMaxWidth().padding(vertical = Gap.s).clip(shape).border(1.dp, cs.outlineVariant, shape).clickable(onClickLabel = tr("Vorlesen", "Read aloud"), onClick = onSpeak).padding(Gap.m)) {
        if (c != null) CharacterAvatar(c, 36.dp)
        Column(Modifier.weight(1f).padding(start = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
            Text(with(a.name.ifBlank { c?.let(::shortName) ?: "?" }) { tr("Beiseite mit $this", "Aside with $this") }, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            Text("— " + a.asked, style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp, fontStyle = FontStyle.Italic), color = Heart.color)
            Text(renderEmphasis(a.told, cs.onSurfaceVariant), style = StoryText.copy(fontSize = 16.sp, lineHeight = 23.sp)) } } }
