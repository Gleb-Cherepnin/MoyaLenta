package app.moyalenta

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moyalenta.core.designsystem.MoyaLentaTheme
import app.moyalenta.core.designsystem.isDark
import app.moyalenta.core.navigation.AppNavigation
import app.moyalenta.core.ui.withAppLocale
import app.moyalenta.onboarding.ui.ConnectRoute
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.withAppLocale())

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { viewModel.state.value == null }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val current by viewModel.state.collectAsStateWithLifecycle()
            current?.let { state ->
                val dark = state.theme.isDark()
                LaunchedEffect(dark) { applyBars(dark) }
                MoyaLentaTheme(dark) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Crossfade(state.connected, label = "root") { connected ->
                            if (connected) {
                                AppNavigation()
                            } else {
                                Surface(Modifier.fillMaxSize().safeDrawingPadding()) { ConnectRoute() }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Значки системных панелей следуют теме приложения, а не системы. */
    private fun applyBars(dark: Boolean) {
        val style = if (dark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
