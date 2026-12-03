package app.velthar.game

import app.velthar.data.Character
import app.velthar.data.Kind
import app.velthar.data.Templates
import app.velthar.data.kindOf
import app.velthar.data.tr
import java.util.TimeZone

/** A spot on the companions' map. x/y are 0..1 on the map canvas. */
data class Place(
    val id: String, private val de: String, private val en: String, val emoji: String,
    private val atDe: String, private val atEn: String, val x: Float, val y: Float,
) {
    val name get() = tr(de, en)
    /** "in der Bibliothek" / "in the library" */
    val at get() = tr(atDe, atEn)
    /** Always German: for the prompts. */
    val atPrompt get() = atDe
}

/** Where a companion is during one stretch of time, and what they're doing there. */
data class Whereabouts(val place: Place, val doing: String, val doingPrompt: String, val from: Long, val until: Long)

/**
 * Eigenleben: companions live their own day on a small map while you're away. No AI call and no saved state –
 * where someone is follows from who they are (job, hobbies, traits, early riser or not) and the clock, the same
 * on every look. So the past can be replayed: after three hours away the reply knows the route in between
 * ("Bibliothek → Markt → Taverne") and picks up from there instead of a scene frozen in time.
 */
object Life {
    val HOME = Place("home", "Zuhause", "Home", "🏠", "zu Hause", "at home", 0.18f, 0.72f)
    val MARKET = Place("market", "Markt", "Market", "🧺", "auf dem Markt", "at the market", 0.50f, 0.52f)
    val TAVERN = Place("tavern", "Taverne", "Tavern", "🍺", "in der Taverne", "in the tavern", 0.70f, 0.66f)
    val LIBRARY = Place("library", "Bibliothek", "Library", "📚", "in der Bibliothek", "in the library", 0.32f, 0.30f)
    val WORKSHOP = Place("workshop", "Werkstatt", "Workshop", "🔨", "in der Werkstatt", "in the workshop", 0.36f, 0.86f)
    val FOREST = Place("forest", "Wald", "Forest", "🌲", "im Wald", "in the forest", 0.84f, 0.18f)
    val RIVER = Place("river", "Flussufer", "Riverbank", "🌊", "am Fluss", "by the river", 0.88f, 0.48f)
    val TEMPLE = Place("temple", "Tempel", "Temple", "🕯️", "im Tempel", "at the temple", 0.56f, 0.20f)
    val GATE = Place("gate", "Stadttor", "Town gate", "🏰", "am Stadttor", "at the town gate", 0.12f, 0.36f)
    val GARDEN = Place("garden", "Gärten", "Gardens", "🌿", "in den Gärten", "in the gardens", 0.62f, 0.88f)

    val PLACES = listOf(HOME, MARKET, TAVERN, LIBRARY, WORKSHOP, FOREST, RIVER, TEMPLE, GATE, GARDEN)

    /** Roads drawn on the map. */
    val ROADS = listOf(
        "home" to "market", "home" to "gate", "home" to "workshop", "market" to "tavern", "market" to "library",
        "market" to "temple", "market" to "garden", "tavern" to "river", "tavern" to "garden", "library" to "gate",
        "library" to "temple", "temple" to "forest", "forest" to "river", "workshop" to "garden",
    ).map { (a, b) -> byId(a) to byId(b) }

    fun byId(id: String) = PLACES.first { it.id == id }

    /** Within this time after the last message you're still together in the chat scene. */
    const val TOGETHER_MS = 30 * 60_000L
    private const val SLOT_MS = 90 * 60_000L

    private val KEYWORDS = mapOf(
        LIBRARY to listOf("rune", "buch", "büch", "gelehrt", "schrift", "inschrift", "formel", "magie", "wissen", "archiv", "studi", "book", "scholar", "lore", "spell", "magic"),
        WORKSHOP to listOf("schmied", "handwerk", "werkstatt", "repar", "alchem", "tüft", "bau", "smith", "craft", "tinker", "forge"),
        MARKET to listOf("händler", "handel", "tausch", "verkauf", "markt", "sammler", "merchant", "trade", "sell", "collector"),
        TAVERN to listOf("wein", "schnaps", "bier", "karten", "barde", "musik", "lied", "würfel", "wine", "brandy", "ale", "card", "bard", "song", "dice"),
        FOREST to listOf("jäger", "fährte", "jagd", "wald", "kräuter", "hunter", "tracker", "hunt", "forest", "wood", "herb"),
        RIVER to listOf("fisch", "boot", "fluss", "angel", "schwimm", "meer", "see", "fish", "boat", "river", "swim", "sea"),
        TEMPLE to listOf("priest", "gebet", "heil", "tempel", "glaube", "göttin", "gott", "pray", "heal", "temple", "faith"),
        GATE to listOf("wache", "soldat", "ritter", "krieg", "schwert", "söldner", "guard", "soldier", "knight", "sword", "mercenar"),
        GARDEN to listOf("garten", "blume", "pflanz", "gärtner", "garden", "flower", "plant"),
    )

    private val ACTIVITIES = mapOf(
        HOME to listOf("räumt auf" to "tidying up", "kocht etwas" to "cooking something", "liest im Sessel" to "reading in the armchair", "döst" to "dozing"),
        MARKET to listOf("feilscht an einem Stand" to "haggling at a stall", "sucht etwas Bestimmtes" to "looking for something specific", "hört den Händlern zu" to "listening to the traders"),
        TAVERN to listOf("trinkt etwas" to "having a drink", "spielt Karten" to "playing cards", "hört dem Gerede zu" to "listening to the gossip"),
        LIBRARY to listOf("liest in alten Büchern" to "reading old books", "schreibt Notizen ab" to "copying notes", "sucht ein bestimmtes Buch" to "hunting for a certain book"),
        WORKSHOP to listOf("bastelt an etwas" to "tinkering with something", "repariert etwas" to "repairing something", "sortiert Werkzeug" to "sorting tools"),
        FOREST to listOf("streift durch den Wald" to "roaming the forest", "sammelt Kräuter" to "gathering herbs", "folgt einer Spur" to "following a trail"),
        RIVER to listOf("sitzt am Wasser" to "sitting by the water", "lässt Steine springen" to "skipping stones", "beobachtet die Boote" to "watching the boats"),
        TEMPLE to listOf("sitzt still in einer Bank" to "sitting quietly in a pew", "zündet eine Kerze an" to "lighting a candle", "redet mit einer Priesterin" to "talking to a priestess"),
        GATE to listOf("plaudert mit den Wachen" to "chatting with the guards", "beobachtet Reisende" to "watching travellers", "wartet auf jemanden" to "waiting for someone"),
        GARDEN to listOf("spaziert zwischen den Beeten" to "strolling between the beds", "sitzt unter einem Baum" to "sitting under a tree", "pflückt etwas" to "picking something"),
    )
    private val PET_ACTIVITIES = listOf("schnüffelt herum" to "sniffing around", "döst in der Sonne" to "dozing in the sun", "jagt etwas Unsichtbares" to "chasing something invisible", "beobachtet alles" to "watching everything")
    private val SLEEP = "schläft" to "asleep"

    private fun text(c: Character): String {
        val cats = Templates.companion(c.fromTemplate)?.categories.orEmpty() + c.categories.filterValues { it.isNotBlank() }
        return listOf("Job", "Hobbys", "Persönliche Ziele", "Kernkonzept").mapNotNull { cats[it] }.joinToString(" ").lowercase() + " " + c.tagline.lowercase()
    }

    private fun cat(c: Character, key: String) =
        (c.categories[key]?.takeIf { it.isNotBlank() } ?: Templates.companion(c.fromTemplate)?.categories?.get(key)).orEmpty().lowercase()

    /** Waking and bedtime hour: early risers are up at 6, night owls stay out late. */
    private fun day(c: Character): Pair<Int, Int> {
        val early = cat(c, "Frühaufsteher?")
        return when {
            early.isBlank() -> 8 to 23
            Regex("\\b(nein|no|never|nie|nachteule|night)").containsMatchIn(early) -> 10 to 26
            Regex("\\b(ja|yes|früh|early|immer|always)").containsMatchIn(early) -> 6 to 22
            else -> 8 to 23
        }
    }

    /** How much each place pulls this character (job and hobbies count most). */
    fun weights(c: Character): Map<Place, Int> {
        val t = text(c)
        val trait = c.traits
        val pet = c.kindOf == Kind.PET
        return PLACES.associateWith { p ->
            var w = 2
            w += KEYWORDS[p].orEmpty().count { it in t } * 4
            val extro = trait["extro"] ?: 0
            val adv = trait["abenteuer"] ?: 0
            val mind = (trait["stratege"] ?: 0) + (trait["intuitiv"] ?: 0)
            when (p) {
                TAVERN, MARKET -> w += (extro / 6).coerceAtLeast(-1)
                FOREST, RIVER, GATE -> w += adv / 3
                LIBRARY -> w += mind / 5
                HOME -> w += (-extro / 6).coerceAtLeast(0) + 1
                else -> {}
            }
            if (pet && p in setOf(LIBRARY, TAVERN, TEMPLE, WORKSHOP)) w = 0
            if (pet && p in setOf(GARDEN, FOREST, RIVER, HOME)) w += 3
            w.coerceAtLeast(0)
        }
    }

    private fun mix(a: Long, b: Long): Long {
        var x = a * -0x61c8864680b583ebL + b
        x = (x xor (x ushr 33)) * -0xae502812aa7333L
        x = (x xor (x ushr 33)) * -0x3b314601e57a13adL
        return x xor (x ushr 33)
    }

    private fun localMs(time: Long, tz: TimeZone) = time + tz.getOffset(time)
    private fun hourOf(time: Long, tz: TimeZone) = Math.floorMod(localMs(time, tz) / 3_600_000L, 24L).toInt()

    private fun asleep(c: Character, time: Long, tz: TimeZone): Boolean {
        val (wake, bed) = day(c)
        val h = hourOf(time, tz)
        val hh = if (h < wake) h + 24 else h
        return hh >= bed
    }

    /** The place for one slot; half the time someone simply stays where they were. */
    private fun placeFor(c: Character, slot: Long, tz: TimeZone, depth: Int = 0): Place {
        val start = slot * SLOT_MS - tz.getOffset(slot * SLOT_MS)
        if (asleep(c, start, tz)) return HOME
        val seed = mix(c.id.hashCode().toLong(), slot)
        if (depth < 6 && (seed ushr 7) % 2 == 0L && !asleep(c, start - SLOT_MS, tz)) return placeFor(c, slot - 1, tz, depth + 1)
        val w = weights(c).filterValues { it > 0 }
        val total = w.values.sum().coerceAtLeast(1)
        var r = ((seed ushr 17) % total).toInt().let { if (it < 0) it + total else it }
        for ((p, n) in w) { if (r < n) return p; r -= n }
        return HOME
    }

    private fun slotOf(time: Long, tz: TimeZone) = Math.floorDiv(localMs(time, tz), SLOT_MS)
    private fun slotStart(slot: Long, tz: TimeZone) = slot * SLOT_MS - tz.getOffset(slot * SLOT_MS)

    /** Where the character is at [time] on their own (ignoring the chat) – the stretch merged with equal neighbours. */
    fun at(c: Character, time: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Whereabouts {
        val slot = slotOf(time, tz)
        val p = placeFor(c, slot, tz)
        val sleeping = asleep(c, time, tz)
        var a = slot; while (slot - a < 16 && placeFor(c, a - 1, tz) == p && asleep(c, slotStart(a - 1, tz), tz) == sleeping) a--
        var b = slot; while (b - slot < 16 && placeFor(c, b + 1, tz) == p && asleep(c, slotStart(b + 1, tz), tz) == sleeping) b++
        val (de, en) = when {
            sleeping -> SLEEP
            c.kindOf == Kind.PET -> PET_ACTIVITIES[(mix(c.id.hashCode().toLong(), a) ushr 3).mod(PET_ACTIVITIES.size)]
            else -> ACTIVITIES.getValue(p).let { it[(mix(c.id.hashCode().toLong(), a) ushr 3).mod(it.size)] }
        }
        return Whereabouts(p, tr(de, en), de, slotStart(a, tz), slotStart(b + 1, tz))
    }

    /** The stretches between [from] and [to], oldest first, at most [max] (the newest kept). */
    fun route(c: Character, from: Long, to: Long, tz: TimeZone = TimeZone.getDefault(), max: Int = 6): List<Whereabouts> {
        if (to <= from) return emptyList()
        val out = mutableListOf<Whereabouts>()
        var t = maxOf(from, to - 24 * 3_600_000L)   // after days away, the last day is what counts
        var guard = 0
        while (t < to && guard++ < 200) {
            val w = at(c, t, tz)
            if (out.lastOrNull()?.let { it.place == w.place && it.doing == w.doing } != true) out += w
            t = w.until.coerceAtLeast(t + 60_000L)
        }
        return out.takeLast(max)
    }

    /** Still in the chat scene with you (the last message is recent)? */
    fun together(lastMessage: Long?, now: Long = System.currentTimeMillis()) = lastMessage != null && now - lastMessage < TOGETHER_MS

    fun duration(ms: Long): String {
        val min = ms / 60_000L
        return when {
            min < 60 -> "$min Minuten"
            min < 120 -> "eine Stunde"
            min < 48 * 60 -> "${min / 60} Stunden"
            else -> "${min / (24 * 60)} Tage"
        }
    }

    fun clock(time: Long, tz: TimeZone = TimeZone.getDefault()) = Math.floorMod(localMs(time, tz) / 60_000L, 24L * 60).let { "%02d:%02d".format(it / 60, it % 60) }

    fun daypart(time: Long, tz: TimeZone = TimeZone.getDefault()) = when (hourOf(time, tz)) {
        in 5..10 -> "Morgen"; in 11..13 -> "Mittag"; in 14..17 -> "Nachmittag"; in 18..22 -> "Abend"; else -> "späte Nacht"
    }

    /**
     * For the prompt: how much time passed since the last message, and – after a longer pause – what the
     * character did meanwhile and where they are now. Empty when the scene simply goes on.
     */
    fun gapNote(c: Character, lastMessage: Long?, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): String {
        if (lastMessage == null) return ""
        val gap = now - lastMessage
        val name = c.name.substringBefore(' ')
        if (gap < 3 * 60_000L) return ""
        if (gap < TOGETHER_MS)
            return " | ZEIT: Seit der letzten Nachricht sind ${duration(gap)} vergangen. Die Szene ist nicht eingefroren: $name hat inzwischen kurz etwas getan " +
                "oder die Stimmung hat sich verschoben – zeig das in einem Halbsatz, dann reagiere."
        val r = route(c, lastMessage + TOGETHER_MS / 2, now, tz)
        val cur = at(c, now, tz)
        val path = r.joinToString(" → ") { "${it.place.atPrompt} (${it.doingPrompt}, ab ${clock(maxOf(it.from, lastMessage), tz)})" }
        return " | ZEIT: Seit der letzten Nachricht sind ${duration(gap)} vergangen, jetzt ist ${daypart(now, tz)} (${clock(now, tz)}). " +
            "Die alte Szene ist vorbei – $name hat das eigene Leben weitergeführt: $path. Gerade ist $name ${cur.place.atPrompt} und ${cur.doingPrompt}. " +
            "Antworte von dort aus und lass die Zeit spürbar sein: erwähne beiläufig etwas Konkretes, das inzwischen passiert ist. " +
            "Knüpft der Spieler direkt an die alte Szene an, reagiere glaubwürdig darauf (z. B. ist $name längst woanders, hat gewartet und ist ungeduldig geworden, oder holt den Spieler dort ab) – " +
            "tu nicht so, als sei keine Zeit vergangen."
    }
}
