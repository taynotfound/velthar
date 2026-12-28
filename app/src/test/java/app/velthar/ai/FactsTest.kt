package app.velthar.ai

import org.junit.Assert.*
import org.junit.Test

class FactsTest {
    private val said = "Meine Katze heißt Mochi und morgen habe ich Prüfung."
    @Test fun aFactIsRead() { assertEquals("Tays Katze heißt Mochi.", Facts.read("FAKT: Tays Katze heißt Mochi.", said, "Tay", emptyList())); assertEquals("Tays Katze heißt Mochi.", Facts.read("**FAKT:** Tays Katze heißt Mochi.", said, "Tay", emptyList())) }
    @Test fun nothingIsNothing() { for (r in listOf("FAKT: -", "", "Ich weiß nicht.", "FAKT: Tay wohnt in Berlin.", "FAKT: Tay ist nett.")) assertNull(r, Facts.read(r, said, "Tay", emptyList())) }
    @Test fun knownThingsStaySingle() { val k = listOf("Tays Katze heißt Mochi und ist grau.")
        assertNull(Facts.read("FAKT: Tays Katze heißt Mochi.", said, "Tay", k)); assertTrue(Facts.isNew("Tay mag Rosinen nicht mehr.", listOf("Tay mag Rosinen."))); assertTrue(Facts.isNew("Tay mag Rosinen heute.", listOf("Tay mag heute keine Rosinen."))); assertTrue(Facts.isNew("Tay ist jetzt 31 Jahre alt.", listOf("Tay ist jetzt 30 Jahre alt."))) }
    @Test fun oldFriendsRemember() { val small = (1..60).map { "Tay mag Lied Nummer $it." }; val all = listOf("Tays Schwester heißt Mira.", "Tay ist allergisch gegen Nüsse.") + small
        val s = Facts.shown(all); assertEquals(25, s.size); assertEquals("Tays Schwester heißt Mira.", s[0]); assertEquals("Tay ist allergisch gegen Nüsse.", s[1]); assertEquals(small.last(), s.last()); assertEquals(s, s.distinct())
        assertEquals("few of them: all", small.take(20), Facts.shown(small.take(20)))
        var k = all; for (i in 1..200) k = Facts.add(k, listOf("Tay hat Buch $i gelesen.")); assertEquals(Facts.MOST, k.size); assertTrue("Tays Schwester heißt Mira." in k); assertEquals("Tay hat Buch 200 gelesen.", k.last()) }
    @Test fun secretsInBothLanguages() { assertTrue(app.velthar.game.Bonds.secret("Geheimnis enthüllt: Der Turm")); assertTrue(app.velthar.game.Bonds.secret("Secret revealed")); assertFalse(app.velthar.game.Bonds.secret("Erster Streit")) }
    @Test fun whatIsToldInConfidence() { for (f in listOf("Tay hat Angst vor Schiffen.", "Tay ist krank.", "Tay ist in Mira verliebt.", "Tays Oma ist gestorben.", "Tay hat Schulden.", "Tay hat Flugangst.", "Tay is afraid of the dark.")) assertTrue(f, Facts.private(f))
        for (f in listOf("Tays Katze heißt Mochi.", "Tay mag Regen.", "Tay versorgt drei Hühner.", "Tay studiert Physik.", "Tay liebt Pizza.", "Tay sucht ein altes Buch.", "Tay loves sadirac pots.")) assertFalse(f, Facts.private(f)) }
}
