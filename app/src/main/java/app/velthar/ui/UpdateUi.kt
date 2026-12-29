package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.tr

/** Settings: installed version, "look for updates", and – when there is one – what's new and an update button. */
@Composable
fun UpdateSection(vm: AppViewModel) {
    Text(tr("Installiert: Version ${vm.appVersion}", "Installed: version ${vm.appVersion}"), style = MaterialTheme.typography.bodyMedium)
    val r = vm.update
    if (r != null) Card(Modifier.fillMaxWidth().padding(vertical = 8.dp), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(tr("Neu: Version ${r.version}", "New: version ${r.version}"), style = MaterialTheme.typography.titleMedium)
            if (r.size > 0) Text("%.1f MB".format(r.size / 1_048_576f), style = MaterialTheme.typography.labelMedium)
            // Release notes are the commit message: title line, then "- …" points.
            r.notes.lines().drop(1).filter { it.trim().startsWith("-") }.take(6).forEach {
                Text("• " + it.trim().removePrefix("-").trim(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
            }
            vm.updateProgress?.let { LinearWavyProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) }
            Button({ vm.installUpdate() }, enabled = vm.updateProgress == null, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(top = 10.dp)) {
                Text(tr("Jetzt aktualisieren", "Update now"))
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton({ vm.checkForUpdate() }, enabled = vm.updateProgress == null, shapes = ButtonDefaults.shapes()) { Text(tr("Nach Updates suchen", "Check for updates")) }
        if (app.velthar.data.Changelog.ENTRIES.isNotEmpty()) TextButton({ vm.showWhatsNew = true }) { Text(tr("Was ist neu?", "What's new?")) }
    }
    if (vm.updateStatus.isNotBlank()) Text(vm.updateStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    SwitchRow(tr("Automatisch nach Updates suchen", "Look for updates automatically"), vm.data.settings.autoUpdateCheck) { v -> vm.updateSettings { it.copy(autoUpdateCheck = v) } }
}

/** Home: a small card when a new version is waiting. */
@Composable
fun UpdateBanner(vm: AppViewModel) {
    val r = vm.update ?: return
    Card(onClick = { vm.installUpdate() }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.SystemUpdate, null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Update ${r.version} verfügbar", "Update ${r.version} available"), style = MaterialTheme.typography.titleMedium)
                Text(vm.updateProgress?.let { tr("Lädt … ${(it * 100).toInt()} %", "Downloading … ${(it * 100).toInt()} %") }
                    ?: listOf(vm.updateStatus, tr("Antippen zum Aktualisieren", "Tap to update")).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Pops up once per app start when a new version is waiting: what's new, "Update now" or "Later". */
@Composable
fun UpdateDialog(vm: AppViewModel) {
    val r = vm.update ?: return
    if (vm.updatePopupDismissed == r.version) return
    val close = { vm.updatePopupDismissed = r.version }
    AlertDialog(
        onDismissRequest = close,
        icon = { Icon(Icons.Default.SystemUpdate, null) },
        title = { Text(tr("Update ${r.version} ist da", "Update ${r.version} is out")) },
        text = {
            Column {
                Text(tr("Installiert: ${vm.appVersion}. Deine Spielstände bleiben erhalten.", "Installed: ${vm.appVersion}. Your saves are kept."),
                    style = MaterialTheme.typography.bodyMedium)
                val points = r.notes.lines().drop(1).filter { it.trim().startsWith("-") }.take(6)
                if (points.isNotEmpty()) Text(tr("Neu:", "What's new:"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
                points.forEach {
                    Text("• " + it.trim().removePrefix("-").trim(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                }
                if (r.size > 0) Text("%.1f MB".format(r.size / 1_048_576f), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            Button({ close(); vm.installUpdate() }, shapes = ButtonDefaults.shapes()) { Text(tr("Jetzt aktualisieren", "Update now")) }
        },
        dismissButton = { TextButton(close) { Text(tr("Später", "Later")) } },
    )
}

/**
 * "What's new": once after an update, and any time from System → Updates. What the version brought, in sections,
 * and under it what is good to know before you run into it.
 */
@Composable
fun WhatsNewDialog(vm: AppViewModel) {
    if (!vm.showWhatsNew && !vm.whatsNewPending) return
    // After an update: everything since the version you last read about. Opened by hand: all of it.
    val entries = (if (vm.showWhatsNew) emptyList() else app.velthar.data.Changelog.since(vm.data.settings.seenVersion)).ifEmpty { app.velthar.data.Changelog.ENTRIES }
    val e = entries.firstOrNull() ?: return
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = { vm.whatsNewSeen() },
        icon = { Text("🦉", style = MaterialTheme.typography.displaySmall) },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("Neu in Velthar ${e.version}", "New in Velthar ${e.version}"), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                Text(e.title, style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                entries.forEachIndexed { n, v ->
                    // A version you skipped follows under the newest one, with its own headline.
                    if (n > 0) {
                        HorizontalDivider(Modifier.padding(top = 20.dp, bottom = 14.dp))
                        Text(tr("Davor: Velthar ${v.version}", "Before that: Velthar ${v.version}"), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                        Text(v.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Text(v.intro, style = MaterialTheme.typography.bodyMedium)
                    v.sections.forEach { s ->
                        Text(s.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))
                        s.points.forEach {
                            Row(Modifier.padding(top = 4.dp)) {
                                Text("•", Modifier.width(14.dp), style = MaterialTheme.typography.bodyMedium, color = cs.primary)
                                Text(it, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if (v.notes.isNotEmpty()) Surface(Modifier.fillMaxWidth().padding(top = 16.dp), shape = MaterialTheme.shapes.large, color = cs.secondaryContainer) {
                        Column(Modifier.padding(12.dp)) {
                            Text(tr("Gut zu wissen", "Good to know"), style = MaterialTheme.typography.titleSmall)
                            v.notes.forEach { Text("– $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
                        }
                    }
                }
            }
        },
        confirmButton = { Button({ vm.whatsNewSeen() }, shapes = ButtonDefaults.shapes()) { Text(tr("Los geht's", "Let's go")) } },
    )
}

/** Once, for whoever already has some of Velthar's own people: their new names, or the old ones for good. */
@Composable
fun NewNamesDialog(vm: AppViewModel) {
    if (vm.data.settings.namesAsked) return
    val due = remember(vm.profile.characters) { app.velthar.data.NewNames.due(vm.profile) }; if (due.isEmpty()) return
    fun answer(take: Boolean) { if (take) vm.updateProfile { app.velthar.data.NewNames.take(it) }; vm.updateSettings { it.copy(namesAsked = true) } }
    AlertDialog({ }, icon = { Text(shown("🪶"), style = MaterialTheme.typography.displaySmall) }, title = { Text(tr("Neue Namen", "New names")) }, text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
        Text(tr("Velthars Figuren tragen jetzt Namen, die es wirklich gibt oder gab, aus aller Welt. Sollen deine auch so heißen?", "Velthar's characters now bear names that people really have or had, from all over the world. Should yours, too?"))
        due.forEach { (was, now) -> Row(Modifier.padding(top = 8.dp)) { Text(was, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant); Text("→", Modifier.padding(horizontal = 12.dp)); Text(now, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium) } }
        Text(tr("Sie bleiben, wer sie sind. Die neuen Namen stehen dann auch in euren alten Chats und Geschichten.", "They stay who they are. The new names then also appear in your old chats and stories."), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall) } },
        confirmButton = { Button({ answer(true) }) { Text(tr("Neue Namen", "New names")) } }, dismissButton = { TextButton({ answer(false) }) { Text(tr("Alte behalten", "Keep the old")) } })
}
