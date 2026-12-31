package app.velthar.game

import app.velthar.data.*

/**
 * Truth or kiss: they ask, the player answers honestly or kisses instead; then the other way round. The phone picks the questions and decides
 * whether somebody would rather kiss than tell, so it is not always the same evening; what the player said is kept, and they come back to it.
 */
object Candor {
    class Ask(val de: String, val en: String) { val text get() = tr(de, en); fun isIn(t: String) = de in t || en in t }
    /** What they ask the player. */
    private val THEIRS = listOf(
        Ask("Wann hast du zum ersten Mal daran gedacht, mich zu küssen?", "When did you first think about kissing me?"),
        Ask("Was an mir macht dich nervös?", "What is it about me that makes you nervous?"),
        Ask("Woran hast du gestern gedacht, kurz bevor du eingeschlafen bist?", "What were you thinking of last night, just before you fell asleep?"),
        Ask("Was wolltest du mir schon lange sagen und hast es dann doch gelassen?", "What have you wanted to tell me for ages and then kept to yourself?"),
        Ask("Was würdest du tun, wenn diese Tür bis morgen früh verriegelt wäre?", "What would you do if that door were locked until morning?"),
        Ask("Wohin soll ich dich als Nächstes küssen?", "Where should I kiss you next?"),
        Ask("Was war der mutigste Kuss deines Lebens?", "What was the bravest kiss of your life?"),
        Ask("Wobei hast du mich schon einmal heimlich beobachtet?", "What have you secretly watched me doing?"),
        Ask("Was soll ich viel öfter mit dir machen?", "What should I do with you far more often?"),
        Ask("Was hast du noch nie jemandem erzählt?", "What have you never told anybody?"),
        Ask("Wenn du eine Stunde lang über mich bestimmen dürftest: Womit fängst du an?", "If you could give me orders for an hour: what comes first?"),
        Ask("Was hast du bisher nur in Gedanken mit mir getan?", "What have you done with me only in your head so far?"),
        // Only ever added at the end: the answers are kept under the number of the question.
        Ask("Welche Stelle an dir hat noch nie jemand geküsst?", "Which spot on you has nobody ever kissed?"),
        Ask("Woran merke ich, dass du mich willst, bevor du es sagst?", "How can I tell that you want me before you say so?"),
        Ask("Hast du schon einmal so getan, als würdest du schlafen, damit ich bleibe?", "Have you ever pretended to be asleep so that I would stay?"),
        Ask("Was soll ich dir ausziehen, und was darf anbleiben?", "What should I take off you, and what may stay on?"),
        Ask("Wann warst du das letzte Mal meinetwegen eifersüchtig?", "When were you last jealous because of me?"),
        Ask("Lieber langsam oder lieber sofort?", "Slowly, or right away?"),
        Ask("Welches Wort von mir willst du ganz nah an deinem Ohr hören?", "Which word do you want to hear from me, right at your ear?"),
        Ask("Was tust du morgen früh als Erstes, wenn du neben mir aufwachst?", "What is the first thing you do tomorrow if you wake up next to me?"))
    /** What the player asks them. */
    private val OURS = listOf(
        Ask("Wann hast du gemerkt, dass du mich willst?", "When did you notice that you want me?"),
        Ask("Was geht in dir vor, wenn ich dich so ansehe?", "What happens inside you when I look at you like this?"),
        Ask("Was würdest du mit mir anstellen, wenn du dich trauen würdest?", "What would you do with me if you dared?"),
        Ask("Wann hast du zuletzt meinetwegen wach gelegen?", "When did you last lie awake because of me?"),
        Ask("Was an mir bringt dich aus der Fassung?", "What about me makes you lose your composure?"),
        Ask("Was würdest du vor anderen nie zugeben?", "What would you never admit in front of others?"),
        Ask("Was machst du, wenn ich dich jetzt eine ganze Minute lang nicht anfasse?", "What will you do if I don't touch you for a whole minute now?"),
        Ask("Welcher Kuss von mir geht dir nicht mehr aus dem Kopf?", "Which kiss of mine can't you get out of your head?"),
        Ask("Wovor hast du bei mir ein kleines bisschen Angst?", "What about me scares you, just a little?"),
        Ask("Worum hast du mich noch nie zu bitten gewagt?", "What have you never dared to ask me for?"),
        Ask("Welche Stelle an dir soll ich noch finden?", "Which spot on you am I still supposed to find?"),
        Ask("Was hast du heute nur für mich angezogen?", "What are you wearing today just for me?"),
        Ask("Wie oft hast du heute auf meinen Mund gesehen?", "How often have you looked at my mouth today?"),
        Ask("Was soll ich als Nächstes tun, und wie langsam?", "What should I do next, and how slowly?"),
        Ask("Womit bringe ich dich dazu, dass du bitte sagst?", "How do I get you to say please?"),
        Ask("Wovon hast du letzte Nacht geträumt?", "What did you dream about last night?"),
        Ask("Bist du lieber die Person, die führt, oder die, die sich führen lässt?", "Do you prefer to lead, or to be led?"),
        Ask("Was vermisst du als Erstes, wenn ich gehe?", "What do you miss first when I leave?"))
    private const val START_DE = "Wahrheit oder Kuss. Du fragst zuerst."; private const val START_EN = "Truth or kiss. You ask first."
    private const val NEXT_DE = "Du bist wieder dran. Frag mich."; private const val NEXT_EN = "Your turn again. Ask me."
    private const val YES_DE = "Einverstanden. Du fragst zuerst."; private const val YES_EN = "Agreed. You ask first."
    private const val OFFER_DE = "Wahrheit oder Kuss"; private const val OFFER_EN = "Truth or kiss"
    private const val OPEN_DE = "Ehrlich:"; private const val OPEN_EN = "Honestly:"
    private const val KISS_DE = "Dann eben ein Kuss."; private const val KISS_EN = "A kiss it is, then."
    fun start() = tr("*Ich setze mich so dicht vor dich, dass sich unsere Knie berühren.* $START_DE", "*I sit down so close in front of you that our knees touch.* $START_EN")
    fun next() = tr("*Ich halte deinen Blick fest.* $NEXT_DE", "*I hold your gaze.* $NEXT_EN")
    fun mum() = tr("*Ich lege dir lächelnd einen Finger auf die Lippen.* Das sage ich dir nicht.", "*I lay a finger on your lips, smiling.* I'm not telling.")
    fun kiss() = tr("*Ich schüttle den Kopf, ziehe dich an mich und küsse dich.* $KISS_DE", "*I shake my head, pull you close and kiss you.* $KISS_EN")
    fun ask(a: Ask) = tr("*Ich tippe dir mit dem Finger ans Knie.* ${a.de}", "*I tap your knee with one finger.* ${a.en}")
    /** The beginning of an answer; the rest is the player's own. [n]: in an adventure, whom it is told about. */
    fun honest(n: String = "") = if (n.isEmpty()) tr("*Ich sehe dich an.* $OPEN_DE ", "*I look at you.* $OPEN_EN ") else tr("Ich sehe $n an. „$OPEN_DE ", "I look at $n. “$OPEN_EN ")
    private fun first(t: String) = listOf(START_DE, START_EN, YES_DE, YES_EN).any { it in t }
    private fun begins(t: String) = first(t) || NEXT_DE in t || NEXT_EN in t
    /** Any line of this game that can be told by itself. */
    fun part(t: String) = begins(t) || KISS_DE in t || KISS_EN in t || OPEN_DE in t && "?" !in t || OPEN_EN in t && "?" !in t || OURS.any { it.isIn(t) }
    private val KISSES = Regex("küss|kuss|\\bkiss", RegexOption.IGNORE_CASE)
    /** Only what was said: gestures between stars, or outside of the quotes of an adventure, are no answer. */
    private fun words(t: String): String { val q = Regex("[„“\"]([^„“”\"]+)[“”\"]?").findAll(t).map { it.groupValues[1] }.joinToString(" "); return (if ('*' !in t && q.isNotBlank()) q else t.replace(Regex("\\*[^*]*\\*"), " ")).replace(OPEN_DE, " ").replace(OPEN_EN, " ").replace(Regex("\\s+"), " ").trim() }
    private fun pick(l: Int, vararg k: Any) = Math.floorMod((k.joinToString("·") + "·candor").hashCode(), l)

    /** ASKED: they ask, the player is to answer; HEARD: answered; PAID: kissed instead. TOLD: they answer the player's question; DODGED: they would rather kiss. */
    enum class At { ASKED, HEARD, PAID, TOLD, DODGED, /** the player would rather not say, and owes nothing for it */ KEPT }
    /** [q]: what is asked right now; [said]: what the player answered. [used]: the player's questions so far. [since]: when this evening began. */
    class State(val at: At, val q: Ask, val said: String, val fresh: Boolean, val used: List<Ask>, val since: Long, val first: Boolean)
    /** Kept as "when TAB which TAB what": the evening it was said on counts as not yet known, or the questions would change under their feet. */
    private fun kept(c: Character, before: Long) = c.candid.mapNotNull { l -> l.split('\t', limit = 3).takeIf { it.size == 3 && (it[0].toLongOrNull() ?: 0) < before } }
    fun state(all: List<ChatMessage>, c: Character, safeword: String = ""): State? { val turns = Embers.sitting(all).filter { it.role == "user" }; val since = turns.firstOrNull()?.time ?: return null
        val old = kept(c, since).map { it[1] }; val asked = mutableListOf<Ask>(); val used = mutableListOf<Ask>(); var s: State? = null; var idle = 0; var shy = false
        for (m in turns) { val t = m.text; val o = s; if (app.velthar.ai.Prompts.signal(t, safeword) > 1 || Hold.part(t) || Trace.part(t) || Blind.part(t) || Tumble.part(t) || Waltz.part(t) || Reign.part(t)) { s = null; continue }
            val mine = OURS.firstOrNull { it.isIn(t) }
            fun to(at: At, q: Ask, said: String = "", first: Boolean = false) { idle = 0; s = State(at, q, said, true, used.toList(), since, first) }
            when { begins(t) -> { val i = pick(THEIRS.size, c.id, since); val l = THEIRS.drop(i) + THEIRS.take(i); val left = (l - asked.toSet()).ifEmpty { asked.clear(); l }; val q = left.firstOrNull { "<" + THEIRS.indexOf(it) !in old } ?: left.first(); asked += q; to(At.ASKED, q, first = first(t)) }
                o == null -> {}
                mine != null -> { used += mine; shy = !shy && pick(100, c.id, since, mine.de) < 20 + Shame.of(c) / 3; to(if (shy) At.DODGED else At.TOLD, mine) }
                o.at == At.ASKED && (KISS_DE in t || KISS_EN in t || words(t).isEmpty() && KISSES.containsMatchIn(t)) -> to(At.PAID, o.q)
                o.at == At.ASKED && Agreed.keeps(t) -> to(At.KEPT, o.q)
                o.at == At.ASKED && words(t).let { it.isNotEmpty() && '?' !in it } -> to(At.HEARD, o.q, words(t).take(300))
                else -> { idle++; s = if (idle > 2) null else State(o.at, o.q, o.said, false, o.used, since, false) } } }
        return s }
    fun may(p: Profile, c: Character) = Spot.may(p, c)
    /** Four questions for them, new ones first. */
    fun questions(s: State, c: Character): List<Ask> { val old = kept(c, s.since).map { it[1] }; val i = pick(OURS.size, c.id, s.since); return (OURS.drop(i) + OURS.take(i)).filter { it !in s.used }.sortedBy { ">" + OURS.indexOf(it) in old }.take(4) }
    /** After an answer of theirs: what the player told, and what they were asked. [turns] end with that answer. */
    fun learned(c: Character, p: Profile, turns: List<ChatMessage>): List<String> { if (!may(p, c)) return c.candid; val s = state(turns, c, p.filters.safeword)?.takeIf { it.fresh } ?: return c.candid
        val k = when (s.at) { At.HEARD -> "<" + THEIRS.indexOf(s.q); At.TOLD -> ">" + OURS.indexOf(s.q); else -> return c.candid }
        return (c.candid.filterNot { it.split('\t').getOrNull(1) == k } + "${s.since}\t$k\t${s.said.replace('\t', ' ')}").takeLast(40) }
    /** What the player told them: question and answer, the latest last. */
    fun told(c: Character, before: Long = Long.MAX_VALUE): List<Pair<Ask, String>> = kept(c, before).filter { it[1].startsWith("<") && it[2].isNotBlank() }.mapNotNull { l -> l[1].drop(1).toIntOrNull()?.let(THEIRS::getOrNull)?.let { it to l[2] } }

    private val LEAN = listOf("{N} beugt sich vor und stützt beide Hände auf die Knie des Spielers", "{N} nimmt eine Hand des Spielers und zeichnet beim Fragen kleine Kreise in die Handfläche", "{N} legt den Kopf schief und lässt sich mit der Frage unverschämt viel Zeit", "{N} rückt so nah heran, dass die Frage fast ein Flüstern ist")
    private val PAYS = listOf("{N} öffnet den Mund, überlegt es sich anders und küsst den Spieler mitten in die Stille", "{N} wird rot, lacht kurz auf und zieht den Spieler am Kragen zu sich, bis nichts mehr zu sagen ist", "{N} sagt sehr langsam „Kuss“ und nimmt sich dafür doppelt so viel Zeit wie nötig")
    fun note(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { if (!may(p, c) || turns.lastOrNull()?.role != "user") return ""; val s = state(turns, c, p.filters.safeword)?.takeIf { it.fresh } ?: return ""; val n = c.name.callName()
        fun way(l: List<String>) = l[pick(l.size, c.id, s.q.de, s.since)].replace("{N}", n)
        val back = if (s.first) told(c, s.since).lastOrNull()?.let { (q, a) -> "Das Spiel kennt ihr schon: An einem früheren Abend hat $n den Spieler gefragt »${q.text}«, und der SPIELER hat geantwortet: »$a«. $n erinnert ihn zuerst in einem Satz daran. " }.orEmpty() else ""
        return " | WAHRHEIT ODER KUSS (wer nicht antworten will, küsst): " + when (s.at) {
            At.ASKED -> "$n STELLT jetzt eine Frage, und der SPIELER muss sie gleich beantworten oder $n küssen. ${back}${way(LEAN)}. Gefragt wird in der ganzen Antwort nur ein einziges Mal, und zwar im LETZTEN Satz, wörtlich: »${s.q.text}« Dann wartet $n. "
            At.HEARD -> "$n hatte gefragt: »${s.q.text}« Der SPIELER hat ehrlich geantwortet: »${s.said}«. Die Antwort BEGINNT damit, was genau diese Worte mit $n machen: im Gesicht, in den Händen, im Atem. Dann sagt $n etwas dazu, das nur auf diese Antwort passt, und gibt dafür selbst ein kleines Stück Wahrheit zurück. Am Schluss sagt $n, dass jetzt der Spieler fragen darf. "
            At.PAID -> "$n hatte gefragt: »${s.q.text}« Statt zu antworten, küsst der SPIELER $n. Die Antwort BEGINNT mit diesem Kuss: $n nimmt ihn als Bezahlung an und lässt sich nicht billig abspeisen. Dann zieht $n vergnügt einen eigenen Schluss daraus, dass der Spieler ausgerechnet dieser Frage ausweicht. Am Schluss sagt $n, dass jetzt der Spieler fragen darf. "
            At.KEPT -> "$n hatte gefragt: »${s.q.text}« Der Spieler möchte das für sich behalten, und das ist in Ordnung: $n fragt nicht nach, rät nicht und verlangt auch keinen Kuss dafür. Die Antwort BEGINNT damit, dass $n nickt und sagt: „${tr("Dann gehört das dir. Frag du mich etwas.", "Then that stays yours. You ask me something.")}“ "
            At.TOLD -> "Der Spieler fragt $n: »${s.q.text}« $n wählt die WAHRHEIT. Die Antwort BEGINNT mit einem kurzen Zögern, das man sieht. Dann antwortet $n in zwei bis vier gesprochenen Sätzen genau auf diese Frage: ein bestimmter Augenblick oder ein bestimmter Wunsch, mit einer Einzelheit, die ein bisschen peinlich ist. $n nimmt nichts davon zurück und wartet, was der Spieler damit macht. "
            At.DODGED -> "Der Spieler fragt $n: »${s.q.text}« $n wählt den KUSS. Die Antwort BEGINNT so: ${way(PAYS)}. Danach sagt $n, noch außer Atem, einen einzigen Satz: dass diese Frage gefährlich gut war. " } +
            (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. Niemand platzt herein. " else "") }

    // ---- Without being asked: on some evenings they propose it, on others they come back to what the player once told them. ----
    /** None of the games for two is being played. */
    internal fun idle(turns: List<ChatMessage>, p: Profile, c: Character) = state(turns, c, p.filters.safeword) == null && Trace.state(turns, c, p.filters.safeword) == null && Blind.state(turns, c, p.filters.safeword) == null && Tumble.state(turns, p.filters.safeword) == null && Waltz.state(turns, p.filters.safeword) == null && Reign.state(turns, p.filters.safeword) == null
    internal fun free(turns: List<ChatMessage>, p: Profile, c: Character, n: String): Boolean { val l = turns.lastOrNull()?.takeIf { it.role == "user" } ?: return false
        return may(p, c) && '?' !in l.text && app.velthar.ai.Prompts.signal(l.text, p.filters.safeword) == 0 && idle(turns, p, c) && turns.lastOrNull { it.role == "assistant" }?.let { Embers.near(it.text) } == true && Hold.early(turns, p, c, n) }
    private fun before(c: Character, turns: List<ChatMessage>) = told(c, Embers.sitting(turns).firstOrNull()?.time ?: 0)
    fun offers(turns: List<ChatMessage>, p: Profile, c: Character, today: Long, n: String = "") = Hold.day(c, today).let { it == 2 || it == 1 && before(c, turns).isEmpty() } && free(turns, p, c, n)
    fun offered(t: String) = t.contains(OFFER_DE, true) || t.contains(OFFER_EN, true)
    fun offerNote(c: Character, book: Boolean = false) = c.name.callName().let { n -> " | $n SCHLÄGT EIN SPIEL VOR: Die Antwort BEGINNT damit, dass $n den Kuss unterbricht und dem Spieler einen Finger auf die Lippen legt. $n will heute etwas wissen. Dann kommt, leise und neugierig: „${tr(OFFER_DE, OFFER_EN)}?“ Mit diesen Worten von $n endet die Antwort. " + (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; der Satz steht in Anführungszeichen. Eine der drei Möglichkeiten für den Spieler nimmt den Vorschlag an. " else "") }
    fun offer(text: String, n: String = "") = if (text.isBlank() || offered(text)) text else text.trimEnd() + "\n\n" + (if (n.isEmpty()) tr("$OFFER_DE?", "$OFFER_EN?") else tr("„$OFFER_DE?“, fragt $n.", "“$OFFER_EN?” asks $n."))
    fun replies() = listOf(tr("Einverstanden", "Agreed") to tr("*Ich nicke und lasse dich nicht aus den Augen.* $YES_DE", "*I nod and don't take my eyes off you.* $YES_EN"), tr("Heute nur küssen", "Only kisses tonight") to tr("*Ich küsse deinen Finger und dann dich.* Heute will ich nicht reden.", "*I kiss your finger, and then you.* I don't want to talk tonight."))
    /** What the player once told them, out of the blue: they have not forgotten, and do something with it. */
    fun recall(turns: List<ChatMessage>, p: Profile, c: Character, today: Long, n: String = ""): String { if (Hold.day(c, today) != 1) return ""; val l = before(c, turns); if (l.isEmpty() || !free(turns, p, c, n)) return ""; val (q, a) = l[pick(l.size, c.id, today)]; val m = c.name.callName()
        return " | $m HAT NICHT VERGESSEN: An einem früheren Abend hat $m den Spieler gefragt »${q.text}«, und der SPIELER hat ehrlich geantwortet: »$a«. Jetzt, mitten im Kuss, kommt $m von selbst darauf zurück: Die Antwort BEGINNT mit einer Geste, die genau dazu passt, und dann sagt $m in einem Satz, dass diese Worte seitdem nicht aus dem Kopf gehen. " + (if (n.isNotEmpty()) "Erzählt wird das wie jede andere Seite des Abenteuers; was $m sagt, steht in Anführungszeichen. " else "") }

    private fun core(t: String) = Regex("\\p{L}{4,}").findAll(t.lowercase()).map { it.value }.toList()
    /** They were to ask and did not: then the question is added. */
    fun shown(text: String, turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { if (text.isBlank() || !may(p, c) || turns.lastOrNull()?.role != "user") return text; val s = state(turns, c, p.filters.safeword)?.takeIf { it.fresh && it.at == At.ASKED } ?: return text
        val have = core(text).toSet(); val want = core(s.q.text); if (want.count { it in have } * 10 >= want.size * 7) return text
        return text.trimEnd() + "\n\n" + (if (book) c.name.callName().let { n -> tr("„${s.q.text}“, fragt $n.", "“${s.q.text}” asks $n.") } else s.q.text) }
}
