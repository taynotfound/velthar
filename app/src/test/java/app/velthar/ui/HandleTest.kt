package app.velthar.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HandleTest {
    @Test fun aNameBecomesAHandle() { for ((n, h) in listOf("Tay" to "tay", "Jörg Müßig" to "joerg_muessig", "  René d'Or! " to "rene_d_or", "Al" to "al_velthar", "Мила" to "", "" to "", "Maximilian Friedrich von Hohenstein" to "maximilian_friedrich")) assertEquals(n, h, handleFrom(n)) }
}
