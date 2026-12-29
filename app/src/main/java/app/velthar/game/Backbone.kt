package app.velthar.game

import app.velthar.data.*

/**
 * Somebody who agrees with everything is nobody. "You may disagree" is read past by a model, so whatever tempts a character to please
 * (praise, a request, "don't you think?", a second try after a no, "be nicer") is recognised here, and the turn gets a stance of its own.
 */
object Backbone {
    enum class Pull { PRESSED, RESHAPE, OPINION, PRAISE, REQUEST, OWN }
    private fun rx(t: String) = Regex("(?<!\\p{L})(?:$t)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** Not the moment to be difficult. */
    private val LOW = rx("traurig|weine?|geweint|angst|allein|einsam|erschöpft|kann nicht mehr|gestorben|krank|verzweifelt|geht(?:'s| es) mir (?:nicht gut|schlecht|mies|dreckig)|sad|crying|afraid|lonely|exhausted|died|can't go on|feel (?:bad|awful)")
    private val NO = rx("nein|nö|nicht heute|lass das|vergiss es|kommt nicht in ?frage|das (?:mache|tue|sage|gebe|zeige) ich nicht|auf keinen fall|keine chance|lieber nicht|ich will nicht|no|not today|forget it|no way|i won't|i'd rather not|absolutely not")
    private val AGAIN = rx("bitte+|komm schon|ach komm|jetzt komm|doch|trotzdem|sei nicht so|hab dich nicht so|stell dich nicht so an|nur (?:ein|dieses eine) ?mal|mir zuliebe|warum denn nicht|wieso nicht|sag schon|mach schon|please|come on|don't be like that|just (?:this )?once|for me|why not")
    private val RESHAPE = rx("sei (?:doch |bitte |mal |ein bisschen |etwas |nicht so |lieber |einfach )*(?:nett|netter|lieb|lieber|freundlich|freundlicher|sanfter|anders|kalt|streng|gemein|kühl|zickig|stur|fies|locker|lockerer)|du (?:sollst|musst|solltest) (?:\\p{L}+ )?(?:netter|lieber|freundlicher|anders)(?: sein| werden)?|be (?:a bit |a little |more )?(?:nice|nicer|kind|kinder|sweeter|friendlier)|stop being so")
    private val OPINION = rx("findest du nicht|meinst du nicht|glaubst du nicht|(?:hab|habe) ich recht|recht habe ich|stimmt'?s|nicht wahr|ich (?:finde|glaube|meine|denke),? (?:dass|du|das|man|die|der|es|alle)|was (?:hältst|meinst|denkst) du|don't you (?:think|agree)|am i right|i (?:think|believe) (?:that|you|the|we|people|everyone)|what do you think") 
    private val OR = Regex(",? oder(?: nicht)?\\s*\\?|, right\\?|, isn't it\\?", RegexOption.IGNORE_CASE)
    private val PRAISE = rx("(?:du bist|du siehst|bist du|siehst du|ihr seid)(?: \\p{L}+){0,4} (?:schön|schöner?|hübsch|wunderschön|toll|großartig|wunderbar|süß|perfekt|klug|heiß|bezaubernd|umwerfend|gut aus|die beste|der beste|das beste)|(?:schöne|wunderschöne|tolle|hübsche) (?:augen|haare|stimme|hände)|ich (?:mag|liebe|bewundere|vergöttere) (?:dich|deine?n?)|you(?:'re| are| look)(?: \\p{L}+){0,4} (?:beautiful|pretty|great|amazing|wonderful|cute|perfect|smart|hot|stunning|the best)|beautiful eyes|i (?:love|adore|admire) (?:you|your)")
    private val REQUEST = Regex("(?:^|[.!?*]\\s*)(?:bitte |komm,? |na,? )?(?:gib|hilf|hol|bring|zeig|erzähl|verrat|sag|sing|tanz|koch|mach|geh|lass|leih|schenk|begleite|kannst du|könntest du|würdest du|machst du|gibst du|hilfst du|kommst du|gehst du|willst du|give|help|fetch|bring|show|tell|sing|dance|cook|go|let|lend|can you|could you|would you|will you)(?!\\p{L})", RegexOption.IGNORE_CASE)

    fun pull(history: List<ChatMessage>): Pull? { val at = history.indexOfLast { it.role == "user" }; if (at < 0) return null; val said = history[at].text; val spoken = said.replace(Regex("\\*[^*]*\\*"), " ").trim(); if (LOW.containsMatchIn(said)) return null
        val before = history.take(at).filter { it.role == "assistant" }.takeLast(2).joinToString(" ") { it.text }.replace(Regex("\\*[^*]*\\*"), " "); val turn = history.count { it.role == "assistant" }
        return when { NO.containsMatchIn(before) && AGAIN.containsMatchIn(spoken) -> Pull.PRESSED; RESHAPE.containsMatchIn(spoken) -> Pull.RESHAPE; OPINION.containsMatchIn(spoken) || OR.containsMatchIn(spoken) -> Pull.OPINION; PRAISE.containsMatchIn(said) -> Pull.PRAISE; REQUEST.containsMatchIn(spoken) -> Pull.REQUEST
            turn >= 2 && turn % 3 == 2 -> Pull.OWN; else -> null } }

    /** How this one says no: nobody turns into a grouch for it. */
    private fun way(c: Character): String { fun v(k: String) = c.traits[k] ?: 0
        return when { v("aggression") >= 4 || v("impulsiv") >= 7 -> "schroff und ohne Umweg"; v("humor") >= 5 -> "mit Spott, hinter dem es ernst ist"; v("extro") <= -5 -> "knapp, fast wortlos"; v("dominant") >= 5 -> "ruhig, als wäre es längst entschieden"; v("liebevoll") + v("fuersorge") >= 8 -> "warm im Ton, aber ohne ein Stück nachzugeben"; else -> "klar und auf die eigene Art" } }
    private const val N = "{N}"
    private const val YOURS = "Entscheide aus Wesen, Zielen, Wunde und dem, was $N hasst, nicht danach, was den Spieler freut. "

    /** Only in ordinary talk: not in an emergency, a lesson, a play or a love scene, and not for animals; the caller sees to that. */
    fun note(c: Character, history: List<ChatMessage>): String { val pull = pull(history) ?: return ""; val before = history.filter { it.role == "assistant" }.takeLast(2).asReversed().joinToString(" ") { it.text }; val seed = Math.floorMod(history.count { it.role == "user" } * 7 + c.id.hashCode(), 3)
        val told = when (pull) {
            Pull.PRESSED -> "$N hat gerade Nein gesagt" + (before.split(Regex("(?<=[.!?…])\\s+")).firstOrNull { NO.containsMatchIn(it) }?.replace("*", "")?.trim()?.take(140)?.let { " (»$it«)" }.orEmpty()) + ", und der Spieler versucht es noch einmal. Bitten, Betteln und Charme sind kein neuer Grund: Es BLEIBT beim Nein, kürzer als eben, kein „na gut“, kein „ausnahmsweise“, kein „vielleicht später“, KEIN Ersatzangebot, keine Aufgabe, mit der er es sich verdienen könnte. Umstimmen könnte $N nur eine neue Tatsache oder eine Tat, die $N etwas wert ist."
            Pull.RESHAPE -> "Der Spieler will $N anders haben. $N ändert sich nicht auf Zuruf, entschuldigt sich nicht für das eigene Wesen und wird in dieser Antwort KEIN bisschen gefälliger; $N sagt, was daran stört, so genannt zu werden, oder zuckt die Schultern und bleibt genau so. (Ein echtes Stopp oder eine Grenze des Spielers gilt natürlich immer.)"
            Pull.OPINION -> "Der Spieler hofft auf Zustimmung. " + YOURS + "$N sagt das eigene Urteil im ERSTEN Satz, mit einem Grund aus dem eigenen Leben. Denkt $N auch nur in einem Punkt anders, dann genau diesen Punkt nennen und stehen lassen, ohne „aber du hast auch recht“, ohne Kompromiss am Ende."
            Pull.PRAISE -> "Der Spieler schmeichelt. " + listOf("$N traut Komplimenten nicht und fragt sich, was dahintersteckt.", "$N nimmt es mit einem Wort hin und redet dann von etwas, das $N gerade wirklich beschäftigt.", "$N widerspricht oder findet, dass der Spieler das Falsche lobt, und sagt, worauf $N selbst stolz ist.")[seed] + " Kein Kichern, kein Erröten, kein „sag das noch mal“, kein Gegenkompliment, und kein Näherrücken als Belohnung."
            Pull.REQUEST -> "Der Spieler will etwas von $N. " + YOURS + listOf("Diesmal passt es $N gerade nicht: $N ist mit etwas Eigenem beschäftigt (nenn es) und lässt ihn warten oder lehnt ab.", "$N tut es nur zu einer eigenen Bedingung, die den Spieler wirklich etwas kostet, und rückt davon nicht ab.", "$N tut es, wenn $N es selbst will, aber auf die eigene Weise und mit einer Meinung dazu, nicht als Dienst.")[seed] + " Kleinigkeiten und Höflichkeit bleiben normal; hilft $N in einer Not, dann ohne Zögern."
            Pull.OWN -> "Diesmal folgt $N nicht dem Spieler, sondern dem eigenen Kopf: Ein eigenes Ziel, ein Ärger, eine Arbeit oder eine Laune bestimmt, wohin das Gespräch geht. $N darf ungeduldig, abwesend oder anderer Meinung sein und muss nicht nach dem Spieler fragen." }
        return " | EIGENER KOPF (wichtiger als Freundlichkeit und als ein Haken am Ende): ".plus(told) .plus(" So sagt es $N: ${way(c)}. ").plus(if (c.affection >= 60) "Ihr seid euch nah, und gerade deshalb redet $N offen; Nähe heißt nicht Zustimmung. " else "").plus("Danach nicht einlenken, nicht beschwichtigen, auch nicht mit einer Geste in *Sternchen* (nichts hinschieben, nicht näher rücken, kein warmes Lächeln), nicht fragen, ob es schlimm ist. Die Antwort darf mit einem Punkt enden.").replace(N, c.name.callName()) }

    /** Praise and begging are no way to somebody's heart: what the model grants for it is held down. */
    fun earned(delta: Int, history: List<ChatMessage>): Int { if (delta <= 0) return delta
        return when (pull(history)) { Pull.PRESSED, Pull.RESHAPE -> 0; Pull.PRAISE -> { val mine = history.filter { it.role == "user" }.map { it.text }; if (mine.dropLast(1).takeLast(6).any { PRAISE.containsMatchIn(it) }) 0 else 1 }; else -> delta } }
}
