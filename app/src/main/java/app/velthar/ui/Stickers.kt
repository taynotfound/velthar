package app.velthar.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.velthar.AppViewModel
import app.velthar.data.Character
import app.velthar.data.appearanceSource
import app.velthar.data.tr
import app.velthar.stickers.Cast
import app.velthar.stickers.Motif
import app.velthar.stickers.Sticker
import app.velthar.stickers.StickerPack
import app.velthar.stickers.StickerPacks
import app.velthar.ui.street.dressOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the player can tick: which kinds of stickers a roll draws from. */
internal enum class StickerKind(val motifs: Set<Motif>) {
    PEOPLE(setOf(Motif.FIGURE)), PORTRAITS(setOf(Motif.PORTRAIT)), CREATURES(setOf(Motif.OWL, Motif.CAT, Motif.DRAGON, Motif.FOX, Motif.WIGHT)), SPOOKS(setOf(Motif.GHOST, Motif.SKULL, Motif.SLIME, Motif.CHEST)), THINGS(setOf(Motif.POTION, Motif.MUSHROOM, Motif.FLAME, Motif.DIE));
    val label get() = when (this) { PEOPLE -> tr("Leute", "People"); PORTRAITS -> tr("Porträts", "Portraits"); CREATURES -> tr("Tiere", "Creatures"); SPOOKS -> tr("Spuk", "Spooks"); THINGS -> tr("Dinge", "Things") }
}

internal fun castOf(c: Character): Cast {
    val d = dressOf(c); val long = c.appearanceSource.lowercase().let { t -> when { Regex("kurz|short|glatze|bald").containsMatchIn(t) -> false; Regex("lang|long|zopf|zöpfe|braid|mähne|mane").containsMatchIn(t) -> true; else -> null } }
    return Cast(c.name, d.cloth?.toArgb(), d.hair?.toArgb(), d.skin?.toArgb(), long, c.portrait ?: app.velthar.ai.Portraits.forTemplate(c.fromTemplate))
}

/** Rolls sticker packs and sends them on: gallery, WhatsApp, Telegram, any other app. */
@Composable
fun StickerScreen(vm: AppViewModel, back: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val packs = vm.stickerPacks; val target = vm.data.settings.stickerTarget
    LaunchedEffect(vm.profile.id) { vm.loadStickers() }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }; val pack = packs.firstOrNull { it.id == chosen } ?: packs.firstOrNull()
    val hasPortraits = vm.profile.characters.any { !it.dead && castOf(it).portrait != null }; var kinds by rememberSaveable { mutableStateOf(StickerKind.entries.map { it.name }) }; var count by rememberSaveable { mutableIntStateOf(9) }
    var open by remember { mutableStateOf<Sticker?>(null) }; var dropping by remember { mutableStateOf(false) }; var waiting by remember { mutableStateOf<Pair<StickerPack, List<Sticker>>?>(null) }
    fun store(p: StickerPack, s: List<Sticker>) { scope.launch {
        val n = withContext(Dispatchers.IO) { StickerPacks.toGallery(ctx, p, s) }
        vm.celebrate(if (n == s.size) "🖼️" else "⚠️", if (n == s.size) tr("$n Sticker in der Galerie, Album „Velthar“", "$n stickers in the gallery, album “Velthar”") else tr("Nur $n von ${s.size} gespeichert. Ist der Speicher voll?", "Only $n of ${s.size} saved. Is the storage full?"))
    } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> waiting?.let { (p, s) -> if (ok) store(p, s) else vm.celebrate("🔒", tr("Ohne Speicher-Erlaubnis kommt nichts in die Galerie", "Nothing reaches the gallery without storage permission")) }; waiting = null }
    fun gallery(p: StickerPack, s: List<Sticker> = p.stickers) { if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) { waiting = p to s; ask.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) } else store(p, s) }
    // WhatsApp only answers a start "for result", and says there what it did not like about a pack.
    val messenger = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> r.data?.getStringExtra("validation_error")?.let { vm.celebrate("⚠️", tr("WhatsApp nimmt das Paket nicht: $it", "WhatsApp refuses the pack: $it")) } }
    fun send(i: Intent?, app: String) { if (i == null || !StickerPacks.open { messenger.launch(i) }) vm.celebrate("🔍", tr("$app ist auf diesem Handy nicht zu finden", "$app isn't on this phone")) }
    fun whatsApp(p: StickerPack) { send(StickerPacks.whatsApp(ctx, p), "WhatsApp") }
    fun telegram(p: StickerPack) { send(StickerPacks.telegram(ctx, p), "Telegram") }
    fun share(p: StickerPack, s: List<Sticker> = p.stickers) { StickerPacks.open { ctx.startActivity(StickerPacks.share(ctx, p, s)) } }
    fun roll() = vm.rollStickers(count, StickerKind.entries.filter { it.name in kinds }.flatMap { it.motifs }.toSet())
    LaunchedEffect(vm.newStickers) { val p = vm.newStickers ?: return@LaunchedEffect; vm.newStickers = null; chosen = p.id; when (vm.data.settings.stickerTarget) { "gallery" -> gallery(p); "whatsapp" -> whatsApp(p); "telegram" -> telegram(p) } }

    Scaffolded(tr("Sticker", "Stickers"), back, bottom = {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) { Button({ roll() }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).navigationBarsPadding().heightIn(min = 56.dp), enabled = !vm.stickersBusy && kinds.isNotEmpty(), shapes = ButtonDefaults.shapes()) {
            if (vm.stickersBusy) LoadingIndicator(Modifier.size(28.dp)) else Icon(Icons.Default.Casino, null); Spacer(Modifier.width(10.dp)); Text(if (vm.stickersBusy) tr("Wird gezeichnet …", "Drawing …") else tr("$count neue Sticker würfeln", "Roll $count new stickers"))
        } }
    }) { pad ->
        LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fun wide(key: String, content: @Composable ColumnScope.() -> Unit) = item(key, { GridItemSpan(maxLineSpan) }) { Column(content = content) }
            if (pack == null) wide("none") {
                Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(96.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) { Icon(Icons.Default.EmojiEmotions, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
                    Text(tr("Noch keine Sticker", "No stickers yet"), style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(top = 16.dp))
                    Text(tr("Jeder Wurf wird ein neues Paket, gezeichnet auf dem Handy, ohne Internet.", "Every roll makes a new pack, drawn on the phone, no internet needed."), style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            } else {
                if (packs.size > 1) wide("packs") { Row(Modifier.horizontalScrollable(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { packs.forEach { p -> FilterChip(p.id == pack.id, { chosen = p.id }, label = { Text(p.name) }) } } }
                if (pack.album) wide("album") { Text(tr("Was du erlebst, kommt von selbst hier hinein.", "What you experience goes in here by itself."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(pack.stickers, key = { pack.id + it.file }) { s -> StickerTile(vm, pack, s, Modifier.clickable(onClickLabel = tr("Sticker öffnen", "Open sticker")) { open = s }) }
                wide("send") {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SendTo(Icons.Default.Image, tr("Galerie", "Gallery")) { gallery(pack) }; if (pack.full) { SendTo(Icons.Default.Forum, "WhatsApp") { whatsApp(pack) }; SendTo(Icons.AutoMirrored.Filled.Send, "Telegram") { telegram(pack) } }; SendTo(Icons.Default.Share, tr("Andere", "Others")) { share(pack) }
                    }
                    if (!pack.full) Text(tr("Für WhatsApp und Telegram braucht das Album mindestens drei Sticker.", "WhatsApp and Telegram need at least three stickers in the album."), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
            wide("options") {
                SwitchRow(tr("Erlebtes als Sticker festhalten", "Keep experiences as stickers"), vm.data.settings.keepMemories) { v -> vm.updateSettings { it.copy(keepMemories = v) } }
                SectionTitle(tr("Der nächste Wurf", "The next roll"))
                Row(Modifier.horizontalScrollable(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { StickerKind.entries.filter { it != StickerKind.PORTRAITS || hasPortraits }.forEach { k -> FilterChip(k.name in kinds, { kinds = if (k.name in kinds) kinds - k.name else kinds + k.name }, label = { Text(k.label) }) } }
                ChoiceGroup(listOf(6, 9, 15, 30).map { it to "$it" }, count, { count = it }, Modifier.padding(top = 6.dp))
                Text(tr("Neue Sticker von selbst schicken an", "Send new stickers by themselves to"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 14.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("off" to tr("Aus", "Off"), "gallery" to tr("Galerie", "Gallery"), "whatsapp" to "WhatsApp", "telegram" to "Telegram").forEach { (t, l) -> FilterChip(target == t, { vm.updateSettings { it.copy(stickerTarget = t) } }, label = { Text(l) }) } }
                Text(when (target) { "gallery" -> tr("Jeder Wurf landet sofort in der Galerie, im Album „Velthar“.", "Every roll goes straight to the gallery, into the album “Velthar”."); "whatsapp" -> tr("Nach jedem Wurf öffnet sich WhatsApp. Dort bestätigst du das Paket einmal, das verlangt WhatsApp so.", "After every roll WhatsApp opens. You confirm the pack there once; WhatsApp requires that."); "telegram" -> tr("Nach jedem Wurf öffnet sich Telegram. Dort gibst du dem Paket einen Namen und bestätigst.", "After every roll Telegram opens. You name the pack there and confirm."); else -> tr("Du entscheidest nach jedem Wurf selbst.", "You decide after every roll.") }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                if (pack != null) TextButton({ dropping = true }, Modifier.padding(top = 8.dp)) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(8.dp)); Text(tr("${pack.name} löschen", "Delete ${pack.name}")) }
            }
        }
    }
    val s = open; if (s != null && pack != null) AlertDialog({ open = null }, title = { Text(s.text) }, text = { StickerTile(vm, pack, s, Modifier.fillMaxWidth()) },
        confirmButton = { TextButton({ open = null; share(pack, listOf(s)) }) { Text(tr("Teilen", "Share")) } }, dismissButton = { TextButton({ open = null; gallery(pack, listOf(s)) }) { Text(tr("In die Galerie", "To the gallery")) } })
    if (dropping && pack != null) AlertDialog({ dropping = false }, title = { Text(tr("${pack.name} löschen?", "Delete ${pack.name}?")) }, text = { Text(tr("Was schon in der Galerie oder im Messenger ist, bleibt dort. WhatsApp kann das Paket danach aber nicht mehr nachladen.", "What is already in the gallery or a messenger stays there. WhatsApp can't reload the pack afterwards, though.")) },
        confirmButton = { TextButton({ dropping = false; chosen = null; vm.dropStickers(pack) }) { Text(tr("Löschen", "Delete")) } }, dismissButton = { TextButton({ dropping = false }) { Text(tr("Abbrechen", "Cancel")) } })
}

@Composable private fun Modifier.horizontalScrollable() = this.horizontalScroll(androidx.compose.foundation.rememberScrollState())

@Composable private fun RowScope.SendTo(icon: ImageVector, label: String, onClick: () -> Unit) = Surface(onClick, Modifier.weight(1f).heightIn(min = 68.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
    Column(Modifier.padding(vertical = 10.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { Icon(icon, null); FitText(label, MaterialTheme.typography.labelMedium) }
}

@Composable private fun StickerTile(vm: AppViewModel, pack: StickerPack, s: Sticker, modifier: Modifier) {
    val ctx = LocalContext.current; val img by produceState<ImageBitmap?>(vm.stickerFaces[pack.id + s.file], pack.id, s.file) { if (value == null) value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(StickerPacks.file(ctx, pack.id, s.file).path)?.asImageBitmap() }?.also { vm.stickerFaces[pack.id + s.file] = it } }
    Box(Modifier.aspectRatio(1f).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh).then(modifier).padding(6.dp), contentAlignment = Alignment.Center) { img?.let { Image(it, s.text, Modifier.fillMaxSize()) } }
}
