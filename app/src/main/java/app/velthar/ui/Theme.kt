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
 * Velthar's look: a dark-fantasy book. Ink and warm plum instead of grey, antique gold for what matters,
 * blood crimson for you (the player), verdigris for magic. A serif (Fraunces) for titles, a book face
 * (Literata) for the story, the system sans for controls. Gold hairlines and small ornaments instead of
 * big coloured blobs. Light mode is parchment.
 */

// ------------------------------------------------------------------------------------------- type

/** Titles: Fraunces, a soft old-style serif with a bit of mischief (fits "Die Schönheit hat Zähne"). */
val DisplayFont = FontFamily(
    Font(R.font.fraunces_semibold, FontWeight.SemiBold),
    Font(R.font.fraunces_bold, FontWeight.Bold),
)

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

private val Gold = Color(0xFFD9B36A)
private val Crimson = Color(0xFFE8848C)

private val VelDark = darkColorScheme(
    primary = Gold, onPrimary = Color(0xFF2B1E05),
    primaryContainer = Color(0xFF4A3712), onPrimaryContainer = Color(0xFFF3DDAE),
    secondary = Crimson, onSecondary = Color(0xFF4A0C14),
    secondaryContainer = Color(0xFF5A1A24), onSecondaryContainer = Color(0xFFFFD9DC),
    tertiary = Color(0xFF7FC1B4), onTertiary = Color(0xFF0B3730),
    tertiaryContainer = Color(0xFF1E4640), onTertiaryContainer = Color(0xFFCFF2EA),
    background = Color(0xFF0E0B10), onBackground = Color(0xFFECE3D6),
    surface = Color(0xFF110D13), onSurface = Color(0xFFECE3D6),
    surfaceVariant = Color(0xFF2E2633), onSurfaceVariant = Color(0xFFB8ACA2),
    surfaceContainerLowest = Color(0xFF0A080B), surfaceContainerLow = Color(0xFF16111A),
    surfaceContainer = Color(0xFF1B1520), surfaceContainerHigh = Color(0xFF231C28),
    surfaceContainerHighest = Color(0xFF2D2532),
    outline = Color(0xFF75685E), outlineVariant = Color(0xFF3A3036),
    error = Color(0xFFFF8A80), onError = Color(0xFF4A0404), errorContainer = Color(0xFF5C1515), onErrorContainer = Color(0xFFFFDAD5),
    inverseSurface = Color(0xFFECE3D6), inverseOnSurface = Color(0xFF1B1520), inversePrimary = Color(0xFF7A5A17),
    surfaceTint = Gold, scrim = Color.Black,
)

private val VelLight = lightColorScheme(
    primary = Color(0xFF7A5A17), onPrimary = Color.White,
    primaryContainer = Color(0xFFEBD3A0), onPrimaryContainer = Color(0xFF2B1E05),
    secondary = Color(0xFF8E2430), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF2CFD2), onSecondaryContainer = Color(0xFF3B0910),
    tertiary = Color(0xFF2F6B61), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCBE7E0), onTertiaryContainer = Color(0xFF00201B),
    background = Color(0xFFF3EBDD), onBackground = Color(0xFF1F1A17),
    surface = Color(0xFFF5EEE2), onSurface = Color(0xFF1F1A17),
    surfaceVariant = Color(0xFFE6DBC9), onSurfaceVariant = Color(0xFF5A4F47),
    surfaceContainerLowest = Color(0xFFFBF7F0), surfaceContainerLow = Color(0xFFEFE6D6),
    surfaceContainer = Color(0xFFEAE0CE), surfaceContainerHigh = Color(0xFFE3D8C4),
    surfaceContainerHighest = Color(0xFFDCCFB8),
    outline = Color(0xFF8C7E70), outlineVariant = Color(0xFFCDBFAC),
    error = Color(0xFFB3261E), errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF2A2420), inverseOnSurface = Color(0xFFF3EBDD), inversePrimary = Gold,
    surfaceTint = Color(0xFF7A5A17),
)

/** Crisper than stock Expressive: a book, not a toy. */
private val VelShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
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

/** The page behind everything: ink with a faint warm glow from above and darker edges (or parchment in light mode). */
fun Modifier.velBackdrop(): Modifier = composed {
    val cs = MaterialTheme.colorScheme
    val glow = cs.primary.copy(alpha = if (cs.background.luminance() < 0.5f) 0.07f else 0.10f)
    val edge = Color.Black.copy(alpha = if (cs.background.luminance() < 0.5f) 0.45f else 0.06f)
    background(cs.background).drawBehind {
        drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(size.width * 0.5f, 0f), radius = size.maxDimension * 0.75f))
        drawRect(Brush.radialGradient(listOf(Color.Transparent, edge), center = center, radius = size.maxDimension * 0.85f))
    }
}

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
