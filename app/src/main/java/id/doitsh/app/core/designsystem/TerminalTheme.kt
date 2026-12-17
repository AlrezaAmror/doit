package id.doitsh.app.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.doitsh.app.R

object TerminalColors {
    val Background = Color(0xFF0D1117)
    val Surface = Color(0xFF131921)
    val SurfaceElevated = Color(0xFF161E29)
    val Border = Color(0xFF28352E)
    val BorderActive = Color(0xFF00FF41)

    val PhosphorGreen = Color(0xFF00FF41)
    val PhosphorDim = Color(0xFF56B870)
    val MutedText = Color(0xFF6E8B74)
    val Amber = Color(0xFFFFB000)       // Warning / Budget 80% / Pending
    val Red = Color(0xFFFF5555)         // Expense / Error / Budget 100%
    val Cyan = Color(0xFF8BE9FD)        // Income / Akun / Highlight
}

val JetBrainsMonoFamily = try {
    FontFamily(
        Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
        Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
        Font(R.font.jetbrains_mono_bold, FontWeight.Bold)
    )
} catch (_: Throwable) {
    FontFamily.Monospace
}

private val TerminalColorScheme = darkColorScheme(
    primary = TerminalColors.PhosphorGreen,
    onPrimary = TerminalColors.Background,
    secondary = TerminalColors.Cyan,
    onSecondary = TerminalColors.Background,
    tertiary = TerminalColors.Amber,
    background = TerminalColors.Background,
    onBackground = TerminalColors.PhosphorGreen,
    surface = TerminalColors.Surface,
    onSurface = TerminalColors.PhosphorGreen,
    surfaceVariant = TerminalColors.SurfaceElevated,
    onSurfaceVariant = TerminalColors.PhosphorDim,
    outline = TerminalColors.Border,
    error = TerminalColors.Red,
    onError = TerminalColors.Background
)

private val TerminalShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

private val TerminalTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = TerminalColors.PhosphorGreen
    ),
    titleMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = TerminalColors.PhosphorGreen
    ),
    bodyMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = TerminalColors.PhosphorGreen
    ),
    bodySmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        color = TerminalColors.PhosphorDim
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = TerminalColors.PhosphorGreen
    )
)

@Composable
fun DoitTerminalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TerminalColorScheme,
        shapes = TerminalShapes,
        typography = TerminalTypography,
        content = content
    )
}
