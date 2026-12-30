package app.velthar.game

import app.velthar.data.*

/**
 * What somebody thinks of when they ought to be thinking of something else, and the player is in it. Told only when asked, by grown-ups to
 * grown-ups who are close; how it is told depends on how easily they blush. It is a tale, nothing in it has happened.
 */
object Daydreams {
    const val CLOSE = 60; private const val DAY = 20 * 3_600_000L; private const val TALK = 3
    private val ASKED = Regex("tagtr[aä]um|(?<!\\p{L})(deine|eine|geheime|heimliche|irgendeine) fantasien?(?!\\p{L})|wovon träumst du (heimlich|tagsüber)|woran denkst du,? wenn du allein|daydream|(your|secret|any) fantas(y|ies)(?!\\p{L}| (book|novel|stor|world|game))|think (of|about) when you('re| are) alone", RegexOption.IGNORE_CASE)
    private val WHERE = listOf("mitten in der Arbeit, die Hände voll", "beim Warten in einer viel zu langen Schlange", "in einem todlangweiligen Gespräch mit jemand Wichtigem", "allein im Bett, das Fenster offen", "beim Wäschefalten, als etwas vom Spieler dazwischenlag", "auf dem Heimweg im Regen", "bei einem Gewitter, als sonst niemand wach war", "morgens, als es noch zu früh zum Aufstehen war")
    private val WHAT = listOf("eine Wette, die {N} absichtlich verliert", "ihr müsst euch zusammen verstecken, an einem viel zu engen Ort", "vor allen anderen tut ihr, als kenntet ihr euch kaum, bis endlich die Tür zufällt", "ihr seid eingeschneit, und es gibt nur eine Decke", "eine Schnalle, die {N} allein nicht aufbekommt",
        "ein Tanz, der aufhört, weil ihr beide stehen bleibt", "der Spieler steht nachts durchnässt vor der Tür und sagt lange nichts", "ein Spiel, bei dem verliert, wer zuerst spricht", "ein Streit, bei dem ihr mitten im Satz beide vergesst, worum es ging", "ein Bad, in dem viel zu wenig Platz für zwei ist", "ihr kommt zu spät zu etwas Wichtigem, und keiner von euch beeilt sich")

    fun ask() = tr("Hattest du heute einen Tagtraum, in dem ich vorkam? Erzähl ihn mir.", "Did you have a daydream today with me in it? Tell me.")
    fun real() = tr("*Ich setze mich näher zu dir.* Und wenn wir herausfinden, wie viel davon stimmt?", "*I sit down closer to you.* What if we find out how much of it is true?")
    /** [p] already through [Grown.cast], the talk included. */
    fun may(c: Character, p: Profile) = Grown.sensual(p) && c.kindOf == Kind.HUMAN && !c.dead && !c.isPlayer && c.affection >= CLOSE
    private fun said(turns: List<ChatMessage>) = turns.filter { it.role != "image" }
    /** Without the dreams that were told on request: what happens in them has not happened. */
    fun awake(turns: List<ChatMessage>) = turns.filterIndexed { i, m -> !(m.role == "assistant" && turns.getOrNull(i - 1)?.let { it.role == "user" && ASKED.containsMatchIn(it.text) } == true) }
    enum class Offer { ASK, REAL }
    /** What the chat offers: to ask, once a day, or, just after it was told, to see about it. */
    fun offer(c: Character, p: Profile, turns: List<ChatMessage>, now: Long = System.currentTimeMillis()): Offer? { val t = said(turns); if (!may(c, p) || t.lastOrNull()?.role != "assistant" || Embers.sore(t, c.name) || Backbone.low(t.lastOrNull { it.role == "user" }?.text.orEmpty())) return null
        val at = t.indexOfLast { it.role == "user" && ASKED.containsMatchIn(it.text) }; if (at >= 0 && t.drop(at + 1).none { it.role == "user" }) return Offer.REAL
        return if (t.count { it.role == "user" } >= 3 && (at < 0 || now - t[at].time > DAY)) Offer.ASK else null }

    /** On the road: whoever is named in the question tells one, or whoever else may. [p] through [Grown.cast] with everybody who travels along. */
    fun tale(comps: List<Character>, p: Profile, turns: List<ChatMessage>): String { val ask = said(turns).lastOrNull { it.role == "user" && ASKED.containsMatchIn(it.text) } ?: return ""
        val able = comps.filter { may(it, p) }; val named = comps.firstOrNull { ask.text.contains(it.name.callName(), true) }; val who = if (named != null) named.takeIf { it in able } else able.maxByOrNull { it.affection }
        return note(who ?: return "", p, turns).let { if (it.isEmpty()) "" else "$it Geträumt hat ${who.name.callName()} vom SPIELER, von niemandem sonst: ${who.name.callName()} erzählt es ihm ins Gesicht, mit »ich« und »du«. Das geschieht in einer ruhigen Minute unterwegs, in wörtlicher Rede. Ist gerade Gefahr, sagt ${who.name.callName()} nur, dass das jetzt wirklich nicht der Moment ist." + (if (comps.any { c -> c.id != who.id && c.kindOf == Kind.HUMAN && !c.dead }) " Die anderen hören mit halbem Ohr zu; höchstens einer verrät sich dabei." else "") } }
    /** For the prompt: the telling itself, and the talk about it right after. */
    fun note(c: Character, p: Profile, turns: List<ChatMessage>, day: Long = System.currentTimeMillis() / 86_400_000L): String { if (!may(c, p)) return ""; val mine = said(turns).filter { it.role == "user" }; val back = mine.asReversed().indexOfFirst { ASKED.containsMatchIn(it.text) }; val n = c.name.callName()
        if (back < 0 || back >= TALK || Embers.at(Embers.sitting(turns), p.filters.safeword) != Embers.At.NONE) return ""
        if (back > 0) return " | TAGTRAUM: $n hat dem Spieler vorhin einen eigenen Tagtraum erzählt. Fragt er nach, kommt EINE neue Einzelheit, die $n vorhin weggelassen hat, und warum; sonst redet ihr einfach weiter. Es bleibt ein Traum, nichts davon ist passiert."
        if (Embers.sore(turns, c.name)) return " | TAGTRAUM: Der Spieler fragt danach, aber zwischen euch ist gerade etwas nicht in Ordnung. $n erzählt keinen und sagt ehrlich, warum."
        val v = Shame.of(c); val seed = c.id.hashCode() + day.toInt() * 7 + mine.count { ASKED.containsMatchIn(it.text) }; val no = Embers.never(p.filters, c)
        val likes = Embers.shared(p.filters, c).ifEmpty { Embers.hers(c).filterValues { it }.keys.filter { it !in no } }
        return " | TAGTRAUM: Der Spieler will einen Tagtraum hören. $n erzählt EINEN eigenen, in dem er vorkommt. Er kam $n ${WHERE[Math.floorMod(seed, WHERE.size)]}. Darin: ${WHAT[Math.floorMod(seed / 3 + seed, WHAT.size)].replace("{N}", n)}. Mach etwas daraus, das nur $n so träumen kann (Beruf, Ort, Eigenheiten), mit einer Einzelheit, die sich niemand ausdenken würde. " +
            (if (likes.isEmpty()) "" else "Was $n daran reizt: ${likes[Math.floorMod(seed, likes.size)]}. ") + (if (no.isEmpty()) "" else "Kommt nicht vor: ${no.joinToString()}. ") +
            "Beide sind erwachsen und wollen es. " + (when {
                v >= 60 -> "$n erzählt es stockend: erst abstreiten, dann der harmlose Teil, dann ein Satz zu viel. Der Blick bleibt woanders. "
                v >= 25 -> "$n erzählt es mit einem halben Lachen, lässt an einer Stelle etwas aus und merkt, dass der Spieler es gemerkt hat. "
                else -> "$n erzählt es geradeheraus, ohne rot zu werden, und sieht dabei zu, wie der Spieler es aufnimmt. " }) +
            (if (p.filters.romance >= Filters.EXPLICIT && v < 60) "Sag, was darin geschieht, klar und beim Namen. " else "Andeuten genügt: Kurz bevor es zu viel wird, bricht der Traum ab. ") +
            "Er endet an der falschen Stelle, weil jemand oder etwas $n herausgerissen hat. Es ist nur erzählt: Jetzt gerade geschieht nichts davon, $n rührt den Spieler nicht an und fragt am Ende höchstens, ob er auch manchmal so etwas denkt." }
}
