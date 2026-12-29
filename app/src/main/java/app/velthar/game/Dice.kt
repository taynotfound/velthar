package app.velthar.game

import app.velthar.data.tr

/** Two dice for two grown-ups: one says what, one says where. The phone rolls, for both of them: a model would always roll what it likes. */
object Dice {
    const val ID = "dice"
    /** One side of a die. [wish]: the taste it belongs to; what one of the two never wants isn't on the die. */
    private class Side(val de: String, val en: String, val wish: String? = null) { val name get() = tr(de, en) }
    private val WHAT = listOf(Side("küssen", "kiss"), Side("mit den Fingerspitzen", "with the fingertips"), Side("warmer Atem", "warm breath"), Side("ein Wort hinflüstern", "whisper a word there", "Flüstern"), Side("ganz leicht mit den Zähnen", "ever so lightly with the teeth", "Grobheit"), Side("ohne Hände", "no hands"), Side("einmal, dann warten", "once, then wait", "langsames Necken"))
    /** The first throws stay above the collar, the later ones don't. */
    private val WHERE = listOf(listOf(Side("Handgelenk", "wrist"), Side("Nacken", "nape of the neck"), Side("Ohr", "ear"), Side("Schulter", "shoulder"), Side("Mundwinkel", "corner of the mouth"), Side("Handfläche", "palm")),
        listOf(Side("Hals", "neck"), Side("Schlüsselbein", "collarbone"), Side("Rücken", "back"), Side("Bauch", "belly"), Side("Innenseite des Schenkels", "inside of the thigh"), Side("wo du willst", "wherever you like")))
    private const val WARM = 3
    class Throw(val what: String, val where: String) { override fun toString() = "$what · $where" }

    /** [n]: how many throws there have been in this game. */
    fun roll(rnd: kotlin.random.Random, n: Int, never: Collection<String> = emptyList()) = Throw(WHAT.filter { it.wish == null || it.wish !in never }.random(rnd).name, WHERE[if (n < WARM) 0 else 1].random(rnd).name)
    fun said(t: Throw) = tr("*Ich würfle.* 🎲 $t\nDas bekomme ich von dir.", "*I roll the dice.* 🎲 $t\nI get that from you.")
    private val THROWN = Regex("🎲 ([^·\\n]+ · [^·\\n]+)")
    fun thrown(text: String): String? = THROWN.find(text)?.groupValues?.get(1)?.trim()
    fun count(said: List<String>) = said.count { thrown(it) != null }

    /** Whoever rolls gets it from the other. [said]: the player's lines since the game began; [seed]: when it began, so that a second try rolls the same. */
    fun note(name: String, said: List<String>, seed: Long, never: Collection<String> = emptyList()): String { val mine = thrown(said.lastOrNull().orEmpty()); val n = count(said)
        return " WÜRFEL: Einer sagt was, einer sagt wo. Wer gewürfelt hat, BEKOMMT es vom anderen. Jeder darf passen. " + (if (mine != null) "Der Spieler hat gewürfelt: „$mine“. Zwei Schritte, beide gehören in DIESE Antwort. 1) $name tut genau das beim SPIELER, an SEINEM Körper (nicht umgekehrt), auf die eigene Art und ohne Eile, nichts darüber hinaus. 2) Dann würfelt $name selbst, und die Würfel zeigen: „${roll(kotlin.random.Random(seed + n * 7919L), n - 1, never)}“. Die Antwort endet mit dieser Zeile und höchstens einem kurzen Satz dazu: 🎲 ${roll(kotlin.random.Random(seed + n * 7919L), n - 1, never)}. Kein anderes Ergebnis erfinden. Der Spieler ist dann dran, es bei $name zu tun; tu es nicht für ihn."
            else "Der Spieler hat gerade nicht gewürfelt: Spür, was er tut, und reagiere darauf (war es sein Zug, dann war es das, was $name zuletzt gewürfelt hat); dann schieb ihm die Würfel hin, er würfelt als Nächster. $name würfelt jetzt nicht und fragt nicht „was oder wo“.") + " Passt beides nicht zusammen, lacht ihr und macht etwas daraus." }
}
