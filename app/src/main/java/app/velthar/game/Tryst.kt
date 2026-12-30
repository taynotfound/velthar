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
    fun heard(was: Plan?, said: String, today: Long, hour: Int, offer: String = ""): Plan? = agreed(was, said, today, hour, offer)?.let { if (was != null && it !== was && it.day == was.day) it.copy(bring = was.bring, hers = was.hers, tip = was.tip, out = was.out, wear = was.wear) else it }
    /** A plain yes, with no but in it. */
    fun agrees(said: String) = YES.containsMatchIn(said.replace(Regex("\\*[^*]*\\*"), " ").trim()) && !Regex("$B(?:nein|nicht|aber erst|no|not)$E", RegexOption.IGNORE_CASE).containsMatchIn(said)
    private fun agreed(was: Plan?, said: String, today: Long, hour: Int, offer: String): Plan? = if (off(said)) null else read(said, today, hour) ?: offer.takeIf { agrees(said) }?.let { read(it, today, hour) } ?: was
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

    /** What they get ready in secret: what it is, and what may be let slip before. [wish]: as for the player's things. */
    private class Hidden(val key: String, val de: String, val en: String, val what: String, val hint: String, val wish: String? = null, val from: Int = 2)
    private val HIDDEN = listOf(Hidden("song", "ein Lied", "a song", "ein Lied, das {N} seit Wochen heimlich übt und noch keinem vorgesungen hat", "Es ist nichts zum Anfassen, und {N} braucht dafür Mut"),
        Hidden("key", "ein geliehener Schlüssel", "a borrowed key", "ein geliehener Schlüssel zu einem Ort, an dem euch in dieser Nacht keiner stört", "Es passt in eine Hand, und danach müsst ihr noch ein paar Schritte gehen"),
        Hidden("dress", "etwas Neues zum Anziehen", "something new to wear", "etwas zum Anziehen, das {N} noch nie jemandem gezeigt hat, unter der Alltagskleidung", "Es ist die ganze Zeit da, der Spieler sieht es nur nicht", from = 3),
        Hidden("food", "ein gekochtes Essen", "a home-cooked meal", "ein Essen nach einem Rezept, das {N} dem Spieler einmal erwähnt hat, zweimal misslungen, einmal gelungen", "Man riecht es, wenn man zu früh kommt"),
        Hidden("bath", "ein heißes Bad", "a hot bath", "ein heißes Bad, groß genug für zwei, das Wasser eigenhändig geschleppt", "Es wird kalt, wenn der Spieler sich verspätet", from = 3),
        Hidden("list", "drei Wünsche auf einem Zettel", "three wishes on a slip of paper", "ein gefalteter Zettel mit drei Dingen, die {N} sich von diesem Abend wünscht; der Spieler darf eines aussuchen", "Es steht auf Papier, und {N} hat es dreimal neu geschrieben", from = 3),
        Hidden("silk", "ein Seidentuch", "a silk scarf", "ein Seidentuch, für die Augen dessen, der sich traut", "Es wiegt fast nichts, und man sieht damit weniger als ohne", "verbundene Augen", 3),
        Hidden("dice", "ein selbst gebautes Würfelspiel", "a home-made dice game", "ein selbst gebautes Spiel: ein Würfel, auf dem statt Zahlen kleine Aufgaben stehen", "Man braucht Glück dafür, und verlieren ist nicht schlimm", "Rollenspiel", 3),
        Hidden("oil", "warmes Öl", "warm oil", "warmes Öl und das Versprechen, dass der Spieler eine Stunde lang nichts tun muss", "Der Spieler muss dafür nur stillhalten", from = 3),
        Hidden("gift", "etwas Selbstgemachtes", "something handmade", "etwas Kleines, das {N} mit den eigenen Händen gemacht hat, nur für den Spieler", "{N} hat sich dabei in den Finger geschnitten und gibt es nicht zu"))
    /** They get something ready as well, as soon as the evening stands. Another one every time, and never what one of the two doesn't want. */
    fun hides(t: Plan?, p: Profile, c: Character, today: Long, hour: Int): Plan? { if (t == null || t.hers.isNotEmpty() || t.tries > 0 || due(t, today, hour) != Due.AHEAD || !may(p, c)) return t
        val f = Grown.cast(p, listOf(c)).filters; val never = Embers.never(f, c); val l = HIDDEN.filter { it.from <= f.romance && (it.wish == null || it.wish !in never) }; return t.copy(hers = l[Math.floorMod(c.id.hashCode() + t.day * 7, l.size.toLong()).toInt()].key) }
    /** What came out, for the page of that evening and for whoever remembers it; [name]: what they are called. */
    fun came(out: List<String>, name: String): List<String> = out.mapNotNull { o -> val k = o.substringAfter(':'); if (o.startsWith("them:")) HIDDEN.firstOrNull { it.key == k }?.let { tr("von $name: ${it.de}", "from $name: ${it.en}") }
        else (PREP.firstOrNull { it.key == k }?.let { tr(it.key, it.en) } ?: k).let { w -> tr("von dir: $w", "from you: $w") } }
    /** The same for the model, always in German: the player is "vom Spieler". */
    fun told(out: List<String>, name: String) = out.mapNotNull { o -> val k = o.substringAfter(':'); if (o.startsWith("them:")) HIDDEN.firstOrNull { it.key == k }?.let { "${it.de} (von $name heimlich vorbereitet und dem Spieler an dem Abend ${if (it.key == "song") "vorgesungen" else "gezeigt"})" } else "$k (vom Spieler)" }.joinToString("; ")
    private val PRY = Regex("$B(?:versteck\\p{L}*|verbirg\\p{L}*|heckst|überrasch\\p{L}*|einen (?:kleinen )?tipp|was hast du (?:da|vor|vorbereitet)|verrat\\p{L}*|hiding|hide|surpris\\p{L}*|a hint|up to)$E", RegexOption.IGNORE_CASE)
    fun pries(said: String) = PRY.containsMatchIn(said) && Wear.heard(said).isEmpty()
    /** Shown in the chat while there is something to find out: what it says, on the button, and what is written then. */
    fun secret(t: Plan?, name: String, today: Long, hour: Int): Triple<String, String, String>? = t?.takeIf { it.hers.isNotEmpty() }?.let { when (due(it, today, hour)) {
        Due.AHEAD -> if (it.tip) null else Triple(tr("🎁 Auch $name plant etwas.", "🎁 $name is planning something, too."), tr("Einen Tipp?", "A hint?"), tr("Du hast doch etwas vor für unseren Abend. Gibst du mir einen Tipp?", "You're planning something for our evening. Will you give me a hint?"))
        Due.NOW -> Triple(tr("🎁 $name verbirgt etwas vor dir.", "🎁 $name is hiding something from you."), tr("Nachsehen", "Find out"), tr("*Ich sehe dich an und ziehe eine Braue hoch.* Was versteckst du da vor mir?", "*I look at you and raise an eyebrow.* What are you hiding from me?"))
        else -> null } }
    private const val LONG = 5
    private fun hidden(t: Plan, name: String, now: Boolean, said: String): String { val h = HIDDEN.firstOrNull { it.key == t.hers } ?: return ""; fun s(x: String) = x.replace("{N}", name)
        return if (!now) (if (!pries(said)) "" else " | ÜBERRASCHUNG: $name hat für euren Abend heimlich etwas vorbereitet und wird jetzt danach gefragt. Verraten wird es NICHT; genau ein Hinweis rutscht heraus: ${s(h.hint)}. Danach ist $name nicht mehr zu erweichen. ")
            else if (pries(said) || t.tries >= LONG - 1) " | ÜBERRASCHUNG, JETZT: $name rückt damit heraus: ${s(h.what)}. Zeig es genau, mit einer Kleinigkeit, die verrät, wie viel Mühe darin steckt, und wie $name dabei auf das Gesicht des Spielers achtet. Es ist ein Angebot; was daraus wird, entscheidet der Spieler. "
            else if (t.tries % 2 == 0) " | $name verbirgt etwas vor dem Spieler und ist schlecht darin: ein Blick zur falschen Stelle, eine Hand, die etwas zurückschiebt. Was es ist, bleibt offen. " else "" }
    /** What the player can still bring out this evening; one of these at a time, by hand. */
    fun hand(t: Plan?, today: Long, hour: Int): List<String> = t?.takeIf { due(it, today, hour) == Due.NOW }?.bring.orEmpty()
    /** Bringing it out, as a line to send or to change. */
    fun shown(key: String): String = when (key) {
        "Kerzen" -> tr("*Ich hole Kerzen hervor und zünde eine nach der anderen an.*", "*I take out candles and light them one by one.*")
        "Guter Wein" -> tr("*Ich stelle eine Flasche guten Wein auf den Tisch.* Zwei Becher. Oder einen, wenn wir teilen.", "*I put a bottle of good wine on the table.* Two cups. Or one, if we share.")
        "Massageöl" -> tr("*Ich wärme das kleine Fläschchen Massageöl in den Händen.* Dreh dich um. Wenn du magst.", "*I warm the small bottle of massage oil in my hands.* Turn around. If you like.")
        "Ein Seidentuch" -> tr("*Ich ziehe ein Seidentuch aus der Tasche.* Vertraust du mir? Dann mach die Augen zu.", "*I pull a silk scarf from my pocket.* Do you trust me? Then close your eyes.")
        "Ein Seidenband" -> tr("*Ich lasse ein Seidenband durch die Finger laufen.* Nur, wenn du willst. Und du sagst, wer von uns.", "*I let a silk ribbon run through my fingers.* Only if you want to. And you say which one of us.")
        "Etwas an, das nicht lange anbleiben soll" -> tr("*Ich lege den Mantel ab und zeige dir, was ich darunter trage.* Das hier ist nicht dafür gemacht, lange anzubleiben.", "*I take off my coat and show you what I'm wearing underneath.* This isn't made to stay on for long.")
        "Nichts drunter" -> tr("*Ich beuge mich zu deinem Ohr.* Unter dem Mantel ist übrigens nichts mehr.", "*I lean in to your ear.* By the way, there is nothing at all under this coat.")
        "Ein Rollenspiel im Kopf" -> tr("Ich habe mir für heute etwas ausgedacht. Wir kennen uns nicht, und du hast gerade einen Fehler gemacht. Spielst du mit?", "I've thought something up for tonight. We don't know each other, and you've just made a mistake. Will you play along?")
        "Frühstück für danach" -> tr("*Ich stelle einen Korb neben die Tür.* Der ist für morgen früh. Ich habe nicht vor zu gehen.", "*I put a basket by the door.* That's for tomorrow morning. I don't plan on leaving.")
        else -> tr("*Ich hole hervor, was ich mitgebracht habe: $key.*", "*I bring out what I brought: $key.*") }
    /** For the lock screen: only the two of them know what is meant. */
    fun ping(c: Character, today: Long): String? = c.tryst?.takeIf { it.day == today }?.let { val l = listOf(tr("Bis heute Abend. Ich habe es nicht vergessen.", "Until tonight. I haven't forgotten."), tr("Nur damit du es weißt: Die Tür ist nachher offen.", "Just so you know: the door will be open later."), tr("Ich habe heute schon zweimal auf die Uhr gesehen. Sag nichts.", "I've looked at the clock twice today. Don't say a word.")); l[Math.floorMod(c.id.hashCode() + today.toInt(), l.size)] }
    fun due(t: Plan, today: Long, hour: Int): Due = when (today - t.day) { in Long.MIN_VALUE..-1L -> Due.AHEAD; 0L -> if (hour >= EVENING) Due.NOW else Due.AHEAD; 1L -> if (hour < DAWN) Due.NOW else Due.MISSED; 2L -> Due.MISSED; else -> Due.GONE }
    /** What is left of it after an answer that knew of it. */
    fun after(t: Plan?, today: Long, hour: Int, said: String = ""): Plan? = t?.let { when (due(it, today, hour)) { Due.AHEAD -> if (it.hers.isNotEmpty() && !it.tip && pries(said)) it.copy(tip = true) else Wear.chosen(it, said)
        Due.NOW -> { val shown = it.bring.filter { b -> shown(b) in said || said.contains(b, true) }; val told = it.hers.isNotEmpty() && (pries(said) || it.tries >= LONG - 1)
            // What was got ready stays known for the evening, and so does what has come out: the page of that evening tells of it.
            Wear.settled(it, said).copy(tries = it.tries + 1, hers = if (told) "" else it.hers, bring = it.bring - shown.toSet(), out = (it.out + shown.map { b -> "me:$b" } + (if (told) listOf("them:${it.hers}") else emptyList())).distinct()).takeIf { n -> (n.bring.isNotEmpty() || n.hers.isNotEmpty() || n.out.isNotEmpty() || n.wear.isNotEmpty() && n.tries <= 4) && n.tries <= 12 } }
        else -> null } }

    /** [t]: as it stands with the player's newest words; [was]: before them. [turn] keeps it from coming up in every single answer. */
    fun note(t: Plan?, was: Plan?, p: Profile, c: Character, today: Long, hour: Int, turn: Int, said: String = "", /** something hurtful still lies between them */ sore: Boolean = false, turns: List<ChatMessage> = emptyList()): String {
        if (!may(p, c) || Prompts.signal(said, p.filters.safeword) >= 2) return ""; val n = c.name.callName()
        if (t == null) return if (was != null && off(said)) " | ABGESAGT: Euer Abend fällt aus. $n nimmt es mit Haltung, darf es kurz bedauern, und macht niemandem ein schlechtes Gewissen. " else ""
        val open = p.filters.romance >= Filters.EXPLICIT; val word = Plans.timeless(t.what)
        return when (due(t, today, hour)) {
            Due.AHEAD -> if (t != was && sore) " | VERABREDUNG: Der Spieler will einen Abend zu zweit, ${Plans.day(t, today)}: »$word«. $n sagt NICHT einfach zu: Zwischen euch steht noch etwas, und $n nennt es beim Namen. Klärt der Spieler das, bleibt der Abend möglich. "
                else if (t != was) " | VERABREDUNG: Es geht um einen Abend zu zweit, ${Plans.day(t, today)}: »$word«. Hat der Spieler gefragt, sagt $n zu; hat $n es vorgeschlagen, ist es jetzt abgemacht. Alles so, wie es zu $n passt, mit einer eigenen Vorstellung davon, wie dieser Abend laufen soll (Uhrzeit, Ort, eine Bedingung, die $n ernst meint), und dabei fällt ein Satz, an den man den ganzen Tag denkt. Der Abend selbst beginnt noch NICHT. " + Nights.rematchNote(c, t, false)
                else Wear.promised(t, said, n).ifEmpty { hidden(t, n, false, said) }.ifEmpty { if (turn % 2 != 0) "" else " | VORFREUDE: Ihr seid verabredet, ${Plans.day(t, today)} Abend: »$word«. Es ist noch nicht so weit, also fang nicht damit an. Nur ein Halbsatz, ein Blick, eine Frage, die auf heute Abend zielt; mitten in etwas Alltäglichem wirkt es am besten. Bei Ernstem weglassen. " +
                    (if (open) "Es darf klar sein, was gemeint ist. " else "Andeuten, nicht aussprechen. ") + "<later> ist eine Nachricht aus der Zeit bis dahin: ein Satz, der neugierig macht, aber jemandem über die Schulter gelesen werden könnte. " }
            Due.NOW -> hidden(t, n, true, said) + if (t.tries > 0) (if (t.bring.isEmpty()) "" else " | EUER ABEND: Der Spieler hat vorbereitet: ${t.bring.joinToString("; ")}. $n weiß das noch nicht und erwähnt es nicht von sich aus. Holt er etwas davon hervor, reagiert $n ausführlich darauf, wie es nur $n tut; es ist ein Angebot, keine Abmachung. ") + Wear.worn(t, n, said, turns) else " | ES IST SO WEIT: Heute ist euer Abend: »$word«. ${Wear.worn(t, n).ifEmpty { "$n hat sich darauf vorbereitet und tut so, als wäre es nichts; eine Kleinigkeit verrät es (Kerze, Kleidung, zweiter Becher). " }}Knüpf an das an, was ihr euch dafür versprochen habt, und lass dem Spieler den ersten Schritt oder das Nein. " +
                Nights.rematchNote(c, t, true) + Nights.like(c, t.what) + (if (t.bring.isEmpty()) "" else "Der Spieler hat etwas dabei, von dem $n nichts weiß. $n darf merken, dass er etwas verbirgt, und neugierig werden, aber nicht raten. ")
            Due.MISSED -> if (t.tries > 0) "" else " | VERPASST: Euer Abend ist vorbei, ohne dass ihr euch gesehen habt: »$word«. Keine Vorwürfe, kein Drama: $n zieht den Spieler einmal damit auf und bietet an, es nachzuholen. "
            Due.GONE -> "" } }
    /** The line in the chat; null when there is nothing to look forward to. */
    fun line(t: Plan?, today: Long, hour: Int): String? = t?.takeIf { it.tries == 0 }?.let { when (due(it, today, hour)) { Due.AHEAD -> tr("Verabredet: ${Plans.day(it, today)} Abend", if (it.day == today) "A date: tonight" else "A date: tomorrow night"); Due.NOW -> tr("Heute ist euer Abend", "Tonight is the night"); else -> null } }
    private const val EVENING = 18; private const val DAWN = 5
}
