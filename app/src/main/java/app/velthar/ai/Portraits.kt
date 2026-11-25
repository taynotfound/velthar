package app.velthar.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import app.velthar.data.tr

/**
 * Where a portrait comes from. A character's `portrait` is a file name in filesDir/images, or "preset:<id>"
 * for one of the pictures shipped in assets/portraits (no copy needed, works offline).
 */
object Portraits {
    const val PREFIX = "preset:"

    data class Preset(val id: String, val de: String, val en: String) { val label get() = tr(de, en) }

    /** Template companions have their own picture; the generic ones can be picked for any character. */
    val TEMPLATES = setOf("ysolde", "brann", "mirelle", "kaelen", "pim", "dagny", "sorrel", "aurel", "vex", "juna", "harrik")
    val GENERIC = listOf(
        Preset("p_elf_ranger", "Elfen-Waldläuferin", "Elf ranger"), Preset("p_orc_chief", "Ork-Häuptling", "Orc chief"),
        Preset("p_vampire", "Vampirfürstin", "Vampire noble"), Preset("p_fox_spirit", "Fuchsgeist", "Fox spirit"),
        Preset("p_alchemist", "Zwergen-Alchemistin", "Dwarf alchemist"), Preset("p_tiefling", "Gehörnter Schurke", "Horned rogue"),
        Preset("p_old_wizard", "Alter Zauberer", "Old wizard"), Preset("p_masked", "Maskenträgerin", "Masked lady"),
        Preset("p_knight", "Messingritter", "Brass knight"), Preset("p_werewolf", "Werwolf", "Werewolf"),
        Preset("p_marten", "Laternenmarder", "Lantern marten"), Preset("p_ghost", "Geisterfrau", "Ghost"),
        Preset("p_pirate", "Piratenkapitänin", "Pirate captain"), Preset("p_lizard", "Echsenkrieger", "Lizardfolk warrior"),
    )
    val ALL: List<String> get() = TEMPLATES.toList() + GENERIC.map { it.id }

    fun isPreset(name: String?) = name?.startsWith(PREFIX) == true
    fun forTemplate(templateId: String?) = templateId?.takeIf { it in TEMPLATES }?.let { PREFIX + it }

    /** Decodes a stored or preset portrait, downsampled to about [maxPx]. */
    fun load(ctx: Context, name: String, maxPx: Int = 512): Bitmap? = runCatching {
        if (isPreset(name)) ctx.assets.open("portraits/${name.removePrefix(PREFIX)}.webp").use { BitmapFactory.decodeStream(it) }
        else {
            val f = ImageGen.file(ctx, name)
            if (!f.exists()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxPx) sample *= 2
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }.getOrNull()

    /** A photo from the gallery: centre square, 512 px, saved as a new portrait file. */
    fun importPhoto(ctx: Context, uri: Uri): String {
        val src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: throw IllegalStateException(tr("Bild konnte nicht gelesen werden", "Couldn't read the picture"))
        val side = minOf(src.width, src.height)
        val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val scaled = if (side > 512) Bitmap.createScaledBitmap(square, 512, 512, true) else square
        return ImageGen.save(ctx, scaled, "upload_${System.currentTimeMillis()}.jpg")
    }
}
