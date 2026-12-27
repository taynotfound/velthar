package app.velthar.ui.street

import androidx.compose.ui.graphics.Color
import app.velthar.data.Character
import app.velthar.data.template
import app.velthar.data.appearanceSource

/** What the words about a character say of their looks; null where they say nothing. */
internal class Dress(val cloth: Color?, val hair: Color?, val skin: Color?, val hat: Float?, val beard: Boolean = false)

private val COLOURS = listOf(
    "kupfer|copper|rotblond|ginger" to 0xFFB5562A, "silber|silver" to 0xFFC3C9D0, "platin|platinum" to 0xFFE9E2CF, "blond|gold" to 0xFFD9AE55, "türkis|turquoise|teal|petrol" to 0xFF2F8F8C, "violett|lila|purple|violet" to 0xFF7450A0, "rosa|pink" to 0xFFD97FA2,
    "schwarz|black|raven|raben" to 0xFF2A2730, "weiß|weiss|white" to 0xFFECE8DF, "grau|grey|gray" to 0xFF8D9096, "braun|brown|leder|leather|kastanie|chestnut" to 0xFF76502F, "(?<![bh])rot(e[mnrs]?)?\\b|\\bred(dish)?\\b|rötlich|scharlach|crimson" to 0xFFB03A34, "blau|blue" to 0xFF3C5F9E, "grün|green" to 0xFF477A4C, "gelb|yellow" to 0xFFDDB243, "orange" to 0xFFD9803A,
).map { (words, c) -> Regex(words) to Color(c) }
private val HAIR_WORDS = Regex("haar|hair|locken|curls|zopf|zöpfe|braid|mähne|mane|fell|\\bfur\\b")
private val WORN_FUR = Regex("collar|cloak|coat|kragen|mantel|umhang|gefüttert|lined|weste|vest")
private val SKIN_WORDS = Regex("haut|\\bskin|teint|complexion")

private fun colour(s: String) = COLOURS.mapNotNull { (r, c) -> r.find(s)?.let { it.range.first to c } }.minByOrNull { it.first }?.second

/** Reads hair, skin, coat and headwear from the description of [c], in German or English. */
/** What [folkOf] reads to find a body for [c]. */
internal fun dressWords(c: Character) = listOf(c.look.ifBlank { c.template?.look.orEmpty() }, c.tagline, c.appearanceSource).joinToString(" | ")
/** Where a look leaves open whether it is a woman or a man, the rest of the sheet often says it. */
internal fun aboutWords(c: Character) = c.categories.filterKeys { it != "Aussehen" }.values.joinToString(" | ")
/** What the sheet says; what it leaves open comes from the words the portrait was painted from. */
internal fun dressOf(c: Character): Dress { val d = dressOf(c.appearanceSource); val p = dressOf(c.look.ifBlank { c.template?.look.orEmpty() })
    return Dress(d.cloth ?: p.cloth, d.hair ?: p.hair, d.skin ?: p.skin, d.hat ?: p.hat, d.beard || p.beard) }
internal fun dressOf(text: String): Dress {
    val parts = text.lowercase().split(Regex("[,;|.\\n]| und | and | mit | with ")).filter { it.isNotBlank() }
    val hair = parts.filter { HAIR_WORDS.containsMatchIn(it) && !WORN_FUR.containsMatchIn(it) }; val skin = parts.filter { SKIN_WORDS.containsMatchIn(it) }; val rest = parts - hair.toSet() - skin.toSet()
    val tone = skin.firstNotNullOfOrNull { s -> when { Regex("dunkel|dark|ebenholz|ebony|schwarz|black").containsMatchIn(s) -> Color(0xFF6E452E); Regex("braun|brown|bronze|oliv|gebräunt|\\btan(ned)?\\b|weathered|wettergegerbt").containsMatchIn(s) -> Color(0xFFB07A52); Regex("hell|blass|pale|fair|light|porzellan").containsMatchIn(s) -> Color(0xFFF3D6BF); else -> colour(s) } }
    val all = rest.joinToString(","); val hat = when { Regex("helm").containsMatchIn(all) -> 3f; Regex("\\bhut\\b|\\bhat\\b|krempe").containsMatchIn(all) -> 2f; Regex("kapuze|hood").containsMatchIn(all) -> 1f; hair.any { Regex("lang|long|hüft|waist|zopf|braid").containsMatchIn(it) } -> 4f; hair.any { Regex("kurz|short|bob").containsMatchIn(it) } -> 0f; else -> null }
    return Dress(rest.filterNot { Regex("auge|eye").containsMatchIn(it) }.firstNotNullOfOrNull(::colour), (hair.ifEmpty { parts.filter { Regex("bart\\b|\\bbeard").containsMatchIn(it) } }).let { h -> h.firstNotNullOfOrNull(::colour) ?: Color(0xFF2B211C).takeIf { h.any { Regex("dunkel|dunkle|\\bdark").containsMatchIn(it) } } }, tone, hat, Regex("\\bbart|vollbart|bärtig|\\bbeard").containsMatchIn(text.lowercase()) && !Regex("kein(en)? bart|bartlos|no beard|beardless").containsMatchIn(text.lowercase()))
}
