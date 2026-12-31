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
    private val WOUND = Regex("(?<!\\p{L})(?:das (?:hat|tat|tut) (?:mir |jetzt |echt |wirklich |ganz schön |richtig |sehr )*weh(?:getan)?|(?:du hast|das hat|das) (?:mich |jetzt |echt |wirklich |gerade |sehr |tief )*(?:verletzt|gekränkt|getroffen)(?: mich)?|das verletzt mich|das war (?:jetzt |echt |wirklich |sehr |ganz schön |richtig )*(?:gemein|verletzend|fies|grausam|unfair)(?! von mir)|(?:warum|wieso) bist du so (?:gemein|fies) zu mir|sei nicht so (?:gemein|fies) zu mir|that (?:really )?hurts?(?: me)?|you(?:'ve| have)? (?:really )?hurt me|that was (?:really |so )?(?:mean|cruel|hurtful|unfair)(?! of me))(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val ACHE = Regex("(?<!\\p{L})(?:tut (?:mir )?(?:\\p{L}+ )?weh|aua|autsch|ouch|zu fest|zu grob|too (?:hard|rough)|that hurts|it hurts|hurting me)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** The player says that the other's words have hurt. */
    fun wounded(said: String) = WOUND.containsMatchIn(said) && !SORRIES.containsMatchIn(said)
    /** Something hurts, in the middle of a love scene: that is about hands, not about words. */
    fun aches(turns: List<ChatMessage>): Boolean { val l = turns.lastOrNull()?.takeIf { it.role == "user" } ?: return false; return ACHE.containsMatchIn(l.text) && turns.dropLast(1).lastOrNull { it.role == "assistant" }?.let { Embers.near(it.text) } == true }
    private val SORRY_WAYS = listOf("{N} sagt klar und ohne Umweg, dass es {N} leid tut, und nennt dich dabei beim Namen", "{N} bringt das Wort kaum heraus und braucht dafür zwei Anläufe", "{N} hat für so etwas keine Worte und tut stattdessen etwas für dich, das sonst niemand von {N} bekommt", "{N} verspricht etwas Kleines, Genaues, das {N} von jetzt an anders macht", "{N} fragt, ob du den Satz noch einmal hören willst, diesmal richtig, und sagt ihn dann richtig")
    /** They have hurt the player. Told to have a will of their own, all four asked said "that wasn't mean" (measured 2026-12-31): it was, and they can bear to say so. */
    fun theirs(turns: List<ChatMessage>, c: Character): String { val n = c.name.callName(); if (c.kindOf == Kind.PET || c.dead || c.isPlayer) return ""
        if (aches(turns)) return " | DAS TUT DEM SPIELER WEH: $n nimmt sofort die Hände von der Stelle, und was gerade geschah, hört auf. Dann fragt $n leise in einem einzigen kurzen Satz, ob es so besser ist, und wartet auf die Antwort. $n bleibt nah, wenn der Spieler es will, und fängt von sich aus nichts Neues an. "
        if (!wounded(turns.lastOrNull()?.takeIf { it.role == "user" }?.text.orEmpty())) return ""
        return " | $n HAT DEN SPIELER VERLETZT, und er sagt es gerade. Er hat recht damit. Man sieht $n zuerst an, dass es angekommen ist: Etwas in den Händen kommt zur Ruhe, und $n sieht ihn an. Dann sagt $n, was daran falsch war, und nimmt genau diesen Satz zurück oder sagt, was eigentlich dahintersteckte (Sorge, Ärger über etwas anderes, Angst). Die Entschuldigung selbst: ${SORRY_WAYS[Math.floorMod(c.id.hashCode() + turns.size / 2, SORRY_WAYS.size)].replace("{N}", n)}. Danach ist Platz für die Antwort des Spielers. " }
    fun theirs(turns: List<ChatMessage>, all: List<Character>): String { val before = turns.dropLast(1).lastOrNull { it.role == "assistant" }?.text.orEmpty(); val said = turns.lastOrNull()?.text.orEmpty(); val l = all.filter { !it.isPlayer && !it.dead && it.kindOf != Kind.PET }; return (l.firstOrNull { it.name.callName() in said } ?: l.filter { it.name.callName() in before }.singleOrNull())?.let { theirs(turns, it) }.orEmpty() }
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
