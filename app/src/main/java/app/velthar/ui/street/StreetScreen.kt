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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/**
 * A town in third person: you from behind, the thumb on the left walks (all the way: run), a finger anywhere else looks
 * around, two fingers move the camera closer or away. The same sites, roads and people as on the map.
 */
@Composable
internal fun StreetScreen(
    sites: List<Site>, roads: List<Pair<Offset, Offset>>, figures: List<Figure>, world: String, walker: Walker, walls: Rect?, modifier: Modifier = Modifier,
    onSite: (Site) -> Unit, onFigure: (Figure) -> Unit,
) {
    // A new house or a light that goes on means a new town; people alone do not.
    val street by produceState<Street?>(null, sites, roads, world) {
        val was = value
        value = withContext(if (paintInline) kotlin.coroutines.EmptyCoroutineContext else Dispatchers.Default) { Street(StreetTown(sites, roads, world, walls)) }.also { s ->
            if (was != null && was.town.world == world) { s.yaw = was.yaw; s.pitch = was.pitch; s.zoom = was.zoom; s.enter(Offset(was.x, was.z)); s.facing = was.facing; s.time = was.time }
            else { val home = s.town.stand("me") ?: s.town.stand("gate"); val at = walker.at?.let(Street::toStreet) ?: home?.front ?: Offset.Zero; s.enter(at, walker.yaw ?: if (home != null && !home.open) home.yaw + Math.PI.toFloat() else 0f) }
        }
    }
    ThirdPerson(street, sites, figures, walker, modifier, onSite, onFigure)
}

/** The inside of a house or a place under the open sky, from behind your own shoulder. [things]: furniture you can use and its label ([RoomTown]). */
@Composable
internal fun RoomStreet(room: Room, seed: Int, world: String, figures: List<Figure>, things: Map<String, String>, modifier: Modifier = Modifier, onExit: () -> Unit, onThing: (String) -> Unit, onFigure: (Figure) -> Unit) {
    val walker = remember(room, seed) { Walker() }
    val street by produceState<Street?>(null, room, seed, world, things) {
        val was = value
        value = withContext(if (paintInline) kotlin.coroutines.EmptyCoroutineContext else Dispatchers.Default) { val r: Ground = if (room.indoors) RoomTown(room, Math.floorMod(seed, 9973), world, things, tr("Hinaus", "Outside")) else PlaceTown(room, Math.floorMod(seed, 9973), world, tr("Weiter", "Onwards")); Street(r).also { s ->
            if (was == null) s.enter((r as? RoomTown)?.start ?: (r as PlaceTown).start, 0f) else { s.yaw = was.yaw; s.pitch = was.pitch; s.zoom = was.zoom; s.enter(Offset(was.x, was.z)); s.facing = was.facing; s.time = was.time } } }
    }
    ThirdPerson(street, street?.town?.stands?.map { it.site }.orEmpty(), figures, walker, modifier, { if (it.id == RoomTown.EXIT) onExit() else onThing(it.id) }, onFigure)
}

@Composable
private fun ThirdPerson(street: Street?, sites: List<Site>, figures: List<Figure>, walker: Walker, modifier: Modifier, onSite: (Site) -> Unit, onFigure: (Figure) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val night = rememberUpdatedState(rememberNight())
    var tags by remember { mutableStateOf(emptyList<Tag>()) }
    var talk by remember { mutableStateOf<Figure?>(null) }
    var door by remember { mutableStateOf<Site?>(null) }
    val ctx = LocalContext.current
    val able = remember { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).deviceConfigurationInfo.reqGlEsVersion >= 0x30000 }
    var broken by remember { mutableStateOf(!able && streetStandIn == null) }
    var drawn by remember { mutableIntStateOf(0) }           // only for the stand-in
    val renderer = remember { StreetRenderer { broken = true } }
    if (!paintInline) LaunchedEffect(Unit) { withContext(Dispatchers.Default) { repeat(PersonMesh.COUNT) { PersonMesh.of(it) } } }      // so that nobody new makes a picture late
    BoxWithConstraints(modifier.background(Color(0xFF101626))) {
        val density = LocalDensity.current; val wide = constraints.maxWidth.toFloat(); val high = constraints.maxHeight.toFloat()
        val s = street
        LaunchedEffect(s, figures) { s?.populate(figures) }
        var view by remember { mutableStateOf<GLSurfaceView?>(null) }
        val standIn = streetStandIn
        if (standIn != null) { if (s != null) { drawn; standIn(s.town, renderer.frame) } } else if (able) StreetSurface(renderer, Modifier.fillMaxSize()) { view = it }
        if (s != null) LaunchedEffect(s, view) {
            renderer.town = s.town; var last = 0L; var n = 0
            while (true) withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceIn(0f, 0.05f); last = now
                s.step(dt, walker.stick); walker.at = s.onMap(); walker.yaw = s.yaw; walker.moving = false
                renderer.frame = s.frame(wide / high, night.value); view?.requestRender(); if (standIn != null) drawn++
                if (n++ % 2 == 0) tags = s.tags()
                if (n % 8 == 0) { talk = s.nearPerson(); door = s.nearSite() }
            }
        }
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
        tags.sortedByDescending { it.far }.forEach { t -> key(t.id) {
            val f = byId[t.id]; val site = places[t.id]
            Column(Modifier.offset { IntOffset((t.x * wide).toInt(), (t.y * high).toInt()) }.graphicsLayer { translationX = -size.width / 2; translationY = -size.height; alpha = t.alpha; val k = (1.15f - t.far * 0.022f).coerceIn(0.62f, 1.05f); scaleX = k; scaleY = k; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) }
                .clip(RoundedCornerShape(12.dp)).clickable { f?.let(onFigure); site?.let(onSite) }, horizontalAlignment = Alignment.CenterHorizontally) {
                if (f != null) {
                    if (!f.says.isNullOrBlank() && t.far < 9f) Surface(Modifier.widthIn(max = 150.dp).padding(bottom = 3.dp), shape = RoundedCornerShape(10.dp), color = cs.surface.copy(alpha = 0.92f)) { Text(f.says, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.46f)).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { if (f.character != null) CharacterAvatar(f.character, 26.dp) else Text(f.face.ifBlank { f.name.take(1) }) }
                        Spacer(Modifier.width(5.dp)); Text(f.name + (f.badge?.let { " $it" } ?: ""), style = MaterialTheme.typography.labelMedium, color = OnImage, maxLines = 1)
                    }
                } else if (site != null) Text(site.name + (site.badge?.let { " · $it" } ?: ""), Modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 9.dp, vertical = 3.dp), style = MaterialTheme.typography.labelLarge, color = OnImage, maxLines = 1)
            }
        } }
        if (s == null || broken) Column(Modifier.align(Alignment.Center).padding(Gap.page), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!broken) CircularProgressIndicator()
            Text(if (broken) tr("Dieses Handy kann die Straßenansicht leider nicht zeichnen. Der Kartenknopf oben rechts bringt dich zurück.", "This phone can't draw the street view. The map button at the top right takes you back.")
                else tr("Die Stadt wird aufgebaut …", "Building the town …"), Modifier.padding(top = Gap.m), color = OnImage, style = MaterialTheme.typography.bodyMedium)
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(190.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.34f)))))
        WalkStick(walker, Modifier.align(Alignment.BottomStart).padding(start = Gap.page, bottom = 28.dp))
        Column(Modifier.align(Alignment.BottomEnd).padding(end = Gap.page, bottom = 32.dp).widthIn(max = 210.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Gap.s)) {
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

/** Four samples per pixel if the phone has them, else none. */
private class Smooth : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        for (samples in listOf(4, 2, 0)) for (depth in listOf(24, 16)) {
            val want = intArrayOf(EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, depth, EGL10.EGL_RENDERABLE_TYPE, 0x40, EGL10.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL10.EGL_SAMPLES, samples, EGL10.EGL_NONE)
            val n = IntArray(1); val got = arrayOfNulls<EGLConfig>(1)
            if (egl.eglChooseConfig(display, want, got, 1, n) && n[0] > 0) got[0]?.let { return it }
        }
        error("no OpenGL ES 3")
    }
}

/** Draws a [Frame]: the shadows first, then the town and its people, the sky where nothing is, and at last light and smoke. */
internal class StreetRenderer(private val failed: () -> Unit) : GLSurfaceView.Renderer {
    @Volatile var town: Ground? = null
    @Volatile var frame: Frame? = null
    private class Shape(val vao: Int, val buffer: Int, val count: Int)
    private class Program(val id: Int) { val at = HashMap<String, Int>() }
    private var shown: Ground? = null
    private val shapes = arrayOfNulls<Shape>(Street.PEOPLE + PersonMesh.COUNT)      // 0 the town, 2 pets, 3 sails, 4 sprites, 10.. people
    private var shadow: Program? = null; private var solid: Program? = null; private var sky: Program? = null; private var sprite: Program? = null
    private var shadowMap = 0; private var shadowBuffer = 0; private var w = 1; private var h = 1; private var dead = false

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        shown = null; shapes.fill(null); dead = false
        try {
            shadow = program(Shaders.SHADOW_V, Shaders.SHADOW_F); solid = program(Shaders.TOWN_V, Shaders.TOWN_F); sky = program(Shaders.SKY_V, Shaders.SKY_F); sprite = program(Shaders.SPRITE_V, Shaders.SPRITE_F)
            shapes[Street.PET] = upload(Builder.pet()); shapes[Street.SAILS] = upload(Builder.sails())
            val id = IntArray(1); GLES30.glGenTextures(1, id, 0); shadowMap = id[0]; GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowMap); GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_DEPTH_COMPONENT24, SIZE, SIZE)
            for ((k, v) in listOf(GLES30.GL_TEXTURE_COMPARE_MODE to GLES30.GL_COMPARE_REF_TO_TEXTURE, GLES30.GL_TEXTURE_COMPARE_FUNC to GLES30.GL_LEQUAL, GLES30.GL_TEXTURE_MIN_FILTER to GLES30.GL_LINEAR, GLES30.GL_TEXTURE_MAG_FILTER to GLES30.GL_LINEAR, GLES30.GL_TEXTURE_WRAP_S to GLES30.GL_CLAMP_TO_EDGE, GLES30.GL_TEXTURE_WRAP_T to GLES30.GL_CLAMP_TO_EDGE)) GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, k, v)
            GLES30.glGenFramebuffers(1, id, 0); shadowBuffer = id[0]; GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowBuffer); GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowMap, 0); GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
            check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) { "no shadow map" }
        } catch (e: Exception) { android.util.Log.e("Street", "cannot draw", e); dead = true; android.os.Handler(android.os.Looper.getMainLooper()).post(failed) }
    }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { w = width; h = height }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0); GLES30.glViewport(0, 0, w, h); GLES30.glClearColor(0.06f, 0.09f, 0.15f, 1f); GLES30.glDepthMask(true); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val t = town; val f = frame; if (dead || t == null || f == null) return
        if (shown !== t) { for (i in listOf(0, 4)) shapes[i]?.let { GLES30.glDeleteVertexArrays(1, intArrayOf(it.vao), 0); GLES30.glDeleteBuffers(1, intArrayOf(it.buffer), 0) }; shapes[0] = upload(t.mesh); shapes[4] = upload(t.sprites); shown = t }
        GLES30.glEnable(GLES30.GL_DEPTH_TEST); GLES30.glDepthFunc(GLES30.GL_LEQUAL); GLES30.glDisable(GLES30.GL_BLEND); GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowBuffer); GLES30.glViewport(0, 0, SIZE, SIZE); GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0); GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL); GLES30.glPolygonOffset(1.5f, 3f); world(shadow!!, f); GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0); GLES30.glViewport(0, 0, w, h); GLES30.glActiveTexture(GLES30.GL_TEXTURE0); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowMap)
        world(solid!!, f)
        use(sky!!, f); GLES30.glBindVertexArray(shapes[4]!!.vao); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glEnable(GLES30.GL_BLEND); GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA); GLES30.glDepthMask(false); use(sprite!!, f); draw(4); GLES30.glDepthMask(true); GLES30.glBindVertexArray(0)
    }

    private fun world(p: Program, f: Frame) {
        use(p, f); set(p, "uModel", ONE); set(p, "uAnim", STILL); set(p, "uCloth", WHITE); set(p, "uHair", WHITE); set(p, "uSkin", WHITE); draw(0)
        for (q in f.pieces) { set(p, "uModel", q.model); set(p, "uAnim", q.anim); set(p, "uCloth", q.cloth); set(p, "uHair", q.hair); set(p, "uSkin", q.skin); draw(q.mesh) }
    }
    private fun draw(i: Int) { val s = shapes[i] ?: (if (i >= Street.PEOPLE) upload(PersonMesh.of(i - Street.PEOPLE)).also { shapes[i] = it } else return); if (s.count == 0) return; GLES30.glBindVertexArray(s.vao); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, s.count) }
    private fun use(p: Program, f: Frame) { GLES30.glUseProgram(p.id); f.uniforms.forEach { (k, v) -> set(p, k, v) } }
    private fun set(p: Program, name: String, v: FloatArray) {
        val at = p.at.getOrPut(name) { GLES30.glGetUniformLocation(p.id, name) }; if (at < 0) return
        when { name == "uLampPos" -> GLES30.glUniform4fv(at, Shaders.LAMPS, v, 0); name == "uLampCol" -> GLES30.glUniform3fv(at, Shaders.LAMPS, v, 0); v.size == 16 -> GLES30.glUniformMatrix4fv(at, 1, false, v, 0); v.size == 4 -> GLES30.glUniform4fv(at, 1, v, 0); v.size == 3 -> GLES30.glUniform3fv(at, 1, v, 0); else -> GLES30.glUniform1f(at, v[0]) }
    }
    private fun upload(a: FloatArray): Shape {
        val v = IntArray(1); val b = IntArray(1); GLES30.glGenVertexArrays(1, v, 0); GLES30.glGenBuffers(1, b, 0); GLES30.glBindVertexArray(v[0]); GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, b[0])
        val data = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(a); data.position(0); GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, a.size * 4, data, GLES30.GL_STATIC_DRAW)
        var o = 0; intArrayOf(3, 3, 3, 2, 1).forEachIndexed { i, n -> GLES30.glEnableVertexAttribArray(i); GLES30.glVertexAttribPointer(i, n, GLES30.GL_FLOAT, false, Mesh.STRIDE * 4, o); o += n * 4 }
        GLES30.glBindVertexArray(0); return Shape(v[0], b[0], a.size / Mesh.STRIDE)
    }
    private fun program(vertex: String, fragment: String): Program {
        fun one(kind: Int, src: String): Int { val s = GLES30.glCreateShader(kind); GLES30.glShaderSource(s, src); GLES30.glCompileShader(s); val ok = IntArray(1); GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0); check(ok[0] != 0) { GLES30.glGetShaderInfoLog(s) }; return s }
        val p = GLES30.glCreateProgram(); GLES30.glAttachShader(p, one(GLES30.GL_VERTEX_SHADER, vertex)); GLES30.glAttachShader(p, one(GLES30.GL_FRAGMENT_SHADER, fragment)); GLES30.glLinkProgram(p)
        val ok = IntArray(1); GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0); check(ok[0] != 0) { GLES30.glGetProgramInfoLog(p) }; return Program(p)
    }
    private companion object { const val SIZE = 2048; val ONE = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f); val STILL = FloatArray(4); val WHITE = floatArrayOf(1f, 1f, 1f) }
}
