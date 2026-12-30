package app.velthar.game

import app.velthar.data.*

/**
 * Asked straight out for something the two of them share: who stopped that evening, what was wished for, where the spot is.
 * The phone has it all, yet nobody was told in the moment of the question and "I don't remember" came back (fifteen of fifteen, 2026-12-30).
 * So the one fact that was asked for goes last, and only then.
 */
object Knows {
    private const val GAP = "[^.?!]"
    private fun r(s: String) = Regex(s, RegexOption.IGNORE_CASE)
    private val MINE = r("(?:\\bwo ich|\\bmeine)$GAP{0,25}(?:empfindlich|kitzlig)|(?:weißt|kennst)$GAP{0,14}\\bmeine stelle|\\bwhere (?:i am|i'm)$GAP{0,25}(?:sensitive|ticklish)|\\bmy (?:most )?(?:sensitive|ticklish) (?:spot|place)|\\b(?:know|remember) my spot")
    private val YOURS = r("(?:\\bwo bist du|\\bwo du|\\bdeine)$GAP{0,25}(?:empfindlich|kitzlig)|\\bwhere (?:are you|you are|you're)$GAP{0,25}(?:sensitive|ticklish)|\\byour (?:most )?(?:sensitive|ticklish) (?:spot|place)")
    private val STOP = r("(?:\\bwer|\\bhast du|\\bhabe? ich|\\bhab ich|\\bwho|\\bwhich of us|\\bdid (?:i|you))\\b$GAP{0,50}(?:aufgehört|gestoppt|abgebrochen|stopp gesagt|\\bstop(?:ped)?\\b|called it off)")
    private const val NEXT = "(?:nächste[ns]? mal|next time)"
    private const val WISH = "(?:gewünscht|gesagt|gewollt|wollte|vorgenommen|wish|said|say|want)"
    private val WISHED = r("$NEXT$GAP{0,40}$WISH|$WISH$GAP{0,40}$NEXT")
    private val BACK = r("wei(?:ß|ss)t du noch|erinnerst du dich|do you remember|remember (?:when|that|the|our)")
    private val EVENING = r("\\babend|\\bnacht\\b|\\bnight|evening|damals|back then|letzte[sn]? mal|last time")

    private fun named(c: Character, t: String) = c.nights.lastOrNull { n -> n.title.length > 2 && t.contains(n.title, true) || n.place.length > 3 && t.contains(n.place, true) }
    /** The evening the talk is about, the ones that were broken off included. */
    private fun night(c: Character, turns: List<ChatMessage>): Night? { val said = turns.filter { it.role == "user" }.takeLast(4).map { it.text }.asReversed()
        return said.firstNotNullOfOrNull { named(c, it) ?: Nights.meant(c, it) } ?: c.nights.lastOrNull()?.takeIf { said.any(EVENING::containsMatchIn) } }
    private fun end(n: Night, me: String) = when { n.stopped -> "Aufgehört hat an dem Abend der SPIELER, mit einem Wort, und das war sein gutes Recht. Mehr dazu ist nicht bekannt, auch nicht, ob jemand gegangen ist"; n.quit -> "Aufgehört hat an dem Abend $me SELBST, mit eurem Stoppwort, und das war richtig so"; else -> "An dem Abend hat niemand vorzeitig aufgehört" }

    /** [turns] end with the player's line; [p] already through [Grown.cast]. */
    fun note(turns: List<ChatMessage>, p: Profile, c: Character): String { val t = turns.lastOrNull()?.takeIf { it.role == "user" }?.text ?: return ""; if ('?' !in t || !Grown.up(p) || p.filters.romance < 2 || c.affection < 40 || app.velthar.ai.Prompts.signal(t, p.filters.safeword) > 0) return ""
        val me = c.name.callName(); fun say(fact: String, how: String) = " | DANACH WIRD GEFRAGT, und $me weiß es genau: $fact. Die Antwort BEGINNT mit genau dieser Auskunft, in eigenen Worten. $how "
        if (Spot.may(p, c) && Spot.hunt(turns, c, p.filters.safeword) == null && Spot.touched(t) == null) {
            if (MINE.containsMatchIn(t)) return Spot.mine(c)?.let { say("Der Spieler ist ${it.at} am empfindlichsten, das hat $me selbst herausgefunden", "$me sagt es mit Genuss und droht liebevoll damit.") } ?: " | DANACH WIRD GEFRAGT: $me weiß noch nicht, wo der Spieler am empfindlichsten ist, gibt das offen zu und würde es gern herausfinden. "
            if (YOURS.containsMatchIn(t)) return if (c.spotKnown) say("$me ist ${Spot.of(c).at} am empfindlichsten, und der Spieler hat die Stelle längst gefunden", "$me tut kurz empört, dass der Spieler das noch fragt.") else " | DANACH WIRD GEFRAGT: Es gibt so eine Stelle, und $me verrät sie nicht: Der Spieler soll sie selbst suchen. $me macht eine Herausforderung daraus. " }
        val n = night(c, turns) ?: return ""; val where = if (n.place.isBlank()) "" else " (${n.place})"
        if (WISHED.containsMatchIn(t)) { val l = listOfNotNull(n.next.takeIf { it.isNotBlank() }?.let { "Der Spieler sagte nach dem Abend: »$it«" }, n.hers.takeIf { it.isNotBlank() }?.let { "$me sagte danach: »$it«" })
            return if (l.isEmpty()) " | DANACH WIRD GEFRAGT: Fürs nächste Mal hat noch keiner von euch etwas gesagt. $me sagt das so und fragt, was es denn wäre. " else say(l.joinToString(". "), "$me hat es sich gemerkt und vor, sich daran zu halten.") }
        if (STOP.containsMatchIn(t)) return say(end(n, me), "Kein Vorwurf, keine Schuld, kein Ausweichen; es ist ein Zeichen, dass ihr euch vertraut.")
        // Evenings that were broken off are left alone, unless the player asks for them: then they are not forgotten either.
        if (BACK.containsMatchIn(t) && (n.stopped || n.quit) && Nights.meant(c, t) == null) return say("Der Abend$where ist $me noch sehr gegenwärtig. ${end(n, me)}", "$me erzählt zuerst eine warme Einzelheit von davor, sagt dann mit einem Satz, dass früher Schluss war und dass das gut so war, und fragt, wie es dem Spieler damit geht.")
        return "" }
}
