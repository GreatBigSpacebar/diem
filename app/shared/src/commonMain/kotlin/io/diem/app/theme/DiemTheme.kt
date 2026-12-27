package io.diem.app.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.diem.lib.entities.Priority
import core.diem.lib.entities.PriorityGroup
import core.diem.lib.entities.Status
import io.diem.app.resources.Res
import io.diem.app.resources.jetbrains_mono
import io.diem.app.resources.plus_jakarta_sans
import io.diem.app.resources.space_grotesk
import org.jetbrains.compose.resources.Font

private val Alabaster = Color(0xFFF7F6F2)
private val PaperWhite = Color(0xFFFFFFFF)
private val WarmTint = Color(0xFFEFEDE7)
private val HairlineLight = Color(0xFFE2DFD7)
private val InkCharcoal = Color(0xFF17181C)
private val InkMuted = Color(0xFF5D6068)

private val Obsidian = Color(0xFF111216)
private val SlateSurface = Color(0xFF1A1C22)
private val SlateElevated = Color(0xFF23262F)
private val HairlineDark = Color(0xFF2E323D)
private val CreamInk = Color(0xFFEDEBE6)
private val CreamMuted = Color(0xFFA2A5AE)

val CobaltPrimary = Color(0xFF2456D3)
val CobaltLight = Color(0xFF6E96FF)
val HighlightGold = Color(0xFFE5A524)
val DangerCrimson = Color(0xFFD42E3F)
val StoneUnassigned = Color(0xFF9A9A95)

private val LightColors = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E9FB),
    onPrimaryContainer = Color(0xFF0E296E),
    secondary = Color(0xFF0E8FA3),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8F0F4),
    onSecondaryContainer = Color(0xFF063D46),
    tertiary = HighlightGold,
    onTertiary = InkCharcoal,
    tertiaryContainer = Color(0xFFFAF0D7),
    onTertiaryContainer = Color(0xFF5C3E00),
    background = Alabaster,
    onBackground = InkCharcoal,
    surface = Alabaster,
    onSurface = InkCharcoal,
    surfaceVariant = WarmTint,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = PaperWhite,
    surfaceContainerLow = Color(0xFFFBFBF9),
    surfaceContainer = WarmTint,
    surfaceContainerHigh = Color(0xFFE9E6DF),
    surfaceContainerHighest = Color(0xFFE1DDD4),
    outline = Color(0xFFC9C4B8),
    outlineVariant = HairlineLight,
    error = DangerCrimson,
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E7),
    onErrorContainer = Color(0xFF6E0D17),
)

private val DarkColors = darkColorScheme(
    primary = CobaltLight,
    onPrimary = Color(0xFF0A1D52),
    primaryContainer = Color(0xFF1A3685),
    onPrimaryContainer = Color(0xFFDCE5FF),
    secondary = Color(0xFF4CC6D9),
    onSecondary = Color(0xFF00363F),
    secondaryContainer = Color(0xFF0A4D58),
    onSecondaryContainer = Color(0xFFC7F2FA),
    tertiary = Color(0xFFF3BF4E),
    onTertiary = Color(0xFF3E2900),
    tertiaryContainer = Color(0xFF5A3E00),
    onTertiaryContainer = Color(0xFFFFE7B0),
    background = Obsidian,
    onBackground = CreamInk,
    surface = Obsidian,
    onSurface = CreamInk,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = CreamMuted,
    surfaceContainerLowest = Color(0xFF0D0E12),
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = Color(0xFF2B2F3A),
    surfaceContainerHighest = Color(0xFF343946),
    outline = Color(0xFF454A58),
    outlineVariant = HairlineDark,
    error = Color(0xFFFF6B7A),
    onError = Color(0xFF5A0010),
    errorContainer = Color(0xFF6A1622),
    onErrorContainer = Color(0xFFFFD9DD),
)

@Immutable
data class DiemThemeTokens(
    val isDark: Boolean,
    val monoFont: FontFamily,
)

val LocalDiemTokens = staticCompositionLocalOf {
    DiemThemeTokens(isDark = false, monoFont = FontFamily.Monospace)
}

val PriorityGroup.accentColor: Color
    get() = when (this) {
        PriorityGroup.Unassigned -> StoneUnassigned
        PriorityGroup.High -> Color(0xFFD42E3F)
        PriorityGroup.Medium -> Color(0xFF1B7CC2)
        PriorityGroup.Low -> Color(0xFF139E6E)
    }

val Priority.accentColor: Color
    get() = group.accentColor

val Status.accentColor: Color
    get() = when (this) {
        Status.Unassigned -> StoneUnassigned
        Status.Complete -> Color(0xFF159B56)
        Status.Active -> Color(0xFF0E8FA3)
        Status.Waiting -> Color(0xFF3E69C9)
        Status.OnHold -> Color(0xFFC98C12)
        Status.Cancelled -> Color(0xFFC73C29)
    }

fun Color.fadeIfComplete(isComplete: Boolean): Color =
    if (isComplete) lerp(this, StoneUnassigned, 0.55f) else this

@Composable
fun Color.softContainer(darkTheme: Boolean = LocalDiemTokens.current.isDark): Color =
    if (darkTheme) copy(alpha = 0.20f) else copy(alpha = 0.13f)

@Composable
fun Color.readableInk(darkTheme: Boolean = LocalDiemTokens.current.isDark): Color =
    if (darkTheme) lerp(this, Color.White, 0.35f) else lerp(this, Color.Black, 0.32f)

private val DiemShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun DiemTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val displayFont = FontFamily(Font(Res.font.space_grotesk, FontWeight.Bold))
    val bodyFont = FontFamily(Font(Res.font.plus_jakarta_sans, FontWeight.Normal))
    val monoFont = FontFamily(Font(Res.font.jetbrains_mono, FontWeight.Medium))

    val typography = Typography(
        displaySmall = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = (-0.6).sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.4).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.2).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp,
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 23.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = monoFont,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.2.sp,
        ),
    )

    CompositionLocalProvider(
        LocalDiemTokens provides DiemThemeTokens(isDark = darkTheme, monoFont = monoFont),
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = typography,
            shapes = DiemShapes,
            content = content,
        )
    }
}
