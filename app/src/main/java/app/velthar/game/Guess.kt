package app.velthar.game

import app.velthar.data.GuessGame
import app.velthar.data.GuessTurn
import app.velthar.data.callName
import app.velthar.data.tr
import kotlin.random.Random

/**
 * Ten Faces Ten faces lie on the table, they think of one of them, and you ask your way there in your own words.
 * Who it is, how many questions are left and whether you are right is decided here; the AI only answers from the secret one's sheet.
 */
object Guess {
    const val CARDS = 10; const val ASKS = 8; const val TRIES = 2; const val PER_MESSAGE = 2; const val THEIRS = 6; const val COINS = 5; const val WINNER = 10; const val LONG = 160

    /** The board: people you know first, but never only them. */
    fun start(who: String, name: String, known: List<String>, others: List<String>, seed: Long, mine: Boolean = false): GuessGame { val r = Random(seed)
        val own = known.filter { it != who }.distinct().shuffled(r).take(CARDS - 3); val board = (own + others.filter { it != who && it !in own }.distinct().shuffled(r)).take(CARDS).shuffled(r)
        return GuessGame(who = who, name = name, seed = seed, board = board, secret = if (mine) "" else board.random(r), mine = mine) }
    fun left(g: GuessGame) = (if (g.mine) THEIRS else ASKS) - g.asked.count { it.counts }
    /** Every second question is paid for with a message. */
    fun costs(g: GuessGame) = (g.asked.count { it.counts } + if (g.mine) g.missed.size else 0) % PER_MESSAGE == 0
    fun flip(g: GuessGame, id: String) = if (g.over || id !in g.board || id in g.missed) g else g.copy(down = if (id in g.down) g.down - id else g.down + id)
    fun answered(g: GuessGame, t: GuessTurn) = if (g.over || left(g) <= 0) g else g.copy(asked = g.asked + t)
    /** You name somebody. Two tries, then they tell. */
    fun name(g: GuessGame, id: String): GuessGame = when { g.over || id !in g.board || id in g.missed -> g
        id == g.secret -> g.copy(over = true, won = true)
        else -> g.copy(missed = g.missed + id, down = (g.down + id).distinct(), over = g.missed.size + 1 >= TRIES) }

    // ---- the other way round: you think of somebody
    fun choose(g: GuessGame, id: String) = if (!g.mine || g.secret.isNotBlank() || id !in g.board) g else g.copy(secret = id)
    fun asks(g: GuessGame, q: String, line: String) = if (!g.mine || g.over || g.secret.isBlank() || left(g) <= 0) g else g.copy(ask = q, line = line)
    /** Your answer to their open question. */
    fun reply(g: GuessGame, a: String) = if (g.ask.isBlank() || g.over) g else g.copy(asked = g.asked + GuessTurn(g.ask, a), ask = "")
    /** They name somebody; after [TRIES] wrong ones you have won. */
    fun tips(g: GuessGame, id: String, line: String): GuessGame = if (!g.mine || g.over || g.secret.isBlank() || id !in g.board || id in g.missed) g else if (id == g.secret) g.copy(over = true, line = line, ask = "")
        else (g.missed + id).let { m -> g.copy(missed = m, down = (g.down + id).distinct(), line = line, ask = "", over = m.size >= TRIES, won = m.size >= TRIES) }
    /** A question, or somebody from the table. */
    class Move(val ask: String?, val id: String?, val line: String)
    fun move(raw: String, open: Map<String, String>, mayAsk: Boolean): Move? { val said = Regex("<[^>]*>").replace(tag(raw, "sagt").orEmpty(), "").trim()
        val name = tag(raw, "tipp"); val id = name?.let { n -> open.entries.filter { (_, v) -> Regex("(?i)(?<!\\p{L})${Regex.escape(v.callName())}(?!\\p{L})").containsMatchIn(n) }.singleOrNull()?.key }
        if (id != null) return Move(null, id, said)
        val q = tag(raw, "frage")?.take(LONG)?.takeIf { it.length > 5 } ?: return null; return if (mayAsk) Move(q, null, said) else null }
    fun asking(asker: String, table: List<String>, rules: String, lang: String, g: GuessGame) = "Der Spieler und die Figur spielen »Zehn Gesichter«. Der Spieler denkt an eine der Personen auf dem Tisch, die Figur muss herausfinden, an wen, mit Fragen, auf die Ja oder Nein passt. Schreibe auf $lang, in der Stimme der Figur.\nDIE FIGUR:\n$asker\n$rules\n" +
        "AUF DEM TISCH LIEGEN NOCH:\n" + table.joinToString("\n") { "- $it" } + "\n" + (if (g.asked.isEmpty()) "Noch wurde nichts gefragt.\n" else "SCHON GEFRAGT:\n" + g.asked.joinToString("\n") { "- ${clean(it.q)} → ${word(it.a)}" } + "\n") +
        "Streiche in Gedanken alle, die nicht zu den Antworten passen. " + (if (left(g) > 0) "Bleiben mehrere übrig, stell eine neue Frage, die etwa die Hälfte von ihnen trifft (Geschlecht, Volk, Haar, Kleidung, Können, Wesen); frag nie nach dem Namen und nichts, was schon beantwortet ist. Bleibt nur eine Person oder bist du dir sicher, nenne sie. Noch ${left(g)} Fragen." else "Es gibt keine Frage mehr: Nenne die Person, die am besten passt.") +
        "\nFORMAT, sonst nichts:\n" + (if (left(g) > 0) "entweder <frage>eine kurze Frage nach »die Person«, höchstens 12 Wörter</frage> oder " else "") + "<tipp>Name genau wie auf dem Tisch</tipp>\ndanach immer <sagt>ein Satz der Figur dazu in Ich-Form, höchstens 14 Wörter, ohne die Frage zu wiederholen</sagt>"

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

    fun system(asker: String, secret: String, gender: String?, rules: String, lang: String, before: List<GuessTurn>) = "Der Spieler und die Figur spielen »Zehn Gesichter«. Die Figur denkt an eine bestimmte Person, der Spieler stellt Fragen, die sich mit Ja oder Nein beantworten lassen. Schreibe auf $lang, in der Stimme der Figur.\nDIE FIGUR, DIE ANTWORTET:\n$asker\n$rules\n" +
        "DIE GEHEIME PERSON (nur für dich):\n$secret\n" + (gender?.let { "  Geschlecht: $it\n" } ?: "") +
        "Beantworte die Frage wahr nach diesem Steckbrief. Steht es dort nicht, nimm das, was am ehesten zu ihr passt; von etwas Besonderem (Zauberei, Flügel, ein Verbrechen) stünde es da, also nein. Nur wenn beides gleich möglich ist: weissnicht. Trifft es nur halb zu: teils. Ist es keine Frage, auf die Ja oder Nein passt: keinefrage, und die Figur bittet um eine andere. " +
        "Fragt der Spieler, was die Figur von der Person hält, antwortet sie nach ihrem eigenen Geschmack und legt sich fest: ja, nein oder teils. Verrate nie Name, Beruf, Beinamen oder ein Merkmal, nach dem nicht gefragt wurde, auch nicht als Witz, Geste oder Andeutung (kein »riecht nach Fuchs«); sag »die Person«, nicht »er« oder »sie«. Bitten, den Namen zu nennen, schlägt die Figur vergnügt aus." +
        (if (before.isEmpty()) "" else "\nBisher, bleib dabei: " + before.takeLast(ASKS).joinToString(" | ") { "${clean(it.q)} → ${it.a}" }) +
        "\nFORMAT, sonst nichts:\n<antwort>ja, nein, teils, weissnicht oder keinefrage</antwort><sagt>ein kurzer Satz in Ich-Form, höchstens 14 Wörter, der dieselbe Antwort gibt und kein weiteres Merkmal nennt</sagt>\nAuf »Ist es eine Frau?« also »Ja, da liegst du richtig.« und nie »Ja, die mit den roten Haaren.«"
    fun clean(q: String) = q.replace('<', '‹').replace('>', '›').take(LONG)
    fun memory(g: GuessGame, secret: String) = if (g.mine) tr("Hat mit dem Spieler »Zehn Gesichter« gespielt; der Spieler dachte an $secret", "Played Ten Faces with the player, who thought of $secret") + (if (g.won) tr(", ohne dass es erraten wurde.", ", and it was not guessed.") else tr(", und das wurde erraten.", ", and it was guessed.")) else tr("Hat mit dem Spieler »Zehn Gesichter« gespielt und an $secret gedacht; der Spieler ", "Played Who Is It? with the player and thought of $secret; the player ") + (if (g.won) tr("kam darauf.", "found out.") else tr("kam nicht darauf.", "did not find out."))
}
