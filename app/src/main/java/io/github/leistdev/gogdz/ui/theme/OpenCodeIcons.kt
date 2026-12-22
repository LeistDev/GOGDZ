package io.github.leistdev.gogdz.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Собственные векторные иконки OpenCode: одна толщина штриха 1.5 при viewport 16×16,
 * без заливок (кроме заполненной звезды избранного), цвет задаётся тонировкой.
 */
object OpenCodeIcons {
    val Back: ImageVector = strokeIcon("Back", "M9.5 3 L4.5 8 L9.5 13 M4.5 8 H14")
    val ChevronRight: ImageVector = strokeIcon("ChevronRight", "M6 3.5 L10.5 8 L6 12.5")
    val StarOutline: ImageVector = strokeIcon(
        "StarOutline",
        "M8 1.9 L9.9 5.8 L14.2 6.4 L11.1 9.4 L11.8 13.7 L8 11.7 L4.2 13.7 L4.9 9.4 L1.8 6.4 L6.1 5.8 Z",
    )
    val StarFilled: ImageVector = ImageVector.Builder(
        name = "StarFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 16f,
        viewportHeight = 16f,
    ).addPath(
        pathData = PathParser().parsePathString(
            "M8 1.9 L9.9 5.8 L14.2 6.4 L11.1 9.4 L11.8 13.7 L8 11.7 L4.2 13.7 L4.9 9.4 L1.8 6.4 L6.1 5.8 Z",
        ).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()

    val Download: ImageVector = strokeIcon(
        "Download",
        "M8 2 V10.2 M5 7.4 L8 10.4 L11 7.4 M3 13 H13",
    )
    val Close: ImageVector = strokeIcon("Close", "M3.5 3.5 L12.5 12.5 M12.5 3.5 L3.5 12.5")
    val Delete: ImageVector = strokeIcon(
        "Delete",
        "M3.5 4.5 H12.5 M6 4.5 V2.8 H10 V4.5 M4.5 4.5 L5.2 13.2 H10.8 L11.5 4.5 M6.8 6.8 V10.9 M9.2 6.8 V10.9",
    )
    val Settings: ImageVector = strokeIcon(
        "Settings",
        "M2 4.5 H14 M2 11.5 H14 M5.5 2.7 V6.3 M10.5 9.7 V13.3",
    )
    val Info: ImageVector = strokeIcon(
        "Info",
        "M8 2 A6 6 0 1 0 8 14 A6 6 0 1 0 8 2 M8 7.2 V11.2 M8 4.9 V5.4",
    )
    val Search: ImageVector = strokeIcon(
        "Search",
        "M7 2.2 A4.8 4.8 0 1 0 7 11.8 A4.8 4.8 0 1 0 7 2.2 M10.6 10.6 L13.8 13.8",
    )
    val ExternalLink: ImageVector = strokeIcon(
        "ExternalLink",
        "M6.5 3.5 H3.5 V12.5 H12.5 V9.5 M9.2 3.5 H12.5 V6.8 M12.5 3.5 L7.6 8.4",
    )
    val Refresh: ImageVector = strokeIcon(
        "Refresh",
        "M13.2 8 A5.2 5.2 0 1 1 11.5 4.3 M11.8 2 V4.9 H8.9",
    )

    private fun strokeIcon(name: String, pathData: String): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 16f,
        viewportHeight = 16f,
    ).addPath(
        pathData = PathParser().parsePathString(pathData).toNodes(),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.5f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}
