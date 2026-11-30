package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class AetherAccentPalette(
    val primaryAccent: Color = ElectricCyan,
    val secondaryAccent: Color = GlacierBlue,
    val tertiaryAccent: Color = SubtleViolet,
    val ambientGlow: Color = ElectricCyan.copy(alpha = 0.22f)
)

val LocalAetherPalette = staticCompositionLocalOf { AetherAccentPalette() }

val AetherShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AetherTheme(
    primaryAccent: Color = ElectricCyan,
    secondaryAccent: Color = GlacierBlue,
    tertiaryAccent: Color = SubtleViolet,
    content: @Composable () -> Unit
) {
    val animatedPrimary by animateColorAsState(
        targetValue = primaryAccent,
        animationSpec = tween(durationMillis = 450),
        label = "primary_accent"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = secondaryAccent,
        animationSpec = tween(durationMillis = 450),
        label = "secondary_accent"
    )
    val animatedTertiary by animateColorAsState(
        targetValue = tertiaryAccent,
        animationSpec = tween(durationMillis = 450),
        label = "tertiary_accent"
    )

    val colorScheme = darkColorScheme(
        primary = animatedPrimary,
        onPrimary = ObsidianBlack,
        primaryContainer = animatedPrimary.copy(alpha = 0.18f),
        onPrimaryContainer = OffWhiteText,
        secondary = animatedSecondary,
        onSecondary = ObsidianBlack,
        secondaryContainer = AnthraciteElevated,
        onSecondaryContainer = OffWhiteText,
        tertiary = animatedTertiary,
        onTertiary = ObsidianBlack,
        tertiaryContainer = animatedTertiary.copy(alpha = 0.18f),
        onTertiaryContainer = OffWhiteText,
        background = ObsidianBlack,
        onBackground = OffWhiteText,
        surface = AnthraciteSurface,
        onSurface = OffWhiteText,
        surfaceVariant = AnthraciteElevated,
        onSurfaceVariant = SoftGrayText,
        outline = GlassBorderSubtle,
        outlineVariant = MutedSlateText.copy(alpha = 0.35f),
        error = CoralAlert,
        onError = ObsidianBlack
    )

    val accentPalette = AetherAccentPalette(
        primaryAccent = animatedPrimary,
        secondaryAccent = animatedSecondary,
        tertiaryAccent = animatedTertiary,
        ambientGlow = animatedPrimary.copy(alpha = 0.24f)
    )

    CompositionLocalProvider(LocalAetherPalette provides accentPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AetherTypography,
            shapes = AetherShapes,
            content = content
        )
    }
}
