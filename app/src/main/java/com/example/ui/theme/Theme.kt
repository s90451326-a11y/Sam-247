package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = PremiumGold,
    secondary = LightGold,
    tertiary = PlatinumGray,
    background = CharcoalDark,
    surface = SlateSurface,
    onPrimary = CharcoalDark,
    onSecondary = CharcoalDark,
    onBackground = CreamWhite,
    onSurface = CreamWhite,
    outline = SlateBorder
)

private val LightColorScheme = lightColorScheme(
    primary = PremiumGold,
    secondary = LightGold,
    tertiary = PlatinumGray,
    background = CreamWhite,
    surface = CreamWhite,
    onPrimary = CharcoalDark,
    onSecondary = CharcoalDark,
    onBackground = CharcoalDark,
    onSurface = CharcoalDark,
    outline = SlateBorder
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Default to gorgeous dark mode for high-end barbershop vibe
    dynamicColor: Boolean = false, // Disable dynamic colors to preserve our intentional gold/charcoal branding
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
