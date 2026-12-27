package app.velthar.ui.street

import androidx.compose.ui.geometry.Offset
import app.velthar.game.Cities
import app.velthar.game.Morality
import app.velthar.game.VillageGenerator
import app.velthar.game.VillageTown
import app.velthar.ui.Figure
import app.velthar.ui.Look
import app.velthar.ui.Room
import app.velthar.ui.roadsOf
import app.velthar.ui.visitSites
import app.velthar.ui.wallsOf
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private fun arr(a: FloatArray) = a.joinToString(",", "[", "]")
private fun frameJson(name: String, town: String, sprites: String, aspect: Float, f: Frame) = "{\"name\":\"$name\",\"town\":\"$town\",\"sprites\":\"$sprites\",\"aspect\":$aspect,\"u\":{" + f.uniforms.entries.joinToString(",") { "\"${it.key}\":${arr(it.value)}" } + "},\"p\":[" + f.pieces.joinToString(",") { "{\"m\":${it.mesh},\"model\":${arr(it.model)},\"anim\":${arr(it.anim)},\"cloth\":${arr(it.cloth)},\"hair\":${arr(it.hair)},\"skin\":${arr(it.skin)}}" } + "]}"
private fun bin(dir: File, name: String, a: FloatArray) = File(dir, name).writeBytes(ByteBuffer.allocate(a.size * 4).order(ByteOrder.LITTLE_ENDIAN).also { b -> a.forEach { b.putFloat(it) } }.array())
/** One picture with its own town, for a browser to draw. */
internal fun writeFrame(dir: File, name: String, town: Ground, f: Frame, aspect: Float) { dir.mkdirs(); bin(dir, "$name.town.bin", town.mesh); bin(dir, "$name.sprites.bin", town.sprites); File(dir, "$name.frame.json").writeText(frameJson(name, "$name.town", "$name.sprites", aspect, f)) }

/** The third-person town, without a graphics chip: geometry, walls, walking. With VELTHAR_STREET=folder it writes what a browser needs to draw it. */
class StreetTest {
    private val places = listOf(VillageTown.of(VillageGenerator.generate(42, Morality.NEUTRAL, populationOverride = 280))) + listOf("neonia", "wahrstadt", "schleife", "liedmark").mapNotNull { Cities.of(it) }
    private fun street(i: Int): Street {
        val d = places[i]; val stays = d.staysAt(1_790_000_000_000L); val s = Street(StreetTown(visitSites(d, stays), roadsOf(d.plan), d.id, wallsOf(d)))
        val g = s.town.stand("gate")!!; s.enter(Offset(g.x, g.z - 5f), 0f)
        s.populate(stays.filter { !it.asleep }.groupBy { it.site }.flatMap { it.value.take(4) }.map { Figure(it.who.id, it.who.name, it.site, Figure.Kind.FOLK) }); return s
    }

    @Test fun everyTownIsWhole() = places.indices.forEach { i ->
        val s = street(i); val t = s.town; val m = t.mesh
        assertTrue("${places[i].name}: ${m.size / Mesh.STRIDE} corners", m.size / Mesh.STRIDE in 60_000..900_000); assertTrue(m.all { it.isFinite() }); assertTrue(t.sprites.all { it.isFinite() })
        for (st in t.stands) if (!st.open) for (w in t.ways) assertTrue("${places[i].name}: ${st.site.id} stands in the street", StreetTown.boxToWay(Offset(st.x, st.z), st.yaw, sizeOf(st.site.look)[0] / 2, sizeOf(st.site.look)[1] / 2, w) > 0.4f)
        for (p in s.people) assertTrue("${p.id} stands in a wall", t.free(Offset(p.x, p.z), 0.2f))
    }
    @Test fun youWalkAndWallsStopYou() {
        val s = street(0); val z = s.z; repeat(40) { s.step(0.05f, Offset(0f, -1f)) }
        assertTrue("north is forward", s.z < z - 8f); assertTrue(s.stride > 0.8f)
        val house = s.town.stands.first { it.site.look == Look.COTTAGE }; s.enter(house.front); s.yaw = house.yaw
        repeat(80) { s.step(0.05f, Offset(0f, -1f)); assertTrue("through the wall", s.town.free(Offset(s.x, s.z), 0.3f)) }
        assertEquals(house.site.id.takeIf { house.site.name.isNotBlank() } ?: s.nearSite()?.id, s.nearSite()?.id)
        repeat(600) { s.step(0.05f, Offset(1f, 0.3f)) }; assertTrue(s.town.bounds.inflate(0.1f).contains(Offset(s.x, s.z)))
        assertEquals(s.x, Street.toStreet(s.onMap()).x, 0.01f); assertEquals(s.z, Street.toStreet(s.onMap()).y, 0.01f)
    }
    @Test fun youNeverArriveFacingTheInsideOfAWall() = places.indices.forEach { i ->
        val s = street(i); for (st in s.town.stands.filter { !it.open && it.site.name.isNotBlank() }) { s.enter(st.front, st.yaw + Math.PI.toFloat()); s.step(0.02f, Offset.Zero); val e = s.frame(0.5f, 0f).uniforms["uEye"]!!
            assertTrue("${places[i].name}: ${st.site.id}", kotlin.math.hypot(e[0] - s.x, e[2] - s.z) > 1.8f) }
    }
    @Test fun aFrameIsComplete() {
        val s = street(0); s.step(0.05f, Offset.Zero); val f = s.frame(0.5f, 0.3f)
        assertTrue(f.uniforms.values.all { v -> v.all { it.isFinite() } }); assertTrue(f.pieces.isNotEmpty())
        val c = M4.apply(f.uniforms["uVP"]!!, s.x, 1f, s.z); assertTrue("you are in the picture", kotlin.math.abs(c[0] / c[3]) < 0.5f && kotlin.math.abs(c[1] / c[3]) < 0.7f && c[3] > 0)
        assertTrue(s.tags().all { it.x in -0.1f..1.1f })
    }

    private fun inside(r: Room, seed: Int = 7): Street { val t = RoomTown(r, seed, if (r == Room.OFFICE) "neonia" else "velthar", listOf(RoomTown.WARDROBE, RoomTown.CHEST, RoomTown.BOOKS, RoomTown.MAP).associateWith { it }, "out"); val s = Street(t); s.enter(t.start, 0f); s.populate((0..5).map { Figure("p$it", "P$it", "", Figure.Kind.FOLK) }); return s }
    private val rooms = Room.entries.filter { it.indoors }
    @Test fun everyRoomCanBeWalked() = rooms.forEach { r ->
        val s = inside(r); val t = s.town; assertTrue(t.mesh.all { it.isFinite() } && t.sprites.all { it.isFinite() }); assertTrue("$r: you start in the furniture", t.free(Offset(s.x, s.z), 0.3f)); assertEquals("$r: the camera is squeezed", 0f, s.yaw, 0.8f)
        // A flood over the floor in steps of 20 cm: everything you can use and everyone you can meet can be reached.
        val seen = HashSet<Pair<Int, Int>>(); val todo = ArrayDeque(listOf(Math.round(s.x * 5) to Math.round(s.z * 5)))
        while (todo.isNotEmpty()) { val c = todo.removeFirst(); if (!seen.add(c)) continue; for ((a, b) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) { val n = c.first + a to c.second + b; val o = Offset(n.first / 5f, n.second / 5f); if (t.bounds.contains(o) && t.free(o, 0.36f)) todo += n } }
        fun near(o: Offset, d: Float) = seen.any { StreetTown.dist(o, Offset(it.first / 5f, it.second / 5f)) < d }
        for (st in t.stands) assertTrue("$r: ${st.site.id} is out of reach", near(st.front, 1.2f)); for (p in s.people) { assertTrue("$r: ${p.id} in the furniture", t.free(Offset(p.x, p.z), 0.25f)); assertTrue("$r: ${p.id} is out of reach", near(Offset(p.x, p.z), 2.4f)) }
        repeat(200) { s.step(0.05f, Offset(kotlin.math.sin(it * 0.05f), kotlin.math.cos(it * 0.13f))); assertTrue("$r: out through the wall", t.bounds.inflate(0.05f).contains(Offset(s.x, s.z))) }
    }
    @Test fun theHouseHasWhatItsDoorsPromise() { for (r in listOf(Room.HALL, Room.CHAMBER)) { val ids = inside(r).town.stands.map { it.site.id }; assertTrue("$r $ids", ids.containsAll(listOf(RoomTown.WARDROBE, RoomTown.CHEST, RoomTown.BOOKS, RoomTown.EXIT))) }; assertTrue(inside(Room.COUNCIL).town.stands.map { it.site.id }.containsAll(listOf(RoomTown.MAP, RoomTown.BOOKS))) }
    @Test fun wordsBecomeClothes() {
        val d = dressOf("adult woman bard, short copper red hair, dark skin, green eyes, blue travelling coat"); assertEquals(0f, d.hat); assertEquals(dressOf("copper hair").hair, d.hair); assertEquals(dressOf("blauer Mantel").cloth, d.cloth); assertNotNull(d.skin)
        assertEquals(4f, dressOf("lange schwarze Haare").hat); val none = dressOf(""); assertNull(none.cloth); assertNull(none.hair); assertNull(none.hat)
    }

    @Test fun export() {
        val dir = System.getenv("VELTHAR_STREET")?.let(::File) ?: return; dir.mkdirs()
        fun bin(name: String, a: FloatArray) = bin(dir, name, a)
        bin("person.bin", Builder.person()); bin("pet.bin", Builder.pet()); bin("sails.bin", Builder.sails())
        for ((n, src) in mapOf("shadow.v" to Shaders.SHADOW_V, "shadow.f" to Shaders.SHADOW_F, "town.v" to Shaders.TOWN_V, "town.f" to Shaders.TOWN_F, "sky.v" to Shaders.SKY_V, "sky.f" to Shaders.SKY_F, "sprite.v" to Shaders.SPRITE_V, "sprite.f" to Shaders.SPRITE_F)) File(dir, n).writeText(src)
        val shots = StringBuilder("["); var first = true
        fun shot(name: String, town: Int, s: Street, t: Float, aspect: Float = 0.5625f) { s.step(0.02f, Offset.Zero); val f = s.frame(aspect, t); if (!first) shots.append(","); first = false
            shots.append(frameJson(name, "town$town", "sprites$town", aspect, f)) }
        places.indices.forEach { i ->
            val s = street(i); bin("town$i.bin", s.town.mesh); bin("sprites$i.bin", s.town.sprites); println("${places[i].name}: ${s.town.mesh.size / Mesh.STRIDE} corners, ${s.town.lamps.size} lamps")
            repeat(60) { s.step(0.05f, Offset(0f, -0.6f)) }; shot("${i}_gate", i, s, if (i == 1) 1f else 0f)
            val sq = s.town.stands.firstOrNull { it.site.look == Look.TOWNHALL } ?: s.town.stands.first { !it.open && it.site.look.wide }; s.enter(sq.front + Offset(kotlin.math.sin(sq.yaw), kotlin.math.cos(sq.yaw)) * 9f, sq.yaw); repeat(30) { s.step(0.05f, Offset.Zero) }; shot("${i}_hall", i, s, if (i == 1) 1f else 0.45f)
            val inn = s.town.stands.firstOrNull { it.site.look == Look.INN } ?: sq; s.enter(inn.front + Offset(kotlin.math.sin(inn.yaw), kotlin.math.cos(inn.yaw)) * 5f, inn.yaw + 0.35f); repeat(30) { s.step(0.05f, Offset.Zero) }; shot("${i}_inn", i, s, 1f)
            s.enter(Offset(0f, 8f), 0.6f); s.pitch = 0.95f; s.zoom = 60f; repeat(200) { s.step(0.05f, Offset.Zero) }; shot("${i}_above", i, s, if (i == 1) 0.8f else 0f, 1.2f)
        }
        rooms.forEachIndexed { i, r -> val s = inside(r, 7 + i); bin("room$i.bin", s.town.mesh); bin("roomsprites$i.bin", s.town.sprites); repeat(20) { s.step(0.05f, Offset.Zero) }; val f = s.frame(0.75f, if (i % 3 == 2) 1f else 0f); shots.append(",").append(frameJson("r_${r.name}", "room$i", "roomsprites$i", 0.75f, f)) }
        File(dir, "shots.json").writeText(shots.append("]").toString())
    }
}
