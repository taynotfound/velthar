package app.velthar.game

import app.velthar.data.*

/**
 * A question for the two of you: a card is drawn, the player answers it, and the companion answers the very same question
 * about themselves. What both said is kept, so that you slowly get to know each other, and neither has to ask twice.
 */
object Both {
    class Card(val id: String, private val de: String, private val en: String) { val ask get() = tr(de, en); internal fun isIt(t: String) = t == de || t == en }
    val CARDS = listOf(
        Card("smell", "Welcher Geruch bringt dich sofort in deine Kindheit zurück?", "Which smell takes you straight back to your childhood?"),
        Card("late", "Was machst du, wenn du nachts nicht schlafen kannst?", "What do you do when you can't sleep at night?"),
        Card("proud", "Worauf bist du heimlich stolz?", "What are you secretly proud of?"),
        Card("lie", "Welche kleine Lüge erzählst du immer wieder?", "Which little lie do you keep telling?"),
        Card("meal", "Was gibt es bei dir zu essen, wenn es ein schlechter Tag war?", "What do you eat when it has been a bad day?"),
        Card("place", "An welchem Ort bist du ganz du selbst?", "In which place are you completely yourself?"),
        Card("thing", "Welchen Gegenstand würdest du niemals verkaufen?", "Which object would you never sell?"),
        Card("wrong", "Bei was hast du deine Meinung völlig geändert?", "What have you completely changed your mind about?"),
        Card("laugh", "Worüber musst du lachen, obwohl es gar nicht lustig ist?", "What makes you laugh although it isn't funny at all?"),
        Card("day", "Wie sieht dein perfekter freier Tag aus, Stunde für Stunde?", "What does your perfect day off look like, hour by hour?"),
        Card("thanks", "Wem wolltest du schon lange einmal Danke sagen?", "Whom have you wanted to thank for a long time?"),
        Card("scared", "Wovor hattest du als Kind Angst?", "What were you afraid of as a child?"),
        Card("skill", "Was würdest du gern können, traust dich aber nicht anzufangen?", "What would you love to be able to do, but don't dare to start?"),
        Card("rain", "Regentag oder Sommerhitze, und warum hast du recht?", "Rainy day or summer heat, and why are you right?"),
        Card("song", "Welches Lied geht dir nicht aus dem Kopf?", "Which song won't leave your head?"),
        Card("first", "Was denken andere beim ersten Treffen über dich, das nicht stimmt?", "What do people think of you when they first meet you that isn't true?"),
        Card("gift", "Was war das beste Geschenk, das du je bekommen hast?", "What was the best present you ever got?"),
        Card("brave", "Wann warst du das letzte Mal mutig?", "When were you last brave?"),
        Card("annoy", "Welche Kleinigkeit bringt dich zur Weißglut?", "Which tiny thing drives you mad?"),
        Card("letter", "Was würdest du deinem jüngeren Ich in einem Satz schreiben?", "What would you write to your younger self in one sentence?"),
        Card("home", "Was macht einen Ort für dich zum Zuhause?", "What turns a place into a home for you?"),
        Card("habit", "Welche seltsame Angewohnheit hast du?", "What odd habit do you have?"),
        Card("hour", "Du bekommst eine Stunde geschenkt, jeden Tag. Wofür?", "You are given an extra hour, every day. What for?"),
        Card("secret", "Was weiß fast niemand über dich?", "What does almost nobody know about you?"))

    fun of(m: ChatMessage?): Card? = m?.takeIf { it.role == "user" }?.quote?.let { q -> CARDS.firstOrNull { it.isIt(q) } }
    fun of(id: String): Card? = CARDS.firstOrNull { it.id == id }

    /** The cards to draw with [c], the one of the day on top; what you two have answered comes last. */
    fun deck(c: Character, day: Long): List<Card> { val done = c.shared.map { it.card }; val (old, new) = CARDS.partition { it.id in done }
        val from = Math.floorMod(day * 5 + c.id.hashCode(), maxOf(1, new.size).toLong()).toInt(); return new.drop(from) + new.take(from) + old.sortedBy { done.indexOf(it.id) } }

    private fun short(t: String, n: Int) = t.replace(Regex("\\*[^*]+\\*"), " ").replace(Regex("\\s+"), " ").trim().let { if (it.length <= n) it else it.take(n).substringBeforeLast(' ').trimEnd(',', ';', ':') + " …" }

    /** For the reply. On the turn of a card: answer it too. Else: what they already know of each other this way. */
    fun note(c: Character, last: ChatMessage?): String { val name = c.name.callName(); val card = of(last)
        if (card != null) return " | EINE FRAGE FÜR BEIDE: Ihr habt zusammen eine Karte gezogen, darauf steht: \"${card.ask}\" Der Spieler hat sie mit seiner letzten Nachricht für sich beantwortet. $name geht erst in einem Satz auf SEINE Antwort ein und beantwortet dann DIESELBE Frage ehrlich für sich selbst: eine einzige, greifbare Einzelheit aus dem eigenen Leben, die zu allem Bekannten passt, statt Allgemeinplätzen. Nicht dieselbe Antwort wie der Spieler. Damit endet die Antwort: Der letzte Satz ist eine Aussage über $name, keine Frage an den Spieler und kein »Jetzt du«."
        val known = c.shared.takeLast(3); if (known.isEmpty()) return ""
        return " | DAS HABT IHR EUCH SCHON ERZÄHLT (nur anspielen, wenn es passt; nie anders erzählen): " + known.mapNotNull { s -> of(s.card)?.let { "»${it.ask}« Spieler: ${short(s.mine, 90)} – $name: ${short(s.theirs, 110)}" } }.joinToString(" ") }

    /** Both answers are kept; the same card again replaces the older ones. */
    fun kept(have: List<Shared>, last: ChatMessage?, reply: String, now: Long = System.currentTimeMillis()): List<Shared> { val card = of(last) ?: return have; val theirs = short(reply, 280); if (theirs.isEmpty()) return have
        return (have.filter { it.card != card.id } + Shared(card.id, short(last!!.text, 280), theirs, now)).takeLast(CARDS.size) }
    /** Messages were deleted: the cards in them were never drawn. */
    fun without(have: List<Shared>, removed: List<ChatMessage>): List<Shared> { val gone = removed.mapNotNull { of(it)?.id }.toSet(); return if (gone.isEmpty()) have else have.filter { it.card !in gone } }
}
