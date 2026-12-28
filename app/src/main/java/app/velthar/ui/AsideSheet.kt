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
import app.velthar.game.Eavesdrop
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Theaters

/** A quiet word with one of those at your side; the scene waits behind it. [first]: whom you took aside. */
@Composable
internal fun AsideSheet(vm: AppViewModel, s: Story, first: String, onFilm: (Aside) -> Unit = {}, onDismiss: () -> Unit) =
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { AsideTalk(vm, s, first, Modifier.imePadding(), onFilm) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AsideTalk(vm: AppViewModel, s: Story, first: String, modifier: Modifier = Modifier, onFilm: (Aside) -> Unit = {}) {
    val mates = Asides.mates(s, vm.profile); var who by remember { mutableStateOf(first.ifEmpty { s.asides.lastOrNull { it.lines.isEmpty() && !it.eyes }?.who.orEmpty() }) }
    val talkers = Eavesdrop.talkers(s, vm.profile); val listen = talkers.size >= 2 && s.learn.isBlank()
    @Composable fun Whom() { if (mates.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        mates.forEach { m -> FilterChip(who != EARS && m.id == (mates.firstOrNull { it.id == who } ?: mates.first()).id, { who = m.id }, { Text(shortName(m)) }, leadingIcon = { CharacterAvatar(m, 24.dp) }, modifier = Modifier.heightIn(min = 48.dp)) }
        if (listen) FilterChip(who == EARS, { who = EARS }, { Text(tr("Lauschen", "Listen in")) }, leadingIcon = { Icon(Icons.Default.Hearing, null, Modifier.size(20.dp)) }, modifier = Modifier.heightIn(min = 48.dp)) } }
    if (who == EARS && listen) { Column(modifier.fillMaxWidth().padding(horizontal = Gap.page).padding(bottom = Gap.l), verticalArrangement = Arrangement.spacedBy(Gap.m)) { Listening(vm, s, onFilm) { Whom() } }; return }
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
        Whom()
        if (said.isNotEmpty() || writing) Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            said.forEach { a -> MessageBubble(ChatMessage("user", a.asked)); MessageBubble(ChatMessage("assistant", a.told), them = c, onSpeak = { vm.speak(c, a.told) }) }
            if (writing) { sent?.let { MessageBubble(ChatMessage("user", it)) }; TypingBubble(c, tr("${shortName(c)} beugt sich zu dir …", "${shortName(c)} leans in …")) }
        }
        if (!writing && input.isBlank()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            remember(s.messages.size, s.asides.size, c.id) { Asides.openers(s, c) }.filter { o -> said.none { it.asked == o } }.forEach { o -> SuggestionChip({ input = o }, { Text(o) }, Modifier.heightIn(min = 48.dp)) } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(tr("Flüstere etwas …", "Whisper something …")) }, maxLines = 4, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { t -> input = (input.trimEnd() + " " + t).trim() } })
            Spacer(Modifier.width(Gap.s))
            FilledIconButton({ say(input) }, modifier = Modifier.size(56.dp), enabled = input.isNotBlank() && !writing, shapes = IconButtonDefaults.shapes()) { Icon(Icons.AutoMirrored.Filled.Send, tr("Flüstern", "Whisper")) }
        }
    }
}

internal const val EARS = "+ears"

/** Two of them talk, and you stand where they do not look. */
@Composable
private fun ColumnScope.Listening(vm: AppViewModel, s: Story, onFilm: (Aside) -> Unit, whom: @Composable () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    val heard = Eavesdrop.here(s); val busy = vm.isWaiting(Eavesdrop.key(s.id)); val two = remember(s.asides.size, s.companionIds) { heard?.lines?.map { it.who }?.distinct()?.mapNotNull(vm::character) ?: Eavesdrop.pair(s, vm.profile)?.toList().orEmpty() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        two.forEachIndexed { i, c -> Box(Modifier.offset(x = (-14 * i).dp)) { CharacterAvatar(c, 56.dp) } }
        Column(Modifier.weight(1f)) { Text(two.joinToString(tr(" und ", " and ")) { shortName(it) }, style = type.headlineSmall)
            Text(if (heard == null) tr("Sie stecken die Köpfe zusammen und glauben, du hörst nichts.", "They put their heads together and think you can't hear.") else if (heard.noticed) tr("Sie haben dich bemerkt.", "They noticed you.") else tr("Sie ahnen nicht, dass du es weißt.", "They have no idea that you know."), style = type.bodyMedium, color = cs.onSurfaceVariant) }
    }
    whom()
    if (heard != null) Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Gap.m)) { HeardLines(vm, heard) }
    if (heard != null && heardSet(s, heard) != null) Button({ onFilm(heard) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Default.Theaters, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Als Film ansehen", "Watch as a film")) }
    if (heard != null) FilledTonalButton({ if (app.velthar.ai.Speech.speaking) vm.stopSpeaking() else vm.listen(vm.linesOf(heard)) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(if (app.velthar.ai.Speech.speaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(if (app.velthar.ai.Speech.speaking) tr("Vorlesen beenden", "Stop reading") else tr("Mit ihren Stimmen hören", "Hear it in their voices")) }
    else Button({ vm.eavesdrop(s.id) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy && Eavesdrop.may(s, vm.profile)) { Icon(Icons.Default.Hearing, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(if (busy) tr("Du hältst den Atem an …", "You hold your breath …") else tr("Lauschen · 1 Nachricht", "Listen in · 1 message")) }
}
@Composable
private fun HeardLines(vm: AppViewModel, a: Aside) { val cs = MaterialTheme.colorScheme
    a.lines.forEach { l -> val c = vm.character(l.who); Row { if (c != null) CharacterAvatar(c, 32.dp)
        Column(Modifier.weight(1f).padding(start = Gap.m)) { Text(c?.let(::shortName) ?: a.told.lines().firstOrNull { it.endsWith(l.text) }?.substringBefore(':').orEmpty(), style = MaterialTheme.typography.labelMedium, color = cs.primary)
            Text(renderEmphasis(l.text, cs.onSurfaceVariant), style = StoryText.copy(fontSize = 16.sp, lineHeight = 23.sp)) } } } }
/** What two of them said among themselves, on the page where you heard it. */
@Composable
internal fun HeardNote(vm: AppViewModel, s: Story, a: Aside, onFilm: (Aside) -> Unit) { val cs = MaterialTheme.colorScheme; val shape = MaterialTheme.shapes.large
    Column(Modifier.fillMaxWidth().padding(vertical = Gap.s).clip(shape).border(1.dp, cs.outlineVariant, shape).clickable(onClickLabel = tr("Vorlesen", "Read aloud")) { vm.listen(vm.linesOf(a)) }.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Hearing, null, Modifier.size(18.dp), tint = cs.onSurfaceVariant); Text(tr("Belauscht: ${a.name}", "Overheard: ${a.name}") + if (a.noticed) tr(" · Sie haben dich bemerkt", " · They noticed you") else "", Modifier.weight(1f).padding(start = Gap.s), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            if (heardSet(s, a) != null) IconButton({ onFilm(a) }) { Icon(Icons.Default.Theaters, tr("Als Film ansehen", "Watch as a film"), tint = cs.primary) } }
        HeardLines(vm, a) } }

/** What was whispered, kept on the page where it happened. */
@Composable
internal fun AsideNote(a: Aside, c: Character?, onSpeak: () -> Unit) { val cs = MaterialTheme.colorScheme; val shape = MaterialTheme.shapes.large
    Row(Modifier.fillMaxWidth().padding(vertical = Gap.s).clip(shape).border(1.dp, cs.outlineVariant, shape).clickable(onClickLabel = tr("Vorlesen", "Read aloud"), onClick = onSpeak).padding(Gap.m)) {
        if (c != null) CharacterAvatar(c, 36.dp)
        Column(Modifier.weight(1f).padding(start = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
            Text(with(a.name.ifBlank { c?.let(::shortName) ?: "?" }) { tr("Beiseite mit $this", "Aside with $this") }, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            Text("— " + a.asked, style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp, fontStyle = FontStyle.Italic), color = Heart.color)
            Text(renderEmphasis(a.told, cs.onSurfaceVariant), style = StoryText.copy(fontSize = 16.sp, lineHeight = 23.sp)) } } }
