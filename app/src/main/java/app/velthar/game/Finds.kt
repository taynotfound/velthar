package app.velthar.game

import app.velthar.data.*

/** What somebody wrote and you now hold in your hands: letters, wanted posters, words cut into stone. The narrator gives the wording, the page shows the thing itself. */
object Finds {
    enum class Kind(val key: String, private val en: String, private val words: String, val emoji: String) {
        LETTER("Brief", "Letter", "brief|letter|umschlag|einladung|botschaft|depesche", "✉️"), NOTE("Notiz", "Note", "notiz|zettel|note|liste|rechnung|quittung|kritzelei|skizze|karte", "📝"),
        WANTED("Steckbrief", "Wanted poster", "steckbrief|gesucht|wanted|kopfgeld", "📌"), NOTICE("Aushang", "Notice", "aushang|plakat|anschlag|notice|poster|zeitung|flugblatt|schild|bekanntmachung", "📜"),
        CONTRACT("Vertrag", "Contract", "vertrag|contract|urkunde|erlass|testament|befehl|schuldschein|pakt", "🖋️"), STONE("Inschrift", "Inscription", "inschrift|inscription|gravur|runen|grabstein|tafel|stein", "🪨"),
        BOOK("Buchseite", "Page of a book", "buch|tagebuch|seite|book|diary|logbuch|chronik|rezept", "📖"), SCREEN("Bildschirm", "Screen", "bildschirm|screen|terminal|nachricht|mail|chat|hologramm|display|sms|log\\b|funkspruch", "🖥️");
        val label get() = tr(key, en)
        internal val sounds = Regex(words, RegexOption.IGNORE_CASE) }
    /** "Steckbrief" is a poster and not a letter, "Tagebuchseite" a page and not a note: the first in this order counts. */
    private val ORDER = listOf(Kind.WANTED, Kind.SCREEN, Kind.STONE, Kind.CONTRACT, Kind.BOOK, Kind.NOTICE, Kind.LETTER, Kind.NOTE)
    fun kindOf(s: String): Kind = Kind.entries.firstOrNull { it.key.equals(s.trim(), true) } ?: ORDER.firstOrNull { it.sounds.containsMatchIn(s) } ?: Kind.NOTE

    private val TAG = Regex("<doc\\b([^>]*)>(.*?)</doc>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private fun attr(a: String, name: String) = Regex("\\b$name\\s*=\\s*[\"„“”']([^\"„“”>]*?)[\"“”'](?=\\s|/|$)", RegexOption.IGNORE_CASE).find(a)?.groupValues?.get(1)?.trim().orEmpty()
    private const val LONGEST = 900
    /** The text without the thing, and the thing. An opened one that never ends (the model ran out of words) takes nothing of the choices with it. */
    fun take(raw: String): Pair<String, Written?> {
        val m = TAG.find(raw) ?: return Regex("<doc\\b[^>]*>(?:(?!\\n\\s*OPTION|<state).)*|</doc>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).replace(raw, "") to null
        val body = m.groupValues[2].replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n").replace(Regex("<[^>]+>"), "").lines().joinToString("\n") { it.trim() }.replace(Regex("\\n{3,}"), "\n\n").replace("*", "").trim()
        val a = m.groupValues[1]; val kind = attr(a, "kind").ifEmpty { attr(a, "art") }; val title = attr(a, "title").ifEmpty { attr(a, "titel") }.replace("*", "").take(70)
        // "Gesucht" as the heading and "GESUCHT: Oda" below it: once is enough.
        val said = if (title.isNotEmpty() && body.startsWith(title, true) && body.drop(title.length).trimStart().firstOrNull() in listOf(':', '\n', '–', '—', '!')) body.drop(title.length).trimStart(' ', ':', '\n', '–', '—', '!') else body
        val p = if (said.length < 3) null else Written((if (kind.isBlank()) kindOf(title) else kindOf(kind)).key, title, if (said.length <= LONGEST) said else said.take(LONGEST).substringBeforeLast(' ') + " …", attr(a, "by").ifEmpty { attr(a, "von") }.take(50))
        return TAG.replace(raw, "") to p }
    /** For the narrator and for every summary: the wording in the form it was given, so that nobody tells it differently later. */
    fun told(p: Written) = "<doc kind=\"${p.kind}\" title=\"${p.title}\"${if (p.by.isBlank()) "" else " by=\"${p.by}\""}>${p.text}</doc>"
    /** What is read aloud: first the page, then what is written on the thing. */
    fun aloud(m: ChatMessage) = m.paper?.let { p -> m.text + "\n\n" + listOf(p.title, p.text).filter { it.isNotBlank() }.joinToString(". ") { it.trimEnd('.') } + "." } ?: m.text

    const val RULE = "- SCHRIFTSTÜCKE: Findet, bekommt oder liest der Spieler etwas Geschriebenes, steht sein WORTLAUT nicht im Erzähltext, sondern direkt danach in <doc kind=\"Brief|Notiz|Steckbrief|Aushang|Vertrag|Inschrift|Buchseite|Bildschirm\" title=\"kurz\" by=\"Verfasser oder leer\">Wortlaut</doc>. Höchstens 60 Wörter, ganz in der Stimme dessen, der es schrieb (Eile, Dünkel, Rechtschreibung, Witz), mit einem konkreten Hinweis, der weiterführt: Name, Ort, Uhrzeit, Widerspruch oder etwas zwischen den Zeilen. Höchstens eins pro Antwort, nur wenn es wirklich in der Szene ist; im Erzähltext nur Fund und Reaktion.\n"
    /** A tale without anything to read is offered the thought, not forced to it. */
    fun nudge(s: Story): String { if (s.learn.isNotBlank() || s.ending != null) return ""; val told = s.messages.filter { it.role == "assistant" }; val since = told.takeLastWhile { it.paper == null }.size
        return if (since < 4 || since % 4 != 0) "" else " | FUNDSTÜCK: Seit $since Szenen gab es nichts zu lesen. Passt es zur Lage, taucht jetzt etwas Geschriebenes auf, das einen offenen Faden weiterführt (als <doc …>)." }
    /** Everything there was to read in this tale, with the page it lay on. */
    fun of(s: Story): List<Pair<Int, Written>> = s.messages.mapIndexedNotNull { i, m -> m.paper?.let { i to it } }
}
