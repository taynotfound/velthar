package app.velthar.ai

import app.velthar.ui.Room
import app.velthar.ui.street.Climate
import app.velthar.ui.street.scapeOf
import app.velthar.ui.sceneScape
import app.velthar.ui.Weather
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class AmbienceTest {
    private val rate = 22_050
    private fun hear(s: Scape, seconds: Int = 8, walk: Boolean = false): FloatArray {
        val a = AmbienceSynth(rate); a.set(s); val out = FloatArray(rate * seconds); val buf = FloatArray(rate / 50); var i = 0; var n = 0
        while (i < out.size) { if (walk && n++ % 26 == 0) a.step(false); a.render(buf); buf.copyInto(out, i, 0, minOf(buf.size, out.size - i)); i += buf.size }
        return out
    }
    private fun loud(x: FloatArray, from: Int = 4) = sqrt(x.drop(rate * from).map { it * it }.average())

    @Test fun everyLayerIsCleanAndNeitherLoudNorLost() {
        val layers = mapOf("wind" to Scape(wind = 1f), "rain" to Scape(rain = 1f), "rain inside" to Scape(rain = 1f, inside = true), "voices" to Scape(voices = 1f), "fire" to Scape(fire = 1f),
            "water" to Scape(water = 1f), "birds" to Scape(birds = 1f), "crickets" to Scape(crickets = 1f), "hum" to Scape(hum = 1f), "bustle" to Scape(bustle = 1f), "drip" to Scape(drip = 1f), "thunder" to Scape(thunder = 1f))
        layers.forEach { (n, s) -> val x = hear(s); assertTrue("$n has NaN", x.none { it.isNaN() }); val l = loud(x); println("ambience $n ${"%.4f".format(l)} peak ${"%.2f".format(x.maxOf { abs(it) })}")
            assertTrue("$n too quiet: $l", l > 0.002); assertTrue("$n too loud: $l", l < 0.16); assertTrue("$n clips", x.all { abs(it) < 0.8f }) }
    }
    @Test fun itGlidesInAndFallsSilent() {
        val a = AmbienceSynth(rate); a.set(Scape(wind = 1f, rain = 1f, voices = 1f)); val buf = FloatArray(rate / 50); a.render(buf); assertTrue(buf.all { abs(it) < 0.05f })
        repeat(400) { a.render(buf) }; assertFalse(a.silent); a.fadeOut(); repeat(600) { a.render(buf) }; assertTrue(a.silent)
    }
    @Test fun stepsAreHeardAndEveryFloorAnswersDifferently() {
        Floor.entries.forEach { f -> (0..3).forEach { k -> val x = AmbienceSynth.footfall(f, k, rate); assertTrue("$f", x.maxOf { abs(it) } in 0.05f..1.2f); assertTrue(abs(x.last()) < 0.01f) } }
        assertEquals(4, Floor.entries.map { AmbienceSynth.footfall(it, 0, rate).toList() }.distinct().size)
        assertTrue(loud(hear(Scape(), walk = true)) > 0.002); assertEquals(0.0, loud(hear(Scape())), 1e-6)
    }
    @Test fun thePlaceDecidesWhatYouHear() {
        val day = Climate.CLEAR; val snow = Climate(cover = 0.9f, flakes = 0.5f); val rain = Climate(rain = 0.8f)
        val town = scapeOf(null, "velthar", day, 0f, 8); assertTrue(town.birds > 0 && town.crickets == 0f && town.voices > 0.2f && town.floor == Floor.STONE)
        val late = scapeOf(Room.WOODS, "velthar", day, 1f, 1); assertTrue(late.crickets > 0 && late.birds == 0f && late.floor == Floor.GRASS)
        val white = scapeOf(null, "velthar", snow, 0f, 3); assertTrue(white.birds == 0f && white.floor == Floor.SNOW)
        val inn = scapeOf(Room.TAVERN, "velthar", rain, 1f, 4); assertTrue(inn.inside && inn.fire > 0 && inn.voices >= 0.6f && inn.bustle > 0 && inn.rain > 0 && inn.floor == Floor.WOOD && inn.birds == 0f)
        assertEquals(0f, scapeOf(Room.LIBRARY, "velthar", day, 0f, 6).voices); assertTrue(scapeOf(Room.WATERSIDE, "velthar", day, 0f, 0).water > 0.5f)
    }
    @Test fun aStoryIsHeardWhereItPlays() {
        fun at(r: Room?, w: Weather = Weather.CLEAR, n: Float = 0f) = sceneScape(r, "velthar", w, n, 3)
        assertTrue(at(Room.SHIP).run { water > 0.5f && wind > 0.2f && crickets == 0f }); assertTrue(at(Room.CAVE, Weather.STORM).run { drip > 0.5f && rain == 0f && thunder == 0f && birds == 0f }); assertTrue(at(Room.DESERT).run { wind > 0.4f && birds == 0f })
        assertTrue(at(Room.HALL, Weather.STORM).run { inside && rain > 0.5f && thunder in 0.1f..0.5f }); assertTrue(at(Room.CAMP, n = 1f).run { fire > 0.5f && crickets > 0.3f })
        assertTrue("no hammer between the lines", Room.entries.all { at(it).bustle == 0f }); assertEquals("nobody said where", Scape(), at(null)); assertTrue(at(null, Weather.RAIN).rain > 0.3f)
        val a = AmbienceSynth(rate); a.set(at(Room.SHIP)); val b = FloatArray(rate); repeat(4) { a.render(b) }; val full = loud(b, 0); a.level = 0.2f; repeat(4) { a.render(b) }; assertTrue("it steps back under a voice", loud(b, 0) < full * 0.5)
    }
    /** A town must not sound like a haunted house: hardly anything deep, and no wind to speak of. */
    @Test fun aTownIsBrightAndLively() {
        listOf(null, Room.MARKET, Room.TAVERN).forEach { r -> val s = scapeOf(r, "velthar", Climate(cover = 0.9f, flakes = 0.6f), 0f, 6); assertTrue(s.wind <= 0.1f && s.bustle > 0.5f && s.voices > 0.4f)
            val x = hear(s, 10); var low = 0.0; var deep = 0.0; var all = 0.0; x.forEach { v -> low += (v - low) * 0.034; deep += low * low; all += v * v }        // below about 120 Hz
            println("ambience deep $r ${"%.3f".format(deep / all)}"); assertTrue("$r rumbles: ${deep / all}", deep / all < 0.12) }
    }
    /** For listening: set VELTHAR_HEAR to a folder. With the music that plays there in the app. */
    @Test fun recordForTheEar() {
        val dir = System.getenv("VELTHAR_HEAR") ?: return; val snow = Climate(cover = 0.9f, flakes = 0.6f)
        listOf(Triple("strasse", scapeOf(null, "velthar", snow, 0f, 6), Mood.CALM), Triple("markt", scapeOf(Room.MARKET, "velthar", Climate.CLEAR, 0f, 7), Mood.CALM), Triple("taverne", scapeOf(Room.TAVERN, "velthar", snow, 1f, 6), Mood.TAVERN),
            Triple("schiff", sceneScape(Room.SHIP, "velthar", Weather.CLEAR, 0f, 2), Mood.CALM), Triple("hoehle", sceneScape(Room.CAVE, "velthar", Weather.CLEAR, 0f, 2), Mood.CALM), Triple("lager", sceneScape(Room.CAMP, "velthar", Weather.CLEAR, 1f, 2), Mood.CAMPFIRE), Triple("gewitter", sceneScape(Room.CHAMBER, "velthar", Weather.STORM, 1f, 2), Mood.CALM)).forEach { (n, s, m) ->
            val x = hear(s, 14, walk = s.bustle > 0f || n == "strasse"); val music = MusicSynth(rate); music.setMood(m); val b = FloatArray(rate / 10); val y = FloatArray(x.size); var i = 0; repeat(30) { music.render(b) }; while (i < y.size) { music.render(b); b.copyInto(y, i, 0, minOf(b.size, y.size - i)); i += b.size }
            for ((k, mix) in listOf("" to 0f, "_musik" to 0.6f)) { val o = java.nio.ByteBuffer.allocate(x.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN); x.indices.forEach { o.putShort(((x[it] + y[it] * mix).coerceIn(-1f, 1f) * 32000).toInt().toShort()) }; java.io.File(dir, "$n$k.raw").writeBytes(o.array()) } }
    }
}
