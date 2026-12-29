package app.velthar.ui.street

import app.velthar.ui.*
import org.junit.Assert.*
import org.junit.Test

class GestureTest {
    private fun act(s: String) = Gesture.of(s).act
    private fun mien(s: String) = Gesture.of(s).mien

    @Test fun stageDirectionsBecomeGestures() {
        for ((s, a) in listOf("nickt langsam" to Act.NOD, "*schüttelt müde den Kopf*" to Act.SHAKE, "verschränkt die Arme" to Act.CROSSED, "zuckt mit den Schultern" to Act.SHRUG, "zeigt auf die Tür" to Act.POINT, "verbeugt sich tief" to Act.BOW,
            "lacht laut" to Act.LAUGH, "kratzt sich am Kinn" to Act.THINK, "winkt dir zu" to Act.WAVE, "stemmt die Hände in die Hüften" to Act.HIPS, "Ich verbeuge mich." to Act.BOW,
            "nods slowly" to Act.NOD, "shakes her head" to Act.SHAKE, "crosses his arms" to Act.CROSSED, "shrugs" to Act.SHRUG, "points at the door" to Act.POINT, "strokes his beard" to Act.THINK, "waves at you" to Act.WAVE)) assertEquals(s, a, act(s))
        for ((s, m) in listOf("lächelt" to Mien.GLAD, "seufzt" to Mien.SAD, "runzelt die Stirn" to Mien.CROSS, "zuckt zusammen" to Mien.STARTLED, "grins breit" to Mien.GLAD, "frowns" to Mien.CROSS, "lächelt, dann wird sie traurig" to Mien.SAD)) assertEquals(s, m, mien(s))
    }
    @Test fun whatDoesNotHappenIsNotShown() {
        for (s in listOf("lacht nicht", "ohne zu lachen", "nickt nicht einmal", "she does not nod", "winkt ab", "zieht den Kragen hoch", "the waves break on the shore", "ein Regenbogen, eine Nickelbrille", "zeigt keine Regung", "", "winks", "der Brunnen im Nacken")) assertEquals(s, Act.NONE, act(s))
        for (s in listOf("lächelt nicht", "ohne zu lächeln", "er schaut dich an")) assertEquals(s, Mien.CALM, mien(s))
    }
    @Test fun aPageTellsWhoDoesWhat() {
        val page = "Der Regen lässt nach. Rae nickt langsam. „Der lag am Tatort. Erishti lacht sonst nie.“ Sie seufzt. Erishti verschränkt die Arme. Draußen lacht jemand."
        assertEquals(Act.NOD, act(Gesture.about(page, "Rae Winkler"))); assertEquals(Mien.SAD, mien(Gesture.about(page, "Rae Winkler")))
        assertEquals(Act.CROSSED, act(Gesture.about(page, "Erishti"))); assertEquals(Mien.CALM, mien(Gesture.about(page, "Erishti"))); assertEquals("", Gesture.about(page, "Brandt")); assertEquals("", Gesture.about(page, "Re"))
        assertEquals("nickt. grinst", Gesture.inside("*nickt* Hallo! *grinst* Na?")) }
    @Test fun firstTheGestureThenTheWords() {
        val s = PlaceTown(Room.PLAZA, 7, "velthar", "out").let { t -> Street(t).also { it.begin = t.start; it.enter(t.start, 0f) } }
        fun all(does: String?) = listOf(Figure("a", "A", NEAR, Figure.Kind.COMPANION, talks = "Das hier ist ein ziemlich langer Satz, der seine Zeit braucht, bis er zu Ende ist.", does = does))
        fun wait(sec: Float) = repeat((sec / 0.033f).toInt()) { s.step(0.033f, androidx.compose.ui.geometry.Offset.Zero) }
        s.populate(all("schüttelt den Kopf und seufzt")); wait(1.5f); val a = { s.crowdForTest.first { it.id == "a" } }
        assertEquals(Act.SHAKE, a().now); assertEquals(Mien.SAD, a().mien); assertTrue(a().speaks); s.populate(all("schüttelt den Kopf und seufzt")); assertEquals("a new picture changes nothing", Act.SHAKE, a().now)
        wait(2.5f); assertEquals(Act.TALK, a().now); assertEquals(Mien.SAD, a().mien); wait(8f); assertNotEquals(Act.TALK, a().now); assertNotEquals(Act.SHAKE, a().now)
        s.populate(all("verschränkt die Arme")); wait(14f); assertEquals("crossed arms stay crossed", Act.CROSSED, a().now); assertEquals(Mien.CALM, a().mien)
    }
    @Test fun closenessIsRead() {
        for ((s, a) in listOf("umarmt dich" to Act.HUG, "Ich umarme dich." to Act.HUG, "nickt und nimmt dich fest in den Arm" to Act.HUG, "schließt dich in die Arme" to Act.HUG, "zieht dich an sich" to Act.HUG, "hugs you tight" to Act.HUG, "wraps her arms around you" to Act.HUG,
            "kuschelt sich an dich" to Act.CUDDLE, "lehnt den Kopf an deine Schulter" to Act.CUDDLE, "legt dir den Arm um die Schultern" to Act.CUDDLE, "Ich kuschle mich an dich und lege den Kopf an deine Schulter." to Act.CUDDLE, "snuggles up to you" to Act.CUDDLE, "leans against you" to Act.CUDDLE, "puts an arm around you" to Act.CUDDLE,
            "nimmt deine Hand" to Act.HANDS, "Ich nehme deine Hände." to Act.HANDS, "nimmt dich bei der Hand" to Act.HANDS, "takes your hands" to Act.HANDS)) assertEquals(s, a, act(s))
        for (s in listOf("umarmt dich nicht", "möchte dich umarmen", "nimmt das Buch in die Hand", "hält die Hand hoch", "lehnt sich an die Wand", "lehnt ab", "nimmt den Mantel vom Haken", "legt den Arm auf den Tisch", "löst sich aus der Umarmung", "drückt dir einen Brief in die Hand", "zieht sich den Kragen an", "he leans on the bar")) assertFalse(s, act(s).close)
        for (s in listOf("löst sich aus der Umarmung", "lässt dich los", "tritt einen Schritt zurück", "lets go of you", "steps back")) assertTrue(s, Gesture.of(s).parts); assertFalse(Gesture.of("umarmt dich").parts)
    }
    private fun lake() = PlaceTown(Room.WATERSIDE, 7, "velthar", "out").let { t -> Street(t).also { it.begin = t.start; it.enter(t.start, 0f) } }
    private val still = androidx.compose.ui.geometry.Offset.Zero
    private fun Street.wait(sec: Float) = repeat((sec / 0.033f).toInt()) { step(0.033f, still) }
    private fun you(does: String? = null) = Figure("me", "Tay", "", Figure.Kind.ME, does = does)
    private fun apart(s: Street) = kotlin.math.hypot(s.x - s.mateAt!!.x, s.z - s.mateAt!!.y)
    @Test fun aHugBringsTwoTogetherAndLetsThemGo() { val s = lake(); fun with(does: String?, mine: String? = null) = listOf(you(mine), Figure("a", "Mirlande", WITH_ME, Figure.Kind.COMPANION, does = does, talks = "Da bist du ja."))
        s.populate(with(null)); s.wait(1f); assertNull(s.closeForTest); val x = s.x; val before = apart(s)
        s.populate(with("umarmt dich fest")); s.wait(2.5f); assertEquals(Act.HUG, s.closeForTest?.third); assertTrue("they stand close: ${apart(s)}", apart(s) in 0.4f..0.8f); assertEquals("you stay where you are", x, s.x, 0.01f)
        s.populate(with("umarmt dich fest")); s.wait(0.2f); assertNotNull("a new picture changes nothing", s.closeForTest); s.wait(9f); assertNull("nobody hugs for ever", s.closeForTest); assertTrue("before $before, now ${apart(s)}", apart(s) > 0.8f)
        // You begin it, they answer, and it stays until somebody lets go.
        s.populate(with("umarmt dich fest", "Ich nehme deine Hände")); s.wait(3f); assertEquals(Act.HANDS, s.closeForTest?.third); s.populate(with("lächelt")); s.wait(20f); assertEquals(Act.HANDS, s.closeForTest?.third)
        s.populate(with("lässt dich los")); s.wait(3f); assertNull(s.closeForTest)
        // And whoever walks off is free at once.
        s.populate(with("kuschelt sich an dich")); s.wait(3f); assertEquals(Act.CUDDLE, s.closeForTest?.third); repeat(20) { s.step(0.033f, androidx.compose.ui.geometry.Offset(0f, -1f)) }; assertNull(s.closeForTest) }
    @Test fun othersHugEachOtherToo() { val s = lake(); fun all(does: String?) = listOf(you(), Figure("a", "Mirlande Sturm", NEAR, Figure.Kind.COMPANION, does = does, talks = "Komm her."), Figure("b", "Brandt", NEAR, Figure.Kind.COMPANION), Figure("d", "Fussel", NEAR, Figure.Kind.COMPANION, pet = true))
        s.populate(all(null)); s.wait(0.5f); s.populate(all("umarmt Brandt")); s.wait(3f); assertEquals(Triple("a", "b", Act.HUG), s.closeForTest); val a = s.crowdForTest.first { it.id == "a" }; val b = s.crowdForTest.first { it.id == "b" }; assertTrue(kotlin.math.hypot(a.x - b.x, a.z - b.z) < 0.8f)
        val at = a.x to a.z; s.populate(all("umarmt Brandt")); val c = s.crowdForTest.first { it.id == "a" }; assertEquals("nobody jumps back", at.first, c.x, 0.05f); assertEquals(at.second, c.z, 0.05f)
        val t = lake(); t.populate(all("umarmt Fussel")); t.wait(3f); assertNull("an animal is stroked instead", t.closeForTest) }
    @Test fun whoeverSitsGetsUpForItAndSitsDownAgain() { val s = lake(); fun all(does: String?) = listOf(you()) + (0..2).map { Figure("$it", listOf("Mirlande", "Brandt", "Liadan")[it], "${Street.SEAT}${s.begin!!.x + it * 1.6f - 1.6f}/${s.begin!!.y - 3f}/0", Figure.Kind.COMPANION, does = does.takeIf { _ -> it == 0 }) }
        s.populate(all(null)); s.crowdForTest.forEach { it.act = Act.SIT }; s.wait(1f); val seat = s.crowdForTest.first { it.id == "0" }.let { it.x to it.z }
        val a = s.crowdForTest.first { it.id == "0" }; a.told = Gesture.of("umarmt Brandt"); a.fresh = true; s.wait(0.1f); assertFalse(a.seated); s.wait(4f); assertEquals(Act.HUG, s.closeForTest?.third)
        s.wait(12f); assertNull(s.closeForTest); assertTrue(a.seated); assertEquals(seat.first, a.x, 0.06f); assertEquals(seat.second, a.z, 0.06f) }
    @Test fun aFilmCanBeStoppedAndTurnedBack() { val s = lake(); s.populate(listOf(you(), Figure("a", "Mirlande", WITH_ME, Figure.Kind.COMPANION)))
        fun shot(cut: app.velthar.game.Film.Cut, text: String, who: String?) = app.velthar.game.Film.Shot(cut, text, who, who ?: "Mirlande", 2.4f, 1)
        val F = app.velthar.game.Film.Cut.entries.associateBy { it.name }; val r = app.velthar.ui.Reel(listOf(app.velthar.game.Film.Shot(F["RISE"]!!, "", null, null, 2f, 1), shot(F["HALF"]!!, "Mirlande umarmt dich.", null), shot(F["FACE"]!!, "Na endlich.", "Mirlande"), shot(F["FACE"]!!, "Geh nicht.", "Mirlande")), mapOf("Mirlande" to "a", "Tay" to "me"))
        fun run(sec: Float) = repeat((sec / 0.033f).toInt()) { r.tick(0.033f, s); s.step(0.033f, still); s.frame(0.5f, 0.5f) }
        run(3f); assertEquals(1, r.at); assertEquals(Act.HUG, s.closeForTest?.third); r.paused = true; run(6f); assertEquals("a stopped film stays", 1, r.at)
        r.next(); assertFalse(r.paused); run(0.5f); assertEquals(2, r.at); r.back(); assertEquals("just begun: the one before", 1, r.at); run(2f); assertEquals(Act.HUG, s.closeForTest?.third); r.back(); assertEquals("else the same once more", 1, r.at)
        r.again(); run(0.5f); assertEquals(0, r.at); assertNull("before the hug nobody hugs", s.closeForTest); run(12f); assertTrue(r.over) }
}
