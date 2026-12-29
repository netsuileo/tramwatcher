package org.compactpocketapps.tramwatcher

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.compactpocketapps.tramwatcher.desktop.resources.Res
import org.compactpocketapps.tramwatcher.desktop.resources.tramwatcher
import org.jetbrains.compose.resources.painterResource
import java.io.File

private fun appDirectory(variable: String, fallback: String): String {
    val base = System.getenv(variable)?.let { File(it) }?.takeIf { it.isAbsolute }
        ?: File(System.getProperty("user.home"), fallback)
    return File(base, "tramwatcher").absolutePath
}

fun main() = application {
    Window(
        state = rememberWindowState(width = AppContentMaxWidth),
        onCloseRequest = ::exitApplication,
        title = "Tramwatcher",
        icon = painterResource(Res.drawable.tramwatcher),
    ) {
        App(
            dataDirectory = appDirectory("XDG_DATA_HOME", ".local/share"),
            cacheDirectory = appDirectory("XDG_CACHE_HOME", ".cache"),
        )
    }
}
