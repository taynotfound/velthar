package app.velthar.ui

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { androidx.compose.material3.Surface { OnboardingScreen(vm, page) } } }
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
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { androidx.compose.material3.Surface { DownloadChoiceDialog(vm) } } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/07_download_dialog.png")
    }

    private fun appShot(name: String, setup: (AppViewModel) -> Unit = {}, tabIndex: Int = 0) {
        val vm = vm()
        vm.updateProfile { it.copy(onboarded = true, name = "Tay") }
        setup(vm)
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { androidx.compose.material3.Surface { app.velthar.AppNav(vm) } } }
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
    @Test fun world() = appShot("09_world", tabIndex = 3)
    @Test fun profile() = appShot("10_profile", tabIndex = 4)

    @Test fun companions() = appShot("11_companions", { it.adoptTemplate(app.velthar.data.Templates.COMPANIONS[0]); it.adoptTemplate(app.velthar.data.Templates.COMPANIONS[4]) }, tabIndex = 1)
    @Test fun stories() = appShot("12_stories", tabIndex = 2)

    private fun wizardShot(name: String, page: Int, template: String? = null) {
        val vm = vm()
        compose.mainClock.autoAdvance = false
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { androidx.compose.material3.Surface {
            if (page == 0) CompanionWizard(vm, template, {}, {}) else WizardJump(vm, template, page)
        } } }
        compose.mainClock.advanceTimeBy(4_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
    @Test fun wizardStart() = wizardShot("13_wizard_start", 0)
    @Test fun wizardLook() = wizardShot("14_wizard_look", 1, "ysolde")
    @Test fun wizardPersonality() = wizardShot("15_wizard_personality", 2, "ysolde")
    @Test fun wizardDone() = wizardShot("16_wizard_done", 6, "ysolde")
}

/** Test helper: opens the companion wizard on a given page. */
@androidx.compose.runtime.Composable
private fun WizardJump(vm: AppViewModel, template: String?, page: Int) = CompanionWizardAt(vm, template, page)
