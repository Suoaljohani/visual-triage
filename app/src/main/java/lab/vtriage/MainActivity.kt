package lab.vtriage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.graphics.Color

/**
 * Single activity. Orientation is declared sensorLandscape in the manifest; if the OS forces portrait
 * bounds (multi-window, some foldables), [lab.vtriage.ui.chrome.OrientationGuard] keeps state composed.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val container = (application as VTriageApp).container
        setContent { AppRoot(container) }
    }
}
