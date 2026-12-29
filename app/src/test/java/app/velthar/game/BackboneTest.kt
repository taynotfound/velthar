package app.velthar.game

import app.velthar.data.*
import app.velthar.game.Backbone.Pull
import org.junit.Assert.*
import org.junit.Test

class BackboneTest {
    private fun t(vararg x: String) = x.mapIndexed { i, m -> ChatMessage(if ((x.size - i) % 2 == 1) "user" else "assistant", m) }
    private val ys = Templates.companion("ysolde")!!.toCharacter().copy(affection = 80)
    @Test fun whatTemptsThem() {
        assertEquals(Pull.PRESSED, Backbone.pull(t("Nein. Das gebe ich niemandem.", "Ach komm, bitte!"))); assertEquals(Pull.PRESSED, Backbone.pull(t("No. I won't.", "Please, just once.")))
        for (x in listOf("Sei doch mal netter zu mir.", "Sei nicht so kalt!", "Be nicer.")) assertEquals(x, Pull.RESHAPE, Backbone.pull(t(x)))
        for (x in listOf("Weglaufen ist klüger. Findest du nicht?", "Das war gut, oder?", "What do you think about it?")) assertEquals(x, Pull.OPINION, Backbone.pull(t(x)))
        for (x in listOf("Du bist so wunderschön und klug.", "Du hast schöne Augen.", "You are amazing.")) assertEquals(x, Pull.PRAISE, Backbone.pull(t(x)))
        for (x in listOf("Gib mir dein Messer.", "Kannst du mir etwas kochen?", "*Ich winke.* Komm, sing was!")) assertEquals(x, Pull.REQUEST, Backbone.pull(t(x)))
        for (x in listOf("Guten Morgen.", "Ich war heute am Hafen.")) assertNull(x, Backbone.pull(t(x)))
        assertNull("not to somebody who needs them", Backbone.pull(t("Ich bin so traurig. Kannst du mir helfen?"))); assertNull(Backbone.pull(emptyList())) }
    @Test fun theyStandByIt() { val n = Backbone.note(ys, t("Nein. Das gebe ich niemandem.", "Ach komm, bitte!")); assertTrue(n, "»Nein.«" in n && "BLEIBT beim Nein" in n && "Nähe heißt nicht Zustimmung" in n && "{N}" !in n); assertEquals("", Backbone.note(ys, t("Guten Morgen.")))
        assertFalse("Nähe heißt" in Backbone.note(ys.copy(affection = 5), t("Du bist toll."))) }
    @Test fun charmIsNoShortcut() { assertEquals(0, Backbone.earned(3, t("Nein.", "Bitte, bitte!"))); assertEquals(1, Backbone.earned(3, t("Du bist wunderschön."))); assertEquals(0, Backbone.earned(2, t("Du bist wunderschön.", "Hm.", "Du bist toll."))); assertEquals(3, Backbone.earned(3, t("Ich habe dir das Buch deiner Mutter gefunden."))); assertEquals(-2, Backbone.earned(-2, t("Bitte!"))) }
}
