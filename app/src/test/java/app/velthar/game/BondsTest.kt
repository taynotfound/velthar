package app.velthar.game

import app.velthar.data.Character
import org.junit.Assert.*
import org.junit.Test

class BondsTest {
    private fun c(id: String, warm: Int, facts: List<String> = emptyList()) =
        Character(id = id, name = "$id Nachname", traits = mapOf("liebevoll" to warm, "fuersorge" to warm), playerFacts = facts)

    @Test fun warmAlikesBecomeFriendsAndGossip() {
        var a = c("juna", 8, listOf("hat Angst vor Schiffen")); var b = c("brann", 7)
        repeat(12) { i -> val (x, y) = Bonds.meet(a, b, "🍺 Taverne", i * 1000L); a = x; b = y }
        val ba = b.bonds.single()
        assertTrue("${ba.score}", ba.score >= 25)
        assertEquals(ba.score, a.bonds.single().score)                     // both sides agree
        assertEquals(listOf("hat Angst vor Schiffen"), ba.heard)          // told once, not twelve times
        assertTrue(Bonds.note(b), Bonds.note(b).contains("von juna: hat Angst vor Schiffen"))
    }

    @Test fun coldOppositesDriftApartAndKeepSecrets() {
        var a = c("aurel", -10, listOf("mag Honig")); var b = c("ysolde", 10)
        repeat(10) { i -> val (x, y) = Bonds.meet(a, b, "Markt", i.toLong()); a = x; b = y }
        assertTrue("${b.bonds.single().score}", b.bonds.single().score < 25)
        assertTrue(b.bonds.single().heard.isEmpty())
    }
}
