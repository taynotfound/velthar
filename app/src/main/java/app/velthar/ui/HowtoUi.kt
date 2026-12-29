package app.velthar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Howto
import app.velthar.game.Rounds
import kotlinx.coroutines.delay

/** How this game goes, told in one or two voices of the player's choice. Open until it was played once, then folded away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HowtoCard(vm: AppViewModel, game: String, played: Boolean = vm.profile.rounds.any { it.game == game }) { val p = vm.profile; val told = Howto.tell(game, p); if (told.isEmpty()) return
    val type = MaterialTheme.typography; val cs = MaterialTheme.colorScheme; var open by remember(game) { mutableStateOf(!played) }
    Surface(onClick = { open = !open }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = cs.surfaceContainerHigh) { Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text(tr("So geht’s", "How it goes"), Modifier.weight(1f), style = type.titleMedium); Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) tr("Einklappen", "Fold") else tr("Aufklappen", "Unfold"), tint = cs.onSurfaceVariant) }
        if (open) { told.forEach { (t, text) -> Row(verticalAlignment = Alignment.Top) { Text(shown(t.emoji), Modifier.padding(end = Gap.m), fontSize = 24.sp); Text(text, style = type.bodyLarge) } }
            val on = Howto.chosen(p); val all = Howto.tones(p)
            if (all.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { all.forEach { t -> FilterChip(t in on, { vm.updateProfile { Howto.tap(it, t) } }, { Text(t.label) }) } } } } } }

/** Somebody would like to play. One tap and you do, another and they leave it for today. */
@Composable
internal fun WishBar(c: Character, game: String, day: Long, no: () -> Unit, yes: () -> Unit) = Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
    Row(Modifier.padding(start = Gap.m), verticalAlignment = Alignment.CenterVertically) { Text(shown(Rounds.emoji(game)), fontSize = 26.sp)
        Column(Modifier.weight(1f).padding(horizontal = Gap.m, vertical = Gap.s)) { Text(Rounds.asks(c, game, day), style = MaterialTheme.typography.bodyMedium); Text(tr("${shortName(c)} will spielen", "${shortName(c)} wants to play"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        TextButton(yes) { Text(tr("Los", "Let's")) }; IconButton(no) { Icon(Icons.Default.Close, tr("Heute nicht", "Not today")) } } }
/** Where a wished game is played. */
internal fun wished(game: String, who: String): app.velthar.Screen = listOf(who).let { w -> when (game) { Rounds.WOLF -> app.velthar.Screen.Werewolf(w); Rounds.DICE -> app.velthar.Screen.Dice(w); Rounds.GAPS -> app.velthar.Screen.Gaps(w); Rounds.TRUTHS -> app.velthar.Screen.TwoTruths(w); Rounds.GUESS -> app.velthar.Screen.WhoIsIt(w); Rounds.STRIP -> app.velthar.Screen.StripPoker(w); Rounds.BLUSH -> app.velthar.Screen.DontBlush(w); else -> app.velthar.Screen.Board(w) } }

/** Tests set this to see a hint at once. */
internal var hintNow = false
/**
 * A quiet word for somebody who seems stuck: only after a while without anything happening ([still] changes with every step), twice at
 * most in a lifetime, and never again once they got there on their own ([done]).
 */
@Composable
internal fun Quietly(vm: AppViewModel, key: String, text: String, still: Any?, done: Boolean = false, wait: Long = 18_000, modifier: Modifier = Modifier) { var up by remember(key) { mutableStateOf(hintNow) }; val seen = vm.profile.hinted[key] ?: 0
    LaunchedEffect(key, done) { if (done && seen < 9) vm.updateProfile { it.copy(hinted = it.hinted + (key to 9)) } }
    LaunchedEffect(key, still, done) { if (hintNow) return@LaunchedEffect; up = false; if (allThere || done || seen >= 2) return@LaunchedEffect; delay(wait); up = true; vm.updateProfile { it.copy(hinted = it.hinted + (key to (it.hinted[key] ?: 0) + 1)) }; delay(9_000); up = false }
    AnimatedVisibility(up && !done, modifier, enter = fadeIn(), exit = fadeOut()) { Surface(onClick = { up = false }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f), contentColor = MaterialTheme.colorScheme.inverseOnSurface) { Text(text, Modifier.padding(horizontal = Gap.m, vertical = Gap.s), style = MaterialTheme.typography.bodyMedium) } } }

/** Shame in the editor: as they are, or set by hand. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShamePicker(c: Character, change: (Int) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Gap.xs)) { val s = app.velthar.game.Shame
    Text(tr("Schamgefühl", "Sense of shame"), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { FilterChip(c.shame == 0, { change(0) }, { Text(tr("Von Natur aus: ", "By nature: ") + s.word(s.nature(c.copy(shame = 0)))) }); s.WAYS.forEach { n -> FilterChip(c.shame == n, { change(n) }, { Text(s.word((n - 1) * 25)) }) } }
    Text(tr("Vertrautheit macht es mit der Zeit leichter.", "Getting close makes it easier in time."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
