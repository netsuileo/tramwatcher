package org.compactpocketapps.tramwatcher

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.compactpocketapps.tramwatcher.desktop.resources.Res
import org.compactpocketapps.tramwatcher.desktop.resources.tramwatcher
import org.jetbrains.compose.resources.painterResource

fun main() = application {
    Window(
        state = rememberWindowState(width = AppContentMaxWidth),
        onCloseRequest = ::exitApplication,
        title = "Tramwatcher",
        icon = painterResource(Res.drawable.tramwatcher),
    ) {
        App()
    }
}
