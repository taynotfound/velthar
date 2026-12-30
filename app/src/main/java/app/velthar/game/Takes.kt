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

    // ---------------------------------------------------------------- the same round a campfire
    /** Only what they answered to your last words, and only while it all still stands there. */
    fun mayAgain(g: GroupChat): Boolean { val i = g.messages.indexOfLast { it.role == "user" }; val r = g.rounds.getOrNull(g.round) ?: return false; return i >= 0 && r.lines.isNotEmpty() && g.messages.drop(i + 1).map { it.time to it.text } == r.lines.map { it.time to it.text } }
    /** All versions, with what was pinned to the lines since. */
    fun rounds(g: GroupChat) = if (!mayAgain(g)) g.rounds else g.rounds.mapIndexed { i, r -> if (i == g.round) r.copy(lines = g.messages.takeLast(r.lines.size)) else r }
    fun warmed(p: Profile, by: Map<String, Int>, sign: Int = 1) = if (by.isEmpty()) p else p.copy(characters = p.characters.map { c -> by[c.id]?.let { c.copy(affection = (c.affection + sign * it).coerceIn(-100, 100)) } ?: c })
    fun turned(p: Profile, id: String, i: Int): Profile? { val g = p.groups.firstOrNull { it.id == id } ?: return null; val l = rounds(g); if (!mayAgain(g) || i !in l.indices || i == g.round) return null
        return warmed(warmed(p, l[g.round].warmer, -1), l[i].warmer).let { q -> q.copy(groups = q.groups.map { if (it.id != id) it else it.copy(messages = it.messages.dropLast(l[g.round].lines.size) + l[i].lines, rounds = l, round = i) }) } }
    /** Somebody who has not opened a round yet begins this time. */
    fun roundNote(old: List<GroupRound>, members: List<Character>): String { if (old.isEmpty()) return ""; val began = old.mapNotNull { it.lines.firstOrNull()?.speaker }; val may = members.filter { it.kindOf != Kind.PET && !it.dead }.ifEmpty { return "" }
        val n = (may.firstOrNull { it.name !in began } ?: may[old.size % may.size]).name.callName()
        return HEAD + n + " spricht als Erstes. " + listOf("Es beginnt mit Worten, nicht mit einer Geste, und mit einer eigenen Meinung.", "Zwei von ihnen sehen es verschieden, und keiner gibt gleich nach.", "Alle bleiben knapp, höchstens zwei Sätze für jeden, und eine Sache am Feuer lenkt sie kurz ab.")[(old.size - 1) % 3] }
    private const val HEAD = " | SO LÄUFT DIESE RUNDE: "
    fun staged(l: List<ChatMessage>, note: String): List<ChatMessage> { val i = l.indexOfLast { it.role == "user" }; return if (note.isEmpty() || i < 0) l else l.mapIndexed { k, m -> if (k == i) m.copy(text = m.text + "\n\n(" + note.removePrefix(" | ") + ")") else m } }
}
