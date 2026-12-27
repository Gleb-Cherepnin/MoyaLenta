package app.moyalenta.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moyalenta.R
import app.moyalenta.core.model.ThemeMode

/** Отступы. Вне этой шкалы значений в экранах быть не должно. */
object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 40.dp

    /** Минимальная область касания. */
    val touch = 48.dp

    /** На планшете строки не растягиваются шире. */
    val contentWidth = 640.dp
}

private object Palette {
    val Ink = Color(0xFF14161B)
    val InkRaised = Color(0xFF1E2128)
    val InkLine = Color(0xFF343843)
    val Paper = Color(0xFFF6F2EA)
    val PaperRaised = Color(0xFFEAE4D8)
    val PaperLine = Color(0xFFCFC7B7)
    val Chalk = Color(0xFFF4EFE6)
    val ChalkDim = Color(0xFFABA79F)
    val Graphite = Color(0xFF5C5A55)
    val Amber = Color(0xFFFFB454)
    val AmberDeep = Color(0xFF8A5000)
    val Coral = Color(0xFFFF8A73)
    val CoralDeep = Color(0xFFA8321C)
}

/**
 * primary закрашивает кнопки, на нём всегда тёмный текст.
 * tertiary это тот же акцент для текста и значков: в светлой теме он темнее ради контраста.
 */
private val DarkColors = darkColorScheme(
    primary = Palette.Amber,
    onPrimary = Palette.Ink,
    secondary = Palette.ChalkDim,
    onSecondary = Palette.Ink,
    secondaryContainer = Palette.InkLine,
    onSecondaryContainer = Palette.Chalk,
    tertiary = Palette.Amber,
    onTertiary = Palette.Ink,
    background = Palette.Ink,
    onBackground = Palette.Chalk,
    surface = Palette.Ink,
    onSurface = Palette.Chalk,
    surfaceVariant = Palette.InkRaised,
    surfaceContainerHigh = Palette.InkRaised,
    surfaceContainerHighest = Palette.InkLine,
    onSurfaceVariant = Palette.ChalkDim,
    outline = Palette.ChalkDim,
    outlineVariant = Palette.InkLine,
    error = Palette.Coral,
    onError = Palette.Ink,
    inverseSurface = Palette.Chalk,
    inverseOnSurface = Palette.Ink,
    inversePrimary = Palette.AmberDeep,
)

private val LightColors = lightColorScheme(
    primary = Palette.Amber,
    onPrimary = Palette.Ink,
    secondary = Palette.Graphite,
    onSecondary = Palette.Paper,
    secondaryContainer = Palette.PaperLine,
    onSecondaryContainer = Palette.Ink,
    tertiary = Palette.AmberDeep,
    onTertiary = Palette.Paper,
    background = Palette.Paper,
    onBackground = Palette.Ink,
    surface = Palette.Paper,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.PaperRaised,
    surfaceContainerHigh = Palette.PaperRaised,
    surfaceContainerHighest = Palette.PaperLine,
    onSurfaceVariant = Palette.Graphite,
    outline = Palette.Graphite,
    outlineVariant = Palette.PaperLine,
    error = Palette.CoralDeep,
    onError = Palette.Paper,
    inverseSurface = Palette.Ink,
    inverseOnSurface = Palette.Chalk,
    inversePrimary = Palette.Amber,
)

@OptIn(ExperimentalTextApi::class)
private fun variable(resource: Int, weight: FontWeight) =
    Font(resource, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Unbounded = FontFamily(variable(R.font.unbounded, FontWeight.SemiBold))
private val Golos = FontFamily(
    variable(R.font.golos_text, FontWeight.Normal),
    variable(R.font.golos_text, FontWeight.SemiBold),
)

private fun display(size: Int, line: Int) =
    TextStyle(fontFamily = Unbounded, fontWeight = FontWeight.SemiBold, fontSize = size.sp, lineHeight = line.sp)

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Golos, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private val AppTypography = Typography(
    displayLarge = display(size = 56, line = 60),
    headlineMedium = display(size = 26, line = 34),
    titleLarge = display(size = 18, line = 26),
    titleMedium = text(size = 17, line = 23, weight = FontWeight.SemiBold),
    titleSmall = text(size = 15, line = 20, weight = FontWeight.SemiBold),
    bodyLarge = text(size = 16, line = 23),
    bodyMedium = text(size = 14, line = 20),
    bodySmall = text(size = 13, line = 18),
    labelLarge = text(size = 15, line = 20, weight = FontWeight.SemiBold),
    labelMedium = text(size = 12, line = 16, weight = FontWeight.SemiBold),
    labelSmall = text(size = 12, line = 16),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun MoyaLentaTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
