package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.BodyMod
import app.velthar.game.Gear
import app.velthar.game.Grown
import app.velthar.ui.street.RoomStreet
import app.velthar.ui.street.Skin

/** What the player has on: known wherever a die is thrown. */
internal val LocalWorn = staticCompositionLocalOf<Map<Gear.Slot, String>> { emptyMap() }

/** [c] from every side; swipe to turn. A phone that can't draw it shows the portrait. */
@Composable
internal fun Mirror(vm: AppViewModel, c: Character, modifier: Modifier = Modifier) { var flat by remember { mutableStateOf(false) }; var spin by remember { mutableFloatStateOf(0f) }; val world = remember(c.id) { callPlace(c).world }
    Box(modifier.clip(RoundedCornerShape(24.dp)).background(Color(0xFF101626))) { if (flat) { PortraitFill(c, Modifier.fillMaxSize()); return@Box }
        val here = remember(c) { listOf(Figure(c.id, shortName(c), NEAR, Figure.Kind.COMPANION, character = c)) }
        RoomStreet(Room.CHAMBER, Math.floorMod(c.id.hashCode(), 10_000), world, here, emptyMap(), Modifier.fillMaxSize(), Skin.of(vm.profile.skin), false, {}, {}, {}, hour = 0.1f, call = { flat = true }, spin = { spin })
        Box(Modifier.fillMaxSize().semantics { contentDescription = tr("${shortName(c)} in 3D, wischen zum Drehen", "${shortName(c)} in 3D, swipe to turn") }.pointerInput(Unit) { detectHorizontalDragGestures { ch, d -> ch.consume(); spin += d / size.width * 4.5f } })
        Text(tr("Wische zum Drehen", "Swipe to turn"), Modifier.align(Alignment.BottomCenter).padding(Gap.s).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = OnImage) } }

/** Seven places on the body and what of the [bag] is worn there. Tap one to choose; your own things help with the dice. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GearSlots(c: Character, bag: List<String>, modifier: Modifier = Modifier, open: Gear.Slot? = null, wear: (String) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val on = Gear.on(c, bag); var slot by remember(c.id) { mutableStateOf(open) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s), maxItemsInEachRow = 4) { Gear.Slot.entries.forEach { s -> val item = on[s]; val here = slot == s
            Surface({ slot = if (here) null else s }, Modifier.weight(1f).heightIn(min = 92.dp), shape = RoundedCornerShape(18.dp), color = if (here) cs.secondaryContainer else if (item != null) cs.surfaceContainerHighest else cs.surfaceContainerLow, contentColor = if (here) cs.onSecondaryContainer else cs.onSurface, border = if (item == null) androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant) else null) {
                Column(Modifier.padding(horizontal = 6.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(if (item != null) itemEmoji(item) else shown(s.emoji), fontSize = 24.sp, color = LocalContentColor.current.copy(alpha = if (item == null) 0.35f else 1f)); Text(s.title, style = type.labelMedium, color = cs.onSurfaceVariant)
                    Text(item?.let { Enchant.base(it) } ?: tr("leer", "empty"), style = type.labelSmall.copy(hyphens = androidx.compose.ui.text.style.Hyphens.Auto, lineBreak = androidx.compose.ui.text.style.LineBreak.Paragraph), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis, color = if (item == null) cs.onSurfaceVariant else LocalContentColor.current) } } }
            Spacer(Modifier.weight(1f)) }
        slot?.let { s -> val fits = bag.filter { Gear.slotOf(it) == s }.distinct()
            if (fits.isEmpty()) Text(tr("Dafür ist nichts in der Tasche.", "Nothing in the bag for that."), style = type.bodyMedium, color = cs.onSurfaceVariant)
            else FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { fits.forEach { i -> FilterChip(on[s] == i, { wear(i) }, { Text(Enchant.base(i)) }, leadingIcon = { Text(itemEmoji(i)) }) } } } } }

/** Tattoos, rings, scars, metal: chosen by hand, on top of what the description says. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModPicker(c: Character, p: Profile, change: (Character) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Gap.xs)) { val on = BodyMod.of(c); val grim = Grown.up(p) || p.filters.violence >= 2
    Text(tr("Am Körper", "Body"), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { BodyMod.entries.filter { grim || it != BodyMod.STITCHES && it != BodyMod.BRAND || it in on }.forEach { m -> FilterChip(m in on, { change(BodyMod.flip(c, m)) }, { Text(m.title) }, leadingIcon = { Text(shown(m.emoji)) }) } }
    Text(tr("Was in der Beschreibung steht, ist schon angetippt. In 3D zu sehen, die Zunge nur, wenn sie davon erzählen.", "What the description says is already chosen. Visible in 3D, the tongue only when they talk about it."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }

/** Do they choose their clothes themselves? */
@Composable
internal fun OwnTaste(on: Boolean, set: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(tr("Zieht sich selbst um", "Dresses themselves"), style = MaterialTheme.typography.titleSmall)
    Text(tr("Nach Wetter, Anlass und Laune. Was du aussuchst, bleibt bis morgen an.", "By weather, occasion and mood. What you choose stays on until tomorrow."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Switch(on, set, Modifier.padding(start = Gap.m)) }
