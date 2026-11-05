package com.example.musicplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = SpotifyGreen,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF14833B),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = SpotifyGreenPressed,
    onSecondary = Color.Black,
    secondaryContainer = SpotifyCard,
    onSecondaryContainer = Color.White,
    tertiary = Color.White,
    onTertiary = Color.Black,
    background = SpotifyBlack,
    onBackground = TextPrimary,
    surface = SpotifySurface,
    onSurface = TextPrimary,
    surfaceVariant = SpotifyCard,
    onSurfaceVariant = TextSecondary,
    outline = OutlineColor,
    outlineVariant = OutlineColor,
    surfaceContainer = SpotifySurface,
    surfaceContainerHigh = SpotifyCard,
)

private val LightColors = darkColorScheme(
    primary = SpotifyGreen,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF14833B),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = SpotifyGreenPressed,
    onSecondary = Color.Black,
    secondaryContainer = SpotifyCard,
    onSecondaryContainer = Color.White,
    tertiary = Color.White,
    onTertiary = Color.Black,
    background = SpotifyBlack,
    onBackground = TextPrimary,
    surface = SpotifySurface,
    onSurface = TextPrimary,
    surfaceVariant = SpotifyCard,
    onSurfaceVariant = TextSecondary,
    outline = OutlineColor,
    outlineVariant = OutlineColor,
    surfaceContainer = SpotifySurface,
    surfaceContainerHigh = SpotifyCard,
)

private fun accentColor(index: Int): Color = AccentOptions[index.coerceIn(0, AccentOptions.size - 1)]

private val AccentOptions = listOf(SpotifyGreen, SpotifyGreenPressed, Color.White, Color(0xFFB3B3B3), Color(0xFF727272))

@Composable
fun MusicPlayerTheme(
    darkTheme: Boolean,
    accentIndex: Int = 0,
    accentColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val primary = accentColor ?: accentColor(accentIndex)
    val scheme = if (darkTheme) {
        DarkColors.copy(primary = primary)
    } else {
        LightColors.copy(primary = primary)
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(),
        content = content,
    )
}