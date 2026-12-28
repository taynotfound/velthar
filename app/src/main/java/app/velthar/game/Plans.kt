package app.velthar.game

import app.velthar.data.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * "Am Samstag fahre ich zu Lena": a companion keeps the day, wishes you something for it and asks afterwards how it went.
 * The day is worked out here – models are bad at calendars – and they are told only what is due right now.
 */
object Plans {
    private const val I = "(?<![\\p{L}\\d])"; private const val E = "(?![\\p{L}])"
    private val DAYS = listOf("montag|monday", "dienstag|tuesday", "mittwoch|wednesday", "donnerstag|thursday", "freitag|friday", "samstag|sonnabend|saturday", "sonntag|sunday")
    private val WEEKDAY = DAYS.map { Regex("$I(?:am|bis|ab|kommenden|nächsten|diesen|on|next|this|by)\\s+(?:(?:kommenden|nächsten|diesen|next|this)\\s+)?(?:$it)(?:abend|morgen|mittag|nachmittag|vormittag|nacht)?$E", RegexOption.IGNORE_CASE) }
    private val TOMORROW = Regex("(?<!guten |am |heute |jeden |diesen |gestern |schönen )(?<![\\p{L}\\d])(?:morgen|tomorrow)$E", RegexOption.IGNORE_CASE)
    private val AFTER = Regex("$I(?:übermorgen|(?:the )?day after tomorrow)$E", RegexOption.IGNORE_CASE)
    private val COUNT = Regex("${I}in\\s+(\\d{1,2}|einem|einer|zwei|drei|vier|fünf|sechs|sieben|zehn|a|one|two|three|four|five|six|seven|ten)\\s+(tag|tagen|woche|wochen|day|days|week|weeks)$E", RegexOption.IGNORE_CASE)
    private val NUMBERS = mapOf("einem" to 1, "einer" to 1, "a" to 1, "one" to 1, "zwei" to 2, "two" to 2, "drei" to 3, "three" to 3, "vier" to 4, "four" to 4, "fünf" to 5, "five" to 5, "sechs" to 6, "six" to 6, "sieben" to 7, "seven" to 7, "zehn" to 10, "ten" to 10)
    private val MONTHS = listOf("januar|january|jan", "februar|february|feb", "märz|march", "april", "mai|may", "juni|june", "juli|july", "august|aug", "september|sept", "oktober|october", "november|nov", "dezember|december|dez")
    private val DATE = Regex("${I}am\\s+(\\d{1,2})\\.\\s*(?:(\\d{1,2})(?:\\.|$E)|(${MONTHS.joinToString("|")})$E)", RegexOption.IGNORE_CASE)
    private val DATE_EN = Regex("${I}on\\s+(?:(${MONTHS.joinToString("|")})\\s+(\\d{1,2})|(?:the\\s+)?(\\d{1,2})(?:st|nd|rd|th)?\\s+(?:of\\s+)?(${MONTHS.joinToString("|")}))", RegexOption.IGNORE_CASE)
    private val MINE = Regex("$I(ich|wir|mein\\p{L}*|mir|mich|uns|unser\\p{L}*|i|i'm|i’m|we|my|me|our)$E", RegexOption.IGNORE_CASE)
    private val PAST = Regex("$I(war|waren|hatte|hatten|gestern|letzt\\p{L}*|vorig\\p{L}*|was|were|had|yesterday|last|jeden|immer|every|always)$E", RegexOption.IGNORE_CASE)
    private val OFF = Regex("$I(nicht|kein\\p{L}*|abgesagt|verschoben|fällt|ausgefallen|not|no|cancelled|canceled|off|\\p{L}+n['’]t)$E", RegexOption.IGNORE_CASE)
    private val MORE = Regex("^(sie|er|es|die|der|das|da|dort|dann|she|he|it|that|there)$E", RegexOption.IGNORE_CASE)

    /** The day a sentence speaks of, seen from [today]; null = none or none that lies ahead. */
    fun dayIn(s: String, today: LocalDate): LocalDate? {
        fun date(d: Int, m: Int) = runCatching { LocalDate.of(today.year, m, d).let { if (it.isBefore(today)) it.plusYears(1) else it } }.getOrNull()
        fun month(n: String) = MONTHS.indexOfFirst { n.lowercase() in it.split('|') } + 1
        AFTER.find(s)?.let { return today.plusDays(2) }
        DATE.find(s)?.let { m -> return date(m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: month(m.groupValues[3])) }
        DATE_EN.find(s)?.let { m -> val v = m.groupValues; return if (v[1].isNotEmpty()) date(v[2].toInt(), month(v[1])) else date(v[3].toInt(), month(v[4])) }
        COUNT.find(s)?.let { m -> val n = m.groupValues[1].let { it.toIntOrNull() ?: NUMBERS[it.lowercase()] ?: return null }; return today.plusDays(n.toLong() * if (m.groupValues[2].lowercase().let { it.startsWith("woche") || it.startsWith("week") }) 7 else 1) }
        WEEKDAY.forEachIndexed { i, r -> if (r.containsMatchIn(s)) return today.with(TemporalAdjusters.next(DayOfWeek.of(i + 1))) }
        return if (TOMORROW.containsMatchIn(s)) today.plusDays(1) else null }

    private fun sentences(said: String) = said.replace(Regex("\\*[^*]*\\*"), " ").replace('\n', ' ').split(Regex("(?<=[.!?…])\\s+(?=\\p{Lu}|\\p{Ll})")).map { it.trim() }.filter { it.isNotEmpty() }
        // "am 5. Januar" is one date, not two sentences.
        .fold(listOf<String>()) { l, s -> if (l.isNotEmpty() && Regex("(^|[\\s.])\\d{1,2}\\.$").containsMatchIn(l.last())) l.dropLast(1) + (l.last() + " " + s) else l + s }

    /** What the player has ahead, in their own words; null when there is nothing with a day to it. */
    fun read(said: String, today: Long, now: Long = System.currentTimeMillis()): Plan? { val t = LocalDate.ofEpochDay(today); val all = sentences(said)
        for ((i, s) in all.withIndex()) { if (s.endsWith("?") || s.split(' ').size < 4 || !MINE.containsMatchIn(s) || PAST.containsMatchIn(s) || OFF.containsMatchIn(s)) continue
            val day = dayIn(s, t)?.toEpochDay() ?: continue; if (day - today !in 1..120) continue
            val more = all.getOrNull(i + 1)?.takeIf { MORE.containsMatchIn(it) && !it.endsWith("?") && s.length + it.length < 170 }
            return Plan(day, (s + more?.let { " $it" }.orEmpty()).take(180), now, wished = day - today <= 1) }
        return null }

    /** [read], and what is off: "Samstag fällt aus" drops what was planned for that day. */
    fun heard(plans: List<Plan>, said: String, today: Long, now: Long = System.currentTimeMillis()): List<Plan> { val t = LocalDate.ofEpochDay(today); val kept = plans.filter { today - it.day <= KEEP }
        val off = sentences(said).filter { OFF.containsMatchIn(it) && !it.endsWith("?") }.mapNotNull { dayIn(it, t) ?: dayIn("am $it", t) }.map { it.toEpochDay() }.toSet()
        val left = kept.filterNot { it.day in off }; val new = read(said, today, now) ?: return left
        return if (left.any { it.day == new.day && it.what.equals(new.what, true) }) left else (left.filterNot { it.day == new.day && alike(it.what, new.what) } + new).sortedBy { it.day }.takeLast(MOST) }

    /** The same thing told again, perhaps corrected: half of its words are the same. */
    private fun alike(a: String, b: String): Boolean { val w = { s: String -> Regex("\\p{L}{4,}").findAll(timeless(s).lowercase()).map { it.value }.toSet() }; val x = w(a); val y = w(b); return x.isNotEmpty() && (x intersect y).size * 2 >= minOf(x.size, y.size) }
    /** To be asked about: over since yesterday or a little longer. */
    fun over(plans: List<Plan>, today: Long) = plans.firstOrNull { !it.asked && today - it.day in 1..KEEP }
    /** To be wished something for: today or tomorrow. */
    fun near(plans: List<Plan>, today: Long) = plans.firstOrNull { !it.wished && it.day - today in 0..1 }

    fun day(p: Plan, today: Long): String { val d = LocalDate.ofEpochDay(p.day); val name = d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, if (Lang.en) java.util.Locale.ENGLISH else java.util.Locale.GERMAN)
        return when (val n = p.day - today) { 0L -> tr("heute", "today"); 1L -> tr("morgen", "tomorrow"); 2L -> tr("übermorgen", "in two days"); -1L -> tr("gestern", "yesterday"); -2L -> tr("vorgestern", "two days ago"); in 3L..6L -> tr("am $name", "on $name"); in -6L..-3L -> tr("letzten $name", "last $name")
            else -> if (n > 0) tr("in $n Tagen", "in $n days") else tr("vor ${-n} Tagen", "${-n} days ago") } }

    /** Their words without the "in three days" of back then: a day later it would be wrong. */
    internal fun timeless(what: String, day: String = "…") = (listOf(AFTER, DATE, DATE_EN, COUNT) + WEEKDAY + TOMORROW).fold(what) { t, r -> r.replace(t) { "\u0001" } }.replace("\u0001", day)
    /** For showing: "Tomorrow I have the talk" would be wrong a day later, so the day is put as it is seen [today]. */
    fun quoted(p: Plan, today: Long) = timeless(p.what, day(p, today)).replaceFirstChar { it.uppercase() }.let { if (it.length <= 90) it else it.take(90).substringBeforeLast(' ') + " …" }
    private val ASKS = Regex("$I(weißt du noch|wann|vorhab\\p{L}*|vor habe|ansteht|steh\\p{L}* an|plan|pläne|termin\\p{L}*|kalender|remember|when|plans?|coming up)$E", RegexOption.IGNORE_CASE)
    private fun touches(p: Plan, said: String) = ASKS.containsMatchIn(said) || Regex("\\p{L}{5,}").findAll(p.what.lowercase()).any { it.value !in SMALL && said.contains(it.value, true) }
    private val SMALL = setOf("meine", "meiner", "meinem", "meinen", "morgen", "einen", "einem", "einer", "werde", "möchte", "there", "going")

    /** What a companion is told this turn: what is due, and anything further off only if the player [said] something that touches it. */
    fun note(plans: List<Plan>, today: Long, said: String = ""): String { val over = over(plans, today); val near = near(plans, today).takeIf { over == null }
        val known = plans.filter { it !== over && it !== near && it.day - today in 0..120 && touches(it, said) }.take(3)
        if (over == null && near == null && known.isEmpty()) return ""
        fun line(p: Plan) = "${day(p, today)}: »${timeless(p.what)}«"
        return " | KALENDER DES SPIELERS (Tage vom Handy berechnet, sie stimmen; echtes Leben, kein Spiel). " +
            (over?.let { "Das war ${line(it)}. Frag in dieser Antwort nach, wie es war – es sei denn, er erzählt es gerade selbst oder braucht dich für etwas Ernstes. " + plainly(it) } ?: "") +
            (near?.let { "Das ist ${line(it)}. Gib ihm in einem Satz etwas Passendes dafür mit, je nachdem Glück, Mut, Freude oder Trost. " + plainly(it) } ?: "") +
            (if (known.isEmpty()) "" else "Was noch ansteht: ${known.joinToString("; ") { line(it) }}. ") }

    private fun plainly(p: Plan) = if (p.tries == 0) "" else "Beim letzten Mal kam es nicht zur Sprache: Sag diesmal in einfachen Worten, worum es geht. "

    /** After the reply: what they were told to bring up counts as brought up once they really [said] it. Hinting twice is enough too, they don't nag. */
    fun told(plans: List<Plan>, today: Long, said: String): List<Plan> { val over = over(plans, today); val near = near(plans, today).takeIf { over == null }
        return plans.map { p -> when { p !== over && p !== near -> p; !mentions(p, said, today) && p.tries < 1 -> p.copy(tries = p.tries + 1); p === over -> p.copy(asked = true, wished = true, tries = 0); else -> p.copy(wished = true, tries = 0) } } }
    private val DAYWORD = Regex("$I(gestern|vorgestern|morgen|heute|yesterday|tomorrow|today|wie (?:war|lief|ist)\\p{L}*|how (?:was|did|were))(?![\\p{L}])", RegexOption.IGNORE_CASE)
    /** Their words for it need not be the player's: one of its words, or its day in the same breath as "you". */
    internal fun mentions(p: Plan, said: String, today: Long): Boolean { val spoken = said.replace(Regex("\\*[^*]*\\*"), " ")
        if (Regex("\\p{L}{4,}").findAll(timeless(p.what).lowercase()).map { it.value }.filter { it !in SMALL && it !in DULL }.any { w -> Regex("(?<!\\p{L})" + Regex.escape(w.take(6)), RegexOption.IGNORE_CASE).containsMatchIn(spoken) }) return true
        return spoken.split(Regex("(?<=[.!?…])\\s+")).any { s -> DAYWORD.containsMatchIn(s) && Regex("$I(du|dir|dich|dein\\p{L}*|you|your|es|it|'s|’s|war's|war’s|lief's)$E", RegexOption.IGNORE_CASE).containsMatchIn(s) && (p.day < today || !s.trim().endsWith("?")) } }
    private val DULL = setOf("habe", "haben", "wird", "werden", "muss", "fahr", "fahre", "gehe", "mich", "wieder", "dann", "noch", "eine", "nach", "have", "with", "will", "that", "this", "mein", "kommt", "geht", "visiting")

    /** The line of a notification; plain enough for a birthday as well as for a funeral. */
    fun ping(plans: List<Plan>, today: Long): String? = plans.firstOrNull { !it.asked && today - it.day == 1L }?.let { tr("Ich habe gestern an dich gedacht. Wie war es? „${quoted(it, today)}“", "I thought of you yesterday. How was it? “${quoted(it, today)}”") }
        ?: plans.firstOrNull { it.day == today }?.let { tr("Heute ist der Tag. Ich denk an dich. „${quoted(it, today)}“", "Today is the day. I'm thinking of you. “${quoted(it, today)}”") }

    /** One calendar for a round: a day somebody has asked about already is asked about. */
    fun shared(all: List<List<Plan>>): List<Plan> = all.flatten().groupBy { it.day to it.what.lowercase() }.values.map { same -> same.first().copy(asked = same.any { it.asked }, wished = same.any { it.wished }) }.sortedBy { it.day }

    /** Who may write about it: nobody without words, nobody who doesn't text yet; once one of them asked, the others leave it. */
    fun callers(all: List<Character>): List<Character> { val asked = all.flatMap { it.plans }.filter { it.asked }.map { it.day to it.what.lowercase() }.toSet()
        return all.filter { !it.isPlayer && !it.dead && !it.dmLocked && it.kindOf != Kind.PET }.sortedByDescending { it.affection }.map { c -> c.copy(plans = c.plans.filterNot { !it.asked && (it.day to it.what.lowercase()) in asked }) } }

    private const val KEEP = 10L; private const val MOST = 12
}
