package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Checks
import app.velthar.ui.street.Climate
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin
import app.velthar.ui.street.indoors

/** For pictures: an adventure opens from within. */
internal var withinAtOnce = false
private val OPEN_AIR = setOf(Room.MARKET, Room.WOODS, Room.WATERSIDE, Room.GARDEN, Room.GATEWAY, Room.PLAZA, Room.CAMP, Room.RUINS, Room.STAGE, Room.LOOKOUT, Room.ALLEY, Room.GRAVEYARD, Room.BRIDGE, Room.SHIP, Room.DESERT, Room.PLATFORM)
/** The place to walk in for this view, and in which world it is built; null where nobody has built one yet. */
internal fun walkAs(room: Room?, world: String): Pair<Room, String>? = when {
    room == null -> null; room.indoors || room in OPEN_AIR -> room to world
    room == Room.HARBOUR -> Room.WATERSIDE to world; room == Room.PASS -> Room.LOOKOUT to world; room == Room.NEON -> Room.PLAZA to "neonia"; else -> null
}
/** The narrator's weather, as it falls there. */
internal fun skyOf(w: Weather) = when (w) { Weather.RAIN -> Climate(rain = 0.8f); Weather.STORM -> Climate(rain = 1f); Weather.SNOW -> Climate(cover = 0.9f, flakes = 0.8f); Weather.FOG -> Climate(rain = 0.05f); Weather.CLEAR -> Climate.CLEAR }

/** The last thing everyone says on a page, for the bubble over their head: name (as the page knows it) to words. */
internal fun saidOn(page: String, roles: List<app.velthar.ai.RadioPlay.Role>): Map<String, String> =
    app.velthar.ai.RadioPlay.cast(page, roles).mapNotNull { l -> l.role?.let { it.name to l.text.trim().trim('»', '«', '"', '„', '“', '”') } }.toMap()

/**
 * The adventure from within: you stand where the page plays, with everyone who is there. The page lies at the top, the moves
 * beneath it; whoever you walk up to can be spoken to. When the story moves on, so does the place.
 */
@Composable
internal fun StepIn(vm: AppViewModel, s: Story, room: Pair<Room, String>, figures: List<Figure>, page: String, waiting: Boolean, onFigure: (Figure) -> Unit, onWrite: (() -> Unit)?, act: (String, Checks.Check?) -> Unit, close: () -> Unit) {
    BackHandler(onBack = close)
    val cs = MaterialTheme.colorScheme; val roles = remember(s.companionIds, s.state.npcs) { vm.rolesOf(s) }; val said = remember(page, roles) { saidOn(page, roles) }
    val mate = figures.firstOrNull { it.kind == Figure.Kind.COMPANION }?.id
    val here = remember(figures, said) { figures.map { f -> val words = said.entries.firstOrNull { (n, _) -> n.equals(f.character?.name ?: f.id.removePrefix("npc:"), true) }?.value?.let { if (it.length > 110) it.take(108).substringBeforeLast(' ') + " …" else it }
        f.copy(place = if (f.id == mate) WITH_ME else f.place, says = words) } }
    var open by remember(page) { mutableStateOf(true) }
    Box(Modifier.fillMaxSize().background(cs.surface).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}) {
        key(room, s.state.location) { RoomStreet(room.first, Math.floorMod(s.state.location.hashCode(), 10_000), room.second, here, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), vm.data.settings.sfx, close, {}, onFigure, place = s.state.location, hour = nightFor(s.state.time), sky = skyOf(weatherFor(s.state.weather))) }
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.4f), Color.Transparent))).statusBarsPadding().padding(bottom = Gap.xl)) {
            Row(Modifier.fillMaxWidth().padding(start = Gap.xs, end = Gap.page, top = Gap.xs), verticalAlignment = Alignment.CenterVertically) {
                IconButton(close) { Icon(Icons.AutoMirrored.Filled.MenuBook, tr("Zurück ins Buch", "Back to the book"), tint = OnImage) }
                Column(Modifier.weight(1f)) {
                    Text(s.state.location, style = MaterialTheme.typography.titleMedium, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    listOf(s.state.time, s.state.weather).filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = OnImageDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                IconButton({ open = !open }) { Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) tr("Text einklappen", "Fold the page") else tr("Text ausklappen", "Unfold the page"), tint = OnImage) }
            }
            if (page.isNotBlank()) Surface(Modifier.fillMaxWidth().padding(horizontal = Gap.m).animateContentSize(), shape = RoundedCornerShape(16.dp), color = cs.surface.copy(alpha = 0.9f)) {
                val scroll = rememberScrollState(); LaunchedEffect(page) { scroll.scrollTo(0) }
                Column(Modifier.clickable { open = !open }.heightIn(max = if (open) 176.dp else 62.dp).then(if (open) Modifier.verticalScroll(scroll) else Modifier).padding(horizontal = Gap.m, vertical = Gap.s)) {
                    Text(storyPage(page), style = MaterialTheme.typography.bodyMedium, maxLines = if (open) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis) }
            }
            if (waiting) Row(Modifier.padding(start = Gap.l, top = Gap.s), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(16.dp), color = OnImage, strokeWidth = 2.dp); Spacer(Modifier.width(Gap.s)); Text(tr("Die Geschichte geht weiter …", "The story goes on …"), style = MaterialTheme.typography.labelLarge, color = OnImage) }
            else if (s.ending == null) LazyRow(Modifier.fillMaxWidth().padding(top = Gap.s), contentPadding = PaddingValues(horizontal = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                itemsIndexed(s.options.take(4)) { i, raw -> val (check, text) = Checks.split(raw)
                    Surface({ act(text, check.takeIf { vm.data.settings.dice }) }, Modifier.width(232.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerHigh.copy(alpha = 0.92f)) {
                        Row(Modifier.padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) { Text(listOf("I", "II", "III", "IV")[i], Modifier.padding(end = Gap.s), style = MaterialTheme.typography.titleMediumEmphasized, color = cs.primary); Text(text, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis) } } }
                if (s.options.isEmpty()) item { FilledTonalButton({ act(tr("(Fahre fort.)", "(Continue.)"), null) }, Modifier.heightIn(min = 52.dp)) { Text(tr("Weiter", "Continue")) } }
                if (onWrite != null) item { FilledTonalButton(onWrite, Modifier.heightIn(min = 52.dp)) { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(Gap.s)); Text(tr("Selbst schreiben", "Write it yourself")) } }
            }
        }
    }
}
