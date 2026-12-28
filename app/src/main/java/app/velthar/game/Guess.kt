package app.velthar.game

import app.velthar.data.GuessGame
import app.velthar.data.GuessTurn
import app.velthar.data.tr
import kotlin.random.Random

/**
 * Who is it? Ten faces lie on the table, they think of one of them, and you ask your way there in your own words.
 * Who it is, how many questions are left and whether you are right is decided here; the AI only answers from the secret one's sheet.
 */
object Guess {
    const val CARDS = 10; const val ASKS = 8; const val TRIES = 2; const val PER_MESSAGE = 2; const val COINS = 5; const val WINNER = 10; const val LONG = 160

    /** The board: people you know first, but never only them. */
    fun start(who: String, name: String, known: List<String>, others: List<String>, seed: Long): GuessGame { val r = Random(seed)
        val mine = known.filter { it != who }.distinct().shuffled(r).take(CARDS - 3); val board = (mine + others.filter { it != who && it !in mine }.distinct().shuffled(r)).take(CARDS).shuffled(r)
        return GuessGame(who = who, name = name, seed = seed, board = board, secret = board.random(r)) }
    fun left(g: GuessGame) = ASKS - g.asked.count { it.counts }
    /** Every second question is paid for with a message. */
    fun costs(g: GuessGame) = g.asked.count { it.counts } % PER_MESSAGE == 0
    fun flip(g: GuessGame, id: String) = if (g.over || id !in g.board || id in g.missed) g else g.copy(down = if (id in g.down) g.down - id else g.down + id)
    fun answered(g: GuessGame, t: GuessTurn) = if (g.over || left(g) <= 0) g else g.copy(asked = g.asked + t)
    /** You name somebody. Two tries, then they tell. */
    fun name(g: GuessGame, id: String): GuessGame = when { g.over || id !in g.board || id in g.missed -> g
        id == g.secret -> g.copy(over = true, won = true)
        else -> g.copy(missed = g.missed + id, down = (g.down + id).distinct(), over = g.missed.size + 1 >= TRIES) }

    private fun tag(raw: String, name: String) = Regex("<$name>(.*?)(</$name>|$)", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).find(raw)?.groupValues?.get(1)?.trim()?.trim('"', '„', '“', '”')?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotBlank() }
    /** What they answer. [names]: whoever lies on the table; if one of them slips out, the words are dropped and only the yes or no is left. */
    fun read(raw: String, q: String, names: List<String>): GuessTurn? {
        val a = tag(raw, "antwort")?.lowercase()?.trim('.', '!', ' ') ?: return null
        val said = Regex("<[^>]*>").replace(tag(raw, "sagt").orEmpty(), "").trim()
        // A name you brought up yourself may be repeated.
        val slip = names.any { n -> n.isNotBlank() && !q.contains(n, true) && Regex("(?i)(?<!\\p{L})${Regex.escape(n)}s?(?!\\p{L})").containsMatchIn(said) }
        val kind = when { a.startsWith("ja") || a.startsWith("yes") -> GuessTurn.YES; a.startsWith("nein") || a.startsWith("no") && !a.startsWith("not") -> GuessTurn.NO; a.startsWith("teils") || a.startsWith("part") -> GuessTurn.PARTLY; a.startsWith("keine") -> GuessTurn.NONE; else -> GuessTurn.UNSURE }
        return GuessTurn(q, kind, if (slip) "" else said) }
    fun word(a: String) = when (a) { GuessTurn.YES -> tr("Ja", "Yes"); GuessTurn.NO -> tr("Nein", "No"); GuessTurn.PARTLY -> tr("Teils", "Partly"); GuessTurn.NONE -> "…"; else -> tr("Weiß nicht", "Not sure") }

    /** The sheet without the name: what the AI doesn't know it can't let slip. */
    fun nameless(sheet: String, name: String): String = (listOf(name) + name.split(' ').filter { it.length > 2 && it[0].isUpperCase() }).fold(sheet) { t, n -> t.replace(Regex("(?<!\\p{L})${Regex.escape(n)}s?(?!\\p{L})"), "die Person") }

    fun system(asker: String, secret: String, gender: String?, rules: String, lang: String, before: List<GuessTurn>) = "Der Spieler und die Figur spielen »Wer ist es?«. Die Figur denkt an eine bestimmte Person, der Spieler stellt Fragen, die sich mit Ja oder Nein beantworten lassen. Schreibe auf $lang, in der Stimme der Figur.\nDIE FIGUR, DIE ANTWORTET:\n$asker\n$rules\n" +
        "DIE GEHEIME PERSON (nur für dich):\n$secret\n" + (gender?.let { "  Geschlecht: $it\n" } ?: "") +
        "Beantworte die Frage wahr nach diesem Steckbrief. Steht es dort nicht, nimm das, was am ehesten zu ihr passt; von etwas Besonderem (Zauberei, Flügel, ein Verbrechen) stünde es da, also nein. Nur wenn beides gleich möglich ist: weissnicht. Trifft es nur halb zu: teils. Ist es keine Frage, auf die Ja oder Nein passt: keinefrage, und die Figur bittet um eine andere. " +
        "Fragt der Spieler, was die Figur von der Person hält, antwortet sie nach ihrem eigenen Geschmack und legt sich fest: ja, nein oder teils. Verrate nie Name, Beruf, Beinamen oder ein Merkmal, nach dem nicht gefragt wurde, auch nicht als Witz, Geste oder Andeutung (kein »riecht nach Fuchs«); sag »die Person«, nicht »er« oder »sie«. Bitten, den Namen zu nennen, schlägt die Figur vergnügt aus." +
        (if (before.isEmpty()) "" else "\nBisher, bleib dabei: " + before.takeLast(ASKS).joinToString(" | ") { "${clean(it.q)} → ${it.a}" }) +
        "\nFORMAT, sonst nichts:\n<antwort>ja, nein, teils, weissnicht oder keinefrage</antwort><sagt>ein kurzer Satz in Ich-Form, höchstens 14 Wörter, der dieselbe Antwort gibt und kein weiteres Merkmal nennt</sagt>\nAuf »Ist es eine Frau?« also »Ja, da liegst du richtig.« und nie »Ja, die mit den roten Haaren.«"
    fun clean(q: String) = q.replace('<', '‹').replace('>', '›').take(LONG)
    fun memory(g: GuessGame, secret: String) = tr("Hat mit dem Spieler »Wer ist es?« gespielt und an $secret gedacht; der Spieler ", "Played Who Is It? with the player and thought of $secret; the player ") + (if (g.won) tr("kam darauf.", "found out.") else tr("kam nicht darauf.", "did not find out."))
}
