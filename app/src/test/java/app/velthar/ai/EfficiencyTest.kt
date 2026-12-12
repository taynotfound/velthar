package app.velthar.ai

import app.velthar.data.ChatMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class EfficiencyTest {
    private fun dev(ram: Double, free: Double = 20.0, arm64: Boolean = true, lowRam: Boolean = false) =
        DeviceInfo(ram, ram / 2, free, arm64, 34, 8, lowRam, "Test", unmetered = true)

    @Test fun reasoningIsStripped() {
        assertEquals("Hi!", stripReasoning("<think>plan</think>Hi!"))
        assertEquals("Hi!", stripReasoning("plan from the template\n</think>\nHi!"))
        assertEquals("Hi!", stripReasoning("Hi! <think>ran out of tokens"))
        assertEquals("", stripReasoning("<think>only thinking"))
    }

    @Test fun tiersAndRecommendations() {
        assertEquals(Tier.NONE, DeviceCheck.tier(dev(2.8)))
        assertEquals(Tier.NONE, DeviceCheck.tier(dev(12.0, arm64 = false)))
        assertEquals(Tier.SMALL, DeviceCheck.tier(dev(3.7)))      // "4 GB" phone
        assertEquals(Tier.MEDIUM, DeviceCheck.tier(dev(5.6)))     // "6 GB" phone
        assertEquals(Tier.LARGE, DeviceCheck.tier(dev(7.3)))      // "8 GB" phone
        assertEquals("Qwen3.5-0.8B_int8.litertlm", DeviceCheck.recommended(dev(3.7))?.file)
        assertEquals("Qwen3.5-2B_int8.litertlm", DeviceCheck.recommended(dev(5.6))?.file)
        assertEquals("gemma-4-E2B-it.litertlm", DeviceCheck.recommended(dev(7.3))?.file)
        // not enough storage for the big one → falls back to a smaller model
        assertEquals("Qwen3.5-2B_int8.litertlm", DeviceCheck.recommended(dev(7.3, free = 2.8))?.file)
        assertNull(DeviceCheck.recommended(dev(7.3, free = 1.0)))
        assertTrue(Role.MAIN !in DeviceCheck.localRoles(Tier.LARGE, "gemma-4-E2B-it.litertlm"))
        // a tiny model would garble the summaries (= memory): no jobs of its own
        assertEquals(emptySet<Role>(), DeviceCheck.localRoles(Tier.SMALL, "Qwen3.5-0.8B_int8.litertlm"))
        assertEquals(setOf(Role.UTILITY), DeviceCheck.localRoles(Tier.MEDIUM, "Qwen3.5-2B_int8.litertlm"))
        assertEquals(setOf(Role.UTILITY), DeviceCheck.localRoles(Tier.LARGE, "Qwen3.5-2B_int8.litertlm"))
        assertEquals(setOf(Role.UTILITY, Role.HELPER), DeviceCheck.localRoles(Tier.LARGE, "gemma-4-E2B-it.litertlm"))
        // main replies on the phone: only Gemma on a big phone
        assertTrue(DeviceCheck.canWriteMain(Tier.LARGE, "gemma-4-E2B-it.litertlm"))
        assertFalse(DeviceCheck.canWriteMain(Tier.MEDIUM, "gemma-4-E2B-it.litertlm"))
        assertFalse(DeviceCheck.canWriteMain(Tier.LARGE, "Qwen3.5-2B_int8.litertlm"))
    }

    @Test fun rollingSummaryWindow() {
        val msgs = (1..25).map { ChatMessage(if (it % 2 == 1) "user" else "assistant", "m$it") }
        assertFalse(ContextWindow.needsSummary(20, 0))
        assertTrue(ContextWindow.needsSummary(25, 0))
        val (chunk, n) = ContextWindow.toSummarize(msgs, 0)
        assertEquals(15, chunk.size); assertEquals(15, n)
        assertEquals("m16", ContextWindow.window(msgs, n, 20).first().text)
        assertEquals(10, ContextWindow.window(msgs, n, 20).size)
        assertEquals("BISHER GESCHEHEN: x | y", ContextWindow.dynamic("x", "y"))
        assertNull(ContextWindow.dynamic("", null))
    }

    /** Data saver used to send 10 messages but summarise only after 20: messages in between were forgotten. */
    @Test fun dataSaverLeavesNoGap() {
        val w = ContextWindow.SAVER_WINDOW
        val keep = ContextWindow.keepFor(w)
        var summarized = 0
        for (total in 1..60) {
            val msgs = (1..total).map { ChatMessage("user", "m$it") }
            if (ContextWindow.needsSummary(total, summarized, w)) summarized = ContextWindow.toSummarize(msgs, summarized, keep).second
            val sent = ContextWindow.window(msgs, summarized, w)
            // everything not in the summary is in the window
            assertEquals("gap at $total", total - summarized, sent.size)
        }
    }

    private class Fake(override val id: String, var fail: LlmException? = null) : LlmProvider {
        override val label = id
        var calls = 0
        override suspend fun complete(system: String, history: List<ChatMessage>, effort: String, maxTokens: Long, dynamicContext: String?): String {
            calls++; fail?.let { throw it }; return "ok:$id"
        }
    }

    @Test fun rateLimitedProviderIsSkippedDuringCooldown() = runBlocking {
        ProviderRouter.cooldowns.clear()
        var now = 0L
        val limited = Fake("a", LlmException("429", retryable = true, cooldownMs = cooldownFor(429)))
        val backup = Fake("b")
        val r = ProviderRouter(listOf(limited, backup), fallback = true) { now }
        assertEquals("ok:b", r.complete("s", emptyList()))
        assertEquals("ok:b", r.complete("s", emptyList()))
        assertEquals(1, limited.calls)            // second message did not waste a call
        now += cooldownFor(429) + 1
        r.complete("s", emptyList())
        assertEquals(2, limited.calls)            // retried after the cooldown
        ProviderRouter.cooldowns.clear()
    }

    @Test fun coolingProviderIsStillTheLastResort() = runBlocking {
        ProviderRouter.cooldowns.clear()
        val main = Fake("a", LlmException("503", retryable = true, cooldownMs = cooldownFor(503)))
        val weak = Fake("b", LlmException("402 one reply per 45 s", retryable = true, cooldownMs = cooldownFor(402)))
        val r = ProviderRouter(listOf(main, weak), fallback = true)
        assertThrows(LlmException::class.java) { runBlocking { r.complete("s", emptyList()) } }
        main.fail = null                          // the server is back
        assertEquals("ok:a", r.complete("s", emptyList()))
        ProviderRouter.cooldowns.clear()
    }

    /** A per-minute "slow down" is waited out once, not shown as an error. */
    @Test fun shortRateLimitIsWaitedOutOnce() = runBlocking {
        ProviderRouter.cooldowns.clear()
        val server = object : LlmProvider {
            override val id = "srv"; override val label = id; var calls = 0
            override suspend fun complete(system: String, history: List<ChatMessage>, effort: String, maxTokens: Long, dynamicContext: String?): String {
                if (calls++ == 0) throw LlmException("429 slow down", retryable = true, cooldownMs = 20_000, waitMs = 10); return "ok"
            }
        }
        assertEquals("ok", ProviderRouter(listOf(server), fallback = true).complete("s", emptyList()))
        ProviderRouter.cooldowns.clear()
    }

    @Test fun nonRetryableErrorStops() = runBlocking {
        ProviderRouter.cooldowns.clear()
        val r = ProviderRouter(listOf(Fake("a", LlmException("bad", retryable = false)), Fake("b")), fallback = true)
        assertThrows(LlmException::class.java) { runBlocking { r.complete("s", emptyList()) } }
        Unit
    }

    @Test fun companionPromptHasDepthAndStaysCompact() {
        val pim = app.velthar.data.Templates.companion("pim")!!.toCharacter()
        val sys = Prompts.companionSystem(pim, app.velthar.data.Profile(), null)
        assertTrue(sys.contains("Kernkonzept"))
        assertTrue(sys.contains("Geheimnis (nur die Figur"))
        assertTrue(sys.contains("BEZIEHUNGSSTUFE JETZT: FREMD"))
        assertTrue(sys.contains("Subtext"))
        assertTrue(sys.contains("Wasserschlauch"))
        // Concept comes before appearance and backstory (models weigh the top most).
        assertTrue(sys.indexOf("Kernkonzept") < sys.indexOf("Aussehen") && sys.indexOf("Aussehen") < sys.indexOf("Backstory"))
        println("companion system prompt: ${sys.length} chars")
        // Budget includes the German-style rule (LANG_STYLE) and, since 0.25, vices and the sliders spelled out as
        // behaviour (~550 chars for Pim); free models get slow and forgetful beyond that.
        assertTrue("prompt too long: ${sys.length}", sys.length < 13_000)
    }
}
