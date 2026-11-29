package com.studytimer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.sp
import com.studytimer.app.domain.model.AccentPalette
import com.studytimer.app.domain.model.ThemeMode

@Immutable
data class StudyPalette(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceMuted: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val focusAccent: Color,
    val onFocusAccent: Color,
    val focusAccentDim: Color,
    val breakAccent: Color,
    val onBreakAccent: Color,
    val breakAccentDim: Color,
    val warningAccent: Color,
    val onWarningAccent: Color,
    val warningAccentDim: Color,
    val dangerAccent: Color,
    val onDangerAccent: Color,
)

fun accentPreviewColor(palette: AccentPalette, isDark: Boolean): Color = when (palette) {
    AccentPalette.INDIGO -> if (isDark) Color(0xFF6C8CFF) else Color(0xFF3B5BDB)
    AccentPalette.EMERALD -> if (isDark) Color(0xFF34D399) else Color(0xFF0F766E)
    AccentPalette.AMBER -> if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    AccentPalette.ROSE -> if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C)
}

fun buildStudyPalette(
    isDark: Boolean,
    accent: AccentPalette,
): StudyPalette = if (isDark) {
    val (focus, onFocus, focusDim) = when (accent) {
        // Exact Slice 1 dark baseline for Indigo
        AccentPalette.INDIGO -> Triple(Color(0xFF6C8CFF), Color(0xFF0A1024), Color(0xFF222C4D))
        AccentPalette.EMERALD -> Triple(Color(0xFF34D399), Color(0xFF062319), Color(0xFF15382C))
        AccentPalette.AMBER -> Triple(Color(0xFFFBBF24), Color(0xFF231802), Color(0xFF3B2D12))
        AccentPalette.ROSE -> Triple(Color(0xFFFB7185), Color(0xFF2B0A12), Color(0xFF3D1C26))
    }
    // Keep Break visually distinct from Focus even when Emerald is selected as the Focus accent.
    val (brk, onBrk, brkDim) = if (accent == AccentPalette.EMERALD) {
        Triple(Color(0xFF38BDF8), Color(0xFF062030), Color(0xFF143144))
    } else {
        Triple(Color(0xFF4ADE80), Color(0xFF082213), Color(0xFF1A3427))
    }
    val (warn, onWarn, warnDim) = if (accent == AccentPalette.AMBER) {
        Triple(Color(0xFF60A5FA), Color(0xFF081B33), Color(0xFF1A2C47))
    } else {
        Triple(Color(0xFFF59E0B), Color(0xFF241602), Color(0xFF3A2C14))
    }
    StudyPalette(
        isDark = true,
        canvas = Color(0xFF0E1015),
        surface = Color(0xFF151922),
        surfaceElevated = Color(0xFF1D2330),
        surfaceMuted = Color(0xFF252C3B),
        borderSubtle = Color(0xFF2B3345),
        textPrimary = Color(0xFFF4F6FA),
        textSecondary = Color(0xFF9BA5B8),
        textMuted = Color(0xFF8993A7),
        focusAccent = focus,
        onFocusAccent = onFocus,
        focusAccentDim = focusDim,
        breakAccent = brk,
        onBreakAccent = onBrk,
        breakAccentDim = brkDim,
        warningAccent = warn,
        onWarningAccent = onWarn,
        warningAccentDim = warnDim,
        dangerAccent = Color(0xFFF87171),
        onDangerAccent = Color(0xFF2B0B0B),
    )
} else {
    val (focus, onFocus, focusDim) = when (accent) {
        AccentPalette.INDIGO -> Triple(Color(0xFF3B5BDB), Color(0xFFFFFFFF), Color(0xFFE3E9FF))
        AccentPalette.EMERALD -> Triple(Color(0xFF0F766E), Color(0xFFFFFFFF), Color(0xFFD8F3EF))
        AccentPalette.AMBER -> Triple(Color(0xFFB45309), Color(0xFFFFFFFF), Color(0xFFFEECC8))
        AccentPalette.ROSE -> Triple(Color(0xFFBE123C), Color(0xFFFFFFFF), Color(0xFFFDE2E8))
    }
    val (brk, onBrk, brkDim) = if (accent == AccentPalette.EMERALD) {
        Triple(Color(0xFF0369A1), Color(0xFFFFFFFF), Color(0xFFDCF2FE))
    } else {
        Triple(Color(0xFF15803D), Color(0xFFFFFFFF), Color(0xFFDCFCE7))
    }
    val (warn, onWarn, warnDim) = if (accent == AccentPalette.AMBER) {
        Triple(Color(0xFF1D4ED8), Color(0xFFFFFFFF), Color(0xFFDBEAFE))
    } else {
        Triple(Color(0xFFB45309), Color(0xFFFFFFFF), Color(0xFFFEF3C7))
    }
    StudyPalette(
        isDark = false,
        canvas = Color(0xFFF5F7FB),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFEDF1F8),
        surfaceMuted = Color(0xFFE1E7F2),
        borderSubtle = Color(0xFFD2DAE8),
        textPrimary = Color(0xFF111827),
        textSecondary = Color(0xFF475569),
        textMuted = Color(0xFF56657B),
        focusAccent = focus,
        onFocusAccent = onFocus,
        focusAccentDim = focusDim,
        breakAccent = brk,
        onBreakAccent = onBrk,
        breakAccentDim = brkDim,
        warningAccent = warn,
        onWarningAccent = onWarn,
        warningAccentDim = warnDim,
        dangerAccent = Color(0xFFDC2626),
        onDangerAccent = Color(0xFFFFFFFF),
    )
}

private val LocalStudyPalette = staticCompositionLocalOf {
    buildStudyPalette(isDark = true, accent = AccentPalette.INDIGO)
}

object StudyColors {
    val Canvas: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.canvas
    val Surface: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.surface
    val SurfaceElevated: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.surfaceElevated
    val SurfaceMuted: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.surfaceMuted
    val BorderSubtle: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.borderSubtle

    val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.textPrimary
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.textSecondary
    val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.textMuted

    val FocusAccent: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.focusAccent
    val OnFocusAccent: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.onFocusAccent
    val FocusAccentDim: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.focusAccentDim

    val BreakAccent: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.breakAccent
    val OnBreakAccent: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.onBreakAccent
    val BreakAccentDim: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.breakAccentDim

    val WarningAccent: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.warningAccent
    val OnWarningAccent: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.onWarningAccent
    val WarningAccentDim: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.warningAccentDim

    val DangerAccent: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.dangerAccent
    val OnDangerAccent: Color @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.onDangerAccent

    val IsDark: Boolean @Composable @ReadOnlyComposable get() = LocalStudyPalette.current.isDark
}

private val StudyTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 56.sp,
        lineHeight = 62.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-1.5).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun StudyTimerTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPalette: AccentPalette = AccentPalette.INDIGO,
    content: @Composable () -> Unit,
) {
    val isDark = themeMode.resolvesToDark(isSystemInDarkTheme())
    val palette = buildStudyPalette(isDark = isDark, accent = accentPalette)
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.focusAccent,
            onPrimary = palette.onFocusAccent,
            primaryContainer = palette.focusAccentDim,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.breakAccent,
            onSecondary = palette.onBreakAccent,
            secondaryContainer = palette.breakAccentDim,
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.warningAccent,
            onTertiary = palette.onWarningAccent,
            background = palette.canvas,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.borderSubtle,
            error = palette.dangerAccent,
            onError = palette.onDangerAccent,
        )
    } else {
        lightColorScheme(
            primary = palette.focusAccent,
            onPrimary = palette.onFocusAccent,
            primaryContainer = palette.focusAccentDim,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.breakAccent,
            onSecondary = palette.onBreakAccent,
            secondaryContainer = palette.breakAccentDim,
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.warningAccent,
            onTertiary = palette.onWarningAccent,
            background = palette.canvas,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.borderSubtle,
            error = palette.dangerAccent,
            onError = palette.onDangerAccent,
        )
    }

    CompositionLocalProvider(LocalStudyPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StudyTypography,
            content = content,
        )
    }
}
