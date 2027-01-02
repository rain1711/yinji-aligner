package org.alignertracker.app

import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.alignertracker.app.ui.AlignerTheme
import org.alignertracker.app.ui.AppThemeMode
import org.alignertracker.app.ui.DisplaySettings
import org.alignertracker.app.ui.TrackerApp
import org.alignertracker.app.ui.TrackerViewModel

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(DisplaySettings.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TrackerApplication).container
        val localizedAppContext = DisplaySettings.wrapContext(applicationContext)
        val model =
            ViewModelProvider(
                this,
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        TrackerViewModel(
                            container.repository,
                            container.reminderSettings,
                            container.reminderScheduler,
                            container.photoStore,
                            container.clockGuard,
                            org.alignertracker.app.ui.ResourceUserErrorText(localizedAppContext),
                            container.extrasStore,
                        )
                            as T
                },
            )[TrackerViewModel::class.java]
        setContent {
            val themeMode by DisplaySettings.themeModeFlow(this).collectAsStateWithLifecycle()
            val darkTheme =
                when (themeMode) {
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.DARK -> true
                }
            LaunchedEffect(darkTheme) {
                val style =
                    if (darkTheme) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            AlignerTheme(darkTheme = darkTheme) {
                TrackerApp(model = model, onLanguageApplied = { recreate() })
            }
        }
    }
}
