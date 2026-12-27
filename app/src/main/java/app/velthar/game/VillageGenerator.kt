package app.velthar.game

import app.velthar.data.Lang
import app.velthar.data.label
import app.velthar.data.tr

import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pre-generates a village so the AI narrator works against a fixed world state:
 * every merchant has a family, background, limited stock, goals etc. This fixes the
 * "every merchant automatically has what I want" weakness from the design notes.
 */

enum class Morality(private val de: String, private val en: String) {
    SKRUPEL("Mit Skrupeln", "Principled"), NEUTRAL("Neutral", "Neutral"), SKRUPELLOS("Skrupellos", "Unscrupulous");
    val label: String get() = tr(de, en)
}

@Serializable
data class Relation(val targetId: String, val kind: String)

@Serializable
data class Npc(
    val id: String,
    val name: String,
    val gender: String,
    val sexuality: String,
    val age: Int,
    val role: String,
    val background: String,
    val goal: String,
    val needsHelp: Boolean,
    val secret: String? = null,
    val partnerId: String? = null,
    val childrenIds: List<String> = emptyList(),
    val pet: String? = null,
    val skills: List<String> = emptyList(),
    val inventory: List<String> = emptyList(),      // personal / equipment
    val forSale: List<String> = emptyList(),        // merchants only, limited
    val relations: List<Relation> = emptyList(),
)

@Serializable
data class VQuest(val title: String, val giverId: String?, val description: String, val secret: Boolean = false)

@Serializable
data class Rumor(val text: String, val isTrue: Boolean)

@Serializable
data class Village(
    val id: String,
    val name: String,
    val seed: Long,
    val morality: String,
    val population: Int,
    val counts: Map<String, Int>,
    val venues: List<String>,
    val npcs: List<Npc>,
    val quests: List<VQuest>,
    // Character of the place (older saves have none of these).
    val landmark: String = "",
    val custom: String = "",
    val specialty: String = "",
    val legend: String = "",
    val trouble: String = "",
    val leaderId: String? = null,
    val rumors: List<Rumor> = emptyList(),
)

object VillageGenerator {

    private val syllA = listOf("Thor", "Ei", "Hal", "Sig", "Ra", "Vel", "Ul", "Bryn", "As", "Fre", "Gun", "Hil", "Ing", "Kjell", "Lif", "Mor", "Run", "Sva", "Tyr", "Yr", "Ost", "Wal", "Ger", "Bal")
    private val syllB = listOf("vald", "dis", "mar", "rid", "gar", "hild", "bert", "wyn", "rik", "a", "e", "lind", "mund", "ulf", "trud", "helm", "frid", "run", "gard", "is")
    private val syllC = listOf("Ma", "Lo", "Ed", "Ni", "Ja", "Wen", "Os", "Ka", "Mer", "Pe", "Sel", "Ten", "Ari", "Bo", "Cle", "Da", "Fi", "Gre", "Ho", "Li")
    private val syllD = listOf("rin", "dor", "wina", "lo", "the", "mir", "ka", "lian", "sa", "vik", "nea", "bold", "ette", "win", "ra", "mo", "dred", "lina")
    private val surA = listOf("Moos", "Asch", "Frost", "Wurzel", "Glocken", "Salz", "Nebel", "Eisen", "Krähen", "Birken", "Torf", "Laternen",
        "Kupfer", "Distel", "Honig", "Rost", "Hasel", "Mühl", "Schwarz", "Linden", "Fass", "Zinn", "Rauch", "Wachs", "Bitter", "Kessel", "Brack", "Dachs")
    private val surB = listOf("hand", "bach", "heim", "schmied", "mann", "furt", "sang", "bruch", "hauer", "weber", "stein", "tal",
        "zahn", "rock", "brand", "kraut", "hut", "meier", "kopf", "biss", "wein", "bart", "fuß", "wirth", "dreher", "gießer")
    private val nicknames = listOf("der Krumme" to "the Crooked", "die Laute" to "the Loud", "Dreifinger" to "Threefinger", "das Schaf" to "the Sheep", "Zwiebel" to "Onion", "der Ehrliche (ist er nicht)" to "the Honest (he isn't)",
        "Ohneschuh" to "Noshoe", "die Witwe" to "the Widow", "Schnapsnase" to "Boozenose", "Rotbart" to "Redbeard", "die Stumme" to "the Mute", "Glückspilz" to "Lucky")

    // Village names: several patterns and big pools, so the list isn't five kinds of "Krähen…".
    private val placeA = listOf("Moos", "Krähen", "Flüster", "Asch", "Wurzel", "Nebel", "Glocken", "Dorn", "Bitter", "Kupfer", "Distel", "Honig", "Rauch",
        "Eulen", "Hasel", "Schlick", "Torf", "Wolfs", "Lichter", "Mühl", "Salz", "Raben", "Brombeer", "Kessel", "Schwanen", "Bären", "Zwielicht", "Mohn",
        "Schiefer", "Sumpf", "Fuchs", "Krummen", "Weiden", "Pech", "Silber", "Lauten", "Stillen", "Tausend", "Knochen", "Wispel")
    private val placeB = listOf("hain", "furt", "senke", "grund", "wacht", "heim", "bruch", "tal", "au", "brück", "wald", "eck", "loh", "moor", "rode",
        "stedt", "hausen", "bühl", "wang", "kuhl", "graben", "horn", "fels", "mühle", "weiler", "kreuz", "hag", "trog")
    private val placeLone = listOf("Unkenteich", "Siebenbrunn", "Galgenruh", "Gutwetter", "Schweigesund", "Altmütterchen", "Fünfkreuzen", "Morgenleer",
        "Katzbuckel", "Hinterm Hag", "Ohnebrück", "Hungerbühl", "Gänseklein", "Wehdorf", "Ruhmlos", "Kaltbett", "Pfennigsruh", "Drei Eichen")
    private val placePrefix = listOf("Alt-", "Neu-", "Unter-", "Ober-", "Klein-", "Hohen", "Bad ", "Groß-")
    private val rivers = listOf("an der Wispel" to "on the Wispel", "am Schwarzwasser" to "on the Blackwater", "im Nebel" to "in the Mist", "unterm Glockenberg" to "below Bell Hill", "am Krähenhang" to "on Crow Slope", "am Moor" to "by the Moor", "hinterm Wald" to "behind the Wood")

    private fun villageName(r: Random, avoid: Set<String>): String {
        repeat(50) {
            val core = placeA[r.nextInt(placeA.size)] + placeB[r.nextInt(placeB.size)]
            val n = when (r.nextInt(10)) {
                0, 1 -> placeLone[r.nextInt(placeLone.size)]
                2 -> placePrefix[r.nextInt(placePrefix.size)].let { p -> p + if (p.endsWith("-") || p.endsWith(" ")) core else core.lowercase() }
                3 -> "$core ${rivers[r.nextInt(rivers.size)].let { tr(it.first, it.second) }}"
                else -> core
            }
            val first = n.substringBefore(' ').take(5)
            // Not the same name, and not the same opening as an existing village ("Krähental" next to "Krähengrund").
            if (n !in avoid && avoid.none { it.take(5) == first }) return n
        }
        return placeA[r.nextInt(placeA.size)] + placeB[r.nextInt(placeB.size)] + " " + (2 + r.nextInt(8))
    }

    // Free-text pools come as German/English pairs; generate() picks the app language. Roles, genders etc. stay German keys (label() shows them).
    private fun List<Pair<String, String>>.t() = map { tr(it.first, it.second) }
    private val landmarks = listOf(
        "ein schiefer Glockenturm, dessen Glocke von selbst läutet, wenn jemand lügt (sagen die Alten)" to "a crooked bell tower whose bell rings by itself when someone lies (so the old folk say)",
        "eine uralte Wurzel, die quer durch den Marktplatz wächst – niemand traut sich, sie zu fällen" to "an ancient root growing right across the market square – nobody dares to cut it",
        "ein Brunnen, in den man Geheimnisse flüstert; manchmal antwortet er" to "a well you whisper secrets into; sometimes it answers",
        "die Ruine einer Sternwarte, in der nachts Licht brennt" to "a ruined observatory where a light burns at night",
        "ein gestrandetes Schiff mitten auf der Wiese, weit weg von jedem Wasser" to "a stranded ship in the middle of a meadow, far from any water",
        "eine Mühle, die sich auch bei Windstille dreht" to "a mill that turns even when there is no wind",
        "ein Galgen, an dem seit Jahren Blumenkränze hängen statt Verbrecher" to "a gallows that has held flower wreaths instead of criminals for years",
        "ein Steinkreis, den die Kinder 'die Zahnreihe' nennen" to "a stone circle the children call 'the teeth'",
        "eine Brücke, über die man nur rückwärts gehen darf" to "a bridge you may only cross walking backwards",
        "ein riesiger, versteinerter Laternenmarder auf dem Dorfplatz" to "a huge petrified lantern marten on the village square",
        "ein Gasthaus, das in einen hohlen Baum gebaut ist" to "an inn built into a hollow tree",
    )
    private val customs = listOf(
        "Am Neumond stellen alle Schuhe vor die Tür – wer morgens einen fremden Schuh findet, muss dem Besitzer einen Gefallen tun" to "At new moon everyone puts their shoes outside – whoever finds a stranger's shoe in the morning owes its owner a favour",
        "Fremde müssen beim ersten Bier ein Lied singen, sonst zahlen sie doppelt" to "Strangers must sing a song with their first beer, or they pay double",
        "Einmal im Jahr wird der dümmste Einwohner für einen Tag zum Bürgermeister gewählt" to "Once a year the silliest resident is elected mayor for a day",
        "Verlobte müssen gemeinsam eine Nacht im Flüsterwald verbringen" to "Engaged couples must spend a night together in the Whispering Wood",
        "Niemand spricht den Namen des Flusses aus; man sagt nur 'das Wasser'" to "Nobody says the river's name; people just call it 'the water'",
        "Beim Erntefest wird eine Strohpuppe verbrannt, die dem unbeliebtesten Nachbarn ähnelt" to "At the harvest festival they burn a straw doll that looks like the least liked neighbour",
        "Wer ein Haus betritt, klopft dreimal an den Türrahmen – für die, die vorher dort wohnten" to "Whoever enters a house knocks three times on the door frame – for those who lived there before",
        "Schulden werden mit Knöpfen bezahlt, und jeder weiß genau, welcher Knopf wie viel wert ist" to "Debts are paid in buttons, and everyone knows exactly what each button is worth",
        "Am Markttag darf jeder einmal lügen, ohne bestraft zu werden" to "On market day everyone may tell one lie without punishment",
    )
    private val specialties = listOf(
        "Krähenpastete (enthält keine Krähe, behauptet der Bäcker)" to "crow pie (contains no crow, the baker claims)", "Moosbier, grün und überraschend stark" to "moss beer, green and surprisingly strong",
        "geräucherter Aal mit Honig" to "smoked eel with honey", "Bitterkuchen, den man nur mit Schnaps runterbekommt" to "bitter cake you can only get down with schnapps",
        "Distelkäse, der nach Regen riecht" to "thistle cheese that smells of rain", "kandierte Käfer (Pim wäre begeistert)" to "candied beetles (Pim would love them)",
        "Kesselsuppe, die seit 40 Jahren nie ganz leer wurde" to "cauldron soup that hasn't been empty in 40 years", "Nebelschnaps – wer zu viel trinkt, sieht Verstorbene" to "mist schnapps – drink too much and you see the dead",
        "Laternenbrot mit leuchtender Kruste" to "lantern bread with a glowing crust",
    )
    private val legends = listOf(
        "Unter dem Dorf soll eine Glocke aus der Versunkenen Krone liegen. Wer sie läutet, ruft etwas, das besser schläft." to "A bell from the Sunken Crown is said to lie beneath the village. Whoever rings it calls something better left asleep.",
        "Ein Gründer des Dorfes hat angeblich einen Pakt mit einem Fuchsgeist geschlossen – der Pakt läuft dieses Jahr aus." to "One of the founders supposedly made a pact with a fox spirit – and the pact runs out this year.",
        "Im Moor wandert eine Laterne ohne Träger. Wer ihr folgt, findet entweder Gold oder nicht mehr heim." to "A lantern with no bearer wanders the moor. Whoever follows it finds either gold or never finds the way home.",
        "Die erste Bürgermeisterin wurde nie begraben. Ihr Sarg steht im Rathaus, und er ist schwerer geworden." to "The first mayor was never buried. Her coffin stands in the town hall, and it has grown heavier.",
        "Jedes siebte Kind im Dorf kann Rauch lesen. Die meisten verschweigen es." to "Every seventh child in the village can read smoke. Most keep it quiet.",
        "Ein Händler verkaufte hier einst einen Spiegel, der die Zukunft zeigte. Seitdem lacht im Dorf niemand mehr über Wetterberichte." to "A merchant once sold a mirror here that showed the future. Since then nobody in the village laughs at weather forecasts.",
    )
    private val troubles = listOf(
        "Seit drei Wochen verschwinden Hühner – und jetzt auch ein Knecht" to "Chickens have been vanishing for three weeks – and now a farmhand too",
        "Der Brunnen schmeckt nach Eisen und Angst" to "The well tastes of iron and fear",
        "Zwei Familien streiten um ein Feld, auf dem nachts etwas Leuchtendes wächst" to "Two families fight over a field where something glowing grows at night",
        "Der Steuereintreiber des Fürsten kommt in fünf Tagen und die Kasse ist leer" to "The prince's tax collector arrives in five days and the coffers are empty",
        "Die Wachen nehmen Bestechung – nur weiß niemand, von wem" to "The guards are taking bribes – only nobody knows from whom",
        "Ein Wanderprediger stachelt die Leute gegen 'die da im Wald' auf" to "A wandering preacher is stirring people up against 'those in the woods'",
        "Die Brücke ist morsch und der Zimmermann verschwunden" to "The bridge is rotten and the carpenter has disappeared",
        "Kinder malen alle dasselbe Gesicht, und keiner weiß, wessen" to "All the children draw the same face, and nobody knows whose",
    )
    private val rumorPool = listOf(
        "Der Wirt verdünnt das Bier mit Moorwasser" to "The innkeeper waters the beer down with bog water", "Im Keller der Mühle wird Geld gefälscht" to "Someone forges coins in the mill's cellar",
        "Die Kräuterfrau war früher Hofmagierin" to "The herb woman used to be a court mage", "Ein Hauptmann der Wache ist in Wahrheit desertiert" to "One of the guard captains is really a deserter",
        "Im Glockenturm wohnt jemand" to "Someone lives in the bell tower", "Der Bürgermeister hat zwei Familien in zwei Dörfern" to "The mayor has two families in two villages",
        "Der Hehler kauft auch Erinnerungen" to "The fence buys memories too", "Ein Schatz liegt unter dem dritten Pflasterstein vor der Kneipe" to "There's treasure under the third cobblestone outside the tavern",
        "Die Krähen des Dorfes tragen Botschaften für jemanden" to "The village crows carry messages for someone", "Im Friedhof fehlt ein Grab, das es nie gab" to "The graveyard is missing a grave that never existed",
        "Die Ziege des Schmieds kann zählen" to "The smith's goat can count", "Ein Verzauberer im Ort verkauft Flüche als Segen" to "An enchanter in town sells curses as blessings",
    )
    /** Enchantments an enchanter can put on an item (name, effect with a catch), German then English. */
    private val enchantments = listOf(
        ("Frostbiss" to "Treffer lassen Wunden gefrieren – die Klinge friert auch an der eigenen Hand fest, wenn sie nass ist") to ("Frostbite" to "hits freeze wounds – the blade also freezes to your own hand when wet"),
        ("Flüsterklinge" to "macht beim Ziehen kein Geräusch – dafür flüstert sie nachts") to ("Whisperblade" to "makes no sound when drawn – but whispers at night"),
        ("Glimmschutz" to "leuchtet schwach, wenn Gift in der Nähe ist – 5 Ladungen") to ("Glimmerward" to "glows faintly when poison is near – 5 charges"),
        ("Federlast" to "wiegt fast nichts – fliegt bei starkem Wind auch weg") to ("Featherweight" to "weighs almost nothing – also blows away in a strong wind"),
        ("Treue" to "kehrt zurück, wenn man es ruft – aber nur zum ersten Besitzer") to ("Loyalty" to "returns when called – but only to its first owner"),
        ("Wärmestein" to "hält eine Nacht lang warm – danach einen Tag eiskalt") to ("Warmstone" to "keeps you warm for a night – then ice cold for a day"),
        ("Wahrklang" to "summt, wenn in Hörweite gelogen wird – summt auch bei Höflichkeiten") to ("Truetone" to "hums when someone lies within earshot – also hums at polite small talk"),
        ("Schattensaum" to "verbirgt im Dunkeln – Hunde bellen es trotzdem an") to ("Shadowhem" to "hides you in the dark – dogs still bark at it"),
        ("Glücksfaden" to "einmal pro Woche geht etwas gut, das schiefgehen sollte – danach etwas Kleines schief") to ("Luckthread" to "once a week something goes right that should go wrong – then something small goes wrong"),
        ("Dornenwehr" to "sticht jeden, der es stehlen will – auch Freunde, die es nur halten") to ("Thornguard" to "stings anyone who tries to steal it – friends who just hold it too"),
    )

    private val goalsByRole = mapOf(
        "Händler" to listOf("will eine Handelsroute durch den Flüsterwald sichern" to "wants to secure a trade route through the Whispering Wood", "sucht einen verlorenen Lieferwagen" to "is looking for a lost supply wagon", "möchte einen Konkurrenten ruinieren" to "wants to ruin a competitor"),
        "Wache" to listOf("will zum Offizier befördert werden" to "wants to be promoted to officer", "jagt einen Taschendieb, der ihn blamiert hat" to "is hunting a pickpocket who made a fool of them", "möchte heimlich desertieren" to "secretly wants to desert"),
        "Offizier" to listOf("braucht Beweise gegen einen korrupten Adligen" to "needs proof against a corrupt noble", "will die Mauer vor dem Winter verstärken" to "wants to strengthen the wall before winter"),
        "Wirt" to listOf("braucht seltene Zutaten für ein Festmahl" to "needs rare ingredients for a feast", "will Schulden eines Stammgasts eintreiben" to "wants to collect a regular's debts"),
        "Leichte Dame" to listOf("spart für ein eigenes Haus" to "is saving for a house of her own", "sucht eine verschwundene Kollegin" to "is looking for a colleague who vanished", "kennt ein Geheimnis eines Adligen" to "knows a noble's secret"),
        "Obdachlos" to listOf("sucht ein Dach für den Winter" to "needs a roof for the winter", "hat etwas im Wald gesehen und niemand glaubt es" to "saw something in the woods and nobody believes it"),
        "Zauberhändler" to listOf("sucht eine verschollene Rune" to "is looking for a lost rune", "braucht Material eines geschützten Tieres" to "needs parts of a protected animal"),
        "Adlig" to listOf("will die Erbfolge zu seinen Gunsten drehen" to "wants to twist the line of succession in their favour", "sucht einen diskreten Boten" to "is looking for a discreet messenger"),
        "Taschendieb" to listOf("will aus der Bande aussteigen" to "wants out of the gang", "hat den falschen Mann bestohlen" to "robbed the wrong man"),
        "Hehler" to listOf("sucht einen Käufer für ein verfluchtes Stück" to "is looking for a buyer for a cursed piece"),
        "Schmuggler" to listOf("braucht eine sichere Route am Zoll vorbei" to "needs a safe route past customs"),
        "Einbrecher" to listOf("plant einen Coup im Haus des Verwalters" to "is planning a job in the steward's house"),
        "Wilderer" to listOf("jagt ein Tier, das unter Schutz steht" to "is hunting a protected animal"),
        "Dunkler Alchemist" to listOf("braucht frische Zutaten aus der Unterwurzel" to "needs fresh ingredients from the Underroot"),
        "Dunkler Magier" to listOf("will einen Pakt erneuern, bevor er fällig wird" to "wants to renew a pact before it comes due"),
        "Wegelagerer" to listOf("plant einen Überfall auf die nächste Lieferung" to "is planning to rob the next shipment"),
        "Schwarzkäufer" to listOf("kauft alles, fragt nichts" to "buys anything, asks nothing"),
        "Zunft" to listOf("will die Zunftrechte gegen Fremde verteidigen" to "wants to defend the guild's rights against outsiders", "sucht einen Lehrling" to "is looking for an apprentice"),
        "Gaukler" to listOf("braucht einen neuen Akt für die Saison" to "needs a new act for the season"),
        "Verzauberer" to listOf("sucht eine Klinge, die einen Frostbiss aushält" to "is looking for a blade that can hold a Frostbite", "braucht Mondsilber für eine große Bindung" to "needs moonsilver for a great binding", "will einen Fluch rückgängig machen, den er selbst verkauft hat" to "wants to undo a curse they sold themselves"),
        "Bewohner" to listOf("möchte heiraten" to "wants to get married", "will das Dorf verlassen" to "wants to leave the village", "sucht ein verlorenes Familienerbstück" to "is looking for a lost family heirloom", "hat Streit mit dem Nachbarn" to "is feuding with the neighbours"),
    )

    private val merchantStock = listOf(
        "Seil (15 m)" to "Rope (15 m)", "Laterne" to "Lantern", "Ölflasche" to "Flask of oil", "Wetterfester Umhang" to "Weatherproof cloak", "Leise Lederschuhe" to "Quiet leather shoes", "Beil" to "Hatchet", "Kräuterbeutel" to "Herb pouch",
        "Wasserschlauch" to "Waterskin", "Trockenfleisch (3 Tage)" to "Dried meat (3 days)", "Verbandszeug" to "Bandages", "Kletterhaken" to "Climbing hooks", "Wolldecke" to "Wool blanket", "Feuerstein & Zunder" to "Flint & tinder",
        "Jagdmesser" to "Hunting knife", "Kurzbogen" to "Short bow", "12 Pfeile" to "12 arrows", "Gambeson" to "Gambeson", "Lederhelm" to "Leather helmet", "Holzschild" to "Wooden shield", "Karte der Umgebung" to "Map of the area", "Kreide & Wachstafel" to "Chalk & wax tablet",
        "Angelzeug" to "Fishing gear", "Kochtopf" to "Cooking pot", "Nadel & Garn" to "Needle & thread", "Pfeife & Tabak" to "Pipe & tobacco", "Seife" to "Soap", "Ersatzriemen" to "Spare straps",
    )
    private val magicStock = listOf(
        "Runenstein (Schutz, schwach)" to "Rune stone (protection, weak)", "Glimmpilz-Pulver" to "Glowcap powder", "Vergessenstee (riskant)" to "Forgetting tea (risky)", "Laternenmarder-Fell" to "Lantern marten fur", "Siegelwachs mit Bindung" to "Binding sealing wax",
        "Spiegel, der lügt" to "Mirror that lies", "Salz aus der Versunkenen Krone" to "Salt from the Sunken Crown", "Knochenwürfel (Orakel)" to "Bone dice (oracle)", "Moosknopf-Sporen" to "Mossbutton spores",
        "Amulett (✦ Wärmestein: hält eine Nacht lang warm – danach einen Tag eiskalt)" to "Amulet (✦ Warmstone: keeps you warm for a night – then ice cold for a day)",
        "Silberner Dolch (✦ Glimmschutz: leuchtet schwach bei Gift in der Nähe – 5 Ladungen)" to "Silver dagger (✦ Glimmerward: glows faintly when poison is near – 5 charges)",
        "Zerschlissener Umhang (✦ Schattensaum: verbirgt im Dunkeln – Hunde bellen ihn trotzdem an)" to "Tattered cloak (✦ Shadowhem: hides you in the dark – dogs still bark at it)",
    )
    private val pets = listOf("Moosknopf" to "mossbutton", "Laternenmarder" to "lantern marten", "dreibeinige Katze" to "three-legged cat", "alter Hofhund" to "old farm dog", "Krähe" to "crow", "Ziege" to "goat", "Schneeklößchen" to "snow dumpling")
    private val bgs = listOf(
        "kam als Flüchtling aus der Versunkenen Krone" to "came as a refugee from the Sunken Crown", "ist im Dorf geboren und nie weg gewesen" to "was born in the village and never left", "war früher Söldner" to "used to be a mercenary",
        "hat eine Schuld bei der Gilde" to "owes the guild a debt", "stammt aus einer verarmten Adelslinie" to "comes from an impoverished noble line", "wurde als Kind im Flüsterwald gefunden" to "was found as a child in the Whispering Wood",
        "hat einen Bruder in der Aschemark verloren" to "lost a brother in the Ashmark", "verdient nebenbei als Spitzel" to "earns a bit on the side as an informer", "trauert um einen Partner" to "is grieving a partner",
    )
    private val relKinds = listOf("Freund", "Rivale", "Kollege", "Schuldner", "Gläubiger", "Geschwister", "Schwarm", "Ex", "Nachbar", "Vertrauter")

    /** Which of the known landmarks [text] describes, in either language; -1 for one this version doesn't know. */
    fun landmarkIndex(text: String) = landmarks.indexOfFirst { it.first == text || it.second == text }

    /**
     * Romance is for adults: a crush or an ex never involves a child, and a secret crush on one is gone together with its quest.
     * Runs on new villages and on saved ones, which could still contain it.
     */
    fun adultsOnly(v: Village): Village {
        val kids = v.npcs.filter { it.age < 18 }.map { it.id }.toSet()
        val romance = setOf("Schwarm", "Ex")
        fun wrong(n: Npc, r: Relation) = r.kind in romance && (n.id in kids || r.targetId in kids)
        if (v.npcs.none { n -> n.relations.any { wrong(n, it) } }) return v
        // The secret is always about the first crush on the list.
        val cleared = v.npcs.filter { n -> n.secret != null && n.relations.firstOrNull { it.kind == "Schwarm" }?.let { wrong(n, it) } == true }.map { it.id }.toSet()
        return v.copy(npcs = v.npcs.map { n -> n.copy(secret = n.secret.takeIf { n.id !in cleared }, relations = n.relations.map { if (wrong(n, it)) it.copy(kind = "Nachbar") else it }) },
            quests = v.quests.filterNot { it.secret && it.giverId in cleared })
    }

    fun generate(seed: Long, morality: Morality, populationOverride: Int? = null, avoidNames: Set<String> = emptySet()): Village {
        val r = Random(seed)
        val merchantStock = merchantStock.t(); val magicStock = magicStock.t(); val bgs = bgs.t(); val pets = pets.t()
        val landmarks = landmarks.t(); val customs = customs.t(); val specialties = specialties.t(); val legends = legends.t()
        val troubles = troubles.t(); val rumorPool = rumorPool.t()
        val pop = populationOverride ?: r.nextInt(80, 361)

        fun per(n: Double) = max(0, (pop / n).toInt())
        val merchants = max(1, per(7.0))
        val guards = max(1, per(3.5))
        val homeless = (pop / 50.0 * 4).toInt()
        val taverns = max(1, per(23.0))
        val magic = merchants / 2
        val enchanters = max(1, magic / 3)
        val officers = max(1, guards / 5)
        val ladies = per(40.0)
        val guilds = per(80.0)
        val guildMembers = guilds * 7
        val entertainments = per(65.0)
        val nobles = max(1, per(60.0))
        val pickpockets = per(30.0) + nobles * 2
        val fences = pickpockets / 7
        val smugglers = fences * 4
        val burglars = fences / 2
        val poachers = smugglers / 2
        val criminals = pickpockets + fences + smugglers + burglars + poachers
        val darkAlch = criminals / 10
        val darkMages = darkAlch / 2
        val bandits = smugglers / 5
        val blackBuyers = smugglers

        val counts = linkedMapOf(
            "Händler" to merchants, "Wache" to guards, "Offizier" to officers, "Obdachlos" to homeless,
            "Wirt" to taverns, "Zauberhändler" to magic, "Verzauberer" to enchanters, "Leichte Dame" to ladies, "Zunft" to guildMembers,
            "Adlig" to nobles, "Taschendieb" to pickpockets, "Hehler" to fences, "Schmuggler" to smugglers,
            "Einbrecher" to burglars, "Wilderer" to poachers, "Dunkler Alchemist" to darkAlch,
            "Dunkler Magier" to darkMages, "Wegelagerer" to bandits * 4, "Schwarzkäufer" to blackBuyers,
        )

        val venues = mutableListOf<String>()
        repeat(taverns) { venues += "Kneipe" }
        repeat(guilds) { venues += "Gilde" }
        val entPool = when (morality) {
            Morality.SKRUPELLOS -> listOf("Kolosseum", "Öffentliche Folterkammer", "Wanderzirkus der Totenbeschwörer", "Casino", "Burlesque-Zelt")
            Morality.SKRUPEL -> listOf("Theater", "Zirkus", "Öffentliche Heilige Messe", "Öffentliche Kurse", "Burlesque-Show")
            Morality.NEUTRAL -> listOf("Theater", "Zirkus", "Casino", "Burlesque-Show", "Kolosseum")
        }
        var crew = 0
        repeat(entertainments) {
            venues += entPool[r.nextInt(entPool.size)]
            crew += r.nextInt(4, 9)
        }
        counts["Gaukler"] = crew

        val quests = mutableListOf<VQuest>()
        if (morality == Morality.SKRUPELLOS && r.nextBoolean()) {
            val market = r.nextInt(10, 31)
            venues += "Sklavenmarkt"
            counts["Unfreie"] = (market * 0.8).roundToInt()
            counts["Private Wache"] = (market * 0.3).roundToInt()
            counts["Händler"] = counts.getValue("Händler") + (market * 0.1).roundToInt()
            quests += VQuest(tr("Ketten aus Rost", "Chains of Rust"), null, tr("Die Unfreien des Marktes flüstern von einem Aufstand. Jemand muss den ersten Funken liefern – oder ihn verraten.", "The market's unfree whisper of an uprising. Someone has to strike the first spark – or betray it."))
        }
        if (morality == Morality.SKRUPEL) {
            quests += VQuest(tr("Der Spendenkarren", "The Alms Cart"), null, tr("Die Spenden der Messe sollen ins Nachbardorf. Eskortieren – oder abfangen, je nach Gewissen.", "The mass's donations are bound for the next village. Escort them – or intercept them, as your conscience allows."))
        }

        val assigned = counts.values.sum()
        counts["Bewohner"] = max(0, pop - assigned)

        // --- NPCs
        val npcs = mutableListOf<Npc>()
        var idx = 0
        val usedNames = mutableSetOf<String>()
        fun name(): String {
            while (true) {
                val first = if (r.nextBoolean()) syllA[r.nextInt(syllA.size)] + syllB[r.nextInt(syllB.size)]
                    else syllC[r.nextInt(syllC.size)] + syllD[r.nextInt(syllD.size)]
                var n = first + " " + surA[r.nextInt(surA.size)] + surB[r.nextInt(surB.size)]
                if (r.nextInt(12) == 0) n += " „" + nicknames[r.nextInt(nicknames.size)].let { tr(it.first, it.second) } + "“"
                if (usedNames.add(n)) return n
            }
        }
        for ((role, n) in counts) {
            repeat(n) {
                val gender = listOf("weiblich", "männlich", "divers")[weighted(r, 48, 48, 4)]
                val sexuality = listOf("hetero", "homosexuell", "bisexuell", "asexuell")[weighted(r, 70, 12, 14, 4)]
                val goals = (goalsByRole[role] ?: goalsByRole.getValue("Bewohner")).t()
                val stock = when (role) {
                    "Händler" -> merchantStock.shuffled(r).take(r.nextInt(4, 9))
                    "Zauberhändler" -> magicStock.shuffled(r).take(r.nextInt(2, 5))
                    // Enchanters sell a service: an enchantment put on an item you bring.
                    "Verzauberer" -> enchantments.shuffled(r).take(r.nextInt(2, 4)).map { (de, en) -> val (n, e) = if (Lang.en) en else de
                        tr("Verzauberung ✦ $n: $e (${r.nextInt(3, 13) * 10} Gold oder ein Gefallen)", "Enchantment ✦ $n: $e (${r.nextInt(3, 13) * 10} gold or a favour)") }
                    "Hehler", "Schwarzkäufer" -> (merchantStock + magicStock).shuffled(r).take(r.nextInt(1, 4)).map { tr("$it (gestohlen)", "$it (stolen)") }
                    else -> emptyList()
                }
                npcs += Npc(
                    id = "n${idx++}",
                    name = name(),
                    gender = gender,
                    sexuality = sexuality,
                    age = if (role == "Bewohner" && r.nextInt(5) == 0) r.nextInt(6, 17) else r.nextInt(18, 75),
                    role = role,
                    background = bgs[r.nextInt(bgs.size)],
                    goal = goals[r.nextInt(goals.size)],
                    needsHelp = r.nextInt(3) == 0,
                    pet = if (r.nextInt(4) == 0) pets[r.nextInt(pets.size)] else null,
                    skills = skillsFor(role, r),
                    forSale = stock,
                    inventory = listOf(tr("Kleidung nach Stand", "Clothes befitting their station")) + merchantStock.shuffled(r).take(r.nextInt(0, 3)),
                )
            }
        }

        // --- couples, kids, relations, crush secrets
        val adults = npcs.filter { it.age >= 18 }.shuffled(r).toMutableList()
        val byId = npcs.associateBy { it.id }.toMutableMap()
        val pairs = mutableListOf<Pair<String, String>>()
        while (adults.size >= 2 && pairs.size < pop / 4) {
            val a = adults.removeAt(0)
            val b = adults.firstOrNull { compatible(a, it) } ?: continue
            adults.remove(b)
            pairs += a.id to b.id
        }
        val kids = npcs.filter { it.age < 18 }.toMutableList()
        for ((a, b) in pairs) {
            val myKids = mutableListOf<String>()
            repeat(r.nextInt(0, 3)) { if (kids.isNotEmpty()) myKids += kids.removeAt(0).id }
            byId[a] = byId.getValue(a).copy(partnerId = b, childrenIds = myKids)
            byId[b] = byId.getValue(b).copy(partnerId = a, childrenIds = myKids)
        }
        val ids = byId.keys.toList()
        for (id in ids) {
            val others = ids.filter { it != id }.shuffled(r).take(r.nextInt(2, 21))
            val rels = others.map { Relation(it, relKinds[r.nextInt(relKinds.size)]) }
            var npc = byId.getValue(id).copy(relations = rels)
            val crush = rels.firstOrNull { it.kind == "Schwarm" }
            if (crush != null && npc.partnerId != null && npc.age >= 18 && r.nextInt(3) == 0) {
                val target = byId.getValue(crush.targetId)
                npc = npc.copy(secret = tr("lebt in fester Beziehung, hat aber heimlich einen Schwarm: ${target.name}", "is in a steady relationship but secretly has a crush on ${target.name}"))
                quests += VQuest(
                    tr("Geheime Gefühle", "Secret Feelings"), npc.id,
                    tr("${npc.name} spricht erst, wenn Vertrauen herrscht: ein Schwarm auf ${target.name}. Helfen sich zu offenbaren – oder es diskret zu arrangieren.",
                        "${npc.name} only talks once there's trust: a crush on ${target.name}. Help them confess – or arrange it discreetly."),
                    secret = true,
                )
            }
            byId[id] = npc
        }

        // --- quests from goals that need help
        byId.values.filter { it.needsHelp && it.age >= 18 }.shuffled(r).take(8).forEach {
            quests += VQuest(tr("Auftrag: ${it.role}", "Job: ${label(it.role)}"), it.id, "${it.name} ${it.goal}.")
        }

        // --- what makes this place itself
        val leader = byId.values.filter { it.age >= 30 && it.role in setOf("Adlig", "Bewohner", "Zunft", "Wirt", "Händler") }.shuffled(r).firstOrNull()
        val trouble = troubles[r.nextInt(troubles.size)]
        quests += VQuest(tr("Dorfsorge", "Village trouble"), leader?.id, tr("$trouble. ${leader?.name ?: "Der Dorfrat"} zahlt, wer das löst.", "$trouble. ${leader?.name ?: "The village council"} pays whoever solves it."))
        val rumors = rumorPool.shuffled(r).take(4).map { Rumor(it, r.nextInt(3) != 0) }

        return adultsOnly(Village(
            id = "v$seed",
            name = villageName(r, avoidNames),
            landmark = landmarks[r.nextInt(landmarks.size)],
            custom = customs[r.nextInt(customs.size)],
            specialty = specialties[r.nextInt(specialties.size)],
            legend = legends[r.nextInt(legends.size)],
            trouble = trouble,
            leaderId = leader?.id,
            rumors = rumors,
            seed = seed,
            morality = morality.name,
            population = pop,
            counts = counts.filterValues { it > 0 },
            venues = venues,
            npcs = ids.map { byId.getValue(it) },
            quests = quests,
        ))
    }

    private fun compatible(a: Npc, b: Npc): Boolean = when (a.sexuality) {
        "asexuell" -> false
        "hetero" -> b.gender != a.gender && b.sexuality in setOf("hetero", "bisexuell")
        "homosexuell" -> b.gender == a.gender && b.sexuality in setOf("homosexuell", "bisexuell")
        else -> b.sexuality != "asexuell"
    }

    private fun weighted(r: Random, vararg w: Int): Int {
        var x = r.nextInt(w.sum())
        w.forEachIndexed { i, v -> if (x < v) return i; x -= v }
        return w.lastIndex
    }

    private fun skillsFor(role: String, r: Random): List<String> {
        val base = when (role) {
            "Wache", "Offizier", "Private Wache", "Wegelagerer" -> listOf("Klingenkampf" to "Swordplay", "Wachsamkeit" to "Alertness", "Einschüchtern" to "Intimidation")
            "Händler", "Hehler", "Schwarzkäufer" -> listOf("Feilschen" to "Haggling", "Warenkunde" to "Appraisal", "Menschenkenntnis" to "Reading people")
            "Zauberhändler", "Verzauberer", "Dunkler Alchemist", "Dunkler Magier" -> listOf("Runenkunde" to "Rune lore", "Alchemie" to "Alchemy", "Verhandeln mit Geistern" to "Bargaining with spirits")
            "Taschendieb", "Einbrecher" -> listOf("Fingerfertigkeit" to "Sleight of hand", "Schleichen" to "Sneaking", "Klettern" to "Climbing")
            "Wilderer" -> listOf("Fährtenlesen" to "Tracking", "Fallenbau" to "Trapping", "Bogen" to "Bow")
            "Leichte Dame", "Gaukler" -> listOf("Verführung" to "Seduction", "Menschenkenntnis" to "Reading people", "Darbietung" to "Performance")
            else -> listOf("Handwerk" to "Craft", "Ortskenntnis" to "Local knowledge", "Tratsch" to "Gossip")
        }.t()
        return base.shuffled(r).take(2).map { "$it ${r.nextInt(1, 31)}" }
    }

    /** Compact text summary to inject into the narrator prompt. */
    fun summarize(v: Village, maxNpcs: Int = 30): String = buildString {
        appendLine("DORF ${v.name} (${Morality.valueOf(v.morality).label}), ${v.population} Einwohner.")
        if (v.landmark.isNotBlank()) appendLine("Wahrzeichen: ${v.landmark}. Brauch: ${v.custom}. Spezialität: ${v.specialty}.")
        if (v.legend.isNotBlank()) appendLine("Legende (ob wahr, entscheidet die Geschichte): ${v.legend}")
        if (v.trouble.isNotBlank()) appendLine("Aktuelle Sorge: ${v.trouble}" + (v.leaderId?.let { id -> v.npcs.firstOrNull { it.id == id }?.let { "; Dorfvorsteher: ${it.name}" } } ?: ""))
        if (v.rumors.isNotEmpty()) appendLine("Gerüchte (WAHR/FALSCH nur für dich, nie verraten): " + v.rumors.joinToString(" | ") { "${it.text} [${if (it.isTrue) "WAHR" else "FALSCH"}]" })
        appendLine("Orte: " + v.venues.groupingBy { it }.eachCount().entries.joinToString { "${it.value}× ${it.key}" })
        appendLine("Rollen: " + v.counts.entries.joinToString { "${it.key} ${it.value}" })
        appendLine("Bekannte Personen (NUR diese existieren als benannte Figuren; Händler haben NUR diese Ware):")
        val notable = v.npcs.filter { it.id == v.leaderId } + v.npcs.filter { it.forSale.isNotEmpty() || it.role in setOf("Offizier", "Wirt", "Adlig", "Dunkler Magier") }
            .take(maxNpcs / 2) + v.npcs.filter { it.secret != null || it.needsHelp }.take(maxNpcs / 2)
        notable.distinctBy { it.id }.forEach { n ->
            append("- ${n.name}, ${n.age}, ${n.gender}, ${n.role}; ${n.background}; Ziel: ${n.goal}")
            if (n.forSale.isNotEmpty()) append("; verkauft: ${n.forSale.joinToString()}")
            if (n.pet != null) append("; Haustier: ${n.pet}")
            if (n.secret != null) append("; GEHEIM (nur bei Vertrauen): ${n.secret}")
            appendLine()
        }
        appendLine("Offene Aufträge: " + v.quests.filter { !it.secret }.joinToString(" | ") { it.title + ": " + it.description })
    }
}
