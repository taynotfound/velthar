package app.velthar.game

import app.velthar.data.*

/**
 * Closeness has a history: a first time is told differently from the tenth. What is kept is small (when, where, one sentence they said),
 * stays on the phone and only goes to a model together with a love scene.
 */
object Nights {
    private const val HOURS = 10 * 3_600_000L; private const val DAY = 86_400_000L
    private val SAID = Regex("\\*[^*]*\\*")
    /** Something they said, short enough to remember: the words, not what happened. */
    private fun line(t: String) = t.replace(SAID, " ").split(Regex("(?<=[.!?…])\\s+|\\n+")).map { it.trim().trim('"', '„', '“', '”') }.filter { it.length in 16..110 }.maxByOrNull { it.length }.orEmpty()

    /** The one companion a page is about; nobody if there are two or more in it. */
    fun withWhom(comps: List<Character>, page: String): Character? = comps.filter { it.kindOf == Kind.HUMAN && !it.dead && page.contains(it.name.callName(), true) }.singleOrNull()
    /** After an answer: is this a night to remember? One evening is one entry; its sentence may still get better. */
    fun kept(c: Character, turns: List<ChatMessage>, p: Profile, now: Long = System.currentTimeMillis(), place: String = c.scene): List<Night> {
        if (!Grown.sensual(p) || c.affection < 40 || Embers.at(turns, p.filters.safeword) != Embers.At.THERE) return c.nights
        val said = turns.lastOrNull { it.role == "assistant" }?.text?.let(::line).orEmpty(); val last = c.nights.lastOrNull()
        return if (last != null && now - last.at < HOURS) c.nights.dropLast(1) + last.copy(said = last.said.ifBlank { said }) else (c.nights + Night(now, place.take(60), said)).takeLast(30) }

    /** How far the two of them are. [turns]: the talk, for what was there before anybody kept count. */
    fun note(c: Character, turns: List<ChatMessage>, now: Long = System.currentTimeMillis()): String { val before = c.nights.filter { now - it.at >= HOURS }; val name = c.name.callName(); val last = before.lastOrNull()
        if (last == null) return if (turns.count { now - it.time > HOURS && Embers.near(it.text) } >= 3) "" else "Für euch beide ist es das erste Mal miteinander: $name ist aufmerksamer als sonst, fragt lieber einmal mehr, und etwas daran ist ungeschickt oder überraschend. "
        val away = (now - last.at) / DAY
        return (if (before.size <= 3) "Ihr wart euch schon nah, aber es ist noch neu: $name weiß inzwischen eine Kleinigkeit, die der Spieler mag, und traut sich etwas mehr. " else "Ihr kennt euch gut: ein Zeichen, das nur ihr versteht, Abkürzungen, Vertrautheit, über die man lachen kann. Gerade deshalb heute etwas, das ihr so noch nicht hattet. ") +
            (if (away >= 14) "Das letzte Mal ist lange her, und das merkt man $name an. " else "") +
            (if (last.said.isBlank() && last.place.isBlank()) "" else "Beim letzten Mal" + (if (last.place.isBlank()) "" else " (${last.place})") + (if (last.said.isBlank()) "" else " sagte $name: »${last.said}«") + ". Höchstens eine leise Anspielung darauf, nie wiederholen. ") }
}
