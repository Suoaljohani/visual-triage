package lab.vtriage.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * One icon vocabulary for the whole app, addressed by short keys so the protocol (JSON) and the admin
 * icon picker can name icons. Six route marks are custom (lung for respiratory, as required); the rest are
 * Material Symbols Rounded (Apache-2.0, see ASSET-REGISTER.md). Medical marks never mirror in RTL.
 */
object Glyphs {
    private fun g(name: String, vararg d: String, rotate: Float = 0f) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            if (rotate != 0f) addGroup(rotate = rotate, pivotX = 12f, pivotY = 12f)
            d.forEach {
                addPath(addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            }
            if (rotate != 0f) clearGroup()
        }.build()

    val general = g("general", "M12 20.5V4", "M6.5 9.5 12 4l5.5 5.5", "M7.5 20.5h9")
    val lungs = g("lungs",
        "M12 3v8.2", "M12 8.4 9.2 11.2", "M12 8.4l2.8 2.8",
        "M9.3 6.1C6.4 4.3 3.5 8.5 3.2 14.9c-.2 4.3 2.8 5.9 5.2 4.7 1.2-.6 1.8-1.8 1.8-3.2V10",
        "M14.7 6.1c2.9-1.8 5.8 2.4 6.1 8.8.2 4.3-2.8 5.9-5.2 4.7-1.2-.6-1.8-1.8-1.8-3.2V10")
    val isolation = g("isolation", "M12 3l7.5 3v6c0 4.3-3.4 7.2-7.5 9-4.1-1.8-7.5-4.7-7.5-9V6Z", "M8.5 12h7")
    val fastTrack = g("fast_track", "M3 12h12", "m10.5 7 5 5-5 5", "m16.5 7 5 5-5 5")
    val critical = g("critical", "M12 2.6 21.4 12 12 21.4 2.6 12Z", "M12 7.6v5.6", "M12 16.3v.2")
    val minorTrauma = g("minor_trauma",
        "M5 8.5h14a3.5 3.5 0 0 1 0 7H5a3.5 3.5 0 0 1 0-7Z", "M9.5 8.5v7", "M14.5 8.5v7", "M11.6 11h.01", "M12.4 13h.01", rotate = -45f)
    val bone = g("bone",
        "M8 8.5 15.5 16", "M8 8.5a2.3 2.3 0 1 0-3.3-.8 2.3 2.3 0 1 0 .8 3.3", "M15.5 16a2.3 2.3 0 1 0 3.3.8 2.3 2.3 0 1 0-.8-3.3")

    /** Every key an admin can pick. Order = picker order (medical first). */
    val catalog: List<Pair<String, ImageVector>> = listOf(
        "critical" to critical, "isolation" to isolation, "respiratory" to lungs, "lungs" to lungs,
        "minor_trauma" to minorTrauma, "fast_track" to fastTrack, "general" to general,
        "unconscious" to Icons.Rounded.AirlineSeatFlat, "breath" to Icons.Rounded.Air, "air" to Icons.Rounded.Air,
        "blood" to Icons.Rounded.Bloodtype, "heart" to Icons.Rounded.MonitorHeart, "brain" to Icons.Rounded.Psychology,
        "bolt" to Icons.Rounded.Bolt, "crash" to Icons.Rounded.CarCrash, "injury" to Icons.Rounded.PersonalInjury,
        "head" to Icons.Rounded.Face, "bone" to bone, "burn" to Icons.Rounded.LocalFireDepartment, "rash" to Icons.Rounded.Grain,
        "stomach" to Icons.Rounded.Sick, "pain" to Icons.Rounded.MoodBad, "cough" to Icons.Rounded.RecordVoiceOver,
        "fever" to Icons.Rounded.DeviceThermostat, "pill" to Icons.Rounded.Medication, "vaccine" to Icons.Rounded.Vaccines,
        "mask" to Icons.Rounded.Masks, "droplet" to Icons.Rounded.WaterDrop, "hand" to Icons.Rounded.CleanHands,
        "team" to Icons.Rounded.MedicalServices, "hospital" to Icons.Rounded.LocalHospital, "emergency" to Icons.Rounded.Emergency,
        "bed" to Icons.Rounded.Hotel, "walk" to Icons.AutoMirrored.Rounded.DirectionsWalk, "wheelchair" to Icons.Rounded.Accessible,
        "child" to Icons.Rounded.ChildCare, "pregnant" to Icons.Rounded.PregnantWoman, "elderly" to Icons.Rounded.Elderly,
        "eye" to Icons.Rounded.Visibility, "ear" to Icons.Rounded.Hearing, "lab" to Icons.Rounded.Science, "healing" to Icons.Rounded.Healing,
        "person" to Icons.Rounded.Person, "people" to Icons.Rounded.Groups, "family" to Icons.Rounded.FamilyRestroom,
        "check" to Icons.Rounded.CheckCircle, "close" to Icons.Rounded.Cancel, "unknown" to Icons.Rounded.QuestionMark,
        "warning" to Icons.Rounded.Warning, "info" to Icons.Rounded.Info, "clock" to Icons.Rounded.Schedule, "more" to Icons.Rounded.MoreHoriz,
        "place" to Icons.Rounded.Place,
    )
    private val byKey = catalog.toMap()

    fun of(key: String?): ImageVector = byKey[key] ?: Icons.Rounded.Circle

    // ---- system ----
    val back = Icons.AutoMirrored.Rounded.ArrowBack
    val forward = Icons.AutoMirrored.Rounded.ArrowForward
    val undo = Icons.AutoMirrored.Rounded.Undo
    val logout = Icons.AutoMirrored.Rounded.Logout
    val list = Icons.AutoMirrored.Rounded.ListAlt
    val settings = Icons.Rounded.Settings
    val history = Icons.Rounded.History
    val reports = Icons.Rounded.Insights
    val admin = Icons.Rounded.AdminPanelSettings
    val lock = Icons.Rounded.Lock
    val add = Icons.Rounded.Add
    val delete = Icons.Rounded.Delete
    val edit = Icons.Rounded.Edit
    val copy = Icons.Rounded.ContentCopy
    val download = Icons.Rounded.FileDownload
    val upload = Icons.Rounded.FileUpload
    val palette = Icons.Rounded.Palette
    val image = Icons.Rounded.Image
    val text = Icons.Rounded.TextFields
    val shield = Icons.Rounded.Shield
    val language = Icons.Rounded.Translate
    val light = Icons.Rounded.LightMode
    val dark = Icons.Rounded.DarkMode
    val play = Icons.Rounded.PlayArrow
    val close = Icons.Rounded.Close
    val done = Icons.Rounded.Done
    val search = Icons.Rounded.Search
    val backup = Icons.Rounded.Backup
    val restore = Icons.Rounded.Restore
    val verified = Icons.Rounded.Verified
    val timer = Icons.Rounded.Timer
    val tree = Icons.Rounded.AccountTree
    val route = Icons.Rounded.Route
    val tune = Icons.Rounded.Tune
    val up = Icons.Rounded.ArrowUpward
    val down = Icons.Rounded.ArrowDownward
    val wallpaper = Icons.Rounded.Wallpaper
    val dashboard = Icons.Rounded.Dashboard
    val today = Icons.Rounded.Today
    val save = Icons.Rounded.Save
    val expand = Icons.Rounded.ExpandMore
    val warning = Icons.Rounded.Warning
    val info = Icons.Rounded.Info
    val check = Icons.Rounded.CheckCircle
    val speed = Icons.Rounded.Speed
    val vibration = Icons.Rounded.Vibration
    val policy = Icons.Rounded.Policy
    val emergency = Icons.Rounded.Emergency
    
}
