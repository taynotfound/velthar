package app.velthar.ui.street

import androidx.compose.ui.graphics.Color
import app.velthar.data.Character
import app.velthar.data.template
import app.velthar.data.appearanceSource
import app.velthar.data.items

/** What the words about a character say of their looks; null where they say nothing. */
internal class Dress(val cloth: Color?, val hair: Color?, val skin: Color?, val hat: Float?, val beard: Boolean = false, val marks: Set<Extra> = emptySet(), val size: Float = 1f)

private val COLOURS = listOf(
    "kupfer|copper|rotblond|ginger" to 0xFFB5562A, "silber|silver" to 0xFFC3C9D0, "platin|platinum" to 0xFFE9E2CF, "blond|gold" to 0xFFD9AE55, "türkis|turquoise|teal|petrol" to 0xFF2F8F8C, "violett|lila|purple|violet" to 0xFF7450A0, "rosa|pink" to 0xFFD97FA2,
    "schwarz|black|raven|raben" to 0xFF2A2730, "weiß|weiss|white" to 0xFFECE8DF, "grau|grey|gray" to 0xFF8D9096, "braun|brown|leder|leather|kastanie|chestnut" to 0xFF76502F, "(?<![bh])rot(e[mnrs]?)?\\b|\\bred(dish)?\\b|rötlich|scharlach|crimson" to 0xFFB03A34, "blau|blue" to 0xFF3C5F9E, "grün|green" to 0xFF477A4C, "gelb|yellow" to 0xFFDDB243, "orange" to 0xFFD9803A,
).map { (words, c) -> Regex(words) to Color(c) }
private val HAIR_WORDS = Regex("haar|hair|locken|curls|zopf|zöpfe|braid|mähne|mane|strähn|streak|fell|\\bfur\\b")
private val WORN_FUR = Regex("collar|cloak|coat|kragen|mantel|umhang|gefüttert|lined|weste|vest")
private val WORN = Regex("coat|mantel|jacke|jacket|\\brobe|kleid|dress|cloak|umhang|gewand|weste|\\bvest|jerkin|apron|schürze|tuni[ck]|hemd|shirt|uniform|hoodie|pull|anzug|\\bsuit|clothes|armou?r|rüstung|bluse|blouse|kimono|overall")
private val SKIN_WORDS = Regex("haut|\\bskin|teint|complexion|schuppen|\\bscales")

private fun colour(s: String) = COLOURS.mapNotNull { (r, c) -> r.find(s)?.let { it.range.first to c } }.minByOrNull { it.first }?.second

/** Reads hair, skin, coat and headwear from the description of [c], in German or English. */
/** What [folkOf] reads to find a body for [c]. */
internal fun dressWords(c: Character) = listOf(c.look.ifBlank { c.template?.look.orEmpty() }, c.tagline, c.appearanceSource).joinToString(" | ")
/** Where a look leaves open whether it is a woman or a man, the rest of the sheet often says it. */
internal fun aboutWords(c: Character) = c.categories.filterKeys { it != "Aussehen" }.values.joinToString(" | ")
/** What the sheet says; what it leaves open comes from the words the portrait was painted from. */
/** What they have put on since they were painted: an outfit of the player's, or one they changed into in a scene. */
internal fun wornOf(c: Character) = (listOf(c.outfit.trim().takeIf { it != c.template?.outfit?.trim() }.orEmpty()) + app.velthar.game.Gear.on(c, if (c.isPlayer) c.gear.values.toList() else c.items).filterKeys { it == app.velthar.game.Gear.Slot.HEAD || it == app.velthar.game.Gear.Slot.BODY }.values).filter { it.isNotBlank() }.joinToString(", ")
private val BARE = Regex("(ohne|kein\\w*|without( a)?|no) (hut|helm|kapuze|hat|helmet|hood)\\w*", RegexOption.IGNORE_CASE)
internal fun dressOf(c: Character): Dress { val d = dressOf(c.appearanceSource); val p = dressOf(c.look.ifBlank { c.template?.look.orEmpty() }); val on = wornOf(c); val w = dressOf(on.replace(BARE, " "))
    // A new outfit brings its own headwear or none is said; hair stays hair.
    val hat = w.hat?.takeIf { it in HEADWEAR } ?: (d.hat ?: p.hat).let { if (it in HEADWEAR && BARE.containsMatchIn(on)) null else it }
    return Dress(w.cloth ?: d.cloth ?: p.cloth, d.hair ?: p.hair, d.skin ?: p.skin, hat, d.beard || p.beard, d.marks + p.marks, minOf(d.size, p.size)) }
private val HEADWEAR = setOf<Float?>(1f, 2f, 3f, 5f)
/** What marks someone as no ordinary human. */
private fun marksOf(s: String) = setOfNotNull(Extra.HORNS.takeIf { Regex("hörner|gehörnt|\\bhorns\\b|horned|tiefling").containsMatchIn(s) }, Extra.EARS.takeIf { Regex("\\bel[fb](e|en|in|isch\\w*)?\\b|\\w+el[fb]e?\\b|\\belven|elvish|(spitze|lange|pointed|pointy|bat) (ohren|ears)|spitzohr|fledermausohr|goblin|gremlin|kobold|\\bork|\\borc\\b|\\btroll").containsMatchIn(s.replace("zwölf", "")) },
    Extra.FOX.takeIf { Regex("(fuchs|katzen|wolfs|tier)ohr|(fox|cat|wolf|animal) ears|fox spirit|fuchsgeist|kitsune|\\bneko").containsMatchIn(s) },
    Extra.WOLF.takeIf { Regex("werwolf|werewolf|wolfs?(mensch|mann)|wolfman|wolf head").containsMatchIn(s) }, Extra.LIZARD.takeIf { Regex("echsen(krieger|mensch|volk|wesen|mann|frau)|lizard(folk|man| warrior|kin)|drachenblüt|dragonborn").containsMatchIn(s) }, Extra.TUSKS.takeIf { Regex("hauer|\\btusks?\\b|\\bork(s|in|krieger|-|\\b)|\\borc\\b").containsMatchIn(s) })
internal fun dressOf(text: String): Dress {
    val parts = text.lowercase().split(Regex("[,;|.\\n]| und | and | mit | with ")).filter { it.isNotBlank() }
    val hair = parts.filter { HAIR_WORDS.containsMatchIn(it) && !WORN_FUR.containsMatchIn(it) }; val skin = parts.filter { SKIN_WORDS.containsMatchIn(it) }; val rest = parts - hair.toSet() - skin.toSet()
    val tone = skin.firstNotNullOfOrNull { s -> when { Regex("dunkel|dark|ebenholz|ebony|schwarz|black").containsMatchIn(s) -> Color(0xFF6E452E); Regex("braun|brown|bronze|oliv|gebräunt|\\btan(ned)?\\b|weathered|wettergegerbt").containsMatchIn(s) -> Color(0xFFB07A52); Regex("hell|blass|pale|fair|light|porzellan").containsMatchIn(s) -> Color(0xFFF3D6BF); else -> colour(s) } }
    val all = rest.joinToString(","); val hat = when { Regex("helm").containsMatchIn(all) -> 3f; Regex("spitzhut|spitzer hut|spitzen hut|zauberhut|hexenhut|(pointed|wizard|witch)\\S* hat").containsMatchIn(all) -> 5f; Regex("\\bhut\\b|\\bhat\\b|krempe").containsMatchIn(all) -> 2f; Regex("kapuze|hood").containsMatchIn(all) -> 1f; hair.any { !Regex("bart|beard").containsMatchIn(it) && Regex("lang|long|hüft|waist|zopf|braid").containsMatchIn(it) } -> 4f; hair.any { Regex("kurz|short|bob").containsMatchIn(it) } -> 0f; else -> null }
    // What they wear comes first, then any other colour that is not in their eyes; "dark" makes it darker.
    val plain = rest.filterNot { Regex("auge|eye|ring|zahn|tooth|spange|clasp|horn|\\bbart|vollbart|\\bbeard").containsMatchIn(it) }; val cloth = (plain.filter { WORN.containsMatchIn(it) } + plain).firstNotNullOfOrNull { p -> colour(p)?.let { if (Regex("dunkel|\\bdark").containsMatchIn(p)) androidx.compose.ui.graphics.lerp(it, Color(0xFF14141C), 0.32f) else it } } ?: plain.filter { WORN.containsMatchIn(it) }.firstNotNullOfOrNull { p -> Color(0xFF2B2932).takeIf { Regex("dunkel|\\bdark").containsMatchIn(p) } }
    return Dress(cloth, (hair.ifEmpty { parts.filter { Regex("bart\\b|\\bbeard").containsMatchIn(it) } }).let { h -> h.firstNotNullOfOrNull(::colour) ?: Color(0xFF2B211C).takeIf { h.any { Regex("dunkel|dunkle|\\bdark").containsMatchIn(it) } } }, tone, hat, Regex("\\bbart|vollbart|bärtig|\\bbeard").containsMatchIn(text.lowercase()) && !Regex("kein(en)? bart|bartlos|no beard|beardless").containsMatchIn(text.lowercase()), marksOf(text.lowercase()), if (SMALL.containsMatchIn(text.lowercase())) 0.82f else if (Regex("\\bzwerg|\\bdwar(f|ven)|halbling|halfling|\\bgnom").containsMatchIn(text.lowercase())) 0.78f else 1f)
}
