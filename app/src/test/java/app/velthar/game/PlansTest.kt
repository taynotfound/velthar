package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PlansTest {
    /** A Monday. */
    private val mon = LocalDate.of(2026, 12, 28); private val today = mon.toEpochDay()
    private fun day(s: String) = Plans.read(s, today, 0)?.let { LocalDate.ofEpochDay(it.day) }
    @Test fun theDayIsWorkedOut() { for ((s, d) in listOf(
        "Ich fahr am Samstag zu meiner Schwester Lena." to LocalDate.of(2027, 1, 2), "Am Montag hab ich eine Prüfung." to LocalDate.of(2027, 1, 4), "Morgen habe ich ein Vorstellungsgespräch." to LocalDate.of(2026, 12, 29),
        "Übermorgen muss ich zum Zahnarzt." to LocalDate.of(2026, 12, 30), "In zwei Wochen ziehen wir um." to LocalDate.of(2027, 1, 11), "In 3 Tagen kommt mein Bruder." to LocalDate.of(2026, 12, 31), "Am 5. Januar werde ich operiert." to LocalDate.of(2027, 1, 5),
        "Am 14.2. heiratet meine beste Freundin." to LocalDate.of(2027, 2, 14), "Ich hab Freitagabend, also am Freitagabend, ein Konzert." to LocalDate.of(2027, 1, 1), "I'm visiting my sister on Saturday." to LocalDate.of(2027, 1, 2), "Tomorrow I have an exam." to LocalDate.of(2026, 12, 29), "My exam is on January 7." to LocalDate.of(2027, 1, 7))) assertEquals(s, d, day(s)) }
    @Test fun whatIsNoPlan() { for (s in listOf("Guten Morgen, ich bin wach!", "Was machst du am Samstag mit mir?", "Am Samstag war ich im Kino.", "Heute Morgen hab ich Kaffee gemacht.", "Ich fahr am Samstag nicht zu Lena.", "*Ich reise am Freitag ab und winke.* Na dann.", "Die Sonne scheint am Montag.", "Ich gehe jeden Samstag schwimmen, also am Samstag.", "Ich hab am Morgen immer schlechte Laune.")) assertNull(s, day(s)) }
    @Test fun whatFollowsBelongsToIt() = assertEquals("Ich fahr am Samstag zu meiner Schwester Lena. Die hat Geburtstag.", Plans.read("Hey! Ich fahr am Samstag zu meiner Schwester Lena. Die hat Geburtstag. Und du?", today)!!.what)
    @Test fun wishedBeforeAskedAfter() { var p = Plans.heard(emptyList(), "Ich fahr am Samstag zu Lena.", today, 0); val sat = p[0].day
        assertEquals("", Plans.note(p, today, "Na?")); assertTrue("am Samstag" in Plans.note(p, today, "Weißt du noch, was ich vorhabe?")); assertTrue(Plans.note(p, today, "Schönes Wetter heute.").isEmpty()); assertNull(Plans.ping(p, today)); assertTrue("Glück" in Plans.note(p, sat - 1)); p = Plans.told(p, sat - 1, "Grüß Lena von mir."); assertFalse("Glück" in Plans.note(p, sat)); assertTrue("Heute ist der Tag" in Plans.ping(p, sat)!!)
        assertTrue("wie es war" in Plans.note(p, sat + 1)); assertTrue("gestern" in Plans.note(p, sat + 1)); assertTrue("Wie war es" in Plans.ping(p, sat + 1)!!); p = Plans.told(p, sat + 1, "Wie war es gestern bei dir?"); assertEquals("", Plans.note(p, sat + 2)); assertNull(Plans.ping(p, sat + 1)); assertEquals(emptyList<Plan>(), Plans.heard(p, "Na?", sat + 20)) }
    @Test fun offIsOff() { val p = Plans.heard(emptyList(), "Ich fahr am Samstag zu Lena.", today); assertEquals(p, Plans.heard(p, "Ich fahr am Samstag zu Lena.", today)); assertEquals(emptyList<Plan>(), Plans.heard(p, "Der Samstag ist abgesagt. Am Samstag fahr ich nicht.", today)); assertEquals(1, Plans.heard(p, "Ich mag heute nicht.", today).size) }
    @Test fun yesterdaysWordsAreNotToday() { assertEquals("… hab ich meine Fahrprüfung.", Plans.timeless("In drei Tagen hab ich meine Fahrprüfung.")); assertEquals("Ich fahr … zu Lena.", Plans.timeless("Ich fahr am Samstag zu Lena.")); assertEquals("… werde ich operiert.", Plans.timeless("Am 5. Januar werde ich operiert.")) }
    @Test fun nobodyAsksTwice() { val p = Plans.heard(emptyList(), "Morgen hab ich das Gespräch mit meiner Chefin.", today); val a = Character(name = "Liadan", affection = 50, plans = p); val b = Character(name = "Brandt", affection = 20, plans = p)
        assertEquals("Morgen hab ich das Gespräch mit meiner Chefin.", Plans.quoted(p[0], today)); assertEquals("Heute hab ich das Gespräch mit meiner Chefin.", Plans.quoted(p[0], today + 1)); assertEquals("Gestern hab ich das Gespräch mit meiner Chefin.", Plans.quoted(p[0], today + 2)); assertEquals(1, Plans.shared(listOf(p, p)).size)
        fun rings(all: List<Character>, day: Long) = Plans.callers(all).firstNotNullOfOrNull { c -> Plans.ping(c.plans, day)?.let { c.name } }
        assertEquals("Liadan", rings(listOf(b, a), today + 2)); assertNull(rings(listOf(b, a.copy(plans = Plans.told(p, today + 2, "Wie war das Gespräch?"))), today + 2)); assertEquals("", Plans.note(Plans.shared(listOf(p, Plans.told(p, today + 2, "Wie war das Gespräch?"))), today + 2))
        assertNull(rings(listOf(a.copy(kind = Kind.PET), b.copy(dmLocked = true)), today + 1)) }
    @Test fun toldAgainIsOnePlan() { val p = Plans.heard(emptyList(), "Ich fahr am Samstag zu meiner Schwester Lena.", today); val again = Plans.heard(p, "Am Samstag bin ich ja bei meiner Schwester Lena, mit Kuchen.", today); assertEquals(1, again.size); assertTrue("Kuchen" in again[0].what); assertEquals(2, Plans.heard(p, "Am Samstag muss ich vorher noch zum Bäcker.", today).size) }
    @Test fun aHintIsNotEnough() { val p = Plans.heard(emptyList(), "Ich fahr am Samstag zu meiner Schwester Lena.", today); val fri = p[0].day - 1; val hinted = Plans.told(p, fri, "Und du? Du klingst, als hättest du etwas vor."); assertFalse(hinted[0].wished); assertTrue(Plans.near(hinted, fri) != null); assertTrue(Plans.told(hinted, fri, "Hm.")[0].wished); assertTrue(Plans.told(p, fri, "Grüß deine Schwester.")[0].wished); assertTrue(Plans.told(p, fri, "Morgen hast du ja Großes vor.")[0].wished)
        assertFalse(Plans.told(p, fri, "Morgen muss ich zum Markt.")[0].wished); assertFalse(Plans.told(p, fri + 2, "*denkt an Lena* Was machst du?")[0].asked) }
}
