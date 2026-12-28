package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** A phone held sideways: wide, but hardly any height. */
@Composable internal fun sideways() = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp && it.screenHeightDp < 600 }

/** A picture and what is said there: above each other, or side by side on a phone held sideways, so that the words keep their room. */
@Composable
internal fun Beside(modifier: Modifier, height: Dp, picture: (@Composable (Modifier) -> Unit)?, content: @Composable ColumnScope.() -> Unit) =
    if (picture != null && sideways()) Row(modifier) { Box(Modifier.weight(0.42f).fillMaxHeight()) { picture(Modifier.fillMaxHeight()) }; Column(Modifier.weight(0.58f).fillMaxHeight(), content = content) }
    else Column(modifier) { picture?.invoke(Modifier.height(height)); content() }

/** The table of a game: first the scene, then what lies in front of you. Upright below it, held sideways next to it. */
@Composable
internal fun GameTable(modifier: Modifier, content: @Composable () -> Unit) {
    val side = sideways()
    Layout(content, modifier) { parts, room ->
        val w = room.maxWidth; val h = room.maxHeight; val half = w * 11 / 20
        val hand = parts[1].measure(if (side) Constraints.fixed(half, h) else Constraints(minWidth = w, maxWidth = w, maxHeight = h))
        val scene = parts[0].measure(if (side) Constraints.fixed(w - half, h) else Constraints.fixed(w, (h - hand.height).coerceAtLeast(0)))
        layout(w, h) { scene.place(0, 0); if (side) hand.place(w - half, 0) else hand.place(0, h - hand.height) }
    }
}

/** What lies in front of you may be higher than a phone held sideways: then it scrolls. [share] is how much of the screen it takes upright. */
@Composable
internal fun Modifier.inHand(share: Float? = null): Modifier {
    val side = sideways(); val scroll = rememberScrollState()
    return when { side -> statusBarsPadding().verticalScroll(scroll); share != null -> heightIn(max = (LocalConfiguration.current.screenHeightDp * share).dp).verticalScroll(scroll); else -> this }
}
