package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.Character
import app.velthar.data.Lang
import app.velthar.data.WakeAlarm
import app.velthar.data.tr
import java.util.Calendar

private val WEEK = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)

/** Chat menu → "Wecker": the character's alarms, and a new one (time + weekdays; none = once). */
@Composable
fun AlarmDialog(vm: AppViewModel, c: Character, onDismiss: () -> Unit) {
    val alarms = vm.alarmsFor(c.id)
    val time = rememberTimePickerState(initialHour = 7, initialMinute = 0, is24Hour = true)
    var days by remember { mutableStateOf(setOf<Int>()) }
    val dayNames = if (Lang.en) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su") else listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Alarm, null) },
        title = { Text(tr("${shortName(c)} weckt dich", "${shortName(c)} wakes you")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                alarms.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(vm.alarmLabel(a) + if (a.days.isEmpty() && a.onceAt < System.currentTimeMillis()) tr(" (vorbei)", " (past)") else "",
                            Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Switch(a.enabled, { on -> vm.saveAlarm(a.copy(enabled = on)) })
                        IconButton({ vm.deleteAlarm(a.id) }) { Icon(Icons.Default.Delete, tr("Löschen", "Delete")) }
                    }
                }
                if (alarms.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(tr("Neuer Wecker", "New alarm"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 8.dp))
                TimeInput(time)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WEEK.zip(dayNames).forEach { (d, n) ->
                        FilterChip(d in days, { days = if (d in days) days - d else days + d }, label = { Text(n) })
                    }
                }
                Text(if (days.isEmpty()) tr("Kein Tag gewählt: klingelt einmal.", "No day picked: rings once.") else tr("Klingelt an den gewählten Tagen.", "Rings on the picked days."),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tr("Mit Weckton, auch auf dem Sperrbildschirm. Antippen öffnet den Chat – ${shortName(c)} weckt dich mit eigenen Worten und liest sie vor.",
                    "With an alarm sound, even on the lock screen. Tapping opens the chat – ${shortName(c)} wakes you in their own words and reads them aloud."),
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                if (!vm.notificationsAllowed) Text(tr("⚠️ Benachrichtigungen sind aus – ohne sie bleibt der Wecker stumm.", "⚠️ Notifications are off – without them the alarm stays silent."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
            }
        },
        confirmButton = {
            Button({ vm.saveAlarm(WakeAlarm(characterId = c.id, hour = time.hour, minute = time.minute, days = days)); days = emptySet() }, shapes = ButtonDefaults.shapes()) {
                Text(tr("Wecker stellen", "Set alarm"))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr("Schließen", "Close")) } },
    )
}
