package app.velthar.ai

import org.junit.Assert.*
import org.junit.Test

class LocalBudgetTest {
    @Test fun promptHistoryAndReplyFitTheContext() {
        val system = "Regel. ".repeat(3000)                       // ~21k chars, far too much
        val turns = (1..6).flatMap { listOf("user" to "Frage $it " + "x".repeat(1500), "assistant" to "Antwort $it " + "y".repeat(1500)) } +
            ("user" to "[BISHER GESCHEHEN: " + "z".repeat(4000) + "]\n\nWas liest du da?")
        val maxOut = LocalBudget.maxOut(800)
        val (sys, kept) = LocalBudget.fit(system, turns, maxOut)
        val tokens = (sys.length + kept.sumOf { it.second.length }) / 3 + maxOut
        assertTrue("over the context: $tokens", tokens <= LocalBudget.CONTEXT_TOKENS)
        assertEquals("user", kept.first().first)
        assertTrue(kept.last().second.endsWith("Was liest du da?"))   // the current turn always survives
    }

    @Test fun smallPromptsStayWhole() {
        val turns = listOf("user" to "Hallo", "assistant" to "Na?", "user" to "Morgen!")
        val (sys, kept) = LocalBudget.fit("Du bist Erishti.", turns, LocalBudget.maxOut(300))
        assertEquals("Du bist Erishti.", sys)
        assertEquals(turns, kept)
        assertEquals(listOf("user" to "Morgen!"), LocalBudget.lastTurns(turns, 2))
    }
}
