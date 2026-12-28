package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Visibility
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
import app.velthar.game.Eyes

/** Page [i] of [s] once more, seen by one of those who were there (game/Eyes.kt). */
@Composable
internal fun EyesSheet(vm: AppViewModel, s: Story, i: Int, onFilm: (Aside) -> Unit, onDismiss: () -> Unit) = ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { EyesView(vm, s, i, onFilm = onFilm) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EyesView(vm: AppViewModel, s: Story, i: Int, first: String = "", onFilm: (Aside) -> Unit = {}) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    val all = remember(s.id, i) { Eyes.order(s, vm.profile, i) }; var who by remember { mutableStateOf(first) }; val c = all.firstOrNull { it.id == who } ?: all.firstOrNull() ?: return
    val seen = Eyes.seen(s, i, c.id); val busy = vm.isWaiting(Eyes.key(s.id)); val n = shortName(c)
    Column(Modifier.fillMaxWidth().padding(horizontal = Gap.page).padding(bottom = Gap.l), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) { CharacterAvatar(c, 64.dp)
            Column(Modifier.weight(1f).padding(start = Gap.m)) { Text(Eyes.title(n), style = type.headlineSmall); Text(tr("Dieselbe Seite noch einmal, und was dir niemand gesagt hat.", "The same page once more, and what nobody told you."), style = type.bodyMedium, color = cs.onSurfaceVariant) } }
        if (all.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) { all.forEach { m -> FilterChip(m.id == c.id, { who = m.id }, { Text(shortName(m)) }, Modifier.heightIn(min = 48.dp), enabled = !busy, leadingIcon = { CharacterAvatar(m, 24.dp) }) } }
        if (seen != null) { Text(renderEmphasis(seen.told, cs.onSurfaceVariant), Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), style = StoryText.copy(fontStyle = FontStyle.Italic))
            if (heardSet(s, seen) != null) Button({ onFilm(seen) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Default.Theaters, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Als Film ansehen", "Watch as a film")) }
            FilledTonalButton({ if (app.velthar.ai.Speech.speaking) vm.stopSpeaking() else vm.speak(c, seen.told) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(if (app.velthar.ai.Speech.speaking) tr("Vorlesen beenden", "Stop reading") else tr("$n erzählen lassen", "Let $n tell it")) } }
        else { Text(Eyes.page(s, i)?.text.orEmpty().replace("*", "").replace(Regex("\\s+"), " ").trim().let { if (it.length <= 180) it else it.take(180).trimEnd() + " …" }, style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp), color = cs.onSurfaceVariant)
            Button({ vm.seeThrough(s.id, i, c.id) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) { if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.Visibility, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(if (busy) tr("$n denkt zurück …", "$n thinks back …") else tr("Hinsehen · 1 Nachricht", "Look · 1 message")) } }
    }
}

/** What somebody saw, kept below the page they saw it on. */
@Composable
internal fun EyesNote(a: Aside, c: Character?, onFilm: (() -> Unit)?, onSpeak: () -> Unit) { val cs = MaterialTheme.colorScheme; val shape = MaterialTheme.shapes.large
    Row(Modifier.fillMaxWidth().padding(vertical = Gap.s).height(IntrinsicSize.Min).clip(shape).background(cs.surfaceContainerHigh).clickable(onClickLabel = tr("Vorlesen", "Read aloud"), onClick = onSpeak)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(cs.primary))
        Column(Modifier.weight(1f).padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) { if (c != null) CharacterAvatar(c, 32.dp); Text(Eyes.title(a.name), Modifier.weight(1f).padding(horizontal = Gap.s), style = MaterialTheme.typography.labelLarge, color = cs.primary); if (onFilm != null) IconButton(onFilm) { Icon(Icons.Default.Theaters, tr("Als Film ansehen", "Watch as a film"), tint = cs.primary) } else Icon(Icons.Default.Visibility, null, Modifier.size(18.dp), tint = cs.onSurfaceVariant) }
            Text(renderEmphasis(a.told, cs.onSurfaceVariant), style = StoryText.copy(fontSize = 16.sp, lineHeight = 24.sp, fontStyle = FontStyle.Italic)) } } }
