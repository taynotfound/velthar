package app.velthar.game

import android.content.Context
import app.velthar.data.Drill
import app.velthar.data.Lang
import app.velthar.data.Memo
import app.velthar.data.Profile
import app.velthar.data.Vocab
import app.velthar.data.tr
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Normalizer

/**
 * What a companion teaches when they teach a language: eight themes of eight sentences, shipped in assets/courses and
 * made by tools/courses. No AI writes here: the sentences come from native speakers (Tatoeba), each decoded word for
 * word after Birkenbihl. There is no course screen – a reply carries one sentence ([nextDrill]), shown as a card in the
 * chat or the story, and it comes back in later replies just before it would be forgotten.
 */
object Course {
    /** One sentence: [w] its words, [gd]/[ge] the word-for-word gloss, [r] the reading (Japanese), [id]/[by] the Tatoeba source. */
    @Serializable data class Item(val t: String, val w: List<String>, val r: List<String> = emptyList(),
        @SerialName("gd") val glossDe: List<String> = emptyList(), @SerialName("ge") val glossEn: List<String> = emptyList(),
        val de: String = "", val en: String = "", val id: Long = 0, val by: String = "") {
        // A course for German speakers only (English) has no English side and the other way round: take what there is.
        val gloss get() = if (Lang.en) glossEn.ifEmpty { glossDe } else glossDe.ifEmpty { glossEn }
        val meaning get() = if (Lang.en) en.ifEmpty { de } else de.ifEmpty { en }
    }
    @Serializable data class Unit(val id: String, val de: String = "", val en: String = "", val items: List<Item>) {
        val note get() = if (Lang.en) en.ifEmpty { de } else de.ifEmpty { en }
    }
    @Serializable data class Book(val lang: String, val units: List<Unit>) { val items get() = units.flatMap { it.items } }

    class Language(val code: String, val de: String, val en: String, val flag: String, val locale: String) { val name get() = tr(de, en) }
    val LANGUAGES = listOf(
        Language("en", "Englisch", "English", "🇬🇧", "en-GB"), Language("it", "Italienisch", "Italian", "🇮🇹", "it-IT"),
        Language("es", "Spanisch", "Spanish", "🇪🇸", "es-ES"), Language("fr", "Französisch", "French", "🇫🇷", "fr-FR"),
        Language("ru", "Russisch", "Russian", "🇷🇺", "ru-RU"), Language("ja", "Japanisch", "Japanese", "🇯🇵", "ja-JP"),
        Language("de", "Deutsch", "German", "🇩🇪", "de-DE"),
    )
    /** Nobody needs a course in the language the app speaks. */
    fun offered() = LANGUAGES.filter { it.code != if (Lang.en) "en" else "de" }
    fun language(code: String) = LANGUAGES.firstOrNull { it.code == code }
    /** "Italienisch", "italian ", "Italian – travel" → the course; null for a topic without one. */
    fun forTopic(topic: String): Language? = topic.trim().lowercase().let { t -> LANGUAGES.firstOrNull { l -> listOf(l.de, l.en).any { Regex("\\b${it.lowercase()}\\b").containsMatchIn(t) } } }

    /** What a unit is about and what you do with it in the chat afterwards; the same for every language. */
    class Theme(val id: String, val emoji: String, private val de: String, private val en: String, private val missionDe: String, private val missionEn: String, val search: String) {
        val title get() = tr(de, en)
        val mission get() = tr(missionDe, missionEn)
    }
    val THEMES = listOf(
        Theme("hello", "👋", "Hallo sagen", "Saying hello", "Begrüßt euch, fragt, wie es geht, und verabschiedet euch.", "Greet each other, ask how things are and say goodbye.", "Begrüßung greeting Aussprache pronunciation"),
        Theme("me", "🙂", "Wer bist du?", "Who are you?", "Lernt euch neu kennen: Name, Herkunft, Alter, Wohnort.", "Get to know each other from scratch: name, origin, age, home.", "Personalpronomen pronouns sein be Verben verbs"),
        Theme("food", "☕", "Essen und trinken", "Food and drink", "Bestell etwas zu trinken und zu essen und bitte um die Rechnung.", "Order something to drink and eat, then ask for the bill.", "Essen food trinken drink Artikel articles"),
        Theme("way", "🧭", "Den Weg finden", "Finding the way", "Du hast dich verlaufen. Frag nach dem Weg, bis du am Ziel bist.", "You are lost. Ask for directions until you get there.", "Präpositionen prepositions Fragen questions wo where"),
        Theme("time", "🕒", "Zeit und Tage", "Time and days", "Verabredet euch: Tag, Uhrzeit, und einer kommt zu spät.", "Arrange to meet: day, time, and one of you is late.", "Zahlen numbers Uhrzeit time Wochentage days"),
        Theme("shop", "🛍️", "Auf dem Markt", "At the market", "Kauf etwas auf dem Markt. Es ist zu teuer – verhandle.", "Buy something at the market. It costs too much – haggle.", "Adjektive adjectives Farben colours Zahlen numbers"),
        Theme("feel", "❤️", "Was du fühlst", "What you feel", "Erzählt euch, was ihr mögt und wie es euch gerade geht.", "Tell each other what you like and how you feel right now.", "Verneinung negation mögen like Pronomen pronouns"),
        Theme("past", "📖", "Gestern und morgen", "Yesterday and tomorrow", "Erzählt von gestern und macht einen Plan für morgen.", "Talk about yesterday and make a plan for tomorrow.", "Vergangenheit past tense Perfekt perfect Futur future"),
    )
    fun theme(id: String) = THEMES.firstOrNull { it.id == id } ?: THEMES.first()

    const val NEW_A_DAY = 8              // more new sentences than that don't stick
    const val REVIEW_COINS = 1           // for a sentence remembered on its day

    private val json = Json { ignoreUnknownKeys = true }
    private val books = HashMap<String, Book>()
    fun parse(text: String): Book = json.decodeFromString(Book.serializer(), text)
    fun load(ctx: Context, code: String): Book? = synchronized(books) {
        books[code] ?: runCatching { ctx.assets.open("courses/$code.json").use { parse(it.readBytes().decodeToString()) } }.getOrNull()?.also { books[code] = it }
    }

    // ---------------------------------------------------------------- memory: when a card comes back
    /** Days until a card comes back after 1, 2, 3 … right answers in a row; each success more than doubles the gap. */
    private val GAPS = longArrayOf(1, 3, 7, 16, 35, 80, 180)
    const val SOLID = 4                  // from here on a card counts as "sits"

    /** Right: one step on. Wrong: two steps back, never to zero knowledge at once, and again tomorrow at the latest. */
    fun remember(m: Memo?, right: Boolean, today: Long): Memo {
        val old = m ?: Memo()
        if (!right) return Memo((old.step - 2).coerceAtLeast(0), today + if (old.step <= 1) 0 else 1, old.slips + 1)
        // Practising ahead of time proves little: the card moves on only once it is due.
        if (m != null && old.step > 0 && old.due > today) return old
        val step = (old.step + 1).coerceAtMost(GAPS.size)
        return Memo(step, today + GAPS[step - 1], old.slips)
    }

    fun key(lang: String, item: Item) = "$lang|${item.t}"
    fun key(v: Vocab) = "w|${v.topic.lowercase()}|${v.word.lowercase()}"

    /** A thing to review: a sentence from the course or a word picked up in a chat. */
    data class Card(val key: String, val front: String, val back: String, val item: Item? = null)

    /** What is due in [lang], longest overdue first: course sentences already met, and words from chats and stories. */
    fun due(p: Profile, lang: Language, book: Book?, today: Long): List<Card> {
        val sentences = book?.units.orEmpty().flatMap { it.items }.mapNotNull { i -> key(lang.code, i).let { k -> p.memory[k]?.let { m -> m to Card(k, i.meaning, i.t, i) } } }
        val words = p.vocab.filter { forTopic(it.topic)?.code == lang.code }.distinctBy(::key).map { v -> (p.memory[key(v)] ?: Memo(0, v.at / 86_400_000L + 1)) to Card(key(v), v.meaning, v.word) }
        return (sentences + words).filter { it.first.due <= today }.sortedBy { it.first.due }.map { it.second }
    }

    // ---------------------------------------------------------------- progress
    /** Sentences met and sentences that sit. */
    fun tally(p: Profile, lang: String): Pair<Int, Int> = p.memory.filterKeys { it.startsWith("$lang|") }.values.let { ms -> ms.size to ms.count { it.step >= SOLID } }
    private fun met(p: Profile, lang: String, book: Book) = book.items.filter { key(lang, it) in p.memory }
    /** The theme the player is in: that of the first sentence they haven't met yet. */
    fun unit(p: Profile, lang: String, book: Book): Unit = book.units.firstOrNull { u -> u.items.any { key(lang, it) !in p.memory } } ?: book.units.last()

    /** One answer: the card moves in memory, the day counts, and coins come only for what was really due. */
    fun book(p: Profile, key: String, right: Boolean, today: Long): Pair<Profile, Int> {
        val old = p.memory[key]
        val (day, bonus) = Lessons.countDay(p, today)
        val due = right && (old?.due ?: today) <= today
        val first = due && (old?.step ?: 0) == 0 && (old?.slips ?: 0) == 0
        val coins = if (!due) 0 else if (first) (if (day.learnWords < Lessons.PAID_WORDS_A_DAY) Lessons.WORD_COINS else 0) else REVIEW_COINS
        return day.copy(coins = day.coins + coins, learnWords = day.learnWords + if (first) 1 else 0, memory = day.memory + (key to remember(old, right, today)),
            skills = Skills.addXp(day.skills, "Sprachkenntnisse", "lernen", if (first) 2 else if (due) 1 else 0)) to bonus + coins
    }

    /** "Bring mir Italienisch bei", "I'd like to learn Spanish": said to a companion, that is all it takes to begin. */
    fun wish(text: String): Language? {
        val t = text.lowercase()
        if (!WISH.containsMatchIn(t) || NO.containsMatchIn(t)) return null
        return forTopic(t)?.takeIf { it in offered() }
    }
    // Not \b: on a plain Java machine it doesn't know that "ü" is a letter.
    private val WISH = Regex("(?<!\\p{L})(bring(st|en)?|lehr(e|st|en)?) .{0,30}(?<!\\p{L})(bei|mir|mich|uns)(?!\\p{L})|(?<!\\p{L})(will|möchte|würde|wollen|lass|können wir|kannst du|hilf)(?!\\p{L}).{0,60}(?<!\\p{L})(lern|üb|beibring|unterricht)|" +
        "(?<!\\p{L})teach (me|us)(?!\\p{L})|(?<!\\p{L})(want|like|love|let's|lets|help|can (we|you|i))(?!\\p{L}).{0,40}(?<!\\p{L})(learn|practi[cs]e|teach)")
    private val NO = Regex("(?<!\\p{L})(nicht|nie|kein|keine|keinen|don't|dont|not|never)(?!\\p{L})")

    /**
     * The chat is the real exam: whoever uses a card in their own message has remembered it. Only cards the player
     * already met count, and only whole words or sentences – "e" inside "sera" proves nothing.
     */
    fun used(p: Profile, lang: Language, text: String, today: Long): Set<String> {
        val said = " " + plain(text, lang.code) + " "
        if (said.isBlank()) return emptySet()
        fun hit(s: String): Boolean = plain(s, lang.code).let { n -> if (lang.code == "ja") n.length >= 3 && n in said else n.length >= 3 && " $n " in said }
        return p.memory.filter { (k, m) -> m.due <= today && k.startsWith("${lang.code}|") && hit(k.substringAfter('|')) }.keys +
            p.vocab.filter { forTopic(it.topic)?.code == lang.code && hit(it.word) }.map(::key).filter { (p.memory[it]?.due ?: 0) <= today }
    }

    // ---------------------------------------------------------------- marking
    enum class Mark { RIGHT, ALMOST, WRONG }

    /** Lower case, no punctuation, one kind of apostrophe, ё = е. Accents stay: [mark] tells about them. */
    fun plain(s: String, lang: String): String {
        val t = Normalizer.normalize(s, Normalizer.Form.NFKC).lowercase().replace('’', '\'').replace('ё', 'е')
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}']+"), " ").trim()
        return if (lang == "ja") t.replace(" ", "") else t
    }
    private fun bare(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace("ß", "ss").replace("'", "").replace(" ", "")

    /** Right, almost (accents, spacing or one slip of the finger in a longer sentence) or wrong. */
    fun mark(given: String, item: Item, lang: String): Mark = mark(given, listOf(item.t, item.r.joinToString(" ")).filter { it.isNotBlank() }, lang)
    fun mark(given: String, right: List<String>, lang: String): Mark {
        val g = plain(given, lang)
        if (g.isEmpty()) return Mark.WRONG
        val rs = right.map { plain(it, lang) }
        if (g in rs) return Mark.RIGHT
        return if (rs.any { r -> bare(g) == bare(r) || (r.length >= 8 && lang != "ja" && slips(bare(g), bare(r)) <= 1) }) Mark.ALMOST else Mark.WRONG
    }
    private fun slips(a: String, b: String): Int {
        if (kotlin.math.abs(a.length - b.length) > 1) return 9
        var prev = IntArray(b.length + 1) { it }
        for (i in a.indices) { val cur = IntArray(b.length + 1); cur[0] = i + 1
            for (j in b.indices) cur[j + 1] = minOf(prev[j + 1] + 1, cur[j] + 1, prev[j] + if (a[i] == b[j]) 0 else 1); prev = cur }
        return prev[b.length]
    }
    /** Spoken answers: the phone writes digits, commas and cases as it likes, so most of the words are enough. */
    fun heard(options: List<String>, item: Item, lang: String): Mark {
        if (options.any { mark(it, item, lang) != Mark.WRONG }) return Mark.RIGHT
        val want = plain(item.t, lang).let { if (lang == "ja") it.map(Char::toString) else it.split(' ') }
        val best = options.maxOfOrNull { o -> val got = plain(o, lang).let { if (lang == "ja") it.map(Char::toString) else it.split(' ') }.toMutableList(); want.count { got.remove(it) } / want.size.toFloat() } ?: 0f
        return if (best >= 0.7f) Mark.ALMOST else Mark.WRONG
    }

    // ---------------------------------------------------------------- the card under a reply
    /**
     * What goes under the next reply. [last] = the cards of the replies before it, newest first. Every third reply is
     * free talk, an open question is never buried under another, and what is due comes before anything new.
     */
    fun nextDrill(p: Profile, lang: Language, book: Book, last: List<Drill?>, today: Long, rnd: kotlin.random.Random = kotlin.random.Random): Drill? {
        val one = last.getOrNull(0); val two = last.getOrNull(1)
        if (one != null && (two != null || (one.kind != Drill.MEET && one.right == null))) return null
        due(p, lang, book, today).firstOrNull()?.let { return ask(p, lang, it, book.items, rnd) }
        val fresh = p.memory.count { (k, m) -> k.startsWith("${lang.code}|") && ((m.step == 0 && m.due == today) || (m.step == 1 && m.due == today + 1)) }
        val item = if (fresh >= NEW_A_DAY) null else book.items.firstOrNull { key(lang.code, it) !in p.memory }
        return item?.let { Drill(lang.code, key(lang.code, it), Drill.MEET) }
    }
    /** The better a sentence sits, the less help there is: recognise, build, say, and in the end just use it. */
    private fun ask(p: Profile, lang: Language, c: Card, pool: List<Item>, rnd: kotlin.random.Random): Drill {
        val i = c.item ?: return Drill(lang.code, c.key, Drill.WRITE, front = c.front, back = c.back)
        val step = p.memory[c.key]?.step ?: 0
        return when {
            step == 0 || (step == 1 && i.w.size == 1) -> Drill(lang.code, c.key, Drill.PICK,
                (pool.map { it.meaning }.filter { !it.trimEnd('.', '!', '?').equals(i.meaning.trimEnd('.', '!', '?'), true) }.distinct().shuffled(rnd).take(2) + i.meaning).shuffled(rnd))
            step == 1 -> Drill(lang.code, c.key, Drill.BUILD, tiles(i, pool, rnd))
            step == 2 -> Drill(lang.code, c.key, Drill.SAY)
            else -> Drill(lang.code, c.key, Drill.WRITE)
        }
    }
    /** Everything that counts as the right answer; words from a chat may carry their reading in brackets: "привет (priwjet)". */
    fun answers(book: Book?, d: Drill): List<String> = (item(book, d)?.let { listOf(it.t, it.r.joinToString(" ")) } ?: listOf(d.back, d.back.substringBefore('('))).filter { it.isNotBlank() }
    /** Card and reply must belong together: a new sentence has to be in the reply, one that is asked for must not be. */
    fun fits(book: Book?, d: Drill, reply: String): Boolean {
        val there = plain(answers(book, d).firstOrNull() ?: return false, d.lang) in plain(reply, d.lang)
        return when (d.kind) { Drill.MEET -> there; Drill.BUILD, Drill.WRITE -> !there; else -> true }
    }
    fun item(book: Book?, d: Drill): Item? = book?.items?.firstOrNull { key(d.lang, it) == d.key }

    /** Tiles without the punctuation that would give the order away. */
    fun tile(w: String) = w.trim { !it.isLetterOrDigit() }
    private fun tiles(i: Item, pool: List<Item>, rnd: kotlin.random.Random): List<String> {
        val own = i.w.map(::tile)
        // Never a stray that would also make a right sentence: it must differ from every own word, whatever its case.
        val strays = pool.flatMap { it.w }.map(::tile).filter { s -> s.length > 1 && own.none { it.equals(s, true) } }.distinct().shuffled(rnd).take(if (own.size <= 2) 3 else 2)
        return (own + strays).shuffled(rnd)
    }

    /** Latin letters for Cyrillic, close to how German or English readers would say them; null where none are needed. */
    fun reading(lang: String, item: Item, index: Int): String? = when (lang) {
        "ja" -> item.r.getOrNull(index)
        "ru" -> cyrillic(tile(item.w[index]))
        else -> null
    }
    private val CYR = mapOf('а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "jo", 'ж' to "ž", 'з' to "z", 'и' to "i", 'й' to "j", 'к' to "k", 'л' to "l", 'м' to "m",
        'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "ch", 'ц' to "c", 'ч' to "č", 'ш' to "š", 'щ' to "šč", 'ъ' to "", 'ы' to "y", 'ь' to "’", 'э' to "è", 'ю' to "ju", 'я' to "ja")
    fun cyrillic(w: String) = w.lowercase().map { CYR[it] ?: it.toString() }.joinToString("")

    // ---------------------------------------------------------------- what the companion or narrator is told
    /**
     * Which sentences are safe ground, what this very reply is about ([d] = the card shown under it), and the scene to play.
     * [said] = the player's message: checked sentences close to it go along, so a wrong one isn't praised by mistake.
     */
    fun chatNote(p: Profile, lang: Language, book: Book, d: Drill?, said: String = ""): String {
        val known = met(p, lang.code, book); val unit = unit(p, lang.code, book)
        val i = d?.let { item(book, it) }; val phrase = i?.t ?: d?.back.orEmpty(); val means = i?.meaning ?: d?.front.orEmpty()
        val sure = known.filter { it.t != phrase && (p.memory[key(lang.code, it)]?.step ?: 0) >= 1 }.takeLast(16)
        val near = close(book, lang.code, said)
        return " | LEHRPLAN ${lang.de} (geprüfte Sätze; rede nie von Kurs, Karte oder Lektion). " +
            (if (near.isNotEmpty()) "PRÜFE ZUERST, was er geschrieben hat. So heißt es sicher richtig: ${near.joinToString(" / ") { "»${it.t}« = ${it.meaning}" }}. Meinte er so etwas und schrieb es mit einem anderen Verb oder einer anderen Form, ist sein Satz FALSCH: nicht loben, sondern beiläufig richtig sagen und mit <fix> melden. " else "") +
            "ROTER FADEN, wenn es sich ergibt: ${theme(unit.id).mission} HINTERGRUND, nur falls er fragt: ${unit.note} " +
            (if (sure.isNotEmpty()) "Das kennt er schon, benutze gern davon, ohne Übersetzung: ${sure.joinToString(" / ") { it.t }}. " else "") +
            when {
                d == null -> "DIESE ANTWORT: Führt einfach euer Gespräch weiter, auf ${app.velthar.ai.Prompts.LANG}. "
                d.kind == Drill.MEET -> "DIESE ANTWORT: Sag darin genau einmal wörtlich »$phrase« ($means), als Teil des Gesprächs, so dass die Lage den Sinn verrät. "
                else -> "DIESE ANTWORT: Schaff eine Lage, in der er selbst »$phrase« ($means) sagen will. Den Satz schreibst du NICHT hin, auch nicht als Beispiel, und verrätst nicht, dass du darauf wartest. "
            } + "Alles andere bleibt ${app.velthar.ai.Prompts.LANG}: KEINE weiteren neuen Wörter oder Sätze auf ${lang.de}, auch keine Grüße. "
    }

    /** Course sentences that share a telling word with what was written, but aren't it: "Sono vent'anni" → "Ho vent'anni." */
    fun close(book: Book, lang: String, said: String): List<Item> {
        val t = plain(said, lang); if (t.isEmpty()) return emptyList()
        if (book.items.any { plain(it.t, lang) == t }) return emptyList()
        fun parts(s: String) = if (lang == "ja") s.windowed(3).toSet() else s.split(' ').filter { it.length >= 4 }.toSet()
        val mine = parts(t); val all = book.items.map { it to parts(plain(it.t, lang)) }
        // A rare word tells more than a common one: "vent'anni" finds its sentence, "sono" would find ten.
        val often = all.flatMap { it.second }.groupingBy { it }.eachCount()
        return all.map { (i, ps) -> i to ps.filter { it in mine }.sumOf { 1.0 / often.getValue(it) } }
            .filter { (i, n) -> n >= 0.5 && plain(i.t, lang).let { it !in t } }.sortedByDescending { it.second }.take(3).map { it.first }
    }
    /** Does the player ask for a word? Only then may a reply add one to their vocabulary. */
    fun asks(text: String) = ASKS.containsMatchIn(text)
    private val ASKS = Regex("wie (heißt|heisst|sagt man|sage ich|sag ich)|was (heißt|heisst|bedeutet)|how do (i|you) say|what('s| is| does)|what .{0,20}mean", RegexOption.IGNORE_CASE)
}
