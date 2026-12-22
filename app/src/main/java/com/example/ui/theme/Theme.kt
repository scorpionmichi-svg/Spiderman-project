package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SpiderColorScheme = darkColorScheme(
    primary = SpiderRed,
    onPrimary = Color.White,
    primaryContainer = SpiderRedDark,
    onPrimaryContainer = Color.White,
    secondary = HeroBlue,
    onSecondary = Color.White,
    secondaryContainer = HeroBlueDark,
    onSecondaryContainer = WebWhite,
    tertiary = GoldenAmber,
    onTertiary = MidnightNavy,
    background = MidnightNavy,
    onBackground = WebWhite,
    surface = DeepSlate,
    onSurface = WebWhite,
    surfaceVariant = Color(0xFF1F2B4D),
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SpiderColorScheme,
        typography = Typography,
        content = content,
    )
}
