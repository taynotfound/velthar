package app.velthar.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.Character
import app.velthar.data.Lang
import app.velthar.data.WakeAlarm
import app.velthar.data.tr
import app.velthar.notify.Alarms
import java.util.Calendar

private val WEEK = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)

/** Chat menu → "Wecker". */
@Composable
fun AlarmDialog(vm: AppViewModel, c: Character, onDismiss: () -> Unit) = ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(true)) { AlarmSheet(vm, c, onDismiss) }

/** Every alarm there is, the next one on top, and below it a new one or the one tapped. */
@Composable
internal fun AlarmSheet(vm: AppViewModel, c: Character, done: () -> Unit) {
    val now = rememberNow(); val ctx = LocalContext.current; val cs = MaterialTheme.colorScheme; val all = vm.allAlarms(now)
    var editing by remember { mutableStateOf<WakeAlarm?>(null) }
    // The try-out comes in front of this sheet, and what was typed stays.
    if (vm.waking?.trial == true) androidx.compose.ui.window.Dialog({ vm.wakeOff() }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { WakeCall(vm) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.l).padding(bottom = Gap.l).imePadding().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Text(tr("Wecker", "Alarms"), style = MaterialTheme.typography.headlineSmall)
        val next = all.firstOrNull()?.let { a -> Alarms.next(a, now)?.let { a to it } }
        Text(if (next == null) tr("Kein Wecker gestellt.", "No alarm set.") else { val who = vm.character(next.first.characterId)?.let(::shortName) ?: "Velthar"; tr("$who weckt dich ${Alarms.until(next.second, now).trimEnd('.')}.", "$who wakes you ${Alarms.until(next.second, now).trimEnd('.')}.") },
            style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
        if (!vm.notificationsAllowed) Fix(tr("Benachrichtigungen sind aus, so bleibt der Wecker stumm.", "Notifications are off, so the alarm stays silent."), true) { ctx.open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
        if (!Alarms.mayFill(ctx)) Fix(tr("Bei gesperrtem Handy erscheint nur eine kleine Meldung statt des ganzen Bildes.", "On a locked phone there is only a small message instead of the full picture."), false) { ctx.open(Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", Uri.parse("package:" + ctx.packageName))) }
        if (!Alarms.mayBeExact(ctx)) Fix(tr("Das Handy darf den Wecker verschieben. Er kann ein paar Minuten zu spät klingeln.", "The phone may move the alarm. It can ring a few minutes late."), false) { ctx.open(Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM", Uri.parse("package:" + ctx.packageName))) }
        all.forEach { a -> val who = vm.character(a.characterId); val on = Alarms.next(a, now) != null
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = if (editing?.id == a.id) cs.secondaryContainer else cs.surfaceContainerHighest) {
                Row(Modifier.clip(MaterialTheme.shapes.large).clickable(onClickLabel = tr("Ändern", "Change")) { editing = if (editing?.id == a.id) null else a }.padding(Gap.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.m)) {
                    who?.let { CharacterAvatar(it, 44.dp) } ?: Icon(Icons.Default.Alarm, null)
                    Column(Modifier.weight(1f)) { Text("%02d:%02d".format(a.hour, a.minute), style = MaterialTheme.typography.headlineSmall, color = if (on) cs.onSurface else cs.onSurfaceVariant)
                        Text(listOf(vm.alarmLabel(a).substringAfter(" · "), a.reason).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
                    Switch(on, { x -> vm.saveAlarm(a.copy(enabled = x)) })
                } } }
        key(editing?.id) { AlarmForm(vm, c, editing) { editing = null } }
        TextButton(done, Modifier.align(Alignment.End)) { Text(tr("Schließen", "Close")) }
    }
}

private fun android.content.Context.open(i: Intent) { runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
@Composable
private fun Fix(text: String, bad: Boolean, go: () -> Unit) = Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = if (bad) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer) {
    Row(Modifier.padding(start = Gap.m, end = Gap.s), verticalAlignment = Alignment.CenterVertically) { Text(text, Modifier.weight(1f).padding(vertical = Gap.m), style = MaterialTheme.typography.bodyMedium); TextButton(go) { Text(tr("Erlauben", "Allow")) } } }

@Composable
private fun AlarmForm(vm: AppViewModel, c: Character, was: WakeAlarm?, done: () -> Unit) {
    val time = rememberTimePickerState(was?.hour ?: 7, was?.minute ?: 0, true)
    var days by remember { mutableStateOf(was?.days ?: emptySet()) }; var reason by remember { mutableStateOf(was?.reason.orEmpty()) }; var snooze by remember { mutableIntStateOf(was?.snooze ?: 9) }; var silent by remember { mutableStateOf(was?.silent == true) }
    val names = if (Lang.en) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su") else listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"); val cs = MaterialTheme.colorScheme
    val who = was?.let { vm.character(it.characterId) } ?: c
    fun made() = (was ?: WakeAlarm(characterId = c.id, hour = 0, minute = 0)).copy(hour = time.hour, minute = time.minute, days = days, reason = reason.trim(), snooze = snooze, silent = silent, enabled = true)
    Column(verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Text(if (was == null) tr("Neuer Wecker mit ${shortName(who)}", "New alarm with ${shortName(who)}") else tr("Wecker ändern", "Change the alarm"), style = MaterialTheme.typography.titleMedium)
        TimeInput(time, Modifier.align(Alignment.CenterHorizontally))
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { listOf(tr("Einmal", "Once") to emptySet(), tr("Werktags", "Weekdays") to WEEK.take(5).toSet(), tr("Täglich", "Daily") to WEEK.toSet()).forEach { (n, d) -> FilterChip(days == d, { days = d }, label = { Text(n) }, shape = MaterialTheme.shapes.medium) } }
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.xs)) { WEEK.zip(names).forEach { (d, n) -> val on = d in days
            Surface(selected = on, onClick = { days = if (on) days - d else days + d }, modifier = Modifier.weight(1f).height(48.dp), shape = MaterialTheme.shapes.medium, color = if (on) cs.primary else cs.surfaceContainerHighest, contentColor = if (on) cs.onPrimary else cs.onSurface) { Box(contentAlignment = Alignment.Center) { FitText(n, MaterialTheme.typography.labelLarge) } } } }
        OutlinedTextField(reason, { reason = it.take(Alarms.REASON_MOST) }, Modifier.fillMaxWidth(), label = { Text(tr("Wofür stehst du auf?", "What are you getting up for?")) }, placeholder = { Text(tr("Zahnarzt um neun", "Dentist at nine")) }, singleLine = true, shape = MaterialTheme.shapes.large)
        Text(tr("Schlummern dauert", "Snoozing takes"), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Alarms.SNOOZES.forEach { m -> FilterChip(snooze == m, { snooze = m }, label = { Text(tr("$m Min.", "$m min")) }, shape = MaterialTheme.shapes.medium) } }
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(tr("Nur vibrieren", "Vibrate only"), style = MaterialTheme.typography.bodyLarge); Text(tr("Wenn neben dir noch jemand schläft.", "For when somebody sleeps next to you."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
            Switch(silent, { silent = it }) }
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            OutlinedButton({ vm.tryAlarm(made()) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shapes = ButtonDefaults.shapes()) { FitText(tr("Ausprobieren", "Try it"), LocalTextStyle.current) }
            Button({ vm.saveAlarm(made()); done() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shapes = ButtonDefaults.shapes()) { FitText(if (was == null) tr("Stellen", "Set it") else tr("Speichern", "Save"), LocalTextStyle.current) } }
        if (was != null) TextButton({ vm.deleteAlarm(was.id); done() }, Modifier.align(Alignment.CenterHorizontally)) { Icon(Icons.Default.Delete, null, Modifier.padding(end = Gap.s)); Text(tr("Wecker löschen", "Delete the alarm")) }
    }
}
