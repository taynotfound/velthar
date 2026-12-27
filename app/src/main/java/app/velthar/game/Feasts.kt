package app.velthar.game

import app.velthar.data.tr
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * What a place celebrates. Everybody who has time comes to the square; [rumor] is where an adventure can begin.
 * [months]: when it is held (empty: all year); [world]: only there.
 */
enum class Feast(val emoji: String, private val de: String, private val en: String, private val aboutDe: String, private val aboutEn: String, private val rumorDe: String, private val rumorEn: String,
                 val acts: List<Pair<String, String>>, private val months: IntRange = 1..12, private val world: String? = null) {
    LIGHTS("🏮", "Lichterfest", "Festival of lights", "Heute hängt hier jede Person eine Laterne für jemand anderen auf.", "Today everyone here hangs up a lantern for somebody else.",
        "Eine der Laternen trägt meinen Namen, und niemand will sie aufgehängt haben", "one of the lanterns bears my name, and nobody admits to having hung it",
        listOf("hängt eine Laterne auf" to "hanging up a lantern", "sucht die eigene Laterne" to "looking for their own lantern", "zählt die Lichter" to "counting the lights")),
    TUNES("🎻", "Fest der schiefen Töne", "Feast of the wrong notes", "Heute spielt jede Person ein Instrument, das sie nicht kann. Beifall ist Pflicht.", "Today everyone plays an instrument they can't. Applause is mandatory.",
        "Seit heute Morgen fehlt eine Melodie: Niemand kann sich an das Dorflied erinnern", "a tune has been missing since this morning: nobody can remember the village song",
        listOf("tanzt aus der Reihe" to "dancing out of line", "quält eine Geige" to "torturing a fiddle", "klatscht im falschen Takt" to "clapping off the beat")),
    MASKS("🎭", "Maskentag", "Day of masks", "Heute trägt hier jede Person ein fremdes Gesicht und darf sagen, was sie sonst verschweigt.", "Today everyone here wears another face and may say what they usually keep quiet.",
        "Es wurden dreizehn Masken verteilt, aber vierzehn sind auf dem Platz", "thirteen masks were handed out, but there are fourteen on the square",
        listOf("rückt die Maske zurecht" to "straightening their mask", "rät, wer du bist" to "guessing who you are", "verbeugt sich übertrieben" to "bowing far too low")),
    SOUP("🍲", "Großes Suppenfest", "Great soup feast", "Heute kocht der ganze Ort in einem einzigen Kessel. Was hineinkam, wird nicht gefragt.", "Today the whole place cooks in one single cauldron. Nobody asks what went in.",
        "Die goldene Kelle ist verschwunden, und ohne sie darf niemand anfangen", "the golden ladle has vanished, and nobody may start without it",
        listOf("probiert die Suppe" to "tasting the soup", "verlangt nach mehr Salz" to "demanding more salt", "trägt Schüsseln herum" to "carrying bowls around")),
    BLOSSOM("🌸", "Blütenfest", "Blossom feast", "Heute wird alles bekränzt, was stillhält, auch die Ziegen.", "Today everything that holds still gets a wreath, goats included.",
        "Eine Blume auf dem Platz ist über Nacht gewachsen und flüstert Namen", "a flower on the square grew overnight and whispers names",
        listOf("flicht einen Kranz" to "weaving a wreath", "bekränzt eine Ziege" to "putting a wreath on a goat", "wirft Blütenblätter" to "throwing petals"), 3..5),
    HARVEST("🎃", "Erntefest", "Harvest feast", "Heute wird das größte Gemüse gekrönt. Die Jury ist bestechlich und weiß das auch.", "Today the biggest vegetable is crowned. The jury can be bribed and knows it.",
        "Der Siegerkürbis hat in der Nacht geklopft, von innen", "the winning pumpkin knocked last night, from the inside",
        listOf("misst einen Kürbis" to "measuring a pumpkin", "besticht die Jury" to "bribing the jury", "stapelt Äpfel" to "stacking apples"), 8..10),
    EMBERS("❄️", "Glutnacht", "Night of embers", "Heute bringt jedes Haus ein Stück Glut auf den Platz, damit keines allein friert.", "Today every house brings an ember to the square, so that none has to freeze alone.",
        "Ein Haus hat Glut geschickt, das seit zwanzig Jahren leer steht", "a house sent embers that has been empty for twenty years",
        listOf("wärmt sich die Hände" to "warming their hands", "verteilt heißen Apfelsaft" to "handing out hot apple juice", "legt Glut nach" to "adding embers"), 11..14),
    SPARKS("🎆", "Nacht der Drohnen", "Night of drones", "Heute gehört der Himmel für ein paar Stunden niemandem, und alle lassen etwas steigen.", "For a few hours tonight the sky belongs to nobody, and everyone sends something up.",
        "Eine Drohne schreibt immer wieder dieselbe Adresse an den Himmel", "one drone keeps writing the same address into the sky",
        listOf("lässt eine Drohne steigen" to "sending up a drone", "filmt den Himmel" to "filming the sky", "tanzt im Regenlicht" to "dancing in the rain light"), world = "neonia"),
    WATER("💧", "Wassertag", "Water day", "Heute trinken hier alle vom selben Krug, auch wer sich gestern noch gestritten hat.", "Today everyone drinks from the same jug, even those who quarrelled yesterday.",
        "Der Krug ist voller als heute Morgen, und niemand hat nachgegossen", "the jug is fuller than this morning, and nobody refilled it",
        listOf("reicht den Krug weiter" to "passing on the jug", "schließt Frieden" to "making peace", "singt ein altes Lied" to "singing an old song"), world = "aschezeit");

    val title get() = tr(de, en); val about get() = tr(aboutDe, aboutEn); val rumor get() = tr(rumorDe, rumorEn)
    private fun fits(d: LocalDate, w: String) = if (w == "neonia" || w == "aschezeit") world == w else world == null && (d.monthValue in months || d.monthValue + 12 in months)

    companion object {
        /** From when to when people celebrate. */
        val HOURS = 10..22
        const val EVERY = 7L
        /** For tests: this feast is on everywhere, at any hour. */
        internal var forced: Feast? = null
        /** What children do, whatever the feast. */
        val PLAY = listOf("rennt mit einer Laterne herum" to "running about with a lantern", "hat Honig im Gesicht" to "has honey all over their face", "tanzt auf einem Bein" to "dancing on one leg")
        private fun mix(s: String): Int { var h = s.hashCode(); h = h xor (h ushr 15); h *= -0x7a143589; return (h xor (h ushr 13)) and 0x7fffffff }
        /** The feast of [place] on [day], if it is its day: once a week, each place on its own. */
        fun on(place: String, world: String, day: LocalDate): Feast? {
            val n = day.toEpochDay() + mix(place) % EVERY; if (Math.floorMod(n, EVERY) != 0L) return null
            return entries.filter { it.fits(day, world) }.let { it[mix(place + Math.floorDiv(n, EVERY)) % it.size] }
        }
        fun day(now: Long): LocalDate = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        internal fun hour(now: Long) = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour
        internal fun comes(who: String, hour: Int) = mix(who + hour / 3) % 10 < 6
        internal fun deed(l: List<Pair<String, String>>, who: String, hour: Int) = l[mix("$who|$hour") % l.size]
        internal fun act(l: List<Pair<String, String>>, who: String, hour: Int) = deed(l, who, hour).let { tr(it.first, it.second) }
    }
}
