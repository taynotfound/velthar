package app.velthar.game

import app.velthar.data.*

/**
 * Notes of hand: whoever loses to the player writes down what they owe, and the player keeps the note until an evening it suits them.
 * It goes the other way, too: a player who loses can write one, and one evening it is laid in front of them. What is owed is a favour between two people who are close;
 * a note never outranks a "no", and "not tonight" costs nothing.
 */
object Owe {
    /** [does]: what they do the moment the note is called in. */
    class Favour(private val de: String, private val en: String, val does: String, val saysDe: String, val saysEn: String) { val name get() = tr(de, en); internal fun named(t: String) = t.endsWith(": $de.") || t.endsWith(": $en.") || t.endsWith(": $de.“") || t.endsWith(": $en.”") }
    /** What the player owes. [keeps]: how the player keeps their word; [does]: what the other one makes of it. */
    class Debt(private val de: String, private val en: String, val keepsDe: String, val keepsEn: String, val does: String, val saysDe: String, val saysEn: String) { val name get() = tr(de, en); val keeps get() = tr(keepsDe, keepsEn); internal val both get() = listOf(de, en) }
    /** Saved by number: only ever add at the end. */
    val DEBTS = listOf(
        Debt("Ein Kuss, wann du willst", "A kiss whenever you like", "Ich lege dir beide Hände ans Gesicht und küsse dich, ohne Eile", "I put both hands on your face and kiss you, taking my time", "{N} hält ganz still, bis der Kuss zu Ende ist, und lässt dann die Augen noch einen Atemzug lang zu", "Den hätte ich mir für schlechte Tage aufheben sollen.", "I should have saved that one for a bad day."),
        Debt("Zehn Minuten Rücken kraulen", "Ten minutes of scratching your back", "Ich setze mich hinter dich und fahre dir langsam mit den Fingernägeln über den Rücken", "I sit down behind you and run my fingernails slowly over your back", "{N} macht einen Laut, der {N} sofort peinlich ist, und wird dann von den Schultern abwärts ganz weich", "Weiter links. Nein. Da. Genau da.", "Further left. No. There. Right there."),
        Debt("Eine ehrliche Antwort", "One honest answer", "Ich setze mich dir gegenüber und hebe die Hand zum Schwur", "I sit down facing you and raise my hand to swear", "{N} hat sich die Frage offenbar längst zurechtgelegt, rückt nah heran und lässt den Blick nicht los", "Was hast du gedacht, als du mich zum ersten Mal gesehen hast?", "What did you think the first time you saw me?"),
        Debt("Eine Stunde bestimmst du", "For an hour, you decide", "Ich verbeuge mich und warte auf deinen ersten Befehl", "I take a bow and wait for your first order", "{N} geht einmal langsam um den Spieler herum, überlegt genüsslich und bleibt dicht hinter ihm stehen", "Erstens: Schuhe aus. Zweitens: komm her.", "First: shoes off. Second: come here."),
        Debt("Drei Komplimente, laut", "Three compliments, out loud", "Ich nehme deine Hände und zähle an deinen Fingern ab: dein Lachen, deine Augen, deinen Dickschädel", "I take your hands and count on your fingers: your laugh, your eyes, your stubborn head", "{N} hält die ersten zwei noch mit erhobenem Kinn aus, und beim dritten sieht {N} weg und wird rot", "Noch mal. Das dritte habe ich nicht verstanden.", "Again. I didn't catch the third one."),
        Debt("Eine Geschichte, dein Kopf auf meinem Schoß", "A story, your head in my lap", "Ich ziehe deinen Kopf auf meinen Schoß, streiche dir durchs Haar und fange leise an zu erzählen", "I pull your head into my lap, stroke your hair and quietly begin to tell a story", "{N} rutscht herum, bis es bequem ist, schließt die Augen und unterbricht nach dem ersten Satz", "Und kommt darin jemand vor, der so gut aussieht wie ich?", "And is there anybody in it as good-looking as me?"),
        Debt("Ein heißes Bad, von mir gemacht", "A hot bath, made by me", "Ich mache Wasser heiß, prüfe es mit dem Ellenbogen und halte dir das Handtuch hin", "I heat the water, test it with my elbow and hold out the towel to you", "{N} streckt erst einen Fuß hinein, zieht scharf die Luft ein und sinkt dann mit einem langen Seufzen bis zum Kinn ins Wasser", "Bleibst du? Jemand muss mir den Rücken waschen.", "Are you staying? Somebody has to wash my back."),
        Debt("Ich trage dich ins Bett", "I carry you to bed", "Ich hebe dich hoch und trage dich los, auch wenn ich dabei schwanke", "I pick you up and carry you off, swaying a little", "{N} schlingt beide Arme um den Hals des Spielers, lacht ihm ins Ohr und macht sich mit Absicht schwer", "Wehe, du lässt mich fallen. Dann schuldest du mir zwei.", "Don't you dare drop me. Then you'd owe me two."))
    /** Saved by number: only ever add at the end. */
    val FAVOURS = listOf(
        Favour("Ein Kuss, wann ich will", "A kiss whenever I like", "{N} lässt alles liegen, kommt her und küsst den Spieler so lange, bis der Zettel vergessen zu Boden fällt", "Damit sind wir quitt. Leider.", "That makes us even. Sadly."),
        Favour("Zehn Minuten Rücken kraulen", "Ten minutes of scratching my back", "{N} setzt sich hinter den Spieler, schiebt beide Hände unter den Stoff und fährt mit den Fingernägeln ganz langsam den Rücken hinauf und wieder hinunter", "Sag, wenn es zu viel wird. Ich höre nur ungern auf.", "Say if it gets too much. I don't like stopping."),
        Favour("Eine ehrliche Antwort", "One honest answer", "{N} setzt sich dem Spieler gegenüber, so nah, dass sich die Knie berühren, und hebt die rechte Hand wie zum Schwur", "Frag. Ich lüge nicht.", "Ask. I won't lie."),
        Favour("Eine Stunde bestimme ich", "For an hour, I decide", "{N} verbeugt sich übertrieben tief, kommt dabei dem Gesicht des Spielers sehr nah und bleibt genau dort", "Eine Stunde, dein Wort gilt. Was soll ich als Erstes tun?", "One hour, your word is law. What do I do first?"),
        Favour("Drei Komplimente, laut", "Three compliments, out loud", "{N} nennt drei Dinge, die {N} am Spieler schön findet, jedes in einem eigenen Satz, und beim dritten wird die Stimme leise", "Das dritte hätte ich dir auch so gesagt.", "I'd have told you the third one anyway."),
        Favour("Eine Geschichte, mein Kopf auf deinem Schoß", "A story, my head in your lap", "{N} zieht den Kopf des Spielers auf den eigenen Schoß, krault ihm das Haar und fängt an zu erzählen", "Es war einmal jemand, der einfach nicht verlieren konnte.", "Once upon a time there was somebody who simply could not lose."),
        Favour("Ein heißes Bad, von dir gemacht", "A hot bath, made by you", "{N} macht Wasser heiß, prüft es mit dem Ellenbogen, zieht dem Spieler die Schuhe aus und krempelt sich die Ärmel hoch", "Rein mit dir. Den Rücken übernehme ich.", "In you go. I'll do your back."),
        Favour("Du trägst mich ins Bett", "You carry me to bed", "{N} hebt den Spieler mit einem lauten Ächzen hoch, trägt ihn quer durch den Raum und beschwert sich bei jedem Schritt, ohne den Griff zu lockern", "Nächstes Mal gewinne ich. Allein schon wegen meines Rückens.", "Next time I win. If only for the sake of my back."))
    private const val GIVE_DE = "Dafür schreibst du mir einen Schuldschein"; private const val GIVE_EN = "For that you write me a note of hand"
    private const val CALL_DE = "Heute löse ich ihn ein"; private const val CALL_EN = "Tonight I'm calling it in"
    fun ask(i: Int) = tr("$GIVE_DE: ${FAVOURS[i].name}.", "$GIVE_EN: ${FAVOURS[i].name}.")
    fun call(i: Int) = tr("*Ich lege deinen Schuldschein vor dich hin.* $CALL_DE: ${FAVOURS[i].name}.", "*I put your note of hand down in front of you.* $CALL_EN: ${FAVOURS[i].name}.")
    private const val WRITES_DE = "Das schulde ich dir"; private const val WRITES_EN = "This is what I owe you"
    private const val WORD_DE = "Ich halte mein Wort"; private const val WORD_EN = "I keep my word"
    private const val LATER_DE = "Heute nicht. Behalt den Zettel noch"; private const val LATER_EN = "Not tonight. Hang on to that note"
    // The words of the other one; the phone looks for them, and adds them when they are missing.
    private const val THEIRS_DE = "Das hast du mir geschrieben"; private const val THEIRS_EN = "You wrote me this"
    fun write(i: Int) = tr("*Ich kritzle etwas auf einen Zettel und stecke ihn dir zu.* $WRITES_DE: ${DEBTS[i].name}.", "*I scribble something on a scrap of paper and slip it to you.* $WRITES_EN: ${DEBTS[i].name}.")
    fun keep(i: Int) = tr("*${DEBTS[i].keeps}.* $WORD_DE: ${DEBTS[i].name}.", "*${DEBTS[i].keeps}.* $WORD_EN: ${DEBTS[i].name}.")
    fun later() = tr("*Ich schiebe dir den Zettel zurück und küsse dich auf die Wange.* $LATER_DE.", "*I push the note back to you and kiss your cheek.* $LATER_EN.")
    private fun debt(t: String) = DEBTS.indexOfFirst { d -> d.both.any { ": $it" in t } }
    private fun written(t: String) = if (WRITES_DE in t || WRITES_EN in t) debt(t) else -1
    private fun kept(t: String) = if (WORD_DE in t || WORD_EN in t) debt(t) else -1
    private fun put(t: String) = LATER_DE in t || LATER_EN in t
    private fun which(t: String) = FAVOURS.indexOfFirst { it.named(t.trim()) }
    private fun asked(t: String) = if (GIVE_DE in t || GIVE_EN in t) which(t) else -1
    private fun called(t: String) = if (CALL_DE in t || CALL_EN in t) which(t) else -1
    /** Which favour is called in, or which debt is paid; -1 for neither. */
    internal fun calls(t: String) = called(t)
    internal fun keeps(t: String) = kept(t)
    fun part(t: String) = asked(t) >= 0 || called(t) >= 0 || written(t) >= 0 || kept(t) >= 0 || put(t)

    /** [at]: when it was written; [done]: when it was called in, 0 while it is still good; [mine]: the player owes it; [rest]: not to be asked for before then. */
    class Note(val at: Long, val i: Int, val done: Long, val mine: Boolean = false, val rest: Long = 0) { val what get() = if (mine) DEBTS[i].name else FAVOURS[i].name; internal val line get() = "$at\t" + (if (mine) "<" else "") + i + (if (rest > 0) "\t$done\t$rest" else if (done > 0) "\t$done" else "") }
    fun all(c: Character) = c.owed.mapNotNull { x -> val l = x.split('\t'); val mine = l.getOrNull(1)?.startsWith("<") == true; val i = l.getOrNull(1)?.removePrefix("<")?.toIntOrNull()?.takeIf { it in (if (mine) DEBTS.indices else FAVOURS.indices) }; val at = l[0].toLongOrNull()
        if (i == null || at == null) null else Note(at, i, l.getOrNull(2)?.toLongOrNull() ?: 0, mine, l.getOrNull(3)?.toLongOrNull() ?: 0) }
    /** What the other one still owes the player, and what the player still owes. */
    fun open(c: Character) = all(c).filter { it.done == 0L && !it.mine }
    fun debts(c: Character) = all(c).filter { it.done == 0L && it.mine }
    /** What to ask for now: nothing that is already owed. */
    fun offers(c: Character, n: Int = 3): List<Int> { val has = open(c).map { it.i }; return FAVOURS.indices.filter { it !in has }.shuffled(kotlin.random.Random((c.id + "·owe").hashCode() * 31L + c.holds.size + c.owed.size)).take(n) }
    /** What a player who lost can promise. */
    fun promises(c: Character, n: Int = 3): List<Pair<String, String>> { val has = debts(c).map { it.i }; return DEBTS.indices.filter { it !in has }.shuffled(kotlin.random.Random((c.id + "·debt").hashCode() * 31L + c.holds.size + c.owed.size)).take(n).map { "📜 " + DEBTS[it].name to write(it) } }
    fun chips(c: Character, n: Int = 3) = offers(c, n).map { "📜 " + FAVOURS[it].name to ask(it) }

    /** After an answer: written, called in or put off, once each, however often the answer is fetched anew. */
    fun kept(c: Character, p: Profile, turns: List<ChatMessage>): List<String> { if (!Spot.may(p, c)) return c.owed; val m = turns.lastOrNull { it.role == "user" } ?: return c.owed; val l = all(c); fun save(x: List<Note>) = x.map { it.line }.takeLast(40)
        val gives = asked(m.text); val writes = written(m.text); if (gives >= 0 || writes >= 0) return save(l.filterNot { it.at == m.time } + Note(m.time, maxOf(gives, writes), 0, gives < 0))
        if (put(m.text)) { val n = due(c, turns.dropLast(1)) ?: return c.owed; return save(l.map { if (it.mine && it.at == n.at) Note(it.at, it.i, 0, true, m.time + REST) else it }) }
        val mine = kept(m.text); val i = maxOf(mine, called(m.text)); if (i < 0 || l.any { it.i == i && it.mine == (mine >= 0) && it.done == m.time }) return c.owed
        val n = l.firstOrNull { it.i == i && it.mine == (mine >= 0) && it.done == 0L } ?: return c.owed; return save(l.map { if (it === n) Note(n.at, n.i, m.time, n.mine) else it }) }

    private const val HOUR = 3_600_000L; private const val REST = 60 * HOUR
    /** The note they put in front of the player in the newest answer, while it is still unpaid. */
    fun due(c: Character, turns: List<ChatMessage>): Note? { val t = turns.lastOrNull { it.role == "assistant" }?.text ?: return null; return if (collected(t)) debt(t).let { i -> debts(c).firstOrNull { it.i == i } } else null }
    fun collected(t: String) = t.contains(THEIRS_DE, true) || t.contains(THEIRS_EN, true)
    /** On a later evening they ask for what they were promised: the oldest note first, and never on the evening it was written or soon after a "not tonight". */
    fun collects(turns: List<ChatMessage>, p: Profile, c: Character, now: Long, n: String = ""): Note? = debts(c).filter { now - it.at > 14 * HOUR && now > it.rest }.minByOrNull { it.at }?.takeIf { Candor.free(turns, p, c, n) && turns.none { it.role == "assistant" && collected(it.text) && now - it.time < 14 * HOUR } }
    private fun theirs(o: Note) = "${tr(THEIRS_DE, THEIRS_EN)}: ${o.what}. ${tr("Heute hätte ich es gern", "I'd like it tonight")}"
    fun collectNote(c: Character, o: Note, book: Boolean = false) = c.name.callName().let { n -> " | $n LÖST EINEN SCHULDSCHEIN EIN: Der Spieler hat $n früher einen Zettel geschrieben. Die Antwort BEGINNT damit, dass $n den Kuss unterbricht, einen oft gefalteten Zettel hervorholt, ihn glattstreicht und so hält, dass der Spieler die eigene Handschrift erkennt. Dann sagt $n mit einem sehr zufriedenen Lächeln, wörtlich: „${theirs(o)}.“ Mit diesen Worten von $n endet die Antwort; ob es dazu kommt, entscheidet der Spieler. " + (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; der Satz steht in Anführungszeichen. Eine der drei Möglichkeiten für den Spieler hält Wort, eine andere verschiebt es. " else "") }
    fun collect(text: String, o: Note, n: String = "") = if (text.isBlank() || collected(text) && debt(text) == o.i) text else text.trimEnd() + "\n\n" + (if (n.isEmpty()) theirs(o) + "." else tr("„${theirs(o)}“, sagt $n.", "“${theirs(o)},” says $n."))
    fun replies(o: Note) = listOf(tr("Wort halten", "Keep my word") to keep(o.i), tr("Heute nicht", "Not tonight") to later())

    private val SIGNS_DE = listOf("Lies es dir gut durch. Ich habe schön geschrieben.", "Verlier ihn nicht. Oder doch, verlier ihn.", "Und wehe, du zeigst das jemandem."); private val SIGNS_EN = listOf("Read it carefully. I used my good handwriting.", "Don't lose it. Or do, please lose it.", "And don't you dare show that to anyone.")
    private val PUTS_DE = listOf("Den hebe ich mir auf. Für den Tag, an dem du ihn vergessen hast.", "Das ist deine Handschrift. Da kommst du nicht mehr raus.", "Ich habe schon Schlimmeres gewonnen."); private val PUTS_EN = listOf("I'm keeping this. For the day you've forgotten it.", "That's your handwriting. No getting out of it now.", "I've won worse.")
    fun note(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { val m = turns.lastOrNull()?.takeIf { it.role == "user" } ?: return ""; if (!Spot.may(p, c)) return ""; val n = c.name.callName(); val gives = asked(m.text); val calls = called(m.text); val writes = written(m.text); val keeps = kept(m.text)
        if (writes >= 0 || keeps >= 0 || put(m.text)) return " | EIN SCHULDSCHEIN: " + (if (writes >= 0) "Der SPIELER hat verloren und $n einen Zettel zugesteckt, auf dem steht, was der SPIELER $n schuldet: »${DEBTS[writes].name}« (»ich« meint dabei den Spieler, »du« meint $n). Die Antwort BEGINNT damit, dass $n den Zettel auffaltet, halblaut vorliest und immer breiter lächelt. Dann steckt $n ihn an eine Stelle, an die der Spieler nicht so leicht herankommt, klopft darauf und sagt: „${tr(PUTS_DE[pick(c, m)], PUTS_EN[pick(c, m)])}“ Eingelöst wird er erst an einem anderen Tag. "
            else if (keeps >= 0) "Der SPIELER hält Wort und löst ein, was er $n geschrieben hat: »${DEBTS[keeps].name}«. Der Spieler tut es gerade, $n genießt es. Die Antwort BEGINNT mit $n: ${DEBTS[keeps].does.replace("{N}", n)}. Dazu sagt $n: „${tr(DEBTS[keeps].saysDe, DEBTS[keeps].saysEn)}“ Erst danach zerreißt $n den Zettel, beinahe ungern. "
            else "Der Spieler möchte den Zettel heute nicht einlösen, und das ist völlig in Ordnung. Die Antwort BEGINNT damit, dass $n lacht, den Zettel wieder faltet und einsteckt und sagt: „${tr("Der wird ja nicht schlecht.", "It won't go off.")}“ Dann legt $n den Arm um den Spieler, und der Abend geht genauso warm weiter wie vorher. ") + (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. Niemand platzt herein. " else "")
        if (gives < 0 && calls < 0) return ""
        return " | EIN SCHULDSCHEIN: " + (if (gives >= 0) "Der Spieler hat gewonnen und will von $n einen Zettel, auf dem steht, was $n ihm schuldet. Die Antwort BEGINNT damit, dass $n seufzt, ein Stück Papier und etwas zum Schreiben zusammensucht und beim Schreiben laut mitspricht: „${tr("Gut für", "Good for")}: ${FAVOURS[gives].name}. ${tr("Gilt, wann du willst.", "Valid whenever you like.")}“ Dann unterschreibt $n, faltet den Zettel, schiebt ihn dem Spieler langsam unter den Kragen und sagt: „${tr(SIGNS_DE[pick(c, m)], SIGNS_EN[pick(c, m)])}“ Eingelöst wird er erst an einem anderen Tag. "
            else "Der Spieler legt $n einen Schuldschein hin, den $n früher selbst geschrieben hat, und löst ihn JETZT ein: »${FAVOURS[calls].name}« (»ich« und »mein« meint dabei den Spieler). Die Antwort BEGINNT damit, dass $n die eigene Unterschrift erkennt, lacht und den Zettel mitten durchreißt. Dann hält $n Wort: ${FAVOURS[calls].does.replace("{N}", n)}. Dazu sagt $n: „${tr(FAVOURS[calls].saysDe, FAVOURS[calls].saysEn)}“ ") +
            (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. Niemand platzt herein. " else "") }
    private fun pick(c: Character, m: ChatMessage) = Math.floorMod((c.id + "·sign").hashCode() + (m.time / 1000).toInt() * 7, SIGNS_DE.size)
}
