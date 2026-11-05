package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel

/** "Download over Wi-Fi or mobile data?" – shown before every model download. */
@Composable
fun DownloadChoiceDialog(vm: AppViewModel) {
    val p = vm.askDownload ?: return
    val onWifi = vm.deviceInfo.unmetered
    val size = "%.1f".format(p.sizeGb)
    AlertDialog(
        onDismissRequest = { vm.askDownload = null },
        icon = {
            Box(Modifier.size(64.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Default.CloudDownload, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        },
        title = { Text("KI-Modell herunterladen?", style = MaterialTheme.typography.headlineSmallEmphasized) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${p.label}\n$size GB · ${p.note}")
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (onWifi) Icons.Default.Wifi else Icons.Default.SignalCellularAlt, null)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (onWifi) "Du bist gerade im WLAN – der Download kostet kein Datenvolumen."
                            else "Du bist gerade mit mobilen Daten verbunden. $size GB können dein Datenvolumen stark belasten.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Text("Der Download läuft im Hintergrund weiter, auch wenn du die App schließt.", style = MaterialTheme.typography.labelMedium)
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ vm.confirmDownload(p, mobileData = false) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Icon(Icons.Default.Wifi, null); Spacer(Modifier.width(8.dp))
                    Text(if (onWifi) "Jetzt über WLAN laden" else "Nur über WLAN (wartet)")
                }
                FilledTonalButton({ vm.confirmDownload(p, mobileData = true) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Icon(Icons.Default.SignalCellularAlt, null); Spacer(Modifier.width(8.dp))
                    Text("Auch über mobile Daten")
                }
                TextButton({ vm.askDownload = null }, modifier = Modifier.fillMaxWidth()) { Text("Später") }
            }
        },
    )
}
