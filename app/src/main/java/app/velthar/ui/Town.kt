package app.velthar.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.velthar.data.Character
import app.velthar.game.Place
import app.velthar.game.Town
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.min
import app.velthar.game.LifeMap as TownPlan

/*
 * The painted town (CONCEPT.md 4a): one picture for Velthar, where every player stands, and for your own town,
 * where your companions live. Paths, houses, trees and water are drawn; people are round faces that walk to
 * their place. As the real evening comes, the colours sink and the windows start to glow.
 */

/** Someone standing in a painted town: a player, one of your companions or one of the townsfolk. */
data class Figure(
    val id: String, val name: String, val place: String, val kind: Kind,
    val face: String = "",                 // an emoji; blank shows the first letter
    val character: Character? = null,      // companions show their portrait
    val buddy: String? = null,             // emoji of the companion walking with a player
    val says: String? = null,              // speech bubble right now
    val about: String = "",                // for screen readers: where they are, what they do
) { enum class Kind { ME, FRIEND, PLAYER, COMPANION, FOLK } }

private enum class Sprite { HOUSE, INN, TOWER, GATE, FOUNTAIN, STALLS, TREES, WATER, HALL }

private fun spriteOf(p: Place): Sprite = when {
    p.id == "square" -> Sprite.FOUNTAIN
    p.id == "market" -> Sprite.STALLS
    p.id == "gate" -> Sprite.GATE
    p.id in setOf("tavern", "bar", "pub", "club", "canteen") -> Sprite.INN
    p.id in setOf("raven", "temple", "library", "tower", "church") -> Sprite.TOWER
    "home" in p.tags -> Sprite.HOUSE
    p.id in setOf("river", "lake", "harbor", "harbour", "canal", "beach", "well") -> Sprite.WATER
    "outdoor" in p.tags -> Sprite.TREES
    "work" in p.tags || "mind" in p.tags || p.id == "masks" -> Sprite.HALL
    else -> Sprite.HOUSE
}

private val ROOFS = listOf(0xFFB5533C, 0xFF5E7184, 0xFFC08A3E, 0xFF7A4B6B, 0xFF4F7A5B).map { Color(it) }
private val GRASS = Color(0xFF8DAA68)
private val GRASS_FAR = Color(0xFF7B9A5A)
private val PATH = Color(0xFFE6D5AC)
private val PATH_EDGE = Color(0xFFBFA878)
private val WALL = Color(0xFFF2E6CC)
private val WOOD = Color(0xFF6B4A32)
private val STONE = Color(0xFFCFC6B4)
private val WATER = Color(0xFF6FA9CB)
private val LEAF = Color(0xFF4F7F4A)
private val LEAF_LIGHT = Color(0xFF6C9A58)
private val GLOW = Color(0xFFFFD27A)
private val SHADE = Color.Black.copy(alpha = 0.15f)

/** The same colour as the light goes: darker and bluer. */
private fun dusk(c: Color, t: Float) = lerp(c, Color(c.red * 0.30f, c.green * 0.36f, c.blue * 0.52f, c.alpha), t)

private fun DrawScope.tree(c: Offset, r: Float, t: Float) {
    drawOval(SHADE, Offset(c.x - r, c.y + r * 0.55f), Size(r * 2f, r * 0.7f))
    drawRect(dusk(WOOD, t), Offset(c.x - r * 0.14f, c.y), Size(r * 0.28f, r * 0.9f))
    drawCircle(dusk(LEAF, t), r, Offset(c.x, c.y - r * 0.35f))
    drawCircle(dusk(LEAF_LIGHT, t), r * 0.6f, Offset(c.x - r * 0.25f, c.y - r * 0.6f))
}

private fun DrawScope.roof(left: Float, top: Float, width: Float, height: Float, color: Color) =
    drawPath(Path().apply { moveTo(left, top + height); lineTo(left + width / 2f, top); lineTo(left + width, top + height); close() }, color)

/** Dark by day, lit at night. */
private fun DrawScope.window(x: Float, y: Float, s: Float, t: Float) = drawRect(lerp(Color(0xFF6B5B4B), GLOW, t), Offset(x, y), Size(s, s))

/** A little house standing on [base]. */
private fun DrawScope.house(base: Offset, w: Float, h: Float, roofColor: Color, t: Float) {
    drawOval(SHADE, Offset(base.x - w * 0.6f, base.y - h * 0.08f), Size(w * 1.2f, h * 0.2f))
    drawRect(dusk(WALL, t), Offset(base.x - w / 2f, base.y - h * 0.55f), Size(w, h * 0.55f))
    roof(base.x - w * 0.62f, base.y - h, w * 1.24f, h * 0.5f, dusk(roofColor, t))
    window(base.x - w * 0.36f, base.y - h * 0.43f, w * 0.17f, t); window(base.x + w * 0.19f, base.y - h * 0.43f, w * 0.17f, t)
    drawRect(dusk(WOOD, t), Offset(base.x - w * 0.09f, base.y - h * 0.28f), Size(w * 0.18f, h * 0.28f))
}

/** What stands at a place, drawn with its foot on [at]; [s] is the size of an ordinary house. */
private fun DrawScope.sprite(kind: Sprite, at: Offset, s: Float, seed: Int, t: Float) {
    val roofColor = ROOFS[Math.floorMod(seed, ROOFS.size)]
    val stone = dusk(STONE, t)
    val wood = dusk(WOOD, t)
    fun cobbles(rx: Float, ry: Float) {
        drawOval(dusk(PATH, t), Offset(at.x - rx, at.y - ry * 1.2f), Size(rx * 2f, ry * 2f))
        drawOval(dusk(PATH_EDGE, t), Offset(at.x - rx, at.y - ry * 1.2f), Size(rx * 2f, ry * 2f), style = Stroke(s * 0.05f))
    }
    when (kind) {
        Sprite.HOUSE -> {
            house(Offset(at.x - s * 0.5f, at.y - s * 0.14f), s * 0.62f, s * 0.8f, ROOFS[Math.floorMod(seed + 1, ROOFS.size)], t)
            house(Offset(at.x + s * 0.22f, at.y), s * 0.8f, s, roofColor, t)
        }
        Sprite.INN -> {
            drawRect(wood, Offset(at.x + s * 0.28f, at.y - s * 1.2f), Size(s * 0.16f, s * 0.5f))             // chimney
            house(at, s * 1.3f, s * 1.1f, roofColor, t)
            drawLine(wood, Offset(at.x - s * 0.65f, at.y - s * 0.62f), Offset(at.x - s * 0.9f, at.y - s * 0.62f), s * 0.05f)
            drawCircle(dusk(Color(0xFFE2BE78), t * 0.3f), s * 0.13f, Offset(at.x - s * 0.9f, at.y - s * 0.46f))  // the sign
        }
        Sprite.TOWER -> {
            drawOval(SHADE, Offset(at.x - s * 0.4f, at.y - s * 0.08f), Size(s * 0.8f, s * 0.2f))
            drawRect(stone, Offset(at.x - s * 0.24f, at.y - s * 1.25f), Size(s * 0.48f, s * 1.25f))
            roof(at.x - s * 0.34f, at.y - s * 1.8f, s * 0.68f, s * 0.58f, dusk(roofColor, t))
            window(at.x - s * 0.08f, at.y - s * 1.0f, s * 0.16f, t); window(at.x - s * 0.08f, at.y - s * 0.55f, s * 0.16f, t)
        }
        Sprite.GATE -> {
            for (dx in listOf(-0.62f, 0.3f)) {
                drawRect(stone, Offset(at.x + s * dx, at.y - s * 1.15f), Size(s * 0.32f, s * 1.15f))
                roof(at.x + s * (dx - 0.05f), at.y - s * 1.5f, s * 0.42f, s * 0.36f, dusk(roofColor, t))
                window(at.x + s * (dx + 0.1f), at.y - s * 0.9f, s * 0.12f, t)
            }
            drawRect(stone, Offset(at.x - s * 0.3f, at.y - s * 0.85f), Size(s * 0.6f, s * 0.85f))
            drawCircle(wood, s * 0.2f, Offset(at.x, at.y - s * 0.45f))                                        // the arch
            drawRect(wood, Offset(at.x - s * 0.2f, at.y - s * 0.45f), Size(s * 0.4f, s * 0.45f))
        }
        Sprite.FOUNTAIN -> {
            cobbles(s * 1.55f, s * 0.9f)
            drawOval(stone, Offset(at.x - s * 0.5f, at.y - s * 0.62f), Size(s, s * 0.6f))
            drawOval(dusk(WATER, t), Offset(at.x - s * 0.38f, at.y - s * 0.55f), Size(s * 0.76f, s * 0.44f))
            drawRect(stone, Offset(at.x - s * 0.05f, at.y - s * 0.85f), Size(s * 0.1f, s * 0.5f))
            drawCircle(dusk(WATER, t), s * 0.1f, Offset(at.x, at.y - s * 0.87f))
        }
        Sprite.STALLS -> {
            cobbles(s * 1.3f, s * 0.75f)
            listOf(-0.78f, 0.1f).forEachIndexed { i, dx ->
                drawRect(wood, Offset(at.x + s * dx, at.y - s * 0.45f), Size(s * 0.66f, s * 0.35f))                       // the counter
                drawRect(dusk(ROOFS[Math.floorMod(seed + i, ROOFS.size)], t), Offset(at.x + s * (dx - 0.05f), at.y - s * 0.8f), Size(s * 0.76f, s * 0.22f))
                drawRect(dusk(WALL, t), Offset(at.x + s * (dx + 0.22f), at.y - s * 0.8f), Size(s * 0.2f, s * 0.22f))      // a stripe in the awning
            }
        }
        Sprite.TREES -> listOf(-0.7f to -0.25f, 0f to -0.5f, 0.65f to -0.2f, -0.3f to 0.05f, 0.35f to 0.1f)
            .forEach { (dx, dy) -> tree(Offset(at.x + s * dx, at.y + s * (dy - 0.3f)), s * 0.36f, t) }
        Sprite.WATER -> {
            drawOval(dusk(WATER, t), Offset(at.x - s * 1.1f, at.y - s * 0.8f), Size(s * 2.2f, s * 1.1f))
            drawOval(Color.White.copy(alpha = 0.25f * (1f - t)), Offset(at.x - s * 0.6f, at.y - s * 0.55f), Size(s * 0.7f, s * 0.14f))
            drawRect(wood, Offset(at.x - s * 0.12f, at.y - s * 0.25f), Size(s * 0.24f, s * 0.5f))             // a jetty
        }
        Sprite.HALL -> {
            drawOval(SHADE, Offset(at.x - s * 0.85f, at.y - s * 0.08f), Size(s * 1.7f, s * 0.2f))
            drawRect(dusk(WALL, t), Offset(at.x - s * 0.7f, at.y - s * 0.7f), Size(s * 1.4f, s * 0.7f))
            roof(at.x - s * 0.8f, at.y - s * 1.05f, s * 1.6f, s * 0.38f, dusk(roofColor, t))
            for (i in 0..3) drawRect(stone, Offset(at.x - s * 0.6f + i * s * 0.37f, at.y - s * 0.66f), Size(s * 0.1f, s * 0.66f))
            window(at.x - s * 0.38f, at.y - s * 0.5f, s * 0.14f, t); window(at.x + s * 0.24f, at.y - s * 0.5f, s * 0.14f, t)
        }
    }
    // Lantern light around anything with windows once it gets dark.
    if (t > 0.15f && kind != Sprite.TREES && kind != Sprite.WATER) {
        val c = Offset(at.x, at.y - s * 0.4f)
        drawCircle(Brush.radialGradient(listOf(GLOW.copy(alpha = 0.28f * t), Color.Transparent), c, s * 1.7f), s * 1.7f, c)
    }
}

/** How far a point is from the road between two places (all in 0..1 map units). */
private fun nearRoad(d: Offset, a: Place, b: Place): Float {
    val vx = b.x - a.x; val vy = b.y - a.y
    val k = (((d.x - a.x) * vx + (d.y - a.y) * vy) / (vx * vx + vy * vy).coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
    return hypot(d.x - (a.x + k * vx), d.y - (a.y + k * vy))
}

private class Slot(val f: Figure, val x: Dp, val y: Dp)

/**
 * A town from above. [figures] stand in rows in front of the place they're at and walk when it changes.
 * [badge] puts a small count on a place ("2" tables); [onPlace] makes the places tappable.
 */
@Composable
fun TownScene(
    plan: TownPlan, figures: List<Figure>, modifier: Modifier = Modifier, picked: String? = null, compact: Boolean = false,
    badge: (Place) -> String? = { null }, onPlace: ((Place) -> Unit)? = null, onFigure: (Figure) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val now = rememberNow()
    val t = remember(now) { java.util.Calendar.getInstance().let { Town.night(it.get(java.util.Calendar.HOUR_OF_DAY) + it.get(java.util.Calendar.MINUTE) / 60f) } }
    val avatar = if (compact) 26.dp else 34.dp
    val lot = if (compact) 24.dp else 34.dp
    // Trees where nothing else is: the same ones every time for the same town.
    val decor = remember(plan.id) {
        val r = kotlin.random.Random(plan.id.hashCode())
        List(70) { Offset(r.nextFloat(), 0.04f + r.nextFloat() * 0.94f) }.filter { d ->
            plan.places.none { p -> hypot(d.x - p.x, d.y - p.y) < 0.17f } && plan.roads.none { (a, b) -> nearRoad(d, a, b) < 0.05f }
        }.take(28).sortedBy { it.y }
    }
    BoxWithConstraints(modifier.clip(MaterialTheme.shapes.large).border(1.dp, cs.outlineVariant, MaterialTheme.shapes.large)) {
        val w = maxWidth; val h = maxHeight
        Canvas(Modifier.fillMaxSize()) {
            val s = lot.toPx()
            drawRect(Brush.verticalGradient(listOf(dusk(GRASS_FAR, t), dusk(GRASS, t))))
            // Paths: a darker edge under a lighter middle.
            for ((width, color) in listOf(s * 0.44f to dusk(PATH_EDGE, t), s * 0.32f to dusk(PATH, t)))
                plan.roads.forEach { (a, b) -> drawLine(color, Offset(a.x * size.width, a.y * size.height), Offset(b.x * size.width, b.y * size.height), strokeWidth = width, cap = StrokeCap.Round) }
            decor.forEach { d -> tree(Offset(d.x * size.width, d.y * size.height), s * (0.2f + (d.x * 7f % 1f) * 0.1f), t) }
            plan.places.sortedBy { it.y }.forEach { p -> sprite(spriteOf(p), Offset(p.x * size.width, p.y * size.height), s, p.id.hashCode(), t) }
        }
        // Places: a name under each, a tap target over the building.
        plan.places.forEach { p ->
            val here = figures.count { it.place == p.id }
            Box(Modifier.offset(w * p.x - 62.dp, h * p.y - lot * 1.5f).size(124.dp, lot * 1.5f + 15.dp)
                .then(if (onPlace != null) Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = p.name) { onPlace(p) } else Modifier)) {
                if (!compact || here > 0) Text(p.name, Modifier.align(Alignment.BottomCenter).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.42f)).padding(horizontal = 5.dp),
                    style = MaterialTheme.typography.labelSmall, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                badge(p)?.let { b ->
                    Text(b, Modifier.align(Alignment.TopEnd).clip(CircleShape).background(cs.primary).padding(horizontal = 6.dp), style = MaterialTheme.typography.labelSmall, color = cs.onPrimary)
                }
            }
        }
        // People stand in rows in front of their place: you first, then friends, so they are never the ones left out.
        val perRow = if (compact) 5 else 4
        val most = perRow * 2
        val slots = remember(plan, figures, w, h, compact) {
            buildList {
                plan.places.forEach { p ->
                    val here = figures.filter { it.place == p.id }.sortedBy { it.kind.ordinal }.take(most)
                    here.forEachIndexed { i, f ->
                        val row = i / perRow
                        val inRow = min(perRow, here.size - row * perRow)
                        add(Slot(f, w * p.x + avatar * 0.88f * (i % perRow - (inRow - 1) / 2f), h * p.y + (if (compact) 5.dp else 17.dp) + avatar * 0.62f * row))
                    }
                }
            }
        }
        slots.forEach { s -> key(s.f.id) {   // the walk follows the person, not the slot
            val x by animateDpAsState(s.x, spring(stiffness = 35f), label = "x")
            val y by animateDpAsState(s.y, spring(stiffness = 35f), label = "y")
            FigureToken(s.f, avatar, picked == s.f.id, Modifier.offset(x - avatar / 2, y).zIndex(if (s.f.kind == Figure.Kind.ME) 2f else if (s.f.buddy != null) 1f else 0f)) { onFigure(s.f) }
        } }
        plan.places.forEach { p ->
            val more = figures.count { it.place == p.id } - most
            if (more > 0) Text("+$more", Modifier.offset(w * p.x + avatar * 1.9f, h * p.y + avatar).clip(CircleShape).background(cs.surface).padding(horizontal = 6.dp),
                style = MaterialTheme.typography.labelSmall)
        }
        // What someone says floats over their head, growing upwards from a box without height.
        slots.filter { !it.f.says.isNullOrBlank() }.forEach { s -> key("says" + s.f.id) {
            Box(Modifier.offset((s.x - 78.dp).coerceIn(4.dp, (w - 160.dp).coerceAtLeast(4.dp)), s.y - 3.dp).width(156.dp).height(0.dp), contentAlignment = Alignment.BottomCenter) {
                Surface(Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true), shape = RoundedCornerShape(12.dp), color = cs.surface, shadowElevation = 3.dp) {
                    Text(s.f.says.orEmpty(), Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        } }
    }
}

@Composable
private fun FigureToken(f: Figure, size: Dp, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val me = f.kind == Figure.Kind.ME
    val ring = when { picked || me -> cs.primary; f.kind == Figure.Kind.FRIEND -> cs.tertiary; f.kind == Figure.Kind.FOLK -> cs.outline; else -> cs.surface }
    val fill = when (f.kind) {
        Figure.Kind.ME -> cs.primaryContainer
        Figure.Kind.FOLK -> cs.surfaceContainerHighest
        Figure.Kind.COMPANION -> cs.secondaryContainer
        else -> cs.tertiaryContainer
    }
    Box(modifier.semantics(mergeDescendants = true) { contentDescription = f.name + if (f.about.isNotBlank()) " · " + f.about else "" }) {
        Box(Modifier.size(size).clip(CircleShape).background(fill).border(if (me || picked) 2.5.dp else 1.5.dp, ring, CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            if (f.character != null) CharacterAvatar(f.character, size) else Text(f.face.ifBlank { f.name.take(1).uppercase() }, fontSize = (size.value * 0.5f).sp)
        }
        // The companion walking with a player: a smaller face at their side.
        if (!f.buddy.isNullOrBlank()) Box(Modifier.align(Alignment.BottomEnd).offset(size * 0.32f, size * 0.12f).size(size * 0.6f).clip(CircleShape)
            .background(cs.secondaryContainer).border(1.dp, cs.surface, CircleShape), contentAlignment = Alignment.Center) { Text(f.buddy, fontSize = (size.value * 0.3f).sp) }
    }
}

/**
 * Your own town: the companions at the place they are right now, walking when they move. Every few seconds
 * another one shows what they're doing, so the town never stands still.
 */
@Composable
fun TownMap(map: TownPlan, spots: List<Spot>, picked: String?, onPick: (String) -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    var turn by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(4_500); turn++ } }
    val out = spots.filter { it.place != null }
    val figures = out.mapIndexed { i, s ->
        Figure(s.c.id, s.c.name, s.place!!.id, Figure.Kind.COMPANION, character = s.c, about = s.line(),
            says = if (picked == s.c.id || (picked == null && turn % (out.size + 1) == i)) s.doing else null)
    }
    TownScene(map, figures, modifier, picked, compact, onFigure = { onPick(it.id) })
}
