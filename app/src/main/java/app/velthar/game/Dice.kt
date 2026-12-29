package app.velthar.game

import app.velthar.data.*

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
    fun roll(rnd: kotlin.random.Random, n: Int, never: Collection<String> = emptyList(), own: OwnDice = OwnDice()) = Throw((WHAT.filter { it.wish == null || it.wish !in never }.map { it.name } + allowed(own.what, never)).random(rnd), (WHERE[if (n < WARM) 0 else 1].map { it.name } + (if (n < WARM) emptyList() else allowed(own.where, never))).random(rnd))
    /** Their own sides count twice, or they would hardly ever turn up; what somebody rules out never does. */
    private fun allowed(own: List<String>, never: Collection<String>) = own.filter { s -> !Grown.youngWords(s) && never.none { s.contains(it, true) } }.let { it + it }
    const val MOST = 12
    /** With one more side; null if it may not be there. The marks a throw is read by can't be part of it. */
    fun with(own: List<String>, text: String): List<String>? { val t = text.replace(Regex("[·🎲*\"„“”\\s]+"), " ").trim().take(40).trim(); return if (t.length < 2 || Grown.youngWords(t)) null else (own.filterNot { it.equals(t, true) } + t).takeLast(MOST) }
    fun said(t: Throw) = tr("*Ich würfle.* 🎲 $t\nAlso: du bei mir.", "*I roll the dice.* 🎲 $t\nSo: you, on me.")
    private val THROWN = Regex("🎲 ([^·\\n]+ · [^·\\n]+)")
    fun thrown(text: String): String? = THROWN.find(text)?.groupValues?.get(1)?.trim()
    fun count(said: List<String>) = said.count { thrown(it) != null }

    /** What the companion rolls after the player's throw. [seed]: when the game began, so that a second try rolls the same. */
    fun theirs(said: List<String>, seed: Long, never: Collection<String>, own: OwnDice): Throw { val n = count(said); return roll(kotlin.random.Random(seed + n * 7919L), n - 1, never, own) }
    private val NO = Regex("\\bnein\\b|heute nicht|nicht heute|lieber nicht|\\bno\\b[,.!]|not (?:tonight|today)", RegexOption.IGNORE_CASE)
    /** Their throw under their answer: the app puts it there, a model forgets it or rolls what it likes. */
    fun under(reply: String, t: Throw, first: Boolean): String { val bare = reply.lines().map { it.substringBefore("🎲").trimEnd() }.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
        return if (first && NO.containsMatchIn(bare.replace(Regex("\\*[^*]*\\*"), " "))) bare else bare + "\n\n" + tr("*würfelt* 🎲 $t", "*rolls the dice* 🎲 $t") }

    /** Whoever rolls gets it from the other. [said]: the player's lines since the game began; [last]: what the companion rolled last. */
    fun note(name: String, said: List<String>, last: String?): String { val mine = thrown(said.lastOrNull().orEmpty())
        return " WÜRFEL: Einer sagt was, einer sagt wo. Wer gewürfelt hat, BEKOMMT es vom anderen. Jeder darf passen. " + (if (mine != null) "Der Spieler hat gewürfelt: „$mine“. Er bekommt es also: $name TUT es, und zwar bei IHM, an SEINEM Körper (gemeint ist die Stelle des Spielers: ${mine.substringAfter("· ")}), jetzt und in dieser Antwort, auf die eigene Art, ohne Eile und nichts darüber hinaus. Falsch wäre, ihm die eigene Stelle hinzuhalten und zu warten, bis er etwas tut. Danach greift $name zu den Würfeln, und damit endet die Antwort. Was sie zeigen, setzt die App darunter: Nenn selbst KEIN Ergebnis und schieb die Würfel nicht dem Spieler hin."
            else (if (last == null) "Der Spieler hat gerade nicht gewürfelt. " else "$name hatte „$last“ gewürfelt und BEKOMMT das jetzt vom Spieler: Er hat es gerade getan, hat etwas anderes gesagt oder gepasst. Spür es und reagiere darauf. ") + "Dann schieb ihm die Würfel hin, er würfelt als Nächster. $name würfelt jetzt nicht.") + " Passt beides nicht zusammen, lacht ihr und macht etwas daraus." }
}
