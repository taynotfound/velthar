package app.velthar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*
import app.velthar.game.AskAll

/** One question to everybody, and their answers side by side (game/AskAll.kt). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskAllScreen(vm: AppViewModel, back: () -> Unit, go: (Screen) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    val folk = remember(vm.profile.characters) { AskAll.folk(vm.profile) }; val all = vm.profile.askedAll; val busy = vm.isWaiting(AskAll.KEY); var fresh by rememberSaveable { mutableStateOf(all.isEmpty()) }; var open by rememberSaveable { mutableStateOf(all.lastOrNull()?.time ?: 0L) }
    var ask by rememberDraft(vm, AskAll.KEY); var who by rememberSaveable { mutableStateOf(folk.take(AskAll.MOST).map { it.id }) }; var newest by remember { mutableLongStateOf(all.lastOrNull()?.time ?: 0L) }; var came by remember { mutableLongStateOf(0L) }
    LaunchedEffect(all.lastOrNull()?.time) { val t = all.lastOrNull()?.time ?: 0L; if (t > newest) { newest = t; open = t; came = t; fresh = false; ask = "" } }
    Scaffolded(tr("Rundfrage", "Ask around"), back, bottom = { if (fresh) Button({ vm.askAll(ask, who) }, Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp), enabled = !busy && ask.isNotBlank() && who.isNotEmpty()) {
        if (busy) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(Gap.s)) }; Text(if (busy) tr("Du fragst herum …", "You ask around …") else tr("Alle fragen · 1 Nachricht", "Ask them all · 1 message")) }
        else FilledTonalButton({ fresh = true }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gap.page, vertical = Gap.s).heightIn(min = 56.dp)) { Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Etwas anderes fragen", "Ask something else")) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            if (fresh) {
                Text(tr("Eine Frage an alle. Jeder antwortet für sich, und niemand hört die anderen.", "One question for everybody. Each of them answers alone, and nobody hears the others."), style = type.bodyLarge, color = cs.onSurfaceVariant)
                OutlinedTextField(ask, { ask = it.take(AskAll.LONGEST) }, Modifier.fillMaxWidth(), enabled = !busy, placeholder = { Text(tr("Was willst du wissen?", "What do you want to know?")) }, minLines = 2, maxLines = 4, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { t -> ask = (ask.trimEnd() + " " + t).trim().take(AskAll.LONGEST) } })
                if (ask.isBlank()) FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) { remember { AskAll.ideas(System.currentTimeMillis() / 86_400_000L) }.forEach { q -> SuggestionChip({ ask = q }, { Text(q) }, Modifier.heightIn(min = 48.dp)) } }
                Text(tr("Wen fragst du? (${who.size} von höchstens ${AskAll.MOST})", "Whom do you ask? (${who.size} of ${AskAll.MOST} at most)"), Modifier.padding(top = Gap.s), style = type.titleMedium)
                PickFolk(folk, who, AskAll.MOST) { who = it }
                if (all.isNotEmpty()) Text(tr("Schon gefragt", "Already asked"), Modifier.padding(top = Gap.m), style = type.titleMedium)
                all.reversed().forEach { a -> Surface(onClick = { open = a.time; fresh = false }, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.ask, Modifier.weight(1f).padding(end = Gap.m), style = type.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis); AvatarStack(a.answers.mapNotNull { vm.character(it.who) }.take(4), 28.dp, ring = cs.surfaceContainerHigh) } } }
            } else (all.firstOrNull { it.time == open } ?: all.lastOrNull())?.let { a -> Answers(vm, a, a.time == came, go) }
            Spacer(Modifier.height(Gap.l))
        }
    }
}

@Composable
private fun Answers(vm: AppViewModel, a: AskedAll, arriving: Boolean, go: (Screen) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    Text(a.ask, Modifier.padding(vertical = Gap.s), style = type.headlineMedium)
    a.answers.forEachIndexed { i, l -> val c = vm.character(l.who) ?: return@forEachIndexed; key(a.time, l.who) {
        // They come in one after the other, as if you went from door to door.
        val there = remember { MutableTransitionState(!arriving).apply { targetState = true } }
        AnimatedVisibility(there, enter = fadeIn(tween(420, i * 380)) + slideInVertically(tween(420, i * 380)) { it / 3 }) { Row(Modifier.fillMaxWidth()) {
            Box(Modifier.clip(androidx.compose.foundation.shape.CircleShape).clickable(onClickLabel = shortName(c)) { go(Screen.Chat(c.id)) }) { CharacterAvatar(c, 56.dp) }
            Surface(shape = RoundedCornerShape(topStart = 6.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 24.dp), color = cs.surfaceContainerHigh, modifier = Modifier.weight(1f).padding(start = Gap.m)) { Column(Modifier.padding(start = Gap.l, end = Gap.s, top = Gap.m, bottom = Gap.xs)) {
                Text(shortName(c), style = type.labelLarge, color = cs.primary); Text(renderEmphasis(l.text, cs.onSurfaceVariant), Modifier.padding(top = Gap.xs, end = Gap.s), style = StoryText)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { TextButton({ vm.goOnWith(a.time, c.id); go(Screen.Chat(c.id)) }, contentPadding = PaddingValues(horizontal = 0.dp)) { Text(if (c.id in a.taken) tr("Zum Chat", "To the chat") else tr("Weiterreden", "Go on talking")) }
                    Spacer(Modifier.weight(1f)); IconButton({ vm.speak(c, l.text) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, tr("Vorlesen", "Read aloud"), Modifier.size(20.dp), tint = cs.onSurfaceVariant) } } } } } } } }
}
