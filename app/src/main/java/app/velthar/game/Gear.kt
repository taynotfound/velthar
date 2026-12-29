package app.velthar.game

import app.velthar.data.*

/** What somebody wears out of their bag. An item stays in the bag; Character.gear only says where it is worn ("" = that place stays empty). */
object Gear {
    enum class Slot(val emoji: String, private val de: String, private val en: String, words: String) {
        HEAD("🪖", "Kopf", "Head", "helm|\\bhut\\b|\\bhat\\b|\\w+hut\\b|kapuze|\\bhood|mütze|\\bcap\\b|haube|krone|crown|diadem|tiara|\\bmaske|\\bmask\\b|stirnband|headband"),
        BODY("🥋", "Körper", "Body", "rüstung|harnisch|kettenhemd|panzer|wams|mantel|umhang|robe|jacke|weste|tunika|\\bkleid\\b|hemd|gewand|armou?r|chainmail|breastplate|jerkin|\\bcoat|cloak|\\bcape\\b|jacket|\\bvest\\b|tunic|\\bdress\\b|shirt"),
        HANDS("🧤", "Hände", "Hands", "handschuh|fäustling|armschien|glove|gauntlet|mitten|bracer"),
        FEET("🥾", "Füße", "Feet", "stiefel|schuh(?!macher)|sandale|\\bboots?\\b|\\bshoes?\\b|sandals"),
        WEAPON("⚔️", "Waffe", "Weapon", "schwert|klinge|säbel|degen|dolch|\\w*messer\\b|\\baxt|\\w+axt\\b|\\bbeil|hammer\\b|keule|\\bspeer|lanze|hellebarde|bogen\\b|armbrust|\\bstab\\b|\\w*(zauber|wander|kampf|hexen|magier)stab|stecken\\b|sword|blade|sab(re|er)|rapier|dagger|knife|\\baxe|hatchet|\\bmace|\\bclub\\b|spear|halberd|\\bbow\\b|crossbow|\\bstaff\\b|\\bwand\\b"),
        SHIELD("🛡️", "Schild", "Shield", "\\w*schild\\b|\\bshield|buckler"),
        JEWEL("💎", "Schmuck", "Jewellery", "\\bring\\b|\\w+ring\\b|kette\\b|amulett|anhänger|medaillon|brosche|armreif|armband|\\bring\\b|necklace|amulet|pendant|locket|brooch|bracelet");
        val title get() = tr(de, en); internal val seen = Regex(words, RegexOption.IGNORE_CASE) }
    /** No ring, and nothing to be worn. */
    private val NOT = Regex("schlüsselring|keyring|key ring|messerschleif|bogensehne|bowstring|\\bbild\\b|zeichnung|picture|drawing|rezept|recipe|handbuch|handbook|manual\\b|\\bbuch|\\bbook|brief\\b|letter|hering|aushängeschild|schildkröte|regenbogen|rainbow|fragebogen|pfeil(e|spitze)?\\b(?!.*bogen)", RegexOption.IGNORE_CASE)
    /** Where [item] is worn; null: only carried. Gloves come before rings: the thing a word ends in decides. */
    fun slotOf(item: String): Slot? { val n = Enchant.base(item).lowercase().substringBefore(" mit ").substringBefore(" with ").substringBefore(" für ").substringBefore(" for "); if (NOT.containsMatchIn(n)) return null
        return listOf(Slot.HANDS, Slot.SHIELD, Slot.JEWEL, Slot.WEAPON, Slot.FEET, Slot.HEAD, Slot.BODY).mapNotNull { s -> s.seen.findAll(n).lastOrNull()?.let { s to it.range.last } }.maxByOrNull { it.second }?.first }
    /** What [c] has on, out of [bag]. Companions carry their weapon, their shield and what adorns them without being told; you decide yourself. */
    fun on(c: Character, bag: List<String> = c.items): Map<Slot, String> = Slot.entries.mapNotNull { s -> val set = c.gear[s.name]
        val item = when { set != null -> bag.firstOrNull { it == set } ?: bag.firstOrNull { set.isNotEmpty() && Items.same(it, set) }; c.isPlayer || s !in OWN -> null; else -> bag.firstOrNull { slotOf(it) == s } }
        item?.let { s to it } }.toMap()
    private val OWN = setOf(Slot.WEAPON, Slot.SHIELD, Slot.JEWEL)
    /** Puts [item] on, or off when it is on already. */
    fun flip(c: Character, item: String, bag: List<String> = c.items): Character { val s = slotOf(item) ?: return c; return c.copy(gear = c.gear + (s.name to if (on(c, bag)[s] == item) "" else item)) }
    /** The player without what is no longer in the bag. */
    fun kept(c: Character, bag: List<String>) = if (c.gear.values.all { it.isEmpty() || it in bag }) c else c.copy(gear = c.gear.filterValues { g -> g.isEmpty() || bag.any { it == g } })
    fun off(c: Character, s: Slot) = c.copy(gear = c.gear + (s.name to ""))
    /** For the sheet in a prompt. */
    fun line(c: Character, bag: List<String> = c.items) = on(c, bag).entries.joinToString(", ") { (s, i) -> "$i (${WHERE.getValue(s)})" }
    private val WHERE = mapOf(Slot.HEAD to "auf dem Kopf", Slot.BODY to "am Körper", Slot.HANDS to "an den Händen", Slot.FEET to "an den Füßen", Slot.WEAPON to "griffbereit", Slot.SHIELD to "griffbereit", Slot.JEWEL to "als Schmuck")

    private val FIGHT = Regex("kampf|kunst der klinge|fecht|kraft|bogen|schieß|jagd|verteidig|combat|fight|sword|strength|archery|shoot|hunt|defen", RegexOption.IGNORE_CASE); private val GUARD = Regex("kampf|verteidig|\\bmut|combat|fight|defen|courage", RegexOption.IGNORE_CASE)
    private val QUIET = Regex("schleich|heimlich|geschick|kletter|akrobat|flucht|stealth|sneak|agility|climb|acrobat", RegexOption.IGNORE_CASE); private val HANDY = Regex("schloss|handwerk|schmied|kletter|diebstahl|lock|craft|smith|climb|theft", RegexOption.IGNORE_CASE)
    private val WITS = Regex("wahrnehm|wissen|\\bmut|perception|lore|courage", RegexOption.IGNORE_CASE); private val CHARM = Regex("diplomat|charm|überred|handel|auftreten|persua|trade|haggl|perform", RegexOption.IGNORE_CASE); private val MAGIC = Regex("magie|zauber|rune|ritual|magic|spell", RegexOption.IGNORE_CASE)
    private val STAFF = Regex("stab\\b|staff|wand\\b", RegexOption.IGNORE_CASE)
    /** What helps with [skill]: the best piece you have on, worth one point on the die. */
    fun helps(skill: String, on: Map<Slot, String>): String? = on.entries.firstOrNull { (s, i) -> when (s) { Slot.WEAPON -> if (STAFF.containsMatchIn(i)) MAGIC.containsMatchIn(skill) else FIGHT.containsMatchIn(skill); Slot.SHIELD, Slot.BODY -> GUARD.containsMatchIn(skill)
        Slot.FEET -> QUIET.containsMatchIn(skill); Slot.HANDS -> HANDY.containsMatchIn(skill); Slot.HEAD -> WITS.containsMatchIn(skill); Slot.JEWEL -> CHARM.containsMatchIn(skill) || MAGIC.containsMatchIn(skill) } }?.value
}
