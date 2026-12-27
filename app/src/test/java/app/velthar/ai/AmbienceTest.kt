package app.velthar.ai

import app.velthar.ui.Room
import app.velthar.ui.street.Climate
import app.velthar.ui.street.scapeOf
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
            "water" to Scape(water = 1f), "birds" to Scape(birds = 1f), "crickets" to Scape(crickets = 1f), "hum" to Scape(hum = 1f))
        layers.forEach { (n, s) -> val x = hear(s); assertTrue("$n has NaN", x.none { it.isNaN() }); val l = loud(x); println("ambience $n ${"%.4f".format(l)} peak ${"%.2f".format(x.maxOf { abs(it) })}")
            assertTrue("$n too quiet: $l", l > 0.003); assertTrue("$n too loud: $l", l < 0.16); assertTrue("$n clips", x.all { abs(it) < 0.8f }) }
    }
    @Test fun itGlidesInAndFallsSilent() {
        val a = AmbienceSynth(rate); a.set(Scape(wind = 1f, rain = 1f, voices = 1f)); val buf = FloatArray(rate / 50); a.render(buf); assertTrue(buf.all { abs(it) < 0.05f })
        repeat(400) { a.render(buf) }; assertFalse(a.silent); a.fadeOut(); repeat(600) { a.render(buf) }; assertTrue(a.silent)
    }
    @Test fun stepsAreHeardAndEveryFloorAnswersDifferently() {
        Floor.entries.forEach { f -> (0..3).forEach { k -> val x = AmbienceSynth.footfall(f, k, rate); assertTrue("$f", x.maxOf { abs(it) } in 0.05f..1.2f); assertTrue(abs(x.last()) < 0.01f) } }
        assertEquals(4, Floor.entries.map { AmbienceSynth.footfall(it, 0, rate).toList() }.distinct().size)
        assertTrue(loud(hear(Scape(), walk = true)) > 0.004); assertEquals(0.0, loud(hear(Scape())), 1e-6)
    }
    @Test fun thePlaceDecidesWhatYouHear() {
        val day = Climate.CLEAR; val snow = Climate(cover = 0.9f, flakes = 0.5f); val rain = Climate(rain = 0.8f)
        val town = scapeOf(null, "velthar", day, 0f, 8); assertTrue(town.birds > 0 && town.crickets == 0f && town.voices > 0.2f && town.floor == Floor.STONE)
        val late = scapeOf(Room.WOODS, "velthar", day, 1f, 1); assertTrue(late.crickets > 0 && late.birds == 0f && late.floor == Floor.GRASS)
        val white = scapeOf(null, "velthar", snow, 0f, 3); assertTrue(white.birds == 0f && white.floor == Floor.SNOW)
        val inn = scapeOf(Room.TAVERN, "velthar", rain, 1f, 4); assertTrue(inn.inside && inn.fire > 0 && inn.voices >= 0.6f && inn.rain > 0 && inn.floor == Floor.WOOD && inn.birds == 0f)
        assertEquals(0f, scapeOf(Room.LIBRARY, "velthar", day, 0f, 6).voices); assertTrue(scapeOf(Room.WATERSIDE, "velthar", day, 0f, 0).water > 0.5f)
    }
    /** For listening: set VELTHAR_HEAR to a folder. */
    @Test fun recordForTheEar() {
        val dir = System.getenv("VELTHAR_HEAR") ?: return
        mapOf("markt" to scapeOf(Room.MARKET, "velthar", Climate.CLEAR, 0f, 7), "taverne" to scapeOf(Room.TAVERN, "velthar", Climate(rain = 0.8f), 1f, 6), "wald" to scapeOf(Room.WOODS, "velthar", Climate.CLEAR, 1f, 1), "schnee" to scapeOf(null, "velthar", Climate(cover = 0.9f, flakes = 0.6f), 0f, 5))
            .forEach { (n, s) -> val x = hear(s, 12, walk = true); val b = java.nio.ByteBuffer.allocate(x.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN); x.forEach { b.putShort((it * 32000).toInt().toShort()) }; java.io.File(dir, "$n.raw").writeBytes(b.array()) }
    }
}
