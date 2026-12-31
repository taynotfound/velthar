package app.velthar.ui

import app.velthar.data.callName
import androidx.compose.foundation.verticalScroll
import app.velthar.data.tr
import app.velthar.data.canDm
import android.app.Application
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.swipeUp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.velthar.AppViewModel
import app.velthar.ai.LocalModels
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders key screens to PNGs (build/outputs/roborazzi) so the UI can be reviewed without a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
open class ScreenshotTest {
    /** With -Dvelthar.split a full run shares the screens between this class and [ScreenshotOtherHalfTest], so two workers can draw at once. */
    protected open val half = 0
    @get:Rule(order = 0) val share = org.junit.rules.TestRule { base, d -> object : org.junit.runners.model.Statement() { override fun evaluate() {
        org.junit.Assume.assumeTrue(if (System.getProperty("velthar.split") == null) half == 0 else Math.floorMod(d.methodName.hashCode(), 2) == half)
        // VELTHAR_SMALL=1: the same pictures on a small phone with large letters. VELTHAR_LIGHT=1: by day.
        if (System.getenv("VELTHAR_SMALL") != null) { org.robolectric.RuntimeEnvironment.setQualifiers("w360dp-h640dp-night-xhdpi"); org.robolectric.RuntimeEnvironment.setFontScale(1.5f) }
        if (System.getenv("VELTHAR_WIDE") != null) org.robolectric.RuntimeEnvironment.setQualifiers("w891dp-h411dp-land-night-xhdpi"); base.evaluate()   // VELTHAR_WIDE=1: held sideways
        } } }
    @get:Rule(order = 1) val compose = createComposeRule()

    private fun vm() = AppViewModel(ApplicationProvider.getApplicationContext<Application>()).also { if (System.getenv("VELTHAR_EN") != null) { it.updateSettings { s -> s.copy(language = "en") }; app.velthar.data.Lang.en = true } }   // VELTHAR_EN=1: in English

    private fun shot(name: String, page: Int, advance: Long = 4_000) {
        val vm = vm()
        compose.mainClock.autoAdvance = false   // endless animations would never let the UI idle
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { OnboardingScreen(vm, page) } } }
        compose.mainClock.advanceTimeBy(advance)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun welcome() = shot("01_welcome", 0)
    @Test fun device() = shot("02_device", 1)
    @Test fun ai() = shot("03_ai", 2)
    @Test fun player() = shot("04_player", 3)
    @Test fun filters() = shot("05_filters", 5)
    @Test fun notifications() = shot("06_notify", 6)
    @Test fun done() = shot("06b_done_confetti", 7, advance = 700)
    @Test fun experiences() = shot("04b_experiences", 5)

    @Test fun downloadDialog() {
        val vm = vm()
        vm.askDownload = LocalModels.PRESETS[1]
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { DownloadChoiceDialog(vm) } } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/07_download_dialog.png")
    }

    private fun appShot(name: String, setup: (AppViewModel) -> Unit = {}, tabIndex: Int = 0) {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        setup(vm)
        if (tabIndex > 0) vm.updateSettings { it.copy(tabBar = true) }   // the other tabs are shot through the classic bar
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { app.velthar.AppNav(vm) } } }
        compose.mainClock.advanceTimeBy(1_500)
        if (tabIndex > 0) {
            compose.mainClock.autoAdvance = true
            compose.onNodeWithText(app.velthar.Tab.entries[tabIndex].label, useUnmergedTree = true).performClick()
            compose.waitForIdle()
            compose.mainClock.autoAdvance = false
            compose.mainClock.advanceTimeBy(1_500)
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun home() = appShot("08_home")
    // World and Profile aren't tabs any more: opened from the Stories header and the avatar on Start.
    @Test fun world() = appShot("09_world", { it.pendingNav = app.velthar.Screen.World })
    @Test fun profile() = appShot("10_profile", { it.pendingNav = app.velthar.Screen.Profile })

    /** Somebody made with a cat: the cat has moved in, and its first chat. */
    @Test fun petMovedIn() = appShot("11p_pet_moved_in", { ownWithCat(it) }, tabIndex = 2)
    @Test fun petChat() = screen("11q_pet_chat", { vm -> ChatScreen(vm, vm.petOf(vm.profile.characters.first { it.name == "Mara Voss" })!!.id, {}) {} }) { vm -> ownWithCat(vm) }
    private fun ownWithCat(vm: AppViewModel) { vm.saveCharacter(app.velthar.data.Character(name = "Mara Voss", tagline = tr("Leuchtturmwärterin, die mit Geistern Karten spielt", "Lighthouse keeper who plays cards with ghosts"), emoji = "🕯️",
        categories = mapOf("Backstory" to tr("Lebt seit zehn Jahren mit einem Kater namens Mimir im Leuchtturm.", "Has lived in the lighthouse for ten years with a cat named Mimir.")))); vm.adoptTemplate(app.velthar.data.Templates.companion("brann")!!) }
    private fun boardShot(kind: String, moves: Int, mine: Int = 0) = screen("60_board_$kind", { vm -> BoardScreen(vm, emptyList(), {}, {}) }) { vm -> val ids = settle(vm, "velthar"); vm.updateSettings { it.copy(streetView = false) }; val b = app.velthar.game.Boards; var g = b.start(kind, ids[1], vm.character(ids[1])!!.name.substringBefore(" "), 1, mine, 7, if (kind == "ludo") listOf(ids[0], ids[2]).map { app.velthar.data.DiceSeat(it, vm.character(it)!!.name.substringBefore(" ")) } else emptyList()); val r = b.rules(kind); val rnd = kotlin.random.Random(3)
        while ((g.moves.size < moves || b.at(g).let { p -> p.turn != mine || r.moves(p).firstOrNull()?.taps?.get(0).let { it != null && it < 0 } }) && g.winner == null) { val p = b.at(g); g = b.put(g, b.think(r, p, 1, rnd)!!) }; vm.updateProfile { it.copy(board = g.copy(line = "*nimmt den Stein vom Brett* Der stand da so allein.")) } }
    @Test fun boardChess() = boardShot("chess", 24)
    @Test fun boardDraughts() = boardShot("draughts", 40)
    @Test fun boardMill() = boardShot("mill", 16)
    @Test fun boardHalma() = boardShot("halma", 24)
    @Test fun boardLudo() = boardShot("ludo", 150)
    @Test fun boardBackgammon() = boardShot("backgammon", 30)
    @Test fun boardFour() = boardShot("four", 18)
    /** A finger on the board moves a piece, a wrong one doesn't, the other one answers, and a throw is a button. */
    @Test fun boardIsPlayedByTouch() { lateinit var m: AppViewModel; screen("60_board_touch", { vm -> BoardScreen(vm, emptyList(), {}, {}) }) { vm -> m = vm; val ids = settle(vm, "velthar"); vm.startBoard("chess", listOf(ids[0]), 0, true, 3) }
        fun touch(x: Float, y: Float) { compose.onNodeWithContentDescription(tr("Spielbrett", "Board")).performTouchInput { click(androidx.compose.ui.geometry.Offset(width * x, height * y)) }; compose.mainClock.advanceTimeBy(300) }
        fun at(f: Int, r: Int) = touch(0.03f + 0.94f * (f + 0.5f) / 8, 0.03f + 0.94f * (r + 0.5f) / 8)
        at(4, 6); at(4, 3); assertEquals(0, m.board!!.moves.size); at(4, 6); at(4, 4); assertEquals(listOf(52, 36), m.board!!.moves.single().taps)
        kotlinx.coroutines.runBlocking { m.boardAnswer() }; assertEquals(2, m.board!!.moves.size); assertEquals(0, app.velthar.game.Boards.at(m.board!!).turn)
        m.startBoard("ludo", m.wolfFolk().map { it.id }, 1, true, 3); compose.mainClock.advanceTimeBy(500); assertEquals(2, m.board!!.more.size); compose.onNodeWithText(tr("🎲 Würfeln", "🎲 Throw")).performClick(); assertEquals(1, m.board!!.moves.size) }
    @Test fun boardSetUp() = screen("60_board_setup", { vm -> BoardScreen(vm, emptyList(), {}, {}) }) { settle(it, "velthar") }
    @Test fun groupRows() = appShot("11b_groups", { vm -> listOf(0, 1, 2, 3).forEach { vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[it]) }; val ids = vm.profile.characters.filter { !it.isPlayer }.map { it.id }
        vm.createGroup(ids.take(3)).let { id -> val g = vm.group(id)!!; val who = vm.character(ids[1])!!; val said = (listOf(app.velthar.data.ChatMessage("user", "Wer hat den Kuchen gegessen?"), app.velthar.data.ChatMessage("assistant", "*zeigt auf die Krümel* Ich sage nichts ohne Zeugen.", speaker = who.name))); vm.updateProfile { p -> p.copy(groups = p.groups.map { if (it.id == id) g.copy(messages = said) else it }) } }; vm.createGroup(ids.takeLast(2)) }, tabIndex = 2)
    @Test fun companions() = appShot("11_companions", { it.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0]); it.adoptTemplate(app.velthar.data.Templates.COMPANIONS[4]) }, tabIndex = 2)
    @Test fun stories() = appShot("12_stories", tabIndex = 3)
    /** Every scenario's cover at once, and the sheet before it starts. */
    @Test fun aCoverPressedFlat() = screen("12g_flat", { _ -> androidx.compose.foundation.layout.Column { for (r in Room.entries) for (h in listOf(0, 1, 5)) ScenePainting(View(r, 1f, Weather.SNOW, "velthar", 3), Modifier.size(300.dp, h.dp)) } })
    @Test fun covers() = screen("12b_covers", { _ -> androidx.compose.foundation.layout.Column { app.velthar.data.Templates.STORIES.chunked(6).forEach { r -> androidx.compose.foundation.layout.Row { r.forEach { t -> SmallBook(t.id, viewOf(t), t.emoji, 64.dp) } } } } })
    @Test fun ownStory() = screen("12e_own_story", { vm -> NewStoryScreen(vm, {}) {} }) { vm -> listOf("ysolde", "pim").forEach { vm.adoptTemplate(app.velthar.data.Templates.companion(it)!!) } }
    @Test fun ownStoryBelow() { screen("12f_own_story_below", { vm -> NewStoryScreen(vm, {}) {} }) { vm -> listOf("ysolde", "pim").forEach { vm.adoptTemplate(app.velthar.data.Templates.companion(it)!!) } }
        compose.mainClock.autoAdvance = true; compose.onNodeWithText(app.velthar.data.tr("Was in Geschichten vorkommen", "What may appear"), substring = true).performScrollTo(); compose.onNodeWithText("Pim", useUnmergedTree = true).performClick(); compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/12f_own_story_below.png") }
    @Test fun townTab() = appShot("12g_town_tab", tabIndex = 1)
    @Test fun storySheet() = screen("12c_story_sheet", { vm -> StoryTemplateSheet(vm, app.velthar.data.Templates.STORIES.first(), {}) { _, _, _ -> } })
    @Test fun myStories() = appShot("12d_my_stories", { vm -> val y = vm.adoptTemplate(app.velthar.data.Templates.companion("ysolde")!!)
        listOf("Die Schönheit hat Zähne" to app.velthar.data.GameState(location = "Hafen, Pier 3", time = "22:10", weather = "Regen"), "Die Glasheide singt" to app.velthar.data.GameState(location = "Marktplatz", time = "Mittag"), "Das leere Fass" to app.velthar.data.GameState(location = "Kapelle", time = "Abend"))
            .forEach { (n, st) -> vm.createStory(app.velthar.data.Story(title = n, state = st, companionIds = listOf(y.id), messages = listOf(app.velthar.data.ChatMessage("assistant", "Der Regen trommelt auf die Planken. Erishti zieht dich hinter die Fässer. „Drei Laternen“, flüstert sie, „und keine davon gehört dem Hafenmeister.“ Dann geht die erste aus.")), lastPlayed = 1_000L * n.length)) } }, tabIndex = 3)

    // ---- The town is the interface (CONCEPT.md 4b): one picture per world, by day and by night, and what is behind the doors.

    /** Five companions move to [world]; two buildings already stand, and there are coins for more. */
    private fun settle(vm: AppViewModel, world: String): List<String> {
        val ids = (0..4).map { vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[it]).id }
        vm.updateProfile { p -> p.copy(coins = 300, built = listOf(app.velthar.data.Built(world, "well"), app.velthar.data.Built(world, "bakery")),
            characters = p.characters.map { if (it.id in ids) it.copy(homeWorld = world) else it }) }
        return ids
    }
    init { paintInline = true }
    private fun lit(night: Float, shot: () -> Unit) { forcedNight = night; try { shot() } finally { forcedNight = null } }

    @Test fun homeTown() = lit(0f) { screen("40_home_town", { vm -> HomeScreen(vm, {}) {} }) { settle(it, "velthar") } }
    /** The same screens in third person. The picture itself comes from the graphics chip: with VELTHAR_STREET=folder the frame is written there, and a picture found there is put behind the controls. */
    private fun street(name: String, night: Float, setup: (AppViewModel) -> Unit = {}, aspect: Float = 1080f / 2338f, content: @androidx.compose.runtime.Composable (AppViewModel) -> Unit) {
        val dir = System.getenv("VELTHAR_STREET")?.let { java.io.File(it) }; var seen: app.velthar.ui.street.Frame? = null; var town: app.velthar.ui.street.Ground? = null
        val back = dir?.let { java.io.File(it, "$name.png") }?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) }
        app.velthar.ui.street.streetStandIn = { t, f -> town = t; seen = f ?: seen; back?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.FillBounds) } }
        try { lit(night) { screen(name, content) { vm -> setup(vm); vm.updateSettings { it.copy(streetView = true) } } } } finally { app.velthar.ui.street.streetStandIn = null }
        assertNotNull("nothing was drawn", seen)
        if (dir != null) app.velthar.ui.street.writeFrame(dir, name, town!!, seen!!, aspect)
    }
    /** Walk up to a dog, tap, and it says thank you in its own way. */
    @Test fun strokeADog() { val dir = System.getenv("VELTHAR_STREET")?.let { java.io.File(it) }; val name = "99z_stroke"; val back = dir?.let { java.io.File(it, "$name.png") }?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) }; var seen: app.velthar.ui.street.Frame? = null; var town: app.velthar.ui.street.Ground? = null
        val d = app.velthar.game.VillageTown.of(app.velthar.game.VillageGenerator.generate(42, app.velthar.game.Morality.NEUTRAL, populationOverride = 280)); val sites = visitSites(d, d.staysAt(1_790_000_000_000L)); val roads = roadsOf(d.plan)
        val dog = app.velthar.ui.street.Critter.all(app.velthar.ui.street.StreetTown(sites, roads, d.id, wallsOf(d))).first { it.body.beast == app.velthar.ui.street.Animals.Kind.DOG }.body
        app.velthar.ui.street.streetStandIn = { g, f -> town = g; seen = f ?: seen; back?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.FillBounds) } }
        try { lit(0f) { compose.mainClock.autoAdvance = false; val walker = Walker().apply { at = androidx.compose.ui.geometry.Offset((dog.x + 1f + app.velthar.ui.street.StreetTown.HX) * app.velthar.ui.street.StreetTown.M, (dog.z + 0.5f + app.velthar.ui.street.StreetTown.HZ) * app.velthar.ui.street.StreetTown.M); yaw = 0.9f }
            compose.setContent { VelTheme(app.velthar.data.AppSettings(dynamicColor = false, themeMode = "dark")) { app.velthar.ui.street.StreetScreen(sites, roads, emptyList(), d.id, walker, wallsOf(d), Modifier.fillMaxSize(), onSite = {}, onFigure = {}) } }
            wait { compose.onAllNodes(androidx.compose.ui.test.hasText(app.velthar.data.tr("Streicheln", "Pet"))).fetchSemanticsNodes().isNotEmpty() }; compose.mainClock.advanceTimeBy(900); compose.onNodeWithText(app.velthar.data.tr("Streicheln", "Pet")).performClick(); compose.mainClock.advanceTimeBy(1_500)
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png"); assertTrue("no thanks", compose.onAllNodes(androidx.compose.ui.test.hasText("❤️", substring = true)).fetchSemanticsNodes().isNotEmpty()) } } finally { app.velthar.ui.street.streetStandIn = null }
        if (dir != null) app.velthar.ui.street.writeFrame(dir, name, town!!, seen!!, 1080f / 2338f) }
    /** The animal of the one who walks with you: they see it and say something. */
    @Test fun strokeTheirPet() { val dir = System.getenv("VELTHAR_STREET")?.let { java.io.File(it) }; val name = "99z_theirs"; val back = dir?.let { java.io.File(it, "$name.png") }?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) }; var seen: app.velthar.ui.street.Frame? = null; var town: app.velthar.ui.street.Ground? = null
        val d = app.velthar.game.VillageTown.of(app.velthar.game.VillageGenerator.generate(42, app.velthar.game.Morality.NEUTRAL, populationOverride = 280)); val sites = visitSites(d, d.staysAt(1_790_000_000_000L)); val roads = roadsOf(d.plan)
        val dagny = app.velthar.data.Templates.companion("dagny")!!.toCharacter().copy(affection = 60); val pet = with(app.velthar.data.Templates.companion("dagny")!!) { pet!!.name }; val told = mutableListOf<String>()
        val t = app.velthar.ui.street.StreetTown(sites, roads, d.id, wallsOf(d)); val wild = app.velthar.ui.street.Critter.all(t); fun at(x: Float, z: Float) = androidx.compose.ui.geometry.Offset(x, z)
        // Somewhere with room, and no other animal close by.
        val spot = (0..400).map { at(-30f + it % 20 * 3f, -30f + it / 20 * 3f) }.first { o -> t.free(o, 3f) && wild.none { kotlin.math.hypot(it.body.x - o.x, it.body.z - o.y) < 9f } }
        app.velthar.ui.street.streetStandIn = { g, f -> town = g; seen = f ?: seen; back?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.FillBounds) } }
        try { lit(0f) { compose.mainClock.autoAdvance = false; val walker = Walker().apply { at = androidx.compose.ui.geometry.Offset((spot.x + app.velthar.ui.street.StreetTown.HX) * app.velthar.ui.street.StreetTown.M, (spot.y + app.velthar.ui.street.StreetTown.HZ) * app.velthar.ui.street.StreetTown.M); yaw = 0.9f }
            compose.setContent { VelTheme(app.velthar.data.AppSettings(dynamicColor = false, themeMode = "dark")) { androidx.compose.runtime.CompositionLocalProvider(app.velthar.ui.street.LocalStroked provides { told += it }) { app.velthar.ui.street.StreetScreen(sites, roads, listOf(Figure("dagny", "Dagny", WITH_ME, Figure.Kind.COMPANION, character = dagny)), d.id, walker, wallsOf(d), Modifier.fillMaxSize(), onSite = {}, onFigure = {}) } } }
            wait { compose.onAllNodes(androidx.compose.ui.test.hasText(app.velthar.data.tr("$pet streicheln", "Pet $pet"))).fetchSemanticsNodes().isNotEmpty() }; compose.mainClock.advanceTimeBy(900); compose.onNodeWithText(app.velthar.data.tr("$pet streicheln", "Pet $pet")).performClick(); compose.mainClock.advanceTimeBy(1_500)
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png"); assertTrue("no thanks", compose.onAllNodes(androidx.compose.ui.test.hasText("❤️", substring = true)).fetchSemanticsNodes().isNotEmpty()); assertEquals(listOf(dagny.id), told) } } finally { app.velthar.ui.street.streetStandIn = null }
        if (dir != null) app.velthar.ui.street.writeFrame(dir, name, town!!, seen!!, 1080f / 2338f) }
    /** Places under the open sky, from behind your shoulder. */
    @Test fun marketStreet() = street("88_market_street", 0f, { village(it) }) { vm -> VisitInsideScreen(vm, hamlet.id, "market", {}, {}) }
    @Test fun gateStreet() = street("89_gate_street", 0.45f, { village(it) }) { vm -> VisitInsideScreen(vm, hamlet.id, "gate", {}, {}) }
    private fun photo(shot: () -> Unit) { app.velthar.ui.street.photoAtOnce = true; try { shot() } finally { app.velthar.ui.street.photoAtOnce = false } }
    @Test fun photoMode() = photo { feast(app.velthar.game.Feast.LIGHTS) { street("97_photo", 1f, { duo(it) }) { vm -> VisitInsideScreen(vm, hamlet.id, "square", {}, {}) } } }
    @Test fun aPostcard() { val ctx = ApplicationProvider.getApplicationContext<android.app.Application>(); val raw = app.velthar.ui.street.picture(intArrayOf(0x000000FF, 0x0000FF00, 0x00FF0000, 0x11223344), 2, 2)
        assertEquals(0xFF0000FF.toInt(), raw.getPixel(0, 0)); assertEquals(0xFF443322.toInt(), raw.getPixel(1, 0)); assertEquals(0xFFFF0000.toInt(), raw.getPixel(0, 1)); assertEquals(0xFF00FF00.toInt(), raw.getPixel(1, 1))
        val shot = System.getenv("VELTHAR_STREET")?.let { java.io.File(it, "97_photo.png") }?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) } ?: android.graphics.Bitmap.createBitmap(540, 1169, android.graphics.Bitmap.Config.ARGB_8888)
        val card = app.velthar.ui.street.Postcard.frame(ctx, shot, "Schwanenbühl", "27. Dezember 2026"); assertTrue(card.width > shot.width && card.height > shot.height); java.io.File("build/outputs/roborazzi/98_postcard.png").apply { parentFile?.mkdirs() }.outputStream().use { card.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }

    /** A feast in the village: the square from above, in the streets, close up by day and by night. */
    private fun feast(f: app.velthar.game.Feast, shot: () -> Unit) { app.velthar.game.Feast.forced = f; try { shot() } finally { app.velthar.game.Feast.forced = null } }
    @Test fun feastMap() = feast(app.velthar.game.Feast.HARVEST) { lit(0f) { screen("93_feast_map", { vm -> VisitScreen(vm, hamlet.id, {}, {}) }) { village(it) } } }
    @Test fun homeFeast() = feast(app.velthar.game.Feast.LIGHTS) { street("9a_home_feast", 1f, { stroll(it) }) { vm -> HomeScreen(vm, {}) {} } }
    @Test fun homeFeastSquare() = feast(app.velthar.game.Feast.LIGHTS) { street("9b_home_feast_square", 1f, { stroll(it) }) { vm -> InsideScreen(vm, "velthar", "market", {}, {}, {}) } }
    @Test fun aHomeFeastIsOneAdventureADay() = feast(app.velthar.game.Feast.SOUP) { val vm = vm(); stroll(vm); val id = vm.playHomeFeast("velthar", app.velthar.game.Feast.SOUP); vm.cancelAi()
        assertEquals(id, vm.playHomeFeast("velthar", app.velthar.game.Feast.SOUP)); val s = vm.profile.stories.single { it.id == id }; assertEquals(vm.partner!!.id, s.companionIds.first()); assertTrue(s.messages.first().text.contains("Kelle")) }
    @Test fun feastStreet() = feast(app.velthar.game.Feast.LIGHTS) { street("94_feast_street", 1f, { village(it) }) { vm -> VisitScreen(vm, hamlet.id, {}, {}) } }
    @Test fun feastSquare() = feast(app.velthar.game.Feast.LIGHTS) { street("95_feast_square", 1f, { village(it) }) { vm -> VisitInsideScreen(vm, hamlet.id, "square", {}, {}) } }
    @Test fun feastSquareDay() = feast(app.velthar.game.Feast.SOUP) { street("96_feast_day", 0f, { village(it) }) { vm -> VisitInsideScreen(vm, hamlet.id, "square", {}, {}) } }
    @Test fun aFeastStartsAnAdventure() = feast(app.velthar.game.Feast.SOUP) { val vm = vm(); village(vm); val d = app.velthar.game.VillageTown.of(hamlet); val id = vm.playVisit(d, "square", feast = app.velthar.game.Feast.SOUP); vm.cancelAi()
        assertTrue(vm.story(id)!!.messages.first { it.role == "user" }.text.let { "Suppenfest" in it && "Kelle" in it }) }

    /** The town remembers what the text adventure told. */
    private fun told(vm: AppViewModel) { village(vm); val d = app.velthar.game.VillageTown.of(hamlet); val who = errandIn(vm).second; val id = vm.playVisit(d, who.site, who.who); vm.cancelAi()
        val n = who.who.name.substringBefore(' ')
        vm.updateProfile { p -> p.copy(stories = p.stories.map { if (it.id != id) it else it.copy(state = it.state.copy(quests = listOf("Den Taschendieb von Schwanenbühl finden")),
            messages = it.messages + app.velthar.data.ChatMessage("assistant", "$n zählt Knöpfe.") + app.velthar.data.ChatMessage("user", "„Ich finde den Kerl, versprochen.“") + app.velthar.data.ChatMessage("assistant", "Der Regen lässt nach. $n steckt dir einen Knopf aus Messing zu. „Der lag am Tatort.“ Dann geht die Glocke.")) }) } }
    @Test fun theyKnowYouByNow() = lit(0f) { screen("70_known_meet", { vm -> val (d, s) = androidx.compose.runtime.remember { errandIn(vm) }; Meet(vm, d, s) {} }) { told(it) } }
    @Test fun theTownRemembers() = lit(0f) { screen("71_known_map", { vm -> VisitScreen(vm, hamlet.id, {}, {}) }) { told(it) } }
    @Test fun theStreetRemembers() = street("92_known_street", 0f, { told(it) }) { vm -> VisitScreen(vm, hamlet.id, {}, {}) }
    private fun duo(vm: AppViewModel) { val ids = settle(vm, "velthar"); village(vm); vm.travelWith(ids[1]); vm.remarked(app.velthar.game.VillageTown.of(hamlet), null, "Kesselsuppe, die seit vierzig Jahren nie leer wird. Ich frag lieber nicht.") }
    @Test fun travellingTogether() = lit(0f) { screen("69_together_map", { vm -> VisitScreen(vm, hamlet.id, {}, {}) }) { vm -> duo(vm) } }
    @Test fun travellingTogetherStreet() = street("91_together_street", 0.45f, { duo(it) }) { vm -> VisitScreen(vm, hamlet.id, {}, {}) }
    private fun stroll(vm: AppViewModel) { val ids = settle(vm, "velthar"); vm.travelWith(ids[1]); vm.remarked("home:velthar", null, tr("Der Brunnen tropft wieder. Ich hab nichts angefasst.", "The well is dripping again. I didn't touch a thing.")); vm.remarked("home:velthar", "me", tr("Hier könnte mal jemand lüften.", "Somebody could open a window in here.")) }
    @Test fun strollStreet() = street("98_stroll_street", 0.45f, { stroll(it) }) { vm -> HomeScreen(vm, {}) {} }
    @Test fun strollHouse() = street("99_stroll_house", 0f, { stroll(it) }) { vm -> InsideScreen(vm, "velthar", "me", {}, {}, {}) }
    /** Walk up to someone in town and talk right there; the page opens only when you ask for it. */
    private fun inTheLibrary(vm: AppViewModel): app.velthar.data.Character { val ids = settle(vm, "velthar"); return vm.character(ids[0])!! }
    private fun said(vm: AppViewModel, c: app.velthar.data.Character, q: String, a: String, ideas: List<String>) = vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", q), app.velthar.data.ChatMessage("assistant", a, speaker = c.name)), ideas = ideas))) }
    private fun talkingTo(shot: () -> Unit) { try { shot() } finally { talkAtOnce = null } }
    @Test fun talkInTheRoom() = talkingTo { street("99d_talk_room", 0f, { vm -> val c = inTheLibrary(vm); talkAtOnce = c.id
        said(vm, c, tr("Was liest du da?", "What are you reading?"), tr("*klappt das Buch zu, aber nicht schnell genug, und verschränkt die Arme* Ein Kochbuch. Von 1740. Darin steht, wie man einen Schwan so brät, dass er danach noch lebendig aussieht. Frag nicht, warum ich das wissen will.", "*closes the book, but not fast enough, and folds her arms* A cookbook. From 1740. It says how to roast a swan so that it still looks alive afterwards. Don't ask why I want to know."), listOf(tr("Warum willst du das wissen?", "Why do you want to know?"), tr("*Ich setze mich dazu.*", "*I sit down with you.*"))) }) { vm -> InsideScreen(vm, "velthar", "house:$talkAtOnce", {}, {}) {} } }
    @Test fun talkInTheStreet() = talkingTo { street("99i_talk_street", 0f, { vm -> stroll(vm); val c = vm.partner!!; talkAtOnce = c.id
        said(vm, c, "Schöner Tag heute.", "*zeigt auf den Brunnen und grinst* Der tropft seit Dienstag. Ich hab nichts angefasst. Fast nichts.", listOf("Was hast du angefasst?", "*Ich lache.*")) }) { vm -> HomeScreen(vm, {}) {} } }
    @Test fun veltharsOwnEarIsOffered() = screen("99j_ear_offer", { vm -> androidx.compose.foundation.layout.Box { ChatScreen(vm, vm.profile.characters.first().id, {}, {}); EarOffer(vm) {} } }) { atTheHarbour(it) }
    @Test fun handsFreeInTheChat() { earStandIn = {}; try { screen("99j_hands_free", { vm -> androidx.compose.foundation.layout.Box { ChatScreen(vm, vm.profile.characters.first().id, {}, {}); val h = androidx.compose.runtime.remember { HandsFree().also { it.listen() } }; HandsFreeBar(vm, h, "Erishti", false, null, {}) { true } } }) { atTheHarbour(it) } } finally { earStandIn = null } }
    private fun call(shot: String, at: String, setup: (AppViewModel) -> app.velthar.data.Character) { callAtOnce = true; var who: app.velthar.data.Character? = null
        try { street(shot, 0.2f, { vm -> val c = setup(vm); vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(scene = at, sceneAt = System.currentTimeMillis()) else it }) }; who = vm.character(c.id) }) { vm -> CallScreen(vm, who!!) {} } } finally { callAtOnce = false } }
    @Test fun aCall() = call("99k_call", "in der Bibliothek") { vm -> inTheLibrary(vm).also { c -> vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
        app.velthar.data.ChatMessage("user", "Störe ich?", time = Long.MAX_VALUE - 9), app.velthar.data.ChatMessage("assistant", "*lacht und hält ein Buch in die Kamera* Du? Immer. Aber schau mal, Seite 212 hat jemand abgeleckt.", speaker = c.name, time = Long.MAX_VALUE - 8))))) } } }
    @Test fun aCallAtNight() { var wrote: String? = null; var gone = false; var who: app.velthar.data.Character? = null; callAtOnce = true
        try { street("99zc_call_night", 0.2f, { vm -> val c = inTheLibrary(vm); vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, scene = "zu Hause", sceneAt = System.currentTimeMillis()) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
            app.velthar.data.ChatMessage("user", "Ich wäre jetzt gern bei dir.", time = Long.MAX_VALUE - 9), app.velthar.data.ChatMessage("assistant", "*stützt das Kinn auf die Hand und lächelt* Wenn du hier wärst, würde ich dir das Buch wegnehmen und die Lampe gleich mit.", speaker = c.name, time = Long.MAX_VALUE - 8))))) }; who = vm.character(c.id) }) { vm -> CallScreen(vm, who!!, null, { wrote = it }) { gone = true } } } finally { callAtOnce = false }
        compose.onNode(androidx.compose.ui.test.hasText("Auflegen und hingehen", substring = true) and androidx.compose.ui.test.hasClickAction()).performClick(); compose.mainClock.advanceTimeBy(300); assertTrue(gone); assertTrue(wrote.orEmpty(), "klopfe" in wrote.orEmpty()) }
    @Test fun aCallPickedUp() = call("99l_call_hello", tr("in der Taverne", "in the tavern")) { vm -> stroll(vm); vm.partner!! }
    @Test fun aCallRings() = screen("99m_call_ringing", { vm -> CallScreen(vm, vm.profile.characters.first()) {} }) { inTheLibrary(it) }
    private fun alarm(vm: AppViewModel): app.velthar.data.Character { val c = inTheLibrary(vm); vm.updateSettings { it.copy(alarms = listOf(app.velthar.data.WakeAlarm(id = "a", characterId = c.id, hour = 7, minute = 0, lines = listOf("*zieht den Vorhang auf* Aufstehen.")))) }
        vm.handleIntent(android.content.Intent().putExtra(app.velthar.notify.Alarms.EXTRA_ALARM, "a").putExtra(app.velthar.notify.Notify.EXTRA_CHAT, c.id)); return c }
    @Test fun aCallToWake() = screen("99n_call_wake", { vm -> WakeCall(vm) }) { alarm(it) }
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h1300dp-night-xhdpi") fun alarmSheet() = screen("99n_alarm_sheet", { vm -> sheet { AlarmSheet(vm, vm.profile.characters.first()) {} }() }) { vm -> val c = inTheLibrary(vm); val week = setOf(2, 3, 4, 5, 6)
        vm.updateSettings { it.copy(alarms = listOf(app.velthar.data.WakeAlarm(id = "a", characterId = c.id, hour = 6, minute = 45, days = week, reason = "Frühschicht"), app.velthar.data.WakeAlarm(id = "b", characterId = c.id, hour = 9, minute = 30, days = setOf(1, 7), enabled = false))) } }
    @Test fun alarmPutOff() = screen("99n_alarm_again", { vm -> WakeCall(vm) }) { vm -> alarm(vm); vm.updateSettings { s -> s.copy(alarms = s.alarms.map { it.copy(reason = "Zahnarzt um neun") }) }; vm.handleIntent(android.content.Intent().putExtra(app.velthar.notify.Alarms.EXTRA_ALARM, "a").putExtra(app.velthar.notify.Alarms.EXTRA_SNOOZED, 2)) }
    @Test fun alarmsAreLookedAfter() { val vm = vm(); val c = inTheLibrary(vm); val a = app.velthar.data.WakeAlarm(id = "a", characterId = c.id, hour = 7, minute = 0, days = setOf(2)); vm.saveAlarm(a)
        vm.tryAlarm(a); assertTrue(vm.waking!!.trial); val before = vm.chatFor(c.id).messages.size; vm.answerWake(); assertNull(vm.waking); assertNull("only a try", vm.answered); assertEquals(before, vm.chatFor(c.id).messages.size)
        vm.updateSettings { s -> s.copy(alarms = s.alarms.map { it.copy(lines = listOf("Auf!")) }) }; vm.saveAlarm(vm.alarmsFor(c.id).first().copy(snooze = 5)); assertEquals("same words", listOf("Auf!"), vm.alarmsFor(c.id).first().lines); vm.saveAlarm(vm.alarmsFor(c.id).first().copy(reason = "Zug")); assertTrue("new reason, new words", vm.alarmsFor(c.id).first().lines.isEmpty())
        vm.deleteCharacter(c.id); assertTrue("nobody is left to ring", vm.data.settings.alarms.isEmpty()) }
    @Test fun theAlarmIsAnswered() { val vm = vm(); val c = alarm(vm); assertEquals(c.id, vm.waking?.who?.id); assertNull("first it rings", vm.pendingNav); val before = vm.chatFor(c.id).messages.size
        vm.snooze(); assertNull(vm.waking); assertEquals("nothing is said while you sleep on", before, vm.chatFor(c.id).messages.size)
        alarm(vm); vm.answerWake(); assertNull(vm.waking); assertEquals(app.velthar.Screen.Chat(vm.answered!!.first), vm.pendingNav); assertEquals("*zieht den Vorhang auf* Aufstehen.", vm.chatFor(vm.answered!!.first).messages.last().text) }
    private fun sheet(content: @androidx.compose.runtime.Composable () -> Unit): @androidx.compose.runtime.Composable () -> Unit = { androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(top = 24.dp)) { content() } } }
    private fun magic(vm: AppViewModel) = vm.updateProfile { it.copy(spells = listOf("spark", "door", "beast").map { s -> app.velthar.data.KnownSpell(s, "Kushim") }, skills = listOf(app.velthar.data.SkillProgress("Zauberei", "velthar", 3))) }
    @Test fun aSpellIsTaught() = screen("99r_spell_chat", { vm -> ChatScreen(vm, vm.profile.characters.first { it.fromTemplate == "eldrin" }.id, {}, {}) }) { vm -> val id = vm.welcome(app.velthar.data.Guests.of("eldrin")!!, "velthar")
        vm.updateProfile { p -> p.copy(practice = app.velthar.data.Practice(id, "spark", 1), characters = p.characters.map { it.copy(affection = 30) }, chats = listOf(app.velthar.data.PrivateChat(id, listOf(app.velthar.data.ChatMessage("user", "Zeig mir den Funken."), app.velthar.data.ChatMessage("assistant", "*klopft die Taschen ab, findet die Pfeife, aber kein Streichholz* So habe ich ihn gelernt: aus Faulheit. Du atmest aus, denkst an etwas, das dich als Kind gewärmt hat, und sagst: „Funke, wach auf und tanz.“ Nicht befehlen. Bitten. Jetzt du.", speaker = "Kushim"))))) } }
    @Test fun whatTheyTeach() = screen("99r_spell_learn", { vm -> val c = vm.profile.characters.first { it.fromTemplate == "eldrin" }; sheet { LearnSpells(vm, c) {} }() }) { vm -> val id = vm.welcome(app.velthar.data.Guests.of("eldrin")!!, "velthar"); magic(vm); vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == id) it.copy(affection = 30) else it }) } }
    @Test fun helpingPaws() = try { screen("99r_paws", { vm -> sheet { SpellBook(vm, vm.story("s2")!!, true) { _, _ -> } }() }) { vm -> diced(vm); settle(vm, "velthar"); magic(vm)
        val who = listOf("pim", "aurel").map { app.velthar.data.Templates.companion(it)!!.toCharacter().copy(id = "paw_$it", affection = 30) }; vm.updateProfile { p -> p.copy(characters = p.characters + who, stories = p.stories.map { it.copy(companionIds = who.map { c -> c.id }) }) }; pawsAtOnce = "paw_pim" + app.velthar.game.Paws.talents("Laufkäfer")[0].name } } finally { pawsAtOnce = null }
    @Test fun theSpellBook() = screen("99r_spell_book", { vm -> sheet { SpellBook(vm, vm.story("s2")!!, true, "door") { _, _ -> } }() }) { vm -> diced(vm); inTheLibrary(vm); magic(vm) }
    /** The words are enough: typed into a story they are magic, and it is thrown for. */
    @Test fun wordsInAStoryAreThrownFor() { val vm = vm(); vm.updateProfile { it.copy(onboarded = true, name = "Tay") }; diced(vm); magic(vm); val door = app.velthar.game.Spells.of("door")!!
        vm.storyAction("s2", "Ich beuge mich vor: „${door.de}!“"); assertEquals("Zauberei", vm.story("s2")!!.messages.last { it.role == "user" }.roll?.skill) }
    @Test fun fromTheOtherSide() = screen("99s_beyond", { vm -> ChatScreen(vm, vm.profile.characters.first { it.fromTemplate == "eldrin" }.id, {}, {}) }) { vm -> val id = vm.welcome(app.velthar.data.Guests.of("eldrin")!!, "velthar")
        vm.updateProfile { p -> p.copy(characters = p.characters.map { it.copy(affection = 30, dead = true) }, chats = listOf(app.velthar.data.PrivateChat(id, listOf(app.velthar.data.ChatMessage("user", "Bist du da?"), app.velthar.data.ChatMessage("assistant", "*eine Stimme wie hinter einer Tür* Da ist zu viel gesagt. Ich habe hier eine Pfeife, aber keinen Mund dafür. Sehr unpraktisch eingerichtet, das Jenseits.", speaker = "Kushim"))))) } }
    @Test fun theWayBackBegins() { val vm = vm(); vm.updateProfile { it.copy(onboarded = true, name = "Tay") }; val id = vm.welcome(app.velthar.data.Guests.of("eldrin")!!, "velthar"); assertNull("only for the dead", vm.startBeyond(id)); vm.updateProfile { p -> p.copy(characters = p.characters.map { it.copy(dead = true) }) }
        val s = vm.startBeyond(id)!!; assertEquals(id, app.velthar.game.Beyond.soughtIn(vm.story(s)!!)); assertEquals("one way at a time", s, vm.startBeyond(id)) }
    private val whale = app.velthar.game.Reading.Book("Der weiße Wal", "H. Melville", "Ismael ging an Bord der Pequod. ".repeat(4000))
    @Test fun aLentBook() = screen("99t_lent", { vm -> val c = vm.profile.characters.first(); sheet { LendBook(vm, c) }() }) { vm -> val c = inTheLibrary(vm); vm.lendBook(c.id, whale); vm.updateProfile { p -> p.copy(lent = p.lent.map { it.copy(since = it.since - (it.days * 86_400_000L * 0.4).toLong()) }) } }
    @Test fun noBookYet() = screen("99t_lend", { vm -> val c = vm.profile.characters.first(); sheet { LendBook(vm, c) }() }) { vm -> inTheLibrary(vm) }
    @Test fun aBookIsReadToTheEnd() { val vm = vm(); val c = inTheLibrary(vm); vm.lendBook(c.id, whale); val l = vm.lentTo(c.id)!!; vm.lendBook(c.id, whale.copy(title = "Zwei")); assertEquals("one at a time", 1, vm.profile.lent.size)
        vm.updateProfile { p -> p.copy(lent = p.lent.map { it.copy(since = 0) }) }; vm.switchProfile(vm.profile.id); assertTrue(vm.character(c.id)!!.nextNudge.contains("Zwei")); assertTrue(vm.lentTo(c.id)!!.told); vm.takeBackBook(c.id); assertNull(vm.lentTo(c.id)); assertNotEquals("", l.id) }
    private fun wolves(shot: String, night: Float, role: app.velthar.data.WolfRole, place: String = "CAMP", play: (AppViewModel) -> Unit = {}) { allThere = true; try { street(shot, night, { vm -> settle(vm, "velthar"); vm.updateProfile { it.copy(freeMessagesLeft = 0) }
        val seed = (1L..500L).first { s -> vm.askForWolf(place, vm.wolfFolk().map { it.id }, s); vm.wolf!!.seats.count { it.yes } >= 6 && run { vm.dealWolf(); vm.wolf!!.seats.first { it.id == "me" }.role == role } }; vm.askForWolf(place, vm.wolfFolk().map { it.id }, seed); play(vm) }, 0.72f) { vm -> WolfScreen(vm, emptyList(), {}) {} } } finally { allThere = false } }
    @Test fun whoPlaysWerewolf() = screen("99v_wolf0_ask", { vm -> WolfScreen(vm, emptyList(), {}) {} }) { settle(it, "velthar") }
    @Test fun theyComeToTheFire() = wolves("99v_wolf1_gather", 0.75f, app.velthar.data.WolfRole.SEER)
    @Test fun yourCard() = wolves("99v_wolf2_card", 1f, app.velthar.data.WolfRole.WOLF) { it.dealWolf() }
    @Test fun theWolfChooses() = wolves("99v_wolf3_night", 1f, app.velthar.data.WolfRole.WOLF, "RUINS") { it.dealWolf(); it.wolfNight() }
    private fun talked(vm: AppViewModel) { vm.dealWolf(); vm.wolfNight(); val g = vm.wolf!!; vm.updateProfile { p -> p.copy(wolf = app.velthar.game.Werewolf.dawn(g).let { d -> app.velthar.game.Werewolf.answered(d, app.velthar.game.Werewolf.turns(d).map { it.id to it.plain }) }) } }
    @Test fun theRoundArgues() = wolves("99v_wolf4_day", 0.12f, app.velthar.data.WolfRole.VILLAGER) { talked(it) }
    @Test fun fingersPoint() = wolves("99v_wolf5_vote", 0.55f, app.velthar.data.WolfRole.VILLAGER, "PLAZA") { vm -> talked(vm); vm.wolfVote(vm.wolf!!.seats.first { it.id != "me" && it.alive }.id) }
    @Test fun aWholeRoundIsRemembered() { val vm = vm(); settle(vm, "velthar"); vm.updateProfile { it.copy(freeMessagesLeft = 0) }; val coins = vm.profile.coins; vm.askForWolf("CAMP", vm.wolfFolk().map { it.id }, 7L); assertTrue(vm.wolf!!.seats.count { it.yes } >= 6); vm.dealWolf(); var n = 0
        while (vm.wolf!!.phase != app.velthar.data.WolfPhase.OVER && n++ < 50) { val g = vm.wolf!!; val other = g.seats.first { it.id != "me" && it.alive && it.role != app.velthar.data.WolfRole.WOLF }.id; if (g.hunt) vm.wolfShoot(other) else when (g.phase) { app.velthar.data.WolfPhase.NIGHT -> vm.wolfDawn(other); app.velthar.data.WolfPhase.DAY -> vm.wolfVote(if (g.seats.first().alive) other else null); else -> vm.wolfNight() } }
        assertEquals(app.velthar.data.WolfPhase.OVER, vm.wolf!!.phase); assertEquals(1, vm.profile.wolfPlayed); assertTrue(vm.profile.coins >= coins + 10); val there = vm.wolf!!.seats.map { it.id }; assertTrue(vm.profile.characters.filter { it.id in there }.all { c -> c.memories.any { "Werwolf" in it } }); vm.quitWolf(); assertNull(vm.wolf) }
    private fun table(shot: String, play: (AppViewModel) -> Unit) { allThere = true; try { street(shot, 1f, { vm -> settle(vm, "velthar"); vm.startDice(vm.wolfFolk().map { it.id }, 4L); play(vm) }, 0.8f) { vm -> DiceScreen(vm, emptyList(), {}) {} } } finally { allThere = false } }
    private fun until(vm: AppViewModel, stop: (app.velthar.data.DiceGame) -> Boolean) { var n = 0; while (!stop(vm.dice!!) && n++ < 900) { if (vm.dice!!.phase == app.velthar.data.DicePhase.OVER) vm.startDice(vm.wolfFolk().map { it.id }, 100L + n); val g = vm.dice!!; vm.playDice(when { g.phase == app.velthar.data.DicePhase.SHOWN -> app.velthar.game.Liars::again; g.turn != "me" -> app.velthar.game.Liars::move; g.phase == app.velthar.data.DicePhase.ROLL -> app.velthar.game.Liars::shake; g.phase == app.velthar.data.DicePhase.SAY -> { x -> app.velthar.game.Liars.say(x, app.velthar.game.Liars.higher(x.claim).let { h -> if (x.dice in h) x.dice else h.first() }) }; else -> { x -> app.velthar.game.Liars.judge(x, app.velthar.game.Liars.rank(x.claim) < 12) } }) }; assertTrue(stop(vm.dice!!)) }
    @Test fun whatToPlay() = screen("99w_games", { vm -> GamesScreen(vm, emptyList(), {}) {} }) { settle(it, "velthar"); it.updateProfile { p -> p.copy(wolfWon = 2, diceWon = 1) } }
    private fun gapShot(name: String, friends: List<String> = emptyList(), bold: Boolean = false, stop: (app.velthar.data.GapGame) -> Boolean) = run { allThere = true; try { screen(name, { vm -> GapsScreen(vm, emptyList(), {}) {} }) { vm -> settle(vm, "velthar"); if (bold) vm.updateProfile { it.copy(grownUp = 1, filters = it.filters.copy(fsk = 18)) }; val l = app.velthar.game.Gaps
        var seed = 1L; vm.startGaps(vm.wolfFolk().take(3).map { it.id }, friends, bold, seed); var n = 0; while (!stop(vm.gaps!!) && n++ < 400) { val g = vm.gaps!!; if (g.phase == app.velthar.data.GapPhase.OVER) { vm.quitGaps(); vm.startGaps(vm.wolfFolk().take(3).map { it.id }, friends, bold, ++seed) }
            else vm.playGaps { when (g.phase) { app.velthar.data.GapPhase.LAY -> if (l.covered(it)) it.copy(passed = true) else l.lay(it, it.hands.getValue(l.hand(it)!!.id).first()); app.velthar.data.GapPhase.JUDGE -> if (l.hand(it) != null) l.choose(it, l.table(it).first()) else l.judge(it); else -> l.again(it) } } } } } finally { allThere = false } }
    private fun hot(vm: AppViewModel) { settle(vm, "velthar"); vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 2), characters = p.characters.map { if (it.isPlayer) it else it.copy(affection = 60) }) } }
    private fun hotShot(name: String, setup: (AppViewModel) -> Unit, content: @androidx.compose.runtime.Composable (AppViewModel) -> Unit) { allThere = true; try { screen(name, content) { vm -> hot(vm); setup(vm) } } finally { allThere = false } }
    private fun strip(name: String, stop: (app.velthar.data.StripGame) -> Boolean) = hotShot(name, { vm -> val e = app.velthar.game.Strip; val seats = listOf(app.velthar.data.StripSeat("me", "Tay")) + vm.hotFolk().take(2).map { app.velthar.data.StripSeat(it.id, it.name.substringBefore(' '), app.velthar.game.Shame.of(it)) }
        val g = generateSequence(1L) { it + 1 }.firstNotNullOf { seed -> var g = e.start(seats, seed); var n = 0; while (!stop(g) && g.phase != app.velthar.data.StripPhase.OVER && n++ < 40) g = if (g.phase == app.velthar.data.StripPhase.SWAP) e.swap(g, emptySet()) else e.again(g); g.takeIf(stop) }; vm.updateProfile { it.copy(strip = g) } }) { vm -> StripScreen(vm, emptyList(), {}) {} }
    @Test fun stripSetUp() = hotShot("99z_strip0_deal", { vm -> vm.updateProfile { it.copy(howto = listOf("GRIM", "FLIRT")) } }) { vm -> StripScreen(vm, emptyList(), {}) {} }
    @Test fun stripHand() = strip("99z_strip1_hand") { it.round == 4 && it.phase == app.velthar.data.StripPhase.SWAP }
    @Test fun stripLost() = strip("99z_strip2_lost") { it.round > 3 && it.phase == app.velthar.data.StripPhase.SHOWN && it.loser != "me" }
    /** Whatever the clock says out there: here it is noon, and people are up. */
    private fun atNoon(f: () -> Unit) { val was = java.util.TimeZone.getDefault(); val h = 12 - java.time.Instant.now().atZone(java.time.ZoneOffset.UTC).hour
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("GMT" + (if (h < 0) "-" else "+") + kotlin.math.abs(h) + ":00")); try { f() } finally { java.util.TimeZone.setDefault(was) } }
    @Test fun blushSay() = atNoon { hotShot("99z_blush1_say", { vm -> assertTrue(vm.startBlush(vm.hotFolk().first { !app.velthar.game.Life.at(it).asleep }.id, 5)); repeat(2) { vm.playBlush { app.velthar.game.Blush.say(it, it.hand[0]) }; vm.playBlush { app.velthar.game.Blush.steady(it, 0.4f) } } }) { vm -> BlushScreen(vm, emptyList(), {}) {} } }
    @Test fun blushHold() = atNoon { hotShot("99z_blush2_hold", { vm -> assertTrue(vm.startBlush(vm.hotFolk().first { !app.velthar.game.Life.at(it).asleep }.id, 5)); vm.playBlush { app.velthar.game.Blush.say(it, it.hand[1]) } }) { vm -> BlushScreen(vm, emptyList(), {}) {} } }
    @Test fun gamesAreKept() = atNoon { val vm = vm(); hot(vm); val id = vm.hotFolk().first { !app.velthar.game.Life.at(it).asleep }.id; assertTrue(vm.startBlush(id, 2)); var n = 0; while (!vm.blush!!.over && n++ < 60) { vm.playBlush { app.velthar.game.Blush.say(it, it.hand[0]) }; vm.playBlush { app.velthar.game.Blush.steady(it, 0.5f) } }; assertEquals("blush", vm.profile.rounds.last().game); assertEquals(listOf(id), vm.profile.rounds.last().who)
        vm.startDice(vm.wolfFolk().map { it.id }, 9L); until(vm) { it.phase == app.velthar.data.DicePhase.OVER }; assertEquals("dice", vm.profile.rounds.last().game); vm.updateProfile { it.copy(grownUp = 0) }; assertTrue(vm.hotFolk().isEmpty()); assertFalse(vm.startBlush(id)); assertFalse(vm.startStrip(listOf(id))) }
    @Test fun somebodyWantsToPlay() = hotShot("99z_wish", {}) { vm -> val c = vm.wolfFolk().first(); androidx.compose.foundation.layout.Column(Modifier.fillMaxSize(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(androidx.compose.ui.unit.Dp(8f))) { listOf("dice", "strip", "blush").forEach { g -> WishBar(c, g, 3, {}) {} }; ShamePicker(c) {} } }
    @Test fun gapsDeal() = screen("99z_gaps0_deal", { vm -> GapsScreen(vm, emptyList(), {}) {} }) { settle(it, "velthar") }
    @Test fun gapsHand() = gapShot("99z_gaps1_hand") { it.phase == app.velthar.data.GapPhase.LAY && it.round > 2 }
    @Test fun gapsWon() = gapShot("99z_gaps2_won") { it.phase == app.velthar.data.GapPhase.SHOWN && it.judge != "me" && it.round > 1 }
    @Test fun gapsPass() = gapShot("99z_gaps3_pass", listOf("David")) { app.velthar.game.Gaps.covered(it) && app.velthar.game.Gaps.hand(it)!!.id == "friend0" }
    @Test fun gapsRude() = gapShot("99z_gaps4_rude", bold = true) { it.phase == app.velthar.data.GapPhase.JUDGE && it.judge == "me" }
    @Test fun diceRules() = screen("99w_dice0_sit", { vm -> DiceScreen(vm, emptyList(), {}) {} }) { settle(it, "velthar") }
    @Test fun doYouBelieveIt() = table("99w_dice1_judge") { vm -> until(vm) { it.turn == "me" && it.phase == app.velthar.data.DicePhase.JUDGE && it.sign } }
    @Test fun yourThrow() = table("99w_dice2_say") { vm -> until(vm) { it.turn == "me" && it.phase == app.velthar.data.DicePhase.SAY && it.claim != null && app.velthar.game.Liars.rank(it.dice) < app.velthar.game.Liars.rank(it.claim) } }
    @Test fun caughtLying() = table("99w_dice3_seen") { vm -> until(vm) { it.phase == app.velthar.data.DicePhase.SHOWN && it.seen && it.loser == it.by } }
    @Test fun aGameOfDiceEnds() { val vm = vm(); settle(vm, "velthar"); val coins = vm.profile.coins; vm.startDice(vm.wolfFolk().map { it.id }, 9L); until(vm) { it.phase == app.velthar.data.DicePhase.OVER }; assertTrue(vm.profile.coins >= coins + 5); assertTrue(vm.profile.characters.any { c -> c.memories.any { "Mäxchen" in it } }); vm.quitDice(); assertNull(vm.dice) }
    private val tales = listOf(app.velthar.data.TruthSet(listOf("Ich habe einmal drei Tage in einem Weinfass geschlafen.", "Ich kann keine Suppe kochen, ohne dass sie anbrennt.", "Ich habe Angst vor Gänsen, seit ich sechs bin."), 0, "*lacht laut auf* Erwischt! Es war nur eine Nacht, und das Fass war leer. Leider.", "*grinst breit* Nein, die Gänse sind echt. Frag nicht. Sie erinnern sich."),
        app.velthar.data.TruthSet(listOf("Ich singe nur, wenn niemand da ist.", "Ich schulde einem Müller noch zwei Hühner.", "Mein erstes Messer liegt auf dem Grund eines Sees."), 1, "Gut.", "Falsch."))
    private fun truths(shot: String, play: (AppViewModel) -> Unit) = street(shot, 1f, { vm -> settle(vm, "velthar"); val c = vm.wolfFolk().first(); vm.updateProfile { it.copy(truths = app.velthar.game.Truths.ready(app.velthar.game.Truths.start(c.id, c.name.substringBefore(' '), 5), tales)) }; play(vm) }, 0.8f) { vm -> TruthsScreen(vm, emptyList(), {}) {} }
    private fun guessing(shot: String, play: (AppViewModel) -> Unit) = street(shot, 1f, { vm -> settle(vm, "velthar"); vm.startGuess(vm.wolfFolk().first().id, seed = 7); play(vm) }, 0.8f) { vm -> GuessScreen(vm, emptyList(), {}) {} }
    private fun asked(vm: AppViewModel) { vm.updateProfile { p -> p.copy(guess = p.guess!!.copy(asked = listOf(app.velthar.data.GuessTurn("Ist es eine Frau?", "ja", "Ja, eine Frau."), app.velthar.data.GuessTurn("Kann die Person zaubern?", "nein", "*schnaubt* Zaubern? Die Person flucht höchstens.")))) }; vm.guess!!.let { g -> g.board.filter { it != g.secret }.take(4).forEach(vm::flipGuess) } }
    @Test fun whoIsIt() = guessing("99x_guess1_ask") { asked(it) }
    @Test fun itIsThem() = guessing("99x_guess2_won") { asked(it); it.nameGuess(it.guess!!.secret) }
    @Test fun theyAskYou() = guessing("99x_guess3_mine") { vm -> vm.updateProfile { p -> val g = p.guess!!; p.copy(guess = g.copy(mine = true, asked = listOf(app.velthar.data.GuessTurn("Ist die Person ein Mann?", "nein")), ask = "Trägt die Person etwas Rotes?", line = "*kneift die Augen zusammen* Kein Mann also.")) } }
    @Test fun whoIsItIsRemembered() { val vm = vm(); settle(vm, "velthar"); val c = vm.wolfFolk().first(); val coins = vm.profile.coins; vm.startGuess(c.id, seed = 7); assertTrue(vm.guess!!.board.all { vm.face(it) != null }); vm.guess!!.let { g -> val w = g.board.filter { it != g.secret }; vm.nameGuess(w[0]); assertFalse(vm.guess!!.over); vm.nameGuess(w[1]) }
        assertTrue(vm.guess!!.over); assertEquals(coins + 5, vm.profile.coins); assertEquals(1, vm.character(c.id)!!.memories.count { "Zehn Gesichter" in it }); vm.quitGuess(); assertNull(vm.guess) }
    @Test fun factsCanBeForgotten() { val vm = vm(); settle(vm, "velthar"); val (a, b) = vm.wolfFolk().take(2); vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == a.id) it.copy(playerFacts = listOf("Mag Regen.", "Hat eine Katze.")) else if (it.id == b.id) it.copy(playerFacts = listOf("Mag Regen.")) else it }) }
        vm.forgetFact(a.id, "Mag Regen."); assertEquals(listOf("Hat eine Katze."), vm.character(a.id)!!.playerFacts); assertEquals("only them", listOf("Mag Regen."), vm.character(b.id)!!.playerFacts) }
    @Test fun whoTellsTruths() = screen("99x_truth0_who", { vm -> TruthsScreen(vm, emptyList(), {}) {} }) { settle(it, "velthar") }
    @Test fun whichIsTheLie() = truths("99x_truth1_guess") {}
    @Test fun theLieIsFound() = truths("99x_truth2_shown") { it.pickTruth(0) }
    @Test fun yourThreeThings() = truths("99x_truth3_tell") { it.pickTruth(1); it.nextTruth() }
    @Test fun truthsAreRemembered() { val vm = vm(); settle(vm, "velthar"); val c = vm.wolfFolk().first(); val t = app.velthar.game.Truths; val coins = vm.profile.coins
        vm.updateProfile { it.copy(truths = t.guessed(t.tell(t.next(t.pick(t.ready(t.start(c.id, "X", 5), tales.take(1)), 0)), listOf("Ich war auf dem Mond.", "Ich mag Regen.", "Ich kann jonglieren."), 0), 1, "Regen? Nie.")) }; vm.nextTruth(); assertEquals(app.velthar.data.TruthPhase.OVER, vm.truths!!.phase); vm.quitTruths(); assertNull(vm.truths)
        val now = vm.character(c.id)!!; assertEquals("told once", 1, now.memories.count { "Gänsen" in it }); assertTrue(now.memories.none { "Weinfass" in it }); assertTrue(now.playerFacts.any { "Regen" in it } && now.playerFacts.none { "Mond" in it }); assertEquals(coins + 10, vm.profile.coins); assertEquals(1, vm.profile.truthsWon) }
    private fun fitting(name: String, parts: Triple<Int, Int, Int>) = street("99u_fit_$name", 0.1f, { inTheLibrary(it) }, 0.706f) { vm -> Fitting(vm, vm.profile.characters.first { !it.isPlayer }, parts) {} }
    private fun equipped(vm: AppViewModel): app.velthar.data.Character { val c = inTheLibrary(vm); vm.updateProfile { p -> p.copy(inventory = listOf("Langschwert", "Runder Schild", "Stiefel", "Lederhandschuhe", "Silberamulett", "Eisenhelm", "Brot und Käse"), characters = p.characters.map { if (it.isPlayer) it.copy(mods = listOf("WARPAINT")) else it } + (if (p.characters.any { it.isPlayer }) emptyList() else listOf(app.velthar.data.Character(id = "tay", name = "Tay", isPlayer = true, mods = listOf("WARPAINT"), categories = mapOf("Aussehen" to "kurze braune Haare, blauer Mantel"))))) }
        val me = vm.playerCharacter!!; listOf("Langschwert", "Runder Schild", "Stiefel", "Lederhandschuhe", "Silberamulett").forEach { vm.wear(me.id, it) }; assertEquals(5, vm.worn.size); return c }
    @Test fun whatYouWear() = street("99u_gear", 0.1f, { equipped(it) }, 1.27f) { vm -> BagScreen(vm) {} }
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h1100dp-xhdpi") fun gearOfOthers() = screen("99u_gear_pick", { vm -> sheet { val c = vm.profile.characters.first { !it.isPlayer }; androidx.compose.foundation.layout.Column { GearSlots(c, listOf("Zauberstab", "Dolch", "Silberring", "Spitzhut"), open = app.velthar.game.Gear.Slot.WEAPON) {}; OwnTaste(true) {}; ModPicker(c.copy(mods = listOf("NOSE_RING", "ARM_INK")), vm.profile) {} } }() }) { inTheLibrary(it) }
    @Test fun aCoatIsTriedOn() = fitting("coat", Triple(0, 6, 2))
    @Test fun aGownIsTriedOn() = fitting("gown", Triple(2, 3, -1))
    @Test fun armourIsTriedOn() = fitting("armour", Triple(4, 2, 4))
    @Test fun aRobeIsTriedOn() = fitting("robe", Triple(3, 9, 3))
    @Test fun whatIsPutOnHangsInTheWardrobe() { val vm = vm(); val c = inTheLibrary(vm); vm.dressIn(c.id, "Kleid in Rot"); assertEquals("Kleid in Rot", vm.character(c.id)!!.outfit); assertEquals("Kleid in Rot", vm.character(c.id)!!.wardrobe.last().text) }
    @Test fun aGuestInTown() = street("99o_guest_street", 0.2f, { stroll(it) }) { vm -> HomeScreen(vm, {}) {} }
    @Test fun aGuestUpClose() = screen("99p_guest", { vm -> GuestTold(app.velthar.data.Guests.of("ulf")!!) {} })
    @Test fun theGuestStays() { val vm = vm(); val g = vm.guest()!!; val id = vm.welcome(g, "velthar"); assertEquals(g.t.id, vm.character(id)!!.fromTemplate); assertEquals(g.hello, vm.chatFor(id).messages.single().text); assertNull(vm.guest()); assertEquals("not your own creation", 0, vm.profile.createdCount); assertTrue(vm.character(id)!!.canDm) }
    private fun guestCalls(id: String) = call("99q_call_$id", "am Brunnen") { vm -> vm.character(vm.welcome(app.velthar.data.Guests.of(id)!!, "velthar"))!! }
    @Test fun pimCalls() = call("99q_call_pim", "am Brunnen") { vm -> vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!); vm.profile.characters.first { it.fromTemplate == "pim" } }
    @Test fun theWolfCalls() = guestCalls("ulf")
    @Test fun theOrcCalls() = guestCalls("gorum")
    @Test fun theLizardCalls() = guestCalls("ssarik")
    @Test fun theFoxCalls() = guestCalls("saoirse")
    @Test fun theThiefCalls() = guestCalls("nathrel")
    @Test fun theWizardCalls() = guestCalls("eldrin")
    @Test fun whoPicksUp() { val c = inTheLibrary(vm()); assertEquals("2:05", clock(125)); val at = callPlace(c); assertTrue(at.at.isNotBlank())
        assertTrue(pickUp(c.copy(affection = 80), "Tay", false, 0).contains("Tay")); assertFalse(pickUp(c.copy(affection = -60), "Tay", false, 1) == pickUp(c.copy(affection = 80), "Tay", false, 1)); assertTrue(pickUp(c, "", true, 0).startsWith("*")) }
    @Test fun whomYouTalkToStaysThere() { val vm = vm(); val c = inTheLibrary(vm); val t = Talk(); val f = Figure(c.id, "A", "library", Figure.Kind.COMPANION, character = c, about = "liest"); t.to(f); assertNull(t.words)
        assertEquals("they say what they do until you talk", "liest", listOf(f).talking(vm, t).single().says)
        said(vm, c, "Na?", "*nickt* Na.", emptyList()); val others = listOf(Figure("b", "B", "library", Figure.Kind.COMPANION, says = "hm"))
        val one = others.talking(vm, t); assertEquals(null, one[0].says); assertEquals("library", one[1].place); assertEquals("Na.", one[1].talks); assertEquals("nickt", one[1].does); t.to(f); assertEquals("", t.words); t.end(); assertEquals(others, others.talking(vm, t)) }
    @Test fun talkOnAVisit() = street("99e_talk_visit", 0f, { vm -> told(vm); vm.stepInto = vm.visitOf(app.velthar.game.VillageTown.of(hamlet))!!.id }) { vm -> PlayScreen(vm, androidx.compose.runtime.remember { vm.visitOf(app.velthar.game.VillageTown.of(hamlet))!!.id }) {} }
    @Test fun aVisitPlaysInTheRoomYouKnow() { val vm = vm(); told(vm); val d = app.velthar.game.VillageTown.of(hamlet); val s = vm.visitOf(d)!!; val who = errandIn(vm).second
        assertEquals(who.site, siteNamed(d, s.state.location)); assertNull(siteNamed(d, "Im tiefen Wald")); assertNull(siteNamed(d, ""))
        val f = listOf(Figure("npc:" + who.who.name, "x", "", Figure.Kind.FOLK), Figure("npc:Niemand", "y", "", Figure.Kind.FOLK)).asKnownIn(d); assertEquals(who.who.id, f[0].body); assertNull(f[1].body) }
    @Test fun talkingInARoomTellsTheChatWhere() { val vm = vm(); val c = inTheLibrary(vm); vm.meetHere(c.id, "in der Bibliothek"); assertEquals("in der Bibliothek", vm.character(c.id)!!.scene)
        vm.meetHere(c.id, "in der Taverne"); assertEquals("in der Taverne", vm.character(c.id)!!.scene); vm.meetHere(c.id, ""); assertEquals("in der Taverne", vm.character(c.id)!!.scene) }
    @Test fun aWalkAtHomeKeepsOtherScenes() { val vm = vm(); val ids = settle(vm, "velthar"); vm.travelWith(ids[1])
        vm.strollTogether("velthar", "Velthar", "tavern", "in der Taverne", emptyList()); assertEquals("unterwegs in der Taverne", vm.partner!!.scene)
        vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == ids[1]) it.copy(scene = "auf einem Schiff", sceneAt = System.currentTimeMillis()) else it }) }
        vm.strollTogether("velthar", "Velthar", null, null, emptyList()); assertEquals("auf einem Schiff", vm.partner!!.scene)
        vm.arriveTogether(app.velthar.game.VillageTown.of(hamlet), null); assertTrue(vm.partner!!.scene.startsWith("auf Reisen in")); vm.travelWith(""); assertEquals("", vm.character(ids[1])!!.scene); vm.cancelAi() }
    @Test fun whoComesAlongIsInTheScene() { val vm = vm(); duo(vm); val d = app.velthar.game.VillageTown.of(hamlet); val mate = vm.partner!!
        val id = vm.playVisit(d, "square"); vm.cancelAi(); assertEquals(listOf(mate.id), vm.story(id)!!.companionIds)
        vm.updateProfile { p -> p.copy(stories = p.stories.map { it.copy(messages = it.messages + app.velthar.data.ChatMessage("assistant", "Willkommen.")) }) }
        vm.travelWith(""); vm.playVisit(d, "market"); vm.cancelAi(); assertEquals(emptyList<String>(), vm.story(id)!!.companionIds)
        assertEquals("Riecht nach Ärger.", app.velthar.game.Partner.parse("*Er schnaubt und bleibt stehen.*\n\n**${mate.name}:** „Riecht nach Ärger.“\n<state>{}</state>", mate.name)) }
    @Test fun theirTroubleBecomesAnAdventure() { val vm = vm(); village(vm); val (d, s) = errandIn(vm); vm.takeErrand(vm.errandOffer(d, s.who)!!)
        val id = vm.playVisit(d, s.site, s.who, help = true); vm.cancelAi(); val story = vm.story(id)!!
        assertTrue(s.who.trouble in story.messages.first { it.role == "user" }.text)
        story.state.npcs[s.who.name]!!.let { assertTrue(it, "Abenteuer" in it && "Gefallen" in it) } }
    @Test fun errandStreet() { var site = "square"
        street("90_errand_street", 0f, { vm -> village(vm); val (d, s) = errandIn(vm); val e = vm.errandOffer(d, s.who)!!; vm.takeErrand(e); site = d.staysAt(System.currentTimeMillis()).first { it.who.id == e.target }.site }) { vm -> VisitInsideScreen(vm, hamlet.id, site, {}, {}) } }
    @Test fun theWorldLoads() = lit(0.4f) { screen("99r_loading", { _ -> app.velthar.ui.street.Loading(true, null, 3, "velthar", 0.4f, "Eichenfurt", false) { 0.62f } }) }
    @Test fun aRoomLoads() = lit(1f) { screen("99s_loading_room", { _ -> app.velthar.ui.street.Loading(true, app.velthar.ui.Room.TAVERN, 4, "velthar", 1f, "Zum Goldenen Krug", false) { 0.3f } }) }
    @Test fun homeStreet() = street("80_home_street", 0f, { settle(it, "velthar") }) { vm -> HomeScreen(vm, {}) {} }
    @Test fun villageStreet() = street("81_village_street", 0.45f, { village(it) }) { vm -> VisitScreen(vm, hamlet.id, {}, {}) }
    @Test fun cityStreet() = street("82_neonia_street", 1f) { vm -> VisitScreen(vm, "neonia", {}, {}) }

    @Test fun houseStreet() = street("83_house_street", 0f, { settle(it, "velthar") }) { vm -> InsideScreen(vm, "velthar", "me", {}, {}, {}) }
    @Test fun tavernStreet() = street("84_tavern_street", 1f, { village(it) }) { vm -> VisitInsideScreen(vm, hamlet.id, "tavern", {}, {}) }

    @Test fun homeTownNight() = lit(1f) { screen("41_home_town_night", { vm -> HomeScreen(vm, {}) {} }) { settle(it, "velthar") } }
    @Test fun homeTownCity() = lit(0f) { screen("42_home_town_halvern", { vm -> HomeScreen(vm, {}) {} }) { settle(it, "halvern") } }
    @Test fun homeTownAsh() = lit(0.5f) { screen("43_home_town_aschezeit", { vm -> HomeScreen(vm, {}) {} }) { settle(it, "aschezeit") } }
    @Test fun homeTownEmpty() = lit(0f) { screen("44_home_town_empty", { vm -> HomeScreen(vm, {}) {} }) }

    @Test fun insideYourHouse() = lit(0f) { screen("45_inside_your_house", { vm -> InsideScreen(vm, "velthar", "me", {}, {}) {} }) { settle(it, "velthar") } }
    @Test fun insideTheirHouse() = lit(1f) { screen("46_inside_their_house", { vm -> InsideScreen(vm, "velthar", "house:" + vm.lifeMates.first().id, {}, {}) {} }) { settle(it, "velthar") } }
    @Test fun insideTheGate() = lit(0f) { screen("47_inside_the_gate", { vm -> InsideScreen(vm, "velthar", "gate", {}, {}) {} }) { settle(it, "velthar") } }

    // Travelling: the map in the town hall, a village by day and by night, its buildings and people, a city of another world.
    private val hamlet = app.velthar.game.VillageGenerator.generate(42, app.velthar.game.Morality.NEUTRAL, populationOverride = 280)
    private fun village(vm: AppViewModel) = vm.updateProfile { it.copy(villages = listOf(hamlet)) }
    @Test fun townHall() = lit(0f) { screen("60_town_hall", { vm -> InsideScreen(vm, "velthar", "townhall", {}, {}) {} }) { settle(it, "velthar"); village(it) } }
    @Test fun visitVillage() = lit(0f) { screen("61_visit_village", { vm -> VisitScreen(vm, hamlet.id, {}, {}) }) { village(it) } }
    @Test fun visitVillageNight() = lit(1f) { screen("62_visit_village_night", { vm -> VisitScreen(vm, hamlet.id, {}, {}) }) { village(it) } }
    @Test fun visitTavern() = lit(0f) { screen("63_visit_tavern", { vm -> VisitInsideScreen(vm, hamlet.id, "tavern", {}, {}) }) { village(it) } }
    @Test fun visitHall() = lit(0f) { screen("64_visit_hall", { vm -> VisitInsideScreen(vm, hamlet.id, "townhall", {}, {}) }) { village(it) } }
    @Test fun meetSomeone() = lit(0f) { screen("65_meet", { vm -> val d = app.velthar.game.VillageTown.of(hamlet)
        Meet(vm, d, d.staysAt(System.currentTimeMillis()).first { it.who.wares.isNotEmpty() }) {} }) }
    private fun errandIn(vm: AppViewModel): Pair<app.velthar.game.Destination, app.velthar.game.Stay> { val d = app.velthar.game.VillageTown.of(hamlet)
        val now = System.currentTimeMillis()
        // Not everybody is up at every hour: whoever has one is met when they are.
        return d to (0L..23L).firstNotNullOf { h -> d.staysAt(now + h * 3_600_000L).firstOrNull { !it.asleep && vm.errandOffer(d, it.who)?.kind == app.velthar.data.Errand.BRING } } }
    @Test fun someoneNeedsAHand() = lit(0f) { screen("67_errand_offer", { vm -> val (d, s) = androidx.compose.runtime.remember { errandIn(vm) }; Meet(vm, d, s) {} }) }
    @Test fun errandOnTheMap() = lit(0f) { screen("68_errand_map", { vm -> VisitScreen(vm, hamlet.id, {}, {}) }) { vm -> village(vm); errandIn(vm).let { (d, s) -> vm.takeErrand(vm.errandOffer(d, s.who)!!) } } }
    @Test fun whatATraderSellsYouCanBuy() {
        val vm = vm(); val rope = "Seil (15 m)"; val cost = app.velthar.game.Shop.price(rope); vm.updateProfile { it.copy(coins = cost + 1) }
        assertTrue(vm.buyWare(rope, "Hila")); assertEquals(1, vm.profile.coins); assertTrue(rope in vm.profile.bag); assertTrue("Hila" in vm.profile.itemNotes[rope]!!)
        assertTrue("only once", !vm.buyWare(rope, "Hila")); assertTrue("not on credit", !vm.buyWare("Laterne", "Hila")); assertEquals(1, vm.profile.coins)
    }
    @Test fun visitCity() = lit(1f) { screen("66_visit_neonia", { vm -> VisitScreen(vm, "neonia", {}, {}) }) }
    /** A whole destination at its real size, to see that nothing overlaps. */
    private fun whole(name: String, d: app.velthar.game.Destination) = lit(0.1f) { screen(name, { _ ->
        val stays = d.staysAt(java.util.Calendar.getInstance().apply { set(2026, 9, 14, 11, 0, 0) }.timeInMillis)
        androidx.compose.foundation.layout.Box(Modifier.requiredSize(760.dp, 900.dp)) { TownScene(visitSites(d, stays), roadsOf(d.plan), emptyList(), Modifier.fillMaxSize(), d.id, framed = false, scale = 1.3f, walls = wallsOf(d)) }
    }) }
    @Test @org.robolectric.annotation.Config(qualifiers = "w760dp-h900dp-mdpi") fun wholeVillage() = whole("67_whole_village", app.velthar.game.VillageTown.of(hamlet))
    @Test @org.robolectric.annotation.Config(qualifiers = "w760dp-h900dp-mdpi") fun wholeNeonia() { val d = app.velthar.game.Cities.of("neonia")!!; lit(1f) { screen("69_whole_neonia", { _ ->
        androidx.compose.foundation.layout.Box(Modifier.requiredSize(760.dp, 900.dp)) { TownScene(visitSites(d, d.staysAt(0L)), roadsOf(d.plan), emptyList(), Modifier.fillMaxSize(), d.id, framed = false, scale = 1.3f, walls = wallsOf(d)) } }) } }
    @Test @org.robolectric.annotation.Config(qualifiers = "w760dp-h900dp-mdpi") fun wholeCity() = whole("68_whole_wahrstadt", app.velthar.game.Cities.of("wahrstadt")!!)

    @Test fun messagesAreNeverPaidWithCoinsAndTheServerSaysHowMany() {
        val vm = vm(); village(vm); val d = app.velthar.game.VillageTown.of(hamlet); val today = app.velthar.data.localDay()
        fun purse(free: Int) = vm.updateProfile { p -> p.copy(freeMessagesLeft = free, freeMessagesDay = 40, freeMessagesHeard = 0, coins = 45, lastLoginDay = today, stories = p.stories.map { it.copy(messages = it.messages + app.velthar.data.ChatMessage("assistant", "Willkommen.")) }) }
        val id = vm.playVisit(d, "square"); vm.cancelAi()
        purse(1); vm.playVisit(d, "market"); vm.cancelAi(); assertEquals(0, vm.profile.freeMessagesLeft)
        val before = vm.story(id)!!.messages.size; vm.playVisit(d, "square"); assertEquals(45, vm.profile.coins); assertEquals(before, vm.story(id)!!.messages.size)
        purse(30); vm.hearFree(25); assertEquals("ten were used", 15, vm.profile.freeMessagesLeft)
        vm.hearFree(20); assertEquals("never down within a day", 15, vm.profile.freeMessagesLeft)
        vm.hearFree(60); assertEquals(50, vm.profile.freeMessagesLeft); vm.hearFree(0); assertEquals(50, vm.profile.freeMessagesLeft)
        // Each recommendation is paid once, however often the server is asked.
        val me = app.velthar.ai.Multiplayer.Me("ana", "Ana", recommended = 2); repeat(3) { vm.payRecommendations(me) }; assertEquals(145, vm.profile.coins)
        vm.payRecommendations(me.copy(recommended = 3)); assertEquals(195, vm.profile.coins)
    }

    @Test fun aVisitIsOneStoryPerPlace() {
        val vm = vm(); village(vm)
        val d = app.velthar.game.VillageTown.of(hamlet)
        val someone = d.staysAt(System.currentTimeMillis()).first { it.who.talk }
        val free = vm.profile.freeMessagesLeft
        val id = vm.playVisit(d, someone.site, someone.who)
        val s = vm.story(id)!!
        assertEquals(hamlet.id, s.villageId); assertEquals("velthar", s.worldId)
        assertTrue(someone.who.name in s.state.npcs && someone.who.name in s.messages.first().text)
        assertEquals("the first scene is free", free, vm.profile.freeMessagesLeft)
        assertEquals("the same step again changes nothing", id, vm.playVisit(d, someone.site, someone.who))
        assertEquals(1, vm.profile.stories.size); assertEquals(1, vm.story(id)!!.messages.size)
        vm.cancelAi()
        // Later, at another place: the same story goes on, as a normal turn.
        vm.updateProfile { p -> p.copy(stories = p.stories.map { it.copy(messages = it.messages + app.velthar.data.ChatMessage("assistant", "Willkommen.")) }) }
        assertEquals(id, vm.playVisit(d, "square"))
        assertEquals(3, vm.story(id)!!.messages.size); assertEquals(free - 1, vm.profile.freeMessagesLeft)
        assertTrue(someone.who.name in vm.story(id)!!.state.npcs)
        // Without messages or coins nothing is written into the story.
        vm.cancelAi()
        vm.updateProfile { p -> p.copy(freeMessagesLeft = 0, coins = 0, lastLoginDay = app.velthar.data.localDay(), stories = p.stories.map { it.copy(messages = it.messages + app.velthar.data.ChatMessage("assistant", "Na?")) }) }
        vm.playVisit(d, "market")
        assertEquals(4, vm.story(id)!!.messages.size)
        vm.cancelAi()
    }

    /** Every model and every room on one sheet each: nothing painted off its canvas, nothing left blank, and night keeps them readable. */
    @OptIn(ExperimentalLayoutApi::class)
    private fun models(name: String, world: String, night: Float) = lit(night) { screen(name, {
        FlowRow(Modifier.fillMaxSize().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Look.entries.forEach { Model(it, Modifier.size(94.dp), seed = it.ordinal, world = world) }
        }
    }) }
    /** Velthar whole, at its real size: thirteen districts inside the walls and a crowd at each, as on a busy evening. */
    private fun city(name: String, ring: Int) = lit(0.2f) { screen(name, {
        val c = app.velthar.game.Town.city(ring)
        val crowd = listOf(14, 10, 5, 2, 3, 2, 3, 3, 1, 6, 7, 4, 2)
        val figures = c.plan.places.flatMapIndexed { i, p ->
            List(crowd[i % crowd.size]) { n -> Figure("p$i-$n", "Gast $n", p.id, if (n == 0 && i == 1) Figure.Kind.ME else if (n % 5 == 1) Figure.Kind.FRIEND else Figure.Kind.PLAYER,
                face = listOf("🦊", "🐺", "🦉", "", "🧙", "")[n % 6], says = if (n == 2 && i % 3 == 0) "Who's up for the crypt tonight?" else null) }
        }
        androidx.compose.foundation.layout.Box(Modifier.requiredSize(c.w.dp, c.h.dp)) {
            TownScene(sitesOf(c.plan).map { it.copy(scale = DISTRICT) } + cityHouses(c, 34f * 1.15f), roadsOf(c.plan), figures,
                Modifier.fillMaxSize(), framed = false, scale = 1.15f, walls = androidx.compose.ui.geometry.Rect(c.left, c.top, c.right, c.bottom))
        }
    }) }
    // The city grows with its players: the core, then the stage quarter. Each shot is as large as the city.
    @Test @org.robolectric.annotation.Config(qualifiers = "w670dp-h980dp-mdpi") fun cityCore() = city("52_city_core", 0)
    @Test @org.robolectric.annotation.Config(qualifiers = "w1050dp-h1360dp-mdpi") fun cityTwenty() = city("53_city_twenty", 1)
    @Test fun modelsDay() = models("48_models_day", "velthar", 0f)
    @Test fun modelsNight() = models("49_models_night", "aschezeit", 1f)

    @OptIn(ExperimentalLayoutApi::class)
    private fun rooms(name: String, world: String, night: Float) = lit(night) { screen(name, {
        FlowRow(Modifier.fillMaxSize().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Room.entries.forEach { RoomScene(it, listOf(Figure("x", it.name.lowercase(), "", Figure.Kind.COMPANION)), Modifier.width(131.dp).height(90.dp), seed = it.ordinal, world = world) }
        }
    }) }
    @Test fun farPlaces() = screen("50b_far_places", { FlowRow(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(Room.PASS, Room.DESERT, Room.SHIP, Room.CAVE).forEach { r -> for (n in listOf(0f, 0.5f, 1f)) RoomScene(r, emptyList(), Modifier.width(if (n == 0f) 400.dp else 197.dp).height(if (n == 0f) 118.dp else 84.dp), seed = r.ordinal + (n * 3).toInt(), night = n) } } })
    @Test fun oldPlaces() = screen("50c_old_places", { FlowRow(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(Room.HARBOUR, Room.BRIDGE, Room.ALLEY, Room.GRAVEYARD, Room.DUNGEON).forEach { r -> for (n in listOf(0f, 1f)) RoomScene(r, emptyList(), Modifier.width(197.dp).height(150.dp), seed = r.ordinal + n.toInt(), night = n, world = if (r == Room.ALLEY && n == 1f) "neonia" else "velthar") } } })
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h1130dp-night-xhdpi") fun otherTimes() = screen("50d_other_times", { FlowRow(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(Room.STARSHIP, Room.CORRIDOR, Room.NEON, Room.CLASSROOM, Room.WARD, Room.STORE, Room.PLATFORM, Room.COMPARTMENT).forEach { r -> for (n in listOf(0f, 1f)) RoomScene(r, emptyList(), Modifier.width(197.dp).height(132.dp), seed = r.ordinal + n.toInt(), night = n) } } })
    @Test fun roomsDay() = rooms("50_rooms_day", "velthar", 0f)
    @Test fun roomsNight() = rooms("51_rooms_night", "halvern", 1f)

    private fun wizardShot(name: String, page: Int, template: String? = null) {
        val vm = vm()
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface {
            if (page == 0) CompanionWizard(vm, template, {}, {}) else WizardJump(vm, template, page)
        } } }
        compose.mainClock.advanceTimeBy(4_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
    @Test fun wizardStart() = wizardShot("13_wizard_start", 0)
    @Test fun wizardLook() = wizardShot("14_wizard_look", 1, "ysolde")
    @Test fun wizardPersonality() = wizardShot("15_wizard_personality", 2, "ysolde")
    @Test fun wizardLife() = wizardShot("15b_wizard_life", 3, "ysolde")
    @Test fun wizardBond() = wizardShot("15c_wizard_bond", 4, "ysolde")
    @Test fun wizardVoice() = wizardShot("15d_wizard_voice", 5, "ysolde")
    @Test fun sliders() = screen("22b_sliders", { _ -> androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) { app.velthar.data.TRAITS.take(7).forEachIndexed { i, t -> LabeledSlider(t.label, i * 2 - 4, t.min, t.max) {} } } }) { }
    @Test fun wizardDone() = wizardShot("16_wizard_done", 6, "ysolde")

    /** Eigenleben: the companions' map, and a chat after a four-hour pause (where they are now, under the last message). */
    @Test fun lifeMap() {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val ids = (0..4).map { vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[it]).id }
        val now = System.currentTimeMillis()
        vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == ids[0]) it.copy(lifeLog = listOf(
            app.velthar.data.LifeEntry(now - 26 * 3_600_000L, "📚 Bibliothek", "Erishti hat ein Buch gefunden, dessen Runen beim Lesen die Reihenfolge wechseln.", "Erishti"),
            app.velthar.data.LifeEntry(now - 3 * 3_600_000L, "🍺 Taverne", "Erishti hat Brandt beim Kartenspiel um ein Geheimnis geschlagen und schuldet ihm jetzt trotzdem einen Gefallen.", "Erishti", listOf("Brandt Aschegrund")),
        )) else it }) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { LifeMapScreen(vm, ids[0], {}, {}) } } }
        compose.mainClock.advanceTimeBy(3_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/30_life_map.png")
    }

    @Test fun chatAfterPause() {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val c = vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0])
        val then = System.currentTimeMillis() - 4 * 3_600_000L
        vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
            app.velthar.data.ChatMessage("user", tr("*Ich setze mich zu dir.* Was schreibst du da?", "*I sit down next to you.* What are you writing?"), time = then - 60_000),
            app.velthar.data.ChatMessage("assistant", "*klappt das Notizbuch zu* Eine Formel, die nicht zurückbeißt. Meistens.", null, c.name, time = then),
        ), greetedAt = System.currentTimeMillis()))) }   // greeting already done: shows the strip, not the typing bubble
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { ChatScreen(vm, c.id, {}, {}) } } }
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/31_chat_after_pause.png")
    }

    /** Read-aloud running: the bar with pause/stop, and the reply's speaker button turned into a stop button. */
    @Test fun readingAloud() {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val c = vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0])
        val reply = "*klappt das Notizbuch zu* Eine Formel, die nicht zurückbeißt. Meistens."
        vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
            app.velthar.data.ChatMessage("user", "Was schreibst du da?"),
            app.velthar.data.ChatMessage("assistant", reply, null, c.name),
        )))) }
        app.velthar.ai.Speech.started("phone"); app.velthar.ai.Speech.current = reply
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { ChatScreen(vm, c.id, {}, {}) } } }
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/32_reading_aloud.png")
        app.velthar.ai.Speech.stop()
    }

    @Test fun songInChat() {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val c = vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS.first { it.id == "juna" })
        val song = app.velthar.ai.Chiptune.normalize(app.velthar.data.Song(title = "Lied vom Hafen", by = c.id, byName = c.name, mood = "SAD",
            lyrics = "Die Segel gehn, und du bleibst hier –\nnimm dieses Lied als Licht mit dir."))
        vm.updateProfile { p -> p.copy(songs = listOf(song), chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
            app.velthar.data.ChatMessage("user", "Spielst du mir was?", time = 1_000),
            app.velthar.data.ChatMessage("assistant", "*Liadan stimmt die Laute, lächelt schief und beginnt leise zu spielen.* Das hier hab ich heute Nacht geschrieben. Für dich.", null, c.name, song = song.id, time = 2_000),
        )))) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { ChatScreen(vm, c.id, {}, {}) } } }
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/34_song_in_chat.png")
    }

    /** The Notenbuch: chords over the bars, the lead line on a staff, the lyrics underneath. */
    @Test fun songNotenbuch() {
        val vm = vm()
        val song = app.velthar.ai.Chiptune.normalize(app.velthar.data.Song(title = "Lied vom Hafen", byName = "Liadan Lerchensang", mood = "SAD",
            situation = "der Abschied am Hafen",
            lyrics = "Die Segel gehn, und du bleibst hier –\nnimm dieses Lied als Licht mit dir.\nAm Kai brennt noch das alte Licht,\nund niemand weiß, wie leise ich dich hab."))
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface {
            Surface(Modifier.fillMaxSize()) { NotationPage(song) {} }
        } } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/35_notenbuch.png")
    }

    @Test fun resetDialog() {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val c = vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0])
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { ResetCompanionDialog(vm, c.id) {} } } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/33_reset_dialog.png")
    }

    /** A gradient test bitmap standing in for a generated image. */
    private fun fakeImage(vm: AppViewModel, hue: Float): String {
        val bmp = android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint().apply {
            shader = android.graphics.LinearGradient(0f, 0f, 256f, 256f,
                android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.6f, 0.8f)), android.graphics.Color.HSVToColor(floatArrayOf(hue + 60, 0.7f, 0.4f)),
                android.graphics.Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, 256f, 256f, paint)
        return app.velthar.ai.ImageGen.save(ApplicationProvider.getApplicationContext<Application>(), bmp, "test_$hue.jpg")
    }

    @Test fun chatWithPhoto() {
        val vm = vm()
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val c = vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS.first { it.name.startsWith("Pim") })
        // A picture as the photo, imported the way the picker does it: large file in, at most 1024 px out.
        val big = java.io.File(ctx.cacheDir, "big.jpg")
        val scene = app.velthar.ai.Portraits.load(ctx, "preset:p_marten", 1024)!!.let { android.graphics.Bitmap.createBitmap(it, 0, 0, it.width, it.width * 2 / 3) }
        big.outputStream().use { android.graphics.Bitmap.createScaledBitmap(scene, 2400, 1600, true).compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
        val photo = app.velthar.ai.Portraits.importShown(ctx, android.net.Uri.fromFile(big))
        app.velthar.ai.Portraits.load(ctx, photo, 4000)!!.let { org.junit.Assert.assertTrue("${it.width}x${it.height}", it.width in 900..1024 && it.height in 600..700) }
        vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
            app.velthar.data.ChatMessage("user", "Schau mal, wen ich heute getroffen habe!", photo = photo, seen = "Ein Marder mit einer Laterne."),
            app.velthar.data.ChatMessage("assistant", "*drückt die Nase an das Bild* Ein Marder! Mit LATERNE! Hat der die geklaut? Frag ihn, wo es noch welche gibt. Für einen Freund.", null, c.name, affection = 1),
        )))) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { ChatScreen(vm, c.id, {}, {}) }
            PhotoToShow(photo, "Pim") {}
        } } } }
        repeat(20) { compose.mainClock.advanceTimeBy(200); Thread.sleep(25) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/40_chat_photo.png")
        vm.deleteFrom(c.id, 0)   // gone from the chat, gone from the phone
        org.junit.Assert.assertFalse(app.velthar.ai.ImageGen.file(ctx, photo).exists())
    }

    @Test fun townPaper() {
        val paper = app.velthar.data.Paper(1, "Marder besiegt Teekanne", "In der Taverne kam es am Dienstag zu einem Handgemenge zwischen Pim und einer Teekanne. Die Teekanne unterlag.\n\nJuna und Brandt wurden erneut gemeinsam gesehen. Auf Nachfrage behaupteten beide, es gehe um Holz. Das Holz wollte sich nicht äußern.")
        compose.setContent { VelTheme(vm().data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { GazetteDialog(listOf(
            app.velthar.game.Gazette.Item("🤝", "Neue Freundschaft: Liadan & Brandt", "Zuletzt zusammen gesehen: Taverne."),
            app.velthar.game.Gazette.Item("🗺️", "Pim · Taverne", "Pim hat mit einer Teekanne gerungen und gewonnen.")), paper, false) {} } } }
        compose.onNode(androidx.compose.ui.test.isDialog()).captureRoboImage("build/outputs/roborazzi/41_paper.png")
    }

    @Test fun chatWithImages() {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val c = vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0])
        val portrait = fakeImage(vm, 260f)
        val scene = fakeImage(vm, 20f)
        vm.updateProfile { p -> p.copy(
            characters = p.characters.map { if (it.id == c.id) it.copy(portrait = portrait) else it },
            chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
                app.velthar.data.ChatMessage("user", "Zeig mir die Rune unter dem Wald."),
                app.velthar.data.ChatMessage("assistant", "*zieht eine Braue hoch* Nur wenn du sie richtig aussprichst, Schätzchen.", "Er ist süß, wenn er sich bemüht.", c.name),
                app.velthar.data.ChatMessage("image", "Szene mit ${c.name}", image = scene),
            ))),
        ) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface {
            ChatScreen(vm, c.id, {}, {})
        } } }
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/17_chat_images.png")
    }

    /** The chat after this round of work: heart feedback, reroll, quick replies, typing, a celebration – light and dark. */
    private fun aliveChat(name: String, mode: String, plain: Boolean = false) {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val c = vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0])
        vm.updateProfile { p -> p.copy(
            characters = p.characters.map { if (it.id == c.id) (if (plain) it else it.copy(portrait = fakeImage(vm, 260f))).copy(affection = 12) else it },
            chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
                app.velthar.data.ChatMessage("user", tr("*Ich setze mich zu dir.* Was schreibst du da?", "*I sit down next to you.* What are you writing?")),
                app.velthar.data.ChatMessage("assistant", tr("*klappt das Notizbuch zu, bevor du hineinsehen kannst* Eine Formel, die nicht zurückbeißt. Meistens. Und du – setzt du dich immer ungefragt zu Fremden?", "*snaps the notebook shut before you can look* A formula that doesn't bite back. Mostly. And you – do you always sit down with strangers unasked?"),
                    tr("Neugierig. Zu neugierig, vielleicht.", "Curious. Too curious, perhaps."), c.name, affection = 2),
                app.velthar.data.ChatMessage("user", tr("Nur zu den interessanten.", "Only with the interesting ones.")),
                app.velthar.data.ChatMessage("assistant", tr("*Die Mundwinkel zucken.* Schmeichler. Sag mir deinen Namen – richtig ausgesprochen.", "*The corners of her mouth twitch.* Flattery. Tell me your name – pronounced properly."), tr("Er gefällt mir.", "I like this one."), c.name, affection = 1),
            ), ideas = listOf(tr("Tay. Mit langem a.", "Tay. With a long a."), tr("*Ich flüstere ihn ihr ins Ohr*", "*I whisper it in her ear*"), tr("Erst deiner, Runenmeisterin", "Yours first, rune mistress")))),
        ) }
        vm.toast = null
        if (!plain) vm.toast = AppViewModel.Toast("🌱", tr("Erishti und du: Vertraut", "Erishti and you: Familiar"), big = true)
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = mode)) { AppSurface {
            androidx.compose.foundation.layout.Box { ChatScreen(vm, c.id, {}, {}); CelebrationToast(vm) }
        } } }
        compose.mainClock.advanceTimeBy(1_200)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
    /** The chat for the README: Erishti as players see her, nothing in front of it. */
    @Test fun chatPlain() = aliveChat("27p_chat", "dark", plain = true)
    @Test fun chatAliveDark() = aliveChat("27_chat_alive_dark", "dark")
    @Test fun chatAliveLight() = aliveChat("28_chat_alive_light", "light")

    private fun venture(vm: AppViewModel, going: Boolean) { val c = vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0]); vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(portrait = fakeImage(vm, 260f), affection = 24) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
        app.velthar.data.ChatMessage("user", "Was ist das für eine Karte?"), app.velthar.data.ChatMessage("assistant", "*faltet sie auf, ganz vorsichtig* Eine Schatzkarte. Vielleicht. Die Tinte ist jünger als das Papier, und das stört mich.", speaker = c.name),
        app.velthar.data.ChatMessage("user", "Dann lass uns zur Ruine gehen und nachsehen!"), app.velthar.data.ChatMessage("assistant", "*sieht zum Fenster* Bei dem Regen? Die Ruine steht seit dreihundert Jahren. … Gib mir zwei Minuten für die Stiefel.", speaker = c.name)))),
        stories = if (going) listOf(app.velthar.data.Story(title = "Die nasse Karte", companionIds = listOf(c.id), tags = listOf(app.velthar.game.Venture.tag(c.id)))) else emptyList()) } }
    @Test fun daydreamOffer() = screen("29e_tagtraum", { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) }) { vm -> venture(vm, false); vm.updateProfile { p -> p.copy(grownUp = 1, onboarded = true, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { it.copy(affection = 82) }, chats = p.chats.map { ch -> val now = System.currentTimeMillis(); ch.copy(messages = listOf("user" to "Du bist heute so still.", "assistant" to "*sieht von der Arbeit auf* Ich war kurz woanders.", "user" to "Wo denn?", "assistant" to "*räuspert sich* Nirgends.", "user" to app.velthar.game.Daydreams.ask(), "assistant" to "*streicht die Seite glatt, die schon glatt war* Wir haben uns im Archiv versteckt, zwischen zwei Regalen, und da war Platz für höchstens anderthalb. Dann hat jemand nach einem Buch gefragt. Mehr sage ich nicht.").mapIndexed { i, (r, x) -> app.velthar.data.ChatMessage(r, x, time = now - 60_000L * (6 - i)) }) }) } }
    @Test fun ventureOffer() = screen("29b_venture", { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) }) { venture(it, false) }
    @Test fun ventureGoing() = screen("29c_venture_going", { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) }) { venture(it, true) }

    private fun atTheHarbour(vm: AppViewModel) { val c = vm.adoptTemplate(app.velthar.data.Templates.companion("ysolde")!!)
        vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(scene = "am alten Hafen, vor der letzten Laterne", sceneAt = System.currentTimeMillis()) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
            app.velthar.data.ChatMessage("user", "Komm, wir gehen zum Hafen. Ich will das Schiff sehen."), app.velthar.data.ChatMessage("assistant", "*zieht den Kragen hoch* Du willst das Schiff sehen. Um diese Zeit. *geht trotzdem voraus* Pass auf die Taue auf, die sehen im Dunkeln alle gleich aus.", speaker = c.name)), ideas = listOf("Welches ist es?", "*Ich halte dir die Hand hin.*")))) } }
    @Test fun meetingSomewhere() = lit(1f) { screen("29h_meeting", { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) }) { atTheHarbour(it) } }
    @Test fun meetingInside() { withinAtOnce = true; try { street("98d_meeting_inside", 1f, { atTheHarbour(it) }) { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) } } finally { withinAtOnce = false } }
    private fun been(vm: AppViewModel): String { val c = vm.adoptTemplate(app.velthar.data.Templates.companion("ysolde")!!); val now = System.currentTimeMillis(); val d = 86_400_000L
        fun u(t: String, at: Long) = app.velthar.data.ChatMessage("user", t, time = at)
        fun a(t: String, at: Long, p: String?, h: String = "21:10") = app.velthar.data.ChatMessage("assistant", t, speaker = c.name, time = at, place = p?.let { app.velthar.data.Where(it, h) })
        vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(affection = 45, scene = "am alten Hafen, vor der letzten Laterne", sceneAt = now) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
            u("Zeigst du mir deine Bibliothek?", now - 9 * d), a("*schiebt einen Stapel Bücher beiseite, damit du sitzen kannst* Fass das rote nicht an. Es beißt.", now - 9 * d, "in der Bibliothek", "15:30"), u("Und jetzt in den Wald!", now - 3 * d), a("*seufzt, nimmt aber schon den Mantel*", now - 3 * d, "im Flüsterwald", "23:40"), a("Komm gut heim.", now - 3 * d + 9, null),
            u("Komm, wir gehen zum Hafen.", now - 5000), a("*zieht den Kragen hoch* Um diese Zeit. *geht trotzdem voraus* Pass auf die Taue auf, die sehen im Dunkeln alle gleich aus.", now, "am alten Hafen, vor der letzten Laterne"))))) }
        vm.createStory(app.velthar.data.Story(id = "s7", title = "Die Seeschwalbe", companionIds = listOf(c.id), messages = listOf(a("Der Wind steht gut.", now - 5 * d, "An Deck der Seeschwalbe", "Morgen"), a("Es tropft.", now - 4 * d, "Schmugglerhöhle", "")))); return c.id }
    @Test fun placesInAChat() = lit(1f) { screen("29i_places", { vm -> ChatScreen(vm, vm.profile.characters.first { it.fromTemplate == "ysolde" }.id, {}, {}) }) { vm -> been(vm) } }
    @Test fun placesInTheChronicle() = screen("29j_places", { vm -> ChronicleScreen(vm, vm.profile.characters.first { it.fromTemplate == "ysolde" }.id, {}, {}) }) { vm -> been(vm) }
    @Test fun reacts() = screen("29f_reacts", { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) }) { vm -> val c = vm.adoptTemplate(app.velthar.data.Templates.companion("ysolde")!!)
        vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
            app.velthar.data.ChatMessage("assistant", "*klappt das Notizbuch zu, etwas zu schnell* Das ist eine Formel. Eine wichtige. Und nein, das ist kein Herz am Rand, das ist ein Runenfragment.", speaker = c.name, mark = "😂", markedAt = 5),
            app.velthar.data.ChatMessage("user", "Mit einem T daneben?", quote = "das ist kein Herz am Rand, das ist ein Runenfragment.", mark = "👀"),
            app.velthar.data.ChatMessage("assistant", "*wischt Tinte über die Stelle* T wie Tinte. Lach noch einmal, und du schreibst die Fußnoten.", speaker = c.name)), ideas = listOf("Ich lache gar nicht. *lacht*")))) } }
    @Test fun typing() = screen("29_typing", { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) }) { vm ->
        val c = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!)
        vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "Pim! Was hast du da im Maul?"))))) }
        vm.typingFor = c.id
    }

    @Test fun presetCompanions() = appShot("30_companions_presets", { vm ->
        listOf("ysolde", "pim", "brann", "vex").forEach { vm.adoptTemplate(app.velthar.data.Templates.companion(it)!!) }
    }, tabIndex = 1)

    @Test fun portraitPicker() = screen("31_portrait_picker", { vm ->
        PortraitPickerSheet(vm, canPaint = true, onPaint = {}, onPick = { _, _ -> }, onDismiss = {})
    })

    @Test fun messageMenu() = screen("32_message_menu", { vm ->
        MessageMenu(app.velthar.data.ChatMessage("assistant", "*klappt das Notizbuch zu* Eine Formel, die nicht zurückbeißt.", mark = "😂"), {}, {}, {}, {}, onPin = {}, onQuote = {}, onMark = {})
    })

    @Test fun somethingFromTheBag() { val vm = vm(); vm.updateProfile { it.copy(onboarded = true, name = "Tay") }; var took = ""
        compose.mainClock.autoAdvance = false; compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { androidx.compose.runtime.CompositionLocalProvider(LocalItemUse provides ItemUse("Benutzen") { took = it }) {
            InventoryGrid("Deine Tasche", listOf("Laterne", "Dolch (✦ Frostbiss: Wunden gefrieren)", "Seil", "Brief mit rotem Siegel"), Modifier.padding(16.dp)) } } } }
        compose.mainClock.advanceTimeBy(2_500); compose.onNodeWithText("Dolch").performClick(); compose.mainClock.advanceTimeBy(1_500); compose.onRoot().captureRoboImage("build/outputs/roborazzi/18b_bag_use.png")
        compose.onNodeWithText("Benutzen").performClick(); assertEquals("Dolch", took) }
    @Test fun inventory() {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val pim = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!)
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) {
                InventoryGrid(pim)
                MessageBubble(app.velthar.data.ChatMessage("assistant", "*Pim tauscht.* Knopf gegen Löffel! Pim nimmt nicht. Meistens.", speaker = "Pim",
                    gained = listOf("Ein Messingknopf"), lost = listOf("Glänzender Messinglöffel"),
                    meGained = listOf("Glänzender Messinglöffel"), meLost = listOf("Ein Messingknopf")), them = pim)
            }
        } } }
        compose.mainClock.advanceTimeBy(2_500)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/18_inventory.png")
    }

    @Test fun relationship() {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val pim = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!)
            .copy(affection = 52, milestones = listOf("Erstes Geschenk", "Erster Insiderwitz"), playerFacts = listOf("Hat eine Katze namens Bohne", "Mag keinen Regen"),
                itemNotes = mapOf("Glänzender Messinglöffel" to "von dir · 5.11."))
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) {
                RelationshipCard(pim, 1)
                MessageBubble(app.velthar.data.ChatMessage("assistant", "*Pim hält den Ring hoch, die Ohren flach.* Er gehört … Urpi. Pim wollte ihn zurückgeben. Wirklich.",
                    speaker = "Pim", milestone = "Geheimnis enthüllt: der Ring"), them = pim)
            }
        } } }
        compose.mainClock.advanceTimeBy(2_500)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/20_relationship.png")
    }

    /** How large the phone sets its type; the screens where that once broke something are kept in both sizes. */
    /** VELTHAR_BIG=1.5 looks at any screen in very large type. */
    private var big = System.getenv("VELTHAR_BIG")?.toFloatOrNull() ?: 1f
    @Test fun largeTypeMap() { big = 1.5f; lit(0f) { screen("99a_large_map", { vm -> VisitScreen(vm, hamlet.id, {}, {}) }) { village(it) } } }
    @Test fun largeTypeVillages() { big = 1.5f; villageCards("99b_large_villages") }
    @Test fun largeTypeBook() { big = 1.5f; screen("99d_large_book", { vm -> LifeBookScreen(vm, {}, {}, november) }) { vm -> lived(vm, false) } }
    @Test fun largeTypeVoices() { big = 1.5f; settingsSound("99e_large_voices") }
    @Test fun largeTypeStory() { big = 1.5f; screen("99c_large_story", { vm -> PlayScreen(vm, "s2") {} }) { vm -> diced(vm) } }
    private var wait = 2_000L
    private fun screen(name: String, content: @androidx.compose.runtime.Composable (AppViewModel) -> Unit, mode: String = "dark", setup: (AppViewModel) -> Unit = {}) {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        setup(vm)
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = if (System.getenv("VELTHAR_LIGHT") != null) "light" else mode)) { val d = androidx.compose.ui.platform.LocalDensity.current; androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, big)) { AppSurface { content(vm) } } } }
        compose.mainClock.advanceTimeBy(wait)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png"); if (System.getenv("VELTHAR_AUDIT") != null) audit(name)
    }

    /** VELTHAR_AUDIT=1: what an eye tires of finding in three hundred pictures. Cut off words, words broken in the middle, ink that hardly stands out; one line each in build/outputs/audit. */
    private fun audit(name: String) { val png = android.graphics.BitmapFactory.decodeFile("build/outputs/roborazzi/$name.png") ?: return; val out = java.io.File("build/outputs/audit").apply { mkdirs() }; val found = mutableListOf<String>()
        fun lum(c: Int): Double { val f = { v: Int -> (v / 255.0).let { if (it <= 0.04045) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) } }; return 0.2126 * f(android.graphics.Color.red(c)) + 0.7152 * f(android.graphics.Color.green(c)) + 0.0722 * f(android.graphics.Color.blue(c)) }
        for (n in compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes(false)) {
            val l = mutableListOf<androidx.compose.ui.text.TextLayoutResult>(); n.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(l); val r = l.firstOrNull() ?: continue; val t = r.layoutInput.text.text; val b = n.boundsInRoot; if (t.isBlank() || b.width < 2 || b.height < 2) continue; val short = t.replace('\n', ' ').take(70)
            if ((0 until r.lineCount).any { r.isLineEllipsized(it) }) found += "GEKÜRZT | $short" else if (r.multiParagraph.didExceedMaxLines) found += "ABGESCHNITTEN | $short"
            if (b.width < r.size.width - 3) found += "SEITLICH WEG | $short"
            for (i in 0 until r.lineCount - 1) { val e = r.getLineEnd(i); if (e in 1 until t.length && t[e - 1].isLetter() && t[e].isLetter()) { found += "WORT ZERTEILT | $short"; break } }
            val ink = r.layoutInput.style.color; if (ink == androidx.compose.ui.graphics.Color.Unspecified || t.none { it.isLetterOrDigit() }) continue
            val x0 = b.left.toInt().coerceIn(0, png.width - 1); val x1 = b.right.toInt().coerceIn(x0 + 1, png.width); val y0 = b.top.toInt().coerceIn(0, png.height - 1); val y1 = b.bottom.toInt().coerceIn(y0 + 1, png.height)
            val seen = HashMap<Int, Int>(); for (y in y0 until y1 step 2) for (x in x0 until x1 step 2) { val c = png.getPixel(x, y) and 0xF8F8F8; seen[c] = (seen[c] ?: 0) + 1 }; val ground = seen.maxByOrNull { it.value }!!.key or (0xFF shl 24)
            val a = ink.alpha; val mix = { f: Float, g: Int -> (f * 255 * a + g * (1 - a)).toInt().coerceIn(0, 255) }; val c = android.graphics.Color.rgb(mix(ink.red, android.graphics.Color.red(ground)), mix(ink.green, android.graphics.Color.green(ground)), mix(ink.blue, android.graphics.Color.blue(ground)))
            val (hi, lo) = listOf(lum(c), lum(ground)).sortedDescending(); val ratio = (hi + 0.05) / (lo + 0.05); val truly = seen.keys.any { k -> listOf(16, 8, 0).all { sh -> kotlin.math.abs(((k shr sh) and 255) - ((c shr sh) and 255)) < 24 } } && lum(c).let { q -> kotlin.math.abs(q - lum(ground)) > 0.002 }; if (ratio < 3.6 && truly) found += "SCHWACH %.1f #%06X auf #%06X | %s".format(ratio, c and 0xFFFFFF, ground and 0xFFFFFF, short) }
        if (found.isNotEmpty()) java.io.File(out, "$name.txt").writeText(found.distinct().joinToString("\n") + "\n") }

    private fun wait(ok: () -> Boolean) { val end = System.currentTimeMillis() + 40_000; while (!ok() && System.currentTimeMillis() < end) { Thread.sleep(20); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); compose.mainClock.advanceTimeBy(50) }; assertTrue("never finished", ok()) }
    private fun warm() {
        // Robolectric only finds the classes its native drawing needs when this thread draws, writes and reads a picture first.
        val one = app.velthar.stickers.Recipe(app.velthar.stickers.Motif.OWL, app.velthar.stickers.Mood.HAPPY, "x", 1); val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val warm = app.velthar.stickers.StickerPacks.save(ctx, "x", listOf(app.velthar.stickers.StickerArt.paint(one, emptyList()) to one), "nobody", 1); android.graphics.BitmapFactory.decodeFile(app.velthar.stickers.StickerPacks.file(ctx, warm.id, "0.webp").path)!!.also { b -> b.copyPixelsToBuffer(java.nio.ByteBuffer.allocateDirect(b.byteCount)) }; app.velthar.stickers.StickerPacks.delete(ctx, warm)
    }
    // ---- stickers: drawn for real, then read back from the phone's storage like after a restart
    private fun stickers(name: String, mode: String, count: Int, target: String = "off", scroll: Boolean = false) {
        val vm = vm(); vm.updateProfile { it.copy(onboarded = true, name = "Tay") }; settle(vm, "velthar"); vm.updateSettings { it.copy(stickerTarget = target, keepMemories = false) }
        compose.mainClock.autoAdvance = false; compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = mode)) { AppSurface { StickerScreen(vm) {} } } }
        warm()
        if (count > 0) { vm.rollStickers(count, app.velthar.stickers.Motif.entries.toSet(), kotlin.random.Random(8)); wait { !vm.stickersBusy && vm.stickerPacks.size == 1 && vm.newStickers == null && vm.stickerFaces.size >= minOf(count, 9) } }
        if (scroll) { compose.onNode(androidx.compose.ui.test.hasScrollToKeyAction()).performScrollToKey("options") }
        compose.mainClock.advanceTimeBy(6_000); compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
    @Test fun memories() {
        val vm = vm(); vm.updateProfile { it.copy(onboarded = true, name = "Tay") }; settle(vm, "velthar"); compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { StickerScreen(vm) {} } } }
        warm(); val c = vm.profile.characters.first(); val had = vm.profile.characters.count { app.velthar.ai.Prompts.stageOf(it.affection) >= 2 }.coerceAtMost(8) + (if (vm.profile.level > 1) 1 else 0); wait { (vm.stickerPacks.firstOrNull()?.stickers?.size ?: 0) == had }
        val new = listOf<() -> Unit>({ vm.keepMemory("level:5", "⭐", "Stufe 5!", app.velthar.stickers.Mood.PARTY) }, { vm.keepMemory("visit:liedmark", "🗺️", "Ich war in Liedmark!", app.velthar.stickers.Mood.COOL) }, { vm.keepMemory("moment", "💛", "Bleib. Nur heute Nacht. Der Regen hört bald auf.", app.velthar.stickers.Mood.LOVE, c) }, { vm.keepMemory("streak:7", "🔥", "7 Tage dabei!", app.velthar.stickers.Mood.HAPPY) }, { vm.keepMemory("egg", "🥚", "Der goldene Pfeil", app.velthar.stickers.Mood.WINK) })
        new.forEachIndexed { i, f -> f(); wait { (vm.stickerPacks.firstOrNull()?.stickers?.size ?: 0) == had + i + 1 } }; vm.keepMemory("level:5", "⭐", "Stufe 5!", app.velthar.stickers.Mood.PARTY)
        wait { vm.stickerFaces.size >= minOf(had + 5, 9) }; assertEquals(1, vm.stickerPacks.size); compose.mainClock.advanceTimeBy(6_000); compose.onRoot().captureRoboImage("build/outputs/roborazzi/90_memories.png")
    }
    @Test fun coins() = screen("93_coins", { vm -> androidx.compose.material3.Surface { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(Gap.page)) { PipExplainText(PipTopic.COINS, vm) } } }, setup = { vm -> vm.updateSettings { it.copy(mpHandle = "mira") } })
    @Test fun skins() = screen("91_skins", { vm -> SkinList(vm) }, setup = { vm -> vm.updateProfile { it.copy(coins = 200) }
        val toy = app.velthar.ui.street.Skin.TOY; val anime = app.velthar.ui.street.Skin.ANIME; assertTrue(vm.wearSkin(toy)); assertEquals(140, vm.profile.coins); assertTrue(vm.wearSkin(app.velthar.ui.street.Skin.REAL)); assertTrue(vm.wearSkin(toy)); assertEquals("bought once", 140, vm.profile.coins); assertFalse(vm.wearSkin(anime)); assertEquals("TOY", vm.profile.skin) })
    @Test fun skinStreet() = street("92_anime_street", 0f, { village(it); it.updateProfile { p -> p.copy(skin = "ANIME") } }) { vm -> VisitScreen(vm, hamlet.id, {}, {}) }
    @Test fun stickersFirst() = stickers("85_stickers_empty", "dark", 0)
    @Test fun stickersPack() = stickers("86_stickers", "dark", 9, "gallery")
    @Test fun stickersOptions() = stickers("87_stickers_options", "light", 15, scroll = true)

    // ---- Learning, the wardrobe, and the popup that announces them.
    @Test fun whatsNew() = screen("54_whats_new", { vm -> WhatsNewDialog(vm) }) { it.showWhatsNew = true }
    @Test fun learn() = screen("55_learn", { vm -> LearnScreen(vm, {}) {} }) { vm ->
        val ids = settle(vm, "velthar")
        vm.updateProfile { p -> p.copy(lesson = app.velthar.data.Lesson(ids[0], "Italienisch", "romantisch"), learnDay = app.velthar.data.localDay(), learnStreak = 3, learnWords = 2, grownUp = 1,
            filters = p.filters.copy(fsk = 18, romance = 2), vocab = listOf(app.velthar.data.Vocab("Italienisch", "ciao", "hallo"), app.velthar.data.Vocab("Italienisch", "il vino", "der Wein"))) }
    }
    // ---- a language lesson lives in the chat
    private fun lessonChat(name: String, code: String, kind: String, right: Boolean? = null, mode: String = "dark", fix: app.velthar.data.Fix? = null) = screen(name, { vm -> ChatScreen(vm, vm.profile.chats.first().characterId, {}) {} }, mode) { vm ->
        val c = vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0]); val l = app.velthar.game.Course.language(code)!!; val b = vm.courseBook(code)!!; val t = app.velthar.data.localDay()
        val step = listOf("meet", "pick", "build", "say", "write").indexOf(kind) - 1
        val p = vm.profile.copy(memory = if (step < 0) emptyMap() else mapOf(app.velthar.game.Course.key(code, b.units[2].items[0]) to app.velthar.data.Memo(step, t)))
        val d = app.velthar.game.Course.nextDrill(p, l, b, emptyList(), t, kotlin.random.Random(1))!!.copy(right = right)
        assertEquals(kind, d.kind)
        vm.updateProfile { it.copy(lesson = app.velthar.data.Lesson(c.id, l.name), memory = p.memory, characters = it.characters.map { x -> if (x.id == c.id) x.copy(affection = 40) else x }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
            app.velthar.data.ChatMessage("user", if (kind == "meet") "Bring mir ${l.name} bei!" else "Was machen wir heute Abend?"),
            app.velthar.data.ChatMessage("assistant", "*Sie schiebt dir einen Stuhl hin und deutet auf die Küche, aus der es nach Tomaten duftet.* Setz dich. Es dauert noch einen Moment.", speaker = c.name, fix = fix, drill = d))))) }
    }
    @Test fun lessonMeet() = lessonChat("60_lesson_meet", "it", "meet")
    @Test fun lessonPick() = lessonChat("61_lesson_pick", "ru", "pick")
    @Test fun lessonBuild() = lessonChat("62_lesson_build", "fr", "build")
    @Test fun lessonSay() = lessonChat("63_lesson_say", "ja", "say")
    @Test fun lessonUse() = lessonChat("64_lesson_use", "it", "write", mode = "light", fix = app.velthar.data.Fix("Sono vent'anni", "Ho vent'anni", "Das Alter hat man im Italienischen, man ist es nicht."))
    @Test fun lessonDone() = lessonChat("65_lesson_done", "es", "build", right = true)
    @Test fun lessonAnswerInTheChatSettlesTheCardOnce() {
        val vm = vm(); val t = app.velthar.data.localDay(); val b = vm.courseBook("it")!!; val i = b.units[2].items[0]; val k = app.velthar.game.Course.key("it", i)
        val m = app.velthar.data.ChatMessage("assistant", "»Hm?«", drill = app.velthar.data.Drill("it", k, "write"))
        vm.updateProfile { it.copy(memory = mapOf(k to app.velthar.data.Memo(3, t)), chats = listOf(app.velthar.data.PrivateChat("x", listOf(m)))) }
        val coins = vm.profile.coins
        vm.answerDrill(m, true); vm.answerDrill(m, false)
        assertEquals(true, vm.profile.chats[0].messages[0].drill!!.right); assertEquals(4, vm.profile.memory[k]!!.step); assertTrue(vm.profile.coins > coins)
    }
    @Test fun wardrobe() = screen("56_wardrobe", { vm -> WardrobeSheet(vm, vm.lifeMates.first().id) }) { vm ->
        val id = settle(vm, "velthar")[0]
        vm.addOutfit(id, "dunkelgrüner Samtmantel, hohe Stiefel, silberne Brosche")
        vm.addOutfit(id, "leichtes Sommerkleid, bauchfrei, Sandalen")
        vm.wearOutfit(id, vm.character(id)!!.wardrobe.first().id)
    }

    @Test fun storyChoices() = screen("21_story_choices", { vm ->
        val s = vm.profile.stories.first()
        PlayScreen(vm, s.id) {}
    }) { vm ->
        vm.createStory(app.velthar.data.Story(id = "s1", title = "Pims großer Tausch", companionIds = emptyList(),
            messages = listOf(app.velthar.data.ChatMessage("assistant", "Die Feenprozession bleibt am Waldrand stehen. Eine von ihnen zeigt mit einem Dornenzweig auf Pims Tasche. *Es summt darin.*",
                bond = mapOf("Pim" to 2), sources = listOf("Flüsterwald", "Feen"), xpGained = mapOf("Diplomatie" to 1),
                xpStale = listOf("Klingenkampf"), rep = mapOf("Feenhof" to -10))),
            options = listOf("Ich öffne Pims Tasche und zeige den Feen, was summt.", "Ich ziehe mich vorsichtig hinter die Wurzeln zurück.", "Ich biete den Feen einen Tausch an – meinen Messingknopf."),
            state = app.velthar.data.GameState(conflict = "Was hat Pim getauscht – und wem gehört es?", act = 1, beat = "Die Feen holen auf")))
    }

    // The painted scene over a story: place, hour and weather come from the story itself.
    @Test fun diceWithFriends() = screen("21g_friends_dice", { _ -> val r = app.velthar.ai.Multiplayer.Room("r1", "adventure", "Die Zugbrücke", "Eine Burg, die niemanden hineinlässt.", listOf(app.velthar.ai.Multiplayer.Member("tay", "Tay"), app.velthar.ai.Multiplayer.Member("david", "David"), app.velthar.ai.Multiplayer.Member("juna", "Liadan")))
        fun m(n: Int, who: String, role: String, t: String, roll: app.velthar.data.Roll? = null) = app.velthar.ai.Multiplayer.Msg(seq = n, from = who, role = role, text = roll?.let { app.velthar.game.Checks.line(t, it) } ?: t)
        val msgs = listOf(m(1, "", "narrator", "Die Zugbrücke ächzt. Regen läuft über die Ketten, unter euch glitzert der Graben, und irgendetwas darin blinzelt.\n\n„Losung!“, ruft jemand von oben. Es klingt, als hätte er sie selbst vergessen."),
            m(2, "david", "player", "Ich springe, bevor sie ganz oben ist!", app.velthar.data.Roll("Geschick", 20, 1, 12)), m(3, "tay", "player", "Ich halte die Kette fest.", app.velthar.data.Roll("Kraft", 10, 0, 12)))
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) { PartyScene(r, msgs, "tay", null, androidx.compose.ui.Modifier.height(170.dp))
            msgs.take(2).forEach { RoomLine(it, it.from == "tay", it.from.replaceFirstChar(Char::uppercase), true) }
            MoveIdeas(listOf("Ich halte die Kette fest und stemme mich dagegen.", "Ich taste am Torpfosten nach einem Riegel.", "Ich rufe hinauf: „Die Losung ist Butterbrot!“"), false, {}) {} } }) { }
    @Test fun aChapterWithFriends() = screen("21g_friends_chapter", { _ -> fun m(n: Int, who: String, t: String) = app.velthar.ai.Multiplayer.Msg(seq = n, from = who, role = if (who.isEmpty()) "narrator" else "player", text = t)
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
            listOf(m(1, "david", "Ich nehme die Laterne und gehe voran."), m(2, "", "Kapitel 2 · Was im Graben blinzelt\n\nDas Tor fällt hinter euch zu. Davids Laterne wirft einen Kreis auf nasse Steine, und am Rand des Kreises steht jemand, der dort eben noch nicht stand.\n\n„Ihr seid spät“, sagt die Gestalt. „Ich warte seit dreißig Jahren.“"), m(3, "tay", "Ich frage, worauf.")).forEach { RoomLine(it, it.from == "tay", it.from.replaceFirstChar(Char::uppercase), true) } } }) { }
    @Test fun friendsRecap() = screen("21l_friends_recap", { _ -> val r = app.velthar.ai.Multiplayer.Room("r1", "adventure", "Die Zugbrücke", "Eine Burg, die niemanden hineinlässt.", listOf(app.velthar.ai.Multiplayer.Member("tay", "Tay"), app.velthar.ai.Multiplayer.Member("david", "David")))
        fun m(n: Int, who: String, t: String, roll: app.velthar.data.Roll? = null) = app.velthar.ai.Multiplayer.Msg(seq = n, from = who, role = if (who.isEmpty()) "narrator" else "player", text = roll?.let { app.velthar.game.Checks.line(t, it) } ?: t, name = who.replaceFirstChar(Char::uppercase))
        androidx.compose.foundation.layout.Box { RoomRecap(r, listOf(m(1, "", "Die Zugbrücke ächzt."), m(2, "david", "Ich springe, bevor sie ganz oben ist!", app.velthar.data.Roll("Geschick", 1, 1, 12)), m(3, "", "David hängt am Balken."), m(4, "tay", "Ich warte."), m(5, "", "Regen."), m(6, "tay", "Ich halte die Kette fest.", app.velthar.data.Roll("Kraft", 18, 0, 12)), m(7, "", "Die Kette hält. Oben am Tor erscheint eine Laterne. „Losung!“, ruft jemand.")), {}) {} } }) { }
    @Test fun aCallInTheChat() = screen("12v_call_line", { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) }) { vm -> inTheLibrary(vm); val c = vm.profile.characters.first(); val now = System.currentTimeMillis()
        vm.updateProfile { p -> p.copy(chats = p.chats.filterNot { it.characterId == c.id } + app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("assistant", "Ruf mich an, wenn du da bist.", time = now - 900_000), app.velthar.data.ChatMessage("user", "Siehst du den Regen?", time = now - 500_000), app.velthar.data.ChatMessage("assistant", "*hält die Hand aus dem Fenster* Ich höre ihn sogar.", time = now - 490_000)))) }; vm.noteCall(c.id, now - 510_000, 125); vm.noteCall(c.id, now + 5_000, 9)
        org.junit.Assert.assertEquals(listOf(125), vm.chatFor(c.id).calls.map { it.secs }) }
    @Test fun friendsInside() { val M = app.velthar.ai.Multiplayer; val r = app.velthar.ai.Multiplayer.Room("r1", "adventure", "Die Zugbrücke", "Eine Burg, die niemanden hineinlässt.", listOf(app.velthar.ai.Multiplayer.Member("tay", "Tay"), app.velthar.ai.Multiplayer.Member("david", "David"), app.velthar.ai.Multiplayer.Member("juna", "Liadan")), heroes = mapOf("david" to "David, ein Müller mit großem Mundwerk"))
        fun m(n: Int, who: String, role: String, t: String) = app.velthar.ai.Multiplayer.Msg(seq = n, from = who, role = role, text = t)
        val msgs = listOf(m(1, "", "narrator", "Ihr steht vor dem Burgtor. Regen läuft über die Mauer, und oben blinzelt jemand durch die Zinnen.\n\n„Losung!“, ruft es. Es klingt, als hätte er sie selbst vergessen."),
            m(2, "david", "player", app.velthar.game.Checks.line("„Butterbrot!“, rufe ich hinauf.", app.velthar.data.Roll("Bluff", 14, 1, 12))))
        assertEquals("„Butterbrot!“, rufe ich hinauf.", moveOf(msgs[1])); assertEquals(listOf(null, "⏳").toSet(), partyFigures(r, msgs, "tay", null).map { it.badge }.toSet()); assertEquals(2, M.waitingFor(r, msgs).size)
        val told = m(3, "", "narrator", "Oben raschelt Papier. „Butterbrot, Butterbrot“, murmelt es. „Steht hier nicht!“ „Dann schreib es dazu“, sagt David und verschränkt die Arme.")
        try { filmAt = 4; street("99f_film_party", 0.6f) { vm -> PartyFilm(vm, r, msgs + told, told, "tay") {} } } finally { filmAt = null }
    }
    @Test fun friendsInsideStill() { val r = app.velthar.ai.Multiplayer.Room("r1", "adventure", "Die Zugbrücke", "Eine Burg, die niemanden hineinlässt.", listOf(app.velthar.ai.Multiplayer.Member("tay", "Tay"), app.velthar.ai.Multiplayer.Member("david", "David"), app.velthar.ai.Multiplayer.Member("juna", "Liadan")), heroes = mapOf("david" to "David, ein Müller mit großem Mundwerk"))
        fun m(n: Int, who: String, role: String, t: String) = app.velthar.ai.Multiplayer.Msg(seq = n, from = who, role = role, text = t)
        val msgs = listOf(m(1, "", "narrator", "Ihr steht vor dem Burgtor. Regen läuft über die Mauer, und oben blinzelt jemand durch die Zinnen.\n\n„Losung!“, ruft es. Es klingt, als hätte er sie selbst vergessen."), m(2, "david", "player", app.velthar.game.Checks.line("„Butterbrot!“, rufe ich hinauf.", app.velthar.data.Roll("Bluff", 14, 1, 12))))
        street("98f_party_inside", 1f) { vm -> PartyInside(vm, r, msgs, "tay", false, listOf("Ich taste am Torpfosten nach einem Riegel.", "Ich halte David den Mund zu."), false, {}, {}, {}) {} } }
    @Test fun aFigureHasTheSkinOfItsPicture() { fun face(c: Long) = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).also { it.eraseColor(c.toInt()) }
        assertEquals(app.velthar.ui.street.Tones.SKINS[0], app.velthar.ui.street.Tones.read(face(0xFFE8BFA0))); assertEquals(app.velthar.ui.street.Tones.SKINS[4], app.velthar.ui.street.Tones.read(face(0xFF5E3B28))); assertEquals(null, app.velthar.ui.street.Tones.read(face(0xFF2A6FB0)))
        for ((id, tone) in listOf("ysolde" to app.velthar.ui.street.Tones.SKINS[0], "pim" to androidx.compose.ui.graphics.Color(0xFF7E9E44))) assertEquals(tone, app.velthar.ui.street.Tones.of(app.velthar.data.Character(id = "x", name = "X", fromTemplate = id))) }
    private fun lineup(name: String, ids: List<String>, does: List<String> = emptyList()) = street(name, 0.1f, { vm -> ids.forEach { vm.adoptTemplate(app.velthar.data.Templates.companion(it)!!) } }) { vm -> app.velthar.ui.street.RoomStreet(Room.PLAZA, 7, "velthar", ids.map { id -> val c = vm.profile.characters.first { it.fromTemplate == id }; Figure(c.id, shortName(c), NEAR, Figure.Kind.COMPANION, character = c, does = does.getOrNull(ids.indexOf(id)), says = does.getOrNull(ids.indexOf(id))) }, emptyMap(), Modifier.fillMaxSize(), onExit = {}, onThing = {}, onFigure = {}, hour = 0.1f, sky = app.velthar.ui.street.Climate.CLEAR) }
    @Test fun gesturesOne() = lineup("99f_gestures", listOf("ysolde", "brann", "mirelle", "kaelen"), listOf("schüttelt traurig den Kopf", "verschränkt wütend die Arme", "lacht laut", "verbeugt sich"))
    @Test fun gesturesTwo() = lineup("99g_gestures", listOf("aurel", "dagny", "sorrel", "juna"), listOf("kratzt sich am Kinn", "zeigt auf den Brunnen", "zuckt mit den Schultern", "winkt und lächelt"))
    @Test fun gesturesThree() = lineup("99h_gestures", listOf("juna", "mirelle"), listOf("zuckt zusammen", "nickt und grinst"))
    /** Two who hold each other, seen from close by. */
    private fun together(name: String, line: String, mine: String = "", ids: String = "mirelle", film: Int = 2) = try { filmAt = film; var id = ""; street(name, 0.35f, setup = { vm -> vm.adoptTemplate(app.velthar.data.Templates.companion(ids)!!); val c = vm.profile.characters.first { it.fromTemplate == ids }; id = c.id
        vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == id) it.copy(scene = "am alten Hafen", sceneAt = System.currentTimeMillis()) else it }, chats = listOf(app.velthar.data.PrivateChat(id, listOf(app.velthar.data.ChatMessage("user", mine.ifEmpty { "Da bist du ja." }), app.velthar.data.ChatMessage("assistant", line, place = app.velthar.data.Where("am alten Hafen", "Abend")))))) } }) { vm ->
        val c = vm.character(id)!!; val m = vm.chatFor(id).messages.last(); TalkFilm(vm, c, m, talkPlace(c, m)!!) {} } } finally { filmAt = null }
    @Test fun closeHug() = together("98h_hug", "*umarmt dich ganz fest* Ich hab dich vermisst.")
    @Test fun closeHugWithWords() = together("98h_hug2", "*umarmt dich ganz fest* Ich hab dich vermisst.", film = 3)
    @Test fun closeCuddle() = together("98h_cuddle", "*lehnt den Kopf an deine Schulter* Bleib noch ein bisschen.")
    @Test fun closeHands() = together("98h_hands", "*nimmt deine Hände und lächelt* Komm mit.", ids = "brann")
    private fun near(vm: AppViewModel, line: String) { vm.adoptTemplate(app.velthar.data.Templates.companion("mirelle")!!); val c = vm.profile.characters.first { it.fromTemplate == "mirelle" }
        vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(scene = "am alten Hafen", sceneAt = System.currentTimeMillis()) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "Komm mal her."), app.velthar.data.ChatMessage("assistant", line, place = app.velthar.data.Where("am alten Hafen", "Abend"))), ideas = listOf("Ich halte dich noch ein bisschen.")))) } }
    @Test fun closeTheEnd() = together("98h_end", "*umarmt dich ganz fest* Ich hab dich vermisst.", film = 4)
    @Test fun closeInside() = street("98h_inside", 0.3f, { near(it, "*umarmt dich ganz fest* Ich hab dich vermisst.") }) { vm -> val c = vm.profile.characters.first { it.fromTemplate == "mirelle" }; MeetInside(vm, c, Room.WATERSIDE to "velthar", listOf("Ich halte dich noch ein bisschen.")) {} }
    @Test fun closeAtTheFire() = run { wait = 5_500L; street("98h_fire", 1f, { vm -> listOf("mirelle", "brann", "juna").forEach { vm.adoptTemplate(app.velthar.data.Templates.companion(it)!!) } }) { vm -> val all = listOf("mirelle", "brann", "juna").map { t -> vm.profile.characters.first { it.fromTemplate == t } }
        FireInside(vm, app.velthar.data.GroupChat("g", "Am Feuer", all.map { it.id }, listOf(app.velthar.data.ChatMessage("user", "Vertragt euch wieder."), app.velthar.data.ChatMessage("assistant", "*umarmt Brandt* Tut mir leid, du Dickkopf.", speaker = all[0].name))), all) {} } }
    @Test fun closeOnAPhoto() = photo { app.velthar.ui.street.poseAtOnce = app.velthar.ui.street.Act.CUDDLE; try { street("98h_photo", 0.3f, { near(it, "Lächeln!") }) { vm -> val c = vm.profile.characters.first { it.fromTemplate == "mirelle" }; MeetInside(vm, c, Room.WATERSIDE to "velthar", emptyList()) {} } } finally { app.velthar.ui.street.poseAtOnce = app.velthar.ui.street.Act.WAVE } }
    @Test fun lineupOne() = lineup("99a_lineup", listOf("ysolde", "brann", "mirelle", "kaelen"))
    @Test fun lineupTwo() = lineup("99b_lineup", listOf("pim", "dagny", "sorrel", "aurel"))
    @Test fun lineupThree() = lineup("99c_lineup", listOf("vex", "harrik", "juna"))
    @Test fun aLongAdventureKeepsItsBeginning() { val M = app.velthar.ai.Multiplayer; fun m(n: Int) = app.velthar.ai.Multiplayer.Msg(seq = n, from = "a", role = if (n % 2 == 1) "narrator" else "player", text = "Seite $n beginnt. Und geht weiter.")
        assertEquals("", M.earlier((1..30).map(::m))); val long = M.earlier((1..400).map(::m)); assertTrue(long.length < 1900); assertTrue(long.startsWith("Seite 1 beginnt. Und geht weiter.")); assertTrue("up to the part still read in full", "Seite 369 beginnt." in long); assertTrue("Zug" !in long)
        assertEquals(listOf("Ich springe hinüber.", "Ich rufe die Wache.", "Ich warte noch ab."), M.ideas("Hier sind drei:\n1. Ich springe hinüber.\n- „Ich rufe die Wache.“\n\n• Ich warte noch ab.\nIch gehe wieder heim.")) }
    @Test fun theStoryNamesItsPlace() { fun n(t: String) = app.velthar.ai.Multiplayer.Msg(seq = 1, from = "", role = "narrator", text = t)
        assertEquals(Room.TAVERN, placeOf("Ein Wald.", listOf(n("Im Wald ist es Nacht."), n("Ihr betretet die Taverne.")))!!.first)
        assertEquals("the hour is the last one told", 1f, placeOf("", listOf(n("Im Wald ist es Nacht."), n("Niemand sagt etwas.")))!!.second); assertEquals(Room.WOODS, placeOf("Ein Wald.", emptyList())!!.first); assertNull(placeOf("Irgendwo.", listOf(n("Still.")))) }
    @Test fun diceDialog() = screen("21h_dice_dialog", { vm -> RollDialog(vm.profile.skills, {}) {} }) { vm -> diced(vm) }
    @Test fun storyDice() = screen("21b_story_dice", { vm -> PlayScreen(vm, "s2") {} }) { vm -> diced(vm) }
    @Test fun storyHelp() = screen("21b_story_help", { vm -> PlayScreen(vm, "s2") {} }) { vm -> diced(vm); settle(vm, "velthar"); val old = vm.story("s2")!!; vm.deleteStory("s2"); vm.createStory(old.copy(companionIds = vm.wolfFolk().map { it.id }.take(4))) }
    private val papers = listOf(app.velthar.data.Written("Brief", "An den Lotsen", "Komm nicht zum Turm. Nicht vor Mitternacht, und nicht mit ihr. Sie hat die Karte zweimal verkauft.", "Odile"), app.velthar.data.Written("Steckbrief", "Gesucht", "Mirlande Salzfeder, Schmugglerin. Lächelt, wenn sie lügt. Lächelt immer.\n200 Gold, lebend. Für den Papagei nichts.", "Der Hafenmeister"), app.velthar.data.Written("Notiz", "Einkauf", "3 Fässer Rum\n1 Seil, lang\nkeine Fragen", ""),
        app.velthar.data.Written("Inschrift", "Türsturz", "Wer hier läutet, dem wird geantwortet", ""), app.velthar.data.Written("Vertrag", "Bürgschaft", "Der Unterzeichnete haftet mit Haut, Haar und dem ersten Namen, an den er sich erinnert.", "Sever"), app.velthar.data.Written("Buchseite", "Tag 14", "Das Klopfen kommt jetzt von innen. Ich habe den Koch gefragt. Wir haben keinen Koch.", ""), app.velthar.data.Written("Aushang", "Bekanntmachung", "Das Füttern der Brückengänse ist bei Strafe verboten. Die Strafe sind die Gänse.", "Der Rat"), app.velthar.data.Written("Bildschirm", "LOG 0417", "Schleuse 3 offen seit 02:11. Niemand hat Schleuse 3 geöffnet.", "BORD-KI"))
    private fun sheets(from: Int) = screen("21w_papers_$from", { _ -> androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) { papers.subList(from, from + 4).forEach { PaperCard(it) } } }) {}
    @Test fun papersOne() = sheets(0)
    @Test fun papersTwo() = sheets(4)
    @Test fun aLetterOnThePage() = screen("21x_letter", { vm -> PlayScreen(vm, "s2") {} }) { vm -> diced(vm); val old = vm.story("s2")!!; vm.deleteStory("s2"); vm.createStory(old.copy(messages = old.messages.dropLast(1) + old.messages.last().copy(paper = papers[0]))) }
    @Test fun aLetterInTheChat() = screen("21z_letter_chat", { vm -> ChatScreen(vm, vm.profile.characters.firstOrNull()?.id.orEmpty(), {}, {}) }) { vm -> val c = app.velthar.data.Templates.companion("ysolde")!!.toCharacter().copy(affection = 45); vm.updateProfile { p -> p.copy(characters = listOf(c), chats = listOf(app.velthar.data.PrivateChat(c.id, messages = listOf(app.velthar.data.ChatMessage("user", "Ich muss drei Tage weg. Schreib mir einen Brief für unterwegs."), app.velthar.data.ChatMessage("assistant", "*schiebt dir ein gefaltetes Blatt über den Tisch und sieht dabei aus dem Fenster* Erst hinter der Brücke öffnen.", affection = 2, paper = app.velthar.data.Written("Brief", "Für hinter der Brücke", "Du hast den Schal vergessen. Ich habe ihn nicht versteckt. Ich habe ihn nur gut aufgehoben.\n\nKomm wieder. Der Schal friert.", c.name.substringBefore(' '))))))) } }
    @Test fun aNoteInTheMiddle() = screen("21za_note_middle", { vm -> PlayScreen(vm, "s2") {} }) { vm -> diced(vm); val old = vm.story("s2")!!; vm.deleteStory("s2"); vm.createStory(old.copy(messages = listOf(app.velthar.data.ChatMessage("assistant", "Pim zieht den Dolch aus dem Holz. Er liest vor, viel zu laut:\n\nHinter euch hört das Klopfen auf.", paper = papers[2].copy(at = 1))))) }
    @Test fun lettersKept() = screen("21zb_letters_kept", { vm -> androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(16.dp)) { RelationshipCard(app.velthar.data.Templates.companion("ysolde")!!.toCharacter().copy(affection = 45, milestones = listOf("Erster Brief")), 1, letters = listOf(papers[2], papers[0], papers[5], papers[0].copy(title = "Für unterwegs"))) } }) {}
    @Test fun writingALetter() = screen("21zc_letter_desk", { _ -> LetterDesk("Erishti", "Tay", "Der Schal ist wieder da. Er riecht nach Kreide und nach dir, und ich habe ihn nicht gewaschen.\n\nWenn du fragst, ob ich ihn brauche: nein. Aber ich trage ihn.", {}) {} }) {}
    @Test fun myLetterInTheChat() = screen("21zd_my_letter", { vm -> ChatScreen(vm, vm.profile.characters.firstOrNull()?.id.orEmpty(), {}, {}) }) { vm -> val c = app.velthar.data.Templates.companion("ysolde")!!.toCharacter().copy(affection = 45); vm.updateProfile { p -> p.copy(characters = listOf(c), chats = listOf(app.velthar.data.PrivateChat(c.id, messages = listOf(app.velthar.data.ChatMessage("user", "*Ich gebe dir einen Brief.*", paper = app.velthar.data.Written("Brief", "An Erishti", "Der Schal ist wieder da. Er riecht nach Kreide und nach dir.", "Tay")), app.velthar.data.ChatMessage("assistant", "*liest, faltet das Blatt, liest noch einmal* Nach Kreide. Aha. *steckt den Brief ein, als wäre es eine Rechnung*", affection = 3))))) } }
    @Test fun mapOfRooms() = screen("21ze_rooms_map", { vm -> androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(16.dp)) { JourneyMap(vm.story("s2")!!) } }) { vm -> diced(vm); val old = vm.story("s2")!!; vm.deleteStory("s2"); vm.createStory(old.copy(messages = listOf("im lecken Boot zwischen den Türmen", "am dritten Turm", "Glockenstube im dritten Turm", "Torhalle unter dem dritten Turm", "Schatzkammer unter dem dritten Turm", "Steg am alten Schleusenhaus").map { app.velthar.data.ChatMessage("assistant", "…", place = app.velthar.data.Where("Versunkene Krone, $it", "Nacht")) })) }
    @Test fun aLetterOnTheTable() = screen("21zf_table", { _ -> PaperTable(papers[0].copy(title = "Für unterwegs", by = "Erishti", text = "Drei Tage ohne dich, und Komma hat angefangen, deinen Namen falsch auszusprechen. Ich korrigiere ihn nicht.\n\nKomm wieder."), {}, onPage = {}) {} }) {}
    @Test fun aLetterAsAPicture() { var got: android.graphics.Bitmap? = null; compose.setContent { VelTheme(app.velthar.data.AppSettings(dynamicColor = false, themeMode = "dark")) { PaperTable(papers[1], { got = it }, null) {} } }; compose.onRoot().captureRoboImage("build/outputs/roborazzi/21zg_wanted_table.png"); compose.onNodeWithText("Als Bild teilen").performClick(); compose.waitUntil(5000) { got != null }; val b = got!!; org.junit.Assert.assertTrue("${b.width}x${b.height}", b.height in b.width / 3..b.width * 2)
        java.io.File("build/outputs/roborazzi/21zg_shared.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
    @Test fun yourWords() { screen("21zi_your_words", { _ -> val day = 1_790_000_000_000L; androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(16.dp)) { RelationshipCard(app.velthar.data.Templates.companion("ysolde")!!.toCharacter().copy(affection = 48, milestones = listOf("Erster Insiderwitz")), 1,
        words = listOf(app.velthar.game.OurWords.Word("Löffel", 14, true, "Ich hab nur einen Löffel dabei, wird schon reichen.", day), app.velthar.game.OurWords.Word("Gänse", 9, false, "Sechs Gänse, und keine davon hat mich gegrüßt.", day), app.velthar.game.OurWords.Word("Pflaumenschnaps", 6, false, "Nie wieder Pflaumenschnaps.", day), app.velthar.game.OurWords.Word("Regen", 5, true, "Bei dem Regen?", day))) } })
        compose.onNodeWithText("Löffel", substring = true).performClick(); compose.mainClock.advanceTimeBy(1_000); compose.onNodeWithText("wird schon reichen", substring = true).assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/21zi_your_words.png") }
    @Test fun whatIsAhead() = screen("21zh_ahead", { _ -> val t = app.velthar.data.localDay(); androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(16.dp)) { RelationshipCard(app.velthar.data.Templates.companion("ysolde")!!.toCharacter().copy(affection = 48, playerFacts = listOf("Tays Schwester heißt Lena und mag Pflanzen."),
        plans = listOf(app.velthar.data.Plan(t + 1, "Morgen hab ich das Gespräch mit meiner Chefin."), app.velthar.data.Plan(t + 5, "Ich fahr am Samstag zu meiner Schwester Lena. Die hat Geburtstag."))), 1, forget = {}, drop = {}) } }) {}
    @Test fun aFaceFromBefore() = lit(0f) { screen("21zh_known_again", { _ -> androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) {
        StoryTurn(app.velthar.data.ChatMessage("assistant", "Vor der Hütte am Pass steht eine Laterne im Schnee, und daneben jemand, der den Schlüsselbund noch immer am Gürtel trägt. Nur die Schlüssel fehlen.\n\n„Du hast mich beim Namen meiner Mutter genannt“, sagt Hedda. „Das hat in Rabenfurt seit Jahren keiner getan.“ Sie tritt zur Seite. „Geht nicht durch die Schlucht. Sie warten dort.“", known = app.velthar.data.Acquaintance("s2", "Hedda", "Die Brücke von Rabenfurt")), onKnown = {}) {} } }) {}
    }
    @Test fun itCatchesUp() = screen("21zi_echo", { _ -> androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(20.dp)) {
        StoryTurn(app.velthar.data.ChatMessage("user", "Ich klopfe an die Tür der Herberge.")) {}
        StoryTurn(app.velthar.data.ChatMessage("assistant", "Die Wirtin mustert dich, dann schiebt sie den Riegel zurück. Am Tisch hinter ihr sitzt ein schmaler Mann mit verbundener Hand und hebt den Becher.\n\n„Den kenne ich“, sagt er. „Der zahlt heute nichts.“ Er rückt einen Stuhl vor. „Und ihr solltet wissen, wer seit gestern nach euch fragt.“", echo = app.velthar.data.Echo(4, "Ich lasse den Dieb laufen und werfe ihm mein Halstuch hinterher.", "der Dieb zahlt zurück")), onEcho = {}) {} } }) {}
    @Test fun papersInTheJournal() = screen("21y_papers_journal", { _ -> androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) { papers.forEach { PaperCard(it, small = true) } } }) {}
    private fun ruled(vm: AppViewModel) { diced(vm); vm.updateSettings { app.velthar.game.PlayMode.YES.set(it) }; vm.setSheet("s2") { it.copy(sparks = 2, strain = 4, doom = 5, marks = listOf("HURT", "SHAMED"), vow = "Ich finde Hedda, bevor es die Wache tut", way = 6, push = true, news = listOf("😳 Neu: Blamiert", "✨ Ein Funke zum Trost")) } }
    @Test fun penPaperPage() = screen("21p_pen_paper", { vm -> PlayScreen(vm, "s2") {} }) { vm -> ruled(vm) }
    @Test fun penPaperSheet() = screen("21q_pen_sheet", { vm -> androidx.compose.material3.Surface { SheetPage(vm.story("s2")!!, true, { f -> vm.setSheet("s2", f) }) {} } }) { vm -> ruled(vm); vm.setSheet("s2") { app.velthar.game.PenPaper.draw(it, "s2", 9) } }
    @Test fun penPaperParty() = screen("21u_pen_party", { vm -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { val p = app.velthar.game.Party; val ck = app.velthar.game.Checks; fun m(n: Int, who: String, t: String) = app.velthar.ai.Multiplayer.Msg(n, who.ifEmpty { "x" }, if (who.isEmpty()) "narrator" else "player", t, name = who)
        val msgs = listOf(m(1, "", "Der Steg endet im Nebel. Unter euch atmet etwas, sehr langsam, und jeder Atemzug riecht nach nassem Brot."), m(2, "David", p.mark(ck.line("Ich springe hinüber, bevor es ausatmet!", app.velthar.data.Roll("Geschick", 4, 6, 16)), app.velthar.game.Party.Put(push = true))), m(3, "Tay", p.mark(ck.line("Ich rede ganz ruhig mit dem Nebel.", app.velthar.data.Roll("Diplomatie", 1, 2, 12)), app.velthar.game.Party.Put(spark = true)))); val table = p.table("r", msgs)
        androidx.compose.foundation.layout.Column(Modifier.padding(top = 40.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) { msgs.forEach { RoomLine(it, it.from == "Tay", it.name, true) }; SheetBar(table.of("Tay"), true, {}, {}) } } })
    @Test fun penPaperVow() = screen("21r_pen_vow", { vm -> androidx.compose.material3.Surface { SheetPage(vm.story("s2")!!, true, {}) {} } }, "light") { vm -> ruled(vm); vm.setSheet("s2") { app.velthar.data.Sheet() } }
    @Test fun penPaperAsk() = screen("21s_pen_ask", { vm -> PlayModeDialog(vm) {} })
    @Test fun newWorldsSheet() = screen("21t_bell_sheet", { vm -> StoryTemplateSheet(vm, app.velthar.data.Templates.STORIES.first { it.id == "warmeglocke" }, {}) { _, _, _ -> } })
    @Test fun storyDiceLight() = screen("21c_story_dice_light", { vm -> PlayScreen(vm, "s2") {} }, "light") { vm -> diced(vm) }
    private fun diced(vm: AppViewModel) { vm.updateSettings { it.copy(sceneBanner = false) }; vm.updateProfile { it.copy(skills = listOf(app.velthar.data.SkillProgress("Diplomatie", "velthar", 9, 4), app.velthar.data.SkillProgress("Klingenkampf", "velthar", 2))) }
        fun you(t: String, s: String, d: Int, b: Int, n: Int) = app.velthar.data.ChatMessage("user", t, time = 0, roll = app.velthar.data.Roll(s, d, b, n))
        fun told(t: String) = app.velthar.data.ChatMessage("assistant", t, time = 0)
        vm.createStory(app.velthar.data.Story(id = "s2", title = "Die Brücke von Rabenfurt", messages = listOf(told("Die Brückenwache verschränkt die Arme. „Zoll ist Zoll.“"), you("Ich nenne ihn beim Namen seiner Mutter und lächle.", "Diplomatie", 11, 3, 12), told("Der Mann blinzelt. „Woher kennst du Hedda?“ Die Hellebarde sinkt eine Handbreit."),
            you("Ich schlüpfe unter der Schranke durch.", "Heimlichkeit", 1, 0, 12), told("Dein Mantel bleibt am Haken hängen, die Schranke kippt, und sechs Gänse schreien Alarm. Hinter dir klirrt Stahl.")),
            options = listOf("[Klingenkampf schwer] Ich ziehe blank und halte die Brückenmitte.", "[Diplomatie leicht] Ich schiebe alles auf die Gänse.", "Ich hebe die Hände und frage, was sie wollen."))) }
    @Test fun aRiskyChoiceIsRolledOnce() { val vm = vm(); vm.createStory(app.velthar.data.Story(id = "r", title = "R", messages = listOf(app.velthar.data.ChatMessage("assistant", "Los.")))); vm.storyAction("r", "Ich springe.", charge = false, check = app.velthar.game.Checks.Check("Kraft", app.velthar.game.Checks.Hard.MEDIUM))
        val r = vm.story("r")!!.messages.last().roll!!; assertEquals("Kraft", r.skill); assertTrue(r.die in 1..20); vm.retryStory("r"); assertEquals(r, vm.story("r")!!.messages.last { it.role == "user" }.roll) }
    private fun closed(vm: AppViewModel, act: Int = 3, end: Boolean = true) { diced(vm); val ids = settle(vm, "velthar"); val old = vm.story("s2")!!; vm.deleteStory("s2")
        val turns = (1..5).flatMap { listOf(app.velthar.data.ChatMessage("user", "Ich gehe weiter.", time = 0), app.velthar.data.ChatMessage("assistant", "Es geht weiter, Schritt um Schritt.", time = 0)) }
        vm.createStory(old.copy(companionIds = ids.take(2), messages = turns + old.messages, state = old.state.copy(act = act, beat = "Die letzte Glocke", conflict = "Wem gehört die Brücke?"),
            ending = if (!end) null else app.velthar.data.Ending("Die Gänse schweigen", "Als der Nebel sich hob, stand die Schranke offen, und niemand wollte sie je wieder schließen. Hedda kam selbst über die Brücke, mit einem Korb Eier unterm Arm, und ihr Sohn nahm vor aller Augen die Messingmaske ab.\n\nDie sechs Gänse blieben. Sie haben jetzt Namen, einen Stall und mehr Autorität, als der Wache je zustand. Wer Zoll verlangt, muss erst an ihnen vorbei.\n\nDein Mantel hängt noch immer am Haken. Manche Dinge lässt man zurück, damit man wiederkommen muss.", "Schrecken der Schranken", "Eines Morgens fehlt die siebte Gans, von der niemand wusste, dass es sie gab."), ended = end)) }
    @Test fun aNewActOpens() = screen("21g_new_act", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, end = false); val s = vm.story("s2")!!; vm.deleteStory("s2"); vm.createStory(s.copy(messages = s.messages.dropLast(1) + s.messages.last().copy(opens = app.velthar.data.ActOpening(3, "Die letzte Glocke")))) }
    private fun worldTale(vm: AppViewModel, world: String, title: String, msgs: List<app.velthar.data.ChatMessage>, st: app.velthar.data.GameState) { closed(vm, end = false); val s = vm.story("s2")!!; vm.deleteStory("s2")
        vm.createStory(s.copy(worldId = world, title = title, marks = emptyList(), messages = msgs, state = st, options = listOf("Auf die Apfelfrau warten", "Zum Uhrturm laufen", "Den Bräutigam warnen"))) }
    @Test fun sundayAgain() = screen("21n_sunday_again", { vm -> PlayScreen(vm, "s2") {} }) { vm -> worldTale(vm, "schleife", "Der ewige Sonntag", listOf(app.velthar.data.ChatMessage("user", "Ich halte die Zeiger fest.", time = 0),
        app.velthar.data.ChatMessage("assistant", "Glocken. Ein Hund bellt, einmal, zweimal, dreimal. Du liegst in deinem Bett, die Hände noch kalt vom Eisen des Zeigers, und unten ruft die Wirtin denselben Satz wie gestern: „Frühstück, solange es warm ist!“\n\nIn zwei Stunden wird auf dem Markt ein Korb Äpfel fallen.", time = 0, opens = app.velthar.data.ActOpening(0, sunday = 3))),
        app.velthar.data.GameState(location = "Gasthof, Kammer", time = "Sonntag, 07:00", weather = "klar", beat = "Schleife 3", conflict = "Wer hat das Versprechen gebrochen?")) }
    @Test fun aSongOnThePage() = screen("21o_song_page", { vm -> PlayScreen(vm, "s2") {} }) { vm -> worldTale(vm, "liedmark", "Bloß nichts fühlen", listOf(
        app.velthar.data.ChatMessage("assistant", "Der Zöllner stempelt, blickt auf und schluckt. Dann reißt es ihm die Mütze vom Kopf und die Stimme aus der Brust:\n\n♪ Ich stemple, ich stemple seit siebzehn Jahr,\n♪ und niemand, der jemals mein Gast hier war!\n♪ O bleib eine Stunde, ich koche dir Tee,\n♪ es tut mir im Zollhaus das Herz so weh!\n\nHinter dir summt die ganze Schlange die zweite Stimme.", time = 0)),
        app.velthar.data.GameState(location = "Zollhaus am Tor", time = "Tag 1, 10:20", weather = "sonnig", conflict = "Du darfst nichts fühlen.")) }
    @Test fun storyEnd() = screen("21d_story_end", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm) }
    private fun suspicious(vm: AppViewModel, end: Boolean) { closed(vm, end = end); val s = vm.story("s2")!!; vm.deleteStory("s2"); val a = "Hedda trägt die Messingmaske selbst."; val b = "Die siebte Gans hat es nie gegeben."
        vm.createStory(s.copy(hunches = listOf(app.velthar.data.Hunch(a, 4), app.velthar.data.Hunch(b, 6)), ending = s.ending?.copy(verdicts = listOf(app.velthar.data.Verdict(a, 1, "Es war ihr Sohn, aber sie wusste davon."), app.velthar.data.Verdict(b, 2, "Niemand hat je eine siebte gezählt."))))) }
    @Test fun aHunchNoted() = screen("21h_hunch", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(16.dp)) { HunchNotes(vm.story("s2")!!, {}) {} } }) { vm -> suspicious(vm, false) }
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h891dp-night-xhdpi") fun aHunchJudged() = screen("21i_hunch_end", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(16.dp)) { HunchVerdicts(vm.story("s2")!!.ending!!.verdicts) } }) { vm -> suspicious(vm, true) }
    @Test fun storyTurnBack() = screen("21m_turn_back", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, end = false); val s = vm.story("s2")!!; vm.deleteStory("s2"); val at = s.messages.indexOfLast { it.role == "user" }
        vm.createStory(s.copy(state = s.state.copy(act = 1), turn = app.velthar.data.Turn(at = at, action = s.messages[at].text, options = listOf("Links", "Rechts")))) }
    @Test fun storyTwoPages() = screen("21p_two_pages", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, end = false); val s = vm.story("s2")!!; vm.deleteStory("s2"); val at = s.messages.indexOfLast { it.role == "user" }
        val one = s.copy(state = s.state.copy(act = 1), turn = app.velthar.data.Turn(at = at, action = s.messages[at].text, options = listOf("Links", "Rechts"))); val re = app.velthar.game.Retell
        val two = one.copy(messages = one.messages.take(at + 1) + app.velthar.data.ChatMessage("assistant", "„Zurück!“, ruft jemand, und erst dann hörst du es: Holz, das nachgibt. Die Schranke hängt schief in den Angeln, und dahinter ist die Brücke leer.", time = 0)); vm.createStory(re.joined(two, re.all(one)))
        val shown = { vm.story("s2")!!.messages.last().text }; val new = shown(); vm.showTelling("s2", 0); assertEquals(one.messages.last().text, shown()); vm.showTelling("s2", 1); assertEquals(new, shown())
        // Called off: the page that stood there stands there again, both versions are still there, and nothing is paid.
        val free = vm.profile.freeMessagesLeft; vm.retellStory("s2"); vm.cancelAi(); assertEquals(new, shown()); assertEquals(2, vm.story("s2")!!.tellings.size); assertEquals(free, vm.profile.freeMessagesLeft) }
    @Test fun ageCamp() { screen("49e_camp", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, end = false); val s = vm.story("s2")!!; vm.deleteStory("s2")
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id in s.companionIds) it.copy(affection = 75) else it }) }
            vm.createStory(s.copy(marks = emptyList(), state = s.state.copy(time = "Tag 3, 22:15", location = "Lager am Waldrand", weather = "klar"), options = listOf("Die erste Wache übernehmen", "Die Karte im Feuerschein studieren", "Schlafen gehen"), messages = s.messages.take(10) + listOf(app.velthar.data.ChatMessage("user", "Wir schlagen hier unser Lager auf.", time = 0),
                app.velthar.data.ChatMessage("assistant", "Das Feuer ist klein, aber es hält. Jemand hat Suppe gekocht, die nach Rauch und Rosmarin schmeckt, und niemand beschwert sich. Einer nach dem anderen rollt sich in die Decken. Über den Fichten stehen so viele Sterne, dass es fast unhöflich wirkt.", time = 0)))) }
        compose.mainClock.autoAdvance = true; compose.onAllNodes(androidx.compose.ui.test.hasText("Zelt teilen mit", substring = true) and androidx.compose.ui.test.hasClickAction())[0].performClick(); compose.waitForIdle()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("reicht für zwei", substring = true)).fetchSemanticsNodes().isNotEmpty()); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Zu wem setzt du dich", substring = true)).fetchSemanticsNodes().isEmpty()) }
    @Test fun ageCampMorning() { screen("49f_camp_morning", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, end = false); val s = vm.story("s2")!!; vm.deleteStory("s2")
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id in s.companionIds) it.copy(affection = 75) else it }) }; val n = app.velthar.ui.shortName(vm.character(s.companionIds.first())!!)
            vm.createStory(s.copy(marks = emptyList(), state = s.state.copy(time = "Tag 4, 07:05", location = "Lager am Waldrand", weather = "Morgennebel"), options = listOf("Noch einen Augenblick liegen bleiben", "Das Zelt abbauen", "Nach dem Weg sehen"), messages = s.messages.take(10) + listOf(app.velthar.data.ChatMessage("user", app.velthar.game.Camp.share(n), time = 0), app.velthar.data.ChatMessage("assistant", "$n überlegt genau einen Atemzug lang. „Aber ich liege an der warmen Seite.“", time = 0), app.velthar.data.ChatMessage("user", "Ich rücke ein Stück und halte die Decke auf.", time = 0),
                app.velthar.data.ChatMessage("assistant", "Als du aufwachst, ist die Plane hell und der Regen fort. $n hat die ganze Decke und keinerlei Reue. Draußen lacht jemand, ein Kessel klappert, und es riecht nach angebranntem Brei.", time = 0)))) }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Hand in Hand") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("an der Hand", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageCampSecret() { screen("49g_camp_secret", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, end = false); val s = vm.story("s2")!!; vm.deleteStory("s2")
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id in s.companionIds) it.copy(affection = 75) else it }) }; val (n, o) = s.companionIds.map { app.velthar.ui.shortName(vm.character(it)!!) }
            vm.createStory(s.copy(marks = emptyList(), state = s.state.copy(time = "Tag 4, 16:20", location = "Rast an der Furt", weather = "klar"), options = listOf("Nach der Furt fragen", "Die Vorräte zählen", "Weiterziehen"), messages = (listOf(app.velthar.game.Camp.ours(n)) + List(7) { "Ich gehe weiter." } + "Ich fülle die Flaschen am Fluss.").flatMapIndexed { i, u -> listOf(app.velthar.data.ChatMessage("user", u, time = 0),
                app.velthar.data.ChatMessage("assistant", if (i < 8) "Der Weg steigt an, Schritt um Schritt." else "Das Wasser ist so kalt, dass die Finger brennen. $o sitzt auf einem Stein, zieht einen Stiefel aus und kippt Kies heraus. „Eins verstehe ich nicht“, sagt $o. „$n trägt seit heute früh deinen Schal. Und du suchst ihn seit Mittag. Wollt ihr beiden mir etwas erzählen?“", time = 0)) })) }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Abstreiten") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Keine Ahnung, was du meinst", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageSlipAway() { var went: app.velthar.Screen? = null; var vm0: app.velthar.AppViewModel? = null
        screen("49d_slip_away", { vm -> vm0 = vm; GroupChatScreen(vm, "r", {}) { went = it } }) { vm -> val ids = settle(vm, "velthar").take(2); val who = ids.map { vm.character(it)!! }; fun m(i: Int, s: String, t: Long) = app.velthar.data.ChatMessage(if (i < 0) "user" else "assistant", s, speaker = if (i < 0) null else who[i].name, time = t)
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id in ids) it.copy(affection = 75) else it }, groups = listOf(app.velthar.data.GroupChat("r", "Runde am Feuer", ids, listOf(m(0, "*rückt auf der Bank näher und legt dir den Kopf an die Schulter* Kalt heute.", 1), m(-1, "*Ich lege den Arm um sie und gebe ihr einen Kuss aufs Haar.*", 2), m(1, "Ich hol dann mal Holz. Viel Holz.", 3), m(0, "Lass dir Zeit.", 4))))) } }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Zu zweit weggehen") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle()
        val id = (went as app.velthar.Screen.Chat).id; assertEquals(app.velthar.game.Embers.away(), vm0!!.drafts[id]) }
    @Test fun aRoundAgain() = screen("48bh_round", { vm -> GroupChatScreen(vm, vm.profile.groups.first { it.title == "Runde" }.id, {}) {} }) { vm -> val ids = settle(vm, "velthar").take(2); val who = ids.map { vm.character(it)!! }; fun l(i: Int, s: String, t: Long) = app.velthar.data.ChatMessage("assistant", s, speaker = who[i].name, time = t)
        val one = app.velthar.data.GroupRound(listOf(l(0, "*zuckt mit den Schultern* Kommt drauf an, wer kocht.", 2), l(1, "Dann bin ich dagegen.", 3)), mapOf(ids[0] to 1)); val two = app.velthar.data.GroupRound(listOf(l(1, "Ich sage, wir bleiben. Das Feuer ist gerade gut.", 5), l(0, "Du sagst das nur, weil du auf meiner Decke sitzt.", 6)))
        vm.updateProfile { it.copy(groups = listOf(app.velthar.data.GroupChat("r", "Runde", ids, listOf(app.velthar.data.ChatMessage("user", "Weiterziehen oder hierbleiben?", time = 1)) + two.lines, rounds = listOf(one, two), round = 1))) }
        val shown = { vm.group("r")!!.messages.drop(1).map { it.text } }; vm.showRound("r", 0); assertEquals(one.lines.map { it.text }, shown()); vm.showRound("r", 1); assertEquals(two.lines.map { it.text }, shown())
        val before = vm.profile; vm.roundAgain("r"); vm.cancelAi(); assertEquals(two.lines.map { it.text }, shown()); assertTrue(vm.canAgain("r")); assertEquals(before.freeMessagesLeft, vm.profile.freeMessagesLeft); assertEquals(before.characters.map { it.affection }, vm.profile.characters.map { it.affection }) }
    @Test fun aTurnIsTakenBack() { val vm = vm(); closed(vm, end = false); val s = vm.story("s2")!!; val at = s.messages.indexOfLast { it.role == "user" }; vm.updateProfile { p -> p.copy(stories = p.stories.map { if (it.id == "s2") it.copy(turn = app.velthar.data.Turn(at = at, action = s.messages[at].text, options = listOf("Links", "Rechts"))) else it }) }
        vm.takeBack("s2"); assertEquals(listOf("Links", "Rechts"), vm.story("s2")!!.options); assertEquals(at, vm.story("s2")!!.messages.size); vm.takeBack("s2"); assertEquals(at, vm.story("s2")!!.messages.size) }
    @Test fun find() = screen("29d_find", { vm -> FindScreen(vm, {}, {}) }) { vm -> closed(vm); venture(vm, false); vm.lastFind = "karte" ; vm.updateProfile { p -> p.copy(stories = p.stories + app.velthar.data.Story(id = "k", title = "Das Haus am Moor", messages = listOf(app.velthar.data.ChatMessage("assistant", "In der Schublade liegt eine Karte, und auf der Karte ein Kreuz, das gestern noch nicht da war.")))) } }
    @Test fun findOpensThePlace() = screen("29e_found", { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) }) { vm -> venture(vm, false); val id = vm.profile.characters.first().id; vm.updateProfile { p -> p.copy(chats = p.chats.map { c -> c.copy(messages = c.messages + (1..12).map { app.velthar.data.ChatMessage(if (it % 2 == 0) "user" else "assistant", "Regen, und noch mehr Regen. Zeile $it.") }) }) }; vm.jump = id to 1 }
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h1500dp-night-xhdpi") fun whatIf() = screen("21p_what_if", { vm -> androidx.compose.material3.Surface { val s = vm.story("s2")!!; androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) { Crossroads(s, app.velthar.game.Paths.crossroads(s)) {}
        app.velthar.game.Paths.of(s, vm.profile.stories).forEachIndexed { i, q -> PathRow(q, i + 1, q.id == "s2") {} } } } }) { vm -> closed(vm); val s = vm.story("s2")!!; val at = app.velthar.game.Paths.crossroads(s).first(); val id = vm.forkStory("s2", at)!!
        assertEquals(s, vm.story("s2")); assertEquals(at + 1, vm.story(id)!!.messages.size); assertEquals(null, vm.story(id)!!.ending); assertEquals(2, app.velthar.game.Paths.of(s, vm.profile.stories).size) }
    @Test fun storyEndLight() = screen("21e_story_end_light", { vm -> PlayScreen(vm, "s2") {} }, "light") { vm -> closed(vm) }
    @Test fun storyLastAct() = screen("21f_story_last_act", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, end = false) }
    private fun met(vm: AppViewModel) { closed(vm); val old = vm.story("s2")!!; vm.deleteStory("s2"); vm.createStory(old.copy(companionIds = emptyList(), ending = old.ending?.copy(text = "Als der Nebel sich hob, stand die Schranke offen, und niemand wollte sie je wieder schließen."), state = old.state.copy(npcs = mapOf("Hedda" to "Eierhändlerin mit Reibeisenstimme · will ihren Sohn vom Zoll wegholen · trägt immer einen Korb", "Brückenwache" to "breitschultrig, müde · will Feierabend · Messingmaske", "Gänsemagd Ilse" to "flüstert mit den Gänsen · sucht die siebte"))))
        vm.saveCharacter(app.velthar.data.Character(id = "hedda", name = "Hedda Kranz", emoji = "🧺", metIn = old.title, categories = mapOf(app.velthar.game.Met.AS to "Hedda"))) }
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h1500dp-night-xhdpi") fun travelJournal() = screen("21o_journal", { vm -> StoryJournal(vm, vm.story("s3")!!, {}, {}) {} }) { vm -> met(vm); vm.createStory(vm.story("s2")!!.copy(id = "s3", ending = null, ended = false, companionIds = vm.profile.characters.take(2).map { it.id }, state = app.velthar.data.GameState(location = "Brücke von Rabenfurt", time = "Abend", weather = "Nebel", health = "Schramme am Kinn", gold = 14, act = 2, beat = "Die Gänse schlagen Alarm",
        conflict = "Wer die Brücke hält, hält das Tal. Und seit gestern hält sie niemand, den man kennt.", quests = listOf("Den Zoll umgehen"), threads = listOf("Wer trägt die Messingmaske?", "Warum fürchten die Wachen Hedda?"), obligations = listOf("Hedda schuldest du ein Ei"),
        reputation = mapOf("Rabenfurt" to 35, "Brückenwache" to -60), factions = mapOf("Brückenwache" to "will den Zoll verdoppeln · 4/6", "Gänse" to "sammeln sich (1/4)"), knowledge = listOf("Die Schranke klemmt bei Nebel."))).let { t -> t.copy(messages = t.messages + app.velthar.data.ChatMessage("assistant", "Hedda winkt euch durch.", echo = app.velthar.data.Echo(1, "Ich nenne ihn beim Namen seiner Mutter und lächle.", "Hedda hat davon gehört und winkt euch durch"))) }) }
    private val WAY = listOf("Taverne »Zum Krummen Krug«|Abend|", "Schwarze Gasse|Nacht|Regen", "Hafen, Pier 3|Nacht|Nebel", "An Deck der Seeschwalbe|Morgen|", "Alte Schmugglerhöhle|Morgen|", "Hafen, vor der Laterne|Abend|", "Friedhof von Graufurt|Nacht|Nebel", "Brücke von Rabenfurt|Abend|Nebel").map { val (a, b, c) = it.split("|"); app.velthar.data.Where(a, b, c) }
    private fun travelled(vm: AppViewModel) { met(vm); vm.createStory(vm.story("s2")!!.copy(id = "s6", ending = null, ended = false, lastPlayed = System.currentTimeMillis(), options = listOf("Ich gehe über die Brücke.", "Ich warte."), state = app.velthar.data.GameState("Brücke von Rabenfurt", "Abend", "Nebel", "Schramme am Kinn", 14, act = 2, beat = "Die Gänse schlagen Alarm", conflict = "Wer die Brücke hält, hält das Tal."),
        messages = WAY.flatMapIndexed { i, w -> listOf(app.velthar.data.ChatMessage("user", "Ich gehe weiter."), app.velthar.data.ChatMessage("assistant", "Der Weg führt euch weiter. Hier ist es still, und jemand hat vor kurzem ein Licht gelöscht. (Seite ${i + 1})", place = w)) })) }
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h1300dp-night-xhdpi") fun theWaySoFar() = screen("21w_way", { vm -> StoryJournal(vm, vm.story("s6")!!, {}, onPage = {}) {} }) { vm -> travelled(vm) }
    @Test fun aNewPlaceOnThePage() = screen("21x_arrival", { vm -> PlayScreen(vm, "s6") {} }) { vm -> travelled(vm); vm.updateSettings { it.copy(sceneBanner = true) } }
    private fun whispered(vm: AppViewModel) { met(vm); val old = vm.story("s2")!!; val ys = vm.profile.characters.first { it.fromTemplate == "ysolde" }.id; val msgs = listOf(app.velthar.data.ChatMessage("assistant", "Die Brückenwache verschränkt die Arme. „Zoll ist Zoll“, sagt Hedda und stellt den Eierkorb ab."))
        vm.createStory(old.copy(id = "s4", ending = null, ended = false, companionIds = vm.profile.characters.filter { !it.isPlayer && it.ownerId.isBlank() }.take(2).map { it.id }, messages = msgs, lastPlayed = System.currentTimeMillis(), options = listOf("Ich zahle den Zoll.", "Ich frage nach dem Korb."), state = old.state.copy(threads = listOf("Wer trägt die Messingmaske?")),
            asides = listOf(app.velthar.data.Aside(ys, "Erishti", "Traust du Hedda?", "*zupft an deinem Ärmel, ohne hinzusehen* Der Korb ist zu schwer für Eier. Sie setzt ihn ab wie jemand, der weiß, was klirrt. Frag sie nach dem Preis. Dann seh ich mir den Boden an.", 1)))) }
    private fun eared(vm: AppViewModel, seen: Boolean) { whispered(vm); val s = vm.story("s4")!!; val br = vm.character(s.companionIds.first { it != s.asides.first().who }) ?: error("two"); val ys = vm.character(s.asides.first().who)!!
        val lines = listOf(ys to "*zieht den Schal höher* Schon wieder zuerst durch die Tür. Irgendwann steht dahinter jemand.", br to "Dann steht jemand dahinter. Lieber so als eine Stunde flüstern.", ys to "Die Stunde hätte uns gesagt, was in dem Korb ist.", br to "Und Hedda, dass wir ihr nicht trauen. Du würdest auch einem Laib Brot misstrauen.", ys to if (seen) "*dreht sich um* Und du. Wie lange stehst du schon da?" else "Einem Laib Brot, der klirrt? Ja.").map { (c, t) -> app.velthar.data.TalkLine(c.id, t) }
        vm.deleteStory("s4"); vm.createStory(app.velthar.game.Asides.added(s.copy(asides = emptyList()), app.velthar.game.Eavesdrop.aside(s, ys, br, lines, seen))) }
    private fun looked(vm: AppViewModel) { whispered(vm); val s = vm.story("s4")!!; val ys = vm.character(s.asides.first().who)!!
        vm.deleteStory("s4"); vm.createStory(app.velthar.game.Asides.added(s.copy(asides = emptyList()), app.velthar.game.Eyes.aside(ys, 0, "Der Korb hat geklirrt. Nicht laut. So klirrt es, wenn jemand Metall in Stroh wickelt und hofft, dass niemand hinhört. Ich höre immer hin.\n\nDu hast Hedda angesehen, nicht den Korb. Deine Hand lag schon am Beutel, bevor sie „Zoll“ gesagt hat. Ich wollte dich am Ärmel ziehen. Ich habe es gelassen, weil du dann gefragt hättest, was los ist, und zwar laut.\n\nAlso habe ich die Bretter gezählt. Elf bis zum Geländer. Das elfte war nass, und es hatte seit Tagen nicht geregnet."))) }
    @Test fun otherEyes() = screen("21r_eyes", { vm -> androidx.compose.foundation.layout.Column { androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(24.dp)); EyesView(vm, vm.story("s4")!!, 0) } }) { vm -> whispered(vm) }
    @Test fun otherEyesSeen() = screen("21r_eyes_seen", { vm -> androidx.compose.foundation.layout.Column { androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(24.dp)); EyesView(vm, vm.story("s4")!!, 0, vm.story("s4")!!.asides.first().who) } }) { vm -> looked(vm) }
    private fun eyesFilm(name: String, shot: Int): Unit = try { filmAt = shot; street(name, 0.5f, setup = { vm -> looked(vm); val s = vm.story("s4")!!; vm.updateProfile { p -> p.copy(stories = p.stories.map { if (it.id == "s4") s.copy(state = s.state.copy(location = "Taverne Zum Krähenfuß", time = "Abend")) else it }) } }) { vm -> val s = vm.story("s4")!!; val a = s.asides.last(); EyesFilm(vm, s, a, heardSet(s, a)!!) {} } } finally { filmAt = null }
    @Test fun eyesFilmTitle() = eyesFilm("99f_eyes0", 0)
    @Test fun eyesFilmYou() = eyesFilm("99f_eyes3", 3)
    @Test fun eyesFilmNext() = eyesFilm("99f_eyes4", 4)
    @Test fun eyesFilmLate() = eyesFilm("99f_eyes7", 7)
    @Test fun otherEyesOnThePage() = screen("21r_eyes_page", { vm -> PlayScreen(vm, "s4") {} }) { vm -> looked(vm) }
    @Test fun behindTheDoor() = screen("21q_listen", { vm -> androidx.compose.foundation.layout.Column { androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(24.dp)); AsideTalk(vm, vm.story("s4")!!, EARS) } }) { vm -> whispered(vm) }
    @Test fun heardBehindTheDoor() = screen("21q_listened", { vm -> androidx.compose.foundation.layout.Column { androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(24.dp)); AsideTalk(vm, vm.story("s4")!!, EARS) } }) { vm -> eared(vm, true) }
    @Test fun heardOnThePage() = screen("21q_listen_page", { vm -> PlayScreen(vm, "s4") {} }) { vm -> eared(vm, false) }
    private fun heardFilm(name: String, shot: Int) = try { filmAt = shot; street(name, 0.5f, setup = { vm -> eared(vm, true); val s = vm.story("s4")!!; vm.updateProfile { p -> p.copy(stories = p.stories.map { if (it.id == "s4") s.copy(state = s.state.copy(location = "Taverne Zum Krähenfuß", time = "Abend")) else it }) } }) { vm -> val s = vm.story("s4")!!; val a = s.asides.last(); HeardFilm(vm, s, a, heardSet(s, a)!!) {} } } finally { filmAt = null }
    @Test fun heardFilmTitle() = heardFilm("99f_heard0", 0)
    @Test fun heardFilmFace() = heardFilm("99f_heard2", 2)
    @Test fun heardFilmAnswer() = heardFilm("99f_heard4", 4)
    @Test fun heardFilmBrann() = heardFilm("99f_heard3", 3)
    @Test fun heardFilmLate() = heardFilm("99f_heard7", 7)
    @Test fun heardFilmSeen() = heardFilm("99f_heard10", 10)
    @Test fun listeningOpensTheFilm() { app.velthar.ui.street.streetStandIn = { _, _ -> }; try { val vm = vm(); whispered(vm); vm.story("s4")!!.let { s -> vm.updateProfile { p -> p.copy(stories = p.stories.map { if (it.id == "s4") s.copy(asides = emptyList(), state = s.state.copy(location = "Taverne Zum Krähenfuß")) else it }) } }; compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { PlayScreen(vm, "s4") {} } } }; fun go(n: Int = 12) = repeat(n) { compose.mainClock.advanceTimeBy(100); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        go(); compose.onNodeWithText("Überspringen").assertDoesNotExist(); val s = vm.story("s4")!!; val (a, b) = app.velthar.game.Eavesdrop.pair(s, vm.profile)!!
        val lines = listOf(a to "Leise.", b to "Ich bin leise.", a to "Nie.").map { (c, t) -> app.velthar.data.TalkLine(c.id, t) }; vm.updateProfile { p -> p.copy(stories = p.stories.map { if (it.id == "s4") app.velthar.game.Asides.added(s, app.velthar.game.Eavesdrop.aside(s, a, b, lines, false)) else it }) }
        go(); compose.onNodeWithText("Überspringen").performClick(); go(); compose.onNodeWithText("Überspringen").assertDoesNotExist() } finally { app.velthar.ui.street.streetStandIn = null } }
    private fun telling(vm: AppViewModel, end: Boolean = false) { settle(vm, "velthar"); val c = vm.wolfFolk().maxBy { it.affection }; val u = { x: String -> app.velthar.data.ChatMessage("user", x) }
        vm.updateProfile { p -> p.copy(told = listOf(app.velthar.data.ToldTale("t1", c.id, c.name.substringBefore(' '), "Die Tür im Keller", listOf(u("Du wachst in einer Höhle auf. Vor dir steht eine Tür ohne Klinke, und dahinter summt jemand dein Lieblingslied."),
            app.velthar.data.ChatMessage("assistant", "Ich lege das Ohr ans Holz. Der dritte Ton ist falsch, und zwar mit Absicht. „Wer mein Lied verhunzt, will, dass ich mich beschwere“, sage ich und schiebe den Dolch in den Türspalt.", time = 1_000L, roll = app.velthar.data.Roll("Geschick", 7, 3, 12)), u("Die Klinge bleibt stecken. Das Summen hört auf, und eine Kinderstimme sagt: „Du hast vergessen zu klopfen.“"),
            app.velthar.data.ChatMessage("assistant", "Ich lasse den Dolch los, als wäre er heiß. Dann klopfe ich. Zweimal. „Entschuldigung. Schlechte Kinderstube.“", time = 2_000L)), listOf("Die Tür geht auf, aber dahinter ist nur dein eigenes Zimmer.", "„Herein“, sagen zwei Stimmen gleichzeitig.", "Dein Dolch wird langsam nach innen gezogen."),
            closing = if (end) "Ich klopfe jetzt an jede Tür, danke dafür. Die Kinderstimme lässt mich nicht los, sie kannte meinen Namen. Und dass du meinen Dolch behalten hast, verzeihe ich dir nicht. Der war geliehen." else ""))) } }
    @Test fun tellingBegins() = screen("43a_tell_new", { vm -> TellScreen(vm, emptyList(), {}) {} }) { vm -> settle(vm, "velthar") }
    @Test fun tellingGoesOn() = screen("43b_tell", { vm -> TellScreen(vm, emptyList(), {}) {} }) { vm -> telling(vm) }
    private fun table(vm: AppViewModel, target: String = "zoll"): List<app.velthar.data.Character> { settle(vm, "velthar"); val crew = app.velthar.game.AskAll.folk(vm.profile).filter { it.kind != app.velthar.data.Kind.PET }.take(3); val l = { i: Int, x: String -> app.velthar.data.TalkLine(crew[i % crew.size].id, x) }
        vm.updateProfile { p -> p.copy(coup = app.velthar.data.Coup(target, crew.map { it.id }, app.velthar.game.Coups.cast(crew), listOf(app.velthar.data.TalkLine(app.velthar.game.Coups.ME, tr("*Ich rolle den Grundriss aus.* Also. Wie machen wir es?", "*I roll out the floor plan.* So. How do we do it?")),
            l(0, tr("Der Festsaal ist das Problem. Vierzig Leute, und ich kenne mindestens drei davon. Einer schuldet mir noch eine Laterne.", "The ballroom is the problem. Forty people, and I know at least three of them. One still owes me a lantern.")), l(1, tr("Dann gehst du als die, die du bist, und wir als die, die keiner ansieht. *legt eine Wurst auf den Plan* Für den Hund.", "Then you go as who you are, and we go as the ones nobody looks at. *puts a sausage on the plan* For the dog."))), listOf(tr("Brandt bringt dem Hund Wurst mit", "Brandt brings a sausage for the dog"), tr("Zwei Pfiffe heißt: raus durchs Dach", "Two whistles: out through the roof")))) }; return crew }
    private fun onTheJob(vm: AppViewModel) { val crew = table(vm); val s = app.velthar.game.Coups.story(vm.profile.coup!!, crew, "Tay", emptyList()); fun r(d: Int) = app.velthar.data.Roll("Wahrnehmung", d, 3, 12)
        vm.updateProfile { p -> p.copy(coup = null, stories = p.stories + s.copy(id = "sc", state = s.state.copy(location = s.coup.let { app.velthar.game.CoupTargets.of("zoll")!!.stages[2].place }, act = 2), messages = listOf(app.velthar.data.ChatMessage("user", "(Starte.)"), app.velthar.data.ChatMessage("assistant", "Der Kai riecht nach Teer."), app.velthar.data.ChatMessage("user", "Ich locke den Hund.", roll = r(8), time = 1000L), app.velthar.data.ChatMessage("assistant", "Der Hund nimmt die Wurst."), app.velthar.data.ChatMessage("user", "Ich gratuliere laut.", roll = r(7), time = 2000L),
            app.velthar.data.ChatMessage("assistant", tr("Die Kapelle spielt einen Tusch, und vierzig Köpfe drehen sich zu euch um. Dann klatscht jemand. Ihr verbeugt euch und seid schon auf der Treppe.\n\nOben drei Schlösser. Das mittlere tickt.", "The band strikes up a fanfare, and forty heads turn towards you. Then somebody claps. You take a bow and are already on the stairs.\n\nUp there, three locks. The one in the middle is ticking."), time = 3000L)), options = listOf(tr("[Geschick mittel] Ich halte das Licht, während wir das tickende Schloss zuerst nehmen.", "[Geschick mittel] I hold the light while we take the ticking lock first."), tr("[Wissen leicht] Ich suche nach dem Schloss ohne Kratzer.", "[Wissen leicht] I look for the lock without a scratch.")))) } }
    @Test fun coupJobs() = screen("44a_coups", { vm -> CoupScreen(vm, emptyList(), {}) {} }) { vm -> settle(vm, "velthar") }
    @Test fun coupTable() = screen("44b_coup_table", { vm -> CoupScreen(vm, emptyList(), {}) {} }) { vm -> table(vm) }
    @Test fun coupPlay() = screen("44c_coup_play", { vm -> PlayScreen(vm, "sc") {} }) { vm -> onTheJob(vm) }
    @Test fun coupPlan() = screen("44d_coup_plan", { vm -> vm.story("sc")?.let { s -> androidx.compose.material3.Surface { CoupPlan(vm, s, app.velthar.game.Coups.target(s.coup)!!, app.velthar.game.Coups.stand(s), true) {} } } }) { vm -> onTheJob(vm) }
    @Test fun coupPlans() = screen("44e_coup_plans", { vm -> androidx.compose.foundation.layout.Column { app.velthar.game.CoupTargets.ALL.drop(1).take(3).forEach { Blueprint(it, stand = app.velthar.game.Coups.Stand(stage = it.hard, alarm = it.hard)) } } }) { }
    private fun onTheCase(vm: AppViewModel, tab: Int = 0, talk: Int? = null, end: Boolean = false) { settle(vm, "velthar"); caseTab = tab; caseTalk = talk; val e = app.velthar.game.Cases; vm.openCase("uhr", vm.wolfFolk().take(5).map { it.id }, 9L); var g = vm.profile.case!!; val h = e.hidden(g); val t = h.entries.associate { it.value to it.key }; val o = (0..4).filter { it != g.culprit }
        for (s in listOf(t.getValue("t0"), (0..14).first { it !in h }, t.getValue("t2"), t.getValue("o${o[0]}"), t.getValue("t1"))) g = e.look(g, s); g = e.tie(e.tie(e.tie(g, "t0", g.culprit), "t2", g.culprit), "o${o[0]}", o[0])
        g = e.answered(g, 0, app.velthar.data.CaseSaid(text = "Wo warst du um Mitternacht?"), "<fact/>", "*wischt sich die Hände ab* Da, wo ich immer bin. Und bevor du fragst: Ja, allein. Ich bin meistens allein, wenn etwas verschwindet. Das ist Pech, kein Beweis.")
        g = e.answered(g, 0, app.velthar.data.CaseSaid(text = "Und das hier?", clue = "t0"), "", "Hübsch. *schiebt es mit einem Finger zurück* Gehört mir nicht. Aber ich würde mir ansehen, wer heute so auffällig oft seine Hände versteckt."); g = e.answered(g, o[0], app.velthar.data.CaseSaid(clue = "o${o[0]}"), "", "Gut. Ja.")
        if (end) g = g.copy(accused = g.culprit).let { it.copy(scene = e.plain(it) + app.velthar.data.TalkLine(it.cast[o[0]].id, "Ich hätte ja auf das Pferd getippt.")) }; vm.updateProfile { it.copy(case = g) } }
    @Test fun ageLikes() = screen("48e_likes", { vm -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp).verticalScroll(androidx.compose.foundation.rememberScrollState(initial = 520))) { AgeAndRomance(vm, androidx.compose.material3.MaterialTheme.typography.titleMedium) } } }) { vm -> vm.updateProfile { it.copy(grownUp = 1, filters = it.filters.copy(fsk = 18, romance = 3, likes = mapOf("langsames Necken" to true, "Flüstern" to true, "Fesselspiele" to false, "Kitzeln" to false), about = tr("Groß, breite Schultern, Narbe an der Hüfte. Kitzlig am Hals.", "Tall, broad shoulders, a scar on my hip. Ticklish at the neck."))) } }
    @Test fun ageWords() = screen("48i_words", { vm -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp).verticalScroll(androidx.compose.foundation.rememberScrollState(initial = 1000))) { AgeAndRomance(vm, androidx.compose.material3.MaterialTheme.typography.titleMedium) } } }) { vm -> vm.updateSettings { it.copy(pinHash = "x", adultCode = "K7Q2XM", adultOk = true) }; vm.updateProfile { it.copy(grownUp = 1, filters = it.filters.copy(fsk = 18, romance = 4, words = 2, pace = 1, likes = mapOf("Lob" to true, "Grobheit" to false))) } }
    private fun ageDate(name: String, at: Int, play: Boolean = false) = screen(name, { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { DateCard(vm.profile.characters.first { !it.isPlayer }, vm.playerCharacter, "Tay", app.velthar.game.Dates.ALL, if (play) app.velthar.game.Dates.PLAYS + (if (name.startsWith("48o")) listOf(app.velthar.game.Dates.own(app.velthar.data.OwnPlay(tr("Der Leuchtturm", "The lighthouse"), app.velthar.game.Dates.written(tr("der gestrandete Kapitän", "the stranded captain"), tr("wer im Leuchtturm wohnt", "whoever lives in the lighthouse"), tr("Sturm, eine trockene Decke für zwei.", "A storm, one dry blanket for two."))))) else emptyList()) else emptyList(), at, play, onKeep = if (play) { _, _ -> true } else null, been = { it.id == "captains" }, own = if (at == 1) listOf("Lies mir vor, bis ich nicht mehr zuhöre.") else emptyList(), onOwn = {}, wishes = app.velthar.data.Filters(dice = if (name == "48af_dice_own") app.velthar.data.OwnDice(listOf(tr("mit einer Feder", "with a feather"), tr("so, dass ich rate", "so that I have to guess")), listOf(tr("hinter dem Knie", "back of the knee"))) else app.velthar.data.OwnDice()), onDice = {}, both = if (at == 5) listOf(tr("Kräftemessen", "Tests of strength"), tr("Freches Mundwerk", "A cheeky mouth"), tr("Kuscheln danach", "Cuddling afterwards")) else emptyList()) { _, _ -> } } }) { vm -> settle(vm, "velthar") }
    @Test fun agePlayMood() = screen("48bd_mood", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { val c = vm.profile.characters.first { !it.isPlayer }.copy(affection = 80); val f = app.velthar.data.Filters(fsk = 18, romance = 3, likes = app.velthar.game.Embers.hers(c).filterValues { it }.keys.take(2).associateWith { true }); DateCard(c, vm.playerCharacter, "Tay", app.velthar.game.Dates.ALL, app.velthar.game.Dates.PLAYS, 4, true, overview = false, been = { it.id == "captains" || it.id == "wager" }, wishes = f) { _, _ -> } } }) { vm -> settle(vm, "velthar") }
    @Test fun agePlaySurprise() = screen("48bc_surprise", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { val c = vm.profile.characters.first { !it.isPlayer }.copy(affection = 80); val f = app.velthar.data.Filters(fsk = 18, romance = 3, likes = app.velthar.game.Embers.hers(c).filterValues { it }.keys.take(2).associateWith { true }); DateCard(c, vm.playerCharacter, "Tay", app.velthar.game.Dates.ALL, app.velthar.game.Dates.PLAYS, 0, true, overview = false, been = { it.id == "captains" || it.id == "wager" }, wishes = f) { _, _ -> } } }) { vm -> settle(vm, "velthar") }
    @Test fun agePlayAll() = screen("48as_play_all", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { val c = vm.profile.characters.first { !it.isPlayer }.copy(affection = 80); val f = app.velthar.data.Filters(fsk = 18, romance = 3, likes = app.velthar.game.Embers.hers(c).filterValues { it }.keys.take(2).associateWith { true }); DateCard(c, vm.playerCharacter, "Tay", app.velthar.game.Dates.ALL, app.velthar.game.Dates.PLAYS, 0, true, overview = true, been = { it.id == "captains" || it.id == "wager" }, wishes = f) { _, _ -> } } }) { vm -> settle(vm, "velthar") }
    @Test fun agePlaces() = screen("48at_dates_all", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { DateCard(vm.profile.characters.first { !it.isPlayer }, vm.playerCharacter, "Tay", app.velthar.game.Dates.ALL, start = 3, overview = true, been = { it.id == "market" }) { _, _ -> } } }) { vm -> settle(vm, "velthar") }
    private fun openMenu(name: String, more: Boolean) { moreAtOnce = more; handAtOnce = !more; try { screen(name, { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}, {}) }) { vm -> settle(vm, "velthar"); vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.isPlayer) it else it.copy(affection = 80) }) } } } finally { moreAtOnce = false; handAtOnce = false } }
    @Test fun chatMenuSorted() = openMenu("48au_chat_menu", true)
    @Test fun chatHandMenu() = openMenu("48av_hand_menu", false)
    @Test fun agePlayCaptains() = ageDate("48j_play_captains", 6, true)
    @Test fun agePlayMirror() = ageDate("48ak_play_mirror", app.velthar.game.Dates.PLAYS.indexOfFirst { it.id == "mirror" }, true)
    @Test fun agePlayMenu() = ageDate("48ap_play_menu", app.velthar.game.Dates.PLAYS.indexOfFirst { it.id == "menu" }, true)
    @Test fun agePlayNovel() = ageDate("48am_play_novel", app.velthar.game.Dates.PLAYS.indexOfFirst { it.id == "novel" }, true)
    @Test fun agePlayTable() = ageDate("48al_play_table", app.velthar.game.Dates.PLAYS.indexOfFirst { it.id == "wrongtable" }, true)
    @Test fun agePlayThief() = ageDate("48k_play_thief", 4, true)
    @Test fun ageCloseDraft() = screen("48n_close", { vm -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) { val c = app.velthar.data.Character(name = "Runa", traits = mapOf("initiative" to 12, "humor" to 6)); val d = app.velthar.game.Embers.draft(c, 0)
        androidx.compose.material3.OutlinedTextField(d, {}, label = { androidx.compose.material3.Text(app.velthar.data.CLOSE_KEY) }); CloseDraft(c) {} } } })
    @Test fun ageFoundOut() = screen("48ar_found_out", { vm -> ChronicleScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}, {}) }) { vm -> settle(vm, "velthar"); val e = app.velthar.game.Embers; val d = 1_700_000_000_000L; vm.updateProfile { p -> p.copy(grownUp = 1, characters = p.characters.map { if (it.isPlayer) it else { val k = e.secrets(it).toList(); it.copy(affection = 82, wished = mapOf("whisper" to 6, "lap" to 4, "slow" to 3), nights = listOf(app.velthar.data.Night(d, "auf dem Aussichtsturm", "Sag nichts Kluges. Das ist mein Teil.", found = k.take((k.size - 2).coerceAtLeast(1))))) } }).let { q -> q.copy(filters = q.filters.copy(fsk = 18, romance = 3, likes = e.secrets(q.characters.first { !it.isPlayer }).take(1).associateWith { true })) } } }
    @Test fun ageNights() = screen("48o_nights", { vm -> ChronicleScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}, {}) }) { vm -> settle(vm, "velthar"); val d = 1_700_000_000_000L; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.isPlayer) it else it.copy(affection = 82, nights = listOf(app.velthar.data.Night(d, "auf dem Aussichtsturm", "Sag nichts Kluges. Das ist mein Teil.", "Verabredet"), app.velthar.data.Night(d + 5 * 86_400_000L, "in der Bibliothek", "Lass das Buch liegen. Es läuft nicht weg.", next = "Beim nächsten Mal lassen wir uns mehr Zeit.", hers = "Und nächstes Mal bringst du den Wein mit.", made = true))) }) } }
    @Test fun ageNightBest() { val n = androidx.compose.runtime.mutableStateOf(app.velthar.data.Night(1_700_000_000_000L, "auf dem Aussichtsturm", why = "Verabredet")); val m = { r: String, s: String -> app.velthar.data.ChatMessage(r, s) }; val kiss = "*küsst dich zurück, die kalte Nase an deiner Wange*\n\nSag nichts Kluges. Das ist mein Teil."
        val page = listOf(m("user", "Du hast wirklich Wein mitgebracht."), m("assistant", "*hebt die Flasche* Einer von uns muss ja an die wichtigen Dinge denken."), m("user", "*Ich lege dir meinen Mantel um und küsse dich.*"), m("assistant", kiss), m("user", "*Ich halte dich fest.* Dann bleiben wir einfach hier."), m("assistant", "*lehnt sich an dich und sieht auf die Lichter unten* Bis der Türmer uns findet. Oder die Sonne.")); n.value = app.velthar.game.Nights.loved(listOf(n.value), n.value.at, kiss, page).single()
        screen("48bo_night_best", { _ -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { NightPage(n.value, page, "Erishti", onEyes = {}, onHear = {}, onBest = { x -> n.value = app.velthar.game.Nights.loved(listOf(n.value), n.value.at, x, page).single() }) } } }) }
    @Test fun ageNightPage() = screen("48ba_night_page", { _ -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s)
        NightPage(app.velthar.data.Night(1_700_000_000_000L, "auf dem Aussichtsturm", why = "Verabredet"), listOf(m("user", "Du hast wirklich Wein mitgebracht."), m("assistant", "*hebt die Flasche* Einer von uns muss ja an die wichtigen Dinge denken."), m("user", "*Ich lege dir meinen Mantel um und küsse dich.*"), m("assistant", "*küsst dich zurück, die kalte Nase an deiner Wange*\n\nSag nichts Kluges. Das ist mein Teil."), m("user", "*Ich halte dich fest.* Dann bleiben wir einfach hier."), m("assistant", "*lehnt sich an dich und sieht auf die Lichter unten* Bis der Türmer uns findet. Oder die Sonne.")), "Erishti", onEyes = {}, onHear = {}) } } })
    @Test fun ageNightNamed() { screen("48bk_night_named", { _ -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s)
        val c = androidx.compose.runtime.remember { app.velthar.data.Character(id = "e", name = "Erishti Rabenhain") }; val n = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(app.velthar.data.Night(1_700_000_000_000L, "auf dem Aussichtsturm", "Einer von uns muss ja an die wichtigen Dinge denken.", "Verabredet", things = listOf("me:Kerzen", "them:song"), title = "Die Nacht der Lichter")) }
        NightPage(n.value, listOf(m("user", "Du hast wirklich Wein mitgebracht."), m("assistant", "*hebt die Flasche* Einer von uns muss ja an die wichtigen Dinge denken."), m("user", "*Ich lege dir meinen Mantel um und küsse dich.*"), m("assistant", "*küsst dich zurück* Sag nichts Kluges. Das ist mein Teil."), m("assistant", "*sieht auf die Lichter unten* Bis der Türmer uns findet. Oder die Sonne.")), "Erishti", onEyes = {}, onHear = {}, lines = { app.velthar.game.Nights.lines(it, c) }, onTitle = { t -> n.value = n.value.copy(title = t) }) { n.value = n.value.copy(said = it) } } } })
        compose.mainClock.autoAdvance = true
        fun tap(s: String) { compose.onNode(androidx.compose.ui.test.hasText(s) and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle() }
        tap("Der Satz dieses Abends"); compose.onRoot().captureRoboImage("build/outputs/roborazzi/48bl_night_pick.png"); tap("Bis der Türmer uns findet."); assertEquals(1, compose.onAllNodes(androidx.compose.ui.test.hasText("»Bis der Türmer uns findet.«"), useUnmergedTree = true).fetchSemanticsNodes().size)
        tap("Der Satz dieses Abends"); compose.onRoot().captureRoboImage("build/outputs/roborazzi/48bl_night_pick.png") }
    @Test fun ageNightHeard() = screen("48bi_night_heard", { _ -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s)
        val now = "*küsst dich zurück, die kalte Nase an deiner Wange* Sag nichts Kluges. Das ist mein Teil."; NightPage(app.velthar.data.Night(1_700_000_000_000L, "auf dem Aussichtsturm", why = "Verabredet"), listOf(m("user", "Du hast wirklich Wein mitgebracht."), m("assistant", "*hebt die Flasche* Einer von uns muss ja an die wichtigen Dinge denken."), m("user", "*Ich lege dir meinen Mantel um und küsse dich.*"), m("assistant", now), m("user", "*Ich halte dich fest.* Dann bleiben wir einfach hier.")), "Erishti", onEyes = {}, onHear = {}, now = now) } } })
    @Test fun ageNightEyes() = screen("48bf_night_eyes", { _ -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s)
        NightPage(app.velthar.data.Night(1_700_000_000_000L, "auf dem Aussichtsturm", why = "Verabredet", eyes = "Du hattest den Mantel falsch geknöpft. Ich habe es nicht gesagt, weil du dann hinuntergesehen hättest und nicht zu mir.\n\nVon der Flasche hatte ich vorher schon einen Schluck genommen, auf der dritten Stufe, gegen das Zittern. Dass es der Wind war, hättest du mir ohnehin nicht geglaubt.\n\nAls du mich festgehalten hast, habe ich die Lichter unten gezählt. Bei elf habe ich aufgehört."), listOf(m("user", "Du hast wirklich Wein mitgebracht."), m("assistant", "*hebt die Flasche* Einer von uns muss ja an die wichtigen Dinge denken."), m("user", "*Ich lege dir meinen Mantel um und küsse dich.*"), m("assistant", "*küsst dich zurück, die kalte Nase an deiner Wange*\n\nSag nichts Kluges. Das ist mein Teil."), m("assistant", "*lehnt sich an dich und sieht auf die Lichter unten* Bis der Türmer uns findet. Oder die Sonne.")), "Erishti") } } })
    @Test fun ageNightsRead() { screen("48bb_nights_read", { vm -> ChronicleScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}, {}) }) { vm -> settle(vm, "velthar"); val d = System.currentTimeMillis() - 3 * 86_400_000L; val c = vm.profile.characters.first { !it.isPlayer }; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich küsse dich.*", time = d), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück*", time = d + 1)))), characters = p.characters.map { if (it.id != c.id) it else it.copy(affection = 82, nights = listOf(app.velthar.data.Night(d - 9 * 86_400_000L, "im Garten", "Bleib. Nur bis die Kerze aus ist.", dear = true), app.velthar.data.Night(d, "auf dem Aussichtsturm", "Sag nichts Kluges. Das ist mein Teil.", "Verabredet"))) }) } }
        compose.onNode(androidx.compose.ui.test.hasScrollToKeyAction()).performScrollToKey(tr("Zu zweit", "The two of you") + "_0"); compose.mainClock.advanceTimeBy(500); compose.onRoot().captureRoboImage("build/outputs/roborazzi/48bb_nights_read.png")
        val stars = compose.onAllNodesWithContentDescription(tr("Lieblingsabend", "Favourite evening"), useUnmergedTree = true); assertEquals(2, stars.fetchSemanticsNodes().size)
        compose.onNodeWithText(tr("Nachlesen", "Read it again")).assertHasClickAction() }
    @Test fun ageGuide() = screen("48p_guide", { vm -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) { guide(4).forEach { (e, w, h) -> androidx.compose.material3.Text("$e  $w", style = androidx.compose.material3.MaterialTheme.typography.titleSmall); androidx.compose.material3.Text(h, Modifier.padding(bottom = 12.dp)) } } } })
    @Test fun ageOffer() = screen("48ab_offer", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val t = app.velthar.game.Dates.PLAYS.first { it.id == "thief" }
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { x -> if (x.id == c.id) x.copy(affection = 85) else x }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", tr("Bis später.", "See you later."), time = System.currentTimeMillis() - 20 * 3_600_000L), app.velthar.data.ChatMessage("assistant", tr("*dreht einen kleinen Schlüssel zwischen den Fingern* Du bist wieder da. Gut. Ich hätte da eine Idee für heute Abend: Du schleichst dich in meine Bibliothek, und ich erwische dich. Ganz zufällig natürlich.", "*turns a small key between two fingers* You're back. Good. I have an idea for tonight: you sneak into my library and I catch you. Purely by chance, of course."), speaker = c.name, quote = t.title))))) } }
    @Test fun agePillow() = screen("48ac_pillow", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { x -> if (x.id == c.id) x.copy(affection = 85) else x }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", tr("*Ich ziehe die Decke über uns beide.* Bleib.", "*I pull the blanket over us both.* Stay."), time = System.currentTimeMillis() - 9 * 3_600_000L), app.velthar.data.ChatMessage("assistant", tr("*sitzt schon wieder am Schreibpult, das Haar offen* Du schläfst lange. Auf dem Kissen lag ein Zettel? Keine Ahnung, wovon du redest.", "*is back at the desk already, hair down* You sleep late. There was a note on the pillow? I have no idea what you mean."), speaker = c.name, paper = app.velthar.data.Written("Notiz", tr("Auf dem Kissen", "On the pillow"), tr("Du redest im Schlaf. Ich habe mitgeschrieben. Den dritten Satz bekommst du erst zurück, wenn du ihn mir heute Abend wach ins Ohr sagst.", "You talk in your sleep. I took notes. You'll get the third sentence back when you say it into my ear tonight, awake."), by = "Erishti")))))) } }
    @Test fun ageSceneWishesForOne() = screen("48aj_only_with", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { SceneWishes(vm, vm.profile.characters.first { !it.isPlayer }) } }) { vm -> settle(vm, "velthar"); vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3)) }; vm.loveWay(vm.profile.characters.first { !it.isPlayer }.id, app.velthar.data.LoveWay(pace = 1, mood = 5, after = 4, evening = 2)) }
    @Test fun ageReadyWays() { lateinit var m: AppViewModel; screen("48bm_ready_ways", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { SceneWishes(vm) } }) { vm -> m = vm; settle(vm, "velthar"); vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3, words = 1, ways = mapOf("Unser Sonntag" to app.velthar.data.LoveWay(pace = 1, mood = 2, after = 3)))) } }
        compose.mainClock.autoAdvance = true
        fun tap(s: String) { compose.onNode(androidx.compose.ui.test.hasText(s) and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle() }
        tap("Langer Winterabend"); m.profile.filters.let { assertEquals(listOf(1, 2, 1, 1, 2, 1), listOf(it.pace, it.length, it.mood, it.after, it.evening, it.words)) }; compose.onRoot().captureRoboImage("build/outputs/roborazzi/48bm_ready_ways.png")
        tap("★ Unser Sonntag"); assertEquals(2, m.profile.filters.mood) }
    @Test fun ageTastes() = screen("48aq_tastes", { _ -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp).padding(top = 40.dp)) { TasteChips(mapOf("Flüstern" to true, "Blickkontakt" to true, "langsames Ausziehen" to true, "Fesselspiele" to false, "Kuscheln danach" to true, tr("Schlechte Witze mittendrin", "Bad jokes in the middle") to true)) {} } } })
    @Test fun ageSceneWishes() = screen("48ai_scene_wishes", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { SceneWishes(vm) } }) { vm -> settle(vm, "velthar"); vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3, pace = 1, likes = mapOf("langsames Necken" to true, "Flüstern" to true, "Grobheit" to false))) } }
    @Test fun taleCard() = screen("20t_tale_card", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { TaleCard(vm.profile, vm.profile.characters.first { !it.isPlayer }) {} } }) { vm -> settle(vm, "velthar"); fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s)
        val c = vm.profile.characters.filter { !it.isPlayer }; val a = tr("Das Fest der Raben", "The Feast of Ravens"); val b = tr("Der leere Turm", "The Empty Tower"); val bow = tr("Eschenbogen", "Ash bow"); val talk = listOf(m("user", "Los."), m("assistant", "…"))
        vm.updateProfile { p -> p.copy(inventory = p.bag + bow, itemNotes = p.itemNotes + (bow to tr("aus »$a« · ", "from \"$a\" · ") + "5.11."), stories = listOf(app.velthar.data.Story(title = a, state = app.velthar.data.GameState(location = tr("Eichenbruck, Taverne", "Oakbridge, tavern")), messages = talk), app.velthar.data.Story(title = b, companionIds = listOf(c[0].id), lastPlayed = 5, state = app.velthar.data.GameState(location = tr("Nordufer", "North Shore")), messages = talk))) } }
    @Test fun ageCues() = screen("48x_cues", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s, speaker = if (r == "user") "" else c.name)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", "*Ich nehme dich in den Arm.*"), m("assistant", "*lehnt die Stirn an deine* Du bist spät."), m("user", "*Ich küsse dich.*"), m("assistant", "*küsst dich zurück, lächelt dabei* Das zählt noch nicht als Entschuldigung.")), ideas = listOf("Dann noch eine.")))) }; vm.steering[c.id] = "slow+whisper" + "own:" + tr("Das Licht geht aus", "The light goes out") }
    @Test fun ageLate() { screen("48bn_late", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }
        fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s, speaker = if (r == "user") "" else c.name)
        val said = listOf("*küsst dich zurück und lacht leise* Das war jetzt schon das dritte Mal heute.", "*zieht dich am Kragen näher und küsst dich* Der Tee ist kalt. Es ist mir egal.", "*küsst deinen Mundwinkel, streift den Mantel ab* Rutsch ein Stück.")
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 82) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, (0..8).flatMap { i -> listOf(m("user", listOf("*Ich küsse dich.* Bleibst du noch?", "*Ich küsse dich, langsamer als eben.*", "*Ich ziehe dich an mich und küsse dich.*")[i % 3]), m("assistant", said[i % 3])) }))) } }
        assertEquals(1, compose.onAllNodes(androidx.compose.ui.test.hasText(tr("Noch nicht", "Not yet"))).fetchSemanticsNodes().size) }
    @Test fun ageSofar() = screen("48aw_so_far", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s, speaker = if (r == "user") "" else c.name)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", tr("*Ich ziehe meine Stiefel aus und nehme dich in den Arm.*", "*I take off my boots and hold you tight.*")), m("assistant", tr("*streift ihren Mantel ab und lehnt die Stirn an deine* Du bist spät.", "*slips her cloak off and leans her forehead against yours* You're late.")), m("user", tr("*Ich küsse dich und lösche die Kerze.*", "*I kiss you and blow the candle out.*")), m("assistant", tr("*küsst dich zurück* Das zählt noch nicht als Entschuldigung.", "*kisses you back* That doesn't count as an apology yet.")))))) } }
    @Test fun agePickup() = screen("48ay_pick_up", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val then = System.currentTimeMillis() - 11 * 3_600_000L; fun m(r: String, s: String, k: Int) = app.velthar.data.ChatMessage(r, s, speaker = if (r == "user") "" else c.name, time = then + k * 60_000L)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", tr("*Ich nehme dich in den Arm.*", "*I hold you tight.*"), 0), m("assistant", tr("*lehnt die Stirn an deine* Du bist spät.", "*leans her forehead against yours* You're late."), 1), m("user", tr("*Ich küsse dich.*", "*I kiss you.*"), 2), m("assistant", tr("*küsst dich zurück* Nicht aufhören.", "*kisses you back* Don't stop."), 3), m("assistant", tr("Guten Morgen. Du warst auf einmal weg.", "Good morning. Suddenly you were gone."), 600)), greetedAt = System.currentTimeMillis()))) } }
    @Test fun ageCuesPinned() = screen("48x_cues_pinned", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s, speaker = if (r == "user") "" else c.name)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", "*Ich nehme dich in den Arm.*"), m("assistant", "*lehnt die Stirn an deine* Du bist spät."), m("user", "*Ich küsse dich.*"), m("assistant", "*küsst dich zurück, lächelt dabei* Das zählt noch nicht als Entschuldigung.")), ideas = listOf("Dann noch eine.")))) }; vm.pinned[c.id] = "slow"; vm.steering[c.id] = "whisper" }
    @Test fun ageCueSheet() = screen("48ak_cue_sheet", { _ -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { CueSheet(app.velthar.game.Embers.cues(app.velthar.data.Filters(), null), listOf("soft", "fire"), {}) {} } }) { vm -> settle(vm, "velthar") }
    @Test fun storyHurt() = screen("48bq_hurt_story", { vm -> PlayScreen(vm, "v") {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val n = c.name.substringBefore(' ')
        vm.createStory(app.velthar.data.Story(id = "v", title = tr("Das Gasthaus am Pass", "The Inn at the Pass"), lastPlayed = System.currentTimeMillis(), companionIds = listOf(c.id), messages = listOf(app.velthar.data.ChatMessage("user", tr("Ich sehe mir die Karte an, die $n gezeichnet hat. „Ehrlich? Das hätte jeder Anfänger besser gemacht.“", "I look at the map $n has drawn. “Honestly? Any beginner could have done better.”")),
            app.velthar.data.ChatMessage("assistant", tr("$n rollt das Pergament zusammen, sehr langsam. „Dann frag das nächste Mal einen.“", "$n rolls up the parchment, very slowly. “Then ask one next time.”"), bond = mapOf(c.name to -4))))) }
    @Test fun chronicleLimits() { screen("48br_limits", { vm -> ChronicleScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}, {}) }) { vm -> settle(vm, "velthar"); vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.isPlayer) it else it.copy(affection = 62, limits = listOf(tr("Ich mag es nicht, wenn du mich vor anderen neckst.", "I don't like it when you tease me in front of others."), tr("Nenn mich bitte nicht Schätzchen.", "Please don't call me darling.")), dislikes = listOf(tr("Nenn mich nicht Kleines.", "Don't call me little one.")), playerFacts = listOf(tr("Trinkt Kaffee nur schwarz.", "Drinks coffee black."))) }) } }
        compose.onNode(androidx.compose.ui.test.hasScrollToKeyAction()).performScrollToKey("h_" + tr("Darum hast du gebeten", "What you asked for")); compose.mainClock.advanceTimeBy(500); compose.onRoot().captureRoboImage("build/outputs/roborazzi/48br_limits.png") }
    @Test fun chatHurt() = screen("48bp_hurt", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val m = { r: String, s: String, w: Int -> app.velthar.data.ChatMessage(r, s, speaker = if (r == "user") "" else c.name, affection = w) }
        vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(c.id, messages = listOf(m("user", tr("Ich habe die Karte gelesen, die du mir gezeichnet hast.", "I read the map you drew for me."), 0), m("assistant", tr("*sieht auf* Und? Drei Nächte habe ich daran gesessen.", "*looks up* And? I sat over it for three nights."), 1), m("user", tr("Ehrlich? Das hätte jedes Kind besser gemacht.", "Honestly? Any child could have done better."), 0), m("assistant", tr("*rollt das Pergament zusammen, sehr langsam* Dann frag das nächste Mal eins.", "*rolls up the parchment, very slowly* Then ask one next time."), -4))))) } }
    @Test fun ageAfter() = screen("48al_after", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s, speaker = if (r == "user") "" else c.name)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, nights = listOf(app.velthar.data.Night(System.currentTimeMillis()))) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, messages = listOf(m("user", tr("*Ich küsse dich.*", "*I kiss you.*")), m("assistant", tr("*küsst dich zurück, flüstert* Noch nicht.", "*kisses you back, whispers* Not yet.")), m("user", tr("*Ich küsse dich noch einmal.*", "*I kiss you again.*")), m("assistant", tr("*küsst dich* Sieh mich an, Liebling.", "*kisses you* Look at me, darling.")), m("user", tr("*Danach liegen wir nebeneinander, das Fenster offen.*", "*Afterwards we lie side by side, the window open.*")), m("assistant", tr("*zieht die Decke über euch beide* Bleib noch.", "*pulls the blanket over you both* Stay a while.")))))) } }
    @Test fun ageOwnCueKept() = screen("48az_own_kept", { _ -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { val l = listOf(tr("Das Licht geht aus, und keiner macht es wieder an", "The light goes out, and nobody turns it on again"), tr("Draußen fängt es an zu regnen, und ihr bleibt einfach liegen", "It starts to rain outside, and you simply stay where you are"), tr("Ein Satz, der eigentlich geheim bleiben sollte", "A sentence that was meant to stay a secret")); OwnCue(l[0], l) { true } } })
    @Test fun ageOwnCue() = screen("48am_own_cue", { _ -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { OwnCue(tr("Das Licht geht aus, und keiner macht es wieder an", "The light goes out, and nobody turns it on again")) { true } } })
    @Test fun ageTakes() = screen("48bg_takes", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val t = System.currentTimeMillis() - 60_000; fun m(r: String, s: String, k: Int) = app.velthar.data.ChatMessage(r, s, speaker = if (r == "user") "" else c.name, time = t + k)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", "*Ich küsse dich.* Bleib noch.", 0), app.velthar.game.Takes.joined(m("assistant", "*küsst dich zurück* Gut. Ich bleibe.", 1), m("assistant", "*legt die Laute weg, ohne hinzusehen, und zieht dich am Kragen näher* Dann mach die Tür zu.", 2)))))) }
        val top = vm.chatFor(c.id).messages.last(); vm.showTake(c.id, 0); org.junit.Assert.assertEquals("*küsst dich zurück* Gut. Ich bleibe.", vm.chatFor(c.id).messages.last().text); vm.showTake(c.id, 1); org.junit.Assert.assertEquals(top.text, vm.chatFor(c.id).messages.last().text)
        // Called off half way: the answer that stood there stands there again, and nothing is paid.
        val before = vm.profile; vm.rerollCompanion(c.id); vm.cancelAi(); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        org.junit.Assert.assertEquals(top.text, vm.chatFor(c.id).messages.last().text); org.junit.Assert.assertEquals(2, vm.chatFor(c.id).messages.last().takes.size)
        org.junit.Assert.assertEquals(before.freeMessagesLeft, vm.profile.freeMessagesLeft); org.junit.Assert.assertEquals(before.characters.first { it.id == c.id }.affection, vm.profile.characters.first { it.id == c.id }.affection) }
    @Test fun ageTryst() = screen("49a_tryst", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s, speaker = if (r == "user") "" else c.name)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, tryst = app.velthar.data.Plan(java.time.LocalDate.now().toEpochDay() + 1, "Morgen Abend bei dir?", hers = "key")) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", "Morgen Abend bei dir?"), m("assistant", "*schreibt weiter, ohne aufzusehen* Acht Uhr. Und iss vorher etwas, ich habe nicht vor, dich zwischendurch gehen zu lassen."))))) } }
    @Test fun ageWear() { screen("49h_wear", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, tryst = app.velthar.data.Plan(java.time.LocalDate.now().toEpochDay() + 1, "Morgen Abend bei dir?", hers = "key", tip = true)) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "Morgen Abend bei dir?"), app.velthar.data.ChatMessage("assistant", "*klappt das Buch zu* Acht Uhr. Und eine Frage, die ich nur einmal stelle: Was soll ich anziehen?", speaker = c.name))))) } }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Überrasch mich") and androidx.compose.ui.test.hasClickAction()).let { n -> runCatching { n.performScrollTo() }; n.performClick() }; compose.waitForIdle()   // short answers wrap, long ones scroll
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Such du es aus", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageHush() { val h = app.velthar.game.Hush
        screen("49j_hush", { vm -> GroupChatScreen(vm, "r", {}) {} }) { vm -> val ids = settle(vm, "velthar").take(3); val who = ids.map { vm.character(it)!! }; val n = shortName(who[0]); fun m(i: Int, s: String) = app.velthar.data.ChatMessage(if (i < 0) "user" else "assistant", s, speaker = if (i < 0) null else who[i].name)
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == ids[0]) it.copy(affection = 80) else if (it.id in ids) it.copy(affection = 30) else it }, groups = listOf(app.velthar.data.GroupChat("r", "Runde am Feuer", ids, listOf(m(-1, "Rutscht mal, mir ist kalt."), m(0, "Hier ist Platz."), m(-1, app.velthar.game.Hush.Move.HAND.line(n)), m(0, "*verschränkt unter der Decke die Finger mit deinen* Die Suppe braucht noch Salz."), m(1, "Salz ist drin. Ich hab dreimal gesalzen."), m(-1, app.velthar.game.Hush.Move.EAR.line(n)), m(0, "*drückt deine Hand, einmal, fest* Dann, äh. Dann mehr Pfeffer."), m(2, "Sag mal, warum bist du eigentlich so rot? So heiß ist das Feuer nicht."))))) } }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Harmlos tun") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("das nächste Holz", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageHushInside() = street("98k_hush_inside", 1f, { vm -> settle(vm, "velthar"); val ids = vm.profile.characters.filter { !it.isPlayer && it.name != "Komma" }.take(3).map { it.id }; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == ids[0]) it.copy(affection = 80) else if (it.id in ids) it.copy(affection = 30) else it }) } }) { vm -> val all = vm.profile.characters.filter { !it.isPlayer && it.name != "Komma" }.take(3); val n = shortName(all[0]); fun m(i: Int, s: String) = app.velthar.data.ChatMessage(if (i < 0) "user" else "assistant", s, speaker = if (i < 0) null else all[i].name)
        FireInside(vm, app.velthar.data.GroupChat("g", "Am Feuer", all.map { it.id }, listOf(m(-1, "Rutscht mal."), m(0, "Hier."), m(-1, app.velthar.game.Hush.Move.HAND.line(n)), m(0, "*verschränkt unter der Decke die Finger mit deinen* Die Suppe braucht noch Salz."), m(-1, app.velthar.game.Hush.Move.EAR.line(n)), m(0, "Dann, äh. Dann mehr Pfeffer."), m(1, "Warum bist du eigentlich so rot?"))), all) {} }
    @Test fun ageSpot() { val s = app.velthar.game.Spot
        screen("49l_spot", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val far = s.ALL.first { s.heat(c, it) == app.velthar.game.Spot.Heat.COLD }; val near = s.ALL.first { s.heat(c, it) == app.velthar.game.Spot.Heat.WARM }; fun m(r: String, t: String) = app.velthar.data.ChatMessage(r, t, speaker = if (r == "user") "" else c.name)
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", s.line(far, true)), m("assistant", "*zieht eine Braue hoch* Kalt. Sehr kalt sogar."), m("user", s.line(near, false)), m("assistant", "*hält kurz den Atem an und tut dann, als wäre nichts* Warm. Höchstens lauwarm."))))) } }
        val next = s.ALL.first { x -> compose.onAllNodes(androidx.compose.ui.test.hasText(x.name) and androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText(next.name) and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Ich suche weiter", substring = true)).fetchSemanticsNodes().size >= 2) }
    @Test fun ageSpotMine() { val s = app.velthar.game.Spot
        screen("49m_spot_mine", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val first = s.hunt(listOf(app.velthar.data.ChatMessage("user", s.seek())), c)!!.at; fun m(r: String, t: String) = app.velthar.data.ChatMessage(r, t, speaker = if (r == "user") "" else c.name)
            val h = listOf(m("user", s.seek()), m("assistant", "*küsst dich ${first.at}, sehr gründlich* Und? Kalt, warm oder heiß?"), m("user", s.answer(app.velthar.game.Spot.Heat.WARM))); val at = s.hunt(h, c)!!.at
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, spotKnown = true) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, h + m("assistant", "*küsst dich ${at.at} und lässt dein Gesicht nicht aus den Augen* Du hast gerade aufgehört zu blinzeln. Das zählt als Antwort, aber ich will es hören.")))) } }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Heiß", substring = true) and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Ich halte mich an dir fest", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    /** Everything at once on a small phone: the words have to keep their room. */
    @Test @org.robolectric.annotation.Config(qualifiers = "w360dp-h640dp-night-xhdpi") fun ageCrowded() { val s = app.velthar.game.Spot
        screen("49n_crowded", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val far = s.ALL.first { s.heat(c, it) == app.velthar.game.Spot.Heat.COLD }; vm.hourSet = 20; fun m(r: String, t: String) = app.velthar.data.ChatMessage(r, t, speaker = if (r == "user") "" else c.name)
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, tryst = app.velthar.data.Plan(java.time.LocalDate.now().toEpochDay(), "Heute Abend bei dir?", hers = "song", tries = 1, wear = "bow")) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
                m("user", "*Ich ziehe meine Stiefel aus, lösche das Licht und küsse dich.*"), m("assistant", "*küsst dich zurück* Endlich."), m("user", "*Ich ziehe mein Hemd aus.* Komm her."), m("assistant", "*zieht dich an sich* Hier bin ich."), m("user", s.line(far, true)), m("assistant", "*zieht eine Braue hoch* Kalt. Sehr kalt sogar. Du suchst wie einer, der beim Vorlesen die Zeile verloren hat."))))) } }
    }
    @Test @org.robolectric.annotation.Config(qualifiers = "w360dp-h640dp-night-xhdpi") fun ageSpotWays() { screen("49o_spot_ways", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, nights = listOf(app.velthar.data.Night(5, "im alten Turm"))) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name))))) } }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("🎲 Zu zweit") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); compose.onNode(androidx.compose.ui.test.hasText("Empfindlichste Stelle", substring = true) and androidx.compose.ui.test.hasClickAction()).performScrollTo().performClick(); compose.waitForIdle()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Ohr")).fetchSemanticsNodes().isNotEmpty())
        compose.onNode(androidx.compose.ui.test.hasText("Ohr") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("hinter dem Ohr", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageSpotHold() { val h = app.velthar.game.Hold; var next = app.velthar.game.Hold.Move.LOOK
        screen("49r_hold", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val one = app.velthar.game.Hold.Move.entries.first { it != h.weak(c) && it.power == 2 }; fun m(r: String, t: String) = app.velthar.data.ChatMessage(r, t, speaker = if (r == "user") "" else c.name)
            val l = listOf(m("user", "*Ich setze mich zu dir und küsse dich.*"), m("assistant", "*küsst dich zurück, langsam* Das hat gedauert."), m("user", h.start()), m("assistant", "*rückt ein Stück näher* Das habe ich noch nie verloren."), m("user", one.line), m("assistant", "*${"streift mit der Nasenspitze deine und bleibt genau dort"}* Netter Versuch. War das schon alles?")); next = h.moves(h.state(l, c)!!).first()
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, l))) } }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText(next.title) and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText(next.line.trim('*').take(20), substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageSpotDare() { screen("49s_dare", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, t: String) = app.velthar.data.ChatMessage(r, t, speaker = if (r == "user") "" else c.name)
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", "*Ich setze mich zu dir und küsse dich.*"), m("assistant", "*küsst dich zurück, langsam* Das hat gedauert."), m("user", "*Ich küsse dich noch einmal.*"), m("assistant", "*zieht den Kopf gerade so weit zurück, dass du nachrücken musst* Nicht so schnell. Wer zuerst küsst, verliert."))))) } }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Angenommen") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Du verlierst.", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageSpotBook() = screen("49t_hold_book", { vm -> ChronicleScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}, {}) }) { vm -> settle(vm, "velthar"); val e = app.velthar.game.Embers; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.isPlayer) it else { val k = e.secrets(it).toList(); it.copy(affection = 82, spotKnown = true, holds = listOf("1/+w", "2/-", "3/+"), traced = listOf(">Bleib", ">Näher", "<Mehr"), candid = listOf("1\t<1\tDass du nie wegsiehst."), nights = listOf(app.velthar.data.Night(1_700_000_000_000L, "auf dem Aussichtsturm", "Sag nichts Kluges. Das ist mein Teil.", found = k.take(2)))) } }) } }
    @Test fun ageSpotBlind() { fun set(vm: AppViewModel, more: List<String>) { settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, x: String) = app.velthar.data.ChatMessage(r, x, speaker = if (r == "user") "" else c.name)
            val l = listOf(m("user", "*Ich setze mich zu dir und küsse dich.*"), m("assistant", "*küsst dich zurück, langsam* Das hat gedauert."), m("user", app.velthar.game.Blind.start()), m("assistant", "*zieht etwas von deiner Handfläche hinauf bis in die Ellenbeuge, so langsam, dass du den Atem anhältst* Augen zu. Wer blinzelt, fängt von vorn an."))
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, l + more.flatMap { listOf(m("user", it), m("assistant", "*zuckt zusammen und lacht* Das ist kalt! Ein Ring. Nein, warte. Doch, ein Ring.")) }))) } }
        compose.mainClock.autoAdvance = false; screen("50b_blind", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> set(vm, emptyList()) }
        compose.mainClock.autoAdvance = false; compose.onNode(androidx.compose.ui.test.hasText("Noch mal") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.mainClock.advanceTimeBy(2_300); compose.onRoot().captureRoboImage("build/outputs/roborazzi/50b_blind.png") }
    @Test fun ageSpotBlindAfter() = screen("50c_blind_after", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Blind; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name), app.velthar.data.ChatMessage("user", b.touch(b.THINGS[5])), app.velthar.data.ChatMessage("assistant", "*bekommt am ganzen Arm Gänsehaut* Kalt. Glatt. Du hast mir doch nicht etwa etwas aus der Küche mitgebracht?", speaker = c.name))))) } }
    @Test fun ageSpotDice() = screen("50h_dice", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Tumble; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name), app.velthar.data.ChatMessage("user", b.line(app.velthar.game.Tumble.Throw(1, 0), false)), app.velthar.data.ChatMessage("assistant", "*hält einen Fingerbreit vor deinem Nacken inne, dann streift warme Luft über die Haut* Das war erst der Anfang. *schiebt dir die Würfel hin* Jetzt du.", speaker = c.name))))) } }
    @Test fun ageSpotDance() = screen("50l_dance", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Waltz; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name), app.velthar.data.ChatMessage("user", b.start(), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*nimmt deine Hand und summt einen Ton* Tritt mir auf den Fuß, und ich erzähle es überall.", speaker = c.name, time = System.currentTimeMillis() - 50_000), app.velthar.data.ChatMessage("user", b.lead(0), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*weicht einen halben Schritt zu wenig zurück und summt weiter, einen Ton zu tief* Mutig.", speaker = c.name, time = System.currentTimeMillis() - 50_000))))) } }
    @org.robolectric.annotation.Config(qualifiers = "w360dp-h640dp-night-xhdpi") @Test fun ageSpotDanceSmall() = screen("50p_dance_small", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Waltz; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name), app.velthar.data.ChatMessage("user", b.start(), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*nimmt deine Hand*", speaker = c.name, time = System.currentTimeMillis() - 50_000), app.velthar.data.ChatMessage("user", b.lead(0), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*summt*", speaker = c.name, time = System.currentTimeMillis() - 50_000), app.velthar.data.ChatMessage("user", b.yields(), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*wechselt den Griff* Nicht denken. Nur spüren. *Dann wandert die Hand.*", speaker = c.name, time = System.currentTimeMillis() - 50_000))))) } }
    @Test fun ageSpotDanceLed() = screen("50m_dance_led", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Waltz; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name), app.velthar.data.ChatMessage("user", b.start(), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*nimmt deine Hand*", speaker = c.name, time = System.currentTimeMillis() - 50_000), app.velthar.data.ChatMessage("user", b.lead(0), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*summt*", speaker = c.name, time = System.currentTimeMillis() - 50_000), app.velthar.data.ChatMessage("user", b.yields(), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*wechselt den Griff* Nicht denken. Nur spüren. *Dann wandert die Hand.*", speaker = c.name, time = System.currentTimeMillis() - 50_000))))) } }
    @Test fun ageSpotDanceEnd() = screen("50n_dance_end", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Waltz; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name), app.velthar.data.ChatMessage("user", b.start(), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*summt*", speaker = c.name, time = System.currentTimeMillis() - 50_000), app.velthar.data.ChatMessage("user", b.lead(0), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*summt*", speaker = c.name, time = System.currentTimeMillis() - 50_000), app.velthar.data.ChatMessage("user", b.lead(1), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*summt*", speaker = c.name, time = System.currentTimeMillis() - 50_000), app.velthar.data.ChatMessage("user", b.lead(3), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*summt*", speaker = c.name, time = System.currentTimeMillis() - 50_000), app.velthar.data.ChatMessage("user", b.lead(5), time = System.currentTimeMillis() - 60_000), app.velthar.data.ChatMessage("assistant", "*wird langsamer, bis nur noch der Atem den Takt hält* Wir tanzen gar nicht mehr.", speaker = c.name, time = System.currentTimeMillis() - 50_000))))) } }
    @Test fun ageSpotDiceStart() { screen("50i_dice_start", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Tumble; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name), app.velthar.data.ChatMessage("user", b.start()), app.velthar.data.ChatMessage("assistant", "*dreht einen Würfel zwischen den Fingern* Stillhalten. Wer hat sich das denn ausgedacht? *legt ihn dir in die Hand* Du wirfst.", speaker = c.name))))) } }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Ich") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); compose.onRoot().captureRoboImage("build/outputs/roborazzi/50j_dice_thrown.png")
        compose.onNode(androidx.compose.ui.test.hasText("Neu würfeln") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); compose.onNode(androidx.compose.ui.test.hasText("Gilt") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Ich bin dran.", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageSpotBlindWish() = screen("50e_blind_wish", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Blind; val t0 = System.currentTimeMillis() - 60_000; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*", time = t0), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name), app.velthar.data.ChatMessage("user", b.start()), app.velthar.data.ChatMessage("assistant", "*zieht etwas über deinen Unterarm, langsam* Nicht blinzeln.", speaker = c.name), app.velthar.data.ChatMessage("user", b.guess(b.state(listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*", time = t0), app.velthar.data.ChatMessage("user", b.start(), time = t0 + 2)), c)!!.thing)), app.velthar.data.ChatMessage("assistant", "*zieht einen Schmollmund und küsst die Stelle* Beim ersten Mal? Das war Glück. Also gut. Was willst du dafür?", speaker = c.name))))) } }
    @Test fun ageSpotBlindNew() = screen("50g_blind_new", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Blind; val t0 = (0L..500L).map { System.currentTimeMillis() - 60_000 - it }.first { t -> b.state(listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*", time = t), app.velthar.data.ChatMessage("user", b.start(), time = t + 2)), c)!!.thing.icon == "🧶" }; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*", time = t0), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name), app.velthar.data.ChatMessage("user", b.start()), app.velthar.data.ChatMessage("assistant", "*zieht etwas über deinen Unterarm, langsam* Nicht blinzeln.", speaker = c.name))))) } }
    @Test fun ageSpotBlindOffer() = screen("50d_blind_offer", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Blind; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", b.offer("*löst sich von dir, versteckt die freie Hand hinter dem Rücken und streicht dir mit zwei Fingern über die Augenlider*"), speaker = c.name))))) } }
    @Test fun ageSpotDiceOffer() = screen("50k_dice_offer", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Tumble; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", b.offer("*löst sich von dir, greift in die Tasche und hält dir die geschlossene Faust vor die Nase* Hörst du das? *öffnet die Finger, einen nach dem anderen*"), speaker = c.name))))) } }
    @Test fun ageSpotDanceOffer() = screen("50o_dance_offer", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Waltz; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", b.offer("*löst sich von dir, steht auf und hält dir die offene Hand hin* Es gibt keine Musik, ich weiß. *summt einen einzigen Ton*"), speaker = c.name))))) } }
    @Test fun ageSpotReignOffer() = screen("50x_reign_offer", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Reign; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", b.offer("*löst sich von dir, zieht eine Münze aus der Tasche und hält sie dir dicht vor die Augen* Ich habe eine Idee. Eine sehr schlechte."), speaker = c.name))))) } }
    @Test fun ageSpotReignCoin() = screen("50w_reign_coin", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val r = app.velthar.game.Reign; val o = app.velthar.game.Owe; val at = System.currentTimeMillis() - 60_000L; val l = mutableListOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*", time = at), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name, time = at + 1)); fun say(x: String, a: String) { l += app.velthar.data.ChatMessage("user", x, time = at + l.size); l += app.velthar.data.ChatMessage("assistant", a, speaker = c.name, time = at + l.size) }
        val toss = generateSequence(at + 2) { it + 1 }.first { r.heads(it) }; l += app.velthar.data.ChatMessage("user", r.start(), time = toss); l += app.velthar.data.ChatMessage("assistant", "*fängt die Münze aus der Luft, klatscht sie sich auf den Handrücken und schaut vorsichtig darunter* Kopf. Natürlich. *zündet eine Kerze an* Eine Stunde, dein Wort gilt. Was soll ich als Erstes tun?", speaker = c.name, time = toss + 1)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, l))) } }
    @Test fun ageSpotReign() = screen("50t_reign", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val r = app.velthar.game.Reign; val o = app.velthar.game.Owe; val at = System.currentTimeMillis() - 60_000L; val l = mutableListOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*", time = at), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name, time = at + 1)); fun say(x: String, a: String) { l += app.velthar.data.ChatMessage("user", x, time = at + l.size); l += app.velthar.data.ChatMessage("assistant", a, speaker = c.name, time = at + l.size) }
        say(o.call(3), "*verbeugt sich übertrieben tief* Eine Stunde, dein Wort gilt. Was soll ich als Erstes tun?"); say(r.order(6), "*verbeugt sich formvollendet, küsst erst deine Knöchel und dann, ganz und gar nicht höfisch, die Innenseite deines Handgelenks* So macht man das. Jedenfalls bei mir.")
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, l))) } }
    @org.robolectric.annotation.Config(qualifiers = "w360dp-h640dp-night-xhdpi")
    @Test fun ageSpotReignTheirs() = screen("50u_reign_theirs", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val r = app.velthar.game.Reign; val o = app.velthar.game.Owe; val at = System.currentTimeMillis() - 60_000L; val l = mutableListOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*", time = at), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name, time = at + 1)); fun say(x: String, a: String) { l += app.velthar.data.ChatMessage("user", x, time = at + l.size); l += app.velthar.data.ChatMessage("assistant", a, speaker = c.name, time = at + l.size) }
        say(o.keep(3), "*zerreißt den Zettel und zündet eine Kerze an* " + r.THEIRS[r.state(l + app.velthar.data.ChatMessage("user", o.keep(3), time = at + 2))!!.next!!].says)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, l))) } }
    @Test fun ageSpotReignOver() = screen("50v_reign_over", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val r = app.velthar.game.Reign; val o = app.velthar.game.Owe; val at = System.currentTimeMillis() - 60_000L; val l = mutableListOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*", time = at), app.velthar.data.ChatMessage("assistant", "*küsst dich zurück, langsam* Das hat gedauert.", speaker = c.name, time = at + 1)); fun say(x: String, a: String) { l += app.velthar.data.ChatMessage("user", x, time = at + l.size); l += app.velthar.data.ChatMessage("assistant", a, speaker = c.name, time = at + l.size) }
        say(o.call(3), "*verbeugt sich*"); for (i in listOf(6, 1, 0, 3)) say(r.order(i), "*pustet die Kerze aus* Die Stunde ist um. Schade eigentlich.")
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, l))) } }
    @Test fun ageSpotNoteDue() = screen("50s_note_due", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val b = app.velthar.game.Owe; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, owed = listOf("5\t<1")) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir und küsse dich.*"), app.velthar.data.ChatMessage("assistant", b.collect("*löst sich von dir, greift in die Tasche und streicht einen oft gefalteten Zettel glatt* Kommt dir die Handschrift bekannt vor?", app.velthar.game.Owe.Note(5, 1, 0, true)), speaker = c.name))))) } }
    @Test fun ageSpotRematch() = screen("50f_rematch", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val at = System.currentTimeMillis() - 14 * 3_600_000L; val now = System.currentTimeMillis(); vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, nights = listOf(app.velthar.data.Night(at, "auf dem Aussichtsturm")), holds = listOf("$at/+")) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "Guten Morgen! Was steht heute bei dir an?", time = now - 9), app.velthar.data.ChatMessage("assistant", "*rührt in ihrem Tee, ohne aufzusehen* Drei Inschriften, ein Streit mit dem Archivar. Und nur damit das klar ist: Gestern habe ich mit Absicht verloren. Ich verlange Revanche.", speaker = c.name, time = now - 5))))) } }
    @Test fun ageSpotEvening() { val at = 1_700_000_000_000L
        screen("50a_evening", { vm -> ChronicleScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}, {}) }) { vm -> settle(vm, "velthar"); vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.isPlayer) it else it.copy(affection = 82, holds = listOf("${at - 90_000}/+w"), candid = listOf("${at - 90_000}\t<1\tDass du nie wegsiehst.", "${at - 90_000}\t>2\t", "${at - 90_000}\t<3\tDass ich bleiben will."), nights = listOf(app.velthar.data.Night(at, "auf dem Aussichtsturm", "Sag nichts Kluges. Das ist mein Teil."))) }) } }
        compose.mainClock.autoAdvance = true; compose.onRoot().performTouchInput { swipeUp() }; compose.waitForIdle(); compose.onRoot().captureRoboImage("build/outputs/roborazzi/50a_evening.png"); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("zuerst geküsst und verloren", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageSpotTrace() { val t = app.velthar.game.Trace; var word = ""
        fun set(vm: AppViewModel, more: List<String>) { settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, x: String) = app.velthar.data.ChatMessage(r, x, speaker = if (r == "user") "" else c.name)
            val l = listOf(m("user", "*Ich setze mich zu dir und küsse dich.*"), m("assistant", "*küsst dich zurück, langsam* Das hat gedauert."), m("user", t.start()), m("assistant", "*setzt die Fingerspitze zwischen deinen Schulterblättern an und zieht den ersten Strich* Halt still. Wer zappelt, bekommt es zweimal.")); word = t.state(l, c)!!.word
            val all = l + more.flatMap { listOf(m("user", it), m("assistant", "*zuckt zusammen und lacht* Nuss? Du schreibst mir Nuss auf den Rücken? Hast du Hunger?")) }; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, all))) } }
        compose.mainClock.autoAdvance = false; screen("49v_trace", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> set(vm, emptyList()) }
        compose.mainClock.autoAdvance = false; compose.onNode(androidx.compose.ui.test.hasText("Noch mal spüren") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.mainClock.advanceTimeBy(1_900); compose.onRoot().captureRoboImage("build/outputs/roborazzi/49v_trace_mid.png")
        compose.mainClock.autoAdvance = true; compose.onAllNodes(androidx.compose.ui.test.hasText(word) and androidx.compose.ui.test.hasClickAction())[0].performClick(); compose.waitForIdle(); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("letzten Strich", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test @org.robolectric.annotation.Config(qualifiers = "w360dp-h640dp-night-xhdpi") fun ageSpotPair() = screen("49w_pair", { vm -> val c = vm.profile.characters.first { !it.isPlayer }.copy(affection = 80, spotKnown = true, holds = listOf("1/+w", "2/-", "3/+"), nights = listOf(app.velthar.data.Night(5, "Turm"))); androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { PairSheet(spotWays(c, {}) {}) {} } }) { vm -> settle(vm, "velthar") }
    @Test @org.robolectric.annotation.Config(qualifiers = "w360dp-h640dp-night-xhdpi") fun ageSpotOrders() = screen("50y_own_orders", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(16.dp)) { OrderSlips("Erishti", app.velthar.data.OwnOrders(listOf("Bleib stehen"), listOf("Sag mir, was du gerade denkst", "Lies mir vor, bis ich dich unterbreche")), true) {} } }) { vm -> settle(vm, "velthar") }
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h891dp-night-xhdpi") fun ageSpotNotes() = screen("50q_notes", { vm -> val c = vm.profile.characters.first { !it.isPlayer }.copy(affection = 80, spotKnown = true, owed = listOf("1798200000000\t1", "1798600000000\t5", "1798500000000\t<3"), holds = listOf("1/+w", "2/-", "3/+"), nights = listOf(app.velthar.data.Night(5, "Turm"))); androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { PairSheet(spotWays(c, {}) {}) {} } }) { vm -> settle(vm, "velthar") }
    @Test @org.robolectric.annotation.Config(qualifiers = "w360dp-h640dp-night-xhdpi") fun ageSpotNotesSmall() = screen("50r_notes_small", { vm -> val c = vm.profile.characters.first { !it.isPlayer }.copy(affection = 80, spotKnown = true, owed = listOf("1798200000000\t1", "1798600000000\t5", "1798500000000\t<3"), holds = listOf("1/+w", "2/-", "3/+"), nights = listOf(app.velthar.data.Night(5, "Turm"))); androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { PairSheet(spotWays(c, {}) {}) {} } }) { vm -> settle(vm, "velthar") }
    @Test @org.robolectric.annotation.Config(qualifiers = "w360dp-h640dp-night-xhdpi") fun ageSpotCandor() { val h = app.velthar.game.Candor
        screen("49y_candor", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, t: String) = app.velthar.data.ChatMessage(r, t, speaker = if (r == "user") "" else c.name)
            val l = listOf(m("user", "*Ich setze mich zu dir und küsse dich.*"), m("assistant", "*küsst dich zurück, langsam* Das hat gedauert."), m("user", h.start())); val q = h.state(l, c)!!.q.text
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, l + m("assistant", "*zeichnet mit dem Daumen kleine Kreise in deine Handfläche* Gut. Aber wehe, du schwindelst. $q")))) } }
            compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Ehrlich antworten") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Ehrlich:", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageSpotOffered() { screen("49z_offered", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, t: String) = app.velthar.data.ChatMessage(r, t, speaker = if (r == "user") "" else c.name)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", "*Ich küsse dich.*"), m("assistant", "*küsst dich zurück, langsam* Das hat gedauert."), m("user", "*Ich küsse dich noch einmal.*"), m("assistant", "*legt dir einen Finger auf die Lippen und sieht dich an, als stündest du in einer Fußnote, die niemand außer ihr gefunden hat* Warte. Erst will ich etwas wissen. Wahrheit oder Kuss?"))))) } }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Einverstanden") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Du fragst zuerst", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageSpotAsked() { val h = app.velthar.game.Candor; screen("49y_asked", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; fun m(r: String, t: String) = app.velthar.data.ChatMessage(r, t, speaker = if (r == "user") "" else c.name)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", h.start()), m("assistant", "*rückt näher* Was an mir macht dich nervös?"), m("user", h.honest() + "Dass du nie wegsiehst."), m("assistant", "*sieht nicht weg, natürlich nicht, aber die Ohren werden rot* Das hat noch niemand gemerkt. Jetzt du. Frag mich was."))))) } } }
    @Test fun ageSpotRoadRematch() = screen("49v_road_rematch", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, end = false); val st = vm.story("s2")!!; val c = st.companionIds.mapNotNull(vm::character).first { !it.isPlayer }; val n = c.name.callName(); vm.deleteStory("s2"); val at = System.currentTimeMillis() - 3_600_000L
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, nights = listOf(app.velthar.data.Night(at, "Hütte", why = app.velthar.game.Nights.book(st.title))), holds = listOf("$at/+")) else it }) }
        fun m(r: String, x: String, i: Int) = app.velthar.data.ChatMessage(r, x, time = at + i)
        vm.createStory(st.copy(companionIds = listOf(c.id), messages = listOf(m("user", "Ich küsse $n.", 0), m("assistant", "$n küsst dich zurück.", 1)) + (1..6).flatMap { listOf(m("user", "Wir gehen weiter.", 2 * it), m("assistant", "$n stapft voraus. Der Weg steigt an.", 2 * it + 1)) } + m("user", "Ich prüfe das erste Brett der Brücke.", 20) + m("assistant", "Das Brett ächzt, aber es trägt. Tief unter dir schäumt der Fluss. $n steht schon auf der anderen Seite und klopft sich den Staub vom Ärmel. „Und übrigens“, ruft $n herüber, „neulich in der Hütte habe ich mit Absicht verloren. Ich will eine Revanche.“", 21))) }
    @Test fun ageSpotRoadDare() { var who = ""
        screen("49u_road_dare", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, end = false); val st = vm.story("s2")!!; val c = st.companionIds.mapNotNull(vm::character).first { !it.isPlayer }; val n = c.name.callName(); who = n; vm.deleteStory("s2")
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }) }
            fun m(r: String, x: String) = app.velthar.data.ChatMessage(r, x)
            vm.createStory(st.copy(companionIds = listOf(c.id), messages = listOf(m("user", "Ich setze mich neben $n und küsse $n."), m("assistant", "$n küsst dich zurück. Der Regen trommelt auf das Dach der Hütte."), m("user", "Ich küsse $n noch einmal."), m("assistant", "$n bricht den Kuss ab und bleibt so nah, dass du den Atem auf den Lippen spürst. Im Kamin fällt ein Scheit in sich zusammen. „Wer zuerst küsst, verliert“, sagt $n und lächelt.")))) }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Angenommen") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Du verlierst.", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageSpotRoad() = spotRoad("49p_spot_road")
    private fun spotRoad(name: String) { val s = app.velthar.game.Spot; var free = s.ALL.first()
        screen(name, { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, end = false); val st = vm.story("s2")!!; val c = st.companionIds.mapNotNull(vm::character).let { l -> app.velthar.game.Nights.withWhom(l.filter { !it.isPlayer }.take(1), l.first { !it.isPlayer }.name) ?: l.first { !it.isPlayer } }; val n = c.name.callName(); vm.deleteStory("s2"); val far = s.ALL.first { s.heat(c, it) == app.velthar.game.Spot.Heat.COLD }; val hot = s.ALL.first { s.heat(c, it) == app.velthar.game.Spot.Heat.HOT }; free = s.ALL.first { it != far && it != hot }
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }) }
            fun m(r: String, x: String) = app.velthar.data.ChatMessage(r, x)
            vm.createStory(st.copy(companionIds = listOf(c.id), messages = listOf(m("user", "Ich setze mich neben $n und küsse $n."), m("assistant", "$n küsst dich zurück. Der Regen trommelt auf das Dach der Hütte."), m("user", s.tale(s.line(far, true), n)), m("assistant", "$n lacht leise. „Kalt“, sagt $n und legt Holz nach."), m("user", s.tale(s.line(hot, false), n)), m("assistant", "$n verstummt mitten im Satz und hält sich an deinem Ärmel fest. „Heiß“, sagt $n, leiser als gewollt. Draußen rollt der Donner davon.")))) }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText(free.name) and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle(); assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText(free.where, substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @org.robolectric.annotation.Config(qualifiers = "w360dp-h640dp-night-xhdpi") @Test fun ageSpotRoadSmall() = spotRoad("49q_spot_road_small")
    @Test fun ageCondition() { screen("49i_condition", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; vm.hourSet = 20
            vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, tryst = app.velthar.data.Plan(java.time.LocalDate.now().toEpochDay(), "Heute Abend bei dir?", tries = 1, wear = "bow")) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "*Ich klopfe an deine Tür.* Da bin ich."), app.velthar.data.ChatMessage("assistant", "*zupft an der einen Schleife, die alles zusammenhält* Ich habe meinen Teil gehalten. Und du? Ich hatte ausdrücklich gesagt: das graue Hemd, und kein Halstuch.", speaker = c.name))))) } }
        compose.mainClock.autoAdvance = true; compose.onNode(androidx.compose.ui.test.hasText("Nicht ganz") and androidx.compose.ui.test.hasClickAction()).performClick(); compose.waitForIdle()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Also, fast", substring = true)).fetchSemanticsNodes().isNotEmpty()) }
    @Test fun ageHand() = screen("49c_hand", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; vm.hourSet = 20; fun m(r: String, s: String) = app.velthar.data.ChatMessage(r, s, speaker = if (r == "user") "" else c.name)
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80, tryst = app.velthar.data.Plan(java.time.LocalDate.now().toEpochDay(), "Heute Abend bei dir?", tries = 1, bring = listOf("Kerzen", "Massageöl", "Kirschen"), wear = "light")) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(m("user", "*Ich klopfe an deine Tür.*"), m("assistant", "Du bist pünktlich, das ist fast verdächtig. Komm rein. Und was versteckst du da unter dem Mantel?"))))) } }
    @Test fun agePrep() = screen("49b_prep", { _ -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Column(Modifier.padding(top = 40.dp)) { val t = app.velthar.data.Plan(1, "Heute Abend bei dir?", bring = listOf("Kerzen", "Kirschen"))
        TrystBar("Verabredet: heute Abend", t, app.velthar.game.Tryst.preps(app.velthar.data.Profile(grownUp = 1, filters = app.velthar.data.Filters(romance = 3)), app.velthar.data.Character(name = "Erishti", affection = 80)), "Erishti", open = true, onPrep = {}) {}; HandBar(t.bring + "Ein Seidentuch", emptyMap()) {} } } })
    @Test fun ageStoryCues() = screen("48z_story_cues", { vm -> PlayScreen(vm, "s9") {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }) }
        fun you(t: String) = app.velthar.data.ChatMessage("user", t, time = 0)
        fun told(t: String) = app.velthar.data.ChatMessage("assistant", t, time = 0)
        vm.createStory(app.velthar.data.Story(id = "s9", title = "Ein Stuhl für zwei", companionIds = listOf(c.id), messages = listOf(told("Der Lesesaal ist leer bis auf euch."), you("Ich küsse sie."), told("Sie küsst dich zurück, das Buch noch in der Hand."), you("Ich küsse sie noch einmal, langsamer."), told("Diesmal legt sie das Buch weg. „Seite zwölf“, murmelt sie an deinen Lippen. „Merk sie dir.“")), options = listOf("Ich merke mir gar nichts mehr.", "Ich frage, was auf Seite dreizehn steht."))); vm.steering["s9"] = "slow" }
    @Test fun ageStorySofar() = screen("48ax_story_so_far", { vm -> PlayScreen(vm, "s9") {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val n = c.name.substringBefore(' '); vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 80) else it }) }
        fun you(t: String) = app.velthar.data.ChatMessage("user", t, time = 0)
        fun told(t: String) = app.velthar.data.ChatMessage("assistant", t, time = 0)
        vm.createStory(app.velthar.data.Story(id = "s9", title = "Ein Stuhl für zwei", companionIds = listOf(c.id), messages = listOf(told("Der Lesesaal ist leer bis auf euch. $n streift ihren nassen Mantel ab."), you("Ich ziehe die Stiefel aus und küsse sie."), told("$n küsst dich zurück, das Buch noch in der Hand."), you("Ich lösche die Lampe und küsse sie noch einmal."), told("Diesmal legt $n das Buch weg. „Seite zwölf“, murmelt sie an deinen Lippen. „Merk sie dir.“")), options = listOf("Ich merke mir gar nichts mehr.", "Ich frage, was auf Seite dreizehn steht."))) }
    @Test fun agePlayBar() = screen("48v_play_bar", { _ -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Column(Modifier.padding(top = 40.dp)) { val d = app.velthar.game.Dates.PLAYS.first { it.id == "captains" }; PlayBar(d, null, emptyMap(), {}) {}; PlayBar(null, d, mapOf("Kräftemessen" to true, "Rollenspiel" to false), {}) {} } } })
    @Test fun agePlayTasting() = ageDate("48s_play_tasting", 12, true)
    @Test fun agePlayCourt() = ageDate("48t_play_court", 13, true)
    @Test fun agePlayWhisper() = ageDate("48u_play_whisper", 14, true)
    private fun ageMorning(name: String, asked: Boolean) { var id = ""; screen(name, { vm -> ChatScreen(vm, id, {}, {}) }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; id = c.id; val now = System.currentTimeMillis(); val d = app.velthar.game.Dreams
        val s = d.story(c, "velthar", emptyList(), warm = true).copy(ending = app.velthar.data.Ending(tr("Wach", "Awake"), "…", time = now - 3_600_000L)); fun m(r: String, t: String, i: Int) = app.velthar.data.ChatMessage(r, t, speaker = if (r == "user") null else c.name, time = now - 60_000L * (10 - i))
        val l = listOf(m("assistant", d.nudge(s), 1)) + if (asked) listOf(m("user", d.ask(), 2), m("assistant", tr("*Sie rührt sehr lange in ihrem Tee.* Alles ist ein großes Wort. Es kam ein Spiegel darin vor. Und du standst zu nah.", "*She stirs her tea for a very long time.* Everything is a big word. There was a mirror in it. And you stood too close."), 3)) else emptyList()
        vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), stories = p.stories + s, characters = p.characters.map { if (it.id == c.id) it.copy(affection = 82, nextNudge = "") else it }, chats = p.chats.filter { it.characterId != c.id } + app.velthar.data.PrivateChat(c.id, l)) } } }
    @Test fun ageMorningAsk() = ageMorning("48al_morning_ask", false)
    @Test fun ageMorningOn() = ageMorning("48al_morning_on", true)
    @Test fun ageDialects() = screen("48an_dialects", { _ -> androidx.compose.foundation.layout.Column(Modifier.padding(16.dp).padding(top = 30.dp)) { DialectPicker(if (app.velthar.data.Lang.en) "scots" else "berlin", 1) { _, _ -> } } })
    @Test fun agePlayDance() = ageDate("48ak_dance", 19, true)
    @Test fun agePlayWager() = ageDate("48ak_wager", 20, true)
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h900dp-night-xhdpi") fun journalSettled() = screen("21p_settled", { vm -> StoryJournal(vm, vm.story("s3")!!, {}, {}) {} }) { vm -> met(vm); vm.createStory(vm.story("s2")!!.copy(id = "s3", ending = null, ended = false, companionIds = emptyList(), state = app.velthar.data.GameState(location = "Graufurt, am Bach", time = "Tag 3, 09:10",
        settled = listOf("Müller Harn ist tot, erschlagen in seiner Mühle", "Die Mühle am Bach ist abgebrannt", "Die drei entführten Kinder sind gerettet und wieder bei Schulzin Mera")))) }
    @Test fun agePlayVampire() = ageDate("48ao_vampire", 23, true)
    @Test fun agePlayPact() = ageDate("48ao_pact", 24, true)
    @Test fun agePlayWall() = ageDate("48ao_wall", 26, true)
    @Test fun agePlayDiceOwn() = ageDate("48af_dice_own", 2, true)
    @Test fun agePlayDice() = ageDate("48af_play_dice", 2, true)
    @Test fun ageDiceChat() = screen("48ag_dice_chat", { vm -> ChatScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}) {} }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val d = app.velthar.game.Dates.PLAYS.first { it.id == "dice" }; vm.updateProfile { p -> p.copy(grownUp = 1, filters = p.filters.copy(fsk = 18, romance = 3), characters = p.characters.map { if (it.id == c.id) it.copy(affection = 85) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", d.ask + " " + app.velthar.game.Dice.said(app.velthar.game.Dice.Throw(tr("warmer Atem", "warm breath"), tr("Nacken", "nape of the neck"))), quote = d.title), app.velthar.data.ChatMessage("assistant", tr("*streicht dir das Haar zur Seite, sehr sachlich, und atmet einmal aus* Das zählt. Jetzt ich. *lässt die Würfel fallen* Küssen. Handgelenk. Ich habe nicht geschummelt, du darfst nachsehen.", "*brushes your hair aside, quite matter-of-fact, and breathes out once* That counts. My turn. *drops the dice* Kiss. Wrist. I didn't cheat, you may check."), speaker = c.name))))) } }
    @Test fun agePlayJar() = ageDate("48y_play_jar", 1, true)
    @Test fun agePlayDare() = ageDate("48q_play_dare", 0, true)
    @Test fun ageLetterBox() = screen("48ae_letter_box", { vm -> ChronicleScreen(vm, vm.profile.characters.first { !it.isPlayer }.id, {}, {}) }) { vm -> settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; val d = 1_700_000_000_000L; fun w(k: String, t: String, s: String, by: String, day: Int, mine: Boolean = false) = app.velthar.data.ChatMessage(if (mine) "user" else "assistant", "x", time = d + day * 86_400_000L, paper = app.velthar.data.Written(k, t, s, by))
        vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(affection = 82) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(w("Brief", tr("An Tay", "To Tay"), tr("Behalt den Zettel, wenn du ihn so gern unter deinem Kissen hast. Aber schreib nächstes Mal ohne Erpressung.", "Keep the note if you like it under your pillow that much. But no blackmail next time."), "Erishti", 0), w("Brief", tr("An Erishti", "To Erishti"), tr("Ich habe es zweimal gelesen. Beim zweiten Mal war mir warm.", "I read it twice. The second time I got warm."), "Tay", 2, true), w("Notiz", tr("Auf dem Kissen", "On the pillow"), tr("Du redest im Schlaf. Ich habe mitgeschrieben.", "You talk in your sleep. I took notes."), "Erishti", 3))))) } }
    @Test fun ageLetterBack() = screen("48ad_letter_back", { _ -> LetterDesk("Erishti", "Tay", app.velthar.game.Embers.REPLIES[2], {}, app.velthar.game.Embers.REPLIES) {} })
    @Test fun ageLetterYours() = screen("48ah_letter_yours", { _ -> val c = app.velthar.data.Templates.companion("ysolde")!!.toCharacter().copy(affection = 82, nights = listOf(app.velthar.data.Night(5, tr("auf dem Aussichtsturm", "on the lookout"), tr("Sag nichts Kluges. Das ist mein Teil.", "Say nothing clever. That is my part.")))); val l = app.velthar.game.Embers.starts(app.velthar.data.Profile(grownUp = 1, filters = app.velthar.data.Filters(fsk = 18, romance = 3, likes = mapOf("Flüstern" to true))), c, emptyList(), 1); LetterDesk("Erishti", "Tay", l[0], {}, l) {} })
    @Test fun ageLetter() = screen("48r_letter", { _ -> LetterDesk("Erishti", "Tay", app.velthar.game.Embers.OPENINGS[1], {}, app.velthar.game.Embers.OPENINGS) {} })
    @Test fun agePlaySpouses() = ageDate("48m_play_spouses", 10, true)
    @Test fun agePlayOwnKept() = ageDate("48o_play_own_kept", app.velthar.game.Dates.PLAYS.size, true)
    @Test fun agePlayOwnChange() = ageDate("48o_play_own_change", -2, true)
    @Test fun agePlayOwn() = ageDate("48l_play_own", -1, true)
    @Test fun ageDateMarket() = ageDate("48f_date_market", 0)
    @Test fun ageDateStars() = ageDate("48g_date_stars", 3)
    @Test fun ageDateTrain() = ageDate("48am_date_train", app.velthar.game.Dates.ALL.indexOfFirst { it.id == "train" })
    @Test fun ageDateSnowed() = ageDate("48an_date_snowed", app.velthar.game.Dates.ALL.indexOfFirst { it.id == "snowed" })
    @Test fun ageDateBath() = ageDate("48h_date_bath", 7)
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class) @Test fun ageCovers() = screen("48d_covers", { vm -> androidx.compose.foundation.layout.FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { app.velthar.data.Templates.STORIES.filter { it.adult && it.id != "carmesin" }.forEach { SmallBook(it.title, viewOf(it), it.emoji, 110.dp) } } })
    @Test fun ageAsked() = screen("48a_age", { vm -> AgePopup(vm) }) { vm -> vm.updateProfile { it.copy(grownUp = 0) } }
    @Test fun ageLimits() = screen("48b_limits", { vm -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) { AgeAndRomance(vm, androidx.compose.material3.MaterialTheme.typography.titleMedium) } } }) { vm -> vm.updateProfile { it.copy(grownUp = 1, filters = it.filters.copy(fsk = 18, romance = 3)) } }
    @Test fun ageNewTales() = screen("48aj_new_tales", { vm -> androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = 16.dp, vertical = 48.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) { app.velthar.data.Templates.STORIES.filter { it.id in listOf("koje", "aufzug", "zehnterherbst", "verhoer") }.forEach { t -> androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { SmallBook(t.title, viewOf(t), t.emoji, 118.dp)
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) { androidx.compose.material3.Text(t.title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge); androidx.compose.material3.Text(t.hook, maxLines = 6, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium) } } } } })
    @Test fun ageExplicit() = screen("48c_explicit", { vm -> androidx.compose.material3.Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) { AgeAndRomance(vm, androidx.compose.material3.MaterialTheme.typography.titleMedium) } } }) { vm -> vm.updateSettings { it.copy(pinHash = "x", adultCode = "K7Q2XM") }; vm.updateProfile { it.copy(grownUp = 1, filters = it.filters.copy(fsk = 18, romance = 4)) } }
    private fun parley(vm: AppViewModel, room: String = "all", end: Boolean = false) { settle(vm, "velthar"); val e = app.velthar.game.Embassies; val now = 1_700_000_000_000L; fun mark(n: Int) = app.velthar.game.Embassies.Mark(n, false)
        val mate = vm.wolfFolk().first { it.fromTemplate == "pim" }; val (x, y) = listOf("wahrstadt", "liedmark").map { app.velthar.game.Cities.of(it)!! }; vm.openParley(app.velthar.game.Embassies.Letter("glocke", e.envoy(x, 1, now)!!, e.envoy(y, 2, now)!!, 9L), mate.id); var g = vm.profile.parley!!
        fun s(who: String, text: String) = app.velthar.data.ParleySaid(g.room, who, text)
        g = e.talked(g, mark(3), tr("Wer läutet die Glocke eigentlich bei euch?", "Who actually rings the bell in your town?"), listOf(s("a", tr("*rückt seinen Stuhl gerade* Das ist eine unangenehm gute Frage.", "*straightens the chair* That is an awkwardly good question.")), s("mate", tr("Er mag den Stuhl. Pim auch.", "That one likes the chair. So does Pim."))))
        g = e.talked(g, mark(2), tr("Und wem würde sie am meisten fehlen?", "And who would miss it most?"), listOf(s("a", tr("Der alten Glöcknerin. Sie hört sonst nichts mehr. Das habe ich nicht gesagt. Doch, habe ich.", "The old bell-ringer. She hears nothing else any more. I did not say that. Yes, I did."))))
        g = g.copy(room = "b"); g = e.talked(g, mark(3), tr("Was ist passiert, als sie weg war?", "What happened while it was away?"), listOf(s("b", tr("Nebel ist passiert.", "Fog happened.")))); g = e.talked(g, mark(3), tr("Sind alle zurückgekommen?", "Did everybody come back?"), listOf(s("b", tr("*summt, damit es kein Lied wird* Diesmal.", "*hums, to keep it from becoming a song* This time."))))
        g = g.copy(room = "all"); g = e.talked(g, mark(2), tr("Ihr wollt beide, dass jemand sie hört. Fangen wir da an.", "You both want somebody to hear it. Let's start there."), listOf(s("a", tr("Jemand. Ja. Das Wort gefällt mir.", "Somebody. Yes. I like that word.")), s("b", tr("Mir auch. *sieht zum ersten Mal hinüber*", "So do I. *looks across for the first time*")))).copy(room = room)
        if (end) { val w = e.weights(g, "a"); g = g.copy(deal = listOf(3) + w.drop(1).map { 2 - it }); g = e.offered(g).let { it.copy(scene = e.plain(it) + app.velthar.data.TalkLine("mate", tr("Pim hat auch unterschrieben. Mit Marmelade.", "Pim signed, too. With jam."))) } }; vm.updateProfile { it.copy(parley = g) } }
    @Test fun parleyLetters() = screen("47a_parley_letters", { vm -> EmbassyScreen(vm) {} }) { vm -> settle(vm, "velthar") }
    @Test fun parleyTable() = try { allThere = true; street("99p_parley_table", 0.35f, { parley(it) }, 0.8f) { vm -> EmbassyScreen(vm) {} } } finally { allThere = false }
    @Test fun parleyAlone() = try { allThere = true; street("99q_parley_alone", 0.35f, { parley(it, "a") }, 0.8f) { vm -> EmbassyScreen(vm) {} } } finally { allThere = false }
    @Test fun parleyDraft() = screen("47b_parley_draft", { vm -> androidx.compose.material3.Surface { Draft(vm, vm.profile.parley!!) {} } }) { vm -> parley(vm) }
    @Test fun parleySigned() = screen("47c_parley_signed", { vm -> EmbassyScreen(vm) {} }) { vm -> parley(vm, end = true) }
    private fun parleyFilm(name: String, shot: Int): Unit = try { filmAt = shot; street(name, 0.35f, setup = { parley(it, end = true) }) { vm -> TreatyFilm(vm, vm.profile.parley!!) {} } } finally { filmAt = null }
    @Test fun parleyFilmMe() = parleyFilm("99r_film_parley_me", 1)
    @Test fun parleyFilmA() = parleyFilm("99r_film_parley", 2)
    @Test fun parleyFilmB() = parleyFilm("99r_film_parley_b", 4)
    private fun inCourt(vm: AppViewModel, end: Boolean = false) { settle(vm, "velthar"); val e = app.velthar.game.Trials; val pim = vm.wolfFolk().first { it.fromTemplate == "pim" }; assertTrue(vm.openTrial("torte", "", pim.id, true, 11L)); var g = vm.profile.trial!!; val (likes, hates) = e.taste(g, 0)
        fun s(who: String, text: String, ex: Int? = null) = app.velthar.data.TrialSaid(who, text, ex)
        g = e.pleaded(g, app.velthar.game.Trials.Mark(likes, 3), s("me", tr("Hohes Gericht, schaut euch Pim an. In diesen Bauch passen keine drei Stockwerke. Höchstens das Erdgeschoss.", "Your honour, look at Pim. Three tiers do not fit into that belly. The ground floor at most.")), listOf(s(g.other, tr("*klopft auf den Tisch* Und wo ist dann der Rest? Torten gehen nicht zu Fuß.", "*raps on the desk* Then where is the rest? Cakes do not walk.")), s(g.jury[0], tr("Das mit dem Erdgeschoss war gut.", "The ground floor bit was good."))))
        g = e.pleaded(g, app.velthar.game.Trials.Mark(hates, 2), s("me", tr("Und diese Gabel? Pim isst mit den Händen. Seit immer.", "And this fork? Pim eats with both hands. Always has."), 0), listOf(s(g.accused, tr("Mit den Füßen auch, wenn es sein muss!", "With my feet, too, if need be!")), s(g.other, tr("*hält die Gabel ins Licht* Eine Gabel im Blumentopf. Wer versteckt so etwas, wenn nicht jemand, der sie nie benutzt?", "*holds the fork up to the light* A fork in a flowerpot. Who hides one there, if not somebody who never uses it?")), s(g.jury[1], tr("Hm. Die Gabel war sauber versteckt.", "Hm. The fork was neatly hidden."))))
        if (end) g = g.copy(round = 6, moods = listOf(3, -1, 2)).let { it.copy(won = e.wins(it)) }.let { it.copy(scene = e.plain(it) + app.velthar.data.TalkLine(it.accused, tr("*wischt sich Sahne von der Nase* Ich wusste, dass ich unschuldig bin.", "*wipes cream off the nose* I knew I was innocent."))) }; vm.updateProfile { it.copy(trial = g) } }
    @Test fun trialList() = screen("46a_trials", { vm -> TrialScreen(vm, emptyList()) {} }) { vm -> settle(vm, "velthar") }
    @Test fun trialSides() { screen("46b_trial_sides", { vm -> TrialScreen(vm, listOf("pim")) {} }) { vm -> settle(vm, "velthar") }; compose.mainClock.autoAdvance = true; compose.onNodeWithText(app.velthar.game.Charges.of("torte")!!.title).performScrollTo().performClick(); compose.waitForIdle(); compose.onNodeWithText(tr("Die Sitzung ist eröffnet", "Open the hearing")).assertExists(); compose.onRoot().captureRoboImage("build/outputs/roborazzi/46b_trial_sides.png") }
    @Test fun trialCourt() = try { allThere = true; street("99x_trial_court", 0.35f, { inCourt(it) }, 0.8f) { vm -> TrialScreen(vm, emptyList()) {} } } finally { allThere = false }
    @Test fun trialEnd() = screen("46c_trial_end", { vm -> TrialScreen(vm, emptyList()) {} }) { vm -> inCourt(vm, true) }
    private fun trialFilm(name: String, shot: Int): Unit = try { filmAt = shot; street(name, 0.35f, setup = { inCourt(it, true) }) { vm -> TrialFilm(vm, vm.profile.trial!!) {} } } finally { filmAt = null }
    @Test fun trialFilmJury() = trialFilm("99y_film_trial1", 2)
    @Test fun trialFilmJudge() = trialFilm("99z_film_trial2", 6)
    @Test fun caseFiles() = screen("45a_cases", { vm -> CaseScreen(vm, emptyList()) {} }) { vm -> settle(vm, "velthar") }
    @Test fun caseHouse() = screen("45b_case_house", { vm -> CaseScreen(vm, emptyList()) {} }) { vm -> onTheCase(vm) }
    @Test fun casePeople() = screen("45c_case_people", { vm -> CaseScreen(vm, emptyList()) {} }) { vm -> onTheCase(vm, 1) }
    @Test fun caseTalking() = screen("45d_case_talk", { vm -> CaseScreen(vm, emptyList()) {} }) { vm -> onTheCase(vm, 1, 0) }
    @Test fun caseBoard() = screen("45e_case_board", { vm -> CaseScreen(vm, emptyList()) {} }) { vm -> onTheCase(vm, 2) }
    private fun caseFilm(name: String, shot: Int): Unit = try { filmAt = shot; street(name, 1f, setup = { onTheCase(it, end = true) }) { vm -> CaseFilm(vm, vm.profile.case!!, walkAs(roomFor("Schankraum", "velthar"), "velthar")!!) {} } } finally { filmAt = null }
    @Test fun caseFilmAccused() = caseFilm("99r_film_case1", 1)
    @Test fun caseFilmAnswer() = caseFilm("99s_film_case2", 2)
    @Test fun caseEnd() = screen("45f_case_end", { vm -> CaseScreen(vm, emptyList()) {} }) { vm -> onTheCase(vm, end = true) }
    private fun askedAround(vm: AppViewModel) { settle(vm, "velthar"); val said = listOf("Wenn die Wahrheit nur dir hilft und sonst keinem. *dreht den Ring am Finger* Also meistens.", "Nie. Wer lügt, muss sich alles merken. Dafür bin ich zu müde.", "Kommt drauf an, wer fragt. Die Wache? Immer. Meine Großmutter? Versuch es und erzähl mir, wie es war.", "*hebt langsam eine Augenbraue* Warum? Was hast du angestellt?")
        vm.updateProfile { p -> p.copy(askedAll = listOf(app.velthar.data.AskedAll("Wann ist Lügen in Ordnung?", 1_790_000_000_000L, app.velthar.game.AskAll.folk(p).take(4).mapIndexed { i, c -> app.velthar.data.TalkLine(c.id, said[i]) }))) } }
    @Test fun askingAround() = screen("42a_ask_all", { vm -> AskAllScreen(vm, {}) {} }) { vm -> settle(vm, "velthar") }
    @Test fun askedThemAll() = screen("42b_asked_all", { vm -> AskAllScreen(vm, {}) {} }) { vm -> askedAround(vm) }
    @Test fun goOnTalkingAfterwards() { val vm = vm(); askedAround(vm); val a = vm.profile.askedAll.last(); val id = a.answers[1].who; val n = vm.chatFor(id).messages.size; vm.goOnWith(a.time, id); vm.goOnWith(a.time, id); assertEquals(n + 2, vm.chatFor(id).messages.size); assertEquals(a.answers[1].text, vm.chatFor(id).messages.last().text) }
    private fun dreaming(vm: AppViewModel): String { whispered(vm); val ys = vm.character(vm.story("s4")!!.asides.first().who)!!; val s = (0L..9L).map { app.velthar.game.Dreams.story(ys, "velthar", emptyList(), 1_790_000_000_000L + it * 86_400_000L) }.first { "Bibliothek" in it.title || "Library" in it.title }
        vm.createStory(s.copy(id = "sd", messages = listOf(app.velthar.data.ChatMessage("user", "(Starte die erste Szene.)"), app.velthar.data.ChatMessage("assistant", "Es schneit Buchstaben. Sie schmelzen auf deinem Ärmel zu halben Wörtern. Zwischen den Regalen steht Erishti und blättert in einem Buch, das nur aus Umschlag besteht.\n\n»Ich hatte hier eine Seite«, sagt Erishti. »Sie roch nach Regen.« Sie hält dir das leere Buch hin, als wäre das die normalste Sache der Welt.", place = app.velthar.data.Where(s.state.location, s.state.time, s.state.weather))), options = listOf("Ich halte die Hand auf und fange ein Wort.", "Ich frage Erishti, was auf der Seite stand.", "Ich lese den einzigen Satz im nächsten Buch.")))
        vm.updateProfile { p -> p.copy(stories = p.stories.filter { it.id == "sd" }) }; return "sd" }
    @Test fun inADream() = screen("41a_dream", { vm -> PlayScreen(vm, "sd") {} }) { vm -> dreaming(vm) }
    private fun dreamt(vm: AppViewModel, end: Boolean) { dreaming(vm); vm.updateProfile { p -> p.copy(stories = p.stories.map { s -> s.copy(state = s.state.copy(act = 3), messages = s.messages + (1..4).flatMap { listOf(app.velthar.data.ChatMessage("user", "Ich blättere weiter."), app.velthar.data.ChatMessage("assistant", "Hinter den Regalen wird es hell. Irgendwo klappert Geschirr, das nicht hierher gehört.", place = app.velthar.data.Where(s.state.location, s.state.time, s.state.weather))) },
        ending = if (end) app.velthar.data.Ending("Eine Seite, die nach Regen riecht", "Der Schnee hört auf, mitten im Wort. Erishti schließt das Buch, und das Licht von draußen geht durch sie hindurch wie durch Papier.\n\nDu wachst in deinem Bett auf. Auf der Decke liegt nichts. Nur dein Ärmel ist feucht, und das könnte auch vom Fenster kommen.", next = "In der nächsten Nacht steht das Buch wieder im Regal, und diesmal fehlt der Umschlag.") else null) }) } }
    @Test fun wakingUp() = screen("41e_dream_wake", { vm -> PlayScreen(vm, "sd") {} }) { vm -> dreamt(vm, false) }
    @Test fun awake() = screen("41f_awake", { vm -> androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(24.dp)) { val s = vm.story("sd")!!; EndPage(s, s.companionIds.mapNotNull(vm::character)); EndChoices(s.ending!!.next, true, {}) {} } }) { vm -> dreamt(vm, true) }
    @Test fun aDreamOnTheShelf() = screen("41g_dream_shelf", { vm -> androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(24.dp)) { val s = vm.story("sd")!!; GoOn(vm, s) {}; androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(24.dp)); SmallBook(s.title, viewOf(s), "🌙", 180.dp) } }) { vm -> dreaming(vm) }
    @Test fun insideADream() { withinAtOnce = true; try { street("41b_dream_inside", 1f, { dreaming(it) }) { vm -> PlayScreen(vm, "sd") {} } } finally { withinAtOnce = false } }
    @Test fun aDreamAsAFilm() = try { filmAt = 0; street("41c_dream_film", 0.9f, setup = { dreaming(it) }) { vm -> val s = vm.story("sd")!!; val m = s.messages.last(); Cutscene(vm, s, m, filmable(s, m)!!) {} } } finally { filmAt = null }
    @Test fun goodNightOpensADream(): Unit = try { app.velthar.game.Dreams.hourAtOnce = 23; var id = ""; screen("41d_dream_chat", { vm -> ChatScreen(vm, id, {}, {}) }) { vm -> id = atTheLake(vm); vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(id, listOf(app.velthar.data.ChatMessage("user", "Ich geh schlafen. Gute Nacht."), app.velthar.data.ChatMessage("assistant", "*zieht die Decke bis zum Kinn* Gute Nacht. Falls du von mir träumst: Ich war es nicht."))))) } }
        compose.onNodeWithText("Traum gehen", substring = true).assertExists(); Unit } finally { app.velthar.game.Dreams.hourAtOnce = null }
    @Test fun aQuietWord() = screen("21p_aside", { vm -> androidx.compose.foundation.layout.Column { androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(24.dp)); AsideTalk(vm, vm.story("s4")!!, "") } }) { vm -> whispered(vm) }
    /** A page as a film: the title, a face, two of them, the end. */
    private fun film(name: String, shot: Int) = try { filmAt = shot; street(name, 0.5f, setup = { vm -> whispered(vm); val s = vm.story("s4")!!; vm.deleteStory("s4"); vm.createStory(s.copy(messages = listOf(app.velthar.data.ChatMessage("assistant", tr("Nebel liegt auf der Brücke, und die Gänse schweigen. Hedda verschränkt die Arme. „Zoll ist Zoll“, sagt Hedda. „Zwei Kupfer, oder du schwimmst.“ „Dann schwimmen wir eben“, sagt Erishti und lacht. Niemand rührt sich.", "Mist lies on the bridge, and the geese are silent. Hedda folds her arms. “A toll is a toll,” says Hedda. “Two coppers, or you swim.” “Then we swim,” says Erishti and laughs. Nobody moves."), opens = app.velthar.data.ActOpening(2, tr("Der Preis der Brücke", "The price of the bridge")), place = app.velthar.data.Where("Brücke von Rabenfurt", "Abend", "Nebel"))))) }) { vm ->
        val s = vm.story("s4")!!; val m = s.messages.last(); Cutscene(vm, s, m, filmable(s, m)!!) {} } } finally { filmAt = null }
    @Test fun filmTitle() = film("99f_film0", 0)
    @Test fun filmFace() = film("99f_film3", 3)
    @Test fun filmLaugh() = film("99f_film5", 5)
    private fun worldFilm(name: String, shot: Int, world: String, title: String, place: app.velthar.data.Where, text: String, opens: app.velthar.data.ActOpening?) = try { filmAt = shot; street(name, 0.1f, setup = { vm -> whispered(vm); val s = vm.story("s4")!!; vm.deleteStory("s4"); vm.createStory(s.copy(worldId = world, title = title, messages = listOf(app.velthar.data.ChatMessage("assistant", text, opens = opens, place = place)))) }) { vm ->
        val s = vm.story("s4")!!; val m = s.messages.last(); Cutscene(vm, s, m, filmable(s, m)!!) {} } } finally { filmAt = null }
    @Test fun filmSunday() = worldFilm("99f_sunday", 0, "schleife", "Der ewige Sonntag", app.velthar.data.Where("Marktplatz", "Sonntag, 07:00", "klar"), "Glocken. Ein Hund bellt dreimal. „Guten Morgen“, sagt Erishti und runzelt die Stirn. „Haben wir uns schon einmal gesehen?“", app.velthar.data.ActOpening(0, sunday = 3))
    @Test fun filmTiny() = worldFilm("99f_tiny", 0, "winzig", "Expedition Küche", app.velthar.data.Where("Küche, unter dem Tisch", "Vormittag", ""), "Über euch hängt das Tischtuch wie ein Himmel. „Nicht bewegen“, sagt Erishti. „Sie hat uns gesehen.“ Weit hinten zuckt ein Ohr, so groß wie eine Tür.", null)
    @Test fun whatTheyWroteStandsInTheChat() { val vm = vm(); settle(vm, "velthar"); val c = vm.wolfFolk().first(); val now = System.currentTimeMillis(); val h = 3_600_000L; val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        fun set(ago: Long, nudge: String) = vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(nextNudge = nudge) else it }, chats = p.chats.filterNot { it.characterId == c.id } + app.velthar.data.PrivateChat(c.id, listOf(app.velthar.data.ChatMessage("user", "Bis später!", time = now - ago)))) }
        set(30 * h, "Ich hab dir was aufgehoben."); app.velthar.notify.Notify.keep(ctx, c.id, "Komm vorbei, wenn du kannst.", now - 5 * h); vm.greetOnReturn(c.id)
        val m = vm.chatFor(c.id).messages; assertEquals(listOf("Bis später!", "Ich hab dir was aufgehoben.", "Komm vorbei, wenn du kannst."), m.map { it.text }); assertEquals(m.map { it.time }.sorted(), m.map { it.time }); assertEquals("", vm.character(c.id)!!.nextNudge)
        vm.greetOnReturn(c.id); assertEquals("only once", 3, vm.chatFor(c.id).messages.size)
        set(h, "Noch zu früh."); vm.greetOnReturn(c.id); assertEquals(1, vm.chatFor(c.id).messages.size); assertEquals("Noch zu früh.", vm.character(c.id)!!.nextNudge)
        assertTrue(app.velthar.notify.Notify.companionNudge(app.velthar.data.Character(name = "Komma", kind = app.velthar.data.Kind.PET), "Tay Marz", 0).contains("Komma")); assertFalse(app.velthar.notify.Notify.companionNudge(c, "Tay Marz", 0).contains("Marz")) }
    @Test fun roomsElsewhere() = screen("40x_elsewhere", { _ -> androidx.compose.foundation.layout.Column { for ((r, w, n) in listOf(Triple(Room.BAKERY, "winzig", 0.1f), Triple(Room.GARDEN, "winzig", 0.1f), Triple(Room.GARDEN, "sternfahrt", 0.1f), Triple(Room.GARDEN, "sternfahrt", 1f), Triple(Room.BAKERY, "winzig", 1f)))
        RoomScene(r, listOf(Figure("x", "Brandt", "", Figure.Kind.COMPANION)), Modifier.width(400.dp).height(150.dp), seed = 7, world = w, night = n, names = false) } })
    @Test fun aGoodbyeEndsTheCall() { app.velthar.ui.street.streetStandIn = { _, _ -> }; callAtOnce = true; earStandIn = { heard -> heard("Okay, tschüss!") }; try { val vm = vm(); settle(vm, "velthar"); val c = vm.wolfFolk().first(); var open = true; compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { CallScreen(vm, c) { open = false } } } }; fun go(n: Int) = repeat(n) { compose.mainClock.advanceTimeBy(100); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        go(5); assertTrue(open); assertEquals(c.id, vm.onCall); compose.onNodeWithContentDescription("Sprechen").performClick(); go(12); assertTrue("they say goodbye first", open); go(60); assertFalse(open); assertTrue(vm.chatFor(c.id).messages.none { it.role == "user" && "tsch" in it.text }) } finally { app.velthar.ui.street.streetStandIn = null; earStandIn = null; callAtOnce = false }
        for (t in listOf("Tschüss", "gute Nacht, Erishti", "Okay, bis später!", "bye")) assertTrue(t, HandsFree.bye(t)); for (t in listOf("Bis morgen muss das fertig sein", "Gute Nacht sagt hier keiner mehr", "Schlaf ist wichtig")) assertFalse(t, HandsFree.bye(t)) }
    @Test fun roomsInTheCity() = screen("40z_city", { _ -> androidx.compose.foundation.layout.Column { for ((r, w, n) in listOf(Triple(Room.TAVERN, "halvern", 0.1f), Triple(Room.LIBRARY, "halvern", 1f), Triple(Room.CHAMBER, "neonia", 1f), Triple(Room.OFFICE, "neonia", 0.1f), Triple(Room.WORKSHOP, "halvern", 0.1f)))
        RoomScene(r, listOf(Figure("x", "Brandt", "", Figure.Kind.COMPANION)), Modifier.width(400.dp).height(150.dp), seed = 7 + r.ordinal, world = w, night = n, names = false) } })
    @Test fun skyShips() = screen("40w_skyships", { _ -> androidx.compose.foundation.layout.Column { for ((w, n) in listOf("bruchkante" to 0.05f, "bruchkante" to 0.5f, "himmelsgrund" to 0.95f, "velthar" to 0.1f)) RoomScene(Room.SHIP, listOf(Figure("x", "Dagny", "", Figure.Kind.COMPANION)), Modifier.width(400.dp).height(190.dp), seed = 9, world = w, night = n, names = false) } })
    @Test fun roomsAboard() = screen("40y_aboard", { _ -> androidx.compose.foundation.layout.Column { for ((r, n) in listOf(Room.WORKSHOP to 0.1f, Room.CHAMBER to 0.1f, Room.TAVERN to 1f, Room.LIBRARY to 0.1f, Room.SHOP to 1f))
        RoomScene(r, listOf(Figure("x", "Brandt", "", Figure.Kind.COMPANION)), Modifier.width(400.dp).height(150.dp), seed = 7 + r.ordinal, world = "sternfahrt", night = n, names = false) } })
    @Test fun tinyPage() = screen("21q_tiny_page", { vm -> PlayScreen(vm, "s2") {} }) { vm -> vm.updateSettings { it.copy(sceneBanner = true) }; worldTale(vm, "winzig", "Expedition Küche", listOf(app.velthar.data.ChatMessage("assistant", "Über euch hängt das Tischtuch wie ein Himmel. „Nicht bewegen“, flüstert Brandt.", time = 0)), app.velthar.data.GameState(location = "Küche, unter dem Tisch", time = "Vormittag", conflict = "Die Katze hat euch gesehen.")) }
    @Test fun filmNames() = screen("99g_names", { vm -> val s = vm.story("s2")!!; Names(s, "Tay", listOf("Erishti", "Varek")) {} }) { vm -> closed(vm) }
    @Test fun theEndComesAsAFilm() { app.velthar.ui.street.streetStandIn = { _, _ -> }; try { val vm = vm(); closed(vm, end = false); compose.mainClock.autoAdvance = false; val s = vm.story("s2")!!.let { it.copy(state = it.state.copy(location = "Brücke von Rabenfurt")) }; vm.updateProfile { p -> p.copy(stories = p.stories.map { if (it.id == "s2") s else it }) }
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { PlayScreen(vm, "s2") {} } } }; fun go(n: Int = 12) = repeat(n) { compose.mainClock.advanceTimeBy(100); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        go(); compose.onNodeWithText("Überspringen").assertDoesNotExist()
        vm.updateProfile { p -> p.copy(stories = p.stories.map { if (it.id == "s2") s.copy(ending = app.velthar.data.Ending("Die Gänse schweigen", "Der Nebel hob sich."), ended = true) else it }) }
        go(); compose.onNodeWithText("Überspringen").performClick(); go(); compose.onNodeWithText("Es spielten").assertExists(); compose.onNodeWithText("Zurück zum Buch").performClick(); go(); compose.onNodeWithText("Es spielten").assertDoesNotExist() } finally { app.velthar.ui.street.streetStandIn = null } }
    private fun atTheLake(vm: AppViewModel): String { val c = inTheLibrary(vm); val now = System.currentTimeMillis(); val at = app.velthar.data.Where("am alten Hafen", "Abend"); vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == c.id) it.copy(affection = 45, scene = "am alten Hafen", sceneAt = now) else it }, chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
        app.velthar.data.ChatMessage("user", "*Ich setze mich neben dich.* Erzählst du mir, warum du immer herkommst?", time = now - 60_000), app.velthar.data.ChatMessage("assistant", "*lächelt und schaut aufs Wasser* Weil hier niemand fragt. *zuckt mit den Schultern* Bis eben.", time = now - 50_000, place = at, milestone = "Erstes Geheimnis geteilt"))))) }; return c.id }
    private fun talkFilm(name: String, shot: Int) = try { filmAt = shot; var id = ""; street(name, 0.6f, setup = { vm -> id = atTheLake(vm) }) { vm -> val c = vm.character(id)!!; val m = vm.chatFor(id).messages.last(); TalkFilm(vm, c, m, talkPlace(c, m)!!, m.milestone) {} } } finally { filmAt = null }
    @Test fun filmTalkTitle() = talkFilm("99f_talk0", 0)
    @Test fun filmTalkSmile() = talkFilm("99f_talk3", 3)
    @Test fun aMilestoneComesAsAFilm() { app.velthar.ui.street.streetStandIn = { _, _ -> }; try { val vm = vm(); val id = atTheLake(vm); val all = vm.chatFor(id).messages; fun put(l: List<app.velthar.data.ChatMessage>) = vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(id, l))) }
        put(all.take(1)); compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { ChatScreen(vm, id, {}, {}) } } }; fun go(n: Int = 12) = repeat(n) { compose.mainClock.advanceTimeBy(100); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        go(); compose.onNodeWithText("Überspringen").assertDoesNotExist(); put(all); go(); compose.onNodeWithText("Überspringen").performClick(); go(); compose.onNodeWithText("Überspringen").assertDoesNotExist() } finally { app.velthar.ui.street.streetStandIn = null } }
    @Test fun aNewActComesAsAFilm() { app.velthar.ui.street.streetStandIn = { _, _ -> }; try { val vm = vm(); whispered(vm); compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { PlayScreen(vm, "s4") {} } } }; fun go(n: Int = 12) = repeat(n) { compose.mainClock.advanceTimeBy(100); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        go(); compose.onNodeWithText("Überspringen").assertDoesNotExist(); val s = vm.story("s4")!!
        vm.updateProfile { p -> p.copy(stories = p.stories.map { if (it.id == "s4") s.copy(messages = s.messages + app.velthar.data.ChatMessage("user", "Ich zahle.") + app.velthar.data.ChatMessage("assistant", "Hedda nimmt das Kupfer und tritt zur Seite. „Geht“, sagt Hedda.", opens = app.velthar.data.ActOpening(2, "Der Preis"), place = app.velthar.data.Where("Brücke von Rabenfurt", "Abend"))) else it }) }
        go(); compose.onNodeWithText("Überspringen").performClick(); go(); compose.onNodeWithText("Überspringen").assertDoesNotExist() } finally { app.velthar.ui.street.streetStandIn = null } }
    /** Inside the adventure, in third person. */
    private fun aboard(vm: AppViewModel) { met(vm); val old = vm.story("s2")!!; val two = listOf("ysolde", "harrik").map { t -> vm.profile.characters.firstOrNull { it.fromTemplate == t } ?: app.velthar.data.Templates.companion(t)!!.toCharacter().also(vm::saveCharacter) }
        vm.createStory(old.copy(id = "s8", title = tr("Wache auf der Morgenröte", "Watch on the Dawn"), worldId = "sternfahrt", ending = null, ended = false, companionIds = two.map { it.id }, lastPlayed = System.currentTimeMillis(), options = listOf(tr("Ich frage Tante nach dem Kurs des fremden Schiffs.", "I ask Auntie for the other ship's course."), tr("Ich wecke die Wache im Wohnring.", "I wake the watch in the living ring."), tr("Ich frage Erishti nach der Schleife am R.", "I ask Erishti about the loop on the R.")), state = app.velthar.data.GameState(tr("Brücke der Morgenröte", "Bridge of the Dawn"), tr("Tag 1, 03:07", "Day 1, 03:07"), tr("sternenklar", "starry"), npcs = mapOf("Ilse" to "Zählerin, sehr höflich")),
            messages = listOf(app.velthar.data.ChatMessage("assistant", tr("Draußen, dicht vor dem großen Fenster, hängt ein zweites Schiff. Es trägt euren Namen.\n\n»Da draußen ist nichts«, sagt Tante höflich.\n\nYsolde legt den Kopf schief. »Jemand hat die Lettern abgeschrieben, ohne die Schleife am R zu kennen«, sagt Erishti.\n\nMeister Merowech klopft die Pfeife aus. »Als ich jung war, hat man Schiffe gegrüßt«, brummt Merowech. Ilse schreibt schweigend eine Zahl auf.", "Outside, close to the big window, hangs a second ship. It bears your name.\n\n“There is nothing out there,” says Auntie politely.\n\nYsolde tilts her head. “Somebody copied the letters without knowing the loop on the R,” says Erishti.\n\nMaster Merowech knocks out his pipe. “When I was young, one greeted ships,” growls Merowech. Ilse writes down a number in silence."))))) }
    @Test fun insideTheAdventure() { withinAtOnce = true; try { street("98_story_inside", 1f, { aboard(it) }) { vm -> PlayScreen(vm, "s8") {} } } finally { withinAtOnce = false } }
    /** Animals of the register stand there as animals. */
    private fun amongWolves(vm: AppViewModel) { aboard(vm); val s = vm.story("s8")!!; vm.deleteStory("s8"); vm.createStory(s.copy(id = "s9", title = "Der Winterpass", worldId = "velthar", companionIds = s.companionIds.take(1), options = listOf("Ich lege das Brot langsam auf den Boden.", "Ich frage Ilse, wem der Wolf gehört.", "Ich gehe rückwärts, ohne zu rennen."), state = app.velthar.data.GameState("Wald am Winterpass", "Tag 2, Mittag", "klar", npcs = mapOf("Grauzahn" to "großer grauer Wolf mit einem Auge · Hunger · hinkt", "Ilse" to "Hirtin, barfuß · sucht ihre Ziege", "Mecker" to "störrische Ziege · will nach Hause · Glocke")),
        messages = listOf(app.velthar.data.ChatMessage("assistant", "Grauzahn steht zwischen den Stämmen und rührt sich nicht. Hinter ihm meckert Mecker, unversehrt und beleidigt.\n\n»Er hat sie nicht gerissen«, flüstert Ilse. »Er hat auf sie aufgepasst.«")))) }
    @Test fun whoSpeaksIsInThePicture() { val told = "Grauzahn steht still. Hinter ihm meckert Mecker.\n\n»Er hat aufgepasst«, flüstert Ilse."; val all = listOf("Grauzahn", "Ilse", "Mecker"); assertTrue("Ilse" in presentIn(told, all, emptyList())); assertEquals(3, presentIn(told, all, emptyList(), 5).size) }
    @Test fun aLetterInsideTheAdventure() { withinAtOnce = true; try { street("98l_letter_inside", 1f, { vm -> aboard(vm); val s = vm.story("s8")!!; vm.deleteStory("s8"); vm.createStory(s.copy(messages = s.messages.dropLast(1) + s.messages.last().copy(paper = papers[0]))) }) { vm -> PlayScreen(vm, "s8") {} } } finally { withinAtOnce = false } }
    @Test fun amongWolvesInside() { withinAtOnce = true; try { street("98w_story_wolf", 0f, { amongWolves(it) }) { vm -> PlayScreen(vm, "s9") {} } } finally { withinAtOnce = false } }
    @Test fun talkingInsideTheAdventure() { withinAtOnce = true; wordsAtOnce = "Woher kennt ihr die Schleife am R?"; try { street("98c_story_talk", 0.2f, { aboard(it) }) { vm -> PlayScreen(vm, "s8") {} } } finally { withinAtOnce = false; wordsAtOnce = null } }
    @Test fun theDoorIntoTheAdventure() = screen("98b_story_door", { vm -> PlayScreen(vm, "s8") {} }) { vm -> aboard(vm); vm.updateSettings { it.copy(sceneBanner = true) } }
    @Test fun aQuietWordOnThePage() = screen("21q_aside_page", { vm -> PlayScreen(vm, "s4") {} }) { vm -> whispered(vm) }
    @Test fun everyoneInThePictureCanBeSpokenTo() { val vm = vm(); whispered(vm); vm.updateSettings { it.copy(sceneBanner = true) }; val s = vm.story("s4")!!; vm.deleteStory("s4"); vm.createStory(s.copy(id = "s5", state = s.state.copy(location = "Marktplatz", npcs = mapOf("Hedda" to "Eierhändlerin"))))
        compose.mainClock.autoAdvance = false; compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { PlayScreen(vm, "s5") {} } } }; compose.mainClock.advanceTimeBy(1500)
        fun figure(n: String) = compose.onAllNodes(androidx.compose.ui.test.hasContentDescription(n, substring = true) and androidx.compose.ui.test.hasClickAction())[0]
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/21r_figures.png"); figure("Hedda").performClick(); compose.mainClock.advanceTimeBy(1500); compose.onNodeWithText("Ich spreche Hedda an: ").assertExists()
        figure("Erishti").performClick(); compose.mainClock.advanceTimeBy(1500); compose.onNodeWithText("Leise mit Erishti").assertExists(); compose.mainClock.advanceTimeBy(1500) }
    @Test fun whatYouWroteOutlivesTheApp() { val vm = vm(); val a = "c1"; val b = "c2"
        vm.draft(a, "Ich komme spät"); vm.draft("letter:$a", "Liebe Erishti"); vm.draft(b, "Hallo"); vm.draft(b, ""); vm.flush()
        val again = vm(); assertEquals(mapOf(a to "Ich komme spät", "letter:$a" to "Liebe Erishti"), again.drafts.toMap())
        again.deleteCharacter(a); again.flush(); assertTrue(vm().drafts.isEmpty()) }
    @Test fun bagWhileWriting() { val vm = vm(); whispered(vm); vm.updateProfile { it.copy(inventory = listOf("Seil", "Laterne")) }; val s = vm.story("s4")!!; vm.createStory(s.copy(id = "s7")); vm.drafts["story:s7"] = "Ich pfeife den Gänsen und warte am Tor"
        compose.mainClock.autoAdvance = false; compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { PlayScreen(vm, "s7") {} } } }; compose.mainClock.advanceTimeBy(1500)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/21zg_bag_writing.png"); compose.onNode(androidx.compose.ui.test.hasContentDescription("Etwas aus der Tasche nehmen")).assertExists() }
    @Test fun sayItDifferently() { val vm = vm(); val c = app.velthar.data.Character(id = "again", name = "Erishti Rabenhain", affection = 7, inventory = listOf("Runenstein", "Brief"), milestones = listOf("Erster Brief")); fun m(r: String, t: String, a: Int = 0) = app.velthar.data.ChatMessage(r, t, affection = a)
        vm.updateProfile { it.copy(onboarded = true, inventory = listOf("Seil", "Kamm"), characters = listOf(c), chats = listOf(app.velthar.data.PrivateChat("again", listOf(m("user", "Guten Morgen."), m("assistant", "Morgen."), m("user", "Du siehst müde aus."), m("assistant", "Wie bitte?", 3).copy(gained = listOf("Brief"), meLost = listOf("Brief"), meGained = listOf("Kamm"), milestone = "Erster Brief"))))) }
        compose.mainClock.autoAdvance = false; compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { ChatScreen(vm, "again", {}) {} } } }; compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithText("Du siehst müde aus.").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnLongClick); repeat(20) { compose.mainClock.advanceTimeBy(100); org.robolectric.shadows.ShadowLooper.idleMainLooper() }; com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/12z_say_again.png"); compose.onNodeWithText("Anders sagen").performClick(); repeat(20) { compose.mainClock.advanceTimeBy(100); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        assertEquals(2, vm.chatFor("again").messages.size); assertEquals(4, vm.character("again")!!.affection); assertEquals(listOf("Runenstein"), vm.character("again")!!.inventory); assertEquals(listOf("Seil", "Brief"), vm.profile.bag); assertTrue(vm.character("again")!!.milestones.isEmpty()); compose.onRoot().captureRoboImage("build/outputs/roborazzi/12z_said_again.png"); assertEquals("Du siehst müde aus.", vm.drafts["again"]) }
    @Test fun whatYouWroteIsNeverLost() { val vm = vm(); whispered(vm); vm.updateProfile { it.copy(freeMessagesLeft = 0) }; val s = vm.story("s4")!!; vm.createStory(s.copy(id = "s5")); vm.drafts["story:s5"] = "Ich pfeife den Gänsen"; val there = androidx.compose.runtime.mutableStateOf(true)
        compose.mainClock.autoAdvance = false; compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { if (there.value) PlayScreen(vm, "s5") {} } } }; compose.mainClock.advanceTimeBy(1500)
        compose.onNodeWithText("Ich pfeife den Gänsen").assertExists(); compose.onNode(androidx.compose.ui.test.hasContentDescription("Senden")).performClick(); compose.mainClock.advanceTimeBy(1500)
        assertEquals("nothing was sent", s.messages.size, vm.story("s5")!!.messages.size); compose.onNodeWithText("Ich pfeife den Gänsen").assertExists(); there.value = false; compose.mainClock.advanceTimeBy(500); assertEquals("Ich pfeife den Gänsen", vm.drafts["story:s5"]) }
    @Test fun villageCards() = villageCards("31a_villages")
    private fun villageCards(name: String) = screen(name, { vm -> VillagesScreen(vm, {}) {} }) { vm -> vm.updateProfile { it.copy(villages = emptyList()) }; app.velthar.game.Morality.entries.forEachIndexed { i, m -> vm.generateVillage(m, 7L + i) } }
    @Test fun aCompanionComesAlong() { val M = app.velthar.ai.Multiplayer; val y = app.velthar.data.Character(name = "Erishti Rabenhain", tagline = "Runenmeisterin mit spitzer Zunge")
        val line = M.heroLine("Tarek, Kartograf", y); assertEquals("Tarek, Kartograf" to "${y.name}, ${y.tagline.take(80)}", M.heroOf(line)); assertEquals("" to y.name, M.heroOf(M.heroLine("", y.copy(tagline = "")))); assertEquals("Tarek" to null, M.heroOf("Tarek")); assertEquals("Tarek" to null, M.heroOf(M.heroLine(" Tarek ⁂", null)))
        assertTrue(M.heroLine("x".repeat(400), y).length <= 300); val sys = M.narratorSystem(app.velthar.ai.Multiplayer.Room("r", "adventure", "T", members = listOf(app.velthar.ai.Multiplayer.Member("tay", "Tay")), heroes = mapOf("tay" to line)), false); assertTrue("Tay (plays: Tarek, Kartograf; brings a companion whom you, the narrator, speak and act for: ${y.name}" in sys) }
    @Test fun booksForAParty() { val b = partyStories(); assertTrue(b.size >= 15); assertTrue(b.none { it.id == "carmesin" || it.id == "abend" || it.id == "brief" }); assertTrue(b.all { it.title.length in 2..80 && it.hook.length <= 1200 }) }
    @Test fun partyBooks() = screen("21t_party_books", { _ -> val p = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(partyStories().first()) }
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) { PartyBooks(p.value.title) { p.value = it }
            listOf("Die Versunkene Krone" to "Sumpf", "Unser Abend" to "Ein Schloss im Schnee bei Nacht", "Ohne Plan" to "").forEachIndexed { i, (t, w) -> RoomRow(app.velthar.ai.Multiplayer.Room("r$i", "adventure", t, w, listOf(app.velthar.ai.Multiplayer.Member("tay", "Tay"), app.velthar.ai.Multiplayer.Member("david", "David"))), i == 0) {} }
            androidx.compose.material3.OutlinedTextField(p.value.title, {}); androidx.compose.material3.OutlinedTextField(p.value.hook, {}, maxLines = 6) } }) { vm -> settle(vm, "velthar") }
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h1100dp-xhdpi") fun cults() = screen("32a_cults", { vm -> CultScreen(vm, {}) {} }) { vm -> settle(vm, "velthar"); vm.joinCult(1); vm.updateProfile { it.copy(cult = it.cult!!.copy(rank = 2, done = 7)) } }
    @Test fun tongues() = screen("32f_tongues", { vm -> androidx.compose.material3.Surface { androidx.compose.foundation.layout.Column { TonguePicker(vm, "sjn", true) { _, _ -> }; TongueList("sjn") {} } } }) { vm -> settle(vm, "velthar") }
    private fun stands() = System.currentTimeMillis().let { n -> app.velthar.game.Market.Hall(4, items = listOf(app.velthar.game.Market.Lot("a", "gif", gif = 7_919_113L * 3, seller = "Mira", price = 60, next = 63, bids = 4, ends = n + 3_700_000L), app.velthar.game.Market.Lot("b", name = "Silberdolch mit Rabengriff", seller = "Tay", price = 25, next = 25, ends = n + 800_000_000L), app.velthar.game.Market.Lot("c", name = "Glas voll Mondlicht", seller = "David", price = 85, next = 90, bids = 7, leading = true, ends = n + 200_000_000L), app.velthar.game.Market.Lot("d", "gif", gif = 7_919_113L * 41, seller = "Mira", price = 15, next = 15, ends = n + 860_000_000L))) }
    @Test fun marketHall() = screen("32d_market", { vm -> MarketScreen(vm, {}, 0, stands()) }) { vm -> settle(vm, "velthar"); vm.updateProfile { it.copy(coins = 240, market = app.velthar.data.MarketBook(held = mapOf("c" to 85))) } }
    @Test fun marketGifs() = screen("32e_market_gifs", { vm -> MarketScreen(vm, {}, 2, stands()) }) { vm -> settle(vm, "velthar"); vm.updateProfile { it.copy(coins = 240, market = app.velthar.data.MarketBook(gifs = listOf(3L, 41L, 77L, 90L).map { n -> n * 7_919_113L })) } }
    @Test fun storyHub() = screen("32b_story_hub", { vm -> StoryHubScreen(vm, {}, {}, listOf(app.velthar.ai.VeltharApi.Tale("a", "Der Turm ohne Treppe", "Horror", "Nachts klopft es von innen an die Mauer des Turms. Seit hundert Jahren war niemand mehr darin.", tags = listOf("Humor"), author = "Mira", likes = 12, plays = 40),
        app.velthar.ai.VeltharApi.Tale("b", "Das Gasthaus der zweiten Chance", "Romantik", "Im Gasthaus sitzt an jedem Abend dieselbe Fremde und bestellt für zwei.", author = "Anonym", likes = 31, plays = 88, made = listOf(app.velthar.ai.VeltharApi.Made("song", "https://example.org"))))) }) { vm -> settle(vm, "velthar") }
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h1200dp-xhdpi") fun shareATale() = screen("32c_share_tale", { vm -> ShareTaleScreen(vm, "own") {} }) { vm -> settle(vm, "velthar"); vm.createStory(app.velthar.data.Story(id = "own", title = "Der Turm ohne Treppe", genre = "Horror", hook = "Nachts klopft es von innen an die Mauer des Turms.", summary = "Wir fanden die Tür im Keller, verloren die Laterne und ließen das Klopfende am Ende frei.")) }
    @Test fun feelingsForPlayers() { val g = app.velthar.game.Regard; val M = app.velthar.ai.Multiplayer; var p = g.set(g.set(app.velthar.data.Profile(), "Tay", 300), "david", -30); assertEquals(100, g.of(p, "tay")); assertEquals(-30, g.of(p, "david")); assertEquals(setOf("david"), g.set(p, "tay", 0).regard.keys)
        val tail = g.tail(p, listOf("tay", "david", "mia")); assertEquals(mapOf("tay" to 100, "david" to -30), g.shown(M.heroLine("Mia, Diebin", null, tail))); val y = app.velthar.data.Character(name = "Erishti", tagline = "Runenmeisterin")
        for ((h, c) in listOf("Mia, Diebin" to y, "" to null, "" to y, "x".repeat(400) to y)) { val l = M.heroLine(h, c, tail); assertTrue(l.length <= 300); assertEquals(c?.let { "Erishti, Runenmeisterin" }, M.heroOf(l).second); assertTrue(h.startsWith(M.heroOf(l).first)); assertEquals(2, g.shown(l).size) }
        assertTrue("nothing is shown unasked", g.shown(M.heroLine("Mia mag tay+60", null)).isEmpty()); fun room(l: String) = M.narratorSystem(app.velthar.ai.Multiplayer.Room("r", "adventure", "T", members = listOf("mia" to "Mia", "tay" to "Tay", "david" to "David").map { (h, n) -> app.velthar.ai.Multiplayer.Member(h, n) }, heroes = mapOf("mia" to l)), false)
        val sys = room(M.heroLine("Mia, Diebin", null, tail)); assertTrue(sys, "Mia would go through fire for, as a friend Tay; Mia is cool towards David." in sys && "♥" !in sys); assertTrue("How the heroes stand" !in room("Mia, Diebin"))
        p = p.copy(regardNames = mapOf("david" to "David", "tay" to "Tay")); assertEquals(" Der Spieler über die anderen Reisenden: David: eher unsympathisch.", g.note(p, "Das Moor|David|")); assertEquals("", g.note(p, "Das Moor|Mia|")) }
    @Test fun howYouFeelAboutThem() = screen("21v_feelings", { _ -> val r = app.velthar.ai.Multiplayer.Room("r1", "adventure", "Das Moor", "Ein Moor bei Nacht.", listOf("tay" to "Tay", "david" to "David", "mia" to "Mia").map { (h, n) -> app.velthar.ai.Multiplayer.Member(h, n) }, heroes = mapOf("david" to "David, Jäger · ♥ tay+80"))
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) { HeroFeelings(r, "tay", mapOf("david" to 60, "mia" to -80), true, {}) { _, _ -> } } })
    @Test fun takeAlong() = screen("21s_take_along", { vm -> val me = vm.profile.characters.first { !it.isPlayer }; val M = app.velthar.ai.Multiplayer; val r = app.velthar.ai.Multiplayer.Room("r1", "adventure", "Das Moor", "Ein Moor bei Nacht.", listOf(app.velthar.ai.Multiplayer.Member("tay", "Tay"), app.velthar.ai.Multiplayer.Member("david", "David")), heroes = mapOf("tay" to M.heroLine("Tay", me), "david" to "David · ⁂ Brandt Aschegrund, Jäger"))
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) { PartyScene(r, listOf(app.velthar.ai.Multiplayer.Msg(1, "tay", "narrator", "Ihr steht im Wald. Es ist Nacht.")), "tay", null, androidx.compose.ui.Modifier.height(190.dp), vm.profile.characters); TakeAlong(vm.profile.characters, me.id) {} } }) { vm -> settle(vm, "velthar") }
    @Test fun clocksAreRead() { assertEquals("will den Zoll verdoppeln" to (2 to 6), clockOf("will den Zoll verdoppeln · 2/6")); assertEquals("wartet" to null, clockOf("wartet")); assertEquals("plant" to (6 to 6), clockOf("plant (9/6)")); assertEquals("halb 1/1" to null, clockOf("halb 1/1")) }
    @Test fun peopleYouMetTogether() = screen("21u_met_together", { vm -> val s = app.velthar.data.Story(id = "r1", title = "Die Zugbrücke", state = app.velthar.data.GameState(npcs = mapOf("Hedda Kranz" to "Zöllnerin am Torhaus, nimmt Knöpfe oder ein Geheimnis", "Osric" to "Torwächter, flucht beim Kurbeln")))
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) { MetPeople(vm, s, 6, {}, me = "Tay") } }) { vm -> settle(vm, "velthar"); vm.updateProfile { it.copy(characters = it.characters + app.velthar.data.Character(id = "hedda", name = "Hedda Kranz", tagline = "Zöllnerin mit Gans", metIn = "Die Zugbrücke")) } }
    @Test fun peopleYouMet() = screen("21k_met", { vm -> androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) { MetPeople(vm, vm.story("s2")!!, 4, {}) } }) { vm -> met(vm) }
    @Test fun peopleOnTheLastPage() = screen("21l_met_end", { vm -> PlayScreen(vm, "s2") {} }) { vm -> met(vm) }
    @Test fun renown() = screen("21i_renown", { vm -> ProfileScreen(vm, {}, {}) }) { vm -> closed(vm) }
    @Test fun skillDice() = screen("21j_skills", { vm -> SkillsScreen(vm) {} }) { vm -> closed(vm) }
    @Test fun aClosedBookGoesOnInASequel() { val vm = vm(); closed(vm); val n = vm.story("s2")!!.messages.size; vm.storyAction("s2", "Ich rede weiter.", charge = false); assertEquals(n, vm.story("s2")!!.messages.size)
        val id = vm.startSequel("s2")!!; assertEquals("Die Brücke von Rabenfurt II", vm.story(id)!!.title); assertEquals(id, vm.startSequel("s2")); vm.reopenStory("s2"); assertEquals(null, vm.story("s2")!!.ending); assertTrue(vm.story("s2")!!.ended); vm.restartStory("s2", quiet = true); assertTrue(vm.story("s2")!!.ended) }
    private fun played(name: String, place: String, time: String, weather: String, world: String = "velthar") = screen(name, { vm -> PlayScreen(vm, "sc") {} }) { vm ->
        settle(vm, world)
        vm.createStory(app.velthar.data.Story(id = "sc", title = "Pims großer Tausch", worldId = world, companionIds = vm.profile.characters.takeLast(3).map { it.id }, lastPlayed = System.currentTimeMillis(),
            messages = listOf(app.velthar.data.ChatMessage("assistant", "Der Regen trommelt. Pim zieht die Kapuze tiefer und zeigt nach vorn. *Da ist jemand.*\n\nZwischen den Schatten bewegt sich ein Licht, klein und warm, als hätte es auf euch gewartet.")),
            options = listOf("Ich gehe auf das Licht zu.", "Ich warte ab."), state = app.velthar.data.GameState(location = place, time = time, weather = weather)))
    }
    @Test fun everybodyHasAVoice() { compose.setContent {}; val vm = AppViewModel(ApplicationProvider.getApplicationContext()); val c = vm.adoptTemplate(app.velthar.data.Templates.companion("ysolde")!!)
        val r = vm.rolesOf(app.velthar.data.Story(id = "x", title = "T", companionIds = listOf(c.id), state = app.velthar.data.GameState(npcs = mapOf("Hedda" to "Zöllnerin mit Gans", "Osric" to "Torwächter"))))
        assertEquals("f3", r.first { it.name == c.name }.voice!!.id); assertEquals(true, r.first { it.name == "Hedda" }.female); assertTrue(r.any { it.name == "Osric" && "Torwächter" in it.alias }); assertTrue(vm.rolesOf(null as app.velthar.data.Story?).isEmpty()) }
    @Test fun theOneWhoSpeaksStandsOut() { val f = { n: String -> Figure(n, n, "", Figure.Kind.FOLK) }; try { app.velthar.ai.Speech.by = "Hedda Kranz"; assertTrue(isTalking(f("Hedda"))); assertFalse(isTalking(f("Brandt"))); app.velthar.ai.Speech.by = "Der alte Fährmann"; assertTrue(isTalking(f("Fährmann"))); assertFalse(isTalking(f("Der Wirt"))) } finally { app.velthar.ai.Speech.by = null }; assertFalse(isTalking(f("Hedda"))) }
    @Test fun radioPlay() = try { screen("21v_radio_play", { vm -> val y = vm.profile.characters.first { !it.isPlayer }; androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        SceneBanner(app.velthar.data.GameState(location = "Taverne Zum Lahmen Hecht", time = "Abend"), "velthar", null, "Tay", listOf(y), androidx.compose.ui.Modifier.height(190.dp), told = "Hedda stellt die Krüge ab.", faces = mapOf("Hedda" to "🪿"))
        app.velthar.ai.Speech.started("natural"); app.velthar.ai.Speech.by = y.name; SpeechBar(vm)
        androidx.compose.material3.Text(storyPage("„Zwei Krüge vom dunklen Met, Hedda, und für den Jäger etwas Herzhaftes.“ Hedda stellt die Krüge mit einem Knall auf den Tisch. „Met gibt es, Runenfrau. Aber bezahlt wird im Voraus.“"), style = StoryText) } }) { vm -> settle(vm, "velthar") } } finally { app.velthar.ai.Speech.stop() }
    @Test fun aWholeAdventureCanBeHeard() { compose.setContent {}; val vm = AppViewModel(ApplicationProvider.getApplicationContext()); val c = vm.adoptTemplate(app.velthar.data.Templates.companion("ysolde")!!); val M = { r: String, t: String -> app.velthar.data.ChatMessage(r, t) }
        val one = M("assistant", "Regen. „Komm“, sagt Erishti."); val two = M("assistant", "Die Tür fällt zu."); val s = app.velthar.data.Story(id = "x", title = "T", companionIds = listOf(c.id), messages = listOf(M("assistant", "Vorher."), one, M("user", "*Ich folge ihr.*"), M("user", "(Weiter.)"), two))
        val l = vm.linesOf(s, one); assertEquals(listOf("Regen.", "Komm", "Ich folge ihr.", "Die Tür fällt zu."), l.map { it.text }); assertEquals(listOf(one.text, one.text, null, two.text), l.map { it.page }); assertEquals(c.name, l[1].role!!.name); assertNotNull(l[2].role); assertNull(l[3].role)
        val talk = listOf(M("user", "Na?"), M("assistant", "*nickt* Na."), M("assistant", "*schweigt*")); val t = vm.linesOf(talk, talk[0]) { c }; assertEquals(listOf("Na?", "Na."), t.map { it.text }); assertEquals("f3", t[1].role!!.voice!!.id); assertNotEquals("you don't sound like the narrator", "m4", t[0].role!!.voice!!.id) }
    @Test fun voicesStandOut() { fun said(t: String) = app.velthar.ai.spokenIn(t).map { t.substring(it) }
        assertEquals(listOf("„Der lag da.“", "„Und jetzt?“"), said("Er nickt. „Der lag da.“ Pause. „Und jetzt?“ Stille.")); assertEquals(listOf("“Run!”"), said("She says “Run!” and runs."))
        assertEquals(listOf("»Komm.«"), said("Sie: »Komm.«")); assertEquals(emptyList<String>(), said("Ein 5\" Rohr und noch ein 6\" Rohr.")); assertEquals(listOf(0..4), app.velthar.ai.spokenIn("omm.“ Er geht.", opened = true))
        screen("22_story_voices", { vm -> PlayScreen(vm, "v") {} }) { vm -> settle(vm, "velthar"); vm.createStory(app.velthar.data.Story(id = "v", title = "Schwanensenke", lastPlayed = System.currentTimeMillis(), companionIds = vm.profile.characters.takeLast(1).map { it.id },
            messages = listOf(app.velthar.data.ChatMessage("user", "*Ich biete Lomo meine Hilfe an.*"), app.velthar.data.ChatMessage("assistant", "„Du bist also Tay. Man erzählt sich, du fragst erst und rennst dann. Oder war’s andersrum?“\n\nLomo zieht einen Pflock unter dem Tisch hervor, noch feucht und umwickelt mit roter Schnur.\n\n„Den hab ich vorgestern im Flüsterwald eingeschlagen. Heute früh lag er vor meiner Tür. *Sauber hingelegt.* Mit der Spitze zu mir.“\n\nAn der Spitze klebt rötliches Fell.")),
            options = listOf("Ich nehme an, verlange aber Karte und Vorschuss.", "Ich untersuche Pflock und Fell genau."), state = app.velthar.data.GameState(location = "Schwanensenke · Marktplatz", time = "Mittag", weather = "Schnee", act = 1, beat = "Lomos Angebot am Markt", npcs = mapOf("Lomo Schwarzhand" to "Händler", "Siga Nebelfuß" to "lauscht")))) }
        assertEquals(listOf("Siga Nebelfuß", "Lomo Schwarzhand"), presentIn("Siga sieht Lomos Stand. Tay wartet, Malte malt.", listOf("Lomo Schwarzhand", "Siga Nebelfuß", "Mal Birke", "Tay"), listOf("Tay"))) }
    @Test fun sceneWoods() = played("71_scene_woods", "Flüsterwald, am alten Pfad", "Nacht", "Regen")
    @Test fun sceneTavern() = played("72_scene_tavern", "Taverne am Hafen", "Abend, 21:30", "Schneefall")
    @Test fun sceneHarbour() = played("73_scene_harbour", "Hafen von Graufurt", "früher Morgen", "Nebel")
    @Test fun sceneSquare() = played("74_scene_square", "Marktplatz", "Mittag", "Schnee")

    @Test fun editor() = screen("22_editor", { vm -> CharacterEditor(vm, vm.profile.characters.first().id, false) {} }) { vm ->
        vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!)
    }

    @Test fun homeHooks() = appShot("23_home_hooks", { vm ->
        val pim = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!)
        vm.updateProfile { p -> p.copy(
            streak = 6, lastGift = "${pim.id}|Pim hat dir etwas dagelassen: Glänzender Kiesel",
            characters = p.characters.map { it.copy(affection = 25, nextNudge = "Pim hat den Löffel poliert. Willst du sehen, wie er jetzt glänzt?") },
            chats = listOf(app.velthar.data.PrivateChat(pim.id, listOf(app.velthar.data.ChatMessage("assistant", "*winkt*", time = System.currentTimeMillis() - 5 * 3_600_000L)))),
            stories = listOf(app.velthar.data.Story(title = "Pims großer Tausch", messages = listOf(app.velthar.data.ChatMessage("assistant",
                "Die Feen bleiben stehen. Eine zeigt auf Pims Tasche. Und dann beginnt es darin zu summen – lauter als je zuvor.")))),
        ) }
    })

    @Test fun campfireNew() = screen("24b_campfire_new", { vm -> GroupChatScreen(vm, vm.profile.groups.first().id, {}, {}) }) { vm -> vm.createGroup(listOf("ysolde", "brann", "pim", "mirelle").map { vm.adoptTemplate(app.velthar.data.Templates.companion(it)!!).id }) }
    private fun aroundTheFire(vm: AppViewModel) {
        val pim = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!)
        val ys = vm.adoptTemplate(app.velthar.data.Templates.companion("ysolde")!!)
        val id = vm.createGroup(listOf(pim.id, ys.id))
        vm.updateProfile { p -> p.copy(groups = p.groups.map { g -> if (g.id != id) g else g.copy(messages = listOf(
            app.velthar.data.ChatMessage("user", "Wer hat meinen Löffel?"),
            app.velthar.data.ChatMessage("assistant", "*versteckt etwas hinter dem Rücken* Pim war's nicht!", speaker = pim.name),
            app.velthar.data.ChatMessage("assistant", "*zieht eine Braue hoch* Natürlich nicht. Und das Summen in deiner Tasche ist auch nicht der Löffel.", speaker = ys.name),
        )) }) }
    }
    @Test fun campfireInside() { withinAtOnce = true; try { street("98e_fire_inside", 1f, { aroundTheFire(it) }) { vm -> GroupChatScreen(vm, vm.profile.groups.first().id, {}, {}) } } finally { withinAtOnce = false } }
    @Test fun aRoundNobodyCanAnswerKeepsYourWords() { val vm = vm(); aroundTheFire(vm); val g = vm.profile.groups.first(); val said = app.velthar.data.ChatMessage("user", "Hört mich jemand?")
        vm.updateProfile { p -> p.copy(groups = p.groups.map { if (it.id == g.id) it.copy(messages = it.messages + said) else it }, characters = p.characters.map { if (it.id in g.memberIds) it.copy(dead = true) else it }) }
        vm.fetchRound(g.id); assertEquals(said, vm.group(g.id)!!.messages.last()) }
    /** An AI that takes the question and never answers: without it a reply can fail before the test has looked whether one is on its way. */
    private fun lostInThought(vm: AppViewModel) = java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1")).also { s -> app.velthar.ai.ProviderDefs.ALL.forEach { vm.setProviderConfig(it.id, vm.providerConfig(it.id).copy(enabled = it.id == "custom", baseUrl = if (it.id == "custom") "http://127.0.0.1:${s.localPort}/v1" else "")) } }
    @Test fun aClearedChatStaysCleared() { val vm = vm(); lostInThought(vm).use { settle(vm, "velthar"); val id = vm.profile.characters.first { !it.isPlayer }.id; assertEquals(true, vm.sendToCompanion(id, "Bist du da?")); assertEquals(true, vm.isWaiting(id))
        vm.clearChat(id); assertEquals(false, vm.isWaiting(id)); org.robolectric.shadows.ShadowLooper.idleMainLooper(); assertEquals(0, vm.chatFor(id).messages.size) } }
    @Test fun aMonthAgo() = screen("25f_month_ago", { vm -> val c = vm.profile.characters.first { !it.isPlayer }; androidx.compose.foundation.layout.Box(Modifier.padding(12.dp)) { BackThenCard(c, app.velthar.game.BackThen.of(vm.chatFor(c.id).messages, { false })!!, {}, {}) } }) { vm -> settle(vm, "velthar"); val id = vm.profile.characters.first { !it.isPlayer }.id
        val then = java.util.Calendar.getInstance().apply { add(java.util.Calendar.MONTH, -1) }.timeInMillis; val late = System.currentTimeMillis() - 86_400_000L
        vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(id, listOf(app.velthar.data.ChatMessage("user", "Was machst du, wenn es schneit?", time = then), app.velthar.data.ChatMessage("assistant", "*lacht leise* Dann stelle ich eine zweite Tasse hin. Nur für den Fall, dass jemand vorbeikommt.", time = then + 1),
            app.velthar.data.ChatMessage("user", "Bis morgen!", time = late), app.velthar.data.ChatMessage("assistant", "Schlaf gut. Ich lasse ein Licht an.", time = late + 1))))) } }
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h1700dp-night-xhdpi") fun hunchOnThePage() = screen("21j_hunch_page", { vm -> PlayScreen(vm, "s2") {} }) { vm -> suspicious(vm, false) }
    /** Turned, or closed by Android in the background: you are where you were, and what you typed is still there. */
    @Test fun aTurnedPhoneForgetsNothing() { val vm = vm(); settle(vm, "velthar"); val c = vm.profile.characters.first { !it.isPlayer }; vm.updateProfile { it.copy(onboarded = true) }; val again = androidx.compose.ui.test.junit4.StateRestorationTester(compose); compose.mainClock.autoAdvance = false
        vm.pendingNav = app.velthar.Screen.EditCharacter(c.id); again.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false)) { AppSurface { app.velthar.AppNav(vm) } } }; compose.mainClock.advanceTimeBy(3_000); assertEquals("EditCharacter", vm.screenName)
        compose.onNodeWithText("Name").performTextReplacement("Erishti vom See"); compose.mainClock.advanceTimeBy(500); again.emulateSavedInstanceStateRestore(); compose.mainClock.advanceTimeBy(3_000)
        assertEquals("EditCharacter", vm.screenName); compose.onAllNodesWithText("Erishti vom See").onFirst().assertExists(); assertEquals(false, vm.character(c.id)!!.name == "Erishti vom See")
        compose.onNodeWithContentDescription(app.velthar.data.tr("Zurück", "Back")).performClick(); compose.mainClock.advanceTimeBy(1_000); compose.onNodeWithText(app.velthar.data.tr("Noch nicht gespeichert", "Not saved yet")).assertExists()
        compose.onNodeWithText(app.velthar.data.tr("Speichern", "Save")).performClick(); compose.mainClock.advanceTimeBy(2_000); assertEquals("Erishti vom See", vm.character(c.id)!!.name); assertEquals("Home", vm.screenName) }
    @Test fun everyScreenIsKept() { val all = listOf(app.velthar.Screen.Home, app.velthar.Screen.Chat("a"), app.velthar.Screen.Games(listOf("a", "b")), app.velthar.Screen.Settings); val scope = androidx.compose.runtime.saveable.SaverScope { true }
        val b = with(app.velthar.StackSaver) { scope.save(androidx.compose.runtime.mutableStateListOf<app.velthar.Screen>().apply { addAll(all) })!! }; val back = app.velthar.StackSaver.restore(b)!!
        assertEquals(all, back.toList()); assertEquals(true, back[0] == app.velthar.Screen.Home); assertEquals(null, app.velthar.StackSaver.restore(byteArrayOf(1, 2, 3))) }
    @Test fun howYouPlay() = screen("21m_how_you_play", { _ -> androidx.compose.foundation.layout.Column(Modifier.padding(20.dp)) { listOf(9, 5, 2, 1).forEachIndexed { i, n -> WayLine(app.velthar.game.Manner.Way.entries[i], n, 9) } } }) { }
    @Test fun allSettings() = screen("26c_settings", { vm -> SettingsScreen(vm) {} }) { vm -> settle(vm, "velthar") }
    private fun setPage(key: String, name: String) = screen(name, { vm -> androidx.compose.runtime.remember { vm.settingsAt = key; key }; SettingsScreen(vm) {} }) { vm -> settle(vm, "velthar") }
    @Test fun setLook() = setPage("look", "26e_set_look")
    @Test fun setSound() = setPage("sound", "26f_set_sound")
    @Test fun setAi() = setPage("ai", "26g_set_ai")
    @Test fun setFilter() = setPage("filter", "26h_set_filter")
    @Test fun setNotes() = setPage("notes", "26i_set_notes")
    @Test fun setSafe() = setPage("safe", "26j_set_safe")
    @Test fun setUpdate() = setPage("update", "26k_set_update")
    @Test fun aNewSaveGetsNoOldReplies() { val vm = vm(); lostInThought(vm).use { settle(vm, "velthar"); val id = vm.profile.characters.first { !it.isPlayer }.id; vm.sendToCompanion(id, "Bist du da?"); assertEquals(true, vm.isWaiting(id))
        vm.addProfile("Neu"); assertEquals(false, vm.isWaiting(id)); org.robolectric.shadows.ShadowLooper.idleMainLooper(); assertEquals(0, vm.chatFor(id).messages.size) } }
    @Test fun previously() = screen("21k_recap", { vm -> PlayScreen(vm, "s2") {} }) { vm -> closed(vm, act = 2, end = false); val s = vm.story("s2")!!; vm.deleteStory("s2"); vm.createStory(s.copy(lastPlayed = System.currentTimeMillis() - 3 * 86_400_000L, summary = "FAKTEN: Hedda (Eierhändlerin)", state = s.state.copy(threads = listOf("Wer trägt die Messingmaske?")))) }
    @Test fun bookRows() = screen("26l_books", { _ -> androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) { listOf(app.velthar.ai.Library.Book("grimm", "Kinder- und Hausmärchen", "Jacob und Wilhelm Grimm", "1857", passages = 1204, license = "Gemeinfrei", summary = "Zweihundert Märchen, von Rotkäppchen bis zum Teufel mit den drei goldenen Haaren."),
        app.velthar.ai.Library.Book("faust", "Faust. Der Tragödie erster Teil", "Johann Wolfgang von Goethe", "1808", passages = 310, license = "Gemeinfrei"), app.velthar.ai.Library.Book("k", "Kräuterkunde", passages = 88, summary = "Was wo wächst und wogegen es hilft.")).forEach { BookRow(it) {} } } })
    @Test fun theLibrary() = screen("26d_library", { vm -> LibraryScreen(vm) {} }) { vm -> settle(vm, "velthar") }
    @Test fun campfire() = screen("24_campfire", { vm -> GroupChatScreen(vm, vm.profile.groups.first().id, {}, {}) }) { aroundTheFire(it) }

    private fun lived(vm: AppViewModel, drafts: Boolean, listening: Boolean = false) { settle(vm, "velthar"); val who = vm.profile.characters.first { !it.isPlayer && it.canDm }; val d = java.time.LocalDate.of(2026, 11, 28).toEpochDay()
        fun spend(what: String, c: Long, cat: String, ago: Long) = app.velthar.data.BookEntry(kind = "spend", what = what, cents = c, category = cat, day = d - ago)
        fun meet(ago: Long, min: Int, e: Int, vararg p: String) = app.velthar.data.BookEntry(kind = "meet", people = p.toList(), minutes = min, energy = e, day = d - ago, what = "Kaffee")
        val now = app.velthar.data.localDay()
        vm.updateProfile { it.copy(lifeBook = app.velthar.data.LifeBook(who.id, listening, listOf(app.velthar.data.BookEntry(kind = "income", what = "Gehalt", cents = 185000, day = d - 27), spend("Miete", 62000, "HOME", 26), spend("REWE", 5423, "FOOD", 3), spend("Edeka", 8210, "FOOD", 12), spend("Kino", 2400, "FUN", 5), spend("Pizzeria", 3150, "OUT", 8), spend("Monatskarte", 4900, "MOVE", 25),
            meet(1, 180, 1, "Mia"), meet(9, 120, 1, "Mia", "Jo"), meet(14, 60, -1, "Kai"), meet(20, 45, 0, "Oma"), meet(5, 150, 1, "Bo"), app.velthar.data.BookEntry(kind = "do", what = "Momo", minutes = 320, day = d - 2, energy = 1), app.velthar.data.BookEntry(kind = "do", what = "Gitarre üben", minutes = 140, day = d - 6)),
            if (drafts) listOf(app.velthar.data.BookEntry(kind = "spend", what = "REWE", cents = 2340, category = "FOOD", day = now, receipt = true, items = listOf(app.velthar.data.LifeItem("Milch", 119), app.velthar.data.LifeItem("Käse", 2221))), app.velthar.data.BookEntry(kind = "meet", people = listOf("Mia"), what = "Spaziergang", minutes = 90, energy = 1, productive = false, day = now)) else emptyList(),
            chapters = mapOf("2026-11" to "Der Monat, in dem Momo wartete\n\nDu hast diesen November öfter gelacht als geseufzt, und ich habe es aufgeschrieben. Mia war da, zweimal, und beide Male bist du leichter nach Hause gegangen."))) } }
    private val november = java.time.YearMonth.of(2026, 11)
    @Test fun lifeBookNew() = screen("80_lifebook_new", { vm -> LifeBookScreen(vm, {}, {}) }) { vm -> settle(vm, "velthar") }
    @Test fun lifeBookMonth() = screen("81_lifebook_month", { vm -> LifeBookScreen(vm, {}, {}, november) }) { vm -> lived(vm, false) }
    @Test fun lifeBookChapter() { val vm = vm(); vm.updateProfile { it.copy(onboarded = true, name = "Tay") }; lived(vm, false); compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { LifeBookScreen(vm, {}, {}, november) } } }; compose.mainClock.advanceTimeBy(1_000)
        compose.onNode(androidx.compose.ui.test.hasScrollToKeyAction()).performScrollToKey("chapter"); compose.mainClock.advanceTimeBy(1_000); compose.onRoot().captureRoboImage("build/outputs/roborazzi/82_lifebook_chapter.png") }
    @Test fun lifeBookLight() = screen("83_lifebook_light", { vm -> LifeBookScreen(vm, {}, {}, november) }, "light") { vm -> lived(vm, true) }
    @Test fun lifeBookChat() = screen("84_lifebook_chat", { vm -> ChatScreen(vm, vm.profile.lifeBook!!.keeper, {}, {}) }) { vm -> lived(vm, true, true); val id = vm.profile.lifeBook!!.keeper
        vm.updateProfile { p -> p.copy(chats = listOf(app.velthar.data.PrivateChat(id, listOf(app.velthar.data.ChatMessage("user", "Rewe 23,40, Spaziergang mit Mia 1,5 h, tat gut"), app.velthar.data.ChatMessage("assistant", "*klappt das Buch auf und leckt die Feder an* Anderthalb Stunden mit Mia, und du kommst zurück wie frisch gelüftet. Wo wart ihr?"))))) } }
    @Test fun lifeBookDrafts() { val vm = vm(); lived(vm, true); val n = vm.profile.lifeBook!!.entries.size; val e = vm.profile.lifeBook!!.drafts[0]; vm.saveLifeEntry(e.copy(cents = 2500)); assertEquals(1, vm.profile.lifeBook!!.drafts.size); assertEquals(n + 1, vm.profile.lifeBook!!.entries.size)
        vm.saveLifeEntry(e.copy(cents = 2600)); assertEquals(n + 1, vm.profile.lifeBook!!.entries.size); assertEquals(2600L, vm.profile.lifeBook!!.entries.last().cents); vm.keepLifeDrafts(); assertEquals(n + 2, vm.profile.lifeBook!!.entries.size); assertTrue(vm.profile.lifeBook!!.drafts.isEmpty())
        vm.deleteLifeEntry(e.id); assertEquals(n + 1, vm.profile.lifeBook!!.entries.size); vm.deleteLifeBook(); assertNull(vm.profile.lifeBook) }

    /** Three weeks of a training diary, seen on a Wednesday that still waits for its page. */
    private val wednesday = java.time.LocalDate.of(2026, 12, 23).toEpochDay()
    private fun trained(vm: AppViewModel, asking: Boolean) { lived(vm, false); val w = wednesday
        fun p(ago: Long, effort: Int, note: String = "", reply: String = "", done: Boolean = true, reason: String = "") = app.velthar.data.Workout(w - ago, done, effort, "", reason, note, if (done) 20 else 0, reply)
        val log = listOf(p(16, 1, "Dass ich überhaupt angefangen habe."), p(14, 0), p(12, 0, done = false, reason = "tired"), p(9, 0), p(7, -1), p(5, 0, "Im Park hinter dem Haus, alles voller Raureif.", "Raureif und du mittendrin, das hätte ich gern gesehen. Nimmst du mich nächstes Mal in der Jackentasche mit?"),
            p(2, -1, "Die Brücke ging fast von allein.", "Fast von allein! Das merke ich mir für die Tage, an denen du es vergisst.")) + if (asking) emptyList() else listOf(p(0, 0, "Ich hab beim Käfer lachen müssen.", "Ein lachender Käfer! Den hebe ich mir für schlechte Tage auf."))
        vm.updateProfile { it.copy(lifeBook = it.lifeBook!!.copy(training = app.velthar.data.Training(since = w - 20, log = log, careful = listOf("KNEE"), steps = mapOf("bridge" to 2, "wall" to 2)))) } }
    private fun cooks(vm: AppViewModel) { lived(vm, false); val d = app.velthar.data.localDay()
        fun buy(shop: String, ago: Long, vararg i: Pair<String, Long>) = app.velthar.data.BookEntry(day = d - ago, what = shop, cents = i.sumOf { it.second }, category = "FOOD", receipt = true, items = i.map { app.velthar.data.LifeItem(it.first, it.second) })
        vm.updateProfile { p -> p.copy(lifeBook = p.lifeBook!!.copy(entries = p.lifeBook!!.entries + buy("REWE", 1, "SPAGHETTI" to 129, "PASSIERTE TOMATEN" to 89, "ZWIEBELN" to 149, "KNOBLAUCH" to 79, "BIO EIER" to 299, "PAPRIKA ROT" to 199) + buy("Lidl", 9, "Paprika Mix" to 169, "Reis" to 179, "Kokosmilch" to 119),
            kitchen = app.velthar.data.Kitchen(avoid = setOf("NUTS"), diet = "VEGGIE", list = listOf(app.velthar.data.Want("Paprika", "pepperveg"), app.velthar.data.Want("Kokosmilch", "coconut"), app.velthar.data.Want("Geburtstagskerzen"), app.velthar.data.Want("Milch", "milk", true))),
            goals = listOf(app.velthar.data.Goal("g1", "Wieder mehr lesen", "Ein Buch ist geduldig. Ich bin es fast auch.", listOf(app.velthar.data.GoalStep("Heute zehn Minuten in irgendein Buch schauen", d - 2), app.velthar.data.GoalStep("Ein Buch neben das Bett legen", d - 1), app.velthar.data.GoalStep("Drei Abende lang zehn Seiten lesen"), app.velthar.data.GoalStep("Einer Freundin davon erzählen")), d - 2)))) } }
    @Test fun kitchen() = screen("89a_kitchen", { vm -> KitchenScreen(vm, {}) }) { vm -> cooks(vm) }
    @Test fun kitchenRules() = screen("89b_kitchen_rules", { vm -> KitchenScreen(vm, {}) }) { vm -> cooks(vm); vm.updateProfile { it.copy(lifeBook = it.lifeBook!!.copy(kitchen = null)) } }
    @Test fun kitchenLight() = screen("89d_kitchen_light", { vm -> KitchenScreen(vm, {}) }, "light") { vm -> cooks(vm) }
    @Test fun goals() = screen("89c_goals", { vm -> GoalsScreen(vm, {}) }) { vm -> cooks(vm) }
    @Test fun bookWithParts() = screen("89e_book_parts", { vm -> LifeBookScreen(vm, {}, {}) }) { vm -> cooks(vm) }
    @Test fun shoppingAndGoals() { val vm = vm(); cooks(vm)
        fun k() = vm.profile.lifeBook!!.kitchen!!
        fun home() = app.velthar.game.Kitchens.pantry(vm.profile.lifeBook!!, app.velthar.data.localDay()).map { it.id }
        vm.want("Kokosmilch"); assertEquals(4, k().list.size); vm.want("  Brokkoli "); assertEquals("broccoli", k().list.last().food); assertFalse("broccoli" in home()); vm.bought(k().list.last()); assertTrue("broccoli" in home()); vm.atHome("broccoli", false); assertFalse("broccoli" in home()); vm.atHome("broccoli", true); assertTrue("broccoli" in home()); vm.clearBought(); assertEquals(3, k().list.size)
        val d = app.velthar.game.Kitchens.ideas(vm.profile.lifeBook!!, app.velthar.data.localDay()).first(); val n = vm.profile.lifeBook!!.entries.size; vm.cooked(d); vm.cooked(d); assertEquals(n + 1, vm.profile.lifeBook!!.entries.size)
        vm.tickStep("g1", 2); vm.tickStep("g1", 2); assertEquals(0L, vm.profile.lifeBook!!.goals[0].steps[2].done); vm.tickStep("g1", 2); vm.writeStep("g1", 3, ""); assertTrue(app.velthar.game.Goals.reached(vm.profile.lifeBook!!.goals[0])); vm.writeStep("g1", 3, "Weiterlesen"); assertFalse(app.velthar.game.Goals.reached(vm.profile.lifeBook!!.goals[0]))
        vm.setGoal("20 kg abnehmen"); assertEquals(1, vm.profile.lifeBook!!.goals.size); vm.deleteGoal("g1"); assertTrue(vm.profile.lifeBook!!.goals.isEmpty()) }
    @Test fun trainingNew() = screen("85_training_new", { vm -> TrainingScreen(vm, {}, wednesday) }) { vm -> lived(vm, false) }
    @Test fun trainingAsks() { val vm = vm(); vm.updateProfile { it.copy(onboarded = true, name = "Tay") }; trained(vm, true); compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { TrainingScreen(vm, {}, wednesday) } } }; compose.mainClock.advanceTimeBy(1_000)
        fun tap(t: String) { compose.onNode(androidx.compose.ui.test.hasScrollToKeyAction()).performScrollToKey("ask$wednesday"); compose.mainClock.advanceTimeBy(600); compose.onNodeWithText(t).performClick(); compose.mainClock.advanceTimeBy(800) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/86_training_today.png"); tap("Ja"); tap("👌 genau richtig"); tap("Nein"); compose.onRoot().captureRoboImage("build/outputs/roborazzi/87_training_asks.png") }
    @Test fun trainingPages() = screen("88_training_pages", { vm -> TrainingScreen(vm, {}, wednesday) }) { vm -> trained(vm, false) }
    @Test fun aPageOfTheDiaryIsWrittenOnce() { val vm = vm(); trained(vm, true); val n = vm.profile.lifeBook!!.entries.size; val w = app.velthar.data.Workout(wednesday, effort = 1, note = " gut "); vm.writeWorkout(w); vm.writeWorkout(w)
        assertEquals(8, vm.profile.lifeBook!!.training!!.log.size); assertEquals("gut", vm.profile.lifeBook!!.training!!.log.last().note); assertEquals(n + 1, vm.profile.lifeBook!!.entries.size); vm.deleteTraining(); assertNull(vm.profile.lifeBook!!.training); assertNotNull(vm.profile.lifeBook) }
    @Test fun aPhotoNeedsTwoFreeMessages() { val vm = vm(); lived(vm, false); val id = vm.profile.lifeBook!!.keeper; fun left(n: Int) = vm.updateProfile { it.copy(freeMessagesLeft = n, freeMessagesDay = 20, lastLoginDay = app.velthar.data.localDay()) }
        left(1); assertFalse(vm.sendToCompanion(id, "Schau mal", "weg.jpg")); assertEquals(1, vm.profile.freeMessagesLeft); assertNotNull(vm.error)
        left(2); assertTrue(vm.sendToCompanion(id, "Schau mal", "weg.jpg")); assertTrue(vm.profile.freeMessagesLeft <= 1) }

    @Test fun aWordInTheChat() = screen("25b_word_chat", { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) }) { vm ->
        val pim = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!); val n = System.currentTimeMillis(); val a = "Ehrenwort, ich bring dir den Kiesel zurück."; val b = "Ich verspreche dir, dass ich heute früher schlafe."
        vm.updateProfile { p -> p.copy(characters = p.characters.map { it.copy(affection = 45, promises = listOf(app.velthar.data.Promise(a, n - 7_200_000L, kept = n, told = true), app.velthar.data.Promise(b, n - 60_000L)), vows = listOf(app.velthar.data.Promise("Ich verspreche dir, dass ich die Kerze auspuste.", n))) },
            chats = listOf(app.velthar.data.PrivateChat(pim.id, listOf(app.velthar.data.ChatMessage("user", a, time = n - 7_200_000L), app.velthar.data.ChatMessage("assistant", "*zählt seine Kiesel* Einer fehlt. Ich warte.", time = n - 7_100_000L), app.velthar.data.ChatMessage("user", b, time = n - 60_000L), app.velthar.data.ChatMessage("assistant", "Gut. Ich verspreche dir, dass ich die Kerze auspuste.", time = n))))) }
    }
    @Test fun aWordGoesWithItsMessage() { val vm = vm(); val pim = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!); val a = "Ehrenwort, ich bring dir den Kiesel zurück."; val b = "Ich verspreche dir, dass ich heute früher schlafe."; val c = "Gut. Ich verspreche dir, dass ich die Kerze auspuste."
        vm.updateProfile { p -> p.copy(characters = p.characters.map { it.copy(affection = 20, promises = listOf(a, b).map { w -> app.velthar.data.Promise(w, 5L) }, vows = listOf(app.velthar.data.Promise(app.velthar.game.Promises.read(c)!!, 5L))) },
            chats = listOf(app.velthar.data.PrivateChat(pim.id, listOf(app.velthar.data.ChatMessage("user", a), app.velthar.data.ChatMessage("assistant", "Gut."), app.velthar.data.ChatMessage("user", b), app.velthar.data.ChatMessage("assistant", c, affection = 2))))) }
        vm.deleteFrom(pim.id, 2); val now = vm.character(pim.id)!!; assertEquals(listOf(a), now.promises.map { it.what }); assertEquals(0, now.vows.size); assertEquals(18, now.affection) }
    private fun bothAsked(vm: AppViewModel) { val pim = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!); val n = System.currentTimeMillis(); val q = app.velthar.game.Both.CARDS
        val mine = "Dass ich jeden Morgen aufstehe, auch wenn ich nicht will."; val his = "*zieht den Kiesel aus dem Ohr* Das zählt. Ich hab siebzehn Kiesel gezählt, rückwärts. Beim ersten Mal."
        vm.updateProfile { p -> p.copy(characters = p.characters.map { it.copy(affection = 45, shared = app.velthar.game.Both.kept(listOf(app.velthar.data.Shared(q[0].id, "Nasses Gras.", "Ruß und alte Socken. Zuhause eben.", n)), app.velthar.data.ChatMessage("user", mine, quote = q[2].ask), his, n)) },
            chats = listOf(app.velthar.data.PrivateChat(pim.id, listOf(app.velthar.data.ChatMessage("user", mine, quote = q[2].ask, time = n - 60_000L), app.velthar.data.ChatMessage("assistant", his, time = n))))) } }
    @Test fun aQuestionForBoth() { screen("25d_question_card", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(top = 40.dp)) { QuestionCard(vm.profile.characters.first()) { _, _ -> } } }) { vm -> bothAsked(vm) } }
    @Test fun aQuestionAnswered() = screen("25e_question_chat", { vm -> ChatScreen(vm, vm.profile.characters.first().id, {}, {}) }) { vm -> bothAsked(vm) }
    @Test fun whatYouKnow() = screen("25f_question_kept", { vm -> androidx.compose.foundation.layout.Box(Modifier.padding(16.dp)) { WhatYouTold(vm.profile.characters.first(), Modifier) } }) { vm -> bothAsked(vm) }
    @Test fun chronicle() = screen("25_chronicle", { vm -> ChronicleScreen(vm, vm.profile.characters.first().id, {}, {}) }) { vm ->
        val pim = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!)
        vm.updateProfile { p -> p.copy(
            itemNotes = mapOf("Glänzender Kiesel" to "Geschenk von Pim · 5.11."), inventory = p.bag + "Glänzender Kiesel",
            characters = p.characters.map { it.copy(affection = 45, milestones = listOf("Erstes Geschenk", "Erster Insiderwitz", "Geheimnis enthüllt: der Ring"),
                memories = listOf("Bug hat Pim einen Knopf geschenkt und Pim hat nicht getauscht."), playerFacts = listOf("Hat eine Katze namens Bohne"), vows = listOf(app.velthar.data.Promise("Ich verspreche dir, dass ich die Kerze auspuste.", System.currentTimeMillis())), promises = System.currentTimeMillis().let { n -> listOf(app.velthar.data.Promise("Ich bring dir den Kiesel zurück, Ehrenwort.", n - 9 * 86_400_000L, kept = n, told = true), app.velthar.data.Promise("Ich verspreche dir, dass ich heute früher schlafe.", n - 86_400_000L)) }) },
            chats = listOf(app.velthar.data.PrivateChat(pim.id, listOf(app.velthar.data.ChatMessage("user", "Hallo Pim!", time = 1_793_000_000_000L)))),
        ) }
    }

    @Test fun settingsSound() = settingsSound("26_settings_sound")
    private fun settingsSound(name: String) = screen(name, { vm ->
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) { VoiceSetup(vm) }
    }) { _ ->
        val root = java.io.File(ApplicationProvider.getApplicationContext<Application>().filesDir, "voices")
        java.io.File(root, "de-small").mkdirs(); java.io.File(root, "de-small/.complete").writeText("ok")
        app.velthar.ai.VoicePacks.Pace.note(ApplicationProvider.getApplicationContext(), false, 0.25f)
    }
    @Test fun settingsSoundOnline() = screen("26b_settings_sound_online", { vm ->
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) { VoiceSetup(vm) }
    }) { vm -> vm.updateSettings { it.copy(voiceEngine = "online", voiceOnline = "own-gemini") } }

    @Test fun bag() = appShot("19_bag", { it.updateProfile { p -> p.copy(inventory = p.bag + "Glänzender Messinglöffel") }; it.pendingNav = app.velthar.Screen.Profile })
}

/** Test helper: opens the companion wizard on a given page. */
@androidx.compose.runtime.Composable
private fun WizardJump(vm: AppViewModel, template: String?, page: Int) = CompanionWizardAt(vm, template, page)

class ScreenshotOtherHalfTest : ScreenshotTest() { override val half = 1 }
