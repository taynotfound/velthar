package app.velthar.game

import app.velthar.data.*

/** Somebody is hurt, and one can see it: since which words, and three ways to go up to them. It is read off the talk; nothing is stored, and what is written stays the player's. */
object Amends {
    data class Hurt(val name: String, /** what the player had said just before */ val since: String)
    private val ASK = "Was hat dich daran verletzt?" to "What was it that hurt you?"
    private val SORRY = "Das war verletzend von mir, und es tut mir leid" to "That was hurtful of me, and I'm sorry"
    private val ROOM = "Sag Bescheid, wenn du reden magst" to "Tell me when you feel like talking"
    private fun tried(t: String) = listOf(ASK, SORRY, ROOM).any { it.first in t || it.second in t }
    /** [turns]: the talk, their answer last. Null once the player has gone up to them, or when it has warmed up again. */
    fun hurt(turns: List<ChatMessage>, c: Character): Hurt? { if (c.kindOf == Kind.PET || c.dead || c.isPlayer) return null; val t = turns.filter { it.role == "user" || it.role == "assistant" }
        if (t.lastOrNull()?.role != "assistant" || !Embers.sore(t, c.name)) return null
        val last = t.indices.filter { t[it].role == "assistant" }.takeLast(5); val at = last.minByOrNull { t[it].affection }?.takeIf { t[it].affection < 0 } ?: return null
        if (t.drop(at).any { it.role == "user" && tried(it.text) } || t.last().affection > 0) return null
        val said = t.take(at).lastOrNull { it.role == "user" }?.text.orEmpty(); val words = said.replace(Regex("\\*[^*]*\\*"), " ").ifBlank { said.replace("*", "") }.replace(Regex("\\s+"), " ").trim()
        return Hurt(c.name.callName(), if (words.length <= SHOWN) words else words.take(SHOWN).substringBeforeLast(' ') + " …") }
    private const val SHOWN = 70
    fun says(h: Hurt) = tr("🌧️ ${h.name} ist gekränkt", "🌧️ ${h.name} is hurt") + (if (h.since.isEmpty()) "." else tr(", seit du gesagt hast: „${h.since}“", ", since you said: “${h.since}”"))
    /** Once the player goes up to them: who hurt whom. Without it one of three took the apology and defended a sentence that was never theirs (measured 2026-12-31). */
    fun note(turns: List<ChatMessage>, c: Character): String { val l = turns.lastOrNull()?.takeIf { it.role == "user" && tried(it.text) } ?: return ""; val h = hurt(turns.dropLast(1), c) ?: return ""; val n = h.name
        return " | VERLETZT WURDE $n, und zwar vom SPIELER: Der Spieler hat zu $n gesagt: »${h.since}« $n hat nichts Kränkendes gesagt und muss sich für nichts rechtfertigen. " + (if (SORRY.first in l.text || SORRY.second in l.text) "Jetzt entschuldigt sich der Spieler. $n sagt in einem Satz, was genau daran wehgetan hat, und nimmt die Entschuldigung auf die eigene Art an, noch etwas wortkarg, und bleibt beim Spieler. "
            else if (ASK.first in l.text || ASK.second in l.text) "Jetzt fragt der Spieler danach. $n sagt es ihm, ehrlich und in eigenen Worten: was daran wehgetan hat und warum gerade das. " else "Jetzt lässt der Spieler $n Zeit. $n bleibt kurz angebunden, merkt aber, dass er in der Nähe bleibt, und lässt ihn das mit einer Kleinigkeit wissen. ") }
    fun ways(h: Hurt) = listOf(tr("Nachfragen", "Ask") to tr("*Ich setze mich dazu, nicht zu nah.* ${ASK.first}", "*I sit down with you, not too close.* ${ASK.second}"),
        tr("Entschuldigen", "Apologize") to (if (h.since.isEmpty() || h.since.endsWith("…")) "" else tr("„${h.since}“ Das hätte ich nicht sagen sollen. ", "“${h.since}” I shouldn't have said that. ")) + "${tr(SORRY.first, SORRY.second)}.", tr("Raum geben", "Give room") to tr("*Ich lasse dir einen Moment und bleibe in der Nähe.* ${ROOM.first}.", "*I give you a moment and stay close by.* ${ROOM.second}."))
}
