package app.velthar.ai

import app.velthar.data.callName
import app.velthar.data.Character

private val SPOKEN = Regex("„[^“”\"„]{1,800}[“”\"]|»[^«»]{1,800}«|“[^”“]{1,800}”|(?<![\\p{L}\\d])\"[^\"\\n]{1,800}\"")
/** Where somebody speaks in [text]. [opened]: the first quotation mark stands before the text. */
internal fun spokenIn(text: String, opened: Boolean = false): List<IntRange> {
    val first = if (opened) text.indexOfFirst { it in "“”\"«" }.takeIf { it >= 0 } else null
    return listOfNotNull(first?.let { 0..it }) + SPOKEN.findAll(text, first?.plus(1) ?: 0).map { it.range }
}

/**
 * A page read with parts: the narrator tells, and whoever speaks in it speaks with their own voice.
 * Who says a line is read from the words around it. Where that stays open the narrator reads it: a missing voice disturbs less than a wrong one.
 */
object RadioPlay {
    /** Somebody who may speak: [female] null = unknown, [about] what is known about them (it often tells). */
    data class Role(val name: String, val voice: NaturalVoice.Speaker? = null, val female: Boolean? = voice?.female, val who: Character? = null, val alias: List<String> = emptyList())
    /** A piece of the page; [role] null = the narrator. [page]: the message it stands in, when several are read in a row. */
    data class Line(val text: String, val role: Role?, val page: String? = null)

    private const val SAID = "sag|frag|flüster|murmel|ruf|rief|antwort|entgegn|erwider|meint|knurr|brumm|zisch|lach|kicher|seufz|schrei|schrie|brüll|raun|erklär|befiehl|befahl|stammel|stotter|spott|grins|lächel|krächz|hauch|wispel|wisper|sprach|spricht|warn|bemerk|fügt|fährt|fuhr|gesteht|gibt|gab|verkünd|droh|bitt|bat|" +
        "say|said|ask|whisper|mutter|call|repl|answer|growl|hiss|laugh|giggle|sigh|shout|yell|murmur|explain|order|stammer|grin|smile|croak|warn|add|remark|admit|announce|beg|snap"
    private val VERB = Regex("^(?:$SAID)\\p{L}*$", RegexOption.IGNORE_CASE)
    private val HE = setOf("er", "he"); private val SHE = setOf("sie", "she")
    private val NOBODY = setOf("ich", "du", "wir", "ihr", "es", "sie", "er", "stimme", "voice", "worte", "wort", "words", "lächeln", "blick", "smile", "grinsen", "mal", "moment")

    /** A steady voice for somebody without one: by the name, of the right kind, never one that already belongs to somebody in the scene. */
    fun voiceOf(name: String, female: Boolean?, taken: Set<String>): NaturalVoice.Speaker {
        val fit = NaturalVoice.VOICES.filter { female == null || it.female == female }; val free = fit.filter { it.id !in taken }.ifEmpty { fit }
        return free[Math.floorMod(name.lowercase().hashCode(), free.size)]
    }
    private val WOMAN = Regex("\\b(?:frau|dame|mutter|tante|schwester|tochter|witwe|königin|hexe|magd|großmutter|oma|alte frau|sie|ihre?r?|woman|lady|mother|aunt|sister|daughter|widow|queen|witch|maid|grandmother|she|her)\\b|\\p{Lu}\\p{Ll}{3,}in\\b")
    private val MAN = Regex("\\b(?:mann|herr|vater|onkel|bruder|sohn|witwer|könig|knecht|großvater|opa|er|sein[er]?|man|sir|father|uncle|brother|son|king|grandfather|he|his)\\b")
    /** What a description or a name says about how somebody sounds. */
    fun female(name: String, about: String = ""): Boolean? { val t = "$name, ${about}"
        val w = WOMAN.findAll(t).count(); val m = MAN.findAll(t.lowercase()).count(); if (w != m) return w > m
        return Regex("(?:a|ie|elle|ette|ild|run|gard)$").containsMatchIn(name.callName().lowercase()).takeIf { it } }

    /** "Zöllnerin am Torhaus" is also called "die Zöllnerin". */
    fun aliasOf(about: String): List<String> = if (app.velthar.data.Lang.en) emptyList() else Regex("\\p{Lu}\\p{Ll}{3,}").find(about.substringBefore(',').substringBefore(';'))?.value?.takeIf { it.lowercase() !in NOBODY && PERSON.matches(it) || it.endsWith("in") || it.endsWith("er") }?.let(::listOf).orEmpty()
    /** Is [word] what one calls a person (a trade, a rank, a kind of people)? */
    fun isPerson(word: String) = PERSON.matches(word)
    private val PERSON = Regex("(?i)(?:.*(?:mann|frau|wirt|händler|wache|wächter|schmied|bauer|bäuer|kutscher|bettler|priester|mönch|soldat|hauptmann|bote|reiter|zöllner|fischer|müller|bäcker|jäger|ritter|magier|hexer?|richter|diener|knecht|magd|krieger|seemann|kapitän|matrose|dieb|räuber|gnom|zwerg|troll|kobold|geist|dämon|alte|fremde|greis|gastwirt|keeper|guard|smith|farmer|merchant|priest|soldier|woman|man|stranger|innkeeper|captain|sailor|thief|dwarf|goblin|ghost|hunter)(?:in|r|n)?)")
    private val SOMEONE = Regex("(?<!\\p{L})(der|die|das|ein|eine|the|an?)\\s+((?:\\p{L}+\\s+){0,2}\\p{L}{3,})", RegexOption.IGNORE_CASE)
    /** Who is meant after the article: "Der Wirt ruft von unten" means the innkeeper, not "von". Past the first noun it is about something else. */
    private fun meant(words: String): String? { val w = words.split(Regex("\\s+")); val noun = w.indexOfFirst { it[0].isUpperCase() }; return (if (noun < 0) w else w.subList(noun, noun + 1)).firstOrNull { PERSON.matches(it) } }

    /** Breaks [page] into who says what. [known] are the people of the story; others get a voice from how the page calls them. */
    fun cast(page: String, known: List<Role>, narrator: NaturalVoice.Speaker = NaturalVoice.voiceFor(null)): List<Line> {
        val out = mutableListOf<Line>(); val taken = known.mapNotNull { it.voice?.id }.toSet() + narrator.id
        val people = known.map { r -> if (r.voice != null) r else r.copy(voice = voiceOf(r.name, r.female, taken)) }.toMutableList()
        fun words(r: Role) = app.velthar.game.Met.calls(r.name) + r.alias
        fun at(t: String, r: Role): Int = words(r).mapNotNull { Regex("(?<!\\p{L})" + Regex.escape(it) + "(?!\\p{L}{2})", RegexOption.IGNORE_CASE).find(t)?.range?.first }.minOrNull() ?: -1
        fun named(t: String): List<Role> = people.map { it to at(t, it) }.filter { it.second >= 0 }.sortedBy { it.second }.map { it.first }
        for (par in page.replace("*", "").split(Regex("\\n+"))) {
            val quotes = spokenIn(par); var from = 0; var last: Role? = null
            quotes.forEachIndexed { i, q ->
                val before = par.substring(from, q.first); val rest = par.substring(q.last + 1, quotes.getOrNull(i + 1)?.first ?: par.length)
                val stop = Regex("[.!?…:;](?=\\s|$)").find(rest)?.range?.first ?: rest.length; val tail = rest.substring(0, stop); val tag = tail.trimStart(' ', ',')
                val first = tag.split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
                // "…", sagt Hedda / "…," Hedda says: the plainest sign there is.
                val told = first.isNotEmpty() && (VERB.matches(first[0]) || !par[q.last - 1].let { it in ".!?…" } && first.take(4).any { VERB.matches(it) } || first.getOrNull(1)?.let { VERB.matches(it) } == true && first[0].lowercase() in HE + SHE)
                fun pronoun(ws: List<String>): Role? { val she = ws.any { it.lowercase() in SHE }; val he = ws.any { it.lowercase() in HE }; if (she == he) return null
                    val ok = { r: Role -> r.female == null || r.female == she }; return last?.takeIf(ok) ?: named(par.substring(0, q.first)).lastOrNull(ok) ?: out.asReversed().firstNotNullOfOrNull { it.role }?.takeIf(ok) }
                fun figure(t: String): Role? = SOMEONE.findAll(t).firstNotNullOfOrNull { m -> meant(m.groupValues[2])?.let { m to it } }?.let { (m, n) -> people.firstOrNull { it.name == n } ?: run {
                    val f = when { n.lowercase().endsWith("in") || n.lowercase().endsWith("frau") || n.lowercase().endsWith("woman") || m.groupValues[1].lowercase() in setOf("die", "eine") -> true; m.groupValues[1].lowercase() in setOf("the", "a", "an") -> female(n); else -> false }
                    Role(n, voiceOf(n, f, taken), f).also { people += it } } }
                fun stranger(): Role? { val v = first.indexOfFirst { VERB.matches(it) }; if (v < 0) return null
                    val around = first.drop(v + 1).takeWhile { !it.endsWith(";") }.take(4) + first.take(v)
                    val art = around.firstOrNull { it.lowercase() in setOf("der", "die", "das", "the", "ein", "eine") }?.lowercase()
                    val n = around.firstOrNull { it[0].isUpperCase() && it.length > 2 && it.lowercase() !in NOBODY } ?: return null
                    val f = when (art) { "die", "eine" -> true; "der" -> false; else -> female(n) }
                    return Role(n, voiceOf(n, f, taken), f).also { people += it } }
                val called = named(par.substring(q.first, q.last)); fun Role?.notCalled() = this?.takeIf { it !in called }   // "Zwei Krüge, Hedda!" is not said by Hedda
                val lead = before.trim().split(Regex("(?<=[.!?…])\\s+")).lastOrNull().orEmpty()
                val who = (if (told) named(tail).firstOrNull() ?: pronoun(first.take(5)) ?: stranger() ?: (if (first.any { it.lowercase() in HE + SHE }) figure(before) else null) else null)
                    ?: (if (told) null else named(lead).let { n -> if (lead.endsWith(":")) n.firstOrNull() else n.firstOrNull { at(lead, it) < 25 } })
                    ?: (if (!told && lead.isNotEmpty()) pronoun(lead.split(Regex("[\\s,]+")).take(2)) else null)
                    ?: (if (!told && lead.isNotEmpty()) figure(lead.take(60)) else null)
                    ?: (if (!told && before.isBlank() && i > 0) last.notCalled() else null)
                    ?: (if (!told) named(tail).firstOrNull { r -> r !in called && at(tail, r) < 6 && words(r).any { w -> Regex("(?<!\\p{L})" + Regex.escape(w) + "(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(tail.take(40)) } } else null)
                    ?: (if (i > 0 && !told && named(before).isEmpty()) last.notCalled() else null)
                add(out, before, null); add(out, par.substring(q.first + 1, q.last), who); if (who != null) last = who
                // "sagt sie" is heard from the voice itself, as in a radio play. Anything that tells more stays.
                from = q.last + 1 + (if (who != null && told && first.size <= 2) stop + (if (stop < rest.length) 1 else 0) else 0)
            }
            add(out, par.substring(from.coerceAtMost(par.length)), null)
        }
        return out
    }
    /** Words shown without what stood around them: English ends "Then we swim," with a comma. */
    fun whole(t: String) = t.trimEnd().replace(Regex(",([”“\"»«]?)$"), ".$1")
    private fun add(out: MutableList<Line>, t: String, r: Role?) { val s = t.trim().trimStart(',', '.', ';', ' '); if (s.none(Char::isLetterOrDigit)) return
        val o = out.lastOrNull(); if (o != null && o.role == r) out[out.size - 1] = o.copy(text = o.text + (if (r != null && o.text.last().isLetterOrDigit() && s[0].isUpperCase()) ". " else " ") + s) else out += Line(s, r) }
}
