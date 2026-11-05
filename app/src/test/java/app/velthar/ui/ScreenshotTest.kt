package app.velthar.ui

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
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
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi-night")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun vm() = AppViewModel(ApplicationProvider.getApplicationContext<Application>())

    private fun shot(name: String, page: Int) {
        val vm = vm()
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { androidx.compose.material3.Surface { OnboardingScreen(vm, page) } } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun welcome() = shot("01_welcome", 0)
    @Test fun device() = shot("02_device", 2)
    @Test fun ai() = shot("03_ai", 3)
    @Test fun question() = shot("04_question", 9)
    @Test fun filters() = shot("05_filters", 21)
    @Test fun done() = shot("06_done", 22)

    @Test fun downloadDialog() {
        val vm = vm()
        vm.askDownload = LocalModels.PRESETS[1]
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { androidx.compose.material3.Surface { DownloadChoiceDialog(vm) } } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/07_download_dialog.png")
    }

    @Test fun home() {
        val vm = vm()
        compose.setContent { VelTheme(vm.data.settings.copy(dynamicColor = false, themeMode = "dark")) { androidx.compose.material3.Surface { HomeScreen(vm) {} } } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/08_home.png")
    }
}
