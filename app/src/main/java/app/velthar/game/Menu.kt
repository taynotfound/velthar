package app.velthar.game

import app.velthar.data.*

/** A menu for two grown-ups: three courses, chosen beforehand, and an evening that really goes from one to the next. Where it stands is read off the chat. */
object Menu {
    const val ID = "menu"
    /** [wish]: the taste it belongs to; what one of the two never wants isn't on the card. */
    class Course(val id: String, private val de: String, private val en: String, val told: String, val wish: String? = null) { val name get() = tr(de, en); internal fun isIt(t: String) = t.equals(de, true) || t.equals(en, true) }
    private val COURSES = listOf(
        listOf(Course("looks", "Nur Blicke, keine Hände", "Only looks, no hands", "Ihr sitzt euch gegenüber und berührt euch nicht. {N} sagt mit den Augen, was die Hände nicht dürfen, und wer die Regel zuerst bricht, gibt es zu"),
            Course("dance", "Ein langsamer Tanz", "A slow dance", "Ihr tanzt, viel zu langsam für jede Musik. {N} führt oder lässt sich führen, je nach Art, und mit jeder Drehung ist weniger Platz dazwischen"),
            Course("hands", "Eine Massage", "A massage", "{N} löst die Schultern des Spielers, ohne Eile, findet, was der Tag dort gelassen hat, und die Hände bleiben etwas länger, als es nötig wäre"),
            Course("feed", "Füttern mit den Fingern", "Feeding by hand", "Etwas Kleines, Süßes oder Scharfes, Bissen für Bissen aus der Hand. {N} hält manchen Bissen zurück, bis der Spieler darum bittet"),
            Course("secret", "Drei geflüsterte Geheimnisse", "Three whispered secrets", "{N} flüstert dem Spieler ein Geheimnis ins Ohr, das mit ihm zu tun hat, und will dafür eines zurück; jedes ist ein wenig mutiger als das davor", "Flüstern"),
            Course("bet", "Wer zuerst küsst, verliert", "First to kiss loses", "Ihr wettet, wer zuerst küsst. {N} spielt unfair, kommt so nah wie möglich und nennt es Zufall; der Einsatz wird vorher ausgemacht", "langsames Necken")),
        listOf(Course("slow", "Sehr, sehr langsam", "Very, very slowly", "Nichts wird übersprungen. {N} bleibt an jeder Stelle, bis es sich lohnt weiterzugehen, und jede Ungeduld kostet eine Verzögerung"),
            Course("youlead", "Du führst mich", "You lead me", "{N} führt: sagt an, was geschieht, wohin der Spieler sieht und wo seine Hände bleiben, und achtet dabei auf jedes Zeichen", "geführt werden"),
            Course("ilead", "Ich führe dich", "I lead you", "Der SPIELER führt. {N} überlässt ihm die Entscheidungen, nicht den Willen: wartet auf seine Ansage, reizt ihn mit einer Frage und sagt, was gut war", "selbst führen"),
            Course("blind", "Mit verbundenen Augen", "Blindfolded", "Ein Tuch ist dabei; der Spieler sagt, wessen Augen es verdeckt. Ab da wird nur gehört, gerochen und gefühlt; ein Griff, und das Tuch ist ab", "verbundene Augen"),
            Course("wild", "Ungeduldig, gleich hier", "Impatient, right here", "Bis zum Bett schafft es keiner. Kurze Sätze, ein Knopf, der sich wehrt, etwas fällt um; {N} lacht, hört aber nicht auf, und merkt trotzdem jedes Zögern"),
            Course("buttons", "Knopf für Knopf", "Button by button", "Ausgezogen wird langsam und der Reihe nach, und für jedes Stück gibt es etwas: eine Antwort, einen Kuss, einen Wunsch. {N} achtet streng auf die Regeln und bricht sie zuerst", "langsames Ausziehen"),
            Course("wait", "Noch nicht", "Not yet", "{N} lässt den Spieler warten: hört auf, wenn es am schönsten ist, fängt woanders wieder an und will ein Bitte hören. Wie lange, entscheidet jedes Zeichen des Spielers", "warten müssen"),
            Course("wrestle", "Ein unfairer Ringkampf", "An unfair wrestling match", "Ihr ringt, und beide schummeln. Wer unten liegt, bestimmt den nächsten Schritt, und das ändert sich öfter, als es müsste", "Kräftemessen")),
        listOf(Course("bath", "Ein warmes Bad", "A warm bath", "Warmes Wasser, müde Stimmen, nasses Haar. {N} wäscht dem Spieler den Rücken und erzählt etwas, das sonst keinen Platz gehabt hätte"),
            Course("kitchen", "Nachts die Küche plündern", "Raiding the kitchen at night", "Barfuß in die Küche, eine Decke für zwei, das Beste direkt aus dem Topf. {N} hat gewaltigen Hunger und wird dabei sehr ehrlich"),
            Course("blanket", "Unter der Decke bleiben", "Staying under the blanket", "Niemand steht mehr auf. Haut, Decke, halbe Sätze; {N} sagt, welcher Augenblick heute der beste war, und ist überrascht, welcher es ist", "Kuscheln danach"),
            Course("read", "Vorlesen, bis einer schläft", "Reading until one falls asleep", "{N} liest vor, jede Figur mit eigener Stimme, und wird langsamer, weil ein Kopf auf der Schulter schwerer wird"),
            Course("again", "Einen Nachschlag", "Seconds", "Eigentlich wart ihr satt. {N} sieht den Spieler an, sagt „ach was“, und es fängt noch einmal an, kürzer, müder, zärtlicher")))
    val HEADS get() = listOf(tr("Vorspeise", "Starter"), tr("Hauptgang", "Main course"), tr("Nachspeise", "Dessert"))
    /** What can be ordered as course [i]; there is always something left that needs nobody's special taste. */
    fun card(i: Int, never: Collection<String>) = COURSES[i].filter { it.wish == null || it.wish !in never }
    fun surprise(rnd: kotlin.random.Random, never: Collection<String>) = (0..2).map { card(it, never).random(rnd) }
    fun said(m: List<Course>) = tr("*Ich schiebe dir eine handgeschriebene Karte hin.* Heute gibt es ein Menü für zwei:", "*I slide a handwritten card over to you.* Tonight there's a menu for two:") + m.indices.joinToString("") { "\n${HEADS[it]}: ${m[it].name}" }

    private val LINES = listOf("Vorspeise|Starter", "Hauptgang|Main course", "Nachspeise|Dessert").map { Regex("(?:^|\\n)\\s*(?:$it):\\s*([^\\n]+)", RegexOption.IGNORE_CASE) }
    /** What the evening is made of: from the card, in the player's own words if they changed it, and chosen by the house where nothing stands. */
    internal fun ordered(text: String, seed: Long, never: Collection<String>): List<Pair<String, String>> { val house = surprise(kotlin.random.Random(seed), never)
        return LINES.mapIndexed { i, r -> val own = r.find(text)?.groupValues?.get(1)?.trim()?.take(120)?.takeIf { it.isNotEmpty() }; val c = if (own == null) house[i] else COURSES[i].firstOrNull { it.isIt(own) }
            if (c != null && (c.wish == null || c.wish !in never)) c.name to c.told else if (c != null) house[i].name to house[i].told else own!! to "So steht es auf der Karte, in den Worten des Spielers; {N} macht daraus etwas Eigenes" } }

    val NEXT get() = tr("*Ich lege die Gabel weg.* Der nächste Gang, bitte.", "*I put down my fork.* The next course, please.")
    private val ON = Regex("nächste[rn]? gang|next course", RegexOption.IGNORE_CASE)
    /** Which course it is now (3 = the evening is over) and the how manyeth answer in it, from 1. [pace] as in [Filters.pace]. */
    fun at(said: List<String>, pace: Int = 0): Pair<Int, Int> { val more = if (pace == 1) 1 else if (pace == 2) -1 else 0; val long = listOf(3 + more, 4 + more, 2); var c = 0; var n = 0
        said.forEachIndexed { i, t -> if (c < 3 && i > 0 && (ON.containsMatchIn(t) || n >= long[c])) { c++; n = 0 }; n++ }; return c to n }

    /** [said]: the player's lines since the card was laid down; [invited]: the companion had the idea. */
    fun note(name: String, said: List<String>, seed: Long, pace: Int, never: Collection<String>, turn: String, title: String, invited: Boolean): String { val menu = ordered(said.first(), seed, never); val (c, n) = at(said, pace)
        fun course(i: Int) = "${listOf("VORSPEISE", "HAUPTGANG", "NACHSPEISE")[i]}: „${menu[i].first}“. ${menu[i].second.replace("{N}", name)}. "
        val adult = " Beide sind erwachsen; nie jemand Jüngeres spielen. Niemand spielt eine andere Person. "
        if (c == 3) return if (n > 1) "" else " | NACH DEM MENÜ: Der Abend ist zu Ende, alle drei Gänge sind vorbei. Ein ruhiges letztes Bild: $name legt die Karte weg oder schreibt etwas darauf, für das nächste Mal. Kein vierter Gang, außer der Spieler will ihn."
        val open = if (said.size > 1) " | ROLLENSPIEL „$title“, läuft.$adult" else if (invited) " | ROLLENSPIEL-ZUSAGE: $name hat selbst zu einem Menü für zwei eingeladen, und der Spieler hat Ja gesagt.$adult$name legt die Karte hin und nennt in eigenen Worten alle drei Gänge: „${menu.joinToString("“, „") { it.first }}“. "
            else " | ROLLENSPIEL-EINLADUNG: Der Spieler schlägt $name ein Spiel für Erwachsene vor: „$title“, drei Gänge auf einer Karte.$adult$name entscheidet selbst, darf einen Gang tauschen oder etwas dazuschreiben; wenn ja, beginnt gleich der erste. "
        return open + (if (said.size == 5) "DIE WENDUNG: $turn. " else "") + "JETZT, " + course(c) + when { n == 1 && c > 0 -> "Dieser Gang beginnt gerade: Erzähl den Übergang in ein, zwei Sätzen, was eben war, klingt noch nach. "; c < 2 && n >= 3 -> "Dieser Gang ist auf seinem Höhepunkt; ein Blick auf die Karte darf verraten, was als Nächstes kommt („${menu[c + 1].first}“), aber es beginnt noch nicht. "; else -> "" } +
            (if (c < 2) "Greif keinem späteren Gang vor. " else "Es wird ruhiger; der Abend findet hier sein Ende. ") + "Ein Gang ist ein Vorschlag, kein Befehl: Jeder darf ihn verändern oder zurückgehen lassen. "
    }
}
