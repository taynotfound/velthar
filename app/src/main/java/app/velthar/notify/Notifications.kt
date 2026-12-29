package app.velthar.notify

import app.velthar.data.callName
import app.velthar.data.kindOf
import app.velthar.data.tr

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

/** Whether the app UI is currently visible (no notifications while it is). */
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
            NotificationChannel(CH_DAILY, tr("Tagesfragen", "Daily questions"), NotificationManager.IMPORTANCE_DEFAULT).apply { description = tr("Tägliche Erinnerung an die zwei Fragen (+Münzen)", "Daily reminder for the two questions (+coins)") },
            NotificationChannel(CH_COMPANION, tr("Begleiter", "Companions"), NotificationManager.IMPORTANCE_DEFAULT).apply { description = tr("Deine Begleiter melden sich, wenn du länger nicht da warst", "Your companions reach out when you've been away a while") },
            NotificationChannel(CH_REPLY, tr("Antworten", "Replies"), NotificationManager.IMPORTANCE_HIGH).apply { description = tr("Neue Antwort, während die App im Hintergrund ist", "New reply while the app is in the background") },
            NotificationChannel(CH_MODEL, tr("KI-Modell", "AI model"), NotificationManager.IMPORTANCE_LOW).apply { description = tr("Handy-Modell fertig geladen", "Phone model finished downloading") },
        ).forEach { nm.createNotificationChannel(it) }
    }

    fun permitted(ctx: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    fun show(ctx: Context, channel: String, id: Int, title: String, text: String, chatId: String? = null, storyId: String? = null): Boolean {
        if (AppVisibility.foreground || !permitted(ctx)) return false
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
        return try { NotificationManagerCompat.from(ctx).notify(id, n); true } catch (_: SecurityException) { false }
    }

    // ---- what a companion wrote while the app was closed. It has to stand in the chat when it is opened.
    private fun told(ctx: Context) = ctx.getSharedPreferences("told", Context.MODE_PRIVATE)
    /** Shows [text] as a message of [c] and keeps it for the chat. */
    fun write(ctx: Context, id: Int, title: String, c: Character, text: String) { if (show(ctx, CH_COMPANION, id, title, text, chatId = c.id)) keep(ctx, c.id, text, System.currentTimeMillis()) }
    internal fun keep(ctx: Context, charId: String, text: String, time: Long) = told(ctx).edit().putString(charId, "$time|$text").putString("last:$charId", text).apply()
    /** The line of the last notification that has not reached the chat yet, and when it came. Only once. */
    fun takeTold(ctx: Context, charId: String): Pair<Long, String>? { val s = told(ctx).getString(charId, null) ?: return null; told(ctx).edit().remove(charId).apply(); return (s.substringBefore('|').toLongOrNull() ?: return null) to s.substringAfter('|') }
    /** Has this line been a notification before? Nobody writes the same thing five times. */
    fun saidBefore(ctx: Context, c: Character) = told(ctx).getString("last:${c.id}", null) == c.nextNudge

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

    /**
     * Fallback line when the character hasn't written their own [Character.nextNudge] yet.
     * Curiosity and warmth only – never guilt ("you left me", "explain yourself").
     */
    fun companionNudge(c: Character, player: String, day: Long): String {
        val warm = (c.traits["liebevoll"] ?: 0) + (c.traits["fuersorge"] ?: 0)
        val dom = c.traits["dominant"] ?: 0
        val who = player.callName().ifBlank { tr("du", "you") }; val first = c.name.callName()
        val pool = when {
            c.kindOf == app.velthar.data.Kind.PET -> listOf(tr("*$first sitzt an der Tür und horcht.*", "*$first sits by the door, listening.*"), tr("*$first hat dir etwas vor die Füße gelegt. Es ist ein bisschen angekaut.*", "*$first has laid something at your feet. It's slightly chewed.*"), tr("*$first schläft auf deinem Platz.*", "*$first is asleep in your seat.*"))
            warm < -5 -> listOf(tr("Ich hab da was entdeckt. Nicht, dass es dich interessieren müsste.", "I found something. Not that you'd have to care."), tr("Rate mal, wer heute etwas Dummes gesagt hat. Nicht ich.", "Guess who said something stupid today. Not me."), tr("Eine Frage, nur eine. Wenn du Zeit hast.", "One question, just one. If you have time."))
            dom >= 6 -> listOf(tr("Ich habe einen Plan, $who. Du spielst darin eine Rolle.", "I have a plan, $who. You play a part in it."), tr("Komm vorbei, wenn du kannst. Ich will deine Meinung hören.", "Come by when you can. I want your opinion."), tr("Es gibt Neuigkeiten.", "There's news."))
            warm >= 8 -> listOf(tr("Ich hab an dich gedacht, $who … wie war dein Tag?", "I was thinking of you, $who … how was your day?"), tr("Mir ist was Lustiges passiert, das muss ich dir erzählen.", "Something funny happened, I have to tell you."), tr("Ich hab dir was aufgehoben.", "I saved something for you."))
            else -> listOf(tr("Na, $who? Ich hab eine Geschichte für dich.", "Hey, $who? I've got a story for you."), tr("Du glaubst nicht, was ich heute gesehen hab.", "You won't believe what I saw today."), tr("Lust auf ein kleines Abenteuer?", "Fancy a little adventure?"))
        }
        return pool[(day % pool.size).toInt()]
    }

    /** "…und dann summt es in der Tasche." – the last sentence of the narrator, as a cliffhanger. */
    fun cliffhanger(text: String): String {
        val clean = text.replace(Regex("\\*([^*]*)\\*"), "$1").replace(Regex("\\s+"), " ").trim()
        val sentences = clean.split(Regex("(?<=[.!?…])\\s+")).filter { it.length > 8 }
        return (sentences.lastOrNull() ?: clean).take(140)
    }
}

/**
 * Runs once a day. At most two notifications: the daily questions, and ONE personal hook – a
 * companion with something to say, or an adventure that stopped at a cliffhanger.
 */
class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    /** Days into a pause on which a gentle nudge is allowed; after two weeks Velthar stays quiet. */
    private val NUDGE_DAYS = setOf(1L, 2L, 4L, 7L, 14L)

    override suspend fun doWork(): Result {
        val data = Store(applicationContext).load()
        val s = data.settings
        val profile = data.profiles.firstOrNull { it.id == data.activeProfileId } ?: data.profiles.firstOrNull() ?: return Result.success()
        if (!profile.onboarded) return Result.success()
        val quiet = app.velthar.game.Grown.sensual(profile)   // love scenes on: nothing from a chat or a story on the lock screen
        val today = app.velthar.data.localDay()
        val now = System.currentTimeMillis()
        val day = 86_400_000L

        if (s.notifyDaily && profile.dailyAnswered != today) {
            Notify.show(applicationContext, Notify.CH_DAILY, 1001, tr("🦉 Pip hat zwei neue Fragen", "🦉 Pip has two new questions"),
                tr("Beantworte die Tagesfragen und hol dir +20 Münzen. Deine Freinachrichten sind auch wieder aufgefüllt.", "Answer the daily questions and get +20 coins. Your free messages are topped up again too."))
        }
        if (!s.notifyCompanions) return Result.success()
        // Whoever keeps the training diary asks on its days; then nobody else needs to.
        profile.lifeBook?.let { b -> b.training?.takeIf { app.velthar.game.Trainings.due(it, today) }?.let { b.keeper } }?.let { id -> profile.characters.firstOrNull { it.id == id && !it.dead } }?.let { c ->
            Notify.write(applicationContext, 2500, "📔 ${c.name.callName()}", c, tr("Heute steht Training im Tagebuch. Wie läuft's?", "There's training in the diary today. How is it going?")); return Result.success()
        }
        // Tonight is yours: a word that gives nothing away to anybody reading over a shoulder.
        profile.characters.firstOrNull { it.tryst != null && app.velthar.game.Tryst.may(profile, it) && app.velthar.game.Tryst.ping(it, today) != null }?.let { c ->
            Notify.write(applicationContext, 2000 + (c.id.hashCode() and 0xfff), "🌙 ${c.name.callName()}", c, app.velthar.game.Tryst.ping(c, today)!!); return Result.success()
        }
        // Somebody remembers what you have today, or had yesterday.
        app.velthar.game.Plans.callers(profile.characters).firstNotNullOfOrNull { c -> app.velthar.game.Plans.ping(c.plans, today)?.let { c to it } }?.let { (c, line) ->
            Notify.write(applicationContext, 2000 + (c.id.hashCode() and 0xfff), "🗓️ ${c.name.callName()}", c, line); return Result.success()
        }
        // Quiet for at least a day – someone who was just here doesn't need a nudge.
        val player = app.velthar.ai.Prompts.nameOf(profile, profile.characters.firstOrNull { it.isPlayer }).orEmpty()
        val companion = profile.characters.filter { !it.isPlayer && !it.dead && !it.dmLocked }
            .mapNotNull { c -> profile.chats.firstOrNull { it.characterId == c.id }?.messages?.lastOrNull()?.let { c to it.time } }
            .filter { (_, last) -> (now - last) / day in NUDGE_DAYS }
            .maxByOrNull { (c, _) -> (if (c.isPartner) 1000 else 0) + c.affection + (if (c.nextNudge.isNotBlank()) 50 else 0) }
        val story = profile.stories.filter { it.messages.isNotEmpty() && (now - it.lastPlayed) / day in NUDGE_DAYS }.maxByOrNull { it.lastPlayed }
        // Alternate between the two kinds so neither gets stale.
        val preferStory = story != null && (companion == null || today % 2 == 0L)
        if (preferStory && story != null) {
            val last = story.messages.lastOrNull { it.role == "assistant" }?.text.orEmpty()
            Notify.show(applicationContext, Notify.CH_COMPANION, 3000 + (story.id.hashCode() and 0xfff), "📖 ${story.title}",
                (if (quiet) "" else Notify.cliffhanger(last)).ifBlank { tr("Deine Geschichte wartet auf deinen nächsten Zug.", "Your story is waiting for your next move.") }, storyId = story.id)
        } else companion?.let { (c, _) ->
            // Where they are right now, so the ping reads like a moment from their own day ("🍺 Erishti · in der Taverne").
            val w = app.velthar.game.Life.at(c)
            val title = if (w.asleep) c.name else "${w.place.emoji} ${c.name.callName()} · ${w.place.at}"
            Notify.write(applicationContext, 2000 + (c.id.hashCode() and 0xfff), title, c,
                c.nextNudge.takeIf { it.isNotBlank() && !quiet && !Notify.saidBefore(applicationContext, c) } ?: Notify.companionNudge(c, player, today))
        }
        return Result.success()
    }
}
