package org.compactpocketapps.tramwatcher

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LiveryRed = Color(0xFFAD302B)
private val BusGreen = Color(0xFF21663C)
private val LiveryCream = Color(0xFFFFF0CF)
private val Charcoal = Color(0xFF302725)
private val WarmSand = Color(0xFFF1E4D2)
private val MutedUmber = Color(0xFF63534A)

private val TramwatcherColors = lightColorScheme(
    primary = LiveryRed,
    onPrimary = LiveryCream,
    primaryContainer = Color(0xFFFBD9CD),
    onPrimaryContainer = Color(0xFF431210),
    secondary = Color(0xFF754638),
    onSecondary = Color(0xFFFFF8EE),
    secondaryContainer = WarmSand,
    onSecondaryContainer = Charcoal,
    background = Color(0xFFFAF1E2),
    onBackground = Charcoal,
    surface = Color(0xFFFFF8EE),
    onSurface = Charcoal,
    surfaceContainerLowest = Color(0xFFFFFBF5),
    surfaceContainerLow = Color(0xFFFAF1E2),
    surfaceContainer = Color(0xFFF7ECDD),
    surfaceContainerHigh = Color(0xFFF5E8D8),
    surfaceContainerHighest = WarmSand,
    surfaceVariant = WarmSand,
    onSurfaceVariant = MutedUmber,
    outline = Color(0xFF806A5C),
    outlineVariant = Color(0xFFCAB6A3),
)

@Composable
internal fun TramwatcherTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TramwatcherColors, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun tramwatcherTopAppBarColors(isTramStop: Boolean): TopAppBarColors {
    val background = if (isTramStop) LiveryRed else BusGreen
    return TopAppBarDefaults.topAppBarColors(
        containerColor = background,
        scrolledContainerColor = background,
        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
        titleContentColor = MaterialTheme.colorScheme.onPrimary,
        actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
    )
}
