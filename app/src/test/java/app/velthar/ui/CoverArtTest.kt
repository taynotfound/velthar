package app.velthar.ui

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class CoverArtTest {
    @Test fun everyCoverHasItsOwnView() { val v = Templates.STORIES.map(::viewOf); assertTrue(v.map { it.room }.distinct().size >= 14); assertTrue(v.all { it.night in 0f..1f }) }
    @Test fun aRunningStoryShowsWhereYouAre() { val t = Templates.STORIES.first(); val s = Story(title = t.title, templateId = t.id); assertEquals(Room.TAVERN, viewOf(s).room); assertEquals(Room.WATERSIDE, viewOf(s.copy(state = GameState(location = "Hafen, Pier 3", weather = "Regen"))).room) }
    @Test fun theLastWordsAreWholeSentences() { val s = Story(messages = listOf(ChatMessage("assistant", "Lang. ".repeat(40) + "Es *klopft* zweimal. Dann geht das Licht aus."))); val w = lastWords(s); assertTrue(w.endsWith("Es klopft zweimal. Dann geht das Licht aus.")); assertTrue(w.length <= 140); assertEquals("", lastWords(Story())) }
}
