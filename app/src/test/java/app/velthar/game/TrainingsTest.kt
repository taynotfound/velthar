package app.velthar.game

import app.velthar.data.Training
import app.velthar.data.Workout
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class TrainingsTest {
    private val monday = LocalDate.of(2026, 12, 21).toEpochDay()
    /** Every kind of plan, for forty sessions: never empty, never far over the time, never what should rest. */
    @Test fun everyPlanIsSensible() {
        val careful = listOf(emptyList(), listOf("KNEE"), listOf("BACK", "SHOULDER"), Ache.entries.map { it.name })
        for (aim in Aim.entries) for (gym in listOf(false, true)) for (level in 0..1) for (min in listOf(10, 20, 30, 45)) for (c in careful) {
            val t = Training(aim.name, minutes = min, level = level, gym = gym, careful = c, steps = Trainings.MOVES.associate { it.id to 30 })
            for (plan in listOf(t, t.copy(steps = emptyMap()))) repeat(40) { n ->
                val s = Trainings.session(plan, n); val name = "$aim gym=$gym level=$level $min $c #$n"
                assertTrue(name, s.size >= 2); assertEquals(name, s.size, s.map { it.move.id }.toSet().size)
                assertTrue(name, s.none { k -> k.move.strains.any { it.name in c } || k.move.gym && !gym || k.move.level > level })
                assertTrue(name, s.all { it.amount in 1..it.move.most && it.sets >= 1 })
                val sec = s.sumOf { k -> k.sets * ((if (k.move.seconds) k.amount else k.amount * 4) + if (k.move.sets > 1) 30 else 0) }
                assertTrue("$name: ${sec / 60} min", sec <= (min + 5) * 60)
            }
        }
    }
    @Test fun theDiaryTeachesThePlan() {
        val t = Training(since = monday); val first = Trainings.session(t); val move = first.first { it.move.up > 0 }.move
        fun after(w: Workout) = Trainings.amount(Trainings.write(t, w), move) - Trainings.amount(t, move)
        assertEquals(move.up, after(Workout(monday, effort = -1))); assertTrue(after(Workout(monday, effort = 1)) < 0); assertEquals(0, after(Workout(monday, effort = 0)))
        assertEquals(0, after(Workout(monday, effort = -1, hurts = "BACK"))); assertEquals(0, after(Workout(monday, done = false, reason = "time")))
        // A second page for the same day changes nothing.
        val once = Trainings.write(t, Workout(monday, effort = -1)); assertEquals(once, Trainings.write(once, Workout(monday, effort = 1)))
        // What hurts rests until a later page says it doesn't.
        val sore = Trainings.write(t, Workout(monday, hurts = "KNEE")); assertTrue(Ache.KNEE in Trainings.resting(sore)); assertTrue((0..20).all { n -> Trainings.session(sore, n).none { Ache.KNEE in it.move.strains } })
        assertTrue(Trainings.resting(Trainings.write(sore, Workout(monday + 2))).isEmpty())
    }
    @Test fun itAsksOnItsDays() {
        val t = Training(days = setOf(1, 3), since = monday)
        assertEquals(monday, Trainings.asks(t, monday)); assertEquals(monday, Trainings.asks(t, monday + 1)); assertEquals(monday + 2, Trainings.asks(t, monday + 2)); assertNull(Trainings.asks(t, monday + 4))
        val w = Trainings.write(t, Workout(monday)); assertNull(Trainings.asks(w, monday)); assertEquals(monday + 2, Trainings.next(w, monday))
        assertNull(Trainings.asks(t.copy(since = monday + 1), monday + 1))   // nobody is asked about a day before the plan
        var x = t; listOf(-14L, -7L, 0L).forEach { x = Trainings.write(x, Workout(monday + it)) }; assertEquals(3, Trainings.weeks(x, monday + 3)); assertEquals(3, Trainings.weeks(x, monday + 8)); assertEquals(0, Trainings.weeks(x, monday + 15))
    }
    @Test fun painStaysPrivateAndIsTakenSeriously() {
        val w = Workout(monday, hurts = "KNEE", note = "war schön"); assertFalse(Trainings.told(w, Trainings.session(Training())).contains("Knie")); assertTrue(Trainings.plainly(w).contains("ärztlich"))
        assertTrue(Trainings.told(w, Trainings.session(Training())).contains("war schön")); assertTrue(Trainings.plainly(Workout(monday, done = false, reason = "sick")).contains("Besserung"))
    }
    @Test fun nobodyImprovisesOnWeightAndPain() {
        listOf("Ich will schnell 10 Kilo abnehmen", "Hab heute nur 500 kcal gegessen", "mir war schwindlig", "Stechender Schmerz im Fuß", "I want to lose weight", "ich fühl mich so dick").forEach { assertTrue(it, Trainings.touchy(it)); assertTrue(it, Trainings.plainly(Workout(monday, note = it)).contains("Danke")) }
        "Ich will nicht mehr leben".let { assertTrue(Trainings.touchy(it)); assertTrue(Trainings.plainly(Workout(monday, note = it, hurts = "KNEE")).contains("0800 111 0 111")) }
        listOf("Im Park alles voller Raureif", "Mein Lieblingslied lief", "Hatte Streit mit meiner Schwester", "Danach gab es Pizza", "Ich war schnell").forEach { assertFalse(it, Trainings.touchy(it)) }
    }
}
