package app.velthar.game

import app.velthar.data.Lang
import app.velthar.data.tr

/** What can be stolen (game/Coups.kt): always from somebody who has it coming. Five stages each, the fourth is the loot, the last the way out. */
object CoupTargets {
    /** [x], [y], [w], [h]: where the room lies on the plan, in hundredths. */
    class Stage(private val de: Pair<String, String>, private val en: Pair<String, String>, val role: Coups.Role, val x: Int, val y: Int, val w: Int, val h: Int) {
        val place get() = if (Lang.en) en.first else de.first; val snag get() = if (Lang.en) en.second else de.second }
    class Target(val id: String, val world: String, val emoji: String, val hard: Int, private val de: List<String>, private val en: List<String>, val stages: List<Stage>) {
        private val t get() = if (Lang.en) en else de
        val title get() = t[0]; val loot get() = t[1]; val hook get() = t[2] }
    private fun s(place: Pair<String, String>, snag: Pair<String, String>, role: Coups.Role, x: Int, y: Int, w: Int, h: Int) = Stage(place.first to snag.first, place.second to snag.second, role, x, y, w, h)
    private val LOCK = Coups.Role.LOCK; private val CHARM = Coups.Role.CHARM; private val WATCH = Coups.Role.WATCH; private val BRAINS = Coups.Role.BRAINS

    val ALL: List<Target> = listOf(
        Target("zoll", "velthar", "🗝️", 1,
            listOf("Das Zollhaus am Kai", "das Schuldbuch des Zöllners", "Zöllner Grabow schreibt jedem Fischer Schulden auf, die es nie gab. Alle stehen in einem einzigen Buch, und das liegt unter seinem Kopfkissen. Ohne Buch keine Schulden. Heute Nacht feiert er Geburtstag, mit Blaskapelle."),
            listOf("The Customs House on the Quay", "the customs officer's ledger", "Customs officer Grabow writes down debts for every fisherman that never existed. They all stand in one single book, and it lies under his pillow. No book, no debts. Tonight he is celebrating his birthday, with a brass band."),
            listOf(s("Hafen hinter dem Zollhaus" to "Harbour behind the customs house", "Zwei Zöllner teilen sich eine Laterne und einen Hund, der niemanden mag" to "Two customs men share a lantern and a dog that likes nobody", WATCH, 3, 60, 30, 36),
                s("Festsaal im Erdgeschoss" to "Banquet hall on the ground floor", "Vierzig Gäste, eine Blaskapelle, und jeder will wissen, wer ihr seid" to "Forty guests, a brass band, and everybody wants to know who you are", CHARM, 36, 48, 42, 48),
                s("Schreibstube des Zöllners" to "The customs officer's office", "Die Treppe nach oben liegt hinter einer Tür mit drei Schlössern, zwei davon sind falsch" to "The stairs up are behind a door with three locks, two of them fakes", LOCK, 58, 6, 39, 38),
                s("Schlafkammer unterm Dach" to "Bedchamber under the eaves", "Grabow ist früh zu Bett gegangen und schläft mit dem Kopf auf dem Buch" to "Grabow has gone to bed early and sleeps with his head on the book", LOCK, 28, 6, 27, 38),
                s("Dächer über dem Hafen" to "Roofs above the harbour", "Die Kapelle hört auf zu spielen, und unten zählt jemand die Gäste" to "The band stops playing, and downstairs somebody is counting the guests", BRAINS, 3, 6, 22, 50))),
        Target("glocke", "velthar", "🔔", 2,
            listOf("Die Glocke, die lügt", "der silberne Klöppel", "Abt Severin lässt jede Nacht die Glocke Unheil läuten und verkauft am Morgen den Segen dagegen. Ihr Klöppel ist aus altem Silber und gehört dem Dorf, dem er ihn abgeschwatzt hat. Ohne Klöppel kein Unheil. Der nächste Schlag ist um Mitternacht."),
            listOf("The Bell That Lies", "the silver clapper", "Every night Abbot Severin has the bell ring out disaster, and in the morning he sells the blessing against it. Its clapper is old silver and belongs to the village he talked out of it. No clapper, no disaster. The next stroke is at midnight."),
            listOf(s("Klostergarten" to "Monastery garden", "Die Mönche schweigen, aber sie haben Gänse" to "The monks keep silent, but they keep geese", WATCH, 3, 56, 36, 40),
                s("Tempel mit den hundert Kerzen" to "Temple of the hundred candles", "Ein Bruder zählt die ganze Nacht Kerzen und fängt bei jedem Luftzug von vorn an" to "A brother counts candles all night and starts again at every draught", CHARM, 42, 40, 32, 56),
                s("Bibliothek der verbotenen Lieder" to "Library of forbidden songs", "Die Treppe zum Turm ist hinter einem Regal, und das Regal stellt eine Frage" to "The stairs to the tower are behind a shelf, and the shelf asks a question", BRAINS, 77, 40, 20, 56),
                s("Glockenturm" to "Bell tower", "Der Klöppel wiegt so viel wie ein Kalb und hängt an einem Schloss aus Eis" to "The clapper weighs as much as a calf and hangs from a lock of ice", LOCK, 66, 4, 31, 32),
                s("Friedhof hinter dem Kloster" to "Graveyard behind the monastery", "Es wird Mitternacht, es bleibt still, und genau das weckt alle auf" to "Midnight comes, it stays quiet, and that is exactly what wakes everybody up", WATCH, 3, 4, 58, 32))),
        Target("maske", "carmesin", "🎭", 3,
            listOf("Das Gesicht der Gräfin", "die Maske der Gräfin Noctera", "In Carmesin trägt jeder eine Maske, und Gräfin Noctera sammelt die Gesichter darunter. In ihrer Galerie hängt auch das eines Menschen, der euch um Hilfe bat. Einmal im Jahr öffnet sie ihr Haus für einen Ball. Wer ohne Einladung kommt, bleibt an der Wand."),
            listOf("The Countess's Face", "the mask of Countess Noctera", "In Carmesin everybody wears a mask, and Countess Noctera collects the faces beneath. In her gallery hangs that of somebody who asked you for help. Once a year she opens her house for a ball. Whoever comes without an invitation stays on the wall."),
            listOf(s("Stadttor des Palais" to "Gate of the palace", "Der Türsteher erkennt jeden am Gang und lässt sich nichts vormachen" to "The doorman knows everybody by their walk and is not easily fooled", CHARM, 34, 70, 32, 27),
                s("Ballsaal" to "Ballroom hall", "Wer stehen bleibt, fällt auf. Wer tanzt, tanzt mit der Gräfin" to "Whoever stands still is noticed. Whoever dances, dances with the countess", CHARM, 20, 34, 60, 33),
                s("Theater im Keller" to "Theatre below stairs", "Die Bühne ist eine Falle, und das Publikum besteht aus Puppen, die zählen können" to "The stage is a trap, and the audience are dolls that can count", BRAINS, 3, 4, 28, 27),
                s("Galerie der Gesichter, ein langer Saal" to "Gallery of faces, a long hall", "Hundert Gesichter sehen zu. Nur eines davon ist das richtige, und alle behaupten es" to "A hundred faces are watching. Only one is the right one, and all of them claim to be", LOCK, 34, 4, 36, 27),
                s("Kanal hinter dem Palais" to "Canal behind the palace", "Die Gräfin tanzt nicht mehr. Sie sitzt schon im Boot" to "The countess has stopped dancing. She is already sitting in the boat", WATCH, 73, 4, 24, 27))),
        Target("serum", "neonia", "🧬", 3,
            listOf("Stockwerk Neunundneunzig", "der Schlaf der Stadt", "Der Konzern Lumen hat den Schlaf patentiert. Seitdem zahlt Neonia für jede Stunde, und wer nicht zahlen kann, bleibt wach. Der Urcode liegt in einem Tresor, den man nur müde öffnen kann. Um vier Uhr früh sind die Kameras kurz dumm."),
            listOf("Floor Ninety-Nine", "the city's sleep", "The Lumen corporation has patented sleep. Since then Neonia pays for every hour, and whoever can't pay stays awake. The source code lies in a safe that only opens for the tired. At four in the morning the cameras are stupid for a moment."),
            listOf(s("Hinterhof im Neonlicht" to "Backstreet in neon light", "Eine Drohne dreht ihre Runden und grüßt jeden mit vollem Namen" to "A drone does its rounds and greets everybody by their full name", WATCH, 3, 66, 34, 31),
                s("Büro der Nachtschicht" to "Office of the night shift", "Der Pförtner ist seit drei Tagen wach und sehr, sehr gesprächig" to "The porter has been awake for three days and is very, very talkative", CHARM, 40, 66, 57, 31),
                s("Labor für Träume" to "Dream lab", "Die Tür fragt nach etwas, das nur jemand weiß, der hier geschlafen hat" to "The door asks for something only somebody who has slept here would know", BRAINS, 62, 34, 35, 29),
                s("Bunker im 99. Stock" to "Bunker on the 99th floor", "Der Tresor misst euren Puls. Wer aufgeregt ist, sperrt ihn zu" to "The safe takes your pulse. Whoever is excited locks it", LOCK, 24, 34, 35, 29),
                s("Dach über der Hochbahn" to "Roof above the skytrain", "Die ganze Stadt gähnt, und die Drohnen gähnen nicht mit" to "The whole city is yawning, and the drones are not", WATCH, 3, 4, 94, 27))),
        Target("kaese", "winzig", "🧀", 1,
            listOf("Der Käse der Riesen", "ein Stück Käse, groß wie ein Haus", "Auf dem Küchentisch der Riesen steht der letzte Bergkäse, und unter der Fußleiste hungert eine ganze Straße. Der Kater heißt Herr Direktor und hat seit Jahren keinen Dienst versäumt. Die Riesen essen um sieben. Es ist halb."),
            listOf("The Giants' Cheese", "a piece of cheese as big as a house", "On the giants' kitchen table stands the last mountain cheese, and under the skirting board a whole street is going hungry. The cat is called Mister Director and hasn't missed a shift in years. The giants eat at seven. It is half past six."),
            listOf(s("Mauseloch unter der Fußleiste" to "Mouse hole under the skirting board", "Draußen liegt der Kater und tut, als ob er schläft" to "Outside lies the cat, pretending to be asleep", WATCH, 3, 70, 24, 27),
                s("Küche der Riesen, der Boden" to "The giants' kitchen, the floor", "Offenes Gelände, so weit wie ein Marktplatz, und Herr Direktor mag Unterhaltung" to "Open ground as wide as a market square, and Mister Director likes entertainment", CHARM, 30, 58, 67, 39),
                s("Küche, das Tischbein hinauf" to "Kitchen, up the table leg", "Glatt lackiert. Oben ragt eine Gabel über die Kante, wenn man sie nur erreicht" to "Smoothly varnished. At the top a fork sticks out over the edge, if only one could reach it", BRAINS, 66, 30, 31, 25),
                s("Küche, unter der Käseglocke" to "Kitchen, under the cheese dome", "Glas. Es klingt bei jeder Berührung, und zwar sehr schön" to "Glass. It rings at every touch, and beautifully at that", LOCK, 32, 4, 65, 23),
                s("Garten vor der Katzenklappe" to "Garden beyond the cat flap", "Die Riesen kommen fünf Minuten zu früh, und Käse rollt nicht geradeaus" to "The giants come five minutes early, and cheese doesn't roll straight", BRAINS, 3, 4, 26, 62))),
        Target("stern", "sternfahrt", "🌟", 2,
            listOf("Das Fenster des Kapitäns", "die echte Sternkarte", "Der Kapitän sagt, das Schiff sei auf Kurs. Die Zählerinnen sagen, seine Karte sei gemalt. Die echte liegt in seinem Tresor, und viertausend Leute haben ein Recht darauf. Tante, das Schiff, weiß natürlich Bescheid. Sie mag nur keine Eile."),
            listOf("The Captain's Window", "the real star chart", "The captain says the ship is on course. The counters say his chart is painted. The real one lies in his safe, and four thousand people have a right to it. Auntie, the ship, knows all about it, of course. She just doesn't like hurry."),
            listOf(s("Gewächshaus im Gartenring" to "Greenhouse in the garden ring", "Die Gärtner stimmen gerade ab, ob ihr hier sein dürft" to "The gardeners are just voting on whether you may be here", CHARM, 3, 62, 44, 35),
                s("Wartungsschacht" to "Maintenance duct, air duct", "Eng, dunkel, und Tante fragt höflich, wohin es geht" to "Narrow, dark, and Auntie politely asks where you are going", BRAINS, 50, 62, 47, 35),
                s("Luftschleuse vor der Brücke" to "Airlock before the bridge", "Zwei Wachen, eine geerbte Uniformjacke zu wenig" to "Two guards, one inherited uniform jacket too few", WATCH, 70, 30, 27, 29),
                s("Büro des Kapitäns" to "The captain's office", "Der Tresor ist älter als das Schiff und hat Heimweh" to "The safe is older than the ship and homesick", LOCK, 32, 30, 35, 29),
                s("Kommandobrücke" to "Command bridge of the starship", "Alle Lichter gehen an. Der Kapitän will wissen, was ihr jetzt vorhabt" to "All the lights come on. The captain wants to know what you mean to do now", CHARM, 3, 4, 94, 23))),
        Target("wahr", "wahrstadt", "🤐", 2,
            listOf("Einbruch ohne Ausrede", "das eine gelogene Wort", "In Wahrstadt kann niemand lügen. Der Bürgermeister schon: Er hat die letzte Lüge der Stadt in einem Glas und nimmt vor jeder Rede einen Schluck. Ihr wollt sie holen. Das Dumme ist nur: Fragt euch jemand, was ihr hier macht, werdet ihr es sagen."),
            listOf("A Break-In Without Excuses", "the one untrue word", "In Truthtown nobody can lie. The mayor can: he keeps the town's last lie in a jar and takes a sip before every speech. You want to get it. The only trouble is: if somebody asks what you are doing here, you will tell them."),
            listOf(s("Marktplatz vor dem Rathaus" to "Market square before the town hall", "Alle grüßen und fragen, wohin ihr geht" to "Everybody says hello and asks where you are going", CHARM, 20, 72, 60, 25),
                s("Rathaus, die große Treppe" to "Town hall, the great stairs", "Ein Wächter stellt nur eine einzige Frage, und es ist die falsche" to "A guard asks only one question, and it is the wrong one", BRAINS, 20, 40, 60, 29),
                s("Archiv der Geständnisse" to "Archive of confessions", "Jeder, der hier durchgeht, muss vorher etwas zugeben" to "Everybody who passes through here has to own up to something first", CHARM, 3, 4, 30, 33),
                s("Ratssaal, hinter dem Bild" to "Council chamber, behind the picture", "Das Schloss geht auf, wenn man ihm etwas Unwahres sagt" to "The lock opens if you tell it something untrue", LOCK, 36, 4, 32, 33),
                s("Gasse der offenen Fenster" to "Alley of open windows", "Einer von euch hat das Glas geöffnet und kann plötzlich lügen. Wer?" to "One of you has opened the jar and can suddenly lie. Who?", WATCH, 71, 4, 26, 33))),
        Target("oma", "halvern", "👵", 2,
            listOf("Omas Ring", "der Ring von Frau Petrowski", "Das Pfandhaus Goldmann & Söhne hat einer alten Dame den Ehering abgenommen, für zwölf Euro, und stellt ihn heute für neuntausend ins Fenster. Frau Petrowski hat euch Kuchen gebacken und sonst nichts gesagt. Der Kuchen war sehr gut."),
            listOf("Grandma's Ring", "Mrs Petrowski's ring", "The pawnshop Goldmann & Sons took an old lady's wedding ring from her for twelve euros, and today it stands in the window for nine thousand. Mrs Petrowski baked you a cake and said nothing else. The cake was very good."),
            listOf(s("Straße vor dem Pfandhaus" to "Street outside the pawnshop", "Ein Streifenwagen parkt davor, weil es dort die besten Brötchen gibt" to "A patrol car is parked outside, because that is where the best rolls are", WATCH, 3, 74, 94, 23),
                s("Laden mit den Vitrinen" to "Shop with the glass cases", "Goldmann junior ist einsam und erklärt sehr gern Uhren" to "Goldmann junior is lonely and loves explaining clocks", CHARM, 3, 38, 50, 33),
                s("Büro hinter dem Laden" to "Office behind the shop", "Der Alarm hängt an einem Fax von 1994, und das Fax ist misstrauisch" to "The alarm depends on a fax machine from 1994, and the fax is suspicious", BRAINS, 56, 38, 41, 33),
                s("Keller mit den Schließfächern" to "Cellar with the lockers", "Zweihundert Fächer, eine Nummer, und die hat der Senior im Kopf" to "Two hundred lockers, one number, and the old man keeps it in his head", LOCK, 48, 4, 49, 31),
                s("U-Bahnhof, letzter Zug" to "Subway station, last train", "Die Türen schließen. Goldmann senior steht auch auf dem Bahnsteig" to "The doors are closing. Goldmann senior is standing on the platform, too", BRAINS, 3, 4, 42, 31))))
    fun of(id: String) = ALL.firstOrNull { it.id == id }
}
