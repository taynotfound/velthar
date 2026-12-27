package app.velthar.ui.street

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import app.velthar.ai.Portraits
import app.velthar.data.Character

/** The skin of a figure as their picture shows it, so that nobody looks like someone else in the street. All of it stays on the phone. */
internal object Tones {
    private val seen = java.util.concurrent.ConcurrentHashMap<String, Color>(); private val NONE = Color.Transparent
    /** From light to dark. */
    val SKINS = listOf(0xFFF0CDB0, 0xFFE3B48F, 0xFFC68E66, 0xFF9A6644, 0xFF6E452E).map { Color(it) }
    /** The painted portraits that come with the app hang in the dark; what they show is written down here. */
    private val PRESET = mapOf("p_lizard" to 0xFF6E8F3C, "p_orc_chief" to 0xFF7C8F4E, "p_tiefling" to 0xFF8E5A7E, "p_ghost" to 0xFFC9D6DC, "p_marten" to 0xFF4A464C, "p_werewolf" to 0xFF45464E, "pim" to 0xFF7E9E44,
        "p_masked" to 0xFFC68E66, "aurel" to 0xFFE3B48F, "brann" to 0xFFE3B48F, "harrik" to 0xFFE3B48F, "p_knight" to 0xFFE3B48F, "p_alchemist" to 0xFFE3B48F, "sorrel" to 0xFFEBC09F, "p_pirate" to 0xFFE3B48F).mapValues { Color(it.value) }

    private val HAIR = mapOf("aurel" to 0xFF33261F, "vex" to 0xFF1D1A20, "kaelen" to 0xFF1F1B1D, "ysolde" to 0xFF1D1A20, "brann" to 0xFF2A211C, "sorrel" to 0xFF8E8880, "p_knight" to 0xFF2A211C, "p_vampire" to 0xFF1D1719, "p_fox_spirit" to 0xFF9C3A1C, "p_pirate" to 0xFF3B2A20, "p_masked" to 0xFF2B1D18, "p_ghost" to 0xFF4A3C36, "p_alchemist" to 0xFF6A5A50,
        "p_elf_ranger" to 0xFF2B2320, "p_orc_chief" to 0xFF1F1D1B, "p_old_wizard" to 0xFFD8D4CB, "p_tiefling" to 0xFF1D1A22).mapValues { Color(it.value) }
    fun hairOf(c: Character): Color? = picture(c)?.takeIf(Portraits::isPreset)?.let { HAIR[it.removePrefix(Portraits.PREFIX)] }

    private fun picture(c: Character) = c.portrait ?: Portraits.forTemplate(c.fromTemplate)
    fun known(c: Character) = picture(c).let { it == null || Portraits.isPreset(it) || seen.containsKey(it) }
    fun of(c: Character): Color? = picture(c)?.let { if (Portraits.isPreset(it)) PRESET[it.removePrefix(Portraits.PREFIX)] ?: SKINS[0] else seen[it]?.takeIf { t -> t != NONE } }
    /** Looks at the pictures that have not been looked at yet. Not on the main thread. */
    fun learn(ctx: Context, all: List<Character>) = all.filterNot(::known).forEach { c -> val p = picture(c)!!; seen[p] = Portraits.load(ctx, p, 128)?.let(::read) ?: NONE }

    /** The tone of the face in the middle of a portrait; null when nothing there looks like skin. */
    fun read(b: Bitmap): Color? {
        val found = mutableListOf<Float>(); val hsv = FloatArray(3)
        for (j in 0 until 48) for (i in 0 until 40) { val p = b.getPixel((b.width * (0.29f + i * 0.0105f)).toInt().coerceIn(0, b.width - 1), (b.height * (0.14f + j * 0.0105f)).toInt().coerceIn(0, b.height - 1))
            android.graphics.Color.colorToHSV(p, hsv); val (h, s, v) = hsv; if ((h < 45f || h > 349f) && s in 0.12f..0.72f && v > 0.3f) found += (p shr 16 and 255) * 0.3f + (p shr 8 and 255) * 0.59f + (p and 255) * 0.11f }
        if (found.size < 160) return null
        // The lit side of the face counts, not the shadow and not the shine.
        found.sort(); val l = found.subList((found.size * 0.72f).toInt(), (found.size * 0.9f).toInt() + 1).average()
        return SKINS[when { l > 140 -> 0; l > 116 -> 1; l > 92 -> 2; l > 68 -> 3; else -> 4 }]
    }
}
