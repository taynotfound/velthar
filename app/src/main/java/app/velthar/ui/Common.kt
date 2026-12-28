package app.velthar.ui

import app.velthar.data.tr

import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel

@Composable
fun Scaffolded(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
    bottom: @Composable () -> Unit = {},
    titleIcon: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val big = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f && title.length > 14
    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = if (big) (if (subtitle.isNullOrBlank()) 72.dp else 96.dp) else TopAppBarDefaults.TopAppBarExpandedHeight,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        titleIcon?.let { it(); Spacer(Modifier.width(10.dp)) }
                        Column {
                            // A long title gets smaller before it gets cut off.
                            // Large letters: two lines, instead of small ones for somebody who asked for large ones.
                            if (big) Text(title, maxLines = 2, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.titleSmallEmphasized.fontSize), style = MaterialTheme.typography.titleSmallEmphasized, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            else Text(title, maxLines = 1, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = (if (subtitle.isNullOrBlank()) MaterialTheme.typography.titleLargeEmphasized else MaterialTheme.typography.titleMediumEmphasized).fontSize), style = if (subtitle.isNullOrBlank()) MaterialTheme.typography.titleLargeEmphasized else MaterialTheme.typography.titleMediumEmphasized, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            if (!subtitle.isNullOrBlank()) Text(subtitle, maxLines = 1, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    }
                },
                navigationIcon = {
                    if (onBack != null) IconButton(onBack, modifier = Modifier.padding(start = 4.dp).hairline(androidx.compose.foundation.shape.CircleShape)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück", "Back"), tint = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
            )
        },
        bottomBar = bottom,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,      // transparent container: text colour must be explicit
        contentWindowInsets = WindowInsets(0),
        content = content,
    )
}

/** Expressive morphing loading indicator plus the current pipeline stage. */
@Composable
fun BusyBar(vm: AppViewModel, compact: Boolean = false) {
    // compact: the chat already shows a typing bubble – only offer "cancel" once it takes a while.
    var late by remember(vm.busySince) { mutableStateOf(false) }
    if (compact) LaunchedEffect(vm.busySince) { if (vm.busySince > 0) { kotlinx.coroutines.delay(15_000); late = true } }
    if (compact && !late) return
    vm.busy?.let {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LoadingIndicator(Modifier.size(40.dp))
            Spacer(Modifier.width(10.dp))
            // Seconds since the job started, so a slow reply looks slow – not frozen.
            var secs by remember(vm.busySince) { mutableStateOf(0L) }
            LaunchedEffect(vm.busySince) {
                while (vm.busySince > 0) { secs = (System.currentTimeMillis() - vm.busySince) / 1000; kotlinx.coroutines.delay(1000) }
            }
            Column(Modifier.weight(1f)) {
                Text(it, style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.secondary)
                if (vm.waitingFor.isNotEmpty()) Text(tr("Danach in der Warteschlange: ${vm.waitingFor.size}", "Queued after this: ${vm.waitingFor.size}"),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (vm.busySince > 0 && secs >= 10) Text(
                    if (secs < 60) tr("$secs s", "$secs s") else tr("${secs / 60} min ${secs % 60} s – dauert ungewöhnlich lange", "${secs / 60} min ${secs % 60} s – unusually slow"),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (vm.busySince > 0) TextButton({ vm.cancelAi() }) { Text(tr("Abbrechen", "Cancel")) }
        }
    }
}

/** While several messages are read in a row, the page being heard is the page one sees. */
@Composable
fun ReadAlong(list: androidx.compose.foundation.lazy.LazyListState, find: (String) -> Int) { val page = app.velthar.ai.Speech.current.takeIf { app.velthar.ai.Speech.following }
    LaunchedEffect(page) { if (page != null) find(page).takeIf { it >= 0 }?.let { list.animateScrollToItem(it) } } }

/** While something is read aloud: pause / resume / stop. */
@Composable
fun SpeechBar(vm: AppViewModel) {
    if (!app.velthar.ai.Speech.speaking) return
    val paused = app.velthar.ai.Speech.paused
    // Whoever listens doesn't touch the screen: it stays on until the reading ends or rests.
    val view = androidx.compose.ui.platform.LocalView.current; DisposableEffect(paused) { view.keepScreenOn = !paused; onDispose { view.keepScreenOn = false } }
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (paused) tr("⏸ Vorlesen pausiert", "⏸ Reading paused") else app.velthar.ai.Speech.by?.let { "🔊 $it" } ?: tr("🔊 Wird vorgelesen …", "🔊 Reading aloud …"),
                Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            IconButton({ if (paused) app.velthar.ai.Speech.resume() else app.velthar.ai.Speech.pause() }) {
                Icon(if (paused) androidx.compose.material.icons.Icons.Default.PlayArrow else androidx.compose.material.icons.Icons.Default.Pause,
                    if (paused) tr("Weiter vorlesen", "Resume") else tr("Pause", "Pause"))
            }
            IconButton({ vm.stopSpeaking() }) { Icon(androidx.compose.material.icons.Icons.Default.Stop, tr("Vorlesen stoppen", "Stop reading")) }
        }
    }
}

@Composable
fun SectionTitle(t: String) = Row(Modifier.fillMaxWidth().padding(top = Gap.xl, bottom = Gap.s), verticalAlignment = Alignment.CenterVertically) {
    // A chapter heading in the title face with a fading rule after it.
    Text(t, style = MaterialTheme.typography.titleLargeEmphasized, color = MaterialTheme.colorScheme.onBackground)
    Spacer(Modifier.width(Gap.m))
    Box(Modifier.weight(1f).height(1.dp).background(androidx.compose.ui.graphics.Brush.horizontalGradient(
        listOf(MaterialTheme.colorScheme.outlineVariant, androidx.compose.ui.graphics.Color.Transparent))))
}

@Composable
fun LabeledSlider(label: String, value: Int, min: Int, max: Int, between: Pair<String, String>? = null, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f).padding(end = Gap.s), style = MaterialTheme.typography.bodyMedium)
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(value.toString(), Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        // No tick dots (40 of them on wide ranges looked like a broken bar); whole numbers still.
        val change = { v: Float -> onChange(kotlin.math.round(v).toInt()) }
        if (min != -max) Slider(value = value.toFloat(), onValueChange = change, valueRange = min.toFloat()..max.toFloat())
        else {
            // Between two opposites the bar grows from the middle: nothing chosen, nothing filled.
            val state = remember(min, max) { SliderState(value.toFloat(), trackRange = min.toFloat()..max.toFloat()) }
            LaunchedEffect(value) { if (kotlin.math.round(state.value).toInt() != value) state.value = value.toFloat() }
            Slider(state = state, onValueChange = { state.value = it; change(it) }, track = { SliderDefaults.CenteredTrack(it) })
        }
        // What the two ends mean: "Abweisend ↔ Liebevoll" → Abweisend … Liebevoll; a single word → none … very. [between] says it outright.
        val ends = label.split("↔").map { it.substringAfter(": ").substringBefore('(').trim() }
        val (left, right) = between ?: if (ends.size == 2) ends[0] to ends[1] else tr("gar nicht", "not at all") to tr("sehr", "very")
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            Text(left, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (min < 0) Text(tr("neutral", "neutral"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(right, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    // The whole line switches, not only the little thumb.
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = Gap.m), style = MaterialTheme.typography.bodyMedium)
        Switch(
            checked, null,
            thumbContent = if (checked) { { Icon(Icons.Default.Check, null, Modifier.size(SwitchDefaults.IconSize)) } } else null,
        )
    }
}

/** Expressive connected button group for single choice (replaces rows of chips). */
@Composable
fun <T> ChoiceGroup(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, (value, label) ->
            ToggleButton(
                checked = value == selected,
                onCheckedChange = { onSelect(value) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) {
                // With three or more options the check ate the label ("🔥 Angesagt" showed as "🔥"); the fill marks the choice.
                if (value == selected && options.size <= 2) { Icon(Icons.Default.Check, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)) }
                FitText(label, MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun StatPill(text: String) = Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Text(text, Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.onSurface)
}

/** Expressive wavy progress bar for downloads etc. */
@Composable
fun WavyProgress(progress: Float, modifier: Modifier = Modifier) =
    LinearWavyProgressIndicator(progress = { progress }, modifier = modifier.fillMaxWidth().padding(vertical = 4.dp))

/** A titled block that folds away, so long forms show their structure instead of a wall of fields. */
@Composable
fun ExpandableSection(title: String, subtitle: String? = null, initiallyOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    val rot by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, label = "chev")
    Surface(Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())) {
            Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                Icon(Icons.Default.ExpandMore, null, Modifier.graphicsLayer { rotationZ = rot })
            }
            if (open) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), content = content)
        }
    }
}

/** One line that rather gets smaller than loses its end: for buttons side by side when the phone's type is set large. */
@Composable
fun FitText(text: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) = Text(text, modifier, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = style,
    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp))
