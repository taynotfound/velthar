package app.velthar.game

import app.velthar.data.tr

/** The parts an outfit is put together from. What comes out is a plain description: everybody who reads it, person or model, knows what is meant. */
object Outfits {
    class Part(private val de: String, private val en: String) { val name get() = tr(de, en) }
    class Shade(private val de: String, private val en: String, val argb: Long) { val name get() = tr(de, en); fun said(text: String) = Regex("(?i)(?<!\\p{L})($de(e|es|er|en|em)?|$en)(?!\\p{L})").containsMatchIn(text) }
    val CLOTHES = listOf(Part("Reisemantel", "Travelling coat"), Part("Kleid", "Dress"), Part("Abendkleid", "Evening gown"), Part("Zauberrobe", "Wizard's robe"), Part("Rüstung", "Armour"), Part("Lederjacke", "Leather jacket"), Part("Festlicher Anzug", "Festive suit"), Part("Leinenhemd", "Linen shirt"), Part("Hoodie und Jeans", "Hoodie and jeans"), Part("Schürze", "Apron"))
    val SHADES = listOf(Shade("Schwarz", "black", 0xFF2A2730), Shade("Weiß", "white", 0xFFECE8DF), Shade("Grau", "grey", 0xFF8D9096), Shade("Rot", "red", 0xFFB03A34), Shade("Orange", "orange", 0xFFD9803A), Shade("Gold", "gold", 0xFFD9AE55), Shade("Grün", "green", 0xFF477A4C), Shade("Türkis", "turquoise", 0xFF2F8F8C), Shade("Blau", "blue", 0xFF3C5F9E), Shade("Violett", "violet", 0xFF7450A0), Shade("Rosa", "pink", 0xFFD97FA2), Shade("Braun", "brown", 0xFF76502F))
    val HEADS = listOf(Part("ohne Hut", "no hat"), Part("Hut", "Hat"), Part("Kapuze", "Hood"), Part("Spitzhut", "Pointed hat"), Part("Helm", "Helmet"))
    /** "Reisemantel in Grün, Kapuze, silberne Brosche" */
    fun words(clothes: Part, shade: Shade?, head: Part?, extra: String) = listOfNotNull(clothes.name + (shade?.let { tr(" in ", " in ") + it.name }.orEmpty()), head?.name, extra.trim().trim(',').ifBlank { null }).joinToString(", ").take(200)
}
