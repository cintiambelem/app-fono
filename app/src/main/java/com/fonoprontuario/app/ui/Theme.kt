package com.fonoprontuario.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fonoprontuario.app.data.ThemeMode

/** Spacing steps shared by every screen. */
object Spacing {
    val extraSmall = 4.dp
    val small = 8.dp
    val compact = 12.dp
    val medium = 16.dp

    /** Side margin of the screens, and the distance between cards. */
    val screen = 20.dp

    /** Keeps the last item of a list clear of the floating action button. */
    val belowList = 96.dp
}

/** Smallest touch target recommended by Material and by the Android accessibility guidelines. */
val MinTouchTarget = 48.dp

/** Soft background and a dark (or light, in the dark theme) text of the same hue. */
@Immutable
data class Tone(val container: Color, val content: Color)

/** Colors that carry meaning. Material has no roles for success, warning or information. */
@Immutable
data class SemanticColors(
    val success: Tone,
    val warning: Tone,
    val danger: Tone,
    val info: Tone,
    val neutral: Tone,
    /** Only tell patients apart; they mean nothing. */
    val avatars: List<Tone>,
    /** Transparent in the dark theme, where cards stand out by being lighter than the background. */
    val shadow: Color,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF3EF),
    onPrimaryContainer = Color(0xFF0B4F4A),
    inversePrimary = Color(0xFF6FD3C6),
    secondary = Color(0xFF44615E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF3EF),
    onSecondaryContainer = Color(0xFF0B4F4A),
    tertiary = Color(0xFF8A4B08),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFDEFD8),
    onTertiaryContainer = Color(0xFF7A4206),
    error = Color(0xFFB83A32),
    onError = Color.White,
    errorContainer = Color(0xFFFDE9E6),
    onErrorContainer = Color(0xFF8F2A23),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF1A2B30),
    surface = Color(0xFFF7F8FA),
    onSurface = Color(0xFF1A2B30),
    surfaceVariant = Color(0xFFF1F4F6),
    onSurfaceVariant = Color(0xFF52646B),
    inverseSurface = Color(0xFF243439),
    inverseOnSurface = Color(0xFFF1F4F6),
    outline = Color(0xFF75868C),
    outlineVariant = Color(0xFFE4E9EC),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDDE2E5),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF1F4F6),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6FD3C6),
    onPrimary = Color(0xFF05302C),
    primaryContainer = Color(0xFF1B4541),
    onPrimaryContainer = Color(0xFFBDEBE4),
    inversePrimary = Color(0xFF0F766E),
    secondary = Color(0xFFA9C9C5),
    onSecondary = Color(0xFF15322F),
    secondaryContainer = Color(0xFF1B4541),
    onSecondaryContainer = Color(0xFFBDEBE4),
    tertiary = Color(0xFFF3C07A),
    onTertiary = Color(0xFF432A05),
    tertiaryContainer = Color(0xFF443419),
    onTertiaryContainer = Color(0xFFF8D9A8),
    error = Color(0xFFF2A79F),
    onError = Color(0xFF4F130E),
    errorContainer = Color(0xFF4A2A28),
    onErrorContainer = Color(0xFFF9CDC8),
    background = Color(0xFF0F171A),
    onBackground = Color(0xFFE6EDEF),
    surface = Color(0xFF0F171A),
    onSurface = Color(0xFFE6EDEF),
    surfaceVariant = Color(0xFF223036),
    onSurfaceVariant = Color(0xFFA9B9BF),
    inverseSurface = Color(0xFFDCE5E8),
    inverseOnSurface = Color(0xFF1A2B30),
    outline = Color(0xFF7D8F96),
    outlineVariant = Color(0xFF2A393F),
    surfaceBright = Color(0xFF2A393F),
    surfaceDim = Color(0xFF0F171A),
    surfaceContainerLowest = Color(0xFF0C1316),
    surfaceContainerLow = Color(0xFF182226),
    surfaceContainer = Color(0xFF182226),
    surfaceContainerHigh = Color(0xFF1D292E),
    surfaceContainerHighest = Color(0xFF223036),
)

private val LightSemanticColors = SemanticColors(
    success = Tone(Color(0xFFDFF5E8), Color(0xFF17603A)),
    warning = Tone(Color(0xFFFDEFD8), Color(0xFF7A4206)),
    danger = Tone(Color(0xFFFDE9E6), Color(0xFF8F2A23)),
    info = Tone(Color(0xFFE5EDFC), Color(0xFF2B4C8C)),
    neutral = Tone(Color(0xFFEDF0F2), Color(0xFF4A5B62)),
    avatars = listOf(
        Tone(Color(0xFFD9F0EC), Color(0xFF0B4F4A)),
        Tone(Color(0xFFEBE6FA), Color(0xFF4F3D8F)),
        Tone(Color(0xFFFBE5EE), Color(0xFF86315A)),
        Tone(Color(0xFFDFEEF9), Color(0xFF1F5478)),
    ),
    shadow = Color(0xFF3B5560),
)

private val DarkSemanticColors = SemanticColors(
    success = Tone(Color(0xFF1C4030), Color(0xFFB2E8CB)),
    warning = Tone(Color(0xFF443419), Color(0xFFF8D9A8)),
    danger = Tone(Color(0xFF4A2A28), Color(0xFFF9CDC8)),
    info = Tone(Color(0xFF26385A), Color(0xFFC9DAFA)),
    neutral = Tone(Color(0xFF2A393F), Color(0xFFBCC9CE)),
    avatars = listOf(
        Tone(Color(0xFF1B4541), Color(0xFFBDEBE4)),
        Tone(Color(0xFF372F58), Color(0xFFDAD0FA)),
        Tone(Color(0xFF4D2B3D), Color(0xFFF8CCDF)),
        Tone(Color(0xFF213F54), Color(0xFFC3E1F6)),
    ),
    shadow = Color.Transparent,
)

private val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

val semanticColors: SemanticColors
    @Composable
    @ReadOnlyComposable
    get() = LocalSemanticColors.current

/** Digits of equal width, so amounts line up and do not shift when they change. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Hierarchy comes from weight; the sizes stay at the Material 3 defaults and follow the system font scale. */
private val FonoTypography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontWeight = FontWeight.SemiBold).tabular(),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** 12dp for fields and buttons, 16dp for cards. Badges and chips use CircleShape. */
private val FonoShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun FonoTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalSemanticColors provides if (darkTheme) DarkSemanticColors else LightSemanticColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = FonoShapes,
            typography = FonoTypography,
            content = content,
        )
    }
}
