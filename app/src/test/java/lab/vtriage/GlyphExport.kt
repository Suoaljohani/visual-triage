package lab.vtriage

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import lab.vtriage.ui.icons.Glyphs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * Rasterises the app's icon vocabulary to white 96 px PNGs for the Android 4.4 build (which has no Compose).
 * Run only when the icon set changes: ./gradlew :app:testDebugUnitTest --tests lab.vtriage.GlyphExport -Pglyphs
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlyphExport {
    @get:Rule val rule = createComposeRule()

    private val system: List<Pair<String, ImageVector>> = listOf(
        "sys_back" to Glyphs.back, "sys_forward" to Glyphs.forward, "sys_undo" to Glyphs.undo, "sys_list" to Glyphs.list,
        "sys_settings" to Glyphs.settings, "sys_history" to Glyphs.history, "sys_reports" to Glyphs.reports, "sys_admin" to Glyphs.admin,
        "sys_lock" to Glyphs.lock, "sys_add" to Glyphs.add, "sys_delete" to Glyphs.delete, "sys_edit" to Glyphs.edit,
        "sys_download" to Glyphs.download, "sys_upload" to Glyphs.upload, "sys_palette" to Glyphs.palette, "sys_text" to Glyphs.text,
        "sys_shield" to Glyphs.shield, "sys_language" to Glyphs.language, "sys_light" to Glyphs.light, "sys_dark" to Glyphs.dark,
        "sys_play" to Glyphs.play, "sys_close" to Glyphs.close, "sys_done" to Glyphs.done, "sys_restore" to Glyphs.restore,
        "sys_verified" to Glyphs.verified, "sys_timer" to Glyphs.timer, "sys_tree" to Glyphs.tree, "sys_route" to Glyphs.route,
        "sys_tune" to Glyphs.tune, "sys_today" to Glyphs.today, "sys_save" to Glyphs.save, "sys_speed" to Glyphs.speed,
        "sys_vibration" to Glyphs.vibration, "sys_policy" to Glyphs.policy, "sys_dashboard" to Glyphs.dashboard,
    )

    @Test fun export() {
        val out = File(System.getProperty("vt.glyphs") ?: return)
        out.mkdirs()
        val all = Glyphs.catalog + system
        val painters = HashMap<String, androidx.compose.ui.graphics.painter.Painter>()
        rule.setContent { Collect(all, painters) }
        rule.waitForIdle()
        all.forEach { (key, _) ->
            val bmp = ImageBitmap(96, 96)
            val p = painters.getValue(key)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bmp), Size(96f, 96f)) {
                with(p) { draw(Size(96f, 96f), colorFilter = ColorFilter.tint(Color.White)) }
            }
            File(out, "g_$key.png").outputStream().use { bmp.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Composable private fun Collect(all: List<Pair<String, ImageVector>>, into: HashMap<String, androidx.compose.ui.graphics.painter.Painter>) {
        all.forEach { (k, v) -> into[k] = rememberVectorPainter(v) }
    }
}
