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
private fun frameJson(name: String, town: String, sprites: String, aspect: Float, f: Frame) = "{\"name\":\"$name\",\"town\":\"$town\",\"sprites\":\"$sprites\",\"aspect\":$aspect,\"u\":{" + f.uniforms.entries.joinToString(",") { "\"${it.key}\":${arr(it.value)}" } + "},\"p\":[" + f.pieces.withIndex().joinToString(",") { (n, it) -> "{\"m\":${it.mesh},\"model\":${arr(it.model)},\"anim\":${arr(it.anim)},\"cloth\":${arr(it.cloth)},\"hair\":${arr(it.hair)},\"skin\":${arr(it.skin)},\"pose\":${arr(it.pose)}${it.bones?.takeIf { b -> n == 0 || f.pieces[n - 1].bones !== b }?.let { b -> ",\"bones\":" + arr(b) }.orEmpty()}}" } + "]" + (f.mirror?.let { m -> ",\"mirror\":{" + m.entries.joinToString(",") { "\"${it.key}\":${arr(it.value)}" } + "}" } ?: "") + "}"
/** Towns are written the way the phone gives them to its graphics chip. */
private val TOWN = Regex("(town|room)\\d+\\.bin|.*\\.town\\.bin")
private fun bin(dir: File, name: String, a: FloatArray) = File(dir, name).writeBytes(if (TOWN.matches(name)) Packed.of(a).let { b -> ByteArray(b.remaining()).also { b.get(it) } } else ByteBuffer.allocate(a.size * 4).order(ByteOrder.LITTLE_ENDIAN).also { b -> a.forEach { b.putFloat(it) } }.array())
/** One picture with its own town, for a browser to draw. */
internal fun writeFrame(dir: File, name: String, town: Ground, f: Frame, aspect: Float) { dir.mkdirs(); bin(dir, "$name.town.bin", town.mesh); bin(dir, "$name.sprites.bin", if (town.indoors) town.sprites else town.sprites + Climate.drops); File(dir, "$name.frame.json").writeText(frameJson(name, "$name.town", "$name.sprites", aspect, f)) }

/** The third-person town, without a graphics chip: geometry, walls, walking. With VELTHAR_STREET=folder it writes what a browser needs to draw it. */
class StreetTest {
    private val places = listOf(VillageTown.of(VillageGenerator.generate(42, Morality.NEUTRAL, populationOverride = 280))) + listOf("neonia", "wahrstadt", "schleife", "liedmark", "carmesin").mapNotNull { Cities.of(it) }
    private fun street(i: Int): Street {
        val d = places[i]; val stays = d.staysAt(1_790_000_000_000L); val s = Street(StreetTown(visitSites(d, stays), roadsOf(d.plan), d.look, wallsOf(d)))
        val g = s.town.stand("gate")!!; s.enter(Offset(g.x, g.z - 5f), 0f)
        s.populate(stays.filter { !it.asleep }.groupBy { it.site }.flatMap { it.value.take(4) }.map { Figure(it.who.id, it.who.name, it.site, Figure.Kind.FOLK) }); return s
    }

    @Test fun packedTownsKeepTheirLooks() { val m = street(2).town.mesh; val b = Packed.of(m); assertEquals(m.size / Mesh.STRIDE * Packed.BYTES, b.remaining()); fun dir(v: Int, s: Int) = ((v shl (22 - s)) shr 22) / 511f
        for (i in 0 until m.size / Mesh.STRIDE step 97) { val o = i * Mesh.STRIDE; val p = i * Packed.BYTES; val d = b.getInt(p + 12); for (k in 0..2) { assertEquals(m[o + k], b.getFloat(p + 4 * k), 0f); assertEquals(m[o + 3 + k], dir(d, 10 * k), 0.002f); assertEquals(m[o + 6 + k], (b.get(p + 16 + k).toInt() and 255) / 255f, 0.003f) }
            assertEquals("a material is a whole number", m[o + 11], (b.get(p + 19).toInt() and 255).toFloat(), 0f); assertEquals(m[o + 9], b.getFloat(p + 20), 0f); assertEquals(m[o + 10], b.getFloat(p + 24), 0f) } }

    @Test fun everyTownIsWhole() = places.indices.forEach { i ->
        val s = street(i); val t = s.town; val m = t.mesh
        assertTrue("${places[i].name}: ${m.size / Mesh.STRIDE} corners", m.size / Mesh.STRIDE in 60_000..900_000); assertTrue(m.all { it.isFinite() }); assertTrue(t.sprites.all { it.isFinite() })
        for (st in t.stands) if (!st.open) for (w in t.ways) assertTrue("${places[i].name}: ${st.site.id} stands in the street", StreetTown.boxToWay(Offset(st.x, st.z), st.yaw, sizeOf(st.site.look)[0] / 2, sizeOf(st.site.look)[1] / 2, w) > 0.4f)
        for (p in s.people) assertTrue("${p.id} stands in a wall", t.free(Offset(p.x, p.z), 0.2f))
    }
    /** Every people builds its own way, and in every such town the streets are free and the doors can be reached. */
    @Test fun everyPeopleBuildsItsWay() { val dir = System.getenv("VELTHAR_STREET")?.let(::File); val looks = mutableSetOf<Int>(); val bad = mutableSetOf<String>()
        for (way in app.velthar.game.Folkways.Way.entries) { val seed = (1L..999L).first { app.velthar.game.Folkways.of("v$it") == way }
            val d = VillageTown.of(VillageGenerator.generate(seed, Morality.NEUTRAL, populationOverride = 280)); val t = StreetTown(visitSites(d, d.staysAt(1_790_000_000_000L)), roadsOf(d.plan), d.look, wallsOf(d)); val m = t.mesh; val n = m.size / Mesh.STRIDE
            assertTrue("$way: $n corners", n in 60_000..900_000); assertTrue("$way", m.all { it.isFinite() }); looks += n; assertEquals(way.label, d.about.substringAfterLast(" · "))
            for (st in t.stands) if (!st.open) { for (w in t.ways) if (!(StreetTown.boxToWay(Offset(st.x, st.z), st.yaw, sizeOf(st.site.look)[0] / 2, sizeOf(st.site.look)[1] / 2, w) > 0.4f)) bad += "$way: ${st.site.id} stands in the street"; if (!(st.site.name.isBlank() || t.free(st.front, 0.2f))) bad += "$way: the door of ${st.site.id} ${st.front} ${t.stands.filter { it !== st && StreetTown.dist(Offset(it.x, it.z), st.front) < 12f }.map { listOf(it.site.id, it.x, it.z, it.yaw) }}" }
            if (dir != null) { val s = Street(t); s.populate(emptyList()); for ((id, back) in listOf("townhall" to 13f, "tavern" to 10f, d.homes.first().id to 7f)) { val st = t.stand(id)!!; val b = (listOf(back, back * 0.8f, back * 0.6f, 3f, 0f)).first { k -> k == 0f || t.free(st.front + Offset(kotlin.math.sin(st.yaw), kotlin.math.cos(st.yaw)) * k, 0.3f) }
                    s.enter(st.front + Offset(kotlin.math.sin(st.yaw), kotlin.math.cos(st.yaw)) * b, st.yaw); s.zoom = 6f; s.pitch = 0.12f; repeat(30) { s.step(0.05f, Offset.Zero) }; writeFrame(dir, "way_${way.name}_${id.substringBefore(':')}", t, s.frame(1.3f, 0.2f), 1.3f) }
                s.enter(Offset(0f, 8f), 0.6f); s.pitch = 0.95f; s.zoom = 60f; repeat(200) { s.step(0.05f, Offset.Zero) }; writeFrame(dir, "way_${way.name}_above", t, s.frame(1.3f, 0f), 1.3f) } }
        assertEquals(emptySet<String>(), bad); assertTrue(looks.size > 9) }
    /** Everything that lands in the picture belongs to a tile that is drawn, and most of the town is not. */
    @Test fun onlyWhatYouSeeIsDrawn() {
        val s = street(0); val t = s.town; assertEquals(t.mesh.size / Mesh.STRIDE, t.tiles.sumOf { it.count }); repeat(5) { s.step(0.05f, Offset.Zero) }
        for (key in listOf("uVP", "uLightVP")) { val vp = s.frame(0.5f, 0f).uniforms[key]!!; val drawn = t.tiles.filter { it.seen(vp) }; assertTrue("$key: ${drawn.sumOf { it.count }}", drawn.sumOf { it.count } < t.mesh.size / Mesh.STRIDE * 0.75)
            for (q in t.tiles - drawn.toSet()) for (i in q.first until q.first + q.count step 7) { val o = i * Mesh.STRIDE; val c = M4.apply(vp, t.mesh[o], t.mesh[o + 1], t.mesh[o + 2]); assertFalse("$key: a corner is missing", kotlin.math.abs(c[0]) < c[3] && kotlin.math.abs(c[1]) < c[3] && c[2] > -c[3]) } }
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
    @Test fun yourCompanionKeepsUpAndWalksThroughNoWall() = places.indices.forEach { i ->
        val s = street(i); s.populate(listOf(Figure("mate", "Mate", app.velthar.ui.WITH_ME, Figure.Kind.COMPANION))); assertTrue(s.nearPerson() == null)
        repeat(900) { n -> s.step(0.05f, if (n % 300 < 240) Offset(kotlin.math.sin(n * 0.01f), kotlin.math.cos(n * 0.013f)) else Offset.Zero); val m = s.mateAt!!
            assertTrue("in a wall", s.town.free(m, 0.15f)); assertTrue("too far", StreetTown.dist(m, Offset(s.x, s.z)) < 13.5f) }
        repeat(60) { s.step(0.05f, Offset.Zero) }; assertTrue("${places[i].name}: ${StreetTown.dist(s.mateAt!!, Offset(s.x, s.z))}", StreetTown.dist(s.mateAt!!, Offset(s.x, s.z)) < 3f)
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

    @Test fun whoeverSpeaksTurnsToYouAndTalks() { val t = PlaceTown(Room.PLAZA, 7, "velthar", "out"); val s = Street(t); s.begin = t.start; s.enter(t.start, 0f)
        fun who(says: String?) = listOf(Figure("a", "A", app.velthar.ui.NEAR, Figure.Kind.COMPANION, says = says), Figure("b", "B", app.velthar.ui.NEAR, Figure.Kind.COMPANION))
        val still = androidx.compose.ui.geometry.Offset.Zero
        fun off(p: Person): Float { val d = kotlin.math.atan2(s.x - p.x, s.z - p.z) - p.yaw; return kotlin.math.abs(kotlin.math.atan2(kotlin.math.sin(d), kotlin.math.cos(d))) }
        s.populate(who(null)); s.populate(who("Da vorn brennt noch Licht.")); repeat(60) { s.step(0.033f, still) }; val a = s.crowdForTest.first { it.id == "a" }; assertEquals(Act.TALK, a.now); assertTrue(off(a) < 0.1f)
        s.populate(who("Da vorn brennt noch Licht.")); assertTrue("the same words are not said twice", s.crowdForTest.first { it.id == "a" }.talk < 1.5f)
        s.voice = "b"; repeat(60) { s.step(0.033f, still) }; val b = s.crowdForTest.first { it.id == "b" }; assertEquals(Act.TALK, b.now); assertTrue(off(b) < 0.1f) }
    @Test fun aFigureWearsWhatItsWordsSay() { val y = dressOf("tall adult woman, raven black hair with silver streaks, slate grey eyes, dark blue travelling coat with brass clasps"); assertTrue("the coat is blue: ${y.cloth}", y.cloth!!.let { it.blue > it.red * 1.5f && it.blue > it.green * 1.3f }); assertEquals(dressOf("black hair").hair, y.hair)
        assertEquals(dressOf("roter Mantel").cloth, dressOf("goldener Zahn, silberner Ring, roter Mantel").cloth) }
    /** Whatever is put on is seen, and every part of the fitting room does something. */
    @Test fun whatTheyPutOnIsSeen() { val c = app.velthar.data.Templates.companion("eldrin")!!.toCharacter(); val was = dressOf(c); assertEquals("in their own clothes nothing changes", "", wornOf(c)); val red = dressOf(c.copy(outfit = "Mantel in Rot, ohne Hut"))
        assertEquals(dressOf("roter Mantel").cloth, red.cloth); assertNotEquals(was.cloth, red.cloth); assertEquals("hair stays", was.hair, red.hair); assertTrue(red.beard == was.beard && red.hat != 5f && red.hat != 2f); assertEquals(3f, dressOf(c.copy(outfit = "Rüstung, Helm")).hat); assertEquals(5f, dressOf(c.copy(outfit = "Robe, Spitzhut")).hat)
        val bodies = app.velthar.game.Outfits.CLOTHES.map { p -> wearing(Folk.GUARD, app.velthar.game.Outfits.words(p, null, null, ""), true) }; assertEquals(bodies.toString(), 1, bodies.count { it == Folk.GUARD }); assertTrue(bodies.distinct().size >= 5)
        assertTrue("a man in any of it stays one", app.velthar.game.Outfits.CLOTHES.all { wearing(Folk.MAN, it.name, false).female != true }); assertEquals(Folk.GRANNY, wearing(Folk.GRANNY, "Rüstung", true)); assertEquals(Folk.SMITH, wearing(Folk.SMITH, "", false))
        app.velthar.game.Outfits.SHADES.forEach { s -> assertNotNull(s.name, dressOf(app.velthar.game.Outfits.words(app.velthar.game.Outfits.CLOTHES[0], s, null, "")).cloth) }; assertEquals("shades differ", app.velthar.game.Outfits.SHADES.size, app.velthar.game.Outfits.SHADES.map { dressOf("Kleid in " + it.name).cloth }.distinct().size) }
    @Test fun hornsEarsAndBeardsAreSeen() { assertEquals(setOf(Extra.HORNS), dressOf("demon woman, glossy black obsidian horns, elegant dark dress").marks); assertEquals(setOf(Extra.EARS), dressOf("Waldelf mit grünem Umhang").marks); assertEquals(setOf(Extra.FOX), dressOf("Mädchen mit Fuchsohren").marks)
        for (w in listOf("zwölf Narben, Trinkhorn am Gürtel", "a horn of mead, twelve rings", "die Hälfte des Gesichts vernarbt", "sie trägt ein Selfie-Shirt")) assertEquals(w, emptySet<Extra>(), dressOf(w).marks)
        val dwarf = dressOf("short stout dwarf man, long braided grey beard"); assertTrue(dwarf.beard && dwarf.size < 0.8f && dwarf.hat != 4f)
        assertEquals(Folk.CHILD, folkOf("tiny forest gremlin", 0, "velthar")); assertEquals(Folk.GUARD, folkOf("tall adult woman warrior, chainmail", 0, "velthar")); assertEquals(Folk.NOBLE, folkOf("slender adult man, elegant aristocrat", 0, "velthar")); assertEquals(Folk.LADY, folkOf("elegant vampire countess, woman", 0, "velthar")); assertEquals(Folk.LADY, wearing(Folk.WOMAN, "Abendkleid in Rot", true)); assertEquals(Folk.NOBLE, wearing(Folk.MAN, "Abendkleid", false))
        assertFalse("no witch's hat to a ball", Figures.part("mage:hat") in Cast.of(Folk.LADY, emptyList(), true, 7)); assertTrue(Figures.part("mage:hat") in Cast.of(Folk.MAGE, emptyList(), true, 7)) }
    @Test fun yourCompanionStepsBeforeYouToSpeak() { val t = PlaceTown(Room.HARBOUR, 7, "velthar", "out"); val s = Street(t); s.enter(t.start, 0f); val still = androidx.compose.ui.geometry.Offset.Zero
        fun mate(says: String?) = listOf(Figure("m", "M", app.velthar.ui.WITH_ME, Figure.Kind.COMPANION, talks = says))
        s.populate(mate(null)); repeat(60) { s.step(0.033f, still) }; val before = s.mateAt!!
        s.populate(mate("Pass auf die Taue auf, die sehen im Dunkeln alle gleich aus.")); repeat(120) { s.step(0.033f, still) }; val at = s.mateAt!!
        fun ahead(o: androidx.compose.ui.geometry.Offset) = -(o.x - s.x) * kotlin.math.sin(s.yaw) - (o.y - s.z) * kotlin.math.cos(s.yaw)
        assertTrue("behind you before", ahead(before) < 0.6f); assertTrue("before you now: ${ahead(at)}", ahead(at) > 1.3f)
        repeat(120) { s.step(0.033f, androidx.compose.ui.geometry.Offset(0f, -0.6f)) }; assertTrue("beside you again when you walk on", ahead(s.mateAt!!) < 0.6f) }
    private fun inside(r: Room, seed: Int = 7, world: String = "velthar"): Street { if (!r.indoors) return PlaceTown(r, seed, world, "out").let { t -> Street(t).also { s -> s.enter(t.start, 0f); s.populate((0..7).map { Figure("p$it", "P$it", "", Figure.Kind.FOLK) }) } }; val t = RoomTown(r, seed, if (r == Room.OFFICE) "neonia" else "velthar", listOf(RoomTown.WARDROBE, RoomTown.CHEST, RoomTown.BOOKS, RoomTown.MAP).associateWith { it }, "out"); val s = Street(t); s.enter(t.start, 0f); s.populate((0..5).map { Figure("p$it", "P$it", "", Figure.Kind.FOLK) }); return s }
    private val rooms = Room.entries.toList()
    @Test fun everyRoomCanBeWalked() = rooms.forEach { r ->
        val s = inside(r); val t = s.town; assertTrue(t.mesh.all { it.isFinite() } && t.sprites.all { it.isFinite() }); assertTrue("$r: you start in the furniture", t.free(Offset(s.x, s.z), 0.3f)); assertEquals("$r: the camera is squeezed", 0f, s.yaw, 0.8f)
        // A flood over the floor in steps of 20 cm: everything you can use and everyone you can meet can be reached.
        val seen = HashSet<Pair<Int, Int>>(); val todo = ArrayDeque(listOf(Math.round(s.x * 5) to Math.round(s.z * 5)))
        while (todo.isNotEmpty()) { val c = todo.removeFirst(); if (!seen.add(c)) continue; for ((a, b) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) { val n = c.first + a to c.second + b; val o = Offset(n.first / 5f, n.second / 5f); if (t.bounds.contains(o) && t.free(o, 0.36f)) todo += n } }
        fun near(o: Offset, d: Float) = seen.any { StreetTown.dist(o, Offset(it.first / 5f, it.second / 5f)) < d }
        for (st in t.stands) assertTrue("$r: ${st.site.id} is out of reach", near(st.front, 1.2f)); for (p in s.people) { assertTrue("$r: ${p.id} in the furniture", p.seated || t.free(Offset(p.x, p.z), 0.2f)); assertTrue("$r: ${p.id} is out of reach", near(Offset(p.x, p.z), 2.4f)) }
        repeat(200) { s.step(0.05f, Offset(kotlin.math.sin(it * 0.05f), kotlin.math.cos(it * 0.13f))); assertTrue("$r: out through the wall", t.bounds.inflate(0.05f).contains(Offset(s.x, s.z))) }
    }
    @Test fun theHouseHasWhatItsDoorsPromise() { for (r in listOf(Room.HALL, Room.CHAMBER)) { val ids = inside(r).town.stands.map { it.site.id }; assertTrue("$r $ids", ids.containsAll(listOf(RoomTown.WARDROBE, RoomTown.CHEST, RoomTown.BOOKS, RoomTown.EXIT))) }; assertTrue(inside(Room.COUNCIL).town.stands.map { it.site.id }.containsAll(listOf(RoomTown.MAP, RoomTown.BOOKS))) }
    @Test fun theWeatherFollowsTheCalendarAndIsTheSameForEveryone() {
        val zone = java.time.ZoneId.of("Europe/Berlin"); fun at(d: String, h: Int, w: String = "velthar") = Climate.of(w, java.time.LocalDate.parse(d).atTime(h, 0).atZone(zone).toInstant().toEpochMilli(), zone)
        fun month(m: Int, w: String = "velthar") = (1..28).flatMap { d -> (0..7).map { at("2027-%02d-%02d".format(m, d), it * 3, w) } }
        assertTrue(month(1).all { it.cover > 0.5f && it.rain == 0f }); assertTrue(month(1).any { it.flakes > 0f } && month(1).any { it.flakes == 0f })
        assertTrue(month(7).all { it.cover == 0f && it.flakes == 0f && it.autumn == 0f }); assertTrue(month(7).count { it.rain > 0f } in 15..75); assertTrue(month(10).all { it.autumn > 0.3f })
        assertTrue(month(1, "neonia").all { it.cover == 0f }); assertTrue(month(1, "schleife").all { it.grey == 0f }); assertTrue(month(7, "aschezeit").all { it.ash })
        assertEquals(at("2027-04-03", 9).rain, at("2027-04-03", 9).rain, 0f); assertTrue(Climate.drops.all { it.isFinite() })
    }
    @Test fun wordsBecomeBodies() {
        val red = dressOf("red hair").hair!!; assertEquals(red, dressOf("dunkelrote Haare").hair)
        app.velthar.data.Templates.companion("brann")!!.toCharacter().let(::dressOf).let { d -> assertTrue("weathered is not red", d.skin != red && d.hair != null && d.hair != red && d.beard) }
        for (c in app.velthar.data.Templates.COMPANIONS) { val woman = Regex("\\b(woman|she|her|girl)\\b").containsMatchIn(c.look); val man = Regex("\\b(man|nobleman|he|his|boy)\\b").containsMatchIn(c.look)
            for (h in 0..1) if (woman != man) folkOf(dressWords(c.toCharacter().copy(look = "")), h, "velthar", aboutWords(c.toCharacter())).female?.let { assertEquals(c.name, woman, it) } }
        fun who(s: String, world: String = "velthar") = setOf(folkOf(s, 0, world), folkOf(s, 1, world), folkOf(s, 6, world), folkOf(s, 9, world))
        assertEquals(setOf(Folk.KEEPER), who("👨‍🍳 Wirt")); assertEquals(setOf(Folk.COOK), who("👩‍🍳 innkeeper")); assertEquals(setOf(Folk.GUARD), who("💂 Torwache")); assertEquals(setOf(Folk.GRANNY), who("👵 Apfelfrau")); assertEquals(setOf(Folk.ELDER), who("👴"))
        assertEquals(setOf(Folk.CHILD), who("👧")); assertEquals(setOf(Folk.MAGE), who("🧙 Verzauberer")); assertEquals(setOf(Folk.FARMER), who("👨‍🌾 Händler")); assertEquals(setOf(Folk.CITY_WOMAN), who("👩 taxi", "neonia"))
        assertTrue(who("adult woman with kind eyes and a blue coat").all { it.female == true }); assertTrue(who("Ein Mann, kurzes Haar").all { it.female == false })
        assertTrue(dressOf("grauer Vollbart").beard); assertFalse(dressOf("kein Bart").beard)
    }
    @Test fun beastsAreBeasts() { fun marks(id: String) = dressOf(app.velthar.data.Templates.companion(id)!!.toCharacter()).marks
        assertTrue(Extra.WOLF in marks("ulf")); assertTrue(Extra.LIZARD in marks("ssarik")); assertTrue(marks("gorum").containsAll(setOf(Extra.TUSKS, Extra.EARS))); assertTrue(Extra.HORNS in marks("nathrel")); assertTrue(Extra.FOX in marks("saoirse"))
        for (id in listOf("brann", "dagny", "ysolde", "corvin", "wanja")) assertTrue(id, marks(id).none { it == Extra.WOLF || it == Extra.LIZARD || it == Extra.TUSKS }) }
    /** Everybody has a body, a head and eyes that exist, stands on the ground and keeps their bones together in whatever they do. */
    @Test fun everybodyIsWhole() {
        for (i in 0 until Cast.COUNT) { val a = Cast.mesh(i); val n = a.size / Mesh.STRIDE; assertTrue("$i: $n corners", n in 50..16000); assertTrue("$i", a.all { it.isFinite() }); Cast.index(i)?.let { x -> assertTrue("$i", x.size % 3 == 0 && x.all { (it.toInt() and 0xFFFF) < n }) } }
        for (f in Folk.entries) for (h in 0..59) for (her in listOf(true, false)) { val all = Cast.of(f, emptyList(), her, h).toList(); assertEquals("$f $h", all.size, all.distinct().size); val names = all.filter { it < Figures.COUNT || it == Cast.BODICE }.map { if (it == Cast.BODICE) "body" else Figures.names[it].substringAfter(':') }; for (part in listOf("body", "head", "eyes")) assertEquals("$f $h $names", 1, names.count { it == part }) }
        for (e in Extra.entries) { val names = Cast.of(Folk.ROVER, listOf(e), true, 7).filter { it < Figures.COUNT }.map { Figures.names[it] }
            assertTrue("$e: $names", names.any { it.endsWith(":body") } && names.any { it.endsWith(":head") || it.startsWith("beast:") }) }
        for (act in Act.entries) for (m in Mien.entries) { val b = Figures.bones(Figures.Move(2.3f, 1.1f, 0f, act, 1f, m, 1f, true, 0.4f)); assertTrue("$act $m", b.all { it.isFinite() && it in -4f..4f }); val head = Figures.head(b); val y = head[5] * 1.65f + head[9] * 0f + head[13]; assertTrue("$act: the head is at $y", y in 0.9f..2f) }
        assertTrue(Cast.width(Folk.SMITH, null, 7) > Cast.width(Folk.MAGE, null, 7)); assertEquals(Cast.width(Folk.MAN, null, 7), Cast.width(Folk.MAN, null, 7), 0f)
    }
    @Test fun animalsAreWholeAndKnownByName() {
        for (k in Animals.Kind.entries) { val a = Animals.mesh(k); val n = a.size / Mesh.STRIDE; val x = Animals.index(k); assertTrue("$k: $n", n in 2000..16000 && x.size % 3 == 0 && x.all { (it.toInt() and 0xFFFF) < n }); assertEquals("$k", k.tall, (0 until n).maxOf { a[it * Mesh.STRIDE + 1] }, 0.01f)
            for (s in listOf(0f, 0.3f, 1f)) { val b = Animals.bones(k, 1.3f, 2.1f, s); assertTrue("$k", b.size == Figures.BONES * 12 && b.all { it.isFinite() && it in -8f..8f }) } }
        for ((w, k) in listOf("Schwarze Katze" to Animals.Kind.CAT, "Rabe" to Animals.Kind.RAVEN, "Wolfshund" to Animals.Kind.WOLF, "Kampfziege" to Animals.Kind.GOAT, "Kröte" to Animals.Kind.FROG, "Papagei" to Animals.Kind.PARROT, "small black hellhound puppy, dachshund-sized" to Animals.Kind.HUSKY, "Laternenmarder aus dem Gasthaus" to Animals.Kind.FOX, "Schneeeule" to Animals.Kind.OWL, "Feldhund" to Animals.Kind.DOG, "Igel" to Animals.Kind.HEDGEHOG, "Laufkäfer" to Animals.Kind.BEETLE, "Pfau" to Animals.Kind.PEACOCK, "Mini-Imp (faustgroßer Dämon)" to Animals.Kind.IMP, "Feuersalamander" to Animals.Kind.SALAMANDER, "Möwe" to Animals.Kind.GULL, "Wildschwein" to Animals.Kind.PIG, "Meerschweinchen" to Animals.Kind.RAT, "Spiegel" to null, "Rentenamt" to null, "Impuls" to null, "Waschbär" to null, "Education" to null)) assertEquals(w, k, Animals.named(w)) }
    @Test fun namesDoNotCoverEachOther() { val s = inside(Room.PLAZA, 9); s.populate((0..6).map { Figure("p$it", "Person Nr. $it", app.velthar.ui.NEAR, Figure.Kind.COMPANION) }); s.enter(Offset(0f, 9.5f), 0f); s.begin = Offset(0f, 9.5f)
        repeat(60) { s.step(0.05f, Offset.Zero); s.frame(0.5f, 0f); s.tags() }; val t = s.tags().filter { it.id.startsWith("p") }; assertTrue("${t.size}", t.size >= 3)
        for (a in t) for (b in t) if (a.id < b.id) assertFalse("${a.id} and ${b.id}", kotlin.math.abs(a.x - b.x) < 0.08f && kotlin.math.abs(a.y - b.y) < 0.03f) }
    @Test fun wordsDoNotCoverNames() { val s = inside(Room.PLAZA, 9); s.populate((0..5).map { Figure("p$it", "Person $it", app.velthar.ui.NEAR, Figure.Kind.COMPANION, says = if (it == 0) "Bleibt stehen, alle miteinander, und sagt mir, wer die Ziege gerufen hat!" else null) }); s.enter(Offset(0f, 9.5f), 0f); s.begin = Offset(0f, 9.5f)
        repeat(60) { s.step(0.05f, Offset.Zero); s.frame(0.5f, 0f); s.tags() }; val t = s.tags().filter { it.id.startsWith("p") }; val who = t.first { it.id == "p0" }
        for (o in t) if (o.far > who.far) assertFalse(o.id, kotlin.math.abs(o.x - who.x) < 0.15f && o.y < who.y && o.y > who.y - 0.06f) }
    @Test fun animalsOfAStoryAreAnimals() { assertEquals("an imp can talk", null, Animals.inStory("Der Imp", "frecher Imp · will Gold"))
        fun k(n: String, about: String) = Animals.inStory(n, about)
        assertEquals(Animals.Kind.WOLF, k("Der graue Wolf", "knurrt · will Futter · Narbe am Ohr")); assertEquals(Animals.Kind.WOLF, k("Grauzahn", "riesiger Wolf mit einem Auge · Hunger · hinkt")); assertEquals(Animals.Kind.BEAR, k("Brumm", "alter Bär · will Honig")); assertEquals(Animals.Kind.BEAR, k("Bär", "schläft · will Ruhe · Honig an der Schnauze")); assertEquals(Animals.Kind.DRAGON, k("Glut", "junger Drache · einsam · raucht")); assertEquals(Animals.Kind.HORSE, k("Ella", "altes Pferd · müde · weiße Blesse"))
        for ((n, about) in listOf("Wolf" to "Schmied · will Kohle · rußige Hände", "Wolf Hagen" to "still · sucht seinen Bruder · Narbe", "Hedda" to "Frau mit Raben · neugierig · Feder am Hut", "Mira" to "blass, trägt einen Wolfspelz · Angst · barfuß", "Rabenhain" to "stolz · Macht · Ring", "Hauptmann Bär" to "laut · Ruhm · Bart", "Tom" to "Händler mit Hund · Gold · lacht", "Der Fremde" to "", "Frau Fuchs" to "Lehrerin · Ordnung · Brille")) assertNull(n, k(n, about))
        val s = inside(Room.WOODS, 9); s.populate(listOf(Figure("npc:Grauzahn", "Grauzahn", "", Figure.Kind.FOLK, pet = true, beast = "Grauzahn riesiger schwarzer Wolf"))); repeat(20) { s.step(0.05f, Offset.Zero) }; assertTrue(s.frame(0.75f, 0f).pieces.any { it.mesh == Street.FIGURE + Cast.ANIMAL + Animals.Kind.WOLF.ordinal }) }
    @Test fun petsComeAlong() { val c = app.velthar.data.Character(name = "Brandt", pet = app.velthar.data.Pet("Asche", "Wolfshund")); val d = c.copy(name = "Erishti", pet = app.velthar.data.Pet("Komma", "Rabe"))
        val s = street(0); s.populate(listOf(Figure("b", "Brandt", app.velthar.ui.WITH_ME, Figure.Kind.COMPANION, character = c), Figure("y", "Erishti", s.town.stands.first().site.id, Figure.Kind.COMPANION, character = d)))
        val (wolf, raven) = s.petsForTest.map { it.first }.sortedBy { it.beast }; assertEquals(Animals.Kind.WOLF, wolf.beast); assertEquals(Animals.Kind.RAVEN, raven.beast)
        repeat(120) { s.step(0.05f, Offset(0f, -1f)) }; assertTrue("the wolf keeps up", kotlin.math.hypot(wolf.x - s.x, wolf.z - s.z) < 5.5f); assertEquals("the raven waits on the ground", 0f, raven.y, 0.01f)
        s.populate(listOf(Figure("y", "Erishti", app.velthar.ui.WITH_ME, Figure.Kind.COMPANION, character = d))); val bird = s.petsForTest.single().first; repeat(60) { s.step(0.05f, Offset(0f, 1f)) }; assertTrue("the raven flies along: ${bird.y}", bird.y > 0.9f); repeat(100) { s.step(0.05f, Offset.Zero) }; assertTrue("and comes down: ${bird.y}", bird.y < 0.1f) }
    @Test fun townsHaveAnimals() { for (i in places.indices) { val s = street(i); assertTrue("$i", s.wild.size >= 5); val start = s.wild.map { Offset(it.body.x, it.body.z) }
        repeat(900) { s.step(0.05f, Offset.Zero) }; assertTrue("some have moved", s.wild.indices.count { kotlin.math.hypot(s.wild[it].body.x - start[it].x, s.wild[it].body.z - start[it].y) > 0.5f } >= 2)
        for (c in s.wild) { assertTrue("${c.body.beast} at ${c.body.x} ${c.body.z}", c.body.x.isFinite() && c.body.z.isFinite() && c.body.y in 0f..3.3f); if (c.body.y < 0.1f) assertTrue("${c.body.beast} stands in a wall", s.town.free(Offset(c.body.x, c.body.z), 0.1f)) }
        // Ravens fly from whoever comes close and settle again; a dog lets itself be stroked and follows for a while.
        val raven = s.wild.first { it.body.beast == Animals.Kind.RAVEN }; s.enter(Offset(raven.body.x + 1f, raven.body.z), 0f); repeat(25) { s.step(0.05f, Offset.Zero) }; assertTrue("up: ${raven.body.y}", raven.body.y > 1f); s.enter(Offset.Zero, 0f); repeat(300) { s.step(0.05f, Offset.Zero) }; assertTrue("down: ${raven.body.y}", raven.body.y < 0.1f)
        if (places[i].id == "carmesin") continue   // cats, owls and horses, but no dog
        val dog = s.wild.first { it.body.beast == Animals.Kind.DOG }; s.enter(Offset(dog.body.x + 0.6f, dog.body.z + 0.4f), 0f); s.step(0.05f, Offset.Zero); val (near, name) = s.nearAnimal()!!; assertTrue(near.pet && name == null); s.stroke(dog.body); assertTrue(s.thanks!!.isNotBlank() && s.nearAnimal() == null); repeat(20) { s.step(0.05f, Offset.Zero) }; assertTrue(s.tags().any { it.id == Street.STROKED } || s.thanks != null)
        repeat(80) { s.step(0.05f, Offset.Zero) }; assertEquals(null, s.thanks); repeat(100) { s.step(0.05f, Offset(0f, 0.8f)) }; assertTrue("follows", kotlin.math.hypot(dog.body.x - s.x, dog.body.z - s.z) < 6f) } }
    @Test fun theCameraIsNeverInsideALamp() { for (r in listOf(Room.HARBOUR, Room.MARKET, Room.PLAZA, Room.GARDEN)) { val s = inside(r); for (k in 0..23) { s.enter(Offset((k % 5 - 2) * 2.4f, (k % 7 - 3) * 1.8f), k * 0.52f); repeat(40) { s.step(0.05f, Offset.Zero) }; val e = s.eyeForTest
        for (l in s.town.lamps) assertTrue("$r $k: ${e.toList()} in the lamp at ${l.x} ${l.z}", kotlin.math.abs(l.y - e[1]) > 0.75f || kotlin.math.hypot(l.x - e[0], l.z - e[2]) > 0.3f || s.reachForTest <= 1.1f) } } }
    @Test fun theHouseOfTheGiants() { for (g in listOf(false, true)) { val t = TinyTown(g, 7, "out"); assertTrue("${t.mesh.size / Mesh.STRIDE}", t.mesh.size / Mesh.STRIDE in 20_000..500_000); assertTrue(t.mesh.all { it.isFinite() }); assertTrue(t.sprites.all { it.isFinite() }); assertTrue(t.free(t.start, 0.4f)); for (s in t.spots) assertTrue("${s.at}", t.free(s.at, 0.3f))
        val s = Street(t); s.enter(t.start, 0f); repeat(60) { s.step(0.05f, Offset(0f, -0.6f)) }; assertTrue("the way in is open: ${s.z}", s.z < t.start.y - 3f); assertTrue(s.wild.any { it.body.beast == Animals.Kind.CAT && it.body.tall > 10f }); assertFalse(t.indoors); assertEquals(!g, t.sheltered) }
        assertEquals(Room.PLAZA to "winzig", app.velthar.ui.walkAs(app.velthar.ui.roomFor("Küche, unter dem Tisch", "winzig"), "winzig")); assertEquals(Room.GARDEN to "winzig", app.velthar.ui.walkAs(app.velthar.ui.roomFor("Garten, Blumenbeet", "winzig"), "winzig")); assertEquals(Room.SHOP to "winzig", app.velthar.ui.walkAs(app.velthar.ui.roomFor("Hinter der Fußleiste", "winzig"), "winzig")) }
    @Test fun theGardenRing() { val t = RingTown(7, "out"); assertTrue("${t.mesh.size / Mesh.STRIDE}", t.mesh.size / Mesh.STRIDE in 50_000..700_000); assertTrue(t.mesh.all { it.isFinite() }); assertTrue(t.sprites.all { it.isFinite() }); assertTrue(t.free(t.start, 0.4f)); for (s in t.spots.filter { it.act != Act.SIT }) assertTrue("${s.at}", t.free(s.at, 0.3f)); for (c in t.beasts) assertTrue("${c.body.beast}", t.free(Offset(c.body.x, c.body.z), 0.2f))
        val top = (0 until t.mesh.size step Mesh.STRIDE).filter { t.mesh[it + 11] == Mat.FAR && kotlin.math.abs(t.mesh[it]) < 10f }.maxOf { t.mesh[it + 1] }; assertTrue("land overhead: $top", top in 66f..70f)
        val (y, z) = RingTown.rolled(0f, -(13f + 34f * 1.5708f)); assertEquals(34f, y, 0.1f); assertEquals(-47f, z, 0.1f); assertEquals(Room.GARDEN to "sternfahrt", app.velthar.ui.walkAs(app.velthar.ui.roomFor("Gartenring, bei den Bienen", "sternfahrt"), "sternfahrt"))
        val s = Street(t); s.enter(t.start, 0f); repeat(60) { s.step(0.05f, Offset(0f, -0.6f)) }; assertTrue("the way in is open: ${s.z}", s.z < t.start.y - 3f); assertTrue(RingTown.weather(null, true).rain > 0.5f); assertEquals(0f, RingTown.weather(Climate(rain = 0.05f), true).rain) }
    @Test fun placesHaveAnimals() { for (r in listOf(Room.WOODS, Room.GARDEN, Room.CAMP, Room.WATERSIDE, Room.HARBOUR, Room.RUINS, Room.ALLEY)) for (seed in 1..6) { val t = PlaceTown(r, seed, "velthar", "out"); val s = Street(t); s.enter(t.start, 0f); assertTrue("$r $seed", s.wild.isNotEmpty())
        repeat(400) { s.step(0.05f, Offset.Zero) }; for (c in s.wild) if (c.body.y < 0.1f) assertTrue("$r $seed: ${c.body.beast} stands in something", t.free(Offset(c.body.x, c.body.z), 0.1f)) }
        assertTrue(Street(PlaceTown(Room.TAVERN, 7, "velthar", "out")).wild.isEmpty()); val pim = app.velthar.data.Templates.companion("pim")!!.toCharacter(); val s = street(0); s.populate(listOf(Figure("p", "Pim", app.velthar.ui.WITH_ME, Figure.Kind.COMPANION, character = pim))); assertEquals("the beetle comes along", Animals.Kind.BEETLE, s.petsForTest.single().first.beast)
        assertEquals("Pim is no human", Animals.Kind.WIGHT, s.petsForTest.single().second.beast) }
    @Test fun furnitureStandsOnTheFloor() { assertTrue((Things.GOODS + Things.BOTTLES + Things.POTIONS).all { it in Things.names }); for (name in Things.names) { val m = Mesh(); with(Things) { m.thing(name, sx = 0.5f, sy = 1f, sz = 0.7f) }; val a = m.trimmed(); val n = a.size / Mesh.STRIDE
        assertTrue("$name: $n", n in 100..9000); assertTrue(name, a.all { it.isFinite() }); assertEquals(name, 0f, (0 until n).minOf { a[it * Mesh.STRIDE + 1] }, 0.001f); assertTrue(name, (0 until n).all { k -> val x = a[k * Mesh.STRIDE + 3]; val y = a[k * Mesh.STRIDE + 4]; val z = a[k * Mesh.STRIDE + 5]; x * x + y * y + z * z in 0.98f..1.02f }) } }
    /** No phone here compiles the shaders, so at least no bracket may be lost, not even behind a comment. */
    @Test fun shadersCloseWhatTheyOpen() { for ((name, pair) in Shaders.ALL) for (src in pair.toList()) { src.lines().filter { "//" in it }.forEach { assertFalse("$name: a comment swallows code: $it", it.substringAfter("//").trimEnd().endsWith(";")) }; val open = ArrayDeque<Char>()
        for (c in src.replace(Regex("/\\*[\\s\\S]*?\\*/"), "").replace(Regex("//.*"), "")) when (c) { '(', '{', '[' -> open.addLast(c); ')', '}', ']' -> assertEquals(name, c, when (open.removeLastOrNull()) { '(' -> ')'; '{' -> '}'; '[' -> ']'; else -> ' ' }) }
        assertTrue("$name leaves $open open", open.isEmpty()) } }
    @Test fun aCallShowsAFace() { for (r in Room.entries.filter { it.indoors }) { val s = inside(r); s.callAt(Offset(0f, 0.5f)); s.populate(listOf(Figure("a", "A", app.velthar.ui.NEAR, Figure.Kind.COMPANION))); repeat(9) { s.step(0.05f, Offset.Zero) }; val p = s.people.single()
        assertEquals("$r", Street.CALL, kotlin.math.hypot(p.x - s.x, p.z - s.z), 0.05f); assertTrue("only they are in the picture", s.frame(0.46f, 0f).pieces.any { it.mesh >= Street.FIGURE } && s.frame(0.46f, 0f).pieces.filter { it.mesh < Street.FIGURE + Cast.ANIMAL }.mapNotNull { it.bones }.distinct().size == 1) } }
    @Test fun onlyTheNearestTurnsToYou() { val s = inside(Room.PLAZA); val p = s.people[0]; s.enter(Offset(p.x, p.z + 1f), 0f); repeat(60) { s.step(0.05f, Offset.Zero) }; assertTrue(s.people.count { kotlin.math.abs(it.yaw - it.home) > 0.05f } <= 1) }
    @Test fun wordsBecomeClothes() {
        val d = dressOf("adult woman bard, short copper red hair, dark skin, green eyes, blue travelling coat"); assertEquals(0f, d.hat); assertEquals(dressOf("copper hair").hair, d.hair); assertEquals(dressOf("blauer Mantel").cloth, d.cloth); assertNotNull(d.skin)
        assertEquals(4f, dressOf("lange schwarze Haare").hat); val none = dressOf(""); assertNull(none.cloth); assertNull(none.hair); assertNull(none.hat)
    }

    @Test fun export() {
        val dir = System.getenv("VELTHAR_STREET")?.let(::File) ?: return; dir.mkdirs()
        fun bin(name: String, a: FloatArray) = bin(dir, name, a)
        val t0 = System.nanoTime(); File(dir, "figures.txt").writeText("${Cast.COUNT}"); repeat(Cast.COUNT) { bin("figure$it.bin", Cast.mesh(it)); val x = Cast.index(it) ?: ShortArray(0); File(dir, "figure$it.idx").writeBytes(ByteBuffer.allocate(x.size * 2).order(ByteOrder.LITTLE_ENDIAN).also { b -> x.forEach { v -> b.putShort(v) } }.array()) }; println("people: ${(System.nanoTime() - t0) / 1000000} ms");  bin("sails.bin", Builder.sails())
        Shaders.ALL.forEach { (n, s) -> File(dir, "$n.v").writeText(s.first); File(dir, "$n.f").writeText(s.second) }; bin("toy.bin", Builder.toy())
        val shots = StringBuilder("["); var first = true
        fun shot(name: String, town: Int, s: Street, t: Float, aspect: Float = 0.5625f) { s.step(0.02f, Offset.Zero); val f = s.frame(aspect, t); if (!first) shots.append(","); first = false
            shots.append(frameJson(name, "town$town", "sprites$town", aspect, f)) }
        places.indices.forEach { i ->
            val s = street(i); bin("town$i.bin", s.town.mesh); bin("sprites$i.bin", s.town.sprites); System.err.println("${places[i].name}: ${s.town.mesh.size / Mesh.STRIDE} corners, ${s.town.lamps.size} lamps")
            repeat(60) { s.step(0.05f, Offset(0f, -0.6f)) }; shot("${i}_gate", i, s, if (i == 1) 1f else 0f)
            val sq = s.town.stands.firstOrNull { it.site.look == Look.TOWNHALL } ?: s.town.stands.first { !it.open && it.site.look.wide }; s.enter(sq.front + Offset(kotlin.math.sin(sq.yaw), kotlin.math.cos(sq.yaw)) * 9f, sq.yaw); repeat(30) { s.step(0.05f, Offset.Zero) }; shot("${i}_hall", i, s, if (i == 1) 1f else 0.45f)
            val inn = s.town.stands.firstOrNull { it.site.look == Look.INN } ?: sq; s.enter(inn.front + Offset(kotlin.math.sin(inn.yaw), kotlin.math.cos(inn.yaw)) * 5f, inn.yaw + 0.35f); repeat(30) { s.step(0.05f, Offset.Zero) }; shot("${i}_inn", i, s, 1f)
            s.enter(Offset(0f, 8f), 0.6f); s.pitch = 0.95f; s.zoom = 60f; repeat(200) { s.step(0.05f, Offset.Zero) }; shot("${i}_above", i, s, if (i == 1) 0.8f else 0f, 1.2f)
        }
        rooms.forEachIndexed { i, r -> val s = inside(r, 7 + i); bin("room$i.bin", s.town.mesh); bin("roomsprites$i.bin", if (r.indoors) s.town.sprites else s.town.sprites + Climate.drops); repeat(20) { s.step(0.05f, Offset.Zero) }; val f = s.frame(0.75f, if (i % 3 == 2) 1f else 0f); shots.append(",").append(frameJson("r_${r.name}", "room$i", "roomsprites$i", 0.75f, f)); if (!r.indoors) shots.append(",").append(frameJson("n_${r.name}", "room$i", "roomsprites$i", 0.75f, s.frame(0.75f, if (i % 3 == 2) 0f else 1f)))
            if (r in setOf(Room.TAVERN, Room.HALL, Room.CHAMBER, Room.LIBRARY, Room.SHOP, Room.COUNCIL)) { s.enter(Offset(s.town.bounds.right - 0.7f, s.town.bounds.bottom - 0.9f), 0f); s.yaw = 0.72f; s.pitch = 0.42f; repeat(20) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("f_${r.name}", "room$i", "roomsprites$i", 1.4f, s.frame(1.4f, 0f))) } }
        for ((r, at, look) in listOf(Triple(Room.WATERSIDE, Offset(0f, -9.5f), 0f), Triple(Room.WATERSIDE, Offset(0f, -13f), 2.7f), Triple(Room.GATEWAY, Offset(0f, -10f), 0f), Triple(Room.LOOKOUT, Offset(0f, 3f), 0f), Triple(Room.GARDEN, Offset(3f, 1f), 1f), Triple(Room.GATEWAY, Offset(4.6f, 8f), -0.7f), Triple(Room.CAMP, Offset(5.4f, 4.4f), -0.7f), Triple(Room.WATERSIDE, Offset(-6f, -1f), 0.6f))) { val i = rooms.indexOf(r); val s = inside(r, 7 + i); s.enter(at, look); repeat(20) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("v_${r.name}_${(look * 10).toInt()}", "room$i", "roomsprites$i", 0.75f, s.frame(0.75f, if (r == Room.WATERSIDE) 0.5f else 0f))) }
        // The square of the neon city, by night and in the rain, from both sides.
        for ((n, w) in listOf("wahrstadt", "schleife", "liedmark", "aschezeit", "carmesin", "halvern").withIndex()) { val i = 84 + n; val r = RoomTown(Room.TAVERN, 7, w, emptyMap(), "out"); val s = Street(r); s.enter(r.start, 0f); s.populate((0..5).map { Figure("p$it", "P$it", "", Figure.Kind.FOLK) }); bin("room$i.bin", r.mesh); bin("worldsprites$i.bin", r.sprites + Climate.drops); repeat(30) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("u_$w", "room$i", "worldsprites$i", 0.75f, s.frame(0.75f, 0.6f))) }
        for ((n, w) in listOf("wahrstadt", "schleife", "liedmark", "aschezeit", "carmesin", "halvern").withIndex()) for ((k, r) in listOf(Room.PLAZA, Room.MARKET, Room.HARBOUR, Room.ALLEY).withIndex()) { val i = 60 + n * 4 + k; val s = inside(r, 7, w); bin("room$i.bin", s.town.mesh); bin("worldsprites$i.bin", s.town.sprites + Climate.drops); repeat(30) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("v_${w}_${r.name}", "room$i", "worldsprites$i", 0.75f, s.frame(0.75f, if (k % 2 == 0) 0.1f else 0.55f))) }
        // As tall as a thumb: kitchen and garden.
        for ((n, g) in listOf(false, true).withIndex()) { val i = 100 + n; val r = TinyTown(g, 7, "out"); val s = Street(r); s.enter(r.start, 0f); s.populate((0..5).map { Figure("p$it", "P$it", "", Figure.Kind.FOLK) }); bin("room$i.bin", r.mesh); bin("tinysprites$i.bin", r.sprites + Climate.drops); System.err.println("tiny $n: ${r.mesh.size / Mesh.STRIDE} corners")
            for ((k, at, look, t) in listOf(listOf("day", r.start, 0f, 0f), listOf("night", r.start, 0f, 1f), listOf("west", Offset(-6f, -2f), 1.4f, 0.2f), listOf("east", Offset(0f, 2f), -0.75f, 0.1f), listOf("back", Offset(0f, -9f), 2.9f, 0.4f))) { s.enter(at as Offset, look as Float); s.pitch = if (k == "back") 0.3f else 0.1f; repeat(30) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("t_${if (g) "garden" else "kitchen"}_$k", "room$i", "tinysprites$i", 0.75f, s.frame(0.75f, t as Float))) } }
        run { val r = RingTown(7, "out"); val s = Street(r); s.enter(r.start, 0f); s.populate((0..5).map { Figure("p$it", "P$it", "", Figure.Kind.FOLK) }); bin("room102.bin", r.mesh); bin("ringsprites.bin", r.sprites + Climate.drops); System.err.println("ring: ${r.mesh.size / Mesh.STRIDE} corners")
            for ((k, at, look, t) in listOf(listOf("day", r.start, 0f, 0f), listOf("night", r.start, 0f, 1f), listOf("west", Offset(-6f, -2f), 1.4f, 0.2f), listOf("east", Offset(0f, 2f), -0.75f, 0.1f), listOf("back", Offset(0f, -9f), 2.9f, 0.4f))) { s.enter(at as Offset, look as Float); s.pitch = if (k == "back") 0.3f else 0.1f; repeat(30) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("j_ring_$k", "room102", "ringsprites", 0.75f, s.frame(0.75f, t as Float))) } }
        // What stands before the windows in other worlds.
        for ((n, w) in listOf("aschezeit", "halvern", "neonia", "wahrstadt", "carmesin").withIndex()) { val i = 109 + n; val r = RoomTown(Room.WORKSHOP, 7, w, emptyMap(), "out"); val s = Street(r); s.enter(Offset(-2.4f, -1.4f), 0.35f); s.populate(emptyList()); bin("room$i.bin", r.mesh); bin("viewsprites$n.bin", r.sprites + Climate.drops); repeat(30) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("p_$w", "room$i", "viewsprites$n", 1f, s.frame(1f, 0.1f))) }
        // Aboard the Morning Glow.
        for ((n, r) in listOf(Room.WORKSHOP, Room.CHAMBER, Room.TAVERN, Room.LIBRARY, Room.WARD, Room.CLASSROOM).withIndex()) { val i = 103 + n; val s = Street(RoomTown(r, 7, "sternfahrt", emptyMap(), "out")).also { q -> q.enter((q.town as RoomTown).start, 0f); q.populate((0..5).map { Figure("p$it", "P$it", "", Figure.Kind.FOLK) }) }; bin("room$i.bin", s.town.mesh); bin("shipsprites$n.bin", s.town.sprites + Climate.drops); repeat(30) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("m_${r.name}", "room$i", "shipsprites$n", 0.75f, s.frame(0.75f, 0.6f))) }
        for ((n, r) in listOf(Room.ALLEY, Room.STAGE, Room.MARKET, Room.HARBOUR).withIndex()) { bin("room${95 + n}.bin", inside(r, 7, "neonia").town.mesh); bin("neosprites$n.bin", inside(r, 7, "neonia").town.sprites + Climate.drops); for ((k, t) in listOf("night" to 1f, "day" to 0f)) { val s = inside(r, 7, "neonia"); repeat(30) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("y_${r.name}_$k", "room${95 + n}", "neosprites$n", 0.75f, s.frame(0.75f, t))) } }
        run { bin("room94.bin", inside(Room.HARBOUR).town.mesh); bin("harboursprites.bin", inside(Room.HARBOUR).town.sprites + Climate.drops); for ((w, mesh) in listOf("velthar" to "room94", "neonia" to "room98")) { val s = inside(Room.HARBOUR, 7, w); s.enter(Offset(-4f, 3.4f), -0.8f); repeat(30) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("y_ship_$w", mesh, "harboursprites", 0.75f, s.frame(0.75f, 0.3f))) } }
        run { bin("room99.bin", inside(Room.PLAZA, 7, "neonia").town.mesh); bin("neoniasprites.bin", inside(Room.PLAZA, 7, "neonia").town.sprites + Climate.drops); for ((n, at, look, t, wet) in listOf(listOf("night", Offset(0f, 9f), 0f, 1f, 0f), listOf("day", Offset(0f, 9f), 0f, 0f, 0f), listOf("rain", Offset(-8f, 3f), -1.1f, 1f, 0.9f), listOf("bar", Offset(6.6f, 1.6f), -1.25f, 1f, 0f), listOf("shop", Offset(-8.2f, 1.2f), 1.2f, 1f, 0f), listOf("back", Offset(4f, -9.5f), 2.9f, 1f, 0f))) { val s = inside(Room.PLAZA, 7, "neonia"); s.climate = Climate(rain = wet as Float); s.enter(at as Offset, look as Float); repeat(30) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("x_$n", "room99", "neoniasprites", 0.75f, s.frame(0.75f, t as Float))) } }
        // A page as a film: every shot of it.
        for (r in listOf(Room.TAVERN, Room.BRIDGE)) { val i = rooms.indexOf(r); val s = inside(r, 7 + i); val c = app.velthar.data.Character(id = "y", name = "Erishti Rabenhain", tagline = "Runenmeisterin", categories = mapOf("Aussehen" to "lange schwarze Haare, violetter Mantel"))
            s.populate(listOf(Figure("me", "Tay", "", Figure.Kind.ME), Figure("y", "Erishti", app.velthar.ui.WITH_ME, Figure.Kind.COMPANION, character = c), Figure("npc:Hedda", "Hedda", app.velthar.ui.NEAR, Figure.Kind.FOLK), Figure("npc:Osdred", "Osdred", app.velthar.ui.NEAR, Figure.Kind.FOLK)))
            repeat(30) { s.step(0.05f, Offset.Zero) }
            val roles = listOf("Hedda", "Osdred", "Erishti Rabenhain", "Tay").map { app.velthar.ai.RadioPlay.Role(it) }
            val page = "Es riecht nach Rauch und nassem Holz. Hedda verschränkt die Arme. „Zoll ist Zoll“, knurrt Hedda und runzelt die Stirn. „Dann zahlen wir eben“, sagt Erishti und lächelt. „Nicht so hastig“, brummt Osdred und lacht. Osdred zeigt auf die Tür. „Ich habe nur Knöpfe“, sagt Tay und seufzt traurig. Niemand rührt sich."
            val film = app.velthar.game.Film.of(app.velthar.ai.RadioPlay.cast(page, roles), roles.map { it.name })
            val reel = app.velthar.ui.Reel(film, mapOf("Hedda" to "npc:Hedda", "Osdred" to "npc:Osdred", "Erishti Rabenhain" to "y", "Tay" to "me"), page)
            film.forEachIndexed { n, shot -> while (reel.at < n) reel.next(); repeat((shot.seconds * 0.5f / 0.05f).toInt()) { reel.tick(0.05f, s); s.step(0.05f, Offset.Zero) }; assertNotNull(s.film); shots.append(",").append(frameJson("k_${r.name}_${('a' + n)}_${shot.cut}", "room$i", "roomsprites$i", 0.5f, s.frame(0.5f, if (r == Room.BRIDGE) 0.45f else 1f))) } }
        // The same on a phone held sideways, with a dog who has something to say.
        run { val r = Room.CAMP; val i = rooms.indexOf(r); val s = inside(r, 7 + i); val dog = app.velthar.data.Character(id = "d", name = "Brösel", tagline = "Hund", categories = mapOf("Aussehen" to "braunes Fell"))
            s.populate(listOf(Figure("me", "Tay", "", Figure.Kind.ME), Figure("d", "Brösel", app.velthar.ui.WITH_ME, Figure.Kind.COMPANION, character = dog, pet = true), Figure("npc:Hedda", "Hedda", app.velthar.ui.NEAR, Figure.Kind.FOLK)))
            repeat(30) { s.step(0.05f, Offset.Zero) }; s.frame(2.1f, 1f)
            val film = app.velthar.game.Film.of(app.velthar.ai.RadioPlay.cast("Das Feuer knackt leise vor sich hin. „Wuff“, sagt Brösel. „Der Hund hat recht“, sagt Hedda. Niemand rührt sich.", listOf("Hedda", "Brösel").map { app.velthar.ai.RadioPlay.Role(it) }), listOf("Hedda", "Brösel", "Tay"))
            val reel = app.velthar.ui.Reel(film, mapOf("Hedda" to "npc:Hedda", "Brösel" to "d", "Tay" to "me"))
            film.forEachIndexed { n, shot -> while (reel.at < n) reel.next(); repeat((shot.seconds * 0.5f / 0.05f).toInt()) { reel.tick(0.05f, s); s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("q_${r.name}_${('a' + n)}_${shot.cut}", "room$i", "roomsprites$i", 2.1f, s.frame(2.1f, 1f))) } }
        // The other ways to draw a world.
        for (k in Skin.entries) for ((r, t) in listOf(Room.MARKET to 0f, Room.TAVERN to 1f, Room.WATERSIDE to 0.5f)) { val i = rooms.indexOf(r); val s = inside(r, 7 + i); s.skin = k; repeat(20) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("s_${r.name}_${k.name}", "room$i", "roomsprites$i", 0.6f, s.frame(0.6f, t))) }
        // Seasons and weather.
        for ((n, sky) in listOf("SNOW" to Climate(cover = 0.9f, flakes = 0.8f), "WINTER" to Climate(cover = 0.9f), "RAIN" to Climate(rain = 0.9f), "AUTUMN" to Climate(autumn = 1f), "ASH" to Climate(flakes = 0.6f, ash = true)))
            for ((r, k, t) in listOf(Triple(Room.MARKET, Skin.REAL, 0f), Triple(Room.WATERSIDE, Skin.REAL, 0.5f), Triple(Room.MARKET, Skin.ANIME, 0f), Triple(Room.MARKET, Skin.PIXEL, 0f), Triple(Room.PLAZA, Skin.REAL, 1f))) { val i = rooms.indexOf(r); val s = inside(r, 7 + i); s.skin = k; s.climate = sky; repeat(20) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("c_${n}_${r.name}_${k.name}", "room$i", "roomsprites$i", 0.6f, s.frame(0.6f, t))) }
        // What people do; everybody in a row, from the front, from behind, walking, running; one face, five moods.
        run { val i = rooms.indexOf(Room.PLAZA); val s = inside(Room.PLAZA, 7 + i); fun col(vararg c: Long) = c.map { androidx.compose.ui.graphics.Color(it) }
            val cloths = col(0xFF8C5A44, 0xFF5F7686, 0xFF6F7D5E, 0xFF7A4B63, 0xFF9A7A3C); val hairs = col(0xFF5A3A22, 0xFFC79A55, 0xFF2B211C, 0xFF9A3F24); val skins = col(0xFFF0CDB0, 0xFFE3B48F, 0xFFC68E66, 0xFF7E5236)
            fun who(k: Int, folk: Folk, x: Float, z: Float, yaw: Float, stride: Float = 0f, act: Act = Act.NONE, mien: Mien = Mien.CALM, speaks: Boolean = false, more: List<Extra> = emptyList(), t: Float = 1.3f) = Person("p$k", x, z, yaw, null, cloths[k % 5], if (folk.grey) col(0xFFB9B4AC)[0] else hairs[k % 4], skins[(k + k / 8) % 4], 0f, false, folk.tall, folk, more).let { p -> Street.figure(p, Figures.bones(Figures.Move(t + k * 0.4f, k * 1.3f, stride, act, 1f, mien, 1f, speaks, 0.2f))) }
            fun shot(name: String, aspect: Float, z: Float, zoom: Float, skin: Skin, row: List<Piece>, eye: Float = 0f) { s.enter(Offset(0f, z), 0f); s.zoom = zoom; s.skin = skin; s.pitch = eye; repeat(60) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson(name, "room$i", "roomsprites$i", aspect, Frame(s.frame(aspect, 0f).uniforms, row))) }
            for (half in 0..1) for ((n, back) in listOf("front" to 0f, "back" to 3.1416f, "walk" to 1.0f, "run" to 1.0f)) { val row = (0..7).flatMap { k -> who(half * 8 + k, Folk.entries[half * 8 + k], (k - 3.5f) * 0.95f + 0.3f, 6.6f, back, if (n == "walk") 0.5f else if (n == "run") 1.05f else 0f) }
                shot("p_${half}_$n", 1.9f, 9f, 1.6f, Skin.REAL, row, 0.1f); if (n == "front") for (k in listOf(Skin.ANIME, Skin.PIXEL)) shot("q_${half}_${k.name}", 1.9f, 9f, 1.6f, k, row, 0.1f) }
            for (h in 0..1) shot("a_$h", 1.9f, 9f, 1.6f, Skin.REAL, Act.entries.drop(h * 8).take(8).flatMapIndexed { n, act -> who(n + 1, listOf(Folk.MAN, Folk.WOMAN, Folk.ROVER, Folk.SMITH)[n % 4], (n - 3.5f) * 0.95f + 0.3f, 6.6f, 0.35f, act = act) }, 0.1f)
            shot("g_0", 1.9f, 9f, 1.6f, Skin.REAL, (0..7).flatMap { n -> who(n + 1, listOf(Folk.LADY, Folk.GRANNY)[n / 7], (n - 3.5f) * 0.95f + 0.3f, 6.6f, listOf(0.35f, 1.5f, 0.35f, 1.2f, 0.35f, -0.7f, 3.1f, 0.35f)[n], if (n in 1..3) 1f else 0f, if (n > 3) listOf(Act.SIT, Act.SIT, Act.NONE, Act.WAVE)[n - 4] else Act.NONE, t = n * 0.23f) }, 0.1f)
            for (h in 0..1) shot("x_$h", 1.9f, 9f, 1.6f, Skin.REAL, Extra.entries.drop(h * 8).take(8).flatMapIndexed { n, e -> who(n + 1, if (e >= Extra.SMALL_HORNS) Folk.CHILD else Folk.ROVER, (n - 3.5f) * 0.95f + 0.3f, 6.6f, 0.35f, more = listOf(e)) }, 0.1f)
            fun beasts(name: String, k: Skin, all: List<Animals.Kind>, look: Float, stride: Float) = shot("z_${name}_${k.name}", 1.9f, 9f, 1.2f, k, all.flatMapIndexed { m, b -> fun arr(c: androidx.compose.ui.graphics.Color) = floatArrayOf(c.red, c.green, c.blue)
                listOf(Piece(Street.FIGURE + Cast.ANIMAL + b.ordinal, M4.place((m - (all.size - 1) / 2f) * 5.6f / all.size + 0.3f, 0.06f, 6.6f, look, minOf(1.4f, 0.8f / b.tall)), floatArrayOf(0f, 0f, 2f, 0f), arr(b.fur), arr(b.fur), arr(b.under(b.fur)), FloatArray(4), Animals.bones(b, 0.4f + m, 0.6f * m, stride))) }, 0.05f)
            for ((h, all) in Animals.Kind.entries.chunked(5).withIndex()) { for (k in listOf(Skin.REAL, Skin.ANIME, Skin.PIXEL)) beasts("${h}_still", k, all, 0.7f, 0f); beasts("${h}_walk", Skin.REAL, all, 1.2f, 0.35f); beasts("${h}_run", Skin.REAL, all, 1.2f, 1f) }
            run { val i = rooms.indexOf(Room.PLAZA); val s = inside(Room.PLAZA, 7 + i); s.enter(Offset(0f, 9.5f), 0f); s.begin = Offset(0f, 9.5f); s.zoom = 2.2f; s.pitch = 0.12f; s.populate(listOf("ysolde", "brann", "kaelen", "dagny", "mirelle").map { id -> val c = app.velthar.data.Templates.companion(id)!!.toCharacter(); Figure(id, c.name, app.velthar.ui.NEAR, Figure.Kind.COMPANION, character = c) }); repeat(60) { s.step(0.05f, Offset.Zero) }
                shots.append(",").append(frameJson("y_pets", "room$i", "roomsprites$i", 1.5f, s.frame(1.5f, 0f)))
                val far = inside(Room.PLAZA, 7 + i); val ysolde = app.velthar.data.Templates.companion("ysolde")!!.toCharacter(); far.populate(listOf(Figure("ysolde", "Erishti", app.velthar.ui.WITH_ME, Figure.Kind.COMPANION, character = ysolde))); far.enter(Offset(4f, 9f), 0.4f); repeat(26) { far.step(0.05f, Offset(-0.5f, -0.9f)) }; far.yaw += 0.9f; shots.append(",").append(frameJson("y_fly", "room$i", "roomsprites$i", 1.5f, far.frame(1.5f, 0f))) }
            for (k in listOf(Skin.REAL, Skin.ANIME, Skin.PIXEL)) { val i = rooms.indexOf(Room.PLAZA); val s = inside(Room.PLAZA, 7 + i); s.skin = k; val all = listOf("ssarik", "ulf"); s.populate(all.map { id -> val c = app.velthar.data.Guests.ALL.first { it.t.id == id }.t.toCharacter(); Figure(id, c.name, app.velthar.ui.NEAR, Figure.Kind.COMPANION, character = c) }); s.enter(Offset(0f, 9.5f), 0f); s.begin = Offset(0f, 9.5f); s.zoom = 2.2f; s.pitch = 0.1f; repeat(60) { s.step(0.05f, Offset.Zero) }
                shots.append(",").append(frameJson("x_beasts_${k.name}", "room$i", "roomsprites$i", 1f, s.frame(1f, 0f))) }
            for (r in listOf(Room.HARBOUR, Room.GRAVEYARD, Room.RUINS, Room.PASS, Room.DESERT, Room.ALLEY, Room.WATERSIDE, Room.CAMP, Room.BRIDGE, Room.CAVE, Room.DUNGEON, Room.SHIP, Room.WOODS, Room.GATEWAY)) for ((n, look) in listOf(0.7f, 2.4f, 3.6f, 5.2f).withIndex()) { val i = rooms.indexOf(r); val s = inside(r, 7 + i); s.enter(Offset(0f, 2f), look); repeat(20) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("round_${r}_$n", "room$i", "roomsprites$i", 0.75f, s.frame(0.75f, if (n == 2) 1f else 0f))) }
            for (r in listOf(Room.WOODS, Room.GARDEN, Room.HARBOUR)) { val i = rooms.indexOf(r); val s = inside(r, 7 + i); val c = s.wild.first().body; val l = kotlin.math.hypot(c.x, c.z).coerceAtLeast(1f); s.enter(Offset(c.x - c.x / l * 2.6f, c.z - c.z / l * 2.6f), kotlin.math.atan2(-c.x, -c.z) + 0.25f); s.zoom = 3.4f; repeat(12) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("wild_${r.name}", "room$i", "roomsprites$i", 0.75f, s.frame(0.75f, 0f))) }
            run { val i = rooms.indexOf(Room.PLAZA); val s = inside(Room.PLAZA, 7 + i); s.enter(Offset(0f, 9.5f), 0f); s.begin = Offset(0f, 9.5f); s.zoom = 2.6f; s.pitch = 0.16f; val own = app.velthar.data.Templates.COMPANIONS.map { it.toCharacter() }.filter { it.fromTemplate in listOf("aurel", "pim", "sorrel", "vex") }
                s.populate(own.map { c -> Figure(c.name, c.name, app.velthar.ui.NEAR, Figure.Kind.COMPANION, character = c) }); repeat(60) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("wild_pets", "room$i", "roomsprites$i", 0.9f, s.frame(0.9f, 0f))) }
            run { val k = 0; val s = street(k); val dog = s.wild.first { it.body.beast == Animals.Kind.DOG }.body; repeat(40) { s.step(0.05f, Offset.Zero) }; s.enter(Offset(dog.x + 0.75f, dog.z + 0.2f), 0.9f); s.zoom = 3.4f; s.pitch = 0.2f; repeat(20) { s.step(0.05f, Offset.Zero) }; s.stroke(dog); repeat(26) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("w_stroke", "town$k", "sprites$k", 0.9f, s.frame(0.9f, 0f)))
                places.indices.firstNotNullOfOrNull { p -> street(p).let { q -> q.town.stands.firstOrNull { it.site.look == Look.TENTS }?.let { Triple(p, q, it) } } }?.let { (p, q, c) -> q.enter(Offset(c.x, c.z + 9f), 0f); repeat(20) { q.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("w_tents", "town$p", "sprites$p", 0.9f, q.frame(0.9f, 0f))) }
                val hen = s.wild.first { it.body.beast == Animals.Kind.CHICKEN }.body; val b = street(k); b.enter(Offset(hen.x + 3.4f, hen.z + 3.4f), 0.78f); b.zoom = 3f; repeat(10) { b.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("w_hens", "town$k", "sprites$k", 0.9f, b.frame(0.9f, 0f)))
                val horse = b.wild.first { it.body.beast == Animals.Kind.HORSE }.body; b.enter(Offset(horse.x + 2.6f, horse.z + 2.8f), 0.75f); repeat(30) { b.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("w_horse", "town$k", "sprites$k", 0.9f, b.frame(0.9f, 0f)))
                val raven = b.wild.first { it.body.beast == Animals.Kind.RAVEN }.body; b.enter(Offset(raven.x + 1.6f, raven.z + 1.6f), 0.78f); repeat(13) { b.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("w_raven", "town$k", "sprites$k", 0.9f, b.frame(0.9f, 0f))) }
            // The picture behind the loading bar of a town.
            shot("key_town", 0.56f, 7.6f, 2.4f, Skin.REAL, who(3, Folk.MAGE, -0.95f, 4.6f, 0.45f, act = Act.POINT, more = listOf(Extra.POINTED)) + who(2, Folk.ROVER, 0.55f, 5.0f, -0.2f, act = Act.WAVE, mien = Mien.GLAD, speaks = true) + who(1, Folk.CHILD, -0.2f, 5.6f, 0.2f, act = Act.LAUGH, mien = Mien.GLAD) + who(7, Folk.SMITH, 1.55f, 3.6f, -0.5f, act = Act.CROSSED) + who(5, Folk.GRANNY, -1.9f, 3.2f, 0.6f), 0.02f)
            for (f in listOf(Folk.WOMAN, Folk.MAN)) for (k in listOf(Skin.REAL, Skin.ANIME, Skin.PIXEL)) shot("mien_${f.name}_${k.name}", 1.9f, 9f, 0.9f, k, Mien.entries.flatMap { m -> who(3, f, (m.ordinal - 2f) * 0.9f + 0.34f, 7.2f, 0.1f, mien = m, speaks = m == Mien.GLAD) }, -0.1f)
        }
        File(dir, "shots.json").writeText(shots.append("]").toString())
    }
}
