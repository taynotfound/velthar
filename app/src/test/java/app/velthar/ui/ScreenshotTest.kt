package app.velthar.ui

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.velthar.AppViewModel
import app.velthar.ai.LocalModels
import com.github.takahirom.roborazzi.captureRoboImage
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
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun vm() = AppViewModel(ApplicationProvider.getApplicationContext<Application>())

    private fun shot(name: String, page: Int, advance: Long = 4_000) {
        val vm = vm()
        compose.mainClock.autoAdvance = false   // endless animations would never let the UI idle
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { OnboardingScreen(vm, page) } } }
        compose.mainClock.advanceTimeBy(advance)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun welcome() = shot("01_welcome", 0)
    @Test fun device() = shot("02_device", 2)
    @Test fun ai() = shot("03_ai", 3)
    @Test fun question() = shot("04_question", 9)
    @Test fun filters() = shot("05_filters", 21)
    @Test fun notifications() = shot("06_notify", 22)
    @Test fun done() = shot("06b_done_confetti", 23, advance = 700)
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

    @Test fun companions() = appShot("11_companions", { it.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0]); it.adoptTemplate(app.velthar.data.Templates.COMPANIONS[4]) }, tabIndex = 1)
    @Test fun stories() = appShot("12_stories", tabIndex = 2)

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
    @Test fun wizardDone() = wizardShot("16_wizard_done", 6, "ysolde")

    /** Eigenleben: the companions' map, and a chat after a four-hour pause (where they are now, under the last message). */
    @Test fun lifeMap() {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val ids = (0..4).map { vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[it]).id }
        val now = System.currentTimeMillis()
        vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == ids[0]) it.copy(lifeLog = listOf(
            app.velthar.data.LifeEntry(now - 26 * 3_600_000L, "📚 Bibliothek", "Ysolde hat ein Buch gefunden, dessen Runen beim Lesen die Reihenfolge wechseln.", "Ysolde"),
            app.velthar.data.LifeEntry(now - 3 * 3_600_000L, "🍺 Taverne", "Ysolde hat Brann beim Kartenspiel um ein Geheimnis geschlagen und schuldet ihm jetzt trotzdem einen Gefallen.", "Ysolde", listOf("Brann Aschegrund")),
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
            app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir.* Was schreibst du da?", time = then - 60_000),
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
            app.velthar.data.ChatMessage("assistant", "*Juna stimmt die Laute, lächelt schief und beginnt leise zu spielen.* Das hier hab ich heute Nacht geschrieben. Für dich.", null, c.name, song = song.id, time = 2_000),
        )))) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { ChatScreen(vm, c.id, {}, {}) } } }
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/34_song_in_chat.png")
    }

    /** The Notenbuch: chords over the bars, the lead line on a staff, the lyrics underneath. */
    @Test fun songNotenbuch() {
        val vm = vm()
        val song = app.velthar.ai.Chiptune.normalize(app.velthar.data.Song(title = "Lied vom Hafen", byName = "Juna Lerchensang", mood = "SAD",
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
    private fun aliveChat(name: String, mode: String) {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        val c = vm.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0])
        vm.updateProfile { p -> p.copy(
            characters = p.characters.map { if (it.id == c.id) it.copy(portrait = fakeImage(vm, 260f), affection = 12) else it },
            chats = listOf(app.velthar.data.PrivateChat(c.id, listOf(
                app.velthar.data.ChatMessage("user", "*Ich setze mich zu dir.* Was schreibst du da?"),
                app.velthar.data.ChatMessage("assistant", "*klappt das Notizbuch zu, bevor du hineinsehen kannst* Eine Formel, die nicht zurückbeißt. Meistens. Und du – setzt du dich immer ungefragt zu Fremden?",
                    "Neugierig. Zu neugierig, vielleicht.", c.name, affection = 2),
                app.velthar.data.ChatMessage("user", "Nur zu den interessanten."),
                app.velthar.data.ChatMessage("assistant", "*Die Mundwinkel zucken.* Schmeichler. Sag mir deinen Namen – richtig ausgesprochen.", "Er gefällt mir.", c.name, affection = 1),
            ), ideas = listOf("Tay. Mit langem a.", "*Ich flüstere ihn ihr ins Ohr*", "Erst deiner, Runenmeisterin"))),
        ) }
        vm.toast = AppViewModel.Toast("🌱", "Ysolde und du: Vertraut", big = true)
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = mode)) { AppSurface {
            androidx.compose.foundation.layout.Box { ChatScreen(vm, c.id, {}, {}); CelebrationToast(vm) }
        } } }
        compose.mainClock.advanceTimeBy(1_200)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
    @Test fun chatAliveDark() = aliveChat("27_chat_alive_dark", "dark")
    @Test fun chatAliveLight() = aliveChat("28_chat_alive_light", "light")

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
        MessageMenu(app.velthar.data.ChatMessage("assistant", "*klappt das Notizbuch zu* Eine Formel, die nicht zurückbeißt."), {}, {}, {}, {})
    })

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
                MessageBubble(app.velthar.data.ChatMessage("assistant", "*Pim hält den Ring hoch, die Ohren flach.* Er gehört … Sorrel. Pim wollte ihn zurückgeben. Wirklich.",
                    speaker = "Pim", milestone = "Geheimnis enthüllt: der Ring"), them = pim)
            }
        } } }
        compose.mainClock.advanceTimeBy(2_500)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/20_relationship.png")
    }

    private fun screen(name: String, content: @androidx.compose.runtime.Composable (AppViewModel) -> Unit, setup: (AppViewModel) -> Unit = {}) {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        setup(vm)
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { AppSurface { content(vm) } } }
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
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

    @Test fun campfire() = screen("24_campfire", { vm -> GroupChatScreen(vm, vm.profile.groups.first().id, {}, {}) }) { vm ->
        val pim = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!)
        val ys = vm.adoptTemplate(app.velthar.data.Templates.companion("ysolde")!!)
        val id = vm.createGroup(listOf(pim.id, ys.id))
        vm.updateProfile { p -> p.copy(groups = p.groups.map { g -> if (g.id != id) g else g.copy(messages = listOf(
            app.velthar.data.ChatMessage("user", "Wer hat meinen Löffel?"),
            app.velthar.data.ChatMessage("assistant", "*versteckt etwas hinter dem Rücken* Pim war's nicht!", speaker = pim.name),
            app.velthar.data.ChatMessage("assistant", "*zieht eine Braue hoch* Natürlich nicht. Und das Summen in deiner Tasche ist auch nicht der Löffel.", speaker = ys.name),
        )) }) }
    }

    @Test fun chronicle() = screen("25_chronicle", { vm -> ChronicleScreen(vm, vm.profile.characters.first().id, {}, {}) }) { vm ->
        val pim = vm.adoptTemplate(app.velthar.data.Templates.companion("pim")!!)
        vm.updateProfile { p -> p.copy(
            itemNotes = mapOf("Glänzender Kiesel" to "Geschenk von Pim · 5.11."), inventory = p.bag + "Glänzender Kiesel",
            characters = p.characters.map { it.copy(affection = 45, milestones = listOf("Erstes Geschenk", "Erster Insiderwitz", "Geheimnis enthüllt: der Ring"),
                memories = listOf("Bug hat Pim einen Knopf geschenkt und Pim hat nicht getauscht."), playerFacts = listOf("Hat eine Katze namens Bohne")) },
            chats = listOf(app.velthar.data.PrivateChat(pim.id, listOf(app.velthar.data.ChatMessage("user", "Hallo Pim!", time = 1_793_000_000_000L)))),
        ) }
    }

    @Test fun settingsSound() = screen("26_settings_sound", { vm ->
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) { VoiceSetup(vm) }
    }) { _ ->
        val root = java.io.File(ApplicationProvider.getApplicationContext<Application>().filesDir, "voices")
        listOf("espeak-ng-data", "thorsten").forEach { java.io.File(root, it).mkdirs(); java.io.File(root, "$it/.complete").writeText("ok") }
    }

    @Test fun bag() = appShot("19_bag", { it.updateProfile { p -> p.copy(inventory = p.bag + "Glänzender Messinglöffel") }; it.pendingNav = app.velthar.Screen.Profile })
}

/** Test helper: opens the companion wizard on a given page. */
@androidx.compose.runtime.Composable
private fun WizardJump(vm: AppViewModel, template: String?, page: Int) = CompanionWizardAt(vm, template, page)
