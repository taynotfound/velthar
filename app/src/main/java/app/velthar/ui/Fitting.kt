package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Outfits
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin

/** The fitting room: put an outfit together and see it on them at once, from every side. */
@Composable
internal fun FittingDialog(vm: AppViewModel, c: Character, close: () -> Unit) = Dialog(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { Fitting(vm, c, close = close) }

@Composable
internal fun Fitting(vm: AppViewModel, c: Character, first: Triple<Int, Int, Int> = Triple(0, 6, -1), close: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    var clothes by remember { mutableStateOf(Outfits.CLOTHES[first.first]) }; var shade by remember { mutableStateOf(Outfits.SHADES[first.second]) }; var head by remember { mutableStateOf(Outfits.HEADS.getOrNull(first.third)) }
    var extra by remember { mutableStateOf("") }; var flat by remember { mutableStateOf(false) }; var spin by remember { mutableFloatStateOf(0f) }
    val words = Outfits.words(clothes, shade, head, extra); val world = remember(c.id) { callPlace(c).world }
    // Details are only tried on once the typing rests; every letter would dress them anew.
    var worn by remember { mutableStateOf(words) }; LaunchedEffect(clothes, shade, head) { worn = words }; LaunchedEffect(extra) { kotlinx.coroutines.delay(500); worn = words }
    Surface(Modifier.fillMaxSize(), color = cs.surface) { Column(Modifier.imePadding()) {
        Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF101626))) {
            if (flat) PortraitFill(c, Modifier.fillMaxSize())
            else { val here = remember(c, worn) { listOf(Figure(c.id, shortName(c), NEAR, Figure.Kind.COMPANION, character = c.copy(outfit = worn))) }
                RoomStreet(Room.CHAMBER, Math.floorMod(c.id.hashCode(), 10_000), world, here, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), false, {}, {}, {}, hour = 0.1f, call = { flat = true }, spin = { spin })
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectHorizontalDragGestures { ch, d -> ch.consume(); spin += d / size.width * 4.5f } }) }
            FilledIconButton(close, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(Gap.s).size(48.dp), colors = IconButtonDefaults.filledIconButtonColors(Color.Black.copy(alpha = 0.45f), OnImage)) { Icon(Icons.Default.Close, tr("Schließen", "Close")) }
            Text(if (flat) tr("Dieses Handy kann die Anprobe nicht zeichnen.", "This phone can't draw the fitting.") else tr("Wische zum Drehen", "Swipe to turn"), Modifier.align(Alignment.BottomCenter).padding(Gap.s).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 10.dp, vertical = 4.dp), style = type.labelMedium, color = OnImage)
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(vertical = Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Line { Outfits.CLOTHES.forEach { p -> FilterChip(p === clothes, { clothes = p }, { Text(p.name) }) } }
            Line { Outfits.SHADES.forEach { s -> val on = s === shade; val n = s.name
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.RadioButton) { shade = s }.semantics { contentDescription = n; selected = on }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(if (on) 40.dp else 34.dp).then(if (on) Modifier.border(3.dp, cs.primary, CircleShape).padding(5.dp) else Modifier.border(1.dp, cs.outline, CircleShape)).background(Color(s.argb), CircleShape)) } } }
            Line { Outfits.HEADS.forEach { p -> FilterChip(p === head, { head = if (p === head) null else p }, { Text(p.name) }) } }
            OutlinedTextField(extra, { extra = it.take(120) }, Modifier.fillMaxWidth().padding(horizontal = Gap.page), singleLine = true, shape = RoundedCornerShape(16.dp), placeholder = { Text(tr("Details, z. B. silberne Brosche", "Details, e.g. silver brooch")) })
            Button({ vm.dressIn(c.id, words); close() }, Modifier.fillMaxWidth().padding(horizontal = Gap.page).heightIn(min = 52.dp)) { Text(tr("Anziehen", "Put on")) }
        }
    } }
}
@Composable
private fun Line(content: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalAlignment = Alignment.CenterVertically, content = content)
