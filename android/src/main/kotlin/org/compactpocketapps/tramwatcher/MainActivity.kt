package org.compactpocketapps.tramwatcher

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import org.compactpocketapps.tramwatcher.ui.App

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lightBars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = lightBars, navigationBarStyle = lightBars)
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        setContent {
            App(filesDir.absolutePath, cacheDir.absolutePath) { isThemeLight ->
                insetsController.isAppearanceLightStatusBars = isThemeLight
                insetsController.isAppearanceLightNavigationBars = isThemeLight
            }
        }
    }
}
