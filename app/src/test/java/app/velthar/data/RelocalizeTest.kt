package app.velthar.data

import org.junit.Assert.*
import org.junit.Test

class RelocalizeTest {
    @Test fun untouchedTextsFollowTheLanguageEditedOnesStay() {
        Lang.en = false; val de = Templates.companion("aurel")!!
        Lang.en = true; val en = Templates.companion("aurel")!!
        Lang.en = false
        val mine = de.toCharacter().copy(tagline = "Mein eigener Satz")
        val out = Templates.relocalize(mine, de, en)
        assertEquals(en.name, out.name)
        assertEquals("Mein eigener Satz", out.tagline)
        assertNotEquals(de.name, en.name)   // the test only means something if the template is translated
    }
}
