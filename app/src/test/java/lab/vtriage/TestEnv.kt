package lab.vtriage

import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.github.takahirom.roborazzi.captureRoboImage
import lab.vtriage.ui.theme.Fonts
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.VTheme

object Shots {
    const val PHONE = "w844dp-h390dp-land-xhdpi"
    const val COMPACT = "w640dp-h360dp-land-xhdpi"
    const val TABLET = "w1280dp-h800dp-land-mdpi"
    val dir = System.getProperty("vtriage.shots") ?: "build/shots"
}

fun shot(name: String, dark: Boolean = true, lang: Lang = Lang.AR, reduced: Boolean = true, content: @Composable () -> Unit) {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val family = Fonts.load(ctx).first
    captureRoboImage("${Shots.dir}/$name.png") {
        VTheme(dark = dark, lang = lang, reducedMotion = reduced, family = family) {
            Box(Modifier.fillMaxSize().background(VT.p.ground)) { content() }
        }
    }
}
