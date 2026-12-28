package app.velthar.ui.street

import app.velthar.data.Character

/**
 * The shape of one body, so that you know people by their outline before you see a face: broad and square for those who
 * hold the line, round for those who feed you, long and narrow for those who know better. The shader bends the mesh to it.
 */
data class Physique(
    val shoulders: Float = 1.06f, val waist: Float = 1f, val hips: Float = 1f, val belly: Float = 0f,   // widths; belly in metres
    val legs: Float = 0.96f, val head: Float = 1.06f, val hands: Float = 1.34f, val limbs: Float = 1.06f,
    val jaw: Float = 1f, val nose: Float = 1f, val eyes: Float = 1.1f, val chin: Float = 0f,             // chin in metres
    val cloth: Int = 0, val stoop: Float = 0f, val lean: Float = 0f, val scale: Float = 1.24f, val hem: Float = 0.1f, val hat: Boolean = false,                                     // [cloth]: 0 plain, 1 stripes, 2 checks, 3 an embroidered hem, 4 patches
) {
    val body get() = floatArrayOf(shoulders, waist, hips, belly); val limb get() = floatArrayOf(legs, head, hands, limbs)
    val face get() = floatArrayOf(jaw, nose, eyes, chin); val more get() = floatArrayOf(cloth + if (cloth == 3) hem else 0f, stoop, lean, if (hat) -scale else scale)

    /** With [extras] on: hair keeps low under a hat, and over a snout there is no human face to shape (nose 0). */
    internal fun wearing(folk: Folk, extras: List<Extra>): Physique { val b = copy(hat = (folk == Folk.GUARD || folk == Folk.FARMER || folk == Folk.COOK) && extras.none { it == Extra.LONG || it == Extra.SHORT } || extras.any { it == Extra.HAT || it == Extra.HOOD || it == Extra.HELMET || it == Extra.POINTED }); return if (Extra.WOLF in extras || Extra.LIZARD in extras) b.copy(jaw = 1f, nose = 0f, eyes = 1f, chin = 0f) else b }

    companion object {
        private const val HEAD = 1.17f; private const val LEGS = 0.88f; private const val EYES = 1.32f     // a figure to remember, not a dummy: what you look at is large, what only carries is short
        private val BROAD = Regex("muskul|muscul|breitschult|broad|stämmig|stocky|hüne|bärenhaft|kräftig|burly|\\bstark|\\bstrong|\\bork|\\borc\\b|\\btroll|massig")
        private val SLIM = Regex("schlank|zierlich|hager|dünn|schmal|\\bslim|slender|\\bthin|\\blean\\b|gaunt|willowy|drahtig|\\bwiry")
        private val ROUND = Regex("rundlich|beleibt|\\bdick|mollig|füllig|bauch|plump|chubby|\\bstout|portly|\\bround(ed)? (body|figure)|big belly")
        private val DWARF = Regex("zwerg|\\bdwar(f|ven)")
        private val BIGNOSE = Regex("hakennase|große nase|hooked nose|big nose|aquiline|adlernase"); private val BIGEYES = Regex("große augen|big eyes|large eyes|kulleraugen|wide eyes")

        /** What the trade does to a body. */
        private fun of(f: Folk) = when (f) {
            Folk.MAN -> Physique(shoulders = 1.1f, limbs = 1.08f, hem = 0.74f)
            Folk.WOMAN -> Physique(shoulders = 1f, waist = 0.94f, hips = 1.08f, cloth = 3)
            Folk.ROVER -> Physique(shoulders = 1.17f, waist = 0.93f, legs = 1.02f, hands = 1.38f, hem = 0.7f)
            Folk.RANGER -> Physique(shoulders = 1.06f, waist = 0.9f, legs = 1.05f, head = 1.03f, hem = 0.7f)
            Folk.KEEPER -> Physique(shoulders = 1.08f, waist = 1.2f, hips = 1.14f, belly = 0.03f, legs = 0.86f, head = 1.08f, hands = 1.42f, limbs = 1.16f, jaw = 1.1f, nose = 1.6f, cloth = 1)
            Folk.COOK -> Physique(shoulders = 1.05f, waist = 1.18f, hips = 1.14f, belly = 0.02f, legs = 0.89f, head = 1.1f, limbs = 1.18f, jaw = 1.1f, nose = 0.9f, cloth = 2)
            Folk.FARMER -> Physique(shoulders = 1.12f, waist = 1.1f, legs = 0.92f, hands = 1.5f, limbs = 1.12f, jaw = 1.08f, nose = 1.35f, cloth = 2)
            Folk.SMITH -> Physique(shoulders = 1.24f, waist = 1.06f, legs = 0.86f, head = 0.99f, hands = 1.62f, limbs = 1.26f, jaw = 1.16f, nose = 1.3f, chin = 0.006f, lean = 0.02f)
            Folk.GUARD -> Physique(shoulders = 1.2f, waist = 0.96f, legs = 0.97f, head = 1f, hands = 1.45f, limbs = 1.16f, jaw = 1.1f, chin = 0.005f)
            Folk.ELDER -> Physique(shoulders = 0.92f, waist = 1.04f, hips = 1.04f, legs = 0.9f, head = 1.1f, limbs = 0.94f, jaw = 0.95f, nose = 1.75f, eyes = 1f, cloth = 3, stoop = 0.09f)
            Folk.GRANNY -> Physique(shoulders = 0.96f, waist = 1.12f, hips = 1.12f, belly = 0.015f, legs = 0.86f, head = 1.15f, jaw = 1.06f, nose = 1.45f, eyes = 1.04f, cloth = 2, stoop = 0.11f)
            Folk.MAGE -> Physique(shoulders = 0.98f, waist = 0.88f, hips = 1.12f, legs = 1.08f, head = 1.02f, hands = 1.42f, limbs = 0.94f, jaw = 0.92f, nose = 1.15f, chin = 0.004f, cloth = 3)
            Folk.NOBLE -> Physique(shoulders = 1.08f, waist = 0.84f, hips = 1.05f, legs = 1.09f, head = 1f, hands = 1.24f, limbs = 0.92f, jaw = 0.92f, nose = 1.35f, chin = 0.006f, cloth = 3, lean = -0.025f, hem = 0.46f)
            Folk.CHILD -> Physique(shoulders = 1f, waist = 1.04f, legs = 0.98f, head = 0.94f, hands = 1.3f, limbs = 1.1f, nose = 0.72f, eyes = 1.2f, cloth = 4, scale = 1.62f, hem = 0.72f)
            Folk.CITY_MAN -> Physique(shoulders = 1.14f, waist = 0.98f, legs = 1.02f, hands = 1.38f, hem = 0.7f)
            Folk.CITY_WOMAN -> Physique(shoulders = 1.08f, waist = 0.94f, legs = 1.05f, hands = 1.34f)
        }

        /** The build of somebody: their trade, what is said of them, and a little that is only theirs ([h] stays the same for them). */
        internal fun of(f: Folk, c: Character?, h: Int): Physique { var b = of(f); val s = c?.let { (dressWords(it) + " " + it.categories["Aussehen"].orEmpty()).lowercase() }.orEmpty()
            if (BROAD.containsMatchIn(s)) b = b.copy(shoulders = b.shoulders + 0.12f, limbs = b.limbs + 0.12f, hands = b.hands + 0.1f, jaw = b.jaw + 0.08f)
            if (SLIM.containsMatchIn(s)) b = b.copy(shoulders = b.shoulders - 0.04f, waist = b.waist - 0.08f, limbs = b.limbs - 0.1f, belly = 0f, jaw = b.jaw - 0.06f)
            if (ROUND.containsMatchIn(s)) b = b.copy(waist = b.waist + 0.16f, hips = b.hips + 0.1f, belly = b.belly + 0.03f, jaw = b.jaw + 0.08f, legs = b.legs - 0.04f)
            if (DWARF.containsMatchIn(s)) b = b.copy(shoulders = b.shoulders + 0.14f, waist = b.waist + 0.12f, legs = 0.72f, head = b.head + 0.12f, hands = b.hands + 0.12f, limbs = b.limbs + 0.14f, nose = b.nose + 0.3f)
            if (BIGNOSE.containsMatchIn(s)) b = b.copy(nose = b.nose + 0.6f); if (BIGEYES.containsMatchIn(s)) b = b.copy(eyes = b.eyes + 0.12f)
            fun own(k: Int, by: Float) = (Mesh.hash(h * 0.37f + k * 5.3f) * 2f - 1f) * by
            b = b.copy(head = b.head * HEAD, legs = b.legs * LEGS, hands = b.hands * 1.12f, eyes = b.eyes * EYES, shoulders = b.shoulders * 1.06f)
            return b.copy(shoulders = (b.shoulders + own(1, 0.05f)).coerceIn(0.86f, 1.4f), waist = (b.waist + own(2, 0.05f)).coerceIn(0.8f, 1.45f), legs = (b.legs + own(3, 0.035f)).coerceIn(0.6f, 1.1f), head = (b.head + own(4, 0.03f)).coerceIn(1f, 1.5f),
                jaw = (b.jaw + own(5, 0.09f)).coerceIn(0.82f, 1.3f), nose = (b.nose + own(6, 0.35f)).coerceIn(0.55f, 2.4f), eyes = (b.eyes + own(7, 0.07f)).coerceIn(1f, 1.72f), chin = b.chin + own(8, 0.004f), cloth = if (b.cloth == 0) (if (h % 3 == 0) 0 else 1 + h / 5 % 4) else b.cloth) }
    }
}
