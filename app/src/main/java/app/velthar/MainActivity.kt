package app.velthar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.ui.unit.IntOffset
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import app.velthar.ui.*

sealed class Screen {
    data object Home : Screen()
    data object Companions : Screen()
    data class EditCharacter(val id: String?, val player: Boolean = false) : Screen()
    data class Chat(val id: String) : Screen()
    data object Stories : Screen()
    data object NewStory : Screen()
    data class Play(val id: String) : Screen()
    data object Villages : Screen()
    data class VillageDetail(val id: String) : Screen()
    data object Learn : Screen()
    data object SkillsScreen : Screen()
    data object Worlds : Screen()
    data object Profile : Screen()
    data object Settings : Screen()
}

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        vm.handleIntent(intent)
    }
    override fun onStart() { super.onStart(); app.velthar.notify.AppVisibility.foreground = true; vm.refreshNotificationPermission() }
    override fun onStop() { app.velthar.notify.AppVisibility.foreground = false; super.onStop() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) vm.handleIntent(intent)
        setContent {
            VelTheme(vm.data.settings) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (!vm.unlocked) LockScreen(vm)
                    else if (!vm.profile.onboarded) OnboardingScreen(vm)
                    else AppNav(vm)
                }
                DownloadChoiceDialog(vm)
                vm.error?.let { msg ->
                    AlertDialog(
                        onDismissRequest = { vm.error = null },
                        confirmButton = { Button({ vm.error = null }, shapes = ButtonDefaults.shapes()) { Text("OK") } },
                        icon = { Icon(Icons.Default.Info, null) },
                        title = { Text("Hinweis") }, text = { Text(msg) },
                    )
                }
            }
        }
    }
}

@Composable
fun AppNav(vm: AppViewModel) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val go: (Screen) -> Unit = { stack.add(it) }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    BackHandler(stack.size > 1) { back() }
    // Opened from a notification → jump straight into that chat/story.
    LaunchedEffect(vm.pendingNav) { vm.pendingNav?.let { stack.add(it); vm.pendingNav = null } }
    var lastDepth by remember { mutableIntStateOf(1) }
    val forward = stack.size >= lastDepth
    SideEffect { lastDepth = stack.size }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    Box(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        // Expressive motion: springy slide + fade between screens.
        AnimatedContent(
            targetState = stack.last(),
            transitionSpec = {
                val dir = if (forward) 1 else -1
                (slideInHorizontally(spatial) { it / 4 * dir } + fadeIn(effects)) togetherWith
                    (slideOutHorizontally(spatial) { -it / 4 * dir } + fadeOut(effects))
            },
            label = "nav",
        ) { s ->
            when (s) {
                Screen.Home -> HomeScreen(vm, go)
                Screen.Companions -> CompanionsScreen(vm, go, back)
                is Screen.EditCharacter -> CharacterEditor(vm, s.id, s.player, back)
                is Screen.Chat -> ChatScreen(vm, s.id, back, go)
                Screen.Stories -> StoriesScreen(vm, go, back)
                Screen.NewStory -> NewStoryScreen(vm, back) { id -> back(); go(Screen.Play(id)) }
                is Screen.Play -> PlayScreen(vm, s.id, back)
                Screen.Villages -> VillagesScreen(vm, go, back)
                is Screen.VillageDetail -> VillageDetailScreen(vm, s.id, back)
                Screen.Learn -> LearnScreen(vm, back)
                Screen.SkillsScreen -> SkillsScreen(vm, back)
                Screen.Worlds -> WorldsScreen(vm, back)
                Screen.Profile -> ProfileScreen(vm, back, go)
                Screen.Settings -> SettingsScreen(vm, back)
            }
        }
    }
}
