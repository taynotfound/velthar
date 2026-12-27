package app.velthar.game

import app.velthar.data.Errand
import app.velthar.data.Profile
import app.velthar.data.tr

/**
 * Helping people in villages and cities: carry something to someone, ask someone a question, get hold of something a trader sells.
 * Done on foot, without any AI call. What somebody needs follows from who they are and the week, so it is the same after a
 * restart; one errand at a time, three a day, and everybody has one a week – kindness, not a coin mine.
 */
object Errands {
    const val PER_DAY = 3
    private const val WEEK = 7
    private fun mix(s: String) = Math.floorMod(s.hashCode() * 31 + 17, 100_003)

    private val THINGS = listOf("Versiegelter Brief" to "Sealed letter", "Päckchen mit Schnur" to "Parcel tied with string", "Korb mit Eiern" to "Basket of eggs", "Topf Suppe" to "Pot of soup", "Geflickte Stiefel" to "Mended boots", "Geliehenes Buch" to "Borrowed book")
    private class Question(val de: String, val en: String, val answerDe: String, val answerEn: String)
    private val QUESTIONS = listOf(
        Question("Ob wir uns wieder vertragen", "Whether we're friends again", "Vertragen? Ich war nie böse. Nur laut. Sag, ich komme heute Abend vorbei.", "Friends? I was never angry. Just loud. Say I'll come by tonight."),
        Question("Wann ich mein Werkzeug zurückbekomme", "When I get my tools back", "Welches Werkzeug? … Ach, DAS Werkzeug. Morgen. Bestimmt.", "What tools? … Oh, THOSE tools. Tomorrow. Surely."),
        Question("Ob das Geräusch letzte Nacht auch da war", "Whether they heard that noise last night too", "Das war ich. Ich singe, wenn ich nicht schlafen kann. Sag das bloß nicht weiter.", "That was me. I sing when I can't sleep. Don't you dare pass that on."),
        Question("Was in die Suppe gehört", "What goes into the soup", "Kümmel. Und Geduld. Vor allem Geduld. Und auf keinen Fall Rüben.", "Caraway. And patience. Mostly patience. And under no circumstances turnips."),
        Question("Wer beim Kartenspiel geschummelt hat", "Who cheated at cards", "Alle. Das ist doch das Spiel.", "Everyone. That's the game."),
    )

    private fun week(day: Long) = day / WEEK
    private fun key(giver: String, day: Long) = "$giver|${week(day)}"
    fun helped(p: Profile, giver: String, day: Long) = key(giver, day) in p.errandsDone
    fun left(p: Profile, day: Long) = PER_DAY - (if (p.errandDay == day) p.errandCount else 0)

    /** What [who] in [d] would like done this week, or null. */
    fun offer(d: Destination, who: Local, now: Long, day: Long): Errand? {
        if (!who.needs || !who.talk) return null
        val seed = "${who.id}|${week(day)}"
        val others = d.staysAt(now).map { it.who }.filter { it.talk && it.id != who.id }.distinctBy { it.id }.sortedBy { it.id }
        if (others.isEmpty()) return null
        val base = Errand(d.id, d.name, who.id, who.name)
        val wares = others.flatMap { it.wares }.filter { '✦' !in it && it !in who.wares }.distinct().sorted()
        val to = others[mix(seed + "to") % others.size]
        return when (mix(seed) % 3) {
            0 -> if (wares.isEmpty()) null else wares[mix(seed + "ware") % wares.size].let { base.copy(kind = Errand.FETCH, item = it, reward = Shop.price(it) + 15) }
            1 -> base.copy(kind = Errand.ASK, target = to.id, targetName = to.name, topic = mix(seed + "q") % QUESTIONS.size, reward = 15)
            else -> null
        } ?: base.copy(kind = Errand.BRING, target = to.id, targetName = to.name, reward = 15,
            item = THINGS[mix(seed + "thing") % THINGS.size].let { tr(it.first, it.second) } + tr(" für ${to.name}", " for ${to.name}"))
    }

    /** For the narrator (German): so you can talk about the errand with the people in it, as freely as about anything else. */
    fun brief(e: Errand?, who: String): String = when {
        e == null || who != e.giver && who != e.target -> ""
        else -> (if (who == e.giver) "; hat den Spieler gerade um einen Gefallen gebeten: " else "; der Spieler kommt im Auftrag von ${e.giverName}: ") + when (e.kind) {
            Errand.FETCH -> "${e.item} besorgen"
            Errand.ASK -> "${e.targetName} fragen: ${question(e).de}"
            else -> "${e.item} überbringen"
        } + " (die Übergabe selbst passiert auf der Karte, nicht in der Szene)"
    }

    private fun question(e: Errand) = QUESTIONS[Math.floorMod(e.topic, QUESTIONS.size)]
    /** The request in the giver's words. */
    fun plea(e: Errand): String { val to = e.targetName.replace(Regex("\\s*[„“\"].*"), ""); return when (e.kind) {
        Errand.FETCH -> tr("Ich bräuchte dringend ${e.item}, komme hier aber nicht weg. Besorgst du mir das? Ich zahle dir mehr, als es kostet.", "I urgently need ${e.item}, but I can't get away. Would you get it for me? I'll pay you more than it costs.")
        Errand.ASK -> question(e).let { q -> tr("Kannst du $to etwas von mir fragen? ${q.de}. Ich traue mich nicht.", "Could you ask $to something for me? ${q.en}. I don't dare.") }
        else -> tr("Das hier muss zu $to. Meine Beine wollen heute nicht. Bringst du es hin?", "This has to get to $to. My legs won't have it today. Would you take it there?")
    } }

    /** Who to go to next, null while something has to be bought first. */
    fun next(e: Errand, p: Profile): Pair<String, String>? = when (e.kind) {
        Errand.FETCH -> if (e.item in p.bag) e.giver to e.giverName else null
        Errand.ASK -> if (e.asked) e.giver to e.giverName else e.target to e.targetName
        else -> e.target to e.targetName
    }
    /** One line that says what is to be done now. */
    fun task(e: Errand, p: Profile): String { val to = next(e, p)?.second; return when {
        e.kind == Errand.FETCH && to == null -> tr("${e.item} für ${e.giverName} kaufen", "Buy ${e.item} for ${e.giverName}")
        e.kind == Errand.ASK && !e.asked -> tr("$to etwas fragen", "Ask $to something")
        e.kind == Errand.ASK -> tr("$to die Antwort bringen", "Take the answer to $to")
        else -> tr("${e.item.substringBefore(" für ")} zu $to bringen", "Take the ${e.item.substringBefore(" for ").replaceFirstChar(Char::lowercase)} to $to")
    } }
    /** What the button says when you stand in front of the right person; null = this isn't them, or the thing is gone. */
    fun action(e: Errand, p: Profile, who: String): String? = when {
        next(e, p)?.first != who -> null
        e.kind == Errand.ASK -> if (e.asked) tr("Antwort überbringen", "Pass on the answer") else tr("Für ${e.giverName} fragen", "Ask for ${e.giverName}")
        e.item !in p.bag -> null
        else -> tr("${e.item} übergeben", "Hand over ${e.item}")
    }

    fun take(p: Profile, e: Errand, day: Long): Profile? = if (p.errand != null || left(p, day) <= 0 || helped(p, e.giver, day)) null
        else p.copy(errand = e, inventory = if (e.kind == Errand.BRING) p.bag + e.item else p.bag,
            itemNotes = if (e.kind == Errand.BRING) p.itemNotes + (e.item to tr("von ${e.giverName}, nicht deins", "from ${e.giverName}, not yours")) else p.itemNotes)
    /** Not today after all: what you were given goes back. What you bought stays yours. */
    fun giveUp(p: Profile): Profile = p.errand?.let { e -> p.copy(errand = null, inventory = if (e.kind == Errand.BRING) p.bag - e.item else p.bag) } ?: p

    class Step(val profile: Profile, val reply: String, val finished: Errand?)
    /** You stand before [who] and do what [action] says. */
    fun step(p: Profile, who: String, day: Long): Step? {
        val e = p.errand ?: return null
        if (action(e, p, who) == null) return null
        if (e.kind == Errand.ASK && !e.asked) return Step(p.copy(errand = e.copy(asked = true)), question(e).let { tr(it.answerDe, it.answerEn) }, null)
        val done = p.copy(errand = null, coins = p.coins + e.reward, inventory = if (e.kind == Errand.ASK) p.bag else p.bag - e.item,
            errandsDone = p.errandsDone.filter { it.endsWith("|${week(day)}") }.toSet() + key(e.giver, day), errandDay = day, errandCount = PER_DAY - left(p, day) + 1)
        val thanks = when (e.kind) {
            Errand.FETCH -> tr("Du bist ein Schatz. Hier, und der Rest ist für den Weg.", "You're a treasure. Here, and the rest is for your trouble.")
            Errand.ASK -> tr("Das war wirklich die Antwort? Ha! Danke. Jetzt schlafe ich wieder.", "They really said that? Ha! Thank you. Now I can sleep again.")
            else -> tr("Von ${e.giverName}? Endlich! Hier, das ist für dich.", "From ${e.giverName}? At last! Here, this is for you.")
        }
        return Step(done, thanks, e)
    }
}
