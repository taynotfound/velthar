package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class SpellsTest {
    private val spark = Spells.of("spark")!!
    private fun knows(vararg ids: String) = Profile(spells = ids.map { KnownSpell(it, "Eldrin") })

    @Test fun theWordsAreHeardHoweverTheyAreSaid() {
        for (t in listOf("Funke, wach auf und tanz", "funke wach auf und tanz", "Ich hebe die Hand: „Funke, wach auf und tanz!“ *Ich zeige auf die Kerze.*", "Funken wach auf und tanz", "Little spark, wake up and dance")) assertTrue(t, Spells.says(t, spark))
        for (t in listOf("", "Tanz auf und wach Funke", "Der Funke ist erloschen, wach bleiben wir trotzdem, und auf dem Markt will keiner tanzen.", "Funke!", "Ich tanze.")) assertFalse(t, Spells.says(t, spark)) }
    /** No spell may be mistaken for another one, in either language. */
    @Test fun everySpellIsItsOwn() { for (s in Spells.ALL) for (o in Spells.ALL) for (w in listOf(s.de, s.en)) assertEquals("$w / ${o.id}", s == o, Spells.says(w, o)); assertEquals(Spells.ALL.size, Spells.ALL.map { it.id }.toSet().size) }
    @Test fun onlyWhatYouLearnedWorks() { assertNull(Spells.castIn(spark.de, Profile())); assertEquals(spark, Spells.castIn(spark.de, knows("spark"))); assertEquals("", Spells.told(spark.de, knows("mend"))); assertEquals("", Spells.known(Profile()))
        assertTrue(Spells.told("„${spark.de}!“", knows("spark")).contains("»Funke«")); assertTrue(Spells.told(spark.de, knows("spark"), Roll("Zauberei", 1, 1, 8)).contains("MISSLINGT")); assertTrue(Spells.told(spark.de, knows("spark"), Roll("Zauberei", 9, 1, 8)).contains("wirkt damit")); assertEquals("", Spells.told("(Fahre fort.)", knows("spark"))) }
    @Test fun wornOutAndSaidAloud() { val door = Spells.of("door")!!; val used = listOf(ChatMessage("user", "„${door.de}!“"))
        assertEquals(Checks.Hard.MEDIUM, Spells.check(door, emptyList()).hard); assertEquals(Checks.Hard.EASY, Spells.check(door, emptyList(), aloud = true).hard); assertEquals(Checks.Hard.HARD, Spells.check(door, used).hard); assertEquals(Checks.Hard.MEDIUM, Spells.check(door, used, aloud = true).hard)
        assertEquals(Checks.Hard.MEDIUM, Spells.check(door, used + List(3) { ChatMessage("user", "Ich gehe weiter.") }).hard) }
    /** Everybody is worth asking, nobody knows it all, and between them they know every spell. */
    @Test fun everybodyKnowsOne() { val all = Templates.COMPANIONS.filter { it.kind != Kind.PET }.map { Character(name = it.name, tagline = it.tagline, fromTemplate = it.id, kind = it.kind) }
        for (c in all) { val t = Spells.taughtBy(c); assertTrue(c.name, t.size in 1..6 && t.any { it.needs == 0 }); assertEquals(t, Spells.taughtBy(c)) }
        assertEquals(Spells.ALL.toSet(), all.flatMap { Spells.taughtBy(it) }.toSet()); assertTrue(Spells.taughtBy(Character(name = "Rex", kind = Kind.PET)).isEmpty()) }
    @Test fun learnedOnce() { val c = Character(name = "Eldrin"); val p = Spells.learned(Profile(practice = Practice("x", "spark")), spark, c, 5); assertNull(p.practice); assertEquals(listOf(KnownSpell("spark", "Eldrin", 5)), p.spells); assertEquals(1, Checks.bonus(p.skills, Spells.SKILL)); assertEquals(p, Spells.learned(p, spark, c, 9)) }
    @Test fun theTeacherSaysTheWords() { val c = Character(name = "Eldrin"); assertTrue(Spells.teachNote(c, spark, "Zeig ihn mir!").contains(spark.de)); assertTrue(Spells.teachNote(c, spark, "Funke, wach auf und tanz!").contains("GELERNT")) }
    @Test fun friendsSeeTheMagicToo() { val d = Spells.of("door")!!; val hit = Checks.line("„${d.de}!“", Roll(Spells.SKILL, 18, 2, 12)); assertTrue(Spells.shared(hit).contains(d.told)); assertTrue(Spells.shared(Checks.line("„${d.de}!“", Roll(Spells.SKILL, 1, 0, 12))).contains("FAILS"))
        assertEquals("", Spells.shared("„${d.de}!“")); assertEquals("", Spells.shared(Checks.line("Ich klettere.", Roll("Kraft", 18, 2, 12)))) }
}
