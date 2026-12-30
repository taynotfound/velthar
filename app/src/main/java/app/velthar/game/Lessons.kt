package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.Filters
import app.velthar.data.Fix
import app.velthar.data.Lesson
import app.velthar.data.Profile
import app.velthar.data.Vocab
import app.velthar.data.tr

/**
 * Learning that happens inside a chat or a story instead of on a form (CONCEPT.md 8b).
 * The way of teaching follows Vera F. Birkenbihl: no grammar drill and no word lists – every foreign sentence is
 * de-coded word for word, and words the player already knows replace their German ones, a few more each time.
 */
object Lessons {
    class Topic(val de: String, val en: String, val emoji: String, val adult: Boolean = false) { val name get() = tr(de, en) }

    /** The languages with a course (game/Course.kt), without the one the app speaks. */
    val LANGUAGES get() = Course.offered().map { Topic(it.de, it.en, it.flag) }
    val TOPICS = listOf(
        Topic("Konsens", "Consent", "🤝"), Topic("BDSM-Grundlagen", "BDSM basics", "🖤", adult = true), Topic("Mathe", "Maths", "➗"),
        Topic("Chemie", "Chemistry", "⚗️"), Topic("Statik", "Statics", "🏗️"), Topic("Zeichnen", "Drawing", "✏️"),
        Topic("Technisches Zeichnen", "Technical drawing", "📐"), Topic("Kochen", "Cooking", "🍳"),
    )
    /** What the player may pick: adult topics only with the age rating that allows them. */
    fun topics(f: Filters) = LANGUAGES + TOPICS.filter { !it.adult || f.fsk >= 18 }

    private val LANGUAGE = Regex(
        "sprache|language|vokabel|vocab|englisch|english|italienisch|italian|spanisch|spanish|französisch|french|russisch|russian|japanisch|japanese|" +
            "portugiesisch|portuguese|türkisch|turkish|polnisch|polish|latein|latin|griechisch|greek|chinesisch|chinese|koreanisch|korean|arabisch|arabic|" +
            "schwedisch|swedish|niederländisch|dutch|dänisch|danish|norwegisch|norwegian|finnisch|finnish|tschechisch|czech|ukrainisch|ukrainian|deutsch|german",
        RegexOption.IGNORE_CASE)
    fun isLanguage(topic: String) = LANGUAGE.containsMatchIn(topic) || Tongues.ALL.any { it.code.length > 1 && topic.trim().equals(it.name, true) }
    /** The skill a topic trains (the "lernen" tree). */
    fun skillFor(topic: String) = if (isLanguage(topic)) "Sprachkenntnisse" else "Allgemeinwissen"

    const val FRIENDLY = "freundschaftlich"
    const val ROMANTIC = "romantisch"
    const val EROTIC = "erotisch"
    /** The moods a lesson can have; the player's own filters decide which exist at all. */
    fun tones(f: Filters): List<String> = listOfNotNull(FRIENDLY, ROMANTIC.takeIf { f.romance >= 1 }, EROTIC.takeIf { f.fsk >= 18 && f.romance >= 2 })
    fun toneName(t: String) = when (t) { ROMANTIC -> tr("Romantisch", "Romantic"); EROTIC -> tr("Erotisch", "Erotic"); else -> tr("Freundschaftlich", "Friendly") }

    private fun toneRule(t: String) = when (t) {
        ROMANTIC -> "TON: romantisch – warm, aufmerksam, kleine Gesten; ein neues Wort wird zum Kompliment oder zur leisen Frage. Nur so weit, wie es zu eurer Nähe passt."
        EROTIC -> "TON: erotisch – knisternd und verführerisch; Lernen ist ein Spiel aus Nähe und Belohnung. Nur so weit, wie eure Nähe und die Inhaltsregeln oben es erlauben."
        else -> "TON: freundschaftlich – locker, neckend, wie zwei Freunde unterwegs; Lob ist ehrlich und kurz."
    }

    private fun known(topic: String, vocab: List<Vocab>) = vocab.filter { it.topic.equals(topic, true) }.takeLast(40)
    private val REPORT get() = "Jedes NEUE Wort meldest du am Ende der Antwort, eine Zeile pro Wort: <word>Wort = Bedeutung auf ${Prompts.LANG}</word> (höchstens 2 pro Antwort; nichts, was er schon kann)."

    private fun method(topic: String, vocab: List<Vocab>): String {
        val has = known(topic, vocab)
        // A language with checked sentences: Course.chatNote says what is taught, this only how. A model's own glosses and
        // tips on pronunciation were often wrong (konnichiwa with a "long o"), so it gives none.
        if (Course.forTopic(topic) != null) return "Er lernt aus dem Zusammenhang, nicht aus Erklärungen. " +
            (if (has.isEmpty()) "" else "Diese Wörter kann er schon: ${has.joinToString { "${it.word} (${it.meaning})" }} – streu sie ohne Übersetzung ein. ") +
            "Keine Grammatikregeln, keine Vokabellisten, kein Nachsprechen-Lassen, keine Wort-für-Wort-Übersetzung (die zeigt die App). Sag nichts über Aussprache oder Betonung, du hörst ihn nicht. " +
            "Fragt er selbst nach einem Wort, gib es ihm und melde es am Ende: <word>Wort = Bedeutung auf ${Prompts.LANG}</word>. Sonst kein <word>. "
        return if (isLanguage(topic))
            "1) DE-KODIEREN: Jeden Satz auf $topic übersetzt du gleich dahinter Wort für Wort in Klammern, in der Wortfolge der Fremdsprache (»Come ti chiami?« (Wie dich nennst-du?)). " +
                "2) WÖRTER ERSETZEN: " + (if (has.isEmpty()) "Noch kann er kein Wort. " else "Diese Wörter kann er schon: ${has.joinToString { "${it.word} (${it.meaning})" }} – " +
                "in deinen Sätzen auf ${Prompts.LANG} stehen sie ab jetzt NUR noch auf $topic, ohne Übersetzung. ") +
                "3) Pro Antwort 1–2 neue Wörter oder eine kurze Wendung, die zu dem passt, was gerade geschieht, und eine kleine Frage, die er mit dem neuen Wort beantworten kann. " +
                "Keine Grammatikregeln, keine Vokabellisten, kein Abfragen. Macht er einen Fehler, sag es in der Szene einfach richtig vor, ohne zu tadeln. $REPORT " + correction(topic)
        else
            "1) Ein Gedanke pro Antwort, an etwas gezeigt, das in eurer Szene gerade da ist (ein Beispiel zum Anfassen, kein Vortrag). " +
                "2) " + (if (has.isEmpty()) "Er fängt bei null an. " else "Das kann er schon: ${has.joinToString { it.word }} – bau darauf auf, erkläre es nicht noch einmal. ") +
                "3) Am Ende eine kleine Aufgabe oder Frage, bei der er das Neue selbst anwendet. Liegt er falsch, zeig den richtigen Weg, ohne zu tadeln. " +
                "Jeden NEUEN Begriff meldest du am Ende der Antwort, eine Zeile pro Begriff: <word>Begriff = Erklärung in wenigen Worten</word> (höchstens 2 pro Antwort; nichts, was er schon kann)."
    }

    internal fun correction(topic: String) =
        "KORREKTUR: Hat er selbst auf $topic geschrieben und steckt ein echter Fehler drin, melde ihn am Ende genau einmal: <fix>was er schrieb → wie es richtig heißt = warum, in einem kurzen Satz auf ${Prompts.LANG}</fix>. " +
            "Fehlende Satzzeichen, Großschreibung und Geschmacksfragen sind keine Fehler. War alles richtig, lass <fix> weg. Bist du dir bei einem Wort nicht sicher, benutze ein einfacheres. "

    /** Models stress foreign words with stars, which the app shows as an action and doesn't read aloud. [Course.unstar] catches the rest. */
    internal const val STARS = "STERNCHEN sind NUR für Handlungen (*nickt*). Fremde Wörter, Übersetzungen und Betontes stehen NIE in Sternchen, sondern in Anführungszeichen (falsch: *grazie* heißt *danke*; richtig: „grazie“ heißt „danke“). "

    /** Goes along with every turn of the chat the lesson runs in. */
    fun note(l: Lesson, vocab: List<Vocab>, name: String, f: Filters): String =
        " | LEBENDIGE LERNEINHEIT (${l.topic}, nach Vera F. Birkenbihl): Der Spieler will von $name ${l.topic} lernen – mitten in eurer Szene, nie als Schulstunde. " +
            method(l.topic, vocab) + " " + STARS + toneRule(l.tone.takeIf { it in tones(f) } ?: FRIENDLY)

    /** The same for a story whose people speak the language. */
    fun storyNote(topic: String, vocab: List<Vocab>): String =
        " | SPRACHABENTEUER ($topic, nach Vera F. Birkenbihl): Die Leute hier sprechen nur $topic. " +
            (if (Course.forTopic(topic) != null) "Wörtlich auf $topic sagen sie ausschließlich Sätze aus dem LEHRPLAN unten; alles andere erzählst du auf ${Prompts.LANG} (»Sie redet schnell auf dich ein und zeigt zum Hafen«). "
            else "Was sie sagen, steht auf $topic da und gleich dahinter Wort für Wort übersetzt in Klammern; ") +
            "Die Erzählung selbst bleibt ${Prompts.LANG}. Der Spieler kommt nur weiter, wenn er sich verständigt – jeder Versuch zählt und wird freundlich aufgenommen. " + STARS + method(topic, vocab)

    /** "ciao = hallo" → word and meaning; anything else is no word. */
    fun parseWord(raw: String): Pair<String, String>? {
        val parts = raw.split('=', limit = 2).map { it.trim().trim('"', '„', '“', '»', '«', '*', ' ') }
        return if (parts.size == 2 && parts[0].length in 1..60 && parts[1].length in 1..120) parts[0] to parts[1] else null
    }

    /** "io sono andare → io vado = …" → a correction, but only of something the player really wrote ([said] their message). */
    fun parseFix(raw: String, said: String, topic: String): Fix? {
        val (was, rest) = raw.split("→", "->", limit = 2).takeIf { it.size == 2 } ?: return null
        val trim = charArrayOf('"', '„', '“', '”', '»', '«', '*', ' ', '\n')
        val a = was.trim(*trim); val b = rest.substringBefore('=').trim(*trim); val why = rest.substringAfter('=', "").trim()   // may begin with a quoted word
        if (a.length !in 1..200 || b.length !in 1..200) return null
        val lang = Course.forTopic(topic)?.code ?: ""
        if (Course.plain(a, lang) == Course.plain(b, lang) || Course.plain(a, lang) !in Course.plain(said, lang)) return null
        return Fix(a, b, why.take(240))
    }

    const val WORD_COINS = 3
    const val PAID_WORDS_A_DAY = 10
    /** What the first thing learned on a day brings: more for every day in a row, up to ten. */
    fun dailyBonus(streak: Int) = 10 + 2 * streak.coerceIn(1, 10)

    /** The first thing learned on [today] counts the day: the streak grows (or starts again) and the daily bonus is paid. */
    fun countDay(p: Profile, today: Long): Pair<Profile, Int> {
        if (p.learnDay == today) return p to 0
        val streak = if (p.learnDay == today - 1) p.learnStreak + 1 else 1
        return p.copy(learnDay = today, learnStreak = streak, learnWords = 0, coins = p.coins + dailyBonus(streak)) to dailyBonus(streak)
    }

    /** Books the [words] a reply reported: only new ones, two a reply, coins for the first ten a day. Returns the coins earned. */
    fun learn(p: Profile, topic: String, words: List<Pair<String, String>>, today: Long, now: Long = System.currentTimeMillis()): Pair<Profile, Int> {
        val fresh = words.distinctBy { it.first.lowercase() }
            .filter { (w, _) -> p.vocab.none { it.topic.equals(topic, true) && it.word.equals(w, true) } }.take(2)
        if (fresh.isEmpty()) return p to 0
        val (day, bonus) = countDay(p, today)
        val paid = fresh.size.coerceAtMost((PAID_WORDS_A_DAY - day.learnWords).coerceAtLeast(0))
        return day.copy(
            coins = day.coins + paid * WORD_COINS, learnWords = day.learnWords + fresh.size,
            vocab = (day.vocab + fresh.map { Vocab(topic, it.first, it.second, now) }).takeLast(600),
            skills = Skills.addXp(day.skills, skillFor(topic), "lernen", fresh.size * 2),
        ) to bonus + paid * WORD_COINS
    }
}

/**
 * The wardrobe: outfits you describe are kept per character; a picture of one costs coins –
 * more for a long description, more the more revealing it is.
 */
object Wardrobe {
    private val REVEALING = Regex(
        "durchsichtig|transparent|see-through|dessous|lingerie|bikini|unterwäsche|underwear|knapp|freizügig|revealing|skimpy|ausgeschnitten|ausschnitt|low-cut|" +
            "bauchfrei|crop top|minirock|miniskirt|korsett|corset|strapse|garter|netzstr|fishnet|latex|harness|tanga|thong|hauteng|skin-tight|neglig|rückenfrei|backless|badeanzug|swimsuit",
        RegexOption.IGNORE_CASE)
    fun words(text: String) = text.split(Regex("\\s+")).count { w -> w.any { it.isLetter() } }
    /** 0 = everyday clothes … 3 = very revealing. */
    fun revealing(text: String) = REVEALING.findAll(text).map { it.value.lowercase() }.distinct().count().coerceAtMost(3)
    /** Coins for a picture of this outfit: 4 at least, one more for every four words (up to 40), four more for each revealing detail (up to three). */
    fun cost(text: String) = 4 + words(text).coerceAtMost(40) / 4 + revealing(text) * 4
}
