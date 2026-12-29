package app.velthar.ui

import app.velthar.data.callName
import app.velthar.data.tr
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.data.Character
import app.velthar.data.GameState
import app.velthar.data.kindOf
import app.velthar.data.Kind

/*
 * The picture over a story: where the scene plays, who is with you, what hour and weather it is. Painted from the
 * story's own state, so it is there from the first line, changes with the place, and needs neither net nor AI.
 */

/** What falls from the sky in a scene. */
enum class Weather { CLEAR, RAIN, SNOW, FOG, STORM }

private val PLACES: List<Pair<Regex, Room>> = listOf(
    // Words that begin like something else come first: the Bahnhofstraße is a street and the Schulhof is outside.
    "[\\p{L}-]+(?:straße|strasse|allee)\\b|schulhof|pausenhof|schoolyard|(?:wind|stadt|dorf)?anger\\b" to Room.PLAZA,
    "raumschiff|raumfähre|raumfrachter|shuttle|cockpit|kommandobrücke|kommandozentrale|kontrollzentrum|starship|spaceship|spacecraft|star cruiser" to Room.STARSHIP,
    "raumstation|orbitalstation|weltraumstation|raumhafen|space station|spaceport|mondbasis|moon base|forschungsstation|research station|luftschleuse|kälteschleuse|schleusenkammer|airlock|luftschacht|lüftungsschacht|wartungsschacht|air duct|andock|docking bay|hangar|korridor|corridor|sektion [\\p{Lu}\\d]|sektor [\\p{Lu}\\d]|sector [\\p{Lu}\\d]|habitat|\\bhab-|serverraum|server room|reaktor|reactor|kryo|\\bcryo" to Room.CORRIDOR,
    "neon(?!ia)|megacity|cyber|hochbahn|skyline|wolkenkratzer|skyscraper|holo" to Room.NEON,
    "krankenhaus|krankenstation|krankenzimmer|krankenwagen|klinik|clinic|hospital|notaufnahme|emergency room|lazarett|infirmary|sanatorium|(?:arzt|zahnarzt)praxis|arztzelle|sickbay|medbay|\\bward\\b" to Room.WARD,
    "bahnsteig|bahnhof(?!s?straße)|gleis|u-bahn-station|railway|subway station|platform \\d|(?:train|railway) station" to Room.PLATFORM,
    "(?<![\\p{L}])zug\\b|(?:nacht|schnell|fern)zug|abteil\\b|waggon|wagen \\d|speisewagen|schlafwagen|großraumwagen|u-bahn(?!-)|straßenbahn|\\btrain\\b|\\btram\\b|subway|carriage|sleeping car" to Room.COMPARTMENT,
    "supermarkt|baumarkt|flohmarkthalle|discounter|einkaufszentrum|kornkiste|kaufhaus|autohaus|kiosk|tankstelle|\\bspäti\\b|videothek|supermarket|grocery|convenience store|gas station|\\bmall\\b" to Room.STORE,
    "gewächshaus|glashaus|greenhouse|spielplatz|playground|stadtpark" to Room.GARDEN,
    "schwimmbad|hallenbad|stadtbad|badeanstalt|dampfbad|badehaus|therme|sauna|swimming pool|bathhouse|baths\\b" to Room.BATH,
    "tiefgarage|parkhaus|parking garage|bunker|vault\\b" to Room.BUNKER,
    "turnhalle|sporthalle|lagerhalle|lagerhaus|leichenhalle|spielhalle|warehouse|gymnasium hall" to Room.HALL,
    "taverne|kneipe|schenke|schänke|schankraum|schankstube|wirtshaus|gasthaus|gasthof|herberge|spelunke|krug\\b|tresen|\\bbar\\b|(?:hotel|wein|cocktail)bar\\b|tavern|\\binn\\b|\\bpub\\b|alehouse|taproom|café|cafe|kaffeehaus|eisdiele|imbiss|kantine|mensa\\b|restaurant|\\bdiner\\b|(?<!wasch)salon\\b|\\bclub|nachtclub" to Room.TAVERN,
    "klassenzimmer|klassenraum|lehrerzimmer|chemieraum|hörsaal|\\bschul(?!t|d|bus|turnh|hof)|\\w+schule\\b|\\bgymnasium|classroom|lecture hall|\\bschool" to Room.CLASSROOM,
    "bibliothek|archiv|library|archive|skriptorium|studierzimmer|lesesaal|akademie|academy|buchladen|bookshop" to Room.LIBRARY,
    "schmiede|werkstatt|\\bforge\\b|smithy|workshop|labor\\b|laborator|\\blab\\b|maschinenraum|engine room|fabrik|factory|manufaktur" to Room.WORKSHOP,
    "tempel|kirche|kapelle|kathedrale|kloster|schrein|krypta|gruft|temple|church\\b|chapel|cathedral|shrine|crypt|tomb|monastery|abbey|ossuary" to Room.TEMPLE,
    "gerichtssaal|gerichtshof|vor gericht|courtroom|court of law|tribunal" to Room.COURT, "rathaus|ratssaal|town hall|council" to Room.COUNCIL,
    "bäckerei|bakery|küche|kitchen" to Room.BAKERY,
    "sternwarte|observator" to Room.OBSERVATORY,
    "stall\\b|ställe|scheune|\\bstable|\\bbarn\\b" to Room.STABLE,
    "büro|kontor\\b|kanzlei|sekretariat|schreibstube|amtsstube|telegrafenamt|verhörraum|polizei|police|\\boffice\\b|wache\\b|wachstube|wachhäuschen" to Room.OFFICE,
    "kerker|verlies|gefängnis|zelle\\b|keller|dungeon|prison|\\bcell\\b|cellar|kanalisation|sewer" to Room.DUNGEON,
    "höhle|grotte|stollen|tunnel|mine\\b|bergwerk|unterwurzel|unterwelt|\\bcaves?\\b|cavern|grotto|mineshaft|underroot|underground" to Room.CAVE,
    "deck\\b|krähennest|crow's nest|(?<!raum|kirchen|seiten)schiffs?\\b|flaggschiff|kogge|galeere|an bord|(?<!space|friend|star)ship\\b|galleon|aboard|on board" to Room.SHIP,
    "bühne|theater|theatre|kino\\b|cinema|oper\\b|\\bopera|zirkus|circus|arena" to Room.THEATRE,
    "laden\\b|geschäft|\\bshop\\b|\\bstore\\b|händler|apotheke|pfandleih|pawnbroker" to Room.SHOP,
    "schloss|burg\\b|festung|palast|thronsaal|halle\\b|saal\\b|herrenhaus|villa\\b|castle|fortress|palace|\\bhall\\b|manor" to Room.HALL,
    "zimmer|kammer|schlafgemach|wohnung|hütte|dachboden|treppenhaus|flur\\b|hotel|(?<!boots|schlacht|brau|zoll)haus\\b|(?<!show)room\\b|chamber|bedroom|\\bflat\\b|apartment|\\bcabin|cottage|\\battic|\\bloft\\b|\\bhut\\b|(?<!light|boat|court|full|customs )house\\b|kajüte" to Room.CHAMBER,
    "markt|\\bmarket|basar|bazaar" to Room.MARKET,
    "hafen|\\bkai\\b|\\w+kai\\b|\\bpier\\b|\\bmole\\b|anleger|dock|werft|harbou?r|quay|wharf|shipyard|shipwright" to Room.HARBOUR,
    "brücke\\b|\\bbridge\\b" to Room.BRIDGE,
    "friedhof|gräber|grabstein|graveyard|cemetery|gravestone|churchyard" to Room.GRAVEYARD,
    "gassen?\\b|\\balley|hinterhof|backstreet|\\blane\\b" to Room.ALLEY,
    "\\bfurt\\b|\\bford\\b|ufer|fluss|see\\b|teich|weiher|\\bbach|strand|meer|küste|boot|steg\\b|fähre|kanal\\b|river|\\blake|beach|\\bsea\\b|coast|\\bshore|\\bboat|\\bferry|\\bcove\\b|\\bbay\\b|\\bpond|\\breef|tidal" to Room.WATERSIDE,
    "wald|hain\\b|lichtung|dickicht|dschungel|sumpf|moor|forest|woods?\\b|\\bgrove|glade|jungle|swamp|\\bfens?\\b" to Room.WOODS,
    "garten|park\\b|wiese|weide\\b|(?<!schlacht|schrott|staub|trümmer|eis)feld\\b|felder|garden|meadow|\\bfields?\\b" to Room.GARDEN,
    "tor\\b|stadttor|mauer|\\bgate\\b|\\bwall\\b" to Room.GATEWAY,
    "\\blager\\b|(?:wald|heer|feld|nacht|söldner|zelt)lager\\b|lagerfeuer|campingplatz|zelt|camp(?!us)" to Room.CAMP,
    "ruine|trümmer|schrott|schlachtfeld|ruin(?:s|ed)?\\b|rubble|battlefield|junkyard|scrapyard|ödland|wasteland" to Room.RUINS,
    "wüste|düne|\\boase|desert|\\bdunes?\\b|\\boasis" to Room.DESERT,
    "gipfel|gebirge|bergpass|bergpfad|\\bberge?\\b|gletscher|\\bpass\\b|passhöhe|summit|\\bpeak|mountain|glacier" to Room.PASS,
    "(?<!sprung)turm|dach\\b|dächer|dachterrasse|balkon|klippe|\\btower\\b|\\broof|balcony|\\bcliff" to Room.LOOKOUT,
    "(?<!fenster|sitz|arbeits|lager|schlaf|steh|lieblings|liege)platz|straße|strasse|stadt\\b|dorf|brunnen|(?<!bahn|fried|gast)hof\\b|haltestelle|\\bsquare\\b|\\bstreet|\\bcity\\b|\\btown\\b|village|plaza|crossroads|kreuzung" to Room.PLAZA,
).map { (words, room) -> Regex(words, RegexOption.IGNORE_CASE) to room }

/** "Behind the inn" is not in it. */
private val BESIDE = Regex("(?<!\\p{L})(?:hinter|vor|neben|gegenüber|unweit|behind|outside|opposite|beside|in front of|next to)(?!\\p{L})", RegexOption.IGNORE_CASE)
private val UNDER_A_ROOF = Room.entries.filter { it <= Room.COUNCIL }.toSet() + setOf(Room.STARSHIP, Room.CORRIDOR, Room.COMPARTMENT, Room.CLASSROOM, Room.WARD, Room.STORE)

/** The room or view that fits a place the narrator named; null when nothing does. The word that comes first decides: "Taverne am Hafen" is a tavern. */
fun roomFor(location: String): Room? { val (hit, room) = PLACES.mapNotNull { (r, room) -> r.find(location)?.let { it to room } }.minByOrNull { it.first.range.first } ?: return null
    val beside = BESIDE.findAll(location).lastOrNull { it.range.last < hit.range.first } ?: return room; val between = location.substring(beside.range.last + 1, hit.range.first)
    return if (hit.value.equals("tresen", true) || Regex("[,.;:!?]|\\b(in|im|on)\\b").containsMatchIn(between)) room else when (room) { in UNDER_A_ROOF -> Room.PLAZA; Room.DUNGEON -> Room.ALLEY; Room.CAVE -> Room.WOODS; else -> room } }

/** The same words mean something else elsewhere: aboard the Morning Glow nobody steers from a stone bridge, and every street of Neonia glows. */
fun roomFor(location: String, world: String): Room? { val room = roomFor(location); return when (world) {
    "sternfahrt" -> when { location.isBlank() -> null; Regex("brücke|bridge|steuer|\\bhelm\\b|großes fenster|great window", RegexOption.IGNORE_CASE).containsMatchIn(location) -> Room.STARSHIP; Regex("gartenring|garden ring", RegexOption.IGNORE_CASE).containsMatchIn(location) -> Room.GARDEN; Regex("werkring|work ring", RegexOption.IGNORE_CASE).containsMatchIn(location) -> Room.WORKSHOP; room in EARTHLY -> Room.CORRIDOR; else -> room }
    "winzig" -> when { location.isBlank() -> null; Regex("fußleiste|mauseloch|\\bmäuse|mausefamilie|skirting|mouse ?hole|\\bmice\\b|mouse family", RegexOption.IGNORE_CASE).containsMatchIn(location) -> Room.SHOP; Regex("garten|garden|beet\\b|rasen|lawn|flowerbed", RegexOption.IGNORE_CASE).containsMatchIn(location) -> Room.GARDEN; else -> room ?: Room.BAKERY }
    "neonia" -> if (room == Room.PLAZA || room == Room.ALLEY || room == null && Regex("viertel|passage|taxi", RegexOption.IGNORE_CASE).containsMatchIn(location)) Room.NEON else room
    else -> room } }
private val EARTHLY = setOf(null, Room.PLAZA, Room.SHIP, Room.ALLEY, Room.HARBOUR, Room.GATEWAY, Room.DUNGEON, Room.CAVE, Room.LOOKOUT, Room.BRIDGE, Room.WATERSIDE, Room.HALL, Room.BUNKER)

/** How dark it is at an hour told in words, or null when the narrator didn't say. */
fun nightFor(time: String): Float? {
    Regex("(\\d{1,2})[:.](\\d{2})").find(time)?.let { m -> return app.velthar.game.Town.night(m.groupValues[1].toInt().coerceIn(0, 23) + m.groupValues[2].toInt() / 60f) }
    return when {
        Regex("nachmittag|vormittag|mittag|afternoon|noon|midday|tag\\b", RegexOption.IGNORE_CASE).containsMatchIn(time) && !Regex("mitternacht|midnight", RegexOption.IGNORE_CASE).containsMatchIn(time) -> 0f
        Regex("nacht|mitternacht|night", RegexOption.IGNORE_CASE).containsMatchIn(time) -> 1f
        Regex("abend|dämmer|evening|dusk|dawn|sunset|sunrise|sonnenauf|sonnenunter|morgengrauen", RegexOption.IGNORE_CASE).containsMatchIn(time) -> 0.5f
        Regex("morgen|früh|morning|day\\b", RegexOption.IGNORE_CASE).containsMatchIn(time) -> 0f
        else -> null
    }
}

fun weatherFor(text: String): Weather = when {
    Regex("gewitter|sturm|storm|thunder", RegexOption.IGNORE_CASE).containsMatchIn(text) -> Weather.STORM
    Regex("schnee|snow|blizzard", RegexOption.IGNORE_CASE).containsMatchIn(text) -> Weather.SNOW
    Regex("regen|niesel|rain|drizzle", RegexOption.IGNORE_CASE).containsMatchIn(text) -> Weather.RAIN
    Regex("nebel|dunst|fog|mist", RegexOption.IGNORE_CASE).containsMatchIn(text) -> Weather.FOG
    else -> Weather.CLEAR
}

/** Of the people the story knows ([npcs]), those the last page [told] of: they stand in the picture, too. At most two. */
internal fun presentIn(told: String, npcs: Collection<String>, others: List<String>, most: Int = 2): List<String> {
    val taken = others.map { it.callName().lowercase() }
    return npcs.mapNotNull { n -> val first = n.callName()
        if (first.length < 2 || first.lowercase() in taken) null else Regex("(?<![\\p{L}])" + Regex.escape(first) + "s?(?![\\p{L}])").find(told)?.let { it.range.first to n } }
        .sortedBy { it.first }.map { it.second }.distinctBy { it.callName() }.let { all -> if (all.size <= most) all else {
            // Too many for the picture: whoever speaks on this page comes first.
            val voices = app.velthar.ai.RadioPlay.cast(told, all.map { app.velthar.ai.RadioPlay.Role(it) }).mapNotNull { it.role?.name }.toSet(); val kept = (all.filter { it in voices } + all.filter { it !in voices }).take(most); all.filter { it in kept } } }
}

/** Where a talk has gone to, as a picture: null while nobody named a place one could paint, or when it was too long ago. */
internal fun meetingPlace(c: Character, now: Long = System.currentTimeMillis()): Room? =
    if (!app.velthar.game.Life.inScene(c, now) || c.scene.startsWith(app.velthar.game.Life.STORY_SCENE) || app.velthar.game.Partner.walking(c.scene)) null else roomFor(c.scene)

/** What the way in takes of the line it stands in; it grows with the letters. */
@Composable
internal fun besideButton() = 48.dp + 104.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
@Composable
internal fun StepInButton(go: () -> Unit, modifier: Modifier, label: String = tr("Hineingehen", "Step inside")) = FilledTonalButton(go, modifier.padding(Gap.xs).height(40.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { Icon(Icons.Default.DirectionsWalk, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(label) }

/** The two of you, where the talk has led you. */
@Composable
internal fun MeetingBanner(c: Character, room: Room, me: Character?, myName: String, modifier: Modifier = Modifier, onEnter: (() -> Unit)? = null, onFigure: ((Figure) -> Unit)? = null) = Box(modifier) {
    val figures = listOf(Figure("me", myName, "", Figure.Kind.ME, character = me), Figure(c.id, shortName(c), "", Figure.Kind.COMPANION, character = c, pet = c.kindOf == Kind.PET))
    val world = remember(c.id, c.homeWorld) { app.velthar.game.Life.mapOf(c).id }
    Crossfade(room to c.scene, label = "meeting") { (r, where) -> RoomScene(r, figures, Modifier.fillMaxSize(), seed = Math.floorMod(where.hashCode(), 10_000), world = world, weather = weatherFor(where), names = false, onFigure = onFigure) }
    Text(c.scene.replaceFirstChar { it.uppercase() }, Modifier.align(Alignment.TopStart).fillMaxWidth().padding(1.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.66f), Color.Transparent)), MaterialTheme.shapes.large).padding(start = Gap.m, end = if (onEnter != null) besideButton() else Gap.m, top = Gap.s, bottom = Gap.s),
        style = MaterialTheme.typography.titleSmall, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (onEnter != null) StepInButton(onEnter, Modifier.align(Alignment.TopEnd))
}

/** Everyone the narrator has on this page: you, your companions, and the people named in it. */
internal fun sceneFigures(state: GameState, me: Character?, myName: String, companions: List<Character>, told: String, faces: Map<String, String>, most: Int = 2): List<Figure> =
    listOf(Figure("me", myName, "", Figure.Kind.ME, character = me)) + companions.filter { !it.dead }.take(4).map { Figure(it.id, shortName(it), "", Figure.Kind.COMPANION, character = it, pet = it.kindOf == Kind.PET) } +
        presentIn(told, state.npcs.keys, companions.map { it.name } + myName, most).map { val animal = app.velthar.ui.street.Animals.inStory(it, state.npcs[it].orEmpty()); Figure("npc:$it", it.callName(), "", Figure.Kind.FOLK, pet = animal != null, beast = animal?.let { _ -> it + " " + state.npcs[it].orEmpty() }, face = faces[it] ?: animal?.sign.orEmpty(), about = tr("ist gerade in der Szene", "is in the scene right now")) }

/** Whoever bleeds on this [page], as far as the player wants to see it (game/Wounds.kt). */
internal fun List<Figure>.bleeding(page: String, health: String, p: app.velthar.data.Profile): List<Figure> = if (!p.filters.blood) this else map { f -> if (f.pet) f else f.copy(bleeds = app.velthar.game.Wounds.of(page, if (f.kind == Figure.Kind.ME) null else f.character?.name?.callName() ?: f.id.removePrefix("npc:"), if (f.kind == Figure.Kind.ME) health else "", p)) }

@Composable
fun SceneBanner(state: GameState, world: String, me: Character?, myName: String, companions: List<Character>, modifier: Modifier = Modifier, told: String = "", faces: Map<String, String> = emptyMap(), dream: Boolean = false, onEnter: (() -> Unit)? = null, onFigure: ((Figure) -> Unit)? = null) {
    val room = remember(state.location) { roomFor(state.location, world) } ?: return
    val figures = sceneFigures(state, me, myName, companions, told, faces)
    Box(modifier) {
        Crossfade(room to state.location, label = "scene") { (r, where) ->
            RoomScene(r, figures, Modifier.fillMaxSize(), seed = Math.floorMod(where.hashCode(), 10_000), world = world, night = nightFor(state.time), weather = weatherFor(state.weather), names = false, onFigure = onFigure)
        }
        if (dream) DreamVeil(Modifier.matchParentSize().clip(MaterialTheme.shapes.large))
        Column(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(1.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.5f), Color.Transparent)), MaterialTheme.shapes.large).padding(start = Gap.m, end = if (onEnter != null) besideButton() else Gap.m).padding(top = Gap.s, bottom = Gap.l)) {
            Text(state.location, style = MaterialTheme.typography.titleSmall, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
            listOf(state.time, state.weather).filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (onEnter != null) StepInButton(onEnter, Modifier.align(Alignment.TopEnd))
    }
}
