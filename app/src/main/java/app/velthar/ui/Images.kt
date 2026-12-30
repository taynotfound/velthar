package app.velthar.ui

import app.velthar.data.tr

import android.graphics.BitmapFactory
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.velthar.AppViewModel
import app.velthar.ai.ImageGen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads a stored or preset image off the main thread, downsampled to roughly [maxPx]. */
@Composable
fun rememberStoredImage(name: String?, maxPx: Int = 512): ImageBitmap? {
    val ctx = LocalContext.current
    val img by produceState<ImageBitmap?>(null, name, maxPx) {
        value = if (name == null) null else withContext(Dispatchers.IO) { app.velthar.ai.Portraits.load(ctx, name, maxPx)?.asImageBitmap() }
    }
    return img
}

/** Community portraits, cached in memory for the session. */
private val remoteCache = android.util.LruCache<String, ImageBitmap>(60)

@Composable
fun rememberRemotePortrait(id: String?): ImageBitmap? {
    val img by produceState(id?.let { remoteCache.get(it) }, id) {
        if (id != null && value == null) value = app.velthar.ai.VeltharApi.portrait(id)?.asImageBitmap()?.also { remoteCache.put(id, it) }
    }
    return img
}

/** Shaped avatar that shows the generated portrait when there is one. */
@Composable
fun PortraitAvatar(key: String, portrait: String?, emoji: String, fallback: String, size: Dp) {
    val img = rememberStoredImage(portrait, (size.value * 3).toInt())
    if (img == null) { Avatar(key, emoji, fallback, size); return }
    Image(img, fallback, Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape), contentScale = ContentScale.Crop)
}

/** Floating progress card while a picture is being painted (doesn't block the app). */
@Composable
fun ImageJobBar(vm: AppViewModel, modifier: Modifier = Modifier) {
    AnimatedVisibility(vm.imageJob?.quiet == false, modifier, enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it } + fadeIn(),
        exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it } + fadeOut()) {
        val job = vm.imageJob ?: return@AnimatedVisibility
        ElevatedCard(Modifier.fillMaxWidth().padding(12.dp), shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                ContainedLoadingIndicator(Modifier.size(48.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("🎨 ${job.title}", style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
                    Text(job.phase, style = MaterialTheme.typography.bodySmall)
                    LinearWavyProgressIndicator(progress = { job.progress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }
        }
    }
}

/** Generated scene image inside a chat/story. */
@Composable
fun ImageBubble(name: String, caption: String) {
    val img = rememberStoredImage(name, 1024)
    var full by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(0.86f).aspectRatio(1f).clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { full = true }, contentAlignment = Alignment.Center) {
            if (img != null) Image(img, caption, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else LoadingIndicator()
        }
        if (caption.isNotBlank()) Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp))
    }
    if (full) FullscreenImage(name, caption) { full = false }
}

@Composable
fun FullscreenImage(name: String, caption: String, onDismiss: () -> Unit) {
    val img = rememberStoredImage(name, 1024)
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.92f)).clickable { onDismiss() },
            contentAlignment = Alignment.Center) {
            img?.let { Image(it, caption, Modifier.fillMaxWidth().aspectRatio(1f), contentScale = ContentScale.Fit) }
            Text(caption, Modifier.align(Alignment.BottomCenter).padding(32.dp), color = androidx.compose.ui.graphics.Color.White,
                style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** All generated pictures ("Erinnerungen"). */
@Composable
fun GalleryScreen(vm: AppViewModel, back: () -> Unit, go: (app.velthar.Screen) -> Unit = {}) {
    val items = remember(vm.imageVersion, vm.profile) { vm.gallery() }
    var open by remember { mutableStateOf<Pair<String, String>?>(null) }
    Scaffolded(tr("Bilder & Erinnerungen", "Pictures & memories"), back, actions = {
        TextButton({ go(app.velthar.Screen.Stickers) }) { Icon(Icons.Default.EmojiEmotions, null); Spacer(Modifier.width(6.dp)); Text(tr("Sticker", "Stickers")) }
    }) { pad ->
        if (items.isEmpty()) Column(Modifier.padding(pad).fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(96.dp).clip(MaterialShapes.Flower.toShape()).background(MaterialTheme.colorScheme.tertiaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Brush, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            Text(tr("Noch keine Bilder", "No pictures yet"), style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(top = 16.dp))
            Text(tr("Male im Chat oder in einer Story eine Szene (Pinsel oben rechts) oder ein Porträt beim Begleiter.", "Paint a scene in a chat or story (brush at the top right) or a portrait on a companion."),
                style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        } else LazyVerticalGrid(GridCells.Fixed(2), Modifier.padding(pad).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items) { (name, caption) ->
                val img = rememberStoredImage(name, 400)
                Box(Modifier.aspectRatio(1f).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { open = name to caption }) {
                    img?.let { Image(it, caption, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    Text(caption, Modifier.align(Alignment.BottomStart).fillMaxWidth()
                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)).padding(8.dp),
                        color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
    open?.let { (n, c) -> FullscreenImage(n, c) { open = null } }
}

/** Settings block for the on-device image model. */
@Composable
fun ImageModelSetup(vm: AppViewModel) {
    val p = ImageGen.PRESET
    val s = vm.data.settings
    Text(tr("🎨 Bilder", "🎨 Pictures"), style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.padding(top = 12.dp))
    Text(tr("Porträts deiner Begleiter und Bilder von Szenen.", "Portraits of your companions and pictures of scenes."), style = MaterialTheme.typography.bodySmall)
    ChoiceGroup(listOf("local" to tr("Handy", "Phone"), "free" to tr("Gratis-Cloud", "Free cloud"), "cloud" to tr("Premium", "Premium")), s.imageEngine,
        { e -> vm.updateSettings { it.copy(imageEngine = e) } }, Modifier.padding(top = 6.dp))
    Text(tr("Bilder von selbst", "Pictures by themselves"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp))
    ChoiceGroup(listOf("off" to tr("Aus", "Off"), "free" to tr("Wenn gratis", "When free"), "always" to tr("Immer", "Always")), s.autoPictures, { a -> vm.updateSettings { it.copy(autoPictures = a) } })
    Text(tr("Kommt eine Story an einen neuen Ort oder passiert im Chat etwas, malt die App ab und zu ungefragt ein Bild davon. „Immer“ malt auch mit Premium (kostet Guthaben).",
        "When a story reaches a new place or something happens in a chat, the app now and then paints it without being asked. \"Always\" also paints with Premium (costs credit)."), style = MaterialTheme.typography.bodySmall)
    if (s.imageEngine == "free") {
        Text(
            tr("Malt kostenlos und ohne Konto über Pollinations (Modell: Sana). Deutlich besser als SD 1.5 und läuft auf jedem Handy. " +
                "Ohne Gewähr: bei Andrang kurz warten, kein Referenzbild (Figuren sehen nicht immer gleich aus), ein kleines Wasserzeichen in der Ecke, und der Bildauftrag geht ins Internet.",
                "Paints for free without an account via Pollinations (model: Sana). Much better than SD 1.5 and works on any phone. " +
                "No guarantees: wait a moment when busy, no reference image (characters don't always look the same), a small watermark in the corner, and the picture request goes to the internet."),
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
        )
        Text(tr("Auf dem Handy (offline, gratis):", "On the phone (offline, free):"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp))
    }
    if (s.imageEngine == "cloud") {
        val hasKey = s.providers["openrouter"]?.apiKey.orEmpty().isNotBlank()
        Text(
            tr("Malt mit einem Bildmodell über OpenRouter (Standard: Googles Gemini-Bildmodell). Viel besser als SD 1.5, und Szenen bekommen das Porträt der Figur als Vorlage mit – so sieht Pim auf jedem Bild gleich aus. " +
                "Kostet pro Bild etwas OpenRouter-Guthaben (nicht kostenlos) und schickt den Bildauftrag samt Porträt ins Internet.",
                "Paints with an image model via OpenRouter (default: Google's Gemini image model). Far better than SD 1.5, and scenes get the character's portrait as a reference – so Pim looks the same in every picture. " +
                "Costs some OpenRouter credit per picture (not free) and sends the picture request and portrait to the internet."),
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
        )
        if (!hasKey) Text(tr("⚠️ Trag oben bei OpenRouter einen Schlüssel ein – bis dahin malt das Handy.", "⚠️ Add an OpenRouter key above – until then the phone paints."),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
        Text(tr("Qualität", "Quality"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
        ChoiceGroup(listOf(
            app.velthar.ai.CloudImage.CHEAP_MODEL to tr("Günstig", "Cheap"),
            "" to tr("Standard", "Standard"),
            app.velthar.ai.CloudImage.BEST_MODEL to tr("Beste", "Best"),
        ), s.cloudImageModel, { m -> vm.updateSettings { it.copy(cloudImageModel = m) } })
        Text(tr("Auf dem Handy (offline, gratis):", "On the phone (offline, free):"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp))
    }
    if (vm.serverPaints) Text(tr("Solange kein Bildmodell auf dem Handy liegt, malt der Velthar-Server, ohne Anmeldung. Dafür geht die Bildbeschreibung ins Internet, nie dein Chat oder deine Fotos.", "As long as there is no picture model on the phone, the Velthar server paints, no account needed. For that the picture description goes to the internet, never your chat or your photos."), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    val dl = vm.downloads.firstOrNull { it.file == p.file }
    when {
        !vm.imageCapable -> Text(tr("Dein Handy ist dafür leider zu schwach (braucht ca. 8 GB RAM und einen 64-Bit-Chip).", "Sorry, your phone is too weak for this (needs about 8 GB RAM and a 64-bit chip)."),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
        vm.imageInstall != null -> {
            Text(tr("Entpacke Bildmodell … ${((vm.imageInstall ?: 0f) * 100).toInt()} %", "Unpacking image model … ${((vm.imageInstall ?: 0f) * 100).toInt()} %"), style = MaterialTheme.typography.labelLarge)
            WavyProgress(vm.imageInstall ?: 0f)
        }
        vm.imageReady -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(tr("Installiert", "Installed"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton({ vm.deleteImageModel() }) { Text(tr("Löschen", "Delete")) }
            }
            Text(tr("Qualität", "Quality"), style = MaterialTheme.typography.labelLarge)
            ChoiceGroup(listOf(10 to tr("Schnell", "Fast"), 20 to tr("Gut", "Good"), 30 to tr("Beste", "Best")), vm.data.settings.imageSteps, { s -> vm.updateSettings { it.copy(imageSteps = s) } })
        }
        dl != null -> {
            Text(dl.label, style = MaterialTheme.typography.labelLarge)
            WavyProgress(dl.progress)
            Row {
                if (dl.waitingForWifi) TextButton({ vm.downloadNowOverMobile(dl.file) }) { Text(tr("Über mobile Daten", "Over mobile data")) }
                Spacer(Modifier.weight(1f))
                TextButton({ vm.cancelDownload(dl.file) }) { Text(tr("Abbrechen", "Cancel")) }
            }
        }
        else -> Button({ vm.requestDownload(p) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(top = 6.dp)) {
            Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp)); Text(tr("Bildmodell laden (${"%.1f".format(p.sizeGb)} GB)", "Download image model (${"%.1f".format(p.sizeGb)} GB)"))
        }
    }
}
