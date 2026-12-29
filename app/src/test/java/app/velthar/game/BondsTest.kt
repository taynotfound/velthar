package app.velthar.game

import app.velthar.data.Character
import org.junit.Assert.*
import org.junit.Test

class BondsTest {
    private fun c(id: String, warm: Int, facts: List<String> = emptyList()) =
        Character(id = id, name = "$id Nachname", traits = mapOf("liebevoll" to warm, "fuersorge" to warm), playerFacts = facts)

    @Test fun warmAlikesBecomeFriendsAndGossip() {
        var a = c("juna", 8, listOf("hat Angst vor Schiffen", "mag Schiffe aus Papier", "ist verliebt")); var b = c("brann", 7)
        repeat(12) { i -> val (x, y) = Bonds.meet(a, b, "🍺 Taverne", i * 1000L); a = x; b = y }
        val ba = b.bonds.single()
        assertTrue("${ba.score}", ba.score >= 25)
        assertEquals(ba.score, a.bonds.single().score)                     // both sides agree
        assertEquals(listOf("mag Schiffe aus Papier"), ba.heard)          // told once, not twelve times – and nothing told in confidence
        assertTrue(Bonds.note(b), Bonds.note(b).contains("von juna: mag Schiffe aus Papier"))
    }

    @Test fun coldOppositesDriftApartAndKeepSecrets() {
        var a = c("aurel", -10, listOf("mag Honig")); var b = c("ysolde", 10)
        repeat(10) { i -> val (x, y) = Bonds.meet(a, b, "Markt", i.toLong()); a = x; b = y }
        assertTrue("${b.bonds.single().score}", b.bonds.single().score < 25)
        assertTrue(b.bonds.single().heard.isEmpty())
    }

    @Test fun dramaFollowsTheBond() {
        val brann = c("brann", 0).copy(bonds = listOf(app.velthar.data.Bond("juna", "Liadan Weber", score = 40), app.velthar.data.Bond("vex", "Berenike", score = -40)))
        assertTrue(Bonds.drama(brann, "Liadan ist echt nervig", emptyMap()).contains("in Schutz"))
        assertTrue(Bonds.drama(brann, "Was hältst du von Berenike?", emptyMap()).contains("Rivalen"))
        assertTrue(Bonds.drama(brann, "Hallo", mapOf("vex" to 9)).contains("viel Zeit mit Berenike"))
        assertEquals("", Bonds.drama(brann, "Hallo", mapOf("vex" to 2)))
    }

    @Test fun friendshipDateIsKept() {
        var a = c("juna", 8); var b = c("brann", 7)
        repeat(15) { i -> val (x, y) = Bonds.meet(a, b, "Taverne", 1000L + i); a = x; b = y }
        val since = a.bonds.single().friendsSince
        assertTrue("$since", since in 1001L..1014L)                      // set when they crossed the line, then kept
    }

    @Test fun overheardNeedsTwoVoices() {
        val a = c("juna", 5); val b = c("brann", 5)
        val ok = app.velthar.ai.Overheard.parse("""{"topic":"Schiffe","lines":[{"who":"juna","text":"Hallo."},{"who":"brann","text":"Na?"},{"who":"juna","text":"*grinst* Nichts."}]}""", a, b)
        assertEquals(3, ok!!.second.size)
        assertEquals("brann", ok.second[1].who)
        assertNull(app.velthar.ai.Overheard.parse("""{"lines":[{"who":"juna","text":"a b"},{"who":"juna","text":"c d"},{"who":"juna","text":"e f"}]}""", a, b))
    }

    @Test fun gazettePrintsTheWeek() {
        val now = 100L * 86_400_000L
        var a = c("juna", 8, listOf("hasst Schiffe")); var b = c("brann", 7)
        repeat(15) { i -> val (x, y) = Bonds.meet(a, b, "Taverne", now - 86_400_000L + i); a = x; b = y }
        val talk = app.velthar.data.Talk("juna", "brann", "Taverne", now - 1000, "Schiffe")
        val items = Gazette.week(listOf(a, b), listOf(talk), now)
        assertTrue(items.joinToString { it.title }, items.any { it.emoji == "🤝" } && items.any { it.emoji == "👂" } && items.any { it.emoji == "🗞️" })
        assertTrue(Gazette.week(listOf(a, b), emptyList(), now + 30 * 86_400_000L).none { it.emoji == "🤝" })   // old news is not printed
        val p = Gazette.parse("## „Brandt und Liadan versöhnt“\n\n" + "Man sah sie *wieder* in der Taverne. ".repeat(4) + "\nMehr nächste Woche.", 7)!!
        assertEquals("Brandt und Liadan versöhnt", p.title); assertTrue('*' !in p.text && p.text.endsWith("\n\nMehr nächste Woche."))
        assertNull(Gazette.parse("Entschuldigung, das geht nicht.", 7))
        assertTrue(Gazette.notes(items).lines().size == items.size + 1)
    }

    @Test fun aShownPhotoIsToldInWords() {
        val m = app.velthar.data.ChatMessage("user", "Schau mal!", photo = "a.jpg", seen = "Ein Hund im Schnee.")
        assertTrue(m.told().text.startsWith("Schau mal! [") && "Ein Hund im Schnee." in m.told().text)
        assertTrue("Erfinde nicht" in m.copy(seen = null).told().text)
        assertTrue("Ein Hund" in app.velthar.ai.ContextWindow.summaryPrompt("", listOf(m)))
        assertEquals("Hi", app.velthar.data.ChatMessage("user", "Hi").told().text)
    }
}
