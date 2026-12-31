package com.yamraj.real.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object YamrajIcons {
    private fun strokeIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }

    private fun ImageVector.Builder.strokePath(d: String, width: Float = 1.9f) {
        val parts = d.trim().split(Regex("\\s+"))
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            var i = 0
            while (i < parts.size) {
                when (parts[i]) {
                    "M" -> { moveTo(parts[i + 1].toFloat(), parts[i + 2].toFloat()); i += 3 }
                    "L" -> { lineTo(parts[i + 1].toFloat(), parts[i + 2].toFloat()); i += 3 }
                    "Q" -> {
                        quadTo(
                            parts[i + 1].toFloat(), parts[i + 2].toFloat(),
                            parts[i + 3].toFloat(), parts[i + 4].toFloat()
                        )
                        i += 5
                    }
                    "C" -> {
                        curveTo(
                            parts[i + 1].toFloat(), parts[i + 2].toFloat(),
                            parts[i + 3].toFloat(), parts[i + 4].toFloat(),
                            parts[i + 5].toFloat(), parts[i + 6].toFloat()
                        )
                        i += 7
                    }
                    "Z" -> { close(); i += 1 }
                    else -> i += 1
                }
            }
        }
    }

    val Home: ImageVector by lazy {
        strokeIcon("Home") {
            strokePath("M 3 10.5 L 12 3.5 L 21 10.5")
            strokePath("M 5.5 9.5 L 5.5 19.5 Q 5.5 20.5 6.5 20.5 L 17.5 20.5 Q 18.5 20.5 18.5 19.5 L 18.5 9.5")
            strokePath("M 9.8 20.5 L 9.8 14.5 Q 9.8 13.8 10.5 13.8 L 13.5 13.8 Q 14.2 13.8 14.2 14.5 L 14.2 20.5")
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("Lock") {
            strokePath("M 6 11 L 18 11 Q 19.5 11 19.5 12.5 L 19.5 19.5 Q 19.5 21 18 21 L 6 21 Q 4.5 21 4.5 19.5 L 4.5 12.5 Q 4.5 11 6 11 Z")
            strokePath("M 8 11 L 8 7.5 C 8 5 10 3.5 12 3.5 C 14 3.5 16 5 16 7.5 L 16 11")
            strokePath("M 12 15 L 12 17.2", width = 2.1f)
        }
    }

    val Unlock: ImageVector by lazy {
        strokeIcon("Unlock") {
            strokePath("M 6 11 L 18 11 Q 19.5 11 19.5 12.5 L 19.5 19.5 Q 19.5 21 18 21 L 6 21 Q 4.5 21 4.5 19.5 L 4.5 12.5 Q 4.5 11 6 11 Z")
            strokePath("M 8 11 L 8 7.5 C 8 5 10 3.5 12 3.5 C 13.8 3.5 15.4 4.5 15.8 6.4")
            strokePath("M 12 15 L 12 17.2", width = 2.1f)
        }
    }

    val Labs: ImageVector by lazy {
        strokeIcon("Labs") {
            strokePath("M 9 3.5 L 15 3.5")
            strokePath("M 10 3.5 L 10 9 L 5 18 Q 4 20 6 20 L 18 20 Q 20 20 19 18 L 14 9 L 14 3.5")
            strokePath("M 7.5 15.2 L 16.5 15.2")
        }
    }

    val Studio: ImageVector by lazy {
        strokeIcon("Studio") {
            strokePath("M 4 7 L 13 7")
            strokePath("M 17 7 L 20 7")
            strokePath("M 15 5 C 16.1 5 17 5.9 17 7 C 17 8.1 16.1 9 15 9 C 13.9 9 13 8.1 13 7 C 13 5.9 13.9 5 15 5 Z")
            strokePath("M 4 12 L 7 12")
            strokePath("M 11 12 L 20 12")
            strokePath("M 9 10 C 10.1 10 11 10.9 11 12 C 11 13.1 10.1 14 9 14 C 7.9 14 7 13.1 7 12 C 7 10.9 7.9 10 9 10 Z")
            strokePath("M 4 17 L 14 17")
            strokePath("M 18 17 L 20 17")
            strokePath("M 16 15 C 17.1 15 18 15.9 18 17 C 18 18.1 17.1 19 16 19 C 14.9 19 14 18.1 14 17 C 14 15.9 14.9 15 16 15 Z")
        }
    }

    val Notes: ImageVector by lazy {
        strokeIcon("Notes") {
            strokePath("M 6 3.5 L 15.5 3.5 L 19 7 L 19 19.5 Q 19 20.5 18 20.5 L 6 20.5 Q 5 20.5 5 19.5 L 5 4.5 Q 5 3.5 6 3.5 Z")
            strokePath("M 8.5 10 L 15.5 10")
            strokePath("M 8.5 13.5 L 15.5 13.5")
            strokePath("M 8.5 17 L 12.5 17")
        }
    }

    val Tools: ImageVector by lazy {
        strokeIcon("Tools") {
            strokePath("M 14.7 6.3 C 16.2 4.8 18.7 4.7 20.2 6.2 C 20.5 6.5 20.6 7 20.3 7.3 L 18.1 9.5 L 14.5 5.9 L 16.7 3.7")
            strokePath("M 14.5 9.5 L 6.3 17.7 C 5.6 18.4 5.6 19.5 6.3 20.2 C 7 20.9 8.1 20.9 8.8 20.2 L 17 12")
            strokePath("M 4 5.5 L 8.5 10")
            strokePath("M 13.5 14 L 19 19.5")
        }
    }

    val Battery: ImageVector by lazy {
        strokeIcon("Battery") {
            strokePath("M 3.5 8 L 17.5 8 Q 19 8 19 9.5 L 19 14.5 Q 19 16 17.5 16 L 3.5 16 Q 2 16 2 14.5 L 2 9.5 Q 2 8 3.5 8 Z")
            strokePath("M 21.5 10.5 L 21.5 13.5", width = 2.2f)
            strokePath("M 11.2 9.6 L 8.8 12.3 L 11.2 12.3 L 9.8 14.4", width = 1.6f)
        }
    }

    val Torch: ImageVector by lazy {
        strokeIcon("Torch") {
            strokePath("M 13 2.5 L 5.5 13 L 11.5 13 L 10.5 21.5 L 18.5 10.5 L 12.5 10.5 Z")
        }
    }

    val Network: ImageVector by lazy {
        strokeIcon("Network") {
            strokePath("M 3 9 C 8.2 4.4 15.8 4.4 21 9")
            strokePath("M 6.2 12.5 C 9.6 9.5 14.4 9.5 17.8 12.5")
            strokePath("M 9.6 16 C 11 14.8 13 14.8 14.4 16")
            strokePath("M 12 19.2 L 12 19.3", width = 2.6f)
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("Shield") {
            strokePath("M 12 3 L 19 6 L 19 11.5 C 19 16 16 19.3 12 21 C 8 19.3 5 16 5 11.5 L 5 6 Z")
            strokePath("M 9 12 L 11.2 14.2 L 15.4 9.8")
        }
    }

    val Fingerprint: ImageVector by lazy {
        strokeIcon("Fingerprint") {
            strokePath("M 5 11 C 5 6.8 8.2 3.8 12 3.8 C 15.8 3.8 19 6.8 19 11")
            strokePath("M 8 12 C 8 9 9.8 6.8 12 6.8 C 14.2 6.8 16 9 16 12 C 16 15.5 15 18 13.5 20")
            strokePath("M 12 10.5 C 12 14 11.5 17 9.5 20")
            strokePath("M 6.5 15.5 C 7 17 7.6 18.2 8.2 19.2")
            strokePath("M 18.5 14.5 C 18.2 16.2 17.6 17.8 16.8 19")
        }
    }

    val Key: ImageVector by lazy {
        strokeIcon("Key") {
            strokePath("M 8.5 11.5 C 10.7 11.5 12.5 9.7 12.5 7.5 C 12.5 5.3 10.7 3.5 8.5 3.5 C 6.3 3.5 4.5 5.3 4.5 7.5 C 4.5 9.7 6.3 11.5 8.5 11.5 Z")
            strokePath("M 11.5 10.5 L 19.5 18.5")
            strokePath("M 16.5 15.5 L 18.8 13.2")
            strokePath("M 14.5 13.5 L 16.2 11.8")
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("Plus") {
            strokePath("M 12 5 L 12 19")
            strokePath("M 5 12 L 19 12")
        }
    }

    val Back: ImageVector by lazy {
        strokeIcon("Back") {
            strokePath("M 15 5 L 8 12 L 15 19")
        }
    }

    val ArrowUp: ImageVector by lazy {
        strokeIcon("ArrowUp") {
            strokePath("M 6 15 L 12 9 L 18 15")
        }
    }

    val ArrowDown: ImageVector by lazy {
        strokeIcon("ArrowDown") {
            strokePath("M 6 9 L 12 15 L 18 9")
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            strokePath("M 10.8 4.2 C 14.4 4.2 17.4 7.2 17.4 10.8 C 17.4 14.4 14.4 17.4 10.8 17.4 C 7.2 17.4 4.2 14.4 4.2 10.8 C 4.2 7.2 7.2 4.2 10.8 4.2 Z")
            strokePath("M 15.8 15.8 L 20.2 20.2")
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            strokePath("M 4.5 7 L 19.5 7")
            strokePath("M 9 7 L 9 4.5 L 15 4.5 L 15 7")
            strokePath("M 6.5 7 L 7.5 19.5 Q 7.6 20.5 8.6 20.5 L 15.4 20.5 Q 16.4 20.5 16.5 19.5 L 17.5 7")
            strokePath("M 10.2 10.5 L 10.5 16.8")
            strokePath("M 13.8 10.5 L 13.5 16.8")
        }
    }

    val Pin: ImageVector by lazy {
        strokeIcon("Pin") {
            strokePath("M 9 4 L 15 4 L 14.2 10 L 17.5 13 L 6.5 13 L 9.8 10 Z")
            strokePath("M 12 13 L 12 20.5")
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            strokePath("M 4.8 12.5 L 9.8 17.5 L 19.5 6.8", width = 2.2f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            strokePath("M 6 6 L 18 18")
            strokePath("M 18 6 L 6 18")
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            strokePath("M 9 9 L 18.5 9 Q 19.5 9 19.5 10 L 19.5 19.5 Q 19.5 20.5 18.5 20.5 L 9 20.5 Q 8 20.5 8 19.5 L 8 10 Q 8 9 9 9 Z")
            strokePath("M 15.5 9 L 15.5 5.5 Q 15.5 4.5 14.5 4.5 L 5.5 4.5 Q 4.5 4.5 4.5 5.5 L 4.5 14.5 Q 4.5 15.5 5.5 15.5 L 8 15.5")
        }
    }

    val Edit: ImageVector by lazy {
        strokeIcon("Edit") {
            strokePath("M 4.5 19.5 L 8.2 18.8 L 19 8 L 16 5 L 5.2 15.8 Z")
            strokePath("M 13.8 7.2 L 16.8 10.2")
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            strokePath("M 12 4 L 12 15")
            strokePath("M 7.5 10.8 L 12 15.2 L 16.5 10.8")
            strokePath("M 4.5 19 L 19.5 19")
        }
    }

    val Upload: ImageVector by lazy {
        strokeIcon("Upload") {
            strokePath("M 12 15.5 L 12 4.5")
            strokePath("M 7.5 8.8 L 12 4.2 L 16.5 8.8")
            strokePath("M 4.5 19 L 19.5 19")
        }
    }

    val Eye: ImageVector by lazy {
        strokeIcon("Eye") {
            strokePath("M 2.5 12 C 5.2 7.2 8.5 5 12 5 C 15.5 5 18.8 7.2 21.5 12 C 18.8 16.8 15.5 19 12 19 C 8.5 19 5.2 16.8 2.5 12 Z")
            strokePath("M 12 9.2 C 13.5 9.2 14.8 10.5 14.8 12 C 14.8 13.5 13.5 14.8 12 14.8 C 10.5 14.8 9.2 13.5 9.2 12 C 9.2 10.5 10.5 9.2 12 9.2 Z")
        }
    }

    val EyeOff: ImageVector by lazy {
        strokeIcon("EyeOff") {
            strokePath("M 3 3 L 21 21")
            strokePath("M 10 5.4 C 10.7 5.2 11.3 5 12 5 C 15.5 5 18.8 7.2 21.5 12 C 20.5 13.8 19.2 15.4 17.8 16.6")
            strokePath("M 14.5 18.4 C 13.7 18.8 12.8 19 12 19 C 8.5 19 5.2 16.8 2.5 12 C 3.8 9.6 5.4 7.7 7.2 6.5")
        }
    }

    val Warning: ImageVector by lazy {
        strokeIcon("Warning") {
            strokePath("M 12 3.8 L 20.5 19 L 3.5 19 Z")
            strokePath("M 12 9.5 L 12 13.5")
            strokePath("M 12 16.2 L 12 16.4", width = 2.4f)
        }
    }

    val Cpu: ImageVector by lazy {
        strokeIcon("Cpu") {
            strokePath("M 8 7 L 16 7 Q 17 7 17 8 L 17 16 Q 17 17 16 17 L 8 17 Q 7 17 7 16 L 7 8 Q 7 7 8 7 Z")
            strokePath("M 10.2 10.2 L 13.8 10.2 L 13.8 13.8 L 10.2 13.8 Z")
            strokePath("M 9.5 3.5 L 9.5 6.8")
            strokePath("M 14.5 3.5 L 14.5 6.8")
            strokePath("M 9.5 17.2 L 9.5 20.5")
            strokePath("M 14.5 17.2 L 14.5 20.5")
            strokePath("M 3.5 9.5 L 6.8 9.5")
            strokePath("M 3.5 14.5 L 6.8 14.5")
            strokePath("M 17.2 9.5 L 20.5 9.5")
            strokePath("M 17.2 14.5 L 20.5 14.5")
        }
    }

    val Image: ImageVector by lazy {
        strokeIcon("Image") {
            strokePath("M 4.5 5.5 L 19.5 5.5 Q 20.5 5.5 20.5 6.5 L 20.5 17.5 Q 20.5 18.5 19.5 18.5 L 4.5 18.5 Q 3.5 18.5 3.5 17.5 L 3.5 6.5 Q 3.5 5.5 4.5 5.5 Z")
            strokePath("M 5 16.5 L 9.5 11.8 L 13 15 L 15.8 12.2 L 19.5 16.5")
            strokePath("M 8.5 9.2 L 8.6 9.2", width = 2.4f)
        }
    }

    val Save: ImageVector by lazy {
        strokeIcon("Save") {
            strokePath("M 5.5 4 L 16.5 4 L 20 7.5 L 20 18.5 Q 20 19.5 19 19.5 L 5.5 19.5 Q 4.5 19.5 4.5 18.5 L 4.5 5 Q 4.5 4 5.5 4 Z")
            strokePath("M 8 4 L 8 9 L 15 9 L 15 4")
            strokePath("M 8 19.5 L 8 13.5 L 16 13.5 L 16 19.5")
        }
    }

    val Volume: ImageVector by lazy {
        strokeIcon("Volume") {
            strokePath("M 4 9.5 L 8 9.5 L 12.5 5.5 L 12.5 18.5 L 8 14.5 L 4 14.5 Z")
            strokePath("M 15.8 8.8 C 17.2 10.2 17.2 13.8 15.8 15.2")
            strokePath("M 18.6 6.2 C 21.4 9 21.4 15 18.6 17.8")
        }
    }

    val Sparkle: ImageVector by lazy {
        strokeIcon("Sparkle") {
            strokePath("M 12 3 L 14.2 9.4 L 20.5 12 L 14.2 14.6 L 12 21 L 9.8 14.6 L 3.5 12 L 9.8 9.4 Z")
        }
    }

    val Layers: ImageVector by lazy {
        strokeIcon("Layers") {
            strokePath("M 12 3.5 L 21 8.2 L 12 12.9 L 3 8.2 Z")
            strokePath("M 3 12.5 L 12 17.2 L 21 12.5")
            strokePath("M 3 16.5 L 12 21.2 L 21 16.5")
        }
    }

    val Archive: ImageVector by lazy {
        strokeIcon("Archive") {
            strokePath("M 3.5 4.5 L 20.5 4.5 L 20.5 8.5 L 3.5 8.5 Z")
            strokePath("M 5 8.5 L 5 19 Q 5 20 6 20 L 18 20 Q 19 20 19 19 L 19 8.5")
            strokePath("M 9.5 13 L 14.5 13")
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            strokePath("M 19.5 12 C 19.5 16.1 16.1 19.5 12 19.5 C 7.9 19.5 4.5 16.1 4.5 12 C 4.5 7.9 7.9 4.5 12 4.5 C 14.8 4.5 17.2 6 18.5 8.3")
            strokePath("M 19 4.5 L 18.7 8.5 L 14.7 8.2")
        }
    }

    val Play: ImageVector by lazy {
        strokeIcon("Play") {
            strokePath("M 7 5 L 19 12 L 7 19 Z")
        }
    }

    val Pause: ImageVector by lazy {
        strokeIcon("Pause") {
            strokePath("M 8 5 L 8 19", width = 2.6f)
            strokePath("M 16 5 L 16 19", width = 2.6f)
        }
    }

    val Code: ImageVector by lazy {
        strokeIcon("Code") {
            strokePath("M 8 8 L 3.5 12 L 8 16")
            strokePath("M 16 8 L 20.5 12 L 16 16")
            strokePath("M 13.5 5.5 L 10.5 18.5")
        }
    }

    val Restore: ImageVector by lazy {
        strokeIcon("Restore") {
            strokePath("M 4 12 C 4 7.6 7.6 4 12 4 C 16.4 4 20 7.6 20 12 C 20 16.4 16.4 20 12 20 C 9.2 20 6.8 18.6 5.4 16.4")
            strokePath("M 4 6.5 L 4 12 L 9.5 12")
        }
    }

    val Backspace: ImageVector by lazy {
        strokeIcon("Backspace") {
            strokePath("M 9 6 L 20 6 Q 21 6 21 7 L 21 17 Q 21 18 20 18 L 9 18 L 3.5 12 Z")
            strokePath("M 12.2 9.5 L 16.8 14.5")
            strokePath("M 16.8 9.5 L 12.2 14.5")
        }
    }

    val Type: ImageVector by lazy {
        strokeIcon("Type") {
            strokePath("M 5 5.5 L 19 5.5")
            strokePath("M 12 5.5 L 12 19.5")
            strokePath("M 8.5 19.5 L 15.5 19.5")
            strokePath("M 5 5.5 L 5 8")
            strokePath("M 19 5.5 L 19 8")
        }
    }

    val User: ImageVector by lazy {
        strokeIcon("User") {
            strokePath("M 12 4.5 C 14.5 4.5 16.2 6.2 16.2 8.7 C 16.2 11.2 14.5 12.9 12 12.9 C 9.5 12.9 7.8 11.2 7.8 8.7 C 7.8 6.2 9.5 4.5 12 4.5 Z")
            strokePath("M 4.5 20 C 5.2 16.2 8.2 14.5 12 14.5 C 15.8 14.5 18.8 16.2 19.5 20")
        }
    }

    val Moon: ImageVector by lazy {
        strokeIcon("Moon") {
            strokePath("M 18.8 14.4 C 17.6 17.4 14.7 19.5 11.4 19.5 C 7 19.5 3.5 16 3.5 11.6 C 3.5 8.1 5.7 5.2 8.9 4.1 C 8.3 5.2 8 6.5 8 7.8 C 8 12.2 11.6 15.8 16 15.8 C 17 15.8 18 15.5 18.8 14.4 Z")
        }
    }

    val Sun: ImageVector by lazy {
        strokeIcon("Sun") {
            strokePath("M 12 8 C 14.2 8 16 9.8 16 12 C 16 14.2 14.2 16 12 16 C 9.8 16 8 14.2 8 12 C 8 9.8 9.8 8 12 8 Z")
            strokePath("M 12 3 L 12 5.2")
            strokePath("M 12 18.8 L 12 21")
            strokePath("M 3 12 L 5.2 12")
            strokePath("M 18.8 12 L 21 12")
            strokePath("M 5.6 5.6 L 7.2 7.2")
            strokePath("M 16.8 16.8 L 18.4 18.4")
            strokePath("M 18.4 5.6 L 16.8 7.2")
            strokePath("M 7.2 16.8 L 5.6 18.4")
        }
    }
}
