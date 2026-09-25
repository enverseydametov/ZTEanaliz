package com.zteanaliz.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

// Основные фоновые тона (AMOLED Dark / Cyberpunk)
val BgDark = Color(0xFF080B10)
val BgCard = Color(0xFF101520)
val BgCardElevated = Color(0xFF161E2C)
val BgCardHigher = Color(0xFF1D2738)
val BorderColor = Color(0xFF243044)
val BorderColorSubtle = Color(0xFF182230)

// Неоновые акценты RedMagic
val PrimaryNeon = Color(0xFF00E5FF)
val PrimaryNeonContainer = Color(0xFF00363F)
val OnPrimaryNeonContainer = Color(0xFF80F2FF)

val PrimaryRed = Color(0xFFFF2A55)
val PrimaryRedContainer = Color(0xFF450012)
val OnPrimaryRedContainer = Color(0xFFFFB2BF)

val AccentGreen = Color(0xFF00E676)
val AccentGreenContainer = Color(0xFF003918)
val OnAccentGreenContainer = Color(0xFF69F0AE)

val AccentOrange = Color(0xFFFF9100)
val AccentYellow = Color(0xFFFFD600)
val AccentPurple = Color(0xFFB388FF)

// Текстовая шкала
val TextPrimary = Color(0xFFF0F4F8)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF506075)

// Полная схема Material 3
val DarkColorScheme = darkColorScheme(
    primary = PrimaryNeon,
    onPrimary = Color.Black,
    primaryContainer = PrimaryNeonContainer,
    onPrimaryContainer = OnPrimaryNeonContainer,
    secondary = PrimaryRed,
    onSecondary = Color.White,
    secondaryContainer = PrimaryRedContainer,
    onSecondaryContainer = OnPrimaryRedContainer,
    tertiary = AccentGreen,
    onTertiary = Color.Black,
    tertiaryContainer = AccentGreenContainer,
    onTertiaryContainer = OnAccentGreenContainer,
    background = BgDark,
    onBackground = TextPrimary,
    surface = BgCard,
    onSurface = TextPrimary,
    surfaceVariant = BgCardElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = BgCard,
    surfaceContainerHigh = BgCardElevated,
    surfaceContainerHighest = BgCardHigher,
    outline = BorderColor,
    outlineVariant = BorderColorSubtle,
    error = PrimaryRed,
    onError = Color.White,
    errorContainer = PrimaryRedContainer,
    onErrorContainer = OnPrimaryRedContainer
)
