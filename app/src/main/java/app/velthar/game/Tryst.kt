package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*

/** "Heute Abend bei dir": the evening the two of them have agreed on, and the looking forward to it. The hours come from the phone. */
object Tryst {
    private const val B = "(?<![\\p{L}\\d])"; private const val E = "(?![\\p{L}])"
    private val TONIGHT = Regex("$B(?:heute (?:abend|nacht)|tonight|this evening)$E", RegexOption.IGNORE_CASE)
    private val NEXT = Regex("$B(?:morgen (?:abend|nacht)|tomorrow (?:night|evening))$E", RegexOption.IGNORE_CASE)
    private val US = Regex("$B(?:du|dir|dich|wir|uns|komm|you|us|we|come)$E", RegexOption.IGNORE_CASE)
    private val MEET = Regex("$B(?:seh(?:en|e)?|treff\\p{L}*|komm\\p{L}*|wart\\p{L}*|bei (?:dir|mir)|zu (?:dir|mir)|gehör\\p{L}*|will dich|besuch\\p{L}*|verabred\\p{L}*|allein|see|meet|come|wait\\p{L}*|your place|my place|alone|want you|yours|mine)$E", RegexOption.IGNORE_CASE)
    private val OFF = Regex("$B(?:nicht|kein\\p{L}*|doch nicht|absag\\p{L}*|fällt aus|verschieb\\p{L}*|not|cancel\\p{L}*|\\p{L}+n['’]t)$E", RegexOption.IGNORE_CASE)
    private val YES = Regex("^\\W*(?:ja|jap|klar|gern\\p{L}*|okay|ok|einverstanden|abgemacht|versprochen|natürlich|unbedingt|ich (?:komme|werde da sein|bin da|freu\\p{L}*)|bis (?:heute|morgen|dann|später)|yes|yeah|sure|deal|okay|gladly|of course|i'll (?:come|be there)|see you)$E", RegexOption.IGNORE_CASE)
    enum class Due { AHEAD, NOW, MISSED, GONE }

    fun may(p: Profile, c: Character) = Grown.up(p) && Grown.cast(p, listOf(c)).filters.romance >= 2 && c.affection >= 60 && c.kindOf != Kind.PET && !c.dead
    private fun sentences(said: String) = said.split(Regex("\\*|\\n|(?<=[.!?…])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        .fold(listOf<String>()) { l, s -> if (l.isNotEmpty() && l.last().split(' ').size <= 2 && (TONIGHT.containsMatchIn(l.last()) || NEXT.containsMatchIn(l.last()))) l.dropLast(1) + (l.last() + " " + s) else l + s }   // "Tomorrow night. Come to me."
    /** An evening for two, in the player's words; null if this is none. In the evening "tonight" is now, so there is nothing to wait for. */
    fun read(said: String, today: Long, hour: Int): Plan? { if (Grown.youngWords(said)) return null
        val s = sentences(said).firstOrNull { (TONIGHT.containsMatchIn(it) || NEXT.containsMatchIn(it)) && US.containsMatchIn(it) && MEET.containsMatchIn(it) && !OFF.containsMatchIn(it) } ?: return null
        val next = NEXT.containsMatchIn(s); return if (!next && (hour >= EVENING || hour < DAWN)) null else Plan(if (next) today + 1 else today, s.take(160)) }
    /** Called off in so many words. */
    private fun off(said: String) = sentences(said).any { (TONIGHT.containsMatchIn(it) || NEXT.containsMatchIn(it)) && OFF.containsMatchIn(it) }
    /** [offer]: what they said right before, today; a yes to an evening they proposed counts as much as asking oneself. */
    fun heard(was: Plan?, said: String, today: Long, hour: Int, offer: String = ""): Plan? = agreed(was, said, today, hour, offer)?.let { if (was != null && it !== was && it.day == was.day) it.copy(bring = was.bring) else it }
    private fun agreed(was: Plan?, said: String, today: Long, hour: Int, offer: String): Plan? = if (off(said)) null else read(said, today, hour) ?: offer.takeIf { YES.containsMatchIn(said.replace(Regex("\\*[^*]*\\*"), " ").trim()) && !Regex("$B(?:nein|nicht|aber erst|no|not)$E", RegexOption.IGNORE_CASE).containsMatchIn(said) }?.let { read(it, today, hour) } ?: was
    /** What the player can get ready in secret. Third: the wish it belongs to; what one of them never wants isn't on the list. */
    private class Prep(val key: String, val en: String, val wish: String? = null, val from: Int = 2)
    private val PREP = listOf(Prep("Kerzen", "Candles"), Prep("Guter Wein", "Good wine"), Prep("Massageöl", "Massage oil", from = 3), Prep("Ein Seidentuch", "A silk scarf", "verbundene Augen", 3), Prep("Ein Seidenband", "A silk ribbon", "Fesselspiele", 3),
        Prep("Etwas an, das nicht lange anbleiben soll", "Wearing something that isn't meant to stay on", from = 3), Prep("Nichts drunter", "Nothing underneath", from = Filters.EXPLICIT), Prep("Ein Rollenspiel im Kopf", "A role play in mind", "Rollenspiel", 3), Prep("Frühstück für danach", "Breakfast for afterwards", "Kuscheln danach"))
    /** Key as kept, name as shown. */
    fun preps(p: Profile, c: Character): List<Pair<String, String>> { val never = Embers.never(p.filters, c); return PREP.filter { it.from <= p.filters.romance && (it.wish == null || it.wish !in never) }.map { it.key to tr(it.key, it.en) } }
    fun tapped(t: Plan, key: String) = t.copy(bring = if (key in t.bring) t.bring - key else (t.bring + key).takeLast(MOST))
    /** Something of their own; null if it may not be. */
    fun own(t: Plan, text: String): Plan? { val s = text.trim().replace(Regex("\\s+"), " ").take(80); return if (s.length < 2 || Grown.youngWords(s)) null else if (s in t.bring) t else tapped(t, s) }
    const val MOST = 4
    /** For the lock screen: only the two of them know what is meant. */
    fun ping(c: Character, today: Long): String? = c.tryst?.takeIf { it.day == today }?.let { val l = listOf(tr("Bis heute Abend. Ich habe es nicht vergessen.", "Until tonight. I haven't forgotten."), tr("Nur damit du es weißt: Die Tür ist nachher offen.", "Just so you know: the door will be open later."), tr("Ich habe heute schon zweimal auf die Uhr gesehen. Sag nichts.", "I've looked at the clock twice today. Don't say a word.")); l[Math.floorMod(c.id.hashCode() + today.toInt(), l.size)] }
    fun due(t: Plan, today: Long, hour: Int): Due = when (today - t.day) { in Long.MIN_VALUE..-1L -> Due.AHEAD; 0L -> if (hour >= EVENING) Due.NOW else Due.AHEAD; 1L -> if (hour < DAWN) Due.NOW else Due.MISSED; 2L -> Due.MISSED; else -> Due.GONE }
    /** What is left of it after an answer that knew of it. */
    fun after(t: Plan?, today: Long, hour: Int) = t?.let { when (due(it, today, hour)) { Due.AHEAD -> it; Due.NOW -> if (it.bring.isNotEmpty() && it.tries < 6) it.copy(tries = it.tries + 1) else null; else -> null } }   // what was got ready stays known for the evening

    /** [t]: as it stands with the player's newest words; [was]: before them. [turn] keeps it from coming up in every single answer. */
    fun note(t: Plan?, was: Plan?, p: Profile, c: Character, today: Long, hour: Int, turn: Int, said: String = ""): String {
        if (!may(p, c) || Prompts.signal(said, p.filters.safeword) >= 2) return ""; val n = c.name.callName()
        if (t == null) return if (was != null && off(said)) " | ABGESAGT: Euer Abend fällt aus. $n nimmt es mit Haltung, darf es kurz bedauern, und macht niemandem ein schlechtes Gewissen. " else ""
        val open = p.filters.romance >= Filters.EXPLICIT; val word = Plans.timeless(t.what)
        return when (due(t, today, hour)) {
            Due.AHEAD -> if (t != was) " | VERABREDUNG: Es geht um einen Abend zu zweit, ${Plans.day(t, today)}: »$word«. Hat der Spieler gefragt, sagt $n zu; hat $n es vorgeschlagen, ist es jetzt abgemacht. Alles so, wie es zu $n passt, gern mit einer Bedingung, und dabei fällt ein Satz, an den man den ganzen Tag denkt. Der Abend selbst beginnt noch NICHT. "
                else if (turn % 2 != 0) "" else " | VORFREUDE: Ihr seid verabredet, ${Plans.day(t, today)} Abend: »$word«. Es ist noch nicht so weit, also fang nicht damit an. Nur ein Halbsatz, ein Blick, eine Frage, die auf heute Abend zielt; mitten in etwas Alltäglichem wirkt es am besten. Bei Ernstem weglassen. " +
                    (if (open) "Es darf klar sein, was gemeint ist. " else "Andeuten, nicht aussprechen. ") + "<later> ist eine Nachricht aus der Zeit bis dahin: ein Satz, der neugierig macht, aber jemandem über die Schulter gelesen werden könnte. "
            Due.NOW -> if (t.tries > 0) " | EUER ABEND: Vorbereitet oder mitgebracht hat der Spieler: ${t.bring.joinToString("; ")}. Zeigt er etwas davon, ist es genau das. Was noch nicht vorkam, darf auftauchen, wenn es in den Augenblick passt; nichts davon muss. " else " | ES IST SO WEIT: Heute ist euer Abend: »$word«. $n hat sich darauf vorbereitet und tut so, als wäre es nichts; eine Kleinigkeit verrät es (Kerze, Kleidung, zweiter Becher). Knüpf an das an, was ihr euch dafür versprochen habt, und lass dem Spieler den ersten Schritt oder das Nein. " +
                (if (t.bring.isEmpty()) "" else "ÜBERRASCHUNG, PFLICHT IN DIESER ANTWORT: Der Spieler hat heimlich vorbereitet oder dabei: ${t.bring.joinToString("; ")}. $n wusste nichts davon und bemerkt GENAU EINE Sache davon jetzt (in seiner Hand, unter dem Mantel, schon im Zimmer), nennt sie beim Namen und reagiert, wie es nur $n tut. Den Rest noch nicht erwähnen. Es ist ein Angebot, keine Abmachung. ")
            Due.MISSED -> if (t.tries > 0) "" else " | VERPASST: Euer Abend ist vorbei, ohne dass ihr euch gesehen habt: »$word«. Keine Vorwürfe, kein Drama: $n zieht den Spieler einmal damit auf und bietet an, es nachzuholen. "
            Due.GONE -> "" } }
    /** The line in the chat; null when there is nothing to look forward to. */
    fun line(t: Plan?, today: Long, hour: Int): String? = t?.takeIf { it.tries == 0 }?.let { when (due(it, today, hour)) { Due.AHEAD -> tr("Verabredet: ${Plans.day(it, today)} Abend", if (it.day == today) "A date: tonight" else "A date: tomorrow night"); Due.NOW -> tr("Heute ist euer Abend", "Tonight is the night"); else -> null } }
    private const val EVENING = 18; private const val DAWN = 5
}
