package app.velthar.ai

import org.junit.Assert.*
import org.junit.Test

/** Tester report: "nimmt den käfer" – Pim hands it over in the reply, but the beetle stayed in Pim's bag. */
class TakeTest {
    private val pim = listOf("Tasche voller Knöpfe", "Glänzender Messinglöffel", "Drei kandierte Käfer")
    private val reply = "*Pim lässt den Käfer los, sobald Bugs Finger sich schließen.* Pim hat getauscht. Jetzt schuldest du Pim den Löffel. *Wartet, bis Bug den Käfer sicher hält.*"

    @Test fun takenItemIsFoundInTheirBag() {
        assertEquals("Drei kandierte Käfer", Claims.inferredTake("*nimmt den käfer*", reply, pim))
        assertEquals("Drei kandierte Käfer", Claims.inferredTake("Gib mir einen Käfer!", reply, pim))
    }

    @Test fun refusalsAndUnrelatedRepliesMoveNothing() {
        assertNull(Claims.inferredTake("*nimmt den käfer*", "*zieht den Käfer weg* Nein! Pims Käfer.", pim))
        assertNull(Claims.inferredTake("*nimmt den käfer*", "Pim summt und schaut aus dem Fenster.", pim))
        assertNull(Claims.inferredTake("Magst du Käfer?", reply, pim))
    }

    @Test fun oneFromAStack() {
        assertEquals("2 kandierte Käfer" to "1 kandierte Käfer", Claims.splitOne("Drei kandierte Käfer", "nimmt den käfer"))
        assertEquals(null to "Drei kandierte Käfer", Claims.splitOne("Drei kandierte Käfer", "nimmt alle Käfer"))
        assertEquals(null to "Glänzender Messinglöffel", Claims.splitOne("Glänzender Messinglöffel"))
        assertEquals("11 Pfeile" to "1 Pfeile", Claims.splitOne("12 Pfeile"))
    }
}
