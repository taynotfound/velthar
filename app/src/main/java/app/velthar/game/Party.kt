package app.velthar.game

import app.velthar.ai.Multiplayer
import app.velthar.data.Sheet

/**
 * The rulebook at a table of friends. Nothing is kept on the server: what a player puts into a move travels at the end of
 * their words, as the die does, and every app works out the same sheets from the same lines. A chapter starts with fresh
 * ones; the doom belongs to everybody.
 */
object Party {
    /** What somebody puts into a move: a spark, everything they have, a card they turned over. */
    data class Put(val spark: Boolean = false, val push: Boolean = false, val card: Boolean = false)
    private val MARK = Regex("\\n📖([✨💪🃏]*)\\s*$")
    fun mark(text: String, p: Put) = "$text\n📖" + (if (p.spark) "✨" else "") + (if (p.push) "💪" else "") + if (p.card) "🃏" else ""
    /** The words and what was put into them; null for somebody who does not play by the book. */
    fun split(text: String): Pair<String, Put?> { val m = MARK.find(text) ?: return text to null; val p = m.groupValues[1]; return text.substring(0, m.range.first) to Put("✨" in p, "💪" in p, "🃏" in p) }

    /** [sheets] by player, how many moves each made in this chapter, the doom of all, and what the narrator hears about the moves since the last page. */
    class Table(val sheets: Map<String, Sheet>, val moves: Map<String, Int>, val doom: Int, val notes: List<Pair<String, String>>) {
        fun of(who: String) = sheets[who] ?: Sheet(doom = doom); fun at(who: String) = moves[who] ?: 0 }
    fun seed(room: String, who: String) = "$room/$who"
    /** The sheet as it goes into the next move. */
    fun with(s: Sheet, p: Put, room: String, who: String, at: Int): Sheet = (if (p.card) PenPaper.draw(s, seed(room, who), at) else s).copy(spark = p.spark && s.sparks > 0, push = p.push)
    fun table(room: String, msgs: List<Multiplayer.Msg>): Table {
        val from = msgs.indexOfLast { it.role == "narrator" && Chapters.read(it.text).first != null } + 1; val last = msgs.indexOfLast { it.role == "narrator" }
        val sheets = linkedMapOf<String, Sheet>(); val moves = mutableMapOf<String, Int>(); var doom = 0; var struck = 0; val notes = mutableListOf<Pair<String, String>>()
        for (i in from until msgs.size) { val m = msgs[i]; if (m.role != "player" || m.removed) continue; val put = split(m.text).second ?: continue; val (said, roll) = Checks.lineOf(m.text); val at = moves[m.from] ?: 0
            val page = PenPaper.play(with((sheets[m.from] ?: Sheet()).copy(doom = doom, struck = struck), put, room, m.from, at), said, roll, seed(room, m.from), at)
            sheets[m.from] = page.sheet; moves[m.from] = at + 1; doom = page.sheet.doom; struck = page.sheet.struck; if (i > last && page.note.isNotBlank()) notes += m.from to page.note }
        return Table(sheets.mapValues { it.value.copy(doom = doom, struck = struck) }, moves, doom, notes) }

    /** For the narrator, who works in English; the fragments themselves are German. */
    fun told(room: Multiplayer.Room, msgs: List<Multiplayer.Msg>): String { val n = table(room.id, msgs).notes; return if (n.isEmpty()) "" else
        "\nRULE SHEETS (already decided by the app and true: let it happen on this page, to that player only, in the language of the story and without ever naming a rule, a number or the words spark, strain or doom; the notes are in German):" +
            n.joinToString("") { (who, note) -> "\n- ${room.nameOf(who)}: ${note.trim().removePrefix("|").trim()}" } }
}
