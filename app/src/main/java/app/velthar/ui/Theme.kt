package app.velthar.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.velthar.R
import app.velthar.data.AppSettings

/*
 * Velthar's look, "Living world": looking into a lantern-lit town at dusk. Night ink with a cool blue cast,
 * lantern amber for what you can act on, moss for life going on without you (the map, "jetzt"), warm sand for
 * quiet controls (the secondary role), and rose crimson only for you and the heart ([Heart], outside the
 * Material roles so chips and tonal buttons never turn red). The companions' portraits are the colour; the chrome stays quiet around them.
 * Fraunces for titles, Literata for the story and spoken lines, the system sans for controls.
 * Light mode is the same town by day: warm parchment, darker inks.
 */

/** One spacing scale for every screen: tight inside a group, generous between groups. */
object Gap {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val page = 20.dp      // screen side margin
    val xl = 24.dp
    val xxl = 32.dp
}

// ------------------------------------------------------------------------------------------- type

/** Titles: Fraunces, a soft old-style serif with a bit of mischief (fits "Die Schönheit hat Zähne"). */
val DisplayFont = FontFamily(
    Font(R.font.fraunces_semibold, FontWeight.SemiBold),
    Font(R.font.fraunces_bold, FontWeight.Bold),
)

/** What somebody wrote by hand: Caveat. */
val HandFont = FontFamily(Font(R.font.caveat_medium, FontWeight.Medium))

/** The story itself: Literata, made for long reading on screens. */
val BookFont = FontFamily(
    Font(R.font.literata_regular, FontWeight.Normal),
    Font(R.font.literata_semibold, FontWeight.SemiBold),
    Font(R.font.literata_italic, FontWeight.Normal, FontStyle.Italic),
)

private fun velTypography(): Typography {
    val b = Typography()
    fun display(s: TextStyle, w: FontWeight = FontWeight.SemiBold, track: Double = 0.0) = s.copy(fontFamily = DisplayFont, fontWeight = w, letterSpacing = track.em)
    return b.copy(
        displayLarge = display(b.displayLarge, FontWeight.Bold, -0.02),
        displayMedium = display(b.displayMedium, FontWeight.Bold, -0.02),
        displaySmall = display(b.displaySmall, FontWeight.Bold, -0.01),
        headlineLarge = display(b.headlineLarge),
        headlineMedium = display(b.headlineMedium),
        headlineSmall = display(b.headlineSmall),
        titleLarge = display(b.titleLarge),
        titleMedium = b.titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.01.em),
        labelLarge = b.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.03.em),
        bodyLarge = b.bodyLarge.copy(lineHeight = 25.sp),
        bodyMedium = b.bodyMedium.copy(lineHeight = 21.sp),
        // Expressive "emphasized" styles: same faces, a step bolder.
        displayLargeEmphasized = display(b.displayLargeEmphasized, FontWeight.Bold, -0.02),
        displayMediumEmphasized = display(b.displayMediumEmphasized, FontWeight.Bold, -0.02),
        displaySmallEmphasized = display(b.displaySmallEmphasized, FontWeight.Bold, -0.01),
        headlineLargeEmphasized = display(b.headlineLargeEmphasized, FontWeight.Bold),
        headlineMediumEmphasized = display(b.headlineMediumEmphasized, FontWeight.Bold),
        headlineSmallEmphasized = display(b.headlineSmallEmphasized, FontWeight.Bold),
        titleLargeEmphasized = display(b.titleLargeEmphasized, FontWeight.Bold),
        titleMediumEmphasized = display(b.titleMediumEmphasized, FontWeight.SemiBold),
        titleSmallEmphasized = display(b.titleSmallEmphasized, FontWeight.SemiBold),
    )
}

/** Narration in story mode. */
val StoryText: TextStyle get() = TextStyle(fontFamily = BookFont, fontSize = 17.sp, lineHeight = 28.sp, letterSpacing = 0.005.em)

// ------------------------------------------------------------------------------------------- colour

private val Lantern = Color(0xFFF2B65E)

private val VelDark = darkColorScheme(
    primary = Lantern, onPrimary = Color(0xFF2A1900),
    primaryContainer = Color(0xFF4B3311), onPrimaryContainer = Color(0xFFFFDDB0),
    secondary = Color(0xFFD9C4A4), onSecondary = Color(0xFF3A2D18),
    secondaryContainer = Color(0xFF39332A), onSecondaryContainer = Color(0xFFF3E3C8),
    tertiary = Color(0xFF9DCB98), onTertiary = Color(0xFF0E3514),
    tertiaryContainer = Color(0xFF213A26), onTertiaryContainer = Color(0xFFCDEBC8),
    background = Color(0xFF0C0E13), onBackground = Color(0xFFEDE6DA),
    surface = Color(0xFF101218), onSurface = Color(0xFFEDE6DA),
    surfaceVariant = Color(0xFF2A2D36), onSurfaceVariant = Color(0xFFB2AB9F),
    surfaceContainerLowest = Color(0xFF090A0E), surfaceContainerLow = Color(0xFF14161D),
    surfaceContainer = Color(0xFF191B23), surfaceContainerHigh = Color(0xFF20232C),
    surfaceContainerHighest = Color(0xFF2A2D37),
    outline = Color(0xFF706B63), outlineVariant = Color(0xFF33363F),
    error = Color(0xFFFF8A80), onError = Color(0xFF4A0404), errorContainer = Color(0xFF5C1515), onErrorContainer = Color(0xFFFFDAD5),
    inverseSurface = Color(0xFFEDE6DA), inverseOnSurface = Color(0xFF191B23), inversePrimary = Color(0xFF855700),
    surfaceTint = Lantern, scrim = Color.Black,
)

private val VelLight = lightColorScheme(
    primary = Color(0xFF855700), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDB0), onPrimaryContainer = Color(0xFF2A1900),
    secondary = Color(0xFF6B5C46), onSecondary = Color.White,
    secondaryContainer = Color(0xFFEFE1C8), onSecondaryContainer = Color(0xFF241A0B),
    tertiary = Color(0xFF3B6A3C), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCDEBC8), onTertiaryContainer = Color(0xFF02210A),
    background = Color(0xFFF6F0E5), onBackground = Color(0xFF1E1B16),
    surface = Color(0xFFF8F2E7), onSurface = Color(0xFF1E1B16),
    surfaceVariant = Color(0xFFE9DFCF), onSurfaceVariant = Color(0xFF575047),
    surfaceContainerLowest = Color(0xFFFFFCF6), surfaceContainerLow = Color(0xFFF1EADD),
    surfaceContainer = Color(0xFFEBE3D5), surfaceContainerHigh = Color(0xFFE5DCCC),
    surfaceContainerHighest = Color(0xFFDDD3C1),
    outline = Color(0xFF857C70), outlineVariant = Color(0xFFD3C8B6),
    error = Color(0xFFB3261E), errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF2C2924), inverseOnSurface = Color(0xFFF6F0E5), inversePrimary = Lantern,
    surfaceTint = Color(0xFF855700),
)

/** Crisp rounded rectangles: windows and pages, not blobs. */
private val VelShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VelTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val ctx = LocalContext.current
    val scheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> VelDark
        else -> VelLight
    }
    // Text size setting scales on top of the phone's own font size.
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale * settings.textScale.coerceIn(0.8f, 1.5f)),
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            shapes = VelShapes,
            typography = velTypography(),
            content = content,
        )
    }
}

// ------------------------------------------------------------------------------------------- shared design pieces

/** The sky behind everything: dusk blue at the top, a faint lantern glow low down, darker edges (parchment by day). */
fun Modifier.velBackdrop(): Modifier = composed {
    val cs = MaterialTheme.colorScheme
    val dark = cs.background.luminance() < 0.5f
    val sky = (if (dark) Color(0xFF1B2333) else Color(0xFFE9E4D6)).copy(alpha = if (dark) 0.55f else 0.6f)
    val glow = cs.primary.copy(alpha = if (dark) 0.06f else 0.08f)
    val edge = Color.Black.copy(alpha = if (dark) 0.35f else 0.04f)
    background(cs.background).drawBehind {
        drawRect(Brush.verticalGradient(listOf(sky, Color.Transparent), endY = size.height * 0.45f))
        drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(size.width * 0.5f, size.height), radius = size.maxDimension * 0.6f))
        drawRect(Brush.radialGradient(listOf(Color.Transparent, edge), center = center, radius = size.maxDimension * 0.85f))
    }
}

/** Crimson for you and the heart: your bubbles, affection, partners. */
object Heart {
    val color: Color @Composable get() = if (isDarkScheme()) Color(0xFFF08E92) else Color(0xFF9B2F3A)
    val container: Color @Composable get() = if (isDarkScheme()) Color(0xFF4E1E27) else Color(0xFFFFDCDC)
    val onContainer: Color @Composable get() = if (isDarkScheme()) Color(0xFFFFDADB) else Color(0xFF400711)
}

/** For a button that cannot be pressed yet but says what is missing ("Tap somebody"): its words stay readable. */
@Composable
fun tellingButton() = androidx.compose.material3.ButtonDefaults.buttonColors(disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun isDarkScheme() = MaterialTheme.colorScheme.background.luminance() < 0.5f

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/**
 * The app's root: the backdrop plus the default text colour. A transparent Surface alone falls back to
 * black text (there is no colour to derive it from) – that made titles black on the phone.
 */
@Composable
fun AppSurface(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize().velBackdrop(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground, content = content)
}

/** A thin gold line around cards and bubbles: the "gilded edge". */
fun Modifier.hairline(shape: Shape, strong: Boolean = false): Modifier = composed {
    val cs = MaterialTheme.colorScheme
    border(1.dp, if (strong) cs.primary.copy(alpha = 0.55f) else cs.outlineVariant.copy(alpha = 0.9f), shape)
}

/** ── ✦ ── : a small ornament that separates sections and story turns. */
@Composable
fun Ornament(modifier: Modifier = Modifier, width: Dp = 120.dp, glyph: String = "✦") {
    val c = MaterialTheme.colorScheme.primary
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(width / 2).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, c.copy(alpha = 0.6f)))))
        Text(glyph, Modifier.padding(horizontal = 10.dp), color = c, fontSize = 11.sp)
        Box(Modifier.width(width / 2).height(1.dp).background(Brush.horizontalGradient(listOf(c.copy(alpha = 0.6f), Color.Transparent))))
    }
}
