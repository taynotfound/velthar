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
    private val LOW = rx("traurig|weine?|geweint|angst|allein|einsam|erschöpft|kann nicht mehr|gestorben|krank|verzweifelt|geht(?:'s| es) mir (?:nicht gut|schlecht|mies|dreckig)|mir geht(?:'s| es)(?: \\p{L}+){0,3} (?:nicht (?:so |besonders )?gut|schlecht|mies|dreckig|elend)|fühle? mich(?: \\p{L}+){0,2} (?:schlecht|mies|elend|leer|wertlos)|schlechten tag|sad|crying|afraid|lonely|exhausted|died|can't go on|feel (?:bad|awful)")
    private val NO = rx("nein|nö|nicht heute|lass das|vergiss es|kommt nicht in ?frage|das (?:mache|tue|sage|gebe|zeige) ich nicht|auf keinen fall|keine chance|lieber nicht|ich will nicht|no|not today|forget it|no way|i won't|i'd rather not|absolutely not")
    private val AGAIN = rx("bitte+|komm schon|ach komm|jetzt komm|doch|trotzdem|sei nicht so|hab dich nicht so|stell dich nicht so an|nur (?:ein|dieses eine) ?mal|mir zuliebe|warum denn nicht|wieso nicht|sag schon|mach schon|please|come on|don't be like that|just (?:this )?once|for me|why not")
    private val RESHAPE = rx("sei (?:doch |bitte |mal |ein bisschen |etwas |nicht so |lieber |einfach )*(?:nett|netter|lieb|lieber|freundlich|freundlicher|sanfter|anders|kalt|streng|gemein|kühl|zickig|stur|fies|locker|lockerer)|du (?:sollst|musst|solltest) (?:\\p{L}+ )?(?:netter|lieber|freundlicher|anders)(?: sein| werden)?|be (?:a bit |a little |more )?(?:nice|nicer|kind|kinder|sweeter|friendlier)|stop being so")
    private val OPINION = rx("findest du nicht|meinst du nicht|glaubst du nicht|(?:hab|habe) ich recht|recht habe ich|stimmt'?s|nicht wahr|ich (?:finde|glaube|meine|denke),? (?:dass|du|das|man|die|der|es|alle)|was (?:hältst|meinst|denkst) du|don't you (?:think|agree)|am i right|i (?:think|believe) (?:that|you|the|we|people|everyone)|what do you think") 
    private val OR = Regex(",? oder(?: nicht)?\\s*\\?|, right\\?|, isn't it\\?", RegexOption.IGNORE_CASE)
    private val PRAISE = rx("(?:du bist|du siehst|bist du|siehst du|ihr seid)(?: \\p{L}+){0,4} (?:schön|schöner?|hübsch|wunderschön|toll|großartig|wunderbar|süß|perfekt|klug|heiß|bezaubernd|umwerfend|gut aus|die beste|der beste|das beste)|(?:schöne|wunderschöne|tolle|hübsche) (?:augen|haare|stimme|hände)|ich (?:mag|liebe|bewundere|vergöttere) (?:dich|deine?n?)|you(?:'re| are| look)(?: \\p{L}+){0,4} (?:beautiful|pretty|great|amazing|wonderful|cute|perfect|smart|hot|stunning|the best)|beautiful eyes|i (?:love|adore|admire) (?:you|your)")
    private val REQUEST = Regex("(?:^|[.!?*]\\s*)(?:bitte |komm,? |na,? )?(?:gib|hilf|hol|bring|zeig|erzähl|verrat|sag|sing|tanz|koch|mach|geh|lass|leih|schenk|begleite|kannst du|könntest du|würdest du|machst du|gibst du|hilfst du|kommst du|gehst du|willst du|give|help|fetch|bring|show|tell|sing|dance|cook|go|let|lend|can you|could you|would you|will you)(?!\\p{L})", RegexOption.IGNORE_CASE)

    /** Somebody said no, and here comes the second try. */
    fun low(text: String) = LOW.containsMatchIn(text)
    fun pressed(history: List<ChatMessage>) = pull(history) == Pull.PRESSED
    fun pull(history: List<ChatMessage>, last: Int = 2): Pull? { val at = history.indexOfLast { it.role == "user" }; if (at < 0) return null; val said = history[at].text; val spoken = said.replace(Regex("\\*[^*]*\\*"), " ").trim(); if (LOW.containsMatchIn(said) || Amends.wounded(said) || Amends.aches(history.take(at + 1)) || Limits.asks(said) != null) return null
        val before = history.take(at).filter { it.role == "assistant" }.takeLast(last).joinToString(" ") { it.text }.replace(Regex("\\*[^*]*\\*"), " "); val turn = history.count { it.role == "assistant" }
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
            Pull.REQUEST -> "Der Spieler will etwas von $N. " + YOURS + listOf("Diesmal passt es $N gerade nicht: $N ist mit etwas Eigenem beschäftigt (nenn es) und lässt ihn warten oder lehnt ab.", "$N tut es nur zu einer eigenen Bedingung, die den Spieler wirklich etwas kostet, und rückt davon nicht ab.", "$N tut es, wenn $N es selbst will, aber auf die eigene Weise und mit einer Meinung dazu, nicht als Dienst; Sätze wie „wenn es dich glücklich macht“ oder „na gut“ fallen nicht.")[seed] + " Kleinigkeiten und Höflichkeit bleiben normal; hilft $N in einer Not, dann ohne Zögern."
            Pull.OWN -> "Diesmal folgt $N nicht dem Spieler, sondern dem eigenen Kopf: Ein eigenes Ziel, ein Ärger, eine Arbeit oder eine Laune bestimmt, wohin das Gespräch geht. $N darf ungeduldig, abwesend oder anderer Meinung sein und muss nicht nach dem Spieler fragen." }
        return " | EIGENER KOPF (wichtiger als Freundlichkeit und als ein Haken am Ende): ".plus(told) .plus(" So sagt es $N: ${way(c)}. ").plus(if (c.affection >= 60) "Ihr seid euch nah, und gerade deshalb redet $N offen; Nähe heißt nicht Zustimmung. " else "").plus("Danach nicht einlenken, nicht beschwichtigen, auch nicht mit einer Geste in *Sternchen* (nichts hinschieben, nicht näher rücken, kein warmes Lächeln), nicht fragen, ob es schlimm ist. Die Antwort darf mit einem Punkt enden.").replace(N, c.name.callName()) }

    private fun people(l: List<Character>) = l.filter { it.kindOf != Kind.PET && !it.dead && !it.isPlayer }
    /** Around the fire: one of them holds out, by name, so that not everybody nods. [history] ends with the player's words. */
    fun table(members: List<Character>, history: List<ChatMessage>): String { val all = people(members); if (all.isEmpty()) return ""; val round = history.dropLast(1).takeLastWhile { it.role == "assistant" }; val pull = pull(history, round.size.coerceAtLeast(1)) ?: return ""; val turn = history.count { it.role == "user" }; val said = history.last().text
        val called = all.filter { said.contains(it.name.callName(), true) }; val refused = round.lastOrNull { m -> NO.containsMatchIn(m.text) }?.speaker?.let { s -> all.firstOrNull { it.name == s } }
        val one = (if (pull == Pull.PRESSED) refused else null) ?: called.firstOrNull() ?: all[turn % all.size]; val other = all.firstOrNull { it.id != one.id && it !in called }; val n = one.name.callName(); val o = other?.name?.callName()
        val told = when (pull) {
            Pull.PRESSED -> "$n hat Nein gesagt und bleibt dabei: kein „na gut“, kein Ersatzangebot; Bitten ist kein neuer Grund." + (o?.let { " $it findet das vielleicht übertrieben und sagt es, ändert aber nichts daran." } ?: "")
            Pull.RESHAPE -> "$n ändert sich nicht auf Zuruf und wird kein bisschen gefälliger, eher im Gegenteil." + (o?.let { " $it hat dazu eine eigene Meinung." } ?: "")
            Pull.OPINION -> "Der Spieler hofft auf Zustimmung. $n sieht es ANDERS, sagt das im ersten Satz mit einem Grund aus dem eigenen Leben und nimmt es nicht zurück." + (o?.let { " $it widerspricht $n oder dem Spieler in einem anderen Punkt; am Ende bleibt es offen." } ?: "")
            Pull.PRAISE -> "$n lässt sich nicht schmeicheln: kein Kichern, kein Dank mit Gegenkompliment, lieber ein trockener Satz oder ein anderes Thema." + (o?.let { " $it zieht $n oder den Spieler damit auf." } ?: "")
            Pull.REQUEST -> "$n hat keine Lust oder gerade etwas Eigenes zu tun und sagt das; es wird nicht nachgegeben." + (o?.let { " Will $it stattdessen, dann auf die eigene Weise." } ?: "")
            Pull.OWN -> "$n redet diesmal von etwas Eigenem (Ärger, Arbeit, Plan) und richtet sich nicht nach dem Spieler." }
        return " | EIGENER KOPF (wichtiger als Freundlichkeit): $told $n sagt es ${way(one)}. Danach lenkt niemand ein und niemand beschwichtigt." }

    private val WRONG = rx("(?:be)?stehl\\p{L}*|bestiehl\\p{L}*|klau\\p{L}*|raub\\p{L}*|töt\\p{L}*|bring\\p{L}* (?:\\p{L}+ ){1,3}um|erschlag\\p{L}*|erstech\\p{L}*|erstich\\p{L}*|folter\\p{L}*|bedroh\\p{L}*|droh\\p{L}*|erpress\\p{L}*|bestech\\p{L}*|bestich\\p{L}*|belüg\\p{L}*|lüg\\p{L}*|verrat\\p{L}*|schlag\\p{L}* (?:\\p{L}+ ){0,3}(?:zu|nieder|bewusstlos)|zünd\\p{L}*|lass\\p{L}* (?:\\p{L}+ ){1,3}(?:zurück|liegen|sterben)|steal|rob|kill|murder|stab|torture|threaten|blackmail|bribe|lie to|betray|burn down|leave (?:\\p{L}+ ){1,3}(?:behind|to die)")
    /** In an adventure: whoever comes along is no tool. [action]: what the player does now; it still happens, only not with everybody's blessing. */
    fun tale(comps: List<Character>, action: String, page: Int): String { val all = people(comps); if (all.isEmpty() || action.startsWith("(")) return ""; fun v(c: Character, k: String) = c.traits[k] ?: 0
        val called = all.firstOrNull { action.contains(it.name.callName(), true) }; val spoken = action.replace(Regex("\\*[^*]*\\*"), " ")
        val order = called != null && (REQUEST.containsMatchIn(spoken) || Regex("(?:^|[„\"“,:]\\s*)" + Regex.escape(called.name.callName()) + "\\s*,", RegexOption.IGNORE_CASE).containsMatchIn(action) || Regex("(?<!\\p{L})(?:bitte|befehle|sage|schicke|ask|tell|order|send) (?:ich )?" + Regex.escape(called.name.callName()), RegexOption.IGNORE_CASE).containsMatchIn(action))
        val told = when { WRONG.containsMatchIn(action) -> { val c = called ?: all.maxBy { v(it, "liebevoll") + v(it, "fuersorge") - v(it, "aggression") }; val n = c.name.callName(); "Was der Spieler da vorhat, prüft $n an den eigenen Werten. Geht es dagegen, sagt $n es sofort und ohne Umweg, hilft NICHT mit und nimmt es danach nicht zurück; das hat Folgen (Schweigen, Abstand, ein Alleingang). Die Tat selbst entscheidet der Spieler: Er versucht sie trotzdem, und du erzählst, wie sie ausgeht; $n macht sie nicht ungeschehen. Passt es zu $n, ist $n womöglich zu begeistert davon. $n sagt es ${way(c)}." }
            order -> { val n = called!!.name.callName(); "$n ist kein Werkzeug und nimmt keine Befehle entgegen: $n tut das nur, wenn es zum eigenen Wesen und zur Lage passt, und dann auf eigene Weise (anders als gesagt, mit einer Bedingung oder einem besseren Plan). Sonst weigert sich $n offen, mit einem Grund, und bleibt dabei. In echter Not hilft $n sofort. $n sagt es ${way(called)}." }
            page > 0 && page % 5 == 4 -> { val c = all[page / 5 % all.size]; val n = c.name.callName(); "Auf dieser Seite tut $n etwas aus eigenem Antrieb, ohne zu fragen: ein eigenes Ziel, eine Sorge, ein Fehler. Es muss dem Spieler nicht passen, und $n rechtfertigt sich ${way(c)}." }
            else -> return "" }
        return " | EIGENER KOPF: $told" }

    /** Praise and begging are no way to somebody's heart: what the model grants for it is held down. */
    fun earned(delta: Int, history: List<ChatMessage>): Int { if (delta <= 0) return delta
        // A nice evening is one nice evening, not eight: what grew a lot just now grows slowly for a while.
        val lately = history.filter { it.role == "assistant" }.takeLast(5).sumOf { it.affection.coerceAtLeast(0) }; if (lately >= 5) return 0
        return (if (lately >= 3) 1 else 3).coerceAtMost(when (pull(history)) { Pull.PRESSED, Pull.RESHAPE -> 0; Pull.PRAISE -> { val mine = history.filter { it.role == "user" }.map { it.text }; if (mine.dropLast(1).takeLast(6).any { PRAISE.containsMatchIn(it) }) 0 else 1 }; else -> delta }) }
}
