package app.velthar

import app.velthar.data.*
import app.velthar.game.AskAll
import org.junit.Assert.*
import org.junit.Test

class AskAllTest {
    private val ys = Templates.companion("ysolde")!!.toCharacter(); private val br = Templates.companion("brann")!!.toCharacter(); private val now = 1_790_000_000_000L
    private val a = AskedAll("Wann ist Lügen in Ordnung?", now, listOf(TalkLine(ys.id, "Wenn es jemand hören will."), TalkLine(br.id, "Nie. *spuckt aus*")))
    private val p = Profile(characters = listOf(ys, br), askedAll = listOf(a))
    @Test fun whomOneCanAsk() { assertEquals(2, AskAll.folk(p).size); assertEquals(listOf(br.id), AskAll.folk(p.copy(characters = listOf(ys.copy(dead = true), br))).map { it.id }); assertEquals(listOf(br.id), AskAll.folk(p.copy(characters = listOf(ys.copy(isPlayer = true), br))).map { it.id }) }
    @Test fun theAnswerGoesIntoTheChatOnce() { val two = AskAll.carried(a, br.id, now)!!; assertEquals(listOf("user" to a.ask, "assistant" to "Nie. *spuckt aus*"), two.map { it.role to it.text }); assertNull(AskAll.carried(a.copy(taken = setOf(br.id)), br.id)); assertNull(AskAll.carried(a, "x")) }
    @Test fun eachRemembersTheirOwn() { val n = AskAll.note(br, p, now + 1000); assertTrue(n, "Du hast gesagt: „Nie." in n && "Erishti: „Wenn es" in n); assertEquals("", AskAll.note(br, p, now + 40 * 3_600_000L)); assertEquals("", AskAll.note(br.copy(id = "x"), p, now)) }
    @Test fun otherIdeasEveryDay() { assertEquals(4, AskAll.ideas(1).toSet().size); assertNotEquals(AskAll.ideas(1), AskAll.ideas(2)); assertEquals(12, (1..20).fold(emptyList<AskedAll>()) { l, i -> AskAll.kept(l, a.copy(time = i.toLong())) }.size) }
}
