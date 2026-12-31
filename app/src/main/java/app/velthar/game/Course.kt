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
     * [said] = the player's message and [check] what became of it; without a check, sentences close to it go along, so a
     * wrong one isn't praised by mistake. In a [story] the people speak the language: from a list of checked sentences.
     */
    fun chatNote(p: Profile, lang: Language, book: Book, d: Drill?, said: String = "", check: Checked? = null, story: Boolean = false): String {
        val mine = app.velthar.ai.Prompts.LANG
        val known = met(p, lang.code, book); val unit = unit(p, lang.code, book)
        val i = d?.let { item(book, it) }; val phrase = i?.t ?: d?.back.orEmpty(); val means = i?.meaning ?: d?.front.orEmpty()
        val open = d != null && d.kind != Drill.MEET
        val sure = known.filter { it.t != phrase && (p.memory[key(lang.code, it)]?.step ?: 0) >= 1 }.takeLast(16)
        val near = if (check == null) close(book, lang.code, said) else emptyList()
        return " | LEHRPLAN ${lang.de} (geprüfte Sätze; rede nie von Kurs, Karte oder Lektion). " +
            when {
                check?.fix != null -> "SEIN SATZ IST GEPRÜFT: »${check.fix.said}« ist FALSCH, richtig heißt es »${check.fix.right}«. Lobe ihn nicht dafür. Sag den Satz in deiner Antwort einmal beiläufig richtig, ohne ihn zu erklären; die Korrektur zeigt die App. Kein <fix>. "
                check != null -> "SEIN SATZ IST GEPRÜFT: Was er auf ${lang.de} geschrieben hat, ist richtig. Verbessere nichts daran. Kein <fix>. "
                else -> (if (near.isNotEmpty()) "PRÜFE ZUERST, was er geschrieben hat. So heißt es sicher richtig: ${near.joinToString(" / ") { "»${it.t}« = ${it.meaning}" }}. Meinte er so etwas und schrieb es mit einem anderen Verb oder einer anderen Form, ist sein Satz FALSCH: nicht loben, sondern beiläufig richtig sagen und mit <fix> melden. " else "") +
                    Lessons.correction(lang.de)
            } +
            "ROTER FADEN, wenn es sich ergibt: ${theme(unit.id).mission} HINTERGRUND, nur falls er fragt: ${unit.note} " +
            (if (sure.isNotEmpty()) "Das kennt er schon, benutze gern davon, ohne Übersetzung: ${sure.joinToString(" / ") { it.t }}. " else "") +
            (if (story) "SÄTZE FÜR DIE LEUTE HIER, höchstens zwei pro Antwort, buchstabengetreu, die Übersetzung in Klammern dahinter: ${palette(p, lang, book).filter { !open || it.t != phrase }.joinToString(" / ") { "»${it.t}« (${it.meaning})" }}. " else "") +
            when {
                d == null -> if (story) "" else "DIESE ANTWORT: Führt einfach euer Gespräch weiter, auf $mine. "
                d.kind == Drill.MEET -> if (story) "DIESE ANTWORT: Jemand sagt darin genau einmal wörtlich »$phrase« ($means), so dass die Lage den Sinn verrät. "
                    else "DIESE ANTWORT: Sag darin genau einmal wörtlich »$phrase« ($means), als Teil des Gesprächs, so dass die Lage den Sinn verrät. "
                else -> "DIESE ANTWORT: Schaff eine Lage, in der er selbst »$phrase« ($means) sagen will. Den Satz schreibst du NICHT hin, auch nicht als Beispiel, und verrätst nicht, dass du darauf wartest. "
            } + (if (story) "Alles andere bleibt $mine: KEIN anderer Satz und kein anderes Wort auf ${lang.de}, auch wenn es passen würde. "
                else "Alles andere bleibt $mine: KEINE weiteren neuen Wörter oder Sätze auf ${lang.de}, auch keine Grüße. ") + spelled(lang, said)
    }

    /** What people in a story may say: greetings, the theme they are in, food and directions – and what the player met last. */
    private fun palette(p: Profile, lang: Language, book: Book): List<Item> {
        fun of(id: String, n: Int) = book.units.firstOrNull { it.id == id }?.items.orEmpty().take(n)
        return (of("hello", 5) + unit(p, lang.code, book).items + of("food", 4) + of("way", 5) + met(p, lang.code, book).takeLast(6)).distinctBy { it.t }
    }

    // ---------------------------------------------------------------- was that right?
    /** A message that was looked at before the reply: right ([fix] = null) or wrong. */
    data class Checked(val fix: app.velthar.data.Fix?)

    private val NATIVE_DE = ("ich du er sie es wir ihr mich dich mir dir ihm ihn uns euch mein meine dein deine der die das den dem des ein eine einen einem einer und oder aber nicht kein keine ist sind bin bist war hast habe hat haben " +
        "was wer wie wo warum wann wohin ja nein bitte danke hallo gut auch noch nur schon mal so da hier dann wenn weil dass auf in im an am zu zum zur mit von vom für aus bei nach über unter kann kannst will willst möchte muss gehe geht gehen " +
        "heute morgen gestern jetzt sehr mehr alles etwas nichts doch denn mach machen sag sagen frage zeig komm gib ok okay").split(' ').toSet()
    private val NATIVE_EN = ("i you he she it we they me him her us them my your his our their the a an and or but not no yes is are am was were be been have has had do does did what who how where why when to of in on at for with from by about can could will would should must " +
        "go going want like please thanks thank hello hi ok okay good well here there then if because that this these those just also now today yesterday tomorrow very more some any all let's don't i'm it's").split(' ').toSet()
    /** Whoever has no such keyboard writes "privet": that counts, and they see once how it is really written. */
    private fun spelled(lang: Language, said: String) = if (script(lang.code)?.containsMatchIn(said) != false || !Regex("\\p{L}{2}").containsMatchIn(said.replace(Regex("\\*[^*]*\\*"), ""))) "" else
        "Hat er ${lang.de} mit lateinischen Buchstaben geschrieben (so wie ${if (lang.code == "ru") "»privet« für »Привет«" else "»arigatou« für »ありがとう«"}), fehlt ihm nur die Tastatur: Das gilt genauso, freu dich darüber und schreib sein Wort einmal in richtiger Schrift hin. "
    /** Written as ranges: \p{IsCyrillic} and the like are only known to Java on a computer, on a phone they throw. */
    private const val CYRILLIC = "\\u0400-\\u052F"; private const val JAPANESE = "\\u3005-\\u3007\\u3041-\\u309F\\u30A0-\\u30FF\\u3400-\\u4DBF\\u4E00-\\u9FFF"
    private fun script(code: String) = when (code) { "ru" -> Regex("[$CYRILLIC]"); "ja" -> Regex("[$JAPANESE]"); else -> null }

    /** Is there anything in [lang] in this message that is worth a look? Actions in *stars* don't count. */
    fun foreign(text: String, lang: String): Boolean {
        val t = text.replace(Regex("\\*[^*]*\\*"), ". ")
        script(lang)?.let { return it.containsMatchIn(t) }
        val native = if (Lang.en) NATIVE_EN else NATIVE_DE
        return t.split(Regex("[.!?…,;:\n»«„“\"()]+")).map { c -> plain(c, lang).split(' ').filter { it.isNotEmpty() } }
            .any { ws -> ws.size >= 2 && ws.count { it in native } * 10 < ws.size * 4 }
    }
    /** Nothing but checked sentences: right without asking anyone. */
    fun certain(text: String, book: Book, lang: String): Boolean {
        val own = book.items.map { plain(it.t, lang) }.toSet()
        return lines(text).map { plain(it, lang) }.filter { it.isNotEmpty() }.let { s -> s.isNotEmpty() && s.all { it in own } }
    }
    private fun lines(text: String) = text.split(Regex("(?<=[.!?…。！？])\\s*|\n+")).map { it.trim() }.filter { it.isNotEmpty() }

    /**
     * What a proofreader is asked. Measured on 86 sentences in seven languages (2026-12-23): 39 of 40 mistakes found, none of
     * the 46 right ones touched. Naming every verb first caught the plain infinitives it had let through (2026-12-28, LiveAiTest.proofreading). Its reasons were often wrong, so they are asked for (it thinks better that way) but never shown.
     */
    fun checkPrompt(lang: Language, book: Book?, said: String): String =
        "Du bist Muttersprachler für ${lang.de} und prüfst die Chatnachricht eines Anfängers. Teile in einer anderen Sprache und *Handlungen* bleiben unverändert stehen, auch mitten im Satz; übersetze nichts. " +
            "Nur was auf ${lang.de} dasteht, prüfst du: Verb, Person, Zeit, Hilfsverb, „haben“ oder „sein“, Fall, Partikel, Artikel, Präposition, Verneinung, Wortstellung.\n" +
            "Ändere nur, was wirklich falsch ist, und so wenig wie möglich. Satzzeichen, Großschreibung, fehlende Akzente, Umgangssprache, Stil und das Geschlecht der sprechenden Person sind keine Fehler.\n" +
            "Er schreibt oft die Grundform oder die falsche Person: Prüfe bei jedem Verb, ob es zu seinem Subjekt passt. Steht es in der Grundform oder in einer anderen Person, ist es falsch, auch wenn man ihn versteht.\n" +
            "Behalte, was er sagen will, und seine Verben: nur richtig gebeugt, im Zweifel in der Gegenwart. Füge kein „müssen“, „wollen“ oder „können“ hinzu, das nicht dasteht.\n" +
            "Antworte mit genau drei Zeilen, sonst nichts:\nVERBEN: jedes Verb mit seinem Subjekt und ob die Form passt\nGRUND: ein kurzer, einfacher Satz auf Deutsch: was falsch ist und warum. Ist alles richtig: -\n" +
            "TEXT: die ganze Nachricht, richtig geschrieben. Ist alles richtig: unverändert abgeschrieben" +
            // "Sono vent'anni" was let through in 4 of 6 tries without its checked neighbour, in none of 6 with it.
            (book?.let { close(it, lang.code, said) }?.takeIf { it.isNotEmpty() }?.let { n -> "\nSo heißt es sicher richtig, aber nur, falls er genau das sagen wollte: " + n.joinToString(" / ") { "»${it.t}« = ${it.meaning}" } } ?: "")

    /** The proofreader's answer: right, wrong with a correction – or null if it can't be trusted. */
    fun parseCheck(raw: String, said: String, lang: String, book: Book?): Checked? {
        val text = Regex("TEXT:\\s*(.+)", RegexOption.DOT_MATCHES_ALL).find(raw)?.groupValues?.get(1)?.substringBefore("\n\n")?.trim()?.ifEmpty { null } ?: return null
        fun same(a: String, b: String) = bare(plain(a, lang)) == bare(plain(b, lang))   // accents and commas aren't worth a card
        // "No mistake" with a changed text: it slipped while copying ("Hier, …" is French for yesterday, not a German word to drop).
        if (same(text, said) || text.startsWith("unverändert", true) || Regex("GRUND:\\s*[-–—]?\\s*(\n|TEXT:)").containsMatchIn(raw)) return Checked(null)
        // Only the sentence that changed, if they still match up one by one.
        val a = lines(said); val b = lines(text)
        val (was, now) = if (a.size == b.size) a.zip(b).filter { (x, y) -> !same(x, y) }.let { c -> c.joinToString(" ") { it.first } to c.joinToString(" ") { it.second } } else said.trim() to text
        val w = plain(was, lang); val n = plain(now, lang)
        // Rewritten or translated instead of corrected: something of the sentence must be left, and so must every word of the player's own language.
        val keep = if (lang == "ja") w.count { it in n } / w.length.toFloat() else w.split(' ').let { ws -> val left = n.split(' ').toMutableList(); ws.count { left.remove(it) } / ws.size.toFloat() }
        val native = if (script(lang) != null) emptyList() else plain(said, lang).split(' ').filter { it.length > 3 && it in (if (Lang.en) NATIVE_EN else NATIVE_DE) }
        val whole = plain(text, lang).split(' ')
        if (keep < (if (w.split(' ').size <= 3) 0.3f else 0.4f) || n.length > w.length * 2 + 12 || native.any { it !in whole } || now.length > 300) return null
        // A checked sentence is never "corrected".
        if (book != null && certain(was, book, lang)) return Checked(null)
        val proof = book?.let { bk -> bk.items.firstOrNull { plain(it.t, lang) in n && plain(it.t, lang) !in w && it.w.size > 1 } ?: close(bk, lang, now).firstOrNull() }
        return Checked(app.velthar.data.Fix(was, now, proof?.let { tr("Geprüfter Satz dazu: ", "A checked sentence: ") + "${it.t} (${it.meaning})" }.orEmpty(), lang))
    }

    private val SPAN = Regex("\\*([^*\n]+)\\*")
    private val BEFORE = Regex("(hei(ß|ss)t|bedeutet|sagt man|sagst du|sag|sage ich|sagen|wort|wörter|means?|say|says|words?|=)\\s*[:=]?\\s*$", RegexOption.IGNORE_CASE)
    private val AFTER = Regex("^\\s*(hei(ß|ss)t|bedeutet|ist|sind|sagt man|sagst du|klingt|spricht man|means?|is|are|sounds|=)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val NO_VERB = setOf("vielleicht", "nacht", "echt", "sofort", "wort", "recht", "this", "yes", "always", "perhaps", "words", "thanks")

    /**
     * *Stars* mean an action: grey, slanted, and never read aloud. Models love them for emphasis too, most of all when they teach
     * ("*grazie* heißt *danke*"), and copy themselves once it is in the chat. So words that are said lose their stars, a word
     * that is talked about gets quotes instead, and actions stay as they are. [lang] and [book] = null for a language without a course.
     */
    fun unstar(text: String, lang: String?, book: Book?): String {
        if ('*' !in text) return text
        val code = lang.orEmpty(); val native = if (Lang.en) NATIVE_EN else NATIVE_DE
        val known = book?.items.orEmpty().flatMap { plain(it.t, code).split(' ') }.toSet()
        return SPAN.replace(text) { m ->
            val said = m.groupValues[1].trim(); val ws = plain(said, "").split(' ').filter { it.isNotEmpty() }
            if (ws.isEmpty()) return@replace m.value
            val before = text.substring(0, m.range.first).trimEnd(' '); val after = text.substring(m.range.last + 1)
            val letters = said.filter { it.isLetter() }
            // "nickt langsam", "nods slowly": what an action begins with.
            val acts = ws[0].let { it.length > 3 && it.endsWith(if (Lang.en) "s" else "t") && it !in native && it !in known && it !in NO_VERB }
            val foreign = letters.count { Character.UnicodeScript.of(it.code) != Character.UnicodeScript.LATIN } * 2 > letters.length ||
                (!acts && ws.size <= 12 && (ws.count { it in known && it !in native } * 2 >= ws.size.coerceAtLeast(2) || (ws.size == 1 && ws[0] in known && ws[0] !in native) || said.any { it in "¿¡" } ||
                    (ws.size <= 6 && letters.any { it.lowercaseChar() !in 'a'..'z' && it.lowercaseChar() !in "äöüß" })))
            val named = ws.size <= 5 && (BEFORE.containsMatchIn(before) || AFTER.containsMatchIn(after))
            // Stressed in the middle of a sentence: a letter right before it, and the sentence goes on or ends after it.
            val inside = ws.size <= 5 && !acts && before.lastOrNull()?.isLetter() == true && (after.isBlank() || after.trimStart(' ').first().let { it in ".,;:!?)–\n" || it.isLowerCase() })
            val quoted = !acts && before.lastOrNull()?.let { it in "„“\"»‚" } == true && after.firstOrNull()?.let { it in "“”\"«‘" } == true
            val called = !acts && ws.size <= 5 && said.last() in "!?"
            when {
                !foreign && !named && !(inside && ws.size <= 2) && !called && !quoted -> m.value
                quoted || before.endsWith("(") || !(named || (foreign && inside)) -> said
                else -> { val end = said.takeLastWhile { it in ".,;:" }; (if (Lang.en) "“" else "„") + said.dropLast(end.length) + (if (Lang.en) "”" else "“") + end }
            }
        }
    }

    /** Text to read aloud, cut where the language changes: checked sentences and foreign scripts are read in [lang], the rest in [own]. */
    fun voices(text: String, lang: String, own: String, book: Book?): List<Pair<String, String>> {
        val gap = "[^\\p{L}\\p{N}]+"
        val pats = listOfNotNull(when (lang) { "ru" -> "[$CYRILLIC][$CYRILLIC\\s,.!?–-]*"; "ja" -> "[$JAPANESE][$JAPANESE、。！？!?]*"; else -> null }) +
            (if (script(lang) != null) emptyList() else book?.items.orEmpty().map { i -> Regex("[\\p{L}\\p{N}]+").findAll(i.t.replace('’', '\'')).map { it.value }.joinToString(gap) }.filter { it.isNotEmpty() }
                .sortedByDescending { it.length }.map { "(?<![\\p{L}\\p{N}])$it(?![\\p{L}\\p{N}])[.!?]?" })
        if (pats.isEmpty()) return listOf(text to own)
        val out = mutableListOf<Pair<String, String>>(); var at = 0
        for (m in Regex(pats.joinToString("|"), RegexOption.IGNORE_CASE).findAll(text)) {
            if (m.range.first > at) out += text.substring(at, m.range.first) to own
            out += m.value to lang; at = m.range.last + 1
        }
        if (at < text.length) out += text.substring(at) to own
        return out.filter { (t, _) -> t.any(Char::isLetterOrDigit) }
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
