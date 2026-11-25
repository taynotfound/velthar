package app.velthar.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.velthar.data.AppSettings

// Velthar identity colours (used when wallpaper colours are off or unavailable): amber gold & dusk violet.
private val VelDark = darkColorScheme(
    primary = Color(0xFFF2BE6E), onPrimary = Color(0xFF412C00),
    primaryContainer = Color(0xFF5D4100), onPrimaryContainer = Color(0xFFFFDDB0),
    secondary = Color(0xFFD4BBFF), onSecondary = Color(0xFF3A2069),
    secondaryContainer = Color(0xFF523882), onSecondaryContainer = Color(0xFFEBDCFF),
    tertiary = Color(0xFFFFB3B0), onTertiary = Color(0xFF5F1416),
    tertiaryContainer = Color(0xFF7E2B2B), onTertiaryContainer = Color(0xFFFFDAD7),
    background = Color(0xFF16121B), onBackground = Color(0xFFEAE0EA),
    surface = Color(0xFF16121B), onSurface = Color(0xFFEAE0EA),
    surfaceVariant = Color(0xFF4A4452), onSurfaceVariant = Color(0xFFCCC3D3),
    surfaceContainerLowest = Color(0xFF110D15), surfaceContainerLow = Color(0xFF1E1A23),
    surfaceContainer = Color(0xFF231E28), surfaceContainerHigh = Color(0xFF2D2833),
    surfaceContainerHighest = Color(0xFF38333E), outline = Color(0xFF968E9D),
)

private val VelLight = lightColorScheme(
    primary = Color(0xFF7B5800), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDB0), onPrimaryContainer = Color(0xFF271900),
    secondary = Color(0xFF6A509B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBDCFF), onSecondaryContainer = Color(0xFF250A54),
    tertiary = Color(0xFF9C4140), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD7), onTertiaryContainer = Color(0xFF410005),
    background = Color(0xFFFFF8F8), onBackground = Color(0xFF1E1A20),
    surface = Color(0xFFFFF8F8), onSurface = Color(0xFF1E1A20),
)

/** Expressive shape scale: noticeably rounder than baseline Material 3. */
private val VelShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(40.dp),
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
            content = content,
        )
    }
}
