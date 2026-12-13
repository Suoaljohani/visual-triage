package lab.vtriage.legacy

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ScrollView

/** One scene = one screen. Scenes build plain framework Views. */
abstract class Scene(val m: MainActivity) {
    val ui get() = m.ui
    val app get() = m.app
    val pal get() = ui.pal
    abstract fun build(): View
    /** true = handled. */
    open fun back(): Boolean = false
    open fun stop() {}
}

class MainActivity : Activity() {
    val app get() = application as LegacyApp
    lateinit var ui: Ui
    private lateinit var root: FrameLayout
    var scene: Scene? = null; private set
    private var view: View? = null
    val handler = Handler(Looper.getMainLooper())
    private var pending: ((Uri) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ui = Ui(this, app)
        root = FrameLayout(this)
        setContentView(root)
        go(if (app.session != null) TriageScene(this) else HomeScene(this), 0)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    }

    private fun paintGround() {
        val p = ui.pal
        root.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(mix(p.ground, p.bgA, 0.7f), p.ground, mix(p.ground, p.bgB, 0.7f)))
        root.layoutDirection = if (ui.ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
    }

    /** Swap scenes. dir: +1 forward, -1 back, 0 fade. Content is usable at once; motion only decorates. */
    fun go(next: Scene, dir: Int = 1) {
        hideKeyboard()
        scene?.stop()
        paintGround()
        val old = view
        val v = next.build()
        scene = next; view = v
        root.addView(v, FrameLayout.LayoutParams(-1, -1))
        if (old != null) {
            if (ui.motion) {
                val dx = ui.dp(36) * dir * (if (ui.ar) -1 else 1)
                v.alpha = 0f; v.translationX = dx.toFloat()
                v.animate().alpha(1f).translationX(0f).setDuration(240).start()
                old.animate().alpha(0f).translationX(-dx / 2f).setDuration(180).withEndAction { root.removeView(old) }.start()
            } else root.removeView(old)
        }
    }

    fun home() = go(HomeScene(this), -1)
    fun refresh() { scene?.let { go(it.javaClass.getConstructor(MainActivity::class.java).newInstance(this), 0) } }

    @android.annotation.SuppressLint("GestureBackNavigation") // API 19 target device; onBackPressed is still delivered without the opt-in manifest flag
    override fun onBackPressed() {
        val s = scene
        if (s != null && s.back()) return
        if (s !is HomeScene) home() else super.onBackPressed()
    }

    override fun onDestroy() { scene?.stop(); handler.removeCallbacksAndMessages(null); super.onDestroy() }

    // ------------------------------------------------------------------ documents (Storage Access Framework, API 19)
    fun createDoc(name: String, mime: String, then: (Uri) -> Unit) {
        pending = then
        runCatching {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime).putExtra(Intent.EXTRA_TITLE, name), REQ)
        }.onFailure { toast(ui.t("لا يوجد تطبيق ملفات على الجهاز", "No file app on this device")) }
    }

    fun openDoc(then: (Uri) -> Unit) {
        pending = then
        runCatching {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ)
        }.onFailure { toast(ui.t("لا يوجد تطبيق ملفات على الجهاز", "No file app on this device")) }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val cb = pending; pending = null
        val uri = data?.data
        if (requestCode == REQ && resultCode == RESULT_OK && uri != null && cb != null) cb(uri)
    }

    fun toast(msg: String) = android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show()

    fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
    }

    /** Themed dialog with our own content view (keeps RTL and fonts). */
    fun dialog(title: String, body: View, ok: String?, cancel: String? = ui.t("إلغاء", "Cancel"), onOk: (() -> Boolean)? = null): AlertDialog {
        val dark = ui.pal.dark
        val wrap = ScrollView(this).apply {
            layoutDirection = if (ui.ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(8))
            addView(body)
        }
        val head = ui.text(title, 19f, if (dark) 0xFFFFFFFF.toInt() else 0xFF111111.toInt(), bold = true).apply {
            setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(4))
            layoutDirection = wrap.layoutDirection
        }
        val b = AlertDialog.Builder(this, if (dark) AlertDialog.THEME_HOLO_DARK else AlertDialog.THEME_HOLO_LIGHT).setCustomTitle(head).setView(wrap)
        if (ok != null) b.setPositiveButton(ok, null)
        if (cancel != null) b.setNegativeButton(cancel, null)
        val d = b.create()
        d.setOnShowListener {
            d.getButton(AlertDialog.BUTTON_POSITIVE)?.apply { typeface = ui.bold; setOnClickListener { if (onOk?.invoke() != false) d.dismiss() } }
            d.getButton(AlertDialog.BUTTON_NEGATIVE)?.typeface = ui.bold
        }
        d.show()
        return d
    }

    fun confirm(title: String, msg: String, ok: String, onOk: () -> Unit) {
        dialog(title, ui.text(msg, 16f, if (ui.pal.dark) 0xFFE0E0E0.toInt() else 0xFF222222.toInt()), ok) { onOk(); true }
    }

    companion object { const val REQ = 41 }
}
