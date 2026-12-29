package app.velthar.ui.street

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.velthar.R
import app.velthar.data.tr
import app.velthar.stickers.StickerPacks
import app.velthar.ui.Gap
import app.velthar.ui.OnImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** For tests: opens the photo mode right away. */
internal var photoAtOnce = false

/** A picture of the 3D world as something to keep: plain, or as a card with the place and the day on its rim. */
internal object Postcard {
    fun frame(ctx: Context, shot: Bitmap, place: String, day: String): Bitmap {
        val w = shot.width; val rim = w * 0.045f; val foot = w * 0.2f
        val out = Bitmap.createBitmap((w + 2 * rim).toInt(), (shot.height + rim + foot).toInt(), Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(0xFFF8F2E4.toInt()); c.drawBitmap(shot, rim, rim, null)
        val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF33261A.toInt(); textSize = w * 0.075f; typeface = ResourcesCompat.getFont(ctx, R.font.fraunces_semibold) }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8A7862.toInt(); textSize = w * 0.036f; typeface = ResourcesCompat.getFont(ctx, R.font.literata_italic) }
        val most = w * 0.94f; big.measureText(place).let { if (it > most) big.textSize *= most / it }
        val y = rim + shot.height; c.drawText(place, rim * 1.6f, y + foot * 0.5f, big); c.drawText(day, rim * 1.6f, y + foot * 0.79f, small)
        small.textAlign = Paint.Align.RIGHT; c.drawText("Velthar", out.width - rim * 1.6f, y + foot * 0.79f, small)
        return out
    }
    fun today(): String = java.text.SimpleDateFormat(tr("d. MMMM yyyy", "MMMM d, yyyy"), if (app.velthar.data.Lang.en) java.util.Locale.ENGLISH else java.util.Locale.GERMAN).format(java.util.Date())
    fun share(ctx: Context, b: Bitmap) {
        val dir = File(ctx.cacheDir, "photos").apply { mkdirs(); listFiles()?.forEach { it.delete() } }; val f = File(dir, "velthar-${System.currentTimeMillis()}.jpg"); f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 93, it) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.updates", f)
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri).apply { clipData = ClipData.newRawUri("", uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, null))
    }
}

/** For pictures: how you stand at first. */
internal var poseAtOnce = Act.WAVE
/** Everything on the screen while you take a picture: poses, the shutter, and afterwards the picture itself. [shoot] hands over the next frame. */
@Composable
internal fun BoxScope.PhotoControls(street: Street, place: String, shoot: ((Bitmap) -> Unit) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val cs = MaterialTheme.colorScheme
    var pose by remember { mutableStateOf(poseAtOnce) }; var turned by remember { mutableStateOf(true) }; var taken by remember { mutableStateOf<Bitmap?>(null) }; var card by remember { mutableStateOf(true) }; var said by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
    // Closer and lower than when walking: people first, then the place.
    DisposableEffect(street) { val zoom = street.zoom; val pitch = street.pitch; street.zoom = 3.7f; street.pitch = 0.08f; onDispose { street.zoom = zoom; street.pitch = pitch; street.photo = false; street.pose(Act.NONE); street.turned = false } }
    LaunchedEffect(street, pose, turned) { street.photo = true; street.pose(pose); street.turned = turned }
    BackHandler { if (taken != null) taken = null else onClose() }
    val b = taken
    if (b == null) {
        IconButton(onClose, Modifier.align(Alignment.TopStart).padding(Gap.s).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))) { Icon(Icons.Default.Close, tr("Fotomodus beenden", "Leave photo mode"), tint = OnImage) }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))).padding(top = Gap.xl, bottom = Gap.l), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                val look = FilterChipDefaults.filterChipColors(containerColor = Color.Black.copy(alpha = 0.45f), labelColor = OnImage)
                FilterChip(turned, { turned = !turned }, { Text(tr("Zur Kamera", "Face the camera")) }, colors = look)
                ((if (street.hasMate) listOf(Act.HUG to tr("Umarmen", "Hug"), Act.CUDDLE to tr("Arm in Arm", "Arm in arm"), Act.HANDS to tr("Hand in Hand", "Hand in hand")) else emptyList()) + listOf(Act.WAVE to tr("Winken", "Wave"), Act.HIPS to tr("Stolz", "Proud"), Act.CROSSED to tr("Cool", "Cool"), Act.LAUGH to tr("Lachen", "Laugh"), Act.BOW to tr("Verbeugen", "Bow"), Act.THINK to tr("Nachdenken", "Think"), Act.TALK to tr("Erzählen", "Chat"), Act.NONE to tr("Einfach stehen", "Just stand"))).forEach { (a, l) -> FilterChip(pose == a, { pose = a }, { Text(l) }, colors = look) }
            }
            Text(tr("Wischen dreht die Kamera, zwei Finger holen sie näher.", "Swipe to turn the camera, use two fingers to zoom."), Modifier.padding(vertical = Gap.s), style = MaterialTheme.typography.bodySmall, color = OnImage)
            Box(Modifier.size(76.dp).clip(CircleShape).border(4.dp, Color.White, CircleShape).padding(8.dp).clip(CircleShape).background(if (busy) Color.Gray else Color.White).semantics { contentDescription = tr("Foto machen", "Take the picture") }.clickable(enabled = !busy) { busy = true; shoot { busy = false; said = null; taken = it } })
        }
    } else {
        val shown = remember(b, card) { if (card) Postcard.frame(ctx, b, place, Postcard.today()) else b }
        fun store() { scope.launch { val ok = withContext(Dispatchers.IO) { StickerPacks.picture(ctx, shown, "velthar-${System.currentTimeMillis()}.png") }; said = if (ok) tr("In der Galerie, Album „Velthar“", "In the gallery, album “Velthar”") else tr("Speichern hat nicht geklappt. Ist der Speicher voll?", "Could not save it. Is the storage full?") } }
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) store() else said = tr("Ohne Speicher-Erlaubnis kommt nichts in die Galerie", "Nothing reaches the gallery without storage permission") }
        Column(Modifier.fillMaxSize().background(cs.surface).clickable(enabled = false) {}.padding(Gap.page), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Image(shown.asImageBitmap(), tr("Dein Foto aus $place", "Your picture from $place"), Modifier.weight(1f).fillMaxWidth())
            said?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
            FilterChip(card, { card = !card; said = null }, { Text(tr("Als Karte mit Ort und Datum", "As a card with place and date")) })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                Button({ if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) ask.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else store() }, Modifier.weight(1f).heightIn(min = 52.dp)) { Icon(Icons.Default.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Speichern", "Save")) }
                FilledTonalButton({ scope.launch { if (runCatching { withContext(Dispatchers.IO) { Postcard.share(ctx, shown) } }.isFailure) said = tr("Teilen hat nicht geklappt.", "Sharing didn't work.") } }, Modifier.weight(1f).heightIn(min = 52.dp)) { Icon(Icons.Default.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Teilen", "Share")) }
            }
            TextButton({ taken = null }) { Text(tr("Noch ein Foto", "Another picture")) }
        }
    }
}
