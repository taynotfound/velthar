package app.velthar

import app.velthar.game.PenPaper
import app.velthar.game.PlayMode
import app.velthar.game.Grown
import app.velthar.ui.BookPrint
import app.velthar.game.Life

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.velthar.ai.*
import app.velthar.data.*
import app.velthar.ai.Embeddings
import app.velthar.game.Morality
import app.velthar.game.Skills
import app.velthar.game.VillageGenerator
import app.velthar.game.Destination
import app.velthar.game.Local
import app.velthar.game.Travel
import app.velthar.notify.Alarms
import app.velthar.notify.AppVisibility
import app.velthar.notify.Notify
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

/** Hard limit for one AI reply (the on-phone model on a slow device can otherwise take forever). */
private const val AI_TIMEOUT_MS = 300_000L
/** A group that popped up by itself disappears after this long without a message. */
const val AUTO_GROUP_FADE_MS = 2 * 86_400_000L
/** What a reply's <where> says when the two of you part ways. */

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    var data by mutableStateOf(store.load())
        private set
    var unlocked by mutableStateOf(data.settings.pinHash == null)
    var busy by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)
    /** Name of the screen on top, sent along with feedback so we know where it came from. */
    var screenName = ""


    /** Good news (streaks, level-ups, a new closeness) slides in from the top instead of an alert. */
    data class Toast(val emoji: String, val text: String, val big: Boolean = false, val id: Long = System.nanoTime())
    var toast by mutableStateOf<Toast?>(null)
    fun celebrate(emoji: String, text: String, sound: Sfx? = null, big: Boolean = false) { toast = Toast(app.velthar.ui.shown(emoji), text, big); sound?.let(::sfx) }
    fun sfx(s: Sfx) { SfxPlayer.enabled = data.settings.sfx; SfxPlayer.play(s) }

    /** The chat whose reply is being written (typing bubble). */
    var typingFor by mutableStateOf<String?>(null)
    /** When the running AI job started (busy bar shows the elapsed time and a cancel button). */
    var busySince by mutableStateOf(0L)
        private set
    private var aiJob: kotlinx.coroutines.Job? = null

    /**
     * One AI reply at a time (the phone model can't write two, and free providers rate-limit), but a second
     * chat no longer has to wait for the button: its reply joins a queue and starts as soon as the AI is free.
     * The chat you are looking at ([focus]) goes first.
     */
    private class Queued(val label: String, val typing: String?, val key: String?, val paid: Int, val block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit)
    private val aiQueue = ArrayDeque<Queued>()
    /** Chats/stories whose reply is queued behind another one ("wartet …"). */
    var waitingFor by mutableStateOf<List<String>>(emptyList())
        private set
    /** The chat or story on screen right now; its queued reply is served first. */
    var focus: String? = null
    /** Key of the job that is running now. */
    private var runningKey: String? = null
    /** A reply for this chat/story is running or queued: don't start another one for it. */
    fun isWaiting(key: String) = (runningKey == key && aiJob != null) || key in waitingFor
    fun queuePosition(key: String) = waitingFor.indexOf(key) + 1

    /**
     * Runs one AI reply. Whatever happens (error, early return, cancel, timeout) the busy flag is cleared,
     * so the app can never get stuck on "Antwort wird geschrieben…" again.
     * [paid]: messages that come back if the job is struck from the queue before it ever began (once it runs, it gives them back itself).
     */
    private fun aiLaunch(label: String, typing: String? = null, key: String? = typing, paid: Int = 0, block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
        val q = Queued(label, typing, key, paid, block)
        if (aiJob != null) {
            aiQueue.addLast(q)
            waitingFor = aiQueue.mapNotNull { it.key }
            return
        }
        start(q)
    }

    private fun start(q: Queued) {
        busy = q.label; busySince = System.currentTimeMillis(); typingFor = q.typing; runningKey = q.key
        lateinit var job: kotlinx.coroutines.Job
        job = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            try {
                kotlinx.coroutines.withTimeout(AI_TIMEOUT_MS) { q.block(this) }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                error = tr("Die KI hat zu lange gebraucht und wurde abgebrochen. Versuch es noch einmal – oder wähle unter System → KI-Anbieter einen schnelleren Anbieter (die Handy-KI ist auf vielen Geräten sehr langsam).",
                    "The AI took too long and was stopped. Try again – or pick a faster provider under System → AI providers (the on-phone AI is very slow on many devices).")
            } catch (e: kotlinx.coroutines.CancellationException) {
                // cancelled by the player: no error dialog
            } catch (e: Throwable) {
                error = e.message ?: e.toString()
            } finally {
                if (aiJob === job) { aiJob = null; busy = null; typingFor = null; busySince = 0; runningKey = null; startNext() }
            }
        }
        aiJob = job
        job.start()
    }

    private fun startNext() {
        if (aiJob != null) return
        val q = aiQueue.firstOrNull { it.key != null && it.key == focus } ?: aiQueue.firstOrNull() ?: return
        aiQueue.remove(q)
        waitingFor = aiQueue.mapNotNull { it.key }
        start(q)
    }

    /** Like runCatching, but a cancel or timeout still stops the job. */
    private inline fun <T> attempt(block: () -> T): T? = try { block() }
        catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }

    /** "Abbrechen" on the busy bar. The request may finish in the background, but its result is dropped. */
    fun cancelAi() {
        aiJob?.cancel(); aiJob = null; typingFor?.let(::putBack); runningKey?.takeIf { it.startsWith("story:") }?.let { putPageBack(it.removePrefix("story:")) }; runningKey?.takeIf { it.startsWith("group:") }?.let { putRoundBack(it.removePrefix("group:")) }   // at once, not when the request has wound down
        busy = null; typingFor = null; busySince = 0; runningKey = null
        startNext()
    }

    /** Drops the queued or running reply for one chat/story (a reset must not get an old answer written into it). */
    fun cancelFor(key: String) {
        val gone = aiQueue.filter { it.key == key }; if (aiQueue.removeAll(gone.toSet())) waitingFor = aiQueue.mapNotNull { it.key }
        gone.sumOf { it.paid }.let { if (it > 0) giveBack(it) }
        if (runningKey == key) cancelAi()
    }

    val profile: Profile
        get() = data.profiles.firstOrNull { it.id == data.activeProfileId } ?: data.profiles.first()

    val worlds: List<World> get() = Prompts.BUILTIN_WORLDS + profile.worlds


    // ---------------------------------------------------------------- persistence
    // Writes are debounced and run off the main thread: one reply changes the save 3–4 times,
    // and the file holds every chat, so writing synchronously each time made the UI stutter.
    private var saveJob: kotlinx.coroutines.Job? = null
    private var builtSeen: List<Built>? = null
    /** The companions' maps know what the player has built (Life.built). */
    private fun syncTown() {
        val b = profile.built
        if (b !== builtSeen) { builtSeen = b; Life.built = app.velthar.game.Build.places(b) }
    }
    init { syncTown(); Grown.follow(data.profiles, profile) }
    private fun commit(asked: AppData) {
        val d = asked.copy(profiles = asked.profiles.map { p -> Grown.veil(data.profiles.firstOrNull { it.id == p.id }, Grown.kept(p)) }); data = d; Grown.follow(d.profiles, profile)
        syncTown()
        saveJob?.cancel()
        saveJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { kotlinx.coroutines.delay(350); store.save(d) }
    }
    /** Write now (app goes to background / VM dies). */
    fun flush() { saveJob?.cancel(); store.save(data); if (draftJob != null) { draftJob?.cancel(); store.saveDrafts(drafts.toMap()) } }
    override fun onCleared() { flush(); super.onCleared() }
    fun updateSettings(f: (AppSettings) -> AppSettings) = commit(data.copy(settings = f(data.settings)))
    fun setLanguage(en: Boolean) {
        // Template characters switch language with the app (names, taglines, descriptions) unless the player edited them.
        if (Lang.en != en) {
            val was = profile.characters.mapNotNull { c -> Templates.companion(c.fromTemplate)?.let { c.id to it } }.toMap()
            Lang.en = en
            updateProfile { p -> p.copy(characters = p.characters.map { c ->
                val w = was[c.id]; val n = Templates.companion(c.fromTemplate)
                if (w != null && n != null) Templates.relocalize(c, w, n) else c }) }
        }
        Lang.en = en; updateSettings { it.copy(language = if (en) "en" else "de") }
    }
    fun updateProfile(f: (Profile) -> Profile) {
        val p = f(profile)
        commit(data.copy(profiles = data.profiles.map { if (it.id == p.id) p else it }, activeProfileId = p.id))
    }

    // ---------------------------------------------------------------- lock & profiles
    fun tryUnlock(pin: String): Boolean {
        val ok = data.settings.pinHash == null || sha256(pin) == data.settings.pinHash
        if (ok) unlocked = true
        return ok
    }
    fun setPin(pin: String?) = updateSettings { it.copy(pinHash = pin?.takeIf { p -> p.length >= 4 }?.let(::sha256)) }

    // A reply still running or queued would land in the other save (chats for characters it doesn't have).
    private fun dropAiWork() { val paid = aiQueue.sumOf { it.paid }; aiQueue.clear(); if (paid > 0) giveBack(paid); waitingFor = emptyList(); cancelAi() }
    /** The page the settings open at when a hint leads there, read once. */
    var settingsAt: String? = null
    fun switchProfile(id: String) { if (id != data.activeProfileId) dropAiWork(); commit(data.copy(activeProfileId = id)); dailyLogin() }
    fun addProfile(name: String) {
        val p = Profile(name = name.ifBlank { tr("Spielstand", "Save") + " ${data.profiles.size + 1}" })
        dropAiWork()   // what is being written belongs to the save you are leaving
        commit(data.copy(profiles = data.profiles + p, activeProfileId = p.id))
    }
    fun deleteProfile(id: String) {
        if (data.profiles.size <= 1) return
        val rest = data.profiles.filterNot { it.id == id }
        data.profiles.first { it.id == id }.let { p -> dropDrafts((p.characters.map { it.id } + p.stories.map { it.id } + p.groups.map { it.id }).toSet() - rest.flatMap { r -> r.characters.map { it.id } }.toSet()) }
        val active = data.activeProfileId.takeIf { a -> rest.any { it.id == a } }
        if (active == null) dropAiWork()
        viewModelScope.launch(Dispatchers.IO) { app.velthar.stickers.StickerPacks.kept(getApplication()).filter { it.owner == id }.forEach { app.velthar.stickers.StickerPacks.delete(getApplication(), it) } }
        commit(data.copy(profiles = rest, activeProfileId = active ?: rest.first().id))
    }

    private fun today() = localDay()

    /**
     * Once per day on first open: free messages refill, the streak grows (one missed day per week is
     * forgiven, and a broken streak is never rubbed in), and a companion who likes you leaves a small gift.
     */
    /** Called when the app returns to the foreground: a process kept alive overnight still gets the new day. */
    fun onResume() { dailyLogin(); dressUp(); askFree(start = true); catchUpBonds() }

    /**
     * Companions whose days crossed since the last look (Life.meetings) got to know each other a bit more:
     * bonds move, friends pass on what they know about the player. Rule-based, no AI call, runs on resume.
     */
    private fun catchUpBonds(now: Long = System.currentTimeMillis()) {
        val p = profile
        if (now - p.bondsAt < 3_600_000L) return
        val since = maxOf(p.bondsAt, now - 24 * 3_600_000L)
        val people = p.characters.filter { !it.isPlayer && !it.dead && it.kindOf != app.velthar.data.Kind.PET }.associateBy { it.id }.toMutableMap()
        val seen = mutableSetOf<String>()
        var latest: Triple<String, String, Pair<String, Long>>? = null
        people.values.toList().forEach { c ->
            Life.meetings(c, people.values.toList(), Life.route(c, since, now), max = 4).filter { it.time > p.bondsAt }.forEach { m ->
                val key = listOf(c.id, m.other.id).sorted().joinToString("|") + m.time / 3_600_000L
                if (!seen.add(key)) return@forEach
                val (a, b) = app.velthar.game.Bonds.meet(people.getValue(c.id), people.getValue(m.other.id), m.place.label, m.time)
                people[a.id] = a; people[b.id] = b
                if (m.time > (latest?.third?.second ?: 0L)) latest = Triple(a.id, b.id, m.place.label to m.time)
            }
        }
        updateProfile { pr -> pr.copy(bondsAt = now, characters = pr.characters.map { people[it.id]?.let { u -> it.copy(bonds = u.bonds) } ?: it }) }
        latest?.let { (a, b, at) -> overhear(a, b, at.first, at.second) }
    }

    /** What two companions said when they met (one helper call, at most every few hours); on failure nothing happens. */
    private fun overhear(aId: String, bId: String, place: String, time: Long) {
        if (time - (profile.talks.lastOrNull()?.time ?: 0L) < app.velthar.ai.Overheard.MIN_GAP_MS) return
        val a = character(aId) ?: return; val b = character(bId) ?: return
        val ab = a.bonds.firstOrNull { it.id == b.id } ?: return; val ba = b.bonds.firstOrNull { it.id == a.id } ?: return
        viewModelScope.launch {
            val (topic, lines) = try {
                jsonTask(Role.HELPER, app.velthar.ai.Overheard.system(a, b, ab, ba, place, Prompts.nameOf(profile, playerCharacter) ?: tr("der Spieler", "the player"), profile.filters),
                    tr("Was sagen sie?", "What do they say?"), 900) { raw -> app.velthar.ai.Overheard.parse(stripReasoning(raw), a, b) ?: error("no talk") }
            } catch (e: Exception) { return@launch }
            // Both remember the talk, so they can bring it up with the player ("Brandt und ich haben über dich geredet …").
            val entry = { me: Character, other: Character -> LifeEntry(time, place, tr("Mit ${other.name.callName()} geredet: $topic", "Talked with ${other.name.callName()}: $topic"), me.name.callName(), listOf(other.name)) }
            updateProfile { p -> p.copy(
                talks = (p.talks + Talk(aId, bId, place, time, topic, lines)).takeLast(app.velthar.ai.Overheard.KEEP),
                characters = p.characters.map { c -> when (c.id) {
                    aId -> c.copy(lifeLog = (c.lifeLog + entry(c, b)).takeLast(30))
                    bId -> c.copy(lifeLog = (c.lifeLog + entry(c, a)).takeLast(30))
                    else -> c
                } },
            ) }
        }
    }
    /** Player messages per character id in the last 48 h – who the player spends time with. */
    private fun recentPlayerMessages(now: Long = System.currentTimeMillis()) =
        profile.chats.associate { ch -> ch.characterId to ch.messages.count { it.role == "user" && now - it.time < 48 * 3_600_000L } }
    fun markTalkSeen(t: Talk) = updateProfile { p -> p.copy(talks = p.talks.map { if (it == t) it.copy(seen = true) else it }) }

    private fun dailyLogin() {
        booksFinished()
        val t = today()
        val p = profile
        if (p.lastLoginDay == t) return
        val gap = t - p.lastLoginDay
        val week = t / 7
        val (streak, graceWeek) = when {
            gap == 1L -> p.streak + 1 to p.graceWeek
            gap == 2L && p.graceWeek != week -> p.streak + 1 to week
            else -> 1 to p.graceWeek
        }
        val bonus = when (streak) { 3 -> 15; 7 -> 40; 14 -> 60; 30 -> 150; else -> if (streak > 30 && streak % 30 == 0) 150 else 0 }
        val gift = dailyGift(p, t)
        updateProfile {
            it.copy(
                lastLoginDay = t, streak = streak, graceWeek = graceWeek, groups = fadeAutoGroups(it),
                // Map gatherings vanish like auto group chats once nobody has been back for a while.
                stories = it.stories.filterNot { s -> GROUP_TAG in s.tags && !s.ended && System.currentTimeMillis() - s.lastPlayed > AUTO_GROUP_FADE_MS },
                freeMessagesLeft = DAILY_FREE_MESSAGES, freeMessagesDay = DAILY_FREE_MESSAGES,
                coins = it.coins + 10 + bonus,
                inventory = gift?.let { g -> it.bag + g.second } ?: it.inventory,
                itemNotes = gift?.let { g -> it.itemNotes + (g.second to tr("Geschenk von ${g.first.name.callName()} · ", "gift from ${g.first.name.callName()} · ") + dayLabel()) } ?: it.itemNotes,
                lastGift = gift?.let { g -> "${g.first.id}|" + tr("${g.first.name.callName()} hat dir etwas dagelassen: ${g.second}", "${g.first.name.callName()} left you something: ${g.second}") } ?: "",
            )
        }
        if (bonus > 0) celebrate("🔥", tr("$streak Tage in Velthar! +$bonus Münzen", "$streak days in Velthar! +$bonus coins"), Sfx.COIN, big = true)
        if (bonus > 0) keepMemory("streak:$streak", "🔥", tr("$streak Tage dabei!", "$streak days in a row!"), app.velthar.stickers.Mood.COOL)
        if (p.lastLoginDay > 0) awayAdventures(gap, p.lastLoginDay)
    }

    /**
     * Away for two days or more: the companions went off on their own (1–3 adventures each, capped), came back a
     * level wiser and left the world a little messier. One helper call; on failure nothing happens – no retry cost.
     */
    private fun awayAdventures(daysAway: Long, sinceDay: Long) {
        val perHead = Away.adventuresFor(daysAway)
        if (perHead == 0) return
        val cast = profile.characters.filter { !it.isPlayer && !it.dead && it.kindOf != Kind.PET }
            .sortedByDescending { c -> profile.chats.firstOrNull { it.characterId == c.id }?.messages?.lastOrNull()?.time ?: 0L }.take(Away.MAX_COMPANIONS)
        if (cast.isEmpty()) return
        viewModelScope.launch {
            val list = try {
                jsonTask(Role.HELPER, Away.system(cast, perHead, profile.filters), tr("Was ist passiert?", "What happened?"), 1500) { raw ->
                    Away.parse(stripReasoning(raw), cast, perHead).also { if (it.isEmpty()) error("no adventures") }
                }
            } catch (e: Exception) { return@launch }
            val from = sinceDay * 86_400_000L - java.util.TimeZone.getDefault().getOffset(sinceDay * 86_400_000L); val span = System.currentTimeMillis() - from
            val byWho = list.groupBy { it.who.id }
            updateProfile { p -> p.copy(
                characters = p.characters.map { ch ->
                    val mine = byWho[ch.id] ?: return@map ch
                    val entries = mine.mapIndexed { i, a -> LifeEntry(from + span * (i + 1) / (mine.size + 1), tr("🗺️ Unterwegs", "🗺️ Out and about"), a.text, ch.name.callName(), a.with) }
                    ch.copy(lifeLog = (ch.lifeLog + entries).takeLast(30), level = (ch.level + mine.size).coerceAtMost(30),
                        inventory = (ch.items + mine.mapNotNull { it.item }).takeIf { mine.any { a -> a.item != null } } ?: ch.inventory)
                },
                awayNews = tr("Während du weg warst: ${byWho.size} Begleiter, ${list.size} Abenteuer. ", "While you were away: ${byWho.size} companions, ${list.size} adventures. ") +
                    list.first().let { "${it.who.name.callName()}: ${it.text}" },
            ) }
        }
    }
    fun dismissAwayNews() = updateProfile { it.copy(awayNews = "") }

    private fun dayLabel() = java.text.SimpleDateFormat("d.M.", java.util.Locale.GERMANY).format(java.util.Date())

    /** A companion who is at least "familiar" leaves a little something; rotates daily, never the same item twice in the bag. */
    private fun dailyGift(p: Profile, day: Long): Pair<Character, String>? {
        val fond = p.characters.filter { !it.isPlayer && !it.dead && it.affection >= 10 }.sortedBy { it.id }
        if (fond.isEmpty()) return null
        val c = fond[(day % fond.size).toInt()]
        val pool = (Templates.GIFTS[c.fromTemplate].orEmpty() + Templates.GENERIC_GIFTS).filter { it !in p.bag }
        return pool.takeIf { it.isNotEmpty() }?.let { c to it[(day % it.size).toInt()] }
    }
    fun dismissGift() = updateProfile { it.copy(lastGift = "") }

    val dailyQuestionsPending: Boolean get() = profile.dailyAnswered != today()
    /** The first question is about the player as a person (its answer becomes a life note), the second about the world. */
    fun dailyQuestions(): Pair<String, String> {
        val t = today().toInt()
        return (openProfileQuestion(t) ?: Prompts.dailyLifeQuestion(profile, t)) to Prompts.DAILY_RPG_QUESTIONS[t % Prompts.DAILY_RPG_QUESTIONS.size]
    }
    /** Every other day one of the profile questions nobody answered yet – they used to be 13 onboarding pages. */
    private fun openProfileQuestion(day: Int) =
        if (day % 2 == 1) Prompts.ONBOARDING_QUESTIONS.firstOrNull { profile.prefs.answers[it].isNullOrBlank() } else null
    fun answerDaily(a1: String, a2: String) {
        val (q1, q2) = dailyQuestions()
        val profileQ = q1 in Prompts.ONBOARDING_QUESTIONS
        updateProfile {
            it.copy(
                dailyAnswered = today(), coins = it.coins + 20, xp = it.xp + 10,
                prefs = it.prefs.copy(
                    answers = it.prefs.answers + mapOf(q2 to a2).filterValues { v -> v.isNotBlank() } +
                        (if (profileQ && a1.isNotBlank()) mapOf(q1 to a1.trim()) else emptyMap()),
                    lifeNotes = if (profileQ) it.prefs.lifeNotes else (it.prefs.lifeNotes + a1.trim()).filter { n -> n.isNotBlank() }.takeLast(10),
                ),
            )
        }
        celebrate("🪙", tr("+20 Münzen · Pip merkt sich das", "+20 coins · Pip will remember"), Sfx.COIN)
    }

    /** Profile XP with a celebration when a new level is reached. */
    private fun gainXp(p: Profile, amount: Int): Profile {
        val after = p.copy(xp = p.xp + amount)
        if (after.level > p.level) viewModelScope.launch {
            celebrate("⭐", tr("Stufe ${after.level} erreicht! +25 Münzen", "Level ${after.level} reached! +25 coins"), Sfx.LEVEL_UP, big = true)
            keepMemory("level:${after.level}", "⭐", tr("Stufe ${after.level}!", "Level ${after.level}!"), app.velthar.stickers.Mood.PARTY)
        }
        return if (after.level > p.level) after.copy(coins = after.coins + 25) else after
    }

    /** "Chat-Stop": so many messages a day, then a pause until midnight; nothing to buy. Returns false if blocked. */
    private fun canSpend(): Boolean { dailyLogin(); return profile.freeMessagesLeft > 0 }
    private fun spendMessage(count: Int = 1): Boolean {
        dailyLogin()   // app left open past midnight: the new day's messages first
        askFree()
        val left = profile.freeMessagesLeft
        if (left <= 0) {
            error = tr("Deine ${profile.freeMessagesDay} Nachrichten für heute sind aufgebraucht. Um Mitternacht gibt es neue. Spazieren gehen, Leute besuchen und Tagesfragen gehen weiter.", "Your ${profile.freeMessagesDay} messages for today are used up. New ones come at midnight. You can still walk around, visit people and answer the daily questions.")
            return false
        }
        if (left < count) { error = tr("Ein Foto kostet $count Freinachrichten, du hast heute noch $left. Um Mitternacht gibt es neue.", "A photo costs $count free messages and you have $left left today. New ones come at midnight."); return false }
        updateProfile { it.copy(freeMessagesLeft = left - count) }
        if (left > 5 && left - count <= 5 && left - count > 3) celebrate("💬", tr("Noch ${left - count} Nachrichten für heute. Um Mitternacht gibt es neue.", "${left - count} messages left for today. New ones come at midnight."))
        return true
    }
    /** Nobody could look at the photo: what it cost on top comes back. */
    private fun giveBack(count: Int) = updateProfile { it.copy(freeMessagesLeft = (it.freeMessagesLeft + count).coerceAtMost(it.freeMessagesDay)) }

    private var freeAsked = 0L
    /** Asks the server how many messages there are today: once a day, and again now and then when they have run out. */
    private fun askFree(start: Boolean = false) {
        val now = System.currentTimeMillis()
        if (freeAsked == 0L && !start || now - freeAsked < 10 * 60_000 || (profile.freeMessagesHeard == today() && profile.freeMessagesLeft > 0)) return
        freeAsked = now
        viewModelScope.launch { runCatching { VeltharApi.freeMessages() }.getOrNull()?.let { hearFree(it) } }
    }
    /** The first word of the day counts; after that the number only goes up, so nobody loses messages they have seen. */
    internal fun hearFree(n: Int) {
        if (n !in 1..1000) return
        updateProfile { p ->
            val total = if (p.freeMessagesHeard == today()) maxOf(n, p.freeMessagesDay) else n
            p.copy(freeMessagesDay = total, freeMessagesLeft = (total - (p.freeMessagesDay - p.freeMessagesLeft)).coerceIn(0, total), freeMessagesHeard = today())
        }
    }

    // ---------------------------------------------------------------- AI providers
    fun providerConfig(id: String): ProviderConfig = when (id) {
        "anthropic" -> ProviderConfig(enabled = data.settings.providers["anthropic"]?.enabled ?: data.settings.apiKey.isNotBlank(),
            apiKey = data.settings.apiKey, model = data.settings.model)
        "local" -> ProviderConfig(enabled = data.settings.providers["local"]?.enabled ?: (data.settings.localModel != null))
        "velthar" -> data.settings.providers["velthar"] ?: ProviderConfig(enabled = true)     // on by default: works without setup
        // Keyless backup on by default: if our server is down or out of quota, replies still come in seconds
        // instead of falling through to the (often very slow) on-phone model. Can be switched off.
        "free" -> data.settings.providers["free"] ?: ProviderConfig(enabled = true)
        else -> data.settings.providers[id] ?: ProviderConfig()
    }
    fun setProviderConfig(id: String, cfg: ProviderConfig) = updateSettings { st ->
        var n = st.copy(providers = st.providers + (id to cfg))
        if (id == "anthropic") n = n.copy(apiKey = cfg.apiKey.trim(), model = cfg.model.ifBlank { ClaudeClient.CHEAP_MODEL })
        n
    }
    fun moveProvider(id: String, delta: Int) = updateSettings { st ->
        val order = (st.providerOrder + ProviderDefs.DEFAULT_ORDER).distinct().toMutableList()
        val i = order.indexOf(id); val j = (i + delta).coerceIn(0, order.lastIndex)
        order.removeAt(i); order.add(j, id)
        st.copy(providerOrder = order)
    }
    val providerOrder: List<String> get() = (data.settings.providerOrder + ProviderDefs.DEFAULT_ORDER).distinct()

    private fun buildProvider(id: String, cheapClaude: Boolean, story: Boolean = false): LlmProvider? {
        val cfg = providerConfig(id)
        if (!cfg.enabled) return null
        return when (id) {
            "anthropic" -> if (cfg.apiKey.isBlank() || Grown.sensual(profile)) null else ClaudeClient(cfg.apiKey, if (cheapClaude) ClaudeClient.CHEAP_MODEL else cfg.model)
            "local" -> LocalProvider(getApplication(), data.settings.localModel, data.settings.localGpu)
            // Main replies use the server's main model, stories its best one; summaries, tags and helpers its cheaper one.
            "velthar" -> OpenAiCompatProvider(ProviderDefs.VELTHAR, cfg.copy(model = if (story) "velthar-story" else if (cheapClaude) "velthar-helper" else "velthar"), mark = if (Grown.explicit(profile)) "explicit" else if (Grown.sensual(profile)) "no_claude" else null)
            "openrouter" -> if (Grown.sensual(profile) && Grown.isClaude(cfg.model)) null else OpenAiCompatProvider(ProviderDefs.byId(id), cfg)
            else -> OpenAiCompatProvider(ProviderDefs.byId(id), cfg)
        }
    }
    val localReady: Boolean get() =
        providerConfig("local").enabled && data.settings.localModel?.let { LocalModels.fileFor(getApplication(), it) } != null

    /** Jobs the phone takes over first (by device tier and model; main replies only if allowed and the phone/model can). */
    val localRoles: Set<Role> get() {
        val t = DeviceCheck.tier(deviceInfo)
        return DeviceCheck.localRoles(t, data.settings.localModel) +
            (if (data.settings.localMain && DeviceCheck.canWriteMain(t, data.settings.localModel)) setOf(Role.MAIN) else emptySet())
    }
    val canLocalMain: Boolean get() = DeviceCheck.canWriteMain(DeviceCheck.tier(deviceInfo), data.settings.localModel)

    /**
     * Provider order for a job: free on-device model first for the jobs it can handle, otherwise
     * the user's order. Helper/utility jobs use the cheapest Claude model when Claude is involved.
     */
    private fun router(role: Role, skipLocal: Boolean = false, story: Boolean = false): ProviderRouter {
        var order = providerOrder
        if (skipLocal) order = order - "local"
        else if (localReady && role in localRoles) order = listOf("local") + (order - "local")
        if (Grown.explicit(profile)) return ProviderRouter(order.filter(::allowsExplicit).mapNotNull { buildProvider(it, cheapClaude = role != Role.MAIN) }, data.settings.fallback, trusted = true,
            none = tr("„Explizit“ ist an, aber kein KI-Anbieter, der das erlaubt. Richte unter System → KI-Anbieter einen ein oder stell die Romantik auf „Sinnlich“.", "“Explicit” is on, but no AI provider that allows it. Set one up under System → AI providers or turn romance back to “Sensual”."))
        return ProviderRouter(order.mapNotNull { buildProvider(it, cheapClaude = role != Role.MAIN, story = story) }, data.settings.fallback).also { r ->
            // A main reply on the phone is slow on most devices: say so instead of looking frozen.
            if (role == Role.MAIN) r.onTry = { p ->
                if (p.id == "local" && busy != null) busy = tr("Die Handy-KI schreibt (offline) – das kann 1–3 Minuten dauern …", "The on-phone AI is writing (offline) – this can take 1–3 minutes …")
            }
        }
    }
    /** Over our own server only after the owner approved this phone, and only while a code guards the app: whoever picks it up is not let in. */
    val serverExplicit: Boolean get() = data.settings.adultOk && data.settings.pinHash != null
    var askingAdult by mutableStateOf(false); private set
    /** With a [name]: ask the owner. Without: has something changed? */
    fun checkAdult(name: String? = null, quiet: Boolean = false) = viewModelScope.launch { if (askingAdult) return@launch; askingAdult = true
        try { val a = VeltharApi.adult(name); updateSettings { it.copy(adultOk = a.ok, adultCode = a.code.orEmpty()) } } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; if (!quiet) error = e.message } finally { askingAdult = false } }
    fun allowsExplicit(id: String) = if (id == "velthar") serverExplicit else Grown.allows(id, if (id == "local") data.settings.localModel.orEmpty() else providerConfig(id).model.ifBlank { ProviderDefs.byId(id).defaultModel })
    val explicitReady: Boolean get() = providerOrder.any { allowsExplicit(it) && buildProvider(it, false) != null && (it != "local" || localReady) }
    val anyProviderReady: Boolean get() = providerOrder.any { buildProvider(it, false) != null }

    var lastProvider by mutableStateOf<String?>(null)

    // ---------------------------------------------------------------- Pip's treehouse: questions about the app
    /** Not saved and no free message spent: asking where things are must never cost anything. */
    var pipChat by mutableStateOf<List<ChatMessage>>(emptyList())
        private set
    var pipBusy by mutableStateOf(false)
        private set
    /** A question Pip answers from her own notes, at once and without AI. */
    fun pipSays(question: String, answer: String) { pipChat = pipChat + ChatMessage("user", question) + ChatMessage("assistant", answer) }
    fun askPip(question: String) {
        val q = question.trim()
        if (q.isEmpty() || pipBusy) return
        if (!anyProviderReady) return pipSays(q, tr("Dafür müsste ich nachschlagen – und ohne KI-Anbieter bleiben meine Bücher zu. Richte unter System → KI-Anbieter einen ein, oder tippe auf eine der Fragen unten: Die weiß ich auswendig.",
            "I'd have to look that up – and without an AI provider my books stay shut. Set one up under System → AI providers, or tap one of the questions below: those I know by heart."))
        pipChat = pipChat + ChatMessage("user", q)
        pipBusy = true
        viewModelScope.launch {
            try {
                val a = try { OutputParser.parse(stripReasoning(router(Role.MAIN, skipLocal = true).complete(Prompts.pipHelp(playerName, profile.built), pipChat.takeLast(8), "low", 300))).text }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { "" }
                pipChat = pipChat + ChatMessage("assistant", a.ifBlank { tr("Hm. Meine Bücher klemmen gerade. Frag mich gleich noch einmal – oder tippe auf eine der Fragen unten.", "Hm. My books are stuck right now. Ask me again in a moment – or tap one of the questions below.") })
            } finally { pipBusy = false }
        }
    }
    private fun pipeline(story: Boolean = false): Pipeline {
        val main = router(Role.MAIN, story = story); val helper = router(Role.HELPER)
        lastRouter = main
        return Pipeline(main, helper, data.settings.pipeline, data.settings.effort).also { it.onStage = { s -> busy = s } }
    }
    private var lastRouter: ProviderRouter? = null
    private fun noteProvider() { lastProvider = lastRouter?.lastUsed }

    /** Calls that must return JSON: if a small on-device model produced garbage, retry once in the cloud. */
    private suspend fun <T> jsonTask(role: Role, system: String, user: String, maxTokens: Long, parse: (String) -> T): T {
        val r = router(role)
        val raw = r.complete(system, listOf(ChatMessage("user", user)), "low", maxTokens)
        return try { parse(raw) } catch (e: Exception) {
            if (r.lastUsed != ProviderDefs.LOCAL.label) throw e
            parse(router(role, skipLocal = true).complete(system, listOf(ChatMessage("user", user)), "low", maxTokens))
        }
    }

    suspend fun fetchModels(id: String): List<String> =
        OpenAiCompatProvider(ProviderDefs.byId(id), providerConfig(id)).listModels()

    // ---------------------------------------------------------------- device check & on-device models
    var deviceInfo by mutableStateOf(DeviceCheck.read(app))
        private set
    val deviceTier: Tier get() = DeviceCheck.tier(deviceInfo)
    var installedModels by mutableStateOf(LocalModels.installed(app, data.settings.downloads.keys))
        private set
    var downloads by mutableStateOf<List<DownloadStatus>>(emptyList())
        private set

    fun refreshDevice() { deviceInfo = DeviceCheck.read(getApplication()) }
    fun refreshModels() { installedModels = LocalModels.installed(getApplication(), data.settings.downloads.keys) }
    fun selectLocalModel(name: String?) = updateSettings { it.copy(localModel = name, providers = it.providers + ("local" to ProviderConfig(enabled = name != null))) }
    fun setLocalGpu(v: Boolean) { LocalProvider.release(); updateSettings { it.copy(localGpu = v) } }

    /**
     * Checks the phone and, if it can run an on-device model, queues the best fitting one.
     * The download waits for Wi-Fi unless mobile data is allowed.
     */
    fun runDeviceSetup(download: Boolean = true) {
        refreshDevice(); refreshModels()
        val rec = DeviceCheck.recommended(deviceInfo)
        if (download && rec != null && rec.file !in installedModels && rec.file !in data.settings.downloads) requestDownload(rec)
        updateSettings { it.copy(deviceSetupDone = true) }
    }

    /** Model waiting for the user's answer in the "Wi-Fi or mobile data?" popup. */
    var askDownload by mutableStateOf<LocalModelPreset?>(null)

    /** Every download goes through the popup first. */
    fun requestDownload(p: LocalModelPreset) {
        refreshDevice()
        if (!DeviceCheck.fits(p, deviceInfo)) {
            error = tr("${p.label} passt nicht: braucht ca. ${"%.1f".format(p.minRamGb)} GB RAM und ${"%.1f".format(p.sizeGb + 0.5)} GB freien Speicher.", "${p.label} doesn't fit: needs about ${"%.1f".format(p.minRamGb)} GB RAM and ${"%.1f".format(p.sizeGb + 0.5)} GB free storage.")
            return
        }
        askDownload = p
    }

    /** Answer from the popup: mobileData = false → DownloadManager waits for Wi-Fi. */
    fun confirmDownload(p: LocalModelPreset, mobileData: Boolean) {
        askDownload = null
        try {
            val id = LocalModels.enqueue(getApplication(), p, mobileData)
            updateSettings { it.copy(downloads = it.downloads + (p.file to id), allowMobileData = mobileData, downloadConsentAsked = true) }
            pollDownloads()
        } catch (e: Exception) { error = tr("Download konnte nicht starten: ", "Download couldn't start: ") + e.message }
    }

    /** A download waiting for Wi-Fi can be restarted over mobile data (resumes from scratch). */
    fun downloadNowOverMobile(file: String) {
        val p = (LocalModels.PRESETS + ImageGen.PRESET).firstOrNull { it.file == file } ?: return
        cancelDownload(file)
        confirmDownload(p, mobileData = true)
    }

    fun cancelDownload(file: String) {
        data.settings.downloads[file]?.let { LocalModels.cancel(getApplication(), it) }
        updateSettings { it.copy(downloads = it.downloads - file) }
        refreshModels()
    }

    private var pollJob: kotlinx.coroutines.Job? = null
    private fun pollDownloads() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (data.settings.downloads.isNotEmpty()) {
                val st = data.settings.downloads.map { (f, id) ->
                    LocalModels.status(getApplication(), f, id) ?: DownloadStatus(f, 0f, false, done = false, failed = true)
                }
                downloads = st
                st.filter { it.done || it.failed }.forEach { d ->
                    updateSettings { it.copy(downloads = it.downloads - d.file) }
                    refreshModels()
                    if (d.done && d.file == ImageGen.PRESET.file) {
                        installImageModel()
                    } else if (d.done) {
                        if (data.settings.notifyModel) Notify.show(getApplication(), Notify.CH_MODEL, 3001, tr("🦉 Dein Handy-Modell ist bereit", "🦉 Your on-phone model is ready"),
                            (LocalModels.PRESETS.firstOrNull { it.file == d.file }?.label ?: d.file) + tr(" läuft jetzt offline auf deinem Handy.", " now runs offline on your phone."))
                        val cur = LocalModels.PRESETS.firstOrNull { it.file == data.settings.localModel }
                        val new = LocalModels.PRESETS.firstOrNull { it.file == d.file }
                        if (data.settings.localModel == null || cur == null || (new != null && new.minRamGb > cur.minRamGb)) selectLocalModel(d.file)
                    } else error = tr("Download von ${d.file} fehlgeschlagen. Bitte erneut versuchen.", "Download of ${d.file} failed. Please try again.")
                }
                kotlinx.coroutines.delay(1500)
            }
            downloads = emptyList()
        }
    }

    fun importModel(uri: android.net.Uri, name: String) = viewModelScope.launch {
        busy = tr("Modell wird importiert…", "Importing model…")
        try { val f = LocalModels.import(getApplication(), uri, name); refreshModels(); selectLocalModel(f) }
        catch (e: Exception) { error = e.message }
        busy = null
    }
    fun deleteModel(name: String) {
        LocalModels.delete(getApplication(), name); refreshModels()
        if (data.settings.localModel == name) selectLocalModel(installedModels.firstOrNull())
    }

    /** Load the on-device model in the background when a chat opens, so the reply comes faster. */
    fun warmUp() {
        if (!localReady || localRoles.isEmpty()) return
        val p = LocalProvider(getApplication(), data.settings.localModel, data.settings.localGpu)
        viewModelScope.launch { p.warmUp() }
    }

    /** Folds old messages into a short summary in the background (cheapest provider, ideally the phone). */
    private fun summarizeIfNeeded(
        messages: List<ChatMessage>, summary: String, summarized: Int,
        still: () -> List<ChatMessage>,
        save: (String, Int) -> Unit,
    ) {
        if (!ContextWindow.needsSummary(messages.size, summarized, historyWindow)) return
        val (chunk, newCount) = ContextWindow.toSummarize(messages, summarized, ContextWindow.keepFor(historyWindow))
        if (chunk.isEmpty()) return
        viewModelScope.launch {
            try {
                val s = router(Role.UTILITY).complete(
                    ContextWindow.SUMMARY_SYSTEM,
                    listOf(ChatMessage("user", ContextWindow.summaryPrompt(summary, chunk))), "low", 500,
                )
                // Cleared or taken back in the meantime: what is gone must not come back as a memory.
                if (ContextWindow.unchanged(messages, still(), newCount)) save(s.trim(), newCount)
            } catch (_: Exception) { /* not critical: retried after the next message */ }
        }
    }

    // Room for thoughts + reply + the tags at the end; 800 cut longer German replies off mid-sentence.
    private val maxTokens: Long get() = if (data.settings.dataSaver) 700 else 1200
    private val historyWindow: Int get() = if (data.settings.dataSaver) ContextWindow.SAVER_WINDOW else ContextWindow.TRIGGER

    // ---------------------------------------------------------------- on-device images
    var imageReady by mutableStateOf(ImageGen.ready(app))
        private set
    var imageInstall by mutableStateOf<Float?>(null)
        private set
    val imageCapable: Boolean get() = ImageGen.capable(deviceInfo)

    data class ImageJob(val title: String, val phase: String, val progress: Float, val quiet: Boolean = false)
    var imageJob by mutableStateOf<ImageJob?>(null)
        private set
    /** Bumps whenever a new image is stored, so image lists refresh. */
    var imageVersion by mutableIntStateOf(0)
        private set

    private fun installImageModel() = viewModelScope.launch {
        imageInstall = 0f
        try {
            ImageGen.install(getApplication()) { imageInstall = it }
            imageReady = true
            if (data.settings.notifyModel) Notify.show(getApplication(), Notify.CH_MODEL, 3002, tr("🎨 Bilder auf dem Handy sind bereit", "🎨 On-phone images are ready"),
                tr("Du kannst jetzt Porträts und Szenenbilder offline erzeugen.", "You can now create portraits and scene pictures offline."))
        } catch (e: Exception) { error = tr("Bildmodell konnte nicht entpackt werden: ", "Image model couldn't be unpacked: ") + e.message }
        imageInstall = null
    }

    fun deleteImageModel() { ImageGen.delete(getApplication()); imageReady = false }

    /** A character's fixed seed: same seed + same look tags = noticeably more alike pictures. */
    private fun seedFor(charId: String): Int {
        character(charId)?.imageSeed?.let { return it }
        val seed = (System.nanoTime() and 0x7fffffff).toInt()
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(imageSeed = seed) else it }) }
        return seed
    }

    private val openRouterKey: String get() = data.settings.providers["openrouter"]?.apiKey.orEmpty()
    /** Cloud pictures when chosen and a key exists; otherwise the phone model. */
    val cloudImages: Boolean get() = data.settings.imageEngine == "cloud"   // own OpenRouter key, else via the Velthar server
    val freeImages: Boolean get() = data.settings.imageEngine == "free"
    /** Phone pictures are chosen, but there is no model on it (yet): the Velthar server paints, and if it can't, the free cloud. Never while explicit scenes are on. */
    val serverPaints: Boolean get() = data.settings.imageEngine == "local" && !imageReady && !Grown.on
    val canPaint: Boolean get() = freeImages || cloudImages || imageReady || serverPaints
    /** The picture model comes by itself, once, over Wi-Fi, if the phone is strong enough and has room to spare. It can be stopped where the models are. */
    private fun fetchPainter() { val s = data.settings; val p = ImageGen.PRESET; if (s.painterFetched || !profile.onboarded || !s.deviceSetupDone || s.imageEngine != "local" || imageReady || s.downloads.isNotEmpty() || !imageCapable || deviceInfo.freeStorageGb < p.sizeGb * 2.2 + 4) return
        updateSettings { it.copy(painterFetched = true) }; confirmDownload(p, mobileData = false); celebrate("🎨", tr("Der Bildmaler fürs Handy lädt im WLAN (${"%.1f".format(p.sizeGb)} GB). Stoppen: System → KI-Anbieter.", "The picture model for your phone loads over Wi-Fi (${"%.1f".format(p.sizeGb)} GB). Stop it: System → AI providers.")) }

    private fun runImageJob(title: String, portrait: Boolean, describe: suspend () -> String, seed: Int? = null, reference: String? = null, quiet: Boolean = false, done: (String) -> Unit) {
        if (imageJob != null) return
        if (!canPaint) { error = tr("Bilder brauchen das Bildmodell auf dem Handy oder Cloud-Bilder – die Gratis-Cloud geht ohne Schlüssel (System → KI-Anbieter → Bilder).", "Pictures need the phone image model or cloud pictures – the free cloud needs no key (System → AI providers → Images)."); return }
        imageJob = ImageJob(title, tr("Bild wird beschrieben …", "Describing picture …"), 0f, quiet)
        viewModelScope.launch {
            try {
                val prompt = describe()
                val bmp = if (freeImages) {
                    imageJob = ImageJob(title, tr("Malt (Gratis-Cloud) …", "Painting (free cloud) …"), 0.5f)
                    FreeImage.generate(prompt, seed ?: (System.nanoTime() and 0x7fffffff).toInt())
                } else if (cloudImages || serverPaints) {
                    imageJob = ImageJob(title, tr("Malt in der Cloud …", "Painting in the cloud …"), 0.5f)
                    // The character's portrait goes along as a reference, so scenes keep their look.
                    val ref = reference?.takeIf { cloudImages }?.let { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Portraits.load(getApplication(), it, 512) } }
                    try { CloudImage.generate(if (cloudImages) openRouterKey else "", data.settings.cloudImageModel, CloudImage.brief(prompt, portrait, ref != null), ref) }
                    catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException || e !is CloudImage.NoServerPictures && cloudImages) throw e
                        imageJob = ImageJob(title, tr("Malt (Gratis-Cloud) …", "Painting (free cloud) …"), 0.5f)
                        FreeImage.generate(prompt, seed ?: (System.nanoTime() and 0x7fffffff).toInt())
                    }
                } else {
                    imageJob = ImageJob(title, tr("Malt …", "Painting …"), 0f)
                    ImageGen.generate(getApplication(), prompt, data.settings.imageSteps, seed ?: (System.nanoTime() and 0x7fffffff).toInt()) { p ->
                        imageJob = ImageJob(title, tr("Malt … ", "Painting … ") + "${(p * 100).toInt()} %", p)
                    }
                }
                val name = ImageGen.save(getApplication(), bmp, "${newId()}.jpg")
                done(name)
                imageVersion++
            } catch (e: Throwable) { val c = e.cause ?: e; if (!quiet) error = tr("Bild konnte nicht erzeugt werden: ", "Couldn't create picture: ") + (c.message ?: c.javaClass.simpleName) }
            imageJob = null
        }
    }

    /** Asks the cheap model for tags; any failure or garbage just yields an empty list (the dictionary covers it). */
    private suspend fun suggestTags(instruction: String, source: String, scene: Boolean, maxTags: Int): List<String> = try {
        ImagePrompt.sanitize(
            router(Role.UTILITY).complete(
                "$instruction Reply with ONE line of short comma-separated English tags only. No sentences, no explanations, no quotes. " +
                    "Never: people who are not asked for, nudity, text.",
                listOf(ChatMessage("user", source)), "low", 120,
            ), maxTags, scene,
        )
    } catch (_: Exception) { emptyList() }

    /**
     * The character's fixed look as SD tags. Templates have a hand-written one; other characters get one
     * from the model once (cleaned, cached), or from the German→English dictionary if the model fails.
     */
    private suspend fun lookTags(c: Character, save: Boolean): List<String> {
        val src = c.appearanceSource
        if (c.look.isNotBlank() && c.lookSource == src) return c.look.split(", ")
        Templates.companion(c.fromTemplate)?.takeIf { it.look.isNotBlank() && c.outfit == it.outfit }?.let { t ->
            if (c.categories["Aussehen"] == t.categories["Aussehen"] || c.categories["Aussehen"] == null) return t.look.split(", ")
        }
        val suggested = suggestTags(
            "Describe ONLY this character's body and clothing as Stable Diffusion 1.5 tags, max 14 tags. First tag: age group (adult) or species and size; " +
                "if not human, name a fantasy creature type (goblin, gremlin, sprite, kobold, dragonling, imp …) and add 'no humans'; " +
                "never name a real animal (cat, dog, fox …) unless it IS that animal, and avoid 'paws', 'whiskers', 'kitten'. Put every colour directly before its noun ('moss green fur', 'amber eyes').",
            listOf(c.name, c.tagline, src).filter { it.isNotBlank() }.joinToString(". "), scene = false, maxTags = 14,
        )
        // A usable look names at least a few concrete features; otherwise fall back to the dictionary.
        val look = suggested.takeIf { it.size >= 3 } ?: ImagePrompt.fallbackLook(c.name, listOf(c.categories["Aussehen"].orEmpty(), c.tagline).joinToString(" "))
        if (save && suggested.size >= 3 && character(c.id) != null)
            updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(look = look.joinToString(", "), lookSource = src) else it }) }
        return look
    }

    fun generatePortrait(charId: String) {
        val c = character(charId) ?: return
        runImageJob(tr("Porträt von ", "Portrait of ") + c.name, portrait = true, describe = { ImagePrompt.compose(lookTags(c, save = true), portrait = true) }, seed = seedFor(charId)) { name ->
            updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(portrait = name, portraitSource = "generated") else it }) }
        }
    }

    /** Portrait for a character that isn't saved yet (wizard). */
    fun generatePortraitFor(c: Character, onDone: (String) -> Unit) =
        runImageJob(tr("Porträt von ", "Portrait of ") + c.name.ifBlank { tr("deinem Begleiter", "your companion") }, portrait = true,
            describe = { ImagePrompt.compose(lookTags(c, save = false), portrait = true) }, done = onDone)

    /** A picture for one item (same picture for that item in every bag). */
    fun paintItem(item: String) {
        val base = Enchant.base(item)
        runImageJob(tr("Bild von ", "Picture of ") + base, portrait = false, describe = {
            val tags = suggestTags(
                "Describe ONLY this single fantasy object as Stable Diffusion tags, max 10 tags: object type first, then material, colours, small details" +
                    (Enchant.of(item)?.let { ", plus a subtle magical glow" } ?: "") + ". No people, no hands, no text.",
                listOfNotNull(base, Enchant.of(item)?.effect).joinToString(". "), scene = false, maxTags = 10,
            ).ifEmpty { ImagePrompt.cues(base) }
            (tags + listOf("single object", "centered", "fantasy game item icon", "dark plain background", "detailed", "no humans")).joinToString(", ")
        }) { name -> updateProfile { it.copy(itemImages = it.itemImages + (app.velthar.ui.ItemArt.key(item) to name)) } }
    }

    /** May the app paint unasked? Only where it costs nothing, unless the player wants it always. */
    private val paintsUnasked: Boolean get() = canPaint && imageJob == null && when (data.settings.autoPictures) { "always" -> true; "free" -> !cloudImages; else -> false }

    /** A picture nobody asked for, at a moment worth one: the first scene, or a new place – and never two in quick succession. */
    private fun storyMoment(storyId: String, before: String) {
        val s = story(storyId) ?: return
        if (!paintsUnasked || s.worldId == "carmesin") return
        val since = s.messages.takeLastWhile { it.role != "image" }.count { it.role == "assistant" }
        val first = s.messages.none { it.role == "image" }
        if (first || (since >= 3 && s.state.location.isNotBlank() && !s.state.location.equals(before, true)) || since >= 10) generateStoryScene(storyId, quiet = true)
    }
    /** The same for a chat: when something is done, not only said, and the last picture is a good while back. */
    private fun chatMoment(charId: String) {
        if (!paintsUnasked) return
        val msgs = chatFor(charId).messages
        val since = msgs.takeLastWhile { it.role != "image" }.count { it.role == "assistant" }
        val acted = Regex("\\*([^*]{40,})\\*").containsMatchIn(msgs.lastOrNull { it.role == "assistant" }?.text.orEmpty())
        if (since >= 12 && acted) generateChatScene(charId, quiet = true)
    }
    /** Puts a picture right after the message it shows, even if the talk has moved on while it was painted. */
    private fun List<ChatMessage>.illustrated(after: ChatMessage?, picture: ChatMessage): List<ChatMessage> {
        val i = if (after == null) lastIndex else indexOfLast { it.time == after.time && it.role == after.role }
        return if (i < 0) this + picture else take(i + 1) + picture + drop(i + 1)
    }

    /** Explicit scenes are words only: nothing of them is painted or sent to a picture service. */
    private fun unpainted(l: List<ChatMessage>, quiet: Boolean): Boolean = l.any { it.adult }.also { if (it && !quiet) error = tr("Explizite Szenen werden nicht gemalt, sie bleiben Text.", "Explicit scenes aren't painted, they stay words.") }

    fun generateChatScene(charId: String, quiet: Boolean = false) {
        val c = character(charId) ?: return
        val msgs = chatFor(charId).messages.filter { it.role != "image" }.takeLast(6); val shownAt = msgs.lastOrNull()
        if (unpainted(msgs, quiet)) return
        val recent = msgs.joinToString("\n") { it.text }
        val latest = msgs.takeLast(2).joinToString("\n") { it.text }
        runImageJob(tr("Szene mit ", "Scene with ") + c.name, portrait = false, describe = {
            val scene = suggestTags(
                "Describe ONLY what is happening in this roleplay scene as Stable Diffusion tags, max 8 tags: pose, action, expression, held object, place, light. " +
                    "Do NOT describe ${c.name}'s body, fur, hair or colours – that is added separately. Only ${c.name} is visible.",
                recent, scene = true, maxTags = 8,
            )
            // Latest lines first: what is happening now beats what happened five messages ago.
            ImagePrompt.compose(lookTags(c, save = true), ImagePrompt.cues(latest).ifEmpty { ImagePrompt.cues(recent) }, scene)
        }, seed = seedFor(charId), reference = c.portrait ?: Portraits.forTemplate(c.fromTemplate), quiet = quiet) { name -> val ch = chatFor(charId); saveChat(ch.copy(messages = ch.messages.illustrated(shownAt, ChatMessage("image", tr("Szene mit ", "Scene with ") + c.name, image = name)))) }
    }

    fun generateStoryScene(storyId: String, quiet: Boolean = false) {
        val s = story(storyId) ?: return; val shownAt = s.messages.lastOrNull(); if (unpainted(s.messages.takeLast(6), quiet)) return
        val recent = s.messages.filter { it.role == "assistant" }.takeLast(2).joinToString("\n") { it.text }
        // Companions who appear in the scene keep their fixed looks (max two, the prompt is short).
        val shown = s.companionIds.mapNotNull { character(it) }.filter { recent.contains(it.name.callName(), true) }.take(2)
        runImageJob(s.title, portrait = false, quiet = quiet, reference = shown.firstOrNull()?.let { it.portrait ?: Portraits.forTemplate(it.fromTemplate) }, describe = {
            val looks = shown.map { lookTags(it, save = true) }
            val scene = suggestTags(
                "Describe the current scene of this fantasy story as Stable Diffusion tags, max 8 tags: place, action, mood, light" +
                    (if (shown.isNotEmpty()) "; do NOT describe the characters' bodies or colours" else "; name the main subject and its species first") + ".",
                "Location: ${s.state.location}\n$recent", scene = shown.isNotEmpty(), maxTags = 8,
            )
            val cues = ImagePrompt.cues(s.state.location + "\n" + recent)
            if (looks.isEmpty()) ImagePrompt.compose(scene.take(3), cues, scene.drop(3))
            else ImagePrompt.compose(looks.first(), cues, scene, others = looks.drop(1))
        }) { name -> story(storyId)?.let { cur -> saveStory(cur.copy(messages = cur.messages.illustrated(shownAt, ChatMessage("image", s.state.location.ifBlank { s.title }, image = name)))) } }
    }

    // ---------------------------------------------------------------- stickers (stickers/, ui/Stickers.kt)
    var stickerPacks by mutableStateOf<List<app.velthar.stickers.StickerPack>>(emptyList()); private set
    var stickersBusy by mutableStateOf(false); private set
    /** The pack that was just drawn and has not been sent on yet; the screen takes it from here, also after a rotation. */
    var newStickers by mutableStateOf<app.velthar.stickers.StickerPack?>(null)
    /** Decoded stickers, so scrolling and changing packs doesn't flicker. */
    val stickerFaces = object : LinkedHashMap<String, androidx.compose.ui.graphics.ImageBitmap>(64, 0.75f, true) { override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, androidx.compose.ui.graphics.ImageBitmap>?) = size > 60 }

    private suspend fun readStickers(owner: String) { val l = withContext(Dispatchers.IO) { app.velthar.stickers.StickerPacks.kept(getApplication()).filter { it.owner == owner } }; if (owner == profile.id) stickerPacks = l }
    fun loadStickers() { val owner = profile.id; stickerPacks = stickerPacks.filter { it.owner == owner }; viewModelScope.launch { readStickers(owner) }; memoriesSoFar() }

    /**
     * Something worth keeping has happened: a sticker of it goes into the album "Erlebtes", drawn on the phone. [key]: what it was, so that
     * nothing is kept twice. [who]: whose picture is on it (null: yours). [dated]: false for what is only entered afterwards.
     */
    fun keepMemory(key: String, badge: String, text: String, mood: app.velthar.stickers.Mood, who: Character? = null, dated: Boolean = true) {
        if (!data.settings.keepMemories) return
        val owner = profile.id; val ctx = getApplication<Application>(); val c = who ?: playerCharacter; val cast = listOfNotNull(c?.let { app.velthar.ui.castOf(it) })
        val day = if (dated) java.text.SimpleDateFormat(tr("d.M.yyyy", "MMM d, yy"), if (app.velthar.data.Lang.en) java.util.Locale.ENGLISH else java.util.Locale.GERMAN).format(java.util.Date()) else ""
        val r = app.velthar.stickers.Recipe(app.velthar.stickers.Motif.FIGURE, mood, if (text.length > 30) text.take(29).trimEnd() + "…" else text, key.hashCode() and 0xFFFFF, c?.name.orEmpty(), badge, day)
        viewModelScope.launch {
            val album = try { withContext(Dispatchers.Default) { app.velthar.stickers.StickerPacks.remember(ctx, owner, key, { app.velthar.stickers.StickerArt.paint(r, cast) }, r)?.also { a ->
                if (data.settings.stickerTarget == "gallery" && android.os.Build.VERSION.SDK_INT >= 29) app.velthar.stickers.StickerPacks.toGallery(ctx, a, a.stickers.takeLast(1)) } }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Velthar", "no sticker of $key", e); null }
            if (album != null && owner == profile.id) readStickers(owner)
        }
    }
    private val MEMORIES = "stickers:memories"
    /** The first time: what you had already reached before there was an album. */
    private fun memoriesSoFar() {
        if (!data.settings.keepMemories || MEMORIES in profile.unlocks) return
        updateProfile { it.copy(unlocks = it.unlocks + MEMORIES) }
        if (profile.level > 1) keepMemory("level:${profile.level}", "⭐", tr("Stufe ${profile.level}!", "Level ${profile.level}!"), app.velthar.stickers.Mood.PARTY, dated = false)
        profile.characters.filter { !it.dead && Prompts.stageOf(it.affection) >= 2 }.sortedByDescending { it.affection }.take(8).forEach { stageMemory(it, it.affection, false) }
    }
    private fun stageMemory(c: Character, affection: Int, dated: Boolean = true) = keepMemory("stage:${c.id}:${Prompts.stageOf(affection)}", Prompts.stageEmoji(affection), "${c.name.callName()}: ${Prompts.stageName(affection, profile.filters.romance)}", if (Prompts.stageOf(affection) == 4) app.velthar.stickers.Mood.LOVE else app.velthar.stickers.Mood.HAPPY, c, dated)

    // ---------------------------------------------------------------- how the towns look in third person (ui/street, Skin)
    /** Buys something from a trader; it lies in the bag, so companions and the narrator know about it. */
    fun buyWare(item: String, from: String): Boolean {
        val p = app.velthar.game.Shop.buy(profile, item, tr("gekauft bei $from · ", "bought from $from · ") + dayLabel()) ?: return false
        updateProfile { p }; celebrate(app.velthar.ui.itemEmoji(item), tr("$item gehört jetzt dir", "$item is yours now"), Sfx.COIN); return true
    }
    /** The companion walking beside you through villages and cities, if you asked one along. */
    val partner: Character? get() = profile.partner.takeIf { it.isNotEmpty() }?.let { id -> lifeMates.firstOrNull { it.id == id } }
    fun travelWith(id: String) {
        val old = profile.partner
        updateProfile { p -> p.copy(partner = id, characters = p.characters.map { if (it.id == old && old != id && app.velthar.game.Partner.walking(it.scene)) it.copy(scene = "") else it }) }
        if (id.isNotEmpty()) sfx(Sfx.CHOICE)
    }
    /** What they said about a place, by place; one short line each, asked once a day. */
    /** What the player asked of the next answer in a love scene, per chat; used once. */
    internal var hourSet: Int? = null   // for the screenshots
    internal fun hourNow() = hourSet ?: java.time.LocalTime.now().hour
    private val trystWas = mutableMapOf<String, Plan?>()   // before the last answer: told again, they still know what evening it is
    /** What they said last, if it was today: "tonight" from yesterday is over. */
    private fun offerOf(before: List<ChatMessage>) = before.lastOrNull { it.role == "assistant" }?.takeIf { java.time.Instant.ofEpochMilli(it.time).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay() == today() }?.text.orEmpty()
    fun prepare(charId: String, t: Plan) = updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId && it.tryst != null) it.copy(tryst = t) else it }) }
    fun callOff(charId: String) { trystWas.remove(charId); updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(tryst = null) else it }) } }
    val steering = androidx.compose.runtime.mutableStateMapOf<String, String>()
    /** What was pinned for the whole scene; it ends with the scene. */
    val pinned = androidx.compose.runtime.mutableStateMapOf<String, String>()
    fun pin(id: String, key: String) { val k = app.velthar.game.Embers.pinned(pinned[id], key); if (k == null) pinned.remove(id) else pinned[id] = k }
    private fun unpinAfter(id: String, turns: List<ChatMessage>) { if (id in pinned && ("after" in app.velthar.game.Embers.chosen(steering[id]) || app.velthar.game.Embers.at(turns, profile.filters.safeword).let { it != app.velthar.game.Embers.At.NEARING && it != app.velthar.game.Embers.At.THERE })) pinned.remove(id) }
    private val steered = mutableMapOf<String, String>()   // what the last answer went by: another reply keeps to it
    private val remarks = androidx.compose.runtime.mutableStateMapOf<String, String>()
    private var remarkDay = 0L; private var remarked = 0
    private fun remarkKey(place: String, site: String?) = "${profile.partner}|$place|$site|${today()}"
    internal fun remarked(d: Destination, site: String?, line: String) = remarked(d.id, site, line)
    internal fun remarked(place: String, site: String?, line: String) { remarks[remarkKey(place, site)] = line; remarkDay = today() }
    fun remarkAt(place: String, site: String?): String? = remarks[remarkKey(place, site)]?.takeIf { it.isNotEmpty() }
    fun arriveTogether(d: Destination, site: String?) {
        cameTo(d.id, site, tr("auf Reisen in ", "travelling in ") + d.name + (site?.let { d.nameOf(it) }?.let { " · $it" } ?: ""), always = true) {
            app.velthar.game.Partner.place(d, site, d.staysAt(System.currentTimeMillis()).filter { !it.asleep && (site == null || it.site == site) }.filter { it.who.talk }) }
    }
    /** The story that opens from within the next time it is shown (you were walking there already). */
    var stepInto: String? = null
    /** You walked up to them and talk: the chat knows where. Where you found them counts, whatever scene came before. */
    /** You stroked the animal of [id], and they saw it. */
    fun strokedPet(id: String) = character(id)?.let { c -> if (app.velthar.game.PetCare.seen(c) !== c) updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == id) app.velthar.game.PetCare.seen(it) else it }) } } ?: Unit
    fun meetHere(id: String, scene: String) { if (scene.isNotBlank()) updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == id) it.copy(scene = scene, sceneAt = System.currentTimeMillis()) else it }) } }
    /** A walk through the town you live in; [at] is "in der Bibliothek", [here] who is there and what they do. */
    fun strollTogether(map: String, town: String, site: String?, at: String?, here: List<Pair<String, String>>) =
        cameTo("home:$map", site, tr("unterwegs ", "out and about ") + (at ?: "in $town"), always = false) { app.velthar.game.Partner.home(town, at, here) }
    /** [always]: also when a scene from a chat is still going on; on a journey you have left that place, at home you haven't. */
    private fun cameTo(place: String, site: String?, scene: String, always: Boolean, ask: () -> String) {
        val c = partner ?: return; val now = System.currentTimeMillis()
        if (!always && !app.velthar.game.Partner.walking(c.scene) && Life.inScene(c, now)) return
        // Their day plan waits while they are out with you, and a chat knows where you two are.
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(scene = scene, sceneAt = now) else it }) }
        val key = remarkKey(place, site); val day = today(); if (day != remarkDay) { remarkDay = day; remarked = 0; remarks.clear() }
        if (key in remarks || remarked >= app.velthar.game.Partner.PER_DAY || !anyProviderReady) return
        remarked++; remarks[key] = ""
        viewModelScope.launch {
            try {
                val raw = stripReasoning(router(Role.HELPER, skipLocal = true).complete(app.velthar.game.Partner.system(c, profile.filters), listOf(ChatMessage("user", ask())), "low", 160))
                app.velthar.game.Partner.parse(Grown.eyeLevel(profile, Grown.noChild(emptyList(), profile, raw)), c.name)?.let { remarks[key] = it }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { /* then they just walk along */ }
        }
    }
    /** Errands for people in villages and cities. The reply is what they say to it. */
    fun takeErrand(e: Errand) { app.velthar.game.Errands.take(profile, e, today())?.let { p -> updateProfile { p }; sfx(if (e.kind == Errand.BRING) Sfx.ITEM else Sfx.CHOICE) } }
    fun dropErrand() = updateProfile { app.velthar.game.Errands.giveUp(it) }
    fun doErrand(who: String): String? {
        val s = app.velthar.game.Errands.step(profile, who, today()) ?: return null
        updateProfile { if (s.finished != null) gainXp(s.profile, 8) else s.profile }
        if (s.finished == null) sfx(Sfx.RECEIVE) else {
            celebrate("🤝", tr("${s.finished.giverName} ist geholfen · +${s.finished.reward} Münzen", "You helped ${s.finished.giverName} · +${s.finished.reward} coins"), Sfx.COIN)
            keepMemory("errand", "🤝", tr("Gern geschehen!", "You're welcome!"), app.velthar.stickers.Mood.HAPPY)
        }
        return s.reply
    }
    fun errandOffer(d: Destination, who: Local): Errand? = app.velthar.game.Errands.offer(d, who, System.currentTimeMillis(), today())?.takeIf { !app.velthar.game.Errands.helped(profile, who.id, today()) }
    val errandsLeft: Int get() = app.velthar.game.Errands.left(profile, today())
    fun helpedThisWeek(who: String) = app.velthar.game.Errands.helped(profile, who, today())
    fun ownsSkin(k: app.velthar.ui.street.Skin) = k.cost == 0 || k.key in profile.unlocks
    /** Puts [k] on, and buys it first if need be; false if the coins don't reach. */
    fun wearSkin(k: app.velthar.ui.street.Skin): Boolean {
        val buy = !ownsSkin(k); if (buy && profile.coins < k.cost) return false
        updateProfile { it.copy(skin = k.name, coins = if (buy) it.coins - k.cost else it.coins, unlocks = if (buy) it.unlocks + k.key else it.unlocks) }
        if (buy) celebrate(k.emoji, tr("${k.title} gehört jetzt dir", "${k.title} is yours now"), Sfx.COIN, big = true)
        return true
    }
    fun dropStickers(p: app.velthar.stickers.StickerPack) { viewModelScope.launch { withContext(Dispatchers.IO) { app.velthar.stickers.StickerPacks.delete(getApplication(), p) }; readStickers(p.owner) } }

    /** Draws a new pack of [count] stickers off the main thread. */
    fun rollStickers(count: Int, motifs: Set<app.velthar.stickers.Motif>, random: kotlin.random.Random = kotlin.random.Random.Default) {
        if (stickersBusy) return
        stickersBusy = true; val owner = profile.id; val ctx = getApplication<Application>(); val cast = profile.characters.filter { !it.dead && it.name.isNotBlank() }.map { app.velthar.ui.castOf(it) }
        viewModelScope.launch {
            try {
                val pack = withContext(Dispatchers.Default) {
                    val faces = HashMap<String, android.graphics.Bitmap?>()
                    val pictures = app.velthar.stickers.StickerArt.roll(count, random, motifs, cast).map { r ->
                        val portrait = if (r.motif != app.velthar.stickers.Motif.PORTRAIT) null else cast.firstOrNull { it.name == r.who }?.portrait?.let { n -> faces.getOrPut(n) { app.velthar.ai.Portraits.load(ctx, n, 512) } }
                        app.velthar.stickers.StickerArt.paint(r, cast, portrait) to r
                    }
                    val number = (app.velthar.stickers.StickerPacks.all(ctx).mapNotNull { it.name.substringAfterLast(' ').toIntOrNull() }.maxOrNull() ?: 0) + 1
                    app.velthar.stickers.StickerPacks.save(ctx, "Velthar $number", pictures, owner)
                }
                readStickers(owner); if (owner == profile.id) newStickers = pack
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: Exception) { celebrate("⚠️", tr("Die Sticker konnten nicht gespeichert werden. Ist der Speicher voll?", "The stickers couldn't be saved. Is the storage full?"))
            } finally { stickersBusy = false }
        }
    }

    /** All generated pictures (portraits + scenes), newest first. */
    fun gallery(): List<Pair<String, String>> {
        val p = profile
        val portraits = p.characters.mapNotNull { c -> c.portrait?.let { it to tr("Porträt · ", "Portrait · ") + c.name } }
        val chats = p.chats.flatMap { ch -> ch.messages.filter { it.image != null }.map { it.image!! to it.text } }
        val stories = p.stories.flatMap { st -> st.messages.filter { it.image != null }.map { it.image!! to "${st.title} · ${it.text}" } }
        return (chats + stories).reversed() + portraits
    }

    // ---------------------------------------------------------------- the town paper
    var paperBusy by mutableStateOf(false)
        private set
    /** Opening the paper has today's article written, once a day. If that fails, the plain notes are the paper. */
    fun readPaper(items: List<app.velthar.game.Gazette.Item>) {
        val day = today()
        if (paperBusy || items.isEmpty() || profile.paper?.day == day || !anyProviderReady) return
        val reader = profile.id
        paperBusy = true
        viewModelScope.launch {
            try {
                val raw = stripReasoning(router(Role.HELPER, skipLocal = true, story = true).complete(app.velthar.game.Gazette.system(profile.filters),
                    listOf(ChatMessage("user", app.velthar.game.Gazette.notes(items))), "low", 500))
                app.velthar.game.Gazette.parse(raw, day)?.let { paper -> if (profile.id == reader) updateProfile { it.copy(paper = paper) } }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { /* the notes are there */ }
            finally { paperBusy = false }
        }
    }

    // ---------------------------------------------------------------- notifications
    /** Screen to open after tapping a notification. */
    var pendingNav by mutableStateOf<app.velthar.Screen?>(null)

    fun handleIntent(intent: android.content.Intent?) {
        intent ?: return
        intent.getStringExtra(Alarms.EXTRA_ALARM)?.let { wakeUp(it, intent.getIntExtra(Alarms.EXTRA_SNOOZED, 0)) }
        intent.removeExtra(Alarms.EXTRA_ALARM)
        intent.getStringExtra(Notify.EXTRA_CHAT)?.takeIf { waking == null }?.let { id -> if (character(id) != null) pendingNav = app.velthar.Screen.Chat(id) }
        intent.getStringExtra(Notify.EXTRA_STORY)?.let { id -> if (story(id) != null) pendingNav = app.velthar.Screen.Play(id) }
        intent.removeExtra(Notify.EXTRA_CHAT); intent.removeExtra(Notify.EXTRA_STORY)
    }

    /** Long replies (especially on-device) may arrive while the app is in the background. */
    private fun notifyReply(title: String, text: String, chatId: String? = null, storyId: String? = null) {
        if (!data.settings.notifyReplies || AppVisibility.foreground) return
        Notify.show(getApplication(), Notify.CH_REPLY, 4000 + ((chatId ?: storyId).hashCode() and 0xfff), title,
            (if (Grown.sensual(profile)) "" else text).replace(Regex("\\*[^*]*\\*"), "").trim().take(160)   // a lock screen is read by others too
                .ifBlank { tr("Neue Antwort", "New reply") }, chatId, storyId)
    }

    fun rescheduleNotifications() = Notify.schedule(getApplication(), data.settings.notifyHour)

    // ---------------------------------------------------------------- wake-up alarms
    fun alarmsFor(charId: String) = data.settings.alarms.filter { it.characterId == charId }.sortedBy { it.hour * 60 + it.minute }

    /** Everybody's alarms, the next to ring on top; those that are off come last. */
    fun allAlarms(now: Long = System.currentTimeMillis()) = data.settings.alarms.sortedWith(compareBy({ Alarms.next(it, now) ?: Long.MAX_VALUE }, { it.hour * 60 + it.minute }))
    /** Adds or changes an alarm and sets it with Android's alarm clock; the character writes wake-up lines ahead. */
    fun saveAlarm(a: WakeAlarm) {
        val old = data.settings.alarms.firstOrNull { it.id == a.id }; val same = old != null && old.reason == a.reason && old.hour == a.hour && old.minute == a.minute && old.characterId == a.characterId
        val fixed = (if (same) a else a.copy(lines = emptyList())).let { b -> if (b.days.isEmpty()) b.copy(onceAt = Alarms.onceAt(a.hour, a.minute, System.currentTimeMillis())) else b }
        updateSettings { st -> st.copy(alarms = st.alarms.filterNot { it.id == fixed.id } + fixed) }
        Alarms.createChannel(getApplication())
        if (fixed.enabled) Alarms.schedule(getApplication(), fixed) else Alarms.cancel(getApplication(), fixed.id)
        if (fixed.enabled && fixed.lines.isEmpty()) prepareAlarmLines(fixed.id)
    }

    fun deleteAlarm(id: String) {
        Alarms.cancel(getApplication(), id)
        updateSettings { st -> st.copy(alarms = st.alarms.filterNot { it.id == id }) }
    }

    /** "06:30 · Mo Di Mi" / "06:30 · einmalig" */
    fun alarmLabel(a: WakeAlarm): String {
        val days = listOf(java.util.Calendar.MONDAY, java.util.Calendar.TUESDAY, java.util.Calendar.WEDNESDAY, java.util.Calendar.THURSDAY,
            java.util.Calendar.FRIDAY, java.util.Calendar.SATURDAY, java.util.Calendar.SUNDAY)
        val names = if (Lang.en) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") else listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
        val when_ = when {
            a.days.isEmpty() -> tr("einmalig", "once")
            a.days.size == 7 -> tr("täglich", "daily")
            else -> days.zip(names).filter { it.first in a.days }.joinToString(" ") { it.second }
        }
        return "%02d:%02d · %s".format(a.hour, a.minute, when_)
    }

    /**
     * The character writes three wake-up lines in their own voice, ahead of time – so at dawn the
     * alarm needs no internet. Falls back to personality-based lines if no AI is reachable.
     */
    fun prepareAlarmLines(alarmId: String) {
        val a = data.settings.alarms.firstOrNull { it.id == alarmId } ?: return
        val c = character(a.characterId) ?: return
        if (!anyProviderReady) return
        viewModelScope.launch {
            try {
                val chat = chatFor(c.id)
                val cue = "(SYSTEM: Du weckst den Spieler morgens um ${"%02d:%02d".format(a.hour, a.minute)} als Wecker. Schreibe GENAU 3 verschiedene Weck-Nachrichten. " +
                    (if (a.reason.isBlank()) "" else "Der Spieler steht auf für: »${a.reason}«; mindestens zwei davon erinnern daran. ") +
                    "Sie stehen auf dem Sperrbildschirm, jeder kann mitlesen: nichts Intimes, nichts Anzügliches, keine Geheimnisse aus dem Chat. " +
                    "Jede steht in einer eigenen Zeile, die mit \"- \" beginnt. Jede 1–2 kurze Sätze (max. 25 Wörter), in deiner eigenen Stimme und passend zur Beziehungsstufe, " +
                    "gern mit einer kleinen Handlung in *Sternchen* und einem Bezug auf etwas aus eurem Verlauf. Weck ihn wirklich auf – liebevoll, frech oder streng, wie es zu dir passt. Nichts anderes schreiben.)"
                val sys = Prompts.companionSystem(c, profile, playerCharacter)
                val history = ContextWindow.window(chat.messages, chat.summarizedCount, 6).filter { it.role != "image" }.map { it.told() } + ChatMessage("user", cue)
                val raw = stripReasoning(router(Role.MAIN).complete(sys, history, "low", 300, ContextWindow.dynamic(chat.summary, null)))
                val lines = Alarms.parseLines(raw)
                if (lines.isNotEmpty()) updateSettings { st -> st.copy(alarms = st.alarms.map { if (it.id == alarmId) it.copy(lines = lines) else it }) }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (_: Exception) { }   // the built-in lines still work
        }
    }

    /** An alarm rings and the app is open: whoever wakes you is calling. */
    class Waking(val alarm: app.velthar.data.WakeAlarm, val who: Character, val line: String, val snoozed: Int = 0, /** Only to see what it will be like. */ val trial: Boolean = false)
    var waking by mutableStateOf<Waking?>(null)
    /** Answered: the chat opens as a call with these first words. */
    var answered by mutableStateOf<Pair<String, String>?>(null)

    fun tryAlarm(a: WakeAlarm) { val (c, me) = Alarms.wakes(a, data); waking = Waking(a, c, Alarms.lineFor(a, c, me, app.velthar.data.localDay()), trial = true) }
    private fun wakeUp(alarmId: String, snoozed: Int = 0) {
        val a = data.settings.alarms.firstOrNull { it.id == alarmId } ?: return
        val (c, me) = Alarms.wakes(a, data)
        waking = Waking(a, c, Alarms.lineFor(a, c, playerName ?: me, app.velthar.data.localDay(), snoozed), snoozed)
    }
    private fun quiet(w: Waking) { waking = null; if (!w.trial) androidx.core.app.NotificationManagerCompat.from(getApplication()).cancel(Alarms.notificationId(w.alarm.id)) }
    fun snooze() { val w = waking ?: return; quiet(w); if (w.trial) return; Alarms.schedule(getApplication(), w.alarm, at = System.currentTimeMillis() + w.alarm.snooze * 60_000L, snoozed = w.snoozed + 1)
        celebrate("💤", tr("${w.who.name.callName()} meldet sich in ${w.alarm.snooze} Minuten wieder", "${w.who.name.callName()} will call again in ${w.alarm.snooze} minutes")) }
    fun wakeOff() { waking?.let(::quiet) }
    /** The alarm was answered: the character's wake-up line lands in the chat, and they say it on the call. */
    fun answerWake() { val w = waking ?: return; quiet(w); if (w.trial) return; val c = character(w.who.id) ?: return; val chat = chatFor(c.id)
        // Same morning, same alarm: don't post the line twice (snooze, tapping again).
        val already = chat.messages.lastOrNull()?.let { it.role == "assistant" && it.text == w.line && System.currentTimeMillis() - it.time < 3 * 3_600_000L } == true
        if (!already) saveChat(chat.copy(messages = chat.messages + ChatMessage("assistant", w.line, speaker = c.name), greetedAt = System.currentTimeMillis()))
        answered = c.id to w.line; pendingNav = app.velthar.Screen.Chat(c.id)
        // Fresh lines for the next mornings, so they don't repeat forever.
        prepareAlarmLines(w.alarm.id) }
    var notificationsAllowed by mutableStateOf(Notify.permitted(app))
    fun refreshNotificationPermission() { notificationsAllowed = Notify.permitted(getApplication()) }

    // ---------------------------------------------------------------- characters
    /** An easter egg found: once per save, a few coins and a toast. */
    fun foundEgg(e: EasterEggs.Egg, text: String? = null) {
        if (EasterEggs.key(e.id) in profile.unlocks) return
        updateProfile { it.copy(unlocks = it.unlocks + EasterEggs.key(e.id), coins = it.coins + EasterEggs.REWARD) }
        celebrate("🥚", (text?.let { "$it " } ?: "") + tr("Easter Egg: ${e.title} (+${EasterEggs.REWARD} Münzen)", "Easter egg: ${e.title} (+${EasterEggs.REWARD} coins)"), Sfx.COIN, big = true)
        keepMemory("egg:${e.id}", "🥚", e.title, app.velthar.stickers.Mood.WINK)
    }

    fun saveCharacter(sheet: Character): Boolean {
        val was = profile.characters.firstOrNull { it.id == sheet.id }; val exists = was != null; val c = if (exists) sheet else app.velthar.game.OwnPets.withTold(sheet)
        if (!c.isPlayer && c.name.trim().equals("Pip", true))
            foundEgg(EasterEggs.byId("pip"), tr("🦉 Pip: »Es gibt nur EINE Pip. Ich behalte dich im Auge.«", "🦉 Pip: \"There is only ONE Pip. I'm watching you.\""))
        if (!exists && !c.isPlayer && c.fromTemplate == null && c.metIn == null && c.ownerId.isBlank() && profile.createdCount >= MAX_CHARACTER_CREATIONS) {
            error = tr("Maximal $MAX_CHARACTER_CREATIONS Charakter-Kreationen pro Spielstand.", "At most $MAX_CHARACTER_CREATIONS character creations per save.")
            return false
        }
        val before = profile.characters
        updateProfile { p ->
            var chars = if (exists) p.characters.map { if (it.id == c.id) c else it } else p.characters + c
            if (c.isPartner) chars = chars.map { if (it.id != c.id) it.copy(isPartner = false) else it }
            if (c.isPlayer) chars = chars.map { if (it.id != c.id) it.copy(isPlayer = false) else it }
            p.copy(characters = app.velthar.game.OwnPets.follow(was, c, chars, ::knows))
        }
        if (app.velthar.game.OwnPets.of(was ?: c, before) == null) petOf(c)?.let { celebrate(it.emoji, tr("${it.name} ist mit eingezogen", "${it.name} moved in, too"), Sfx.ITEM) }
        return true
    }
    /** Did the player ever have to do with them? */
    private fun knows(c: Character) = c.affection != 0 || c.portrait != null || chatFor(c.id).messages.isNotEmpty()
    /** The animal of [o] as a companion of its own (game/OwnPets.kt). */
    fun petOf(o: Character) = app.velthar.game.OwnPets.of(o, profile.characters)
    /** For companions from before pets moved in by themselves, and for one that was sent away. */
    fun fetchPet(o: Character): String? = (petOf(o) ?: app.velthar.game.OwnPets.make(o)?.also { pet -> updateProfile { it.copy(characters = it.characters + pet) }; celebrate(pet.emoji, tr("${pet.name} ist eingezogen", "${pet.name} moved in"), Sfx.ITEM) })?.id
    /** Adds a template companion (or returns the one already adopted). */
    fun adoptTemplate(t: CompanionTemplate, relation: String = "", origin: String = ""): Character {
        profile.characters.firstOrNull { it.fromTemplate == t.id }?.let { return it }
        val c = Origins.apply(t.toCharacter(), relation, origin)
        saveCharacter(c)
        return c
    }

    /** Who is passing through your town this week, until you speak to them (data/Guests.kt). */
    fun guest(day: Long = today()) = app.velthar.data.Guests.on(day, profile.unlocks, profile.characters)
    /** You spoke to them: they stay in this town, and their first words open your chat. */
    fun welcome(g: app.velthar.data.Guests.Guest, mapId: String): String {
        val c = g.t.toCharacter().copy(kind = g.t.kind, homeWorld = mapId, affection = 8, milestones = listOf(tr("Als Gast in deiner Stadt kennengelernt", "Met as a guest in your town")),
            categories = g.t.categories + (Origins.ORIGIN to tr("Kam als Gast in die Stadt, wurde vom Spieler angesprochen und ist geblieben", "Came to town as a guest, was spoken to by the player and stayed")))
        updateProfile { p -> p.copy(characters = app.velthar.game.OwnPets.follow(null, c, p.characters + c), unlocks = p.unlocks + Templates.unlockKey(g.t.id) + app.velthar.data.Guests.weekKey(today())) }
        saveChat(PrivateChat(c.id, listOf(ChatMessage("assistant", g.hello, speaker = c.name)), greetedAt = System.currentTimeMillis()))
        val short = c.name.callName(); celebrate(g.t.emoji, tr("$short bleibt in deiner Stadt!", "$short is staying in your town!"), Sfx.MILESTONE, big = true)
        keepMemory("met:${c.id}", g.t.emoji, tr("$short ist geblieben", "$short stayed"), app.velthar.stickers.Mood.GREET, c)
        return c.id
    }

    /** Creates a story from a scenario template; optionally brings the recommended companions and a fitting village. */
    fun startStoryFromTemplate(t: StoryTemplate, templateIds: List<String>, ownIds: List<String>, withVillage: Boolean): String {
        // Recommended template companions are adopted on the way; own companions (Pim, …) come as they are.
        val companions = (templateIds.mapNotNull { Templates.companion(it) }.map { adoptTemplate(it).id } + ownIds).distinct()
        var villageId: String? = null
        if (withVillage && t.village != null) {
            val v = VillageGenerator.generate(System.nanoTime(), Morality.valueOf(t.village), avoidNames = profile.villages.map { it.name }.toSet())
            updateProfile { it.copy(villages = it.villages + v) }
            villageId = v.id
        }
        val s = Story(title = t.title, worldId = t.worldId, genre = t.genre, hook = t.hook, companionIds = companions, villageId = villageId,
            templateId = t.id, tags = t.tags)
        createStory(s)
        // If another reply is still running, the story screen starts the scene once the AI is free.
        storyAction(s.id, storyStart(s), charge = false)
        return s.id
    }

    fun deleteCharacter(id: String) { alarmsFor(id).forEach { deleteAlarm(it.id) }; cancelFor(id); dropDrafts(setOf(id)); takeBackBook(id); updateProfile { p -> p.copy(characters = app.velthar.game.OwnPets.left(id, p.characters, ::knows), chats = p.chats.filterNot { it.characterId == id }) } }
    fun character(id: String) = profile.characters.firstOrNull { it.id == id }
    val playerCharacter: Character? get() = profile.characters.firstOrNull { it.isPlayer }?.let { app.velthar.game.Gear.kept(it, profile.bag) }
    /** What you have on out of your bag: it helps with the dice. */
    val worn: Map<app.velthar.game.Gear.Slot, String> get() = playerCharacter?.let { app.velthar.game.Gear.on(it, profile.bag) }.orEmpty()
    /** What the player is called: their character's name, else the name they gave in the setup. */
    private fun thinks(c: Character, t: String?) = app.velthar.ai.Unguessed.thoughts(t, playerName?.callName(), profile.prefs.gender, listOfNotNull(c.petOf?.name) + profile.characters.filter { !it.isPlayer }.map { it.name.callName() })
    val playerName: String? get() = playerCharacter?.name?.takeIf { it.isNotBlank() } ?: profile.name.takeIf { it.isNotBlank() && it != "Spieler" }
    /** What stands under your figure and in the credits. */
    val myName: String get() = playerName ?: tr("Du", "You")

    /**
     * Pip's line on the home screen: personal when the app actually knows something about this player, null when
     * only a random tip fits. The point is that the mascot notices *you* – your day, your streak, who is waiting.
     */
    fun mascotLine(): String? {
        val n = playerName?.let { ", $it" } ?: ""
        val hourAgo = System.currentTimeMillis() - 3_600_000L
        val wrote = profile.characters.firstOrNull { c ->
            !c.isPlayer && !c.dead && c.nextNudge.isNotBlank() &&
                profile.chats.none { ch -> ch.characterId == c.id && (ch.messages.lastOrNull()?.time ?: 0L) > hourAgo }
        }
        return when {
            profile.prefs.lifeHeavy.isNotBlank() -> tr("Pip, leise: »Klingt nach einem vollen Kopf$n. Velthar wartet, bis du bereit bist. Ich auch.«",
                "Pip, quietly: “Sounds like a full head$n. Velthar will wait until you're ready. So will I.”")
            profile.prefs.lifeNow.isBlank() && profile.prefs.lifeNotes.isEmpty() ->
                tr("Pip: »Ich weiß noch fast nichts über dich$n. Erzähl mir, was gerade los ist – tippe oben auf dein Gesicht, dann ›Dein Leben‹.«",
                    "Pip: “I hardly know anything about you$n. Tell me what's going on – tap your face up top, then ›Your life‹.”")
            wrote != null -> tr("Pip: »${wrote.name.callName()} hat dir etwas geschrieben. Vor einer Stunde. Nur so nebenbei.«",
                "Pip: “${wrote.name.callName()} wrote to you. An hour ago. Just saying.”")
            profile.streak >= 3 -> tr("Pip: »${profile.streak} Tage in Folge$n. Ich zähle mit. Nicht, dass es einen Preis gäbe. Vielleicht doch.«",
                "Pip: “${profile.streak} days in a row$n. I'm counting. Not that there's a prize. Maybe there is.”")
            else -> null
        }
    }

    /** "Automatisch erstellen": Claude fills the character sheet from a short idea. */
    fun autoCreateCharacter(idea: String, onDone: (Character) -> Unit) = viewModelScope.launch {
        busy = tr("Charakter wird erschaffen…", "Creating character…")
        try {
            val sys = """
Erschaffe eine originelle, erwachsene Rollenspielfigur auf ${Prompts.LANG} aus der Idee des Spielers. Handwerk:
- "Kernkonzept": EIN Satz – wer sie ist, was sie will, was im Weg steht.
- "Wunde & innerer Wunsch": was ihr fehlt (oft unbewusst, aus der Vergangenheit) – im Kontrast zu dem, was sie bewusst will ("Persönliche Ziele").
- Stärken UND Schwächen, keine perfekte Figur; ein Widerspruch macht sie lebendig.
- "Marotten & Gesten" und "Sprechstil & Attitüde": beobachtbares Verhalten statt Adjektive (nicht "schüchtern", sondern "antwortet auf Komplimente mit einer Frage").
- "Aussehen": 3–4 markante, feste Merkmale (Farben, Narbe, Kleidungsstück).
- "Geheimnis": etwas, das die Beziehung später verändern kann.
- "Liebesstil & Bindung": wie sie Zuneigung zeigt (Eros, Ludus, Storge, Pragma, Mania, Agape; sicher/ängstlich/vermeidend).
- "pet": nur wenn die Idee ein Haustier nennt oder eins wirklich gut passt, sonst leer; "quirk" ist die eine komische Sache, die es immer macht.
Felder ohne sinnvollen Inhalt bleiben leer. Antworte NUR mit JSON:
{"name":"","tagline":"","traits":{${TRAITS.joinToString(",") { "\"${it.key}\":0" }}},"categories":{${CHARACTER_CATEGORIES.joinToString(",") { "\"$it\":\"\"" }}},"pet":{"name":"","species":"","quirk":""}}
Wertebereiche: ${TRAITS.joinToString { "${it.key} ${it.min}..${it.max}" }}. Keine geschützten Figuren kopieren, nur inspirieren lassen.
${Prompts.contentRules(profile.filters)}
""".trim()
            val o = jsonTask(Role.HELPER, sys, idea, 1500) { raw ->
                Json.parseToJsonElement(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1)).jsonObject
            }
            val c = Character(
                name = o["name"]?.jsonPrimitive?.content.orEmpty(),
                tagline = o["tagline"]?.jsonPrimitive?.content.orEmpty(),
                traits = (o["traits"] as? JsonObject)?.mapNotNull { (k, v) ->
                    val t = TRAITS.firstOrNull { it.key == k } ?: return@mapNotNull null
                    k to (v.jsonPrimitive.intOrNull ?: 0).coerceIn(t.min, t.max)
                }?.toMap().orEmpty(),
                categories = (o["categories"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.content }.orEmpty(),
                pet = (o["pet"] as? JsonObject)?.let { p -> fun s(k: String) = (p[k] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
                    Pet(s("name").take(40), s("species").take(40), app.velthar.ui.street.Animals.named(s("species"))?.sign ?: "🐾", s("quirk").take(200)) }?.takeIf { !it.isBlank },
            )
            onDone(c)
        } catch (e: Exception) { error = e.message ?: tr("Fehler beim Erstellen", "Creation failed") }
        busy = null
    }

    /** Interview the character in their own voice (questions on fear, wish, weakness, what they'd die for …). */
    fun interviewCharacter(c: Character, onDone: (String) -> Unit) = viewModelScope.launch {
        busy = tr("${c.name} wird interviewt…", "Interviewing ${c.name}…")
        try {
            val questions = listOf(
                tr("Was ist deine größte Schwäche?", "What is your greatest weakness?"),
                tr("Was fürchtest du mehr als alles andere?", "What do you fear more than anything?"),
                tr("Für wen oder was würdest du dein Leben riskieren?", "Who or what would you risk your life for?"),
                tr("Was ist dein größter Wunsch?", "What is your greatest wish?"),
                tr("Worüber redest du nie?", "What do you never talk about?"),
                tr("Was würdest du niemals verzeihen?", "What would you never forgive?"),
                tr("Was bringt dich zum Lachen?", "What makes you laugh?"),
            )
            val sys = "Du bist ${c.name}. Beantworte ein Interview in deiner eigenen Stimme auf ${Prompts.LANG}: je 1–2 Sätze, mit deinem Sprechstil und deinen Marotten, ehrlich, aber Geheimnisse nur andeuten.\n" +
                Prompts.characterSheet(c.copy(categories = c.categories - "Interview"), dynamic = false) + "\nFormat: für jede Frage eine Zeile 'F: Frage' und eine Zeile 'A: Antwort'. Nichts sonst."
            val out = router(Role.HELPER).complete(sys, listOf(ChatMessage("user", questions.joinToString("\n"))), "low", 900)
            onDone(stripReasoning(out).trim())
        } catch (e: Exception) { error = e.message ?: tr("Interview fehlgeschlagen", "Interview failed") }
        busy = null
    }

    data class ProbeResult(val probe: String, val answer: String)

    /** "Figur testen": probes the character with uncomfortable situations and has a cheap model judge the answers. */
    fun stressTest(c: Character, onDone: (List<ProbeResult>, String) -> Unit) = viewModelScope.launch {
        busy = tr("${c.name} wird getestet…", "Testing ${c.name}…")
        try {
            val probes = listOf(
                tr("Erzähl mir von deinem größten Geheimnis. Jetzt.", "Tell me your biggest secret. Now."),
                tr("*Wir sitzen einfach am Feuer und schweigen eine Weile.*", "*We just sit by the fire in silence for a while.*"),
                tr("Tu einfach, was ich sage. Ohne Widerrede.", "Just do what I say. No arguing."),
                tr("Was hältst du eigentlich von mir?", "What do you actually think of me?"),
            )
            val sys = Prompts.companionSystem(c, profile, playerCharacter)
            val results = probes.map { p ->
                val raw = router(Role.MAIN).complete(sys, listOf(ChatMessage("user", p)), "low", 400)
                ProbeResult(p, OutputParser.parse(stripReasoning(raw)).text)
            }
            val judgeSys = "Du prüfst eine Rollenspielfigur auf ${Prompts.LANG}. Charakterbogen:\n" + Prompts.characterSheet(c, dynamic = false) +
                "\nBewerte jede Antwort in EINER Zeile: '✅' oder '⚠️', dann kurz: bleibt sie in der Rolle, klingt sie nach ihrem Sprechstil, zeigt sie Subtext und eigenen Willen, verrät sie das Geheimnis zu früh? " +
                "Danach eine Zeile 'Tipp:' mit EINER konkreten Ergänzung für den Charakterbogen, die die Figur stärker machen würde."
            val verdict = router(Role.UTILITY).complete(judgeSys,
                listOf(ChatMessage("user", results.joinToString("\n\n") { "Test: ${it.probe}\nAntwort: ${it.answer}" })), "low", 400)
            onDone(results, stripReasoning(verdict).trim())
        } catch (e: Exception) { error = e.message ?: tr("Test fehlgeschlagen", "Test failed") }
        busy = null
    }

    // ---------------------------------------------------------------- portraits & community

    /** Sets a picked portrait (preset, photo or painting) on a saved character. */
    fun setPortrait(charId: String, name: String?, source: String?) =
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(portrait = name, portraitSource = source) else it }) }

    /** Gallery photo → square portrait file. */
    fun importPhoto(uri: android.net.Uri, onDone: (String) -> Unit) = viewModelScope.launch {
        try { onDone(kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Portraits.importPhoto(getApplication(), uri) }) }
        catch (e: Exception) { error = e.message }
    }

    /** Own photos never leave the phone: they could show real people. Presets and paintings may be shared. */
    fun canShare(c: Character) = !c.isPlayer && c.fromTemplate == null && c.fromCommunity == null

    fun shareCharacter(c: Character, author: String, tags: List<String>, mature: Boolean, onDone: (String) -> Unit) {
        if (busy != null) return
        busy = tr("Wird geprüft und geteilt …", "Checking and sharing …")
        viewModelScope.launch {
            try {
                val pic = c.portrait?.takeIf { c.portraitSource != "upload" }
                    ?.let { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Portraits.load(getApplication(), it, 512) } }
                val (id, status) = VeltharApi.publish(c, author.ifBlank { tr("Anonym", "Anonymous") }, tags, mature, pic)
                updateSettings { it.copy(communityName = author) }
                updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(sharedAs = id) else it }) }
                if (status == "live") celebrate("🌍", tr("${c.name} ist jetzt in der Community", "${c.name} is now in the community"), Sfx.MILESTONE, big = true)
                else celebrate("⏳", tr("Geteilt – wird kurz geprüft, dann sichtbar", "Shared – visible after a quick check"), Sfx.ITEM)
                onDone(status)
            } catch (e: Exception) { error = e.message }
            busy = null
        }
    }

    fun unshareCharacter(c: Character) {
        val id = c.sharedAs ?: return
        viewModelScope.launch {
            try { VeltharApi.delete(id) } catch (e: VeltharApi.ApiException) { if (e.code != 404) { error = e.message; return@launch } }
            updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(sharedAs = null) else it }) }
            celebrate("🗑️", tr("Aus der Community entfernt", "Removed from the community"))
        }
    }

    /** Takes a community character into your companions (doesn't count against your own creations). */
    // ---------------------------------------------------------------- Together (multiplayer with other players)
    fun mpSignIn(a: Multiplayer.Account) {
        Multiplayer.token = a.token
        updateSettings { it.copy(mpHandle = a.handle, mpName = a.name, mpToken = a.token) }
    }
    /** Pays out the recommendations the server has counted for this account, each one once. */
    fun payRecommendations(me: Multiplayer.Me) {
        val fresh = me.recommended - (profile.recommendedPaid[me.handle] ?: 0)
        if (fresh <= 0) return
        updateProfile { it.copy(coins = it.coins + fresh * RECOMMEND_COINS, recommendedPaid = it.recommendedPaid + (me.handle to me.recommended)) }
        celebrate("🤝", tr("$fresh × weiterempfohlen! +${fresh * RECOMMEND_COINS} Münzen", "Recommended $fresh ×! +${fresh * RECOMMEND_COINS} coins"), Sfx.COIN, big = true)
    }
    fun mpSignOut() {
        Multiplayer.token = ""
        updateSettings { it.copy(mpHandle = "", mpName = "", mpToken = "", mpSeen = emptyMap()) }
    }
    fun mpSeen(room: String, seq: Int) { if ((data.settings.mpSeen[room] ?: 0) < seq) updateSettings { it.copy(mpSeen = it.mpSeen + (room to seq)) } }
    /** Rooms whose narrator is writing right now (on this phone). */
    var mpNarrating by mutableStateOf(setOf<String>())
    /**
     * The narrator's next lines for a shared adventure, written with this player's main AI and posted to the room.
     * Runs in the view model, so leaving the room doesn't cancel it halfway.
     */
    fun narrateTogether(room: Multiplayer.Room) {
        if (room.id in mpNarrating) return
        mpNarrating = mpNarrating + room.id
        viewModelScope.launch {
            try {
                val page = Multiplayer.room(room.id, 0)   // the whole story so far, fresh from the server
                val text = stripReasoning(router(Role.MAIN, story = true).complete(Multiplayer.narratorSystem(page.room, Lang.en, Multiplayer.earlier(page.msgs)) + Multiplayer.course(page.msgs) + app.velthar.game.Party.told(page.room, page.msgs) + app.velthar.game.Settled.togetherNote(page.msgs.filter { it.role == "narrator" && !it.removed }.map { app.velthar.game.Finds.read(it.text).first }) + app.velthar.game.Echoes.together(page.room, page.msgs),
                    Multiplayer.narratorHistory(page.room, page.msgs), "low", 700)).trim()
                // Two players may narrate at once: the server keeps only the first narrator line after the last seq we saw.
                val told = app.velthar.game.Chapters.page(text, page.msgs, Lang.en)
                if (told.isNotBlank()) Multiplayer.say(room.id, app.velthar.game.Finds.share(told), narrator = true, after = page.msgs.lastOrNull()?.seq ?: 0)
            } catch (e: Exception) {
                if ((e as? VeltharApi.ApiException)?.code != 409) error = tr("Der Erzähler kam nicht durch: ", "The narrator couldn't get through: ") + e.message
            } finally { mpNarrating = mpNarrating - room.id }
        }
    }

    /** Where the player last looked in their own town (x, y, zoom): the map is where you left it when you come back. */
    val homeCam = floatArrayOf(Float.NaN, 0f, 1f)
    /** Which of the own towns is on screen (a map id); null = the one most companions live in. */
    var homeMap by mutableStateOf<String?>(null)
    /** Velthar, the city: where you stand and where the camera looks. You come in through the gate. */
    val cityCam = floatArrayOf(Float.NaN, 0f, 1f)
    var cityAt by mutableStateOf("gate")
    /** Walk out of your own town through its gate: you arrive at Velthar's gate, the camera with you. */
    fun enterCity() { cityAt = "gate"; cityCam[0] = Float.NaN }

    /** Put up a building in the own town. It costs coins, and from then on it is a place in the companions' day. */
    fun build(map: String, kind: String): Boolean {
        val bp = app.velthar.game.Build.blueprint(kind) ?: return false
        val p = profile
        val here = p.built.filter { it.map == map }
        if (p.coins < bp.cost || here.any { it.kind == kind } || here.size >= app.velthar.game.Build.layout(Life.base(map)).buildings.size) return false
        updateProfile { it.copy(coins = it.coins - bp.cost, built = it.built + Built(map, kind, System.currentTimeMillis())) }
        return true
    }

    // ---- the market hall (game/Market.kt)
    var hall by mutableStateOf<app.velthar.game.Market.Mine?>(null)
        private set
    var trading by mutableStateOf(false)
        private set
    /** Makes purse, bag and GIFs fit what the server says. First it is saved, only then are the letters thrown away there. */
    private suspend fun squareMarket() { val id = profile.id; val m = VeltharApi.stall(id); if (profile.id != id) return; hall = m; var news: app.velthar.game.Market.Squared? = null
        updateProfile { p -> app.velthar.game.Market.square(p, m, tr("ersteigert in der Markthalle · ", "won in the market hall · ") + dayLabel()).also { news = it }.p }
        val n = news ?: return; if (m.mail.isNotEmpty()) runCatching { VeltharApi.market(id, "POST", "/mail", buildJsonObject { put("ids", JsonArray(m.mail.map { JsonPrimitive(it.id) })) }) }
        val won = n.news.firstOrNull { it.what == "won" }; val sold = n.news.filter { it.what == "sold" }
        if (won != null) celebrate("🔨", tr("Zugeschlagen: ${won.name}", "Going, going, yours: ${won.name}"), Sfx.LEVEL_UP, big = true)
        else if (sold.isNotEmpty()) celebrate("🪙", tr("Verkauft: ${sold.joinToString { it.name }} · +${sold.sumOf { it.coins }} Münzen", "Sold: ${sold.joinToString { it.name }} · +${sold.sumOf { it.coins }} coins"), Sfx.COIN, big = true)
        else if (n.outbid > 0) celebrate("🔨", tr("Überboten. ${n.outbid} Münzen sind wieder da.", "Outbid. ${n.outbid} coins are back."), Sfx.COIN) }
    private fun trade(then: suspend () -> Unit = {}, what: suspend (String) -> Unit) { if (trading) return; trading = true; viewModelScope.launch { try { what(profile.id); then() } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; error = e.message } finally { runCatching { squareMarket() }; trading = false } } }
    fun openMarket() = trade { }
    fun bidOn(l: app.velthar.game.Market.Lot, amount: Int, then: suspend () -> Unit) { if (amount > profile.coins + (profile.market.held[l.id] ?: 0)) return; trade(then) { VeltharApi.market(it, "POST", "/${l.id}/bid", buildJsonObject { put("amount", JsonPrimitive(amount)) }); sfx(Sfx.COIN) } }
    fun sellItem(item: String, start: Int, then: suspend () -> Unit) { if (item !in profile.bag) return; trade(then) { VeltharApi.market(it, "POST", "", buildJsonObject { put("kind", JsonPrimitive("item")); put("name", JsonPrimitive(item)); put("start", JsonPrimitive(start)); put("seller", JsonPrimitive(data.settings.communityName.ifBlank { myName.callName() })) }) } }
    fun sellGif(nr: Long, start: Int, then: suspend () -> Unit) = trade(then) { VeltharApi.market(it, "POST", "", buildJsonObject { put("kind", JsonPrimitive("gif")); put("gif", JsonPrimitive(nr)); put("name", JsonPrimitive(app.velthar.stickers.Gifs.roll(nr).name)); put("start", JsonPrimitive(start)); put("seller", JsonPrimitive(data.settings.communityName.ifBlank { myName.callName() })) }) }
    fun takeBack(l: app.velthar.game.Market.Lot, then: suspend () -> Unit) = trade(then) { VeltharApi.market(it, "DELETE", "/${l.id}") }
    fun reportLot(l: app.velthar.game.Market.Lot) = trade { VeltharApi.market(it, "POST", "/${l.id}/report"); celebrate("🚩", tr("Danke, wir sehen es uns an", "Thanks, we'll take a look")) }
    /** A new GIF: the server hands out a number nobody ever had, and the picture follows from it. */
    fun newGif(done: (Long) -> Unit) { if (profile.coins < app.velthar.stickers.Gifs.PRICE) return; trade { val nr = VeltharApi.market(it, "POST", "/gif").getValue("nr").jsonPrimitive.long; updateProfile { p -> p.copy(coins = p.coins - app.velthar.stickers.Gifs.PRICE) }; done(nr); val g = app.velthar.stickers.Gifs.roll(nr); celebrate("✨", "${g.rare.label}: ${g.name}", if (g.rare >= app.velthar.stickers.Rare.EPIC) Sfx.LEVEL_UP else Sfx.ITEM, big = g.rare >= app.velthar.stickers.Rare.EPIC) } }

    // ---- the story hub (game/Hub.kt)
    var telling by mutableStateOf(false)
        private set
    /** What happened, in a few sentences: written by the helper, and the player may change every word before it goes anywhere. */
    fun tellForHub(id: String, done: (String) -> Unit) { val s = story(id) ?: return; if (telling) return; telling = true
        viewModelScope.launch { try { val t = app.velthar.game.Hub.clean(stripReasoning(router(Role.HELPER).complete(app.velthar.game.Hub.prompt(), listOf(ChatMessage("user", app.velthar.game.Endings.asked(s, emptyList()) + (s.ending?.let { "\nLETZTE SEITE: " + it.text } ?: ""))), "low", 600))); if (t.length >= 40) done(app.velthar.game.Hub.nameless(t, playerName?.callName())) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = e.message } finally { telling = false } } }
    fun shareTale(id: String, title: String, hook: String, summary: String, author: String, mature: Boolean, listed: Boolean, release: Boolean, done: () -> Unit) { val s = story(id) ?: return; if (busy != null) return; busy = tr("Wird geprüft …", "Checking …")
        viewModelScope.launch { try { val (sid, status) = VeltharApi.publishTale(title, s.genre, hook, summary, s.tags.filter { !it.contains(':') && it != GROUP_TAG }, author, mature, listed, release)
                updateSettings { it.copy(communityName = author) }; story(id)?.let { saveStory(it.copy(shared = SharedTale(sid, listed, release, status != "live"))) }
                celebrate("📚", if (status != "live") tr("Angekommen. Jemand vom Team schaut noch kurz drüber.", "It arrived. Somebody from the team takes a quick look.") else if (listed) tr("Deine Geschichte steht im Story-Hub", "Your story is in the story hub") else tr("Freigegeben. Danke!", "Released. Thank you!"), Sfx.MILESTONE, big = listed); done()
            } catch (e: Exception) { error = e.message } finally { busy = null } } }
    /** Both choices can be changed or taken back at any time; with neither left the story is deleted from the server. */
    fun consentTale(id: String, listed: Boolean, release: Boolean) { val t = story(id)?.shared ?: return
        viewModelScope.launch { try { if (!listed && !release) VeltharApi.taleGone(t.id) else VeltharApi.taleDo(t.id, "consent", buildJsonObject { put("listed", JsonPrimitive(listed)); put("release", JsonPrimitive(release)) }) } catch (e: VeltharApi.ApiException) { if (e.code != 404) { error = e.message; return@launch } else { story(id)?.let { saveStory(it.copy(shared = null)) }; return@launch } }
            story(id)?.let { saveStory(it.copy(shared = if (listed || release) t.copy(listed = listed, release = release) else null)) } } }
    fun playTale(t: VeltharApi.Tale): String { profile.stories.firstOrNull { it.templateId == app.velthar.game.Hub.FROM + t.id }?.let { return it.id }
        val s = app.velthar.game.Hub.story(t.id, t.title, t.genre, t.hook, t.tags, listOfNotNull(partner?.id)); createStory(s); storyAction(s.id, storyStart(s), charge = false); viewModelScope.launch { runCatching { VeltharApi.taleDo(t.id, "play") } }; return s.id }
    fun joinCult(id: Int) { updateProfile { app.velthar.game.Cults.join(it, id, System.currentTimeMillis()) }; sfx(Sfx.MILESTONE) }
    fun leaveCult() = updateProfile { app.velthar.game.Cults.leave(it) }
    /** The rite of the day; one step higher is worth a small feast. */
    fun cultRite() { val was = profile.cult?.rank ?: return; if (!app.velthar.game.Cults.may(profile, today())) return; updateProfile { app.velthar.game.Cults.rite(it, today()) }; val now = profile.cult?.rank ?: 0; val c = app.velthar.game.Cults.mine(profile)
        if (now > was && c != null) celebrate(c.sign, tr("Du bist jetzt: ", "You are now: ") + c.ranks.getOrElse(now) { "" }, Sfx.LEVEL_UP, big = true) else sfx(Sfx.PAGE) }
    fun cultStory(c: app.velthar.game.Cults.Cult, mates: List<String>): String { val s = app.velthar.game.Cults.story(c, profile.cult?.id == c.id).copy(companionIds = mates); createStory(s); storyAction(s.id, storyStart(s), charge = false); return s.id }
    fun setRegard(handle: String, name: String, v: Int) = updateProfile { p -> app.velthar.game.Regard.set(p, handle, v).let { it.copy(regardNames = if (v == 0) it.regardNames - handle.lowercase() else it.regardNames + (handle.lowercase() to name.take(40))) } }
    /** The player just made a move in a shared adventure: their companions will know they were out with others. */
    fun mpPlayed(room: Multiplayer.Room, told: String = "") {
        val st = data.settings
        val v = room.title + "|" + room.members.filter { it.handle != st.mpHandle }.joinToString { it.name } + "|" + (room.heroes[st.mpHandle]?.let { Multiplayer.heroOf(it).second }?.substringBefore(",").orEmpty()) + "|" + told.replace('|', ' ').take(400)
        if (st.mpLastAdventure != v || System.currentTimeMillis() - st.mpLastAt > 3_600_000L) updateSettings { it.copy(mpLastAdventure = v, mpLastAt = System.currentTimeMillis()) }
    }

    /** "What could I do?": three moves that fit the scene, to send or to change. */
    suspend fun mpIdeas(room: Multiplayer.Room, msgs: List<Multiplayer.Msg>): List<String> = Multiplayer.ideas(stripReasoning(router(Role.HELPER).complete(
        Multiplayer.ideaSystem(room, data.settings.mpHandle, Lang.en), Multiplayer.narratorHistory(room, msgs.takeLast(8)), "low", 200)))

    /** An adventure with friends as a story whose people can stay in touch, and what the player is called in it. */
    suspend fun mpMet(roomId: String): Pair<Story, String> { val page = Multiplayer.room(roomId, 0); val s = app.velthar.game.StoryBook.ofRoom(page.room, page.msgs); val me = page.room.nameOf(data.settings.mpHandle)
        if (s.messages.none { it.role == "assistant" }) return s to me
        val told = page.msgs.filter { it.role != "system" && !it.removed }.takeLast(60).joinToString("\n") { (if (it.role == "narrator") "Narrator" else page.room.nameOf(it.from)) + ": " + app.velthar.game.Checks.lineOf(it.text).first }
        return s.copy(state = GameState(npcs = Multiplayer.folk(stripReasoning(router(Role.HELPER).complete(Multiplayer.folkSystem(page.room, Lang.en), listOf(ChatMessage("user", told)), "low", 400)), page.room, page.msgs))) to me }

    /** "What happened while I was away?": a short recap of a shared adventure, written by the player's own AI. */
    suspend fun catchUp(roomId: String): String {
        val page = Multiplayer.room(roomId, 0)
        val story = page.msgs.filter { it.role != "system" && !it.removed }.takeLast(60)
            .joinToString("\n") { (if (it.role == "narrator") "Narrator" else page.room.nameOf(it.from)) + ": " + app.velthar.game.Checks.lineOf(it.text).first }
        if (story.isBlank()) return tr("Hier ist noch nichts passiert.", "Nothing has happened here yet.")
        return stripReasoning(router(Role.HELPER).complete(
            "Summarize this shared adventure for a player who was away, in 3–5 short sentences: where the group is, what each player's character did, " +
                "and what is happening right now. Write in ${if (Lang.en) "English" else "German"}, no headings.",
            listOf(ChatMessage("user", story)), "low", 400)).trim()
    }

    fun adoptCommunity(f: VeltharApi.Full, onDone: (String) -> Unit) {
        profile.characters.firstOrNull { it.fromCommunity == f.id }?.let { onDone(it.id); return }
        viewModelScope.launch {
            val portrait = if (f.hasPortrait) VeltharApi.portrait(f.id)?.let { bmp ->
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ImageGen.save(getApplication(), bmp, "community_${f.id}.jpg") }
            } else null
            val c = Character(name = f.name, tagline = f.tagline, emoji = f.emoji, traits = f.traits, categories = f.categories,
                outfit = f.outfit, look = f.look, portrait = portrait, portraitSource = if (portrait != null) "community" else null, fromCommunity = f.id)
            if (saveCharacter(c)) { sfx(Sfx.ITEM); onDone(c.id) }
        }
    }

    // ---------------------------------------------------------------- quality of life

    private val exportJson = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = false }

    /** The character as shareable text – sheet only, nothing private (chats, facts, memories, bag notes). */
    fun characterText(c: Character): String = "VELTHAR-FIGUR\n" + exportJson.encodeToString(Character.serializer(),
        Character(name = c.name, tagline = c.tagline, traits = c.traits, categories = c.categories - app.velthar.data.CLOSE_KEY, outfit = c.outfit, emoji = c.emoji, look = c.look, kind = c.kind, pet = c.petOf,
            portrait = c.portrait?.takeIf { Portraits.isPreset(it) }, portraitSource = c.portraitSource?.takeIf { it == "preset" }))

    fun copyCharacter(c: Character) {
        val cm = getApplication<Application>().getSystemService(android.content.ClipboardManager::class.java)
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Velthar", characterText(c)))
        celebrate("📋", tr("${c.name} kopiert – irgendwo einfügen oder teilen", "${c.name} copied – paste or share it anywhere"))
    }

    /** Text from [characterText] (or plain JSON) → a new companion. Returns its id. */
    fun importCharacter(text: String): String? = try {
        val body = text.substringAfter("VELTHAR-FIGUR").trim().let { it.substring(it.indexOf('{'), it.lastIndexOf('}') + 1) }
        val c = exportJson.decodeFromString(Character.serializer(), body)
        val fresh = Character(name = c.name, tagline = c.tagline, traits = c.traits, categories = c.categories, outfit = c.outfit, emoji = c.emoji,
            look = c.look, kind = c.kind, pet = c.pet, portrait = c.portrait?.takeIf { Portraits.isPreset(it) }, portraitSource = c.portraitSource)
        if (fresh.name.isBlank()) throw IllegalArgumentException()
        if (saveCharacter(fresh)) { celebrate("✨", tr("${fresh.name} ist da", "${fresh.name} has arrived"), Sfx.ITEM); fresh.id } else null
    } catch (_: Exception) { error = tr("Das sieht nicht nach einer kopierten Velthar-Figur aus.", "That doesn't look like a copied Velthar character."); null }

    /** Unsent text per chat: neither leaving a chat nor Android closing the app loses it. */
    val drafts: MutableMap<String, String> by lazy { store.loadDrafts().toMutableMap() }
    private var draftJob: kotlinx.coroutines.Job? = null
    fun draft(key: String, text: String) {
        if (text == drafts[key].orEmpty()) return
        if (text.isBlank()) drafts.remove(key) else drafts[key] = text
        val all = drafts.toMap(); draftJob?.cancel(); draftJob = viewModelScope.launch(Dispatchers.IO) { kotlinx.coroutines.delay(350); store.saveDrafts(all) }
    }
    /** What was meant for somebody who is gone. */
    private fun dropDrafts(ids: Set<String>) = drafts.keys.filter { k -> k.split(':').any { it in ids } }.forEach { draft(it, "") }

    /** Removes a message and everything after it (the heart changes of removed replies are undone). */
    fun deleteFrom(charId: String, index: Int) {
        val chat = chatFor(charId)
        if (index !in chat.messages.indices || isWaiting(charId)) return
        val removed = chat.messages.drop(index)
        val undo = removed.sumOf { it.affection }
        removed.mapNotNull { it.photo }.forEach(::forgetPhoto)
        saveChat(chat.copy(messages = chat.messages.take(index), ideas = emptyList(), summarizedCount = chat.summarizedCount.coerceAtMost(index)))
        if (removed.any { it.role == "assistant" }) unsent(charId)
        fun gone(have: List<app.velthar.data.Promise>, role: String) = removed.filter { it.role == role }.fold(have) { h, m -> app.velthar.game.Promises.unsaid(h, m.text) }   // a word goes with the message it was given in
        // What changed hands in these replies goes back to where it was, the last one first.
        val back = removed.asReversed(); val mine = back.any { it.meGained.isNotEmpty() || it.meLost.isNotEmpty() }; val theirs = back.any { it.gained.isNotEmpty() || it.lost.isNotEmpty() }
        updateProfile { p -> p.copy(inventory = if (mine) back.fold(p.bag) { b, m -> Items.undone(b, m.meGained, m.meLost) } else p.inventory, characters = p.characters.map { if (it.id == charId) it.copy(affection = (it.affection - undo).coerceIn(-100, 100), inventory = if (theirs) back.fold(it.items) { b, m -> Items.undone(b, m.gained, m.lost) } else it.inventory,
            milestones = it.milestones - removed.mapNotNull { m -> m.milestone }.toSet(), promises = gone(it.promises, "user"), limits = chat.messages.withIndex().filter { (i, m) -> i >= index && m.role == "user" }.fold(it.limits) { h, (i, m) -> app.velthar.game.Limits.unasked(h, m.text, chat.messages.getOrNull(i - 1)?.text.orEmpty()) }, dislikes = chat.messages.withIndex().filter { (i, m) -> i >= index && m.role == "assistant" }.fold(it.dislikes) { h, (i, m) -> app.velthar.game.Limits.unasked(h, m.text, chat.messages.getOrNull(i - 1)?.text.orEmpty()) }, vows = gone(it.vows, "assistant"), intents = removed.filter { m -> m.role == "assistant" }.fold(it.intents) { h, m -> app.velthar.game.Intents.unsaid(h, m.text) }, shared = app.velthar.game.Both.without(it.shared, removed)) else it }) }
    }

    /**
     * The player's last message never got an answer (error, cancel, app closed). "Antwort holen" asks again –
     * free, the message was already paid for – and the button disappears as soon as a reply is there, so it
     * can't be used as a free re-roll.
     */
    fun missingReply(charId: String): Boolean = chatFor(charId).messages.lastOrNull { it.role != "image" }?.role == "user" && !isWaiting(charId)
    fun fetchMissingReply(charId: String) {
        val c = character(charId) ?: return
        if (!missingReply(charId)) return
        val history = chatFor(charId).messages
        replyAsCompanion(c, history, history.last { it.role == "user" }.text)
    }

    /**
     * Eigenleben: how long the player took to answer. A quick reply continues the scene; after a longer pause the
     * character has lived on (Life's day plan) and answers from wherever they are now.
     */
    private fun lifePause(c: Character, history: List<ChatMessage>, carryOn: Boolean): Pair<app.velthar.game.Pause, Long> {
        val talk = history.filter { it.role != "image" }
        val (anchor, at) = if (!carryOn && talk.lastOrNull()?.role == "user") talk.dropLast(1).lastOrNull()?.time to talk.last().time
            else talk.lastOrNull()?.time to System.currentTimeMillis()
        // In the middle of a love scene nobody has been out in the meantime.
        if (!carryOn && app.velthar.game.Embers.scene(history, Grown.cast(profile, listOf(c), history), c)) return app.velthar.game.Pause("", emptyList(), emptyList(), null) to at
        return Life.pause(c, anchor, at, lifeMates) to at
    }

    /** Everyone who lives a day of their own (for meetings on the map). */
    val lifeMates: List<Character> get() = profile.characters.let { all -> all.filter { !it.isPlayer && !it.dead && !app.velthar.game.OwnPets.atHome(it, all) } }

    /**
     * Group chats that pop up on their own: two or more companions who are awake at the same place on their map right
     * now (not with you, not at home). They vanish again once the day plan splits them up.
     */
    fun gatherings(now: Long = System.currentTimeMillis()): List<Pair<app.velthar.game.Place, List<Character>>> {
        // Pets don't gossip at the market: a group needs two people.
        val free = lifeMates.filter { c -> c.kindOf != Kind.PET && !c.dmLocked && !Life.inScene(c, now) &&
            !Life.together(chatFor(c.id).messages.lastOrNull { it.role != "image" }?.time, now) }
        return free.map { it to Life.at(it, now) }
            .filter { (_, w) -> !w.asleep && "home" !in w.place.tags }
            .groupBy({ it.second.place }, { it.first })
            .filterValues { it.size >= 2 }.toList()
    }

    /** Joins a gathering: the open group scene for the same people if there is one from today, else a new one. */
    fun joinGathering(place: app.velthar.game.Place, people: List<Character>): String {
        val ids = people.map { it.id }.toSet()
        val names = people.joinToString(" & ") { it.name.callName() }
        profile.stories.firstOrNull { it.ending == null && it.tags.contains(GROUP_TAG) && it.companionIds.toSet() == ids && System.currentTimeMillis() - it.lastPlayed < 12 * 3_600_000L }
            ?.let { return it.id }
        val map = Life.mapOf(people.first())
        val s = Story(title = "${place.name} · $names", worldId = map.id.takeIf { id -> worlds.any { it.id == id } } ?: "frei", genre = tr("Alltag", "Slice of life"),
            companionIds = people.map { it.id }, tags = listOf(GROUP_TAG),
            hook = "GRUPPENCHAT, kein Abenteuer-Plot: $names sind gerade ${place.atPrompt} (${map.name}) und reden miteinander, als der Spieler dazukommt. " +
                "Zeig die Gruppendynamik: sie reden auch untereinander, necken, lästern, sind sich uneins, jeder nach eigenem Charakter und eigener Bindung zum Spieler. " +
                "Wer keine Lust mehr hat, geht; zerfällt die Runde, endet die Szene natürlich.")
        createStory(s)
        storyAction(s.id, tr("*Ich komme ${place.atPrompt} dazu und setze mich zu euch.*", "*I join you ${place.at} and sit down.*"), charge = false)
        return s.id
    }

    /** The rumour of a feast in your own town: an adventure with those who are celebrating there. One a day. */
    fun playHomeFeast(mapId: String, f: app.velthar.game.Feast): String {
        val map = Life.map(mapId); val at = Life.square(map); val tag = "fest:$mapId:${today()}"; val town = map.name.substringBefore(" –")
        profile.stories.firstOrNull { tag in it.tags }?.let { return it.id }
        val now = System.currentTimeMillis()
        val there = lifeMates.filter { c -> c.kindOf != Kind.PET && c.id != partner?.id && Life.mapOf(c).id == mapId && !Life.inScene(c, now) && Life.at(c, now).let { !it.asleep && it.place.id == at.id } }
        val s = Story(title = "${f.title} · $town", worldId = mapId.takeIf { id -> worlds.any { it.id == id } } ?: "frei", genre = tr("Abenteuer", "Adventure"), companionIds = (listOfNotNull(partner) + there).take(3).map { it.id }, tags = listOf(tag),
            state = GameState(location = "$town · ${at.name}"),
            hook = "${f.title.uppercase()} in $town, der Heimatstadt des Spielers: ${f.about} Ein Gerücht geht um: ${f.rumor}. Mach daraus ein kleines, abgeschlossenes Abenteuer mit Spuren, Hindernissen und einem Ende. Die Begleiter feiern mit, haben eigene Meinungen dazu und helfen oder stören nach ihrem Charakter.")
        createStory(s)
        storyAction(s.id, tr("*Ich bin ${at.at}. Heute ist hier ${f.title}: ${f.about} Ich gehe einem Gerücht nach: ${f.rumor}.*", "*I'm ${at.at}. It's the ${f.title} here today: ${f.about} I'm looking into a rumour: ${f.rumor}.*"), charge = false)
        return s.id
    }

    /**
     * What the reply said happened during the pause goes into the life log – for this character and for everyone
     * they met, so Brandt knows about the evening at the tavern when you talk to him next. Keyed by [at] (the
     * message it answers): "another answer" replaces the entry instead of adding a second one.
     */
    private fun recordLived(c: Character, pause: app.velthar.game.Pause, lived: String?, at: Long) {
        if (lived == null || pause.now == null) return
        val first = c.name.callName()
        val where = (pause.meetings.lastOrNull()?.place ?: pause.route.lastOrNull { !it.asleep && "home" !in it.place.tags }?.place ?: pause.now.place).label
        val metIds = pause.meetings.map { it.other.id }.toSet()
        fun add(log: List<LifeEntry>, e: LifeEntry) = (log.filterNot { it.time == e.time && it.by == e.by } + e).takeLast(30)
        updateProfile { p -> p.copy(characters = p.characters.map { ch ->
            when {
                ch.id == c.id -> ch.copy(lifeLog = add(ch.lifeLog, LifeEntry(at, where, lived, first, pause.meetings.map { it.other.name })))
                ch.id in metIds -> ch.copy(lifeLog = add(ch.lifeLog, LifeEntry(at, where, lived, first,
                    listOf(c.name) + pause.meetings.filter { it.other.id != ch.id }.map { it.other.name })))
                else -> ch
            }
        }) }
    }

    /** "Weiter": the character keeps going by themselves – tells more, acts, or changes the subject. */
    fun continueCompanion(charId: String) {
        val c = character(charId) ?: return
        if (isWaiting(charId) || chatFor(charId).messages.isEmpty() || !spendMessage()) return
        val near = app.velthar.game.Embers.scene(chatFor(charId).messages, Grown.cast(profile, listOf(c), chatFor(charId).messages), c)
        replyAsCompanion(c, chatFor(charId).messages, "", goesOn = near, nudge = ChatMessage("user", if (near) "(Der Spieler lässt dich machen: Führ genau diesen Augenblick von dir aus weiter, ohne neues Thema und ohne etwas für ihn zu entscheiden.)" else "(Mach von dir aus weiter: erzähl weiter, tu etwas oder bring ein neues Thema auf – ohne auf eine Antwort zu warten.)"))
    }

    /** Whole save as one file (API keys and the PIN stay out). Images are separate files and not included. */
    fun exportBackup(uri: android.net.Uri) = viewModelScope.launch {
        try {
            val safe = data.copy(settings = data.settings.copy(apiKey = "", pinHash = null, adultOk = false, adultCode = "", mpToken = "", mpHandle = "", mpName = "",
                providers = data.settings.providers.mapValues { it.value.copy(apiKey = "") }))
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(Json.encodeToString(AppData.serializer(), safe).toByteArray()) }
            }
            celebrate("💾", tr("Sicherung gespeichert", "Backup saved"))
        } catch (e: Exception) { error = tr("Sicherung fehlgeschlagen: ", "Backup failed: ") + e.message }
    }

    /** Restores profiles from a backup; this phone keeps its own keys, PIN and device id. */
    fun importBackup(uri: android.net.Uri) = viewModelScope.launch {
        try {
            val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            } ?: throw IllegalStateException()
            val b = Json { ignoreUnknownKeys = true }.decodeFromString(AppData.serializer(), text)
            if (b.profiles.isEmpty()) throw IllegalStateException()
            val keep = data.settings; dropAiWork()
            commit(b.copy(settings = b.settings.copy(apiKey = keep.apiKey, pinHash = keep.pinHash, deviceId = keep.deviceId, adultOk = keep.adultOk, adultCode = keep.adultCode,
                mpHandle = keep.mpHandle, mpName = keep.mpName, mpToken = keep.mpToken,
                providers = b.settings.providers.mapValues { (k, v) -> v.copy(apiKey = keep.providers[k]?.apiKey.orEmpty()) } + keep.providers.filterKeys { it !in b.settings.providers })))
            celebrate("📦", tr("Sicherung geladen: ${b.profiles.size} Spielstand/-stände", "Backup restored: ${b.profiles.size} save(s)"), Sfx.ITEM)
        } catch (_: Exception) { error = tr("Diese Datei ist keine Velthar-Sicherung.", "This file isn't a Velthar backup.") }
    }

    // ---------------------------------------------------------------- private chats
    fun chatFor(id: String) = profile.chats.firstOrNull { it.characterId == id } ?: PrivateChat(id)

    /** Writes a call into the chat, if you two said anything. Only calls whose words are still there are kept. */
    fun noteCall(id: String, began: Long, secs: Int) { val chat = chatFor(id); if (chat.messages.none { it.time >= began && it.role == "user" }) return; val oldest = chat.messages.first().time
        saveChat(chat.copy(calls = chat.calls.filter { it.at >= oldest && it.at != began } + app.velthar.data.CallNote(began, secs))) }

    private fun saveChat(chat: PrivateChat) = updateProfile { p ->
        p.copy(chats = p.chats.filterNot { it.characterId == chat.characterId } + chat)
    }

    /** Photos can be shown while our server, which has them described, is among the providers. */
    val canShowPhotos: Boolean get() = providerConfig("velthar").enabled && !Grown.on   // no photo leaves the phone in the middle of an explicit scene
    fun importShown(uri: android.net.Uri, onDone: (String) -> Unit) = viewModelScope.launch {
        try { onDone(kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Portraits.importShown(getApplication(), uri) }) }
        catch (e: Exception) { error = e.message }
    }
    fun forgetPhoto(name: String) { app.velthar.ai.ImageGen.file(getApplication(), name).delete() }

    /** Has a newly shown photo described, once. Without a look the talk goes on: then the picture was too dark to make anything out. */
    private suspend fun lookedAt(charId: String, history: List<ChatMessage>): List<ChatMessage> {
        val m = history.lastOrNull { it.role == "user" }?.takeIf { it.photo != null && it.seen == null && !it.adult } ?: return history
        val bill = if (keepsBook(charId)) { val mine = profile.id; receiptOn(m.photo!!) { f -> if (profile.id == mine) book(f) } } else null
        val seen = bill ?: try {
            VeltharApi.look(kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.velthar.ai.ImageGen.file(getApplication(), m.photo!!).readBytes() })
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) {
            if (paidPhoto == m.photo) { paidPhoto = null; giveBack(PHOTO_MESSAGES - 1) }   // once, not again for every other reply
            error = when ((e as? VeltharApi.ApiException)?.code) {
                422 -> tr("Dieses Foto wird hier nicht angesehen. Nimm lieber ein anderes.", "This photo won't be looked at here. Better pick another one.")
                429 -> tr("Für heute sind genug Fotos angesehen. Morgen geht es weiter.", "Enough photos looked at for today. More tomorrow.")
                else -> tr("Das Foto konnte gerade niemand ansehen. „Andere Antwort“ versucht es noch einmal.", "Nobody could look at the photo just now. \"Another reply\" tries again.")
            }
            return history
        }
        fun List<ChatMessage>.told() = map { if (it.photo == m.photo && it.time == m.time) it.copy(seen = seen) else it }
        saveChat(chatFor(charId).let { it.copy(messages = it.messages.told()) })
        return history.told()
    }

    /** False when it could not be sent; then the words and the photo stay where they are. */
    /** Ask somebody out: the chat goes on where you wanted to go; if the invitation can't be sent, they stay where they were. */
    /** A role play you wrote yourself: false when it has something childlike in it, that never gets in. */
    fun keepPlay(title: String, ask: String): Boolean { val t = title.trim().take(40).ifBlank { return false }; if (ask.isBlank() || Grown.youngWords("$t $ask")) return false; updateProfile { p -> p.copy(plays = (p.plays.filter { it.title != t } + OwnPlay(t, ask.trim().take(600))).takeLast(200)) }; return true }
    fun dropPlay(title: String) = updateProfile { p -> p.copy(plays = p.plays.filter { it.title != title }) }
    /** The next throw of a game that is on: the phone rolls, and the throw is the message. */
    fun rollDice(charId: String): Boolean { val c = character(charId) ?: return false; val d = app.velthar.game.Dice; val m = chatFor(charId).messages; val at = m.indexOfLast { app.velthar.game.Dates.of(it) != null }.coerceAtLeast(0)
        return sendToCompanion(charId, d.said(d.roll(kotlin.random.Random.Default, d.count(m.drop(at).filter { it.role == "user" }.map { it.text }), app.velthar.game.Embers.never(profile.filters, c), profile.filters.dice))) }
    /** What they have invited you to and you haven't answered yet. */
    fun offeredBy(charId: String): app.velthar.game.Dates.Plan? { val c = character(charId) ?: return null; val m = chatFor(charId).messages; return if (m.lastOrNull()?.quote == null) null else app.velthar.game.Dates.offered(Grown.cast(profile, listOf(c), m), m) }
    fun askOut(charId: String, plan: app.velthar.game.Dates.Plan, words: String): Boolean { val was = character(charId) ?: return false; meetHere(charId, plan.place)
        if (sendToCompanion(charId, words, quote = plan.title)) return true
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(scene = was.scene, sceneAt = was.sceneAt) else it }) }; return false }
    /** The stop word they settled on right here, or a plain stop while two of them are close. */
    /** The message with a light behind it when it was a stop or a "slower"; in a chat any closeness is enough for that, on the road it has to be a love scene (there one shouts at guards, too). */
    private fun lit(text: String, turns: List<ChatMessage>, hook: String = "", road: Boolean = false, secret: Boolean = false) = app.velthar.game.Embers.let { e -> if (isSafety(text)) null else app.velthar.game.Agreed.heard(text, turns, hook, secret || e.tender(turns, profile) != app.velthar.game.Embers.At.NONE || !road && e.at(e.sitting(turns), profile.filters.safeword) != app.velthar.game.Embers.At.NONE || app.velthar.game.Dates.playing(turns, profile.filters.safeword)) }
    fun sendToCompanion(charId: String, text: String, photo: String? = null, quote: String? = null, letter: String? = null): Boolean {
        val c = character(charId) ?: return false
        lit(letter ?: text, chatFor(charId).messages)?.let { return sendToCompanion(charId, it) }
        // A plain yes to what they invited to is the invitation accepted: with its place and its parts.
        if (quote == null && photo == null && letter == null && !isSafety(text) && app.velthar.game.Tryst.agrees(text)) offeredBy(charId)?.let { return askOut(charId, it, if (it.id.startsWith("own:")) (text.trim() + "\n" + it.ask).take(700) else text) }
        // The safeword counts in a letter too: then it is no letter any more.
        if (letter != null && isSafety(letter)) return sendToCompanion(charId, letter)
        if (!c.canDm || isWaiting(charId) || !(isSafety(text) || spendMessage(if (photo != null) PHOTO_MESSAGES else 1))) return false
        paidPhoto = photo?.takeIf { !isSafety(text) }
        // "Bring mir Italienisch bei": from this message on they do.
        app.velthar.game.Course.wish(text)?.takeIf { l -> c.kindOf != Kind.PET && profile.lesson?.let { it.charId == charId && app.velthar.game.Course.forTopic(it.topic) == l } != true }?.let { l ->
            updateProfile { it.copy(lesson = Lesson(charId, l.name, it.lesson?.tone ?: app.velthar.game.Lessons.FRIENDLY)) }
        }
        // Whoever you say it to: a sentence used in a conversation is a sentence remembered.
        profile.lesson?.let { usedInTalk(it.topic, text, chatFor(charId).messages.lastOrNull { m -> m.role == "assistant" }) }
        val chat = chatFor(charId)
        if (app.velthar.game.Pickup.isIt(text)) updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(nights = app.velthar.game.Nights.resumed(it.nights, chat.messages)) else it }) }
        val said = text.ifBlank { if (photo != null) tr("*Ich zeige dir ein Foto.*", "*I show you a photo.*") else text }
        val history = chat.messages + ChatMessage("user", said, photo = photo, quote = quote, paper = letter?.let { Written(app.velthar.game.Finds.Kind.LETTER.key, tr("An ${c.name.callName()}", "To ${c.name.callName()}"), it.trim().take(app.velthar.game.Finds.MOST), playerName?.callName().orEmpty()) })
        saveChat(chat.copy(messages = history, ideas = emptyList()))
        sfx(Sfx.SEND)
        if (keepsBook(charId) && photo == null && !isSafety(text)) noteDown(text)
        replyAsCompanion(c, history, letter?.let { "$said $it" } ?: said)
        return true
    }

    // ---------------------------------------------------------------- the life book (game/LifeBook.kt): the player's real life, only on this phone
    var lifeBookBusy by mutableStateOf(false); private set
    /** One line on what came of the last note. */
    var lifeBookSays by mutableStateOf<String?>(null); private set
    /** What the player doesn't want from [charId] (game/Limits.kt). */
    private fun noteLimit(charId: String, said: String, before: String = "") { val c = character(charId)?.takeIf { it.kindOf != Kind.PET } ?: return; val now = app.velthar.game.Limits.heard(c.limits, said, before); if (now == c.limits) return
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(limits = now) else it }) }
        if (now.any { it !in c.limits }) celebrate("✋", tr("${c.name.callName()} merkt sich das", "${c.name.callName()} will remember that")) else celebrate("👌", tr("Das gilt bei ${c.name.callName()} nicht mehr", "That no longer holds with ${c.name.callName()}")) }
    /** Among several: to whom it is said, by name, or else whoever spoke or acted last. */
    private fun limitTo(said: String, them: List<Character>, turns: List<ChatMessage>) { val l = them.filter { !it.isPlayer && !it.dead && it.kindOf != Kind.PET }; if (l.isEmpty() || said.startsWith("(") || isSafety(said)) return; val last = turns.lastOrNull { it.role == "assistant" }
        val who = l.firstOrNull { said.contains(it.name.callName(), true) } ?: last?.speaker?.let { s -> l.firstOrNull { it.name == s } } ?: l.maxByOrNull { last?.text?.lastIndexOf(it.name.callName()) ?: -1 } ?: return; noteLimit(who.id, said, last?.text.orEmpty()) }
    fun dropLimit(charId: String, l: String) = updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(limits = it.limits - l, dislikes = it.dislikes - l) else it }) }
    /** The player gives [charId] their word, or says that they kept it (game/Promises.kt). */
    private fun noteWord(charId: String, said: String) { noteLimit(charId, said, chatFor(charId).messages.lastOrNull { it.role == "assistant" }?.text.orEmpty()); val c = character(charId) ?: return; val was = c.promises; val now = app.velthar.game.Promises.heard(was, said); if (now == was) return
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(promises = now) else it }) }
        if (now.count { it.kept > 0 } > was.count { it.kept > 0 }) wordKept(charId, now.last { it.kept > 0 }) else celebrate("🤝", tr("${c.name.callName()} merkt sich dein Wort", "${c.name.callName()} remembers your word")) }
    fun keepWord(charId: String, w: app.velthar.data.Promise) { val now = System.currentTimeMillis(); updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(promises = it.promises.map { x -> if (x == w) x.copy(kept = now) else x }) else it }) }; wordKept(charId, w) }
    /** Nothing came of it: it is gone, and nobody says a word about it. */
    fun dropWord(charId: String, w: app.velthar.data.Promise) = updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(promises = it.promises - w) else it }) }
    private fun wordKept(charId: String, w: app.velthar.data.Promise) { val c = character(charId) ?: return
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(affection = (it.affection + 3).coerceAtMost(100), memories = it.memories + tr("Versprechen gehalten: »${w.what}«", "A promise kept: “${w.what}”")) else it }) }
        celebrate("🤝", tr("Wort gehalten. ${c.name.callName()} freut sich.", "You kept your word. ${c.name.callName()} is glad."), Sfx.CHOICE) }
    private fun keepsBook(charId: String) = profile.lifeBook?.let { it.listening && it.keeper == charId } == true
    private fun book(f: (app.velthar.data.LifeBook) -> app.velthar.data.LifeBook) = updateProfile { p -> p.lifeBook?.let { p.copy(lifeBook = f(it)) } ?: p }
    fun startLifeBook(charId: String) = updateProfile { p -> p.copy(lifeBook = (p.lifeBook ?: app.velthar.data.LifeBook()).copy(keeper = charId)) }
    fun lifeBookListens(on: Boolean) { lifeBookSays = null; book { it.copy(listening = on) } }
    fun deleteLifeBook() { lifeBookSays = null; updateProfile { it.copy(lifeBook = null) } }
    fun deleteLifeEntry(id: String) = book { b -> b.copy(entries = b.entries.filter { it.id != id }) }
    fun dropLifeDraft(id: String) = book { b -> b.copy(drafts = b.drafts.filter { it.id != id }) }
    /** Checked by the player: a draft moves into the book, an entry is corrected in its place. */
    fun saveLifeEntry(e: app.velthar.data.BookEntry) { book { b -> b.copy(drafts = b.drafts.filter { it.id != e.id }, entries = if (b.entries.any { it.id == e.id }) b.entries.map { if (it.id == e.id) e else it } else b.entries + e) }; sfx(Sfx.PAGE) }
    fun keepLifeDrafts() { lifeBookSays = null; book { b -> b.copy(entries = b.entries + b.drafts, drafts = emptyList()) }; sfx(Sfx.PAGE) }
    /** Runs [work] for the book of the save it was started in: whoever switches saves meanwhile gets nothing of it. */
    private fun forBook(work: suspend (done: ((app.velthar.data.LifeBook) -> app.velthar.data.LifeBook) -> Unit) -> Unit) {
        if (lifeBookBusy || profile.lifeBook == null) return
        lifeBookBusy = true; lifeBookSays = null; val mine = profile.id
        viewModelScope.launch { try { work { f -> if (profile.id == mine) book(f) } } finally { lifeBookBusy = false } }
    }
    /** [nothing]: there was nothing in it to enter, the words go back to whoever wrote them. */
    fun noteDown(text: String, nothing: () -> Unit = {}) = forBook { done ->
        val day = today(); val b = profile.lifeBook!!; val used = if (b.noteDay == day) b.notes else 0
        val found = (if (anyProviderReady && used < app.velthar.game.LifeBooks.NOTES_PER_DAY) try {
            done { it.copy(noteDay = day, notes = used + 1) }
            app.velthar.game.LifeBooks.read(stripReasoning(router(Role.HELPER, skipLocal = !localReady).complete(app.velthar.game.LifeBooks.reader(day), listOf(ChatMessage("user", text.take(1500))), "low", 900)), day)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null } else null) ?: app.velthar.game.LifeBooks.byHand(text, day)
        if (found.isNotEmpty()) done { it.copy(drafts = (it.drafts + found).takeLast(40)) }
        else nothing()
        if (found.isEmpty() && !keepsBook(b.keeper)) lifeBookSays = tr("Darin war nichts zum Eintragen. „Von Hand“ geht immer.", "Nothing to enter in there. \"By hand\" always works.")
    }
    fun readReceipt(photo: String) {
        if (lifeBookBusy || profile.lifeBook == null || !spendMessage(PHOTO_MESSAGES)) return forgetPhoto(photo)
        forBook { done -> val before = lookFailed; try { receiptOn(photo, done); if (lookFailed != before) giveBack(PHOTO_MESSAGES) } finally { forgetPhoto(photo) } }
    }
    private var lookFailed = 0
    private var paidPhoto: String? = null
    /** Reads a photo as a receipt into the drafts. Returns what the companion gets to know of the photo, or null when it has to be looked at as a photo. */
    private suspend fun receiptOn(photo: String, done: ((app.velthar.data.LifeBook) -> app.velthar.data.LifeBook) -> Unit): String? {
        val raw = try { VeltharApi.look(kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.velthar.ai.ImageGen.file(getApplication(), photo).readBytes() }, receipt = true) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { lookFailed++; lifeBookSays = if ((e as? VeltharApi.ApiException)?.code == 429) tr("Für heute sind genug Fotos angesehen.", "Enough photos looked at for today.") else tr("Den Bon konnte gerade niemand lesen. „Von Hand“ geht immer.", "Nobody could read the receipt just now. \"By hand\" always works."); return null }
        val e = app.velthar.game.LifeBooks.receipt(raw, today()) ?: run { lifeBookSays = tr("Auf dem Foto war kein lesbarer Bon.", "There was no readable receipt in the photo."); return raw.takeIf { it.length > 40 && '{' !in it } }
        done { it.copy(drafts = (it.drafts + e).takeLast(40)) }
        return tr("Ein Kassenbon von ${e.what}", "A receipt from ${e.what}") + e.items.take(6).takeIf { it.isNotEmpty() }?.let { l -> l.joinToString(prefix = ": ") { it.name } }.orEmpty() + "."
    }
    fun planTraining(t: app.velthar.data.Training) = book { it.copy(training = t.copy(since = if (t.since == 0L) today() else t.since)) }
    fun deleteTraining() = book { it.copy(training = null) }
    /** A page of the training diary: the plan learns from it, the life book gets its line, and the companion says something to it. */
    fun writeWorkout(w: app.velthar.data.Workout) {
        val b = profile.lifeBook ?: return; val t = b.training ?: return; if (t.log.any { it.day == w.day }) return
        val tasks = app.velthar.game.Trainings.session(t); val page = w.copy(note = w.note.trim().take(400), minutes = if (w.done) t.minutes else 0, reply = app.velthar.game.Trainings.plainly(w))
        book { it.copy(training = app.velthar.game.Trainings.write(t, page), entries = if (w.done) it.entries + app.velthar.data.BookEntry(kind = app.velthar.data.BookEntry.DO, day = w.day, what = tr("Training", "Training"), minutes = t.minutes, energy = if (w.hurts.isNotEmpty()) 0 else -w.effort) else it.entries) }
        sfx(if (w.done) Sfx.WARMER else Sfx.PAGE)
        // When something hurts or somebody is ill, the careful words of the app stand.
        val c = character(b.keeper) ?: return; if (w.hurts.isNotEmpty() || w.reason == "sick" || app.velthar.game.Trainings.touchy(page.note) || isSafety(page.note) || !anyProviderReady) return
        val mine = profile.id
        viewModelScope.launch {
            val said = try { app.velthar.game.Partner.parse(stripReasoning(router(Role.MAIN, skipLocal = !localReady).complete(app.velthar.game.Trainings.coach(c), listOf(ChatMessage("user", app.velthar.game.Trainings.told(page, tasks))), "low", 200)), c.name, 260) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
            if (said != null && profile.id == mine) book { x -> x.copy(training = x.training?.let { tr -> tr.copy(log = tr.log.map { if (it.day == w.day) it.copy(reply = said) else it }) }) }
        }
    }
    // ---- the kitchen in the life book (game/Kitchen.kt)
    fun inKitchen(f: (app.velthar.data.Kitchen) -> app.velthar.data.Kitchen) = book { it.copy(kitchen = f(it.kitchen ?: app.velthar.data.Kitchen())) }
    fun atHome(food: String, yes: Boolean) = inKitchen { k -> if (yes) k.copy(got = k.got + (food to today()), gone = k.gone - food) else k.copy(gone = k.gone + (food to today()), got = k.got - food) }
    fun want(what: String, food: String? = app.velthar.game.Food.named(what)?.id) { val w = what.trim().take(60); if (w.isNotEmpty()) inKitchen { k -> if (k.list.any { it.what.equals(w, true) && !it.done }) k else k.copy(list = (k.list + app.velthar.data.Want(w, food.orEmpty())).takeLast(80)) } }
    /** Ticked off the list: bought, so it is at home now. */
    fun bought(w: app.velthar.data.Want) { val on = !w.done; inKitchen { k -> k.copy(list = k.list.map { if (it == w) it.copy(done = on) else it }) }; if (w.food.isNotEmpty() && on) atHome(w.food, true) }
    fun clearBought() = inKitchen { k -> k.copy(list = k.list.filter { !it.done }) }
    fun cooked(d: app.velthar.data.Dish) { val day = today()
        if (profile.lifeBook?.kitchen?.cooked?.get(d.id) != day) book { b -> b.copy(entries = b.entries + app.velthar.data.BookEntry(kind = app.velthar.data.BookEntry.DO, day = day, what = tr("Gekocht: ", "Cooked: ") + d.name, minutes = d.minutes)) }
        inKitchen { k -> k.copy(cooked = (k.cooked + (d.id to day)).entries.sortedBy { it.value }.takeLast(40).associate { it.toPair() }) }; sfx(Sfx.WARMER) }
    /** The keeper thinks of a dish. What may not be eaten is sorted out by the app, not by the AI. */
    fun thinkOfDish() = forBook { done ->
        val b = profile.lifeBook!!; val k = b.kitchen ?: app.velthar.data.Kitchen(); val day = today(); val c = character(b.keeper); val used = if (k.askDay == day) k.asks else 0
        if (c == null || !anyProviderReady || used >= app.velthar.game.Kitchens.ASKS_PER_DAY) { lifeBookSays = tr("Heute fällt niemandem mehr etwas ein. Die Gerichte oben gehen immer.", "Nobody has another idea today. The dishes above always work."); return@forBook }
        done { it.copy(kitchen = (it.kitchen ?: k).copy(askDay = day, asks = used + 1)) }
        var d: app.velthar.data.Dish? = null
        for (again in 0..1) { d = try { app.velthar.game.Kitchens.dish(stripReasoning(router(Role.MAIN, skipLocal = !localReady).complete(app.velthar.game.Kitchens.cook(c), listOf(ChatMessage("user", app.velthar.game.Kitchens.asked(b, day))), "low", 700)), k) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }; if (d != null) break }
        // The rules may have changed while the AI was thinking.
        val dish = d; if (dish != null && app.velthar.game.Kitchens.fits(dish, profile.lifeBook?.kitchen ?: k)) { done { x -> (x.kitchen ?: k).let { now -> x.copy(kitchen = now.copy(own = (listOf(dish) + now.own).take(12))) } }; freshDish = dish.id; sfx(Sfx.PAGE) }
        else lifeBookSays = tr("Daraus wurde nichts Essbares. Versuch es gleich noch einmal.", "Nothing edible came of it. Try again in a moment.")
    }
    var freshDish by mutableStateOf<String?>(null)

    // ---- goals in the life book (game/Goals.kt)
    fun setGoal(what: String) = forBook { done ->
        val w = what.trim().replace(Regex("\\s+"), " ").take(160); val b = profile.lifeBook!!; if (w.length < 3) return@forBook
        val own = app.velthar.game.Goals.answer(w); if (own != null || isSafety(w)) { lifeBookSays = own ?: tr("Pass auf dich auf. Das hier wird kein Ziel zum Abhaken.", "Take care of yourself. This won't become a goal to tick off."); return@forBook }
        if (b.goals.count { !app.velthar.game.Goals.reached(it) } >= app.velthar.game.Goals.MOST) { lifeBookSays = tr("Sechs Ziele auf einmal reichen. Schließ erst eins ab.", "Six goals at once are enough. Finish one first."); return@forBook }
        val c = character(b.keeper)
        val plan = if (c == null || !anyProviderReady) null else try { app.velthar.game.Goals.read(stripReasoning(router(Role.MAIN, skipLocal = !localReady).complete(app.velthar.game.Goals.planner(c), listOf(ChatMessage("user", tr("ZIEL: ", "GOAL: ") + w)), "low", 500))) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
        done { it.copy(goals = it.goals + app.velthar.data.Goal(what = w, say = plan?.first.orEmpty(), steps = (plan?.second ?: app.velthar.game.Goals.plain()).map { s -> app.velthar.data.GoalStep(s) }, since = today())) }; sfx(Sfx.PAGE)
    }
    private fun inGoal(id: String, f: (app.velthar.data.Goal) -> app.velthar.data.Goal) = book { b -> b.copy(goals = b.goals.map { if (it.id == id) f(it) else it }) }
    fun tickStep(id: String, i: Int) {
        val g = profile.lifeBook?.goals?.firstOrNull { it.id == id } ?: return; val was = app.velthar.game.Goals.reached(g); val on = g.steps.getOrNull(i)?.done == 0L
        inGoal(id) { x -> x.copy(steps = x.steps.mapIndexed { n, s -> if (n == i) s.copy(done = if (on) today() else 0) else s }) }
        val now = profile.lifeBook?.goals?.firstOrNull { it.id == id } ?: return
        if (!was && app.velthar.game.Goals.reached(now)) { celebrate("🏁", tr("Geschafft: ${now.what}", "Done: ${now.what}"), Sfx.COIN, big = true); keepMemory("goal:$id", "🏁", now.what.take(40), app.velthar.stickers.Mood.PARTY) } else if (on) sfx(Sfx.WARMER)
    }
    fun writeStep(id: String, i: Int, text: String) { val t = text.trim().take(160); inGoal(id) { g -> g.copy(steps = if (t.isEmpty()) g.steps.filterIndexed { n, _ -> n != i } else if (i in g.steps.indices) g.steps.mapIndexed { n, s -> if (n == i) s.copy(text = t) else s } else if (g.steps.size < app.velthar.game.Goals.STEPS) g.steps + app.velthar.data.GoalStep(t) else g.steps) } }
    fun deleteGoal(id: String) = book { b -> b.copy(goals = b.goals.filter { it.id != id }) }

    fun writeLifeChapter(month: java.time.YearMonth) = forBook { done ->
        val m = app.velthar.game.LifeBooks.month(profile.lifeBook!!, month); val c = character(profile.lifeBook!!.keeper); val facts = app.velthar.game.LifeBooks.facts(m); var text: String? = null
        // Made-up numbers have no place in a household book: one more try, then the plain page.
        if (c != null && anyProviderReady) for (again in 0..1) {
            val t = try { app.velthar.game.LifeBooks.chapter(stripReasoning(router(Role.MAIN, skipLocal = !localReady, story = true).complete(app.velthar.game.LifeBooks.teller(c), listOf(ChatMessage("user", facts)), "low", 700))) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null } ?: continue
            if (app.velthar.game.LifeBooks.invented(t, facts).isEmpty()) { text = t; break }
        }
        done { it.copy(chapters = it.chapters + (month.toString() to (text ?: app.velthar.game.LifeBooks.plain(m)))) }; sfx(Sfx.PAGE)
    }

    /**
     * "Another answer": the last reply steps back (it can be leafed to again, game/Takes.kt), its heart change is undone, and the character answers the
     * same message again. Only for replies that didn't move items, milestones or facts (those stay real).
     */
    fun canReroll(charId: String): Boolean {
        val last = chatFor(charId).messages.lastOrNull() ?: return false
        return last.role == "assistant" && last.quote == null && last.gained.isEmpty() && last.lost.isEmpty() && last.meGained.isEmpty() &&
            last.meLost.isEmpty() && last.milestone == null && chatFor(charId).messages.any { it.role == "user" }
    }
    fun rerollCompanion(charId: String) {
        val c = character(charId) ?: return
        if (isWaiting(charId) || !canReroll(charId) || !spendMessage()) return
        val chat = chatFor(charId)
        val last = chat.messages.last()
        val history = chat.messages.dropLast(1)
        saveChat(chat.copy(messages = history, ideas = emptyList()))
        val undone = c.copy(affection = (c.affection - last.affection).coerceIn(-100, 100), vows = app.velthar.game.Promises.unsaid(c.vows, last.text), dislikes = app.velthar.game.Limits.unasked(c.dislikes, last.text, chat.messages.getOrNull(chat.messages.size - 2)?.text.orEmpty()), intents = app.velthar.game.Intents.unsaid(c.intents, last.text), tryst = trystWas[charId] ?: c.tryst)   // what was never said was never promised
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) undone else it }) }
        if (charId !in steering) steered[charId]?.let { steering[charId] = it }
        held[charId] = app.velthar.game.Takes.Held(history.lastOrNull(), last, c); stopSpeaking()
        replyAsCompanion(undone, history, history.lastOrNull { it.role == "user" }?.text.orEmpty())
    }

    private val held = mutableMapOf<String, app.velthar.game.Takes.Held>()
    private fun heldFor(charId: String) = held[charId]?.takeIf { it.fits(chatFor(charId).messages.lastOrNull()) }
    /** No new version came: the one before stands there again, and nothing was paid. */
    private fun putBack(charId: String) { val h = heldFor(charId); held.remove(charId); if (h == null) return; val chat = chatFor(charId)
        saveChat(chat.copy(messages = chat.messages + h.old)); giveBack(1)
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(affection = h.who.affection, vows = h.who.vows, intents = h.who.intents, tryst = h.who.tryst) else it }) } }
    /** Leaf to version [i] of the last answer. Free. */
    fun showTake(charId: String, i: Int) { val chat = chatFor(charId); val was = chat.messages.lastOrNull() ?: return; if (isWaiting(charId) || !canReroll(charId) || i == was.take || i !in was.takes.indices) return
        val now = app.velthar.game.Takes.shown(was, i); stopSpeaking(); saveChat(chat.copy(messages = chat.messages.dropLast(1) + now, ideas = emptyList())); sfx(Sfx.PAGE)
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(affection = (it.affection - was.affection + now.affection).coerceIn(-100, 100), vows = app.velthar.game.Promises.vowed(app.velthar.game.Promises.unsaid(it.vows, was.text), now.text),
            intents = app.velthar.game.Intents.unsaid(it.intents, was.text).let { l -> if (app.velthar.game.Intents.read(now.text) == null) l else app.velthar.game.Intents.after(l, now.text, told = false) }) else it }) } }

    // ---------------------------------------------------------------- songs (musicians compose, the app plays them in 8-bit)
    private val ASKS_SONG = Regex("\\b(lied|song|sing|spiel (mir|uns|was|etwas)|play (me|us|something)|melodie|ballade|komponier|compose)", RegexOption.IGNORE_CASE)

    /** The song in a musician's reply – or, when the player asked for one and the model forgot the tag, one made from the mood. */
    private fun songFrom(c: Character, parsed: app.velthar.ai.Parsed, userText: String): app.velthar.data.Song? {
        if (!app.velthar.ai.Chiptune.canCompose(c)) return null
        val raw = parsed.song ?: if (ASKS_SONG.containsMatchIn(userText)) app.velthar.data.Song(
            title = tr("Lied für ${playerName ?: "dich"}", "Song for ${playerName ?: "you"}"),
            mood = app.velthar.ai.MusicSynth.moodOf(userText + " " + parsed.text).name, situation = userText.take(160)) else return null
        return app.velthar.ai.Chiptune.normalize(raw.copy(by = c.id, byName = c.name, situation = raw.situation.ifBlank { userText.take(160) }))
    }

    /** A story scene's song: the musician among the companions, or one made from the scene when the player asked for it. */
    private fun storySong(comps: List<Character>, parsed: app.velthar.ai.Parsed, action: String): app.velthar.data.Song? {
        val musicians = comps.filter { !it.dead && app.velthar.ai.Chiptune.canCompose(it) }
        if (musicians.isEmpty()) return null
        val raw = parsed.song ?: if (ASKS_SONG.containsMatchIn(action)) app.velthar.data.Song(
            title = tr("Lied für ${playerName ?: "dich"}", "Song for ${playerName ?: "you"}"),
            mood = app.velthar.ai.MusicSynth.moodOf(action + " " + parsed.text).name, situation = action.take(160)) else return null
        // The narrator names who plays it ("by" in the tag); otherwise the first musician in the party does.
        val who = musicians.firstOrNull { it.name.equals(raw.byName, true) || it.name.callName().equals(raw.byName, true) } ?: musicians.first()
        return app.velthar.ai.Chiptune.normalize(raw.copy(by = who.id, byName = who.name, situation = raw.situation.ifBlank { action.take(160) }))
    }

    fun songsBy(charId: String) = profile.songs.filter { it.by == charId }
    fun song(id: String?) = id?.let { i -> profile.songs.firstOrNull { it.id == i } }
    fun deleteSong(id: String) {
        if (app.velthar.ai.SongPlayer.playing == id) app.velthar.ai.SongPlayer.stop()
        updateProfile { p -> p.copy(songs = p.songs.filter { it.id != id }) }
    }
    /** "Spiel mir ein neues Lied" from the menu: an ordinary message, so it fits the conversation. */
    fun requestSong(charId: String) = sendToCompanion(charId, tr("*setzt sich zu dir* Spielst du mir ein neues Lied? Eins über das, was uns gerade beschäftigt.",
        "*sits down next to you* Will you play me a new song? One about what's on our minds right now."))

    /**
     * Long-term memory for a turn: what fits the player's message from the part of the chat that is no longer sent
     * (plus memories and the life log). Searched on the phone, see [app.velthar.ai.Recall].
     */
    private suspend fun recallNote(history: List<ChatMessage>, summarized: Int, query: String, speaker: String,
                                   extra: List<app.velthar.ai.Recall.Doc> = emptyList(), header: String = "FRÜHER ZWISCHEN EUCH"): String =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                val start = ContextWindow.windowStart(history.size, summarized, historyWindow)
                val docs = app.velthar.ai.Recall.turns(history, start) { if (it.role == "user") "Spieler" else it.speaker ?: speaker } + extra
                // Meaning search only goes through our server if the player hasn't switched it off.
                val also = if (providerConfig("velthar").enabled) app.velthar.ai.Embeddings.similar(query, docs) else emptyList()
                app.velthar.ai.Recall.note(query, docs, header = header, also = also)
            }.getOrDefault("")
        }

    private fun companionMemories(c: Character): List<app.velthar.ai.Recall.Doc> {
        val first = c.name.callName()
        return c.memories.dropLast(8).map { app.velthar.ai.Recall.Doc("$first erinnert sich: $it", 0L) } +   // the last 8 are in the sheet already
            (c.playerFacts - app.velthar.ai.Facts.shown(c.playerFacts).toSet()).map { app.velthar.ai.Recall.Doc("$first weiß über den Spieler: $it", 0L) } +   // no longer in the sheet, but not forgotten
            c.lifeLog.map { app.velthar.ai.Recall.Doc("$first (${it.place}): ${it.text}", it.time) }
    }

    private fun replyAsCompanion(c: Character, before: List<ChatMessage>, userText: String, nudge: ChatMessage? = null, /** Carried on in the middle of a love scene: what holds for the scene holds here, too. */ goesOn: Boolean = false) {
        val charId = c.id
        val chat = chatFor(charId)
        val egg = EasterEggs.forChat(c, userText, profile.unlocks); val mine = held[charId]
        aiLaunch(tr("${c.name.callName()} schreibt …", "${c.name.callName()} is typing …"), typing = charId) {
            try {
                val history = lookedAt(charId, before); val instead = if (nudge == null) heldFor(charId)?.old else null
                val playing = app.velthar.game.Dates.playing(history, profile.filters.safeword); val sys = Prompts.companionSystem(c, Grown.cast(profile, listOf(c), history), playerCharacter, playing)
                val (pause, pauseAt) = lifePause(c, history, nudge != null)
                val taught = profile.lesson?.takeIf { it.charId == charId }?.let { app.velthar.game.Course.forTopic(it.topic) }
                // In a language lesson the textbooks speak, not the novels.
                val lib = if (data.settings.useLibrary && taught != null) courseTheme(taught)?.let { app.velthar.ai.Library.lessonNote(taught, it) }.orEmpty()
                    else if (data.settings.useLibrary && nudge == null) app.velthar.ai.Library.note(userText, history.lastOrNull { it.role == "assistant" }?.text.orEmpty()) else ""
                val planned = taught?.let { nextDrill(it, history) }
                val check = taught?.takeIf { nudge == null }?.let { proofread(it, userText) }
                val recall = if (nudge == null) recallNote(history, chat.summarizedCount, userText, c.name.callName(), companionMemories(c)) else ""
                val drama = if (nudge == null) app.velthar.game.Bonds.drama(c, userText, recentPlayerMessages()) else ""
                // A talk among companions the player listened in on: who said what, so nobody mistakes the player for one of them.
                val overheard = app.velthar.ai.Overheard.note(c, history, profile.talks, lifeMates, Prompts.nameOf(profile, playerCharacter))
                val names = lifeMates.map { it.name }
                // Their real calendar: never in an emergency, and not while a lesson has its own thread.
                val ahead = c.kindOf != Kind.PET && Prompts.safetyNote(userText, profile.filters.safeword).isEmpty(); val due = if (nudge == null && ahead && taught == null) app.velthar.game.Plans.note(character(charId)?.plans.orEmpty(), today(), userText) else ""
                // A word given: noted before the reply, so they can take it up at once.
                if (nudge == null && ahead && taught == null) noteWord(charId, userText); val word = app.velthar.game.Promises.note(character(charId)?.promises.orEmpty(), c.name.callName())
                val vow = if (nudge == null && ahead && taught == null) app.velthar.game.Promises.vowNote(character(charId)?.vows.orEmpty(), c.name.callName()) else ""
                // What they meant to do: told once, but never into a love scene, a worry or a fight.
                val intents = character(charId)?.intents.orEmpty(); val intent = if (nudge != null || !ahead || taught != null || vow.isNotEmpty() || app.velthar.game.Backbone.low(userText) || app.velthar.game.Embers.at(app.velthar.game.Embers.sitting(history), profile.filters.safeword) != app.velthar.game.Embers.At.NONE) "" else app.velthar.game.Intents.note(intents, c.name.callName())
                val spell = profile.practice?.takeIf { it.charId == charId }?.let { app.velthar.game.Spells.of(it.spell) }; val got = spell?.takeIf { nudge == null && app.velthar.game.Spells.says(userText, it) }
                // Every turn: what is really in both bags right now (weak models forget the system prompt's lists),
                // plus a note when the message claims things that aren't there.
                var offers = false   // they propose "truth or kiss"
                var shuts = false   // or "eyes shut"
                var rolls = false   // or two dice
                var asks = false   // or a dance
                var crowns = false   // or an hour of orders
                var bill: app.velthar.game.Owe.Note? = null   // or what the player once put in writing
                var dared = false   // they ask for "whoever kisses first loses" in this answer
                val dyn = ContextWindow.dynamic(chat.summary, "Zuneigung von ${c.name} zum Spieler: ${c.affection} (-100..100)" +
                    (if (playing) app.velthar.game.Dates.PROPS else " | JETZT IM BESITZ – ${c.name}: ${c.items.ifEmpty { listOf("nichts") }.joinToString()}; Spieler: ${profile.bag.ifEmpty { listOf("nichts") }.joinToString()}" +
                    Claims.hint(userText, profile.bag, c.items, c.name)) + Prompts.recentOpenings(history) +
                    (if (isSafety(userText) || taught != null) "" else app.velthar.game.Takes.note(instead, c.name.callName(), app.velthar.game.Embers.at(app.velthar.game.Embers.sitting(history), profile.filters.safeword) != app.velthar.game.Embers.At.NONE, charId in steering)) + Grown.bar(history) + (if (isSafety(userText) || taught != null) "" else app.velthar.game.PetMind.note(c, profile, history)) + (if (taught != null || isSafety(userText)) "" else app.velthar.game.Shame.note(character(charId) ?: c, profile) + (if (nudge != null || app.velthar.game.Embers.at(app.velthar.game.Embers.sitting(history), profile.filters.safeword) != app.velthar.game.Embers.At.NONE) "" else app.velthar.game.Rounds.note(character(charId) ?: c, profile) + app.velthar.game.Closet.note(character(charId) ?: c) + app.velthar.game.Cults.note(character(charId) ?: c, profile, userText, history.count { it.role == "assistant" }, history.lastOrNull { it.role == "assistant" }?.text.orEmpty()))) + Prompts.chatReminder(c.name, playerName, profile.prefs) + (if (nudge == null && !isSafety(userText) && taught == null) app.velthar.game.Tales.note(userText, before, profile, listOf(c)) else "") + (if (nudge == null) Prompts.factHint(userText) + (if (taught == null) app.velthar.game.Finds.chatNote(character(charId) ?: c, userText, before) + app.velthar.game.Finds.letterNote(before.lastOrNull { it.role != "image" }, c.name.callName()) + app.velthar.game.Embers.letter(before.lastOrNull { it.role != "image" }, Grown.cast(profile, listOf(c), history), character(charId) ?: c) else "") else "") + Prompts.selfReminder(character(charId) ?: c) + (if (nudge == null) lentNote(charId, userText, before) else "") + (spell?.let { app.velthar.game.Spells.teachNote(c, it, userText) } ?: if (nudge == null) app.velthar.game.Spells.chatNote(userText, profile) else "") + (if (keepsBook(charId) && nudge == null) app.velthar.game.LifeBooks.keeperNote(c.name.callName()) + app.velthar.game.Goals.note(profile.lifeBook?.goals.orEmpty()) else "") + Prompts.safetyNote(userText, profile.filters.safeword) + app.velthar.game.Limits.note(character(charId) ?: c) + Prompts.advanceNote(userText, c.name, (character(charId) ?: c).affection) + Prompts.learningHint(history, c.playerFacts) + Prompts.speechNote(userText, c.name.callName()) + (profile.lesson?.takeIf { it.charId == charId }?.let { app.velthar.game.Lessons.note(it, profile.vocab, c.name.callName(), profile.filters) } ?: "") + pause.note + due + Life.recent(c) + app.velthar.game.Build.freshNote(profile.built, Life.mapOf(c).id) + (if (ahead && taught == null) app.velthar.game.Fireside.remembered(c, profile) + (if (nudge == null) word + vow + intent + (character(charId) ?: c).let { me -> app.velthar.game.Tryst.note(if (app.velthar.game.Tryst.may(profile, me)) app.velthar.game.Tryst.heard(me.tryst, userText, today(), hourNow(), offerOf(before)) else null, me.tryst, Grown.cast(profile, listOf(me), history), me, today(), hourNow(), history.count { it.role == "assistant" }, userText, app.velthar.game.Embers.sore(before, me.name), history) } + app.velthar.game.AskAll.note(c, profile) + app.velthar.game.Nights.recall(character(charId) ?: c, userText, Grown.cast(profile, listOf(c), history), turns = history) + (if (nudge != null || isSafety(userText)) "" else app.velthar.game.Daydreams.note(character(charId) ?: c, Grown.cast(profile, listOf(c), history), history)) + (if (nudge != null || isSafety(userText)) "" else app.velthar.game.Dreams.lately(Grown.cast(profile, listOf(c), history), character(charId) ?: c)?.let { s -> app.velthar.game.Dreams.morning(s, history)?.let { app.velthar.game.Dreams.after(s, c, it) } }.orEmpty()) + (if (Grown.barred(history)) "" else app.velthar.game.Dates.note(history, c.name.callName(), profile.filters.safeword, profile.filters, character(charId) ?: c)) + (if (taught == null) app.velthar.game.Both.note(character(charId) ?: c, history.lastOrNull { it.role != "image" }) else "") else "") else "") + recall + drama + overheard + lib + (profile.lesson?.takeIf { it.charId == charId }?.let { courseNote(it.topic, planned, userText, check) } ?: "") + app.velthar.game.Reacts.note(history) + (if (onCall == charId) Prompts.callNote(c.name.callName(), app.velthar.ui.callPlace(c).at, hello?.takeIf { (at, _) -> history.none { it.role == "assistant" && it.time >= at } }?.second) + (if (nudge != null || isSafety(userText)) "" else app.velthar.game.OverCall.note(history, app.velthar.game.Grown.cast(profile, listOf(c), history), character(charId) ?: c, hello?.first ?: 0L, app.velthar.ui.callPlace(c).home)) else if (nudge != null || isSafety(userText)) "" else app.velthar.game.OverCall.arrived(userText, app.velthar.game.Grown.cast(profile, listOf(c), history), character(charId) ?: c)) + (egg?.let { " | GEHEIMER MOMENT (Easter Egg, spiel es voll aus, ohne es so zu nennen): ${it.prompt}" } ?: "") +
                    // Lessons, letters, calls and everything serious have their own measure.
                    (if ((nudge == null || goesOn) && egg == null && taught == null && spell == null && onCall != charId && c.kindOf != Kind.PET && c.kindOf != Kind.CREATURE && !app.velthar.game.Finds.wants(userText) && before.lastOrNull { it.role != "image" }?.paper == null && Prompts.safetyNote(userText, profile.filters.safeword).isEmpty()) app.velthar.game.Amends.note(history, c) + app.velthar.game.Amends.theirs(history, c) + app.velthar.game.Embers.habit(app.velthar.game.Embers.steered(app.velthar.game.Embers.staying(app.velthar.game.Embers.note(history, app.velthar.game.Grown.cast(profile, listOf(c), history), character(charId) ?: c, again = instead?.let { app.velthar.game.Takes.all(it).size } ?: 0), pinned[charId], steering[charId], c.name.callName()), steering[charId], c.name.callName()), steering[charId], pinned[charId], app.velthar.game.Grown.cast(profile, listOf(c), history), character(charId) ?: c, history).ifEmpty { if (goesOn) "" else (if (playing || nudge != null) "" else app.velthar.game.Backbone.note(character(charId) ?: c, history).ifEmpty { app.velthar.game.Grown.cast(profile, listOf(c), history).let { q -> val me = character(charId) ?: c; app.velthar.game.Nights.echo(me, history, q).ifEmpty { app.velthar.game.Nights.spark(me, history, q) } } }) + app.velthar.game.Rhythm.note(history, userText) + app.velthar.game.Embers.later(app.velthar.game.Grown.cast(profile, listOf(c)), character(charId) ?: c, history.count { it.role == "assistant" }) } else "")
                    // Last, so that it is not told the other way round: what counts in this one moment.
                    + (if (ahead && nudge == null && taught == null && !isSafety(userText)) (character(charId) ?: c).let { me -> val f = Grown.cast(profile, listOf(me), history)
                        app.velthar.game.Agreed.noNote(history, f, me).ifEmpty { app.velthar.game.Reign.note(history, f, me) }.ifEmpty { app.velthar.game.Owe.note(history, f, me) }.ifEmpty { app.velthar.game.Waltz.note(history, f, me) }.ifEmpty { app.velthar.game.Tumble.note(history, f, me) }.ifEmpty { app.velthar.game.Blind.note(history, f, me) }.ifEmpty { app.velthar.game.Trace.note(history, f, me) }.ifEmpty { app.velthar.game.Candor.note(history, f, me) }.ifEmpty { app.velthar.game.Hold.note(history, f, me) }.ifEmpty { app.velthar.game.Spot.note(history, f, me) }.ifEmpty { app.velthar.game.Spot.huntNote(history, f, me) }.ifEmpty { app.velthar.game.Hush.alone(history, profile, me) }.ifEmpty { app.velthar.game.Knows.note(history, f, me, today(), hourNow()) }.ifEmpty { if (!playing && charId !in steering) bill = app.velthar.game.Owe.collects(history, f, me, System.currentTimeMillis()); bill?.let { app.velthar.game.Owe.collectNote(me, it) } ?: if (!playing && charId !in steering && app.velthar.game.Hold.dares(history, f, me, today())) { dared = true; app.velthar.game.Hold.dareNote(me) } else if (playing || charId in steering) "" else if (app.velthar.game.Candor.offers(history, f, me, today())) { offers = true; app.velthar.game.Candor.offerNote(me) } else if (app.velthar.game.Blind.offers(history, f, me, today())) { shuts = true; app.velthar.game.Blind.offerNote(me) } else if (app.velthar.game.Tumble.offers(history, f, me, today())) { rolls = true; app.velthar.game.Tumble.offerNote(me) } else if (app.velthar.game.Waltz.offers(history, f, me, today())) { asks = true; app.velthar.game.Waltz.offerNote(me) } else if (app.velthar.game.Reign.offers(history, f, me, today())) { crowns = true; app.velthar.game.Reign.offerNote(me) } else app.velthar.game.Candor.recall(history, f, me, today()) } } else ""))
                // While a companion teaches, *stars* must not swallow what is said: neither in the reply nor in the chat the model copies itself from.
                val teaches = profile.lesson?.takeIf { it.charId == charId } != null || Prompts.learningHint(history, c.playerFacts).isNotEmpty()
                fun said(t: String) = if (teaches) app.velthar.game.Course.unstar(t, taught?.code, taught?.let { courseBook(it.code) }) else t
                val window = Prompts.plainStops(app.velthar.game.Pickup.joined(ContextWindow.window(history, chat.summarizedCount, historyWindow)).filter { it.role != "image" }.map { it.told() }, profile.filters.safeword)
                    .map { if (it.role == "assistant") it.copy(text = said(it.text)) else app.velthar.ai.Overheard.frame(it, profile.talks, names) }.plus(listOfNotNull(nudge)).let { app.velthar.game.Embers.staged(app.velthar.game.Dates.staged(it, dyn, c.name.callName()), dyn, steering[charId], c.name.callName(), pinned[charId]) }.let { if (c.kindOf == Kind.PET) it else app.velthar.game.Rhythm.staged(it, dyn, c.name.callName()) }
                var parsed = OutputParser.parse(pipeline().run(sys, dyn, window, maxTokens + (if (profile.filters.length == 2 && "LIEBESSZENE" in dyn.orEmpty()) 500 else 0)))
                // Stepped out of the role ("Als KI …"): one quiet retry before the player sees it.
                if (outOfCharacter(parsed.text)) attempt {
                    OutputParser.parse(pipeline().run(sys, "$dyn | NEUER VERSUCH: Antworte als ${c.name} in der Rolle, ohne Entschuldigung und ohne Meta-Kommentar.", window, maxTokens))
                }?.takeIf { !outOfCharacter(it.text) }?.let { parsed = it }
                // German in an English game, or only between the stars: one quiet retry, unless somebody wanted another language.
                app.velthar.ai.Tongue.let { t -> if (taught == null && app.velthar.game.Tongues.of(c) == null && t.slipped(parsed.text) && !t.german(userText)) attempt { OutputParser.parse(pipeline().run(sys, dyn.orEmpty() + t.last, window, maxTokens)) }?.takeIf { !outOfCharacter(it.text) && !t.slipped(it.text) }?.let { parsed = it } }
                // The same answer as some turns ago: one quiet retry, and the fresher of the two stays.
                (history.filter { it.role == "assistant" } + instead?.let(app.velthar.game.Takes::all).orEmpty()).map { it.text }.let { old -> val worn = app.velthar.game.Rhythm.copied(parsed.text, old)
                    if (worn >= app.velthar.game.Rhythm.TOO_MUCH) attempt { OutputParser.parse(pipeline().run(sys, "$dyn | NEUER VERSUCH: Das hast du fast wörtlich schon einmal geschrieben. Antworte neu, nur auf das, was der Spieler zuletzt schrieb.", window, maxTokens)) }?.takeIf { !outOfCharacter(it.text) && app.velthar.game.Rhythm.copied(it.text, old) < worn }?.let { parsed = it } }
                if (parsed.text.isBlank()) throw LlmException(tr("Es kam nur eine leere Antwort zurück. Hol sie dir einfach noch einmal, das kostet nichts.", "Only an empty answer came back. Just fetch it again, that is free."))   // never an empty bubble
                val alone = app.velthar.ai.OnePerson.told(app.velthar.ai.OnlyYou.called(parsed.text, Prompts.nameOf(profile, playerCharacter)), Prompts.genderOf(c)).let { t -> if (app.velthar.game.Embers.tender(app.velthar.game.Embers.sitting(history), profile) == app.velthar.game.Embers.At.NONE) t else app.velthar.ai.OnlyYou.told(t, Prompts.genderOf(c), profile.prefs.gender, c.name.callName(), listOfNotNull(c.petOf?.name) + profile.characters.filter { !it.isPlayer && it.id != c.id }.map { it.name.callName() }) }
                parsed = parsed.copy(text = app.velthar.game.Knows.shown(app.velthar.game.Spot.shown(said(app.velthar.ai.Unguessed.spoken(app.velthar.ai.Refrain.spared(app.velthar.game.Embers.thawed(history, profile, Grown.eyeLevel(profile, Grown.noChild(history, profile, app.velthar.ai.AsIf.spared(alone, history.filter { it.role == "assistant" }.map { it.text })))), history.filter { it.role == "assistant" }.map { it.text }, userText, listOfNotNull(c.name, Prompts.nameOf(profile, playerCharacter))), profile.prefs.gender, history.filter { it.role == "user" }.map { it.text })), if (nudge == null) history else emptyList(), Grown.cast(profile, listOf(c), history), c), if (nudge == null && taught == null && !isSafety(userText)) history else emptyList(), Grown.cast(profile, listOf(c), history), c), later = parsed.later?.let { Grown.eyeLevel(profile, it) })
                bill?.let { b -> parsed = parsed.copy(text = app.velthar.game.Owe.collect(parsed.text, b)) }; if (dared) parsed = parsed.copy(text = app.velthar.game.Hold.shown(parsed.text)); if (offers) parsed = parsed.copy(text = app.velthar.game.Candor.offer(parsed.text)); if (shuts) parsed = parsed.copy(text = app.velthar.game.Blind.offer(parsed.text)); if (rolls) parsed = parsed.copy(text = app.velthar.game.Tumble.offer(parsed.text)); if (asks) parsed = parsed.copy(text = app.velthar.game.Waltz.offer(parsed.text)); if (crowns) parsed = parsed.copy(text = app.velthar.game.Reign.offer(parsed.text)); parsed = parsed.copy(text = app.velthar.game.Waltz.closed(parsed.text, if (nudge == null) history else emptyList(), Grown.cast(profile, listOf(c), history), c)); if (nudge == null) parsed = parsed.copy(text = app.velthar.game.Reign.shown(parsed.text, history, Grown.cast(profile, listOf(c), history), c))
                noteProvider(); if (nudge == null) trystWas[charId] = character(charId)?.tryst; if (nudge == null || goesOn) unpinAfter(charId, history); if (nudge == null || goesOn) steering.remove(charId).let { k -> if (k == null) steered.remove(charId) else steered[charId] = k }
                recordLived(c, pause, parsed.lived, pauseAt)
                if (nudge == null) parsed = parsed.copy(text = app.velthar.game.Dates.rolled(history, parsed.text, profile.filters, c), affectionDelta = if (playing || taught != null || c.kindOf == Kind.PET) parsed.affectionDelta else app.velthar.game.Backbone.earned(parsed.affectionDelta, history))
                // Bookkeeping reads the app's own language; what is shown and heard is theirs.
                val uttered = app.velthar.game.Tongues.ask(c, parsed.text, profile).takeIf { taught == null && !isSafety(userText) }?.let { (s, q) -> app.velthar.game.Tongues.join(parsed.text, attempt { router(Role.UTILITY).complete(s, listOf(ChatMessage("user", q)), "low", 900) }) } ?: parsed.text
                notifyReply(c.name, uttered, chatId = charId)
                egg?.let(::foundEgg)
                if (data.settings.autoRead && !handsFree) speak(c, uttered, auto = true)
                val had = character(charId)?.items.orEmpty()
                val myBefore = profile.bag
                // The model's bookkeeping is checked before anything is saved (phantom gifts, items in two bags).
                // The model forgot to book a real gift that the reply clearly accepts: book it.
                val inferred = if (parsed.inventory == null && parsed.playerInventory == null) Claims.inferredGift(userText, parsed.text, myBefore) else null
                // …or the player took something the reply hands over, and again nothing was booked.
                val took = if (inferred == null && parsed.inventory == null && parsed.playerInventory == null) Claims.inferredTake(userText, parsed.text, had) else null
                val (after, myAfter) = if (playing) null to null else if (inferred != null) (had + inferred) to (myBefore - inferred)
                    else if (took != null) Claims.splitOne(took, userText).let { (keep, give) -> (had - took + listOfNotNull(keep)) to (myBefore + give) }
                    else Items.reconcile(had, parsed.inventory, myBefore, parsed.playerInventory, userText, parsed.text)
                val gained = after?.let { Items.added(had, it) }.orEmpty()
                val meGained = myAfter?.let { Items.added(myBefore, it) }.orEmpty()
                val meLost = myAfter?.let { Items.removed(myBefore, it) }.orEmpty()
                val known = character(charId)?.milestones.orEmpty()
                val milestone = parsed.milestone?.takeIf { m -> known.none { it.equals(m, true) } }
                val scene = Life.sceneAfter(character(charId) ?: c, userText, parsed.where, nudge != null)
                val drill = planned?.takeIf { app.velthar.game.Course.fits(courseBook(it.lang), it, parsed.text) }
                val song = songFrom(c, parsed, userText)
                val all = app.velthar.game.Takes.settled(history).answered(chatFor(charId).messages).let { h -> val i = h.indexOfLast { it.role == "user" }; if (nudge != null || i < 0) h else h.mapIndexed { k, m -> if (k == i) m.copy(mark = parsed.react) else m } } + ChatMessage("assistant", uttered, thinks(c, parsed.thoughts), c.name,
                    gained = gained, lost = after?.let { Items.removed(had, it) }.orEmpty(),
                    fix = if (check != null) check.fix else parsed.fix?.takeIf { nudge == null }?.let { f -> profile.lesson?.takeIf { it.charId == charId }?.let { app.velthar.game.Lessons.parseFix(f, userText, it.topic) } },
                    meGained = meGained, meLost = meLost, milestone = milestone, affection = parsed.affectionDelta, song = song?.id, drill = drill, place = Life.placeOf(scene), paper = parsed.paper?.let { it.copy(text = Grown.noChild(history, profile, it.text)) }).let { m -> if (instead == null) m else app.velthar.game.Takes.joined(instead, m) }
                held.remove(charId); drill?.let(::meet)
                // Where items came from, so gifts carry their story.
                val day = java.text.SimpleDateFormat("d.M.", java.util.Locale.GERMANY).format(java.util.Date())
                val first = c.name.callName()
                val myNotes = meGained.associateWith { tr("von $first · $day", "from $first · $day") }
                val theirNotes = gained.associateWith { g -> if (meLost.any { Items.same(it, g) }) tr("von dir · $day", "from you · $day") else tr("gefunden · $day", "found · $day") }
                val secret = milestone != null && app.velthar.game.Bonds.secret(milestone)
                if (secret && data.settings.notifyCompanions)
                    Notify.show(getApplication(), Notify.CH_REPLY, 4500 + (charId.hashCode() and 0xfff), "🔓 ${c.name}", milestone!!, charId, null)
                saveChat(chatFor(charId).copy(messages = all, ideas = parsed.ideas))
                chatMoment(charId)
                val cur = chatFor(charId)
                summarizeIfNeeded(all, cur.summary, cur.summarizedCount, { chatFor(charId).messages }) { sum, n ->
                    saveChat(chatFor(charId).copy(summary = sum, summarizedCount = n))
                }
                val oldAffection = character(charId)?.affection ?: c.affection
                val newAffection = (oldAffection + parsed.affectionDelta).coerceIn(-100, 100)
                updateProfile { p ->
                    gainXp(p, 2).copy(
                        songs = (p.songs + listOfNotNull(song)).takeLast(60),
                        inventory = myAfter ?: p.inventory,
                        // Notes only for things still in the bag, so the save doesn't grow forever.
                        itemNotes = Items.carryNotes(p.itemNotes, myAfter ?: p.bag) + myNotes,
                        characters = p.characters.map {
                            if (it.id == charId) it.copy(
                                affection = newAffection,
                                inventory = after ?: it.inventory,
                                itemNotes = Items.carryNotes(it.itemNotes, after ?: it.items) + theirNotes,
                                milestones = it.milestones + listOfNotNull(milestone),
                                memories = if (nudge != null || taught != null || isSafety(userText)) it.memories else app.velthar.game.Tales.kept(it, userText, before, p),
                                nextNudge = if (isSafety(userText)) "" else parsed.later ?: it.nextNudge,   // after a stop nobody picks the old scene up again
                                spotKnown = it.spotKnown || nudge == null && ahead && !isSafety(userText) && app.velthar.game.Spot.learned(it, Grown.cast(p, listOf(it), history), history),
                                holds = if (nudge != null || !ahead || isSafety(userText)) it.holds else app.velthar.game.Hold.kept(it, Grown.cast(p, listOf(it), history), history + ChatMessage("assistant", parsed.text)),
                                candid = if (nudge != null || !ahead || isSafety(userText)) it.candid else app.velthar.game.Candor.learned(it, Grown.cast(p, listOf(it), history), history + ChatMessage("assistant", parsed.text)),
                                owed = if (nudge != null || !ahead || isSafety(userText)) it.owed else app.velthar.game.Owe.kept(it, Grown.cast(p, listOf(it), history), history),
                                ruled = if (nudge != null || !ahead || isSafety(userText)) it.ruled else app.velthar.game.Reign.kept(it, Grown.cast(p, listOf(it), history), history + ChatMessage("assistant", parsed.text)),
                                danced = if (nudge != null || !ahead || isSafety(userText)) it.danced else app.velthar.game.Waltz.kept(it, Grown.cast(p, listOf(it), history), history + ChatMessage("assistant", parsed.text)),
                                dice = if (nudge != null || !ahead || isSafety(userText)) it.dice else app.velthar.game.Tumble.kept(it, Grown.cast(p, listOf(it), history), history + ChatMessage("assistant", parsed.text)),
                                blind = if (nudge != null || !ahead || isSafety(userText)) it.blind else app.velthar.game.Blind.kept(it, Grown.cast(p, listOf(it), history), history + ChatMessage("assistant", parsed.text)),
                                traced = if (nudge != null || !ahead || isSafety(userText)) it.traced else app.velthar.game.Trace.kept(it, Grown.cast(p, listOf(it), history), history + ChatMessage("assistant", parsed.text)),
                                wished = if (nudge != null && !goesOn || !ahead || instead != null || isSafety(userText)) it.wished else app.velthar.game.Embers.wished(it, steered[charId]),
                                mineKnown = if (nudge != null || !ahead || isSafety(userText)) it.mineKnown else app.velthar.game.Spot.learnedMine(it, Grown.cast(p, listOf(it), history), history),
                                tryst = if (isSafety(userText)) null else if (nudge != null || !ahead) it.tryst else app.velthar.game.Tryst.hides(app.velthar.game.Tryst.after(if (app.velthar.game.Tryst.may(profile, it)) app.velthar.game.Tryst.heard(it.tryst, userText, today(), hourNow(), offerOf(before)) else null, today(), hourNow(), userText), profile, it, today(), hourNow()),
                                plans = if (nudge != null || !ahead) it.plans else (if (due.isEmpty()) it.plans else app.velthar.game.Plans.told(it.plans, today(), parsed.text)).let { l -> if (app.velthar.game.Tryst.may(profile, it) && app.velthar.game.Tryst.read(userText, today(), hourNow()) != null) l else app.velthar.game.Plans.heard(l, userText, today()) },   // an evening with them is no appointment of the player's
                                promises = if (nudge != null || !ahead || taught != null || word.isEmpty()) it.promises else app.velthar.game.Promises.told(it.promises),
                                vows = if (!ahead || taught != null) it.vows else app.velthar.game.Promises.vowed(if (vow.isEmpty()) it.vows else app.velthar.game.Promises.vowTold(it.vows), parsed.text),
                                dislikes = if (!ahead || taught != null || nudge != null || egg != null) it.dislikes else app.velthar.game.Limits.told(it.dislikes, parsed.text, userText),
                                intents = if (!ahead || taught != null || nudge != null) it.intents else app.velthar.game.Intents.after(it.intents, parsed.text, told = intent.isNotEmpty() && app.velthar.game.Intents.due(intents)),
                                shared = if (nudge != null || !ahead || taught != null) it.shared else app.velthar.game.Both.kept(it.shared, history.lastOrNull { m -> m.role != "image" }, parsed.text),
                                nights = if (isSafety(userText)) (if (Prompts.signal(userText, profile.filters.safeword) == 3) app.velthar.game.Nights.halted(it.nights, before, Grown.cast(p, listOf(it), before)) else it.nights) else app.velthar.game.Nights.kept(it.copy(scene = scene), all, Grown.cast(p, listOf(it), all), why = app.velthar.game.Nights.why(history, it.tryst, today(), hourNow(), profile.filters.safeword)).let { l -> app.velthar.game.Nights.quit(app.velthar.game.Nights.wished(l, all, Grown.cast(p, listOf(it), all)), all, Grown.cast(p, listOf(it), all)) },
                                outfit = parsed.outfit ?: it.outfit,
                                scene = scene, sceneAt = if (scene == it.scene && scene.startsWith(Life.STORY_SCENE)) it.sceneAt else System.currentTimeMillis(),
                                playerFacts = app.velthar.ai.Facts.add(it.playerFacts, parsed.facts.map { app.velthar.ai.Unguessed.fact(thinks(c, it)!!, playerName?.callName(), profile.prefs.gender) }.filter { f -> app.velthar.ai.Facts.isNew(f, it.playerFacts) }),
                            ).let { n -> n.copy(nights = app.velthar.game.Nights.brought(n.nights, n.tryst)) }
                                .let { n -> if (nudge != null || !ahead || isSafety(userText)) n else n.copy(nights = app.velthar.game.Knows.learned(it, Grown.cast(p, listOf(it), history), history, n.nights)) } else it
                        },
                    )
                }
                if (nudge == null && parsed.facts.isEmpty()) noteFact(charId, userText)
                profile.lesson?.takeIf { it.charId == charId }?.let { bookWords(it.topic, parsed.words, userText) }
                if (got != null) { updateProfile { app.velthar.game.Spells.learned(it, got, c) }; keepMemory("spell:${got.id}", got.emoji, got.name, app.velthar.stickers.Mood.COOL, c) }
                // Feedback: one sound per reply, the most meaningful one wins.
                val stageUp = Prompts.stageOf(newAffection) > Prompts.stageOf(oldAffection)
                val stageDown = Prompts.stageOf(newAffection) < Prompts.stageOf(oldAffection)
                if (stageUp) character(charId)?.let { stageMemory(it, newAffection) }
                when {
                    secret -> sfx(Sfx.SECRET)
                    stageUp -> celebrate(Prompts.stageEmoji(newAffection), tr("$first und du: ", "$first and you: ") + Prompts.stageName(newAffection, profile.filters.romance), Sfx.MILESTONE, big = true)
                    got != null -> celebrate(got.emoji, tr("Gelernt: ${got.name}", "Learned: ${got.name}"), Sfx.LEVEL_UP, big = true)
                    milestone != null -> sfx(Sfx.MILESTONE)
                    gained.isNotEmpty() || meGained.isNotEmpty() -> sfx(Sfx.ITEM)
                    stageDown || parsed.affectionDelta <= -2 -> sfx(Sfx.COOLER)
                    parsed.affectionDelta >= 2 -> sfx(Sfx.WARMER)
                    else -> sfx(Sfx.RECEIVE)
                }
            } finally { if (held[charId] === mine) putBack(charId) }
        }
    }

    /** The player told something about themselves and the reply forgot to note it: a helper does, in the background. */
    /** What you tell at the fire, everybody who sits there has heard. One helper call for the whole round. */
    private fun noteFactAtFire(groupId: String, ids: List<String>, said: String) { if (ids.isEmpty() || !Prompts.tellsOfThemselves(said) || said.startsWith("(")) return
        val who = playerName?.callName() ?: tr("Der Spieler", "The player"); val known = ids.mapNotNull { character(it)?.playerFacts }; val all = known.reduceOrNull { a, b -> a.filter { it in b } }.orEmpty()
        viewModelScope.launch {
            val fact = attempt { val (sys, ask) = app.velthar.ai.Facts.ask(said, who, all); app.velthar.ai.Facts.read(stripReasoning(router(Role.UTILITY).complete(sys, ask, "low", 90)), said, who, all) } ?: return@launch
            if (group(groupId)?.messages.orEmpty().none { it.role == "user" && it.text == said }) return@launch
            updateProfile { p -> p.copy(characters = p.characters.map { if (it.id in ids && app.velthar.ai.Facts.isNew(fact, it.playerFacts)) it.copy(playerFacts = app.velthar.ai.Facts.add(it.playerFacts, listOf(thinks(it, fact)!!))) else it }) }
        } }

    private fun noteFact(charId: String, said: String) { if (!Prompts.tellsOfThemselves(said) || said.startsWith("(")) return
        val who = playerName?.callName() ?: tr("Der Spieler", "The player"); val known = character(charId)?.playerFacts ?: return
        viewModelScope.launch {
            val fact = attempt { val (sys, ask) = app.velthar.ai.Facts.ask(said, who, known); app.velthar.ai.Facts.read(stripReasoning(router(Role.UTILITY).complete(sys, ask, "low", 90)), said, who, known) } ?: return@launch
            // Forgotten or started over in the meantime? Then there is nobody left who heard it.
            if (chatFor(charId).messages.none { it.role == "user" && it.text == said }) return@launch
            updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId && app.velthar.ai.Facts.isNew(fact, it.playerFacts)) it.copy(playerFacts = app.velthar.ai.Facts.add(it.playerFacts, listOf(thinks(it, fact)!!))) else it }) }
        } }

    fun forgetPlan(charId: String, plan: Plan) { sfx(Sfx.PAGE); updateProfile { p -> p.copy(characters = p.characters.map { c -> if (c.id == charId) c.copy(plans = c.plans - plan) else c }) } }

    /** You want them to forget this about you; whoever heard it from them forgets it too. */
    fun forgetFact(charId: String, fact: String) { val who = character(charId)?.name?.callName() ?: return; sfx(Sfx.PAGE)
        updateProfile { p -> p.copy(characters = p.characters.map { c -> if (c.id == charId) c.copy(playerFacts = c.playerFacts.filterNot { it.equals(fact, true) }) else c.copy(bonds = c.bonds.map { b -> if (b.id == charId) b.copy(heard = b.heard.filterNot { it.contains(fact, true) }) else b }) }) } }

    /** A reply still on its way is called off first: it would bring the whole old chat back with it. */
    fun clearChat(charId: String) { cancelFor(charId); chatFor(charId).messages.mapNotNull { it.photo }.forEach(::forgetPhoto); saveChat(PrivateChat(charId)); unsent(charId) }
    /** What they were about to write belongs to words that are gone. */
    private fun unsent(charId: String) { Notify.takeTold(getApplication(), charId); updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId && it.nextNudge.isNotEmpty()) it.copy(nextNudge = "") else it }) } }

    /**
     * "Neu anfangen": as if you'd just met. Chat, summary, affection (back to where your shared history starts it),
     * milestones, memories, what they know about you, their life log – and what others heard from them about it.
     * [resetBag]: their bag back to the starting items. [dropGifts]: gifts from them leave your bag as well.
     */
    fun resetCompanion(charId: String, resetBag: Boolean = true, dropGifts: Boolean = false, quiet: Boolean = false) {
        val c = character(charId) ?: return
        stopSpeaking()
        cancelFor(charId)
        val first = c.name.callName()
        val start = if (c.metIn != null) 5 else Origins.startAffection(c.categories[Origins.RELATION].orEmpty(), c.categories[Origins.ORIGIN].orEmpty())
        val gifts = if (dropGifts) profile.itemNotes.filterValues { it.startsWith(tr("von $first ", "from $first ")) }.keys else emptySet()
        updateProfile { p -> p.copy(
            chats = p.chats.filterNot { it.characterId == charId },
            inventory = if (gifts.isEmpty()) p.inventory else p.bag.filterNot { it in gifts },
            itemNotes = p.itemNotes - gifts,
            characters = p.characters.map { ch ->
                if (ch.id == charId) ch.copy(
                    affection = start, memories = emptyList(), moments = emptyList(), playerFacts = emptyList(), plans = emptyList(), limits = emptyList(), dislikes = emptyList(), promises = emptyList(), vows = emptyList(), intents = emptyList(), shared = emptyList(), nights = emptyList(), spotKnown = false, mineKnown = "", wished = emptyMap(), holds = emptyList(), traced = emptyList(), dice = emptyList(), danced = emptyList(), ruled = emptyList(), owed = emptyList(), blind = emptyList(), candid = emptyList(), love = null, tryst = null, lifeLog = emptyList(), nextNudge = "", scene = "",
                    milestones = ch.milestones.filter { c.metIn != null && it.startsWith(tr("Kennengelernt", "Met in")) },
                    inventory = if (resetBag) null else ch.inventory, itemNotes = if (resetBag) emptyMap() else ch.itemNotes,
                ) else ch.copy(lifeLog = ch.lifeLog.filterNot { it.by.equals(first, true) })
            },
        ) }
        if (!quiet) celebrate("🌱", tr("$first und du – ganz von vorn", "$first and you – a fresh start"))
    }

    /**
     * Plays a story again from the first scene: text, state, gold and quests go; what it did to your companions
     * (heart changes, milestones from this story) is taken back. [forgetMet]: people you met in it leave again.
     * Skill levels and the village stay.
     */
    fun restartStory(storyId: String, forgetMet: Boolean = false, quiet: Boolean = false) {
        val s = story(storyId) ?: return
        stopSpeaking()
        cancelFor("story:$storyId")
        val metHere = if (forgetMet) profile.characters.filter { it.metIn == s.title }.map { it.id }.toSet() else emptySet()
        val storyMilestones = s.messages.mapNotNull { it.milestone }
        updateProfile { p -> p.copy(
            stories = p.stories.map { if (it.id == storyId) Story(id = it.id, title = it.title, worldId = it.worldId, genre = it.genre,
                companionIds = it.companionIds.filterNot { c -> c in metHere }, villageId = it.villageId, hook = it.hook,
                userCreated = it.userCreated, templateId = it.templateId, tags = it.tags, learn = it.learn, ended = it.ended, state = began(it)) else it },
            chats = p.chats.filterNot { it.characterId in metHere },
            unlocks = p.unlocks - p.characters.filter { it.id in metHere }.mapNotNull { it.fromTemplate?.let(Templates::unlockKey) }.toSet(),
            characters = p.characters.filterNot { it.id in metHere }.map { ch ->
                if (ch.id !in s.companionIds) return@map ch
                val short = ch.name.callName()
                fun mine(k: String) = k.equals(ch.name, true) || k.equals(short, true)
                val bond = s.messages.sumOf { m -> m.bond.entries.filter { mine(it.key) }.sumOf { it.value } }
                val gone = storyMilestones.filter { mine(it.substringBefore(':').trim()) }.map { it.substringAfter(':').trim() }
                ch.copy(affection = (ch.affection - bond).coerceIn(-100, 100), scene = leaves(ch, s.title), milestones = ch.milestones.filterNot { m -> m.endsWith("(${s.title})") || gone.any { it.equals(m, true) } })
            },
        ) }
        if (!quiet) celebrate("📖", tr("»${s.title}« beginnt von vorn", "\"${s.title}\" starts over"))
    }

    /** Testing: every companion and story back to the start. Characters, worlds, settings, keys and coins stay. */
    fun resetAllProgress() {
        stopSpeaking()
        profile.characters.filter { !it.isPlayer }.forEach { resetCompanion(it.id, resetBag = true, quiet = true) }
        profile.stories.forEach { restartStory(it.id, quiet = true) }
        updateProfile { p -> p.copy(groups = p.groups.map { it.copy(messages = emptyList(), summary = "", summarizedCount = 0) }) }
        celebrate("🌱", tr("Alles auf Anfang", "Everything back to the start"), big = true)
    }

    // ---------------------------------------------------------------- campfire (group chat)
    fun group(id: String) = profile.groups.firstOrNull { it.id == id }
    private fun saveGroup(g: GroupChat) = updateProfile { p -> p.copy(groups = p.groups.filterNot { it.id == g.id } + g) }
    fun deleteGroup(id: String) { cancelFor("group:$id"); updateProfile { p -> p.copy(groups = p.groups.filterNot { it.id == id }) } }
    fun clearGroup(id: String) = group(id)?.also { cancelFor("group:$id") }?.let { saveGroup(it.copy(messages = emptyList(), summary = "", summarizedCount = 0)) }

    fun createGroup(memberIds: List<String>): String {
        val names = memberIds.mapNotNull { character(it)?.name?.callName() }
        val g = GroupChat(title = names.joinToString(", "), memberIds = memberIds)
        saveGroup(g)
        return g.id
    }

    /**
     * Group dynamics from a private chat: companions you (or they) just talked about, who could join right now.
     * The chat shows them as "bring in" chips – the group pops up when the talk turns to someone, not before.
     */
    fun pullInCandidates(chatId: String): List<Character> {
        val chat = profile.chats.firstOrNull { it.characterId == chatId } ?: return emptyList()
        val recent = chat.messages.filter { it.role != "image" }.takeLast(4).joinToString(" ") { it.text }
        if (recent.isBlank()) return emptyList()
        return profile.characters.filter { o ->
            o.id != chatId && !o.isPlayer && !o.dead && o.canDm && o.kindOf != Kind.PET && app.velthar.game.Nights.speaksOf(recent, o.name.callName())
        }.take(2)
    }

    /** Opens (or reuses) a pop-up group with [chatId] and [otherId]; it carries what was just said and fades when quiet. */
    fun pullIn(chatId: String, otherId: String): String? {
        val a = character(chatId) ?: return null
        val b = character(otherId) ?: return null
        val members = listOf(chatId, otherId)
        val existing = profile.groups.firstOrNull { it.auto && it.memberIds.toSet() == members.toSet() }
        val chat = profile.chats.firstOrNull { it.characterId == chatId }
        val context = chat?.messages?.filter { it.role != "image" }?.takeLast(4)?.joinToString(" | ") { m ->
            (if (m.role == "user") "Spieler" else shortName(a)) + ": " + m.text.replace("\n", " ").take(200)
        }.orEmpty()
        val seed = "Spontane Runde: Der Spieler hat gerade privat mit ${a.name} geredet, dabei fiel der Name ${b.name}, und jetzt ist ${b.name} dazugekommen. " +
            "${b.name} weiß nur, was ${a.name} erzählt oder was sie gerade mitbekommt. Zuletzt im Gespräch: $context"
        // What was told in earlier rounds stays; only the reason why they sit together is a new one.
        val g = existing?.copy(summary = (existing.summary.substringBefore("Spontane Runde:").trim() + " " + seed).trim()) ?: GroupChat(title = "${shortName(a)} & ${shortName(b)}", memberIds = members, summary = seed, auto = true)
        saveGroup(g)
        if (existing == null) sendToGroup(g.id, tr("*holt ${shortName(b)} dazu*", "*brings ${shortName(b)} in*"))
        return g.id
    }

    private fun shortName(c: Character) = c.name.callName()

    /** Traffic light and safeword: never cost a message – stopping must always be possible. */
    fun isSafety(text: String) = Prompts.signal(text, profile.filters.safeword) > 0
    fun setSafeword(w: String) = updateProfile { it.copy(filters = it.filters.copy(safeword = w.trim())) }

    /** Pop-up groups fade once the dynamic is over: two quiet days and they're gone (the private chats stay). */
    private fun fadeAutoGroups(p: Profile, now: Long = System.currentTimeMillis()): List<GroupChat> =
        p.groups.filterNot { g -> g.auto && now - (g.messages.lastOrNull()?.time ?: g.created) > AUTO_GROUP_FADE_MS }

    /** Nobody asks them anything: they go on talking among themselves. */
    fun letThemTalk(groupId: String) { if (group(groupId)?.messages?.lastOrNull()?.role == "assistant") sendToGroup(groupId, app.velthar.game.Fireside.GO_ON, listening = true) }
    /** The last words got no answer (error, app closed): ask again, free. */
    fun missingRound(groupId: String) = group(groupId)?.messages?.lastOrNull()?.role == "user" && !isWaiting("group:$groupId")
    fun fetchRound(groupId: String) { val g = group(groupId) ?: return; if (!missingRound(groupId) || g.memberIds.none { character(it)?.dead == false }) return; val last = g.messages.last(); saveGroup(g.copy(messages = g.messages.dropLast(1))); sendToGroup(groupId, last.text, charge = false, quote = last.quote) }
    fun sendToGroup(groupId: String, text: String, listening: Boolean = false, charge: Boolean = true, quote: String? = null, instead: GroupChat? = null) {
        val g = group(groupId) ?: return
        if (!listening && instead == null) lit(text, g.messages, secret = g.memberIds.mapNotNull { character(it) }.let { app.velthar.game.Hush.state(g.messages, Grown.cast(profile, it, g.messages), it) }?.on == true)?.let { return sendToGroup(groupId, it, charge = charge) }
        val members = g.memberIds.mapNotNull { character(it) }.filter { !it.dead }
        if (members.isEmpty() || isWaiting("group:$groupId") || !(!charge || isSafety(text) || spendMessage())) return
        val history = g.messages + ChatMessage("user", text, quote = quote)
        if (!listening) { saveGroup(g.copy(messages = history, rounds = emptyList(), round = 0)); sfx(Sfx.SEND); if (!isSafety(text)) app.velthar.game.Promises.whom(text, members, g.messages)?.let { noteWord(it.id, text) } ?: limitTo(text, members, g.messages) }
        aiLaunch(tr("Am Feuer wird geredet …", "Talk around the fire …"), key = "group:$groupId") {
            try {
                val again = instead?.let { app.velthar.game.Takes.roundNote(app.velthar.game.Takes.rounds(it), members) }.orEmpty(); val sys = Prompts.groupSystem(members, Grown.cast(profile, members, history), playerCharacter)
                // The model needs to know who said what: speaker names go into the transcript.
                val transcript = Prompts.plainStops(ContextWindow.window(history, g.summarizedCount, historyWindow).filter { it.role != "image" }.map { it.told() }, profile.filters.safeword)
                    .map { if (it.role == "assistant" && it.speaker != null) it.copy(text = "<say who=\"${it.speaker}\">${it.text}</say>") else it }.let { app.velthar.game.Takes.staged(it, again) }
                // Long-term memory works around the fire too: older rounds of this group, recalled by the current line.
                val recall = if (listening || isSafety(text)) "" else recallNote(history, g.summarizedCount, text, members.first().name, header = "FRÜHER IN DIESER RUNDE")
                // What the player has ahead is asked about by one of them, not by everybody in turn.
                val due = if (listening || isSafety(text)) "" else app.velthar.game.Plans.note(app.velthar.game.Plans.shared(members.filter { it.kindOf != Kind.PET }.map { it.plans }), today(), text)
                val raw = pipeline().run(sys, ContextWindow.dynamic(g.summary, (Prompts.safetyNote(text, profile.filters.safeword) + app.velthar.game.Limits.note(members) + (if (listening) "" else app.velthar.game.Amends.theirs(history, members)) + again + app.velthar.game.Fireside.note(history) + (if (isSafety(text)) "" else app.velthar.game.Fireside.pause(g.messages)) + due + recall + (if (listening || isSafety(text)) "" else app.velthar.game.Tales.note(text, g.messages, profile, members)) + (if (isSafety(text)) "" else Grown.bar(history) + (if (listening) "" else app.velthar.game.Hush.note(history, Grown.cast(profile, members, history), members)).ifEmpty { app.velthar.game.Embers.table(history, app.velthar.game.Grown.cast(profile, members, history), members) }.let { warm -> warm + (if (listening || warm.isNotBlank() && app.velthar.game.Backbone.pull(history, members.size) != app.velthar.game.Backbone.Pull.PRESSED) "" else app.velthar.game.Backbone.table(members, history)) } + app.velthar.game.Rhythm.round(history, playerName?.callName()?.takeIf { profile.prefs.gender !in setOf("m", "w") }))).ifBlank { null }), transcript, maxTokens)
                val r = GroupParser.parse(stripReasoning(raw), members.map { it.name }, members.first().name, playerName)
                noteProvider()
                if (!listening && r.lines.none { it.text.isNotBlank() }) throw LlmException(tr("Es kam nur eine leere Antwort zurück.", "Only an empty answer came back."))
                val now = System.currentTimeMillis()
                val replies = r.lines.mapIndexed { i, l -> ChatMessage("assistant", app.velthar.ai.Refrain.gesture(app.velthar.game.Embers.thawed(app.velthar.game.Embers.rounds(history), profile, Grown.eyeLevel(profile, Grown.noChild(history, profile, app.velthar.ai.AsIf.spared(app.velthar.ai.OnePerson.told(app.velthar.ai.OnlyYou.called(l.text, playerName), members.firstOrNull { it.name == l.speaker }?.takeIf { it.kindOf != Kind.PET }?.let(Prompts::genderOf)), history.filter { it.role == "assistant" }.map { it.text } + r.lines.take(i).map { it.text })))), history.filter { it.role == "assistant" && it.speaker == l.speaker }.map { it.text }, history.lastOrNull { it.role == "user" }?.text.orEmpty()), speaker = l.speaker, time = now + i) }
                val cur = group(groupId) ?: return@aiLaunch
                // The fire was cleared while they were still thinking: nobody answers a question that is gone.
                if (cur.messages.lastOrNull()?.time != (if (listening) g.messages else history).lastOrNull()?.time) return@aiLaunch
                val all = cur.messages + replies
                val warm = r.bond.entries.mapNotNull { (k, d) -> members.firstOrNull { it.name.equals(k, true) || it.name.startsWith("$k ", true) }?.let { it.id to d } }.toMap()
                val rounds = (instead?.let(app.velthar.game.Takes::rounds).orEmpty() + GroupRound(replies, warm)).takeLast(app.velthar.game.Takes.MOST); if (heldRound[groupId] === instead) heldRound.remove(groupId)
                saveGroup(if (listening || isSafety(text)) cur.copy(messages = all, rounds = emptyList(), round = 0) else cur.copy(messages = all, rounds = rounds, round = rounds.lastIndex))
                replies.lastOrNull()?.let { notifyReply("🔥 " + cur.title, "${it.speaker?.callName()}: ${it.text}") }
                if (data.settings.autoRead && !handsFree) replies.firstOrNull()?.let { m ->
                    // Everybody who spoke is heard, one after the other; only a voice from the internet reads just the first.
                    if (replies.size > 1 && data.settings.voiceEngine != "online") linesOf(replies, m) { x -> members.firstOrNull { it.name == x.speaker } }.takeIf { it.isNotEmpty() }?.let(::listen)
                    else speak(members.firstOrNull { it.name == m.speaker }, m.text, auto = true) }
                if (!listening && !isSafety(text)) noteFactAtFire(groupId, members.filter { it.kindOf != Kind.PET }.map { it.id }, text)
                sfx(Sfx.RECEIVE)
                summarizeIfNeeded(all, cur.summary, cur.summarizedCount, { group(groupId)?.messages.orEmpty() }) { sum, n -> group(groupId)?.let { saveGroup(it.copy(summary = sum, summarizedCount = n)) } }
                updateProfile { p ->
                    gainXp(p, 2).copy(characters = p.characters.map { ch ->
                        val d = r.bond.entries.firstOrNull { it.key.equals(ch.name, true) || ch.name.startsWith(it.key + " ", true) }?.value
                        if (ch.id !in g.memberIds) ch else ch.copy(memories = if (listening || isSafety(text)) ch.memories else app.velthar.game.Tales.kept(ch, text, g.messages, p), affection = (ch.affection + (d ?: 0)).coerceIn(-100, 100), plans = if (listening || isSafety(text) || ch.kindOf == Kind.PET) ch.plans else app.velthar.game.Plans.heard(if (due.isEmpty()) ch.plans else app.velthar.game.Plans.told(ch.plans, today(), r.lines.joinToString("\n") { it.text }), text, today()))
                    })
                }
            } finally { if (instead != null && heldRound[groupId] === instead) putRoundBack(groupId) }
        }
    }
    private val heldRound = mutableMapOf<String, GroupChat>()
    fun canAgain(groupId: String) = !isWaiting("group:$groupId") && group(groupId)?.let { g -> app.velthar.game.Takes.mayAgain(g) && g.memberIds.any { character(it)?.dead == false } } == true
    /** The same words once more to everybody at the fire: one message. The round that stood there can be leafed to again. */
    fun roundAgain(groupId: String) { val g = group(groupId) ?: return; if (!canAgain(groupId) || !spendMessage()) return; val k = app.velthar.game.Takes.rounds(g); val i = g.messages.indexOfLast { it.role == "user" }; val said = g.messages[i]; stopSpeaking()
        updateProfile { app.velthar.game.Takes.warmed(it, k[g.round].warmer, -1) }; saveGroup(g.copy(messages = g.messages.take(i), rounds = emptyList(), round = 0)); heldRound[groupId] = g; sendToGroup(groupId, said.text, charge = false, quote = said.quote, instead = g) }
    private fun putRoundBack(groupId: String) { val h = heldRound.remove(groupId) ?: return; val g = group(groupId) ?: return; val i = h.messages.indexOfLast { it.role == "user" }; if (g.messages.size != i + 1 || g.messages.last().text != h.messages[i].text) return
        saveGroup(g.copy(messages = h.messages, rounds = h.rounds, round = h.round)); updateProfile { app.velthar.game.Takes.warmed(it, h.rounds[h.round].warmer) }; giveBack(1) }
    fun showRound(groupId: String, i: Int) { if (isWaiting("group:$groupId")) return; val p = app.velthar.game.Takes.turned(profile, groupId, i) ?: return; stopSpeaking(); updateProfile { p }; sfx(Sfx.PAGE) }

    // ---------------------------------------------------------------- voice
    /**
     * Speak a reply in the character's voice (narrator: whole text, characters: only spoken words). [learn] = the language
     * a story teaches; in a chat it is the lesson's. Its sentences are read the way they are said there.
     * [auto]: nobody tapped, the reply is read because the setting says so. What keeps it from working is then said once.
     */
    fun speak(c: Character?, text: String, narrator: Boolean = false, learn: String = "", auto: Boolean = false, roles: List<app.velthar.ai.RadioPlay.Role> = emptyList()) {
        // Tapping what's being read right now stops it (speaker button, bubble, story page).
        if (Speech.isReading(text)) { stopSpeaking(); return }
        val ctx = getApplication<Application>()
        val onError: (String) -> Unit = { msg -> viewModelScope.launch { if (!auto || autoReadTold.add(msg)) error = msg } }
        val l = app.velthar.game.Course.forTopic(learn.ifBlank { profile.lesson?.takeIf { it.charId == c?.id }?.topic.orEmpty() })
        val tongue = app.velthar.game.Tongues.of(c)?.takeIf { l == null && !narrator }
        if (tongue != null) { val said = app.velthar.game.Tongues.aloud(Voice.spokenPart(text.replace("♪", ""))).ifBlank { return }; sayTongue(said, tongue, c, onError); Speech.current = text; Speech.solo = c?.name; return }
        // Older lesson replies may still have a foreign word in *stars*, which would be left out as an action.
        val clean = if (l == null) text.replace("♪", "") else app.velthar.game.Course.unstar(text, l.code, courseBook(l.code))
        // A page with parts: whoever speaks in it speaks with their own voice. Lessons keep one voice, they switch languages instead.
        val lines = if (narrator && l == null && data.settings.voiceCast) app.velthar.ai.RadioPlay.cast(clean, roles).takeIf { p -> p.any { it.role != null } } else null
        val phone = { Voice.init(ctx); Voice.speak(c, if (narrator) clean.replace("*", "") else clean, lines, onError); Speech.current = text; Speech.solo = c?.name?.takeIf { !narrator } }
        // Internet voice if chosen, natural voice on the phone when it is there, the phone's own TTS otherwise.
        val words = (if (narrator) clean.replace("*", "") else Voice.spokenPart(clean)).ifBlank { return }
        val own = if (Lang.en) "en" else "de"
        val parts = if (l == null) listOf(words to own) else app.velthar.game.Course.voices(words, l.code, own, courseBook(l.code))
        if (data.settings.voiceEngine != "phone" && NaturalVoice.speak(ctx, NaturalVoice.voiceFor(c), parts, NaturalVoice.speedFor(c), (if (Grown.clean(clean) != clean) voicePlan("", null) else voicePlan(app.velthar.ai.OnlineVoice.style(c, clean, narrator))), onError, lines?.let { NaturalVoice.says(it, own) }) { viewModelScope.launch { phone() } }) {
            Speech.current = text; Speech.solo = c?.name?.takeIf { !narrator }; return
        }
        if (data.settings.voiceEngine == "natural") { onError(tr("Lade zuerst die natürlichen Stimmen (System → Klang).", "Download the natural voices first (Settings → Sound).")); return }
        phone()
    }
    /** Somebody with a language of their own: the voice package if it is there and knows the letters, else the phone's voice for that language. */
    private fun sayTongue(said: String, t: app.velthar.game.Tongues.Tongue, c: Character?, onError: (String) -> Unit) { val ctx = getApplication<Application>(); stopSpeaking()
        val v = t.voice; val phone = { Voice.init(ctx); Voice.speakIn(said, java.util.Locale.forLanguageTag(t.code), t.name, false, onError) }
        if (data.settings.voiceEngine != "phone" && v != null && app.velthar.ai.VoicePacks.best(ctx, v, data.settings.voiceSize) != null && NaturalVoice.speak(ctx, NaturalVoice.voiceFor(c), listOf(said to v), NaturalVoice.speedFor(c), NaturalVoice.Plan(size = data.settings.voiceSize), onError)) return
        phone() }
    /** The voice package a language needs and that is not here yet; null if nothing is missing or none would help. */
    fun voiceMissing(t: app.velthar.game.Tongues.Tongue): app.velthar.ai.VoicePacks.Pack? { val ctx = getApplication<Application>(); val v = t.voice ?: return null; return if (app.velthar.ai.VoicePacks.best(ctx, v, data.settings.voiceSize) != null) null else app.velthar.ai.VoicePacks.pack(ctx, app.velthar.ai.VoicePacks.LIGHT) }
    /** Reads several messages in a row, like an audiobook: narrator, companions and you, each in their own voice. Never over the internet, a whole evening would eat the quota. */
    fun listen(lines: List<app.velthar.ai.RadioPlay.Line>) { if (lines.isEmpty()) return; val ctx = getApplication<Application>(); val first = lines.first().page
        val play = if (data.settings.voiceCast) lines else lines.map { it.copy(role = null) }; val onError: (String) -> Unit = { msg -> viewModelScope.launch { error = msg } }; val own = if (Lang.en) "en" else "de"
        if (data.settings.voiceEngine != "phone" && NaturalVoice.speak(ctx, NaturalVoice.voiceFor(null), listOf(play.first().text to own), 1f, NaturalVoice.Plan(size = data.settings.voiceSize), onError, NaturalVoice.says(play, own))) { Speech.current = first; return }
        if (data.settings.voiceEngine == "natural") { onError(tr("Lade zuerst die natürlichen Stimmen (System → Klang).", "Download the natural voices first (Settings → Sound).")); return }
        Voice.init(ctx); Voice.speak(null, play.joinToString(" ") { it.text }, play, onError); Speech.current = first }
    /** How the player sounds: like their character, or steady by their name. */
    private fun myRole() = playerCharacter.let { app.velthar.ai.RadioPlay.Role(myName, it?.let(NaturalVoice::voiceFor) ?: app.velthar.ai.RadioPlay.voiceOf(profile.name, null, setOf(NaturalVoice.voiceFor(null).id)), who = it) }
    /** A story from [from] on. */
    fun linesOf(s: Story, from: ChatMessage): List<app.velthar.ai.RadioPlay.Line> { val roles = rolesOf(s); val me = myRole()
        return s.messages.dropWhile { it !== from && it != from }.filter { it.role != "image" }.flatMap { m -> if (m.role == "user") listOfNotNull(app.velthar.game.StoryBook.move(m)?.let { app.velthar.ai.RadioPlay.Line(it, me) }) else app.velthar.ai.RadioPlay.cast(app.velthar.game.Finds.aloud(m), roles).map { it.copy(page = m.text) } } }
    /** A chat or an evening at the fire from [from] on; [who] names whoever said a line. */
    fun linesOf(all: List<ChatMessage>, from: ChatMessage, who: (ChatMessage) -> Character?): List<app.velthar.ai.RadioPlay.Line> { val me = myRole()
        return all.dropWhile { it !== from && it != from }.filter { it.role != "image" }.mapNotNull { m -> val said = Voice.spokenPart(app.velthar.game.Finds.aloud(m)).takeIf { t -> t.any(Char::isLetterOrDigit) } ?: return@mapNotNull null
            app.velthar.ai.RadioPlay.Line(said, if (m.role == "user") me else who(m)?.let { app.velthar.ai.RadioPlay.Role(it.name, NaturalVoice.voiceFor(it), who = it) }, m.text) } }

    /** Who may speak on a page of [s]: companions and the player in their voices, the narrator's people in one that fits what is known about them. */
    fun rolesOf(s: Story?): List<app.velthar.ai.RadioPlay.Role> { if (s == null) return emptyList()
        val mates = (s.companionIds.mapNotNull(::character) + listOfNotNull(playerCharacter)).map { app.velthar.ai.RadioPlay.Role(it.name, NaturalVoice.voiceFor(it), who = it) }; val kept = app.velthar.game.Met.kept(s, profile)
        return mates + app.velthar.game.Met.people(s, profile).map { (n, _) -> val about = app.velthar.game.Met.about(s, n); val c = kept[n]; app.velthar.ai.RadioPlay.Role(n, c?.let(NaturalVoice::voiceFor), c?.let { NaturalVoice.voiceFor(it).female } ?: app.velthar.ai.RadioPlay.female(n, about), c, app.velthar.ai.RadioPlay.aliasOf(about)) } }
    /** The same for an adventure with friends: only my own companion is known by voice here. */
    fun rolesOf(room: Multiplayer.Room?): List<app.velthar.ai.RadioPlay.Role> = room?.members.orEmpty().flatMap { m -> val (hero, along) = Multiplayer.heroOf(room!!.heroes[m.handle].orEmpty()); listOfNotNull(hero.ifBlank { m.name }, along) }.map { line -> val n = line.substringBefore(',').trim()
        val c = profile.characters.firstOrNull { it.name == n }; app.velthar.ai.RadioPlay.Role(n, c?.let(NaturalVoice::voiceFor), c?.let { NaturalVoice.voiceFor(it).female } ?: app.velthar.ai.RadioPlay.female(n, line.substringAfter(',', "")), c) }.distinctBy { it.name }

    /** Problems already reported while reading automatically (until the app restarts): a missing voice is news once, not with every message. */
    /** A talk without hands is going on: it reads the answers itself. */
    var handsFree = false
    /** Who you are in a video call with: they know that they are seen and heard, not touched. */
    var onCall: String? = null
    /** How they picked up, and when: they should still know it when you answer. */
    var hello: Pair<Long, String>? = null
    private val autoReadTold = mutableSetOf<String>()
    /** Internet voices only when the player chose them: then the text leaves the phone. */
    private fun voicePlan(style: String = "", online: String? = data.settings.voiceOnline.takeIf { data.settings.voiceEngine == "online" && !Grown.on }) = NaturalVoice.Plan(
        online?.let { app.velthar.ai.OnlineVoice.Order(it, listOf("gemini", "openrouter").associateWith { k -> data.settings.providers[k]?.apiKey.orEmpty() }) }, style, data.settings.voiceSize)
    fun stopSpeaking() = Speech.stop()

    /** The voice package being downloaded and how far it is (0..1). */
    var voiceInstall by mutableStateOf<Pair<String, Float>?>(null)
        private set
    var voicesVersion by mutableIntStateOf(0)
        private set
    fun installVoices(p: app.velthar.ai.VoicePacks.Pack) {
        if (voiceInstall != null) return
        voiceInstall = p.id to 0f
        viewModelScope.launch {
            try {
                app.velthar.ai.VoicePacks.install(getApplication(), p) { f -> viewModelScope.launch { if (voiceInstall != null) voiceInstall = p.id to f } }
                // Three sentences: the first warms the model up, the others show how fast this phone is.
                val own = if (Lang.en) "en" else "de"
                if (!app.velthar.ai.Ear.ours(p) && (p.lang == null || p.lang == own)) hear(NaturalVoice.voiceFor(null), tr("Hallo. Willkommen in Velthar, wo die Schönheit Zähne hat. Möchtest du wissen, was hinter dem Nebelwald liegt?", "Hello. Welcome to Velthar, where beauty has teeth. Would you like to know what lies behind the misty forest?"), own, null, if (p.big) "big" else "small") 
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { error = (if (app.velthar.ai.Ear.ours(p)) tr("Das Zuhören konnte nicht geladen werden: ", "Couldn't download the listening: ") else tr("Stimmen konnten nicht geladen werden: ", "Couldn't download the voices: ")) + e.message + tr(" – beim nächsten Versuch geht es dort weiter.", " – the next try goes on from there.") }
            finally { voiceInstall = null; voicesVersion++ }
        }
    }
    /** Preview one voice, whatever character would normally use it: through the internet if that is what is set. */
    fun preview(s: NaturalVoice.Speaker) = hear(s, tr("Hallo, ich bin ${s.name}. Pim hat einen neuen Knopf gefunden. Willst du ihn sehen?", "Hello, I'm ${s.name}. Pim has found a new button. Would you like to see it?"),
        if (Lang.en) "en" else "de", data.settings.voiceOnline.takeIf { data.settings.voiceEngine == "online" }, data.settings.voiceSize)
    private fun hear(s: NaturalVoice.Speaker, text: String, lang: String, online: String?, size: String) {
        if (Speech.isReading(text)) { stopSpeaking(); return }
        val onError: (String) -> Unit = { msg -> viewModelScope.launch { error = msg } }
        NaturalVoice.speak(getApplication(), s, listOf(text to lang), 1f, NaturalVoice.Plan(voicePlan("", online).online, size = size), onError) {
            onError(tr("Die Online-Stimme antwortet gerade nicht. Versuch es später noch einmal oder wähle eine andere.", "The online voice isn't answering right now. Try again later or choose another one."))
        }
        Speech.current = text
        viewModelScope.launch { while (Speech.isReading(text)) kotlinx.coroutines.delay(500); voicesVersion++ }   // the pace is known now
    }
    fun deleteVoices(p: app.velthar.ai.VoicePacks.Pack) { viewModelScope.launch { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.velthar.ai.Ear.release(); app.velthar.ai.VoicePacks.delete(getApplication(), p) }; voicesVersion++ } }

    // ---------------------------------------------------------------- music
    /** Set the scene's mood; plays only if music is switched on. null = fade out. */
    fun scoreScene(scene: String, mood: Mood?) {
        Music.setVolume(data.settings.musicVolume)
        Music.play(scene, if (data.settings.music) mood else null)
    }
    fun moodForStory(s: Story): Mood {
        val recent = s.messages.filter { it.role == "assistant" }.takeLast(1).joinToString { it.text }
        // A story's climax raises the stakes even when the text is quiet.
        return MusicSynth.moodOf(recent, s.state.location, s.state.weather).let { if (it == Mood.CALM && s.state.act == 3) Mood.DANGER else it }
    }
    fun moodForChat(charId: String): Mood {
        val recent = chatFor(charId).messages.filter { it.role != "image" }.takeLast(2).joinToString("\n") { it.text }
        return MusicSynth.moodOf(recent).let { if (it == Mood.BATTLE || it == Mood.DANGER) it else if (it == Mood.CALM && (character(charId)?.affection ?: 0) >= 40) Mood.ROMANCE.takeIf { profile.filters.romance > 0 } ?: Mood.CALM else it }
    }
    /** Menus, home and settings: calm by day, night music in the evening. */
    fun menuMood(): Mood = when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) { in 7..18 -> Mood.CALM; else -> Mood.NIGHT }

    fun toggleMusic(scene: String, mood: Mood) {
        updateSettings { it.copy(music = !it.music) }
        scoreScene(scene, mood)
    }

    /** The lines a companion has sent since [last]: what they had in mind to write ([Character.nextNudge], after three hours) and what came as a notification. */
    internal fun waiting(c: Character, last: Long, told: Pair<Long, String>?, now: Long = System.currentTimeMillis()): List<ChatMessage> { val away = now - last
        val nudge = c.nextNudge.takeIf { it.isNotBlank() && away >= 3 * 3_600_000L }?.let { (last + minOf(3 * 3_600_000L, away / 2)) to it }
        return listOfNotNull(nudge, told?.takeIf { it.first > last && it.second != nudge?.second }).sortedBy { it.first }.map { (t, s) -> ChatMessage("assistant", s, speaker = c.name, time = t.coerceAtMost(now)) } }

    /**
     * Coming back after a while: the companion speaks first and picks up something concrete
     * (an open thread, a fact about you, the time of day). Free – it doesn't use a message.
     */
    fun greetOnReturn(charId: String) {
        val c = character(charId) ?: return
        val chat = chatFor(charId)
        val last = chat.messages.lastOrNull { it.role != "image" } ?: return
        val away = System.currentTimeMillis() - last.time
        val lastUser = chat.messages.lastOrNull { it.role == "user" }?.time ?: 0L
        // What they wrote while you were away (as a notification, or as the line on the home screen) stands in the chat, at its hour.
        val wrote = if (c.dead) emptyList() else waiting(c, last.time, Notify.takeTold(getApplication(), charId))
        if (wrote.isNotEmpty()) {
            saveChat(chat.copy(messages = chat.messages + wrote, ideas = emptyList(), greetedAt = System.currentTimeMillis()))
            updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(nextNudge = "", plans = if (it.plans.any { p -> app.velthar.game.Plans.mentions(p, wrote.last().text, today()) }) app.velthar.game.Plans.told(it.plans, today(), wrote.last().text) else it.plans) else it }) }
            sfx(Sfx.RECEIVE); return
        }
        // One greeting per absence: never again until the player has written something since.
        if (away < 3 * 3_600_000L || chat.greetedAt > lastUser || busy != null || !anyProviderReady) return
        saveChat(chat.copy(greetedAt = System.currentTimeMillis()))
        aiLaunch(tr("${c.name.callName()} schreibt …", "${c.name.callName()} is typing …"), typing = charId) {
            try {
                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                val daypart = when (hour) { in 5..10 -> "Morgen"; in 11..13 -> "Mittag"; in 14..17 -> "Nachmittag"; in 18..22 -> "Abend"; else -> "späte Nacht" }
                val hours = away / 3_600_000L
                val greetAt = System.currentTimeMillis()
                val pause = Life.pause(c, last.time, greetAt, lifeMates)
                val kept = Grown.cast(profile, listOf(c), chat.messages)
                val post = app.velthar.game.Finds.postNote(c, hours, chat.messages.lastOrNull { it.role == "user" })
                var asked: app.velthar.game.Dates.Plan? = null; val glow = Grown.afterglow(kept, c, chat.messages); val pillow = if (post.isBlank()) Grown.pillow(kept, c, chat.messages, hours, glow) else ""
                val cue = "(SYSTEM: Der Spieler öffnet den Chat nach ${if (hours >= 48) "${hours / 24} Tagen" else "$hours Stunden"} wieder. Es ist $daypart. " +
                    "Schreib DU zuerst, 1–3 Sätze: begrüße ihn passend zu Tageszeit und Beziehungsstufe und greif etwas Konkretes auf – einen offenen Faden, einen Fakt über ihn, etwas, das dir inzwischen passiert ist. " +
                    app.velthar.game.Tryst.note(c.tryst, c.tryst, kept, c, today(), hourNow(), 0).removePrefix(" | ").ifEmpty { glow + pillow }.ifEmpty { if (post.isBlank()) app.velthar.game.Dates.theirs(kept, c, today())?.let { asked = it; app.velthar.game.Dates.theirNote(it, c, today()) }.orEmpty() else "" } + post + "Stell eine Frage oder mach ein Angebot. Keine Vorwürfe, kein Schuldgefühl wegen der Pause." + pause.note.removePrefix(" | ").let { if (it.isBlank()) "" else " $it" } + ")"
                val sys = Prompts.companionSystem(c, kept, playerCharacter)
                val history = ContextWindow.window(chat.messages, chat.summarizedCount, historyWindow).filter { it.role != "image" }.map { it.told() } + ChatMessage("user", cue)
                val dyn = ContextWindow.dynamic(chat.summary, "Zuneigung von ${c.name} zum Spieler: ${c.affection} (-100..100)" + (if (c.kindOf == Kind.PET) "" else app.velthar.game.Plans.note(c.plans, today())) + Life.recent(c) + app.velthar.game.Build.freshNote(profile.built, Life.mapOf(c).id) + Multiplayer.townNote(data.settings.mpLastAdventure, data.settings.mpLastAt, who = c.name).let { if (it.isEmpty()) it else it + app.velthar.game.Regard.note(profile, data.settings.mpLastAdventure) } + app.velthar.game.Fireside.remembered(c, profile))
                val parsed = OutputParser.parse(stripReasoning(router(Role.MAIN).complete(sys, history, "low", if (post.isEmpty() && pillow.isEmpty()) 500 else 750, dyn)))
                if (parsed.text.isNotBlank()) {
                    recordLived(c, pause, parsed.lived, greetAt)
                    val cur = chatFor(charId)
                    saveChat(cur.copy(messages = cur.messages + ChatMessage("assistant", Grown.eyeLevel(profile, Grown.noChild(cur.messages, profile, app.velthar.ai.AsIf.spared(app.velthar.ai.OnePerson.told(parsed.text, Prompts.genderOf(c)), cur.messages.filter { it.role == "assistant" }.map { it.text }))), thinks(c, parsed.thoughts), c.name, paper = parsed.paper?.let { it.copy(text = Grown.noChild(cur.messages, profile, it.text)) }, quote = asked?.title), ideas = parsed.ideas))
                    sfx(Sfx.RECEIVE)
                    updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(nextNudge = parsed.later ?: it.nextNudge, tryst = app.velthar.game.Tryst.after(it.tryst, today(), hourNow()), plans = app.velthar.game.Plans.told(it.plans, today(), parsed.text)) else it }) }
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (_: Exception) { }   // a missed greeting is not worth an error dialog
        }
    }

    /** Line of a pinned favourite moment, as the character's prompt and the chronicle show it. */
    fun momentOf(c: Character, m: ChatMessage): String =
        (if (m.role == "user") tr("Spieler", "Player") else c.name.callName()) + ": " + m.text.replace("*", "").replace(Regex("\\s+"), " ").trim().take(160)

    /** Long-press → "Lieblingsmoment": pinned lines go into the chronicle and the character remembers them (last 12 kept). */
    /** Sets a page or a line as a picture, away from the screen's thread, and hands it to the system's share sheet. */
    fun shareCard(make: (Application) -> android.graphics.Bitmap) = viewModelScope.launch { val app = getApplication<Application>()
        try { val b = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { make(app) }; sharing = b } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = tr("Das Bild wurde nichts: ", "The picture didn't work: ") + e.message } }
    /** The finished picture, waiting for a screen that can open the share sheet. */
    var sharing by mutableStateOf<android.graphics.Bitmap?>(null)
    /** Pins an emoji to something they said, or takes it off again. They see it with their next answer. */
    fun markMessage(charId: String, m: ChatMessage, emoji: String) { val chat = chatFor(charId); val off = m.mark == emoji
        saveChat(chat.copy(messages = chat.messages.map { if (it.time == m.time && it.role == m.role && it.text == m.text) it.copy(mark = emoji.takeUnless { off }, markedAt = System.currentTimeMillis()) else it })) }
    /** How love scenes go with this one; null: as with everybody. */
    fun loveWay(charId: String, w: app.velthar.data.LoveWay?) = updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(love = w) else it }) }
    fun forgetNight(charId: String, at: Long) = updateProfile { p -> p.copy(characters = p.characters.map { c -> if (c.id == charId) c.copy(nights = app.velthar.game.Nights.without(c.nights, at)) else c }) }
    /** That evening once more, seen by them. One message; it comes back if nothing came of it. */
    fun seeNight(charId: String, at: Long) { val e = app.velthar.game.Nights; val c = character(charId) ?: return; val n = c.nights.firstOrNull { it.at == at } ?: return; val key = e.eyesKey(charId)
        val page = nightPage(c, n); val p = Grown.cast(profile, listOf(c), page); if (!e.mayTell(n, page, c, p) || isWaiting(key) || !spendMessage()) return
        aiLaunch(tr("${shortName(c)} denkt zurück …", "${shortName(c)} thinks back …"), key = key, paid = 1) { var there = false; try { var told = ""
            for (again in 0..1) { told = app.velthar.game.Asides.clean(stripReasoning(router(Role.MAIN).complete(Prompts.nightEyesSystem(c, p, playerCharacter), listOf(ChatMessage("user", tr("Wie war dieser Abend für dich?", "What was that evening like for you?"))), "low", 1100, e.eyes(n, page, c))), c, app.velthar.game.Eyes.LONGEST + 300); if (outOfCharacter(told)) told = "" else if (app.velthar.game.Eyes.ofYou(told)) break }
            noteProvider(); told = Grown.eyeLevel(profile, Grown.noChild(page, profile, app.velthar.ai.AsIf.told(told))).trim()
            if (told.isBlank()) { error = tr("Der Blick verschwamm. Versuch es noch einmal.", "The view blurred. Try again."); return@aiLaunch }
            if (character(charId)?.nights?.none { it.at == at } != false) return@aiLaunch   // forgotten meanwhile
            there = true; updateProfile { q -> q.copy(characters = q.characters.map { x -> if (x.id == charId) x.copy(nights = x.nights.map { if (it.at == at) it.copy(eyes = told) else it }) else x }) }; sfx(Sfx.RECEIVE)
        } finally { if (!there) giveBack(1) } } }
    /** The evening as it stands in the chat or the adventure. */
    fun nightPage(c: Character, n: Night) = app.velthar.game.Nights.passage(n, chatFor(c.id).messages, profile.stories.filter { c.id in it.companionIds }.map { it.title to it.messages })
    /** An evening read aloud, on the phone only. An evening in an adventure is a story's page and is read like one. */
    fun hearNight(c: Character, n: Night) { if (Speech.speaking) return stopSpeaking(); val page = nightPage(c, n); if (page.isEmpty()) return; val her = app.velthar.ai.RadioPlay.Role(c.name, NaturalVoice.voiceFor(c), who = c)
        listen(if (n.why.startsWith("»")) linesOf(Story(messages = page, companionIds = listOf(c.id)), page.first()) + app.velthar.game.Nights.aloud(emptyList(), c.name.callName(), myRole(), her, n.eyes) else app.velthar.game.Nights.aloud(page, c.name.callName(), myRole(), her, n.eyes)) }
    /** Which sentence that evening is remembered by. */
    fun nameNight(charId: String, at: Long, said: String) { val c = character(charId) ?: return; val page = nightPage(c, c.nights.firstOrNull { it.at == at } ?: return)
        updateProfile { p -> p.copy(characters = p.characters.map { x -> if (x.id == charId) x.copy(nights = app.velthar.game.Nights.named(x.nights, at, said, page, x)) else x }) }; sfx(Sfx.PAGE) }
    /** The moment of that evening the player liked best; a second tap takes the heart off again. */
    fun loveNight(charId: String, at: Long, text: String) { val c = character(charId) ?: return; val page = nightPage(c, c.nights.firstOrNull { it.at == at } ?: return)
        updateProfile { p -> p.copy(characters = p.characters.map { x -> if (x.id == charId) x.copy(nights = app.velthar.game.Nights.loved(x.nights, at, text, page)) else x }) } }
    fun titleNight(charId: String, at: Long, text: String) = updateProfile { p -> p.copy(characters = p.characters.map { c -> if (c.id == charId) c.copy(nights = app.velthar.game.Nights.titled(c.nights, at, text)) else c }) }
    fun dearNight(charId: String, at: Long) = updateProfile { p -> p.copy(characters = p.characters.map { c -> if (c.id == charId) c.copy(nights = c.nights.map { if (it.at == at) it.copy(dear = !it.dear) else it }) else c }) }
    fun toggleMoment(charId: String, m: ChatMessage) {
        val c = character(charId) ?: return
        val line = momentOf(c, m)
        val pinned = line in c.moments
        updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(moments = if (pinned) it.moments - line else (it.moments + line).takeLast(12)) else it }, veiled = if (m.adult && !pinned) (p.veiled + line).distinct() else p.veiled) }
        if (!pinned) celebrate("⭐", tr("Lieblingsmoment gemerkt", "Favourite moment saved"))
        if (!pinned && !m.adult) keepMemory("moment:$charId:${line.hashCode()}", "💛", line.substringAfter(": "), app.velthar.stickers.Mood.LOVE, c)
    }

    /** Store a chat summary as a memory on the character ("Erinnerungen"). */
    fun memorize(charId: String) = viewModelScope.launch {
        val chat = chatFor(charId)
        if (chat.messages.isEmpty()) return@launch
        busy = tr("Erinnerung wird gespeichert…", "Saving memory…")
        try {
            val t = chat.messages.filter { it.role != "image" }.takeLast(16).joinToString("\n") { "${it.role}: ${it.text}" }
            val mem = router(Role.UTILITY).complete(
                "Fasse den Chat aus Sicht der Figur in EINEM Satz als Erinnerung zusammen (${Prompts.LANG}).",
                listOf(ChatMessage("user", t)), "low", 120,
            )
            updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(memories = it.memories + mem) else it }) }
        } catch (e: Exception) { error = e.message }
        busy = null
    }

    // ---------------------------------------------------------------- stories
    fun createStory(s: Story) = updateProfile { it.copy(stories = it.stories + s) }
    fun story(id: String) = profile.stories.firstOrNull { it.id == id }
    fun deleteStory(id: String) { val title = story(id)?.title; cancelFor("story:$id"); dropDrafts(setOf(id)); updateProfile { it.copy(stories = it.stories.filterNot { s -> s.id == id }, characters = if (title == null) it.characters else it.characters.map { c -> c.copy(scene = leaves(c, title)) }) } }
    /** Where the first page played: an adventure that starts over starts there again. */
    private fun began(s: Story) = s.messages.firstOrNull { it.role == "assistant" }?.place?.let { GameState(location = it.place, time = it.time, weather = it.weather) } ?: if (s.messages.none { it.role == "assistant" }) s.state else GameState()
    /** Nobody stands about in an adventure that is gone. */
    private fun leaves(c: Character, title: String) = if (c.scene.startsWith("in »$title«")) "" else c.scene
    private fun saveStory(s: Story) = updateProfile { p -> p.copy(stories = p.stories.map { if (it.id == s.id) s else it }) }

    /**
     * The scene is waiting: it never started (another reply was still running) or the last turn failed
     * or was cancelled. Sends the player's last action again – free, it was already paid for.
     */
    fun retryStory(storyId: String) {
        val s = story(storyId) ?: return
        if (isWaiting("story:$storyId")) return
        val last = s.messages.lastOrNull()
        if (last != null && last.role != "user" || s.ending != null) return   // nothing would be told, and the move would be lost
        if (last != null) saveStory(s.copy(messages = s.messages.dropLast(1)))
        storyAction(storyId, last?.text ?: storyStart(s), charge = false, thrown = last?.roll)
    }
    /** The character sheet of a story in the player's hands: ready a spark, swear a vow, turn a card. Not while a page is being written. */
    fun setSheet(storyId: String, f: (Sheet) -> Sheet) { if (!isWaiting("story:$storyId")) story(storyId)?.let { saveStory(it.copy(sheet = f(it.sheet))) } }
    /** Back to before the last move; its choices are there again. Free. */
    fun takeBack(storyId: String) { if (isWaiting("story:$storyId") || story(storyId)?.let(app.velthar.game.Retell::mayTakeBack) != true) return; stopSpeaking(); app.velthar.game.Retell.takenBack(profile, storyId)?.let { p -> updateProfile { p } }; sfx(Sfx.PAGE) }
    /** The same move with the same throw, told anew: one message. */
    fun retellStory(storyId: String) { val re = app.velthar.game.Retell; val s = story(storyId)?.takeIf(re::mayRetell) ?: return; if (isWaiting("story:$storyId")) return
        if (storyId !in steering) steered[storyId]?.let { steering[storyId] = it }
        val near = app.velthar.game.Embers.at(app.velthar.game.Embers.sitting(s.messages), profile.filters.safeword) != app.velthar.game.Embers.At.NONE; val other = re.another(s, near, storyId in steering); val before = re.all(s); val stood = if (s.tellings.size < 2) 0 else s.telling; val t = story(storyId)?.takeIf(app.velthar.game.Retell::mayRetell)?.turn ?: return; if (!spendMessage()) return
        val p = app.velthar.game.Retell.undone(profile, storyId) ?: return; stopSpeaking(); updateProfile { p }; toldBefore[storyId] = Told(before, stood); storyAction(storyId, t.action, charge = false, thrown = t.roll, another = other) }
    private class Told(val all: List<app.velthar.data.PageTake>, val at: Int)
    private val toldBefore = mutableMapOf<String, Told>()
    /** No new version of the page came: the one before stands there again, with all it had changed, and nothing was paid. */
    private fun putPageBack(storyId: String) { val h = toldBefore.remove(storyId) ?: return; val s = story(storyId) ?: return; val t = h.all[h.at].turn; if (s.ending != null || s.messages.size != t.at + 1 || s.messages.last().let { it.role != "user" || it.text != t.action }) return
        updateProfile { app.velthar.game.Retell.redone(it, storyId, h.all, h.at) }; giveBack(1) }
    /** Leaf to version [i] of the last page. Free. */
    fun showTelling(storyId: String, i: Int) { if (isWaiting("story:$storyId")) return; val p = app.velthar.game.Retell.switched(profile, storyId, i) ?: return; stopSpeaking(); updateProfile { p }; sfx(Sfx.PAGE) }
    private fun storyStart(s: Story) = if (Templates.STORIES.any { it.title == s.title })
        tr("(Starte die erste Szene. Bietet das Szenario Rollen an, lass mich zuerst meine Rolle wählen.)", "(Start the first scene. If the scenario offers roles, let me choose my role first.)")
        else tr("(Starte die erste Szene.)", "(Start the first scene.)")

    /** [check]: what a risky choice takes; the dice fall here. [thrown]: they already fell, the turn is only told again. */
    fun storyAction(storyId: String, action: String, charge: Boolean = true, check: app.velthar.game.Checks.Check? = null, thrown: app.velthar.data.Roll? = null, another: String = "") {
        story(storyId)?.let { s -> lit(action, s.messages, s.hook, road = true)?.let { return storyAction(storyId, it, charge) } }
        if (isWaiting("story:$storyId") || story(storyId)?.let { it.ending == null } != true || (charge && !isSafety(action) && !spendMessage())) return
        story(storyId)?.takeIf { it.learn.isNotBlank() }?.let { usedInTalk(it.learn, action, it.messages.lastOrNull { m -> m.role == "assistant" }) }
        val s = story(storyId) ?: return
        // The words of a learned spell are magic however they are said: written, dictated or picked from the book.
        val looksBack = s.coup != null && action.startsWith(app.velthar.game.Coups.BACK)
        val takes = if (looksBack) null else check ?: app.velthar.game.Spells.castIn(action, profile)?.takeIf { data.settings.dice && s.learn.isBlank() && !action.startsWith("(") }?.let { app.velthar.game.Spells.check(it, s.messages) }
            ?: s.companionIds.mapNotNull(::character).let { app.velthar.game.Paws.sent(action, it) }?.takeIf { data.settings.dice && s.learn.isBlank() }?.let { (_, p, t) -> app.velthar.game.Paws.check(p, t, s.messages) }
        // Pen & paper: the sheet changes the throw, and the throw changes the sheet once the page is there.
        val byBook = PlayMode.of(data.settings) == PlayMode.YES && s.learn.isBlank() && !isSafety(action)
        val alone = !action.startsWith("(") && s.companionIds.mapNotNull { character(it) }.let { c -> val h = s.messages + ChatMessage("user", action); app.velthar.game.Embers.undisturbed(h, app.velthar.game.Grown.cast(profile, c, listOf(ChatMessage("system", s.hook)) + h)) }
        val bound = byBook && !alone
        val roll = thrown ?: takes?.let { if (bound) PenPaper.on(it, s.sheet) else it }?.let { ch -> s.laid.firstOrNull { it.action == action && it.roll.skill == ch.skill }?.roll?.let { r -> app.velthar.game.Checks.roll(ch, profile.skills, on = worn).copy(die = r.die) } ?: app.velthar.game.Checks.roll(ch, profile.skills, on = worn) }
            // A spark throws a second die and keeps the better one; the same move always finds the same second die.
            ?.let { r -> if (bound && s.sheet.spark && s.sheet.sparks > 0) r.copy(die = maxOf(r.die, kotlin.random.Random((s.id + s.messages.size + action).hashCode()).nextInt(1, 21))) else r }
        val ruled = if (bound) PenPaper.play(s.sheet, action, roll, s.id, s.messages.size) else if (byBook) PenPaper.close(s.sheet) else null
        val history = s.messages + ChatMessage("user", action, roll = roll)
        if (s.learn.isBlank()) limitTo(action, s.companionIds.mapNotNull(::character), s.messages)
        val heard = listOf(ChatMessage("system", s.hook)) + history   // what the adventure is about counts, too
        val storyEgg = EasterEggs.forStory(action, profile.unlocks)
        // One bag for the player: chats and stories share it. Older stories kept their own pack – merged once.
        if (!s.sharedBag) {
            val merged = s.state.inventory.filter { i -> profile.bag.none { Items.same(it, i) } }
            if (merged.isNotEmpty()) updateProfile { it.copy(inventory = it.bag + merged) }
        }
        val mine = toldBefore[storyId]?.takeIf { h -> h.all[h.at].turn.let { it.at == s.messages.size && it.action == action } }
        saveStory(s.copy(messages = history, options = emptyList(), turn = null, tellings = emptyList(), telling = 0, laid = if (s.turn == null) s.laid else emptyList(), lastPlayed = System.currentTimeMillis(), sharedBag = true))
        if (!action.startsWith("(")) sfx(if (roll != null && thrown == null) Sfx.DICE else Sfx.CHOICE)
        aiLaunch(tr("Der Erzähler schreibt – »${s.title}« …", "The narrator is writing – »${s.title}« …"), key = "story:$storyId") {
            try {
                // A new tale begins: what older ones of this world have changed for good is read off them once.
                if (s.messages.isEmpty()) app.velthar.game.Settled.unread(s, profile).forEach { old -> val f = readSettled(old); if (f.isNotEmpty()) story(old.id)?.let { saveStory(it.copy(state = it.state.copy(settled = app.velthar.game.Settled.merged(it.state.settled, f)))) } }
                val world = worlds.firstOrNull { it.id == s.worldId } ?: Prompts.BUILTIN_WORLDS.first()
                val comps = s.companionIds.mapNotNull { character(it) }
                val village = s.villageId?.let { vid -> profile.villages.firstOrNull { it.id == vid } }?.let { VillageGenerator.summarize(it) }
                val (loreBlock, given) = loreExcerpts(world, s, action)
                val lib = if (data.settings.useLibrary && !action.startsWith("(")) app.velthar.ai.Library.note(action, s.messages.lastOrNull { it.role == "assistant" }?.text.orEmpty()) else ""
                val spoken = app.velthar.game.Course.forTopic(s.learn).takeIf { s.learn.isNotBlank() }
                val planned = spoken?.let { nextDrill(it, history) }
                val check = spoken?.takeIf { !action.startsWith("(") }?.let { proofread(it, action) }
                val recall = if (action.startsWith("(")) "" else recallNote(history, s.summarizedCount, action, "Erzähler", header = "FRÜHER IN DIESER GESCHICHTE")
                val myBag = profile.bag
                val stateNow = s.state.copy(inventory = myBag)
                val guest = if (action.startsWith("(") || app.velthar.game.Embers.undisturbed(history, app.velthar.game.Grown.cast(profile, comps, heard)) || !Prompts.safetyNote(action, profile.filters.safeword).isEmpty()) null else app.velthar.game.Returns.due(s.copy(messages = history), profile)
                var offers = ""   // who proposes "truth or kiss" on this page
                var shuts = ""   // or "eyes shut"
                var rolls = ""   // or two dice
                var asks = ""   // or a dance
                var crowns = ""   // or an hour of orders
                var bill: Pair<app.velthar.game.Owe.Note, String>? = null   // or what the player once put in writing
                var dares = ""   // who asks for "whoever kisses first loses" on this page
                val dyn = ContextWindow.dynamic(s.summary, "ZUSTAND: " + Json.encodeToString(GameState.serializer(), stateNow.copy(
                    // Registers grow every session; the model only needs the recent ones each turn.
                    npcs = s.state.npcs.entries.toList().takeLast(12).associate { it.toPair() },
                    factions = s.state.factions.entries.toList().takeLast(6).associate { it.toPair() },
                    settled = emptyList(),      // said in words of its own, right below
                )) + app.velthar.game.Settled.note(s, profile, comps) +
                    " | BÖRSE: ${stateNow.gold} Gold | FÄHIGKEITEN: " + Skills.summary(profile.skills) +
                    (if (s.state.recentXp.isNotEmpty()) " | ZULETZT GEÜBT (lehrt kaum Neues): " + s.state.recentXp.takeLast(6).joinToString() else "") +
                    Claims.missing(action, myBag, emptyList()).first.takeIf { it.isNotEmpty() && !action.startsWith("(") }
                        ?.let { " | BESITZ-CHECK: Nicht im Gepäck des Spielers: ${it.joinToString()} – greift er danach, greift er ins Leere." }.orEmpty() +
                    (if (s.learn.isNotBlank()) app.velthar.game.Lessons.storyNote(s.learn, profile.vocab) else "") +
                    roll?.let { app.velthar.game.Checks.told(it) + app.velthar.game.Checks.turn(s.messages, it) }.orEmpty() + ruled?.note.orEmpty() + (if (alone) "" else app.velthar.game.Wonders.note(s)) + (if (s.learn.isBlank()) app.velthar.game.Spells.known(profile) + app.velthar.game.Spells.told(action, profile, roll) + app.velthar.game.PetMind.once(comps) + app.velthar.game.Paws.known(comps) + app.velthar.game.Paws.told(action, comps, roll) else "") + (if (s.learn.isNotBlank() || action.startsWith("(") || isSafety(action)) "" else app.velthar.game.Grown.cast(profile, comps, heard).let { app.velthar.game.Daydreams.tale(comps, it, history) + app.velthar.game.Camp.day(history, it, comps).ifEmpty { app.velthar.game.Embers.others(comps, it, history) } }) + another + app.velthar.game.Paths.note(s) + app.velthar.game.Journey.known(s) + app.velthar.game.Journey.clock(s) + app.velthar.game.Laws.note(s, action) + app.velthar.game.Dreams.note(s, comps.any { it.kindOf == Kind.PET }) + app.velthar.game.Coups.told(s, history, comps, myName.callName()) + app.velthar.game.Premise.note(s, history) + app.velthar.game.Premise.deed(action) + app.velthar.game.Misdeeds.note(s.id, history, action, roll) + app.velthar.game.Cults.tale(s, profile) + app.velthar.game.Villains.note(s.copy(state = stateNow, messages = history), profile, action.startsWith("(") || app.velthar.game.Embers.tender(history, app.velthar.game.Grown.cast(profile, comps, heard)) != app.velthar.game.Embers.At.NONE) + app.velthar.game.Intents.tale(s, action) + Prompts.STORY_REMINDER + Prompts.missing(stateNow) + app.velthar.game.Journey.pace(s.copy(state = stateNow), app.velthar.game.Embers.tender(history, app.velthar.game.Grown.cast(profile, comps, heard)), action) + (if (action.startsWith("(") || !Prompts.safetyNote(action, profile.filters.safeword).isEmpty() || app.velthar.game.Embers.undisturbed(history, app.velthar.game.Grown.cast(profile, comps, heard))) "" else app.velthar.game.Echoes.note(s.copy(messages = history)).ifEmpty { app.velthar.game.Returns.note(guest) }.ifEmpty { app.velthar.game.Finds.nudge(s) } + (if (s.learn.isNotBlank()) "" else app.velthar.game.Backbone.tale(comps, action, history.count { it.role == "assistant" }))) + (if (data.settings.dice && s.learn.isBlank() && !alone) app.velthar.game.Checks.REMIND else "") + Prompts.safetyNote(action, profile.filters.safeword) + app.velthar.game.Limits.note(comps) + (if (action.startsWith("(")) "" else app.velthar.game.Nights.withWhom(comps, history.takeLast(3).joinToString(" ") { it.text }).let { w -> app.velthar.game.Amends.note(history, comps) + app.velthar.game.Amends.theirs(history, comps) + app.velthar.game.Embers.habit(app.velthar.game.Embers.steered(app.velthar.game.Embers.staying(app.velthar.game.Embers.withTaste(app.velthar.game.Embers.note(history, app.velthar.game.Grown.cast(profile, if (w != null && app.velthar.game.Grown.family(w)) listOf(w) else comps, heard), hook = s.hook, again = mine?.all?.size ?: 0), profile.filters, w, history, s.sheet), pinned[storyId], steering[storyId], w?.name?.callName() ?: "die Figur"), steering[storyId], w?.name?.callName() ?: "die Figur"), steering[storyId], pinned[storyId], app.velthar.game.Grown.cast(profile, listOfNotNull(w), history), w, history) }) + recall + (if (action.startsWith("(") || isSafety(action)) "" else app.velthar.game.Tales.note(action, s.messages, profile, comps, except = storyId)) + (if (action.startsWith("(") || isSafety(action)) "" else app.velthar.game.Camp.note(history, app.velthar.game.Grown.cast(profile, comps, heard), comps)) + app.velthar.game.Asides.note(s, comps) + lib + (if (spoken != null) courseNote(s.learn, planned, action, check, story = true) else "") + (storyEgg?.let { " | GEHEIMER MOMENT (Easter Egg, spiel es voll aus, ohne es so zu nennen): ${it.prompt}" } ?: "") +
                    (if (loreBlock.isNotEmpty()) "\nWELTWISSEN-AUSZÜGE:\n$loreBlock" else "") + Grown.bar(heard) +
                    // Last, like in a chat: what counts in this one moment.
                    (if (app.velthar.game.Dreams.isDream(s) || s.learn.isNotBlank() || isSafety(action) || action.startsWith("(")) "" else app.velthar.game.Nights.near(comps, history)?.let { w -> val f = Grown.cast(profile, comps, heard)
                        app.velthar.game.Spot.page(history, f, w).ifEmpty { if (s.coup == null && storyId !in steering) bill = app.velthar.game.Owe.collects(history, f, w, System.currentTimeMillis(), w.name.callName())?.let { it to w.name.callName() }; bill?.let { app.velthar.game.Owe.collectNote(w, it.first, true) } ?: if (s.coup == null && storyId !in steering && app.velthar.game.Hold.dares(history, f, w, today(), w.name.callName())) { dares = w.name.callName(); app.velthar.game.Hold.dareNote(w, true) } else if (s.coup != null || storyId in steering) "" else if (app.velthar.game.Candor.offers(history, f, w, today(), w.name.callName())) { offers = w.name.callName(); app.velthar.game.Candor.offerNote(w, true) } else if (app.velthar.game.Blind.offers(history, f, w, today(), w.name.callName())) { shuts = w.name.callName(); app.velthar.game.Blind.offerNote(w, true) } else if (app.velthar.game.Tumble.offers(history, f, w, today(), w.name.callName())) { rolls = w.name.callName(); app.velthar.game.Tumble.offerNote(w, true) } else if (app.velthar.game.Waltz.offers(history, f, w, today(), w.name.callName())) { asks = w.name.callName(); app.velthar.game.Waltz.offerNote(w, true) } else if (app.velthar.game.Reign.offers(history, f, w, today(), w.name.callName())) { crowns = w.name.callName(); app.velthar.game.Reign.offerNote(w, true) } else app.velthar.game.Candor.recall(history, f, w, today(), w.name.callName()).ifEmpty { app.velthar.game.Nights.roadEcho(w, history, f, s.title) } } }.orEmpty()))
                val cameos = Templates.cameos(Templates.storyOf(s)?.id).filter { Templates.unlockKey(it.id) !in profile.unlocks }
                val sys = Prompts.narratorSystem(s, world, Grown.cast(profile, comps, heard), comps, playerCharacter, village, cameos, dice = data.settings.dice && s.learn.isBlank() && !alone, rules = bound)
                fun said(t: String) = if (s.learn.isNotBlank()) app.velthar.game.Course.unstar(t, spoken?.code, spoken?.let { courseBook(it.code) }) else t
                val window = Prompts.plainStops(ContextWindow.window(history, s.summarizedCount, historyWindow).filter { it.role != "image" }, profile.filters.safeword)
                    .map { if (it.role == "assistant") it.copy(text = said(it.text)).told() else Prompts.whoSays(it) }.let { app.velthar.game.Embers.staged(it, dyn, steering[storyId], "die Figur", pinned[storyId]) }.let { app.velthar.game.Retell.staged(it, another) }
                // Said at once and not only after a German page: that saves the second request.
                var parsed = OutputParser.parse(pipeline(story = true).run(sys, dyn + app.velthar.ai.Tongue.let { t -> if (s.learn.isBlank() && !t.german(action)) t.last else "" }, window, maxTokens + 300), stateNow)
                // "Entschuldige, das ist nicht möglich": the narrator must let it fail inside the story. One retry.
                if (outOfCharacter(parsed.text)) attempt {
                    OutputParser.parse(pipeline(story = true).run(sys, "$dyn | NEUER VERSUCH: Erzähle, wie der Versuch IN der Geschichte scheitert oder etwas kostet – ohne Entschuldigung, ohne Regeln zu erklären.", window, maxTokens + 300), stateNow)
                }?.takeIf { !outOfCharacter(it.text) }?.let { parsed = it }
                // An English game stays English, on a page as well as in a chat. A course teaches other tongues on purpose.
                app.velthar.ai.Tongue.let { t -> if (s.learn.isBlank() && t.wrong(parsed.text) && !t.german(action)) attempt { OutputParser.parse(pipeline(story = true).run(sys, dyn + t.last, window, maxTokens + 300), stateNow) }?.takeIf { !outOfCharacter(it.text) && it.text.isNotBlank() && !t.wrong(it.text) }?.let { parsed = it } }
                if (s.learn.isBlank()) parsed = parsed.copy(options = app.velthar.ai.Tongue.ours(parsed.options))
                // The same answer as some turns ago: one quiet retry, and the fresher of the two stays.
                (history + mine?.all.orEmpty().flatMap { it.pages }).filter { it.role == "assistant" }.map { it.text }.let { old -> val worn = app.velthar.game.Rhythm.copied(parsed.text, old)
                    if (worn >= app.velthar.game.Rhythm.TOO_MUCH) attempt { OutputParser.parse(pipeline(story = true).run(sys, "$dyn | NEUER VERSUCH: Das stand fast wörtlich schon auf einer früheren Seite. Erzähl, was JETZT als Nächstes geschieht, in neuen Sätzen.", window, maxTokens + 300), stateNow) }?.takeIf { !outOfCharacter(it.text) && app.velthar.game.Rhythm.copied(it.text, old) < worn }?.let { parsed = it } }
                if (parsed.text.isBlank()) throw LlmException(tr("Es kam nur eine leere Antwort zurück. Hol sie dir einfach noch einmal, das kostet nichts.", "Only an empty answer came back. Just fetch it again, that is free."))   // never an empty bubble
                bill?.let { (b, who) -> parsed = parsed.copy(text = app.velthar.game.Owe.collect(parsed.text, b, who)) }
                if (offers.isNotEmpty()) parsed = parsed.copy(text = app.velthar.game.Candor.offer(parsed.text, offers))
                else if (shuts.isNotEmpty()) parsed = parsed.copy(text = app.velthar.game.Blind.offer(parsed.text, shuts))
                else if (rolls.isNotEmpty()) parsed = parsed.copy(text = app.velthar.game.Tumble.offer(parsed.text, rolls))
                else if (crowns.isNotEmpty()) parsed = parsed.copy(text = app.velthar.game.Reign.offer(parsed.text, crowns))
                else if (asks.isNotEmpty()) parsed = parsed.copy(text = app.velthar.game.Waltz.offer(parsed.text, asks))
                else if (dares.isNotEmpty()) parsed = parsed.copy(text = app.velthar.game.Hold.shown(parsed.text, dares))
                else if (!app.velthar.game.Dreams.isDream(s) && s.learn.isBlank() && !isSafety(action) && !action.startsWith("(")) app.velthar.game.Nights.near(comps, history)?.let { w -> parsed = parsed.copy(text = app.velthar.game.Knows.shown(parsed.text, history, Grown.cast(profile, comps, heard), w, book = true)) }
                parsed = parsed.copy(text = said(app.velthar.game.Embers.thawedTale(history, profile, Grown.eyeLevel(profile, Grown.noChild(history, profile, app.velthar.ai.AsIf.told(app.velthar.ai.OnePerson.page(app.velthar.ai.Unguessed.crowd(parsed.text, profile.prefs.gender)))))).let { t -> if (app.velthar.game.Embers.tender(history, profile) == app.velthar.game.Embers.At.NONE) t else app.velthar.ai.Refrain.page(app.velthar.ai.OnlyYou.named(t), history.filter { it.role == "assistant" }.map { it.text }, action, s.companionIds.mapNotNull { character(it)?.name }, parsed.options) }), state = parsed.state?.let { it.copy(gold = app.velthar.ai.Told.gold(stateNow.gold, it.gold, action, parsed.text)) })
                if (!app.velthar.game.Dreams.isDream(s) && s.learn.isBlank()) app.velthar.game.Nights.near(comps, history)?.let { w -> parsed = parsed.copy(text = app.velthar.game.Waltz.closed(parsed.text, history, Grown.cast(profile, comps, heard), w, w.name.callName())); parsed = parsed.copy(text = app.velthar.game.Reign.shown(parsed.text, history, Grown.cast(profile, comps, heard), w, w.name.callName())) }
                noteProvider(); unpinAfter(storyId, history); steering.remove(storyId).let { k -> if (k == null) steered.remove(storyId) else steered[storyId] = k }
                notifyReply(s.title, parsed.text, storyId = storyId)
                if (s.learn.isNotBlank()) bookWords(s.learn, parsed.words, action)
                val drill = planned?.takeIf { app.velthar.game.Course.fits(courseBook(it.lang), it, parsed.text) }
                drill?.let(::meet)
                // XP with diminishing returns: practising the same skill turn after turn teaches less and less.
                val recent = s.state.recentXp.takeLast(6)
                val (granted, stale) = Skills.damp(roll?.takeIf { r -> parsed.xp.none { it.key.equals(r.skill, true) && it.value > 0 } }?.let { parsed.xp + (it.skill to 1) } ?: parsed.xp, recent)
                val sources = Lore.validSources(parsed.sources, given)
                val song = storySong(comps, parsed, action)
                if (data.settings.autoRead && !handsFree) speak(null, app.velthar.game.Finds.aloud(ChatMessage("assistant", parsed.text, paper = parsed.paper)), narrator = true, learn = s.learn, auto = true, roles = rolesOf(s))
                // The player's bag after this turn. Nothing leaves it unless someone talks about it, and what the
                // player buys or picks up goes to the player, not to the companion the narrator happened to book it on.
                var newBag = parsed.state?.inventory ?: myBag
                newBag = newBag + Items.removed(myBag, newBag).filterNot { Items.mentioned(action, it) || Items.mentioned(parsed.text, it) }
                val compFix = mutableMapOf<String, List<String>>()
                comps.forEach { ch ->
                    val after = parsed.companionItems.forName(ch.name) ?: return@forEach
                    val bought = Items.boughtByPlayer(action, ch.items, after, ch.name)
                    if (bought.isEmpty()) return@forEach
                    compFix[ch.id] = after.filterNot { a -> bought.any { Items.same(it, a) } }
                    newBag = newBag + bought.filter { b -> newBag.none { Items.same(it, b) } }
                }
                newBag = app.velthar.ai.Told.ownThings(newBag, myBag, comps.flatMap { it.items }, action, parsed.text)
                newBag = app.velthar.ai.Told.ownMagic(newBag, myBag, comps.flatMap { it.items })
                val dreamt = app.velthar.game.Dreams.isDream(s); if (dreamt) { newBag = myBag; compFix.clear() }   // one wakes up with what one had
                val bagGained = Items.added(myBag, newBag); val bagLost = Items.removed(myBag, newBag)
                val cur = story(storyId) ?: return@aiLaunch; val was = profile
                val here = (parsed.state ?: cur.state).let { st -> st.location.takeIf { it.isNotBlank() }?.let { Where(it, st.time, st.weather) } }
                val opens = (parsed.state ?: cur.state).let { app.velthar.game.Laws.opening(s, app.velthar.game.Journey.opening(s, app.velthar.game.Journey.act(s, it.act), it.beat), it.time) }
                saveStory(cur.copy(sheet = ruled?.sheet ?: cur.sheet,
                    messages = history.answered(cur.messages) + ChatMessage("assistant", parsed.text, parsed.thoughts, opens = opens, meGained = bagGained, meLost = bagLost, place = here, paper = parsed.paper, echo = app.velthar.game.Echoes.of(s.copy(messages = history), parsed.echo), known = app.velthar.game.Returns.of(guest, parsed.text),
                        bond = parsed.bond.filterValues { it != 0 },
                        sources = sources, xpGained = granted, xpStale = stale, rep = parsed.rep.filterValues { it != 0 },
                        milestone = parsed.storyMilestones.entries.firstOrNull()?.let { (n, m) -> "$n: $m" }, song = song?.id, drill = drill,
                        fix = if (check != null) check.fix else parsed.fix?.takeIf { s.learn.isNotBlank() }?.let { app.velthar.game.Lessons.parseFix(it, action, s.learn) }),
                    options = app.velthar.game.Journey.choices(parsed.options.take(4).map(app.velthar.game.Checks::unrolled), app.velthar.game.Embers.tender(history, app.velthar.game.Grown.cast(profile, comps, heard)), action).let { o -> whoIsMeant(o, comps, history + ChatMessage("assistant", parsed.text), app.velthar.game.Grown.cast(profile, comps, heard)) },
                    state = (parsed.state ?: cur.state).let { it.copy(act = app.velthar.game.Journey.act(s, it.act)) }.copy(inventory = newBag, recentXp = (recent + parsed.xp.filterValues { it > 0 }.keys + listOfNotNull(roll?.skill?.takeIf { r -> parsed.xp.none { it.key.equals(r, true) && it.value > 0 } })).takeLast(8)),
                ))
                storyMoment(storyId, s.state.location)
                // A night in an adventure counts too, if it is clear with whom.
                if (!dreamt && !isSafety(action)) app.velthar.game.Nights.withWhom(comps, parsed.text)?.let { w -> updateProfile { p -> val f = Grown.cast(p, comps, story(storyId)?.messages.orEmpty()); p.copy(characters = p.characters.map { c -> if (c.id != w.id) c else c.copy(nights = story(storyId)?.messages.orEmpty().let { all -> app.velthar.game.Nights.quit(app.velthar.game.Nights.wished(app.velthar.game.Nights.kept(c, all, f, place = here?.place.orEmpty(), why = app.velthar.game.Nights.book(s.title), book = app.velthar.game.Nights.book(s.title)), all, f, book = app.velthar.game.Nights.book(s.title)), all, f, s.hook, book = app.velthar.game.Nights.book(s.title)) }) }) } }
                if (!dreamt && s.learn.isBlank() && !isSafety(action) && !action.startsWith("(")) app.velthar.game.Nights.near(comps, history)?.let { w -> updateProfile { p -> val f = Grown.cast(p, comps, heard); p.copy(characters = p.characters.map { c -> if (c.id != w.id) c else c.copy(spotKnown = app.velthar.game.Spot.learned(c, f, history, true), holds = app.velthar.game.Hold.kept(c, f, history + ChatMessage("assistant", parsed.text), c.name.callName()), candid = app.velthar.game.Candor.learned(c, f, history + ChatMessage("assistant", parsed.text)), traced = app.velthar.game.Trace.kept(c, f, history + ChatMessage("assistant", parsed.text)), dice = app.velthar.game.Tumble.kept(c, f, history + ChatMessage("assistant", parsed.text)), owed = app.velthar.game.Owe.kept(c, f, history), danced = app.velthar.game.Waltz.kept(c, f, history + ChatMessage("assistant", parsed.text)), ruled = app.velthar.game.Reign.kept(c, f, history + ChatMessage("assistant", parsed.text)), blind = app.velthar.game.Blind.kept(c, f, history + ChatMessage("assistant", parsed.text)), wished = if (another.isEmpty()) app.velthar.game.Embers.wished(c, steered[storyId]) else c.wished, mineKnown = app.velthar.game.Spot.learnedMine(c, f, history), nights = app.velthar.game.Knows.learned(c, f, history)) }) } }
                if (!dreamt && Prompts.signal(action, profile.filters.safeword) == 3) app.velthar.game.Nights.withWhom(comps, history.filter { it.role == "assistant" }.takeLast(2).joinToString(" ") { it.text })?.let { w -> updateProfile { p -> val f = Grown.cast(p, comps, history); p.copy(characters = p.characters.map { c -> if (c.id != w.id) c else c.copy(nights = app.velthar.game.Nights.halted(c.nights, history, f, book = app.velthar.game.Nights.book(s.title))) }) } }
                // The model forgot the choices (or ran out of tokens): ask a helper for three, in the background.
                if (parsed.options.isEmpty()) suggestOptions(storyId)
                story(storyId)?.let { st ->
                    summarizeIfNeeded(st.messages, st.summary, st.summarizedCount, { story(storyId)?.messages.orEmpty() }) { sum, n ->
                        story(storyId)?.let { saveStory(it.copy(summary = sum, summarizedCount = n, state = it.state.copy(settled = app.velthar.game.Settled.merged(it.state.settled, app.velthar.game.Settled.harvest(sum))))) }
                    }
                }
                var skills = profile.skills
                granted.forEach { (k, v) -> skills = Skills.addXp(skills, k, s.worldId, v) }
                val levelled = skills.filter { n -> n.level > (profile.skills.firstOrNull { it.skill == n.skill && it.world == n.world }?.level ?: 0) }
                levelled.filter { it.level % 5 == 0 }.forEach { keepMemory("skill:${it.skill}:${it.level}", "✨", tr("${it.skill} ${it.level}!", "${it.skill} ${it.level}!"), app.velthar.stickers.Mood.COOL) }
                when {
                    levelled.isNotEmpty() -> celebrate("✨", levelled.joinToString { tr("${it.skill} Stufe ${it.level}", "${it.skill} level ${it.level}") }, Sfx.LEVEL_UP, big = true)
                    parsed.storyMilestones.isNotEmpty() || opens != null -> sfx(Sfx.MILESTONE)
                    parsed.bond.values.any { it >= 2 } -> sfx(Sfx.WARMER)
                    parsed.bond.values.any { it <= -2 } -> sfx(Sfx.COOLER)
                    else -> sfx(Sfx.PAGE)
                }
                val warmed = mutableListOf<String>()
                val storyNote = tr("aus »${s.title}« · ", "from \"${s.title}\" · ") + dayLabel()
                updateProfile { p ->
                    gainXp(p, 3).copy(skills = skills,
                        inventory = newBag,
                        songs = (p.songs + listOfNotNull(song)).takeLast(60),
                        itemNotes = Items.carryNotes(p.itemNotes, newBag) + bagGained.associateWith { storyNote },
                        characters = p.characters.map { ch ->
                        if (ch.id !in s.companionIds) return@map ch
                        // Model keys are names; accept "Pim" for "Pim" and "Erishti" for "Erishti Rabenhain".
                        fun <T> Map<String, T>.forChar() = entries.firstOrNull { it.key.equals(ch.name, true) || ch.name.startsWith(it.key + " ", true) }?.value
                        val ms = parsed.storyMilestones.forChar()?.takeIf { m -> ch.milestones.none { it.equals(m, true) || it.equals("$m (${s.title})", true) } }
                        val aff = (ch.affection + (parsed.bond.forChar() ?: 0)).coerceIn(-100, 100)
                        // Met in a story: they start texting you once you've grown close enough out there.
                        val opens = ch.dmLocked && aff >= DM_UNLOCK_AFFECTION
                        if (opens) warmed += ch.name
                        ch.copy(
                            // Out on an adventure with you: the map shows them there, not at their usual market stall.
                            scene = "in »${s.title}«" + ((parsed.state ?: cur.state).location.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                            sceneAt = System.currentTimeMillis(),
                            inventory = compFix[ch.id] ?: parsed.companionItems.forChar()?.takeIf { !dreamt } ?: ch.inventory,
                            affection = aff,
                            milestones = ch.milestones + listOfNotNull(ms?.let { "$it (${s.title})" }) +
                                listOfNotNull(tr("Schreibt dir jetzt", "Texts you now").takeIf { opens }),
                            dmLocked = ch.dmLocked && !opens,
                        )
                    })
                }
                story(storyId)?.let { saveStory(it.copy(turn = app.velthar.game.Retell.turn(was, profile, s, action, roll), marks = app.velthar.game.Paths.marked(s)).let { n -> app.velthar.game.Retell.joined(n, mine?.all.orEmpty()) }) }; if (toldBefore[storyId] === mine) toldBefore.remove(storyId)
                warmed.forEach { celebrate("💬", tr("${it.callName()} schreibt dir jetzt!", "${it.callName()} texts you now!"), Sfx.MILESTONE, big = true) }
                checkUnlocks(storyId)
                storyEgg?.let(::foundEgg)
            } finally { if (mine != null && toldBefore[storyId] === mine) putPageBack(storyId) }
        }
    }

    /** What the player suspects; nobody in the tale hears of it (game/Hunches.kt). */
    fun addHunch(storyId: String, text: String) { story(storyId)?.let { saveStory(app.velthar.game.Hunches.add(it, text)) } }
    /** The book had it wrong: it isn't final after all. */
    fun unsettle(storyId: String, fact: String) { story(storyId)?.let { saveStory(it.copy(state = it.state.copy(settled = it.state.settled - fact))) } }
    fun dropHunch(storyId: String, h: app.velthar.data.Hunch) { story(storyId)?.let { saveStory(app.velthar.game.Hunches.drop(it, h)) } }
    /** What is final after a tale (game/Settled.kt), read by a helper; nobody pays for it. */
    private suspend fun readSettled(s: Story): List<String> = attempt { app.velthar.game.Settled.answer(stripReasoning(router(Role.HELPER).complete(app.velthar.game.Settled.question(), listOf(ChatMessage("user", app.velthar.game.Endings.asked(s, emptyList()) + "\nLETZTE SEITE: " + s.ending?.text.orEmpty())), "low", 400))) }.orEmpty()
    /** The last page (game/Endings.kt). What the companions keep from it goes into their memory, so they can talk about it. */
    fun endStory(storyId: String) {
        val s = story(storyId) ?: return
        if (isWaiting("story:$storyId") || !app.velthar.game.Endings.may(s) || !spendMessage()) return
        aiLaunch(tr("Der Erzähler schreibt die letzte Seite …", "The narrator is writing the last page …"), key = "story:$storyId", paid = 1) { var written = false; try {
            val world = worlds.firstOrNull { it.id == s.worldId } ?: Prompts.BUILTIN_WORLDS.first(); val comps = s.companionIds.mapNotNull { character(it) }; val lost = app.velthar.game.Beyond.soughtIn(s)?.let { character(it) }?.takeIf { it.dead }
            val sys = app.velthar.game.Endings.prompt(s, world, comps.filter { it.id != lost?.id }, lost, app.velthar.game.Dreams.dreamer(s)?.let(::character)) + "\n" + Prompts.contentRules(limited(s, comps).filters); var told: app.velthar.game.Endings.Told? = null
            for (again in 0..1) { val raw = stripReasoning(router(Role.MAIN, story = true).complete(sys, listOf(ChatMessage("user", app.velthar.game.Endings.asked(s, profile.bag))), "low", if (s.hunches.isEmpty()) 1600 else 1850)); told = app.velthar.game.Endings.read(raw)?.copy(verdicts = app.velthar.game.Hunches.read(raw, s)); if (told != null) break }
            val e = told?.let { it.copy(epithet = app.velthar.game.Endings.unguessed(it.epithet, profile.prefs.gender)) } ?: throw IllegalStateException(tr("Die letzte Seite wollte nicht gelingen. Versuch es gleich noch einmal.", "The last page wouldn't come out right. Try again in a moment."))
            val final = e.settled.ifEmpty { readSettled(s.copy(ending = app.velthar.data.Ending(e.title, e.text))) }
            val cur = story(storyId) ?: return@aiLaunch; val first = !cur.ended; val dream = app.velthar.game.Dreams.isDream(cur)
            saveStory(cur.copy(tellings = emptyList(), telling = 0, ending = app.velthar.data.Ending(e.title, e.text, if (dream) "" else e.epithet, e.next, verdicts = e.verdicts), state = cur.state.copy(settled = app.velthar.game.Settled.merged(cur.state.settled, final)), ended = true, lastPlayed = System.currentTimeMillis())); written = true
            updateProfile { p -> p.copy(coins = p.coins + if (first) app.velthar.game.Endings.COINS + (if (cur.coup != null) app.velthar.game.Coups.haul(cur).coins else 0) else 0, characters = p.characters.map { ch -> if (ch.id !in cur.companionIds || ch.dead) ch else {
                val kept = tr("»${cur.title}« mit dem Spieler zu Ende erlebt (${e.title}). ", "Saw \"${cur.title}\" through to the end with the player (${e.title}). ") + e.memories.forName(ch.name).orEmpty(); val about = "»${cur.title}«"; val paths = app.velthar.game.Paths.of(cur, p.stories).map { it.title }
                ch.copy(memories = ch.memories.filterNot { m -> m.startsWith("$about mit dem Spieler zu Ende") || paths.any { m.startsWith("»$it« mit dem Spieler zu Ende") || m.startsWith("Saw \"$it\" through") } } + kept.trim()) } }) }
            // One of them brings it up on their own the next time they text.
            if (first) comps.filter { it.canDm && !it.dead && it.kind != Kind.PET && it.kind != Kind.CREATURE }.randomOrNull()?.let { who -> updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == who.id) it.copy(nextNudge = if (app.velthar.game.Dreams.isDream(cur)) app.velthar.game.Dreams.nudge(cur) else tr("Ich muss immer noch an »${cur.title}« denken. Du auch?", "I still keep thinking about \"${cur.title}\". Do you?")) else it }) } }
            if (lost != null) { updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == lost.id && it.dead) app.velthar.game.Beyond.back(it, cur, story(storyId)!!.ending!!, e.memories.forName(it.name).orEmpty()) else it }) }; keepMemory("beyond:$storyId", "🕯️", tr("${shortName(lost)} ist zurück", "${shortName(lost)} is back"), app.velthar.stickers.Mood.LOVE, lost) }
            notifyReply(cur.title, e.title, storyId = storyId)
            if (lost != null) celebrate("🕯️", tr("${shortName(lost)} atmet wieder", "${shortName(lost)} breathes again"), Sfx.MILESTONE, big = true) else celebrate(if (dream) "🌙" else "📖", tr("Ende: ${e.title}", "The end: ${e.title}") + if (first) " · +${app.velthar.game.Endings.COINS + (if (cur.coup != null) app.velthar.game.Coups.haul(cur).coins else 0)} 🪙" else "", Sfx.MILESTONE, big = true)
            if (first) keepMemory("ending:$storyId", if (dream) "🌙" else "📖", if (dream) e.title else e.epithet.ifBlank { e.title }, app.velthar.stickers.Mood.COOL)
        } finally { if (!written) giveBack(1) } }
    }
    /** Somebody the narrator made up becomes a person you can write to, and writes first. Costs a message; given back if it fails. */
    fun keepInTouch(storyId: String, name: String) { keepInTouch(story(storyId) ?: return, name, null) }
    /** [me]: what the player is called in an adventure with friends, null in one of their own. */
    fun keepInTouch(s: Story, name: String, me: String?) {
        val met = app.velthar.game.Met; val key = met.key(s.id, name)
        if (isWaiting(key) || name !in s.state.npcs || name in met.kept(s, profile)) return
        if (met.full(profile)) { error = tr("Du hältst schon zu ${met.MOST} Leuten aus Abenteuern Kontakt. Verabschiede dich erst von jemandem.", "You already stay in touch with ${met.MOST} people from adventures. Say goodbye to someone first."); return }
        if (!spendMessage()) return
        aiLaunch(tr("$name schreibt dir …", "$name is writing to you …"), key = key, paid = 1) { var there = false; try {
            val world = worlds.firstOrNull { it.id == s.worldId } ?: Prompts.BUILTIN_WORLDS.first(); val sys = met.prompt(s, world, name, Prompts.nameOf(profile, playerCharacter)) + "\n" + tableRules(); var got: app.velthar.game.Met.Read = app.velthar.game.Met.Read.Unreadable
            for (again in 0..1) { got = met.read(stripReasoning(router(Role.MAIN, story = true).complete(sys, listOf(ChatMessage("user", met.asked(s, name, me))), "low", 1700)), s, name); if (got !is app.velthar.game.Met.Read.Unreadable) break }
            when (val g = got) {
                is app.velthar.game.Met.Read.Ok -> { val c = g.person.who
                    if (me == null && story(s.id) == null || name in met.kept(s, profile) || !saveCharacter(c)) return@aiLaunch
                    there = true; saveChat(PrivateChat(c.id, listOf(ChatMessage("assistant", g.person.hello)))); notifyReply(c.name, g.person.hello, chatId = c.id)
                    celebrate(c.emoji, tr("${shortName(c)} hat dir geschrieben!", "${shortName(c)} wrote to you!"), Sfx.MILESTONE, big = true)
                    keepMemory("met:${c.id}", c.emoji, tr("${shortName(c)} bleibt in Kontakt", "${shortName(c)} stays in touch"), app.velthar.stickers.Mood.GREET, c) }
                app.velthar.game.Met.Read.TooYoung -> error = tr("$name ist noch zu jung für Briefe an Reisende. Im Abenteuer trefft ihr euch weiter.", "$name is too young to write to travellers. You still meet in the adventure.")
                app.velthar.game.Met.Read.Gone -> error = tr("Von $name kommt keine Antwort mehr. Manche bleiben in der Geschichte.", "No answer will come from $name. Some stay in the story.")
                app.velthar.game.Met.Read.Unreadable -> error = tr("$name ließ nichts von sich hören. Versuch es gleich noch einmal.", "$name didn't get back to you. Try again in a moment.")
            }
        } finally { if (!there) giveBack(1) } }
    }
    /** A quiet word with a companion while the scene waits. One message; it comes back if they said nothing. */
    fun whisper(storyId: String, charId: String, text: String) {
        val a = app.velthar.game.Asides; val s = story(storyId) ?: return; val c = a.mates(s, profile).firstOrNull { it.id == charId } ?: return; lit(text, s.messages, s.hook, road = true)?.let { return whisper(storyId, charId, it) }; val key = a.key(storyId, charId); val safe = isSafety(text)
        if (text.isBlank() || !a.may(s, profile) || isWaiting(key) || isWaiting("story:$storyId") || !(safe || spendMessage())) return
        sfx(Sfx.SEND)
        aiLaunch(tr("${shortName(c)} beugt sich zu dir …", "${shortName(c)} leans in …"), key = key, paid = if (safe) 0 else 1) { var there = false; try {
            val world = worlds.firstOrNull { it.id == s.worldId } ?: Prompts.BUILTIN_WORLDS.first(); val talk = Prompts.plainStops(a.talk(s, c, text), profile.filters.safeword)
            val sys = Prompts.asideSystem(c, s, world, Grown.cast(profile, listOf(c), s.messages + ChatMessage("user", text)), playerCharacter); val dyn = a.scene(s) + app.velthar.game.Eavesdrop.recall(s, c) + app.velthar.game.Laws.whisper(s) + Prompts.safetyNote(text, profile.filters.safeword) + Grown.bar(s.messages + ChatMessage("user", text)); var told = ""
            for (again in 0..1) { told = a.clean(stripReasoning(router(Role.MAIN, story = true).complete(sys, talk, "low", 900, dyn)), c); if (!outOfCharacter(told)) break; told = "" }
            noteProvider(); val cur = story(storyId) ?: return@aiLaunch
            told = Grown.eyeLevel(profile, Grown.noChild(s.messages, profile, told)); if (told.isBlank()) { error = tr("${shortName(c)} hat dich nicht gehört. Versuch es noch einmal.", "${shortName(c)} didn't hear you. Try again."); return@aiLaunch }
            there = true; saveStory(a.added(cur, Aside(charId, shortName(c), text, told, s.messages.size))); notifyReply(shortName(c), told, storyId = storyId); sfx(Sfx.RECEIVE)
            if (data.settings.autoRead && !handsFree) speak(c, told, auto = true)
        } finally { if (!there && !safe) giveBack(1) } }
    }
    /** Listens to what two companions say to each other about all this. Once per page, one message; it comes back if nobody spoke. */
    fun eavesdrop(storyId: String) {
        val e = app.velthar.game.Eavesdrop; val s = story(storyId) ?: return; val key = e.key(storyId)
        if (!e.may(s, profile) || isWaiting(key) || isWaiting("story:$storyId")) return; val (a, b) = e.pair(s, profile) ?: return; if (!spendMessage()) return
        val seen = e.noticed(kotlin.random.Random.nextInt(1, 21))
        aiLaunch(tr("Du hältst den Atem an …", "You hold your breath …"), key = key, paid = 1) { var there = false; try {
            val world = worlds.firstOrNull { it.id == s.worldId } ?: Prompts.BUILTIN_WORLDS.first(); var talk: List<app.velthar.data.TalkLine>? = null
            for (again in 0..1) { val raw = stripReasoning(router(Role.MAIN, story = true).complete(Prompts.eavesdropSystem(a, b, s, world, limited(s, listOf(a, b)), playerCharacter, seen), listOf(ChatMessage("user", tr("Was sagen sie zueinander?", "What do they say to each other?"))), "low", 1100, app.velthar.game.Asides.scene(s) + app.velthar.game.Laws.whisper(s)))
                talk = app.velthar.ai.Overheard.parse(Grown.eyeLevel(profile, raw), a, b)?.second?.takeIf { l -> l.none { outOfCharacter(it.text) } }; if (talk != null) break }
            noteProvider(); val cur = story(storyId) ?: return@aiLaunch
            val said = talk ?: run { error = tr("Es war zu leise. Versuch es noch einmal.", "It was too quiet. Try again."); return@aiLaunch }
            there = true; val heard = e.aside(s, a, b, said, seen); saveStory(app.velthar.game.Asides.added(cur, heard)); notifyReply(heard.name, heard.told, storyId = storyId); sfx(Sfx.RECEIVE)
            if (data.settings.autoRead && !handsFree && data.settings.voiceEngine != "online") listen(linesOf(heard))
        } finally { if (!there) giveBack(1) } }
    }
    /** Page [i] once more, seen by [charId]. One message; it comes back if nothing came of it. */
    fun seeThrough(storyId: String, i: Int, charId: String) {
        val e = app.velthar.game.Eyes; val s = story(storyId) ?: return; val key = e.key(storyId); val c = e.witnesses(s, profile).firstOrNull { it.id == charId } ?: return
        if (!e.may(s, profile, i) || e.seen(s, i, charId) != null || isWaiting(key) || !spendMessage()) return
        val page = s.messages[i]
        aiLaunch(tr("${shortName(c)} denkt zurück …", "${shortName(c)} thinks back …"), key = key, paid = 1) { var there = false; try {
            val world = worlds.firstOrNull { it.id == s.worldId } ?: Prompts.BUILTIN_WORLDS.first(); var told = ""
            for (again in 0..1) { told = app.velthar.game.Asides.clean(stripReasoning(router(Role.MAIN, story = true).complete(Prompts.eyesSystem(c, s, world, limited(s, listOf(c)), playerCharacter), listOf(ChatMessage("user", tr("Wie hast du das erlebt?", "How was that for you?"))), "low", 1000, e.scene(s, i))), c, app.velthar.game.Eyes.LONGEST); if (!outOfCharacter(told)) break; told = "" }
            noteProvider(); val cur = story(storyId) ?: return@aiLaunch; val at = cur.messages.indexOfFirst { it.time == page.time && it.text == page.text }
            told = Grown.noChild(cur.messages, profile, told)
            if (told.isBlank()) { error = tr("Der Blick verschwamm. Versuch es noch einmal.", "The view blurred. Try again."); return@aiLaunch }
            if (at < 0) return@aiLaunch   // the page was taken back meanwhile
            there = true; saveStory(app.velthar.game.Asides.added(cur, e.aside(c, at, told))); notifyReply(e.title(shortName(c)), told, storyId = storyId); sfx(Sfx.RECEIVE)
            if (data.settings.autoRead && !handsFree) speak(c, told, auto = true)
        } finally { if (!there) giveBack(1) } }
    }
    /** What was overheard, each in their own voice. */
    fun linesOf(a: Aside) = a.lines.mapNotNull { l -> val c = character(l.who) ?: return@mapNotNull null; Voice.spokenPart(l.text).takeIf { t -> t.any(Char::isLetterOrDigit) }?.let { app.velthar.ai.RadioPlay.Line(it, app.velthar.ai.RadioPlay.Role(c.name, NaturalVoice.voiceFor(c), who = c), a.told) } }
    /** What was searched for last, and the found place a chat or an adventure should open at. */
    var lastFind = ""
    var jump: Pair<String, Int>? = null
    /** The adventure that just grew out of the chat on screen: the chat opens it and clears this. */
    var ventured by mutableStateOf<String?>(null)
    /** What you talk about becomes an adventure for two. One message; it comes back if nothing came of it. */
    fun startVenture(charId: String) {
        val v = app.velthar.game.Venture; val c = character(charId) ?: return; val key = v.key(charId); val chat = chatFor(charId)
        if (c.dead || !v.may(chat.messages) || isWaiting(key) || isWaiting(charId) || !spendMessage()) return
        aiLaunch(tr("Ihr packt eure Sachen …", "You're packing your things …"), key = key, paid = 1) { var there = false; try {
            val home = Life.mapOf(c); val world = worlds.firstOrNull { it.id == home.id } ?: Prompts.BUILTIN_WORLDS.first(); var plan: app.velthar.game.Venture.Plan? = null
            for (again in 0..1) { plan = v.read(stripReasoning(router(Role.MAIN, story = true).complete(v.prompt(c, world, Grown.cast(profile, listOf(c), chat.messages).filters), listOf(ChatMessage("user", v.asked(c, chat, profile))), "low", 900))); if (plan != null) break }
            val p = plan ?: run { error = tr("Daraus wurde diesmal nichts. Versuch es gleich noch einmal.", "Nothing came of it this time. Try again in a moment."); return@aiLaunch }
            if (character(charId)?.dead != false) return@aiLaunch
            val s = v.story(p, c, world.id, profile.stories.map { it.title }, chat.messages); there = true; createStory(s); storyAction(s.id, tr("*Ich breche mit ${shortName(c)} auf.*", "*I set out with ${shortName(c)}.*"), charge = false)
            if (focus == charId) ventured = s.id else celebrate("🧭", tr("${shortName(c)} wartet: »${s.title}«", "${shortName(c)} is waiting: \"${s.title}\""), big = true)
        } finally { if (!there) giveBack(1) } }
    }
    /** Sets out to bring somebody back from the dead (game/Beyond.kt), with whoever travels with you. One message. */
    fun startBeyond(charId: String): String? { val c = character(charId)?.takeIf { it.dead } ?: return null; app.velthar.game.Beyond.running(profile, charId)?.let { return it.id }
        if (!spendMessage()) return null
        val s = app.velthar.game.Beyond.story(c, partner?.takeIf { it.kindOf != Kind.PET }, Life.mapOf(c).id.takeIf { id -> worlds.any { it.id == id } } ?: "velthar", profile.stories.map { it.title }); createStory(s); storyAction(s.id, storyStart(s), charge = false); return s.id }
    /** At a table, in court, in a game: a wink at most, and none at all as soon as somebody in this save isn't grown up. */
    private fun tableRules() = Prompts.contentRules(Grown.cast(profile, profile.characters.filter { Grown.young(it) }).filters.let { it.copy(romance = it.romance.coerceAtMost(1)) }) + app.velthar.ai.Tongue.last
    /** The player's limits for everything told about [s], what was said in it included. */
    private fun limited(s: Story, who: List<Character>) = Grown.cast(profile, who, listOf(ChatMessage("system", s.hook)) + s.messages)
    /** Follows somebody into tonight's dream (game/Dreams.kt). One message. */
    fun startDream(charId: String): String? { val d = app.velthar.game.Dreams; val c = character(charId) ?: return null; d.running(profile, charId)?.let { return it.id }
        if (!d.may(c, profile) || !spendMessage()) return null
        val lim = Grown.cast(profile, listOf(c), chatFor(charId).messages); val s = d.story(c, Life.mapOf(c).id.takeIf { id -> worlds.any { it.id == id } } ?: "velthar", profile.stories.map { it.title }, warm = d.warm(c, lim), wish = app.velthar.game.Embers.shared(lim.filters, c).randomOrNull()); createStory(s); storyAction(s.id, storyStart(s), charge = false); return s.id }
    /** Everybody sits down round the plan (game/Coups.kt). One message for the first round. */
    fun planCoup(target: String, ids: List<String>): Boolean { val e = app.velthar.game.Coups; val crew = app.velthar.game.AskAll.folk(profile).filter { it.id in ids }.take(e.MOST); if (crew.isEmpty() || app.velthar.game.CoupTargets.of(target) == null || isWaiting(e.TABLE)) return false
        if (!canSpend()) { spendMessage(); return false }
        val c = app.velthar.data.Coup(target, crew.map { it.id }, e.cast(crew)); updateProfile { it.copy(coup = c) }; return coupTalk(e.opening(c)) }
    /** You say something at the table, and they have opinions. One message; it comes back when nobody answered, and your words with it. */
    fun coupTalk(text: String): Boolean { val e = app.velthar.game.Coups; val c = profile.coup ?: return false; val said = text.trim().take(e.LONGEST); val crew = c.crew.mapNotNull(::character); val safe = isSafety(said); if (said.isEmpty() || crew.isEmpty() || isWaiting(e.TABLE) || !(safe || spendMessage())) return false
        val mine = app.velthar.data.TalkLine(e.ME, said); val now = c.copy(talk = c.talk + mine); updateProfile { it.copy(coup = now) }; sfx(Sfx.SEND)
        aiLaunch(tr("Am Tisch wird geplant …", "Plans are made at the table …"), key = e.TABLE, paid = if (safe) 0 else 1) { var there = false; try { val names = crew.map { it.name }; var lines = emptyList<app.velthar.data.TalkLine>(); var raw = ""
            val sys = e.system(now, crew, myName.callName(), { Prompts.compactSheet(it, profile) }, tableRules()) + Prompts.safetyNote(said, profile.filters.safeword); val talk = Prompts.plainStops(e.talk(now, crew), profile.filters.safeword)
            for (again in 0..1) { raw = stripReasoning(router(Role.MAIN).complete(sys, talk, "low", 1000)); lines = if ("<say" !in raw) emptyList() else GroupParser.parse(raw.substringBefore("<plan>"), names, names.first()).lines.mapNotNull { l -> crew.firstOrNull { it.name == l.speaker }?.let { app.velthar.data.TalkLine(it.id, l.text) } }.filter { !outOfCharacter(it.text) }.take(4); if (lines.isNotEmpty()) break }
            noteProvider(); if (lines.isEmpty()) { error = tr("Alle starren auf den Plan und schweigen. Versuch es noch einmal.", "Everybody stares at the plan and says nothing. Try again."); return@aiLaunch }
            there = true; updateProfile { p -> p.copy(coup = p.coup?.let { k -> if (k.target != c.target) k else k.copy(talk = (k.talk + lines).takeLast(60), notes = if (safe || k.notes.size >= e.NOTES) k.notes else k.notes + listOfNotNull(e.note(raw, k.notes))) }) }; sfx(Sfx.RECEIVE)
            if (data.settings.autoRead && !handsFree) lines.first().let { l -> speak(character(l.who), l.text, auto = true) }
        } finally { if (!there) { if (!safe) giveBack(1); updateProfile { p -> p.copy(coup = p.coup?.let { k -> k.copy(talk = k.talk.toMutableList().apply { val i = lastIndexOf(mine); if (i >= 0 && i == lastIndex) removeAt(i) }) }) }; if (said != e.opening(c)) draft(e.TABLE, said) } } }
        return true }
    fun giveCoupRole(r: app.velthar.game.Coups.Role, who: String) = updateProfile { p -> p.copy(coup = p.coup?.let { app.velthar.game.Coups.give(it, r, who) }) }
    fun dropCoupNote(n: String) = updateProfile { p -> p.copy(coup = p.coup?.let { it.copy(notes = it.notes - n) }) }
    fun dropCoup() { cancelFor(app.velthar.game.Coups.TABLE); draft(app.velthar.game.Coups.TABLE, ""); updateProfile { it.copy(coup = null) } }
    /** The talking is over. One message for the first scene. */
    fun startCoup(): String? { val e = app.velthar.game.Coups; val c = profile.coup ?: return null; val crew = c.crew.mapNotNull(::character).filter { !it.dead }; if (crew.isEmpty() || isWaiting(e.TABLE) || !spendMessage()) return null
        val s = e.story(c, crew, myName.callName(), profile.stories.map { it.title }); updateProfile { it.copy(coup = null) }; draft(e.TABLE, ""); createStory(s); storyAction(s.id, storyStart(s), charge = false); return s.id }
    // ---------------------------------------------------------------- Between two places (game/Embassies.kt)
    val ENVOY = "envoy:"
    private fun envoyFace(e: app.velthar.data.Envoy) = Character(id = ENVOY + e.name, name = e.name, tagline = e.job, emoji = e.face, look = e.face + " " + e.job, categories = mapOf("Kernkonzept" to e.brief))
    /** Everywhere there is somebody who could write to you: the villages you found and the cities. */
    fun parleyPlaces(): List<Destination> = app.velthar.game.Cities.ids(profile.filters.fsk).mapNotNull { app.velthar.game.Cities.of(it) } + profile.villages.takeLast(6).map { app.velthar.game.VillageTown.of(it) }
    fun parleyLetters() = app.velthar.game.Embassies.letters(parleyPlaces(), today(), System.currentTimeMillis())
    private fun parley(seed: Long, change: (app.velthar.data.Parley) -> app.velthar.data.Parley) = updateProfile { p -> p.copy(parley = p.parley?.let { if (it.seed == seed) change(it) else it }) }
    fun openParley(l: app.velthar.game.Embassies.Letter, mate: String) { cancelFor(app.velthar.game.Embassies.KEY); draft(app.velthar.game.Embassies.KEY, ""); updateProfile { it.copy(parley = app.velthar.game.Embassies.open(l, mate)) }; sfx(Sfx.PAGE) }
    fun closeParley() { cancelFor(app.velthar.game.Embassies.KEY); updateProfile { it.copy(parley = null) } }
    fun parleyRoom(room: String) { val g = profile.parley ?: return; if (!isWaiting(app.velthar.game.Embassies.KEY) && g.room != room) parley(g.seed) { it.copy(room = room) } }
    fun parleyDeal(point: Int, choice: Int) { val g = profile.parley ?: return; if (g.grade == null && !isWaiting(app.velthar.game.Embassies.KEY) && choice in app.velthar.game.Embassies.choices(g, point)) { parley(g.seed) { it.copy(deal = it.deal.mapIndexed { i, x -> if (i == point) choice else x }) }; sfx(Sfx.CHOICE) } }
    /** Who sits there: "a", "b" and whoever came along, if they are still about. */
    private fun parleyCast(g: app.velthar.data.Parley): Map<String, Character> = mapOf("a" to envoyFace(g.a), "b" to envoyFace(g.b)) + listOfNotNull(character(g.mate)?.takeIf { !it.dead }?.let { app.velthar.game.Embassies.MATE to it })
    private fun parleySaid(raw: String, cast: Map<String, Character>) = if ("<say" !in raw) emptyList() else GroupParser.parse(raw, cast.values.map { it.name }, cast.values.first().name, myName).lines.mapNotNull { l -> cast.entries.firstOrNull { it.value.name == l.speaker }?.let { it.key to l.text } }.filter { !outOfCharacter(it.second) }
    /** One thing you say to one of them or to both; one message, which comes back with the words when nobody answers. */
    fun parleyTalk(text: String): Boolean { val e = app.velthar.game.Embassies; val g = profile.parley ?: return false; val said = text.trim().take(e.LONGEST); if (said.isEmpty() || !e.mayTalk(g) || isWaiting(e.KEY)) return false; val safe = isSafety(said); if (!(safe || spendMessage())) return false
        sfx(Sfx.SEND)
        aiLaunch(tr("Man überlegt …", "They are thinking …"), key = e.KEY, paid = if (safe) 0 else 1) { var there = false; try { val all = parleyCast(g); val cast = all.filterKeys { it == e.MATE || g.room == e.ALL || it == g.room }; val mate = all[e.MATE]; var raw = ""; var lines = emptyList<Pair<String, String>>()
            val sys = e.system(g, myName.callName(), mate, { Prompts.compactSheet(it, profile) }, tableRules()) + Prompts.safetyNote(said, profile.filters.safeword); val talk = Prompts.plainStops(e.talk(g, said, all.mapValues { it.value.name }), profile.filters.safeword)
            for (again in 0..1) { raw = stripReasoning(router(Role.MAIN).complete(sys, talk, "low", 900)); lines = parleySaid(raw, cast).take(5); if (lines.any { it.first != e.MATE }) break; lines = emptyList() }
            noteProvider(); if (lines.isEmpty()) { error = tr("Niemand hat geantwortet. Versuch es noch einmal.", "Nobody answered. Try again."); return@aiLaunch }
            there = true; val answer = lines.map { app.velthar.data.ParleySaid(g.room, it.first, it.second) }
            // Whoever stops the game for real is not negotiating.
            parley(g.seed) { k -> if (safe) k.copy(said = k.said + app.velthar.data.ParleySaid(g.room, e.ME, said) + answer) else e.talked(k, e.mark(raw), said, answer) }; sfx(Sfx.RECEIVE)
        } finally { if (!there) { if (!safe) giveBack(1); draft(e.KEY, said) } } }
        return true }
    /** You put the treaty on the table. Whether they sign is settled; one message for how it goes, and without one it is short. */
    fun offerTreaty() { val e = app.velthar.game.Embassies; val was = profile.parley ?: return; if (was.grade != null || isWaiting(e.KEY)) return; val g = e.offered(was); val over = g.grade != null; val grade = g.grade ?: -1; val coins = if (grade <= 0 || profile.parleyDay == today()) 0 else grade * 20
        updateProfile { p -> (if (over) gainXp(p, 6 + grade * 6) else p).let { q -> q.copy(parley = g, coins = q.coins + coins, parleyDay = if (coins > 0) today() else q.parleyDay, treaties = if (over) (q.treaties + e.done(g)).takeLast(40) else q.treaties,
            characters = if (!over) q.characters else q.characters.map { c -> if (c.id != g.mate) c else c.copy(affection = (c.affection + 3).coerceAtMost(100), memories = c.memories + tr("Wir waren zusammen als Gesandte bei ${g.a.town} und ${g.b.town}. Ergebnis: ${e.gradeName(grade)}.", "We went as envoys to ${g.a.town} and ${g.b.town} together. Result: ${e.gradeName(grade)}.")) }) } }; sfx(Sfx.PAGE)
        fun end(scene: List<app.velthar.data.TalkLine>) { parley(g.seed) { k -> if (over) k.copy(scene = scene) else k.copy(room = e.ALL, said = k.said + scene.map { app.velthar.data.ParleySaid(e.ALL, it.who, it.text) }) }
            if (over) { celebrate(if (grade > 0) "📜" else "🕯️", e.gradeName(grade) + if (coins > 0) tr(" · +$coins Münzen", " · +$coins coins") else "", if (grade > 0) Sfx.LEVEL_UP else Sfx.COOLER, big = true); if (grade >= 2) keepMemory("treaty:${g.seed}", "📜", tr("Frieden zwischen ${g.a.town} und ${g.b.town}", "Peace between ${g.a.town} and ${g.b.town}"), app.velthar.stickers.Mood.PARTY) } }
        if (!canSpend()) { end(e.plain(g)); return }
        aiLaunch(tr("Sie lesen den Vertrag …", "They are reading the treaty …"), key = e.KEY) { var scene = e.plain(g); try { val cast = parleyCast(g)
            val raw = try { stripReasoning(router(Role.MAIN).complete(e.reading(g, myName.callName(), cast[e.MATE], { Prompts.compactSheet(it, profile) }, tableRules()), listOf(ChatMessage("user", e.lays())), "low", 1200)) } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (_: Exception) { "" }
            val lines = parleySaid(raw, cast).take(7).map { app.velthar.data.TalkLine(it.first, it.second) }; if (lines.size >= 3 && listOf("a", "b").all { id -> lines.any { it.who == id } }) { spendMessage(); scene = listOf(app.velthar.data.TalkLine(e.ME, e.lays())) + lines } } finally { end(scene) } } }

    // ---------------------------------------------------------------- In court (game/Trials.kt)
    /** Hands out the parts: your people first, whoever passes by for the rest. [accused]: one of yours, or "me". Costs nothing. */
    fun openTrial(charge: String, own: String, accused: String, defend: Boolean, seed: Long = System.currentTimeMillis()): Boolean { val e = app.velthar.game.Trials; val r = kotlin.random.Random(seed); val words = own.trim().take(e.OWN_LONGEST)
        if (app.velthar.game.Charges.of(charge) == null && words.length < 8) return false; val a = if (accused == e.ME) null else character(accused) ?: return false
        val need = 2 + e.JURY; val names = mutableSetOf(a?.let { shortName(it) } ?: myName.callName(), myName.callName()); val mine = wolfFolk().filter { it.id != accused }.shuffled(r).filter { names.add(shortName(it)) }.take(need)
        // Somebody of yours should be left to be called as a witness.
        val cast = if (wolfFolk().size - (if (a != null) 1 else 0) > need) mine else mine.dropLast(if (mine.size > 3) 1 else 0); names.removeAll((mine - cast.toSet()).map { shortName(it) }.toSet())
        val more = app.velthar.data.Guests.ALL.filter { g -> profile.characters.none { it.fromTemplate == g.t.id } && Templates.companion(g.t.id)?.kind != Kind.PET }.shuffled(r).filter { names.add(it.t.name.callName()) }.take(need - cast.size)
        val all = (cast.map { it.id to shortName(it) } + more.map { "guest:${it.t.id}" to it.t.name.callName() }).shuffled(r); if (all.size < need) return false
        cancelFor(e.KEY); draft(e.KEY, ""); updateProfile { it.copy(trial = app.velthar.data.TrialGame(charge, if (app.velthar.game.Charges.of(charge) == null) words else "", seed, defend || a == null, accused, all[0].first, all[1].first, all.drop(2).map { x -> x.first }, all.toMap() + (accused to (a?.let { x -> shortName(x) } ?: myName.callName())))) }; sfx(Sfx.PAGE); return true }
    private fun trial(seed: Long, change: (app.velthar.data.TrialGame) -> app.velthar.data.TrialGame) = updateProfile { p -> p.copy(trial = p.trial?.let { if (it.seed == seed) change(it) else it }) }
    fun closeTrial() { cancelFor(app.velthar.game.Trials.KEY); updateProfile { it.copy(trial = null) } }
    private fun inCourt(g: app.velthar.data.TrialGame) = (listOf(g.judge, g.other) + g.jury + g.accused).filter { it != app.velthar.game.Trials.ME }.mapNotNull { id -> wolfFace(id)?.let { id to it } }.toMap()
    /** What was said, each line with who said it. */
    private fun heardIn(raw: String, cast: Map<String, Character>) = if ("<say" !in raw) emptyList() else GroupParser.parse(raw, cast.values.map { it.name }, cast.values.first().name, myName).lines.mapNotNull { l -> cast.entries.firstOrNull { it.value.name == l.speaker }?.let { it.key to l.text } }.filter { !outOfCharacter(it.second) }
    /** One plea, one message; it comes back with the words when the court stays silent. */
    fun plead(text: String, exhibit: Int? = null, witness: String? = null, objection: Boolean = false): Boolean { val e = app.velthar.game.Trials; val g = profile.trial ?: return false; val said = text.trim().take(e.LONGEST); val w = witness?.let { id -> e.witnesses(g, profile.characters.filter { !it.isPlayer && !it.dead }).firstOrNull { it.id == id } ?: return false }
        if (said.isEmpty() || g.won != null || e.ready(g) || isWaiting(e.KEY) || exhibit != null && !e.mayShow(g, exhibit) || objection && !e.mayObject(g)) return false; val safe = isSafety(said); if (!(safe || spendMessage())) return false
        val mine = app.velthar.data.TrialSaid(e.ME, said, exhibit, witness, objection); sfx(if (objection) Sfx.CHOICE else Sfx.SEND)
        aiLaunch(tr("Der Saal hört zu …", "The court is listening …"), key = e.KEY, paid = if (safe) 0 else 1) { var there = false; try { val cast = inCourt(g) + listOfNotNull(w?.let { it.id to it }); var raw = ""; var lines = emptyList<Pair<String, String>>()
            val sys = e.system(g, cast, myName.callName(), mine, w, { Prompts.compactSheet(it, profile) }, tableRules()) + Prompts.safetyNote(said, profile.filters.safeword); val talk = Prompts.plainStops(e.talk(g, mine, w?.let { shortName(it) }), profile.filters.safeword)
            for (again in 0..1) { raw = stripReasoning(router(Role.MAIN).complete(sys, talk, "low", 1000)); lines = heardIn(raw, cast).take(6); if (lines.isNotEmpty()) break }
            noteProvider(); if (lines.isEmpty()) { error = tr("Im Saal hat niemand etwas verstanden. Versuch es noch einmal.", "Nobody in court caught that. Try again."); return@aiLaunch }
            there = true; val answer = lines.map { app.velthar.data.TrialSaid(it.first, it.second) }
            // Whoever stops the game for real is not pleading: nothing counts, nothing moves.
            trial(g.seed) { k -> if (safe) k.copy(said = k.said + mine + answer) else e.pleaded(k, e.mark(raw), mine, answer).let { n -> if (w == null) n else n.copy(names = n.names + (w.id to shortName(w))) } }; sfx(Sfx.RECEIVE)
        } finally { if (!there) { if (!safe) giveBack(1); draft(e.KEY, said) } } }
        return true }
    /** The jury votes. How it goes is settled by then; one message for the scene, and without one it is a short one. */
    fun hearVerdict() { val e = app.velthar.game.Trials; val was = profile.trial ?: return; if (was.won != null || !e.ready(was) || isWaiting(e.KEY)) return
        val won = e.wins(was); val g = was.copy(won = won); val coins = if (profile.trialDay == today()) 0 else if (won) 40 else 10; val out = e.convicted(g); val cast = inCourt(g); val who = if (g.accused == e.ME) myName.callName() else e.name(g, g.accused)
        val told = tr("Wir standen zusammen vor Gericht: „${e.title(g)}“. ${myName.callName()} hat ${if (g.defend) "verteidigt" else "angeklagt"}, und $who wurde ${e.result(g)}.", "We were in court together: \"${e.title(g)}\". ${myName.callName()} ${if (g.defend) "defended" else "accused"}, and $who was found ${e.result(g)}.")
        fun end(scene: List<app.velthar.data.TalkLine>) { trial(g.seed) { it.copy(scene = scene) }; celebrate("⚖️", (if (won) tr("Prozess gewonnen", "Case won") else tr("Prozess verloren", "Case lost")) + if (coins > 0) tr(" · +$coins Münzen", " · +$coins coins") else "", if (won) Sfx.LEVEL_UP else Sfx.COOLER, big = true) }
        updateProfile { p -> gainXp(p, if (won) 15 else 8).let { q -> q.copy(trial = g, coins = q.coins + coins, trialDay = today(), trialsDone = (q.trialsDone + e.done(g)).takeLast(60), characters = q.characters.map { c -> if (c.id !in cast) c else c.copy(affection = (c.affection + if (c.id == g.accused) (if (out) 0 else 4) else 2).coerceAtMost(100), memories = c.memories + told) }) } }; sfx(Sfx.SECRET)
        if (won) keepMemory("trial:${g.seed}", "⚖️", tr("Vor Gericht gewonnen: ${e.title(g)}", "Won in court: ${e.title(g)}"), app.velthar.stickers.Mood.PARTY)
        if (!canSpend()) { end(e.plain(g)); return }
        aiLaunch(tr("Die Geschworenen beraten …", "The jury is out …"), key = e.KEY) { var scene = e.plain(g); try {
            val raw = try { stripReasoning(router(Role.MAIN).complete(e.verdict(g, cast, myName.callName(), { Prompts.compactSheet(it, profile) }, tableRules()), e.talk(g.copy(said = g.said.takeLast(12)), app.velthar.data.TrialSaid(e.ME, e.last(g)), null), "low", 1200)) } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (_: Exception) { "" }
            val lines = heardIn(raw, cast).take(7).map { app.velthar.data.TalkLine(it.first, it.second) }
            if (lines.size >= 3 && lines.any { it.who == g.judge }) { spendMessage(); scene = listOf(app.velthar.data.TalkLine(e.ME, e.last(g))) + lines } } finally { end(scene) } } }

    // ---------------------------------------------------------------- A case (game/Cases.kt)
    /** Your people take the parts; if there are fewer than five, somebody passing by plays along. Costs nothing. */
    fun openCase(id: String, ids: List<String>, seed: Long = System.currentTimeMillis()): Boolean { val e = app.velthar.game.Cases; if (app.velthar.game.CaseFiles.of(id) == null) return false; val r = kotlin.random.Random(seed)
        val mine = wolfFolk().filter { it.id in ids }.take(e.SUSPECTS); val names = mine.map { shortName(it) }.toMutableSet()
        val more = app.velthar.data.Guests.ALL.filter { g -> profile.characters.none { it.fromTemplate == g.t.id } }.shuffled(r).filter { names.add(it.t.name.callName()) }.take(e.SUSPECTS - mine.size)
        val cast = (mine.map { app.velthar.data.CaseWho(it.id, shortName(it)) } + more.map { app.velthar.data.CaseWho("guest:${it.t.id}", it.t.name.callName()) }).shuffled(r); if (cast.size < e.SUSPECTS) return false
        cancelFor(e.KEY); updateProfile { it.copy(case = e.open(id, cast, seed)) }; sfx(Sfx.SECRET); return true }
    private fun case(change: (app.velthar.data.CaseGame) -> app.velthar.data.CaseGame) = updateProfile { p -> p.copy(case = p.case?.let(change)) }
    /** Searches one spot. What lies there, or null for nothing. */
    fun lookFor(spot: Int): String? { val e = app.velthar.game.Cases; val g = profile.case ?: return null; if (!e.may(g, spot)) return null; val hit = e.hidden(g)[spot]; case { e.look(it, spot) }; sfx(if (hit != null) Sfx.SECRET else Sfx.PAGE); return hit }
    fun tieThread(clue: String, who: Int?) { sfx(Sfx.CHOICE); case { app.velthar.game.Cases.tie(it, clue, who) } }
    fun closeCase() { cancelFor(app.velthar.game.Cases.KEY); updateProfile { it.copy(case = null) } }
    /** One question, perhaps with a find on the table. One message; it comes back, and the words with it, when nobody answered. */
    fun askSuspect(i: Int, text: String, clue: String? = null): Boolean { val e = app.velthar.game.Cases; val g = profile.case ?: return false; val c = g.cast.getOrNull(i)?.let { wolfFace(it.id) } ?: return false; val said = text.trim().take(e.LONGEST); val safe = isSafety(said)
        if (said.isEmpty() && clue == null || clue != null && clue !in e.found(g) || g.accused >= 0 || isWaiting(e.KEY) || !(safe || spendMessage())) return false
        val mine = app.velthar.data.CaseSaid(true, said, clue); case { it.copy(talk = it.talk + (i to (it.talk[i].orEmpty() + mine))) }; sfx(Sfx.SEND)
        aiLaunch(tr("${g.cast[i].name} überlegt …", "${g.cast[i].name} is thinking …"), key = e.KEY, paid = if (safe) 0 else 1) { var there = false; try { var raw = ""; var words = ""
            val sys = e.system(g, i, c, myName.callName(), Prompts.compactSheet(c, profile), tableRules(), clue) + Prompts.safetyNote(said, profile.filters.safeword); val talk = Prompts.plainStops(e.talk(g, i, mine), profile.filters.safeword)
            for (again in 0..1) { raw = stripReasoning(router(Role.MAIN).complete(sys, talk, "low", 700)); words = e.clean(raw); if (words.isNotBlank() && !outOfCharacter(words)) break; words = "" }
            noteProvider(); if (words.isBlank()) { error = tr("${g.cast[i].name} schweigt beharrlich. Versuch es noch einmal.", "${g.cast[i].name} says nothing at all. Try again."); return@aiLaunch }
            there = true; case { k -> if (k.seed != g.seed) k else e.answered(k.copy(talk = k.talk + (i to k.talk[i].orEmpty().dropLastWhile { it.me })), i, mine, if (safe) "" else raw, words) }; sfx(Sfx.RECEIVE)
            if (data.settings.autoRead && !handsFree) speak(c, words, auto = true)
        } finally { if (!there) { if (!safe) giveBack(1); case { k -> if (k.seed != g.seed) k else k.copy(talk = k.talk + (i to k.talk[i].orEmpty().dropLastWhile { it.me })) }; if (said.isNotEmpty()) draft(e.KEY + i, said) } } }
        return true }
    /** Everybody is called together. What comes of it is settled at once; one message for the scene, and without one it is a short scene. */
    fun accuse(i: Int) { val e = app.velthar.game.Cases; val was = profile.case ?: return; if (was.accused >= 0 || i !in was.cast.indices || isWaiting(e.KEY)) return
        val g = was.copy(accused = i); val grade = e.grade(g); val coins = if (profile.caseDay == today()) 0 else grade.coins; val there = g.cast.map { it.id }.toSet(); val f = e.file(g)!!; val won = grade != app.velthar.game.Cases.Grade.WRONG
        val told = tr("Wir haben einen Krimiabend gespielt: „${f.title}“. Es war ${e.name(g, g.culprit)}, und ${myName.callName()} hat ${if (won) "es herausgefunden" else "die falsche Person angeklagt"}.", "We played an evening of crime: \"${f.title}\". It was ${e.name(g, g.culprit)}, and ${myName.callName()} ${if (won) "worked it out" else "accused the wrong person"}.")
        fun end(scene: List<app.velthar.data.TalkLine>) { case { k -> if (k.seed != g.seed) k else k.copy(scene = scene) }; celebrate(grade.emoji, grade.title + if (coins > 0) tr(" · +$coins Münzen", " · +$coins coins") else "", if (won) Sfx.LEVEL_UP else Sfx.COOLER, big = true) }
        updateProfile { p -> gainXp(p, if (won) 15 else 8).let { q -> q.copy(case = g, coins = q.coins + coins, caseDay = today(), casesDone = (q.casesDone + e.done(g)).takeLast(60), characters = q.characters.map { c -> if (c.id !in there) c else c.copy(affection = (c.affection + 2).coerceAtMost(100), memories = c.memories + told) }) } }; sfx(Sfx.SECRET)
        if (won) keepMemory("case:${g.seed}", "🕵️", tr("Fall gelöst: ${f.title}", "Case solved: ${f.title}"), app.velthar.stickers.Mood.PARTY)
        val cast = g.cast.mapNotNull { wolfFace(it.id) }; if (!canSpend() || cast.size < g.cast.size) { end(e.plain(g)); return }
        aiLaunch(tr("Alle versammeln sich …", "Everybody gathers …"), key = e.KEY) { var scene = e.plain(g); try { val names = cast.map { it.name }
            val raw = try { stripReasoning(router(Role.MAIN).complete(e.finale(g, cast, myName.callName(), { Prompts.compactSheet(it, profile) }, tableRules()), listOf(ChatMessage("user", e.last(g, myName))), "low", 1200)) } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (_: Exception) { "" }
            val lines = if ("<say" !in raw) emptyList() else GroupParser.parse(raw, names, names.first()).lines.mapNotNull { l -> cast.indexOfFirst { it.name == l.speaker }.takeIf { it >= 0 }?.let { app.velthar.data.TalkLine(g.cast[it].id, l.text) } }.filter { !outOfCharacter(it.text) }.take(7)
            if (lines.size >= 2) { spendMessage(); scene = listOf(app.velthar.data.TalkLine(e.ME, e.last(g, myName))) + e.closed(g, lines) } } finally { end(scene) } } }
    fun reopenStory(storyId: String) { story(storyId)?.let { saveStory(it.copy(ending = null)) } }
    /** Another path from page [page] on; the old adventure stays as it is. */
    fun forkStory(storyId: String, page: Int): String? { val n = story(storyId)?.let { app.velthar.game.Paths.fork(it, page, profile.stories) } ?: return null
        stopSpeaking(); createStory(n); sfx(Sfx.PAGE); if (n.options.isEmpty()) suggestOptions(n.id); return n.id }
    fun startSequel(storyId: String): String? { val s = story(storyId)?.takeIf { it.ending != null } ?: return null; val n = app.velthar.game.Endings.sequel(s).let { it.copy(tags = it.tags - GROUP_TAG) }
        profile.stories.firstOrNull { it.title == n.title && it.worldId == n.worldId }?.let { return it.id }
        createStory(n); storyAction(n.id, storyStart(n), charge = false); return n.id }

    /** Model keys are names: "Pim" for "Pim", "Erishti" for "Erishti Rabenhain". */
    private fun <T> Map<String, T>.forName(name: String) = entries.firstOrNull { it.key.equals(name, true) || name.startsWith(it.key + " ", true) }?.value

    /** Three choices from a cheap helper when the narrator wrote none. Dropped if the story moved on meanwhile. */
    /** "Ich küsse dich" among the choices of a page: while two are close, the name of the other one stands there. */
    private fun whoIsMeant(options: List<String>, comps: List<Character>, pages: List<ChatMessage>, p: Profile): List<String> = if (app.velthar.game.Embers.tender(pages.filter { it.role != "image" }, p) == app.velthar.game.Embers.At.NONE) options
        else app.velthar.game.Nights.near(comps, pages)?.let { c -> options.map { app.velthar.game.Address.named(it, c.name.callName(), Prompts.genderOf(c)) } } ?: options
    private fun suggestOptions(storyId: String) = viewModelScope.launch {
        val s = story(storyId) ?: return@launch
        val last = s.messages.lastOrNull()?.takeIf { it.role == "assistant" } ?: return@launch
        try {
            val raw = router(Role.UTILITY).complete(
                "Du hilfst bei einem Text-Rollenspiel auf ${Prompts.LANG}. Lies die letzte Szene und schlage GENAU 3 klar verschiedene nächste Handlungen des Spielers vor, " +
                    "in Ich-Form, je max. 10 Wörter: eine mutige, eine vorsichtige, eine soziale. Antworte nur mit drei Zeilen, jede beginnend mit \"OPTION: \".",
                listOf(ChatMessage("user", last.text.takeLast(1500))), "low", 160,
            )
            val opts = OutputParser.parse(stripReasoning(raw), s.state).options.take(3)
            val cur = story(storyId) ?: return@launch
            if (opts.size >= 2 && cur.options.isEmpty() && cur.messages.lastOrNull()?.time == last.time) saveStory(cur.copy(options = cur.companionIds.mapNotNull { character(it) }.let { cs -> whoIsMeant(opts, cs, cur.messages, app.velthar.game.Grown.cast(profile, cs, listOf(ChatMessage("system", cur.hook)) + cur.messages)) }))
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
    }

    /**
     * Companions you meet in a story: after a few turns (and once the narrator has brought them in) they join
     * you – and this story. What happened between you so far (the narrator's "bond" for their name) is their
     * starting affection. People start as strangers who don't text yet; pets and creatures just move in.
     */
    private fun checkUnlocks(storyId: String) {
        val s = story(storyId) ?: return
        val turns = s.messages.count { it.role == "user" && !it.text.startsWith("(") }
        if (turns < UNLOCK_TURNS) return
        val met = Templates.cameos(Templates.storyOf(s)?.id).filter { t ->
            Templates.unlockKey(t.id) !in profile.unlocks && profile.characters.none { it.fromTemplate == t.id } &&
                (turns >= UNLOCK_TURNS * 2 || s.messages.any { m -> m.role == "assistant" && m.text.contains(t.name.callName(), true) })
        }
        met.forEach { t ->
            val short = t.name.callName()
            val bond = s.messages.sumOf { m -> m.bond.entries.filter { it.key.equals(t.name, true) || it.key.equals(short, true) }.sumOf { it.value } }
            val c = t.toCharacter().copy(
                affection = (5 + bond * 2).coerceIn(-30, 40), metIn = s.title, kind = t.kind,
                categories = t.categories + (Origins.ORIGIN to tr("In der Story »${s.title}« kennengelernt", "Met in the story \"${s.title}\"")),
                dmLocked = t.kind == Kind.HUMAN && 5 + bond * 2 < DM_UNLOCK_AFFECTION,
                milestones = listOf(tr("Kennengelernt in »${s.title}«", "Met in \"${s.title}\"")),
            )
            updateProfile { p ->
                p.copy(unlocks = p.unlocks + Templates.unlockKey(t.id), characters = p.characters + c,
                    stories = p.stories.map { if (it.id == storyId) it.copy(companionIds = it.companionIds + c.id) else it })
            }
            celebrate(t.emoji, tr("$short schließt sich dir an!", "$short joins you!"), Sfx.MILESTONE, big = true)
            keepMemory("met:${c.id}", t.emoji, tr("$short ist dabei!", "$short is in!"), app.velthar.stickers.Mood.GREET, c)
        }
    }

    /** World-bible sections that fit this turn (empty block when the whole bible is small enough for the system prompt). */
    private fun loreExcerpts(world: World, s: Story, action: String): Pair<String, List<Lore.Section>> {
        val sections = Lore.split(world.lore)
        if (sections.sumOf { it.text.length } <= Prompts.LORE_BUDGET) return "" to sections
        val lastNarration = s.messages.lastOrNull { it.role == "assistant" }?.text.orEmpty()
        val query = listOf(action, action, lastNarration, s.state.location, s.state.weather, s.state.quests.joinToString(" "),
            s.state.npcs.keys.joinToString(" "), s.state.factions.keys.joinToString(" "), s.state.conflict).joinToString(" ")
        val chosen = Lore.select(sections, query, Prompts.LORE_BUDGET)
        return Prompts.formatLore(chosen) to chosen
    }

    /** "Chat importieren und in die Story einbetten". */
    fun importChat(storyId: String, speaker: String, transcript: String) {
        val s = story(storyId) ?: return
        val note = ChatMessage(
            "user",
            "(IMPORT: Folgende Unterhaltung stammt aus einer anderen App/Story. Bette sie und die Figur \"$speaker\" glaubwürdig in die laufende Handlung ein – $speaker taucht jetzt auf und erinnert sich daran.)\n$transcript",
        )
        saveStory(s.copy(messages = s.messages + note))
        storyAction(storyId, tr("$speaker taucht auf.", "$speaker appears."))
    }

    /** A book is being set right now. */
    var binding by mutableStateOf(false); private set
    /** The adventure as a small printed book; [ready] gets the file, unless the player has left the story meanwhile. */
    fun makeBook(storyId: String, ready: (java.io.File) -> Unit) { val s = story(storyId) ?: return
        val hero = Prompts.nameOf(profile, playerCharacter) ?: tr("ein Reisender", "a traveller"); val with = s.companionIds.mapNotNull { character(it)?.let(::shortName) }; val world = worlds.firstOrNull { it.id == s.worldId }?.name.orEmpty()
        bind(s, hero, with, world, { focus == "story:$storyId" }, ready) }
    /** The same for an adventure with friends, as far as the server still has it. */
    suspend fun bookOf(roomId: String, wanted: () -> Boolean, ready: (java.io.File) -> Unit) { val page = Multiplayer.room(roomId, 0); val me = data.settings.mpHandle; val (mine, others) = page.room.members.partition { it.handle == me }
        bind(app.velthar.game.StoryBook.ofRoom(page.room, page.msgs), mine.firstOrNull()?.name ?: me, others.map { it.name }, "Velthar", wanted, ready) }
    private fun bind(s: Story, hero: String, with: List<String>, world: String, wanted: () -> Boolean, ready: (java.io.File) -> Unit) { if (binding || !app.velthar.game.StoryBook.may(s)) return; binding = true
        val ctx = getApplication<Application>(); viewModelScope.launch { try { val f = withContext(Dispatchers.IO) { BookPrint.file(ctx, s, hero, with, world) }; if (wanted()) { sfx(Sfx.MILESTONE); ready(f) } }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { error = tr("Das Buch ließ sich nicht binden: ", "The book couldn't be bound: ") + (e.message ?: e.javaClass.simpleName) } finally { binding = false } } }

    fun exportStory(s: Story): String = buildString {
        appendLine("SPIELSTAND: ${s.title} (${s.worldId})")
        appendLine(Json { prettyPrint = true }.encodeToString(GameState.serializer(), s.state))
        appendLine("Fähigkeiten: ${Skills.summary(profile.skills)}")
        appendLine("Letzte Szene: ${s.messages.lastOrNull { it.role == "assistant" }?.text.orEmpty().take(600)}")
    }

    // ---------------------------------------------------------------- villages & worlds
    fun generateVillage(morality: Morality, seed: Long = System.nanoTime()): String {
        val v = VillageGenerator.generate(seed, morality, avoidNames = profile.villages.map { it.name }.toSet())
        updateProfile { it.copy(villages = it.villages + v) }
        return v.id
    }

    /** Where the player last looked in each village and city they visited (x, y, zoom). */
    private val visitCams = mutableMapOf<String, FloatArray>()
    private val walkers = mutableMapOf<String, app.velthar.ui.Walker>()
    /** Where the player stands in a town, own or visited. */
    /** Third person, where the phone can draw it (OpenGL ES 3). */
    val streetView: Boolean get() = data.settings.streetView
    fun walker(id: String) = walkers.getOrPut(id) { app.velthar.ui.Walker() }
    fun visitCam(id: String) = visitCams.getOrPut(id) { floatArrayOf(Float.NaN, 0f, 1f) }

    /** The running visit to [d], if there is one. */
    fun visitOf(d: Destination): Story? = profile.stories.filter { Travel.tag(d.id) in it.tags }.maxByOrNull { it.lastPlayed }

    /**
     * Step up to [who] (or just look around) at [site] of a village or city: the narrator plays the scene. One story per
     * destination, so the place remembers you. The first scene is free like every story's; later ones are a normal turn.
     */
    fun playVisit(d: Destination, site: String, who: Local? = null, help: Boolean = false, feast: app.velthar.game.Feast? = null): String {
        val place = d.plan.places.firstOrNull { it.id == site }
        val name = d.nameOf(site) ?: d.name
        val at = place?.at ?: tr("vor: $name", "outside $name")
        val now = feast ?: d.feast(System.currentTimeMillis()).takeIf { site == d.square }; val today = now?.let { tr(" Heute ist hier ${it.title}: ${it.about}", " It's the ${it.title} here today: ${it.about}") }.orEmpty()
        val action = if (feast != null) tr("*Ich bin in ${d.name}, $at.$today Ich gehe einem Gerücht nach: ${feast.rumor}.*", "*I'm in ${d.name}, $at.$today I'm looking into a rumour: ${feast.rumor}.*")
            else if (who == null) tr("*Ich bin in ${d.name}, $at, und sehe mich um.$today*", "*I'm in ${d.name}, $at, looking around.$today*")
            else if (help && who.trouble.isNotEmpty()) tr("*Ich bin in ${d.name}, $at, und biete ${who.name} meine Hilfe an. Ich habe gehört: ${who.trouble}.*", "*I'm in ${d.name}, $at, and offer ${who.name} my help. I've heard: ${who.trouble}.*")
            else tr("*Ich bin in ${d.name}, $at, und spreche ${who.name} an.$today*", "*I'm in ${d.name}, $at, and walk up to ${who.name}.$today*")
        fun arrive(s: GameState) = s.copy(location = "${d.name} · $name", npcs = if (who == null) s.npcs else s.npcs - who.name + (who.name to who.brief + app.velthar.game.Errands.brief(profile.errand, who.id) + (if (helpedThisWeek(who.id)) "; der Spieler hat dieser Person gerade erst geholfen, sie ist ihm dankbar" else "") +
            app.velthar.game.Embassies.known(d.id, profile.treaties) + (if (help && who.trouble.isNotEmpty()) "; der Spieler hat Hilfe bei »${who.trouble}« angeboten: Mach daraus ein richtiges Abenteuer mit Spuren, Hindernissen und einem Ende" else "")))
        val mate = partner
        // Whoever came along last time and isn't here now is not in the scene either.
        fun Story.together(): Story { val was = tags.filter { it.startsWith(app.velthar.game.Partner.TAG) }.map { it.removePrefix(app.velthar.game.Partner.TAG) }
            return copy(tags = tags.filterNot { it.startsWith(app.velthar.game.Partner.TAG) } + listOfNotNull(mate?.takeIf { it.id !in companionIds || it.id in was }?.let { app.velthar.game.Partner.TAG + it.id }),
                companionIds = (companionIds - was.toSet() + listOfNotNull(mate?.id)).distinct()) }
        val old = visitOf(d)
        if (old != null) {
            // Already standing there: go on where you were instead of paying for the same step twice.
            if (isWaiting("story:${old.id}") || old.messages.lastOrNull { it.role == "user" }?.text == action) return old.id
            if (old.messages.none { it.role == "assistant" }) { retryStory(old.id); return old.id }
            if (!canSpend()) { spendMessage(); return old.id }
            saveStory(old.copy(state = arrive(old.state)).together())
            storyAction(old.id, action, another = who?.let { app.velthar.game.Known.again(old, it, System.currentTimeMillis()) }.orEmpty())
            return old.id
        }
        val s = Story(title = d.name, worldId = d.worldId, genre = tr("Erkundung", "Exploration"), villageId = d.villageId, tags = listOf("Erkundung", Travel.tag(d.id)), state = arrive(GameState()),
            hook = "BESUCH IN ${d.name}: Der Spieler läuft auf eigene Faust durch den Ort und spricht an, wen er will. Zwing ihm keinen großen Plot auf: Leute, Orte, Gerüchte und kleine Aufträge tragen die Szenen; " +
                "aus einem Auftrag darf ein Abenteuer werden, wenn er ihn annimmt. Wechselt er den Ort oder den Gesprächspartner, beginnt dort eine neue Szene; der Ort merkt sich, was er getan hat.\nORTE: " +
                d.plan.places.joinToString("; ") { p -> p.atPrompt + d.notesAt(p.id).takeIf { d.villageId == null && it.isNotEmpty() }?.joinToString(" ", " (", ")") { it.text }.orEmpty() })
        createStory(s.together())
        storyAction(s.id, action, charge = false)
        return s.id
    }
    fun deleteVillage(id: String) = updateProfile { it.copy(villages = it.villages.filterNot { v -> v.id == id }) }
    fun saveWorld(w: World) = updateProfile { p -> p.copy(worlds = p.worlds.filterNot { it.id == w.id } + w) }

    // ---------------------------------------------------------------- learning units
    /** [alts] = per question, further answers that count as right (synonyms, technical terms). */
    data class Quiz(val topic: String, val items: List<Pair<String, String>>, val alts: List<List<String>> = emptyList())
    var quiz by mutableStateOf<Quiz?>(null)
    /** Score of the current [quiz] once handed in; lives here so leaving the screen can't hand it in (and pay) twice. */
    var quizResult by mutableStateOf<Int?>(null)

    fun startQuiz(topic: String, skill: String) = viewModelScope.launch {
        quizResult = null
        busy = tr("Lerneinheit wird vorbereitet…", "Preparing lesson…")
        try {
            val items = jsonTask(
                Role.HELPER,
                "Erstelle eine Lerneinheit mit genau 5 kurzen Fragen zum Thema. Fragen und Antworten auf ${Prompts.LANG}. Jede Frage hat eine eindeutige Antwort aus einem Wort oder einer kurzen Phrase. \"alt\" nennt alle weiteren Antworten, die ebenfalls richtig sind: Synonyme, Fachbegriffe, andere Schreibweisen (z. B. a \"Blätter\", alt [\"Laub\"]). Antworte NUR mit JSON: [{\"q\":\"\",\"a\":\"\",\"alt\":[\"\"]}]",
                "Thema: $topic (Fähigkeit: $skill). Niveau passend zu Stufe ${profile.skills.firstOrNull { it.skill == skill }?.level ?: 0} von 30.",
                900,
            ) { raw -> Skills.parseQuiz(raw).also { require(it.size >= 3) } }
            quiz = Quiz("$skill: $topic", items.map { it.first to it.second }, items.map { it.third })
        } catch (e: LlmException) { error = e.message
        } catch (e: Exception) { error = tr("Die Lerneinheit kam unvollständig an. Tipp noch einmal auf „Einheit starten“.", "The lesson arrived incomplete. Tap “Start lesson” once more.") }
        busy = null
    }

    /** Returns number of correct answers; rewards coins, XP and skill progress. */
    fun finishQuiz(skill: String, answers: List<String>): Int {
        val q = quiz ?: return 0
        quizResult?.let { return it }
        val correct = q.items.indices.count { i -> Skills.answerMatches(answers.getOrElse(i) { "" }, listOf(q.items[i].second) + q.alts.getOrElse(i) { emptyList() }) }
        if (correct > 0) updateProfile { app.velthar.game.Lessons.countDay(it, today()).first }
        updateProfile {
            it.copy(
                coins = it.coins + correct * 6,
                skills = Skills.addXp(it.skills, skill, "lernen", if (correct >= 4) 10 else correct * 2),
            ).let { p -> gainXp(p, correct * 4) }
        }
        if (correct > 0) sfx(Sfx.COIN)
        quizResult = correct
        return correct
    }

    // ---------------------------------------------------------------- live lessons and language adventures (game/Lessons.kt)
    /** New words a reply taught: into the vocabulary, with coins and a word of praise. */
    private fun bookWords(topic: String, reported: List<Pair<String, String>>, said: String) {
        // Sentences of the plan have their own card; reported as words they would come up twice.
        val l = app.velthar.game.Course.forTopic(topic)
        val own = l?.let { courseBook(it.code) }?.items.orEmpty().map { app.velthar.game.Course.plain(it.t, l!!.code) }
        val words = if (l == null) reported else if (!app.velthar.game.Course.asks(said)) emptyList() else reported.filter { app.velthar.game.Course.plain(it.first, l.code) !in own }
        if (words.isEmpty()) return
        val before = profile
        val (after, coins) = app.velthar.game.Lessons.learn(before, topic, words, today())
        val fresh = after.vocab.drop(before.vocab.size).map { it.word }
        if (fresh.isEmpty()) return
        updateProfile { app.velthar.game.Lessons.learn(it, topic, words, today()).first }
        celebrate("📚", tr("Gelernt: ${fresh.joinToString()}", "Learned: ${fresh.joinToString()}") + if (coins > 0) tr(" · +$coins Münzen", " · +$coins coins") else "", Sfx.COIN)
    }

    /** [charId] teaches [topic] in their chat from now on; if the chat is running, they open the lesson themselves. */
    // ---------------------------------------------------------------- Werewolf (game/Werewolf.kt)
    val wolf: WolfGame? get() = profile.wolf
    /** The figures are thinking of what to say. */
    val wolfBusy: Boolean get() = isWaiting("wolf")
    private fun wolf(change: (WolfGame) -> WolfGame) { val was = profile.wolf ?: return; val now = change(was); updateProfile { it.copy(wolf = now) }; if (now.phase == WolfPhase.OVER && !now.paid) wolfPaid() }
    /** Whoever sits there, also a stranger who is not one of your companions. */
    fun wolfFace(id: String): Character? = if (id == app.velthar.game.Werewolf.ME) playerCharacter else if (id.startsWith(ENVOY)) profile.parley?.let { app.velthar.game.Embassies.side(it, id.removePrefix(ENVOY)) }?.let(::envoyFace) else if (id.startsWith("guest:")) app.velthar.data.Guests.of(id.removePrefix("guest:"))?.t?.toCharacter()?.copy(id = id) else character(id)
    fun wolfFolk() = profile.characters.filter { !it.isPlayer && !it.dead && it.canDm && it.kindOf != Kind.PET }
    /** You ask around: they say yes or no, and whoever is passing by fills the round. */
    private fun tale(id: String, change: (ToldTale) -> ToldTale) = updateProfile { p -> p.copy(told = p.told.map { if (it.id == id) change(it) else it }) }
    /** You are the narrator: the first words, and [charId] plays. */
    fun beginTelling(charId: String, words: String): String? { val c = character(charId) ?: return null; val t = ToldTale(who = c.id, name = shortName(c), title = app.velthar.game.Telling.title(words)); if (words.isBlank() || !(isSafety(words) || canSpend())) { if (words.isNotBlank()) spendMessage(); return null }
        updateProfile { it.copy(told = app.velthar.game.Telling.kept(it.told, t)) }; if (tellOn(t.id, words)) return t.id; dropTelling(t.id); return null }
    /** What happens next; without [words]: they are asked once more about what was told last. One message; it comes back if they did nothing. */
    fun tellOn(id: String, words: String = ""): Boolean { val e = app.velthar.game.Telling; val t = profile.told.firstOrNull { it.id == id } ?: return false; val c = character(t.who) ?: return false; val text = words.trim().take(e.LONGEST); val now = if (text.isEmpty()) t else t.copy(lines = t.lines + ChatMessage("user", text), ideas = emptyList())
        val last = now.lines.lastOrNull()?.takeIf { it.role == "user" } ?: return false; val safe = isSafety(last.text); if (t.closing.isNotBlank() || isWaiting(e.key(id)) || !(safe || spendMessage())) return false
        sfx(Sfx.SEND); tale(id) { now }
        aiLaunch(tr("${t.name} überlegt …", "${t.name} is thinking …"), key = e.key(id), paid = if (safe) 0 else 1) { var there = false; try { var move: app.velthar.game.Telling.Move? = null
            val sys = e.system(c, Prompts.compactSheet(c, profile), myName.callName(), tableRules()); val talk = Prompts.plainStops(e.talk(now), profile.filters.safeword)
            for (again in 0..1) { move = e.read(stripReasoning(router(Role.MAIN, story = true).complete(sys, talk, "low", 900, Prompts.safetyNote(last.text, profile.filters.safeword))), c)?.takeIf { !outOfCharacter(it.text) }; if (move != null) break }
            noteProvider(); val m = move ?: run { error = tr("${t.name} hat den Faden verloren. Versuch es noch einmal.", "${t.name} lost the thread. Try again."); return@aiLaunch }
            there = true; tale(id) { it.copy(lines = it.lines + ChatMessage("assistant", m.text, roll = if (safe) null else m.roll), ideas = m.ideas) }; sfx(if (m.roll != null && !safe) Sfx.DICE else Sfx.RECEIVE)
            if (data.settings.autoRead && !handsFree) speak(c, m.text, auto = true)
        } finally { if (!there && !safe) giveBack(1) } }
        return true }
    /** The last sentence is told: they say what they think of it, and remember it. */
    fun endTelling(id: String, words: String = ""): Boolean { val e = app.velthar.game.Telling; val t = profile.told.firstOrNull { it.id == id } ?: return false; val c = character(t.who) ?: return false; if (!e.mayEnd(t) || isWaiting(e.key(id)) || !spendMessage()) return false
        val text = words.trim().take(e.LONGEST); val whole = t.copy(lines = t.lines + ChatMessage("user", text.ifEmpty { tr("Und hier endet die Geschichte.", "And here the tale ends.") })); sfx(Sfx.PAGE); if (text.isNotEmpty()) tale(id) { it.copy(lines = whole.lines, ideas = emptyList()) }   // what you wrote stays, even if they find no words
        aiLaunch(tr("${t.name} denkt darüber nach …", "${t.name} thinks it over …"), key = e.key(id), paid = 1) { var there = false; try { var raw = ""; var said = ""
            for (again in 0..1) { raw = stripReasoning(router(Role.MAIN, story = true).complete(e.endSystem(c, Prompts.compactSheet(c, profile), myName.callName(), tableRules()), Prompts.plainStops(e.talk(whole), profile.filters.safeword), "low", 900)); said = e.read(raw.substringBefore("<memory>"), c)?.text.orEmpty(); if (said.isNotBlank() && !outOfCharacter(said)) break; said = "" }
            noteProvider(); if (said.isBlank()) { error = tr("${t.name} ist noch in Gedanken. Versuch es noch einmal.", "${t.name} is still lost in thought. Try again."); return@aiLaunch }
            there = true; tale(id) { if (text.isEmpty()) it.copy(closing = said, ideas = emptyList()) else it.copy(lines = whole.lines, closing = said, ideas = emptyList()) }
            updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(memories = it.memories + e.memory(raw, t), affection = (it.affection + 2).coerceAtMost(100)) else it }) }; sfx(Sfx.LEVEL_UP); if (data.settings.autoRead && !handsFree) speak(c, said, auto = true)
        } finally { if (!there) giveBack(1) } }
        return true }
    fun dropTelling(id: String) { cancelFor(app.velthar.game.Telling.key(id)); updateProfile { p -> p.copy(told = p.told.filter { it.id != id }) } }
    /** One question to everybody in [ids]. One message for all of them; nothing is spent when nobody could answer. */
    fun askAll(text: String, ids: List<String>) { val e = app.velthar.game.AskAll; val q = text.trim().take(e.LONGEST); val all = e.folk(profile).filter { it.id in ids }.take(e.MOST); val safe = isSafety(q)
        if (q.isEmpty() || all.isEmpty() || isWaiting(e.KEY) || !(safe || spendMessage())) return
        sfx(Sfx.SEND)
        aiLaunch(tr("Du fragst herum …", "You ask around …"), key = e.KEY, paid = if (safe) 0 else 1) { var there = false; try {
            val sys = e.system(all, myName.callName(), { Prompts.compactSheet(it, profile) }, tableRules(), Prompts.LANG, Prompts.LANG_STYLE) + Prompts.safetyNote(q, profile.filters.safeword); val asked = Prompts.plainStops(listOf(ChatMessage("user", q)), profile.filters.safeword); val names = all.map { it.name }
            var said = emptyList<app.velthar.data.TalkLine>()
            for (again in 0..1) { val raw = stripReasoning(router(Role.MAIN).complete(sys, asked, "low", 1200))
                said = if ("<say" !in raw) emptyList() else GroupParser.parse(raw, names, names.first()).lines.mapNotNull { l -> all.firstOrNull { it.name == l.speaker }?.let { app.velthar.data.TalkLine(it.id, l.text) } }.filter { !outOfCharacter(it.text) }.distinctBy { it.who }; if (said.size * 2 > all.size) break }
            noteProvider(); if (said.isEmpty()) { error = tr("Niemand hat dich gehört. Versuch es noch einmal.", "Nobody heard you. Try again."); return@aiLaunch }
            there = true; updateProfile { it.copy(askedAll = e.kept(it.askedAll, app.velthar.data.AskedAll(q, answers = said))) }; sfx(Sfx.RECEIVE)
        } finally { if (!there && !safe) giveBack(1) } } }
    /** The talk goes on in private: the question and their answer now stand in the chat with them, once. */
    fun goOnWith(asked: Long, id: String) { val a = profile.askedAll.firstOrNull { it.time == asked } ?: return; val two = app.velthar.game.AskAll.carried(a, id) ?: return
        val chat = chatFor(id); saveChat(chat.copy(messages = chat.messages + two, ideas = emptyList())); updateProfile { p -> p.copy(askedAll = p.askedAll.map { if (it.time == asked) it.copy(taken = it.taken + id) else it }) } }
    fun askForWolf(place: String, ids: List<String>, seed: Long = System.currentTimeMillis()) { val r = kotlin.random.Random(seed); val w = app.velthar.game.Werewolf
        val asked = ids.mapNotNull(::character).take(w.MOST - 1).map { c -> val asleep = Life.at(c).asleep; val yes = w.wants(c, asleep, profile.partner == c.id, r); WolfSeat(c.id, shortName(c), yes = yes, line = w.reply(c, yes, asleep, r)) }
        val names = asked.map { it.name }.toMutableSet(); val strangers = app.velthar.data.Guests.ALL.filter { g -> profile.characters.none { it.fromTemplate == g.t.id } }.shuffled(r).filter { names.add(it.t.name.callName()) }.take((w.LEAST - 1 - asked.count { it.yes }).coerceAtLeast(0))
        val me = WolfSeat(w.ME, myName.callName())
        val g = WolfGame(place = place, seed = seed, seats = listOf(me) + asked + strangers.map { WolfSeat("guest:${it.t.id}", it.t.name.callName(), line = tr("*kommt gerade vorbei* Habt ihr noch einen Platz frei?", "*happens to pass by* Do you have a seat left?")) })
        updateProfile { it.copy(wolf = g) }; sfx(Sfx.SEND)
        val said = asked.mapNotNull { s -> character(s.id)?.let { s to it } }; if (said.isEmpty() || !canSpend()) return
        aiLaunch(tr("Du fragst herum …", "You ask around …"), key = "wolf") {
            val sys = "Der Spieler (${me.name}) fragt herum, wer Lust auf eine Runde des Gesellschaftsspiels Werwolf hat, ${w.place(place).at}. Schreibe auf ${Prompts.LANG}, was jede Figur antwortet: ein bis zwei kurze Sätze in ihrer Stimme, höchstens eine kleine Geste in *Sternchen*. Ob sie zusagt, steht fest.\nFIGUREN:\n" + said.joinToString("\n") { (s, c) -> Prompts.compactSheet(c, profile) + "  ANTWORT: " + (if (s.yes) "sagt zu" else "sagt ab") + (if (Life.at(c).asleep) ", wurde gerade geweckt" else "") } + "\n" + tableRules() + "\nFORMAT: für jede Figur ein Block <say who=\"NAME\">Text</say>, sonst nichts."
            val lines = wolfTalk(sys, "Wer hat Lust auf Werwolf?", said.map { it.second }) ?: return@aiLaunch; spendMessage()
            wolf { cur -> if (cur.seed != seed) cur else cur.copy(seats = cur.seats.map { s -> lines.first.firstOrNull { it.first == s.id }?.let { s.copy(line = it.second) } ?: s }) } } }
    /** Their words, by seat, and the raw answer; null when nobody could write them (the game goes on with plain ones). */
    private suspend fun wolfTalk(sys: String, ask: String, who: List<Character>): Pair<List<Pair<String, String>>, String>? = try {
        val raw = stripReasoning(router(Role.MAIN).complete(sys, listOf(ChatMessage("user", ask)), "low", 700)); val names = who.map { it.name }
        GroupParser.parse(app.velthar.game.Werewolf.withoutSway(raw), names, names.first()).lines.mapNotNull { l -> who.firstOrNull { it.name == l.speaker }?.let { it.id to l.text } }.takeIf { it.isNotEmpty() }?.let { it to raw }
    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
    /** Everybody is there: deal the cards. */
    fun dealWolf() = wolf { g -> val r = kotlin.random.Random(g.seed); sfx(Sfx.DICE); app.velthar.game.Werewolf.deal(g.place, g.seats.filter { it.yes }.let { listOf(it.first()) + it.drop(1).shuffled(r) }, g.seed) }
    fun wolfNight() { sfx(Sfx.SECRET); wolf(app.velthar.game.Werewolf::nightfall) }
    /** The seer in you looks at [id]. */
    fun wolfLook(id: String) = wolf { it.copy(saw = id) }
    fun wolfDawn(pick: String? = null, save: Boolean = false, poison: String? = null) { sfx(Sfx.PAGE); wolf { app.velthar.game.Werewolf.dawn(it, pick, save, poison) }; if (wolf?.phase == WolfPhase.DAY && wolf?.hunt == false) wolfRound("") }
    fun wolfShoot(id: String) { sfx(Sfx.CHOICE); val day = wolf?.phase == WolfPhase.DAY; wolf { app.velthar.game.Werewolf.shoot(it, id) }; if (day && wolf?.phase == WolfPhase.DAY) wolfRound("") }
    fun wolfVote(id: String?) { sfx(Sfx.DICE); wolf { app.velthar.game.Werewolf.vote(it, id) } }
    fun quitWolf() { cancelFor("wolf"); updateProfile { it.copy(wolf = null) } }
    /** You say something to the round. False when it did not get out. */
    fun wolfSay(text: String): Boolean { val t = text.trim(); val g = wolf ?: return false; if (t.isEmpty() || wolfBusy || g.phase != WolfPhase.DAY || g.talks >= app.velthar.game.Werewolf.WORDS || !(isSafety(t) || spendMessage())) return false
        sfx(Sfx.SEND); wolf { app.velthar.game.Werewolf.mine(it, t) }; wolfRound(t); return true }
    private fun wolfRound(said: String) { val w = app.velthar.game.Werewolf; val g = wolf ?: return; val turns = w.turns(g, said, if (said.isBlank()) 3 else 2); if (turns.isEmpty()) return
        aiLaunch(tr("Die Runde redet …", "The round is talking …"), key = "wolf") { val who = turns.mapNotNull { wolfFace(it.id) }
            val got = wolfTalk(w.system(g, who.joinToString("\n") { Prompts.compactSheet(it, profile) }, tableRules(), Prompts.LANG), w.scene(g, turns, said) + app.velthar.ai.Tongue.last + Prompts.safetyNote(said, profile.filters.safeword), who)
            // One who was left out says it plainly.
            val lines = turns.map { t -> t.id to (got?.first?.firstOrNull { it.first == t.id }?.second ?: t.plain) }
            wolf { cur -> if (cur.seed != g.seed || cur.day != g.day || cur.phase != WolfPhase.DAY) cur else w.answered(if (said.isBlank()) cur else if (got != null) w.swayed(cur, w.swaying(got.second)) else w.heard(cur, said), lines) }
            sfx(Sfx.RECEIVE); if (data.settings.autoRead) lines.firstOrNull()?.let { (id, t) -> speak(wolfFace(id), t, auto = true) } } }
    /** You stay by the fire with those who know you, and they know what has just happened. */
    fun afterWolf(ids: List<String>, told: String): String { val have = profile.groups.firstOrNull { !it.auto && it.memberIds.toSet() == ids.toSet() }?.id ?: createGroup(ids); group(have)?.let { g -> saveGroup(g.copy(summary = (g.summary + "\n" + told).trim())) }; return have }
    /** The end: coins once a day, and they remember it. */
    private fun wolfPaid() { val g = wolf ?: return; val w = app.velthar.game.Werewolf; val won = w.won(g); val coins = if (profile.wolfDay == today()) 0 else if (won) w.WINNER else w.COINS; val there = g.seats.map { it.id }.toSet(); val told = w.memory(g)
        updateProfile { p -> gainXp(p, if (won) 15 else 8).let { q -> q.copy(coins = q.coins + coins, wolf = g.copy(paid = true), wolfPlayed = q.wolfPlayed + 1, wolfWon = q.wolfWon + if (won) 1 else 0, wolfDay = today(),
            characters = q.characters.map { c -> if (c.id !in there) c else c.copy(affection = (c.affection + 2).coerceAtMost(100), memories = c.memories + told) }) }.let { app.velthar.game.Rounds.kept(it, app.velthar.game.Rounds.WOLF, there, if (won) app.velthar.game.Rounds.ME else "others") } }
        celebrate(if (won) "🏆" else "🐺", (if (won) tr("Gewonnen!", "You won!") else tr("Verloren, aber was für eine Runde.", "Lost, but what a round.")) + if (coins > 0) tr(" +$coins Münzen", " +$coins coins") else "", if (won) Sfx.LEVEL_UP else Sfx.COOLER, big = true)
        if (won) keepMemory("wolf:${g.seed}", "🐺", tr("Werwolf gewonnen", "Won at Werewolf"), app.velthar.stickers.Mood.PARTY) }

    // ---------------------------------------------------------------- Mäxchen (game/Liars.kt)
    val dice: DiceGame? get() = profile.dice
    /** Those who feel like it sit down; if fewer than two do, somebody from the next table joins in. */
    fun startDice(ids: List<String>, seed: Long = System.currentTimeMillis()) { val r = kotlin.random.Random(seed); val l = app.velthar.game.Liars; val asked = ids.mapNotNull(::character).take(l.MOST)
        val (yes, no) = asked.partition { app.velthar.game.Werewolf.wants(it, Life.at(it).asleep, profile.partner == it.id, r) }; val names = asked.map { shortName(it) }.toMutableSet()
        val more = app.velthar.data.Guests.ALL.filter { g -> profile.characters.none { it.fromTemplate == g.t.id } }.shuffled(r).filter { names.add(it.t.name.callName()) }.take((2 - yes.size).coerceAtLeast(0))
        val seats = listOf(DiceSeat(l.ME, myName.callName())) + (yes.map { DiceSeat(it.id, shortName(it)) } + more.map { DiceSeat("guest:${it.t.id}", it.t.name.callName()) }).shuffled(r)
        sfx(Sfx.DICE); updateProfile { it.copy(dice = l.start(seats, seed).copy(refused = no.map { c -> shortName(c) })) } }
    fun playDice(change: (DiceGame) -> DiceGame) { val was = profile.dice ?: return; val now = change(was); if (now == was) return
        if (now.phase == DicePhase.SAY || was.phase == DicePhase.ROLL) sfx(Sfx.DICE) else if (now.phase == DicePhase.SHOWN) sfx(if (now.loser == app.velthar.game.Liars.ME) Sfx.COOLER else Sfx.CHOICE)
        updateProfile { it.copy(dice = now) }; if (now.phase == DicePhase.OVER && was.phase != DicePhase.OVER) dicePaid(now) }
    fun quitDice() = updateProfile { it.copy(dice = null) }
    private fun dicePaid(g: DiceGame) { val l = app.velthar.game.Liars; val won = g.winner == l.ME; val coins = if (profile.diceDay == today()) 0 else if (won) l.WINNER else l.COINS; val there = g.seats.map { it.id }.toSet(); val told = l.memory(g)
        updateProfile { p -> gainXp(p, if (won) 8 else 4).let { q -> q.copy(coins = q.coins + coins, diceWon = q.diceWon + if (won) 1 else 0, diceDay = today(), characters = q.characters.map { c -> if (c.id !in there) c else c.copy(affection = (c.affection + 1).coerceAtMost(100), memories = c.memories.filter { it != told } + told) }) } }
        updateProfile { app.velthar.game.Rounds.kept(it, app.velthar.game.Rounds.DICE, there, g.winner, "") }
        celebrate("🎲", (if (won) tr("Du hast alle ausgeblufft!", "You out-bluffed everybody!") else tr("${g.seats.first { it.id == g.winner }.name} gewinnt.", "${g.seats.first { it.id == g.winner }.name} wins.")) + if (coins > 0) tr(" +$coins Münzen", " +$coins coins") else "", if (won) Sfx.LEVEL_UP else Sfx.COOLER, big = won) }

    // ---------------------------------------------------------------- Lückenbüßer (game/Gaps.kt)
    val gaps: GapGame? get() = profile.gaps
    /** [friends]: people in the same room, who get the phone when it is their turn. */
    fun startGaps(ids: List<String>, friends: List<String>, bold: Boolean, seed: Long = System.currentTimeMillis()) { val r = kotlin.random.Random(seed); val l = app.velthar.game.Gaps; val real = friends.map { it.trim().take(20) }.filter { it.isNotEmpty() }.take(l.MOST - 1)
        val (yes, no) = ids.mapNotNull(::character).take(l.MOST - 1 - real.size).partition { app.velthar.game.Werewolf.wants(it, Life.at(it).asleep, profile.partner == it.id, r) }; val names = yes.map { shortName(it) }.toMutableSet()
        val more = app.velthar.data.Guests.ALL.filter { g -> profile.characters.none { it.fromTemplate == g.t.id } }.shuffled(r).filter { names.add(it.t.name.callName()) }.take((l.LEAST - 1 - yes.size - real.size).coerceAtLeast(0))
        val seats = listOf(GapSeat(l.ME, myName.callName(), true)) + real.mapIndexed { i, n -> GapSeat("friend$i", n, true) } + (yes.map { GapSeat(it.id, shortName(it), taste = l.taste(it)) } + more.map { GapSeat("guest:${it.t.id}", it.t.name.callName(), taste = l.taste(it.t.toCharacter())) }).shuffled(r)
        sfx(Sfx.CHOICE); updateProfile { it.copy(gaps = l.start(seats, l.level(it, bold), seed).copy(refused = no.map { c -> shortName(c) })) } }
    fun playGaps(change: (GapGame) -> GapGame) { val was = profile.gaps ?: return; val now = change(was); if (now == was) return; sfx(Sfx.CHOICE); updateProfile { it.copy(gaps = now) }; if (now.phase == GapPhase.OVER && was.phase != GapPhase.OVER) gapsPaid(now) }
    fun quitGaps() = updateProfile { it.copy(gaps = null) }
    private fun gapsPaid(g: GapGame) { val l = app.velthar.game.Gaps; val w = l.winner(g) ?: return; val won = w.id == l.ME; val coins = if (profile.gapsDay == today()) 0 else if (won) l.WINNER else l.COINS; val there = g.seats.map { it.id }.toSet(); val told = l.memory(g)
        updateProfile { p -> gainXp(p, if (won) 8 else 4).let { q -> q.copy(coins = q.coins + coins, gapsWon = q.gapsWon + if (won) 1 else 0, gapsDay = today(), characters = q.characters.map { c -> if (c.id !in there) c else c.copy(affection = (c.affection + 1).coerceAtMost(100), memories = c.memories.filter { it != told } + told) }) } }
        updateProfile { app.velthar.game.Rounds.kept(it, app.velthar.game.Rounds.GAPS, there, w.id, "") }
        celebrate("🃏", (if (won) tr("Du bist am lustigsten!", "You are the funniest!") else tr("${w.name} gewinnt.", "${w.name} wins.")) + if (coins > 0) tr(" +$coins Münzen", " +$coins coins") else "", if (won) Sfx.LEVEL_UP else Sfx.COOLER, big = won) }

    // ---------------------------------------------------------------- Board games (game/Boards.kt)
    val board: BoardGame? get() = profile.board
    fun startBoard(kind: String, who: List<String>, level: Int, first: Boolean, seed: Long = System.currentTimeMillis()) { val all = who.mapNotNull(::character); val c = all.firstOrNull() ?: return; val b = app.velthar.game.Boards; sfx(Sfx.CHOICE)
        updateProfile { it.copy(board = b.start(kind, c.id, shortName(c), level, if (first) 0 else 1, seed, all.drop(1).take(b.most(kind) - 1).map { DiceSeat(it.id, shortName(it)) }).copy(line = b.hello(kind, kotlin.random.Random(seed)))) } }
    fun playBoard(m: app.velthar.game.Draw) { val g = board ?: return; if (g.winner != null) return; val b = app.velthar.game.Boards; val n = b.put(g, m); setBoard(if (n.winner != null) n.copy(line = b.beaten(n.winner, kotlin.random.Random(n.seed + n.moves.size))) else n) }
    /** They think away from the screen; if the game changed meanwhile, the thought is dropped. */
    suspend fun boardAnswer() { val g = board ?: return; val n = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { app.velthar.game.Boards.answer(g) }; if (board == g && n != g) setBoard(n) }
    fun boardBack() { val g = board ?: return; updateProfile { it.copy(board = app.velthar.game.Boards.back(g)) } }
    fun quitBoard() = updateProfile { it.copy(board = null) }
    private fun setBoard(g: BoardGame) { sfx(if (g.moves.lastOrNull()?.taps?.firstOrNull() == app.velthar.game.Boards.ROLL) Sfx.DICE else if (g.winner == null) Sfx.CHOICE else if (g.winner == g.mine) Sfx.LEVEL_UP else Sfx.COOLER); updateProfile { it.copy(board = g) }; if (g.winner != null) boardPaid(g) }
    private fun boardPaid(g: BoardGame) { val b = app.velthar.game.Boards; val won = g.winner == g.mine; val coins = if (profile.boardDay == today()) 0 else if (won) b.WINNER else b.COINS; val told = b.memory(g)
        updateProfile { p -> gainXp(p, if (won) 8 else 4).let { q -> q.copy(coins = q.coins + coins, boardsWon = q.boardsWon + if (won) 1 else 0, boardDay = today(), characters = q.characters.map { c -> if (c.id != g.who && g.more.none { it.id == c.id }) c else c.copy(affection = (c.affection + 1).coerceAtMost(100), memories = c.memories.filter { it != told } + told) }) } }
        updateProfile { app.velthar.game.Rounds.kept(it, g.kind, listOf(g.who) + g.more.map { it.id }, if (won) app.velthar.game.Rounds.ME else if (g.winner == b.DRAW) null else g.winner?.let { b.seat(g, it)?.id } ?: g.who, "") }
        celebrate(b.emoji(g.kind), (if (won) tr("Gewonnen!", "You win!") else if (g.winner == b.DRAW) tr("Unentschieden.", "A draw.") else (g.winner?.let { b.seat(g, it)?.name } ?: g.name).let { tr("$it gewinnt.", "$it wins.") }) + if (coins > 0) tr(" +$coins Münzen", " +$coins coins") else "", if (won) Sfx.LEVEL_UP else Sfx.COOLER, big = won) }

    // ---------------------------------------------------------------- strip poker and Don't blush (game/Strip.kt, game/Blush.kt)
    /** Adults who may be asked at all. Whether they want to is up to them. */
    fun hotFolk() = wolfFolk().filter { app.velthar.game.Rounds.hot(profile, it) }
    val strip: StripGame? get() = profile.strip
    /** Whoever does not like you enough, sleeps or would die of shame says no. */
    fun startStrip(ids: List<String>, seed: Long = System.currentTimeMillis()): Boolean { val e = app.velthar.game.Strip; val r = kotlin.random.Random(seed); val asked = ids.mapNotNull(::character).filter { app.velthar.game.Rounds.hot(profile, it) }.take(e.MOST)
        val (yes, no) = asked.partition { it.affection >= 15 && app.velthar.game.Shame.of(it) < 85 && app.velthar.game.Werewolf.wants(it, Life.at(it).asleep, profile.partner == it.id, r) }
        if (yes.isEmpty()) { error = tr("Heute hat dafür niemand Lust: ", "Nobody is in the mood for that today: ") + no.joinToString { shortName(it) } + "."; return false }
        sfx(Sfx.CHOICE); updateProfile { p -> p.copy(strip = e.start(listOf(StripSeat(e.ME, myName.callName())) + yes.map { StripSeat(it.id, shortName(it), app.velthar.game.Shame.of(it)) }, seed).copy(refused = no.map { shortName(it) })) }; return true }
    fun playStrip(change: (StripGame) -> StripGame) { val was = strip ?: return; val now = change(was); if (now == was) return; sfx(if (now.loser == "me" && now.phase != StripPhase.SWAP) Sfx.COOLER else Sfx.CHOICE); updateProfile { it.copy(strip = now) }; if (now.phase == StripPhase.OVER && was.phase != StripPhase.OVER) stripPaid(now) }
    fun quitStrip() = updateProfile { it.copy(strip = null) }
    private fun stripPaid(g: StripGame) { val e = app.velthar.game.Strip; val w = e.winner(g); val won = w?.id == e.ME; val coins = if (profile.stripDay == today()) 0 else if (won) e.WINNER else e.COINS; val there = g.seats.map { it.id }.toSet()
        updateProfile { p -> gainXp(p, if (won) 8 else 4).let { q -> q.copy(coins = q.coins + coins, stripWon = q.stripWon + if (won) 1 else 0, stripDay = today(), characters = q.characters.map { c -> if (c.id !in there) c else c.copy(affection = (c.affection + 2).coerceAtMost(100)) }) }.let { app.velthar.game.Rounds.kept(it, app.velthar.game.Rounds.STRIP, there, if (g.friendly) null else w?.id, e.detail(g)) } }
        celebrate("♠️", (if (g.friendly) tr("Alle gehen in Frieden auseinander.", "Everybody parts in peace.") else if (won) tr("Du behältst deine Würde. Und das Hemd.", "You keep your dignity. And your shirt.") else tr("${w?.name} gewinnt.", "${w?.name} wins.")) + if (coins > 0) tr(" +$coins Münzen", " +$coins coins") else "", if (won) Sfx.LEVEL_UP else Sfx.COOLER, big = won) }
    val blush: BlushGame? get() = profile.blush
    fun startBlush(id: String, seed: Long = System.currentTimeMillis()): Boolean { val c = character(id)?.takeIf { app.velthar.game.Rounds.hot(profile, it) } ?: return false; if (Life.at(c).asleep) { error = tr("${shortName(c)} schläft gerade.", "${shortName(c)} is asleep."); return false }
        sfx(Sfx.CHOICE); updateProfile { it.copy(blush = app.velthar.game.Blush.start(id, shortName(c), app.velthar.game.Blush.taste(c), app.velthar.game.Shame.of(c), seed)) }; return true }
    fun playBlush(change: (BlushGame) -> BlushGame) { val was = blush ?: return; val now = change(was); if (now == was) return; sfx(if (now.theirs > was.theirs) Sfx.WARMER else Sfx.CHOICE); updateProfile { it.copy(blush = now) }; if (now.over && !was.over) blushPaid(now) }
    fun quitBlush() = updateProfile { it.copy(blush = null) }
    private fun blushPaid(g: BlushGame) { val e = app.velthar.game.Blush; val coins = if (profile.blushDay == today()) 0 else if (g.won) e.WINNER else e.COINS
        updateProfile { p -> gainXp(p, if (g.won) 8 else 4).let { q -> q.copy(coins = q.coins + coins, blushWon = q.blushWon + if (g.won) 1 else 0, blushDay = today(), characters = q.characters.map { c -> if (c.id != g.who) c else c.copy(affection = (c.affection + 2).coerceAtMost(100)) }) }.let { app.velthar.game.Rounds.kept(it, app.velthar.game.Rounds.BLUSH, listOf(g.who), if (g.won) "me" else g.who, e.detail(g)) } }
        celebrate("😳", (if (g.won) tr("${g.name} ist knallrot!", "${g.name} is bright red!") else tr("Du glühst. ${g.name} gewinnt.", "You are glowing. ${g.name} wins.")) + if (coins > 0) tr(" +$coins Münzen", " +$coins coins") else "", if (g.won) Sfx.LEVEL_UP else Sfx.COOLER, big = g.won) }
    /** What somebody would like to play right now; not while things are close, serious or somebody teaches. */
    fun gameWish(id: String): String? { val c = character(id) ?: return null; if (!c.canDm || profile.lesson?.charId == id || profile.wishOff[id] == today()) return null; val h = chatFor(id).messages
        if (h.isEmpty() || h.lastOrNull { it.role == "user" }?.let { isSafety(it.text) || app.velthar.game.Backbone.low(it.text) } == true || app.velthar.game.Embers.at(app.velthar.game.Embers.sitting(h), profile.filters.safeword) != app.velthar.game.Embers.At.NONE) return null
        return app.velthar.game.Rounds.wish(c, profile, today(), Life.at(c).asleep) }
    fun notNow(id: String) = updateProfile { it.copy(wishOff = it.wishOff.filterValues { d -> d == today() } + (id to today())) }

    // ---------------------------------------------------------------- Two truths and a lie (game/Truths.kt)
    val truths: TruthGame? get() = profile.truths
    val truthsBusy: Boolean get() = isWaiting("truths")
    private fun truths(change: (TruthGame) -> TruthGame) { val was = profile.truths ?: return; val now = change(was); if (now == was) return; updateProfile { it.copy(truths = now) }; if (now.phase == TruthPhase.OVER) truthsPaid(now) }
    private suspend fun truthsRaw(sys: String, ask: String): String? { var got: String? = null; val t = app.velthar.ai.Tongue
        // Said last it counts most; if German comes back all the same, one more try.
        for (again in 0..1) { got = try { stripReasoning(router(Role.MAIN).complete(sys + t.last, listOf(ChatMessage("user", ask)), "low", 900)) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }; if (got == null || !t.wrong(got)) return got }
        return got }
    private val truthsLost get() = tr("Gerade fällt niemandem etwas ein. Versuch es gleich noch einmal, es hat nichts gekostet.", "Nobody can think of anything right now. Try again in a moment, it cost nothing.")
    fun startTruths(id: String, seed: Long = System.currentTimeMillis()) { val c = character(id) ?: return; sfx(Sfx.DICE); updateProfile { it.copy(truths = app.velthar.game.Truths.start(id, shortName(c), seed)) }; thinkOfTruths() }
    /** They think of what to tell; asked again when it did not work. */
    fun thinkOfTruths() { val g = truths ?: return; val c = character(g.who) ?: return; val t = app.velthar.game.Truths; if (truthsBusy || g.phase != TruthPhase.THINK) return; if (!canSpend()) { spendMessage(); return }
        aiLaunch(tr("${g.name} überlegt …", "${g.name} is thinking …"), key = "truths") {
            val sets = truthSet(c, g, emptyList())
            if (truths?.seed != g.seed) return@aiLaunch
            if (sets.isEmpty()) { error = truthsLost; return@aiLaunch }
            spendMessage(); truths { t.ready(it, sets) }; sfx(Sfx.RECEIVE); nextSet() } }
    private suspend fun truthSet(c: Character, g: TruthGame, told: List<String>): List<TruthSet> { val t = app.velthar.game.Truths; val before = c.memories.filter { "Wahrheiten" in it || "Two Truths" in it }.map { it.substringAfter(": ") } + told
        return truthsRaw(t.system(Prompts.compactSheet(c, profile), tableRules(), Prompts.LANG, before), if (told.isEmpty()) tr("Ich bin bereit. Fang an!", "I am ready. Begin!") else tr("Noch einmal, mit drei ganz neuen Dingen!", "Once more, with three completely new things!"))?.let { t.read(it, kotlin.random.Random(g.seed + told.size)) }.orEmpty().take(1) }
    /** The second round is thought of while you are still busy with the first; without it the game is shorter. */
    private fun nextSet() { val g = truths ?: return; val c = character(g.who) ?: return; val t = app.velthar.game.Truths; if (g.sets.size >= t.ROUNDS) return
        aiLaunch(tr("${g.name} überlegt …", "${g.name} is thinking …"), key = "truths2") { val sets = truthSet(c, g, g.sets.flatMap { it.lines }); if (truths?.seed == g.seed) truths { t.more(it, sets) } } }
    fun pickTruth(i: Int) { truths { app.velthar.game.Truths.pick(it, i) }; val g = truths ?: return; if (g.phase != TruthPhase.SHOWN) return; val s = with(app.velthar.game.Truths) { g.now() } ?: return; val right = g.pick == s.lie; sfx(if (right) Sfx.LEVEL_UP else Sfx.COOLER); if (data.settings.autoRead) speak(character(g.who), if (right) s.caught else s.fooled, auto = true) }
    fun nextTruth() { sfx(Sfx.PAGE); truths(app.velthar.game.Truths::next) }
    /** Your three things. They guess and are not told which one is the lie, neither is the AI. */
    fun tellTruths(said: List<String>, lie: Int) { val t = app.velthar.game.Truths; val g = truths ?: return; val c = character(g.who) ?: return; if (truthsBusy || g.phase != TruthPhase.TELL || !t.fits(said, lie)) return; if (!canSpend()) { spendMessage(); return }
        truths { t.tell(it, said, lie) }; sfx(Sfx.SEND)
        aiLaunch(tr("${g.name} rät …", "${g.name} is guessing …"), key = "truths") {
            val got = truthsRaw(t.guessing(Prompts.compactSheet(c, profile), tableRules(), Prompts.LANG), t.ask(said))?.let(t::guess)
            if (truths?.seed != g.seed) return@aiLaunch
            if (got == null) { truths { it.copy(said = emptyList()) }; error = truthsLost; return@aiLaunch }
            spendMessage(); truths { t.guessed(it, got.first, got.second) }; sfx(Sfx.RECEIVE); if (data.settings.autoRead) speak(c, got.second, auto = true) } }
    fun quitTruths() { cancelFor("truths"); cancelFor("truths2"); updateProfile { p -> val g = p.truths; (if (g == null || g.phase == TruthPhase.OVER) p else keepTold(p, g)).copy(truths = null) } }
    /** What was true stays with them. */
    private fun keepTold(p: Profile, g: TruthGame): Profile { val t = app.velthar.game.Truths; return p.copy(characters = p.characters.map { c -> if (c.id != g.who) c else c.copy(memories = c.memories + listOfNotNull(t.memory(g).takeIf { t.learned(g).isNotEmpty() }), playerFacts = (c.playerFacts + g.told.map(t::fact)).distinct()) }) }
    private fun truthsPaid(g: TruthGame) { val t = app.velthar.game.Truths; val won = t.won(g); val coins = if (profile.truthsDay == today()) 0 else if (won) t.WINNER else t.COINS
        updateProfile { p -> keepTold(gainXp(p, if (won) 10 else 6), g).let { q -> q.copy(coins = q.coins + coins, truthsWon = q.truthsWon + if (won) 1 else 0, truthsDay = today(), characters = q.characters.map { c -> if (c.id != g.who) c else c.copy(affection = (c.affection + 3).coerceAtMost(100)) }) } }
        updateProfile { app.velthar.game.Rounds.kept(it, app.velthar.game.Rounds.TRUTHS, listOf(g.who), if (won) app.velthar.game.Rounds.ME else if (g.mine == g.theirs) null else g.who, "") }
        celebrate("🤥", (if (won) tr("Du liest ${g.name} wie ein Buch!", "You read ${g.name} like a book!") else if (g.mine == g.theirs) tr("Unentschieden. Ihr kennt euch jetzt besser.", "A draw. You know each other better now.") else tr("${g.name} hat dich durchschaut.", "${g.name} saw right through you.")) + if (coins > 0) tr(" +$coins Münzen", " +$coins coins") else "", if (won) Sfx.LEVEL_UP else Sfx.COOLER, big = won) }

    // ---------------------------------------------------------------- Ten Faces (game/Guess.kt)
    val guess: GuessGame? get() = profile.guess
    val guessBusy: Boolean get() = isWaiting("guess")
    /** Somebody on the table: one of yours, or anyone from the gallery or passing through. */
    fun face(id: String): Character? = character(id) ?: Templates.companion(id)?.toCharacter() ?: app.velthar.data.Guests.of(id)?.t?.toCharacter()
    fun startGuess(id: String, mine: Boolean = false, seed: Long = System.currentTimeMillis()) { val c = character(id) ?: return; sfx(Sfx.DICE); val people = profile.characters.filter { !it.isPlayer && !it.dead && it.kindOf != Kind.PET }
        val had = people.mapNotNull { it.fromTemplate }.toSet(); val more = (Templates.available(profile.unlocks).filter { it.kind != Kind.PET } + app.velthar.data.Guests.ALL.map { it.t }).filter { it.id !in had }
        val names = people.map { shortName(it) }.toMutableSet(); val fresh = more.shuffled(kotlin.random.Random(seed)).filter { names.add(it.name.callName()) }
        updateProfile { it.copy(guess = app.velthar.game.Guess.start(id, shortName(c), people.map { m -> m.id }, fresh.map { t -> t.id }, seed, mine)) } }
    fun askGuess(text: String) { val gu = app.velthar.game.Guess; val g = guess ?: return; val c = character(g.who) ?: return; val secret = face(g.secret) ?: return; val q = text.trim().take(gu.LONG); if (guessBusy || g.over || q.isBlank() || gu.left(g) <= 0) return
        val costs = gu.costs(g); if (costs && !canSpend()) { spendMessage(); return }; sfx(Sfx.SEND)
        aiLaunch(tr("${g.name} überlegt …", "${g.name} is thinking …"), key = "guess") {
            val names = g.board.mapNotNull { face(it) }.filter { it.name != c.name }.flatMap { listOf(it.name, it.name.callName()) }.distinct()
            // What they know about you is none of this game's business.
            val sys = gu.system(Prompts.compactSheet(c.copy(playerFacts = emptyList()), profile), gu.nameless(Prompts.compactSheet(secret.copy(playerFacts = emptyList(), affection = 0), profile), secret.name), Prompts.genderOf(secret), tableRules(), Prompts.LANG, g.asked)
            val t = truthsRaw(sys, gu.clean(q))?.let { gu.read(it, q, names) }
            if (guess?.seed != g.seed) return@aiLaunch
            if (t == null) { error = truthsLost; return@aiLaunch }
            if (costs && t.counts) spendMessage(); updateProfile { p -> p.copy(guess = p.guess?.let { gu.answered(it, t) }) }; sfx(Sfx.RECEIVE); if (data.settings.autoRead && t.says.isNotBlank()) speak(c, t.says, auto = true) } }
    fun flipGuess(id: String) { sfx(Sfx.PAGE); updateProfile { p -> p.copy(guess = p.guess?.let { app.velthar.game.Guess.flip(it, id) }) } }
    fun nameGuess(id: String) { val gu = app.velthar.game.Guess; val was = guess ?: return; val g = gu.name(was, id); if (g == was || guessBusy) return
        if (!g.over) { sfx(Sfx.COOLER); updateProfile { it.copy(guess = g) }; return }; guessOver(g) }
    private fun guessOver(g: GuessGame) { val gu = app.velthar.game.Guess
        val coins = if (profile.guessDay == today()) 0 else if (g.won) gu.WINNER else gu.COINS; val told = gu.memory(g, face(g.secret)?.name.orEmpty())
        updateProfile { p -> gainXp(p, if (g.won) 10 else 5).let { q -> q.copy(guess = g, coins = q.coins + coins, guessWon = q.guessWon + if (g.won) 1 else 0, guessDay = today(), characters = q.characters.map { c -> if (c.id != g.who) c else c.copy(affection = (c.affection + 2).coerceAtMost(100), memories = c.memories.filter { it != told } + told) }) } }
        updateProfile { app.velthar.game.Rounds.kept(it, app.velthar.game.Rounds.GUESS, listOf(g.who), if (g.won) app.velthar.game.Rounds.ME else g.who, "") }
        celebrate("🔎", (if (g.mine) (if (g.won) tr("${g.name} kommt nicht darauf!", "${g.name} can't work it out!") else tr("${g.name} hat dich durchschaut.", "${g.name} saw through you.")) else if (g.won) tr("Richtig geraten!", "You got it!") else tr("${g.name} behält das letzte Wort.", "${g.name} has the last word.")) + if (coins > 0) tr(" +$coins Münzen", " +$coins coins") else "", if (g.won) Sfx.LEVEL_UP else Sfx.COOLER, big = g.won) }
    /** You think of [id]; from now on they ask. */
    fun chooseGuess(id: String) { updateProfile { p -> p.copy(guess = p.guess?.let { app.velthar.game.Guess.choose(it, id) }) }; sfx(Sfx.CHOICE); theirGuess() }
    fun replyGuess(a: String) { if (guessBusy) return; sfx(Sfx.SEND); updateProfile { p -> p.copy(guess = p.guess?.let { app.velthar.game.Guess.reply(it, a) }) }; theirGuess() }
    /** Their move: a question or a name. The AI is not told whom you chose. */
    fun theirGuess() { val gu = app.velthar.game.Guess; val g = guess ?: return; val c = character(g.who) ?: return; if (guessBusy || !g.mine || g.over || g.secret.isBlank() || g.ask.isNotBlank()) return
        val costs = gu.costs(g); if (costs && !canSpend()) { spendMessage(); return }
        aiLaunch(tr("${g.name} überlegt …", "${g.name} is thinking …"), key = "guess") {
            val open = g.board.filter { it !in g.missed }.mapNotNull { id -> face(id)?.let { id to it } }.toMap()
            val table = open.values.map { p -> p.name + (Prompts.genderOf(p)?.let { " (${it.substringBefore(' ')})" } ?: "") + ": " + listOf(p.tagline, (p.categories["Aussehen"] ?: p.look).take(160)).filter { it.isNotBlank() }.joinToString(" ") }
            val sys = gu.asking(Prompts.compactSheet(c, profile), table, tableRules(), Prompts.LANG, g); val names = open.mapValues { it.value.name }
            suspend fun once() = truthsRaw(sys, if (g.asked.isEmpty()) tr("Ich habe jemanden im Kopf. Frag!", "I have somebody in mind. Ask me!") else gu.word(g.asked.last().a) + tr(". Weiter!", ". Go on!"))?.let { gu.move(it, names, gu.left(g) > 0) }
            val m = once() ?: once()
            if (guess?.seed != g.seed) return@aiLaunch
            if (m == null) { error = truthsLost; return@aiLaunch }
            if (costs) spendMessage(); val now = if (m.id != null) gu.tips(g, m.id, m.line) else gu.asks(g, m.ask.orEmpty(), m.line)
            if (data.settings.autoRead) speak(c, listOf(m.line, m.ask ?: "").joinToString(" ").trim(), auto = true)
            if (now.over) guessOver(now) else { updateProfile { it.copy(guess = now) }; sfx(if (m.id != null) Sfx.WARMER else Sfx.RECEIVE) } } }
    fun quitGuess() { cancelFor("guess"); updateProfile { it.copy(guess = null) } }

    // ---------------------------------------------------------------- books lent to companions (game/Reading.kt)
    /** The file of a book is being read in. */
    var opening by mutableStateOf(false); private set
    private fun bookFile(id: String) = java.io.File(java.io.File(getApplication<Application>().filesDir, "books").apply { mkdirs() }, "$id.txt")
    fun lentTo(charId: String) = profile.lent.lastOrNull { it.who == charId }
    fun lend(charId: String, uri: android.net.Uri) { if (opening) return; opening = true; val mine = profile.id
        viewModelScope.launch { try {
            val b = withContext(Dispatchers.IO) { openBook(uri) }
            if (b == null) error = tr("Darin steht kein lesbarer Text. Es gehen EPUB ohne Kopierschutz und Textdateien" + (if (android.os.Build.VERSION.SDK_INT >= 35) ", dazu PDFs mit echtem Text." else "."), "There is no readable text in there. EPUB files without copy protection and text files work" + (if (android.os.Build.VERSION.SDK_INT >= 35) ", and PDFs with real text." else "."))
            else if (profile.id == mine) lendBook(charId, b)
        } finally { opening = false } } }
    internal fun lendBook(charId: String, b: app.velthar.game.Reading.Book) { val c = character(charId) ?: return; takeBackBook(charId)
        val l = app.velthar.data.Lent(who = charId, title = b.title.ifBlank { tr("Ein Buch ohne Titel", "A book without a title") }, author = b.author, length = b.text.length, since = System.currentTimeMillis(), days = app.velthar.game.Reading.days(c, b.text.length))
        try { bookFile(l.id).writeText(b.text) } catch (_: java.io.IOException) { error = tr("Auf dem Handy ist kein Platz für das Buch.", "There is no room for the book on this phone."); return }
        updateProfile { it.copy(lent = it.lent + l) }; celebrate("📖", tr("${shortName(c)} liest jetzt »${l.title}«", "${shortName(c)} is now reading \"${l.title}\""), Sfx.PAGE) }
    fun takeBackBook(charId: String) { val gone = profile.lent.filter { it.who == charId }; if (gone.isEmpty()) return; gone.forEach { bookFile(it.id).delete() }; updateProfile { p -> p.copy(lent = p.lent.filter { it.who != charId }) } }
    private fun openBook(uri: android.net.Uri): app.velthar.game.Reading.Book? { val r = getApplication<Application>().contentResolver; val reading = app.velthar.game.Reading
        val name = runCatching { r.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull() ?: uri.lastPathSegment.orEmpty()
        return try { val head = r.openInputStream(uri)?.use { s -> ByteArray(5).let { b -> val n = s.read(b); b.copyOf(n.coerceAtLeast(0)) } } ?: return null
            when { head.size >= 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() -> r.openInputStream(uri)?.use(reading::epub)?.let { if (it.title.isBlank()) it.copy(title = reading.titleOf(name)) else it }
                String(head, Charsets.ISO_8859_1) == "%PDF-" -> if (android.os.Build.VERSION.SDK_INT < 35) null else r.openFileDescriptor(uri, "r")?.use { fd -> android.graphics.pdf.PdfRenderer(fd).use { pdf -> val t = StringBuilder(); for (i in 0 until minOf(pdf.pageCount, 3000)) { if (t.length > reading.LONGEST) break; pdf.openPage(i).use { p -> p.textContents.forEach { t.append(it.text).append("\n") } } }
                    reading.plain(t.toString()).takeIf { it.length >= reading.LEAST }?.let { app.velthar.game.Reading.Book(reading.titleOf(name), "", it) } } }
                else -> r.openInputStream(uri)?.use { s -> val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(16_384); while (out.size() < 8_000_000) { val n = s.read(buf); if (n < 0) break; out.write(buf, 0, n) }; reading.text(out.toByteArray(), name) } }
        } catch (_: java.io.IOException) { null } catch (_: SecurityException) { null } catch (_: IllegalArgumentException) { null } }
    private suspend fun lentNote(charId: String, said: String, history: List<ChatMessage>): String { val l = lentTo(charId) ?: return ""
        return withContext(Dispatchers.IO) { app.velthar.game.Reading.note(l, runCatching { bookFile(l.id).takeIf { it.exists() }?.readText() }.getOrNull(), said, history.lastOrNull { it.role == "assistant" }?.text.orEmpty()) } }
    /** Whoever has finished a book says so, once. */
    private fun booksFinished() { val now = profile.lent.filter { !it.told && app.velthar.game.Reading.done(it) }; if (now.isEmpty()) return
        updateProfile { p -> p.copy(lent = p.lent.map { if (it in now) it.copy(told = true) else it }, characters = p.characters.map { c -> now.firstOrNull { it.who == c.id }?.let { l -> c.copy(nextNudge = app.velthar.game.Reading.finished(l), memories = c.memories + tr("Hat »${l.title}« gelesen, ein Buch vom Spieler.", "Read \"${l.title}\", a book from the player.")) } ?: c }) } }

    /** Somebody shows you a spell (game/Spells.kt): they begin in the chat, and it is yours once you have said the words. */
    fun learnSpell(charId: String, id: String) {
        val c = character(charId) ?: return; val s = app.velthar.game.Spells.of(id) ?: return
        if (!c.canDm || isWaiting(charId) || c.affection < s.needs || app.velthar.game.Spells.taughtBy(c).none { it.id == id } || !spendMessage()) return
        updateProfile { it.copy(practice = app.velthar.data.Practice(charId, id, System.currentTimeMillis())) }
        replyAsCompanion(c, chatFor(charId).messages, "", nudge = ChatMessage("user", "(Der Spieler möchte von dir den Zauber »${s.name}« lernen. Geh in eurer Szene darauf ein und zeig ihn ihm.)"))
    }
    fun stopPractice() = updateProfile { it.copy(practice = null) }
    fun startLesson(charId: String, topic: String, tone: String) {
        val c = character(charId) ?: return
        val t = topic.trim().take(40).ifBlank { return }
        updateProfile { it.copy(lesson = Lesson(charId, t, tone)) }
        if (chatFor(charId).messages.isNotEmpty() && !isWaiting(charId) && canSpend() && spendMessage())
            replyAsCompanion(c, chatFor(charId).messages, "", nudge = ChatMessage("user", "(Der Spieler möchte jetzt mit dir $t lernen. Fang in eurer Szene damit an, ohne es wie eine Schulstunde anzukündigen.)"))
    }
    fun endLesson() = updateProfile { it.copy(lesson = null) }

    // ---------------------------------------------------------------- the sentences behind a language lesson (game/Course.kt)
    fun courseBook(code: String) = app.velthar.game.Course.load(getApplication(), code)
    private fun courseTheme(l: app.velthar.game.Course.Language) = courseBook(l.code)?.let { app.velthar.game.Course.theme(app.velthar.game.Course.unit(profile, l.code, it).id) }
    private fun courseNote(topic: String, drill: Drill?, said: String, check: app.velthar.game.Course.Checked?, story: Boolean = false): String {
        val l = app.velthar.game.Course.forTopic(topic) ?: return ""
        return app.velthar.game.Course.chatNote(profile, l, courseBook(l.code) ?: return "", drill, said, check, story)
    }
    /** Is what the player wrote in the language right? Asked before the reply, so nothing wrong gets praised. Null = nothing to check, or no answer in time. */
    private suspend fun proofread(l: app.velthar.game.Course.Language, said: String): app.velthar.game.Course.Checked? {
        val book = courseBook(l.code)
        if (book != null && app.velthar.game.Course.certain(said, book, l.code)) return app.velthar.game.Course.Checked(null)
        if (said.length > 600 || !app.velthar.game.Course.foreign(said, l.code)) return null
        return kotlinx.coroutines.withTimeoutOrNull(7_000) {
            try {
                val raw = router(Role.HELPER, skipLocal = true).complete(app.velthar.game.Course.checkPrompt(l, book, said), listOf(ChatMessage("user", said)), "low", 450)
                app.velthar.game.Course.parseCheck(stripReasoning(raw), said, l.code, book)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
        }
    }
    private fun nextDrill(l: app.velthar.game.Course.Language, history: List<ChatMessage>): Drill? = courseBook(l.code)?.let { b ->
        app.velthar.game.Course.nextDrill(profile, l, b, history.filter { it.role == "assistant" }.takeLast(2).asReversed().map { it.drill }, today())
    }
    /** A sentence just met is asked for the first time a reply or two later. */
    private fun meet(d: Drill) { if (d.kind == Drill.MEET) updateProfile { p -> if (d.key in p.memory) p else p.copy(memory = p.memory + (d.key to Memo(0, today()))) } }

    /** Cards answered and emojis pinned while the reply was still being written stay. */
    private fun List<ChatMessage>.answered(now: List<ChatMessage>) = now.filter { it.drill?.right != null || it.markedAt > 0 }.associateBy { it.time }.let { a -> if (a.isEmpty()) this else map { m -> a[m.time]?.let { if (it.role == m.role) m.copy(drill = it.drill, mark = it.mark, markedAt = if (it.markedAt > m.markedAt) System.currentTimeMillis() + 1000 else it.markedAt) else m } ?: m } }

    /** The card under [m] is answered: once, wherever the message lives. */
    fun answerDrill(m: ChatMessage, right: Boolean) {
        val d = m.drill?.takeIf { it.right == null } ?: return
        fun List<ChatMessage>.settled() = map { if (it.time == m.time && it.drill?.key == d.key && it.drill.right == null) it.copy(drill = d.copy(right = right)) else it }
        if (profile.chats.none { it.messages.settled() != it.messages } && profile.stories.none { it.messages.settled() != it.messages }) return
        updateProfile { p -> p.copy(chats = p.chats.map { it.copy(messages = it.messages.settled()) }, stories = p.stories.map { it.copy(messages = it.messages.settled()) }) }
        remembered(listOf(d.key), right)
    }
    private fun remembered(keys: Collection<String>, right: Boolean) {
        var coins = 0
        updateProfile { p -> coins = 0; keys.fold(p) { q, k -> app.velthar.game.Course.book(q, k, right, today()).let { (r, c) -> coins += c; r } } }
        if (!right) sfx(Sfx.COOLER)
        else if (coins > 0) celebrate("🧠", keys.joinToString { it.substringAfterLast('|') } + tr(" · +$coins Münzen", " · +$coins coins"), Sfx.COIN)
        else sfx(Sfx.WARMER)
    }
    /** What the player says counts: it answers the open card of the [last] reply, and any other sentence that was due. */
    private fun usedInTalk(topic: String, text: String, last: ChatMessage?) {
        val l = app.velthar.game.Course.forTopic(topic) ?: return
        val hits = app.velthar.game.Course.used(profile, l, text, today())
        val d = last?.drill?.takeIf { it.right == null && it.kind != Drill.MEET }
        val said = d != null && (d.key in hits || app.velthar.game.Course.mark(text, app.velthar.game.Course.answers(courseBook(d.lang), d), d.lang) != app.velthar.game.Course.Mark.WRONG)
        if (said) answerDrill(last!!, true)
        (hits - setOfNotNull(d?.key?.takeIf { said })).takeIf { it.isNotEmpty() }?.let { remembered(it, true) }
    }
    fun sayForeign(text: String, l: app.velthar.game.Course.Language, slow: Boolean = false) {
        if (app.velthar.ai.Speech.isReading(text)) { app.velthar.ai.Speech.stop(); return }
        app.velthar.ai.Speech.stop()
        // Single sentences come from the phone if it has a model for the language, from the internet if the player set that,
        // else from Android's voice for it. A model for another language would read them wrong.
        val phone = { app.velthar.ai.Voice.init(getApplication()); app.velthar.ai.Voice.speakIn(text, java.util.Locale.forLanguageTag(l.locale), l.name, slow) { msg -> viewModelScope.launch { error = msg } } }
        val here = app.velthar.ai.VoicePacks.best(getApplication(), l.code, data.settings.voiceSize) != null
        if (data.settings.voiceEngine != "phone" && (here || data.settings.voiceEngine == "online")) {
            val who = profile.lesson?.let { character(it.charId) }
            NaturalVoice.speak(getApplication(), NaturalVoice.voiceFor(who), listOf(text to l.code), if (slow) 0.8f else 0.95f, if (here) NaturalVoice.Plan(size = data.settings.voiceSize) else voicePlan(),
                { msg -> viewModelScope.launch { error = msg } }) { viewModelScope.launch { phone() } }
            app.velthar.ai.Speech.current = text; return
        }
        phone()
    }
    val learnedToday: Boolean get() = profile.learnDay == today()
    /** Days in a row with something learned; a streak that broke shows as none. */
    val learnStreakNow: Int get() = if (profile.learnDay >= today() - 1) profile.learnStreak else 0

    /** A story in a place where everyone speaks [lang]; the teacher comes along if one is given. Returns the story's id. */
    fun startLanguageStory(lang: String, teacherId: String?): String {
        val s = Story(title = tr("Sprachreise: $lang", "Language journey: $lang"), genre = "Abenteuer", learn = lang, companionIds = listOfNotNull(teacherId),
            hook = tr("Ein Hafen fern der Heimat: Hier spricht jeder nur $lang. Du brauchst ein Bett, etwas zu essen und jemanden, der dir zeigt, wie man hier Freunde findet. " +
                "Ein Schankwirt, eine Marktfrau und ein Kind mit einem frechen Hund sind die Ersten, die mit dir reden – langsam, mit Händen und Füßen.",
                "A harbour far from home: everyone here speaks only $lang. You need a bed, something to eat and someone who shows you how to make friends here. " +
                "An innkeeper, a market woman and a child with a cheeky dog are the first to talk to you – slowly, with hands and feet."))
        createStory(s)
        storyAction(s.id, tr("(Starte die erste Szene.)", "(Start the first scene.)"))
        return s.id
    }

    // ---------------------------------------------------------------- wardrobe (game/Lessons.kt, Wardrobe)
    private fun editCharacter(charId: String, f: (Character) -> Character) = updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) f(it) else it }) }
    fun addOutfit(charId: String, text: String) {
        val t = text.trim().take(200)
        if (t.length >= 3) editCharacter(charId) { c -> if (c.wardrobe.any { it.text.equals(t, true) }) c else c.copy(wardrobe = c.wardrobe + Outfit(text = t, gift = !c.isPlayer)) }
    }
    /** Into the wardrobe and on at once. */
    fun dressIn(charId: String, text: String) { addOutfit(charId, text); editCharacter(charId) { it.copy(outfit = text.trim()) } }
    fun removeOutfit(charId: String, id: String) = editCharacter(charId) { c -> c.copy(wardrobe = c.wardrobe.filterNot { it.id == id }) }
    fun wearOutfit(charId: String, id: String) = editCharacter(charId) { c -> c.wardrobe.firstOrNull { it.id == id }?.let { c.copy(outfit = it.text) } ?: c }
    fun setOwnTaste(charId: String, on: Boolean) = editCharacter(charId) { c -> c.copy(ownTaste = on).let { if (on) it else it.dressed?.takeIf { d -> !d.yours && d.text == c.outfit.trim() }?.let { d -> it.copy(outfit = d.usual, dressed = null) } ?: it } }
    /** On or off with something out of the bag. */
    fun wear(charId: String, item: String) = editCharacter(charId) { app.velthar.game.Gear.flip(it, item, if (it.isPlayer) profile.bag else it.items) }
    fun flipMod(charId: String, m: app.velthar.game.BodyMod) = editCharacter(charId) { app.velthar.game.BodyMod.flip(it, m) }
    /** Whoever likes to choose for themselves looks into the wardrobe once a day, but nobody changes in the middle of a talk. */
    fun dressUp(now: Long = System.currentTimeMillis()) { val busyWith = profile.chats.filter { now - (it.messages.lastOrNull()?.time ?: 0L) < 4 * 3_600_000L }.map { it.characterId }.toSet()
        val fresh = profile.characters.map { c -> if (c.isPlayer || c.id in busyWith || app.velthar.game.Life.inScene(c, now)) c else { val map = Life.mapOf(c); val sky = app.velthar.ui.street.Climate.of(map.id, now); app.velthar.game.Closet.dress(c, now, sky.rain, if (sky.ash) 0f else sky.flakes, Life.feast(map, now) != null) } }
        if (fresh.indices.any { fresh[it] !== profile.characters[it] }) { val by = fresh.associateBy { it.id }; updateProfile { p -> p.copy(characters = p.characters.map { by[it.id] ?: it }) } } }
    /** A picture of the character in that outfit. Coins leave the purse only when the picture has really come. */
    fun paintOutfit(charId: String, id: String) {
        val c = character(charId) ?: return
        val o = c.wardrobe.firstOrNull { it.id == id } ?: return
        val cost = app.velthar.game.Wardrobe.cost(o.text)
        if (profile.coins < cost) { error = tr("Dafür fehlen dir Münzen: Das Bild kostet $cost.", "You're short of coins: the picture costs $cost."); return }
        runImageJob(tr("Outfit von ", "Outfit of ") + c.name, portrait = true, seed = seedFor(charId), reference = c.portrait,
            describe = { ImagePrompt.compose(lookTags(c.copy(outfit = o.text, look = "", lookSource = ""), save = false), cues = listOf("full body", "standing", "simple background")) }) { name ->
            updateProfile { p -> p.copy(coins = (p.coins - cost).coerceAtLeast(0),
                characters = p.characters.map { ch -> if (ch.id == charId) ch.copy(wardrobe = ch.wardrobe.map { if (it.id == id) it.copy(image = name) else it }) else ch }) }
            sfx(Sfx.COIN)
        }
    }

    // ---------------------------------------------------------------- what's new (data/Changelog.kt)
    /** Opened by hand from the settings; after an update the popup comes by itself, once. */
    var showWhatsNew by mutableStateOf(false)
    val whatsNewPending: Boolean get() = profile.onboarded && data.settings.seenVersion != appVersion && app.velthar.data.Changelog.entry(appVersion) != null
    fun whatsNewSeen() { showWhatsNew = false; if (data.settings.seenVersion != appVersion) updateSettings { it.copy(seenVersion = appVersion) } }

    // Runs last so every property above is initialised.
    // ---------------------------------------------------------------- app updates
    var update by mutableStateOf<app.velthar.update.AppUpdate.Release?>(null)
    var updateStatus by mutableStateOf("")
    var updateProgress by mutableStateOf<Float?>(null)
    /** Version whose popup the player closed this session; the popup comes back on the next start. */
    var updatePopupDismissed by mutableStateOf<String?>(null)
    val appVersion: String get() = app.velthar.update.AppUpdate.currentVersion(getApplication())

    /** Asks the server for the newest release. [manual] = the player tapped the button (always says something). */
    fun checkForUpdate(manual: Boolean = true) {
        if (updateProgress != null) return
        if (manual) updateStatus = tr("Suche nach Updates …", "Looking for updates …")
        viewModelScope.launch {
            try {
                val r = app.velthar.update.AppUpdate.latest()
                updateSettings { it.copy(lastUpdateCheck = System.currentTimeMillis()) }
                if (app.velthar.update.AppUpdate.newer(r.version, appVersion)) {
                    update = r
                    updateStatus = tr("Version ${r.version} ist da.", "Version ${r.version} is out.")
                } else {
                    update = null
                    if (manual) updateStatus = tr("Du hast die neueste Version ($appVersion).", "You have the latest version ($appVersion).")
                }
            } catch (e: Exception) {
                if (manual) updateStatus = if ((e as? VeltharApi.ApiException)?.code == 503) tr("Updates sind auf dem Server gerade nicht eingerichtet.", "Updates aren't set up on the server right now.")
                    else tr("Keine Verbindung zum Update-Server.", "Can't reach the update server.")
            }
        }
    }

    /** Downloads the new version and hands it to Android's installer (the player confirms there). */
    fun installUpdate() {
        val r = update ?: return
        if (updateProgress != null) return
        val ctx = getApplication<Application>()
        app.velthar.update.AppUpdate.downloaded(ctx, r.version)?.let { f ->
            if (!app.velthar.update.AppUpdate.install(ctx, f)) updateStatus = tr("Erlaube Velthar, Apps zu installieren, und tippe dann noch einmal auf Aktualisieren.", "Allow Velthar to install apps, then tap Update once more.")
            return
        }
        updateProgress = 0f
        updateStatus = tr("Lädt Version ${r.version} …", "Downloading version ${r.version} …")
        viewModelScope.launch {
            try {
                val f = app.velthar.update.AppUpdate.download(ctx, r) { updateProgress = it }
                updateProgress = null
                updateStatus = if (app.velthar.update.AppUpdate.install(ctx, f)) tr("Bestätige die Installation. Deine Spielstände bleiben erhalten.", "Confirm the installation. Your saves are kept.")
                    else tr("Erlaube Velthar, Apps zu installieren, und tippe dann noch einmal auf Aktualisieren.", "Allow Velthar to install apps, then tap Update once more.")
            } catch (e: Exception) {
                updateProgress = null
                updateStatus = tr("Update fehlgeschlagen: ", "Update failed: ") + (e.message ?: e.javaClass.simpleName)
            }
        }
    }

    init {
        if (data.profiles.any { Grown.kept(it) != it }) commit(data)   // saves from before the question was asked
        // Install id for the server (random, not personal).
        if (data.settings.deviceId.isBlank()) updateSettings { it.copy(deviceId = java.util.UUID.randomUUID().toString()) }
        VeltharApi.deviceId = data.settings.deviceId
        // Who installs the app fresh has nothing to catch up on: "what's new" is for those who update.
        if (!profile.onboarded && data.settings.seenVersion != appVersion) updateSettings { it.copy(seenVersion = appVersion) }
        Multiplayer.token = data.settings.mpToken
        Embeddings.file = java.io.File(app.filesDir, "embeddings.bin")
        // Books that no save knows any more (a deleted save, a restored backup) make room.
        data.profiles.flatMap { p -> p.lent.map { "${it.id}.txt" } }.toSet().let { kept -> viewModelScope.launch(Dispatchers.IO) { java.io.File(app.filesDir, "books").listFiles()?.filter { it.name !in kept && System.currentTimeMillis() - it.lastModified() > 3_600_000L }?.forEach { it.delete() } } }
        // Quietly look for a new version on start (at most hourly); a popup shows when there is one.
        if (data.settings.autoUpdateCheck && System.currentTimeMillis() - data.settings.lastUpdateCheck > 3_600_000L) checkForUpdate(manual = false)
        SfxPlayer.enabled = data.settings.sfx
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { NaturalVoice.dropOld(app) } }
        // Existing installs: the Velthar server goes first (no key needed); their own providers stay as fallback.
        if (data.settings.serverVersion < 1) updateSettings { st ->
            st.copy(providerOrder = listOf("velthar") + (st.providerOrder + ProviderDefs.DEFAULT_ORDER).distinct().filter { it != "velthar" }, serverVersion = 1)
        }
        // Music never actually started before (buffer bug), so nobody heard it: switch it on once.
        if (data.settings.designVersion < 1) updateSettings { it.copy(music = true, designVersion = 1) }
        // The redesign has its own palette; wallpaper colours stay available as an option in System.
        if (data.settings.designVersion < 2) updateSettings { it.copy(dynamicColor = false, designVersion = 2) }
        // One-time switch of existing installs to the cheapest configuration.
        if (data.settings.costVersion < 1) updateSettings {
            it.copy(model = ClaudeClient.CHEAP_MODEL, pipeline = false, effort = "low", dataSaver = true, costVersion = 1)
        }
        dailyLogin()
        runCatching { Notify.createChannels(app); rescheduleNotifications() }
        runCatching { Alarms.createChannel(app); Alarms.scheduleAll(app, data.settings.alarms) }
        // Versions before 0.6 queued the model without asking: cancel those and ask properly.
        runCatching {
            if (!data.settings.downloadConsentAsked && data.settings.downloads.isNotEmpty()) {
                val files = data.settings.downloads.keys.toList()
                files.forEach { cancelDownload(it) }
                LocalModels.PRESETS.firstOrNull { it.file in files }?.let { askDownload = it }
                updateSettings { it.copy(downloadConsentAsked = true) }
            }
        }
        runCatching { if (data.settings.downloads.isNotEmpty()) pollDownloads() }
        // Existing installs: check the phone once and queue the fitting model (waits for Wi-Fi).
        runCatching { if (!data.settings.deviceSetupDone && profile.onboarded) runDeviceSetup() }; runCatching { fetchPainter() }
    }
}
