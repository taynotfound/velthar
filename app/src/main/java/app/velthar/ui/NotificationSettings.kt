package app.velthar.ui

import app.velthar.data.tr

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel

/** Permission + per-type switches + reminder time. */
@Composable
fun NotificationSettings(vm: AppViewModel) {
    val ctx = LocalContext.current
    val s = vm.data.settings
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshNotificationPermission()
        if (!it) {
            // Denied permanently → open the system page.
            ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    if (!vm.notificationsAllowed) {
        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.NotificationsActive, null)
                Spacer(Modifier.width(12.dp))
                Text(tr("Benachrichtigungen sind aus.", "Notifications are off."), Modifier.weight(1f))
                Button({
                    if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }, shapes = ButtonDefaults.shapes()) { Text(tr("Erlauben", "Allow")) }
            }
        }
    }
    SwitchRow(tr("🦉 Tägliche Erinnerung an die Tagesfragen", "🦉 Daily reminder for the daily questions"), s.notifyDaily) { v -> vm.updateSettings { it.copy(notifyDaily = v) } }
    SwitchRow(tr("💌 Begleiter melden sich, wenn du 2 Tage weg warst", "💌 Companions reach out after 2 days away"), s.notifyCompanions) { v -> vm.updateSettings { it.copy(notifyCompanions = v) } }
    SwitchRow(tr("💬 Neue Antwort, während die App im Hintergrund ist", "💬 New reply while the app is in the background"), s.notifyReplies) { v -> vm.updateSettings { it.copy(notifyReplies = v) } }
    SwitchRow(tr("📱 Handy-Modell fertig geladen", "📱 Phone model finished downloading"), s.notifyModel) { v -> vm.updateSettings { it.copy(notifyModel = v) } }
    Text(tr("Uhrzeit für die tägliche Erinnerung", "Time for the daily reminder"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
    ChoiceGroup(listOf(9 to tr("9 Uhr", "9 am"), 13 to tr("13 Uhr", "1 pm"), 19 to tr("19 Uhr", "7 pm"), 21 to tr("21 Uhr", "9 pm")), s.notifyHour, { h ->
        vm.updateSettings { it.copy(notifyHour = h) }; vm.rescheduleNotifications()
    })
}
