package app.velthar.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ItemEmojiTest {
    @Test fun theThingItselfDecides() { mapOf("Kletterhaken" to "🪝", "Lederhelm" to "🪖", "Silberschlüssel" to "🔑", "Goldring" to "💍", "Brief der Gräfin" to "✉️", "Liebesbriefe" to "✉️", "Kompass" to "🧭", "Drei kandierte Käfer" to "🐞", "Ein Messingknopf" to "🔘", "Tasche voller Knöpfe" to "👝",
        "Kupferdraht" to "🪙", "Metallspan" to "✨", "Streitaxt" to "🪓", "Kräutertee" to "🍵", "12 Pfeile" to "🏹", "Kreide & Wachstafel" to "🖍️", "Climbing hook" to "🪝", "Love letter" to "✉️", "Wooden shield" to "🛡️", "Namensliste der Ertrunkenen" to "✨", "Lampenöl" to "🏺", "Weinflasche" to "🍶").forEach { (n, e) -> assertEquals(n, e, emojiFor(n)) } }
}
