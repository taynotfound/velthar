package app.velthar.ai

import org.junit.Assert.*
import org.junit.Test

class FactsTest {
    private val said = "Meine Katze heißt Mochi und morgen habe ich Prüfung."
    @Test fun aFactIsRead() { assertEquals("Tays Katze heißt Mochi.", Facts.read("FAKT: Tays Katze heißt Mochi.", said, "Tay", emptyList())); assertEquals("Tays Katze heißt Mochi.", Facts.read("**FAKT:** Tays Katze heißt Mochi.", said, "Tay", emptyList())) }
    @Test fun nothingIsNothing() { for (r in listOf("FAKT: -", "", "Ich weiß nicht.", "FAKT: Tay wohnt in Berlin.", "FAKT: Tay ist nett.")) assertNull(r, Facts.read(r, said, "Tay", emptyList())) }
    @Test fun knownThingsStaySingle() { val k = listOf("Tays Katze heißt Mochi und ist grau.")
        assertNull(Facts.read("FAKT: Tays Katze heißt Mochi.", said, "Tay", k)); assertTrue(Facts.isNew("Tay mag Rosinen nicht mehr.", listOf("Tay mag Rosinen."))); assertTrue(Facts.isNew("Tay mag Rosinen heute.", listOf("Tay mag heute keine Rosinen."))); assertTrue(Facts.isNew("Tay ist jetzt 31 Jahre alt.", listOf("Tay ist jetzt 30 Jahre alt."))) }
}
