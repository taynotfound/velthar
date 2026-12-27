package app.velthar.ui

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import app.velthar.AppViewModel
import app.velthar.ai.Ambience
import app.velthar.ai.Scape
import app.velthar.ai.SongPlayer
import app.velthar.ai.Speech
import app.velthar.data.*
import app.velthar.ui.street.Climate
import app.velthar.ui.street.scapeOf

/*
 * What one hears while reading: the sea under the ship, the fire at the camp, rain on the roof. The same sounds as in the
 * town one walks through, only softer, so that they stay behind the words.
 */

/** A sky a narrator put into words, as the sounds know it. */
private fun climateOf(w: Weather) = when (w) { Weather.RAIN -> Climate(rain = 0.6f); Weather.STORM -> Climate(rain = 0.95f); Weather.SNOW -> Climate(cover = 0.9f, flakes = 0.6f); else -> Climate.CLEAR }

/** The sound of a scene. [room] null: nobody said where; then only the weather is heard. */
internal fun sceneScape(room: Room?, world: String, weather: Weather, night: Float, people: Int): Scape {
    val sky = climateOf(weather)
    if (room == null) return Scape(rain = sky.rain, thunder = if (weather == Weather.STORM) 0.8f else 0f)
    val s = scapeOf(room, world, sky, night, people)
    // A story is not a town at work: no hammer and no hooves between the lines, and the people talk more quietly.
    return s.copy(bustle = 0f, voices = s.voices * 0.6f, thunder = if (weather != Weather.STORM || room == Room.CAVE) 0f else if (s.inside) 0.4f else 0.8f)
}

/** The scene can be heard while its screen is open, if one wants to. Somebody who reads aloud or sings comes first. */
@Composable
internal fun HearScene(vm: AppViewModel, room: Room?, world: String, weather: Weather, night: Float?, people: Int = 0) {
    if (!vm.data.settings.sceneSound) return
    val scape = remember(room, world, weather, night, people) { sceneScape(room, world, weather, night ?: 0.3f, people) }
    Hear(scape, vm.data.settings.musicVolume.coerceAtLeast(0.2f) * if (SongPlayer.playing != null && !SongPlayer.paused) 0.15f else if (Speech.speaking && !Speech.paused) 0.4f else 1f)
}

/** The place can be heard while its screen is open and in front. */
@Composable
internal fun Hear(scape: Scape, level: Float = 1f) {
    if (paintInline) return   // pictures for tests are silent
    val me = remember { Any() }; val owner = LocalLifecycleOwner.current; val now by rememberUpdatedState(scape); val loud by rememberUpdatedState(level)
    var front by remember { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) { front = false; Ambience.leave(me) } else if (e == Lifecycle.Event.ON_START) { front = true; Ambience.enter(me, now, loud) } }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o); Ambience.leave(me) }
    }
    LaunchedEffect(scape, level) { if (front) Ambience.enter(me, scape, level) }
}

/** The line in a menu that switches the sounds of the scene. */
@Composable
internal fun SceneSoundItem(vm: AppViewModel, done: () -> Unit) { val on = vm.data.settings.sceneSound
    androidx.compose.material3.DropdownMenuItem({ androidx.compose.material3.Text(if (on) tr("Geräusche des Orts aus", "Sounds of the place off") else tr("Geräusche des Orts an", "Sounds of the place on")) },
        { done(); vm.updateSettings { it.copy(sceneSound = !on) } }, leadingIcon = { androidx.compose.material3.Icon(Icons.Default.GraphicEq, null) }) }
