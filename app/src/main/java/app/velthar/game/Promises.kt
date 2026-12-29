package app.velthar.game

import app.velthar.data.*

/**
 * "Ich verspreche dir, dass ich heute früher schlafe": whoever was given a word keeps it in mind, asks once in a while and is glad when it was kept.
 * The phone recognises it, so it works with every model. Nobody is ever scolded for a promise that came to nothing: it is simply let go.
 */
object Promises {
    private const val I = "(?<![\\p{L}\\d])"; private const val E = "(?![\\p{L}])"
    private val GIVES = Regex("$I(?:versprech\\p{L}*|versprochen|ehrenwort|hoch und heilig|mein wort(?: darauf| drauf)?|i promise|promised|i swear(?: to you)?,? (?:that )?i(?:['’]ll| will| won['’]t)|word of honou?r|you have my word)$E", RegexOption.IGNORE_CASE)
    /** Speaking of somebody else's word, of none, or of one given long ago. */
    private val NOT = Regex("$I(?:nicht versprech\\p{L}*|nichts? versprochen|versprech\\p{L}* (?:dir |euch |ihnen )?(?:nichts?|kein\\p{L}*)|versprechen kann ich|(?:du|er|sie|ihr|man) (?:hast|hat|habt|haben)|(?:hast|hat|habt) (?:du|er|sie|ihr)|versprichst|verspricht|versprich|wie versprochen|as promised|you promised|(?:he|she|they) promised|(?:can|do|did|won)['’n ]*(?:no)?t promise|never promised|promise nothing|versprochen(?:en|e|er|es)|mich (?:\\p{L}+ )?versprochen|versprech\\p{L}* (?:ich )?mir|(?:ihm|ihr|ihnen|mein\\p{L}*|sein\\p{L}*|unser\\p{L}*) (?:\\p{L}+ ){0,2}versprochen|promised (?:my|him|her|them|his|our)|promise (?:myself|him|them))$E", RegexOption.IGNORE_CASE)
    private val MINE = Regex("$I(?:ich|wir|i|we|i'll|i’ll)$E", RegexOption.IGNORE_CASE)
    private val HELD = Regex("$I(?:versprechen|wort|promise|word)$E[^.!?]{0,24}$I(?:gehalten|eingelöst|kept)$E|$I(?:kept)$E[^.!?]{0,14}$I(?:promise|word)$E", RegexOption.IGNORE_CASE)
    private val NO = Regex("$I(?:nicht|kein\\p{L}*|nie|not|never|\\p{L}+n['’]t)$E", RegexOption.IGNORE_CASE)
    const val MOST = 6
    private const val DAY = 86_400_000L

    private fun sentences(said: String) = said.replace(Regex("\\*[^*]*\\*"), " ").replace('\n', ' ').split(Regex("(?<=[.!?…])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
    private fun bare(s: String) = GIVES.replace(s, " ").replace(Regex("[^\\p{L}\\d]+"), " ").trim().split(' ').count { it.length > 2 && !it.equals("dir", true) && !it.equals("ich", true) && !it.equals("das", true) }

    /** What the player gave their word on, in their own words; a mere "Versprochen!" takes what was said right before it. */
    fun read(said: String): String? { val all = sentences(said)
        for ((i, s) in all.withIndex()) { if (s.endsWith("?") || !GIVES.containsMatchIn(s) || NOT.containsMatchIn(s) || HELD.containsMatchIn(s)) continue
            if (bare(s) >= 2) { if (MINE.containsMatchIn(s)) return s.take(160); continue }
            val near = listOfNotNull(all.getOrNull(i - 1), all.getOrNull(i + 1)).firstOrNull { !it.endsWith("?") && MINE.containsMatchIn(it) && bare(it) >= 2 } ?: continue
            return near.take(160) }
        return null }

    private fun same(a: String, b: String): Boolean { fun w(s: String) = Regex("\\p{L}{4,}").findAll(GIVES.replace(s, " ").lowercase()).map { it.value.take(5) }.filter { it !in setOf("dass", "werde", "that", "will", "dich", "dein", "heute", "today") }.toSet()
        val x = w(a); val y = w(b); return x.isNotEmpty() && y.isNotEmpty() && (x intersect y).size * 3 >= minOf(x.size, y.size) * 2 }

    /** After a message: a new word is noted; "ich hab mein Versprechen gehalten" keeps the one that is open, if there is only one. */
    fun heard(have: List<Promise>, said: String, now: Long = System.currentTimeMillis()): List<Promise> {
        val open = have.filter { it.kept == 0L }
        if (open.size == 1 && sentences(said).any { HELD.containsMatchIn(it) && !NO.containsMatchIn(it) && !it.endsWith("?") && MINE.containsMatchIn(it) }) return have.map { if (it.kept == 0L) it.copy(kept = now) else it }
        val new = read(said) ?: return have; if (open.any { same(it.what, new) }) return have
        return have.filter { it.kept > 0 }.takeLast(12) + (open + Promise(new, now)).takeLast(MOST) }

    fun ago(p: Promise, now: Long = System.currentTimeMillis()): String = when (val d = localDay(now) - localDay(p.at)) { in Long.MIN_VALUE..0L -> tr("heute", "today"); 1L -> tr("gestern", "yesterday"); else -> tr("vor $d Tagen", "$d days ago") }

    /** Which lines of a chat carry a word that is still known: by position, so the bubble can show it. */
    fun lines(messages: List<ChatMessage>, have: List<Promise>, role: String = "user"): Map<Int, Promise> = have.mapNotNull { w -> messages.indexOfLast { it.role == role && read(it.text) == w.what }.takeIf { it >= 0 }?.let { it to w } }.toMap()

    /** The other way round: what [name] promised the player. They stand by it, and after a day they tell once what became of it. */
    fun vowNote(have: List<Promise>, name: String, now: Long = System.currentTimeMillis()): String { val open = have.filter { it.kept == 0L }.takeLast(2); if (open.isEmpty()) return ""
        return " | $name HAT DEM SPIELER SEIN WORT GEGEBEN (Sätze von $name): " + open.joinToString(" ") { "»${it.what}« (${dayAgo(it, now)})." } + " $name weiß das, widerspricht dem nicht und verspricht es nicht noch einmal." + then(open, now) +
            (open.firstOrNull { now - it.at > DAY }?.let { " Wenn das Gespräch gerade nichts Ernstes hat, erzählt $name in dieser Antwort in einem Satz geradeheraus, was aus »${it.what.take(80)}« geworden ist: erledigt oder nicht, und was dabei passiert ist, auch wenn es schiefging. Nicht nur andeuten, nicht darauf warten, dass der Spieler fragt." } ?: "") }
    fun vowTold(have: List<Promise>, now: Long = System.currentTimeMillis()): List<Promise> { val ripe = have.filter { it.kept == 0L }.takeLast(2).firstOrNull { now - it.at > DAY } ?: return have; return have.map { if (it === ripe) it.copy(kept = now, told = true) else it } }
    /** A reply was taken back: the word in it is gone, too. */
    fun unsaid(have: List<Promise>, reply: String): List<Promise> = read(reply)?.let { r -> have.filterNot { it.kept == 0L && it.what == r } } ?: have
    fun vowed(have: List<Promise>, reply: String, now: Long = System.currentTimeMillis()): List<Promise> { val new = read(reply) ?: return have; val open = have.filter { it.kept == 0L }; if (have.any { same(it.what, new) }) return have
        return have.filter { it.kept > 0 }.takeLast(6) + (open + Promise(new, now)).takeLast(3) }

    /** Around the fire a word goes to the one who is named in it, else to the one who spoke last. Animals keep no words. */
    fun whom(said: String, sitting: List<Character>, before: List<ChatMessage>): Character? { val can = sitting.filter { it.kindOf != Kind.PET && it.canDm }; if (read(said) == null) return null
        return can.firstOrNull { Regex("(?<![\\p{L}])" + Regex.escape(it.name.callName()) + "(?![\\p{L}])", RegexOption.IGNORE_CASE).containsMatchIn(said) } ?: before.lastOrNull { it.role == "assistant" }?.speaker?.let { s -> can.firstOrNull { it.name == s || it.name.callName() == s } } ?: can.singleOrNull() }

    /** For the reply: what was just kept comes first; an open one is asked about after a day, not every time. */
    fun note(have: List<Promise>, name: String, now: Long = System.currentTimeMillis()): String {
        have.lastOrNull { it.kept > 0 && !it.told }?.let { return " | WORT GEHALTEN: Der Spieler hat sein Versprechen an $name eingelöst: »${it.what}«. $name freut sich darüber auf die eigene Art, kurz und ehrlich, ohne Lobrede." }
        val open = have.filter { it.kept == 0L }.takeLast(3); if (open.isEmpty()) return ""
        val ripe = open.firstOrNull { now - it.at > DAY && now - it.asked > 3 * DAY }
        return " | DAS WORT DES SPIELERS AN $name (die Sätze sagt der Spieler über sich): " + open.joinToString(" ") { "»${it.what}« (${dayAgo(it, now)})." } + then(open, now) +
            (ripe?.let { " Die eine Frage dieser Antwort gilt »${it.what.take(80)}«: Hat es geklappt? Beiläufig, freundlich, in der Art von $name. Nur wenn das Gespräch gerade ernst ist, lass sie weg." } ?: " Nicht von selbst danach fragen.") + " Nie mahnen, nie Schuldgefühle machen; ist nichts daraus geworden, ist das in Ordnung." }
    /** "Heute" in an old sentence is not today. */
    private fun then(open: List<Promise>, now: Long) = if (open.any { localDay(now) > localDay(it.at) && Regex("(?<!\\p{L})(heute|morgen|today|tonight|tomorrow)(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(it.what) }) " »Heute« und »morgen« darin meinen die Tage von damals, sie sind vorbei." else ""
    private fun dayAgo(p: Promise, now: Long) = when (val d = localDay(now) - localDay(p.at)) { in Long.MIN_VALUE..0L -> "heute"; 1L -> "gestern"; else -> "vor $d Tagen" }

    /** After the reply: what it was told is not told again, and the one asked about has rest for some days. */
    fun told(have: List<Promise>, now: Long = System.currentTimeMillis()): List<Promise> {
        if (have.any { it.kept > 0 && !it.told }) return have.map { if (it.kept > 0) it.copy(told = true) else it }
        val ripe = have.filter { it.kept == 0L }.takeLast(3).firstOrNull { now - it.at > DAY && now - it.asked > 3 * DAY } ?: return have
        return have.map { if (it === ripe) it.copy(asked = now) else it } }

    /** For the adventure: what was talked about in private lately, in the player's words, and what they promised. */
    fun forTale(c: Character, p: Profile, now: Long = System.currentTimeMillis()): String {
        if (c.kindOf == Kind.PET) return ""
        val busy = p.lesson?.charId == c.id || p.lifeBook?.let { it.listening && it.keeper == c.id } == true      // vocabulary and receipts are no talk
        val said = if (busy) emptyList() else p.chats.firstOrNull { it.characterId == c.id }?.messages.orEmpty().filter { it.role == "user" && it.paper == null && !it.text.startsWith("(") && it.text.length > 14 && now - it.time < 14 * DAY && app.velthar.ai.Prompts.safetyNote(it.text, p.filters.safeword).isEmpty() }.takeLast(3)
        val open = c.promises.filter { it.kept == 0L }.takeLast(2)
        return (if (said.isEmpty()) "" else "- Zuletzt sagte der Spieler ihr/ihm im Privaten: " + said.joinToString(" ") { "»${it.text.replace(Regex("\\s+"), " ").trim().take(130)}«" } + "\n") +
            (if (open.isEmpty()) "" else "- Der Spieler gab ${c.name} sein Wort: " + open.joinToString(" ") { "»${it.what}«" } + "\n") }
}
