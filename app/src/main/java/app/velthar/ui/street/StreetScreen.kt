package app.velthar.ui.street

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.velthar.data.tr
import app.velthar.ui.CharacterAvatar
import app.velthar.ui.Figure
import app.velthar.ui.Gap
import app.velthar.ui.OnImage
import app.velthar.ui.Room
import app.velthar.ui.Site
import app.velthar.ui.WITH_ME
import app.velthar.ui.WalkStick
import app.velthar.ui.Walker
import app.velthar.ui.paintInline
import app.velthar.ui.rememberNight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10

/** Tests have no graphics chip: they put their own picture here. */
internal var streetStandIn: (@Composable (Ground, Frame?) -> Unit)? = null

/** How far down the page reaches that lies over the scene, in pixels: names and words come out from under it. There is only ever one such page. */
internal object Covered { var px by mutableIntStateOf(0) }

/** Told with the id of the owner when you stroke somebody's animal. */
internal val LocalStroked = androidx.compose.runtime.staticCompositionLocalOf<(String) -> Unit> { {} }

/**
 * A town in third person: you from behind, the thumb on the left walks (all the way: run), a finger anywhere else looks
 * around, two fingers move the camera closer or away. The same sites, roads and people as on the map.
 */
@Composable
internal fun StreetScreen(
    sites: List<Site>, roads: List<Pair<Offset, Offset>>, figures: List<Figure>, world: String, walker: Walker, walls: Rect?, modifier: Modifier = Modifier, skin: Skin = Skin.REAL, sound: Boolean = false,
    onSite: (Site) -> Unit, place: String = "Velthar", onFigure: (Figure) -> Unit,
) {
    // A new house or a light that goes on means a new town; people alone do not.
    val street by produceState<Street?>(null, sites, roads, world) {
        val was = value
        value = withContext(if (paintInline) kotlin.coroutines.EmptyCoroutineContext else Dispatchers.Default) { Street(StreetTown(sites, roads, world, walls)) }.also { s -> s.climate = Climate.of(world, System.currentTimeMillis());
            if (was != null && was.town.world == world) { s.yaw = was.yaw; s.pitch = was.pitch; s.zoom = was.zoom; s.enter(Offset(was.x, was.z)); s.facing = was.facing; s.time = was.time }
            else { val home = s.town.stand("me") ?: s.town.stand("gate"); val at = walker.at?.let(Street::toStreet) ?: home?.front ?: Offset.Zero; s.begin = at; s.enter(at, walker.yaw ?: if (home != null && !home.open) home.yaw + Math.PI.toFloat() else 0f) }
        }
    }
    ThirdPerson(street, sites, figures, walker, modifier, skin, null, sound, place, onSite, onFigure, world = world)
}

/** Can this phone draw the world from within? */
internal fun near3d(ctx: Context) = streetStandIn != null || (ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).deviceConfigurationInfo.reqGlEsVersion >= 0x30000

private fun airOf(town: Ground, sky: Climate?, world: String) = if (town is RingTown) RingTown.weather(sky, java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.TUESDAY) else sky ?: Climate.of(world, System.currentTimeMillis())

/** The inside of a house or a place under the open sky, from behind your own shoulder. [things]: furniture you can use and its label ([RoomTown]). */
@Composable
internal fun RoomStreet(room: Room, seed: Int, world: String, figures: List<Figure>, things: Map<String, String>, modifier: Modifier = Modifier, skin: Skin = Skin.REAL, sound: Boolean = false, onExit: () -> Unit, onThing: (String) -> Unit, onFigure: (Figure) -> Unit, feast: Boolean = false, playing: Boolean = false, place: String = "Velthar", hour: Float? = null, sky: Climate? = null, at: Offset? = null, call: (() -> Unit)? = null, spin: (() -> Float)? = null, film: app.velthar.ui.Reel? = null) {
    val walker = remember(room, seed) { Walker() }
    val street by produceState<Street?>(null, room, seed, world, things, feast) {
        val was = value
        value = withContext(if (paintInline) kotlin.coroutines.EmptyCoroutineContext else Dispatchers.Default) { val r: Ground = if (room.indoors) RoomTown(room, Math.floorMod(seed, 9973), world, things, tr("Hinaus", "Outside")) else if (world == "winzig") TinyTown(room == Room.GARDEN, seed, tr("Weiter", "Onwards")) else if (world == "sternfahrt" && room == Room.GARDEN) RingTown(seed, tr("Weiter", "Onwards")) else PlaceTown(room, Math.floorMod(seed, 9973), world, tr("Weiter", "Onwards"), feast); Street(r).also { s -> s.climate = airOf(r, sky, world)
            val o = at ?: (r as? RoomTown)?.start ?: (r as? TinyTown)?.start ?: (r as? RingTown)?.start ?: (r as PlaceTown).start; s.begin = o; if (call != null) s.callAt(o, spin != null) else if (was == null) s.enter(o, 0f) else { s.yaw = was.yaw; s.pitch = was.pitch; s.zoom = was.zoom; s.enter(Offset(was.x, was.z)); s.facing = was.facing; s.time = was.time } } }
    }
    LaunchedEffect(street, sky?.rain, sky?.flakes) { val s = street; if (sky != null && s != null) s.climate = airOf(s.town, sky, world) }
    ThirdPerson(street, street?.town?.stands?.map { it.site }.orEmpty(), figures, walker, modifier, skin, room, sound, place, hour = hour, playing = playing, onSite = { if (it.id == RoomTown.EXIT) onExit() else onThing(it.id) }, onFigure = onFigure, call = call, spin = spin, world = world, film = film)
}

@Composable
private fun ThirdPerson(street: Street?, sites: List<Site>, figures: List<Figure>, walker: Walker, modifier: Modifier, skin: Skin, room: Room?, sound: Boolean, place: String, onSite: (Site) -> Unit, onFigure: (Figure) -> Unit, hour: Float? = null, playing: Boolean = false, call: (() -> Unit)? = null, spin: (() -> Float)? = null, world: String = "velthar", title: String = place, film: app.velthar.ui.Reel? = null) {
    var photo by remember { mutableStateOf(photoAtOnce) }
    val look by rememberUpdatedState(skin)
    val cs = MaterialTheme.colorScheme
    val night = rememberNight().let { rememberUpdatedState(hour ?: it) }
    var tags by remember { mutableStateOf(emptyList<Tag>()) }
    var talk by remember { mutableStateOf<Figure?>(null) }
    var door by remember { mutableStateOf<Site?>(null) }
    val stroked = LocalStroked.current; var remark by remember { mutableStateOf<Pair<String, String>?>(null) }; var strokes by remember { mutableIntStateOf(0) }
    LaunchedEffect(remark) { if (remark != null) { kotlinx.coroutines.delay(5_000); remark = null } }
    var animal by remember { mutableStateOf<Pair<Person, String?>?>(null) }
    val ctx = LocalContext.current
    val able = remember { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).deviceConfigurationInfo.reqGlEsVersion >= 0x30000 }
    var broken by remember { mutableStateOf(!able && streetStandIn == null) }
    var drawn by remember { mutableIntStateOf(0) }           // only for the stand-in
    var ready by remember { mutableStateOf(streetStandIn != null) }
    val renderer = remember { StreetRenderer({ ready = it }) { broken = true } }
    if (!paintInline) LaunchedEffect(Unit) { withContext(Dispatchers.Default) { repeat(Cast.COUNT) { Cast.mesh(it) } } }      // so that nobody new makes a picture late
    // While a picture is taken, the scene lies above everything the screen puts over it.
    BoxWithConstraints(modifier.zIndex(if (photo) 9f else 0f).background(Color(0xFF101626))) {
        val density = LocalDensity.current; val wide = constraints.maxWidth.toFloat(); val high = constraints.maxHeight.toFloat()
        val s = street; val letters = density.fontScale.coerceAtLeast(1f); s?.broad = 411f * density.density / wide * letters; s?.high = (840f * density.density / high * letters).coerceAtLeast(1f)
        // Beside a game the picture can become very low: then it is only a picture, the names are in the list below.
        val low = playing && high < 320f * density.density
        LaunchedEffect(s, figures) { val new = figures.mapNotNull { it.character }.filterNot(Tones::known); if (new.isNotEmpty()) { if (paintInline) Tones.learn(ctx, new) else withContext(Dispatchers.IO) { Tones.learn(ctx, new) } }; s?.populate(figures) }
        // Whoever is being read aloud talks as long as their voice does; while the narrator reads, nobody moves their lips.
        val read = if (app.velthar.ai.Speech.speaking && !app.velthar.ai.Speech.paused) (app.velthar.ai.Speech.by ?: app.velthar.ai.Speech.solo).orEmpty() else null
        if (film == null) LaunchedEffect(s, figures, read) { s?.voice = read?.let { n -> figures.firstOrNull { f -> n.isNotEmpty() && (n.equals(f.character?.name, true) || n.equals(f.name, true) || n.equals(f.id.removePrefix("npc:"), true)) }?.id.orEmpty() } }
        var view by remember { mutableStateOf<GLSurfaceView?>(null) }
        if (call != null) LaunchedEffect(broken) { if (broken) call() }
        val standIn = streetStandIn
        if (standIn != null) { if (s != null) { drawn; standIn(s.town, renderer.frame) } } else if (able) StreetSurface(renderer, Modifier.fillMaxSize()) { view = it }
        if (sound && s != null) app.velthar.ui.Hear(scapeOf(room, s.town.world, s.climate, night.value, figures.size))
        if (s != null) LaunchedEffect(s, view, sound) {
            if (!paintInline) withContext(Dispatchers.Default) { Figures.COUNT }; renderer.town = s.town; var last = 0L; var n = 0; var feet = (s.phase / Math.PI).toInt()
            while (true) withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceIn(0f, 0.05f); last = now
                s.skin = look; if (spin != null) s.spin = spin(); if (film != null && ready) film.tick(dt, s); s.step(dt, walker.stick); walker.at = s.onMap(); walker.yaw = s.yaw; walker.moving = false
                val f = (s.phase / Math.PI).toInt(); if (f != feet) { feet = f; if (sound) app.velthar.ai.Ambience.step(s.stride > 0.8f) }
                renderer.frame = s.frame(wide / high, night.value); view?.requestRender(); if (standIn != null) drawn++
                if (n++ % 2 == 0) tags = s.tags()
                if (n % 8 == 0) { talk = if (playing) null else s.nearPerson(); door = if (playing) null else s.nearSite(); animal = if (playing) null else s.nearAnimal() }
            }
        }
        if (s == null) LaunchedEffect(view) { while (true) withFrameNanos { view?.requestRender() } }     // the renderer gets ready while the town is still being built
        if (able || standIn != null) Loading(!broken && (s == null || !ready), room, Math.floorMod(place.hashCode(), 97), s?.town?.world ?: world, night.value, title, call != null, Modifier.fillMaxSize().zIndex(8f)) { if (s == null) minOf(renderer.progress, 0.9f) else renderer.progress }
        if (call != null || film != null) return@BoxWithConstraints
        // Looking around.
        Box(Modifier.fillMaxSize().pointerInput(s) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                while (true) {
                    val e = awaitPointerEvent(); if (e.changes.none { it.pressed }) break
                    // The finger on the stick has been used up there; what is left turns the camera.
                    val mine = e.changes.filter { it.pressed && !it.isConsumed }; if (mine.isEmpty()) continue
                    if (mine.size > 1) s?.let { it.zoom = (it.zoom / e.calculateZoom()).coerceIn(2.2f, if (it.town.indoors) 6f else 14f) }
                    val p = if (mine.size > 1) e.calculatePan() else mine[0].position - mine[0].previousPosition
                    s?.turn(p.x / wide * 3.4f, p.y / wide * 2.2f); mine.forEach { if (it.positionChanged()) it.consume() }
                }
            }
        })
        val byId = remember(figures) { figures.associateBy { it.id } }; val places = remember(sites) { sites.associateBy { "@" + it.id } }
        if (!photo && !low) tags.sortedByDescending { it.far }.forEach { t -> key(t.id) {
            val f = byId[t.id]; val site = places[t.id]; val thanks = if (t.id == Street.STROKED) s?.thanks else null
            Column(Modifier.zIndex(if (f?.place == WITH_ME) 1f else 0f).offset { IntOffset((t.x * wide).toInt(), (t.y * high).toInt()) }.graphicsLayer { val k = (1.15f - t.far * 0.022f).coerceIn(0.62f, 1.05f); val half = size.width * k / 2 + 6f; val at = t.x * wide
                // Words stay on the screen as long as whoever says them does.
                translationX = -size.width / 2 + if (at in 0f..wide && half * 2 < wide) at.coerceIn(half, wide - half) - at else 0f; translationY = if (t.y > 0f) (Covered.px - t.y * high - size.height * (1f - k)).coerceIn(-size.height, size.height * 0.6f) else -size.height; alpha = t.alpha; scaleX = k; scaleY = k; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) }
                .clip(RoundedCornerShape(12.dp)).clickable { f?.let(onFigure); site?.let(onSite) }, horizontalAlignment = Alignment.CenterHorizontally) {
                if (f != null) {
                    if (!f.says.isNullOrBlank() && t.far < 9f) Surface(Modifier.widthIn(max = if (f.place == WITH_ME) 210.dp else 150.dp).padding(bottom = 3.dp), shape = RoundedCornerShape(10.dp), color = cs.surface.copy(alpha = 0.92f), contentColor = cs.onSurface) { Text(f.says, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = if (f.place == WITH_ME) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall, maxLines = if (f.place == WITH_ME) 4 else 3, overflow = TextOverflow.Ellipsis) }
                    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(if (f.badge == "❗") Color(0xE6A8501A) else Color.Black.copy(alpha = 0.46f)).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { if (f.character != null) CharacterAvatar(f.character, 26.dp) else if (f.face.isNotBlank()) Text(f.face) else app.velthar.ui.Avatar(f.name, "", f.name, 26.dp) }
                        Spacer(Modifier.width(5.dp)); Text(f.name + (f.badge?.let { " $it" } ?: ""), style = MaterialTheme.typography.labelMedium, color = OnImage, maxLines = 1)
                    }
                } else if (thanks != null) Surface(Modifier.widthIn(max = 220.dp), shape = RoundedCornerShape(12.dp), color = cs.surface.copy(alpha = 0.94f), contentColor = cs.onSurface) { Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) { Text("❤️ $thanks", style = MaterialTheme.typography.labelLarge)
                    // The owner may stand outside the picture, so the words come along.
                    remark?.let { (who, words) -> Text(tr("$who: „$words“", "$who: “$words”"), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, color = cs.primary) } } }
                else if (site != null) Text(site.name + (site.badge?.let { " · $it" } ?: ""), Modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 9.dp, vertical = 3.dp), style = MaterialTheme.typography.labelLarge, color = OnImage, maxLines = 1)
            }
        } }
        if (broken) Column(Modifier.align(Alignment.Center).padding(Gap.page), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(tr("Dieses Handy kann die Straßenansicht leider nicht zeichnen. Der Kartenknopf oben rechts bringt dich zurück.", "This phone can't draw the street view. The map button at the top right takes you back."), color = OnImage, style = MaterialTheme.typography.bodyMedium)
        }
        if (photo && s != null && !broken) { LaunchedEffect(Unit) { walker.stick = Offset.Zero }
            PhotoControls(s, place, { got -> val done = { b: android.graphics.Bitmap -> android.os.Handler(android.os.Looper.getMainLooper()).post { got(b) }; Unit }; renderer.shot = done; view?.requestRender() }) { photo = false }
            return@BoxWithConstraints }
        if (low) return@BoxWithConstraints
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(190.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.34f)))))
        WalkStick(walker, Modifier.align(Alignment.BottomStart).padding(start = Gap.page, bottom = 28.dp))
        Column(Modifier.align(Alignment.BottomEnd).padding(end = Gap.page, bottom = 32.dp).widthIn(max = 210.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            if (s != null && !broken) FilledTonalIconButton({ photo = true }, Modifier.size(48.dp)) { Icon(Icons.Default.PhotoCamera, tr("Foto machen", "Take a picture")) }
            animal?.let { (a, name) -> FilledTonalButton({ walker.stick = Offset.Zero; animal = null; remark = null; s?.stroke(a); s?.ownerOf(a)?.let { o -> o.character?.let { c -> app.velthar.game.PetCare.line(c, strokes++)?.let { remark = o.name to it }; stroked(c.id) } } }, Modifier.heightIn(min = 52.dp)) { Icon(Icons.Default.Pets, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(name?.let { tr("$it streicheln", "Pet $it") } ?: tr("Streicheln", "Pet"), maxLines = 1, overflow = TextOverflow.Ellipsis) } }
            talk?.let { f -> FilledTonalButton({ walker.stick = Offset.Zero; onFigure(f) }, Modifier.heightIn(min = 52.dp)) { Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
            door?.let { d -> Button({ walker.stick = Offset.Zero; onSite(d) }, Modifier.heightIn(min = 52.dp)) { Icon(if (d.id == RoomTown.EXIT) Icons.AutoMirrored.Filled.Logout else Icons.AutoMirrored.Filled.Login, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
        }
    }
}

@Composable
private fun StreetSurface(renderer: StreetRenderer, modifier: Modifier, onView: (GLSurfaceView) -> Unit) {
    var view by remember { mutableStateOf<GLSurfaceView?>(null) }
    AndroidView({ ctx: Context -> GLSurfaceView(ctx).apply { setEGLContextClientVersion(3); setEGLConfigChooser(Smooth()); preserveEGLContextOnPause = true; setRenderer(renderer); renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY; view = this; onView(this) } }, modifier)
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, view) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_PAUSE) view?.onPause() else if (e == Lifecycle.Event.ON_RESUME) view?.onResume() }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
}

/** A plain window: smooth edges are made in a picture of our own ([StreetRenderer]). */
private class Smooth : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        for (depth in listOf(24, 16)) {
            val want = intArrayOf(EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, depth, EGL10.EGL_RENDERABLE_TYPE, 0x40, EGL10.EGL_NONE)
            val n = IntArray(1); val got = arrayOfNulls<EGLConfig>(1)
            if (egl.eglChooseConfig(display, want, got, 1, n) && n[0] > 0) got[0]?.let { return it }
        }
        error("no OpenGL ES 3")
    }
}

/**
 * Draws a [Frame]: the shadows, the world in the mirror, the world itself with more light than a screen can show, the sky where
 * nothing is, light and smoke; then the mist, the glow, and at last the picture. Phones that cannot keep light in a picture get
 * the world directly, slow ones fewer pixels and in the end no mirror and no mist ([ease]).
 */
internal class StreetRenderer(private val seen: (Boolean) -> Unit = {}, private val failed: () -> Unit) : GLSurfaceView.Renderer {
    @Volatile var town: Ground? = null
    /** How much of the work before the first picture is done, 0 to 1. */
    @Volatile var progress = 0f; private set
    private val todo = ArrayDeque<() -> Unit>(); private var whole0 = 1; private var ready = false
    private fun tell(there: Boolean) { ready = there; android.os.Handler(android.os.Looper.getMainLooper()).post { seen(there) } }
    /** Gets the next finished picture, once. */
    @Volatile var shot: ((android.graphics.Bitmap) -> Unit)? = null
    @Volatile var frame: Frame? = null
    private class Shape(val vao: Int, val buffer: Int, val count: Int, val indexed: Boolean = false)
    private class Program(val id: Int) { val at = HashMap<String, Int>() }
    /** A picture to draw into, or the window (0). */
    private class Target(val buffer: Int, val w: Int, val h: Int, val color: Int = 0, val depth: Int = 0, val stores: List<Int> = emptyList())
    private var shown: Ground? = null
    private val shapes = arrayOfNulls<Shape>(Street.FIGURE + Cast.COUNT)      // 0 the town, 1 toy figures, 2 pets, 3 sails, 4 sprites, 5.. people
    private val programs = HashMap<String, Program>()
    private var shadowMap = 0; private var shadowBuffer = 0; private var w = 1; private var h = 1; private var dead = false
    private var skinA = 0; private var skinB = 0; private var bakeBuffer = 0; private var baked = 0; private var empty = 0; private var hdr = false; private var samples = 0
    private var many: Target? = null; private var whole: Target? = null; private var mirror: Target? = null; private var air: Target? = null; private var glow = emptyList<Target>()
    private var style = 0f; private var ease = 0; private var last = 0L; private var slow = 0f; private var counted = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        shown = null; shapes.fill(null); programs.clear(); dead = false; baked = 0; many = null; whole = null; mirror = null; air = null; glow = emptyList(); last = 0L
        todo.clear(); progress = 0f; tell(false)
        try {
            val can = GLES30.glGetString(GLES30.GL_EXTENSIONS).orEmpty(); hdr = "GL_EXT_color_buffer_half_float" in can || "GL_EXT_color_buffer_float" in can
            Shaders.ALL.forEach { (name, src) -> if (hdr || name in DIRECT) todo += { programs[name] = program(src.first, src.second) } }
            todo += { shapes[Street.TOY] = upload(Builder.toy()); shapes[Street.SAILS] = upload(Builder.sails()) }; repeat(Shaders.LAYERS) { todo += ::bake }; whole0 = todo.size + 6
            shadowMap = texture(GLES30.GL_TEXTURE_2D, GLES30.GL_LINEAR); GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_DEPTH_COMPONENT24, SIZE, SIZE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_MODE, GLES30.GL_COMPARE_REF_TO_TEXTURE); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_FUNC, GLES30.GL_LEQUAL)
            val id = IntArray(1); GLES30.glGenFramebuffers(1, id, 0); shadowBuffer = id[0]; GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowBuffer); GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowMap, 0); GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
            check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) { "no shadow map" }
            fun skin() = texture(GLES30.GL_TEXTURE_2D_ARRAY, GLES30.GL_LINEAR).also { GLES30.glTexStorage3D(GLES30.GL_TEXTURE_2D_ARRAY, 10, GLES30.GL_RGBA8, Shaders.TEXELS, Shaders.TEXELS, Shaders.LAYERS); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR); for (k in listOf(GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_TEXTURE_WRAP_T)) GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, k, GLES30.GL_REPEAT); if ("GL_EXT_texture_filter_anisotropic" in can) GLES30.glTexParameterf(GLES30.GL_TEXTURE_2D_ARRAY, 0x84FE, 4f) }
            skinA = skin(); skinB = skin(); GLES30.glGenFramebuffers(1, id, 0); bakeBuffer = id[0]
            empty = texture(GLES30.GL_TEXTURE_2D, GLES30.GL_LINEAR); GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_RGBA8, 1, 1); GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, 1, 1, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4))
            if (hdr) { GLES30.glGetInternalformativ(GLES30.GL_RENDERBUFFER, GLES30.GL_RGBA16F, GLES30.GL_SAMPLES, 1, id, 0); samples = id[0].coerceIn(0, 4) }
        } catch (e: Exception) { gone(e) }
    }
    private fun gone(e: Exception) { android.util.Log.e("Street", "cannot draw", e); dead = true; android.os.Handler(android.os.Looper.getMainLooper()).post(failed) }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { w = width; h = height; if (!dead) size() }

    private fun texture(kind: Int, filter: Int): Int { val id = IntArray(1); GLES30.glGenTextures(1, id, 0); GLES30.glActiveTexture(GLES30.GL_TEXTURE0); GLES30.glBindTexture(kind, id[0]); for ((k, v) in listOf(GLES30.GL_TEXTURE_MIN_FILTER to filter, GLES30.GL_TEXTURE_MAG_FILTER to filter, GLES30.GL_TEXTURE_WRAP_S to GLES30.GL_CLAMP_TO_EDGE, GLES30.GL_TEXTURE_WRAP_T to GLES30.GL_CLAMP_TO_EDGE)) GLES30.glTexParameteri(kind, k, v); return id[0] }
    private fun target(w: Int, h: Int, depth: Boolean, samples: Int = 0): Target {
        val id = IntArray(1); GLES30.glGenFramebuffers(1, id, 0); val buffer = id[0]; GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, buffer)
        val made = if (samples > 0) { val r = IntArray(2); GLES30.glGenRenderbuffers(2, r, 0)
            for ((i, f) in listOf(GLES30.GL_RGBA16F to GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_DEPTH_COMPONENT24 to GLES30.GL_DEPTH_ATTACHMENT).withIndex()) { GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, r[i]); GLES30.glRenderbufferStorageMultisample(GLES30.GL_RENDERBUFFER, samples, f.first, w, h); GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, f.second, GLES30.GL_RENDERBUFFER, r[i]) }
            Target(buffer, w, h, stores = r.toList())
        } else { val c = texture(GLES30.GL_TEXTURE_2D, GLES30.GL_LINEAR); GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_RGBA16F, w, h); GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, c, 0)
            val d = if (depth) texture(GLES30.GL_TEXTURE_2D, GLES30.GL_NEAREST).also { GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_DEPTH_COMPONENT24, w, h); GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, it, 0) } else 0
            Target(buffer, w, h, c, d) }
        check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) { "no picture to draw into" }; return made
    }
    private fun drop(t: Target?) { if (t == null) return; GLES30.glDeleteFramebuffers(1, intArrayOf(t.buffer), 0); GLES30.glDeleteTextures(2, intArrayOf(t.color, t.depth), 0); if (t.stores.isNotEmpty()) GLES30.glDeleteRenderbuffers(t.stores.size, t.stores.toIntArray(), 0) }
    /** Makes the pictures in between, as large as this phone can take. */
    private fun size() {
        (glow + listOf(many, whole, mirror, air)).forEach(::drop); many = null; whole = null; mirror = null; air = null; glow = emptyList(); if (!hdr) return
        try {
            val dots = style > 2.5f; val k = minOf(1f, (if (dots) Shaders.DOTS.toFloat() else listOf(1900f, 1500f, 1200f, 960f)[ease.coerceAtMost(3)]) / maxOf(w, h)); val a = (w * k).toInt().coerceAtLeast(8); val b = (h * k).toInt().coerceAtLeast(8); val n = if (dots) 0 else if (ease > 2) minOf(samples, 2) else samples
            whole = target(a, b, true); if (n > 1) many = target(a, b, true, n); mirror = target(a / 2, b / 2, true); air = target(a / 2, b / 2, false); glow = (1..5).map { target((a shr it).coerceAtLeast(2), (b shr it).coerceAtLeast(2), false) }
        } catch (e: Exception) { android.util.Log.w("Street", "drawing directly", e); (glow + listOf(many, whole, mirror, air)).forEach(::drop); many = null; whole = null; mirror = null; air = null; glow = emptyList(); hdr = false }
    }
    /** Too slow for a while: fewer pixels, later no mirror, no mist. */
    private fun watch() {
        val now = System.nanoTime(); val dt = (now - last) / 1e6f; last = now; if (dt > 400f) { counted = 0; slow = 0f; return }
        slow += dt; if (++counted == 50) { if (counted * 27f < slow && ease < 5) { ease++; if (hdr) size() }; counted = 0; slow = 0f }
    }
    private fun bind(unit: Int, id: Int, kind: Int = GLES30.GL_TEXTURE_2D) { GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit); GLES30.glBindTexture(kind, id) }
    private fun into(t: Target?) { GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, t?.buffer ?: 0); GLES30.glViewport(0, 0, t?.w ?: w, t?.h ?: h) }
    /** One triangle over the whole picture. */
    private fun over(name: String, f: Frame?, sizeOf: Target?, vararg more: Pair<String, FloatArray>) { val p = programs[name]!!; if (f != null) use(p, f) else GLES30.glUseProgram(p.id); if (sizeOf != null) set(p, "uSize", floatArrayOf(1f / sizeOf.w, 1f / sizeOf.h, 0f, 0f)); more.forEach { set(p, it.first, it.second) }; GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3) }

    private fun bake() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bakeBuffer); GLES30.glViewport(0, 0, Shaders.TEXELS, Shaders.TEXELS); GLES30.glDisable(GLES30.GL_DEPTH_TEST); GLES30.glDisable(GLES30.GL_BLEND); GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glFramebufferTextureLayer(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, skinA, 0, baked); GLES30.glFramebufferTextureLayer(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT1, skinB, 0, baked); GLES30.glDrawBuffers(2, intArrayOf(GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_COLOR_ATTACHMENT1), 0)
        GLES30.glBindVertexArray(shapes[Street.SAILS]!!.vao); over("bake", null, null, "uLayer" to floatArrayOf(baked.toFloat()))
        if (++baked == Shaders.LAYERS) for (s in listOf(skinA, skinB)) { bind(1, s, GLES30.GL_TEXTURE_2D_ARRAY); GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D_ARRAY) }
    }

    override fun onDrawFrame(gl: GL10?) {
        into(null); GLES30.glClearColor(0.06f, 0.09f, 0.15f, 1f); GLES30.glDepthMask(true); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val t = town; val f = frame; if (dead) return
        if (todo.isNotEmpty()) {                                                         // the work before the first picture, a little with every frame
            try { val from = System.nanoTime(); do todo.removeFirst()() while (todo.isNotEmpty() && System.nanoTime() - from < 10_000_000L) } catch (e: Exception) { gone(e) }
            progress = 1f - (todo.size + 6f) / whole0; return }
        if (t == null || f == null) return
        if (shown !== t) { for (i in listOf(0, 4)) shapes[i]?.let { GLES30.glDeleteVertexArrays(1, intArrayOf(it.vao), 0); GLES30.glDeleteBuffers(1, intArrayOf(it.buffer), 0) }; shapes[0] = place(t.mesh); shapes[4] = upload(if (t.indoors) t.sprites else t.sprites + Climate.drops); shown = t; last = 0L; if (!ready) { progress = 1f - 4f / whole0; return } }
        if (!ready) { val from = System.nanoTime(); f.pieces.filter { shapes[it.mesh] == null }.forEach { if (System.nanoTime() - from < 12_000_000L) shape(it.mesh) else return } }
        f.uniforms["uStyle"]!![0].let { if (it != style) { val was = style; style = it; if (hdr && (it > 2.5f) != (was > 2.5f)) size() } }
        watch(); val rich = hdr && whole != null; val solid = programs["town"]!!
        GLES30.glEnable(GLES30.GL_DEPTH_TEST); GLES30.glDepthFunc(GLES30.GL_LEQUAL); GLES30.glDisable(GLES30.GL_BLEND); GLES30.glDisable(GLES30.GL_CULL_FACE)
        bind(0, 0); bind(1, skinA, GLES30.GL_TEXTURE_2D_ARRAY); bind(2, skinB, GLES30.GL_TEXTURE_2D_ARRAY); bind(3, empty)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowBuffer); GLES30.glViewport(0, 0, SIZE, SIZE); GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL); GLES30.glPolygonOffset(1.5f, 3f); world(programs["shadow"]!!, f, seen = "uLightVP"); GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL); bind(0, shadowMap)
        val light = floatArrayOf(if (rich) 1f else 0f); val glass = f.mirror?.takeIf { rich && ease < 4 }
        if (glass != null) { into(mirror); GLES30.glClearColor(0f, 0f, 0f, 0f); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT); world(solid, f, glass + mapOf("uHdr" to light, "uSize" to FloatArray(4))); bind(3, mirror!!.color) }
        val main = if (rich) many ?: whole else null; into(main); val mw = main?.w ?: w; val mh = main?.h ?: h; GLES30.glClearColor(0f, 0f, 0f, 1f); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        world(solid, f, mapOf("uHdr" to light, "uSize" to floatArrayOf(1f / mw, 1f / mh, if (glass != null) 1f else 0f, 0f)))
        GLES30.glBindVertexArray(shapes[4]!!.vao); over("sky", f, null, "uHdr" to light)
        GLES30.glEnable(GLES30.GL_BLEND); GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA); GLES30.glDepthMask(false); val sprite = programs["sprite"]!!; use(sprite, f); set(sprite, "uHdr", light); GLES30.glColorMask(true, true, true, false); draw(4); GLES30.glColorMask(true, true, true, true); GLES30.glDepthMask(true); GLES30.glDisable(GLES30.GL_BLEND)
        if (rich) finish(f)
        GLES30.glBindVertexArray(0); if (!ready) { progress = 1f; tell(true) }
        shot?.let { give -> shot = null; into(null); GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 4); val px = java.nio.IntBuffer.allocate(w * h); GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, px)
            give(picture(px.array(), w, h)) }
    }
    /** From light to picture. */
    private fun finish(f: Frame) {
        val all = whole!!; many?.let { m -> GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, m.buffer); GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, all.buffer); GLES30.glBlitFramebuffer(0, 0, m.w, m.h, 0, 0, all.w, all.h, GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT, GLES30.GL_NEAREST)
            GLES30.glInvalidateFramebuffer(GLES30.GL_READ_FRAMEBUFFER, 2, intArrayOf(GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_DEPTH_ATTACHMENT), 0) }
        GLES30.glDisable(GLES30.GL_DEPTH_TEST); GLES30.glBindVertexArray(shapes[4]!!.vao); bind(7, all.depth); val mist = air!!
        into(mist); if (ease < 5) over("air", f, mist) else { GLES30.glClearColor(0f, 0f, 0f, 1f); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT) }
        glow.forEachIndexed { i, g -> val from = if (i == 0) all else glow[i - 1]; bind(4, from.color); into(g); over("down", null, from, "uFirst" to floatArrayOf(if (i == 0) 1f else 0f)) }
        GLES30.glEnable(GLES30.GL_BLEND); GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE); for (i in glow.size - 1 downTo 1) { bind(4, glow[i].color); into(glow[i - 1]); over("up", null, glow[i]) }; GLES30.glDisable(GLES30.GL_BLEND)
        bind(4, all.color); bind(5, mist.color); bind(6, glow[0].color); into(null); over("final", f, mist)
        for (i in 3..7) bind(i, 0)
    }

    /** The town, without the tiles that [vp] doesn't show; neighbours go in one stroke. */
    private fun ground(vp: FloatArray) {
        val all = shown?.tiles.orEmpty(); if (all.isEmpty()) return draw(0); val s = shapes[0] ?: return; GLES30.glBindVertexArray(s.vao); var from = -1; var to = 0
        for (t in all) if (t.seen(vp)) { if (t.first != to || from < 0) { if (from >= 0) GLES30.glDrawArrays(GLES30.GL_TRIANGLES, from, to - from); from = t.first }; to = t.first + t.count }
        if (from >= 0) GLES30.glDrawArrays(GLES30.GL_TRIANGLES, from, to - from)
    }
    private fun world(p: Program, f: Frame, more: Map<String, FloatArray> = emptyMap(), seen: String = "uVP") {
        use(p, f); more.forEach { (k, v) -> set(p, k, v) }; set(p, "uModel", ONE); set(p, "uAnim", STILL); set(p, "uPose", STILL); set(p, "uCloth", WHITE); set(p, "uHair", WHITE); set(p, "uSkin", WHITE)
        // Houses show only their outsides; in the mirror left and right are changed round.
        if (seen == "uVP") { GLES30.glEnable(GLES30.GL_CULL_FACE); GLES30.glFrontFace(if ("uVP" in more) GLES30.GL_CW else GLES30.GL_CCW) }
        ground(more[seen] ?: f.uniforms[seen]!!); GLES30.glDisable(GLES30.GL_CULL_FACE); GLES30.glFrontFace(GLES30.GL_CCW)
        var stood: FloatArray? = null
        for (q in f.pieces) { if (q.bones != null && q.bones !== stood) { stood = q.bones; set(p, "uBone", q.bones) }; set(p, "uModel", q.model); set(p, "uAnim", q.anim); set(p, "uPose", q.pose); set(p, "uCloth", q.cloth); set(p, "uHair", q.hair); set(p, "uSkin", q.skin); draw(q.mesh) }
    }
    private fun shape(i: Int) = shapes[i] ?: if (i >= Street.FIGURE) upload(Cast.mesh(i - Street.FIGURE), Cast.index(i - Street.FIGURE)).also { shapes[i] = it } else null
    private fun draw(i: Int) { val s = shape(i) ?: return; if (s.count == 0) return; GLES30.glBindVertexArray(s.vao); if (s.indexed) GLES30.glDrawElements(GLES30.GL_TRIANGLES, s.count, GLES30.GL_UNSIGNED_SHORT, 0) else GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, s.count) }
    private fun use(p: Program, f: Frame) { GLES30.glUseProgram(p.id); f.uniforms.forEach { (k, v) -> set(p, k, v) } }
    private fun set(p: Program, name: String, v: FloatArray) {
        val at = p.at.getOrPut(name) { GLES30.glGetUniformLocation(p.id, name) }; if (at < 0) return
        when { name == "uBone" -> GLES30.glUniform4fv(at, Figures.BONES * 3, v, 0); name == "uLampPos" -> GLES30.glUniform4fv(at, Shaders.LAMPS, v, 0); name == "uLampCol" -> GLES30.glUniform3fv(at, Shaders.LAMPS, v, 0); v.size == 16 -> GLES30.glUniformMatrix4fv(at, 1, false, v, 0); v.size == 4 -> GLES30.glUniform4fv(at, 1, v, 0); v.size == 3 -> GLES30.glUniform3fv(at, 1, v, 0); else -> GLES30.glUniform1f(at, v[0]) }
    }
    /** The town itself, packed. */
    private fun place(a: FloatArray): Shape {
        val v = IntArray(1); val b = IntArray(1); GLES30.glGenVertexArrays(1, v, 0); GLES30.glGenBuffers(1, b, 0); GLES30.glBindVertexArray(v[0]); GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, b[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, a.size / Mesh.STRIDE * Packed.BYTES, Packed.of(a), GLES30.GL_STATIC_DRAW); repeat(5) { GLES30.glEnableVertexAttribArray(it) }; val s = Packed.BYTES
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, s, 0); GLES30.glVertexAttribPointer(1, 4, GLES30.GL_INT_2_10_10_10_REV, true, s, 12); GLES30.glVertexAttribPointer(2, 3, GLES30.GL_UNSIGNED_BYTE, true, s, 16); GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, s, 20); GLES30.glVertexAttribPointer(4, 1, GLES30.GL_UNSIGNED_BYTE, false, s, 19)
        GLES30.glBindVertexArray(0); return Shape(v[0], b[0], a.size / Mesh.STRIDE)
    }
    private fun upload(a: FloatArray, order: ShortArray? = null): Shape {
        val v = IntArray(1); val b = IntArray(1); GLES30.glGenVertexArrays(1, v, 0); GLES30.glGenBuffers(1, b, 0); GLES30.glBindVertexArray(v[0]); GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, b[0])
        val data = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(a); data.position(0); GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, a.size * 4, data, GLES30.GL_STATIC_DRAW)
        var o = 0; intArrayOf(3, 3, 3, 2, 1).forEachIndexed { i, n -> GLES30.glEnableVertexAttribArray(i); GLES30.glVertexAttribPointer(i, n, GLES30.GL_FLOAT, false, Mesh.STRIDE * 4, o); o += n * 4 }
        if (order != null) { val e = IntArray(1); GLES30.glGenBuffers(1, e, 0); GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, e[0]); val list = ByteBuffer.allocateDirect(order.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().put(order); list.position(0); GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, order.size * 2, list, GLES30.GL_STATIC_DRAW) }
        GLES30.glBindVertexArray(0); return Shape(v[0], b[0], order?.size ?: (a.size / Mesh.STRIDE), order != null)
    }
    private fun program(vertex: String, fragment: String): Program {
        fun one(kind: Int, src: String): Int { val s = GLES30.glCreateShader(kind); GLES30.glShaderSource(s, src); GLES30.glCompileShader(s); val ok = IntArray(1); GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0); check(ok[0] != 0) { GLES30.glGetShaderInfoLog(s) }; return s }
        val p = GLES30.glCreateProgram(); GLES30.glAttachShader(p, one(GLES30.GL_VERTEX_SHADER, vertex)); GLES30.glAttachShader(p, one(GLES30.GL_FRAGMENT_SHADER, fragment)); GLES30.glLinkProgram(p)
        val ok = IntArray(1); GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0); check(ok[0] != 0) { GLES30.glGetProgramInfoLog(p) }; GLES30.glUseProgram(p); UNITS.forEach { (n, u) -> GLES30.glGetUniformLocation(p, n).let { if (it >= 0) GLES30.glUniform1i(it, u) } }; return Program(p)
    }
    private companion object { const val SIZE = 2048; val DIRECT = setOf("shadow", "town", "sky", "sprite", "bake"); val UNITS = mapOf("uShadow" to 0, "uSkinA" to 1, "uSkinB" to 2, "uMirror" to 3, "uTex" to 4, "uAir" to 5, "uGlow" to 6, "uDepth" to 7); val ONE = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f); val STILL = FloatArray(4); val WHITE = floatArrayOf(1f, 1f, 1f) }
}

/** What the graphics chip hands over (bottom row first, red and blue the other way round, any alpha) as a picture. */
internal fun picture(px: IntArray, w: Int, h: Int): android.graphics.Bitmap { val out = IntArray(w * h)
    for (y in 0 until h) for (x in 0 until w) { val c = px[(h - 1 - y) * w + x]; out[y * w + x] = (0xFF shl 24) or (c and 0xFF shl 16) or (c and 0xFF00) or (c shr 16 and 0xFF) }
    return android.graphics.Bitmap.createBitmap(out, w, h, android.graphics.Bitmap.Config.ARGB_8888) }
