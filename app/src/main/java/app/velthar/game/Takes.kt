package app.velthar.game

import app.velthar.data.*

/**
 * "Another answer" keeps the one before: the last message carries all its versions, and the player leafs through them until the talk
 * goes on. Then only the one that stood there stays.
 */
object Takes {
    const val MOST = 5
    /** What went away for a new version: [after] is the message it answered, [who] the companion as they were then. */
    class Held(val after: ChatMessage?, val old: ChatMessage, val who: Character) {
        fun fits(now: ChatMessage?) = now?.time == after?.time && now?.role == after?.role }

    private fun one(m: ChatMessage) = m.copy(takes = emptyList(), take = 0)
    /** All versions, the oldest first; a message without others is its only one. */
    fun all(m: ChatMessage): List<ChatMessage> = m.takes.ifEmpty { listOf(one(m)) }
    fun joined(old: ChatMessage, new: ChatMessage): ChatMessage = (all(old) + one(new)).takeLast(MOST).let { new.copy(takes = it, take = it.lastIndex) }
    /** Version [i] in its place in the talk. What was pinned to the message since stays with its version. */
    fun shown(m: ChatMessage, i: Int): ChatMessage { val now = all(m).mapIndexed { k, t -> if (k == m.take) one(m) else t }; val at = i.coerceIn(now.indices); return now[at].copy(takes = if (now.size > 1) now else emptyList(), take = at) }
    /** The talk went on: what was not chosen goes. */
    fun settled(l: List<ChatMessage>) = l.map { if (it.takes.isEmpty()) it else one(it) }

    /** Quoting the old answer made small models write it again (measured 2026-12-30), so each version simply starts from somewhere else. */
    private val WAYS = listOf(
        "Diese Antwort beginnt mit wörtlicher Rede, ohne Geste davor, und {N} sagt gleich im ersten Satz etwas Bestimmtes statt etwas Ausweichendes.",
        "Erst tut {N} etwas mit dem ganzen Körper: steht auf, holt etwas, setzt sich woanders hin. Gesprochen wird danach, und nur kurz.",
        "{N} hat gerade eine andere Laune, als man erwarten würde, und lässt sie sich anmerken: weicher, frecher oder ernster als sonst.",
        "{N} antwortet sehr knapp, höchstens drei Sätze insgesamt, und eine Kleinigkeit im Raum sagt den Rest.")
    /** In the middle of a love scene nobody gets up to fetch something: the same step, told from another side. */
    internal val NEAR = listOf(
        "Diese Antwort beginnt mit einem leisen, bestimmten Satz von {N}, ohne Geste davor; erst danach geschieht etwas.",
        "Zuerst nur eine einzige Berührung, langsam und genau erzählt; {N} spricht erst ganz am Ende, und nur kurz.",
        "{N} ist spielerischer als eben: neckt, lacht dabei, lässt sich Zeit und wird dann doch ernst.",
        "Der Blick liegt diesmal auf dem, was es in {N} auslöst, nicht auf den Händen; nach außen geschieht wenig.")
    /** For the new version. [steered]: the player has said themselves how it should be different. */
    fun note(old: ChatMessage?, name: String, near: Boolean = false, steered: Boolean = false): String = if (old == null || steered) "" else " | SO ANTWORTEST DU DIESMAL: " + (if (near) NEAR else WAYS).let { it[(all(old).size - 1).mod(it.size)] }.replace("{N}", name)
}
