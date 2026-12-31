package app.velthar.game

import app.velthar.data.*

/** Somebody is hurt, and one can see it: since which words, and three ways to go up to them. It is read off the talk; nothing is stored, and what is written stays the player's. */
object Amends {
    data class Hurt(val name: String, /** what the player had said just before */ val since: String, /** said aloud, or only done */ val aloud: Boolean = true)
    private val ASK = "Was hat dich daran verletzt?" to "What was it that hurt you?"
    private val SORRY = "Das war verletzend von mir, und es tut mir leid" to "That was hurtful of me, and I'm sorry"
    private val ROOM = "Sag Bescheid, wenn du reden magst" to "Tell me when you feel like talking"
    private fun tried(t: String) = listOf(ASK, SORRY, ROOM).any { it.first in t || it.second in t }
    /** [turns]: the talk, or with [book] the pages of an adventure, where several may be hurt; their answer last. Null once the player has gone up to them, or when it has warmed up again. */
    fun hurt(turns: List<ChatMessage>, c: Character, book: Boolean = false): Hurt? { if (c.kindOf == Kind.PET || c.dead || c.isPlayer) return null; val t = turns.filter { it.role == "user" || it.role == "assistant" }
        if (t.lastOrNull()?.role != "assistant" || !Embers.sore(t, c.name)) return null
        val last = t.indices.filter { t[it].role == "assistant" }.takeLast(5); val n = c.name.callName(); val w = { m: ChatMessage -> m.affection + (m.bond[c.name] ?: 0) }; val at = last.minByOrNull { w(t[it]) }?.takeIf { w(t[it]) < 0 } ?: return null
        if (t.drop(at).any { it.role == "user" && tried(it.text) && (!book || n in it.text) } || w(t.last()) > 0) return null
        val said = t.take(at).lastOrNull { it.role == "user" }?.text.orEmpty(); val spoken = if (book) Regex("[„“\"]([^„“”\"]+)[“”\"]").findAll(said).joinToString(" ") { it.groupValues[1] } else said.replace(Regex("\\*[^*]*\\*"), " "); val words = spoken.ifBlank { said.replace("*", "") }.replace(Regex("\\s+"), " ").trim()
        return Hurt(n, if (words.length <= SHOWN) words else words.take(SHOWN).substringBeforeLast(' ') + " …", spoken.isNotBlank()) }
    private val SORRIES = Regex("(?<!\\p{L})(?:tut mir (?:so |sehr |wirklich |ehrlich )*leid|entschuldig\\p{L}*|verzeih\\p{L}*|vergib mir|sorry|apologi[sz]e|forgive me)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private fun w(m: ChatMessage, name: String) = m.affection + (m.bond[name] ?: 0)
    /** Where they last took an apology: an answer to it that warmed up. Before that nothing counts against the player any more. -1 when there was none. */
    fun settled(turns: List<ChatMessage>, name: String): Int = turns.indices.lastOrNull { i -> i > 0 && turns[i].role == "assistant" && w(turns[i], name) > 0 && turns.subList(0, i).lastOrNull { it.role == "user" || it.role == "assistant" }?.let { it.role == "user" && SORRIES.containsMatchIn(it.text) } == true } ?: -1
    /** The same, but only when they really had been hurt before it. */
    fun mended(turns: List<ChatMessage>, name: String): Int = settled(turns, name).takeIf { it > 0 && Embers.sore(turns.take(it), name) } ?: -1
    /** Whoever of them it hit hardest. */
    fun hurt(turns: List<ChatMessage>, all: List<Character>): Hurt? = all.filter { hurt(turns, it, true) != null }.minByOrNull { c -> turns.filter { it.role == "assistant" }.takeLast(5).sumOf { it.bond[c.name] ?: 0 } }?.let { hurt(turns, it, true) }
    private const val SHOWN = 70
    fun says(h: Hurt) = tr("🌧️ ${h.name} ist gekränkt", "🌧️ ${h.name} is hurt") + (if (h.since.isEmpty()) "." else if (!h.aloud) tr(". Das war danach: „${h.since}“", ". It was after this: “${h.since}”") else tr(", seit du gesagt hast: „${h.since}“", ", since you said: “${h.since}”"))
    /** Once the player goes up to them: who hurt whom. Without it one of three took the apology and defended a sentence that was never theirs (measured 2026-12-31). */
    fun note(turns: List<ChatMessage>, all: List<Character>): String = all.firstOrNull { it.name.callName() in turns.lastOrNull()?.text.orEmpty() && note(turns, it, true).isNotEmpty() }?.let { note(turns, it, true) }.orEmpty()
    fun note(turns: List<ChatMessage>, c: Character, book: Boolean = false): String { val l = turns.lastOrNull()?.takeIf { it.role == "user" && tried(it.text) } ?: return ""; val h = hurt(turns.dropLast(1), c, book) ?: return ""; val n = h.name
        return " | VERLETZT WURDE $n, und zwar vom SPIELER: ${if (h.aloud) "Der Spieler hat zu $n gesagt" else "Danach war es"}: »${h.since}« $n hat nichts Kränkendes gesagt und muss sich für nichts rechtfertigen. " + (if (SORRY.first in l.text || SORRY.second in l.text) "Jetzt entschuldigt sich der Spieler. $n sagt in einem Satz, was genau daran wehgetan hat, und nimmt die Entschuldigung auf die eigene Art an, noch etwas wortkarg, und bleibt beim Spieler. "
            else if (ASK.first in l.text || ASK.second in l.text) "Jetzt fragt der Spieler danach. $n sagt es ihm, ehrlich und in eigenen Worten: was daran wehgetan hat und warum gerade das. " else "Jetzt lässt der Spieler $n Zeit. $n ist noch verletzt und steht dazu: Höchstens drei kurze Sätze, darin, dass es wehgetan hat und einen Moment braucht. Eine kleine Geste von $n zeigt, dass der Spieler bleiben darf. ") }
    /** What the chronicle says of such an evening. */
    fun after() = tr("nach einem Streit wieder vertragen", "made up after a quarrel")
    fun ways(h: Hurt, book: Boolean = false) = listOf(tr("Nachfragen", "Ask") to tr("*Ich setze mich zu dir, nicht zu nah.* ${ASK.first}", "*I sit down with you, not too close.* ${ASK.second}"),
        tr("Entschuldigen", "Apologize") to (if (book) tr("*Ich gehe zu dir.* ", "*I go over to you.* ") else "") + (if (book || !h.aloud || h.since.isEmpty() || h.since.endsWith("…")) "" else tr("„${h.since}“ Das hätte ich nicht sagen sollen. ", "“${h.since}” I shouldn't have said that. ")) + "${tr(SORRY.first, SORRY.second)}.", tr("Raum geben", "Give room") to tr("*Ich lasse dir einen Moment und bleibe in der Nähe.* ${ROOM.first}.", "*I give you a moment and stay close by.* ${ROOM.second}.")).map { (a, l) -> a to if (book) Spot.tale(l, h.name) else l }
}
