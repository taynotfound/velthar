@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.data.*

/*
 * What is painted on the cover of an adventure: the place it plays, at its hour and under its sky. A story you play
 * carries the place you are at right now, so the shelf shows where you left off.
 */

/** A view for a cover. [night] 0 = noon, 1 = midnight. */
class View(val room: Room, val night: Float, val weather: Weather, val world: String, val seed: Int, /** Nobody is awake there. */ val dream: Boolean = false)

private val VIEWS: Map<String, Triple<Room, Float, Weather>> = mapOf(
    "sturmjaeger" to Triple(Room.SHIP, 0.5f, Weather.STORM), "steigzoll" to Triple(Room.CAVE, 0.6f, Weather.CLEAR), "warmeglocke" to Triple(Room.SHIP, 0.8f, Weather.FOG),
    "koje" to Triple(Room.SHIP, 1f, Weather.FOG), "siegerin" to Triple(Room.CAMP, 1f, Weather.CLEAR), "dreizehnbriefe" to Triple(Room.GARDEN, 1f, Weather.CLEAR),
    "aufzug" to Triple(Room.CORRIDOR, 1f, Weather.CLEAR), "zehnterherbst" to Triple(Room.CHAMBER, 0.8f, Weather.CLEAR), "verhoer" to Triple(Room.DUNGEON, 1f, Weather.CLEAR),
    "heissequellen" to Triple(Room.BATH, 1f, Weather.SNOW), "strophe" to Triple(Room.TAVERN, 1f, Weather.CLEAR), "rivalen" to Triple(Room.LIBRARY, 1f, Weather.CLEAR), "kleingedrucktes" to Triple(Room.COUNCIL, 1f, Weather.CLEAR), "niemandkrank" to Triple(Room.BATH, 0.6f, Weather.RAIN),
    "grenzwache" to Triple(Room.LOOKOUT, 1f, Weather.SNOW), "handschuh" to Triple(Room.CHAMBER, 0.9f, Weather.STORM),
    "eingeschneit" to Triple(Room.CHAMBER, 1f, Weather.SNOW), "tintennacht" to Triple(Room.LIBRARY, 1f, Weather.CLEAR), "siebtersalon" to Triple(Room.STAGE, 1f, Weather.CLEAR),
    "gasthaus" to Triple(Room.TAVERN, 1f, Weather.CLEAR), "krone" to Triple(Room.HARBOUR, 0.6f, Weather.FOG), "belagerung" to Triple(Room.GATEWAY, 0.5f, Weather.CLEAR),
    "maskenball" to Triple(Room.HALL, 1f, Weather.CLEAR), "frost" to Triple(Room.WOODS, 0.3f, Weather.SNOW), "jahrmarkt" to Triple(Room.MARKET, 1f, Weather.CLEAR),
    "lehrjahre" to Triple(Room.WORKSHOP, 0.4f, Weather.CLEAR), "hafen" to Triple(Room.HARBOUR, 0.5f, Weather.CLEAR), "abend" to Triple(Room.CHAMBER, 1f, Weather.CLEAR),
    "pim" to Triple(Room.WOODS, 0f, Weather.CLEAR), "carmesin" to Triple(Room.STAGE, 1f, Weather.CLEAR), "atmendes_haus" to Triple(Room.HALL, 1f, Weather.STORM),
    "stille_glocke" to Triple(Room.TEMPLE, 0.6f, Weather.CLEAR), "unterwurzel" to Triple(Room.CAVE, 1f, Weather.CLEAR), "brief" to Triple(Room.CHAMBER, 0f, Weather.CLEAR),
    "verlobung" to Triple(Room.GARDEN, 0.4f, Weather.CLEAR), "schatten" to Triple(Room.ALLEY, 0.9f, Weather.CLEAR), "wettkochen" to Triple(Room.BAKERY, 0f, Weather.CLEAR),
    "bruecke" to Triple(Room.BRIDGE, 0.9f, Weather.FOG), "glasheide" to Triple(Room.LOOKOUT, 0.4f, Weather.CLEAR), "markttag" to Triple(Room.MARKET, 0f, Weather.CLEAR),
    "spaeti" to Triple(Room.SHOP, 1f, Weather.CLEAR), "mitbewohner" to Triple(Room.CHAMBER, 0.6f, Weather.CLEAR), "wasser" to Triple(Room.DESERT, 0f, Weather.CLEAR),
    "karawane" to Triple(Room.CAMP, 0.7f, Weather.CLEAR), "wahrheit" to Triple(Room.COUNCIL, 0f, Weather.CLEAR), "sonntag" to Triple(Room.PLAZA, 0f, Weather.CLEAR),
    "kueche" to Triple(Room.BAKERY, 0.5f, Weather.CLEAR), "liedmark" to Triple(Room.THEATRE, 0.6f, Weather.CLEAR), "gaesteliste" to Triple(Room.NEON, 1f, Weather.RAIN),
    "jacke" to Triple(Room.TAVERN, 0.8f, Weather.CLEAR), "karaoke" to Triple(Room.THEATRE, 1f, Weather.CLEAR),
    "morgenroete" to Triple(Room.STARSHIP, 1f, Weather.CLEAR), "kaltes_deck" to Triple(Room.CORRIDOR, 1f, Weather.CLEAR), "nachtzug" to Triple(Room.COMPARTMENT, 1f, Weather.RAIN),
    "ladenschluss" to Triple(Room.STORE, 0.8f, Weather.CLEAR), "klassentreffen" to Triple(Room.CLASSROOM, 0.7f, Weather.CLEAR), "station_drei" to Triple(Room.WARD, 1f, Weather.CLEAR))

fun viewOf(t: StoryTemplate): View { val (r, n, w) = VIEWS[t.id] ?: Triple(roomFor(t.hook) ?: Room.LOOKOUT, 0.5f, weatherFor(t.hook)); return View(r, n, w, t.worldId, visualSeed(t.id)) }
/** Where a story stands right now; before its first scene, and where the place says nothing, what its scenario shows. */
fun viewOf(s: Story): View { val t = Templates.STORIES.firstOrNull { it.id == s.templateId || it.title == s.title }; val now = roomFor(s.state.location, s.worldId)
    return if (now == null) t?.let(::viewOf) ?: View(roomFor(s.hook) ?: Room.LOOKOUT, 0.5f, weatherFor(s.hook), s.worldId, visualSeed(s.id)) else View(now, nightFor(s.state.time) ?: 0.4f, weatherFor(s.state.weather), s.worldId, Math.floorMod(s.state.location.hashCode(), 10_000), app.velthar.game.Dreams.isDream(s)) }

/** The painting on a cover, running out into the cloth below it. [part] = how much of the cover it takes. */
@Composable
fun BoxScope.CoverArt(v: View, part: Float) = ScenePainting(v, Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(part).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent(); if (v.dream) veil(0.3f); drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.66f), 0.3f to Color.Transparent)); drawRect(Brush.verticalGradient(0.5f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn) })

/** The adventure you are in, as you left it: the place, who is with you, and the last thing that was told. */
@Composable
fun GoOn(vm: app.velthar.AppViewModel, s: Story, modifier: Modifier = Modifier, onClick: () -> Unit) = Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, Gilt.copy(alpha = 0.45f))) {
    val v = remember(s.state.location, s.state.time, s.state.weather) { viewOf(s) }; val with = s.companionIds.mapNotNull { vm.character(it) }.filter { !it.dead }.take(4)
    Column { Box(Modifier.fillMaxWidth().height(170.dp)) {
            RoomScene(v.room, listOf(Figure("me", vm.myName, "", Figure.Kind.ME, character = vm.playerCharacter)) + with.map { Figure(it.id, shortName(it), "", Figure.Kind.COMPANION, character = it, pet = it.kindOf == app.velthar.data.Kind.PET) }, Modifier.fillMaxSize(), seed = v.seed, world = v.world, night = v.night, weather = v.weather, names = false)
            if (v.dream) DreamVeil()
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.45f), Color.Transparent))).padding(horizontal = Gap.l).padding(top = Gap.m, bottom = Gap.l)) {
                Text(s.title, style = MaterialTheme.typography.titleLargeEmphasized, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOf(s.state.location, s.state.time, s.state.weather).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { label(s.genre) }, style = MaterialTheme.typography.labelMedium, color = Gilt, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
        Row(Modifier.padding(start = Gap.l, end = Gap.m, top = Gap.m, bottom = Gap.m), verticalAlignment = Alignment.CenterVertically) {
            Text(lastWords(s), Modifier.weight(1f), style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), maxLines = 3, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(Gap.m)); Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.primary) { Icon(Icons.Default.PlayArrow, tr("Weiterspielen", "Go on"), Modifier.padding(12.dp), tint = MaterialTheme.colorScheme.onPrimary) } } } }
/** The end of the last page: its last sentences, as many as fit. */
internal fun lastWords(s: Story): String { val t = s.messages.lastOrNull { it.role == "assistant" }?.text.orEmpty().replace("*", "").replace(Regex("\\s+"), " ").trim(); if (t.length <= 130) return t
    var out = ""; for (x in t.split(Regex("(?<=[.!?…»“\"])\\s")).reversed()) { if (out.isNotEmpty() && out.length + x.length > 130) break; out = if (out.isEmpty()) x else "$x $out" }; return out }

/** An adventure with friends as a picture: its book if it came off the shelf, else what title and premise speak of. */
fun viewOf(r: app.velthar.ai.Multiplayer.Room): View = Templates.STORIES.firstOrNull { it.title == r.title }?.let(::viewOf)
    ?: "${r.title}. ${r.premise}".let { View(roomFor(it) ?: Room.WOODS, 0.5f, weatherFor(it), "velthar", visualSeed(r.id)) }

/** A story as a small book on the shelf. */
@Composable
fun SmallBook(key: String, v: View, emoji: String, width: Dp) = BookCover(visualSeed(key), Modifier.width(width).height(width * 1.38f), art = { CoverArt(v, 0.8f) }) {
    Spacer(Modifier.weight(1f)); Text(emoji, Modifier.wrapContentWidth(unbounded = true), fontSize = (width.value * 0.3f).sp, maxLines = 1, softWrap = false) }
