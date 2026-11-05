package app.velthar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

private val VelScheme = darkColorScheme(
    primary = Color(0xFFE8B86B), onPrimary = Color(0xFF2A1A05),
    secondary = Color(0xFFB98BD9), background = Color(0xFF15121A), surface = Color(0xFF1E1A25),
    surfaceVariant = Color(0xFF2A2433), onSurface = Color(0xFFEDE6F2), onBackground = Color(0xFFEDE6F2),
)

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = VelScheme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (!vm.unlocked) LockScreen(vm)
                    else if (!vm.profile.onboarded) OnboardingScreen(vm)
                    else AppNav(vm)
                }
                vm.error?.let { msg ->
                    AlertDialog(
                        onDismissRequest = { vm.error = null },
                        confirmButton = { TextButton({ vm.error = null }) { Text("OK") } },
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
    Box(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        when (val s = stack.last()) {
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
