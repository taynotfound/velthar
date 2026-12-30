package app.velthar

import app.velthar.data.tr

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.IntOffset
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.draw.drawBehind
import app.velthar.ui.*

sealed class Screen : java.io.Serializable {
    data object Home : Screen()
    data object Companions : Screen()
    data class EditCharacter(val id: String?, val player: Boolean = false) : Screen()
    data class Chat(val id: String) : Screen()
    data object Stories : Screen()
    data object NewStory : Screen()
    data class Play(val id: String) : Screen()
    data object Villages : Screen()
    data class VillageDetail(val id: String) : Screen()
    data class Visit(val id: String) : Screen()   // a village or a city of another world, from above (ui/Visit.kt)
    data class VisitInside(val id: String, val site: String) : Screen()
    data object Learn : Screen()
    data object SkillsScreen : Screen()
    data object Worlds : Screen()
    data object Profile : Screen()
    data object Settings : Screen()
    data object World : Screen()
    data object Preferences : Screen()
    data object Gallery : Screen()
    data object Stickers : Screen()
    data object Find : Screen()       // what was said, anywhere (ui/FindScreen.kt)
    data object Bag : Screen()
    data class Chronicle(val charId: String? = null) : Screen()
    data object LifeBook : Screen()   // the player's real life, noted down (ui/LifeBookScreen.kt)
    data object Kitchen : Screen()    // cooking with what the receipts say is there (ui/KitchenScreen.kt)
    data object Goals : Screen()      // the player's own goals (ui/GoalsScreen.kt)
    data object Training : Screen()   // the training diary in the life book (ui/TrainingScreen.kt)
    data class Group(val id: String) : Screen()
    data class Games(val with: List<String> = emptyList()) : Screen()   // small games with companions (ui/Games.kt)
    data class Tell(val with: List<String> = emptyList()) : Screen()   // you tell, they play (ui/TellScreen.kt)
    data class Mystery(val with: List<String> = emptyList()) : Screen()   // an evening of crime (ui/CaseScreen.kt)
    data class Court(val with: List<String> = emptyList()) : Screen()   // a trial (ui/TrialScreen.kt)
    data object Market : Screen()    // auctions between players (ui/MarketScreen.kt)
    data object StoryHub : Screen()  // stories players made up (ui/StoryHub.kt)
    data class ShareTale(val id: String) : Screen()
    data object Cults : Screen()     // invented fellowships (ui/CultScreen.kt)
    data object Embassy : Screen()   // between two places (ui/EmbassyScreen.kt)
    data class Heist(val with: List<String> = emptyList()) : Screen()   // the big job (ui/CoupScreen.kt)
    data object AskAll : Screen()    // one question to everybody (ui/AskAllScreen.kt)
    data class Gaps(val with: List<String> = emptyList()) : Screen()
    data class StripPoker(val with: List<String> = emptyList()) : Screen()
    data class DontBlush(val with: List<String> = emptyList()) : Screen()
    data class Dice(val with: List<String> = emptyList()) : Screen()
    data class Board(val with: List<String> = emptyList()) : Screen()   // chess and the like (ui/Boards.kt)
    data class WhoIsIt(val with: List<String> = emptyList()) : Screen()
    data class TwoTruths(val with: List<String> = emptyList()) : Screen()
    data class Werewolf(val with: List<String> = emptyList()) : Screen()   // a round of Werewolf (ui/Wolves.kt)
    data class CompanionWizard(val templateId: String? = null) : Screen()
    data object Community : Screen()
    data class LifeMap(val focus: String? = null) : Screen()
    data object Library : Screen()
    data object Together : Screen()   // the town, pushed with a back arrow
    data object Town : Screen()
    data class Room(val id: String) : Screen()
    data class Inside(val map: String, val site: String) : Screen()   // a building of the own town, from within
}

/** Bottom-bar tabs; each is the root of its own back stack. */
enum class Tab(private val de: String, private val en: String, val root: Screen) {
    START("Zuhause", "Home", Screen.Home),
    TOWN("Stadt", "Town", Screen.Town),
    COMPANIONS("Begleiter", "Companions", Screen.Companions),
    STORIES("Storys", "Stories", Screen.Stories);
    // Home is your own town, Town is Velthar where the other players are. World lives in Stories (header button), Profile behind the avatar on Home.
    val label: String get() = tr(de, en)
}

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        showOverLockScreen(intent)
        vm.handleIntent(intent)
    }

    /** A wake-up alarm opens the chat right over the lock screen and switches the display on. */
    private fun showOverLockScreen(intent: android.content.Intent?) {
        if (intent?.hasExtra(app.velthar.notify.Alarms.EXTRA_ALARM) != true) return
        if (android.os.Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        else @Suppress("DEPRECATION") window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
    }
    private fun behindTheLock(open: Boolean) {
        if (open && android.os.Build.VERSION.SDK_INT >= 26) getSystemService(android.app.KeyguardManager::class.java)?.takeIf { it.isKeyguardLocked }?.requestDismissKeyguard(this, null)
        if (android.os.Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(false); setTurnScreenOn(false) }
        else @Suppress("DEPRECATION") window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
    }
    override fun onStart() { super.onStart(); app.velthar.notify.AppVisibility.foreground = true; vm.refreshNotificationPermission(); vm.onResume(); if (app.velthar.ai.SongPlayer.playing == null) app.velthar.ai.Music.resume() }
    override fun onStop() { app.velthar.notify.AppVisibility.foreground = false; vm.flush(); app.velthar.ai.Music.pause(); app.velthar.ai.SongPlayer.pause(); super.onStop() }

    /** In the background the voice model's 250 MB would only make Android close the app sooner. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN && !app.velthar.ai.Speech.speaking) Thread { app.velthar.ai.NaturalVoice.release() }.start()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        showOverLockScreen(intent)
        // Debug builds only: point "Together" at a local test server (am start … -e mpBase http://10.0.2.2:2521/v1/mp).
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) intent?.getStringExtra("mpBase")?.let { app.velthar.ai.Multiplayer.base = it }
        if (savedInstanceState == null) vm.handleIntent(intent)
        setContent {
            VelTheme(vm.data.settings) {
                AppSurface {
                    if (!vm.unlocked) LockScreen(vm)
                    else if (app.velthar.game.Grown.ask(vm.profile)) app.velthar.ui.AgePopup(vm)
                    else if (!vm.profile.onboarded) { vm.screenName = "Onboarding"; OnboardingScreen(vm) }
                    else AppNav(vm)
                }
                DownloadChoiceDialog(vm)
                if (vm.unlocked && vm.profile.onboarded && !app.velthar.game.Grown.ask(vm.profile)) app.velthar.ui.UpdateDialog(vm)
                if (vm.unlocked && !app.velthar.game.Grown.ask(vm.profile)) app.velthar.ui.WhatsNewDialog(vm)
                if (vm.unlocked && vm.profile.onboarded && !vm.whatsNewPending && !vm.showWhatsNew && !app.velthar.game.Grown.ask(vm.profile)) app.velthar.ui.NewNamesDialog(vm)
                app.velthar.ui.WakeCall(vm)
                // Only the alarm may stand over the lock screen, never the rest of the app; whoever answers unlocks first.
                androidx.compose.runtime.LaunchedEffect(vm.waking) { if (vm.waking == null) behindTheLock(vm.answered != null) }
                CelebrationToast(vm)
                if (vm.unlocked) app.velthar.ui.FeedbackButton(vm)
                vm.error?.let { msg ->
                    AlertDialog(
                        onDismissRequest = { vm.error = null },
                        confirmButton = { Button({ vm.error = null }, shapes = ButtonDefaults.shapes()) { Text("OK") } },
                        icon = { Icon(Icons.Default.Info, null) },
                        title = { Text(tr("Hinweis", "Notice")) }, text = { Text(msg) },
                    )
                }
            }
        }
    }
}

/** As bytes: whatever another version of the app wrote there and this one can't read only means starting at home. */
internal val StackSaver = androidx.compose.runtime.saveable.Saver<androidx.compose.runtime.snapshots.SnapshotStateList<Screen>, ByteArray>(
    { s -> java.io.ByteArrayOutputStream().also { b -> java.io.ObjectOutputStream(b).use { it.writeObject(ArrayList(s)) } }.toByteArray() },
    { b -> runCatching { mutableStateListOf<Screen>().apply { (java.io.ObjectInputStream(b.inputStream()).use { it.readObject() } as List<*>).forEach { add(it as Screen) } } }.getOrNull()?.takeIf { it.isNotEmpty() } })

@Composable
fun AppNav(vm: AppViewModel) {
    // The town is the app: you arrive at home, and its gate leads to Velthar or into a story. With the classic tab bar,
    // whoever has an account arrives in Velthar, among the other players.
    val cityUi = !vm.data.settings.tabBar
    var tab by rememberSaveable { mutableStateOf(if (!cityUi && vm.data.settings.mpToken.isNotBlank()) Tab.TOWN else Tab.START) }
    // Where you are survives a turned phone and the app being closed in the background; what a screen remembers (how far
    // you scrolled, say) waits underneath until you are back, and is gone once you have left it.
    val stack = rememberSaveable(saver = StackSaver) { mutableStateListOf<Screen>(tab.root) }
    val kept = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val go: (Screen) -> Unit = { stack.add(it) }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex).let { if (it !in stack) kept.removeState(it.toString()) } }
    fun switchTab(t: Tab) {
        tab = t
        stack.forEach { kept.removeState(it.toString()) }; stack.clear(); stack.add(t.root)
    }
    BackHandler(stack.size > 1 || tab != Tab.START) { if (stack.size > 1) back() else switchTab(Tab.START) }
    // Opened from a notification → jump straight into that chat/story.
    LaunchedEffect(vm.pendingNav) { vm.pendingNav?.let { stack.add(it); vm.pendingNav = null } }
    // Menus have music too; chats, stories and campfires score their own scenes.
    LaunchedEffect(stack.last(), vm.data.settings.music) {
        val top = stack.last()
        if (top !is Screen.Chat && top !is Screen.Play && top !is Screen.Group) vm.scoreScene("menu", vm.menuMood())
    }
    var lastDepth by remember { mutableIntStateOf(1) }
    val forward = stack.size >= lastDepth
    SideEffect { lastDepth = stack.size; vm.screenName = stack.last()::class.simpleName ?: "" }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val atRoot = stack.size == 1

    Scaffold(
        bottomBar = {
            AnimatedVisibility(atRoot && !cityUi, enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(effects),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(effects)) {
                val outline = MaterialTheme.colorScheme.outlineVariant
                ShortNavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
                    modifier = Modifier.drawBehind { drawLine(outline, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1f) }) {
                    Tab.entries.forEach { t ->
                        ShortNavigationBarItem(
                            selected = tab == t,
                            onClick = { switchTab(t) },
                            icon = { Icon(tabIcon(t, tab == t), null) },
                            label = { app.velthar.ui.FitText(t.label, androidx.compose.material3.LocalTextStyle.current) },
                            // Lantern amber marks where you are; crimson stays for the heart.
                            colors = ShortNavigationBarItemDefaults.colors(selectedIndicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer),
                        )
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets.systemBars,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) { pad ->
        // Item pictures: painted ones from the save, and painting when an image engine is ready.
        androidx.compose.runtime.CompositionLocalProvider(app.velthar.ui.LocalWorn provides vm.worn, app.velthar.ui.LocalRegard provides vm.profile.regard, app.velthar.ui.street.LocalStroked provides vm::strokedPet, app.velthar.ui.LocalItemArt provides app.velthar.ui.ItemArt(vm.profile.itemImages, if (vm.canPaint) vm::paintItem else null)) {
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding()) {
            // Expressive motion: springy slide + fade between screens.
            AnimatedContent(
                targetState = stack.last(),
                transitionSpec = {
                    val tabSwitch = initialState in Tab.entries.map { it.root } && targetState in Tab.entries.map { it.root }
                    if (tabSwitch) fadeIn(effects) togetherWith fadeOut(effects)
                    else {
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(spatial) { it / 4 * dir } + fadeIn(effects)) togetherWith
                            (slideOutHorizontally(spatial) { -it / 4 * dir } + fadeOut(effects))
                    }
                },
                label = "nav",
            ) { s -> kept.SaveableStateProvider(s.toString()) {
                when (s) {
                    Screen.Home -> HomeScreen(vm, go) { switchTab(it) }
                    Screen.Companions -> if (cityUi) PushedRoot({ switchTab(Tab.START) }) { CompanionsScreen(vm, go, null) } else CompanionsScreen(vm, go, null)
                    is Screen.EditCharacter -> CharacterEditor(vm, s.id, s.player, back)
                    is Screen.Chat -> ChatScreen(vm, s.id, back, go)
                    Screen.Stories -> if (cityUi) PushedRoot({ switchTab(Tab.START) }) { StoriesScreen(vm, go, null) } else StoriesScreen(vm, go, null)
                    Screen.NewStory -> NewStoryScreen(vm, back) { id -> back(); go(Screen.Play(id)) }
                    is Screen.Play -> PlayScreen(vm, s.id, { go(Screen.Play(it)) }, { go(Screen.Chat(it)) }, { go(Screen.ShareTale(it)) }, back)
                    Screen.World -> PushedRoot(back) { WorldHubScreen(go) }
                    Screen.Villages -> VillagesScreen(vm, go, back)
                    is Screen.VillageDetail -> VillageDetailScreen(vm, s.id, back)
                    is Screen.Visit -> VisitScreen(vm, s.id, back, go)
                    is Screen.VisitInside -> VisitInsideScreen(vm, s.id, s.site, back, go)
                    Screen.Learn -> LearnScreen(vm, back, go)
                    Screen.SkillsScreen -> SkillsScreen(vm, back)
                    Screen.Worlds -> WorldsScreen(vm, back, go)
                    Screen.Profile -> PushedRoot(back) { ProfileScreen(vm, null, go) }
                    Screen.Settings -> SettingsScreen(vm, back)
                    Screen.Preferences -> PreferencesScreen(vm, back)
                    Screen.Gallery -> GalleryScreen(vm, back, go)
                    Screen.Stickers -> StickerScreen(vm, back)
                    Screen.Find -> FindScreen(vm, go, back)
                    Screen.Bag -> BagScreen(vm, back)
                    is Screen.Chronicle -> ChronicleScreen(vm, s.charId, back, go)
                    Screen.LifeBook -> LifeBookScreen(vm, back, go)
                    Screen.Training -> TrainingScreen(vm, back)
                    Screen.Kitchen -> KitchenScreen(vm, back)
                    Screen.Goals -> GoalsScreen(vm, back)
                    is Screen.Group -> GroupChatScreen(vm, s.id, back, go)
                    is Screen.Games -> GamesScreen(vm, s.with, back, go)
                    is Screen.Tell -> TellScreen(vm, s.with, back, go)
                    is Screen.Mystery -> CaseScreen(vm, s.with, back)
                    is Screen.Court -> TrialScreen(vm, s.with, back)
                    is Screen.Market -> MarketScreen(vm, back)
                    is Screen.StoryHub -> StoryHubScreen(vm, { id -> back(); go(Screen.Play(id)) }, back)
                    is Screen.ShareTale -> ShareTaleScreen(vm, s.id, back)
                    is Screen.Cults -> CultScreen(vm, { id -> back(); go(Screen.Play(id)) }, back)
                    is Screen.Embassy -> EmbassyScreen(vm, back)
                    is Screen.Heist -> CoupScreen(vm, s.with, back, go)
                    Screen.AskAll -> AskAllScreen(vm, back, go)
                    is Screen.Gaps -> GapsScreen(vm, s.with, back, go)
                    is Screen.StripPoker -> StripScreen(vm, s.with, back, go)
                    is Screen.DontBlush -> BlushScreen(vm, s.with, back, go)
                    is Screen.Dice -> DiceScreen(vm, s.with, back, go)
                    is Screen.Board -> BoardScreen(vm, s.with, back, go)
                    is Screen.WhoIsIt -> GuessScreen(vm, s.with, back, go)
                    is Screen.TwoTruths -> TruthsScreen(vm, s.with, back, go)
                    is Screen.Werewolf -> WolfScreen(vm, s.with, back, go)
                    is Screen.LifeMap -> LifeMapScreen(vm, s.focus, back, go)
                    Screen.Library -> LibraryScreen(vm, back)
                    Screen.Town -> TownScreen(vm, go, null) { switchTab(Tab.START) }
                    Screen.Together -> TownScreen(vm, go, back) { switchTab(Tab.START) }
                    is Screen.Room -> RoomScreen(vm, s.id, back, go)
                    is Screen.Inside -> InsideScreen(vm, s.map, s.site, back, go) { switchTab(it) }
                    Screen.Community -> CommunityScreen(vm, back) { id -> go(Screen.Chat(id)) }
                    is Screen.CompanionWizard -> CompanionWizard(vm, s.templateId, back) { id -> back(); go(Screen.Chat(id)) }
                } }
            }
            ImageJobBar(vm, Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
        }
        }
    }
}

private fun tabIcon(t: Tab, selected: Boolean) = when (t) {
    Tab.START -> if (selected) androidx.compose.material.icons.Icons.Filled.Home else androidx.compose.material.icons.Icons.Outlined.Home
    Tab.TOWN -> if (selected) androidx.compose.material.icons.Icons.Filled.LocationCity else androidx.compose.material.icons.Icons.Outlined.LocationCity
    Tab.COMPANIONS -> if (selected) androidx.compose.material.icons.Icons.Filled.Favorite else androidx.compose.material.icons.Icons.Outlined.FavoriteBorder
    Tab.STORIES -> if (selected) androidx.compose.material.icons.Icons.Filled.AutoStories else androidx.compose.material.icons.Icons.Outlined.AutoStories
}

/** Screens opened from the town rather than a tab (World, Profile; Stories and Companions without the tab bar) get a back arrow above their big title. */
@Composable
private fun PushedRoot(back: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        IconButton(back, modifier = Modifier.padding(start = 8.dp, top = 8.dp).hairline(androidx.compose.foundation.shape.CircleShape)) {
            Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück", "Back"), tint = MaterialTheme.colorScheme.primary)
        }
        Box(Modifier.weight(1f)) { content() }
    }
}
