package org.compactpocketapps.tramwatcher

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Navy = Color(0xFF103348)
private val Teal = Color(0xFF006D66)
private val Mint = Color(0xFFD8EFEB)
private val PaleMint = Color(0xFFF1F7F6)
private val MutedTeal = Color(0xFF43616A)

private val TramwatcherColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Mint,
    onPrimaryContainer = Navy,
    secondary = Navy,
    onSecondary = Color.White,
    secondaryContainer = Mint,
    onSecondaryContainer = Navy,
    background = PaleMint,
    onBackground = Navy,
    surface = Color.White,
    surfaceContainerHighest = Color.White,
    onSurface = Navy,
    surfaceVariant = Mint,
    onSurfaceVariant = MutedTeal,
    outline = MutedTeal,
)

@Composable
internal fun TramwatcherTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TramwatcherColors, content = content)
}
