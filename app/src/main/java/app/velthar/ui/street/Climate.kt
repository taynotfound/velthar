package app.velthar.ui.street

import androidx.compose.ui.graphics.Color
import java.time.Instant
import java.time.ZoneId

/**
 * Season and weather over a town, all from 0 to 1. [cover]: snow that lies · [rain] and [flakes]: what falls · [autumn]: how far the
 * leaves have turned · [ash]: what falls is ash, not snow.
 */
class Climate(val cover: Float = 0f, val rain: Float = 0f, val flakes: Float = 0f, val autumn: Float = 0f, val ash: Boolean = false) {
    /** How much of the sky is covered. */
    val leaves: Boolean get() = autumn > 0.3f && rain < 0.1f && flakes == 0f && !ash
    val grey: Float get() = maxOf(rain, flakes * 0.75f)

    companion object {
        val CLEAR = Climate()
        private const val SPELL = 3 * 3_600_000L     // weather stays for three hours

        /** The weather of [world] at [now]: the seasons of the calendar, and the same for everyone who looks at that hour. */
        fun of(world: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): Climate {
            val day = Instant.ofEpochMilli(now).atZone(zone).dayOfYear
            var h = (now / SPELL) * 2_654_435_761L + world.hashCode() * 40_503L; h = h xor (h ushr 17); h *= 0x5DEECE66DL; h = h xor (h ushr 21)
            val dice = Math.floorMod(h, 1000L) / 1000f; val much = 0.45f + 0.55f * Math.floorMod(h ushr 12, 1000L) / 1000f
            return when (world) {
                "aschezeit" -> Climate(flakes = 0.35f + 0.4f * dice, ash = true)
                "schleife" -> CLEAR                                    // always the same Sunday
                "neonia" -> Climate(rain = if (dice < 0.6f) much else 0f)
                else -> when {
                    day >= 335 || day < 60 -> Climate(cover = 0.9f, flakes = if (dice < 0.4f) much else 0f)
                    day >= 265 -> Climate(autumn = ((day - 265) / 25f).coerceIn(0.35f, 1f), rain = if (dice < 0.33f) much else 0f)
                    else -> Climate(rain = if (dice < 0.18f) much else 0f)
                }
            }
        }

        /** Rain and snow for the graphics chip: they stay round the camera, the shader lets them fall. First 0..1 in a box, then a number that says from how much weather on they show. */
        val drops: FloatArray by lazy {
            val m = Mesh(); val r = kotlin.random.Random(5)
            for (kind in listOf(4f, 5f)) repeat(1500) { val x = r.nextFloat(); val y = r.nextFloat(); val z = r.nextFloat(); val s = r.nextFloat(); val size = r.nextFloat()
                for ((u, v) in listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to -1f, 1f to 1f, -1f to 1f)) m.raw(x, y, z, s, size, 0f, Color.White, u, v, kind) }
            m.trimmed()
        }
    }
}
