package app.velthar.ui

import androidx.compose.foundation.layout.*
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
    SectionTitle(tr("App-Update", "App update"))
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
