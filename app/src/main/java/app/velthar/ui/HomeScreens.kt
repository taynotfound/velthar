package app.velthar.ui

import app.velthar.data.label
import app.velthar.data.tr

import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.graphics.shapes.RoundedPolygon
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.ai.Prompts

@Composable
fun LockScreen(vm: AppViewModel) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(96.dp).clip(MaterialShapes.Cookie12Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Lock, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(20.dp))
        Text("Velthar", style = MaterialTheme.typography.displayMediumEmphasized)
        Text(tr("Die Schönheit hat Zähne.", "Beauty has teeth."), color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            pin, { pin = it; wrong = false }, label = { Text("Code") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), shape = MaterialTheme.shapes.extraLarge,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), isError = wrong,
        )
        Spacer(Modifier.height(12.dp))
        Button({ wrong = !vm.tryUnlock(pin) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 56.dp)) { Text(tr("Entsperren", "Unlock"), style = MaterialTheme.typography.titleMedium) }
    }
}

private val MASCOT_TIPS get() = listOf(
    tr("Pip räuspert sich: »Ein Geschenk in Velthar ist selten nur ein Geschenk. Lies erst das Kleingedruckte.«", "Pip clears his throat: “A gift in Velthar is rarely just a gift. Read the fine print first.”"),
    tr("Pip zupft an deinem Ärmel: »Der Händler hat nicht alles. Wirklich nicht. Hör auf zu fragen.«", "Pip tugs at your sleeve: “The merchant doesn't have everything. Really not. Stop asking.”"),
    tr("Pip: »Lerneinheiten bringen Münzen. Und Bildung. Hauptsächlich Münzen.«", "Pip: “Lessons bring coins. And education. Mostly coins.”"),
    tr("Pip, streng: »Benimm dich bei der Runenmeisterin. Oder zumindest… stilvoll.«", "Pip, sternly: “Behave around the rune mistress. Or at least… with style.”"),
    tr("Pip: »Ein niedliches Tier ist keine Sicherheitsgarantie. Ich zum Beispiel beiße.«", "Pip: “A cute animal is no guarantee of safety. I, for one, bite.”"),
)

/**
 * The start page is a look into the town: who is where right now and with whom, who has become friends,
 * where you left off. What needs you (setup, gifts, daily questions) sits quietly around that scene.
 */
@Composable
fun HomeScreen(vm: AppViewModel, go: (Screen) -> Unit, switchTab: (app.velthar.Tab) -> Unit) {
    val p = vm.profile
    val cs = MaterialTheme.colorScheme
    var showDaily by remember { mutableStateOf(false) }
    var showGazette by remember { mutableStateOf(false) }
    val now = rememberNow()
    val people = remember(p.characters) { vm.lifeMates }
    // Not on every recomposition: each spot plays out the whole cast's day plan.
    val spots = remember(now, people, p.chats) { people.map { vm.spotOf(it, now) }.sortedByDescending { (if (it.place != null) 4 else 0) + it.company.size } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // ---- header: greeting, the time in town, your face (profile)
        Row(Modifier.fillMaxWidth().padding(start = Gap.page, end = Gap.page, top = Gap.xl), verticalAlignment = Alignment.CenterVertically) {
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            val greet = when (hour) {
                in 5..10 -> tr("Guten Morgen", "Good morning")
                in 11..17 -> tr("Hallo", "Hello")
                in 18..22 -> tr("Guten Abend", "Good evening")
                else -> tr("Noch wach", "Still awake")
            }
            Column(Modifier.weight(1f)) {
                // A long name broke mid-word in display size: smaller type, never more than two lines.
                Text("$greet, ${p.name}", style = if (p.name.length > 10) MaterialTheme.typography.headlineSmallEmphasized else MaterialTheme.typography.headlineMediumEmphasized,
                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                val out = spots.count { it.place != null }
                Text(app.velthar.game.Life.clock(now) + " · " + when {
                    people.isEmpty() -> tr("Velthar wartet auf dich", "Velthar is waiting for you")
                    out == 0 -> tr("alle sind bei dir", "everyone is with you")
                    else -> tr("$out unterwegs in der Stadt", "$out out in town")
                }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
            // Profile (player, preferences, saves, settings) lives behind your own face, not in a tab.
            Box(Modifier.size(52.dp).clip(androidx.compose.foundation.shape.CircleShape).border(1.5.dp, cs.primary.copy(alpha = 0.7f), androidx.compose.foundation.shape.CircleShape)
                .clickable(onClickLabel = tr("Profil öffnen", "Open profile")) { go(Screen.Profile) }, contentAlignment = Alignment.Center) {
                vm.playerCharacter?.let { CharacterAvatar(it, 46.dp) }
                    ?: Text(p.name.take(1).uppercase(), style = MaterialTheme.typography.titleLargeEmphasized, color = cs.primary)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(top = Gap.m), horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalAlignment = Alignment.CenterVertically) {
            // Tap a number: Pip explains what it is and what it's good for.
            var explain by remember { mutableStateOf<PipTopic?>(null) }
            IconPill(Icons.Default.Toll, "${p.coins}", tr("Münzen", "Coins")) { explain = PipTopic.COINS }
            IconPill(Icons.AutoMirrored.Filled.Chat, "${p.freeMessagesLeft}", tr("Freinachrichten heute", "Free messages today")) { explain = PipTopic.MESSAGES }
            IconPill(Icons.Default.Star, "Lv ${p.level}", "Level") { explain = PipTopic.LEVEL }
            if (p.streak >= 2) IconPill(Icons.Default.LocalFireDepartment, "${p.streak}", tr("Tage in Folge – ein verpasster Tag pro Woche zählt nicht", "Days in a row – one missed day a week doesn't count")) { explain = PipTopic.STREAK }
            explain?.let { PipExplainDialog(it) { explain = null } }
        }

        Column(Modifier.padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Spacer(Modifier.height(Gap.xs))
            // Only what needs attention right now.
            if (!vm.anyProviderReady) NoticeRow(Icons.Default.Bolt, tr("KI einrichten", "Set up AI"), tr("Kostenlos mit OpenRouter oder direkt auf dem Handy.", "Free with OpenRouter or right on the phone."), cs.error) { go(Screen.Settings) }
            vm.downloads.firstOrNull()?.let { d -> DownloadCard(vm, d) }
            UpdateBanner(vm)
            // Today's gift from a companion: a small surprise that says "someone thought of you".
            p.lastGift.takeIf { it.isNotBlank() }?.let { g ->
                val (cid, text) = g.substringBefore('|') to g.substringAfter('|')
                vm.character(cid)?.let { c -> GiftCard(c, text, onOpen = { vm.dismissGift(); go(Screen.Chat(c.id)) }, onDismiss = { vm.dismissGift() }) }
            }
            // Back after a few days: the companions got up to things without you.
            p.awayNews.takeIf { it.isNotBlank() }?.let { news -> AwayNews(news, onOpen = { vm.dismissAwayNews(); go(Screen.Chronicle(null)) }, onDismiss = { vm.dismissAwayNews() }) }
        }

        // ---- the town right now: portraits as windows, each with what they're doing
        if (people.isEmpty()) {
            Column(Modifier.padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                SectionTitle(tr("Velthar ist noch still", "Velthar is still quiet"))
                NoticeRow(Icons.Default.PersonAdd, tr("Begleiter erschaffen", "Create companion"), tr("Oder nimm eine fertige Figur aus Velthar.", "Or take a ready-made character from Velthar."), cs.tertiary) { switchTab(app.velthar.Tab.COMPANIONS) }
                NoticeRow(Icons.Default.AutoStories, tr("Story starten", "Start story"), tr("Ein Abenteuer mit Erzähler.", "An adventure with a narrator."), cs.primary) { go(Screen.NewStory) }
            }
        } else {
            SectionRow(tr("Jetzt in der Stadt", "In town right now"), tr("Karte", "Map")) { go(Screen.LifeMap()) }
            androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.m)) {
                items(spots.size, key = { spots[it].c.id }) { i -> NowWindow(spots[i]) { go(Screen.Chat(spots[i].c.id)) } }
            }
        }

        Column(Modifier.padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            // Group chats pop up when companions happen to meet on the map, and vanish once they part.
            val groups = remember(now, p.characters, p.chats) { vm.gatherings(now) }
            groups.take(2).forEach { (place, together) ->
                Gathering(place, together) { go(Screen.Play(vm.joinGathering(place, together))) }
            }

            // The live map of the town most of them live in.
            val homes = remember(people) { people.groupBy { app.velthar.game.Life.mapOf(it).id } }
            homes.maxByOrNull { it.value.size }?.key?.let { mapId ->
                val map = app.velthar.game.Life.map(mapId)
                val here = spots.filter { s -> homes[mapId].orEmpty().any { it.id == s.c.id } }
                SectionTitle(map.name.substringBefore(" –"))
                TownMap(map, here, null, { go(Screen.LifeMap(it)) }, Modifier.fillMaxWidth().aspectRatio(1.35f), compact = true)
            }
            // The gate out of your own town leads to Velthar, where the other players are.
            NoticeRow(Icons.Default.LocationCity, tr("Durchs Tor nach Velthar", "Through the gate to Velthar"),
                tr("Die Stadt aller Spieler: Marktplatz, Taverne, gemeinsame Abenteuer.", "The town of all players: market square, tavern, shared adventures."), cs.primary) { switchTab(app.velthar.Tab.TOWN) }

            // Friendships among them: they meet on the map without you and tell each other things.
            val ids = people.map { it.id }.toSet()
            val bonds = remember(people) {
                people.flatMap { a -> a.bonds.filter { it.id in ids && a.id < it.id }.map { a to it } }.sortedByDescending { it.second.lastMet }.take(3)
            }
            val gazette = remember(people, p.talks) { app.velthar.game.Gazette.week(people, p.talks) }
            if (gazette.isNotEmpty()) NoticeRow(Icons.Default.Newspaper, tr("Der Velthar-Bote", "The Velthar Gazette"),
                tr("Die Woche in der Stadt · ${gazette.size} Meldungen", "The week in town · ${gazette.size} stories"), cs.secondary) { showGazette = true }
            // What two of them said when they met without you – the latest one you haven't read.
            val talk = p.talks.lastOrNull { !it.seen && System.currentTimeMillis() - it.time < 3 * 86_400_000L }
            if (bonds.isNotEmpty() || talk != null) SectionTitle(tr("Unter ihnen", "Among them"))
            talk?.let { t -> OverheardCard(t, vm::character, onDismiss = { vm.markTalkSeen(t) }) }
            if (bonds.isNotEmpty()) {
                bonds.forEach { (a, b) -> vm.character(b.id)?.let { o -> BondRow(a, o, b) { go(Screen.Chat(a.id)) } } }
            }

            // Continue where you left off: the last companion with what they want to tell you, the last story at its cliffhanger.
            val lastChat = remember(p.chats) { p.chats.filter { it.messages.isNotEmpty() }.maxByOrNull { it.messages.last().time } }
            val lastStory = remember(p.stories) { p.stories.filter { it.messages.isNotEmpty() }.maxByOrNull { it.lastPlayed } }
            if (lastChat != null || lastStory != null) SectionTitle(tr("Weitermachen", "Continue"))
            lastChat?.let { ch -> vm.character(ch.characterId) }?.let { c ->
                val teaser = c.nextNudge.takeIf { it.isNotBlank() && System.currentTimeMillis() - (lastChat.messages.last().time) > 3_600_000L }
                    ?: lastChat.messages.last().text
                ContinueChat(c, teaser) { go(Screen.Chat(c.id)) }
            }
            lastStory?.let { st ->
                val hook = remember(st.messages) { app.velthar.notify.Notify.cliffhanger(st.messages.lastOrNull { it.role == "assistant" }?.text.orEmpty()) }
                val tpl = app.velthar.data.Templates.STORIES.firstOrNull { it.title == st.title }
                ContinueStory(st.id, tpl?.emoji ?: "📖", st.title, hook.ifBlank { st.state.location.ifBlank { st.genre } }) { go(Screen.Play(st.id)) }
            }

            if (vm.dailyQuestionsPending || p.prefs.lifeNow.isBlank() && p.prefs.lifeLoves.isBlank() && p.prefs.lifeHeavy.isBlank() && p.prefs.lifeNotes.isEmpty()) Spacer(Modifier.height(Gap.m))
            if (vm.dailyQuestionsPending) NoticeRow(Icons.Default.QuestionAnswer, tr("2 Tagesfragen warten", "2 daily questions waiting"), tr("Eine Minute, +20 Münzen.", "One minute, +20 coins."), cs.primary) { showDaily = true }
            // The game can only feel personal if it knows something about this player.
            if (p.prefs.lifeNow.isBlank() && p.prefs.lifeLoves.isBlank() && p.prefs.lifeHeavy.isBlank() && p.prefs.lifeNotes.isEmpty())
                NoticeRow(Icons.Default.Favorite, tr("Erzähl Velthar von dir", "Tell Velthar about you"),
                    tr("Zwei Zeilen über dein echtes Leben – Figuren reagieren auf den Ton, nicht auf die Fakten.", "Two lines about your real life – characters respond to the tone, not the facts."), Heart.color) { go(Screen.Profile) }

            Row(Modifier.padding(top = Gap.l, bottom = Gap.xl), verticalAlignment = Alignment.Top) {
                Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                    Text("🦉", fontSize = 20.sp)
                }
                Spacer(Modifier.width(Gap.m))
                Text(remember(p) { vm.mascotLine() ?: MASCOT_TIPS.random() }, style = StoryText.copy(fontSize = 15.sp, lineHeight = 23.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                    color = cs.onSurfaceVariant)
            }
        }
    }
    if (showDaily) DailyQuestionsDialog(vm) { showDaily = false }
    if (showGazette) GazetteDialog(app.velthar.game.Gazette.week(vm.profile.characters.filter { !it.isPlayer && !it.dead }, vm.profile.talks)) { showGazette = false }
}

/** A section title with a text action on the right ("Karte"). */
@Composable
private fun SectionRow(title: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = Gap.page, end = Gap.s, top = Gap.xl, bottom = Gap.s), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.weight(1f))
        TextButton(onAction) { Text(action); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp)) }
    }
}

/** One companion seen through a window: portrait, where they are, what they're doing, who they're with. */
@Composable
private fun NowWindow(s: Spot, onClick: () -> Unit) {
    PortraitWindow(s.c, Modifier.width(152.dp).height(212.dp), onClick, tr("${shortName(s.c)} schreiben", "Write to ${shortName(s.c)}")) {
        if (s.company.isNotEmpty()) {
            AvatarStack(s.company, 26.dp, ring = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.5f))
            Spacer(Modifier.height(Gap.xs))
        }
        Text(shortName(s.c), style = MaterialTheme.typography.titleMediumEmphasized, color = OnImage, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.place?.let { "${it.emoji} ${it.name}" } ?: tr("bei dir", "with you"), style = MaterialTheme.typography.labelMedium, color = OnImage, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Text(s.doing.removePrefix(tr("ist bei dir · ", "is with you · ")) + (s.company.takeIf { it.isNotEmpty() }?.joinToString(", ", tr(" · mit ", " · with ")) { shortName(it) } ?: ""),
            style = MaterialTheme.typography.bodySmall, color = OnImageDim, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/** Companions who happen to be together right now: sit down with them. */
@Composable
private fun Gathering(place: app.velthar.game.Place, people: List<app.velthar.data.Character>, onJoin: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().padding(top = Gap.s), shape = MaterialTheme.shapes.large, color = cs.tertiaryContainer.copy(alpha = 0.55f),
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.tertiary.copy(alpha = 0.4f))) {
        Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
            AvatarStack(people, 40.dp, ring = cs.tertiaryContainer)
            Spacer(Modifier.width(Gap.m))
            Column(Modifier.weight(1f)) {
                Text(people.joinToString(" & ") { shortName(it) }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text("${place.emoji} ${place.at} · " + tr("gerade zusammen", "together right now"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            FilledTonalButton(onJoin, shapes = ButtonDefaults.shapes()) { Text(tr("Dazusetzen", "Join")) }
        }
    }
}

/** Two companions and how they get on: met on the map, without you. */
@Composable
private fun BondRow(a: app.velthar.data.Character, b: app.velthar.data.Character, bond: app.velthar.data.Bond, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).heightIn(min = 56.dp).padding(vertical = Gap.xs), verticalAlignment = Alignment.CenterVertically) {
        AvatarStack(listOf(a, b), 40.dp, ring = cs.background)
        Spacer(Modifier.width(Gap.m))
        Column(Modifier.weight(1f)) {
            Text("${shortName(a)} & ${shortName(b)}", style = MaterialTheme.typography.titleSmall)
            Text(app.velthar.game.Bonds.line(bond), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

/** The last chat: their portrait and the line they left you with. */
@Composable
private fun ContinueChat(c: app.velthar.data.Character, line: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            PortraitFill(c, Modifier.width(84.dp).fillMaxHeight().heightIn(min = 104.dp))
            Column(Modifier.weight(1f).padding(Gap.l)) {
                Text(c.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(renderEmphasis(line.take(160), cs.onSurfaceVariant), style = StoryText.copy(fontSize = 14.sp, lineHeight = 21.sp), maxLines = 3,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = Gap.xs))
            }
        }
    }
}

/** The last story, as the book it is, with its cliffhanger. */
@Composable
private fun ContinueStory(id: String, emoji: String, title: String, hook: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
            BookCover(visualSeed(id), Modifier.width(64.dp).height(88.dp)) {
                Spacer(Modifier.weight(1f)); Text(emoji, fontSize = 22.sp); Spacer(Modifier.weight(1f))
            }
            Column(Modifier.weight(1f).padding(start = Gap.l)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2)
                Text(hook, style = StoryText.copy(fontSize = 14.sp, lineHeight = 21.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                    color = cs.onSurfaceVariant, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = Gap.xs))
            }
        }
    }
}

/** Back after a few days: what happened without you. */
@Composable
private fun AwayNews(news: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.tertiary.copy(alpha = 0.5f))) {
        Row(Modifier.padding(start = Gap.l, top = Gap.m, bottom = Gap.m), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(tr("Ohne dich war was los", "Things happened without you"), style = MaterialTheme.typography.titleSmall, color = cs.tertiary)
                Text(news, style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp), maxLines = 4, modifier = Modifier.padding(top = Gap.xs))
                Text(tr("Antippen für die Chronik · frag sie selbst", "Tap for the chronicle · ask them yourself"), style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant, modifier = Modifier.padding(top = Gap.xs))
            }
            IconButton(onDismiss) { Icon(Icons.Default.Close, tr("Schließen", "Close")) }
        }
    }
}

@Composable
private fun GazetteDialog(items: List<app.velthar.game.Gazette.Item>, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Der Velthar-Bote", "The Velthar Gazette"), style = StoryText.copy(fontSize = 26.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                Text(tr("Die Woche in der Stadt", "The week in town"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                HorizontalDivider(Modifier.padding(top = Gap.s), thickness = 2.dp, color = cs.outline)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
                items.forEach { i ->
                    Column {
                        Text("${i.emoji} ${i.title}", style = StoryText.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold))
                        Text(i.text, style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp), color = cs.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(tr("Zusammenfalten", "Fold it up")) } },
    )
}

@Composable
fun OverheardCard(t: app.velthar.data.Talk, character: (String) -> app.velthar.data.Character?, onDismiss: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val a = character(t.a); val b = character(t.b)
    fun short(id: String) = character(id)?.name?.substringBefore(' ') ?: "?"
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.secondary.copy(alpha = 0.45f))) {
        Column(Modifier.padding(start = Gap.l, top = Gap.m, bottom = Gap.m, end = if (onDismiss == null) Gap.l else 0.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (a != null) CharacterAvatar(a, 28.dp)
                if (b != null) Box(Modifier.offset(x = (-8).dp)) { CharacterAvatar(b, 28.dp) }
                Column(Modifier.weight(1f).padding(start = Gap.xs)) {
                    Text(tr("Mitgehört", "Overheard") + " · ${short(t.a)} & ${short(t.b)}", style = MaterialTheme.typography.titleSmall, color = cs.secondary)
                    Text(listOf(t.place, t.topic).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
                onDismiss?.let { IconButton(it) { Icon(Icons.Default.Close, tr("Gelesen", "Read")) } }
            }
            t.lines.forEach { l ->
                Text(androidx.compose.ui.text.buildAnnotatedString {
                    withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) { append(short(l.who) + ": ") }
                    append(l.text)
                }, style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp), modifier = Modifier.padding(top = Gap.xs, end = Gap.l))
            }
        }
    }
}

@Composable
fun IconPill(icon: ImageVector, text: String, description: String, onClick: () -> Unit = {}) =
    Surface(onClick = onClick, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.heightIn(min = 40.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, description, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.onSurface)
        }
    }

@Composable
private fun DownloadCard(vm: AppViewModel, d: app.velthar.ai.DownloadStatus) {
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Download, null)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (d.file == app.velthar.ai.ImageGen.PRESET.file) tr("Bildmodell fürs Handy", "Image model for the phone") else tr("KI-Modell fürs Handy", "AI model for the phone"), style = MaterialTheme.typography.titleMediumEmphasized)
                    Text(d.label.ifBlank { tr("Wird vorbereitet …", "Preparing …") }, style = MaterialTheme.typography.bodyMedium)
                }
            }
            WavyProgress(d.progress)
            Row {
                if (d.waitingForWifi || d.bytes == 0L) TextButton({ vm.downloadNowOverMobile(d.file) }) { Text(tr("Über mobile Daten", "Over mobile data")) }
                Spacer(Modifier.weight(1f))
                TextButton({ vm.cancelDownload(d.file) }) { Text(tr("Abbrechen", "Cancel")) }
            }
        }
    }
}

@Composable
private fun DailyQuestionsDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val (q1, q2) = vm.dailyQuestions()
    var step by remember { mutableIntStateOf(0) }
    var a1 by remember { mutableStateOf("") }
    var a2 by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text("🦉", fontSize = 28.sp) },
        title = { Text(tr("Frage ${step + 1} von 2", "Question ${step + 1} of 2"), style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Column {
                Text(if (step == 0) q1 else q2, style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(if (step == 0) a1 else a2, { if (step == 0) a1 = it else a2 = it },
                    Modifier.fillMaxWidth().padding(top = 12.dp), shape = MaterialTheme.shapes.large, placeholder = { Text(tr("Deine Antwort …", "Your answer …")) })
            }
        },
        confirmButton = {
            Button({
                if (step == 0) step = 1 else { vm.answerDaily(a1, a2); onDismiss() }
            }, shapes = ButtonDefaults.shapes(), enabled = (if (step == 0) a1 else a2).isNotBlank() || step == 1 && a1.isNotBlank()) {
                Text(if (step == 0) tr("Weiter", "Next") else tr("Fertig · +20", "Done · +20"))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr("Später", "Later")) } },
    )
}

/** Questionnaire + preference settings; used in onboarding and profile screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreferencesEditor(vm: AppViewModel) {
    val prefs = vm.profile.prefs
    fun upd(f: (app.velthar.data.Preferences) -> app.velthar.data.Preferences) = vm.updateProfile { it.copy(prefs = f(it.prefs)) }

    SectionTitle(tr("Dein Leben (bleibt auf deinem Handy)", "Your life (stays on your phone)"))
    Text(tr("Velthar nutzt das für Ton, Themen und Nähe – nie als Weltwissen. Figuren sprechen es nicht aus, sie reagieren darauf.", "Velthar uses this for tone, themes and closeness – never as world knowledge. Characters don't say it out loud, they respond to it."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    var lifeNow by remember { mutableStateOf(prefs.lifeNow) }
    OutlinedTextField(lifeNow, { lifeNow = it; upd { p -> p.copy(lifeNow = it) } }, Modifier.fillMaxWidth().padding(top = 6.dp),
        label = { Text(tr("Was ist gerade los? (Arbeit, Schule, Menschen, Pläne)", "What's going on? (work, school, people, plans)")) })
    var lifeLoves by remember { mutableStateOf(prefs.lifeLoves) }
    OutlinedTextField(lifeLoves, { lifeLoves = it; upd { p -> p.copy(lifeLoves = it) } }, Modifier.fillMaxWidth(),
        label = { Text(tr("Was dir gerade Freude macht", "What's bringing you joy right now")) })
    var lifeHeavy by remember { mutableStateOf(prefs.lifeHeavy) }
    OutlinedTextField(lifeHeavy, { lifeHeavy = it; upd { p -> p.copy(lifeHeavy = it) } }, Modifier.fillMaxWidth(),
        label = { Text(tr("Was dich gerade belastet (dann ist Velthar sanfter)", "What's weighing on you (Velthar will be gentler)")) })
    if (prefs.lifeNotes.isNotEmpty()) {
        Text(tr("Aus deinen Tagesfragen", "From your daily questions"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
        prefs.lifeNotes.takeLast(3).forEach { n -> Text("• $n", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        TextButton({ upd { p -> p.copy(lifeNotes = emptyList()) } }) { Text(tr("Notizen löschen", "Clear notes")) }
    }

    SectionTitle(tr("Deine Figur", "Your character"))
    Text(tr("Geschlecht", "Gender"), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        app.velthar.data.Identity.GENDERS.forEach { (k, l) -> FilterChip(prefs.gender == k, shape = MaterialTheme.shapes.medium, onClick = { upd { it.copy(gender = k) } }, label = { Text(l) }) }
    }
    TransChip(prefs.trans) { v -> upd { it.copy(trans = v) } }
    Text(tr("Fühlt sich hingezogen zu", "Attracted to"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        app.velthar.data.Identity.ATTRACTION.forEach { (k, l) -> FilterChip(prefs.attraction == k, shape = MaterialTheme.shapes.medium, onClick = { upd { it.copy(attraction = k) } }, label = { Text(l) }) }
    }
    SectionTitle(tr("Was möchtest du mit Charakteren erleben?", "What do you want to experience with characters?"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Prompts.EXPERIENCES.forEach { e ->
            FilterChip(e in prefs.experiences, shape = MaterialTheme.shapes.medium, onClick = { upd { p -> p.copy(experiences = if (e in p.experiences) p.experiences - e else p.experiences + e) } }, label = { Text(label(e)) })
        }
    }
    SectionTitle(tr("Stil", "Style"))
    LabeledSlider(tr("Einstieg: sanft (0) ↔ ruckartig (10)", "Scene entry: gentle (0) ↔ abrupt (10)"), prefs.entrySoftness, 0, 10) { v -> upd { it.copy(entrySoftness = v) } }
    SwitchRow(tr("Harte, direkte Sprache", "Harsh, direct language"), prefs.hardLanguage) { v -> upd { it.copy(hardLanguage = v) } }
    var dialect by remember { mutableStateOf(prefs.dialect) }
    OutlinedTextField(dialect, { dialect = it; upd { p -> p.copy(dialect = it) } }, Modifier.fillMaxWidth(), label = { Text(tr("Dialekt (optional)", "Dialect (optional)")) })
    var fav by remember { mutableStateOf(prefs.favCharacters) }
    OutlinedTextField(fav, { fav = it; upd { p -> p.copy(favCharacters = it) } }, Modifier.fillMaxWidth(), label = { Text(tr("Coolste Charaktere aus Buch/Film/Spiel", "Coolest characters from books/films/games")) })
    var hot by remember { mutableStateOf(prefs.hotCharacters) }
    OutlinedTextField(hot, { hot = it; upd { p -> p.copy(hotCharacters = it) } }, Modifier.fillMaxWidth(), label = { Text(tr("Heißeste Charaktere", "Hottest characters")) })
    var fr by remember { mutableStateOf(prefs.friendCharacters) }
    OutlinedTextField(fr, { fr = it; upd { p -> p.copy(friendCharacters = it) } }, Modifier.fillMaxWidth(), label = { Text(tr("Charaktere, die du gern als Freunde hättest", "Characters you'd like as friends")) })

    SectionTitle(tr("Persönlichkeit, Liebe & Beziehungen", "Personality, love & relationships"))
    Prompts.ONBOARDING_QUESTIONS.forEach { q ->
        var a by remember(q) { mutableStateOf(prefs.answers[q].orEmpty()) }
        OutlinedTextField(a, { a = it; upd { p -> p.copy(answers = p.answers + (q to it)) } }, Modifier.fillMaxWidth().padding(vertical = 2.dp), label = { Text(q) })
    }
}


@Composable
private fun GiftCard(c: app.velthar.data.Character, text: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "gift")
    val wob by t.animateFloat(-6f, 6f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "wob")
    Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f))) {
        Row(Modifier.padding(start = Gap.m, top = Gap.m, bottom = Gap.m), verticalAlignment = Alignment.CenterVertically) {
            Box {
                CharacterAvatar(c, 52.dp)
                Text("🎁", fontSize = 20.sp, modifier = Modifier.align(Alignment.BottomEnd).offset(6.dp, 4.dp).graphicsLayer { rotationZ = wob })
            }
            Spacer(Modifier.width(Gap.l))
            Column(Modifier.weight(1f)) {
                Text(tr("Von ${shortName(c)}, für dich", "From ${shortName(c)}, for you"), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(tr("Liegt in deiner Tasche · Bedank dich", "It's in your bag · Say thanks"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            IconButton(onDismiss) { Icon(Icons.Default.Close, tr("Schließen", "Close")) }
        }
    }
}
