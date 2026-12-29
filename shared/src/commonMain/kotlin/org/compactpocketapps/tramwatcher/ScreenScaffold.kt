package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

val AppContentMaxWidth = 560.dp

@Composable
internal fun StationSubtitle(
    station: Station,
    routes: List<StationRoute> = emptyList(),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(station.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        station.direction?.let { degrees ->
            Icon(
                Icons.Filled.ArrowUpward,
                contentDescription = "$degrees°",
                modifier = Modifier.rotate(degrees.toFloat()),
            )
        }
        if (routes.isNotEmpty()) {
            Spacer(Modifier.width(4.dp))
            Text(
                routes.map { it.number }.distinct().joinToString(", "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SectionHeader(title: String, icon: ImageVector) {
    ListItem(
        modifier = Modifier.semantics { heading() },
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
    )
}

@Composable
internal fun ScreenScaffold(
    topBar: @Composable () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(topBar = topBar) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            content(Modifier.widthIn(max = AppContentMaxWidth).fillMaxSize())
        }
    }
}
