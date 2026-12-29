package app.velthar.game

import app.velthar.data.*
import app.velthar.game.Werewolf.living
import app.velthar.game.Werewolf.me
import app.velthar.game.Werewolf.seat
import org.junit.Assert.*
import org.junit.Test

class WerewolfTest {
    private val names = listOf("Tay", "Erishti", "Brom", "Nova", "Pim", "Mira", "Kael", "Odo", "Liv")
    private fun deal(n: Int, seed: Long) = Werewolf.deal("CAMP", names.take(n).mapIndexed { i, x -> WolfSeat(if (i == 0) Werewolf.ME else "c$i", x) }, seed)
    /** A whole game in which you play along without much sense. */
    private fun play(n: Int, seed: Long, check: (WolfGame) -> Unit = {}): WolfGame { var g = deal(n, seed); val r = kotlin.random.Random(seed); var turns = 0
        fun other(x: WolfGame, wolf: Boolean = true) = x.living.filter { it.id != Werewolf.ME && (wolf || it.role != WolfRole.WOLF) }.random(r).id
        while (g.phase != WolfPhase.OVER) { check(g); assertTrue("never ends", ++turns < 60)
            g = if (g.hunt) Werewolf.shoot(g, other(g)) else when (g.phase) { WolfPhase.ROLE, WolfPhase.VERDICT -> Werewolf.nightfall(g); WolfPhase.NIGHT -> Werewolf.dawn(g, if (g.me.alive && g.me.role == WolfRole.WOLF) other(g, false) else null, save = r.nextBoolean())
                else -> Werewolf.answered(g, Werewolf.turns(g).map { it.id to it.plain }).let { Werewolf.vote(it, if (it.me.alive) Werewolf.suspect(it, Werewolf.ME, r) else null) } } }
        check(g); return g }
    @Test fun everyGameEndsRightly() { for (n in 6..9) for (s in 1L..60L) { var before = n; val g = play(n, s) { x -> assertEquals(n, x.seats.size); assertTrue("nobody comes back", x.living.size <= before); before = x.living.size; if (x.phase != WolfPhase.OVER && !x.hunt) assertNull("goes on though decided", Werewolf.winner(x)) }
        assertEquals(Werewolf.winner(g), g.won); assertEquals(Werewolf.wolves(n), g.seats.count { it.role == WolfRole.WOLF }); assertEquals(1, g.seats.count { it.role == WolfRole.SEER }) } }
    /** Neither side may have it easy. */
    @Test fun bothSidesHaveAChance() { val won = (6..9).associateWith { n -> (1L..400L).count { play(n, it).won == WolfRole.VILLAGER } / 4 }; println("village wins: $won"); assertTrue("$won %", won.values.all { it in 35..70 }) }
    /** Whoever writes their words must not learn who is a wolf. */
    @Test fun nobodyGivesACardAway() { for (s in 1L..80L) play(8, s) { g -> if (g.phase == WolfPhase.DAY && !g.hunt) { val t = Werewolf.turns(g, "Brom, bist du der Wolf?"); val all = Werewolf.system(g, "", "", "Deutsch") + Werewolf.scene(g, t, "Hm")
        g.living.forEach { p -> assertFalse(all.contains("${p.name} (")) }; t.forEach { assertNotEquals("never speaks for you", Werewolf.ME, it.id); assertTrue(g.seat(it.id)!!.alive) }; if (g.seat("c2")!!.alive) assertEquals("whoever is asked answers first", "c2", t[0].id) } } }
    @Test fun theFirstNightSparesYou() { for (s in 1L..80L) { val g = Werewolf.nightfall(deal(7, s)); assertNotEquals(Werewolf.ME, g.victim); if (g.me.role != WolfRole.WOLF) assertNotEquals(WolfRole.WOLF, g.seat(g.victim)!!.role) } }
    @Test fun everyoneHasTheirOwnReason() { for (s in 1L..120L) { val g = Werewolf.dawn(Werewolf.nightfall(deal(9, s))); val why = Werewolf.turns(g).mapNotNull { it.told.substringAfter("Grund: ", "").takeIf(String::isNotBlank) }.map { w -> names.fold(w) { t, n -> t.replace(n, "") } }; assertEquals("$why", why.size, why.toSet().size) } }
    @Test fun theWitchDecides() { val g = (1L..200L).map { deal(7, it) }.first { it.me.role == WolfRole.WITCH }.let(Werewolf::nightfall); val saved = Werewolf.dawn(g, save = true); assertEquals(7, saved.living.size); assertFalse(saved.heal); assertTrue(saved.poison); assertFalse(g.victim!! in Werewolf.dawn(g).living.map { it.id })
        assertFalse(Werewolf.dawn(g, save = true, poison = "c3").seat("c3")!!.alive) }
    @Test fun yourWordsMoveThem() { val g = Werewolf.dawn(Werewolf.nightfall(deal(8, 5))); val t = g.living.first { it.id != Werewolf.ME }; fun against(x: WolfGame) = x.living.filter { it.id != t.id }.sumOf { (x.trust["${it.id}>${t.id}"] ?: 0f).toDouble() }
        assertTrue(against(Werewolf.heard(g, "${t.name} lügt doch!")) > against(g)); assertTrue(against(Werewolf.heard(g, "${t.name} ist unschuldig.")) < against(g)); assertEquals(g, Werewolf.heard(g, "Schönes Wetter, ${t.name}."))
        assertTrue(against(Werewolf.swayed(g, Werewolf.swaying("<say who=\"x\">Hm</say><sus>{\"${t.name}\": 2, \"Niemand\": 1}</sus>"))) > against(g)); assertEquals("a", Werewolf.withoutSway("a<sus>{}")) }
}
