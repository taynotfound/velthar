package app.velthar.game

import app.velthar.data.*

/** Before an evening for two they stand at the wardrobe and ask: this one or that one? What is chosen is what they wear when it's time. */
object Wear {
    /** [label]: on the button; [what]: for the model, about {N}. */
    private class Piece(val key: String, val de: String, val en: String, val what: String, val from: Int = 2) { val label get() = tr(de, en) }
    private val PAIRS = listOf(
        Piece("buttons", "Das mit den vielen Knöpfen", "The one with all the buttons", "ein Oberteil mit einer langen Reihe winziger Knöpfe, für die man Geduld braucht") to Piece("bow", "Das mit der einen Schleife", "The one with the single bow", "ein Oberteil, das nur eine einzige Schleife zusammenhält"),
        Piece("dark", "Etwas Dunkles, das raschelt", "Something dark that rustles", "etwas Dunkles aus schwerem Stoff, das bei jedem Schritt raschelt") to Piece("light", "Etwas Helles, eine Schulter frei", "Something light, one shoulder bare", "etwas Helles, Weiches, das immer wieder von einer Schulter rutscht"),
        Piece("yours", "Mein Hemd, das du nie zurückgibst", "My shirt, the one you never give back", "das Hemd des Spielers, das {N} nie zurückgegeben hat, zu weit oder zu eng und offensichtlich oft getragen") to Piece("new", "Etwas, das ich noch nicht kenne", "Something I haven't seen yet", "etwas ganz Neues, für diesen Abend gekauft oder genäht, in dem {N} sich noch nicht ganz sicher fühlt"),
        Piece("high", "Hochgeschlossen bis zum Kinn", "Buttoned up to the chin", "etwas streng Hochgeschlossenes, das bis zum Kinn zugeknöpft ist und gerade deshalb neugierig macht", 3) to Piece("bare", "Barfuß und im weiten Hemd", "Barefoot, in a loose shirt", "nur ein weites, langes Hemd, die Füße bloß, als wäre {N} schon zu Hause angekommen", 3),
        Piece("coat", "Den guten Mantel, sonst verrätst du nichts", "The good coat, and you won't say more", "den guten Mantel, geschlossen, und {N} verrät nicht, was darunter ist", 3) to Piece("first", "Was du beim ersten Mal anhattest", "What you wore the first time", "genau das, was {N} an dem Tag trug, an dem ihr euch kennengelernt habt, inzwischen an einer Stelle geflickt"))
    private const val OWN = "own"
    private val ALL = PAIRS.flatMap { listOf(it.first, it.second) }.associateBy { it.key }
    private fun said(p: Piece, en: Boolean) = if (en) "For our evening: ${p.en.replaceFirstChar { it.lowercase() }}. Please." else "Für unseren Abend: ${if (p.de.startsWith("Mein")) p.de.replaceFirst("Mein", "mein") else p.de.replaceFirstChar { it.lowercase() }}. Bitte."
    private const val FREE_DE = "Such du es aus. Ich will überrascht werden, wenn du die Tür aufmachst."; private const val FREE_EN = "You choose. I want to be surprised when you open the door."

    /** Two pieces and a free hand, each with the line that says so; empty when there is nothing to ask. */
    fun asks(t: Plan?, p: Profile, c: Character, today: Long, hour: Int): List<Pair<String, String>> { if (t == null || t.wear.isNotEmpty() || t.hers == "dress" || c.kindOf != Kind.HUMAN || !Tryst.may(p, c) || Tryst.due(t, today, hour) != Tryst.Due.AHEAD) return emptyList()
        val l = PAIRS.filter { it.first.from <= Grown.cast(p, listOf(c)).filters.romance }; val (a, b) = l[Math.floorMod(c.id.hashCode() + t.day * 5, l.size.toLong()).toInt()]
        return listOf(a, b).map { it.label to said(it, Lang.en) } + (tr("Überrasch mich", "Surprise me") to tr(FREE_DE, FREE_EN)) }
    /** What the player has just wished for, or blank. */
    fun heard(text: String): String = if (FREE_DE in text || FREE_EN in text) OWN else ALL.values.firstOrNull { said(it, false) in text || said(it, true) in text }?.key.orEmpty()
    fun chosen(t: Plan, text: String): Plan = heard(text).let { if (it.isEmpty() || t.wear.isNotEmpty()) t else t.copy(wear = it) }
    /** Shown in the chat on the evening itself: what was wished for. */
    fun line(t: Plan?, n: String, today: Long, hour: Int): String? = t?.takeIf { it.tries <= 2 && Tryst.due(it, today, hour) == Tryst.Due.NOW }?.let { ALL[it.wear] }?.let { tr("👗 $n trägt, was du dir gewünscht hast: ", "👗 $n is wearing what you wished for: ") + it.label.replaceFirstChar { x -> x.lowercase() } }
    private fun what(key: String, n: String) = ALL[key]?.what?.replace("{N}", n)

    /** On the answer to the wish. */
    fun promised(t: Plan, text: String, n: String): String { val k = heard(text); if (k.isEmpty() || t.wear.isNotEmpty()) return ""; val w = what(k, n)
        return if (w == null) " | KLEIDERFRAGE: Der Spieler überlässt $n die Wahl, was $n an eurem Abend trägt. $n hat längst etwas im Kopf, sagt nicht, was, und verrät nur eine einzige Kleinigkeit daran: wie es sich anfühlt, wie es klingt oder wen es beim letzten Mal sprachlos gemacht hat. "
        else " | KLEIDERFRAGE: Der Spieler wünscht sich, dass $n an eurem Abend das hier trägt: $w. $n antwortet genau darauf, auf die eigene Art (geschmeichelt, spöttisch oder ertappt), erzählt eine Kleinigkeit zu diesem Stück und stellt eine eigene, nicht ganz ernste Bedingung an die Kleidung des Spielers. Umgezogen wird erst an dem Abend. " }
    /** When the evening has come: seen at once, and still known an answer or two later. */
    fun worn(t: Plan, n: String): String { if (t.wear.isEmpty()) return ""; val w = what(t.wear, n)
        return if (t.tries > 0) (if (t.tries > 2 || w == null) "" else " | $n trägt heute $w, solange es niemand auszieht. ")
        else if (w == null) "KLEIDUNG: $n durfte selbst aussuchen und trägt heute etwas, das es im Alltag nie zu sehen gibt. Deine Antwort BEGINNT damit: Die erste Geste zeigt es, mit Stoff, Farbe und einer Stelle, an der der Blick hängen bleibt. Der Spieler hat sich eine Überraschung gewünscht, und $n wartet sichtlich auf sein Gesicht. "
        else "KLEIDUNG: $n trägt heute, was der Spieler sich gewünscht hat: $w. Nicht die übliche Kleidung. Deine Antwort BEGINNT damit: Die erste Geste zeigt genau dieses Stück, mit Stoff, Farbe und einer Kleinigkeit daran. Danach ein Satz von $n darüber, ob der Spieler zufrieden ist oder ob er seinen Teil der Abmachung gehalten hat. " }
}
