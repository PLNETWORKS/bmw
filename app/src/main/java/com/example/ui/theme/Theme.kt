package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.model.ThemeMode

@Immutable
data class AlertaSemanticColors(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val cardElevated: Color,
    val cardMuted: Color,
    val outline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val crimson: Color,
    val crimsonContainer: Color,
    val amber: Color,
    val amberContainer: Color,
    val emerald: Color,
    val emeraldContainer: Color,
    val cyan: Color,
    val cyanContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroImminentStart: Color,
    val heroImminentEnd: Color,
    val heroText: Color,
    val heroSubText: Color,
    val onAccentButton: Color
)

private val DarkSemanticColors = AlertaSemanticColors(
    isDark = true,
    bg = ObsidianBg,
    card = ConsoleSurface,
    cardElevated = ConsoleSurfaceElevated,
    cardMuted = ObsidianBg.copy(alpha = 0.65f),
    outline = ConsoleOutline,
    textPrimary = IceWhite,
    textSecondary = CoolSlate,
    textMuted = MutedSteel,
    crimson = CrimsonBright,
    crimsonContainer = CrimsonContainer,
    amber = AmberBright,
    amberContainer = AmberContainer,
    emerald = EmeraldBright,
    emeraldContainer = EmeraldContainer,
    cyan = CyanTelemetry,
    cyanContainer = CyanContainer,
    heroStart = LaPrimeraRed,
    heroEnd = LaPrimeraRedDeep,
    heroImminentStart = LaPrimeraRedImminent,
    heroImminentEnd = LaPrimeraRedImminentDeep,
    heroText = Color.White,
    heroSubText = Color.White.copy(alpha = 0.90f),
    onAccentButton = ObsidianBg
)

private val LightSemanticColors = AlertaSemanticColors(
    isDark = false,
    bg = OfficeBg,
    card = OfficeSurface,
    cardElevated = OfficeSurfaceElevated,
    cardMuted = OfficeBg,
    outline = OfficeOutline,
    textPrimary = OfficeInkPrimary,
    textSecondary = OfficeInkSecondary,
    textMuted = OfficeInkMuted,
    crimson = CrimsonLightAccent,
    crimsonContainer = CrimsonLightContainer,
    amber = AmberLightAccent,
    amberContainer = AmberLightContainer,
    emerald = EmeraldLightAccent,
    emeraldContainer = EmeraldLightContainer,
    cyan = CyanLightAccent,
    cyanContainer = CyanLightContainer,
    heroStart = LaPrimeraRed,
    heroEnd = LaPrimeraRedDeep,
    heroImminentStart = LaPrimeraRedImminent,
    heroImminentEnd = LaPrimeraRedImminentDeep,
    heroText = Color.White,
    heroSubText = Color.White.copy(alpha = 0.90f),
    onAccentButton = Color.White
)

val LocalAlertaColors = staticCompositionLocalOf { DarkSemanticColors }

private val ControlRoomDarkColorScheme = darkColorScheme(
    primary = CrimsonBright,
    onPrimary = IceWhite,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = IceWhite,
    secondary = AmberSignal,
    onSecondary = ObsidianBg,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberBright,
    tertiary = EmeraldActive,
    onTertiary = ObsidianBg,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldBright,
    background = ObsidianBg,
    onBackground = IceWhite,
    surface = ConsoleSurface,
    onSurface = IceWhite,
    surfaceVariant = ConsoleSurfaceElevated,
    onSurfaceVariant = CoolSlate,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ConsoleSurface,
    surfaceContainer = ConsoleSurfaceElevated,
    surfaceContainerHigh = ConsoleSurfaceHighest,
    outline = ConsoleOutline,
    outlineVariant = ConsoleOutlineSubtle,
    error = CrimsonBright,
    onError = IceWhite,
    errorContainer = CrimsonContainer,
    onErrorContainer = IceWhite
)

private val ControlRoomLightColorScheme = lightColorScheme(
    primary = CrimsonLightAccent,
    onPrimary = Color.White,
    primaryContainer = CrimsonLightContainer,
    onPrimaryContainer = Color(0xFF7F1D1D),
    secondary = AmberLightAccent,
    onSecondary = Color.White,
    secondaryContainer = AmberLightContainer,
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = EmeraldLightAccent,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldLightContainer,
    onTertiaryContainer = Color(0xFF064E3B),
    background = OfficeBg,
    onBackground = OfficeInkPrimary,
    surface = OfficeSurface,
    onSurface = OfficeInkPrimary,
    surfaceVariant = OfficeSurfaceElevated,
    onSurfaceVariant = OfficeInkSecondary,
    surfaceContainerLowest = OfficeSurface,
    surfaceContainerLow = OfficeBg,
    surfaceContainer = OfficeSurfaceElevated,
    surfaceContainerHigh = OfficeSurfaceHighest,
    outline = OfficeOutline,
    outlineVariant = OfficeOutlineSubtle,
    error = CrimsonLightAccent,
    onError = Color.White,
    errorContainer = CrimsonLightContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

@Composable
fun resolveIsDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun AlertaCierresTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = resolveIsDarkTheme(themeMode)
    val colorScheme = if (isDark) ControlRoomDarkColorScheme else ControlRoomLightColorScheme
    val semanticColors = if (isDark) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalAlertaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AlertaCierresTypography,
            content = content
        )
    }
}
