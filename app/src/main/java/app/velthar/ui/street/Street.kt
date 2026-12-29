package app.velthar.ui.street

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import app.velthar.game.Film
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.velthar.game.Build
import app.velthar.ui.Figure
import app.velthar.ui.Look
import app.velthar.ui.NEAR
import app.velthar.ui.Site
import app.velthar.data.kindOf
import app.velthar.ui.WITH_ME
import kotlin.math.PI
import kotlin.math.abs
import app.velthar.data.petOf
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/** Someone in the street. [figure] is null for passers-by. */
internal class Person(val id: String, var x: Float, var z: Float, var yaw: Float, val figure: Figure?, val cloth: Color, val hair: Color, val skin: Color, val hat: Float, val pet: Boolean, val tall: Float, val folk: Folk = Folk.MAN, val extras: List<Extra> = emptyList(), val wide: Float = 1f, val female: Boolean? = null, val beast: Animals.Kind? = null) {
    var phase = Math.floorMod(id.hashCode(), 100) / 10f; var stride = 0f; val home = yaw
    /** What they do when nobody disturbs them, what they do now, and how far they are into it. */
    var y = 0f; var act = Act.NONE; var now = Act.NONE; var into = 0f; var wave = 0f; var greeted = -99f
    fun pose(dt: Float, want: Act) { if (want != now) { into -= dt * 3.2f; if (into <= 0f) { into = 0f; now = want } } else into = (into + dt * 2.6f).coerceAtMost(1f); if (now == Act.NONE) into = 0f }
    /** What they are made of ([Cast]) and how they stand ([Figures.bones]). */
    val number = Math.floorMod((figure?.body ?: figure?.id ?: id).hashCode() * 31 + 7, 9973); val seed = number % 97 / 9.7f; var bones: FloatArray? = null
    val parts by lazy { Cast.marks(Cast.of(folk, extras, folk.female ?: female ?: (number % 2 == 0), number), figure?.character?.let(app.velthar.game.BodyMod::of).orEmpty(), figure?.character?.let(Marks::kit).orEmpty()) }
    val seated get() = act == Act.SIT && up == null
    /** Got up from there to be close to somebody, and goes back to it afterwards. */
    var up: Offset? = null
    /** Their hat reaches out over their shoulders. */
    val brim get() = if (pet) 0f else if (folk == Folk.MAGE || Extra.POINTED in extras || Extra.HAT in extras) 0.28f else 0f
    /** The height of an animal's face. */
    val head get() = (beast?.tall ?: 0.7f) * 0.86f * tall
    /** Seconds they go on talking; new words start it, as long as it takes to say them. */
    var talk = 0f; val words get() = figure?.let { it.talks ?: it.says }?.takeIf { it.isNotBlank() }
    /** What the words around it say they do: a moment long, then they go on talking. */
    var told = Gesture.of(figure?.does); var doing = 0f; var speaks = false
    /** Close to somebody right now: how, and what [Figures.Move] wants to know about the other one. */
    var held: Act? = null; var side = 0f; var rise = 0f; /** They left their place for it and stay where that ended. */ var moved = false; /** What they do was only just said. */ var fresh = true
    fun heard(was: Person?): Person { talk = if (words == null) 0f else if (words == was?.words) was!!.talk else (1.2f + words!!.length * 0.055f).coerceAtMost(9f)
        val same = was != null && was.words == words && was.figure?.does == figure?.does; doing = if (told.act == Act.NONE || pet) 0f else if (same) was!!.doing else if (told.act == Act.BOW) 2.2f else 2.9f
        fresh = !same; if (was != null) { mien = was.mien; held = was.held; side = was.side; rise = was.rise; moved = was.moved; up = was.up; felt = was.felt }; return this }
    /** Their body now: [rest] when there is nothing to do or to say. */
    fun acts(rest: Act): Act = held ?: if (told.act.close) (if (speaks) Act.TALK else rest) else if (doing > 0f) told.act else if (speaks) Act.TALK else if (told.stays) told.act else rest
    /** The face they make and how much of it; it changes over a calm one. */
    var mien = Mien.CALM; var felt = 0f
    fun feel(dt: Float, want: Mien = told.mien) { if (want != mien) { felt -= dt * 4f; if (felt <= 0f) { felt = 0f; mien = want } } else felt = (felt + dt * 3f).coerceAtMost(1f) }
}
/** Where a film looks from and where to; [wide] is the angle of the lens. */
internal class Cam(val eye: FloatArray, val at: FloatArray, val wide: Float, /** Whoever would stand in the way of this shot and steps aside for it. */ val without: Set<String> = emptySet())
/** One thing to draw on top of the town: which mesh, where, in which pose and colours. */
class Piece(val mesh: Int, val model: FloatArray, val anim: FloatArray, val cloth: FloatArray, val hair: FloatArray, val skin: FloatArray, val pose: FloatArray = FloatArray(4), val bones: FloatArray? = null)
/** How the world is drawn; the numbers are the same in [Shaders]. [cost] in coins, once. */
enum class Skin(val emoji: String, private val de: String, private val en: String, private val aboutDe: String, private val aboutEn: String, val cost: Int) {
    REAL("🏰", "Realistisch", "Realistic", "Echtes Licht, Nebel und Spiegelungen", "Real light, mist and reflections", 0),
    TOY("🧸", "Erster Prototyp", "First prototype", "Spielzeugfiguren, wie alles begann", "Toy figures, the way it all began", 60),
    ANIME("🌸", "Anime", "Anime", "Von Hand gezeichnet, wie eine Serie", "Drawn by hand, like a series", 150),
    PIXEL("👾", "Pixel-Art", "Pixel art", "Grobe Pixel und wenige Farben", "Chunky pixels and few colours", 150);
    val title get() = app.velthar.data.tr(de, en); val about get() = app.velthar.data.tr(aboutDe, aboutEn); val key get() = "skin:$name"
    companion object { fun of(name: String) = entries.firstOrNull { it.name == name } ?: REAL }
}
/** What someone does while they stand there; the numbers are the same in [Shaders]. */
enum class Act { NONE, LEAN, SIT, WAVE, CROSSED, TALK, WARM, HIPS, NOD, SHAKE, LAUGH, BOW, POINT, SHRUG, THINK, STROKE, HUG, CUDDLE, HANDS;
    /** Takes two who stand close together. */
    val close get() = this == HUG || this == CUDDLE || this == HANDS }
/** A place to be, which way to look, and what to do there. */
class Spot(val at: Offset, val look: Float, val act: Act? = null) { operator fun component1() = at; operator fun component2() = look; operator fun component3() = act }
/** Everything the graphics chip needs for one picture. Plain numbers, so tests can look at them. */
class Frame(val uniforms: Map<String, FloatArray>, val pieces: List<Piece>) {
    /** The same for the world in the mirror (water, wet stones, a waxed floor), if there is one to see. */
    var mirror: Map<String, FloatArray>? = null
}
/** A name tag: where on the screen (0..1 from the top left) and how far away. */
class Tag(val id: String, val x: Float, val y: Float, val far: Float, val alpha: Float)

/** You in the street: walking, the camera behind you, who is near. No Android and no OpenGL in here. */
internal class Street(val town: Ground) {
    /** For tests: where the companion beside you stands. */
    val crowdForTest: List<Person> get() = people
    val mateAt: Offset? get() = mate?.let { Offset(it.x, it.z) }
    /** A video call: only their face, seen from where [begin] is, and nobody else. */
    var call = false
    /** A film: the camera is led ([Reel]) instead of following you. */
    var film: Cam? = null; var stars = false
    /** A fitting: the whole figure in the picture, turned by [spin]. */
    var fit = false; var spin = 0f; private var far = CALL
    var skin = Skin.REAL; var climate = Climate.CLEAR
    /** The id of whoever is being read aloud right now. */
    var voice: String? = null
    var x = 0f; var z = 0f; var facing = PI.toFloat(); var phase = 0f; var stride = 0f
    var yaw = 0f; var pitch = 0.24f; var zoom = if (town.indoors) 4.3f else 6.2f; private var reach = zoom
    var time = 0f
    var people = listOf<Person>(); private set
    /** The companion who travels with you: keeps a step behind your shoulder, catches up when you run. */
    private var mate: Person? = null; private var mateGo = false; private var mateSays = false
    /** Where they stood before you to tell you something: face to face until you walk on. */
    private var face: Offset? = null
    private val strollers = List(if (town.ways.isEmpty()) 0 else 12) { i -> person("walk$i" + town.world, 0f, 0f, 0f, null) }
    private val cat = town.cat?.let { (o, look) -> val p = town.push(o, 0.2f); val fur = FUR[Math.floorMod((town.bounds.width * 10).toInt() + town.solids.size, FUR.size)]; Person("cat", p.x, p.y, look, null, fur, fur, Animals.Kind.CAT.under(fur), -1f, true, 0.9f, beast = Animals.Kind.CAT) }
    /** The animals of those who are here, each with whom it belongs to. */
    private var pets = listOf<Pair<Person, Person>>(); val petsForTest get() = pets
    /** The animals of the town. */
    val wild = Critter.all(town); private var stroked: Person? = null; private var hand = 0f; private var strokes = 0; private var petNames = mapOf<String, String>()
    /** What the animal did you are stroking, for a moment. */
    var thanks: String? = null; private set
    /** The animal within reach and what it is called, if it lets you. */
    fun nearAnimal(): Pair<Person, String?>? = if (call || hand > 0f || stride > 0.6f) null else (pets.map { it.first } + listOfNotNull(cat) + wild.filter { it.tame }.map { it.body }).map { it to hypot(it.x - x, it.z - z) }.filter { it.second < 1.15f + (it.first.beast?.tall ?: 0.5f) * 0.6f && it.first.y < 0.2f }.minByOrNull { it.second }?.first?.let { it to petNames[it.id] }
    /** Whose animal it is, if anybody's. */
    fun ownerOf(p: Person): Figure? = pets.firstOrNull { it.first === p }?.second?.also { it.talk = 2.6f }?.figure
    fun stroke(p: Person) { stroked = p; hand = 3.4f; thanks = strokeLine(p.beast ?: return, petNames[p.id], strokes++); wild.firstOrNull { it.body === p }?.let { if (p.beast == Animals.Kind.DOG || p.beast == Animals.Kind.CAT) it.friend = 45f } }
    private val sitters = town.seats.take(5).mapIndexed { i, s -> person("sit$i" + town.world, s.at.x, s.at.y, s.look, null).also { it.act = Act.SIT; it.now = Act.SIT; it.into = 1f } }
    private var me: Person = person("me", 0f, 0f, 0f, null)
    /** The photo mode: the pose you hold, and whether you (and who is with you) look into the camera. */
    var photo = false; var pose = Act.NONE; var turned = false
    private var still = 0f                         // seconds since the camera was last turned by hand

    fun enter(o: Offset, look: Float? = null) { val p = town.push(o); x = p.x; z = p.y; if (look != null) {
            // Nobody arrives with the camera squeezed against a wall: of the ways to look, the nearest one with room behind you.
            yaw = (0 until 16).map { look + (if (it % 2 == 0) 1 else -1) * ((it + 1) / 2) * PI.toFloat() / 8 }.let { all -> all.firstOrNull { yaw = it; room() >= zoom * 0.9f } ?: look }
            facing = yaw + PI.toFloat()
        }; reach = room() }
    /** A call to somebody who stands at [o]: the camera is an arm's length away, on the side where nothing hides their face. */
    fun callAt(from: Offset, whole: Boolean = false) { val o = town.push(from); call = true; fit = whole; far = if (whole) FIT else CALL; begin = o; yaw = listOf(0f, 0.5f, -0.5f, 1f, -1f, 1.6f, -1.6f).firstOrNull { a -> listOf(0.6f, 1f).none { k -> val px = o.x + sin(a) * far * k; val pz = o.y + cos(a) * far * k; town.solids.any { it.h > 1.3f && it.holds(px, pz, 0.2f) } } } ?: 0f
        x = o.x + sin(yaw) * far; z = o.y + cos(yaw) * far; facing = yaw + PI.toFloat() }
    fun turn(dx: Float, dy: Float) { yaw -= dx; pitch = (pitch + dy).coerceIn(-0.12f, 1.05f); still = 0f }

    /** Where this visit began; whoever came with you ([NEAR]) stands in a loose half circle ahead of it, one alone a step before you. */
    var begin: Offset? = null
    private fun ahead(i: Int, all: Int): Pair<Offset, Float> { val b = begin ?: Offset(x, z); val (dx, dz) = if (mate != null && begin != null && all > 1) BY_TWO[i % BY_TWO.size] else if (all == 1) 0.95f to -1.9f else listOf(-1.5f to -2.1f, 1.7f to -2.4f, 0.65f to -4.1f, -1.2f to -4.6f, 2.5f to -4.7f, 2.7f to -0.9f, -2.6f to -0.7f)[i % 7]; return Offset(b.x + dx, b.y + dz) to kotlin.math.atan2(-dx + if (i % 2 == 0) 0.5f else -0.5f, -dz - 0.9f) }

    /** A seat in a round ("ring:2/7/2.9": the third of seven, so many metres from the middle), with room left for you; everybody looks inwards. */
    private fun seatIn(place: String): Pair<Offset, Float>? { if (place.startsWith(SEAT)) return place.removePrefix(SEAT).split('/').map { it.toFloat() }.let { (a, b, look) -> Offset(a, b) to look }; if (!place.startsWith(RING)) return null; val (i, n, r) = place.removePrefix(RING).split('/').map { it.toFloat() }; val a = 0.72f + (Mesh.TAU - 1.44f) * (i + 0.5f) / n; return Offset(sin(a) * r, -3f + cos(a) * r) to a + PI.toFloat() }

    /** Who stands where: in front of the door, or round the open place; keeps those who were already there. */
    fun populate(all: List<Figure>) {
        val figures = all.filter { it.place != WITH_ME }
        mate = all.firstOrNull { it.place == WITH_ME }?.let { f -> val was = mate?.takeIf { it.id == f.id }; val o = was?.let { Offset(it.x, it.z) } ?: beside()
            person(f.id, o.x, o.y, facing, f).also { if (was != null) { it.phase = was.phase; it.yaw = was.yaw; it.stride = was.stride; it.now = was.now; it.into = was.into }; it.heard(was) } }
        val old = people.associateBy { it.id }; val taken = mutableListOf<Offset>()
        if (town.spots.isNotEmpty()) { val near = figures.filter { (it.place == NEAR || it.place.startsWith(RING) || it.place.startsWith(SEAT)) && it.kind != Figure.Kind.ME }; val far = figures.filter { it !in near && it.kind != Figure.Kind.ME }; val round = near.mapIndexed { i, f -> if (call) (begin ?: Offset(x, z)) to yaw else seatIn(f.place) ?: ahead(i, near.size) }; val spots = town.spots.filter { s -> round.none { StreetTown.dist(it.first, s.at) < 1.2f } }
            people = (near + far.take(spots.size)).mapIndexed { i, f -> val (o, look, act) = if (i < near.size) Spot(round[i].first, round[i].second) else spots[i - near.size]; val sits = act == Act.SIT && f.pet != true; val p = if (sits || act == Act.LEAN) o else town.push(o); val was = old[f.id]; person(f.id, p.x, p.y, look, f).also { it.act = if (f.pet == true || fit) Act.NONE else act ?: idle(f.id); it.now = it.act; it.into = 1f; it.heard(was); if (was != null) { it.phase = was.phase; it.yaw = was.yaw; it.now = was.now; it.into = was.into } } } }
        else people = figures.filter { it.kind != Figure.Kind.ME }.groupBy { it.place }.flatMap { (site, all) ->
            val s = town.stand(site) ?: return@flatMap emptyList()
            all.mapIndexed { i, f ->
                var o: Offset; var look: Float
                if (s.open && s.site.look != Look.GATE) { val a = 0.5f + i * 2.4f; val r = if (s.site.look == Look.STALLS) 3f else if (s.site.look == Look.FOUNTAIN) 4.4f else 6.9f; o = Offset(s.x + sin(a) * r, s.z + cos(a) * r); look = a + PI.toFloat() * (if (i % 3 == 0) 0f else 1f) }
                else { val c = cos(s.yaw); val n = sin(s.yaw); val u = (if (i % 2 == 0) 1 else -1) * (0.9f + i / 2 * 1.5f); val v = (i % 3) * 0.8f; o = Offset(s.front.x + c * u + n * v, s.front.y - n * u + c * v); look = s.yaw + (if (i % 2 == 0) -0.9f else 0.9f) }
                repeat(6) { o = town.push(o, 0.45f); taken.firstOrNull { StreetTown.dist(it, o) < 1f }?.let { t -> val d = o - t; val l = d.getDistance(); o = if (l < 0.05f) o + Offset(1f, 0.4f) else t + d * (1.1f / l) }
                    // Whoever has just arrived gets room to look around: nobody stands at their shoulder.
                    begin?.let { b -> val d = o - b; val l = d.getDistance(); if (l < 2.6f) o = b + (if (l < 0.05f) Offset(2.7f, 0f) else d * (2.7f / l)) } }; taken += o
                val was = old[f.id]
                if (was != null && StreetTown.dist(Offset(was.x, was.z), o) < 3f) person(f.id, was.x, was.z, look, f).also { it.phase = was.phase; it.yaw = was.yaw } else person(f.id, o.x, o.y, look, f)
            }
        }
        if (town.spots.isEmpty()) people.forEach { if (!it.pet) { it.act = idle(it.id); it.now = it.act; it.into = 1f } }
        people.forEach { p -> old[p.id]?.takeIf { p.moved && !p.seated && StreetTown.dist(Offset(it.x, it.z), Offset(p.x, p.z)) < 6f }?.let { p.x = it.x; p.z = it.z } }
        val known = pets.associateBy { it.first.id }
        pets = if (call) emptyList() else (people + listOfNotNull(mate)).mapNotNull { o -> val pet = o.figure?.character?.takeIf { c -> (!o.pet || o.beast == Animals.Kind.WIGHT) && people.none { it.figure?.character?.ownerId == c.id } }?.petOf ?: return@mapNotNull null; val kind = Animals.named(pet.species) ?: return@mapNotNull null
            val id = "pet:" + o.id; val fur = dressOf(pet.species + " fell").hair ?: kind.fur; val was = known[id]?.first; val side = if (Math.floorMod(id.hashCode(), 2) == 0) 1f else -1f; val at = was?.let { Offset(it.x, it.z) } ?: heel(o, side)
            Person(id, at.x, at.y, was?.yaw ?: o.yaw, null, fur, fur, kind.under(fur), side, true, if (kind == Animals.Kind.BEAR || kind == Animals.Kind.DRAGON) 0.7f else 1f, beast = kind).also { if (was != null) { it.phase = was.phase; it.stride = was.stride; it.into = was.into; it.y = was.y } } to o }
        stroked = stroked?.let { old -> pets.firstOrNull { it.first.id == old.id }?.first ?: old }
        petNames = pets.associate { (p, o) -> p.id to o.figure?.character?.petOf?.name.orEmpty() }.filterValues { it.isNotBlank() }
        hasMate = mate?.pet == false
        val before = me; me = person("me", x, z, facing, figures.firstOrNull { it.kind == Figure.Kind.ME }).also { it.now = before.now; it.into = before.into; it.heard(before) }
    }

    private fun idle(id: String) = listOf(Act.TALK, Act.CROSSED, Act.NONE, Act.TALK, Act.HIPS)[Math.floorMod(id.hashCode() / 3, 5)]

    /** One step of [dt] seconds. [stick]: right and down are positive, 1 is all the way. */
    fun step(dt: Float, stick: Offset) {
        time += dt; still += dt
        val push = stick.getDistance().coerceAtMost(1f)
        if (push > 0.1f) {
            val dx = (cos(yaw) * stick.x + sin(yaw) * stick.y) / push; val dz = (-sin(yaw) * stick.x + cos(yaw) * stick.y) / push
            val v = if (push > 0.86f) RUN else WALK * (0.4f + push * 0.7f)
            val to = town.push(crowd(Offset(x + dx * v * dt, z + dz * v * dt))); val went = hypot(to.x - x, to.y - z); x = to.x; z = to.y
            facing = near(facing, atan2(dx, dz), 11f * dt); phase += went * 2.5f; stride += ((went / dt.coerceAtLeast(1e-3f) / RUN * 1.25f).coerceIn(0f, 1.1f) - stride) * (dt * 9f).coerceAtMost(1f)
            if (still > 1.2f) yaw -= stick.x * push * dt * 1.0f           // the camera swings round behind you in a curve
        } else stride += (0f - stride) * (dt * 10f).coerceAtMost(1f)
        // Whoever is closest turns to you; a whole square that stares at you at once would be eerie.
        val met = people.minByOrNull { hypot(it.x - x, it.z - z) }?.takeIf { hypot(it.x - x, it.z - z) < 3f }
        // Whoever you walk up to waves, one at a time and not every time.
        if (push > 0.1f && people.none { it.wave > 0f }) people.filter { !it.pet && it.figure != null && time - it.greeted > 45f && it.act != Act.SIT && hypot(it.x - x, it.z - z) in 2.6f..6.5f && (it.x - x) * sin(facing) + (it.z - z) * cos(facing) > 0f }.minByOrNull { hypot(it.x - x, it.z - z) }?.let { it.greeted = time; it.wave = 2.1f }
        fun says(p: Person) = (!p.pet || p.beast == Animals.Kind.WIGHT) && (if (voice != null) p.id == voice else p.talk > 0f)
        (people + listOfNotNull(me, mate)).forEach { it.talk -= dt; it.doing -= dt; it.speaks = says(it); if (photo && (it === me || it === mate)) it.feel(dt, if (pose == Act.WAVE || pose == Act.LAUGH || pose == Act.HIPS) Mien.GLAD else it.told.mien) else it.feel(dt) }
        mateSays = mate?.let { it.speaks || it.doing > 0f } == true; val listen = mateSays || voice != null || people.any(::says)   // one speaks, the others listen
        if (push > 0.1f || photo || mate == null || stars) face = null else if (mateSays && face == null && !mate!!.pet) face = listOf(0.72f, -0.72f, 0.1f).map { k -> Offset(x - sin(yaw) * 1.75f + cos(yaw) * k, z - cos(yaw) * 1.75f - sin(yaw) * k) }.firstOrNull { town.free(it, 0.4f) && people.none { p -> hypot(p.x - it.x, p.z - it.y) < 0.8f } }
        face?.let { facing = near(facing, atan2(it.x - x, it.y - z), 3f * dt) }
        people.forEach { p -> p.wave -= dt; p.yaw = near(p.yaw, if (stars && !p.seated && p.act != Act.LEAN && hypot(p.x - x, p.z - z) < 6f) gaze(p) ?: atan2(x - p.x, z - p.z) else if ((p === met || p.speaks || p.doing > 0f) && !p.seated && p.act != Act.LEAN || p.wave > 0f) atan2(x - p.x, z - p.z) + spin else p.home + spin, (if (fit) 9f else 2.6f) * dt); p.pose(dt, if (p.wave > 0.25f) Act.WAVE else if (p.seated || p.act == Act.LEAN) p.act else p.acts(if (p.up != null || listen && p.act == Act.TALK) Act.NONE else p.act)) }
        if (stars) gaze(me)?.let { facing = near(facing, it, 3.2f * dt) }
        if (photo && turned && push <= 0.1f) facing = near(facing, yaw, 7f * dt)
        me.pose(dt, if (photo && push <= 0.1f) pose else if (push <= 0.1f && hand > 0.3f) Act.STROKE else if (push <= 0.1f) me.acts(Act.NONE) else Act.NONE)
        hand -= dt; if (push > 0.1f && hand > 0f) hand = minOf(hand, 0.2f); if (hand <= 0f) { thanks = null; stroked = null }
        // The camera swings to the side, so that you do not hide the animal.
        if (hand > 1f && still > 0.5f) stroked?.let { p -> val a = atan2(x - p.x, z - p.z); yaw = near(yaw, listOf(a - 1.15f, a + 1.15f).minByOrNull { abs(near(0f, it - yaw, PI.toFloat())) }!!, 2f * dt) }
        stroked?.let { p -> facing = near(facing, atan2(p.x - x, p.z - z), 6f * dt); p.yaw = near(p.yaw, atan2(x - p.x, z - p.z), 5f * dt); p.stride += (0f - p.stride) * (dt * 8f).coerceAtMost(1f)
            // Arm's length, nose to hand.
            val d = hypot(p.x - x, p.z - z).coerceAtLeast(0.05f); val want = 0.72f + 0.55f * p.head; if (abs(want - d) > 0.02f && p.y < 0.2f) { val k = (want - d).coerceIn(-dt * 1.3f, dt * 1.3f) / d; val o = town.push(Offset(x - (p.x - x) * k, z - (p.z - z) * k)); x = o.x; z = o.y } }
        wild.forEach { if (it.body !== stroked) it.step(dt, town, Offset(x, z), push > 0.86f) }
        mate?.let { if (!stars) follow(it, dt) else { it.stride += (0f - it.stride) * (dt * 10f).coerceAtMost(1f); it.yaw = near(it.yaw, gaze(it) ?: facing, 2.6f * dt); it.pose(dt, if (it.pet) Act.NONE else it.acts(Act.NONE)) } }; pets.forEach { (p, whose) -> if (p !== stroked) trot(p, whose, dt) }
        strollers.forEachIndexed { i, p ->
            val (a, b) = town.ways[(i * 5 + 1) % town.ways.size]; val len = StreetTown.dist(a, b).coerceAtLeast(1f); val v = 1.15f + i % 3 * 0.2f
            val q = (time * v / len + i * 0.37f) % 2f; val f = if (q < 1f) q else 2f - q; val s = if (q < 1f) 1f else -1f; val u = (b - a) / len
            var o = a + (b - a) * f + Offset(-u.y, u.x) * (s * 1.1f)
            if (hypot(o.x - x, o.y - z) < 0.9f) { val dd = o - Offset(x, z); o = Offset(x, z) + dd * (0.9f / dd.getDistance().coerceAtLeast(0.05f)) }
            o = town.push(o, 0.4f); p.x = o.x; p.z = o.y; p.yaw = near(p.yaw, atan2(u.x * s, u.y * s), 5f * dt); p.phase += v * dt * 3.1f; p.stride = 0.5f
        }
        bind(dt, push > 0.1f)
        val free = room(); reach = if (free < reach) (if (face != null && free > 3.6f) reach + (free - reach) * (dt * 2.5f).coerceAtMost(1f) else free) else (reach + (free - reach) * (dt * 3.5f).coerceAtMost(1f))
    }
    // ---- two who are close
    /** [a] comes to [b]. The way both look ([ya], [yb]), where a stands beside b ([dx], [dz]), and how long it lasts. */
    private class Bond(val a: String, val b: String, val act: Act, val dx: Float, val dz: Float, val ya: Float, val yb: Float, val side: Float, var left: Float, val by: Offset) { var took = 0f; var x = 0f; var z = 0f; var la = 0f; var lb = 0f; var near = false; var off = false }
    private var bond: Bond? = null; val closeForTest get() = bond?.takeIf { it.near }?.let { Triple(it.a, it.b, it.act) }
    /** Whom somebody means who hugs: the one named, "you", or whoever they talk to. */
    private fun meant(p: Person, words: String, before: String?): Person? { val all = (people + listOfNotNull(mate)).filter { it !== p }
        return all.filter { it.figure != null }.firstOrNull { o -> Regex("(?<!\\p{L})" + Regex.escape(o.figure!!.name.trim().substringBefore(' ')) + "(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(words) && o.figure!!.name.length > 1 } ?: (if (p !== me && Regex("\\b(dich|dir|deine[mnr]?|you|your)\\b", RegexOption.IGNORE_CASE).containsMatchIn(words)) star("me") else null) ?: other(p, before).takeIf { it !== p } }
    /** Two come close. [cut]: a film cuts to it, they are nearly there. Those who sit or lean stay where they are, and an animal is stroked instead. */
    private fun embrace(who: Person, whom: Person, act: Act, cut: Boolean, lasts: Float) {
        if (who === whom || listOf(who, whom).any { it.pet || it.seated && cut || it.act == Act.LEAN }) return
        bond?.let { k -> if (setOf(k.a, k.b) == setOf(who.id, whom.id) && k.act == act && !k.off) { k.left = lasts; return }; if (setOf(k.a, k.b) != setOf(who.id, whom.id)) free(k) }
        val b = if (who === me || whom !== me && whom.seated && hypot(who.x - x, who.z - z) < hypot(whom.x - x, whom.z - z)) who else whom; val a = if (b === who) whom else who; star("me"); for (p in listOf(a, b)) if (p.seated) p.up = Offset(p.x, p.z)
        // Whoever sat takes a step away from the seat first.
        val by = b.up?.takeIf { b !== me }?.let { Offset(it.x + sin(b.home) * 0.85f, it.y + cos(b.home) * 0.85f) } ?: Offset(b.x, b.z); val now = atan2(a.x - by.x, a.z - by.y); val turn = PI.toFloat()
        // Seen from the side, so that neither hides the other; side by side they look at you, in a film to where there is room.
        val mine = !stars && (a === me || b === me); val ways = if (act == Act.CUDDLE) (if (mine) listOf(yaw, yaw + 0.5f, yaw - 0.5f, yaw + turn) else listOf(now + turn / 2, now - turn / 2).sortedByDescending { w -> (1..8).count { i -> town.free(Offset(by.x + sin(w) * i * 0.5f, by.y + cos(w) * i * 0.5f), 0.1f) } }) else if (mine) listOf(yaw + turn / 2, yaw - turn / 2).sortedBy { abs(near(0f, it - now, turn)) } + now else listOf(now, now + 0.6f, now - 0.6f, now + turn)
        fun at(w: Float): Pair<Offset, Float> = if (act == Act.CUDDLE) { val s = if (cos(w) * (a.x - b.x) - sin(w) * (a.z - b.z) < 0) -1f else 1f; Offset(cos(w), -sin(w)) * (s * BESIDE) to s } else { val d = if (act == Act.HUG) HUGS else HANDS; val l = if (act == Act.HUG) PAST else 0f; Offset(sin(w) * d + cos(w) * l, cos(w) * d - sin(w) * l) to 1f }
        val w = ways.firstOrNull { val (o, _) = at(it); town.free(Offset(by.x + o.x, by.y + o.y), 0.2f) } ?: ways[0]; val (o, s) = at(w)
        bond = Bond(a.id, b.id, act, o.x, o.y, if (act == Act.CUDDLE) w - s * 0.16f else w + turn, if (act == Act.CUDDLE) w + s * 0.16f else w, s, lasts, by).also { k -> k.la = if (a === me) facing else a.yaw; k.lb = if (b === me) facing else b.yaw; k.x = a.x; k.z = a.z
            if (cut) { val far = hypot(b.x + o.x - a.x, b.z + o.y - a.z); if (far > 0.55f) { val q = 1f - 0.55f / far; k.x += (b.x + o.x - a.x) * q; k.z += (b.z + o.y - a.z) * q }; k.la = k.ya; k.lb = k.yb; put(a, k.x, k.z, k.la); turnTo(b, k.lb) } }
    }
    private fun put(p: Person, px: Float, pz: Float, look: Float) { p.x = px; p.z = pz; if (p === me) { x = px; z = pz }; turnTo(p, look) }
    private fun turnTo(p: Person, look: Float) { p.yaw = look; if (p === me) facing = look }
    private fun free(k: Bond) { for (id in listOf(k.a, k.b)) star(id)?.held = null; if (bond === k) bond = null }
    /** They let go: a step back, and each goes on by themselves. */
    fun part() { bond?.off = true }
    /** For a film that jumps. */
    fun loose() { bond?.let(::free) }
    private fun bind(dt: Float, walks: Boolean) {
        if (call) return
        if (photo && pose.close && bond == null) pose(pose)
        for (p in people + listOfNotNull(star("me"), mate)) if (p.fresh) { p.fresh = false; if (p.told.act.close) meant(p, p.figure?.does.orEmpty(), null)?.let { embrace(p, it, p.told.act, false, if (p.told.act == Act.HUG) 6f else 600f) } else if (p.told.parts && bond?.let { it.a == p.id || it.b == p.id } == true) part() }
        // Back to the seat one got up from.
        for (p in people) p.up?.takeIf { bond?.let { it.a == p.id || it.b == p.id } != true }?.let { s -> val dx = s.x - p.x; val dz = s.y - p.z; val d = hypot(dx, dz); val go = minOf(d, 1.5f * dt); if (d < 0.05f) { p.up = null; p.moved = false; p.x = s.x; p.z = s.y; p.stride = 0f } else { p.x += dx / d * go; p.z += dz / d * go; p.phase += go * 2.5f; p.stride = 0.3f; p.yaw = near(p.yaw, if (d > 0.3f) atan2(dx, dz) else p.home, 12f * dt) } }
        val k = bond ?: return; val a = star(k.a); val b = star(k.b); if (a == null || b == null || walks && (a === me || b === me)) return free(k)
        k.took += dt; if (b !== me) { val ex = k.by.x - b.x; val ez = k.by.y - b.z; val e = hypot(ex, ez); if (e > 0.01f) { val g = minOf(e, 1.2f * dt); b.x += ex / e * g; b.z += ez / e * g; b.phase += g * 2.5f; b.moved = true } }
        if (k.near || k.took > 9f) k.left -= dt; if (k.left <= 0f) k.off = true; val far = if (k.off) 1.05f / hypot(k.dx, k.dz) else 1f
        val tx = b.x + k.dx * far; val tz = b.z + k.dz * far; val dx = tx - k.x; val dz = tz - k.z; val d = hypot(dx, dz); val go = minOf(d, (if (k.off) 0.9f else 1.7f) * dt); val long = d > 0.4f && !k.off
        if (d > 1e-3f) { val o = Offset(k.x + dx / d * go, k.z + dz / d * go).let { if (k.off || d > 0.9f && k.took < 4f) town.push(it, 0.3f) else it }; k.x = o.x; k.z = o.y }
        k.la = near(k.la, if (long) atan2(dx, dz) else k.ya, 7f * dt); k.lb = near(k.lb, k.yb, 5f * dt); put(a, k.x, k.z, k.la); turnTo(b, k.lb); a.moved = true
        val pace = if (d > 0.04f) 0.3f else 0f; if (a === me) { stride += (pace - stride) * (dt * 9f).coerceAtMost(1f); phase += go * 2.5f } else { a.stride += (pace - a.stride) * (dt * 9f).coerceAtMost(1f); a.phase += go * 2.5f }; if (b !== me) b.stride += (0f - b.stride) * (dt * 9f).coerceAtMost(1f)
        k.near = !k.off && d < 0.3f; val lead = if (a.tall >= b.tall) a else b
        for ((p, q) in listOf(a to b, b to a)) { p.held = k.act.takeIf { k.near }; p.side = (if (p === b) k.side else -k.side) * if (p === lead) 2f else 1f; p.rise = (q.tall - p.tall).coerceIn(-0.4f, 0.4f) }
        if (k.off && (d < 0.05f || k.left < -2.5f)) free(k)
    }
    /** Both hold the pose of a photo together. */
    fun pose(act: Act) { val m = mate; pose = act; if (m == null || !act.close) part() else embrace(star("me")!!, m, act, false, 3600f) }
    var hasMate by androidx.compose.runtime.mutableStateOf(false); private set
    /** An animal keeps close to whoever it belongs to, in small runs of its own. */
    private fun heel(o: Person, side: Float): Offset { val c = cos(o.yaw) * side; val n = sin(o.yaw); val k = cos(o.yaw); return town.push(Offset(o.x + c * 0.72f - n * 0.35f, o.z - n * side * 0.72f - k * 0.35f), 0.25f) }
    private fun trot(p: Person, whose: Person, dt: Float) {
        val side = if (whose === mate) (if (hypot(whose.x + cos(whose.yaw) - x, whose.z - sin(whose.yaw) - z) > hypot(whose.x - cos(whose.yaw) - x, whose.z + sin(whose.yaw) - z)) 1f else -1f) else p.hat
        val to = heel(whose, side); val dx = to.x - p.x; val dz = to.y - p.z; val d = hypot(dx, dz); if (d > 13f) { p.x = to.x; p.z = to.y; return }
        if (d > (if (whose === mate) 0.8f else 1.4f)) p.into = 1f else if (d < 0.2f) p.into = 0f; val go = if (p.into > 0f) minOf((d * 4f).coerceIn(0.9f, RUN * 1.25f) * dt, d) else 0f; if (go > 0f && d > 1e-3f) { val o = town.push(crowd(Offset(p.x + dx / d * go, p.z + dz / d * go)), 0.22f); p.x = o.x; p.z = o.y; p.phase += go * 2.5f }
        val fast = go / dt.coerceAtLeast(1e-3f)
        if (p.beast?.flies == true) { p.y += ((if (fast > 1.4f && d > 0.35f) 2.1f else 0f) - p.y) * (dt * (if (fast > 1.4f) 3.5f else 2.6f)).coerceAtMost(1f); p.stride = if (p.y > 0.06f) (0.55f + p.y * 1.2f).coerceAtMost(1f) else if (go > 0f) 0.3f else 0f }      // birds hop, or take off
        else p.stride += ((fast / RUN * 1.25f).coerceIn(0f, 1.1f) - p.stride) * (dt * 8f).coerceAtMost(1f); p.yaw = near(p.yaw, if (go > 0f && d > 0.25f) atan2(dx, dz) else whose.yaw + side * 0.25f, 6f * dt) }
    /** Where they like to walk: to the right of you, a little behind; on the other side when a wall is there. */
    private fun beside(): Offset { face?.let { return it }; val front = photo && turned; val c = cos(facing) * if (front) -1 else 1; val n = sin(facing) * if (front) -1 else 1
        return listOf(-1f, 1f).map { k -> Offset(x + c * k * 0.95f - n * 0.55f, z - n * k * 0.95f - c * 0.55f) }.let { all -> all.firstOrNull { town.free(it, 0.35f) } ?: town.push(all[0], 0.35f) } }
    private fun follow(p: Person, dt: Float) {
        val to = beside(); val dx = to.x - p.x; val dz = to.y - p.z; val d = hypot(dx, dz)
        if (d > 13f) { p.x = to.x; p.z = to.y; return }                                   // lost behind a house: there again
        if (d > 0.7f) mateGo = true else if (d < 0.15f) mateGo = false                     // small steps of yours don't make them shuffle
        val v = if (mateGo) (d * 2.6f).coerceIn(0.8f, RUN * 1.15f) else 0f; val go = minOf(v * dt, d)
        if (go > 0f && d > 1e-3f) {
            var o = Offset(p.x + dx / d * go, p.z + dz / d * go)
            hypot(o.x - x, o.y - z).let { r -> if (r < 0.62f && r > 1e-3f) o = Offset(x + (o.x - x) / r * 0.62f, z + (o.y - z) / r * 0.62f) }
            o = town.push(o, 0.3f); val went = hypot(o.x - p.x, o.y - p.z); p.x = o.x; p.z = o.y
            p.phase += went * 2.5f; p.stride += ((went / dt.coerceAtLeast(1e-3f) / RUN * 1.25f).coerceIn(0f, 1.1f) - p.stride) * (dt * 9f).coerceAtMost(1f)
            p.yaw = near(p.yaw, if (d > 0.4f) atan2(dx, dz) else facing, 9f * dt)
        } else { p.stride += (0f - p.stride) * (dt * 10f).coerceAtMost(1f); p.yaw = near(p.yaw, if (photo && turned) yaw else if (face != null) atan2(x + sin(yaw) * 1.6f - p.x, z + cos(yaw) * 1.6f - p.z) else atan2(x - p.x, z - p.z), 2.2f * dt) }
        p.pose(dt, if (photo && !mateGo && !p.pet) (if (pose == Act.CROSSED) Act.HIPS else pose) else if (!mateGo && !p.pet) p.acts(Act.NONE) else Act.NONE)
    }
    private fun crowd(o: Offset): Offset { var p = o; people.forEach { val d = hypot(p.x - it.x, p.y - it.z); if (d < 0.62f && d > 1e-3f) p = Offset(it.x + (p.x - it.x) / d * 0.62f, it.z + (p.y - it.z) / d * 0.62f) }; return p }
    private fun near(from: Float, to: Float, most: Float): Float { var d = (to - from) % Mesh.TAU; if (d > PI) d -= Mesh.TAU; if (d < -PI) d += Mesh.TAU; return from + d.coerceIn(-most, most) }

    /** The height of the face one looks at in a call. */
    private fun faceY() = people.firstOrNull()?.let { if (fit) (if (it.pet) it.head * 0.8f else 0.99f * it.tall) else if (it.pet) it.head else (if (skin == Skin.TOY) 1.5f else FACE) * it.tall } ?: 1.5f
    // The picture of a call is held by hand: it never stands quite still.
    private fun eyeAt(r: Float) = if (call) floatArrayOf(x + sin(time * 0.6f) * 0.018f, faceY() + (if (fit) 0.45f else 0.07f) + sin(time * 0.83f) * 0.01f, z) else floatArrayOf(x + sin(yaw) * cos(pitch) * r + cos(yaw) * SHOULDER, 1.62f + sin(pitch) * r, z + cos(yaw) * cos(pitch) * r - sin(yaw) * SHOULDER)
    // ---- a film
    /** Who is behind the camera has been noticed: everybody looks there. */
    var seesYou = false
    private var talks: Person? = null; private var heard: Person? = null
    /** Where somebody looks in a film: the one who speaks at whom it is meant for, all others at the one who speaks. */
    private fun gaze(p: Person): Float? = film?.takeIf { seesYou }?.let { atan2(it.eye[0] - (if (p === me) x else p.x), it.eye[2] - (if (p === me) z else p.z)) } ?: (if (p === talks) heard else talks)?.takeIf { it !== p }?.let { val tx = if (it === me) x else it.x; val tz = if (it === me) z else it.z; val px = if (p === me) x else p.x; val pz = if (p === me) z else p.z; atan2(tx - px, tz - pz) }
    private var slim = 0.5f
    private fun star(id: String?): Person? = if (id == "me") me.also { it.x = x; it.z = z; it.yaw = facing } else (people + listOfNotNull(mate)).firstOrNull { it.id == id }
    private fun head(p: Person) = if (p.pet) p.head else FACE * p.tall - (if (p.seated) 0.36f else 0f)
    /** Everybody who takes part: you, whoever came with you, and those close by. */
    private fun cast() = (listOfNotNull(star("me"), mate) + people.filter { hypot(it.x - x, it.z - z) < 6f }.sortedBy { hypot(it.x - x, it.z - z) }.take(5))
    /** Whom [p] talks to: whoever spoke before, else you; you talk to whoever is closest. */
    private fun other(p: Person, before: String?) = star(before)?.takeIf { it !== p } ?: if (p === me) (people.minByOrNull { hypot(it.x - x, it.z - z) } ?: mate) else me
    /** Somebody begins to speak or to do something: [words] tell what. */
    fun cue(id: String?, words: String, before: String?) { val p = star(id) ?: return; p.told = Gesture.of(words).let { if (it === Gesture.NOTHING) Gesture(Act.NONE, p.told.mien) else it }; p.doing = if (p.told.act == Act.NONE || p.pet) 0f else 2.9f; p.fresh = false; talks = p; heard = other(p, before)
        if (p.told.act.close) meant(p, words, before)?.let { heard = it; embrace(p, it, p.told.act, true, if (p.told.act == Act.HUG) 9f else 600f) } else bond?.let { k -> if ((k.a == p.id || k.b == p.id) && (p.told.parts || p.told.act in setOf(Act.POINT, Act.BOW, Act.WAVE, Act.CROSSED, Act.HIPS))) part() }
        // A cut hides the turning.
        if (!p.seated && p.act != Act.LEAN && bond?.let { it.a == p.id || it.b == p.id } != true) gaze(p)?.let { p.yaw = it; if (p === me) facing = it } }
    /** Everybody is in the picture, and nobody stands behind anybody else or behind a wall. */
    private fun apart(c: Cam, spread: Boolean): Boolean { val mid = atan2(c.at[0] - c.eye[0], c.at[2] - c.eye[2]); val half = kotlin.math.atan(kotlin.math.tan(c.wide / 2) * slim)
        if (cast().any { p -> val d = hypot(p.x - c.eye[0], p.z - c.eye[2]); abs(near(0f, atan2(p.x - c.eye[0], p.z - c.eye[2]) - mid, PI.toFloat())) > half - 0.3f / maxOf(1f, d) ||
            (1..11).any { i -> val q = i / 12f; val y = c.eye[1] + (head(p) * 0.7f - c.eye[1]) * q; town.solids.any { it.h > y && it.holds(c.eye[0] + (p.x - c.eye[0]) * q, c.eye[2] + (p.z - c.eye[2]) * q, 0.05f) } } }) return false
        if (!spread) return true
        val all = cast().filter { !it.pet }.map { atan2(it.x - c.eye[0], it.z - c.eye[2]) to hypot(it.x - c.eye[0], it.z - c.eye[2]) }
        return all.indices.none { i -> (0 until i).any { j -> abs(near(0f, all[i].first - all[j].first, PI.toFloat())) < 0.62f / maxOf(1f, minOf(all[i].second, all[j].second)) } } }
    /** How far from the middle of the picture somebody has to stand at [q] of the way so as not to fill its edge. */
    private fun clear(q: Float, e: FloatArray, at: FloatArray) = if (q > 0.8f) 0.4f else 0.5f + 0.2f * q * hypot(at[0] - e[0], at[2] - e[2])
    /** Those who hide [of] from the camera. */
    private fun inTheWay(c: Cam, of: Person) = cast().filter { p -> p !== of && (0..12).any { i -> val q = i / 12f; val r = clear(q, c.eye, c.at) + p.brim; hypot(p.x - c.eye[0] - (of.x - c.eye[0]) * q, p.z - c.eye[2] - (of.z - c.eye[2]) * q) < r && hypot(p.x - of.x, p.z - of.z) > 0.2f } }.map { it.id }.toSet()
    /** Is the way from the camera to what it shows free, and is there a place for the camera? */
    private fun open(e: FloatArray, at: FloatArray, of: Person?): Boolean {
        if (e[1] < 0.3f || town.indoors && (e[1] > town.ceiling - 0.3f || !town.bounds.deflate(0.35f).contains(Offset(e[0], e[2])))) return false
        if (of != null && cast().any { it !== of && hypot(it.x - e[0], it.z - e[2]) < 0.75f && head(it) > e[1] - 0.7f }) return false
        fun leaves(px: Float, py: Float, pz: Float, r: Float) = town.crowns.any { py > it[2] * 1.1f && py < it[2] * 5.4f && hypot(it[0] - px, it[1] - pz) < it[2] * 1.75f + r }
        if (leaves(e[0], e[1], e[2], 0.6f)) return false
        for (i in 0..12) { val q = i / 14f; if (i > 0 && leaves(e[0] + (at[0] - e[0]) * q, e[1] + (at[1] - e[1]) * q, e[2] + (at[2] - e[2]) * q, 0f)) return false; val px = e[0] + (at[0] - e[0]) * q; val py = e[1] + (at[1] - e[1]) * q; val pz = e[2] + (at[2] - e[2]) * q
            if (town.solids.any { it.h > py - 0.1f && it.holds(px, pz, if (i == 0) 0.35f else 0.08f) } || !town.indoors && i == 0 && town.lamps.any { hypot(it.x - px, it.z - pz) < 0.6f && it.y > py - 0.5f }) return false
            if (of != null && cast().any { it !== of && hypot(it.x - px, it.z - pz) < clear(q, e, at) + it.brim && head(it) + 0.35f > py }) return false }
        return true }
    /** The camera for a shot: [seen] is whom it shows, null for all. The returned function moves it from 0 to 1. */
    fun shoot(cut: app.velthar.game.Film.Cut, seen: String?, before: String?, side: Int): (Float) -> Cam {
        val all = cast(); val p = star(seen); val mx = all.map { it.x }.average().toFloat(); val mz = all.map { it.z }.average().toFloat(); val inside = town.indoors
        // An upright picture is narrow: the camera stands farther off and looks lower, so that there is room for the words.
        val back = if (slim < 0.8f) 1.6f else 1f; val sink = if (slim < 0.8f) 0.3f else 0f
        fun cam(tx: Float, ty: Float, tz: Float, a: Float, r: Float, h: Float, lens: Float, slip: Float = 0f) = Cam(floatArrayOf(tx + sin(a) * r, h, tz + cos(a) * r), floatArrayOf(tx + cos(a) * slip, ty, tz - sin(a) * slip), lens)
        /** The first direction from which one sees something; when all is blocked, closer and closer. */
        fun find(of: Person?, angles: List<Float>, make: (Float, Float) -> Cam): (Float) -> Cam {
            // A picture of everybody: from all round, if need be with a wider lens, at last with one half behind another.
            if (of == null) for ((lens, spread) in listOf(1f to true, 1.2f to true, 1.2f to false)) for (k in listOf(1.15f, 1f, 0.86f, 0.75f)) for (a in angles + (0..23).map { angles[0] + it * 0.2618f }) {
                val c = make(a, k).let { Cam(it.eye, it.at, it.wide * lens, it.without) }
                if (open(c.eye, c.at, null) && apart(c, spread)) return { t -> glide(make(a + (t - 0.5f) * 0.05f * side, k * (1.03f - 0.03f * t)).let { Cam(it.eye, it.at, it.wide * lens, it.without) }, 0f) } }
            for ((k, who) in listOf(1f to of, 0.86f to of, 1f to null, 0.86f to null, 0.75f to null, 0.7f to null, 0.55f to null)) for (a in angles) { val c = make(a, k); if (open(c.eye, c.at, who)) { val out = if (who == null && of != null) inTheWay(c, of) else emptySet(); return { t -> glide(make(a + (t - 0.5f) * 0.07f * side, k * (1.03f - 0.07f * t)), 0f, out) } } }; return { t -> make(angles[0], 0.6f).let { c -> glide(c, 0f, if (of != null) inTheWay(c, of) else emptySet()) } } }
        // Two who hold each other are one picture: close, from the side or past a shoulder, and never one without the other.
        bond?.takeIf { !it.off && (seen == null && cut != Film.Cut.RISE && cut != Film.Cut.LEAVE || seen == it.a || seen == it.b) }?.let { k -> val b = star(k.b)!!; val a = star(k.a)!!; val hx = b.x + k.dx / 2; val hz = b.z + k.dz / 2; val y = minOf(head(a), head(b)); val turn = PI.toFloat() / 2; val s = side * 1f
            val look = if (seen == k.a) k.ya else k.yb; val angles = if (k.act == Act.CUDDLE) listOf(0.35f, -0.35f, 0.7f, -0.7f, 0f, 1f, -1f).map { (k.ya + near(0f, k.yb - k.ya, 3.2f) / 2) + it * s } else if (cut == Film.Cut.FACE || cut == Film.Cut.OVER) listOf(0.95f, -0.95f, 1.25f, -1.25f, turn, -turn).map { look + it * s } else listOf(turn, -turn, 1.25f, -1.25f, 1.9f, -1.9f).map { look + it * s }
            fun make(g: Float, q: Float) = cam(hx, y - 0.16f - sink * 0.7f, hz, g, (if (cut == Film.Cut.FACE) 2.4f else if (cut == Film.Cut.HALF || cut == Film.Cut.OVER) 2.75f else if (k.act == Act.HANDS) 3.6f else 3.2f) * (0.35f + 0.65f * back) * q, y + 0.1f, 0.74f)
            fun others(c: Cam) = (inTheWay(c, a) + inTheWay(c, b)) - k.a - k.b + pets.map { it.first.id }
            for (q in listOf(1f, 0.86f, 0.75f, 0.62f)) for (g in angles) { val c = make(g, q); if (open(c.eye, c.at, null)) { val out = others(c); return { t -> glide(make(g + (t - 0.5f) * 0.16f * side, q * (1.04f - 0.1f * t)), 0f, out) } } } }
        if (p != null && (cut == Film.Cut.FACE || cut == Film.Cut.HALF || cut == Film.Cut.OVER)) { val o = other(p, before); val a = if (o != null) atan2(o.x - p.x, o.z - p.z) else p.yaw; val y = head(p); val s = side * 1f; val lx = p.x + sin(a) * 0.17f; val lz = p.z + cos(a) * 0.17f      // room in the direction they look
            return when (cut) {
                Film.Cut.OVER -> { val d = if (o != null) hypot(o.x - p.x, o.z - p.z) else 1.6f; find(p, listOf(0.36f, -0.36f, 0.6f, -0.6f, 0.9f).map { a + it * s }) { g, k -> cam(p.x, y - 0.1f - sink, p.z, g, (d + 1.15f * back) * k, y + 0.34f, 0.72f, 0.12f * s) } }
                Film.Cut.HALF -> find(p, listOf(0.55f, -0.55f, 0.85f, -0.85f, 0.2f).map { a + it * s }) { g, k -> cam(lx, y - 0.3f - sink * 0.6f, lz, g, (if (p.pet) 2f else 2.5f) * (0.6f + 0.4f * back) * k, if (p.pet) y + 0.3f else y - 0.25f, 0.78f, 0.1f * s) }
                else -> find(p, listOf(0.42f, -0.42f, 0.7f, -0.7f, 0.12f).map { a + it * s }) { g, k -> cam(lx, y - 0.02f - sink * 0.8f, lz, g, (if (p.pet) 1.5f else 1.72f) * back * k, if (p.pet) y + 0.22f else y + 0.04f, 0.68f, 0.07f * s) } } }
        val turn = facing + PI.toFloat(); val round = listOf(0.95f, -0.95f, 1.4f, -1.4f, 0.6f, -0.6f, 1.9f, -1.9f, 2.4f, -2.4f, 0.2f, 3f).map { turn + it * side }
        if (cut == Film.Cut.PAIR && all.size > 1) { val q = people.filter { it in all }.minByOrNull { hypot(it.x - x, it.z - z) } ?: all[1]; val hx = (x + q.x) / 2; val hz = (z + q.z) / 2; val a = atan2(q.x - x, q.z - z) + 1.5708f * side
            return find(me, if (slim < 0.8f) listOf(a + 0.95f * side, a + PI.toFloat() - 0.95f * side, a - 0.95f * side, a + PI.toFloat() + 0.95f * side) else listOf(a, a + PI.toFloat(), a + 0.4f, a - 0.4f)) { g, k -> cam(hx, 1.02f - sink, hz, g, (if (slim < 0.8f) 4.6f else 3.1f) * k, 1.3f, 0.86f) } }
        if (cut == Film.Cut.RISE || cut == Film.Cut.LEAVE) { val from = if (cut == Film.Cut.RISE) 0f else 1f; val c = find(null, round) { g, k -> cam(mx, if (inside) 1.15f else 1.6f, mz, g, (if (inside) 5.4f else 10f) * k, if (inside) 2.3f else 3.2f, 1.02f) }
            return { t -> val u = kotlin.math.abs(from - t); glide(c(u), (1f - u) * (1f - u) * (if (inside) 0f else 2.4f)) } }
        return find(null, if (cut == Film.Cut.SIDE) round.drop(2) + round.take(2) else round) { g, k -> cam(mx, 1.05f, mz, g, (if (inside) 4.2f else 5.4f) * k, if (cut == Film.Cut.SIDE) 1.15f else 2f, 0.95f) } }
    private fun glide(c: Cam, up: Float, out: Set<String> = emptySet()) = Cam(floatArrayOf(c.eye[0] + sin(time * 0.61f) * 0.012f, c.eye[1] + up + sin(time * 0.83f) * 0.009f, c.eye[2]), c.at, c.wide, out)
    /** The camera of a film stands here now; what lies before it is lit and has shadows. */
    fun stand(c: Cam) { film = c; if (seesYou) talks?.let { p -> if (!p.seated && p.act != Act.LEAN) gaze(p)?.let { to -> if (p === me) facing = near(facing, to, 0.12f) else p.yaw = near(p.yaw, to, 0.12f) } }; yaw = atan2(c.eye[0] - c.at[0], c.eye[2] - c.at[2]) }

    /** How far back the camera can stand before a wall is in the way. */
    internal val eyeForTest get() = eyeAt(reach); internal val reachForTest get() = reach
    private fun room(): Float { val zoom = if (face != null) minOf(zoom, 3.7f) else zoom; var r = 0.9f; while (r < zoom) { val e = eyeAt(r + 0.3f); if (e[1] < 0.35f || town.indoors && e[1] > town.ceiling - 0.4f || town.solids.any { it.h > e[1] - 0.25f && it.h > 1.2f && it.holds(e[0], e[2], 0.3f) } || !town.indoors && town.lamps.any { abs(it.y - e[1]) < 1.1f && hypot(it.x - e[0], it.z - e[2]) < 0.8f }) return r; r += 0.2f }; return zoom }

    /** The one you could speak to, or the place you could enter. */
    fun nearPerson(): Figure? = people.filter { it.figure != null }.map { it to hypot(it.x - x, it.z - z) }.filter { it.second < 2.7f }.minByOrNull { it.second }?.first?.figure
    fun nearSite(): Site? = town.stands.filter { it.site.name.isNotBlank() }.map { it to (if (it.open) (StreetTown.dist(Offset(it.x, it.z), Offset(x, z)) - 5.2f).coerceAtLeast(0f) + 1f else StreetTown.dist(it.front, Offset(x, z))) }.filter { it.second < if (town.indoors) 1.5f else 3.6f }.minByOrNull { it.second }?.first?.site

    /** Your place on the map, in its dp; the other way round for [enter]. */
    fun onMap() = Offset((x + StreetTown.HX) * StreetTown.M, (z + StreetTown.HZ) * StreetTown.M)

    private val half = if (town.indoors) 15f else SHADOW
    private var vp = FloatArray(16); private var eye = FloatArray(3)
    /** Everything for one picture. [t]: 0 day … 1 night, as on the map. */
    fun frame(aspect: Float, t: Float): Frame {
        slim = aspect; val shot = film; val fov = shot?.wide ?: if (call) 0.82f else if (aspect < 1f) 1.12f else 0.95f; eye = shot?.eye ?: eyeAt(reach); val e = eye; val cx = x + cos(yaw) * SHOULDER; val cz = z - sin(yaw) * SHOULDER
        val view = shot?.let { M4.lookAt(it.eye[0], it.eye[1], it.eye[2], it.at[0], it.at[1], it.at[2]) } ?: people.firstOrNull()?.takeIf { call }?.let { M4.lookAt(e[0], e[1], e[2], it.x, faceY() - 0.06f, it.z) } ?: M4.lookAt(e[0], e[1], e[2], cx - sin(yaw) * 0.01f, 1.62f, cz - cos(yaw) * 0.01f); vp = M4.mul(M4.perspective(fov, aspect, 0.18f, 720f), view)
        val low = (1f - abs(t - 0.45f) / 0.45f).coerceIn(0f, 1f)          // how much of an evening it is
        val sun = if (t < 0.78f) unit(-0.62f, 0.95f - 0.72f * (t / 0.78f), 0.55f) else unit(0.5f, 0.62f, 0.35f)
        fun rgb(day: Long, eve: Long, night: Long): FloatArray { val a = if (t < 0.5f) lerp(Color(day), Color(eve), (t * 2.4f).coerceAtMost(1f)) else lerp(Color(eve), Color(night), ((t - 0.5f) * 2.6f).coerceAtMost(1f)); return FloatArray(3) { i -> Math.pow((if (i == 0) a.red else if (i == 1) a.green else a.blue).toDouble(), 2.2).toFloat() } }
        fun times(c: FloatArray, k: Float) = FloatArray(3) { c[it] * k }
        val sunCol = times(rgb(0xFFFFF1D6, 0xFFFFB070, 0xFF8FA9E8), if (t < 0.78f) 1.7f * (1f - 0.45f * (t / 0.78f)) else 0.34f)
        // The shadow map covers what lies in front of you; it moves in whole texels so that edges do not crawl.
        val ahead = if (town.indoors) 0f else 20f; val mid = floatArrayOf(x - sin(yaw) * ahead, 0f, z - cos(yaw) * ahead); val lv = M4.lookAt(mid[0] + sun[0] * 120f, sun[1] * 120f, mid[2] + sun[2] * 120f, mid[0], 0f, mid[2]); val texel = 2f * half / 2048f
        lv[12] = Math.round(lv[12] / texel) * texel; lv[13] = Math.round(lv[13] / texel) * texel
        val spot = Offset(x - sin(yaw) * 6f, z - cos(yaw) * 6f); val lit = town.lamps.map { it to hypot(it.x - spot.x, it.z - spot.y) }.sortedBy { it.second }.take(Shaders.LAMPS + 1); val last = lit.getOrNull(Shaders.LAMPS)?.second ?: 60f
        val pos = FloatArray(Shaders.LAMPS * 4); val col = FloatArray(Shaders.LAMPS * 3); val on = ((t - 0.12f) / 0.5f).coerceIn(if (town.indoors) 0.5f + 0.5f * town.gloom else 0f, 1f); val inside = if (town.indoors) (1.75f - 0.65f * t) * (1f - 0.6f * town.gloom) else 1f
        lit.take(Shaders.LAMPS).forEachIndexed { i, (l, d) -> pos[i * 4] = l.x; pos[i * 4 + 1] = l.y; pos[i * 4 + 2] = l.z; pos[i * 4 + 3] = l.reach; val k = on * 2.3f * ((last - d) / 5f).coerceIn(0f, 1f); if (town.indoors) { pos[i * 4 + 3] = l.reach * 1.15f }; val c = if (town.indoors) lerp(l.color, Color.White, 0.3f) else l.color; col[i * 3] = c.red * c.red * k; col[i * 3 + 1] = c.green * c.green * k; col[i * 3 + 2] = c.blue * c.blue * k }   // softer light in a room
        // A film has a lamp beside the camera, so that a face can be read at night.
        shot?.let { val i = Shaders.LAMPS - 1; pos[i * 4] = e[0] + cos(yaw) * 0.9f; pos[i * 4 + 1] = e[1] + 0.8f; pos[i * 4 + 2] = e[2] - sin(yaw) * 0.9f; pos[i * 4 + 3] = 9f; val k = on * (if (town.indoors) 0.5f else 1.5f); col[i * 3] = k; col[i * 3 + 1] = 0.86f * k; col[i * 3 + 2] = 0.7f * k }
        val glass = glass(); val sky = if (town.indoors || town.sheltered) Climate.CLEAR else climate; val grey = if (town.indoors) 0f else maxOf(sky.grey, town.gloom)
        // Clouds take the sun and the blue and leave a soft light from everywhere; snow throws it back.
        fun dull(c: FloatArray, k: Float, bright: Float): FloatArray { val l = (c[0] * 0.3f + c[1] * 0.59f + c[2] * 0.11f) * bright; return floatArrayOf(c[0] + (l * (if (sky.ash) 1.1f else 0.92f) - c[0]) * k, c[1] + (l - c[1]) * k, c[2] + (l * (if (sky.ash) 0.86f else 1.12f) - c[2]) * k) }
        // Colours of the hour, a little different in every world: the first for the shadows, the second for the lights. Grey changes nothing.
        fun grade(i: Int): FloatArray { val h = when (town.world) { "neonia" -> listOf(0xFF6A84A0, 0xFF8E8694, 0xFF7A66B0, 0xFF8A98A6); "aschezeit" -> listOf(0xFF8C7C70, 0xFF9C8A6A, 0xFF7A7A90, 0xFF98887A); "carmesin" -> listOf(0xFF8A7484, 0xFF9A8672, 0xFF7E6E98, 0xFF9A8488); else -> listOf(0xFF747E90, 0xFF928A74, 0xFF6C7EA0, 0xFF968A7C) }
            val a = Color(h[i]); val b = Color(h[i + 2]); val eve = Color(if (i == 0) 0xFF7E7698 else 0xFFA48868); val c = lerp(lerp(a, b, t), eve, low * 0.7f); return floatArrayOf(c.red, c.green, c.blue) }
        val f = floatArrayOf(-view[2], -view[6], -view[10]); val far = tan(fov / 2)
        val u = mapOf(
            "uVP" to vp, "uLightVP" to M4.mul(M4.ortho(half, if (town.indoors) 100f else 10f, if (town.indoors) 145f else 260f), lv), "uEye" to e, "uTime" to floatArrayOf(time), "uNight" to floatArrayOf(t), "uFog" to floatArrayOf(if (town.world == "aschezeit") 0.0085f else 0.0031f + 0.0012f * low + 0.0035f * grey),
            "uSunDir" to sun, "uSunCol" to times(sunCol, 1f - 0.8f * grey), "uZenith" to dull(rgb(0xFF2F78CC, 0xFF5B6FA8, 0xFF131C3A), grey * 0.9f, 1.75f), "uHorizon" to dull(rgb(0xFFB9DAF0, 0xFFF3B48A, 0xFF2C3A62), grey * 0.9f, 0.82f),
            "uSky" to floatArrayOf(sky.cover, sky.rain, if (sky.leaves) 0.09f * sky.autumn else sky.flakes, maxOf(sky.autumn, town.gloom)), "uGloom" to floatArrayOf(town.gloom), "uClose" to floatArrayOf(if (call || shot != null) 0f else (reach * cos(pitch) - 1.2f).coerceAtLeast(0f)), "uFall" to floatArrayOf(if (sky.ash) 1f else if (sky.leaves) 2f else 0f),
            "uAmbient" to times(rgb(0xFFB9D2EE, 0xFFB9A8C4, 0xFF5B72B0), 0.56f * inside * (1f + 0.35f * grey) * (if (shot != null) 1.3f else if (!call) 1f else if (town.indoors) 1.1f else 1.4f)), "uBounce" to times(dull(rgb(0xFFA89C80, 0xFF9A7F70, 0xFF3A4468), sky.cover * 0.8f, 1.35f), 0.42f * inside),
            "uStyle" to floatArrayOf(skin.ordinal.toFloat()), "uInside" to floatArrayOf(if (town.indoors) 1f else 0f), "uWet" to floatArrayOf(if (sky.rain > 0f) maxOf(town.wet, 0.6f + 0.4f * sky.rain) else town.wet * (0.62f + 0.38f * t) * (1f - 0.8f * sky.cover)), "uPass" to floatArrayOf(0f), "uMirrorY" to floatArrayOf(glass),
            // How thick the air is, how fast it thins out upwards, how far it is looked at, how strongly the sun shows in it.
            "uMist" to if (town.indoors) floatArrayOf(0.007f * town.haze, 0f, 16f, 14f) else floatArrayOf((0.0035f + 0.0095f * low + (if (t > 0.6f) 0.004f else 0f)) * (if (town.world == "aschezeit") 1.7f else 1f) * town.haze, 0.11f, 62f, 1.5f),
            "uShade" to grade(0), "uShine" to grade(1), "uMood" to floatArrayOf(if (town.world == "aschezeit") 0.96f else 1.1f, 0.16f, 0.3f, 0.45f + 0.2f * t),
            "uRight" to floatArrayOf(view[0], view[4], view[8], far * aspect), "uUp" to floatArrayOf(view[1], view[5], view[9], far), "uFront" to floatArrayOf(f[0], f[1], f[2], 0f), "uLampPos" to pos, "uLampCol" to col)
        val pieces = buildList {
            me.x = x; me.z = z; me.yaw = facing; me.phase = phase; me.stride = stride; if (if (shot != null) hypot(x - e[0], z - e[2]) > 0.55f && "me" !in shot.without else reach > 1.7f && !call) addAll(pieces(me))
            (people + strollers + sitters + pets.map { it.first } + wild.filter { hypot(it.body.x - e[0], it.body.z - e[2]) < 48f }.map { it.body } + listOfNotNull(cat, mate)).filter { shot == null || it.id !in shot.without }.filter { val dx = it.x - e[0]; val dz = it.z - e[2]; val d = hypot(dx, dz); d in (if (shot != null) 0.55f else if (e[1] > 2.6f || call) 0f else if (town.indoors) 1.2f else 2.9f)..85f && (dx * f[0] + dz * f[2] > -6f) }.forEach { addAll(pieces(it)) }
            town.mills.forEach { m -> add(Piece(SAILS, M4.place(m[0], m[1], m[2], m[3], 1f, time * 0.5f), FloatArray(4), WHITE, WHITE, WHITE)) }
        }
        return Frame(u, pieces).also { fr -> if (glass > -50f) {
            // The same view, turned over at the height of the water.
            val flip = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 2 * glass, 0f, 1f); fr.mirror = mapOf("uVP" to M4.mul(vp, flip), "uEye" to floatArrayOf(e[0], 2 * glass - e[1], e[2]), "uPass" to floatArrayOf(1f)) } }
    }
    /** The height of what mirrors: water close by, else the floor or wet stones; -99 for none. */
    private fun glass(): Float { val near = town.waters.map { it to hypot(it[0] - x, it[1] - z) - it[3] }.filter { it.second < 13f }.minByOrNull { it.second }; return near?.first?.get(2) ?: if (town.indoors) 0f else if (town.wet > 0.1f) 0.05f else -99f }
    private fun pieces(p: Person): List<Piece> { val far = hypot(p.x - eye[0], p.z - eye[2]) > 14f
        fun of(mesh: Int) = Piece(mesh, M4.place(p.x, 0.06f, p.z, p.yaw, p.tall), floatArrayOf(p.phase, p.stride, 1f, p.hat), arr(p.cloth), arr(p.hair), arr(p.skin), floatArrayOf(p.now.ordinal.toFloat(), p.into * p.into * (3f - 2f * p.into), p.mien.ordinal + 0.9f * p.felt, if (p.speaks) -1f else 0f))
        if (skin == Skin.TOY && !p.pet) { val hat = when { Extra.HOOD in p.extras -> 1f; Extra.HAT in p.extras || Extra.POINTED in p.extras -> 2f; Extra.HELMET in p.extras || p.folk == Folk.GUARD -> 3f; Extra.LONG in p.extras || p.folk in setOf(Folk.WOMAN, Folk.COOK, Folk.CITY_WOMAN) -> 4f; p.folk == Folk.MAGE -> 1f; p.folk == Folk.FARMER || p.folk == Folk.NOBLE -> 2f; else -> 0f }
            return listOf(of(TOY).also { it.pose[2] = hat; it.pose[3] = 1f }) }
        p.beast?.let { k -> val beat = when (skin) { Skin.PIXEL -> 8f; Skin.ANIME -> 12f; else -> 0f }; val now = (if (beat > 0f) kotlin.math.floor(time * beat) / beat else time) + p.seed
            return listOf(Piece(FIGURE + Cast.ANIMAL + k.ordinal, M4.place(p.x, 0.06f + p.y + if (p.speaks) 0.02f * kotlin.math.abs(sin(now * 8f)) else 0f, p.z, p.yaw, p.tall), floatArrayOf(p.phase, p.stride, 2f, 0f), arr(p.cloth), arr(p.hair), arr(p.skin), FloatArray(4), Animals.bones(k, now, p.phase / k.tall / p.tall, p.stride))) }
        // Drawn people move in single pictures, those far away in every other one.
        val beat = when (skin) { Skin.PIXEL -> 8f; Skin.ANIME -> 12f; else -> 0f }; val now = if (beat > 0f) kotlin.math.floor(time * beat) / beat else time; odd = if (p === me) !odd else odd
        val bones = p.bones?.takeIf { far && odd } ?: Figures.bones(Figures.Move(now, p.phase, p.stride, p.now, p.into * p.into * (3f - 2f * p.into), p.mien, p.felt, p.speaks, p.seed, p.side, p.rise)).also { p.bones = it }
        return figure(p, bones, now) }
    private var odd = false

    /** Name tags for the last [frame]: people near by, and the places you can see. */
    private val lifts = HashMap<String, Float>()
    /** Names over heads; where two would cover each other, the one farther away climbs, without a jump. */
    /** How much wider and taller letters are, against the picture, than on a usual phone: 1 there, more in a small window or with large letters. */
    var broad = 1f; var high = 1f
    fun tags(): List<Tag> { val all = signs(); val done = ArrayList<Tag>()
        fun fig(t: Tag) = (people.firstOrNull { it.id == t.id } ?: mate?.takeIf { it.id == t.id })?.figure
        fun size(t: Tag) = (1.15f - t.far * 0.022f).coerceIn(0.62f, 1.05f)
        fun says(t: Tag) = fig(t)?.says?.takeIf { it.isNotBlank() && t.far < 9f }
        fun half(t: Tag) = maxOf(0.055f + 0.0105f * fig(t)?.name.orEmpty().length, says(t)?.let { (0.02f + 0.0075f * it.length).coerceAtMost(0.19f) } ?: 0f) * size(t) * broad
        // Whoever speaks has their words above the name.
        fun tall(t: Tag) = LINE * high + high * (says(t)?.let { 0.012f + 0.018f * (it.length / 26 + 1).coerceAtMost(3) } ?: 0f) * size(t)
        val out = all.sortedBy { it.far }.map { t -> if (t.id == STROKED || t.id.startsWith("@")) return@map t
            fun hit(up: Float) = done.firstOrNull { abs(it.x - t.x) < half(it) + half(t) && t.y - up > it.y - tall(it) && t.y - up - tall(t) < it.y }
            var up = 0f; for (n in 0..3) { val h = hit(up) ?: break; up = t.y - h.y + tall(h) + 0.001f }
            // A little lower is closer to them than far above somebody else's words, as long as the face stays free.
            if (up > 0.03f) { var low = 0f; for (n in 0..3) { val h = hit(low) ?: break; low = t.y - h.y - tall(t) - 0.001f }; if (-low < up * 0.8f && -low < 0.03f * high && hit(low) == null) up = low }
            val was = lifts[t.id] ?: up; val now = was + (up - was) * 0.2f; lifts[t.id] = now; done += Tag(t.id, t.x, t.y - up, t.far, t.alpha); Tag(t.id, t.x, t.y - now, t.far, t.alpha) }
        lifts.keys.retainAll(all.map { it.id }.toSet()); return out }
    private fun signs(): List<Tag> = buildList {
        fun tag(id: String, px: Float, py: Float, pz: Float, most: Float, own: Solid?) {
            val d = hypot(px - x, pz - z); if (d > most) return; val c = M4.apply(vp, px, py, pz); if (c[3] < 0.4f) return; val sx = c[0] / c[3] * 0.5f + 0.5f; val sy = 0.5f - c[1] / c[3] * 0.5f; if (sx < -0.05f || sx > 1.05f || sy < 0.04f || sy > 1f) return
            // Hidden behind a house?
            val n = (d / 0.8f).toInt().coerceIn(2, 60); for (i in 1 until n) { val q = i / n.toFloat(); val qx = eye[0] + (px - eye[0]) * q; val qz = eye[2] + (pz - eye[2]) * q; val qy = eye[1] + (py - eye[1]) * q; if (town.solids.any { it !== own && it.h > qy + 0.2f && it.h > 1.5f && it.holds(qx, qz, 0f) && !(own != null && it.holds(own.x, own.z, 0f)) }) return }
            add(Tag(id, sx, sy, d, ((most - d) / (most * 0.25f)).coerceIn(0f, 1f)))
        }
        stroked?.let { tag(STROKED, it.x, maxOf(it.head + 0.35f, 1.85f), it.z, 15f, null) }
        (people + listOfNotNull(mate)).forEach { p -> if (p.figure != null) tag(p.id, p.x, if (p.pet) p.head + 0.45f else 2.12f * p.tall + 0.05f - (if (p.seated) 0.36f else 0f), p.z, if (p.figure.badge == "❗") 60f else 15f, null) }
        town.stands.forEach { s -> if (s.site.name.isNotBlank()) { val dx = if (s.open) 0f else sin(s.yaw) * (sizeOf(s.site.look)[1] / 2 + 0.6f); val dz = if (s.open) 0f else cos(s.yaw) * (sizeOf(s.site.look)[1] / 2 + 0.6f); val own = Solid(s.x, s.z, sizeOf(s.site.look)[0] / 2 + 0.2f, sizeOf(s.site.look)[1] / 2 + 0.2f, s.yaw, 0f); tag("@" + s.site.id, s.x + dx, if (town.indoors) s.h else if (s.open) 4f else 3.5f, s.z + dz, if (town.indoors) 12f else if (s.site.look.wide) 48f else 26f, if (s.open) null else own) } }
    }

    private fun person(id: String, px: Float, pz: Float, look: Float, f: Figure?): Person {
        val h = Math.floorMod((f?.body ?: f?.id ?: id).hashCode() * 31 + 7, 9973); val own = f != null && f.kind != Figure.Kind.FOLK; val d = f?.character?.let(::dressOf)
        if (f?.pet == true) { val wild = f.beast?.let { b -> Animals.named(b)?.let { k -> k to (dressOf(b + " fell").hair ?: k.fur) } }; if (wild != null) return Person(id, px, pz, look, f, wild.second, wild.second, wild.first.under(wild.second), -1f, true, if (wild.first == Animals.Kind.DRAGON) 1.7f else 1.15f, beast = wild.first)
            val kind = f.character?.let { Animals.named(dressWords(it)) } ?: listOf(Animals.Kind.CAT, Animals.Kind.DOG, Animals.Kind.FOX, Animals.Kind.RABBIT)[h % 4]; val fur = d?.hair ?: d?.cloth ?: kind.fur; return Person(id, px, pz, look, f, fur, fur, kind.under(fur), -1f, true, 1f, beast = kind) }
        // Whoever is no human at all has a body of their own kind.
        if (f?.character?.kindOf == app.velthar.data.Kind.CREATURE && Animals.named(dressWords(f.character)) == Animals.Kind.WIGHT) { val k = Animals.Kind.WIGHT; return Person(id, px, pz, look, f, k.fur, k.fur, k.light, -1f, true, 1.35f, beast = k) }
        val snout = d != null && (Extra.WOLF in d.marks || Extra.LIZARD in d.marks)
        val folk = (if (id == "me" && d == null) Folk.ROVER else folkOf(f, h, town.world)).let { if (snout && it in setOf(Folk.GUARD, Folk.MAGE, Folk.SMITH, Folk.ELDER, Folk.FARMER, Folk.NOBLE)) Folk.ROVER else it }   // no helmet fits over a snout
        val cloth = d?.cloth ?: if (id == "me") Color(0xFFE0A84A) else if (own) Color.hsv(Math.floorMod(f!!.id.hashCode(), 360).toFloat(), 0.5f, 0.68f) else CLOTHS[h % CLOTHS.size]
        val hair = d?.hair ?: f?.character?.let(Tones::hairOf) ?: if (folk.grey) HAIRS[5] else if (id == "me") HAIRS[1] else HAIRS[h / 7 % 5]
        // What the description says wins over what the body comes with.
        val extras = ((if (folk == Folk.CHILD) emptyList() else listOfNotNull(when (d?.hat) { 1f -> Extra.HOOD; 2f -> if (WIZARD.containsMatchIn(f?.character?.let { it.tagline + " " + it.categories["Job"].orEmpty() }.orEmpty())) Extra.POINTED else Extra.HAT; 5f -> Extra.POINTED; 3f -> Extra.HELMET; 4f -> Extra.LONG; 0f -> Extra.SHORT; else -> null }, Extra.BEARD.takeIf { d?.beard == true })) + d?.marks.orEmpty().mapNotNull { if (folk == Folk.CHILD) it.small else it }).let { all ->
            // A snout leaves no room for a beard or combed hair, and nobody needs two beards.
            if (Extra.WOLF in all || Extra.LIZARD in all) all.filter { it == Extra.WOLF || it == Extra.LIZARD || it == Extra.HORNS } else if (folk == Folk.ELDER && Extra.LONG !in all && Extra.SHORT !in all) all - Extra.BEARD else all }
        return Person(id, px, pz, look, f, cloth, if (Extra.WOLF in extras) lerp(hair, Color(0xFF8A8780), 0.4f) else if (Extra.LIZARD in extras) dark(d?.skin ?: hair, 0.45f) else hair, (if (Extra.WOLF in extras) lerp(hair, Color(0xFF8A8780), 0.4f) else null) ?: d?.skin ?: f?.character?.let(Tones::of) ?: SKINS[(if (id == "me") 0 else h / 3) % SKINS.size], if (Extra.LIZARD in extras) 2f else if (snout || Extra.LONG in extras || Extra.SHORT in extras || Extra.HOOD in extras) 1f else if (Extra.POINTED in extras) 0.3f else 0f, false, folk.tall * (d?.size ?: 1f) * (0.98f + h % 5 * 0.01f), folk, extras, Cast.width(folk, f?.character, h), herOf(f))
    }

    companion object {
        /** Somebody made of [Figures], in one posture. */
        fun figure(p: Person, bones: FloatArray, time: Float = 0f): List<Piece> { val s = p.tall * Figures.SIZE; val m = M4.place(p.x, 0.06f, p.z, p.yaw, s); for (i in listOf(0, 1, 2, 8, 9, 10)) m[i] *= p.wide
            val anim = floatArrayOf(p.phase, p.stride, 2f, p.hat); val pose = FloatArray(4); val a = arr(p.cloth); val b = arr(p.hair); val c = arr(p.skin); val all = p.parts.map { Piece(FIGURE + it, m, anim, a, b, c, pose, bones) }; val w = p.figure?.bleeds ?: return all
            // The blood: what is in the skin moves with them, the rest by itself ([Blood]).
            return all + listOfNotNull(Piece(FIGURE + Cast.BLOOD + Blood.skin(w.look), m, anim, a, b, c, pose, bones).takeIf { p.parts.any { n -> n < Figures.COUNT && Figures.names[n].endsWith(":head") } }, Piece(FIGURE + Cast.BLOOD + Blood.free(w.look), m, anim, a, b, c, pose, Blood.bones(w, bones, time + p.seed, p.seed))) }
        /** How far a face is from the camera in a call. */
        /** How close they stand: in each other's arms and how far past each other, side by side, hand in hand. */
        private const val HUGS = 0.52f; private const val PAST = 0.42f; private const val BESIDE = 0.8f; private const val HANDS = 1.12f
        const val STROKED = "~stroked"; private const val LINE = 0.034f      // the height of a name, of the whole picture
        /** Places before you that whoever walks beside you does not hide. */
        private val BY_TWO = listOf(-1.5f to -2.1f, -0.9f to -4.3f, 2.9f to -4.4f, -2.8f to -4.4f, 0.4f to -5.6f, -2.6f to -0.7f)
        const val RING = "ring:"; /** Exactly there: "seat:x/z/way to look". */ const val SEAT = "seat:"; const val CALL = 2.55f; const val FACE = 1.34f; const val FIT = 2.95f
        const val TOY = 1; const val SAILS = 3; const val FIGURE = 5 // and one more for each [Cast.mesh]
        const val WALK = 2.6f; const val RUN = 6.4f; const val SHADOW = 46f; private const val SHOULDER = 0.35f
        private val WIZARD = Regex("zauber|magier|hexe|hexer|wizard|witch|\\bmage\\b|sorcer", RegexOption.IGNORE_CASE)
        private val WHITE = floatArrayOf(1f, 1f, 1f)
        private fun arr(c: Color) = floatArrayOf(c.red, c.green, c.blue)
        private fun unit(a: Float, b: Float, c: Float): FloatArray { val l = kotlin.math.sqrt(a * a + b * b + c * c); return floatArrayOf(a / l, b / l, c / l) }
        private val CLOTHS = listOf(0xFF8C7458, 0xFF6F7D5E, 0xFF7A6A80, 0xFF8A5F52, 0xFF5F7686, 0xFF9A8450).map { Color(it) }
        private val HAIRS = listOf(0xFF2B211C, 0xFF5A3A22, 0xFF8A5A2E, 0xFFC79A55, 0xFF7A2F1E, 0xFFB9B4AC, 0xFF3A3438).map { Color(it) }
        private val SKINS = Tones.SKINS
        private val FUR = listOf(0xFFC98A4B, 0xFF5B4A40, 0xFFD9CDBB, 0xFF8A8580).map { Color(it) }   // of the cat in the street
        fun toStreet(map: Offset) = Offset(map.x / StreetTown.M - StreetTown.HX, map.y / StreetTown.M - StreetTown.HZ)
        val SIZE = Offset(Build.W, Build.H)
    }
}
