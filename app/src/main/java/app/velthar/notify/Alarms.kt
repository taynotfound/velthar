package app.velthar.notify

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.velthar.MainActivity
import app.velthar.R
import app.velthar.data.Character
import app.velthar.data.Kind
import app.velthar.data.Store
import app.velthar.data.WakeAlarm
import app.velthar.data.kindOf
import app.velthar.data.tr
import java.util.Calendar

/**
 * Wake-up alarms: a character wakes the player. Uses Android's alarm clock (exact, shown in the
 * status bar, wakes the phone from Doze), a loud alarm-channel notification and – when tapped –
 * opens the chat, where the character says the wake-up line (and reads it aloud).
 */
object Alarms {
    const val CH_ALARM = "wake_alarm"
    const val EXTRA_ALARM = "wake_alarm_id"
    const val ACTION_FIRE = "app.velthar.alarm.FIRE"
    const val ACTION_SNOOZE = "app.velthar.alarm.SNOOZE"
    const val ACTION_DISMISS = "app.velthar.alarm.DISMISS"
    /** Shakes only: how a channel sounds can't be changed later, so it is one of its own. */
    const val CH_SOFT = "wake_alarm_soft"
    /** How often this morning was put off already. */
    const val EXTRA_SNOOZED = "wake_alarm_snoozed"
    val SNOOZES = listOf(5, 9, 15)
    const val REASON_MOST = 60

    /** An alarm rings even when whoever set out to do it is gone. */
    fun wakes(a: WakeAlarm, data: app.velthar.data.AppData): Pair<Character, String> { val p = data.profiles.firstOrNull { p -> p.characters.any { it.id == a.characterId } }
        val c = p?.characters?.first { it.id == a.characterId }?.takeIf { !it.dead }
        return (c ?: Character(id = a.characterId, name = "Velthar")) to p?.characters?.firstOrNull { it.isPlayer }?.name.orEmpty() }
    /** May it fill the screen, and ring to the minute? Newer phones let the player decide. */
    fun mayFill(ctx: Context) = Build.VERSION.SDK_INT < 34 || ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    fun mayBeExact(ctx: Context) = Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() != false
    /** What is said, without the stage directions; an animal has nothing else. */
    fun plain(line: String) = line.replace(Regex("\\*[^*]*\\*"), " ").replace(Regex("\\s+"), " ").trim().ifBlank { line.replace("*", "").trim() }
    /** "in 7 Std. 20 Min." */
    fun until(at: Long, now: Long): String { val m = ((at - now + 59_999) / 60_000).coerceAtLeast(0); val d = m / 1440; val h = m % 1440 / 60; val r = m % 60
        return listOfNotNull(if (d > 0) (if (d == 1L) tr("1 Tag", "1 day") else tr("$d Tagen", "$d days")) else null, if (h > 0) tr("$h Std.", "$h h") else null, if (r > 0 && d == 0L) tr("$r Min.", "$r min") else null).ifEmpty { listOf(tr("1 Min.", "1 min")) }.joinToString(" ", tr("in ", "in ")) }

    fun notificationId(alarmId: String) = 6000 + (alarmId.hashCode() and 0xfff)

    /** Next time this alarm rings after [now], or null (off, or a one-off that already rang). */
    fun next(a: WakeAlarm, now: Long): Long? {
        if (!a.enabled) return null
        if (a.days.isEmpty()) return a.onceAt.takeIf { it > now }
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, a.hour); set(Calendar.MINUTE, a.minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        repeat(8) {
            if (cal.timeInMillis > now && cal.get(Calendar.DAY_OF_WEEK) in a.days) return cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return null
    }

    /** A one-off alarm: today if the time is still ahead, otherwise tomorrow. */
    fun onceAt(hour: Int, minute: Int, now: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val ch = NotificationChannel(CH_ALARM, tr("Wecker", "Alarms"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = tr("Ein Charakter weckt dich", "A character wakes you up")
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        val soft = NotificationChannel(CH_SOFT, tr("Wecker, nur Vibration", "Alarms, vibration only"), NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); enableVibration(true); vibrationPattern = longArrayOf(0, 900, 500, 900, 500, 900, 1200); lockscreenVisibility = Notification.VISIBILITY_PUBLIC; setBypassDnd(true) }
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(ch, soft))
    }

    private fun receiverIntent(ctx: Context, action: String, alarmId: String, code: Int, snoozed: Int = 0) =
        PendingIntent.getBroadcast(ctx, code, Intent(ctx, AlarmReceiver::class.java).setAction(action).putExtra(EXTRA_ALARM, alarmId).putExtra(EXTRA_SNOOZED, snoozed),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun openIntent(ctx: Context, a: WakeAlarm, code: Int, snoozed: Int = 0) =
        PendingIntent.getActivity(ctx, code, Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ALARM, a.id); putExtra(EXTRA_SNOOZED, snoozed)
            putExtra(Notify.EXTRA_CHAT, a.characterId)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Sets the alarm with Android's alarm clock; [at] overrides the regular time (snooze). */
    fun schedule(ctx: Context, a: WakeAlarm, at: Long? = null, snoozed: Int = 0) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val code = a.id.hashCode() + if (at != null) 1 else 0
        cancelPending(ctx, a.id, snooze = at != null)
        val time = at ?: next(a, System.currentTimeMillis()) ?: return
        val fire = receiverIntent(ctx, ACTION_FIRE, a.id, code, snoozed)
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                am.setAlarmClock(AlarmManager.AlarmClockInfo(time, PendingIntent.getActivity(ctx, code, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)), fire)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, fire)   // not exact, but still rings
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, fire)
        }
    }

    private fun cancelPending(ctx: Context, id: String, snooze: Boolean) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(receiverIntent(ctx, ACTION_FIRE, id, id.hashCode() + if (snooze) 1 else 0))
    }

    fun cancel(ctx: Context, id: String) {
        cancelPending(ctx, id, snooze = false); cancelPending(ctx, id, snooze = true)
        NotificationManagerCompat.from(ctx).cancel(notificationId(id))
    }

    fun scheduleAll(ctx: Context, alarms: List<WakeAlarm>) = alarms.forEach { if (it.enabled) schedule(ctx, it) else cancel(ctx, it.id) }

    /** The line for this morning: the prepared ones rotate by day, a personality-based one if none is ready. */
    fun lineFor(a: WakeAlarm, c: Character, player: String, day: Long, snoozed: Int = 0): String =
        if (snoozed > 0) again(c, player, snoozed) else a.lines.takeIf { it.isNotEmpty() }?.let { it[(day % it.size).toInt()] } ?: fallbackLine(c, player, day)

    /** You put it off, and they are back: patient once, less so the second time, and from the third on they mean it. */
    fun again(c: Character, player: String, times: Int): String { val who = player.ifBlank { tr("Schlafmütze", "sleepyhead") }; val warm = (c.traits["liebevoll"] ?: 0) + (c.traits["fuersorge"] ?: 0); val n = times.coerceIn(1, 3) - 1
        return when { c.kindOf == Kind.PET -> listOf(tr("*leckt dir einmal quer übers Ohr*", "*licks you once across the ear*"), tr("*zieht an der Decke, rückwärts, mit ganzem Einsatz*", "*tugs at the blanket, backwards, with everything it has*"), tr("*setzt sich auf dein Gesicht*", "*sits down on your face*"))[n]
            warm < -5 -> listOf(tr("Genug Mitleid für heute.", "That was all the pity I had."), tr("Noch einmal, und ich erzähle dem ganzen Dorf davon.", "Once more, and the whole village hears of it."), tr("Ich habe einen Eimer. Er ist voll. Such es dir aus.", "I have a bucket. It is full. Your choice."))[n]
            warm >= 8 -> listOf(tr("*setzt sich auf die Bettkante* Da bin ich wieder. Jetzt aber, $who?", "*sits on the edge of the bed* Here I am again. Now, $who?"), tr("*zieht die Decke ein Stück weg* Ich weiß, sie ist warm. Komm trotzdem.", "*pulls the blanket down a little* I know, it's warm. Come anyway."), tr("Zum dritten Mal, $who. Ich hab dich gern, und genau deshalb: raus.", "Third time, $who. I'm fond of you, and that's exactly why: up."))[n]
            else -> listOf(tr("So, das war die Verlängerung. Auf, $who.", "Right, that was extra time. Up, $who."), tr("*klopft lauter* Ich kann das den ganzen Morgen machen.", "*knocks louder* I can do this all morning."), tr("Dritter Versuch. Beim vierten singe ich.", "Third try. On the fourth I sing."))[n] } }

    /** "- Aufwachen!\n- *zieht die Decke weg*" → the lines; tags, empties and over-long rambles dropped. */
    fun parseLines(raw: String): List<String> =
        raw.replace(Regex("<[^>]+>[\\s\\S]*?</[^>]+>"), "").lines()
            .map { it.trim() }
            .filter { it.startsWith("-") || it.startsWith("•") || Regex("^\\d+[.)]").containsMatchIn(it) }
            .map { it.replace(Regex("^(-|•|\\d+[.)])\\s*"), "").trim().trim('"', '„', '“') }
            .filter { it.length in 4..240 }
            .take(3)

    fun fallbackLine(c: Character, player: String, day: Long): String {
        val who = player.ifBlank { tr("du Schlafmütze", "sleepyhead") }
        val warm = (c.traits["liebevoll"] ?: 0) + (c.traits["fuersorge"] ?: 0)
        val dom = c.traits["dominant"] ?: 0
        val pool = when {
            c.kindOf == Kind.PET -> listOf(tr("*stupst dich mit der kalten Nase an* …!", "*nudges you with a cold nose* …!"), tr("*springt aufs Bett und tritt dir auf den Bauch*", "*jumps on the bed and steps on your stomach*"), tr("*sitzt neben dem Kissen und starrt dich an. Sehr laut.*", "*sits by the pillow and stares at you. Very loudly.*"))
            warm < -5 -> listOf(tr("Aufstehen. Die Welt wartet nicht, und ich auch nicht.", "Get up. The world won't wait, and neither will I."), tr("*zieht dir die Decke weg* Morgen. Gern geschehen.", "*pulls the blanket away* Morning. You're welcome."), tr("Wenn du jetzt nicht aufstehst, erzähl ich allen, wie du schnarchst.", "Get up now or I tell everyone how you snore."))
            dom >= 6 -> listOf(tr("Auf, $who. Heute haben wir etwas vor.", "Up, $who. We have plans today."), tr("*öffnet die Vorhänge mit einem Ruck* Der Tag gehört dir – wenn du ihn dir nimmst.", "*throws the curtains open* The day is yours – if you take it."), tr("Ich zähle bis drei. Eins …", "I'm counting to three. One …"))
            warm >= 8 -> listOf(tr("*streicht dir sanft übers Haar* Guten Morgen, $who … Zeit aufzuwachen.", "*gently strokes your hair* Good morning, $who … time to wake up."), tr("Guten Morgen! Ich hab schon auf dich gewartet. Wie hast du geschlafen?", "Good morning! I've been waiting for you. How did you sleep?"), tr("*stellt dir etwas Warmes ans Bett* Aufwachen, $who. Der Tag ist schöner mit dir.", "*sets something warm by the bed* Wake up, $who. The day is better with you."))
            else -> listOf(tr("Guten Morgen, $who! Raus aus den Federn.", "Good morning, $who! Rise and shine."), tr("*klopft an* Aufwachen – ich hab dir was zu erzählen.", "*knocks* Wake up – I've got something to tell you."), tr("Morgen! Die Sonne ist schon da, jetzt fehlst nur noch du.", "Morning! The sun is up, now it's just you."))
        }
        return pool[(day % pool.size).toInt()]
    }

    fun ring(ctx: Context, a: WakeAlarm, c: Character, line: String, snoozed: Int = 0) {
        createChannel(ctx)
        val nid = notificationId(a.id)
        val open = openIntent(ctx, a, nid, snoozed)
        val portrait = c.portrait?.let { runCatching { app.velthar.ai.Portraits.load(ctx, it, 256) }.getOrNull() }
        val n = NotificationCompat.Builder(ctx, if (a.silent) CH_SOFT else CH_ALARM)
            .setSmallIcon(R.drawable.ic_stat_velthar)
            .setContentTitle("⏰ " + tr("${c.name} weckt dich", "${c.name} is waking you") + if (a.reason.isBlank()) "" else " · ${a.reason}")
            .setContentText(plain(line))
            .setStyle(NotificationCompat.BigTextStyle().bigText(plain(line)))
            .apply { portrait?.let { setLargeIcon(it) } }
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .setAutoCancel(true)
            .setOngoing(true)
            .setTimeoutAfter(10 * 60_000L)
            .addAction(0, tr("Schlummern (${a.snooze} Min.)", "Snooze (${a.snooze} min)"), receiverIntent(ctx, ACTION_SNOOZE, a.id, nid + 1, snoozed))
            .addAction(0, tr("Aus", "Stop"), receiverIntent(ctx, ACTION_DISMISS, a.id, nid + 2))
            .build()
        n.flags = n.flags or Notification.FLAG_INSISTENT   // the sound repeats until the player reacts
        try { NotificationManagerCompat.from(ctx).notify(nid, n) } catch (_: SecurityException) { }
    }
}

/** Rings alarms, handles snooze/stop, and sets all alarms again after a reboot, update or clock change. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val data = Store(ctx).load()
        val alarms = data.settings.alarms
        when (intent.action) {
            Alarms.ACTION_FIRE -> {
                val a = alarms.firstOrNull { it.id == intent.getStringExtra(Alarms.EXTRA_ALARM) } ?: return
                val snoozed = intent.getIntExtra(Alarms.EXTRA_SNOOZED, 0)
                if (a.days.isNotEmpty() && snoozed == 0) Alarms.schedule(ctx, a)     // the next morning first, whatever happens to this one
                val (c, player) = Alarms.wakes(a, data)
                Alarms.ring(ctx, a, c, Alarms.lineFor(a, c, player, app.velthar.data.localDay(), snoozed), snoozed)
            }
            Alarms.ACTION_SNOOZE -> {
                val a = alarms.firstOrNull { it.id == intent.getStringExtra(Alarms.EXTRA_ALARM) } ?: return
                NotificationManagerCompat.from(ctx).cancel(Alarms.notificationId(a.id))
                Alarms.schedule(ctx, a, at = System.currentTimeMillis() + a.snooze * 60_000L, snoozed = intent.getIntExtra(Alarms.EXTRA_SNOOZED, 0) + 1)
            }
            Alarms.ACTION_DISMISS -> intent.getStringExtra(Alarms.EXTRA_ALARM)?.let { NotificationManagerCompat.from(ctx).cancel(Alarms.notificationId(it)) }
            else -> Alarms.scheduleAll(ctx, alarms)   // BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET, TIMEZONE_CHANGED
        }
    }
}
