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
        assertEquals("", Plans.note(p, today, "Na?")); assertTrue("am Samstag" in Plans.note(p, today, "Weißt du noch, was ich vorhabe?")); assertTrue(Plans.note(p, today, "Schönes Wetter heute.").isEmpty()); assertNull(Plans.ping(p, today)); assertTrue("Glück" in Plans.note(p, sat - 1)); p = Plans.told(p, sat - 1); assertFalse("Glück" in Plans.note(p, sat)); assertTrue("Heute ist der Tag" in Plans.ping(p, sat)!!)
        assertTrue("wie es war" in Plans.note(p, sat + 1)); assertTrue("gestern" in Plans.note(p, sat + 1)); assertTrue("Wie war es" in Plans.ping(p, sat + 1)!!); p = Plans.told(p, sat + 1); assertEquals("", Plans.note(p, sat + 2)); assertNull(Plans.ping(p, sat + 1)); assertEquals(emptyList<Plan>(), Plans.heard(p, "Na?", sat + 20)) }
    @Test fun offIsOff() { val p = Plans.heard(emptyList(), "Ich fahr am Samstag zu Lena.", today); assertEquals(p, Plans.heard(p, "Ich fahr am Samstag zu Lena.", today)); assertEquals(emptyList<Plan>(), Plans.heard(p, "Der Samstag ist abgesagt. Am Samstag fahr ich nicht.", today)); assertEquals(1, Plans.heard(p, "Ich mag heute nicht.", today).size) }
    @Test fun yesterdaysWordsAreNotToday() { assertEquals("… hab ich meine Fahrprüfung.", Plans.timeless("In drei Tagen hab ich meine Fahrprüfung.")); assertEquals("Ich fahr … zu Lena.", Plans.timeless("Ich fahr am Samstag zu Lena.")); assertEquals("… werde ich operiert.", Plans.timeless("Am 5. Januar werde ich operiert.")) }
}
