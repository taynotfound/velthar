package app.velthar.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.data.Character
import app.velthar.game.LifeMap as TownPlan

/*
 * The "Living world" pieces every screen shares: portraits as windows, the live dot, the town map,
 * quiet notices, book covers and the screen header.
 */

/** Text that sits on a picture (portrait, cover): the same warm white in light and dark mode. */
val OnImage = Color(0xFFF7F1E6)
val OnImageDim = Color(0xFFF7F1E6).copy(alpha = 0.8f)

/** Dark fade at the bottom of a picture so the words on it stay readable. */
val ImageScrim = Brush.verticalGradient(0.3f to Color.Transparent, 0.62f to Color.Black.copy(alpha = 0.45f), 1f to Color.Black.copy(alpha = 0.9f))

/** The portrait (or a painted fallback with their emoji) filling whatever box it's in, face kept in frame. */
@Composable
fun PortraitFill(c: Character, modifier: Modifier = Modifier, maxPx: Int = 640) {
    val key = c.fromTemplate ?: c.id
    val img = rememberStoredImage(c.portrait ?: app.velthar.ai.Portraits.forTemplate(c.fromTemplate), maxPx)
    Box(modifier.background(artBrush(visualSeed(key))), contentAlignment = Alignment.Center) {
        if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -0.5f))
        else Text(c.emoji.ifBlank { c.name.take(1).uppercase() }, fontSize = 44.sp)
    }
}

/** A window onto a companion: portrait full-bleed, words on a fade at the bottom. */
@Composable
fun PortraitWindow(c: Character, modifier: Modifier, onClick: (() -> Unit)? = null, clickLabel: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.clip(MaterialTheme.shapes.large).then(if (onClick != null) Modifier.clickable(onClickLabel = clickLabel, onClick = onClick) else Modifier)) {
        PortraitFill(c, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(ImageScrim))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(Gap.m), content = content)
    }
}

/** "Right now": a softly breathing dot in the colour of life on the map. */
@Composable
fun LiveDot(color: Color = MaterialTheme.colorScheme.tertiary, size: Dp = 8.dp) {
    val t = rememberInfiniteTransition(label = "live")
    val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a")
    Box(Modifier.size(size).graphicsLayer { alpha = a }.clip(CircleShape).background(color))
}

/** Overlapping round portraits: who is together. */
@Composable
fun AvatarStack(people: List<Character>, size: Dp = 28.dp, ring: Color = MaterialTheme.colorScheme.surface) {
    Row(horizontalArrangement = Arrangement.spacedBy(-(size / 3))) {
        people.take(4).forEach { Box(Modifier.size(size).border(2.dp, ring, CircleShape).padding(2.dp)) { CharacterAvatar(it, size - 4.dp) } }
    }
}

/** Screen title for the tabs and hubs: big Fraunces, one quiet line under it, actions on the right. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = Gap.page, end = Gap.m, top = Gap.xl, bottom = Gap.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.displaySmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/**
 * Something that wants a moment of your attention, said quietly: tinted round icon, two lines, a chevron.
 * [tone] colours the icon only, so a screen full of notices doesn't turn into coloured blocks.
 */
@Composable
fun NoticeRow(icon: ImageVector, title: String, text: String?, tone: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = 64.dp), shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.padding(horizontal = Gap.l, vertical = Gap.m), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(tone.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(22.dp), tint = tone)
            }
            Spacer(Modifier.width(Gap.m))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (text != null) Text(text, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
        }
    }
}

/** Cloth colours for book covers: objects in the world, so the same by day and by night. */
private val COVER_CLOTH = listOf(0xFF5A1E28, 0xFF1F3B33, 0xFF1E2B47, 0xFF3E2648, 0xFF5C3E14, 0xFF2F3B1E, 0xFF15343F).map { Color(it) }
private val GILT = Color(0xFFE2BE78)

fun coverCloth(seed: Int) = COVER_CLOTH[seed % COVER_CLOTH.size]

/** A story as a book: cloth cover, darker spine, a gilt frame, the title set in the middle. */
@Composable
fun BookCover(seed: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val cloth = coverCloth(seed)
    val shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp)
    Box(modifier.clip(shape).background(Brush.linearGradient(listOf(cloth, lerpColor(cloth, Color.Black, 0.35f))))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        // Spine: a darker band on the left with a light crease next to it.
        Box(Modifier.fillMaxHeight().width(12.dp).background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.1f)))))
        Box(Modifier.padding(start = 12.dp).fillMaxHeight().width(1.dp).background(Color.White.copy(alpha = 0.12f)))
        Column(Modifier.matchParentSize().padding(start = 22.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)
            .border(1.dp, GILT.copy(alpha = 0.55f), RoundedCornerShape(4.dp)).padding(Gap.m),
            horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

/** The gilt colour of the book covers, for their small type. */
val Gilt get() = GILT

private fun lerpColor(a: Color, b: Color, t: Float) = Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f)

/**
 * The town seen from above: roads, places, and the companions standing at the place they are right now
 * (walking there when they move). Shared by the map screen and the live map on the start page.
 */
@Composable
fun TownMap(map: TownPlan, spots: List<Spot>, picked: String?, onPick: (String) -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val avatar = if (compact) 28.dp else 34.dp
    BoxWithConstraints(modifier.clip(MaterialTheme.shapes.large).background(cs.surfaceContainerLow)
        .border(1.dp, cs.outlineVariant, MaterialTheme.shapes.large)) {
        val w = maxWidth; val h = maxHeight
        val road = cs.outline.copy(alpha = 0.45f)
        val glow = cs.tertiary.copy(alpha = 0.10f)
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(size.width * 0.5f, size.height * 0.55f), radius = size.maxDimension * 0.7f))
            map.roads.forEach { (a, b) ->
                drawLine(road, Offset(a.x * size.width, a.y * size.height), Offset(b.x * size.width, b.y * size.height),
                    strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
            }
        }
        map.places.forEach { p ->
            val here = spots.count { it.place == p }
            val medal = if (compact) 30.dp else 40.dp
            Column(Modifier.offset(w * p.x - 38.dp, h * p.y - medal / 2).width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(medal).clip(CircleShape).background(if (here > 0) cs.tertiaryContainer else cs.surfaceContainerHighest)
                    .border(1.dp, if (here >= 2) cs.tertiary else cs.outlineVariant, CircleShape), contentAlignment = Alignment.Center) {
                    Text(p.emoji, fontSize = if (compact) 15.sp else 20.sp)
                }
                if (!compact || here > 0) Text(p.name, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = if (here > 0) cs.onSurface else cs.onSurfaceVariant)
            }
        }
        // Companions stand next to their place (fanned out when several meet) and walk there when they move.
        spots.filter { it.place != null }.groupBy { it.place!! }.forEach { (p, here) ->
            val side = if (p.x > 0.7f) -1 else 1   // near the right edge they fan out to the left
            here.forEachIndexed { i, s -> key(s.c.id) {   // the animation follows the person, not the slot
                val x by animateDpAsState(w * p.x + (side * (14 + i * (avatar.value * 0.65f).toInt())).dp, spring(stiffness = 60f), label = "x")
                val y by animateDpAsState(h * p.y - avatar - 6.dp + ((i % 2) * 8).dp, spring(stiffness = 60f), label = "y")
                Box(Modifier.offset(x - avatar / 2, y).size(avatar).clip(CircleShape)
                    .border(2.dp, if (picked == s.c.id) cs.primary else cs.surface, CircleShape)
                    .semantics { contentDescription = s.c.name + " · " + s.line() }
                    .clickable { onPick(s.c.id) }) { CharacterAvatar(s.c, avatar) }
            } }
        }
    }
}
