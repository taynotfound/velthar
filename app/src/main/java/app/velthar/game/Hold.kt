package app.velthar.game

import app.velthar.data.*

/**
 * Whoever kisses first loses. The player comes closer in small steps, the other one holds out and gives as good as they get; how much composure is left
 * the phone counts, so that nobody gives in after one sentence or never. Each has a weakness of their own that counts double.
 */
object Hold {
    /** [back]: what the other one does in return, a different thing for every step. */
    enum class Move(private val de: String, private val en: String, val power: Int, private val lineDe: String, private val lineEn: String, val what: String, val back: String) {
        LOOK("Auf die Lippen sehen", "Look at their lips", 1, "*Ich sehe auf deine Lippen und dann ganz langsam wieder hoch.*", "*I look at your lips, and then very slowly up again.*", "hat {N} lange auf die Lippen gesehen", "{N} befeuchtet sich mit Absicht die Lippen und lächelt dabei"),
        CLOSER("Noch näher", "Even closer", 2, "*Ich komme so nah, dass nur noch ein Atemzug zwischen uns passt.*", "*I come so close that there is only a breath left between us.*", "ist bis auf einen Atemzug herangekommen", "{N} streift mit der Nasenspitze die des Spielers und bleibt genau dort"),
        WHISPER("Etwas ins Ohr flüstern", "Whisper in their ear", 2, "*Ich beuge mich vor und flüstere dir ins Ohr:* Du willst es doch auch.", "*I lean in and whisper in your ear:* You want it, too.", "hat {N} ins Ohr geflüstert, dass {N} es doch auch will", "{N} flüstert dem Spieler ebenso leise eine freche Antwort ins andere Ohr"),
        THUMB("Daumen über die Unterlippe", "Thumb across the lower lip", 3, "*Ich fahre dir mit dem Daumen langsam über die Unterlippe.*", "*I run my thumb slowly across your lower lip.*", "ist {N} mit dem Daumen über die Unterlippe gefahren", "{N} beißt ganz leicht in den Daumen des Spielers und hält den Blick"),
        HAIR("Haare aus dem Nacken streichen", "Brush the hair from their neck", 2, "*Ich streiche dir die Haare aus dem Nacken und lasse die Hand dort liegen.*", "*I brush the hair from your neck and leave my hand there.*", "hat {N} die Haare aus dem Nacken gestrichen und die Hand dort gelassen", "{N} legt die Hand flach auf die Brust des Spielers und zählt laut dessen Herzschläge"),
        AWAY("Plötzlich zurücklehnen", "Suddenly lean back", 2, "*Ich lehne mich auf einmal zurück und tue, als wäre nichts.*", "*I suddenly lean back and act as if nothing had happened.*", "hat sich auf einmal zurückgelehnt, als wäre nichts", "{N} rückt ohne nachzudenken hinterher, merkt es zu spät und tut, als wäre das Absicht gewesen");
        val title get() = tr(de, en); val line get() = tr(lineDe, lineEn)
        internal val both get() = listOf(lineDe, lineEn)
        internal fun isIn(t: String, n: String) = both.any { it in t || n.isNotEmpty() && Spot.tale(it, n) in t } }
    private const val DE = "*Ich halte kurz vor deinem Mund inne.* Wer zuerst küsst, verliert."; private const val EN = "*I stop just short of your mouth.* Whoever kisses first loses."
    private const val GIVE_DE = "*Ich halte es nicht mehr aus und küsse dich.* Du hast gewonnen."; private const val GIVE_EN = "*I can't hold out any longer and kiss you.* You win."
    private const val YES_DE = "*Ich rücke näher, bis kaum noch Luft zwischen uns ist.* Abgemacht. Du verlierst."; private const val YES_EN = "*I move closer until there is hardly any air between us.* Deal. You are going to lose."
    private val STARTS = listOf(DE, EN, YES_DE, YES_EN)
    /** They ask for it themselves: these words are what the phone looks for, and what it adds when they are missing. */
    private const val DARE_DE = "Wer zuerst küsst, verliert"; private const val DARE_EN = "Whoever kisses first loses"
    fun accept() = tr(YES_DE, YES_EN)
    fun start() = tr(DE, EN); fun give() = tr(GIVE_DE, GIVE_EN)
    private fun w(s: String) = Regex("(?<!\\p{L})(?:$s)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val KISS = w("(?:küsse|küss)|kiss|(?:press|put) my (?:lips|mouth)|meine lippen auf|(?:losing|conceding|taking) the (?:bet|loss)"); private val NOT = w("nicht|nie|kein(?:e|en)?|ohne|fast|beinahe|not|never|don['’]?t|won['’]?t|almost|without")
    /** The word "Whoever kisses first" is no kiss; what the player does is a sentence with "I" and without a "not". */
    private fun kissed(t: String) = t.split(Regex("(?<=[.!?*])")).any { KISS.containsMatchIn(it) && w("ich|i").containsMatchIn(it) && !NOT.containsMatchIn(it) }

    /** They may lose sooner than the phone thinks ("I give up", and a kiss, at three of nine: measured 2026-12-30). Then that is how it was. */
    private val GAVE = w("ich gebe? (?:es )?auf(?! kein)|ich geb['’]? auf(?! kein)|du hast gewonnen|ich habe? verloren|i give (?:up|in)|you win|you['’]ve won|i['’]ve lost|i lost"); private val TOUCHED = Regex("küss|kuss|mund findet|\\bkiss|lips (?:crash|meet|find)|mouth finds", RegexOption.IGNORE_CASE)
    private fun gaveIn(t: String) = GAVE.containsMatchIn(t) && TOUCHED.containsMatchIn(t)
    /** Any line of this game, in a chat or on a page: while it goes on, the two of them are close. */
    private val PARTS by lazy { (Move.entries.flatMap { it.both } + STARTS).map { l -> Regex(Regex("\\*([^*]+)\\*").find(l)!!.groupValues[1].replace(Spot.ITS, "you").split(Spot.YOU).joinToString("\\S+") { Regex.escape(it) }) } }
    fun part(t: String) = PARTS.any { it.containsMatchIn(t) }

    fun may(p: Profile, c: Character) = Spot.may(p, c)
    fun weak(c: Character) = Move.entries[Math.floorMod((c.id + "·hold").hashCode(), Move.entries.size)]
    /** How much it takes: six for somebody who gives in easily, nine for somebody proud. */
    fun nerve(c: Character) = 6 + Math.floorMod((c.id + "·nerve").hashCode(), 4)
    enum class End { OPEN, THEY, PLAYER }
    /** [last]: what the newest line of the player was; null for the beginning or words of their own. [fresh]: decided or begun by the newest line. */
    class State(val done: List<Move>, val left: Int, val of: Int, val end: End, val last: Move?, val fresh: Boolean)
    /** Null while nobody is playing. [n]: in an adventure, the name that stands for "you". */
    fun state(all: List<ChatMessage>, c: Character, safeword: String = "", n: String = ""): State? { val turns = Embers.sitting(all).filter { it.role == "user" || it.role == "assistant" }
        val at = turns.indexOfLast { m -> m.role == "user" && STARTS.any { it in m.text || n.isNotEmpty() && Spot.tale(it, n) in m.text } }; if (at < 0) return null
        var s = State(emptyList(), nerve(c), nerve(c), End.OPEN, null, true)
        for (m in turns.drop(at + 1)) { if (m.role == "assistant") { if (s.end == End.OPEN && gaveIn(m.text)) s = State(s.done, 0, s.of, End.THEY, s.last, true); continue }; if (app.velthar.ai.Prompts.signal(m.text, safeword) > 1 || s.end != End.OPEN || Trace.part(m.text) || Candor.part(m.text) || Blind.part(m.text) || Tumble.part(m.text) || Waltz.part(m.text) || Reign.part(m.text)) return null
            val k = Move.entries.firstOrNull { it.isIn(m.text, n) }
            s = if (k != null) { val left = maxOf(0, s.left - if (k in s.done) 1 else k.power * if (k == weak(c)) 2 else 1); State((s.done + k).distinct(), left, s.of, if (left == 0) End.THEY else End.OPEN, k, true) }
                else if (listOf(GIVE_DE, GIVE_EN).any { it in m.text || n.isNotEmpty() && Spot.tale(it, n) in m.text } || kissed(m.text)) State(s.done, s.left, s.of, End.PLAYER, null, true) else State(s.done, s.left, s.of, End.OPEN, null, false) }
        return s }
    private fun begun(all: List<ChatMessage>, n: String) = Embers.sitting(all).lastOrNull { m -> m.role == "user" && STARTS.any { it in m.text || n.isNotEmpty() && Spot.tale(it, n) in m.text } }
    /** After an answer: how it ended goes into the book, once per game, however often the answer is fetched anew. [turns] end with that answer. */
    fun kept(c: Character, p: Profile, turns: List<ChatMessage>, n: String = ""): List<String> { if (!may(p, c)) return c.holds; val s = state(turns, c, p.filters.safeword, n)?.takeIf { it.end != End.OPEN } ?: return c.holds; val at = begun(turns, n)?.time ?: return c.holds
        return (c.holds.filterNot { it.startsWith("$at/") } + ("$at/" + (if (s.end == End.THEY) "+" else "-") + (if (weak(c) in s.done) "w" else ""))).takeLast(100) }
    fun won(c: Character) = c.holds.count { '+' in it }; fun lost(c: Character) = c.holds.count { '-' in it }
    fun weakKnown(c: Character) = c.holds.any { it.endsWith("w") }
    /** Early in an evening, on some days: they dare the player. Not in the middle of a question, and once at most. */
    fun dares(turns: List<ChatMessage>, p: Profile, c: Character, today: Long, n: String = ""): Boolean { val l = turns.lastOrNull()?.takeIf { it.role == "user" } ?: return false; if (!may(p, c) || Embers.never(p.filters, c).any { it == "langsames Necken" || it == "warten müssen" } || '?' in l.text || app.velthar.ai.Prompts.signal(l.text, p.filters.safeword) > 0 || day(c, today) !in listOf(0, 3) && !(Nights.rematchDue(c) && today - c.tryst!!.day in 0L..1L)) return false; return early(turns, p, c, n) }
    internal fun day(c: Character, today: Long) = Math.floorMod((c.id + today).hashCode(), 8)
    /** The first kiss has been returned, and nobody has begun a game yet. */
    internal fun early(turns: List<ChatMessage>, p: Profile, c: Character, n: String = ""): Boolean {
        val s = Embers.sitting(turns); return Embers.willing(turns, c) && Embers.at(s, p.filters.safeword).let { it == Embers.At.NEARING || it == Embers.At.THERE } && s.count { it.role == "assistant" && Embers.near(it.text) } == 1 && begun(s, n) == null && s.none { it.role == "assistant" && (dared(it.text) || Candor.offered(it.text) || Blind.offered(it.text) || Tumble.offered(it.text) || Waltz.offered(it.text) || Reign.offered(it.text)) } }
    fun dared(t: String) = t.contains(DARE_DE, true) || t.contains(DARE_EN, true)
    fun dareNote(c: Character, book: Boolean = false) = c.name.callName().let { n -> " | $n FORDERT DEN SPIELER HERAUS: Die Antwort BEGINNT damit, dass $n den Kuss abbricht und mit dem Mund ganz nah am Mund des Spielers bleibt. Dann kommt, leise und mit einem herausfordernden Lächeln: „${tr(DARE_DE, DARE_EN)}.“ Mit diesen Worten von $n endet die Antwort. " + (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; der Satz steht in Anführungszeichen. Eine der drei Möglichkeiten für den Spieler nimmt die Herausforderung an. " else "") }
    /** The one sentence the game hangs on is never missing. */
    fun shown(text: String, n: String = "") = if (text.isBlank() || dared(text)) text else text.trimEnd() + "\n\n" + (if (n.isEmpty()) tr("$DARE_DE.", "$DARE_EN.") else tr("„$DARE_DE“, raunt $n.", "“$DARE_EN,” $n murmurs."))
    /** The answers to it. */
    fun replies(n: String) = listOf(tr("Angenommen", "You're on") to accept(), tr("Lieber gleich küssen", "I'd rather kiss right now") to tr("*Ich küsse dich einfach.* Ich verliere gern.", "*I simply kiss you.* I like losing."))
    fun moves(s: State): List<Move> = Move.entries.filter { it !in s.done }.ifEmpty { Move.entries.toList() }
    /** What stands above the buttons. */
    fun says(s: State, n: String) = when { s.end == End.THEY -> tr("😏 $n hat zuerst geküsst. Was verlangst du?", "😏 $n kissed first. What do you ask for?"); s.end == End.PLAYER -> tr("😏 Verloren. $n hat einen Wunsch frei.", "😏 You lost. $n has a wish.")
        s.done.isEmpty() -> tr("😏 Wer zuerst küsst, verliert. Bring $n aus der Fassung.", "😏 Whoever kisses first loses. Make $n lose their composure."); s.left * 3 > s.of * 2 -> tr("😏 $n gibt sich unbeeindruckt.", "😏 $n acts unimpressed.")
        s.left * 3 > s.of -> tr("😏 $n wird unruhig.", "😏 $n is getting restless."); else -> tr("😏 $n hält es kaum noch aus.", "😏 $n can barely hold out.") }
    /** What the winner may ask for. */
    fun prizes() = listOf(tr("Ein Geheimnis", "A secret") to tr("Gewonnen. Dafür verrätst du mir etwas, das sonst niemand über dich weiß.", "I win. For that you tell me something nobody else knows about you."), tr("Noch einen", "Another one") to tr("Gewonnen. Und jetzt noch einen, aber doppelt so lang.", "I win. And now another one, but twice as long."),
        tr("Ein Geständnis", "A confession") to tr("Gewonnen. Sag mir, wann du mich zum ersten Mal küssen wolltest.", "I win. Tell me when you first wanted to kiss me."), tr("Revanche", "Rematch") to start())

    /** The loser pays at once: without this they talked around it for a whole answer (measured 2026-12-31). */
    private fun pays(turns: List<ChatMessage>, p: Profile, c: Character, n: String, book: Boolean): String { val l = turns.last().text; val before = turns.dropLast(1).let { t -> t.take(t.indexOfLast { it.role == "user" } + 1) }; val i = prizes().take(3).indexOfFirst { it.second in l }
        if (i < 0 || state(before, c, p.filters.safeword, if (book) n else "") == null) return ""
        return " | $n BEZAHLT: $n hat das Spiel verloren und zahlt jetzt sofort. Die Antwort BEGINNT damit, dass " + (when (i) { 0 -> "$n sich kurz umsieht, sich ans Ohr des Spielers beugt und es verrät: EINE kleine, ganz bestimmte, etwas peinliche Sache aus dem eigenen Leben, in zwei vollständigen Sätzen ausgesprochen. Danach wird $n verlegen und droht dem Spieler im Scherz, falls er es weitererzählt"
            1 -> "$n den Spieler noch einmal küsst, doppelt so lang wie eben. Beschrieben wird, was sich dabei nach und nach verändert: der Atem, die Hände, der Stand. Erst danach fällt ein Satz"
            else -> "$n einen ganz bestimmten Augenblick nennt, in dem $n den Spieler zum ersten Mal küssen wollte, und was $n stattdessen getan hat. Es ist ein kleiner, alltäglicher Augenblick zwischen euch, und $n lacht über sich selbst" }) + ". " + (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. " else "") }
    /** For the next answer; empty unless the player's newest line is part of it. */
    fun note(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { if (!may(p, c) || turns.lastOrNull()?.role != "user") return ""; val n = c.name.callName(); val s = state(turns, c, p.filters.safeword, if (book) n else "") ?: return pays(turns, p, c, n, book)
        val no = " Beide sind sich ganz nah, und zwischen den Mündern bleibt ein Spalt: Den Kuss gibt es erst, wenn einer aufgibt, und $n gibt jetzt noch nicht auf. "
        return " | WER ZUERST KÜSST, VERLIERT: " + when { s.end == End.THEY -> "Der Spieler ${s.last!!.what}, und DAS WAR ZU VIEL: $n HAT VERLOREN. Die Antwort BEGINNT damit, dass $n mitten im Wort aufgibt und den Spieler küsst, auf den Mund und nicht vorsichtig. Danach merkt $n, was das heißt, gibt die Niederlage auf die eigene Art zu und fragt, was der Spieler dafür verlangt. "
            s.end == End.PLAYER -> "Der Spieler hat zuerst geküsst und VERLOREN; $n HAT GEWONNEN. Die Antwort BEGINNT damit, dass $n den Kuss erwidert und dabei lacht. Danach kostet $n den Sieg aus und verlangt den Gewinn: einen ganz bestimmten kleinen Wunsch, den der Spieler gleich hier mit Worten oder einer Geste erfüllen kann, und den er auch ablehnen darf. "
            s.done.isEmpty() && s.fresh -> (if (listOf(YES_DE, YES_EN).any { it in turns.last().text || book && Spot.tale(it, n) in turns.last().text }) "Der Spieler nimmt die Herausforderung von $n an. Die Antwort" else "Der Spieler schlägt das Spiel gerade vor. Die Antwort") + " BEGINNT damit, dass $n sich darauf einlässt und dabei ein kleines Stück näher rückt. " + (if (c.holds.isEmpty()) "$n behauptet, das noch nie verloren zu haben." else if ('+' in c.holds.last()) "Dieses Spiel habt ihr schon einmal gespielt: Letztes Mal hat $n es nicht ausgehalten, zuerst geküsst und damit VERLOREN. $n gibt das sofort zu und sagt als Erstes: „${tr("Letztes Mal habe ich dich zuerst geküsst.", "Last time I kissed you first.")}“ Dann verlangt $n Revanche." else "Dieses Spiel habt ihr schon einmal gespielt: Letztes Mal hat der SPIELER es nicht ausgehalten, zuerst geküsst und damit verloren. Der erste Satz, den $n sagt, erinnert ihn genüsslich daran.") + no
            s.last == null -> "Das Spiel läuft, und $n geht auf die Worte des Spielers ein, ohne den Abstand zu vergrößern.$no"
            else -> "Der Spieler ${s.last.what}. Die Antwort BEGINNT mit dem Gegenzug: ${s.last.back}. " + (if (s.last == weak(c)) "Das war die Schwachstelle von $n, und man merkt es an der Stimme. " else "") + (when { s.left * 3 > s.of * 2 -> "Noch klingt $n überlegen und sagt etwas Spöttisches. "; s.left * 3 > s.of -> "$n verspricht sich einmal und schiebt es auf etwas Lächerliches. "; else -> "$n hält es kaum noch aus, spricht nur noch in halben Sätzen und bittet den Spieler beinahe, endlich aufzugeben. " }) + no } .replace("{N}", n) + (if (book) " Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. Niemand platzt herein. " else "") }
}
