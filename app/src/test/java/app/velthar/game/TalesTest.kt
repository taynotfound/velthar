package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class TalesTest {
    private fun u(t: String) = ChatMessage("user", t)
    private fun a(t: String, adult: Boolean = false) = ChatMessage("assistant", t, adult = adult)
    private val brann = Character(id = "b", name = "Brandt Eisenfaust"); private val runa = Character(id = "r", name = "Runa")
    private val bow = Story(id = "s1", title = "Das Fest der Raben", companionIds = listOf("b"), state = GameState(location = "Eichenbruck, Taverne"), messages = listOf(u("Ich gehe hinein."), a("Der Bürgermeister drückt dir im Regen den Eschenbogen in die Hand, und Brandt lacht."), a("Der Bürgermeister küsst dich auf den Mund, Regen, Eschenbogen.")))
    private val other = Story(id = "s2", title = "Der leere Turm", state = GameState(location = "Turm"), messages = listOf(u("Hoch."), a("Oben ist niemand.")))
    private val p = Profile(stories = listOf(bow, other), inventory = listOf("Eschenbogen", "Seil"), itemNotes = mapOf("Eschenbogen" to "aus »Das Fest der Raben« · 5.11."))

    @Test fun knowsWhichAdventureIsMeant() {
        val said = "Eigentlich wollte ich nur Kaffeebohnen holen, aber dann geschahen die Ereignisse in Eichenbruck, und so bin ich an den Bogen gekommen."
        assertEquals("s1", Tales.meant(said, p)?.id); assertEquals("a find is enough", "s1", Tales.meant("So bin ich damals übrigens an den Bogen gekommen, ganz ohne Geld.", p)?.id); assertEquals("s2", Tales.meant("Hab ich dir schon von »Der leere Turm« erzählt?", p)?.id)
        for (no in listOf("Ich war heute in der Taverne und dann zu Hause.", "Eichenbruck.", "Wie war dein Tag heute, meine Liebe?", "Gestern war ich einkaufen und dann beim Arzt.")) assertNull(no, Tales.meant(no, p))
        assertNull("not the one they are in", Tales.meant(said, p, except = "s1")); assertEquals("goes on telling", "s1", Tales.now("Und dann stand auf einmal der ganze Rat in Unterhosen vor uns.", listOf(u(said), a("Nein!")), p)?.id); assertNull(Tales.now("Und was machst du morgen so?", listOf(u(said)), p)) }

    @Test fun whoWasThereAndWhoWasNot() { val said = "Dann hat mir der Bürgermeister in Eichenbruck im Regen den Eschenbogen geschenkt."
        val far = Tales.note(said, emptyList(), p, listOf(runa)); assertTrue(far, "Runa war NICHT dabei" in far && "Eschenbogen" in far); assertFalse("nothing is given away", "drückt dir" in far)
        val near = Tales.note(said, emptyList(), p, listOf(brann)); assertTrue(near, "Brandt WAR DABEI" in near && "drückt dir" in near); assertFalse("nothing intimate", "küsst" in near)
        val secret = p.copy(stories = listOf(bow.copy(messages = bow.messages.map { it.copy(adult = true) }))); assertFalse("drückt dir" in Tales.note(said, emptyList(), secret, listOf(brann)))
        val both = Tales.note(said, emptyList(), p, listOf(brann, runa)); assertTrue("Runa war NICHT" in both && "Brandt WAR" in both); assertEquals("", Tales.note("Schönes Wetter heute, oder nicht?", emptyList(), p, listOf(runa))) }

    @Test fun itIsRememberedOnce() { val one = "Eigentlich wollte ich nur Kaffee, und dann kam Eichenbruck."; val two = "Und dann hatte ich plötzlich diesen Bogen in der Hand."
        val k = Tales.kept(runa, one, emptyList(), p); assertEquals(1, k.size); assertTrue("Kaffee" in k[0]); val m = Tales.kept(runa.copy(memories = listOf("x") + k), two, listOf(u(one)), p); assertEquals(2, m.size); assertTrue(m[1], "Kaffee" in m[1] && "Bogen" in m[1])
        assertEquals("the same twice", m, Tales.kept(runa.copy(memories = m), two, listOf(u(one)), p)); assertTrue(Tales.kept(brann, one, emptyList(), p).isEmpty()); assertTrue(Tales.kept(runa.copy(memories = k), "Dann war Eichenbruck da. " + "bla ".repeat(400), emptyList(), p).single().length < 650) }

    @Test fun beginningsAreUnderstood() { for (c in listOf(brann, runa)) { val s = Tales.starts(p, bow, c); assertTrue(s.size >= 2); s.forEach { assertEquals(it, "s1", Tales.meant(it, p)?.id) } }; assertEquals(listOf("s1", "s2"), Tales.open(p.copy(stories = listOf(bow.copy(lastPlayed = 9), other.copy(lastPlayed = 5), Story(title = "Leer")))).map { it.id }) }
}
