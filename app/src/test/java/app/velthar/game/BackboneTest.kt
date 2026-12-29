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
        assertNull("not to somebody who needs them", Backbone.pull(t("Ich bin so traurig. Kannst du mir helfen?"))); assertNull(Backbone.pull(emptyList()))
        for (x in listOf("Mir geht es schlecht, oder?", "Mir geht's heute echt nicht so gut. Kannst du kommen?", "Ich fühle mich so leer.", "Ich hatte einen schlechten Tag.")) assertTrue(x, Backbone.low(x)); assertFalse(Backbone.low("Mir geht es gut.")) }
    @Test fun theyStandByIt() { val n = Backbone.note(ys, t("Nein. Das gebe ich niemandem.", "Ach komm, bitte!")); assertTrue(n, "»Nein.«" in n && "BLEIBT beim Nein" in n && "Nähe heißt nicht Zustimmung" in n && "{N}" !in n); assertEquals("", Backbone.note(ys, t("Guten Morgen.")))
        assertFalse("Nähe heißt" in Backbone.note(ys.copy(affection = 5), t("Du bist toll."))) }
    @Test fun aroundTheFire() { val da = Templates.companion("dagny")!!.toCharacter(); val all = listOf(da, ys); fun a(c: Character, x: String) = ChatMessage("assistant", x, speaker = c.name)
        val n = Backbone.table(all, listOf(ChatMessage("user", "Erzähl!"), a(ys, "Nein."), a(da, "Tee?"), ChatMessage("user", "Ach komm, bitte!"))); assertTrue(n, "Ysolde hat Nein gesagt" in n && "Dagny findet" in n)
        assertTrue("Dagny sieht es ANDERS" in Backbone.table(all, t("Dagny, das war gut, oder?"))); assertEquals("", Backbone.table(all, t("Guten Abend."))); assertEquals("", Backbone.table(emptyList(), t("Gut, oder?"))) }
    @Test fun noTools() { val so = Templates.companion("sorrel")!!.toCharacter(); val da = Templates.companion("dagny")!!.toCharacter(); assertTrue("Sorrel" in Backbone.tale(listOf(da, so), "Ich stehle dem Bettler den Beutel.", 1) || "Dagny" in Backbone.tale(listOf(da, so), "Ich stehle dem Bettler den Beutel.", 1))
        assertTrue("kein Werkzeug" in Backbone.tale(listOf(da), "„Dagny, geh da rein.“", 1)); assertTrue("kein Werkzeug" in Backbone.tale(listOf(da), "Ich schicke Dagny vor.", 1)); assertTrue("eigenem Antrieb" in Backbone.tale(listOf(da), "Ich gehe weiter.", 4))
        for (x in listOf("Ich gehe weiter.", "(Starte die erste Szene.)", "Ich setze mich neben Dagny.")) assertEquals(x, "", Backbone.tale(listOf(da), x, 1)); assertEquals("", Backbone.tale(emptyList(), "Ich töte ihn.", 1)) }
    @Test fun closeAndStillSomebody() { val f = Filters()
        fun w(h: List<ChatMessage>, at: Embers.At = Embers.At.THERE) = Embers.will(h, f, ys, at)
        assertTrue("bleibt beim Nein" in w(t("*küsst dich* Nein. Heute nicht.", "Ach komm, bitte!"))); assertTrue("kühlt Ysolde sofort ab" in w(t("Hm.", "Mach schon.")))
        assertTrue("NICHT darauf ein" in w(listOf(ChatMessage("user", "Feigling."), ChatMessage("assistant", "Sag das nicht noch mal.", affection = -3), ChatMessage("user", "*Ich küsse dich.*"))))
        val seen = (1..4).map { n -> w(List(n) { ChatMessage("assistant", "Hm.") } + ChatMessage("user", "*Ich küsse dich.*"), Embers.At.NEARING) }; assertEquals("", w(List(5) { ChatMessage("assistant", "Hm.") } + ChatMessage("user", "*Ich küsse dich.*"))); assertEquals(4, seen.toSet().size); assertTrue(seen.all { "EIGENER WILLE" in it }) }
    @Test fun oneEveningIsOneEvening() {
        fun h(vararg d: Int) = d.map { ChatMessage("assistant", "Hm.", affection = it) } + ChatMessage("user", "*Ich nehme deine Hand.*")
        assertEquals(2, Backbone.earned(2, h(0, 1))); assertEquals(1, Backbone.earned(3, h(2, 1))); assertEquals(0, Backbone.earned(3, h(2, 1, 1, 1))); assertEquals(2, Backbone.earned(2, h(3, 3, 0, 0, 0, 0, 0))); assertEquals(-3, Backbone.earned(-3, h(3, 3))) }
    @Test fun charmIsNoShortcut() { assertEquals(0, Backbone.earned(3, t("Nein.", "Bitte, bitte!"))); assertEquals(1, Backbone.earned(3, t("Du bist wunderschön."))); assertEquals(0, Backbone.earned(2, t("Du bist wunderschön.", "Hm.", "Du bist toll."))); assertEquals(3, Backbone.earned(3, t("Ich habe dir das Buch deiner Mutter gefunden."))); assertEquals(-2, Backbone.earned(-2, t("Bitte!"))) }
}
