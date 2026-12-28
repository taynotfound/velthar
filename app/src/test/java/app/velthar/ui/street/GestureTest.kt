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
        val page = "Der Regen lässt nach. Rae nickt langsam. „Der lag am Tatort. Ysolde lacht sonst nie.“ Sie seufzt. Ysolde verschränkt die Arme. Draußen lacht jemand."
        assertEquals(Act.NOD, act(Gesture.about(page, "Rae Winkler"))); assertEquals(Mien.SAD, mien(Gesture.about(page, "Rae Winkler")))
        assertEquals(Act.CROSSED, act(Gesture.about(page, "Ysolde"))); assertEquals(Mien.CALM, mien(Gesture.about(page, "Ysolde"))); assertEquals("", Gesture.about(page, "Brann")); assertEquals("", Gesture.about(page, "Re"))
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
}
