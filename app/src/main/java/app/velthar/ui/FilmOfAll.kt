package app.velthar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.Story
import app.velthar.data.callName
import app.velthar.data.tr
import app.velthar.game.Endings
import app.velthar.game.Film
import app.velthar.ui.street.near3d

/** The whole adventure as a film: its great moments, one after the other, and then the names. */
@Composable
internal fun FilmOfAll(vm: AppViewModel, s: Story, faces: Map<String, String>, start: Int = 0, close: () -> Unit) {
    val scenes = remember(s.id) { Film.scenes(s) }; var at by remember { mutableIntStateOf(start) }; val voice = remember { mutableStateOf(vm.data.settings.autoRead) }
    val m = scenes.getOrNull(at)
    if (m == null) { Names(s, vm.playerCharacter?.name ?: vm.profile.name.ifBlank { tr("Du", "You") }, s.companionIds.mapNotNull { vm.character(it)?.name?.callName() }, close); return }
    val set = filmable(s, m)
    if (set == null) LaunchedEffect(at) { at++ } else key(at) { Cutscene(vm, s, m, set, faces, null, voice, short = true, skip = { at = scenes.size }) { at++ } }
}

/** The names at the end. */
@Composable
internal fun Names(s: Story, me: String, others: List<String>, close: () -> Unit) {
    BackHandler(onBack = close); val e = s.ending; val gold = Color(0xFFF2B863); val type = MaterialTheme.typography; val dim = OnImage.copy(alpha = 0.72f)
    val seen = remember { Animatable(if (paintInline) 1f else 0f) }; LaunchedEffect(Unit) { seen.animateTo(1f, tween(1_600)) }
    Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        Column(Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = seen.value }.verticalScroll(rememberScrollState()).padding(horizontal = Gap.xl), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(if (sideways()) Gap.l else 120.dp))
            Text(tr("ENDE", "THE END"), style = type.labelLarge, color = gold)
            Text(e?.title?.ifBlank { null } ?: s.title, Modifier.padding(top = Gap.s), style = type.headlineLarge, color = OnImage, textAlign = TextAlign.Center)
            e?.text?.let { Film.pieces(it).firstOrNull() }?.let { Text(it, Modifier.padding(top = Gap.m), style = type.bodyLarge, fontStyle = FontStyle.Italic, color = dim, textAlign = TextAlign.Center) }
            Ornament(Modifier.padding(vertical = Gap.xl), width = 140.dp)
            Text(tr("Es spielten", "Starring"), style = type.labelMedium, color = dim)
            Text(me + e?.epithet?.takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty(), Modifier.padding(top = Gap.xs), style = type.titleLarge, color = OnImage, textAlign = TextAlign.Center)
            others.forEach { Text(it, Modifier.padding(top = Gap.xs), style = type.titleLarge, color = OnImage, textAlign = TextAlign.Center) }
            Film.others(s).takeIf { it.isNotEmpty() }?.let { Text(tr("und", "and"), Modifier.padding(top = Gap.m), style = type.labelMedium, color = dim); Text(it.joinToString(" · "), Modifier.padding(top = Gap.xs), style = type.titleMedium, color = OnImage, textAlign = TextAlign.Center) }
            Text(Endings.numbers(s).joinToString(" · ") { "${it.first} ${it.second}" }, Modifier.padding(vertical = Gap.xl), style = type.bodyMedium, color = dim, textAlign = TextAlign.Center)
        }
        TextButton(close, Modifier.align(Alignment.CenterHorizontally).padding(Gap.m)) { Text(tr("Zurück zum Buch", "Back to the book"), color = gold) }
    }
}

/** On the last page: watch it all. Only where the phone can draw it. */
@Composable
internal fun WatchAll(s: Story, watch: () -> Unit) { val ctx = LocalContext.current
    if (s.learn.isBlank() && remember { near3d(ctx) }) Button(watch, Modifier.fillMaxWidth().padding(top = Gap.l).heightIn(min = 52.dp)) { Icon(Icons.Default.Movie, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Der Film zum Abenteuer", "The film of the adventure")) } }
