package app.velthar.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import app.velthar.MainActivity
import app.velthar.R
import app.velthar.data.Character
import app.velthar.data.Store
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Whether the app UI is currently visible (reply notifications only when it isn't). */
object AppVisibility { @Volatile var foreground = false }

object Notify {
    const val CH_DAILY = "daily"
    const val CH_COMPANION = "companion"
    const val CH_REPLY = "reply"
    const val CH_MODEL = "model"
    const val EXTRA_CHAT = "open_chat"
    const val EXTRA_STORY = "open_story"

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        listOf(
            NotificationChannel(CH_DAILY, "Tagesfragen", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Tägliche Erinnerung an die zwei Fragen (+Münzen)" },
            NotificationChannel(CH_COMPANION, "Begleiter", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Deine Begleiter melden sich, wenn du länger nicht da warst" },
            NotificationChannel(CH_REPLY, "Antworten", NotificationManager.IMPORTANCE_HIGH).apply { description = "Neue Antwort, während die App im Hintergrund ist" },
            NotificationChannel(CH_MODEL, "KI-Modell", NotificationManager.IMPORTANCE_LOW).apply { description = "Handy-Modell fertig geladen" },
        ).forEach { nm.createNotificationChannel(it) }
    }

    fun permitted(ctx: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    fun show(ctx: Context, channel: String, id: Int, title: String, text: String, chatId: String? = null, storyId: String? = null) {
        if (!permitted(ctx)) return
        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            chatId?.let { putExtra(EXTRA_CHAT, it) }
            storyId?.let { putExtra(EXTRA_STORY, it) }
        }
        val pi = PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat_velthar)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (_: SecurityException) { }
    }

    /** Daily check at the chosen hour (WorkManager survives reboots and app restarts). */
    fun schedule(ctx: Context, hour: Int) {
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 7); set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val req = PeriodicWorkRequestBuilder<DailyWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("velthar-daily", ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    /** In-character "I miss you" line, chosen by the character's traits. */
    fun companionNudge(c: Character, player: String, day: Long): String {
        val warm = (c.traits["liebevoll"] ?: 0) + (c.traits["fuersorge"] ?: 0)
        val dom = c.traits["dominant"] ?: 0
        val cold = warm < -5
        val who = player.ifBlank { "du" }
        val pool = when {
            cold -> listOf("Ach, $who lebt noch? Erstaunlich.", "Ich hab nicht auf dich gewartet. Nur damit das klar ist.", "Du schuldest mir noch eine Antwort. Und eine Erklärung.")
            dom >= 6 -> listOf("Ich habe dich nicht entlassen, $who. Komm zurück.", "Zwei Tage. Erklär dich.", "Du wirst erwartet.")
            warm >= 8 -> listOf("Ich hab an dich gedacht, $who … erzählst du mir, wie dein Tag war?", "Hey du. Mir ist ohne dich langweilig.", "Ich hab dir was aufgehoben. Komm vorbei?")
            else -> listOf("Na, $who? Lange nichts gehört.", "Hier ist es ruhig ohne dich.", "Ich hab da eine Geschichte für dich …")
        }
        return pool[(day % pool.size).toInt()]
    }
}

/** Runs once a day: daily-questions reminder and companion nudges. */
class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val data = Store(applicationContext).load()
        val s = data.settings
        val profile = data.profiles.firstOrNull { it.id == data.activeProfileId } ?: data.profiles.firstOrNull() ?: return Result.success()
        if (!profile.onboarded) return Result.success()
        val today = System.currentTimeMillis() / 86_400_000L

        if (s.notifyDaily && profile.dailyAnswered != today) {
            Notify.show(applicationContext, Notify.CH_DAILY, 1001, "🦉 Pip hat zwei neue Fragen",
                "Beantworte die Tagesfragen und hol dir +20 Münzen. Deine Freinachrichten sind auch wieder aufgefüllt.")
        }
        if (s.notifyCompanions) {
            val twoDays = 2 * 86_400_000L
            val player = profile.characters.firstOrNull { it.isPlayer }?.name.orEmpty()
            val candidate = profile.characters.filter { !it.isPlayer && !it.dead }
                .mapNotNull { c -> profile.chats.firstOrNull { it.characterId == c.id }?.messages?.lastOrNull()?.let { c to it.time } }
                .filter { (_, last) -> System.currentTimeMillis() - last > twoDays }
                .maxByOrNull { (c, _) -> (if (c.isPartner) 1000 else 0) + c.affection }
            candidate?.let { (c, _) ->
                Notify.show(applicationContext, Notify.CH_COMPANION, 2000 + (c.id.hashCode() and 0xfff), c.name,
                    Notify.companionNudge(c, player, today), chatId = c.id)
            }
        }
        return Result.success()
    }
}
