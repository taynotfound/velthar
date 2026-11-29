package app.velthar.ai

import app.velthar.update.AppUpdate
import org.junit.Assert.*
import org.junit.Test

class UpdateTest {
    @Test fun versionsCompareNumerically() {
        assertTrue(AppUpdate.newer("0.15.2", "0.15.1"))
        assertTrue(AppUpdate.newer("0.16.0", "0.15.9"))
        assertTrue(AppUpdate.newer("0.10.0", "0.9.9"))       // not string order
        assertTrue(AppUpdate.newer("v1.0", "0.99.99"))
        assertFalse(AppUpdate.newer("0.15.1", "0.15.1"))
        assertFalse(AppUpdate.newer("0.15.0", "0.15.1"))
        assertFalse(AppUpdate.newer("0.15.1", "0.15.1-debug"))
    }
}
