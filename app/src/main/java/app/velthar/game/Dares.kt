package app.velthar.game

/**
 * Truth or dare for two grown-ups, played inside the chat. The cards are here so it doesn't always come out the same; they get warmer
 * the longer the game lasts, how far is up to the level that is on, and passing is always allowed.
 */
object Dares {
    const val ID = "dare"; const val LAST = 24
    /** Three heats, coldest first. [T]: what is asked, [D]: what is dared. */
    private val T = listOf(
        listOf("die erste Sekunde, in der ihr euch gesehen habt: Was hast du wirklich gedacht?", "Welche Angewohnheit des anderen fändest du zu gern peinlich, magst sie aber?", "Wann hast du zuletzt meinetwegen gelogen?", "Welches Kompliment hast du nie vergessen?"),
        listOf("Wann wolltest du mich zum ersten Mal küssen und hast es gelassen?", "Welche Stelle an dir wird viel zu selten berührt?", "Wovon hast du geträumt und es mir nicht erzählt?", "Woran merke ich, dass du mich willst, bevor du es sagst?"),
        listOf("Was sollte ich viel öfter tun, wenn wir allein sind?", "Welchen Wunsch hast du noch nie laut ausgesprochen?", "Führen oder geführt werden, heute, und warum?", "Welcher unserer Abende geht dir nicht aus dem Kopf, und welcher Augenblick darin?"))
    private val D = listOf(
        listOf("den anderen nachmachen, bis einer lacht", "zehn Atemzüge lang ansehen, ohne ein Wort und ohne Grinsen", "ein Kompliment machen, das man nicht zurücknehmen kann", "etwas am Körper tauschen: Schal, Ring, Handschuh"),
        listOf("etwas ins Ohr flüstern, das niemand sonst hören darf", "den anderen mit geschlossenen Augen nur an den Händen erkennen, langsam", "einen Kuss dorthin geben, wo der andere ihn nicht erwartet", "so nah kommen wie möglich, ohne zu berühren, und es aushalten"),
        listOf("ein Kleidungsstück des anderen ablegen, ohne Eile", "mit den Lippen einen Weg gehen, den der andere mit einem Wort anhält", "eine Minute lang tun, was der andere sagt; Stopp gilt sofort", "zeigen statt sagen, was man sich gerade wünscht"))
    /** How warm the cards may be: it takes a while, and slow players take longer. */
    fun heat(turn: Int, pace: Int) = (turn / when (pace) { 1 -> 7; 2 -> 3; else -> 5 }).coerceIn(0, 2)

    fun note(name: String, turn: Int, seed: Long, pace: Int, never: Collection<String>): String { if (turn > LAST) return ""
        val rules = "Reihum: Wer dran ist, wählt Wahrheit oder Pflicht; der andere stellt genau EINE Frage oder Aufgabe. Passen darf jeder, immer, und verrät dafür etwas Kleines. Beide sind erwachsen." + (if (never.isEmpty()) "" else " NIEMALS als Frage oder Aufgabe: ${never.joinToString()}.")
        if (turn == 1) return " | WAHRHEIT ODER PFLICHT, EINLADUNG: Der Spieler schlägt $name das Spiel für zwei vor. $rules $name entscheidet selbst; wenn ja, mit einer eigenen Hausregel, und lässt dann den Spieler zuerst wählen. <ideas> diesmal genau: Wahrheit. | Pflicht. | Du zuerst."
        val h = heat(turn, pace); val i = Math.floorMod(seed / 1000 + turn * 7L, 4L).toInt()
        return " | WAHRHEIT ODER PFLICHT, läuft: $rules Hat der Spieler gewählt, stellst du ihm Frage oder Aufgabe. Hat er geantwortet oder sie erfüllt, reagierst du erst wirklich darauf, dann bist DU dran und wählst SELBST („Ich nehme Wahrheit. Frag.“ oder „Pflicht. Was soll ich tun?“); frag nicht ihn, was du nehmen sollst. Hat er dir eine gestellt, antwortest du ehrlich oder tust es, dann wählt er. Nie zwei Runden in einer Antwort, nie für den Spieler antworten. " +
            "Anregung, falls du eine brauchst (in deine Worte und auf euch beide umgedacht, oder eine bessere): Wahrheit: ${T[h][i]} Pflicht: ${D[h][(i + 1) % 4]}. " + (if (h == 0) "Noch ist es ein Spiel unter Lachen. " else if (h == 1) "Es wird wärmer; ihr merkt es beide. " else "Das Spiel ist fast nur noch ein Vorwand. ") +
            "<ideas> passen zum Spielstand (wählen, antworten, passen)." }
}
