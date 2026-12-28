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
private fun frameJson(name: String, town: String, sprites: String, aspect: Float, f: Frame) = "{\"name\":\"$name\",\"town\":\"$town\",\"sprites\":\"$sprites\",\"aspect\":$aspect,\"u\":{" + f.uniforms.entries.joinToString(",") { "\"${it.key}\":${arr(it.value)}" } + "},\"p\":[" + f.pieces.joinToString(",") { "{\"m\":${it.mesh},\"model\":${arr(it.model)},\"anim\":${arr(it.anim)},\"cloth\":${arr(it.cloth)},\"hair\":${arr(it.hair)},\"skin\":${arr(it.skin)},\"pose\":${arr(it.pose)},\"body\":${arr(it.build?.body ?: FloatArray(4))},\"limb\":${arr(it.build?.limb ?: FloatArray(4))},\"face\":${arr(it.build?.face ?: FloatArray(4))},\"more\":${arr(it.build?.more ?: FloatArray(4))}}" } + "]" + (f.mirror?.let { m -> ",\"mirror\":{" + m.entries.joinToString(",") { "\"${it.key}\":${arr(it.value)}" } + "}" } ?: "") + "}"
private fun bin(dir: File, name: String, a: FloatArray) = File(dir, name).writeBytes(ByteBuffer.allocate(a.size * 4).order(ByteOrder.LITTLE_ENDIAN).also { b -> a.forEach { b.putFloat(it) } }.array())
/** One picture with its own town, for a browser to draw. */
internal fun writeFrame(dir: File, name: String, town: Ground, f: Frame, aspect: Float) { dir.mkdirs(); bin(dir, "$name.town.bin", town.mesh); bin(dir, "$name.sprites.bin", if (town.indoors) town.sprites else town.sprites + Climate.drops); File(dir, "$name.frame.json").writeText(frameJson(name, "$name.town", "$name.sprites", aspect, f)) }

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
        assertEquals(Folk.CHILD, folkOf("tiny forest gremlin", 0, "velthar")); assertEquals(Folk.GUARD, folkOf("tall adult woman warrior, chainmail", 0, "velthar")); assertEquals(Folk.NOBLE, folkOf("slender adult man, elegant aristocrat", 0, "velthar")) }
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
    private fun built(who: Folk) = Physique.of(who, null, 7).wearing(who, emptyList())
    /** Everybody can be told by the outline alone, and nobody is out of all proportion. */
    @Test fun nobodyIsBuiltLikeTheNext() {
        val all = Folk.entries.map { it to Physique.of(it, null, 7) }
        for ((who, b) in all) { assertTrue("$who", (b.body + b.limb + b.face).all { it.isFinite() && it in -0.2f..2f }); assertTrue("$who ${b.legs}", b.legs in 0.55f..1.15f) }
        assertTrue(all.map { (_, b) -> b.body.toList() + b.legs }.distinct().size >= all.size * 2 / 3)
        val same = Physique.of(Folk.MAN, null, 7); assertTrue(same == Physique.of(Folk.MAN, null, 7) && same != Physique.of(Folk.MAN, null, 8))
    }
    @Test fun everyBodyIsWholeAndLight() { for (i in 0 until PersonMesh.COUNT) { val a = PersonMesh.of(i); val n = a.size / Mesh.STRIDE; assertTrue("$i: $n corners", n in 300..50000 && n % 3 == 0); assertTrue("$i", a.all { it.isFinite() })
        if (i < 2 * PersonMesh.FOLK) { val y = (0 until n).map { a[it * Mesh.STRIDE + 1] }; assertTrue("$i stands on the ground", y.min() in -0.06f..0.08f); assertTrue("$i is ${y.max()} tall", y.max() in 1.75f..2.0f); assertTrue(PersonMesh.of(i % PersonMesh.FOLK).size > PersonMesh.of(i % PersonMesh.FOLK + PersonMesh.FOLK).size * 2) } } }
    @Test fun aCallShowsAFace() { for (r in Room.entries.filter { it.indoors }) { val s = inside(r); s.callAt(Offset(0f, 0.5f)); s.populate(listOf(Figure("a", "A", app.velthar.ui.NEAR, Figure.Kind.COMPANION))); repeat(9) { s.step(0.05f, Offset.Zero) }; val p = s.people.single()
        assertEquals("$r", Street.CALL, kotlin.math.hypot(p.x - s.x, p.z - s.z), 0.05f); assertTrue("only they are in the picture", s.frame(0.46f, 0f).pieces.any { it.mesh == Street.PEOPLE + p.folk.ordinal }) } }
    @Test fun onlyTheNearestTurnsToYou() { val s = inside(Room.PLAZA); val p = s.people[0]; s.enter(Offset(p.x, p.z + 1f), 0f); repeat(60) { s.step(0.05f, Offset.Zero) }; assertTrue(s.people.count { kotlin.math.abs(it.yaw - it.home) > 0.05f } <= 1) }
    @Test fun wordsBecomeClothes() {
        val d = dressOf("adult woman bard, short copper red hair, dark skin, green eyes, blue travelling coat"); assertEquals(0f, d.hat); assertEquals(dressOf("copper hair").hair, d.hair); assertEquals(dressOf("blauer Mantel").cloth, d.cloth); assertNotNull(d.skin)
        assertEquals(4f, dressOf("lange schwarze Haare").hat); val none = dressOf(""); assertNull(none.cloth); assertNull(none.hair); assertNull(none.hat)
    }

    @Test fun export() {
        val dir = System.getenv("VELTHAR_STREET")?.let(::File) ?: return; dir.mkdirs()
        fun bin(name: String, a: FloatArray) = bin(dir, name, a)
        val t0 = System.nanoTime(); (0 until PersonMesh.COUNT).forEach { bin("person$it.bin", PersonMesh.of(it)) }; println("people: ${(System.nanoTime() - t0) / 1000000} ms");  bin("pet.bin", Builder.pet()); bin("sails.bin", Builder.sails())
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
        rooms.forEachIndexed { i, r -> val s = inside(r, 7 + i); bin("room$i.bin", s.town.mesh); bin("roomsprites$i.bin", if (r.indoors) s.town.sprites else s.town.sprites + Climate.drops); repeat(20) { s.step(0.05f, Offset.Zero) }; val f = s.frame(0.75f, if (i % 3 == 2) 1f else 0f); shots.append(",").append(frameJson("r_${r.name}", "room$i", "roomsprites$i", 0.75f, f)); if (!r.indoors) shots.append(",").append(frameJson("n_${r.name}", "room$i", "roomsprites$i", 0.75f, s.frame(0.75f, if (i % 3 == 2) 0f else 1f))) }
        for ((r, at, look) in listOf(Triple(Room.WATERSIDE, Offset(0f, -9.5f), 0f), Triple(Room.WATERSIDE, Offset(0f, -13f), 2.7f), Triple(Room.GATEWAY, Offset(0f, -10f), 0f), Triple(Room.LOOKOUT, Offset(0f, 3f), 0f), Triple(Room.GARDEN, Offset(3f, 1f), 1f))) { val i = rooms.indexOf(r); val s = inside(r, 7 + i); s.enter(at, look); repeat(20) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("v_${r.name}_${(look * 10).toInt()}", "room$i", "roomsprites$i", 0.75f, s.frame(0.75f, if (r == Room.WATERSIDE) 0.5f else 0f))) }
        // The other ways to draw a world.
        for (k in Skin.entries) for ((r, t) in listOf(Room.MARKET to 0f, Room.TAVERN to 1f, Room.WATERSIDE to 0.5f)) { val i = rooms.indexOf(r); val s = inside(r, 7 + i); s.skin = k; repeat(20) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("s_${r.name}_${k.name}", "room$i", "roomsprites$i", 0.6f, s.frame(0.6f, t))) }
        // Seasons and weather.
        for ((n, sky) in listOf("SNOW" to Climate(cover = 0.9f, flakes = 0.8f), "WINTER" to Climate(cover = 0.9f), "RAIN" to Climate(rain = 0.9f), "AUTUMN" to Climate(autumn = 1f), "ASH" to Climate(flakes = 0.6f, ash = true)))
            for ((r, k, t) in listOf(Triple(Room.MARKET, Skin.REAL, 0f), Triple(Room.WATERSIDE, Skin.REAL, 0.5f), Triple(Room.MARKET, Skin.ANIME, 0f), Triple(Room.MARKET, Skin.PIXEL, 0f), Triple(Room.PLAZA, Skin.REAL, 1f))) { val i = rooms.indexOf(r); val s = inside(r, 7 + i); s.skin = k; s.climate = sky; repeat(20) { s.step(0.05f, Offset.Zero) }; shots.append(",").append(frameJson("c_${n}_${r.name}_${k.name}", "room$i", "roomsprites$i", 0.6f, s.frame(0.6f, t))) }
        // What people do, as people and as toys.
        for (k in Skin.entries) { val i = rooms.indexOf(Room.PLAZA); val s = inside(Room.PLAZA, 7 + i); s.skin = k; s.enter(Offset(0f, 9.2f), 0f); repeat(8) { s.step(0.05f, Offset.Zero) }; val f = s.frame(1.9f, 0.15f)
            val row = Act.entries.mapIndexed { n, act -> val p = Person("a$n", 0f, 0f, 0f, null, androidx.compose.ui.graphics.Color(0xFF5F7686), androidx.compose.ui.graphics.Color(0xFF5A3A22), androidx.compose.ui.graphics.Color(0xFFE3B48F), 0f, false, 1f); val who = listOf(Folk.MAN, Folk.KEEPER, Folk.WOMAN, Folk.CITY_WOMAN, Folk.GUARD, Folk.NOBLE, Folk.RANGER, Folk.COOK)[n % 8]; p.phase = n.toFloat()
                Piece(if (k == Skin.TOY) Street.TOY else Street.PEOPLE + who.ordinal, M4.place((n % 8 - 3.5f) * 0.95f + n / 8 * 0.45f, 0.06f, 6.3f - n / 8 * 1.5f, 0.45f, 1f), floatArrayOf(p.phase, 0f, 1f, 0f), floatArrayOf(0.5f, 0.35f + n * 0.05f, 0.4f), floatArrayOf(0.36f, 0.23f, 0.14f), floatArrayOf(0.89f, 0.71f, 0.56f), floatArrayOf(act.ordinal.toFloat(), 1f, if (k == Skin.TOY) (n % 5).toFloat() else 0f, if (k == Skin.TOY) 1f else 0f), if (k == Skin.TOY) null else built(who)) }
            shots.append(",").append(frameJson("a_${k.name}", "room$i", "roomsprites$i", 1.9f, Frame(f.uniforms, row))) }
        // Everybody in a row, from the front, from behind, in mid-stride, and their faces.
        run { val i = rooms.indexOf(Room.PLAZA); val s = inside(Room.PLAZA, 7 + i)
            val cloths = listOf(0xFF8C5A44, 0xFF5F7686, 0xFF6F7D5E, 0xFF7A4B63, 0xFF9A7A3C).map { androidx.compose.ui.graphics.Color(it) }; val hairs = listOf(0xFF5A3A22, 0xFFC79A55, 0xFF2B211C, 0xFF9A3F24).map { androidx.compose.ui.graphics.Color(it) }; val skins = listOf(0xFFF0CDB0, 0xFFE3B48F, 0xFFC68E66, 0xFF7E5236).map { androidx.compose.ui.graphics.Color(it) }
            for (half in 0..1) for ((n, back) in listOf("front" to 0f, "back" to 3.1416f, "side" to 1.3f)) { s.enter(Offset(0f, 9f), 0f); s.zoom = 1.6f; repeat(60) { s.step(0.05f, Offset.Zero) }
                val f = s.frame(1.9f, 0f); val grey = androidx.compose.ui.graphics.Color(0xFFB9B4AC); fun a(c: androidx.compose.ui.graphics.Color) = floatArrayOf(c.red, c.green, c.blue)
                val row = (0..7).map { k -> val who = Folk.entries[half * 8 + k]; Piece(Street.PEOPLE + who.ordinal, M4.place((k - 3.5f) * 0.86f + 0.3f, 0.06f, 7.2f, back, who.tall), floatArrayOf(k * 1.3f, if (n == "side") 0.8f else 0f, 1f, 0f), a(cloths[(k + half) % 5]), a(if (who.grey) grey else hairs[k % 4]), a(skins[(k + half) % 4]), build = built(who)) }
                if (n == "front") for (k in listOf(Skin.ANIME, Skin.PIXEL)) shots.append(",").append(frameJson("q_${half}_${k.name}", "room$i", "roomsprites$i", 1.9f, Frame(f.uniforms + ("uStyle" to floatArrayOf(k.ordinal.toFloat())), row)))
                shots.append(",").append(frameJson("p_${half}_$n", "room$i", "roomsprites$i", 1.9f, Frame(f.uniforms, row)))
                if (n == "front") for (k in 0..7) { s.enter(Offset(0f, 9f), 0f); s.zoom = 0.3f; s.pitch = 0f; repeat(5) { s.step(0.02f, Offset.Zero) }; val g = s.frame(0.8f, 0f); val who = Folk.entries[half * 8 + k]; val tall = who.tall
                    shots.append(",").append(frameJson("h_${half * 8 + k + 10}", "room$i", "roomsprites$i", 0.8f, Frame(g.uniforms, listOf(Piece(Street.PEOPLE + who.ordinal, M4.place(0.35f, 1.62f - 1.6f * tall, 8.25f, 0.35f, tall), floatArrayOf(1.1f, 0f, 1f, 0f), a(cloths[(k + half) % 5]), a(if (who.grey) grey else hairs[k % 4]), a(skins[(k + half) % 4]), build = built(who))))))
                    shots.append(",").append(frameJson("i_${half * 8 + k + 10}", "room$i", "roomsprites$i", 0.8f, Frame(g.uniforms + ("uStyle" to floatArrayOf(2f)), listOf(Piece(Street.PEOPLE + who.ordinal, M4.place(0.35f, 1.62f - 1.6f * tall, 8.25f, 0.35f, tall), floatArrayOf(1.1f, 0f, 1f, 0f), a(cloths[(k + half) % 5]), a(if (who.grey) grey else hairs[k % 4]), a(skins[(k + half) % 4]), build = built(who)))))) }
            }
            // One face, five moods, silent and speaking.
            for (who in listOf(Folk.WOMAN, Folk.MAN)) for (k in listOf(Skin.REAL, Skin.ANIME, Skin.PIXEL)) { s.enter(Offset(0f, 9f), 0f); s.zoom = 0.9f; s.pitch = 0f; repeat(9) { s.step(0.02f, Offset.Zero) }; val g = s.frame(1.9f, 0f)
                shots.append(",").append(frameJson("mien_${who.name}_${k.name}", "room$i", "roomsprites$i", 1.9f, Frame(g.uniforms + ("uStyle" to floatArrayOf(if (k == Skin.REAL) 0f else k.ordinal.toFloat())), Mien.entries.map { m -> Piece(Street.PEOPLE + who.ordinal, M4.place((m.ordinal - 2f) * 0.3f + 0.34f, 1.62f - 1.6f * who.tall, 8.25f, 0.1f, who.tall), floatArrayOf(1.1f, 0f, 1f, 0f), floatArrayOf(0.4f, 0.45f, 0.5f), floatArrayOf(0.36f, 0.23f, 0.14f), floatArrayOf(0.89f, 0.71f, 0.56f), floatArrayOf(0f, 0f, m.ordinal + 0.9f, if (m == Mien.GLAD) -1f else 0f), built(who)) }))) }
        }
        File(dir, "shots.json").writeText(shots.append("]").toString())
    }
}
