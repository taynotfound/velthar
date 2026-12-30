package app.velthar.game

import app.velthar.data.*
import app.velthar.data.callName
import app.velthar.data.Kind.PET as Kind_PET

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
        val said = if (title.isNotEmpty() && body.startsWith(title, true) && body.drop(title.length).trimStart().firstOrNull() in listOf(':', '\n', '–', '—', '!')) body.drop(title.length).trimStart(' ', ':', '\n', '–', '—', '!') else body; val by = attr(a, "by").ifEmpty { attr(a, "von") }.take(50); val text = unsigned(said, by)
        // "David liest vor:" and then the note, and then the tale goes on: it lies where it was read.
        val behind = raw.substring(m.range.last + 1).split(Regex("\\n\\s*OPTION|<state|<affection", RegexOption.IGNORE_CASE)).first().replace(Regex("<[^>]+>"), "").isNotBlank(); val at = if (behind) paragraphs(raw.take(m.range.first).replace(Regex("<[^>]+>"), "")).size else 0
        val p = if (text.length < 3) null else Written((if (kind.isBlank()) kindOf(title) else kindOf(kind)).key, title, if (text.length <= LONGEST) text else text.take(LONGEST).substringBeforeLast(' ') + " …", by, at)
        return (if (at > 0) raw.take(m.range.first).trimEnd() + "\n\n" + TAG.replace(raw.substring(m.range.last + 1), "").trimStart() else TAG.replace(raw, "")) to p }
    private val GAP = Regex("\\s*\\n\\s*")
    private fun paragraphs(s: String) = s.split(GAP).filter { it.isNotBlank() }
    /** Where in [page] the thing lies: right behind its paragraph, or at the end. */
    fun cut(page: String, p: Written?): Int { if (p == null || p.at <= 0) return page.length; var n = 0; val start = page.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0); for (g in GAP.findAll(page, start)) if (++n == p.at) return g.range.first; return page.length }
    fun split(page: String, p: Written?): Pair<String, String> = cut(page, p).let { page.take(it).trim() to page.drop(it).trim() }
    /** "E." under a letter that Erishti has signed anyway. */
    private fun unsigned(text: String, by: String): String { val lines = text.trimEnd().lines(); if (by.isBlank() || lines.size < 2) return text; val last = lines.last().trim(' ', '—', '–', '-', '.', ','); return if (last.isNotEmpty() && last.length <= by.length && by.startsWith(last, true)) lines.dropLast(1).joinToString("\n").trimEnd() else text }
    /** For the narrator and for every summary: the wording in the form it was given, so that nobody tells it differently later. */
    fun told(p: Written) = "<doc kind=\"${p.kind}\" title=\"${p.title}\"${if (p.by.isBlank()) "" else " by=\"${p.by}\""}>${p.text}</doc>"
    /** In an adventure with friends a page is plain text: a phone with an older Velthar shows this as it stands, a newer one draws the thing. */
    fun plain(p: Written) = "${kindOf(p.kind).emoji} ${kindOf(p.kind).key}${if (p.title.isBlank()) "" else ": " + p.title.replace('\n', ' ')}\n»${p.text}«${if (p.by.isBlank()) "" else "\n— " + p.by.replace('\n', ' ')}"
    fun share(raw: String): String { val (text, p) = take(raw); val page = text.trim().replace(Regex("\\n{3,}"), "\n\n"); return if (p == null) page else into(page, p, plain(p)) }
    private fun into(page: String, p: Written, words: String) = split(page, p).let { (a, b) -> listOf(a, words, b).filter { it.isNotEmpty() }.joinToString("\n\n") }
    /** The page as the narrator wrote it, with the thing in its place. */
    fun whole(page: String, p: Written) = into(page, p, told(p))
    private val PLAIN = Regex("\\n+(?:${Kind.entries.joinToString("|") { Regex.escape(it.emoji) }}) (${Kind.entries.joinToString("|") { it.key }})(?:: ([^\n]*))?\n»(.*?)«(?:\n— ([^\n]*))?(?=\n\n|\\s*$)", RegexOption.DOT_MATCHES_ALL)
    /** A page of an adventure with friends, taken apart again. Only for the narrator's pages, never for what a player wrote. */
    fun read(page: String): Pair<String, Written?> { val m = PLAIN.find(page) ?: return page to null; val a = page.take(m.range.first).trim(); val b = page.drop(m.range.last + 1).trim(); return (if (b.isEmpty()) a else a + "\n\n" + b) to Written(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4], if (b.isEmpty()) 0 else paragraphs(a).size) }

    private const val THING = "(?:brief|zettel|notiz|gedicht|rezept|liste|vertrag|steckbrief|schuldschein|urkunde|letter|note|poem|recipe|list|contract)"
    private val WANTS = Regex("(?<!ich )(?<!\\bi )(?<!\\p{L})(?:schreib|schick|hinterlass|verfass|write|send|leave)\\p{L}*(?!\\p{L})[^.!?]{0,40}?(?<!\\p{L})\\p{L}*$THING|(?:kannst|könntest|würdest|magst|willst|can|could|would) (?:du|you)[^.!?]{0,60}$THING[^.!?]{0,25}(?:schreib|schick|geb|aufschreib|hinterlass)", RegexOption.IGNORE_CASE)
    private val BACK = Regex("(?<!\\p{L})(?:antworte?|schreib|sag)\\p{L}*(?!\\p{L})[^.!?]{0,30}(?<!\\p{L})(?:schriftlich|auf papier|zurück)(?!\\p{L})|(?<!\\p{L})(?:answer|reply|respond|tell me)(?!\\p{L})[^.!?]{0,30}(?<!\\p{L})(?:in writing|on paper|by letter)|(?<!\\p{L})(?<!i'll )(?<!\\bi )write (?:me )?back", RegexOption.IGNORE_CASE)
    fun wants(said: String) = said.replace("*", "").let { WANTS.containsMatchIn(it) || BACK.containsMatchIn(it) }
    /** Someone you talk to can write to you: when you ask, and now and then of their own accord once they like you. */
    fun chatNote(c: Character, said: String, before: List<ChatMessage>): String { val since = before.filter { it.role == "assistant" }.takeLastWhile { it.paper == null }.size; val asked = wants(said)
        if (!asked && (c.affection < 25 || since < 14 || since % 10 != 4)) return ""
        return (if (asked) WRITE else " | GESCHRIEBENES: Passt es zum Moment, steckst du dem Spieler jetzt etwas Geschriebenes zu (Zettel, kurzer Brief, Liste). Sonst lass es. Wenn ja:") +
            wording(c.name.callName()) }
    private const val WRITE = " | GESCHRIEBENES: Der Spieler will etwas Schriftliches von dir. Lehnst du nicht ab, dann schreib es wirklich:"
    private fun wording(by: String) = " Der WORTLAUT steht nur in <doc kind=\"Brief|Notiz|Vertrag|Buchseite\" title=\"kurz\" by=\"$by\">höchstens 80 Wörter</doc>, ganz in deiner Art zu schreiben, konkret auf euch beide bezogen, mit etwas, das du laut nie sagen würdest. Im Antworttext nur, wie du es übergibst."
    /** You wrote to them. They have it in their hands now, and answer what it says. */
    fun letterNote(m: ChatMessage?, by: String = "") = if (m?.role != "user" || m.paper == null) "" else " | BRIEF: Der Spieler hat dir gerade diesen Brief geschrieben (<doc …>). Du liest ihn jetzt, vor seinen Augen. Geh auf zwei konkrete Stellen daraus ein, auch auf das, was zwischen den Zeilen steht, und zeig, wie du liest (schnell, zweimal, mit Abstand …) und was du mit dem Blatt machst. Zitiere höchstens ein paar Wörter." +
        (if (by.isNotEmpty() && wants(m.paper.text) && !wants(m.text)) " | ANTWORT AUF PAPIER: Der Spieler bittet in seinem Brief um eine schriftliche Antwort. Lehnst du nicht ab, gehört dein fertiger Brief unbedingt in DIESE Antwort, nicht nur angefangen oder angekündigt; dafür sagst du laut fast nichts." + wording(by) else "")
    /** Mail that was waiting: after two days away from somebody who likes you, or half a day after you wrote to them. */
    fun postNote(c: Character, hours: Long, last: ChatMessage?): String = if (c.kindOf == Kind_PET || c.affection < 10) "" else (when { last?.paper != null && hours >= 12 -> "Er hat dir zuletzt einen Brief geschrieben; inzwischen hast du ihm geantwortet. "; c.affection >= 25 && hours >= 48 -> "Während er weg war, hast du ihm einen Brief geschrieben. "; else -> return "" }) +
        "Dieser Brief liegt jetzt für ihn da: Sein WORTLAUT steht nur in <doc kind=\"Brief\" title=\"kurz\" by=\"${c.name.callName()}\">höchstens 90 Wörter</doc>, ganz in deiner Hand, mit etwas Bestimmtem aus diesen Tagen und etwas, das du ihm nicht ins Gesicht sagen würdest. Im Text davor nur, wie du ihn ihm gibst. "
    /** Every letter and note that went between the two, the newest first. */
    fun letters(chat: List<ChatMessage>) = chat.filter { m -> m.paper?.let { kindOf(it.kind) == Kind.LETTER || kindOf(it.kind) == Kind.NOTE } == true }.asReversed()
    const val MOST = 1500
    /** What is read aloud: first the page, then what is written on the thing. */
    fun aloud(m: ChatMessage) = m.paper?.let { p -> into(m.text, p, listOf(p.title, p.text).filter { it.isNotBlank() }.joinToString(". ") { it.trimEnd('.') } + ".") } ?: m.text

    const val RULE = "- SCHRIFTSTÜCKE: Findet, bekommt oder liest der Spieler etwas Geschriebenes, steht sein WORTLAUT nicht im Erzähltext, sondern direkt danach in <doc kind=\"Brief|Notiz|Steckbrief|Aushang|Vertrag|Inschrift|Buchseite|Bildschirm\" title=\"kurz\" by=\"Verfasser oder leer\">Wortlaut</doc>. Höchstens 60 Wörter, ganz in der Stimme dessen, der es schrieb (Eile, Dünkel, Rechtschreibung, Witz), mit einem konkreten Hinweis, der weiterführt: Name, Ort, Uhrzeit, Widerspruch oder etwas zwischen den Zeilen. Höchstens eins pro Antwort, nur wenn es wirklich in der Szene ist; im Erzähltext nur Fund und Reaktion.\n"
    /** A tale without anything to read is offered the thought, not forced to it. */
    fun nudge(s: Story): String { if (s.learn.isNotBlank() || s.ending != null) return ""; val told = s.messages.filter { it.role == "assistant" }; val since = told.takeLastWhile { it.paper == null }.size
        return if (since < 4 || since % 4 != 0) "" else " | FUNDSTÜCK: Seit $since Szenen gab es nichts zu lesen. Passt es zur Lage, taucht jetzt etwas Geschriebenes auf, das einen offenen Faden weiterführt (als <doc …>)." }
    /** Everything there was to read in this tale, with the page it lay on. */
    fun of(s: Story): List<Pair<Int, Written>> = s.messages.mapIndexedNotNull { i, m -> m.paper?.let { i to it } }
}
