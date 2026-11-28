package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.ThemePreference

private val LightVaultColorScheme = lightColorScheme(
    primary = BurgundyPrimary,
    onPrimary = PureIvory,
    primaryContainer = BlushContainer,
    onPrimaryContainer = OnBlush,
    secondary = WarmCharcoal,
    onSecondary = PureIvory,
    secondaryContainer = ChampagneContainer,
    onSecondaryContainer = OnChampagne,
    tertiary = BurgundyDeep,
    onTertiary = PureIvory,
    tertiaryContainer = WarmLinen,
    onTertiaryContainer = DeepEspresso,
    background = WarmCream,
    onBackground = DeepEspresso,
    surface = PureIvory,
    onSurface = DeepEspresso,
    surfaceVariant = WarmLinen,
    onSurfaceVariant = MutedTaupe,
    surfaceContainerLowest = PureIvory,
    surfaceContainerLow = WarmCream,
    surfaceContainer = WarmLinen,
    surfaceContainerHigh = ChampagneContainer,
    outline = SoftStone,
    outlineVariant = WarmBeige,
    error = ErrorCrimson,
    onError = PureIvory,
    errorContainer = ErrorContainerLight
)

private val DarkVaultColorScheme = darkColorScheme(
    primary = RoseGoldPrimary,
    onPrimary = OnRoseGold,
    primaryContainer = DarkBurgundyContainer,
    onPrimaryContainer = OnDarkBurgundyContainer,
    secondary = DarkChampagne,
    onSecondary = DarkVaultBg,
    secondaryContainer = DarkBeigeContainer,
    onSecondaryContainer = OnDarkBeigeContainer,
    tertiary = RoseGoldPrimary,
    onTertiary = OnRoseGold,
    tertiaryContainer = DarkVaultElevated,
    onTertiaryContainer = DarkCreamInk,
    background = DarkVaultBg,
    onBackground = DarkCreamInk,
    surface = DarkVaultSurface,
    onSurface = DarkCreamInk,
    surfaceVariant = DarkVaultElevated,
    onSurfaceVariant = DarkMutedInk,
    surfaceContainerLowest = DarkVaultBg,
    surfaceContainerLow = DarkVaultSurface,
    surfaceContainer = DarkVaultElevated,
    surfaceContainerHigh = Color(0xFF352B2D),
    outline = DarkVaultOutline,
    outlineVariant = Color(0xFF524446),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18)
)

val VaultShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun RelationshipVaultTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkVaultColorScheme else LightVaultColorScheme,
        typography = VaultTypography,
        shapes = VaultShapes,
        content = content
    )
}
