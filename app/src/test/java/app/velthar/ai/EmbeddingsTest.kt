package app.velthar.ai

import org.junit.Assert.*
import org.junit.Test

class EmbeddingsTest {
    // Every vector shares a big common part (the "der Spieler sagte" frame); only a small part carries meaning.
    private fun v(vararg topic: Pair<Int, Double>) = DoubleArray(16) { i -> 1.0 + (topic.firstOrNull { it.first == i }?.second ?: 0.0) }

    @Test fun clearWinnerAfterCentring() {
        val docs = listOf(v(1 to 0.5), v(2 to 0.5), v(3 to 0.5), v(4 to 0.5), v(5 to 0.5), v(6 to 0.5))
        assertEquals(1, Embeddings.best(v(2 to 0.4), docs))            // docs[1] is the one about topic 2
    }

    @Test fun noWinnerWhenNothingStandsOut() {
        val docs = listOf(v(1 to 0.5), v(2 to 0.5), v(3 to 0.5), v(4 to 0.5), v(5 to 0.5), v(6 to 0.5))
        assertNull(Embeddings.best(v(9 to 0.4), docs))                 // a topic none of them is about
        assertNull(Embeddings.best(v(1 to 0.3, 2 to 0.3), docs))       // two equally good: no clear lead
    }
}
