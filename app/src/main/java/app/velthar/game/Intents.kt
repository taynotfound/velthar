package app.velthar.game

import app.velthar.data.*

/**
 * "Morgen gehe ich zum Nordgrat": what somebody means to do, said in passing. No promise, but they have a life, so the next day it has happened
 * (or gone wrong), and they tell it once. One thing at a time; the phone recognises it, so it works with every model.
 */
object Intents {
    private const val DO = "werde|will|wollte|muss|möchte|gehe|geh|reite|fahre|breche|besuche|hole|bringe|treffe|suche|kontrolliere|repariere|baue|backe|verkaufe|hab(?:e)? ich vor"
    private val WHEN = Regex("(?<!\\p{L})(übermorgen|morgen(?: (?:früh|abend|mittag|nachmittag|vormittag|nacht))?|the day after tomorrow|tomorrow)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val MINE = Regex("(?<!\\p{L})(?:(?:$DO) (?:ich|wir)|(?:ich|wir) (?:$DO)|(?:werden|wollen|müssen|gehen|reiten|brechen) wir|(?:i|we)(?:['’]ll| will| am going to|['’]m going to| have to| want to| need to| plan to))(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** The morning as such, a mood, a doubt, somebody else's plan. */
    private val NOT = Regex("(?<!\\p{L})(?:(?:am|der|den|dem|des|bis|guten|jeden|diesen|dieser|kein\\p{L}*|von|einem|im) morgen|nicht|nie|vielleicht|wünschte|würde|könnte|hätte|wenn|falls|bereuen|vergessen|vermissen|aufwachen|schlafen|not|never|maybe|might|if|wish|regret|forget|wake up|sleep|won['’]t|don['’]t)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private const val HOUR = 3_600_000L

    /** What they mean to do, in their own words; null if nothing of the kind was said. */
    fun read(reply: String): String? = reply.replace(Regex("\\*[^*]*\\*"), " ").replace('\n', ' ').split(Regex("(?<=[.!?…])\\s+")).map { it.trim().trim('"', '„', '“', '”', '»', '«', ' ') }
        .firstOrNull { it.length in 28..220 && !it.endsWith("?") && WHEN.containsMatchIn(it) && MINE.containsMatchIn(it) && !NOT.containsMatchIn(it) && !Grown.youngWords(it) }
    private fun day(e: Promise): Long = localDay(e.at) + if (Regex("übermorgen|day after", RegexOption.IGNORE_CASE).containsMatchIn(e.what)) 2 else 1

    /** After an answer: the newest plan replaces the one before; one that was just told is done with. [told] = [note] asked for it. */
    fun after(have: List<Promise>, reply: String, told: Boolean, now: Long = System.currentTimeMillis()): List<Promise> { val left = if (told) emptyList() else have.filter { localDay(now) - day(it) <= 5 }; return read(reply)?.let { listOf(Promise(it, now)) } ?: left }
    fun unsaid(have: List<Promise>, reply: String) = read(reply)?.let { r -> have.filterNot { it.what == r } } ?: have

    private fun dayOf(m: ChatMessage) = m.place?.time?.let { Regex("(?:Tag|Day)\\s+(\\d+)", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1)?.toIntOrNull() }
    /** In an adventure: the days are those of the tale, and all is read off its pages. Told on the page after the first one of the new day. */
    fun tale(s: Story, action: String): String { if (s.learn.isNotBlank() || s.coup != null || s.ending != null || Dreams.isDream(s) || action.startsWith("(")) return ""
        val pages = s.messages.filter { it.role == "assistant" }; val today = pages.lastOrNull()?.let(::dayOf) ?: return ""
        val said = pages.dropLast(1).mapNotNull { m -> val d = dayOf(m) ?: return@mapNotNull null; val plan = Regex("[»„“\"]([^»«„“”\"]+)[«“”\"]").findAll(m.text).firstNotNullOfOrNull { read(it.groupValues[1]) } ?: return@mapNotNull null; Triple(m, plan, d + if (Regex("übermorgen|day after", RegexOption.IGNORE_CASE).containsMatchIn(plan)) 2 else 1) }.lastOrNull { it.third <= today } ?: return ""
        val since = pages.count { (dayOf(it) ?: 0) >= said.third }; if (since != 1 || today - said.third > 2) return ""
        return " | VORHABEN: An Tag ${dayOf(said.first)} sagte eine Figur: »${said.second}« Der Tag, den sie meinte, ist " + (if (today == said.third) "heute" else "vorbei") + ". Ist das noch nicht geschehen, kommt es in dieser Szene vor: Sie tut es, hat es getan, oder etwas kam dazwischen, und sie sagt in einem Satz, was. Ist es längst erzählt oder sinnlos geworden, lass es weg." }

    private fun ripe(have: List<Promise>, now: Long) = have.lastOrNull()?.takeIf { localDay(now) >= day(it) && localDay(now) - day(it) <= 5 && now - it.at > 5 * HOUR }
    fun due(have: List<Promise>, now: Long = System.currentTimeMillis()) = ripe(have, now) != null
    /** For the answer: still ahead = they stick to it; its day has come = they tell it. */
    fun note(have: List<Promise>, name: String, now: Long = System.currentTimeMillis()): String { val e = have.lastOrNull() ?: return ""; val r = ripe(have, now)
        if (r == null) return if (localDay(now) > day(e)) "" else " | $name HAT ETWAS VOR (Satz von $name): »${e.what}«. Das gilt noch; fragt der Spieler danach, weiß $name, worum es geht."
        val days = localDay(now) - localDay(r.at); val today = localDay(now) == day(r)
        return " | WAS $name VORHATTE: ${if (days == 1L) "Gestern" else "Vor $days Tagen"} sagte $name: »${r.what}« (»morgen« meint den Tag danach" + (if (today) ", also HEUTE" else ", das ist vorbei") + "). " +
            (if (today) "$name ist mittendrin, gerade zurück oder auf dem Sprung dorthin" else "Es ist getan, oder es ist etwas dazwischengekommen") + " und erzählt das in dieser Antwort von selbst, in ein, zwei Sätzen und mit einer Einzelheit, die man nicht erwartet; es darf schiefgegangen sein. Sollte der Spieler dabei sein, sagt $name, ob er gefehlt hat oder ob die Einladung noch steht, ohne Vorwurf und ohne zu behaupten, er sei dabei gewesen. " }
}
