package app.velthar.game

import app.velthar.data.*

/**
 * Somebody rings, the phone goes dark, it is suddenly tomorrow: a scene that broke off in the middle can be picked up where it was,
 * as if nobody had looked away. Without that a chat goes by the clock, see [Embers.sitting].
 */
object Pickup {
    const val APART = 4 * 3_600_000L; private const val MOST = 14 * 24 * 3_600_000L
    private const val DE = "*Ich schließe kurz die Augen, und wir sind wieder genau da, wo wir aufgehört haben.*"; private const val EN = "*I close my eyes for a moment, and we are back exactly where we left off.*"
    val LINE get() = tr(DE, EN)
    fun isIt(t: String) = t.startsWith(DE) || t.startsWith(EN)

    /** Without what they wrote in the meantime, from the last word of the scene on. */
    private fun cut(t: List<ChatMessage>): List<ChatMessage> { val u = t.indexOfLast { it.role == "user" }; if (u < 0) return t; var end = u + 1; while (end < t.size && t[end].time - t[end - 1].time <= APART) end++; return t.take(end) }
    /** The talk as it is for the two of them once it was picked up: no greetings in between. */
    fun joined(turns: List<ChatMessage>): List<ChatMessage> { if (turns.none { it.role == "user" && isIt(it.text) }) return turns
        return turns.fold(emptyList()) { l, m -> if (m.role == "user" && isIt(m.text)) cut(l) + m else l + m } }

    /** The evening that broke off. */
    fun scene(turns: List<ChatMessage>) = Embers.sitting(cut(turns.filter { it.role != "image" }))

    /** Is there something to pick up? Not after a stop, not when it had ended, and not after an evening one of the two left. [p] already through [Grown.cast]. */
    fun open(turns: List<ChatMessage>, p: Profile, who: Character, now: Long = System.currentTimeMillis()): Boolean {
        if (!Grown.sensual(p) || who.affection < 40 || who.dead) return false
        val t = turns.filter { it.role != "image" }; val then = cut(t); val last = then.lastOrNull() ?: return false; val gap = now - last.time
        if (gap <= APART || gap > MOST || last.role != "assistant" || Embers.over(last.text) || who.nights.lastOrNull()?.let { it.stopped || it.quit } == true || Embers.sore(then, who.name)) return false
        val scene = Embers.sitting(then); return Agreed.hers(scene, "", who.name.callName()).isEmpty() && Embers.at(scene, p.filters.safeword) == Embers.At.THERE }

    /** For the answer to [LINE] itself. */
    fun note(turns: List<ChatMessage>, name: String): String { val u = turns.lastOrNull { it.role == "user" } ?: return ""; if (!isIt(u.text)) return ""
        val end = joined(turns.filter { it.role != "image" }).takeWhile { it !== u }.lastOrNull { it.role == "assistant" }?.text?.replace(Regex("[\\s*»«|<>]+"), " ")?.trim()?.takeLast(200)?.let { if (it.length == 200) it.substringAfter(' ') else it }.orEmpty()
        return "ANSCHLUSS: Für euch beide ist keine Sekunde vergangen" + (if (end.isEmpty()) "" else "; der letzte Augenblick war: »$end«") + ". $name macht genau dort weiter, mit der nächsten Bewegung oder dem nächsten Wort. Keine Begrüßung, kein Wiedersehen, nichts davon, dass jemand weg war, ihr seid noch am selben Ort (was sonst vom Tagesablauf dasteht, gilt gerade nicht), und der letzte Augenblick wird nicht noch einmal erzählt. " }
}
