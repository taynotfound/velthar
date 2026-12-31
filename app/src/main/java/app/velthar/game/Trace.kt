package app.velthar.game

import app.velthar.data.*

/**
 * A word on the back: one draws it with a finger, letter by letter, the other one guesses. The phone picks the word and draws the letters on the
 * screen; the model is never told it before it was guessed, so that it cannot give it away. Afterwards the player writes, and now and then it is misread.
 */
object Trace {
    /** [means]: what the word asks for, once it is out. [misread]: what they feel instead. */
    private class Word(val text: String, val misread: String)
    private val DE = listOf(Word("Mehr", "Meer"), Word("Bleib", "Blei"), Word("Komm", "Kamm"), Word("Näher", "Nähen"), Word("Warte", "Warze"), Word("Heute", "Heu"), Word("Nacht", "Nicht"), Word("Langsam", "Lachs"), Word("Kuss", "Nuss"), Word("Meins", "Mais"))
    private val EN = listOf(Word("More", "Moor"), Word("Stay", "Stew"), Word("Closer", "Clover"), Word("Wait", "Wart"), Word("Tonight", "Toast"), Word("Yours", "Yeast"), Word("Slowly", "Snail"), Word("Kiss", "Kilt"), Word("Mine", "Mice"), Word("Hold", "Mould"))
    private val ALL = DE + EN
    private const val TURN_DE = "*Ich drehe dir den Rücken zu und schließe die Augen.* Schreib mir ein Wort. Ich rate."; private const val TURN_EN = "*I turn my back to you and close my eyes.* Write me a word. I'll guess."
    private const val FELT_DE = "Ich spüre dem letzten Strich nach."; private const val FELT_EN = "I feel for the last stroke."
    private const val WRITE_DE = "mit dem Finger ein Wort auf den Rücken:"; private const val WRITE_EN = "a word on your back with my finger:"
    private const val AGAIN_DE = "schreibe es noch einmal, ganz langsam:"; private const val AGAIN_EN = "write it once more, very slowly:"
    fun start() = tr(TURN_DE, TURN_EN)
    fun guess(w: String) = tr("*$FELT_DE* $w?", "*$FELT_EN* $w?")
    fun write(w: String) = tr("*Ich drehe dich um und schreibe dir $WRITE_DE* $w.", "*I turn you round and write $WRITE_EN* $w.")
    fun again(w: String) = tr("*Ich wische alles weg und $AGAIN_DE* $w.", "*I wipe it all away and $AGAIN_EN* $w.")
    private fun after(vararg m: String) = Regex("(?:" + m.joinToString("|") { Regex.escape(it) } + ")\\*?\\s*[„“\"]?(\\p{L}+)")
    private val GUESS = after(FELT_DE, FELT_EN); private val WRITE = Regex("(?:mit dem Finger ein Wort auf den Rücken|a word on \\S+ back with my finger):\\*?\\s*[„“\"]?(\\p{L}+)"); private val AGAIN = after(AGAIN_DE, AGAIN_EN)
    /** Typed instead of tapped: "Is it Stay?", or just the word. "Wait, that tickles" is no guess. */
    private fun typed(t: String): String? { val l = Regex("\\p{L}+").findAll(t.replace(Regex("\\*[^*]*\\*"), " ")).map { it.value }.toList(); return if ('?' !in t && l.size != 1) null else ALL.firstOrNull { w -> l.any { it.equals(w.text, true) } }?.text }
    private fun turned(t: String) = "den Rücken zu und schließe die Augen" in t || "and close my eyes" in t && "I turn my back to" in t
    /** Any line of this game: while it goes on, the two of them are close. */
    fun part(t: String) = turned(t) || GUESS.containsMatchIn(t) || WRITE.containsMatchIn(t) || AGAIN.containsMatchIn(t)
    private fun pick(l: Int, vararg k: Any) = Math.floorMod((k.joinToString("·") + "·trace").hashCode(), l)

    /** FEEL: the player guesses; SOLVED: right; TOLD: wrong twice, it was whispered. READ: they read the player's word; MISREAD: something else. */
    enum class At { FEEL, SOLVED, TOLD, READ, MISREAD }
    /** [said]: what the player guessed wrongly, or what they read by mistake. [fresh]: the newest line of the player is part of it. */
    class State(val at: At, val word: String, val wrong: List<String>, val said: String, val fresh: Boolean, val key: Int)
    /** Null while nobody plays. [all] may end with either side. */
    fun state(all: List<ChatMessage>, c: Character, safeword: String = ""): State? { val turns = Embers.sitting(all).filter { it.role == "user" }; var s: State? = null; var idle = 0; var rounds = 0
        for (m in turns) { val t = m.text; if (app.velthar.ai.Prompts.signal(t, safeword) > 1 || Hold.part(t) || Candor.part(t) || Blind.part(t) || Tumble.part(t) || Waltz.part(t) || Reign.part(t)) { s = null; continue }; val o = s
            val g = GUESS.find(t)?.groupValues?.get(1) ?: if (o?.at == At.FEEL) typed(t) else null; val w = (WRITE.find(t) ?: AGAIN.find(t))?.groupValues?.get(1)
            when { turned(t) -> { val l = if ("Rücken" in t) DE else EN; s = State(At.FEEL, l[(pick(l.size, c.id, turns.first().time) + rounds++) % l.size].text, emptyList(), "", true, rounds); idle = 0 }
                g != null && o != null && o.at == At.FEEL -> { idle = 0; s = if (g.equals(o.word, true)) State(At.SOLVED, o.word, o.wrong, "", true, o.key) else if (o.wrong.isEmpty()) State(At.FEEL, o.word, listOf(g), g, true, o.key) else State(At.TOLD, o.word, o.wrong + g, g, true, o.key) }
                w != null -> { idle = 0; val x = ALL.firstOrNull { it.text.equals(w, true) }; s = if (x == null || AGAIN.containsMatchIn(t) || pick(2, c.id, x.text, turns.first().time) == 0) State(At.READ, x?.text ?: w, emptyList(), "", true, rounds) else State(At.MISREAD, x.text, emptyList(), x.misread, true, rounds) }
                o != null -> { idle++; s = if (idle > 2 || o.at != At.FEEL) null else State(o.at, o.word, o.wrong, "", false, o.key) } } }
        return s }
    /** Four words to choose from, without the ones already tried. */
    fun choices(s: State, c: Character): List<String> { val l = (if (DE.any { it.text == s.word }) DE else EN).map { it.text }; val i = pick(l.size, c.id, s.word); return ((l.drop(i) + l.take(i)).filter { it != s.word }.take(3) + s.word).sorted() - s.wrong.toSet() }
    /** After an answer: every word that came out right is remembered, each one once, the latest last. [turns] end with that answer. */
    fun kept(c: Character, p: Profile, turns: List<ChatMessage>): List<String> { if (!Spot.may(p, c)) return c.traced; val s = state(turns, c, p.filters.safeword)?.takeIf { it.fresh } ?: return c.traced
        val k = when (s.at) { At.SOLVED, At.TOLD -> ">" + s.word; At.READ -> "<" + s.word; else -> return c.traced }; return (c.traced - k + k).takeLast(24) }
    fun theirs(c: Character) = c.traced.filter { it.startsWith(">") }.map { it.drop(1) }
    fun players(c: Character) = c.traced.filter { it.startsWith("<") }.map { it.drop(1) }
    fun words() = (if (Lang.en) EN else DE).map { it.text }
    private val PLACE = listOf("zwischen den Schulterblättern", "knapp unter dem Nacken", "quer über die Schultern", "das Rückgrat entlang nach unten", "auf der Höhe der Rippen")
    private val WAY = listOf("Mittendrin pustet {N} einen Buchstaben wieder weg, weil er schief geraten ist, und setzt ihn neu.", "{N} lacht leise, weil der Spieler zuckt, und muss einen Strich zweimal ziehen.", "Den allerletzten Strich zieht {N} nicht mit dem Finger, sondern mit der Nasenspitze.", "Ans Ende setzt {N} einen Punkt, und der Punkt ist ein Kuss.", "{N} schreibt so langsam, dass zwischen zwei Buchstaben jedes Mal ein ganzer Atemzug passt.")

    fun note(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { if (!Spot.may(p, c) || turns.lastOrNull()?.role != "user") return ""; val n = c.name.callName(); val s = state(turns, c, p.filters.safeword)?.takeIf { it.fresh } ?: return ""
        val hush = " Welches Wort es ist, spürt nur der Spieler; $n sagt dazu bloß, dass er stillhalten soll, und wartet dann auf seine Antwort. "
        return " | EIN WORT AUF DEM RÜCKEN: " + when (s.at) {
            At.FEEL -> if (s.said.isEmpty()) "Der Spieler hat $n den Rücken zugedreht und die Augen geschlossen. Die Antwort BEGINNT damit, dass $n eine Fingerspitze ansetzt, ${PLACE[pick(PLACE.size, c.id, s.word)]}, und langsam einen Buchstaben nach dem anderen zieht. ${WAY[pick(WAY.size, c.id, s.word, s.key)]}$hush"
                else "Der Spieler rät »${s.said}«, und das ist FALSCH. Die Antwort BEGINNT damit, dass $n über »${s.said}« lacht und dem Spieler mit der flachen Hand über den Rücken wischt wie über eine Tafel. Dann schreibt $n dasselbe Wort noch einmal, größer und langsamer. Als Hilfe verrät $n nur den Anfang: »${s.word.first()}«.$hush"
            At.SOLVED -> "Der Spieler rät »${s.word}«, und das ist RICHTIG: Genau das hat $n ihm auf den Rücken geschrieben. Die Antwort BEGINNT mit einem Kuss dorthin, wo eben der letzte Buchstabe stand. Danach sagt $n, warum es gerade dieses Wort war; das ist persönlich und ein bisschen mutig. "
            At.TOLD -> "Der Spieler rät »${s.said}«, wieder daneben. Die Antwort BEGINNT damit, dass $n aufgibt, sich von hinten über die Schulter des Spielers beugt und ihm das Wort ins Ohr flüstert: »${s.word}«. Danach sagt $n, warum es gerade dieses Wort war. "
            At.READ -> "Der Spieler hat $n mit dem Finger »${s.word}« auf den Rücken geschrieben. Die Antwort BEGINNT damit, was die Fingerspitze dort anrichtet: Gänsehaut, ein Zucken, ein Lachen. Dann sagt $n laut, was da steht: »${s.word}«. Erst danach dreht sich $n zum Spieler um und tut genau das, worum dieses Wort bittet. "
            At.MISREAD -> "Der Spieler hat $n ein Wort auf den Rücken geschrieben, und $n ist kitzlig und liest es FALSCH: $n versteht »${s.said}« und ist sich vollkommen sicher. Die Antwort BEGINNT mit einem Zucken unter der Fingerspitze. Dann sagt $n laut »${s.said}« und überlegt ernsthaft, was der Spieler wohl damit meint. Auf das richtige Wort kommt $n nicht. " } +
            (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. Niemand platzt herein. " else "") }

    // ---- What it feels like: the strokes of each letter, on a field ten wide and fourteen high. ----
    private fun arc(cx: Double, cy: Double, rx: Double, ry: Double, from: Int, to: Int) = (0..8).map { i -> Math.toRadians(from + (to - from) * i / 8.0).let { (cx + rx * Math.cos(it)).toFloat() to (cy + ry * Math.sin(it)).toFloat() } }
    private fun line(vararg p: Int) = p.toList().chunked(2).map { it[0].toFloat() to it[1].toFloat() }
    private val LETTERS: Map<Char, List<List<Pair<Float, Float>>>> = mapOf(
        'A' to listOf(line(0, 14, 5, 0, 10, 14), line(2, 9, 8, 9)), 'Ä' to listOf(line(0, 14, 5, 2, 10, 14), line(2, 10, 8, 10), line(3, 0, 3, 1), line(7, 0, 7, 1)),
        'B' to listOf(line(1, 0, 1, 14), line(1, 0, 5, 0) + arc(5.0, 3.5, 3.5, 3.5, -90, 90) + line(1, 7, 5, 7) + arc(5.0, 10.5, 4.5, 3.5, -90, 90) + line(1, 14)), 'C' to listOf(arc(5.5, 7.0, 5.0, 7.0, -50, -310)),
        'E' to listOf(line(9, 0, 1, 0, 1, 14, 9, 14), line(1, 7, 7, 7)), 'G' to listOf(arc(5.5, 7.0, 5.0, 7.0, -50, -350) + line(6, 8)), 'H' to listOf(line(1, 0, 1, 14), line(9, 0, 9, 14), line(1, 7, 9, 7)), 'I' to listOf(line(5, 0, 5, 14)),
        'D' to listOf(line(1, 0, 1, 14), line(1, 0) + arc(3.0, 7.0, 6.5, 7.0, -90, 90) + line(1, 14)), 'K' to listOf(line(1, 0, 1, 14), line(9, 0, 1, 7, 9, 14)), 'L' to listOf(line(1, 0, 1, 14, 9, 14)), 'M' to listOf(line(0, 14, 1, 0, 5, 9, 9, 0, 10, 14)),
        'N' to listOf(line(1, 14, 1, 0, 9, 14, 9, 0)), 'O' to listOf(arc(5.0, 7.0, 5.0, 7.0, -90, -450)), 'R' to listOf(line(1, 14, 1, 0, 5, 0) + arc(5.0, 3.5, 4.0, 3.5, -90, 90) + line(1, 7), line(4, 7, 9, 14)),
        'S' to listOf(arc(5.0, 3.5, 4.0, 3.5, -30, -270) + arc(5.0, 10.5, 4.0, 3.5, -90, 150)), 'T' to listOf(line(0, 0, 10, 0), line(5, 0, 5, 14)), 'U' to listOf(line(1, 0, 1, 9) + arc(5.0, 9.5, 4.0, 4.5, 180, 0) + line(9, 0)),
        'W' to listOf(line(0, 0, 2, 14, 5, 5, 8, 14, 10, 0)), 'Y' to listOf(line(0, 0, 5, 7, 10, 0), line(5, 7, 5, 14)))
    fun strokes(ch: Char): List<List<Pair<Float, Float>>> = LETTERS[ch.uppercaseChar()].orEmpty()
    /** Every letter there is a stroke for. */
    fun drawable(w: String) = w.all { strokes(it).isNotEmpty() }
}
