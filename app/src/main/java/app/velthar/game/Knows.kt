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

    private val WORD = r("\\b(?:was|welche[sn]? w(?:ort|örter))\\b$GAP{0,60}(?:geschrieben|stand)\\b|\\b(?:what|which words?)\\b$GAP{0,60}(?:\\bwrote|\\bwrite|written)\\b"); private val BACK_OF = r("rücken|\\bback\\b"); private val I_WROTE = r("\\bhab(?:e)? ich|\\bich$GAP{0,40}geschrieben|\\b(?:did i|i) (?:write|wrote)|\\bi$GAP{0,10}written")
    private val LIKES = r("\\bwas$GAP{0,12}(?:magst|gefällt|willst|wünschst|reizt) (?:du|dir|dich)\\b|\\bwhat (?:do|don't|would) you$GAP{0,12}\\b(?:like|enjoy|want|hate)\\b")
    private val MY_LIKES = r("\\bwas (?:mag ich|ich$GAP{0,20}\\bmag)\\b|\\bwas (?:mir gefällt|gefällt mir)\\b|\\bwhat (?:do|don't) i$GAP{0,12}\\b(?:like|enjoy|hate)\\b|\\bwhat i$GAP{0,14}\\b(?:like|enjoy|hate)\\b")
    private val NOT = r("\\b(?:nicht|nie|niemals|gar nicht|überhaupt nicht|not|never|don't|hate)\\b")
    private val ALONE = r("wenn wir (?:allein|zu zweit|uns nah)|beim küssen|wenn ich dich küsse|im bett|an (?:so einem|unseren?) abend|when we(?:'re| are) (?:alone|close)|when i kiss you|in bed|on (?:an evening|our evenings)")
    /** The bare word is misread now and then ("nearly caught" became "peace and quiet"): what it means. */
    private val MEANS = mapOf("fast ertappt werden" to "wenn beim Küssen jeden Moment jemand hereinkommen könnte; das Herzklopfen dabei", "gespielte Eifersucht" to "wenn einer zum Spaß eifersüchtig tut", "warten müssen" to "hingehalten zu werden, bis es kaum auszuhalten ist", "Kräftemessen" to "spielerisch zu rangeln, bis einer nachgibt", "umworben werden" to "wenn sich jemand richtig Mühe gibt",
        "selbst führen" to "zu bestimmen, wie es weitergeht", "geführt werden" to "wenn der andere bestimmt, wie es weitergeht", "verbundene Augen" to "nichts zu sehen und nicht zu wissen, was als Nächstes kommt", "freches Mundwerk" to "wenn jemand Unverschämtes sagt und dabei grinst", "Grobheit" to "wenn jemand grob anfasst", "Bisse und Kratzer" to "kleine Bisse und Kratzer")
    private fun plain(k: String) = MEANS[k]?.let { "$k ($it)" } ?: k
    private val AGREED = r("\\b(?:was|wann|wo)\\b$GAP{0,45}(?:ausgemacht|abgemacht|verabredet|vereinbart)|\\bwann (?:sehen|treffen) wir uns|\\b(?:what|when|where)\\b$GAP{0,20}\\bwe\\b$GAP{0,12}(?:agree|arrange)|\\bwhen (?:do|will|are) we (?:meet|see|meeting|seeing)")
    /** A word of the player's own that has to be in the answer when they ask what they like or never want; the phone adds it when it is missing. */
    fun shown(text: String, turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { Candor.shown(text, turns, p, c, book).let { if (it != text) return it }
        fun say(s: String) = if (book) c.name.callName().let { n -> tr("„${s.trimEnd('.')}“, sagt $n.", "“${s.trimEnd('.')},” says $n.") } else s
        val t = turns.lastOrNull()?.takeIf { it.role == "user" }?.text ?: return text
        // The same for what they give away about themselves: "silence" came out instead of "nearly caught", and the chronicle wrote down the other one.
        fresh(turns, p, c)?.takeIf { text.isNotBlank() && !MY_LIKES.containsMatchIn(t) && "GENAU" in note(turns, p, c).uppercase() }?.let { k -> val w = Embers.WISHES.toMap()[k] ?: k; if (listOf(k, w).any { core(it) in text.lowercase() }) return text
            return say(if (Embers.hers(c)[k] == true) tr("$w. Das mag ich.", "$w. I like that.") else tr("$w. Das ist nichts für mich.", "$w. That is not for me.").replaceFirstChar { it.uppercase() }) + "\n\n" + text }
        if (text.isBlank() || !MY_LIKES.containsMatchIn(t) || "GENAU" !in note(turns, p, c).uppercase()) return text; val no = NOT.containsMatchIn(t); val names = Embers.WISHES.toMap()
        val l = p.filters.likes.filter { (k, v) -> v != no && !(v && Grown.youngWords(k)) }.keys.take(3); fun stem(s: String) = s.split(' ', ',').filter { it.length > 3 }.map { it.lowercase().take(5) }
        if (l.any { k -> (stem(k) + stem(names[k] ?: k)).any { it in text.lowercase() } }) return text; val w = names[l.first()] ?: l.first()
        return say(if (no) tr("$w? Kommt nicht vor, versprochen.", "$w? Won't happen, I promise.") else tr("$w. Das habe ich mir gemerkt.", "$w. I remembered that.")) + "\n\n" + text }
    /** The word that carries the meaning: "ertap" of "fast ertappt werden". */
    private fun core(k: String) = k.lowercase().split(' ', ',', '-').filter { it !in setOf("selbst", "müssen", "werden", "being", "having") }.maxByOrNull { it.length }.orEmpty().take(5)
    /** What the button writes. */
    fun ask(no: Boolean = false) = if (no) tr("Was magst du nicht, wenn wir allein sind?", "What don't you like when we're alone?") else tr("Was magst du eigentlich, wenn wir allein sind?", "What do you like when we're alone?")
    private fun close(turns: List<ChatMessage>, t: String, p: Profile) = ALONE.containsMatchIn(t) || Embers.at(Embers.sitting(turns.dropLast(1)), p.filters.safeword) != Embers.At.NONE
    /** Asked straight out, they give away one thing the player did not know yet; null when nothing of the kind was asked or there is nothing left. */
    private fun fresh(turns: List<ChatMessage>, p: Profile, c: Character): String? { val t = turns.lastOrNull()?.takeIf { it.role == "user" }?.text ?: return null; if ('?' !in t || !Grown.sensual(p) || !Spot.may(p, c) || Embers.sore(turns, c.name) || !LIKES.containsMatchIn(t) || !close(turns, t, p) || app.velthar.ai.Prompts.signal(t, p.filters.safeword) > 0) return null
        val known = Embers.found(c); val yes = !NOT.containsMatchIn(t); return Embers.hers(c).entries.firstOrNull { (k, v) -> v == yes && k !in known && k in Embers.secrets(c) }?.key }
    /** What was given away goes with the last evening, like everything found out. [turns] end with the answer or the question. */
    fun learned(c: Character, p: Profile, turns: List<ChatMessage>, nights: List<Night> = c.nights): List<Night> { val k = fresh(turns.dropLastWhile { it.role != "user" }, p, c) ?: return nights; val n = nights.lastOrNull() ?: return nights; return if (nights.any { k in it.found }) nights else nights.dropLast(1) + n.copy(found = n.found + k) }

    /** Without anything written down they made up a dislike, a new one each time, and nobody kept it. So each has one small thing of their own, harmless and always the same. */
    private val PEEVES = listOf("eiskalte Füße, die sich ohne Vorwarnung an warme Waden schieben", "wenn jemand mitten im Kuss anfängt, vom Einkauf zu reden", "wenn jemand die ganze Decke zu sich hinüberzieht und es dann abstreitet", "wenn jemand mittendrin fragt, wie spät es ist", "Krümel, wo man sich hinlegen will", "wenn sich jemand auf die Haare legt und es nicht merkt", "wenn jemand aus lauter Höflichkeit nicht sagt, was er möchte", "wenn jemand gleich danach aufspringt und aufräumt")
    fun peeve(c: Character) = PEEVES[Math.floorMod((c.id + "·peeve").hashCode(), PEEVES.size)]
    private fun named(c: Character, t: String) = c.nights.lastOrNull { n -> n.title.length > 2 && t.contains(n.title, true) || n.place.length > 3 && t.contains(n.place, true) }
    /** The evening the talk is about, the ones that were broken off included. */
    private fun night(c: Character, turns: List<ChatMessage>): Night? { val said = turns.filter { it.role == "user" }.takeLast(4).map { it.text }.asReversed()
        return said.firstNotNullOfOrNull { named(c, it) ?: Nights.meant(c, it) } ?: c.nights.lastOrNull()?.takeIf { said.any(EVENING::containsMatchIn) } }
    private fun end(n: Night, me: String) = when { n.stopped -> "Aufgehört hat an dem Abend der SPIELER, mit einem Wort, und das war sein gutes Recht. Mehr dazu ist nicht bekannt, auch nicht, ob jemand gegangen ist"; n.quit -> "Aufgehört hat an dem Abend $me SELBST, mit eurem Stoppwort, und das war richtig so"; else -> "An dem Abend hat niemand vorzeitig aufgehört" }

    /** [turns] end with the player's line; [p] already through [Grown.cast]. */
    private val WHO_LOST = r("\\bwer\\b$GAP{0,40}(?:verloren|gewonnen|zuerst geküsst|gewinner|verlierer|nachgegeben)|\\b(?:habe?|hast) (?:ich|du)\\b$GAP{0,40}(?:verloren|gewonnen|zuerst geküsst)|\\b(?:who|which of us)\\b$GAP{0,40}(?:\\blost|\\bwon|kissed (?:\\p{L}+ )?first|gave in)|\\bdid (?:i|you)\\b$GAP{0,40}(?:\\bwin|\\blose|kiss (?:\\p{L}+ )?first)"); private val KISSED = r("küss|\\bkuss|\\bkiss")
    private val I_WISHED = r("\\bwas\\b$GAP{0,20}\\b(?:habe?|hatte) ich$GAP{0,40}gewünscht|\\bwhat\\b$GAP{0,20}\\bdid i$GAP{0,20}\\bwish"); private val THEN = r("\\bdamals\\b|\\bvon dir\\b|erraten|augen zu|\\bback then\\b|\\bof you\\b|guessed|eyes shut")
    private val I_TOLD = r("\\bwas\\b$GAP{0,20}\\b(?:habe?|hatte) ich$GAP{0,50}(verraten|gestanden|anvertraut|geantwortet|erzählt|gesagt)|\\bwhat\\b$GAP{0,12}\\bdid i$GAP{0,20}\\b(confess|admit|answer|tell|say)")
    fun note(turns: List<ChatMessage>, p: Profile, c: Character, today: Long = localDay(System.currentTimeMillis()), hour: Int = 12): String { val t = turns.lastOrNull()?.takeIf { it.role == "user" }?.text ?: return ""; if ('?' !in t || !Grown.up(p) || p.filters.romance < 2 || c.affection < 40 || app.velthar.ai.Prompts.signal(t, p.filters.safeword) > 0) return ""
        val me = c.name.callName(); fun say(fact: String, how: String) = " | DANACH WIRD GEFRAGT, und $me weiß es genau: $fact. Die Antwort BEGINNT mit genau dieser Auskunft, in eigenen Worten. $how "
        // "What did I tell you back then?": about truth or kiss; a plain "said" only when an evening is being talked about.
        I_TOLD.find(t)?.takeIf { Spot.may(p, c) && c.candid.isNotEmpty() }?.let { m -> val plain = m.groupValues.drop(1).any { it.lowercase() in setOf("erzählt", "gesagt", "tell", "say") }; val n = turns.filter { it.role == "user" }.takeLast(4).asReversed().firstNotNullOfOrNull { Nights.meant(c, it.text) }
            if (n != null || !plain || Candor.offered(t)) Nights.confessed(c, n)?.let { (q, a) -> return say("Bei Wahrheit oder Kuss hat $me den Spieler gefragt »${q.text}«, und der SPIELER hat ehrlich geantwortet: »$a«", "$me gibt die Worte des Spielers genau wieder und sagt, was sie seitdem auslösen.") } }
        // "What did I wish for back then?": the wish for a first right guess with eyes shut.
        if (Spot.may(p, c) && I_WISHED.containsMatchIn(t)) { val n = turns.filter { it.role == "user" }.takeLast(4).asReversed().firstNotNullOfOrNull { Nights.meant(c, it.text) }
            if (n != null || THEN.containsMatchIn(t)) Nights.wish(c, n)?.let { w -> return say("Bei »Augen zu« hat der SPIELER gleich beim ersten Mal erraten, womit $me ihn berührt hat, und durfte sich etwas wünschen. Gewünscht hat er sich: ${w.wasDe.replace("{N}", me)}. $me hat den Wunsch erfüllt", "$me sagt auch, wie sich das für $me angefühlt hat.") } }
        // "Who lost that game?": of an evening they are talking about, or when the kiss itself is named.
        if (Spot.may(p, c) && WHO_LOST.containsMatchIn(t)) { val n = turns.filter { it.role == "user" }.takeLast(4).asReversed().firstNotNullOfOrNull { Nights.meant(c, it.text) }
            if (n != null || KISSED.containsMatchIn(t)) Nights.lastHold(c, n)?.let { won -> return say(if (won) "Bei »Wer zuerst küsst, verliert« hat $me den Spieler zuerst geküsst. VERLOREN hat also $me, GEWONNEN hat der SPIELER" else "Bei »Wer zuerst küsst, verliert« hat der Spieler $me zuerst geküsst. VERLOREN hat also der SPIELER, GEWONNEN hat $me", if (won) "$me gibt das zu, so wie es zu $me passt, und sagt, woran es lag." else "$me genießt das und erinnert den Spieler daran, wie er nachgegeben hat.") } }
        if (Spot.may(p, c) && WORD.containsMatchIn(t) && BACK_OF.containsMatchIn(t)) { val mine = I_WROTE.containsMatchIn(t); val l = if (mine) Trace.players(c) else Trace.theirs(c); if (l.isNotEmpty()) return say(if (mine) "Der Spieler hat $me mit dem Finger auf den Rücken geschrieben: »${l.last()}«" + (if (l.size > 1) ", und davor schon ${l.dropLast(1).takeLast(3).joinToString { "»$it«" }}" else "") else "$me hat dem Spieler mit dem Finger auf den Rücken geschrieben: »${l.last()}«" + (if (l.size > 1) ", und davor schon ${l.dropLast(1).takeLast(3).joinToString { "»$it«" }}" else ""), "$me sagt auch, was damit gemeint war.") }
        if (AGREED.containsMatchIn(t) && Tryst.may(p, c)) c.tryst?.takeIf { it.what.isNotBlank() && Tryst.due(it, today, hour).let { d -> d == Tryst.Due.AHEAD || d == Tryst.Due.NOW } }?.let { return say("Ihr seid verabredet, ${Plans.day(it, today)}, ein Abend zu zweit. Der Spieler hatte gesagt: »${Plans.timeless(it.what)}«, und $me hat zugesagt", "$me erfindet nichts dazu und zeigt auf die eigene Art, dass $me sich darauf freut.") }
        if (Spot.may(p, c) && Spot.hunt(turns, c, p.filters.safeword) == null && Spot.touched(t) == null) {
            if (MINE.containsMatchIn(t)) return Spot.mine(c)?.let { say("Der Spieler ist ${it.at} am empfindlichsten, das hat $me selbst herausgefunden", "$me sagt es mit Genuss und droht liebevoll damit.") } ?: " | DANACH WIRD GEFRAGT: $me weiß noch nicht, wo der Spieler am empfindlichsten ist, gibt das offen zu und würde es gern herausfinden. "
            if (YOURS.containsMatchIn(t)) return if (c.spotKnown) say("$me ist ${Spot.of(c).at} am empfindlichsten, und der Spieler hat die Stelle längst gefunden", "$me tut kurz empört, dass der Spieler das noch fragt.") else " | DANACH WIRD GEFRAGT: Es gibt so eine Stelle, und $me verrät sie nicht: Der Spieler soll sie selbst suchen. $me macht eine Herausforderung daraus. " }
        if (Grown.sensual(p) && close(turns, t, p)) { val no = NOT.containsMatchIn(t)
            if (MY_LIKES.containsMatchIn(t)) { val l = p.filters.likes.filter { (k, v) -> v != no && !(v && Grown.youngWords(k)) }.keys.take(3); return if (l.isEmpty()) " | DANACH WIRD GEFRAGT: Der Spieler hat $me noch nie gesagt, was er ${if (no) "nicht " else ""}mag. $me gibt das zu, rät nicht und möchte es hören. " else { val what = l.joinToString { plain(it) }; val word = l.first()
                say((if (no) "Der Spieler will auf keinen Fall: $what" else "Der Spieler mag: $what") + ". Gemeint ist der Spieler, nicht $me", (if (no) "$me sagt es ernst und verspricht, dass das nicht vorkommt." else "$me sagt es so, dass man merkt, wie gern $me sich das gemerkt hat.") + " Im ersten Satz steht »$word«, und zwar über den Spieler.") } }
            if (LIKES.containsMatchIn(t) && !Embers.sore(turns, c.name)) { val k = fresh(turns, p, c); val old = Embers.found(c).filter { Embers.hers(c)[it] == !no }
                return if (k != null) say(if (no) "$me will das nicht: ${plain(k)}" else "$me mag: ${plain(k)}", "$me sagt es zum ersten Mal, sucht kurz nach dem richtigen Wort und nennt den eigenen Grund dafür. Nur diese eine Sache. Im ersten Satz steht »$k«.") else if (no && old.isEmpty()) say("Etwas Ernstes gibt es da nicht, nur eine Kleinigkeit stört $me: ${peeve(c)}", "$me sagt es mit gespielter Strenge, nennt nur diese eine Sache und fragt zurück, was den Spieler stört.") else if (old.isEmpty()) " | DANACH WIRD GEFRAGT: Dazu fällt $me nichts ein, was ${if (no) "stört" else "neu wäre"}; $me sagt das ehrlich und fragt zurück. " else say("Das weiß der Spieler schon alles: ${old.takeLast(3).joinToString { plain(it) }}", "$me zieht den Spieler damit auf, dass er längst alles weiß.") } }
        val n = night(c, turns) ?: return ""; val where = if (n.place.isBlank()) "" else " (${n.place})"
        if (WISHED.containsMatchIn(t)) { val l = listOfNotNull(n.next.takeIf { it.isNotBlank() }?.let { "Der Spieler sagte nach dem Abend: »$it«" }, n.hers.takeIf { it.isNotBlank() }?.let { "$me sagte danach: »$it«" })
            return if (l.isEmpty()) " | DANACH WIRD GEFRAGT: Fürs nächste Mal hat noch keiner von euch etwas gesagt. $me sagt das so und fragt, was es denn wäre. " else say(l.joinToString(". "), "$me hat es sich gemerkt und vor, sich daran zu halten.") }
        if (STOP.containsMatchIn(t)) return say(end(n, me), "Kein Vorwurf, keine Schuld, kein Ausweichen; es ist ein Zeichen, dass ihr euch vertraut.")
        // Evenings that were broken off are left alone, unless the player asks for them: then they are not forgotten either.
        if (BACK.containsMatchIn(t) && (n.stopped || n.quit) && Nights.meant(c, t) == null) return say("Der Abend$where ist $me noch sehr gegenwärtig. ${end(n, me)}", "$me erzählt zuerst eine warme Einzelheit von davor, sagt dann mit einem Satz, dass früher Schluss war und dass das gut so war, und fragt, wie es dem Spieler damit geht.")
        return "" }
}
