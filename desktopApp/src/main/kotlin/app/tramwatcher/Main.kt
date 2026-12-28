package app.tramwatcher

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.tramwatcher.desktop.resources.Res
import app.tramwatcher.desktop.resources.tramwatcher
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
