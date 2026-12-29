package app.velthar.game

import app.velthar.data.*
import app.velthar.ui.street.Animals
import app.velthar.ui.street.Animals.Kind.*

/**
 * The animals of your companions lend a paw in an adventure: what each can do depends on what it is. Sending one is a
 * roll like any other. They come back every time; what goes wrong is embarrassing, never sad.
 */
object Paws {
    const val SKILL = "Tiergespür"
    /** [act]: what you ask of it, by which the narrator's note is found again. [told]: how far it goes. */
    enum class Talent(val emoji: String, private val de: String, private val en: String, private val actDe: String, private val actEn: String, val hard: Checks.Hard, val told: String) {
        SCOUT("🪶", "Auskundschaften", "Scout ahead", "Flieg voraus und sieh nach", "Fly ahead and have a look", Checks.Hard.EASY, "es fliegt voraus und zeigt durch sein Verhalten, was dort ist: eine Zahl, eine Richtung, eine Gefahr oder ein mitgebrachtes Beweisstück"),
        TRACK("👃", "Spur aufnehmen", "Pick up the scent", "Nimm die Spur auf", "Pick up the scent", Checks.Hard.EASY, "es findet eine Fährte oder einen Geruch und führt ein Stück weit in die richtige Richtung"),
        SLIP("🕳️", "Durch Ritzen schlüpfen", "Slip through gaps", "Schlüpf hinein und bring mir etwas mit", "Slip inside and bring me something", Checks.Hard.MEDIUM, "es kommt durch einen Spalt, ein Gitter oder unter einer Tür hindurch und kann etwas Kleines, Leichtes bringen oder einen Riegel anstupsen"),
        LURE("🎭", "Ablenken", "Make a scene", "Mach ein großes Theater", "Make a big scene", Checks.Hard.EASY, "alle in der Nähe schauen für ein paar Atemzüge nur auf das Tier"),
        STEAL("🤏", "Stibitzen", "Pinch something", "Hol es dir, aber leise", "Go and get it, quietly", Checks.Hard.HARD, "es nimmt jemandem unbemerkt einen kleinen Gegenstand ab, der sichtbar ist"),
        SNIFF("🍄", "Verstecktes finden", "Find what is hidden", "Such alles ab", "Search everywhere", Checks.Hard.MEDIUM, "es findet hier etwas Verstecktes, Vergrabenes oder Essbares, falls es so etwas gibt; sonst zeigt es klar, dass hier nichts ist"),
        FORCE("💪", "Aufbrechen", "Break through", "Mit Anlauf, mitten durch", "Take a run-up, right through", Checks.Hard.MEDIUM, "es rennt etwas um, reißt etwas auf oder zieht etwas Schweres; leise ist das nicht"),
        SCARE("🦷", "Einschüchtern", "Frighten them", "Zeig ihnen die Zähne", "Show them your teeth", Checks.Hard.MEDIUM, "jemand weicht zurück oder überlegt es sich anders; verletzt wird niemand"),
        CALM("🤍", "Beruhigen", "Calm somebody", "Leg dich ganz ruhig dazu", "Lie down close, quite calmly", Checks.Hard.EASY, "ein aufgebrachter Mensch oder ein verängstigtes Tier wird ruhiger und lässt mit sich reden"),
        SPARK("🔥", "Feuer machen", "Light a fire", "Einmal kräftig pusten", "One good puff", Checks.Hard.MEDIUM, "eine kleine Flamme oder glühend heiße Luft, höchstens so groß wie ein Lagerfeuer"),
        ECHO("👂", "Belauschen", "Listen in", "Setz dich dazu und hör gut zu", "Sit with them and listen closely", Checks.Hard.MEDIUM, "es schnappt ein Gespräch auf und plappert zwei, drei Wörter davon nach, die stimmen, aber aus dem Zusammenhang gerissen sind");
        val label get() = tr(de, en); val act get() = tr(actDe, actEn); internal fun isIn(t: String) = t.contains(actDe, true) || t.contains(actEn, true) }

    /** What an animal of this kind is good at; one nobody has heard of can still make a scene. */
    fun talents(species: String): List<Talent> = when (Animals.named(species)) {
        DOG -> listOf(Talent.TRACK, Talent.CALM); HUSKY, WOLF -> listOf(Talent.TRACK, Talent.SCARE); FOX -> listOf(Talent.TRACK, Talent.STEAL); CAT -> listOf(Talent.SLIP, Talent.CALM)
        RAVEN, GULL -> listOf(Talent.SCOUT, Talent.STEAL); OWL -> listOf(Talent.SCOUT, Talent.SNIFF); PARROT -> listOf(Talent.SCOUT, Talent.ECHO); RAT, IMP, WIGHT -> listOf(Talent.SLIP, Talent.STEAL)
        BEETLE -> listOf(Talent.SLIP, Talent.SNIFF); HEDGEHOG, PIG -> listOf(Talent.SNIFF, Talent.LURE); SALAMANDER -> listOf(Talent.SLIP, Talent.SPARK); DRAGON -> listOf(Talent.SPARK, Talent.SCARE)
        BEAR, GOAT -> listOf(Talent.FORCE, Talent.SCARE); HORSE, COW, DONKEY -> listOf(Talent.FORCE, Talent.CALM); PEACOCK, CHICKEN, DUCK, FROG -> listOf(Talent.LURE, Talent.SNIFF); RABBIT, SHEEP, DEER -> listOf(Talent.CALM, Talent.LURE)
        null -> listOf(Talent.LURE, Talent.SNIFF) }

    fun emoji(p: Pet) = p.emoji.ifBlank { Animals.named(p.species)?.sign ?: "🐾" }
    private fun called(p: Pet) = p.name.ifBlank { p.species }.trim()
    /** Whose animals are there, in the order of the party. */
    fun along(comps: List<Character>) = comps.filter { !it.dead && !it.isPlayer }.mapNotNull { c -> (c.petOf ?: self(c, comps))?.takeIf { called(it).isNotBlank() }?.let { c to it } }
    /** An animal that came along without its person can be sent, too. */
    private fun self(c: Character, comps: List<Character>): Pet? = if (c.kindOf != Kind.PET || comps.any { it.id == c.ownerId }) null else Pet(c.name, PetMind.species(c, Profile())?.label().orEmpty(), c.emoji)
    /** Whoever cannot stand you does not lend you their animal. */
    fun lends(c: Character) = c.affection >= 0

    fun words(p: Pet, t: Talent, aim: String = "") = tr("„Los, ${called(p)}!“ *${t.act}.*", "“Go, ${called(p)}!” *${t.act}.*") + aim.replace("*", "").trim().let { if (it.isEmpty()) "" else " *" + tr("Mein Ziel: ", "My aim: ") + it + "*" }
    /** The animal and the talent in these words; nothing for an animal that is not there. */
    fun sent(text: String, comps: List<Character>): Triple<Character, Pet, Talent>? { if (text.startsWith("(")) return null
        for ((c, p) in along(comps).filter { lends(it.first) }) if (text.contains(called(p) + "!", true)) talents(p.species).firstOrNull { it.isIn(text) }?.let { return Triple(c, p, it) }
        return null }
    /** Sent within the last three moves it still pants: one step harder. */
    fun tired(p: Pet, past: List<ChatMessage>) = past.filter { it.role == "user" }.takeLast(3).any { m -> m.text.contains(called(p) + "!", true) && Talent.entries.any { it.isIn(m.text) } }
    fun check(p: Pet, t: Talent, past: List<ChatMessage>) = Checks.Check(SKILL, Checks.Hard.entries[(t.hard.ordinal + if (tired(p, past)) 1 else 0).coerceAtMost(2)])

    private fun whose(c: Character, p: Pet) = if (c.kindOf == Kind.PET) "ist selbst Begleiter" else "gehört ${c.name}"
    fun told(action: String, comps: List<Character>, roll: Roll? = null): String { val (c, p, t) = sent(action, comps) ?: return ""; val who = called(p); val kind = p.species.ifBlank { tr("Tier", "animal") }
        val fair = " $who kommt danach immer heil zurück, stirbt nicht und geht nicht verloren.${if (c.kindOf == Kind.PET) "" else " ${c.name} sieht zu und reagiert kurz, stolz, besorgt oder peinlich berührt."} $who spricht nicht, zeig alles durch Verhalten."
        return if (roll != null && !Checks.end(roll).good) " | TIER GESCHICKT, ES MISSLINGT: Der Spieler schickt $who ($kind, ${whose(c, p)}). $who tut etwas anderes, typisch für das Tier und komisch; das Gewünschte (${t.told}) geschieht NICHT, das Hindernis besteht weiter.$fair"
            else " | TIER GESCHICKT: Der Spieler schickt $who ($kind, ${whose(c, p)}) mit Erlaubnis los. Was gelingen kann: ${t.told}. Mehr nicht. Das Ergebnis bringt die Geschichte wirklich weiter.$fair" }
    /** So that the narrator thinks of them; at most one of the three choices. */
    fun known(comps: List<Character>) = along(comps).filter { lends(it.first) }.takeIf { it.isNotEmpty() }?.joinToString("; ", " | TIERE DABEI: ", ". Passt eines wirklich zur Lage, darf gelegentlich eine der Optionen es schicken, im Wortlaut wie: \"OPTION: [$SKILL leicht] „Los, NAME!“ *AUFTRAG.*\", mit genau diesem Auftrag. Nicht in jeder Szene.") { (_, p) -> "${called(p)} (${talents(p.species).joinToString(" oder ") { "„${it.act}“, ${it.hard.de}" }})" }.orEmpty()
}
