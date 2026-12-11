package lab.vtriage.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import lab.vtriage.domain.policy.RouteId

/**
 * THRESHOLD glyph family — 24-unit grid, 1.5 stroke, round caps/joins, 2-unit optical margin.
 * Source: the project icon library in assets/ (SVG). Route glyphs are optically refined in
 * ASSET-REGISTER.md (lung lobes rebalanced, critical changed from a waveform — which read as a
 * simulated vital sign — to a hazard diamond). Medical/route glyphs never mirror in RTL;
 * only [Glyphs.back]/[Glyphs.forward] are direction-aware (autoMirror).
 */
object Glyphs {
    private fun g(name: String, vararg d: String, mirror: Boolean = false, rotate: Float = 0f) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).apply {
            if (rotate != 0f) addGroup(rotate = rotate, pivotX = 12f, pivotY = 12f)
            d.forEach {
                addPath(addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = 1.5f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            }
            if (rotate != 0f) clearGroup()
        }.build()

    // ---- six route glyphs ----
    val general = g("general", "M12 20.5V4", "M6.5 9.5 12 4l5.5 5.5", "M7.5 20.5h9")
    val respiratory = g("respiratory",
        "M12 3v8.2", "M12 8.4 9.2 11.2", "M12 8.4l2.8 2.8",
        "M9.3 6.1C6.4 4.3 3.5 8.5 3.2 14.9c-.2 4.3 2.8 5.9 5.2 4.7 1.2-.6 1.8-1.8 1.8-3.2V10",
        "M14.7 6.1c2.9-1.8 5.8 2.4 6.1 8.8.2 4.3-2.8 5.9-5.2 4.7-1.2-.6-1.8-1.8-1.8-3.2V10")
    val isolation = g("isolation", "M12 3l7.5 3v6c0 4.3-3.4 7.2-7.5 9-4.1-1.8-7.5-4.7-7.5-9V6Z", "M8.5 12h7")
    val fastTrack = g("fast_track", "M3 12h12", "m10.5 7 5 5-5 5", "m16.5 7 5 5-5 5")
    val critical = g("critical", "M12 2.6 21.4 12 12 21.4 2.6 12Z", "M12 7.6v5.6", "M12 16.3v.2")
    val minorTrauma = g("minor_trauma",
        "M5 8.5h14a3.5 3.5 0 0 1 0 7H5a3.5 3.5 0 0 1 0-7Z", "M9.5 8.5v7", "M14.5 8.5v7", "M11.6 11h.01", "M12.4 13h.01",
        rotate = -45f)

    fun route(r: RouteId) = when (r) {
        RouteId.GENERAL -> general; RouteId.RESPIRATORY -> respiratory; RouteId.ISOLATION -> isolation
        RouteId.FAST_TRACK -> fastTrack; RouteId.CRITICAL -> critical; RouteId.MINOR_TRAUMA -> minorTrauma
    }

    // ---- system glyphs ----
    val alert = g("alert", "M12 3 22 20H2L12 3z", "M12 9v5", "M12 17v.5")
    val analytics = g("analytics", "M4 20V4", "M4 20h16", "M8 16v-5", "M12 16V7", "M16 16V4")
    val check = g("check", "M5 12.5l4.5 4.5L19 7")
    val no = g("no", "M6.5 12h11")
    val unknown = g("unknown", "M9.2 9.2a2.9 2.9 0 1 1 4.3 2.5c-1 .6-1.5 1.2-1.5 2.4", "M12 17.6v.2")
    val close = g("close", "M6 6l12 12", "M18 6 6 18")
    val history = g("history", "M5 4v16", "M5 8h5", "M5 13h10", "M5 18h7", "M17 4v5", "M15 7h4")
    val lock = g("lock", "M6 10h12v11H6z", "M9 10V7a3 3 0 0 1 6 0v3")
    val node = g("node", "M12 3v7", "M12 10H5v7", "M12 10h7v7", "M3 17h4v4H3z", "M17 17h4v4h-4z", "M10 1h4v4h-4z")
    val person = g("person", "M12 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8z", "M4 21v-2c0-4 4-6 8-6s8 2 8 6v2")
    val reference = g("reference", "M12 6C9 3 5 4 3 5v14c4-2 7-1 9 1 2-2 5-3 9-1V5c-2-1-6-2-9 1v14")
    val rooms = g("rooms", "M4 4h16v16H4z", "M12 4v16", "M4 12h8", "M12 16h8")
    val route = g("route", "M12 3v7", "M12 10v11", "M12 10c0 4-7 2-7 7v4", "M12 10c0 4 7 2 7 7v4")
    val scan = g("scan", "M9 4H5a1 1 0 0 0-1 1v4", "M15 4h4a1 1 0 0 1 1 1v4", "M4 15v4a1 1 0 0 0 1 1h4", "M20 15v4a1 1 0 0 1-1 1h-4", "M12 8v8", "M8 12h8")
    val settings = g("settings", "M4 6h16", "M4 12h16", "M4 18h16", "M8 3v6", "M16 9v6", "M11 15v6")
    val shield = g("shield", "M12 3l8 3v6c0 4-4 7-8 9-4-2-8-5-8-9V6l8-3z", "M8 12l3 3 5-5")
    val training = g("training", "M3 8l9-5 9 5-9 5-9-5z", "M7 11v6l5 3 5-3v-6")
    val wind = g("wind", "M3 8h12q4 0 4-3", "M3 12h16q3 0 3 3", "M3 16h10q3 0 3 3")
    val age = g("age", "M7.5 6.5a2 2 0 1 0 0 4 2 2 0 0 0 0-4z", "M16 3.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z",
        "M4.5 20v-3c0-2 1.4-3.4 3-3.4s3 1.4 3 3.4v3", "M12 20v-4.4c0-2.8 1.8-4.3 4-4.3s4 1.5 4 4.3V20")
    val back = g("back", "M15 5l-7 7 7 7", mirror = true)
    val forward = g("forward", "M9 5l7 7-7 7", mirror = true)
    val plus = g("plus", "M12 5v14", "M5 12h14")
    val search = g("search", "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14z", "M16.2 16.2 20.5 20.5")
    val export = g("export", "M12 3v12", "M7.5 7.5 12 3l4.5 4.5", "M4 14v6h16v-6")
    val vault = g("vault", "M4 5h16v14H4z", "M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z", "M12 9v1", "M4 9h2", "M4 15h2")
    val edit = g("edit", "M4 20h4L19 9l-4-4L4 16z", "M13 7l4 4")
    val trash = g("trash", "M5 7h14", "M9 7V4h6v3", "M7 7l1 13h8l1-13")
    val undo = g("undo", "M9 14 4 9l5-5", "M4 9h10a6 6 0 0 1 0 12h-3", mirror = true)
    val language = g("language", "M3 5h10", "M8 3v2", "M5 5c1 5 4 8 7 9", "M11 5c-1 5-4 8-8 9", "M13 21l4-10 4 10", "M14.5 17h5")
    val theme = g("theme", "M12 3a9 9 0 1 0 9 9 7 7 0 0 1-9-9z")
    val motion = g("motion", "M3 12h3", "M9 12h12", "M17 8l4 4-4 4", "M3 8h1", "M3 16h1")
    val sound = g("sound", "M4 9v6h4l5 4V5L8 9z", "M16.5 9a4 4 0 0 1 0 6")
    val haptic = g("haptic", "M8 3h8v18H8z", "M4.5 8v8", "M19.5 8v8")
    val outbreak = g("outbreak", "M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z", "M12 3v3", "M12 18v3", "M3 12h3", "M18 12h3",
        "M5.6 5.6l2.1 2.1", "M16.3 16.3l2.1 2.1", "M5.6 18.4l2.1-2.1", "M16.3 7.7l2.1-2.1")
    val message = g("message", "M4 5h16v11H9l-5 4z", "M8 9h8", "M8 12h5")
    val info = g("info", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z", "M12 11v6", "M12 7.6v.2")
    val privacy = g("privacy", "M12 3l8 3v6c0 4-4 7-8 9-4-2-8-5-8-9V6l8-3z", "M10 11h4v4h-4z", "M10.8 11V9.6a1.2 1.2 0 0 1 2.4 0V11")
    val device = g("device", "M3 6h18v12H3z", "M9 21h6", "M12 18v3")
    val page = g("page", "M6 3h9l4 4v14H6z", "M15 3v4h4", "M9 12h7", "M9 16h7")
    val zoomIn = g("zoom_in", "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14z", "M16.2 16.2 20.5 20.5", "M11 8v6", "M8 11h6")
    val zoomOut = g("zoom_out", "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14z", "M16.2 16.2 20.5 20.5", "M8 11h6")
    val link = g("link", "M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1", "M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1")
    val replay = g("replay", "M4 12a8 8 0 1 0 2.3-5.7", "M4 4v4h4")
    val ppe = g("ppe", "M12 3a3 3 0 1 0 0 6 3 3 0 0 0 0-6z", "M6 21v-5c0-3 2.5-5 6-5s6 2 6 5v5", "M9 14h6v4H9z")
}
