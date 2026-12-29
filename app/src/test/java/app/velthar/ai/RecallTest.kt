package app.velthar.ai

import app.velthar.data.ChatMessage
import org.junit.Assert.*
import org.junit.Test

class RecallTest {
    private val day = 86_400_000L
    private val now = 100 * day

    private fun chat(vararg lines: String) = lines.mapIndexed { i, t -> ChatMessage(if (i % 2 == 0) "user" else "assistant", t, time = now - (60 - i) * day) }

    private val history = chat(
        "Ich hab Angst vor Schiffen, seit mein Bruder ertrunken ist.", "*legt dir die Hand auf den Arm* Das tut mir leid. Wie hieß er?",
        "Er hieß Tamo. Er hat immer Flöte gespielt.", "Tamo. Ich merke mir den Namen.",
        "Was isst du am liebsten?", "Honigkuchen, ganz klar. Und du?",
        "Ich mag keinen Fisch.", "Dann wird der Hafen schwer für dich.",
        "Wollen wir morgen zum Markt?", "Gern, ich brauch neue Tinte.",
        "Wie war dein Tag?", "Lang. Der Rat hat wieder gestritten.",
    )

    @Test fun findsTheOldTurnByInflectedWords() {
        val docs = Recall.turns(history, history.size, { if (it.role == "user") "Spieler" else "Erishti" })
        val hit = Recall.best("Morgen fahren wir mit dem Schiff los.", docs)
        assertTrue(hit.isNotEmpty())
        assertTrue(hit.first().text, hit.first().text.contains("Bruder ertrunken"))   // "Schiff" finds "Schiffen"
        assertTrue(hit.first().text.contains("Erishti antwortete"))                               // the answer travels with it
    }

    @Test fun stopWordsAloneFindNothing() {
        val docs = Recall.turns(history, history.size, { "Erishti" })
        assertTrue(Recall.best("und du ich wir was ist das", docs).isEmpty())
        assertEquals("", Recall.note("ja und?", docs, now))
    }

    @Test fun onlyMessagesBeforeTheWindowAreSearched() {
        val docs = Recall.turns(history, 4, { "Erishti" })   // the rest is sent verbatim anyway
        assertEquals(2, docs.size)
        assertTrue(Recall.best("Honigkuchen", docs).isEmpty())
    }

    @Test fun noteNamesWhenItHappened() {
        val docs = Recall.turns(history, history.size, { if (it.role == "user") "Spieler" else "Erishti" })
        val note = Recall.note("Spielst du auch Flöte wie Tamo?", docs, now)
        assertTrue(note, note.contains("FRÜHER ZWISCHEN EUCH") && note.contains("Tamo") && note.contains("Wochen"))
        assertFalse(note.contains("Honigkuchen"))
    }

    @Test fun aWordFromHalfTheChatIsNoMemory() {
        val long = (0 until 400).map { i -> ChatMessage(if (i % 2 == 0) "user" else "assistant",
            if (i % 4 < 2) "In der Taverne ist es laut heute, Runde $i." else "Der Regen hört nicht auf, Tag $i.", time = now - (400 - i) * 3_600_000L) } +
            chat("Mein Vater hat mir das Messer aus Sturmstahl geschenkt.", "Ein schönes Erbstück.")
        val docs = Recall.turns(long, long.size, { "Brandt" })
        assertTrue(Recall.best("Gehen wir in die Taverne?", docs).isEmpty())
        assertTrue(Recall.best("Wo ist eigentlich mein Messer?", docs).single().text.contains("Sturmstahl"))
    }

    @Test fun stemming() {
        assertEquals(Recall.terms("Schiff"), Recall.terms("Schiffes"))
        assertEquals(Recall.terms("Kuss"), Recall.terms("Küsse"))
        assertTrue(Recall.terms("Haus").single() == "haus")
    }
}
