package app.velthar.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NamesTest {
    @Test fun aTitleIsNotAName() {
        for ((full, call) in listOf("Meister Harrik" to "Harrik", "Ysolde vom Turm" to "Ysolde", "Pim" to "Pim", "Frau Dr. Holm" to "Holm", "Tante" to "Tante", "Tante Else Brandt" to "Else", "Captain Reyes" to "Reyes", "Die Alte am Tor" to "Die Alte am Tor", " Hedda " to "Hedda", "" to "", "Herr Doktor" to "Doktor", "Grafit Müller" to "Grafit"))
            assertEquals(full, call, full.callName())
    }
    @Test fun everyCompanionHasARealCallName() { for (c in Templates.COMPANIONS) assertEquals(c.name, false, c.name.callName().lowercase() in setOf("meister", "meisterin", "der", "die", "dr.", "lady", "kapitän")) }
}
