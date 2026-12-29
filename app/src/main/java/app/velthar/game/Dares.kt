package app.velthar.game

/**
 * Truth or dare for two grown-ups, played inside the chat. The cards are here so it doesn't always come out the same; they get warmer
 * the longer the game lasts, how far is up to the level that is on, and passing is always allowed.
 */
object Dares {
    const val ID = "dare"; const val LAST = 24
    /** Three heats, coldest first. [T]: what is asked, [D]: what is dared. */
    private val T = listOf(
        listOf("die erste Sekunde, in der ihr euch gesehen habt: Was hast du wirklich gedacht?", "Welche Angewohnheit des anderen fändest du zu gern peinlich, magst sie aber?", "Wann hast du zuletzt meinetwegen gelogen?", "Welches Kompliment hast du nie vergessen?", "Was erzählst du anderen über mich, wenn ich nicht dabei bin?", "Worin bist du heimlich eitel?", "Welche Lüge glaube ich dir bis heute?", "Womit könnte man dich bestechen, sofort und ohne Reue?"),
        listOf("Wann wolltest du mich zum ersten Mal küssen und hast es gelassen?", "Welche Stelle an dir wird viel zu selten berührt?", "Wovon hast du geträumt und es mir nicht erzählt?", "Woran merke ich, dass du mich willst, bevor du es sagst?", "Welches Kleidungsstück an mir hast du schon in Gedanken aufgeknöpft?", "Was an meiner Stimme macht etwas mit dir, und wann?", "Bei welcher harmlosen Berührung hast du so getan, als wäre nichts?", "Wovor hast du beim Küssen Angst, und ist es schon einmal passiert?"),
        listOf("Was sollte ich viel öfter tun, wenn wir allein sind?", "Welchen Wunsch hast du noch nie laut ausgesprochen?", "Führen oder geführt werden, heute, und warum?", "Welcher unserer Abende geht dir nicht aus dem Kopf, und welcher Augenblick darin?", "Was soll ich niemals fragen müssen, weil die Antwort immer Ja ist?", "Wann hast du zuletzt an mich gedacht und dabei nicht schlafen können?", "Was hast du dich bei mir getraut, das du dich sonst nie getraut hast?", "Woran soll ich merken, dass du mehr willst, und woran, dass es genug ist?"))
    private val D = listOf(
        listOf("den anderen nachmachen, bis einer lacht", "zehn Atemzüge lang ansehen, ohne ein Wort und ohne Grinsen", "ein Kompliment machen, das man nicht zurücknehmen kann", "etwas am Körper tauschen: Schal, Ring, Handschuh", "den anderen in drei Wörtern beschreiben, das dritte muss gewagt sein", "den nächsten Satz so sagen, als wäre er eine Liebeserklärung", "sich vom anderen die Haare richten lassen und stillhalten", "eine Minute auf dem Schoß des anderen sitzen und über das Wetter reden"),
        listOf("etwas ins Ohr flüstern, das niemand sonst hören darf", "den anderen mit geschlossenen Augen nur an den Händen erkennen, langsam", "einen Kuss dorthin geben, wo der andere ihn nicht erwartet", "so nah kommen wie möglich, ohne zu berühren, und es aushalten", "mit einem Finger ein Wort auf die Haut des anderen schreiben, bis er es errät", "den Puls des anderen suchen und laut sagen, wovon er schneller wird", "etwas aus der Hand des anderen essen", "den anderen genau so küssen, wie man damals gern den ersten Kuss gehabt hätte"),
        listOf("ein Kleidungsstück des anderen ablegen, ohne Eile", "mit den Lippen einen Weg gehen, den der andere mit einem Wort anhält", "eine Minute lang tun, was der andere sagt; Stopp gilt sofort", "zeigen statt sagen, was man sich gerade wünscht", "dem anderen die Augen zuhalten und beschreiben, was man als Nächstes vorhat, es dann aber noch nicht tun", "eine Stelle finden, die noch keinen Namen hat, und ihr einen geben", "aufhören, wenn es am schönsten ist, und den anderen bitten lassen", "die Hände des anderen führen, ohne ein Wort"))
    /** How warm the cards may be: it takes a while, and slow players take longer. */
    fun heat(turn: Int, pace: Int) = (turn / when (pace) { 1 -> 7; 2 -> 3; else -> 5 }).coerceIn(0, 2)

    private val CHOICE = Regex("^[^\\p{L}]*(?:(?:ich|dann|ok(?:ay)?|na gut|gut|i|well|fine|nehme|wähle|will|take|choose|i'll|pick)[ ,.:]+){0,4}(?:wahrheit|pflicht|truth|dare)\\b(?! oder| or)[^?]*$", RegexOption.IGNORE_CASE)
    fun chose(t: String) = t.replace(Regex("\\*[^*]*\\*"), " ").trim().let { it.length <= 60 && CHOICE.containsMatchIn(it) }
    /** Whose turn it is. The app counts, a model gets it wrong. [said]: what the player said since the game began, the invitation first. */
    fun step(name: String, said: List<String>): String = when {
        said.size > 1 && chose(said.last()) -> "JETZT: Der Spieler hat gewählt. Stell ihm eine einzige Frage oder Aufgabe, passend zu seiner Wahl, und warte."
        said.size > 2 && chose(said[said.size - 2]) -> "JETZT: Der Spieler hat geantwortet, seine Aufgabe erfüllt oder gepasst. Reagiere erst wirklich darauf. Danach ist $name an der Reihe und wählt für sich selbst: Die Antwort endet mit einem Satz wie „Jetzt ich. Ich nehme Wahrheit, frag.“ oder „Ich nehme Pflicht. Was soll ich tun?“. Den Spieler jetzt NICHT wählen lassen."
        else -> "JETZT: Der Spieler stellt $name eine Frage oder Aufgabe, oder ihr redet kurz neben dem Spiel. Beantworte sie ehrlich oder tu es wirklich. Danach ist er wieder dran und wählt Wahrheit oder Pflicht." }

    fun note(name: String, said: List<String>, seed: Long, pace: Int, never: Collection<String>): String { val turn = said.size; if (turn > LAST) return ""
        val rules = "Reihum: Wer dran ist, wählt Wahrheit oder Pflicht; der andere stellt genau EINE Frage oder Aufgabe. Passen darf jeder, immer, und verrät dafür etwas Kleines. Beide sind erwachsen." + (if (never.isEmpty()) "" else " NIEMALS als Frage oder Aufgabe: ${never.joinToString()}.")
        if (turn == 1) return " | WAHRHEIT ODER PFLICHT, EINLADUNG: Der Spieler schlägt $name das Spiel für zwei vor. $rules $name entscheidet selbst; wenn ja, mit einer eigenen Hausregel, und lässt dann den Spieler zuerst wählen. <ideas> diesmal genau: Wahrheit. | Pflicht. | Du zuerst."
        val h = heat(turn, pace); val i = Math.floorMod(seed / 1000 + turn * 3L, 8L).toInt()
        return " | WAHRHEIT ODER PFLICHT, läuft: $rules ${step(name, said)} Nie zwei Runden in einer Antwort, nie für den Spieler antworten. " +
            "Anregung, falls du eine brauchst (in deine Worte und auf euch beide umgedacht, oder eine bessere): Wahrheit: ${T[h][i]} Pflicht: ${D[h][(i + 3) % 8]}. " + (if (h == 0) "Noch ist es ein Spiel unter Lachen. " else if (h == 1) "Es wird wärmer; ihr merkt es beide. " else "Das Spiel ist fast nur noch ein Vorwand. ") +
            "<ideas> passen zum Spielstand (wählen, antworten, passen)." }
}
