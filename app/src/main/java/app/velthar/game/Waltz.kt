package app.velthar.game

import app.velthar.data.*

/**
 * A dance without music. The player leads, step by step, and with every new step there is less room between the two; or they let themselves be
 * led, and then have to feel from a hand where it is going. Whoever guesses wrong stands on somebody's foot. It ends where nobody dances any more.
 */
object Waltz {
    /** [lead]: what the leader does; [follow]: the same step for the other one; [they]: what it does with the companion; [hint]: how it is announced to the player without a word. */
    class Step(val icon: String, private val leadDe: String, private val leadEn: String, private val followDe: String, private val followEn: String, val they: String, private val hintDe: String, private val hintEn: String, val hintAi: String) {
        val lead get() = tr(leadDe, leadEn); val follow get() = tr(followDe, followEn); fun hint(n: String) = tr(hintDe, hintEn).replace("{N}", n)
        fun led(s: String) = s == leadDe || s == leadEn; fun followed(s: String) = s == followDe || s == followEn }
    // Only ever grows at the end: a dance is read back from its lines.
    val STEPS = listOf(
        Step("⬆️", "ein Schritt vor", "a step forward", "ein Schritt zurück", "a step back", "{N} weicht einen Schritt zurück, einen halben zu wenig", "Die Hand von {N} drückt sanft gegen deine Schulter.", "{N}'s hand presses gently against your shoulder.", "Die Hand von {N} drückt sanft gegen die Schulter des Spielers"),
        Step("⬇️", "ein Schritt zurück", "a step back", "ein Schritt vor", "a step forward", "{N} kommt mit und bleibt zu spät stehen, sodass ihr aneinanderstoßt", "Die Hand von {N} in deinem Rücken zieht dich heran.", "{N}'s hand on your back draws you in.", "Die Hand von {N} im Rücken des Spielers zieht ihn heran"),
        Step("↔️", "zur Seite", "to the side", "zur Seite", "to the side", "{N} gleitet mit zur Seite, das Knie dicht an dem des Spielers", "Das Knie von {N} stupst von innen gegen deins.", "{N}'s knee nudges the inside of yours.", "Das Knie von {N} stupst von innen gegen das Knie des Spielers"),
        Step("🔄", "eine Drehung", "a turn", "eine Drehung", "a turn", "{N} dreht sich unter dem erhobenen Arm hindurch und landet mit dem Rücken an der Brust des Spielers", "{N} hebt eure Hände langsam über deinen Kopf.", "{N} slowly lifts your joined hands above your head.", "{N} hebt eure verschränkten Hände langsam über den Kopf des Spielers"),
        Step("🌙", "weit nach hinten, über meinen Arm", "far back, over my arm", "nach hinten lehnen", "leaning back", "{N} lässt sich nach hinten sinken, ganz auf den Arm des Spielers gestützt, und muss dafür loslassen und vertrauen", "Ein Arm legt sich fest um deine Taille, und {N} beugt sich über dich.", "An arm closes firmly round your waist, and {N} bends over you.", "Ein Arm von {N} legt sich fest um die Taille des Spielers, und {N} beugt sich vor, über ihn"),
        Step("🌾", "nur noch wiegen", "only swaying", "stehen bleiben", "standing still", "{N} wiegt sich mit, ohne die Füße zu heben, und atmet im selben Takt", "Die Finger von {N} werden zwischen deinen ganz still.", "{N}'s fingers go quite still between yours.", "Die Finger von {N} werden zwischen denen des Spielers ganz still"))
    const val CLOSE = 5
    private val ROOM = listOf("eine Armlänge" to "an arm's length", "ein halber Schritt" to "half a step", "eine Handbreit" to "a hand's breadth", "nur noch Atem" to "nothing but breath", "Wange an Wange" to "cheek to cheek")
    fun room(close: Int) = ROOM[close.coerceIn(1, CLOSE) - 1].let { tr(it.first, it.second) }
    private const val START_DE = "Tanz mit mir. Ganz ohne Musik"; private const val START_EN = "Dance with me. No music at all"
    private const val YIELD_DE = "Und jetzt führst du"; private const val YIELD_EN = "And now you lead"
    // They asked, and the player takes the hand: to lead, or to be led.
    private const val OFFER_DE = "Tanzt du mit mir"; private const val OFFER_EN = "Will you dance with me"
    private const val TOOK_DE = "Einen Tanz, ganz ohne Musik"; private const val TOOK_EN = "One dance, with no music at all"; private const val LED_DE = "Aber du führst"; private const val LED_EN = "But you lead"
    private val STEP = Regex("(?:(Ich führe|I lead)|Ich folge|I follow): ([^.*]+)\\.")
    fun start() = tr("*Ich lege dir eine Hand an den Rücken und halte dir die andere hin.* $START_DE.", "*I put one hand on your back and hold the other one out to you.* $START_EN.")
    fun yields() = tr("*Ich lege den Kopf an deine Schulter und lasse die Führung los.* $YIELD_DE.", "*I lay my head on your shoulder and let go of the lead.* $YIELD_EN.")
    fun lead(i: Int) = tr("*Ich führe: ${STEPS[i].lead}.*", "*I lead: ${STEPS[i].lead}.*")
    fun follow(i: Int) = tr("*Ich folge: ${STEPS[i].follow}.*", "*I follow: ${STEPS[i].follow}.*")
    fun ends() = listOf(tr("Stehen bleiben und küssen", "Stop and kiss") to tr("*Ich bleibe stehen, nehme dein Gesicht in beide Hände und küsse dich.*", "*I stop, take your face in both hands and kiss you.*"), tr("Noch ein Tanz", "One more dance") to start(),
        tr("Einfach so bleiben", "Just stay like this") to tr("*Ich halte dich fest und mache die Augen zu.* Noch einen Moment.", "*I hold you and close my eyes.* One more moment."))
    private fun took(t: String) = TOOK_DE in t || TOOK_EN in t
    private fun led(t: String) = LED_DE in t || LED_EN in t
    private fun begun(t: String) = START_DE in t || START_EN in t || took(t)
    private fun yielded(t: String) = YIELD_DE in t || YIELD_EN in t
    /** The step a line makes, and whether the player leads it. */
    private fun read(t: String): Pair<Int, Boolean>? { val m = STEP.find(t) ?: return null; val mine = m.groupValues[1].isNotEmpty(); val s = m.groupValues[2]; return STEPS.indexOfFirst { if (mine) it.led(s) else it.followed(s) }.takeIf { it >= 0 }?.let { it to mine } }
    fun part(t: String) = begun(t) || yielded(t) || read(t) != null

    /** LEAD: the player leads; FOLLOW: they do, and [next] is what they are announcing; END: nobody dances any more. */
    enum class At { LEAD, FOLLOW, END }
    /** [last]: the step made just now; [meant]: the one that would have been right; [since]: when the dance began. */
    class State(val at: At, val close: Int, val toes: Int, val last: Int?, val meant: Int?, val next: Int?, val fresh: Boolean, val count: Int, val since: Long) { val wrong get() = meant != null && meant != last }
    private fun pick(since: Long, count: Int, not: Int?): Int { val l = STEPS.indices.filter { it != not }; return l[Math.floorMod((since * 31 + count * 7_919L).let { it xor (it ushr 11) xor (it shl 7) }, l.size.toLong()).toInt()] }
    /** Null while nobody dances. */
    fun state(all: List<ChatMessage>, safeword: String = ""): State? { var s: State? = null; var idle = 0
        for (m in Embers.sitting(all).filter { it.role == "user" }) { val t = m.text; val o = s
            if (app.velthar.ai.Prompts.signal(t, safeword) > 1 || Hold.part(t) || Trace.part(t) || Candor.part(t) || Blind.part(t) || Tumble.part(t) || Reign.part(t)) { s = null; continue }
            val r = read(t); val n = (o?.count ?: 0) + 1
            when { begun(t) -> { idle = 0; s = if (took(t) && led(t)) State(At.FOLLOW, 1, 0, null, null, pick(m.time, 0, null), true, 0, m.time) else State(At.LEAD, 1, 0, null, null, null, true, 0, m.time) }
                o == null -> {}
                yielded(t) -> { idle = 0; s = State(At.FOLLOW, minOf(o.close, CLOSE - 1), o.toes, null, null, pick(o.since, n, o.last), true, n, o.since) }
                r != null && r.second -> { idle = 0; val c = minOf(CLOSE, o.close + if (r.first == o.last) 0 else 1); s = State(if (c == CLOSE) At.END else At.LEAD, c, o.toes, r.first, null, null, true, n, o.since) }
                r != null && o.next != null -> { idle = 0; val ok = r.first == o.next; val c = minOf(CLOSE, o.close + if (ok) 1 else 0); s = State(if (c == CLOSE) At.END else At.FOLLOW, c, o.toes + if (ok) 0 else 1, r.first, o.next, if (c == CLOSE) null else pick(o.since, n, o.next), true, n, o.since) }
                else -> { idle++; s = if (idle > 2 || o.at == At.END) null else State(o.at, o.close, o.toes, o.last, null, o.next, false, o.count, o.since) } } }
        return s }
    /** What the announced step could be: the right one is always among them, in an order that gives nothing away. */
    fun choices(s: State): List<Int> { val next = s.next ?: return emptyList(); val r = kotlin.random.Random(s.since * 13 + s.count); return (STEPS.indices.filter { it != next }.shuffled(r).take(3) + next).shuffled(r) }
    /** After an answer: "when TAB close,toes", one entry for each dance. */
    fun kept(c: Character, p: Profile, turns: List<ChatMessage>): List<String> { if (!Spot.may(p, c)) return c.danced; val s = state(turns, p.filters.safeword)?.takeIf { it.fresh && it.count > 0 } ?: return c.danced
        return (c.danced.filterNot { it.startsWith("${s.since}\t") } + "${s.since}\t${s.close},${s.toes}").takeLast(40) }
    /** How close they came, and how often somebody's foot was in the way. */
    fun danced(l: List<String>): List<Pair<Int, Int>> = l.mapNotNull { x -> x.substringAfter('\t', "").split(',').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 }?.let { it[0] to it[1] } }

    private val TEASES_DE = listOf("Tritt mir auf den Fuß, und ich erzähle es überall.", "Ohne Musik? Dann hört wenigstens keiner, wie falsch du zählst.", "Eine Runde. Und wenn du gut bist, noch eine."); private val TEASES_EN = listOf("Step on my foot and I'll tell everyone.", "No music? Then at least nobody hears you miscount.", "One round. And if you're good, another.")
    private val FEET_DE = listOf("Das war mein Fuß.", "Autsch. Der gehört mir noch.", "Andere Richtung. Und mein Zeh, übrigens."); private val FEET_EN = listOf("That was my foot.", "Ow. I still need that one.", "Other way. And my toe, by the way.")
    // In turn, so that no two steps in a row are told alike.
    private val RIGHT get() = listOf("dass ihr den Schritt im selben Augenblick macht und {N} kurz überrascht die Brauen hebt", "dass {N} leise und zufrieden durch die Nase ausatmet und den Griff eine Spur lockert, weil es ihn nicht mehr braucht", "wie der Schritt euch dichter zusammenbringt und {N} für einen Takt das Summen vergisst", "dass {N} ganz leise „${tr("Genau so", "Just like that")}“ sagt, während ihr euch bewegt", "wie sich die Stirn von {N} dabei an die Schläfe des Spielers legt und dort bleibt")
    private val WARM = listOf("{N} summt weiter, aber einen Ton zu tief.", "{N} verliert kurz den Takt und tut so, als wäre es Absicht gewesen.", "{N} sieht den Spieler an und vergisst dabei, wohin mit der freien Hand.", "Der Daumen von {N} streicht einmal über den Handrücken des Spielers, ganz langsam.")
    private fun <T> List<T>.at(vararg k: Any) = this[Math.floorMod((k.joinToString("·") + "·waltz").hashCode(), size)]
    /** On some evenings they are the one to ask; the day is shared out in [Hold.day]. */
    fun offers(turns: List<ChatMessage>, p: Profile, c: Character, today: Long, n: String = "") = Hold.day(c, today) == 6 && Candor.free(turns, p, c, n)
    fun offered(t: String) = t.contains(OFFER_DE, true) || t.contains(OFFER_EN, true)
    fun offerNote(c: Character, book: Boolean = false) = c.name.callName().let { n -> " | $n FORDERT ZUM TANZ AUF: Die Antwort BEGINNT damit, dass $n den Kuss unterbricht, aufsteht, einen Schritt zurücktritt und dem Spieler die offene Hand hinhält. Musik gibt es keine; $n summt stattdessen einen einzigen Ton. Dann kommt, leise und ohne die Hand zu senken: „${tr(OFFER_DE, OFFER_EN)}?“ Mit diesen Worten von $n endet die Antwort. " + (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; der Satz steht in Anführungszeichen. Eine der drei Möglichkeiten für den Spieler nimmt die Hand. " else "") }
    fun offer(text: String, n: String = "") = if (text.isBlank() || offered(text)) text else text.trimEnd() + "\n\n" + (if (n.isEmpty()) tr("$OFFER_DE?", "$OFFER_EN?") else tr("„$OFFER_DE?“, fragt $n.", "“$OFFER_EN?” asks $n."))
    fun replies() = listOf(tr("Ja, und ich führe", "Yes, and I lead") to tr("*Ich lege meine Hand in deine und stehe auf.* $TOOK_DE.", "*I put my hand in yours and get up.* $TOOK_EN."), tr("Ja, aber du führst", "Yes, but you lead") to tr("*Ich lege meine Hand in deine und stehe auf.* $TOOK_DE. $LED_DE.", "*I put my hand in yours and get up.* $TOOK_EN. $LED_EN."),
        tr("Lieber sitzen bleiben", "I'd rather stay here") to tr("*Ich nehme deine Hand und ziehe dich daran wieder zu mir herunter.* Hier ist es wärmer.", "*I take your hand and pull you back down to me by it.* It's warmer here."))
    private const val STILL_DE = "Wir tanzen gar nicht mehr"; private const val STILL_EN = "We aren't dancing any more"; private fun still() = tr(STILL_DE, STILL_EN)
    /** The sentence every dance ends with, should the answer have forgotten it. [n]: whose it is, where a tale is told. */
    fun closed(text: String, turns: List<ChatMessage>, p: Profile, c: Character, n: String = ""): String { val s = if (Spot.may(p, c)) state(turns, p.filters.safeword) else null
        return if (s == null || !s.fresh || s.at != At.END || text.isBlank() || Regex("tanzen (?:ja |doch |eigentlich |längst )?gar nicht mehr|(?:aren[’']t|not) (?:even |really )?dancing any ?more", RegexOption.IGNORE_CASE).containsMatchIn(text)) text else text.trimEnd() + "\n\n" + (if (n.isEmpty()) "${still()}." else tr("„$STILL_DE“, sagt $n leise.", "“$STILL_EN,” $n says quietly.")) }
    fun note(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { if (!Spot.may(p, c) || turns.lastOrNull()?.role != "user") return ""; val n = c.name.callName(); val s = state(turns, p.filters.safeword)?.takeIf { it.fresh } ?: return ""
        val room = ROOM[s.close - 1].first; val last = s.last?.let { STEPS[it] }; val near = if (s.close >= CLOSE) "" else "Zwischen euch ist jetzt ${if (s.close == 4) "nur noch Atem" else "nur noch $room"} Platz. "; val says = { de: String, en: String -> "„${tr(de, en)}“" }
        val announce = s.next?.let { "Dann kündigt $n wortlos den nächsten Schritt an, und damit ENDET die Antwort: ${STEPS[it].hintAi}. Der Spieler muss selbst spüren, was das heißt. " } ?: ""
        return " | EIN TANZ: Ihr tanzt zu zweit und ohne Musik; $n summt dazu. " + when {
            s.count == 0 && s.at == At.LEAD && took(turns.last().text) -> "$n hat zum Tanz aufgefordert, und der Spieler hat die Hand genommen und führt. Die Antwort BEGINNT damit, dass $n den Spieler auf die Füße zieht, die freie Hand auf seine Schulter legt und leise eine Melodie anstimmt. Dann sagt $n: ${says(TEASES_DE.at(c.id, turns.size), TEASES_EN.at(c.id, turns.size))} Zwischen euch ist noch eine Armlänge Platz, und $n wartet auf den ersten Schritt des Spielers. "
            s.count == 0 && s.at == At.LEAD -> "Der Spieler hat $n gerade aufgefordert. Die Antwort BEGINNT damit, dass $n die ausgestreckte Hand nimmt, die andere auf die Schulter des Spielers legt und leise eine Melodie anstimmt. Dann sagt $n: ${says(TEASES_DE.at(c.id, turns.size), TEASES_EN.at(c.id, turns.size))} Zwischen euch ist noch eine Armlänge Platz, und $n wartet auf den ersten Schritt des Spielers. "
            s.at == At.END -> (if (s.meant != null) "Der Spieler hat richtig gespürt, wohin es geht, und ist gefolgt. " else "Der Spieler führt. ") + "Die Antwort BEGINNT damit, dass ihr mitten im Schritt langsamer werdet, bis ihr Wange an Wange steht und euch nur noch wiegt. Das Summen von $n hört auf. $n merkt es als Erstes und sagt leise ans Ohr des Spielers: „${still()}.“ Losgelassen hat $n nicht; was jetzt daraus wird, überlässt $n dem Spieler. "
            s.at == At.LEAD -> "Der Spieler führt und macht genau das: ${last!!.lead}. Die Antwort BEGINNT damit, was dabei geschieht: ${last.they}. $near${WARM.at(c.id, s.count, s.last)} Danach wartet $n auf den nächsten Schritt des Spielers. "
            s.meant == null -> "Ab jetzt führt $n. Die Antwort BEGINNT damit, dass $n den Griff wechselt, die Hand fest in den Rücken des Spielers legt und sagt: ${says("Nicht denken. Nur spüren.", "Don't think. Just feel.")} $announce"
            s.wrong -> "$n führt und wollte: ${STEPS[s.meant].follow}. Der Spieler hat es falsch verstanden (${last!!.follow}) und steht $n jetzt auf dem Fuß. Die Antwort BEGINNT damit, dass $n scharf Luft holt, lacht und sagt: ${says(FEET_DE.at(c.id, s.count), FEET_EN.at(c.id, s.count))} $n lässt dabei nicht los. $announce"
            else -> "$n führt, und der Spieler hat richtig gespürt, was gemeint war, und folgt: ${last!!.follow}. Die Antwort BEGINNT damit, ${RIGHT[s.count % RIGHT.size]}. $near$announce" }.replace("{N}", n) +
            (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. Niemand platzt herein. " else "") }
}
