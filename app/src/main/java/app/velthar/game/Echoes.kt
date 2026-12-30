package app.velthar.game

import app.velthar.data.*
import kotlin.math.abs

/**
 * What you did comes back. Every few turns one of your older, weightier moves returns in the tale: a witness, a debt, a
 * thank-you, a trace. The app picks the move, so nothing is made up; the narrator tells what became of it, and the page
 * says which of your moves it was.
 */
object Echoes {
    private const val FIRST = 9; private const val EVERY = 8; private const val AGE = 6
    private val TAG = Regex("<echo>(.*?)</echo>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    // Moves that somebody would remember: given and taken, promised and broken, spared and struck.
    private val WEIGHTY = Regex("(?<!\\p{L})(verspr\\p{L}+|schwör\\p{L}*|lüg\\p{L}*|belüg\\p{L}*|verrat\\p{L}*|verkauf\\p{L}*|schenk\\p{L}*|geb\\p{L}*|biet\\p{L}*|rett\\p{L}*|helf\\p{L}*|befrei\\p{L}*|verschon\\p{L}*|lass\\p{L}*|liefer\\p{L}*|stehl\\p{L}*|schnapp\\p{L}*|klau\\p{L}*|nehm\\p{L}*|töt\\p{L}*|schlag\\p{L}*|schieß\\p{L}*|droh\\p{L}*|hetz\\p{L}*|zünd\\p{L}*|zerstör\\p{L}*|zerbrech\\p{L}*|versteck\\p{L}*|begrab\\p{L}*|vertrau\\p{L}*|küss\\p{L}*|" +
        "promis\\p{L}*|swear|lie|betray|sell|give|offer|save|help|free|spare|let|hand|steal|grab|take|kill|hit|shoot|threaten|burn|destroy|break|hide|bury|trust|kiss)(?!\\p{L})", RegexOption.IGNORE_CASE)

    private fun moves(s: Story) = s.messages.indices.filter { s.messages[it].role == "user" }
    private fun answer(s: Story, i: Int) = s.messages.drop(i + 1).firstOrNull { it.role == "assistant" }

    /** The move whose time has come for the next page (its place in the story); null = nothing returns this turn. */
    fun due(s: Story): Int? { if (s.coup != null || s.learn.isNotBlank() || s.ending != null || Dreams.isDream(s) || s.tags.any { it.startsWith(Travel.tag("")) }) return null
        val moves = moves(s); val last = s.messages.indexOfLast { it.echo != null }
        if (moves.size < FIRST || last >= 0 && moves.count { it > last } < EVERY) return null
        val used = s.messages.mapNotNull { it.echo?.at }.toSet()
        return moves.dropLast(AGE).filter { it !in used && !s.messages[it].text.startsWith("(") }.map { it to weight(s, it) }.filter { it.second >= 2 }.maxByOrNull { it.second }?.first }

    internal fun weight(s: Story, i: Int): Int { val m = s.messages[i]; val a = answer(s, i)
        return (if (WEIGHTY.containsMatchIn(m.text)) 2 else 0) + (m.roll?.let { r -> Checks.end(r).let { if (it == Checks.End.FUMBLE) 3 else if (it.good) 1 else 2 } } ?: 0) + (a?.bond?.values?.sumOf { abs(it) } ?: 0) + (a?.rep?.values?.sumOf { abs(it) } ?: 0) / 5 + (if (a?.milestone != null) 2 else 0) }

    fun note(s: Story): String { val i = due(s) ?: return ""; val then = s.messages[i]; val a = answer(s, i); val ago = moves(s).count { it > i } + 1
        return " | ECHO: Vor $ago Zügen${a?.place?.place?.takeIf { it.isNotBlank() }?.let { " (Ort: $it)" }.orEmpty()} hat der Spieler dies getan: »${then.text.replace('\n', ' ').take(200)}«." + (a?.let { " So ging es aus: »${end(it.text)}«." } ?: "") +
            " Lass in DIESER Szene eine Folge davon zurückkommen, die er noch nicht kennt: jemand, der es gesehen hat oder davon hörte, ein Dank, eine Rechnung, ein Gerücht, eine Spur, ein Gegenstand. Sie ändert, was er jetzt tun kann. Zeig sie als Teil der Szene, die auf seinen Zug antwortet; niemand erklärt sie mit »weil du damals«. " +
            "Schreib NACH dem Erzähltext, vor den OPTION-Zeilen, <echo>was zurückkommt, höchstens 10 Wörter</echo>. Passt es wirklich gar nicht, lass beides weg." }
    private fun end(t: String): String { val flat = t.replace(Regex("\\s+"), " ").trim(); return if (flat.length <= 260) flat else "… " + flat.takeLast(260).substringAfter(' ') }

    /** The reply without the tag, and what came back. */
    fun take(raw: String): Pair<String, String?> = raw.replace(TAG, "").replace(Regex("<echo>[^\\n<]*|</echo>", RegexOption.IGNORE_CASE), "") to TAG.find(raw)?.groupValues?.get(1)?.replace(Regex("[*\\n»«]"), " ")?.trim()?.trimEnd('.')?.takeIf { it.length in 3..140 }

    /** The same with friends: every eighth page an old deed of one of them returns. The server keeps no record of it, so the count of pages alone decides which. */
    fun together(room: app.velthar.ai.Multiplayer.Room, msgs: List<app.velthar.ai.Multiplayer.Msg>): String { val told = msgs.filter { it.role != "system" && it.role != "staff" && !it.removed }; val pages = told.count { it.role == "narrator" }; if (pages < EVERY || pages % EVERY != 0) return ""
        val old = told.indexOfLast { m -> m.role == "narrator" && told.count { it.role == "narrator" && it.seq >= m.seq } == AGE }; if (old < 0) return ""
        val deeds = told.take(old).filter { it.role != "narrator" && WEIGHTY.containsMatchIn(it.text) }; val m = deeds.getOrNull(((pages / EVERY - 1) * 3) % deeds.size.coerceAtLeast(1)) ?: return ""
        return "\nAN OLD DEED RETURNS: long ago ${room.nameOf(m.from)} did this: \"${Finds.read(Checks.lineOf(m.text).first).first.replace('\n', ' ').take(200)}\". In this scene let a consequence of it turn up that the players don't know yet: a witness, thanks, a debt, a rumour, a trace. Show it as part of the scene and don't explain it; if it truly doesn't fit, leave it out." }

    /** What the page keeps: only when a move was really due. */
    fun of(s: Story, said: String?): Echo? { val i = due(s) ?: return null; return said?.let { Echo(i, s.messages[i].text.replace("*", "").trim().take(200), it) } }
    /** Everything that came back in this tale, with the page it came back on. */
    fun all(s: Story): List<Pair<Int, Echo>> = s.messages.mapIndexedNotNull { i, m -> m.echo?.let { i to it } }
    /** Where the old move stands now; null when the page is gone. */
    fun page(s: Story, e: Echo): Int? = e.at.takeIf { s.messages.getOrNull(it)?.text?.replace("*", "")?.trim()?.take(200) == e.did }
}
