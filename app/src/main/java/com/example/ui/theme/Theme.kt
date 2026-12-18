package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }

private val LightColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = Color.White,
    primaryContainer = SoftMintContainer,
    onPrimaryContainer = OnSoftMint,
    secondary = VibrantSage,
    onSecondary = Color.White,
    secondaryContainer = SoftGoldContainer,
    onSecondaryContainer = OnSoftGold,
    tertiary = ImpulseCoral,
    onTertiary = Color.White,
    tertiaryContainer = SoftCoralContainer,
    onTertiaryContainer = OnSoftCoral,
    background = AlabasterBg,
    onBackground = CharcoalInk,
    surface = WarmSurface,
    onSurface = CharcoalInk,
    surfaceVariant = SoftSageSurfaceVariant,
    onSurfaceVariant = MutedPineInk,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFCFA),
    surfaceContainer = Color(0xFFF2F5F2),
    surfaceContainerHigh = Color(0xFFE8EFEA),
    outline = SubtleBorderLight,
    outlineVariant = Color(0xFFE1E9E4),
    error = ImpulseCoral,
    onError = Color.White,
    errorContainer = SoftCoralContainer,
    onErrorContainer = OnSoftCoral,
)

private val DarkColorScheme = darkColorScheme(
    primary = LuminousMint,
    onPrimary = DeepPine,
    primaryContainer = Color(0xFF124231),
    onPrimaryContainer = SoftMintContainer,
    secondary = LuminousGold,
    onSecondary = Color(0xFF2B1C00),
    secondaryContainer = Color(0xFF3E2D08),
    onSecondaryContainer = SoftGoldContainer,
    tertiary = DarkCoral,
    onTertiary = Color(0xFF3C1003),
    tertiaryContainer = Color(0xFF4D2114),
    onTertiaryContainer = SoftCoralContainer,
    background = NightPineBg,
    onBackground = MistInk,
    surface = NightCardSurface,
    onSurface = MistInk,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = SoftSageInk,
    surfaceContainerLowest = NightPineBg,
    surfaceContainerLow = NightCardSurface,
    surfaceContainer = NightElevatedSurface,
    surfaceContainerHigh = NightSurfaceVariant,
    outline = SubtleBorderDark,
    outlineVariant = Color(0xFF20352C),
    error = DarkCoral,
    onError = Color(0xFF3C1003),
    errorContainer = Color(0xFF4D2114),
    onErrorContainer = SoftCoralContainer,
)

private val PoupaMaisShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun resolveDarkTheme(themeMode: AppThemeMode): Boolean = when (themeMode) {
    AppThemeMode.LIGHT -> false
    AppThemeMode.DARK -> true
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun PoupaMaisTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val financeColors = if (darkTheme) DarkFinanceColors else LightFinanceColors

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PoupaMaisTypography,
            shapes = PoupaMaisShapes,
            content = content,
        )
    }
}
