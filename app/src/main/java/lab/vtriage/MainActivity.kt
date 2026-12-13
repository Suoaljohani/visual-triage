package lab.vtriage

import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.compositionContext
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer

/**
 * Motion scale used by every Compose animation in the app. When the administrator chooses "always animate",
 * it stays at 1× even if the phone's animator scale is 0 (common with battery saver); "follow system" and
 * "reduced" defer to the system / switch motion off. Clinical content never waits for motion either way.
 */
object AppMotionScale : MotionDurationScale {
    @Volatile var forceFull: Boolean = true
    @Volatile var systemScale: Float = 1f
    override val scaleFactor: Float get() = if (forceFull) 1f else systemScale
}

/**
 * Single activity, landscape (sensorLandscape in the manifest). If the OS forces portrait bounds (split screen),
 * the UI shows a rotate prompt while keeping all state composed.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        readSystemScale()
        val container = (application as VTriageApp).container
        val view = ComposeView(this)
        setContentView(view)
        view.compositionContext = view.createLifecycleAwareWindowRecomposer(AndroidUiDispatcher.CurrentThread + AppMotionScale, lifecycle)
        view.setContent { AppRoot(container) }
    }

    override fun onResume() { super.onResume(); readSystemScale() }

    private fun readSystemScale() {
        AppMotionScale.systemScale = runCatching { Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f)
    }
}
