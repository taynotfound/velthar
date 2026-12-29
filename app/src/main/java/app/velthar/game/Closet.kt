package app.velthar.game

import app.velthar.data.*
import java.time.Instant
import java.time.ZoneId

/**
 * Companions dress themselves: once a day, by the weather, the occasion, their taste and how they feel, out of their wardrobe and out of
 * what somebody like them would own. What you put on them stays for that day and the next; then it is their turn again.
 */
object Closet {
    enum class Taste(val emoji: String, private val de: String, private val en: String, val told: String) {
        LOVES("😍", "liebt es", "loves it", "liebt es"), LIKES("🙂", "mag es", "likes it", "mag es"), MEH("😐", "na ja", "not really", "ist davon nicht begeistert"), HATES("🙈", "würde es nie freiwillig tragen", "would never wear it by choice", "trägt es nur dir zuliebe");
        val title get() = tr(de, en) }
    private fun Regex(s: String) = Regex(s, RegexOption.IGNORE_CASE)
    private val FINE = Regex("abendkleid|festlich|anzug|gown|festive|suit|brokat|samt|seide|velvet|silk|brocade"); private val WARM = Regex("mantel|umhang|jacke|pelz|wolle|gefüttert|coat|cloak|jacket|fur|wool|lined"); private val LIGHT = Regex("leinen|hemd|bluse|leicht|kleid|linen|shirt|blouse|light|dress"); private val DRY = Regex("kapuze|\\bhut\\b|hood|\\bhat\\b")
    private val STEEL = Regex("rüstung|kettenhemd|harnisch|armou?r|chainmail"); private val ROBE = Regex("robe|talar"); private val SKIRTS = Regex("kleid\\b|\\brock\\b|dress\\b|gown|skirt"); private val MODERN = Regex("hoodie|jeans|sneaker|t-shirt"); private val WORK = Regex("schürze|apron")
    private val FIGHTER = Regex("wache|ritter|krieg|söldner|soldat|schildmaid|paladin|guard|knight|warrior|mercenary|soldier|shieldmaiden"); private val MAGE = Regex("magier|zauber|hexe|runen|alchem|priester|mage|witch|wizard|rune|alchem|priest"); private val HANDS = Regex("wirt|koch|köch|bäcker|schmied|handwerk|innkeep|cook|baker|smith|craft")
    private val HER = Regex("\\bfrau\\b|weiblich|\\bwoman\\b|female|mädchen|\\bgirl\\b|\\bsie\\b|\\bshe\\b|\\bher\\b|\\w{3,}erin\\b"); private val HIM = Regex("\\bmann\\b|männlich|\\bman\\b|\\bmale\\b|\\ber\\b|\\bhe\\b|\\bhis\\b")
    private fun words(c: Character) = (c.tagline + " " + c.categories.values.joinToString(" ") + " " + c.look).lowercase()
    private fun mix(vararg k: Any) = Math.floorMod(k.fold(17) { a, b -> a * 31 + b.hashCode() } * 40_503, 1000) / 1000f
    private fun key(c: Character) = c.fromTemplate ?: c.id

    /** What they think of [text]: a colour they love or can't stand, their trade, and who they are. Always the same answer. */
    fun taste(c: Character, text: String): Taste = feel(c, text).let { when { it >= 0.72f -> Taste.LOVES; it >= 0.42f -> Taste.LIKES; it >= 0.2f -> Taste.MEH; else -> Taste.HATES } }
    private fun feel(c: Character, text: String): Float { val w = words(c); var v = 0.3f + 0.35f * mix(key(c), text.lowercase().filter { it.isLetter() })
        val shades = Outfits.SHADES.indices.sortedBy { mix(key(c), "shade", it) }; val on = Outfits.SHADES.indexOfFirst { it.said(text) }
        if (on >= 0) { if (on in shades.take(3)) v += 0.24f; if (on in shades.takeLast(2)) v -= 0.22f }
        if (STEEL.containsMatchIn(text)) v += if (FIGHTER.containsMatchIn(w)) 0.2f else -0.3f; if (ROBE.containsMatchIn(text)) v += if (MAGE.containsMatchIn(w)) 0.2f else -0.25f; if (WORK.containsMatchIn(text)) v += if (HANDS.containsMatchIn(w)) 0.15f else -0.25f
        if (SKIRTS.containsMatchIn(text)) { val her = HER.find(w)?.range?.first; val him = HIM.find(w)?.range?.first; if (her == null || him != null && him < her) v -= 0.3f }
        if (FINE.containsMatchIn(text)) v += ((c.traits["dominant"] ?: 0) + (c.traits["extro"] ?: 0)) * 0.008f; if (MODERN.containsMatchIn(text) && Life.mapOf(c).id != "neonia") v -= 0.4f
        if (Wardrobe.revealing(text) > 0) v += (45 - Shame.nature(c)) * 0.006f
        return v.coerceIn(0f, 1f) }

    enum class Why(val told: String, private val de: String, private val en: String) { RAIN("es regnet", "weil es regnet", "because it's raining"), SNOW("es schneit und ist kalt", "weil es schneit", "because it's snowing"), HEAT("es ist warm", "weil es warm ist", "because it's warm"), COLD("es ist kalt", "weil es kalt ist", "because it's cold"),
        FEAST("heute ist ein Festtag", "weil heute gefeiert wird", "because there's a feast today"), EVENING("heute Abend ausgehen", "für den Abend", "for the evening"), YOU("weil der Spieler kommt und gefallen darf man ja mal", "ein bisschen für dich", "a little for you"), GIFT("es ist ein Geschenk des Spielers", "weil es von dir ist", "because it's from you"), MOOD("aus Laune", "einfach aus Laune", "just on a whim");
        val title get() = tr(de, en) }
    class Pick(val text: String, val why: Why)

    /** What they would choose at [now]; null: their usual clothes. [rain], [snow]: 0 to 1, [feast]: is there one in town? */
    fun pick(c: Character, now: Long, rain: Float, snow: Float, feast: Boolean, zone: ZoneId = ZoneId.systemDefault()): Pick? { val t = Instant.ofEpochMilli(now).atZone(zone); val day = t.toLocalDate().toEpochDay(); val month = t.monthValue; val late = t.hour >= 18
        val why = when { feast -> Why.FEAST; snow > 0.1f -> Why.SNOW; rain > 0.1f -> Why.RAIN; late && mix(key(c), day, "out") < 0.4f -> Why.EVENING; month in 6..8 && mix(key(c), day, "sun") < 0.6f -> Why.HEAT; (month <= 2 || month == 12) && mix(key(c), day, "cold") < 0.35f -> Why.COLD; c.affection >= 35 && mix(key(c), day, "you") < 0.35f -> Why.YOU; else -> Why.MOOD }
        // On an ordinary day most people wear what they always wear.
        if (why == Why.MOOD && mix(key(c), day, "same") < 0.55f) return null
        val shades = Outfits.SHADES.indices.sortedBy { mix(key(c), "shade", it) }.take(4)
        val made = Outfits.CLOTHES.flatMapIndexed { i, p -> shades.mapIndexed { k, s -> val head = when { why == Why.RAIN || why == Why.SNOW -> Outfits.HEADS[if (mix(key(c), "hat") < 0.6f) 2 else 1]; else -> null }; Outfits.words(p, Outfits.SHADES[s], head, "") to (mix(key(c), day, i, k) * 0.25f) } }
        val own = c.wardrobe.map { it.text to 0.22f + mix(key(c), day, it.id) * 0.25f + (if (it.gift) 0.16f else 0f) }
        val best = (made + own).filter { (x, _) -> taste(c, x) <= Taste.LIKES }.maxByOrNull { (x, luck) -> feel(c, x) + luck + fits(why, x) } ?: return null
        val gift = c.wardrobe.firstOrNull { it.text == best.first }?.gift == true
        return Pick(best.first, if (gift && why in setOf(Why.MOOD, Why.YOU)) Why.GIFT else why) }
    private fun fits(w: Why, x: String): Float = when (w) { Why.RAIN -> (if (DRY.containsMatchIn(x)) 0.25f else 0f) + (if (WARM.containsMatchIn(x)) 0.3f else 0f); Why.SNOW, Why.COLD -> if (WARM.containsMatchIn(x)) 0.5f else -0.1f; Why.HEAT -> if (WARM.containsMatchIn(x) || STEEL.containsMatchIn(x)) -0.6f else if (LIGHT.containsMatchIn(x)) 0.4f else 0f
        Why.FEAST, Why.EVENING, Why.YOU -> if (FINE.containsMatchIn(x)) 0.5f else if (WORK.containsMatchIn(x) || STEEL.containsMatchIn(x)) -0.4f else 0f; else -> 0f }

    /** [c] after their look into the wardrobe, or [c] itself. Once a day, and never on top of what you chose or what a scene did to their clothes, before a day has passed. */
    fun dress(c: Character, now: Long, rain: Float, snow: Float, feast: Boolean, zone: ZoneId = ZoneId.systemDefault()): Character { if (c.isPlayer || c.dead || c.kindOf != Kind.HUMAN || !c.ownTaste) return c
        val day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay(); val d = c.dressed
        // Somebody else changed their clothes: that counts from today.
        if (d == null || c.outfit.trim() != d.text) { if (d != null || c.outfit.trim() != c.template?.outfit?.trim().orEmpty()) return c.copy(dressed = Dressed(day, c.outfit.trim(), d?.usual?.takeIf { c.outfit.isBlank() } ?: usual(c), "", true)) }
        else if (day <= d.day + (if (d.yours) 1 else 0)) return c
        val usual = d?.usual ?: usual(c); val p = pick(c, now, rain, snow, feast, zone); val text = (p?.text ?: usual).trim()
        return c.copy(outfit = text, dressed = Dressed(day, text, usual, p?.why?.name.orEmpty())) }
    private fun usual(c: Character) = c.template?.outfit?.trim() ?: c.outfit.trim()

    /** For a chat: what they put on today and why; to be mentioned once at most. */
    fun note(c: Character, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String { val d = c.dressed ?: return ""; if (d.day != Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay() || d.text != c.outfit.trim() || d.text.isEmpty()) return ""
        if (d.yours) return if (c.wardrobe.none { it.text == d.text }) "" else " | KLEIDUNG: ${c.name.callName()} trägt heute, was der Spieler ausgesucht hat (${d.text}), und ${taste(c, d.text).told}. Das merkt man höchstens beiläufig, ehrlich und einmal."
        val w = Why.entries.firstOrNull { it.name == d.why } ?: return ""
        return " | KLEIDUNG: ${c.name.callName()} hat sich heute selbst umgezogen (${d.text}; Grund: ${w.told}). Höchstens einmal beiläufig erwähnen, nie aufzählen." }
    /** "Heute selbst ausgesucht: …, weil es regnet" */
    fun line(c: Character): String? { val d = c.dressed ?: return null; if (d.yours || d.text != c.outfit.trim()) return null; val w = Why.entries.firstOrNull { it.name == d.why } ?: return null; return tr("Selbst ausgesucht, ${w.title}", "Their own choice, ${w.title}") }
}
