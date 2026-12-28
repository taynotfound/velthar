package app.velthar.game

import app.velthar.data.*
import app.velthar.game.Manner.Way
import org.junit.Assert.*
import org.junit.Test

class MannerTest {
    private fun tale(vararg t: String) = Story(messages = t.flatMap { listOf(ChatMessage("user", it), ChatMessage("assistant", "…")) })
    @Test fun theRollTellsItBest() { assertEquals(Way.FORCE, Manner.of("Ich rede auf die Tür ein.", "Klingenkampf")); assertEquals(Way.WORDS, Manner.of("Ich trete vor.", "Diplomatie")); assertEquals(Way.QUIET, Manner.of("Los.", "Heimlichkeit")) }
    @Test fun otherwiseTheFirstThingYouDo() { assertEquals(Way.QUIET, Manner.of("Ich schleiche näher und lausche.")); assertEquals(Way.WORDS, Manner.of("„Wer hat gekämpft?“")); assertEquals(Way.HEART, Manner.of("Ich helfe Hedda auf.")); assertEquals(Way.FORCE, Manner.of("Ich greife den Wächter an.")); assertNull(Manner.of("Ich warte.")) }
    @Test fun onlyOnceThereIsEnough() { assertTrue(Manner.of(tale("Ich frage ihn.", "Ich helfe ihr.")).isEmpty()); assertEquals("", Manner.line(Story()))
        val s = tale("(Starte die erste Szene.)", "Ich frage ihn.", "Ich erkläre es.", "Ich sage nichts.", "Ich helfe ihr.", "Ich untersuche den Stein."); assertEquals(listOf(Way.WORDS to 3), Manner.of(s).take(1)); assertTrue(Manner.line(s).startsWith(Way.WORDS.label + ", ")) }
}
