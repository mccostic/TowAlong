package com.towalong.app.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.vectorResource
import towalong.core.designsystem.generated.resources.Res
import towalong.core.designsystem.generated.resources.tow_truck

/** A small line-icon set drawn for this app, so no icon library is needed. */
object TowAlongIcons {
    val Back = icon("Back", "M19 12H5 M11 6l-6 6 6 6")
    val ChevronDown = icon("ChevronDown", "M6 9l6 6 6-6")
    val ChevronLeft = icon("ChevronLeft", "M15 6l-6 6 6 6")
    val ChevronRight = icon("ChevronRight", "M9 6l6 6-6 6")
    val Add = icon("Add", "M12 5v14 M5 12h14")
    val Remove = icon("Remove", "M5 12h14")
    val FullScreen = icon("FullScreen", "M4 9V4h5 M15 4h5v5 M20 15v5h-5 M9 20H4v-5")
    val FitAll = icon("FitAll", "M4 4l5 5 M9 5v4H5 M20 4l-5 5 M15 5v4h4 M4 20l5-5 M5 15h4v4 M20 20l-5-5 M19 15h-4v4")
    val Check = icon("Check", "M5 13l4 4L19 7")
    val Edit = icon("Edit", "M4 20h4L19 9l-4-4L4 16z M13.5 6.5l4 4")
    val Search = icon("Search", "M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0 M21 21l-4.6-4.6")
    val Close = icon("Close", "M6 6l12 12 M18 6L6 18")
    val Pin = icon("Pin", "M12 21s-7-6.2-7-11a7 7 0 0 1 14 0c0 4.8-7 11-7 11z M9.5 10a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0")
    val Car = icon(
        "Car",
        "M5 17H3v-5l2.5-5h11l3 5H21v5h-2 M9 17h6 M3 12h16.5 M5 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0 M15 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
    )
    val List = icon("List", "M8 6h13 M8 12h13 M8 18h13 M3.5 6h.01 M3.5 12h.01 M3.5 18h.01")

    val Map = icon("Map", "M9 4L3 6.5v13.5l6-2.500 6 2.500 6-2.500V4l-6 2.500z M9 4v13.500 M15 6.500v13.500")

    /** A tow truck, drawn in design/tow_truck.svg. */
    val Truck: ImageVector
        @Composable get() = vectorResource(Res.drawable.tow_truck)

    val Person = icon("Person", "M8 8a4 4 0 1 0 8 0a4 4 0 1 0-8 0 M4 21c0-4 3.6-6 8-6s8 2 8 6")
    val Settings = icon(
        "Settings",
        "M4 6h8 M16 6h4 M12 6a2 2 0 1 0 4 0a2 2 0 1 0-4 0 M4 12h2 M10 12h10 M6 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0 " +
            "M4 18h10 M18 18h2 M14 18a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
    )
    val Phone = icon("Phone", "M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z")
    val Upload = icon("Upload", "M12 16V4 M7 9l5-5 5 5 M4 17v3h16v-3")
    val Navigation = icon("Navigation", "M21 3L3 10.5l7.5 3 3 7.5z")
    val MyLocation = icon(
        "MyLocation",
        "M12 2v3 M12 19v3 M2 12h3 M19 12h3 M5 12a7 7 0 1 0 14 0a7 7 0 1 0-14 0 M10 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
    )
    val Eye = icon("Eye", EYE)
    val EyeOff = icon("EyeOff", "$EYE M4 4l16 16")
    val Info = icon("Info", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0 M12 11v6 M12 7.5h.01")
    val Warning = icon("Warning", "M12 3l10 18H2z M12 10v5 M12 18h.01")
    val Star = icon("Star", STAR)
    val StarFilled = icon("StarFilled", STAR, filled = true)

    private fun icon(name: String, path: String, filled: Boolean = false): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(path),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}

private const val EYE = "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0"
private const val STAR = "M12 3l2.8 5.7 6.2.9-4.5 4.4 1.1 6.2L12 17.3l-5.6 2.9 1.1-6.2L3 9.6l6.2-.9z"
