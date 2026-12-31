package app.velthar.game

import app.velthar.data.*

/**
 * Two dice: one says what, the other one where. The phone throws them, whoever's turn it is does what they show. Nobody has to: a throw can be
 * thrown again before it counts. What it asks for is written out for the model, so that the page does just that and not something near it.
 */
object Tumble {
    /** [me]: what the player does, in their own words; [they]: the same for the companion. {at} and {on} take the place. */
    class Do(val icon: String, val de: String, val en: String, val meDe: String, val meEn: String, val they: String) { val name get() = tr(de, en) }
    /** [at]: "am Nacken"; [on]: "den Nacken". [open]: only where the evening may go all the way. */
    class Where(val icon: String, val de: String, val en: String, val atDe: String, val onDe: String, val onEn: String, val open: Boolean = false) { val name get() = tr(de, en) }
    // Both lists only ever grow at the end: what was thrown is remembered by its number.
    val DOES = listOf(
        Do("💋", "Küssen", "Kiss", "küsse dich {at}", "kiss you on {on}", "küsst den Spieler {at}"),
        Do("💨", "Hauchen", "Breathe", "hauche dir warme Luft über {on}", "let my breath run over {on}", "haucht dem Spieler warme Luft über {on}"),
        Do("👆", "Streicheln", "Stroke", "streichle dich mit zwei Fingerspitzen {at}", "stroke you with two fingertips on {on}", "streichelt den Spieler mit zwei Fingerspitzen {at}"),
        Do("🦷", "Sacht beißen", "Gentle bite", "beiße dich ganz sacht {at}", "bite you very gently on {on}", "beißt den Spieler ganz sacht {at}"),
        Do("👃", "Nasenspitze", "Tip of the nose", "streiche dir mit der Nasenspitze über {on}", "brush the tip of my nose over {on}", "streicht dem Spieler mit der Nasenspitze über {on}"),
        Do("🤫", "Stillhalten", "Hold still", "lege dir die Lippen auf {on} und halte ganz still", "rest my lips on {on} and hold quite still", "legt dem Spieler die Lippen auf {on} und hält ganz still"))
    private val BITE = DOES.indexOfFirst { it.icon == "🦷" }
    val WHERE = listOf(
        Where("🌙", "Nacken", "Nape", "am Nacken", "den Nacken", "the nape of your neck"), Where("👂", "Ohr", "Ear", "am Ohr", "das Ohr", "your ear"),
        Where("✋", "Handgelenk", "Wrist", "an der Innenseite des Handgelenks", "die Innenseite des Handgelenks", "the inside of your wrist"), Where("🔑", "Schlüsselbein", "Collarbone", "am Schlüsselbein", "das Schlüsselbein", "your collarbone"),
        Where("🙂", "Mundwinkel", "Corner of the mouth", "am Mundwinkel", "den Mundwinkel", "the corner of your mouth"), Where("🧣", "Hals", "Throat", "am Hals", "den Hals", "your throat"),
        Where("⭐", "Freie Wahl", "Free choice", "an einer Stelle meiner Wahl", "eine Stelle meiner Wahl", "a spot of my choice"),
        Where("🔥", "Bauch", "Belly", "am Bauch", "den Bauch", "your belly", true), Where("🌊", "Hüfte", "Hip", "an der Hüfte", "die Hüfte", "your hip", true), Where("🍑", "Oberschenkel", "Thigh", "an der Innenseite des Oberschenkels", "die Innenseite des Oberschenkels", "the inside of your thigh", true))
    private const val START_DE = "Ich lege zwei Würfel zwischen uns"; private const val START_EN = "I put two dice down between us"
    private const val TOOK_DE = "Ich nehme die beiden Würfel"; private const val TOOK_EN = "I take the two dice"
    private const val DROP_DE = "Ich lasse die Würfel zwischen uns fallen:"; private const val DROP_EN = "I let the dice drop between us:"
    private const val YOU_DE = "Du bist dran."; private const val YOU_EN = "It's your turn."; private const val ME_DE = "Ich bin dran."; private const val ME_EN = "It's my turn."
    private val THROWN = Regex("(?:" + Regex.escape(DROP_DE) + "|" + Regex.escape(DROP_EN) + ") ([^,.]+), ([^,.]+)\\.")
    fun start() = tr("*$START_DE. Auf dem einen steht, was, auf dem anderen, wo.* Wer traut sich zuerst?", "*$START_EN. One says what, the other one says where.* Who dares to go first?")
    class Throw(val does: Int, val where: Int) { val what get() = DOES[does]; val spot get() = WHERE[where] }
    /** Never the same face twice in a row. */
    fun roll(p: Profile, last: Throw?, r: kotlin.random.Random = kotlin.random.Random, never: Collection<String> = emptyList()): Throw { val no = if (never.any { it == "Grobheit" || it == "Bisse und Kratzer" }) BITE else -1; val spots = WHERE.indices.filter { !WHERE[it].open || p.filters.romance >= Filters.EXPLICIT }
        return Throw(DOES.indices.filter { it != last?.does && it != no }.random(r), spots.filter { it != last?.where }.random(r)) }
    /** [mine]: the player does it; otherwise it is the companion's turn. */
    fun line(t: Throw, mine: Boolean): String { val fallen = tr("$DROP_DE ${t.what.name}, ${t.spot.name}.", "$DROP_EN ${t.what.name}, ${t.spot.name}.")
        return if (!mine) "*$fallen* " + tr(YOU_DE, YOU_EN) else "*$fallen* " + tr(ME_DE, ME_EN) + " *" + tr("Ich " + t.what.meDe.replace("{at}", t.spot.atDe).replace("{on}", t.spot.onDe), "I " + t.what.meEn.replace("{on}", t.spot.onEn)) + ".*" }
    private const val SLOW_DE = "Das noch einmal. Nur langsamer."; private const val SLOW_EN = "That again. Only slower."
    fun slower() = tr("*Ich tippe mit dem Finger auf die Würfel.* $SLOW_DE", "*I tap the dice with one finger.* $SLOW_EN")
    private fun slow(t: String) = SLOW_DE in t || SLOW_EN in t
    private fun begun(t: String) = START_DE in t || START_EN in t || took(t)
    private fun took(t: String) = TOOK_DE in t || TOOK_EN in t
    fun part(t: String) = begun(t) || slow(t) || THROWN.containsMatchIn(t)

    /** OPEN: the dice lie there; THEIRS: the companion has to do it; MINE: the player did. */
    enum class At { OPEN, THEIRS, MINE }
    /** [slow]: the same again, at half the pace. */
    class State(val at: At, val last: Throw?, val fresh: Boolean, val count: Int, val slow: Boolean = false)
    private fun read(t: String): Pair<Throw, Boolean>? { val m = THROWN.find(t) ?: return null; val d = DOES.indexOfFirst { m.groupValues[1] == it.de || m.groupValues[1] == it.en }; val w = WHERE.indexOfFirst { m.groupValues[2] == it.de || m.groupValues[2] == it.en }
        return if (d < 0 || w < 0) null else Throw(d, w) to (ME_DE in t || ME_EN in t) }
    /** Null while nobody plays. [all] may end with either side. */
    fun state(all: List<ChatMessage>, safeword: String = ""): State? { var s: State? = null; var idle = 0
        for (m in Embers.sitting(all).filter { it.role == "user" }) { val t = m.text; val o = s
            if (app.velthar.ai.Prompts.signal(t, safeword) > 1 || Hold.part(t) || Trace.part(t) || Candor.part(t) || Blind.part(t) || Waltz.part(t) || Reign.part(t)) { s = null; continue }
            val r = read(t); when { r != null -> { idle = 0; s = State(if (r.second) At.MINE else At.THEIRS, r.first, true, (o?.count ?: 0) + 1) }
                begun(t) -> { idle = 0; s = State(At.OPEN, null, true, 0) }
                slow(t) && o?.last != null -> { idle = 0; s = State(o.at, o.last, true, o.count + 1, true) }
                o != null -> { idle++; s = if (idle > 2) null else State(o.at, o.last, false, o.count) } } }
        return s }
    /** After an answer: "when TAB <does,where", < they did it, > the player did. */
    fun kept(c: Character, p: Profile, turns: List<ChatMessage>): List<String> { if (!Spot.may(p, c)) return c.dice; val s = state(turns, p.filters.safeword)?.takeIf { it.fresh && !it.slow } ?: return c.dice; val t = s.last ?: return c.dice; val at = turns.last { it.role == "user" }.time
        return if (c.dice.any { it.startsWith("$at\t") }) c.dice else (c.dice + ("$at\t" + (if (s.at == At.MINE) ">" else "<") + t.does + "," + t.where)).takeLast(60) }
    fun thrown(l: List<String>): List<Throw> = l.mapNotNull { x -> x.substringAfter('\t').drop(1).split(',').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 && it[0] in DOES.indices && it[1] in WHERE.indices }?.let { Throw(it[0], it[1]) } }

    // ---- They bring the dice themselves. ----
    private const val OFFER_DE = "Zwei Würfel. Traust du dich"; private const val OFFER_EN = "Two dice. Do you dare"
    fun offers(turns: List<ChatMessage>, p: Profile, c: Character, today: Long, n: String = "") = Hold.day(c, today) == 4 && Candor.free(turns, p, c, n)
    fun offered(t: String) = t.contains(OFFER_DE, true) || t.contains(OFFER_EN, true)
    fun offerNote(c: Character, book: Boolean = false) = c.name.callName().let { n -> " | $n SCHLÄGT EIN SPIEL VOR: Die Antwort BEGINNT damit, dass $n den Kuss unterbricht, in eine Tasche greift und dem Spieler eine geschlossene Faust vor die Nase hält, in der etwas klappert. $n öffnet die Finger ganz langsam: zwei kleine Würfel. Dann kommt, leise und mit hochgezogener Augenbraue: „${tr(OFFER_DE, OFFER_EN)}?“ Mit diesen Worten von $n endet die Antwort. " + (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; der Satz steht in Anführungszeichen. Eine der drei Möglichkeiten für den Spieler nimmt den Vorschlag an. " else "") }
    /** The one sentence the game hangs on is never missing. */
    fun offer(text: String, n: String = "") = if (text.isBlank() || offered(text)) text else text.trimEnd() + "\n\n" + (if (n.isEmpty()) tr("$OFFER_DE?", "$OFFER_EN?") else tr("„$OFFER_DE?“, fragt $n.", "“$OFFER_EN?” asks $n."))
    fun replies() = listOf(tr("Her damit", "Give them here") to tr("*$TOOK_DE und lasse sie in der hohlen Hand klappern.* Lass hören. Was steht denn drauf?", "*$TOOK_EN and let them rattle in my palm.* Let's hear it. What do they say?"), tr("Lieber ohne Würfel", "I'd rather do without") to tr("*Ich schließe deine Finger wieder um die Würfel und küsse dich.* Dafür brauche ich keinen Zufall.", "*I close your fingers round the dice again and kiss you.* I don't need luck for that."))

    private val HOW = listOf("Einen Fingerbreit davor hält {N} noch einmal inne und sieht den Spieler an.", "{N} zählt dabei leise bis fünf und schummelt bei der Vier.", "{N} summt dabei ganz leise, sodass der Spieler es auf der Haut spürt.", "Vorher schiebt {N} mit einem Finger den Stoff beiseite.", "{N} bleibt viel länger dort, als die Würfel verlangt haben, und sieht danach völlig unschuldig aus.")
    private val STIRS = listOf("ein angehaltener Atem und Finger, die sich in den Ärmel des Spielers krallen", "ein Lachen, das mittendrin abbricht", "eine Gänsehaut, die {N} nicht verstecken kann", "ein einziges leises Wort, das {N} sofort abstreitet")
    /** After the player's own turn: the game goes on, and the dice are simply handed over. */
    private val MORE_DE = listOf("Weiter. Ich will wissen, was als Nächstes kommt.", "Noch ein Wurf. Hör jetzt bloß nicht auf.", "Hier. Mal sehen, ob du mir auch etwas gönnst."); private val MORE_EN = listOf("Go on. I want to know what comes next.", "One more throw. Don't you dare stop now.", "Here. Let's see if you'll grant me something, too.")
    private val NEXT_DE = listOf("Jetzt du.", "Wirf. Ich habe Zeit.", "Noch einmal. Und wehe, du schummelst."); private val NEXT_EN = listOf("Now you.", "Throw. I've got time.", "Again. And don't you dare cheat.")
    private fun <T> List<T>.at(vararg k: Any) = this[Math.floorMod((k.joinToString("·") + "·dice").hashCode(), size)]
    fun note(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { if (!Spot.may(p, c) || turns.lastOrNull()?.role != "user") return ""; val n = c.name.callName(); val s = state(turns, p.filters.safeword)?.takeIf { it.fresh } ?: return ""
        val next = tr(NEXT_DE.at(c.id, s.count), NEXT_EN.at(c.id, s.count)); val t = s.last; val free = t?.spot?.icon == "⭐"; val a = DOES.at(c.id, turns.size); val b = DOES[(DOES.indexOf(a) + 2) % DOES.size]
        return " | ZWEI WÜRFEL: " + when (s.at) {
            At.OPEN -> (if (took(turns.last().text)) "Der Spieler hat die zwei Würfel angenommen, die $n mitgebracht hat: Auf" else "Zwischen euch liegen zwei Würfel: Auf") + " dem einen steht, was man tut, auf dem anderen, wo. Die Antwort BEGINNT damit, dass $n einen davon aufhebt, zwischen den Fingern dreht, zwei Seiten laut vorliest, nämlich »${a.name}« und »${b.name}«, und über eine davon etwas Freches sagt. Dann legt $n ihn dem Spieler in die Hand, hält die Hand einen Moment fest und sagt: „${tr("Du wirfst.", "You throw.")}“ "
            At.THEIRS -> (if (s.slow) "Der Spieler will genau dasselbe NOCH EINMAL, nur langsamer. " else "") + "Die Würfel zeigen »${t!!.what.name}« und »${t.spot.name}«, und $n ist an der Reihe: $n handelt, der Spieler hält still und spürt es. Die Antwort BEGINNT damit, dass $n genau das tut: $n ${t.what.they.replace("{at}", if (free) "an einer Stelle, die $n sich selbst aussucht und vorher beim Namen nennt" else t.spot.atDe).replace("{on}", if (free) "eine Stelle, die $n sich selbst aussucht und vorher beim Namen nennt" else t.spot.onDe)}. ${if (s.slow) "Dieses Mal dauert es doppelt so lang, und $n sagt dabei kein Wort; zu hören ist nur der Atem." else HOW.at(c.id, s.count, t.does)} Danach schiebt $n dem Spieler die Würfel hin und sagt: „$next“ "
            At.MINE -> "Die Würfel zeigen »${t!!.what.name}« und »${t.spot.name}«, und der SPIELER ${if (s.slow) "tut das jetzt NOCH EINMAL mit $n, halb so schnell wie eben" else "hat das gerade mit $n getan"}. Die Antwort BEGINNT damit, was es mit $n macht: ${STIRS.at(c.id, s.count, t.does)}. Dann verrät $n in einem Satz, wie es sich angefühlt hat, sammelt die beiden Würfel ein, drückt sie dem Spieler in die Hand und sagt: „${tr(MORE_DE.at(c.id, s.count), MORE_EN.at(c.id, s.count))}“ " }.replace("{N}", n) +
            (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. Niemand platzt herein. " else "") }
}
