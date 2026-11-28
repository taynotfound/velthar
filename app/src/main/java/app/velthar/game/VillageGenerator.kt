package app.velthar.game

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
    private val nicknames = listOf("der Krumme", "die Laute", "Dreifinger", "das Schaf", "Zwiebel", "der Ehrliche (ist er nicht)", "Ohneschuh", "die Witwe", "Schnapsnase", "Rotbart", "die Stumme", "Glückspilz")

    // Village names: several patterns and big pools, so the list isn't five kinds of "Krähen…".
    private val placeA = listOf("Moos", "Krähen", "Flüster", "Asch", "Wurzel", "Nebel", "Glocken", "Dorn", "Bitter", "Kupfer", "Distel", "Honig", "Rauch",
        "Eulen", "Hasel", "Schlick", "Torf", "Wolfs", "Lichter", "Mühl", "Salz", "Raben", "Brombeer", "Kessel", "Schwanen", "Bären", "Zwielicht", "Mohn",
        "Schiefer", "Sumpf", "Fuchs", "Krummen", "Weiden", "Pech", "Silber", "Lauten", "Stillen", "Tausend", "Knochen", "Wispel")
    private val placeB = listOf("hain", "furt", "senke", "grund", "wacht", "heim", "bruch", "tal", "au", "brück", "wald", "eck", "loh", "moor", "rode",
        "stedt", "hausen", "bühl", "wang", "kuhl", "graben", "horn", "fels", "mühle", "weiler", "kreuz", "hag", "trog")
    private val placeLone = listOf("Unkenteich", "Siebenbrunn", "Galgenruh", "Gutwetter", "Schweigesund", "Altmütterchen", "Fünfkreuzen", "Morgenleer",
        "Katzbuckel", "Hinterm Hag", "Ohnebrück", "Hungerbühl", "Gänseklein", "Wehdorf", "Ruhmlos", "Kaltbett", "Pfennigsruh", "Drei Eichen")
    private val placePrefix = listOf("Alt-", "Neu-", "Unter-", "Ober-", "Klein-", "Hohen", "Bad ", "Groß-")
    private val rivers = listOf("an der Wispel", "am Schwarzwasser", "im Nebel", "unterm Glockenberg", "am Krähenhang", "am Moor", "hinterm Wald")

    private fun villageName(r: Random, avoid: Set<String>): String {
        repeat(50) {
            val core = placeA[r.nextInt(placeA.size)] + placeB[r.nextInt(placeB.size)]
            val n = when (r.nextInt(10)) {
                0, 1 -> placeLone[r.nextInt(placeLone.size)]
                2 -> placePrefix[r.nextInt(placePrefix.size)].let { p -> p + if (p.endsWith("-") || p.endsWith(" ")) core else core.lowercase() }
                3 -> "$core ${rivers[r.nextInt(rivers.size)]}"
                else -> core
            }
            val first = n.substringBefore(' ').take(5)
            // Not the same name, and not the same opening as an existing village ("Krähental" next to "Krähengrund").
            if (n !in avoid && avoid.none { it.take(5) == first }) return n
        }
        return placeA[r.nextInt(placeA.size)] + placeB[r.nextInt(placeB.size)] + " " + (2 + r.nextInt(8))
    }

    private val landmarks = listOf(
        "ein schiefer Glockenturm, dessen Glocke von selbst läutet, wenn jemand lügt (sagen die Alten)",
        "eine uralte Wurzel, die quer durch den Marktplatz wächst – niemand traut sich, sie zu fällen",
        "ein Brunnen, in den man Geheimnisse flüstert; manchmal antwortet er",
        "die Ruine einer Sternwarte, in der nachts Licht brennt", "ein gestrandetes Schiff mitten auf der Wiese, weit weg von jedem Wasser",
        "eine Mühle, die sich auch bei Windstille dreht", "ein Galgen, an dem seit Jahren Blumenkränze hängen statt Verbrecher",
        "ein Steinkreis, den die Kinder 'die Zahnreihe' nennen", "eine Brücke, über die man nur rückwärts gehen darf",
        "ein riesiger, versteinerter Laternenmarder auf dem Dorfplatz", "ein Gasthaus, das in einen hohlen Baum gebaut ist",
    )
    private val customs = listOf(
        "Am Neumond stellen alle Schuhe vor die Tür – wer morgens einen fremden Schuh findet, muss dem Besitzer einen Gefallen tun",
        "Fremde müssen beim ersten Bier ein Lied singen, sonst zahlen sie doppelt",
        "Einmal im Jahr wird der dümmste Einwohner für einen Tag zum Bürgermeister gewählt",
        "Verlobte müssen gemeinsam eine Nacht im Flüsterwald verbringen", "Niemand spricht den Namen des Flusses aus; man sagt nur 'das Wasser'",
        "Beim Erntefest wird eine Strohpuppe verbrannt, die dem unbeliebtesten Nachbarn ähnelt",
        "Wer ein Haus betritt, klopft dreimal an den Türrahmen – für die, die vorher dort wohnten",
        "Schulden werden mit Knöpfen bezahlt, und jeder weiß genau, welcher Knopf wie viel wert ist",
        "Am Markttag darf jeder einmal lügen, ohne bestraft zu werden",
    )
    private val specialties = listOf(
        "Krähenpastete (enthält keine Krähe, behauptet der Bäcker)", "Moosbier, grün und überraschend stark", "geräucherter Aal mit Honig",
        "Bitterkuchen, den man nur mit Schnaps runterbekommt", "Distelkäse, der nach Regen riecht", "kandierte Käfer (Pim wäre begeistert)",
        "Kesselsuppe, die seit 40 Jahren nie ganz leer wurde", "Nebelschnaps – wer zu viel trinkt, sieht Verstorbene", "Laternenbrot mit leuchtender Kruste",
    )
    private val legends = listOf(
        "Unter dem Dorf soll eine Glocke aus der Versunkenen Krone liegen. Wer sie läutet, ruft etwas, das besser schläft.",
        "Ein Gründer des Dorfes hat angeblich einen Pakt mit einem Fuchsgeist geschlossen – der Pakt läuft dieses Jahr aus.",
        "Im Moor wandert eine Laterne ohne Träger. Wer ihr folgt, findet entweder Gold oder nicht mehr heim.",
        "Die erste Bürgermeisterin wurde nie begraben. Ihr Sarg steht im Rathaus, und er ist schwerer geworden.",
        "Jedes siebte Kind im Dorf kann Rauch lesen. Die meisten verschweigen es.",
        "Ein Händler verkaufte hier einst einen Spiegel, der die Zukunft zeigte. Seitdem lacht im Dorf niemand mehr über Wetterberichte.",
    )
    private val troubles = listOf(
        "Seit drei Wochen verschwinden Hühner – und jetzt auch ein Knecht", "Der Brunnen schmeckt nach Eisen und Angst",
        "Zwei Familien streiten um ein Feld, auf dem nachts etwas Leuchtendes wächst", "Der Steuereintreiber des Fürsten kommt in fünf Tagen und die Kasse ist leer",
        "Die Wachen nehmen Bestechung – nur weiß niemand, von wem", "Ein Wanderprediger stachelt die Leute gegen 'die da im Wald' auf",
        "Die Brücke ist morsch und der Zimmermann verschwunden", "Kinder malen alle dasselbe Gesicht, und keiner weiß, wessen",
    )
    private val rumorPool = listOf(
        "Der Wirt verdünnt das Bier mit Moorwasser", "Im Keller der Mühle wird Geld gefälscht", "Die Kräuterfrau war früher Hofmagierin",
        "Ein Hauptmann der Wache ist in Wahrheit desertiert", "Im Glockenturm wohnt jemand", "Der Bürgermeister hat zwei Familien in zwei Dörfern",
        "Der Hehler kauft auch Erinnerungen", "Ein Schatz liegt unter dem dritten Pflasterstein vor der Kneipe",
        "Die Krähen des Dorfes tragen Botschaften für jemanden", "Im Friedhof fehlt ein Grab, das es nie gab", "Die Ziege des Schmieds kann zählen",
        "Ein Verzauberer im Ort verkauft Flüche als Segen",
    )
    /** Enchantments an enchanter can put on an item (name, effect with a catch). */
    private val enchantments = listOf(
        "Frostbiss" to "Treffer lassen Wunden gefrieren – die Klinge friert auch an der eigenen Hand fest, wenn sie nass ist",
        "Flüsterklinge" to "macht beim Ziehen kein Geräusch – dafür flüstert sie nachts",
        "Glimmschutz" to "leuchtet schwach, wenn Gift in der Nähe ist – 5 Ladungen",
        "Federlast" to "wiegt fast nichts – fliegt bei starkem Wind auch weg",
        "Treue" to "kehrt zurück, wenn man es ruft – aber nur zum ersten Besitzer",
        "Wärmestein" to "hält eine Nacht lang warm – danach einen Tag eiskalt",
        "Wahrklang" to "summt, wenn in Hörweite gelogen wird – summt auch bei Höflichkeiten",
        "Schattensaum" to "verbirgt im Dunkeln – Hunde bellen es trotzdem an",
        "Glücksfaden" to "einmal pro Woche geht etwas gut, das schiefgehen sollte – danach etwas Kleines schief",
        "Dornenwehr" to "sticht jeden, der es stehlen will – auch Freunde, die es nur halten",
    )

    private val goalsByRole = mapOf(
        "Händler" to listOf("will eine Handelsroute durch den Flüsterwald sichern", "sucht einen verlorenen Lieferwagen", "möchte einen Konkurrenten ruinieren"),
        "Wache" to listOf("will zum Offizier befördert werden", "jagt einen Taschendieb, der ihn blamiert hat", "möchte heimlich desertieren"),
        "Offizier" to listOf("braucht Beweise gegen einen korrupten Adligen", "will die Mauer vor dem Winter verstärken"),
        "Wirt" to listOf("braucht seltene Zutaten für ein Festmahl", "will Schulden eines Stammgasts eintreiben"),
        "Leichte Dame" to listOf("spart für ein eigenes Haus", "sucht eine verschwundene Kollegin", "kennt ein Geheimnis eines Adligen"),
        "Obdachlos" to listOf("sucht ein Dach für den Winter", "hat etwas im Wald gesehen und niemand glaubt es"),
        "Zauberhändler" to listOf("sucht eine verschollene Rune", "braucht Material eines geschützten Tieres"),
        "Adlig" to listOf("will die Erbfolge zu seinen Gunsten drehen", "sucht einen diskreten Boten"),
        "Taschendieb" to listOf("will aus der Bande aussteigen", "hat den falschen Mann bestohlen"),
        "Hehler" to listOf("sucht einen Käufer für ein verfluchtes Stück"),
        "Schmuggler" to listOf("braucht eine sichere Route am Zoll vorbei"),
        "Einbrecher" to listOf("plant einen Coup im Haus des Verwalters"),
        "Wilderer" to listOf("jagt ein Tier, das unter Schutz steht"),
        "Dunkler Alchemist" to listOf("braucht frische Zutaten aus der Unterwurzel"),
        "Dunkler Magier" to listOf("will einen Pakt erneuern, bevor er fällig wird"),
        "Wegelagerer" to listOf("plant einen Überfall auf die nächste Lieferung"),
        "Schwarzkäufer" to listOf("kauft alles, fragt nichts"),
        "Zunft" to listOf("will die Zunftrechte gegen Fremde verteidigen", "sucht einen Lehrling"),
        "Gaukler" to listOf("braucht einen neuen Akt für die Saison"),
        "Verzauberer" to listOf("sucht eine Klinge, die einen Frostbiss aushält", "braucht Mondsilber für eine große Bindung", "will einen Fluch rückgängig machen, den er selbst verkauft hat"),
        "Bewohner" to listOf("möchte heiraten", "will das Dorf verlassen", "sucht ein verlorenes Familienerbstück", "hat Streit mit dem Nachbarn"),
    )

    private val merchantStock = listOf(
        "Seil (15 m)", "Laterne", "Ölflasche", "Wetterfester Umhang", "Leise Lederschuhe", "Beil", "Kräuterbeutel",
        "Wasserschlauch", "Trockenfleisch (3 Tage)", "Verbandszeug", "Kletterhaken", "Wolldecke", "Feuerstein & Zunder",
        "Jagdmesser", "Kurzbogen", "12 Pfeile", "Gambeson", "Lederhelm", "Holzschild", "Karte der Umgebung", "Kreide & Wachstafel",
        "Angelzeug", "Kochtopf", "Nadel & Garn", "Pfeife & Tabak", "Seife", "Ersatzriemen",
    )
    private val magicStock = listOf(
        "Runenstein (Schutz, schwach)", "Glimmpilz-Pulver", "Vergessenstee (riskant)", "Laternenmarder-Fell", "Siegelwachs mit Bindung",
        "Spiegel, der lügt", "Salz aus der Versunkenen Krone", "Knochenwürfel (Orakel)", "Moosknopf-Sporen",
        "Amulett (✦ Wärmestein: hält eine Nacht lang warm – danach einen Tag eiskalt)",
        "Silberner Dolch (✦ Glimmschutz: leuchtet schwach bei Gift in der Nähe – 5 Ladungen)",
        "Zerschlissener Umhang (✦ Schattensaum: verbirgt im Dunkeln – Hunde bellen ihn trotzdem an)",
    )
    private val pets = listOf("Moosknopf", "Laternenmarder", "dreibeinige Katze", "alter Hofhund", "Krähe", "Ziege", "Schneeklößchen")
    private val bgs = listOf(
        "kam als Flüchtling aus der Versunkenen Krone", "ist im Dorf geboren und nie weg gewesen", "war früher Söldner",
        "hat eine Schuld bei der Gilde", "stammt aus einer verarmten Adelslinie", "wurde als Kind im Flüsterwald gefunden",
        "hat einen Bruder in der Aschemark verloren", "verdient nebenbei als Spitzel", "trauert um einen Partner",
    )
    private val relKinds = listOf("Freund", "Rivale", "Kollege", "Schuldner", "Gläubiger", "Geschwister", "Schwarm", "Ex", "Nachbar", "Vertrauter")

    fun generate(seed: Long, morality: Morality, populationOverride: Int? = null, avoidNames: Set<String> = emptySet()): Village {
        val r = Random(seed)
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
            quests += VQuest("Ketten aus Rost", null, "Die Unfreien des Marktes flüstern von einem Aufstand. Jemand muss den ersten Funken liefern – oder ihn verraten.")
        }
        if (morality == Morality.SKRUPEL) {
            quests += VQuest("Der Spendenkarren", null, "Die Spenden der Messe sollen ins Nachbardorf. Eskortieren – oder abfangen, je nach Gewissen.")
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
                if (r.nextInt(12) == 0) n += " „" + nicknames[r.nextInt(nicknames.size)] + "“"
                if (usedNames.add(n)) return n
            }
        }
        for ((role, n) in counts) {
            repeat(n) {
                val gender = listOf("weiblich", "männlich", "divers")[weighted(r, 48, 48, 4)]
                val sexuality = listOf("hetero", "homosexuell", "bisexuell", "asexuell")[weighted(r, 70, 12, 14, 4)]
                val goals = goalsByRole[role] ?: goalsByRole.getValue("Bewohner")
                val stock = when (role) {
                    "Händler" -> merchantStock.shuffled(r).take(r.nextInt(4, 9))
                    "Zauberhändler" -> magicStock.shuffled(r).take(r.nextInt(2, 5))
                    // Enchanters sell a service: an enchantment put on an item you bring.
                    "Verzauberer" -> enchantments.shuffled(r).take(r.nextInt(2, 4)).map { (n, e) -> "Verzauberung ✦ $n: $e (${r.nextInt(3, 13) * 10} Gold oder ein Gefallen)" }
                    "Hehler", "Schwarzkäufer" -> (merchantStock + magicStock).shuffled(r).take(r.nextInt(1, 4)).map { "$it (gestohlen)" }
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
                    inventory = listOf("Kleidung nach Stand") + merchantStock.shuffled(r).take(r.nextInt(0, 3)),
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
                npc = npc.copy(secret = "lebt in fester Beziehung, hat aber heimlich einen Schwarm: ${target.name}")
                quests += VQuest(
                    "Geheime Gefühle", npc.id,
                    "${npc.name} spricht erst, wenn Vertrauen herrscht: ein Schwarm auf ${target.name}. Helfen sich zu offenbaren – oder es diskret zu arrangieren.",
                    secret = true,
                )
            }
            byId[id] = npc
        }

        // --- quests from goals that need help
        byId.values.filter { it.needsHelp && it.age >= 18 }.shuffled(r).take(8).forEach {
            quests += VQuest("Auftrag: ${it.role}", it.id, "${it.name} ${it.goal}.")
        }

        // --- what makes this place itself
        val leader = byId.values.filter { it.age >= 30 && it.role in setOf("Adlig", "Bewohner", "Zunft", "Wirt", "Händler") }.shuffled(r).firstOrNull()
        val trouble = troubles[r.nextInt(troubles.size)]
        quests += VQuest("Dorfsorge", leader?.id, "$trouble. ${leader?.name ?: "Der Dorfrat"} zahlt, wer das löst.")
        val rumors = rumorPool.shuffled(r).take(4).map { Rumor(it, r.nextInt(3) != 0) }

        return Village(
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
        )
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
            "Wache", "Offizier", "Private Wache", "Wegelagerer" -> listOf("Klingenkampf", "Wachsamkeit", "Einschüchtern")
            "Händler", "Hehler", "Schwarzkäufer" -> listOf("Feilschen", "Warenkunde", "Menschenkenntnis")
            "Zauberhändler", "Verzauberer", "Dunkler Alchemist", "Dunkler Magier" -> listOf("Runenkunde", "Alchemie", "Verhandeln mit Geistern")
            "Taschendieb", "Einbrecher" -> listOf("Fingerfertigkeit", "Schleichen", "Klettern")
            "Wilderer" -> listOf("Fährtenlesen", "Fallenbau", "Bogen")
            "Leichte Dame", "Gaukler" -> listOf("Verführung", "Menschenkenntnis", "Darbietung")
            else -> listOf("Handwerk", "Ortskenntnis", "Tratsch")
        }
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
