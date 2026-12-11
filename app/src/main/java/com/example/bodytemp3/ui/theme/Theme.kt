package com.example.bodytemp3.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val BioTempColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = PureWhite,
    primaryContainer = DeepRoyalBlue,
    onPrimaryContainer = IceBlue,
    secondary = CyanGlow,
    onSecondary = PureBlack,
    secondaryContainer = MidnightCardElevated,
    onSecondaryContainer = IceBlue,
    tertiary = IceBlue,
    onTertiary = PureBlack,
    background = PureBlack,
    onBackground = PureWhite,
    surface = ObsidianSurface,
    onSurface = PureWhite,
    surfaceVariant = MidnightCard,
    onSurfaceVariant = SlateLight,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = MidnightCard,
    surfaceContainerHigh = MidnightCardElevated,
    outline = BlueBorder,
    outlineVariant = BlueBorderSubtle,
    error = StatusErrorRed,
    onError = PureWhite
)

@Composable
fun BioTempTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BioTempColorScheme,
        typography = BioTempTypography,
        content = content
    )
}
