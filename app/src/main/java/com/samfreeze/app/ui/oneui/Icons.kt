package com.samfreeze.app.ui.oneui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Outline icons in One UI's style: 24dp grid, thin even strokes, round ends. */
object Icons {

    private fun build(block: ImageVector.Builder.() -> Unit) =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply(block).build()

    private fun ImageVector.Builder.line(path: String, width: Float = 1.7f) = addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )

    private fun ImageVector.Builder.solid(path: String) = addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        fill = SolidColor(Color.Black)
    )

    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r},${cy} a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0 z"

    val Back = build { line("M15,4.5 L7.5,12 L15,19.5", 1.9f) }
    val Forward = build { line("M9.5,6 L15.5,12 L9.5,18") }
    val Up = build { line("M12,19 V5.5 M6,11.5 L12,5.5 L18,11.5", 1.9f) }
    val Search = build { line(circle(10.5f, 10.5f, 6.5f) + " M15.4,15.4 L20.5,20.5", 1.9f) }
    val More = build { solid(circle(12f, 5.2f, 1.65f)); solid(circle(12f, 12f, 1.65f)); solid(circle(12f, 18.8f, 1.65f)) }
    val Close = build { line("M6,6 L18,18 M18,6 L6,18", 1.9f) }
    val Check = build { line("M5,12.6 L10,17.5 L19.2,7.2", 2.2f) }
    val Add = build { line("M12,4.5 V19.5 M4.5,12 H19.5", 1.9f) }

    val Snowflake = build {
        line("M12,2.8 V21.2 M4.03,7.4 L19.97,16.6 M4.03,16.6 L19.97,7.4")
        line("M9.4,4.6 L12,7 L14.6,4.6 M9.4,19.4 L12,17 L14.6,19.4")
        line("M4.3,10.8 L7.7,9.5 L7.1,5.9 M16.9,18.1 L16.3,14.5 L19.7,13.2")
        line("M4.3,13.2 L7.7,14.5 L7.1,18.1 M16.9,5.9 L16.3,9.5 L19.7,10.8")
    }
    val Sun = build {
        line(circle(12f, 12f, 4.2f))
        line("M12,2.8 V4.4 M12,19.6 V21.2 M2.8,12 H4.4 M19.6,12 H21.2 M5.5,5.5 L6.6,6.6 M17.4,17.4 L18.5,18.5 M5.5,18.5 L6.6,17.4 M17.4,6.6 L18.5,5.5")
    }
    val Stop = build {
        line(circle(12f, 12f, 9f))
        solid("M10,8.6 h4 a1.4,1.4 0 0 1 1.4,1.4 v4 a1.4,1.4 0 0 1 -1.4,1.4 h-4 a1.4,1.4 0 0 1 -1.4,-1.4 v-4 a1.4,1.4 0 0 1 1.4,-1.4 z")
    }
    val Apps = build {
        listOf(4f, 13.4f).forEach { x ->
            listOf(4f, 13.4f).forEach { y ->
                line("M${x + 2.2f},$y h2.2 a2.2,2.2 0 0 1 2.2,2.2 v2.2 a2.2,2.2 0 0 1 -2.2,2.2 h-2.2 a2.2,2.2 0 0 1 -2.2,-2.2 v-2.2 a2.2,2.2 0 0 1 2.2,-2.2 z")
            }
        }
    }
    val Care = build {
        line("M12,2.9 L19,5.4 A1.4,1.4 0 0 1 19.9,6.7 V11.6 C19.9,16 16.9,19.6 12,21.2 C7.1,19.6 4.1,16 4.1,11.6 V6.7 A1.4,1.4 0 0 1 5,5.4 Z")
        line("M8.4,12 L11.1,14.7 L15.8,9.7")
    }

    val Open = build {
        line("M10.5,5 H7 A2.5,2.5 0 0 0 4.5,7.5 V17 A2.5,2.5 0 0 0 7,19.5 H16.5 A2.5,2.5 0 0 0 19,17 V13.5")
        line("M14,4.5 H19.5 V10 M19.2,4.8 L11.5,12.5")
    }
    val Trash = build {
        line("M4.5,6.5 H19.5 M9.2,6.3 V5 A1.5,1.5 0 0 1 10.7,3.5 H13.3 A1.5,1.5 0 0 1 14.8,5 V6.3")
        line("M6.3,6.5 L7,18.3 A2.2,2.2 0 0 0 9.2,20.5 H14.8 A2.2,2.2 0 0 0 17,18.3 L17.7,6.5 M10.2,10.5 V16.5 M13.8,10.5 V16.5")
    }
    val Broom = build {
        line("M19.5,4 L13.2,10.8")
        line("M9.9,8.9 L15.2,14 C14.6,17.6 12.4,20 9,20.8 L3.4,15.5 C6.6,14.9 8.9,12.7 9.9,8.9 Z M6.2,18.1 L8.2,15.8")
    }
    val Clock = build { line(circle(12f, 12f, 9f)); line("M12,6.8 V12 L15.6,14.2") }
    val Restore = build { line("M4.2,9.2 A8.6,8.6 0 1 1 3.6,13.5 M4,4.4 V9.4 H9"); line("M12,8 V12.3 L15,14") }
    val Moon = build { line("M20,14.2 A8.4,8.4 0 1 1 9.8,4 A6.8,6.8 0 0 0 20,14.2 Z") }
    val Routine = build {
        line("M5.5,5 H18.5 A2,2 0 0 1 20.5,7 V8.5 A2,2 0 0 1 18.5,10.5 H5.5 A2,2 0 0 1 3.5,8.5 V7 A2,2 0 0 1 5.5,5 Z")
        line("M5.5,13.5 H18.5 A2,2 0 0 1 20.5,15.5 V17 A2,2 0 0 1 18.5,19 H5.5 A2,2 0 0 1 3.5,17 V15.5 A2,2 0 0 1 5.5,13.5 Z")
    }
    val Info = build { line(circle(12f, 12f, 9f)); line("M12,11.2 V16.4"); solid(circle(12f, 7.9f, 1.15f)) }
    val Warning = build {
        line("M12,2.9 L19,5.4 A1.4,1.4 0 0 1 19.9,6.7 V11.6 C19.9,16 16.9,19.6 12,21.2 C7.1,19.6 4.1,16 4.1,11.6 V6.7 A1.4,1.4 0 0 1 5,5.4 Z")
        line("M12,7.6 V12.8")
        solid(circle(12f, 16f, 1.1f))
    }
    val Sync = build {
        line("M19.6,10.2 A8,8 0 0 0 5.2,7.6 M4.6,3.9 V8 H8.7")
        line("M4.4,13.8 A8,8 0 0 0 18.8,16.4 M19.4,20.1 V16 H15.3")
    }
    val Theme = build { line(circle(12f, 12f, 8.6f)); line("M12,3.4 V20.6 M15,4.6 V19.4 M18,6.4 V17.6") }
    val Palette = build {
        line("M12,3.2 A8.8,8.8 0 1 0 12,20.8 C13.6,20.8 14.2,19.7 13.7,18.4 C13.1,16.7 14.1,15.4 15.9,15.4 H17.6 A3.2,3.2 0 0 0 20.8,12.2 C20.8,7.2 16.9,3.2 12,3.2 Z")
        solid(circle(7.6f, 12f, 1.15f)); solid(circle(9.4f, 8f, 1.15f)); solid(circle(14.2f, 7.4f, 1.15f))
    }
    val Vibrate = build {
        line("M9.7,4 H14.3 A1.8,1.8 0 0 1 16.1,5.8 V18.2 A1.8,1.8 0 0 1 14.3,20 H9.7 A1.8,1.8 0 0 1 7.9,18.2 V5.8 A1.8,1.8 0 0 1 9.7,4 Z")
        line("M4.8,8.5 V15.5 M2.2,10.3 V13.7 M19.2,8.5 V15.5 M21.8,10.3 V13.7")
    }
    val Tag = build {
        line("M11.3,3.8 H18.4 A1.8,1.8 0 0 1 20.2,5.6 V12.7 L12.6,20.2 A1.8,1.8 0 0 1 10.1,20.2 L3.8,13.9 A1.8,1.8 0 0 1 3.8,11.4 Z")
        solid(circle(15.9f, 8.1f, 1.2f))
    }
    val Question = build {
        line(circle(12f, 12f, 9f))
        line("M9.4,9.5 A2.6,2.6 0 1 1 13.1,11.9 C12.3,12.3 12,12.8 12,13.6")
        solid(circle(12f, 16.7f, 1.1f))
    }
    val Upload = build { line("M12,15 V4.5 M7.6,8.7 L12,4.3 L16.4,8.7 M4.5,15 V17.5 A2.5,2.5 0 0 0 7,20 H17 A2.5,2.5 0 0 0 19.5,17.5 V15") }
    val Download = build { line("M12,4 V14.6 M7.6,10.3 L12,14.7 L16.4,10.3 M4.5,15 V17.5 A2.5,2.5 0 0 0 7,20 H17 A2.5,2.5 0 0 0 19.5,17.5 V15") }
    val Key = build { line(circle(8.2f, 15.8f, 4.3f)); line("M11.3,12.7 L19.8,4.2 M16.2,7.8 L19.2,10.8") }
    val Bell = build {
        line("M12,3.4 A5.9,5.9 0 0 1 17.9,9.3 C17.9,13.6 19.6,15 19.6,16.4 A0.9,0.9 0 0 1 18.7,17.3 H5.3 A0.9,0.9 0 0 1 4.4,16.4 C4.4,15 6.1,13.6 6.1,9.3 A5.9,5.9 0 0 1 12,3.4 Z")
        line("M9.8,20.4 H14.2")
    }
    val Edit = build { line("M5,19 L5.7,15.2 L15.9,5 A1.9,1.9 0 0 1 18.6,5 L19,5.4 A1.9,1.9 0 0 1 19,8.1 L8.8,18.3 Z M14,6.9 L17.1,10") }
    val Lock = build {
        line("M7,10.5 H17 A2,2 0 0 1 19,12.5 V18.5 A2,2 0 0 1 17,20.5 H7 A2,2 0 0 1 5,18.5 V12.5 A2,2 0 0 1 7,10.5 Z")
        line("M8,10.3 V7.5 A4,4 0 0 1 16,7.5 V10.3 M12,14.3 V16.7")
    }
}
