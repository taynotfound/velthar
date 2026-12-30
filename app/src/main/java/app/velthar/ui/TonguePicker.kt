package app.velthar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.tr
import app.velthar.game.Tongues

/** Which language somebody speaks, and the voice for it, loaded only when it is wanted. */
@Composable
internal fun TonguePicker(vm: AppViewModel, tongue: String, help: Boolean, onPick: (String, Boolean) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; var open by remember { mutableStateOf(false) }; val t = Tongues.of(tongue)
    Column(Modifier.fillMaxWidth().padding(vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
        Surface({ open = true }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHighest) { Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.m)) { Icon(Icons.Default.Translate, null, tint = cs.primary)
            Column(Modifier.weight(1f)) { Text(tr("Spricht", "Speaks"), style = type.labelMedium, color = cs.onSurfaceVariant); Text(t?.name ?: tr("Deutsch", "English"), style = type.titleMedium) }; Icon(Icons.Default.UnfoldMore, tr("Sprache wählen", "Choose a language")) } }
        if (t != null) { SwitchRow(tr("Übersetzung dahinter", "Translation behind it"), help) { onPick(tongue, it) }
            val pack = vm.voiceMissing(t); val at = vm.voiceInstall
            Text(voiceOf(t), style = type.bodySmall, color = cs.onSurfaceVariant)
            if (at != null) WavyProgress(at.second) else if (pack != null) FilledTonalButton({ vm.installVoices(pack) }) { Icon(Icons.Default.Download, null); Spacer(Modifier.width(Gap.s)); Text(tr("Stimme laden (${pack.mb} MB)", "Download the voice (${pack.mb} MB)")) } } }
    if (open) TongueSheet(tongue, { open = false }) { open = false; onPick(it, help) } }

private fun voiceOf(t: Tongues.Tongue) = if (t.own) tr("Eigene Stimme, läuft auf dem Handy.", "A voice of its own, runs on the phone.") else if (t.voice == null) tr("Gesprochen von der Stimme deines Handys, falls sie diese Sprache kann.", "Spoken by your phone's voice, if it knows this language.") else Tongues.ALL.first { it.code == t.voice }.let { tr("Eine eigene Stimme gibt es nicht; vorgelesen wird es mit der Stimme für ${it.name}.", "There is no voice of its own; it is read with the one for ${it.name}.") }

@Composable
internal fun TongueSheet(now: String, onDismiss: () -> Unit, onPick: (String) -> Unit) = ModalBottomSheet(onDismiss) { TongueList(now, onPick) }

@Composable
internal fun TongueList(now: String, onPick: (String) -> Unit) { var q by remember { mutableStateOf("") }; val all = remember(q) { Tongues.offered(q) }; val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 20.dp)) { OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text(tr("Sprache suchen", "Search a language")) }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = MaterialTheme.shapes.large)
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(top = Gap.s), contentPadding = PaddingValues(bottom = 28.dp)) {
            @Composable fun line(name: String, note: String, on: Boolean, pick: () -> Unit) = ListItem({ Text(name) }, Modifier.clickable(onClick = pick), supportingContent = if (note.isEmpty()) null else ({ Text(note, maxLines = 1, overflow = TextOverflow.Ellipsis) }), trailingContent = if (on) ({ Icon(Icons.Default.Check, null, tint = cs.primary) }) else null, colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
            if (q.isBlank()) item("home") { line(tr("Deutsch", "English"), tr("wie die App", "like the app"), Tongues.of(now) == null) { onPick("") } }
            fun head(key: String, text: String) = item(key) { Text(text, Modifier.padding(start = Gap.l, top = Gap.l, bottom = Gap.xs), style = MaterialTheme.typography.titleSmall, color = cs.primary) }
            fun part(key: String, title: String, l: List<Tongues.Tongue>) { if (l.isEmpty()) return; head(key, title); items(l, key = { it.code }) { t -> line(t.name, if (t.made) "„${t.hello}“" else "", t.code == now) { onPick(t.code) } } }
            part("own", tr("Mit eigener Stimme", "With a voice of its own"), all.filter { it.own }); part("made", tr("Erfundene Sprachen", "Invented languages"), all.filter { it.made }); part("more", tr("Weitere Sprachen", "More languages"), all.filter { !it.own && !it.made })
        } } }
