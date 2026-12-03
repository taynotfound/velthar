package app.velthar.ai

import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class SpeechStopTest {
    @After fun reset() = Speech.stop()

    @Test fun stopEndsEverything() {
        Speech.started("natural"); Speech.current = "Hallo."
        assertTrue(Speech.isReading("Hallo."))
        Speech.stop()
        assertFalse(Speech.speaking); assertFalse(Speech.paused); assertNull(Speech.current)
        assertFalse(Speech.isReading("Hallo."))
    }

    @Test fun onlyTheMessageBeingReadShowsStop() {
        Speech.started("phone"); Speech.current = "Eins."
        assertTrue(Speech.isReading("Eins."))
        assertFalse(Speech.isReading("Zwei."))
    }

    @Test fun pausedStillCountsAsReadingSoItCanBeStopped() {
        Speech.started("phone"); Speech.current = "Eins."
        Speech.pause()
        assertTrue(Speech.paused && Speech.isReading("Eins."))
    }
}
