package app.velthar.ui

import app.velthar.data.tr
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    "taverne|kneipe|schenke|schänke|wirtshaus|gasthaus|gasthof|krug|bar\\b|tavern|inn\\b|pub\\b|café|cafe|imbiss|salon|club" to Room.TAVERN,
    "bibliothek|archiv|library|archive|skriptorium|studierzimmer|lesesaal|akademie|academy|hörsaal|schule|school" to Room.LIBRARY,
    "schmiede|werkstatt|forge|smithy|workshop|labor|laborator|maschinenraum|engine room" to Room.WORKSHOP,
    "tempel|kirche|kapelle|kathedrale|schrein|krypta|gruft|temple|church|chapel|cathedral|shrine|crypt|tomb" to Room.TEMPLE,
    "rathaus|ratssaal|town hall|council" to Room.COUNCIL,
    "bäckerei|bakery|küche|kitchen" to Room.BAKERY,
    "badehaus|therme|bathhouse|baths\\b" to Room.BATH,
    "sternwarte|observator" to Room.OBSERVATORY,
    "stall\\b|ställe|scheune|stable|barn\\b" to Room.STABLE,
    "büro|kontor|office|wache\\b|wachstube" to Room.OFFICE,
    "bunker|vault\\b" to Room.BUNKER,
    "kerker|verlies|gefängnis|zelle\\b|keller|dungeon|prison|\\bcell\\b|cellar|kanalisation|sewer" to Room.DUNGEON,
    "höhle|grotte|stollen|tunnel|mine\\b|bergwerk|unterwurzel|unterwelt|cave|grotto|mineshaft|underroot|underground" to Room.CAVE,
    "deck\\b|(?<!raum|kirchen)schiff|kogge|galeere|an bord|(?<!space|friend|star)ship\\b|galleon|aboard|on board" to Room.SHIP,
    "bühne|theater|theatre|oper\\b|opera|zirkus|circus|arena" to Room.THEATRE,
    "laden\\b|geschäft|shop\\b|store\\b|händler|apotheke" to Room.SHOP,
    "schloss|burg|festung|palast|thronsaal|halle|saal\\b|herrenhaus|villa|castle|fortress|palace|hall\\b|manor" to Room.HALL,
    "zimmer|kammer|schlafgemach|wohnung|hütte|haus\\b|room\\b|chamber|bedroom|flat\\b|apartment|cabin|cottage|house\\b|kajüte" to Room.CHAMBER,
    "markt|market|basar|bazaar" to Room.MARKET,
    "hafen|\\bkai\\b|\\bpier\\b|dock|werft|harbou?r|quay|wharf|shipyard" to Room.HARBOUR,
    "brücke\\b|bridge\\b" to Room.BRIDGE,
    "friedhof|gräber|grabstein|graveyard|cemetery|gravestone|churchyard" to Room.GRAVEYARD,
    "gassen?\\b|alley|hinterhof|backstreet" to Room.ALLEY,
    "\\bfurt\\b|\\bford\\b|ufer|fluss|see\\b|strand|meer|küste|boot|steg|river|lake|beach|sea\\b|coast|shore|boat" to Room.WATERSIDE,
    "wald|hain|lichtung|dickicht|dschungel|sumpf|moor|forest|woods?\\b|grove|glade|jungle|swamp" to Room.WOODS,
    "garten|park\\b|wiese|feld\\b|felder|garden|meadow|field" to Room.GARDEN,
    "tor\\b|stadttor|mauer|gate\\b|wall\\b" to Room.GATEWAY,
    "lager\\b|lagerfeuer|zelt|camp" to Room.CAMP,
    "ruine|trümmer|schlachtfeld|ruins?\\b|rubble|battlefield|ödland|wasteland" to Room.RUINS,
    "wüste|düne|oase|desert|dune|oasis" to Room.DESERT,
    "gipfel|gebirge|bergpass|bergpfad|\\bberge?\\b|gletscher|\\bpass\\b|summit|peak|mountain|glacier" to Room.PASS,
    "turm|dach\\b|dächer|klippe|tower|roof|cliff" to Room.LOOKOUT,
    "platz|straße|strasse|stadt|dorf|brunnen|square|street|city|town|village|plaza" to Room.PLAZA,
).map { (words, room) -> Regex(words, RegexOption.IGNORE_CASE) to room }

/** The room or view that fits a place the narrator named; null when nothing does. The word that comes first decides: "Taverne am Hafen" is a tavern. */
fun roomFor(location: String): Room? = PLACES.mapNotNull { (r, room) -> r.find(location)?.let { it.range.first to room } }.minByOrNull { it.first }?.second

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
internal fun presentIn(told: String, npcs: Collection<String>, others: List<String>): List<String> {
    val taken = others.map { it.substringBefore(' ').lowercase() }
    return npcs.mapNotNull { n -> val first = n.substringBefore(' ')
        if (first.length < 2 || first.lowercase() in taken) null else Regex("(?<![\\p{L}])" + Regex.escape(first) + "s?(?![\\p{L}])").find(told)?.let { it.range.first to n } }
        .sortedBy { it.first }.map { it.second }.distinctBy { it.substringBefore(' ') }.take(2)
}

/** Where a talk has gone to, as a picture: null while nobody named a place one could paint, or when it was too long ago. */
internal fun meetingPlace(c: Character, now: Long = System.currentTimeMillis()): Room? =
    if (!app.velthar.game.Life.inScene(c, now) || c.scene.startsWith(app.velthar.game.Life.STORY_SCENE) || app.velthar.game.Partner.walking(c.scene)) null else roomFor(c.scene)

/** The two of you, where the talk has led you. */
@Composable
internal fun MeetingBanner(c: Character, room: Room, me: Character?, myName: String, modifier: Modifier = Modifier, onFigure: ((Figure) -> Unit)? = null) = Box(modifier) {
    val figures = listOf(Figure("me", myName, "", Figure.Kind.ME, character = me), Figure(c.id, shortName(c), "", Figure.Kind.COMPANION, character = c, pet = c.kindOf == Kind.PET))
    val world = remember(c.id, c.homeWorld) { app.velthar.game.Life.mapOf(c).id }
    Crossfade(room to c.scene, label = "meeting") { (r, where) -> RoomScene(r, figures, Modifier.fillMaxSize(), seed = Math.floorMod(where.hashCode(), 10_000), world = world, weather = weatherFor(where), names = false, onFigure = onFigure) }
    Text(c.scene.replaceFirstChar { it.uppercase() }, Modifier.align(Alignment.TopStart).fillMaxWidth().padding(1.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.66f), Color.Transparent)), MaterialTheme.shapes.large).padding(horizontal = Gap.m, vertical = Gap.s),
        style = MaterialTheme.typography.titleSmall, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun SceneBanner(state: GameState, world: String, me: Character?, myName: String, companions: List<Character>, modifier: Modifier = Modifier, told: String = "", faces: Map<String, String> = emptyMap(), onFigure: ((Figure) -> Unit)? = null) {
    val room = remember(state.location) { roomFor(state.location) } ?: return
    val figures = listOf(Figure("me", myName, "", Figure.Kind.ME, character = me)) + companions.filter { !it.dead }.take(4).map { Figure(it.id, shortName(it), "", Figure.Kind.COMPANION, character = it, pet = it.kindOf == Kind.PET) } +
        presentIn(told, state.npcs.keys, companions.map { it.name } + myName).map { Figure("npc:$it", it.substringBefore(' '), "", Figure.Kind.FOLK, face = faces[it].orEmpty(), about = tr("ist gerade in der Szene", "is in the scene right now")) }
    Box(modifier) {
        Crossfade(room to state.location, label = "scene") { (r, where) ->
            RoomScene(r, figures, Modifier.fillMaxSize(), seed = Math.floorMod(where.hashCode(), 10_000), world = world, night = nightFor(state.time), weather = weatherFor(state.weather), names = false, onFigure = onFigure)
        }
        Column(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(1.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.5f), Color.Transparent)), MaterialTheme.shapes.large).padding(horizontal = Gap.m).padding(top = Gap.s, bottom = Gap.l)) {
            Text(state.location, style = MaterialTheme.typography.titleSmall, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
            listOf(state.time, state.weather).filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}
