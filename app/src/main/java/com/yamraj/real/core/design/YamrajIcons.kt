package com.yamraj.real.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object YamrajIcons {
    private val strokeBrush = SolidColor(Color.White)

    private fun buildIcon(name: String, draw: PathBuilder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(
            fill = null,
            stroke = strokeBrush,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = draw
        ).build()
    }

    private fun PathBuilder.drawCircle(cx: Float, cy: Float, r: Float) {
        val k = 0.5522848f * r
        moveTo(cx, cy - r)
        curveTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
        curveTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
        curveTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
        curveTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
        close()
    }

    val Home: ImageVector = buildIcon("Home") {
        moveTo(3.5f, 10.5f)
        lineTo(12f, 3.5f)
        lineTo(20.5f, 10.5f)
        moveTo(5.5f, 9.5f)
        lineTo(5.5f, 20f)
        lineTo(18.5f, 20f)
        lineTo(18.5f, 9.5f)
        moveTo(9.5f, 20f)
        lineTo(9.5f, 14f)
        lineTo(14.5f, 14f)
        lineTo(14.5f, 20f)
    }

    val Vault: ImageVector = buildIcon("Vault") {
        moveTo(6f, 11f)
        lineTo(18f, 11f)
        lineTo(18f, 20f)
        lineTo(6f, 20f)
        close()
        moveTo(8.5f, 11f)
        lineTo(8.5f, 7.8f)
        curveTo(8.5f, 5.2f, 10f, 3.8f, 12f, 3.8f)
        curveTo(14f, 3.8f, 15.5f, 5.2f, 15.5f, 7.8f)
        lineTo(15.5f, 11f)
        drawCircle(12f, 15.2f, 1.1f)
    }

    val Notes: ImageVector = buildIcon("Notes") {
        moveTo(6f, 4f)
        lineTo(15f, 4f)
        lineTo(19f, 8f)
        lineTo(19f, 20f)
        lineTo(6f, 20f)
        close()
        moveTo(9f, 11f); lineTo(16f, 11f)
        moveTo(9f, 14.5f); lineTo(16f, 14.5f)
        moveTo(9f, 18f); lineTo(13f, 18f)
    }

    val Labs: ImageVector = buildIcon("Labs") {
        moveTo(9.5f, 3.5f); lineTo(14.5f, 3.5f)
        moveTo(10.5f, 3.5f); lineTo(10.5f, 9.5f)
        lineTo(5.2f, 18.8f)
        curveTo(4.7f, 19.7f, 5.3f, 20.5f, 6.3f, 20.5f)
        lineTo(17.7f, 20.5f)
        curveTo(18.7f, 20.5f, 19.3f, 19.7f, 18.8f, 18.8f)
        lineTo(13.5f, 9.5f); lineTo(13.5f, 3.5f)
        moveTo(7.8f, 15f); lineTo(16.2f, 15f)
    }

    val Settings: ImageVector = buildIcon("Settings") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(4f, 12f); lineTo(20f, 12f)
        moveTo(4f, 17f); lineTo(20f, 17f)
        drawCircle(8.5f, 7f, 2.0f)
        drawCircle(15.5f, 12f, 2.0f)
        drawCircle(10f, 17f, 2.0f)
    }

    val Tools: ImageVector = buildIcon("Tools") {
        moveTo(4f, 5.5f); lineTo(10f, 5.5f); lineTo(10f, 11.5f); lineTo(4f, 11.5f); close()
        moveTo(14f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 11.5f); lineTo(14f, 11.5f); close()
        moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
        drawCircle(17f, 17f, 3f)
    }

    val Torch: ImageVector = buildIcon("Torch") {
        moveTo(13.5f, 3f)
        lineTo(6f, 13f)
        lineTo(11.5f, 13f)
        lineTo(10.5f, 21f)
        lineTo(18f, 11f)
        lineTo(12.5f, 11f)
        close()
    }

    val Battery: ImageVector = buildIcon("Battery") {
        moveTo(3f, 8f); lineTo(18.5f, 8f); lineTo(18.5f, 16f); lineTo(3f, 16f); close()
        moveTo(20.5f, 10.5f); lineTo(20.5f, 13.5f)
        moveTo(6.5f, 11f); lineTo(12.5f, 11f)
        moveTo(6.5f, 13f); lineTo(12.5f, 13f)
    }

    val Display: ImageVector = buildIcon("Display") {
        drawCircle(12f, 12f, 4f)
        moveTo(12f, 3f); lineTo(12f, 5.5f)
        moveTo(12f, 18.5f); lineTo(12f, 21f)
        moveTo(3f, 12f); lineTo(5.5f, 12f)
        moveTo(18.5f, 12f); lineTo(21f, 12f)
        moveTo(5.6f, 5.6f); lineTo(7.4f, 7.4f)
        moveTo(16.6f, 16.6f); lineTo(18.4f, 18.4f)
        moveTo(18.4f, 5.6f); lineTo(16.6f, 7.4f)
        moveTo(7.4f, 16.6f); lineTo(5.6f, 18.4f)
    }

    val Network: ImageVector = buildIcon("Network") {
        moveTo(3f, 9f); curveTo(8f, 4.5f, 16f, 4.5f, 21f, 9f)
        moveTo(6.2f, 12.6f); curveTo(9.5f, 9.6f, 14.5f, 9.6f, 17.8f, 12.6f)
        moveTo(9.2f, 16.2f); curveTo(10.8f, 14.8f, 13.2f, 14.8f, 14.8f, 16.2f)
        drawCircle(12f, 19.2f, 0.9f)
    }

    val Palette: ImageVector = buildIcon("Palette") {
        drawCircle(12f, 12f, 8.5f)
        drawCircle(9f, 9.5f, 1.0f)
        drawCircle(14.5f, 9.0f, 1.0f)
        drawCircle(15.5f, 13.5f, 1.0f)
        drawCircle(9.5f, 14.8f, 1.0f)
    }

    val Plus: ImageVector = buildIcon("Plus") {
        moveTo(12f, 5f); lineTo(12f, 19f)
        moveTo(5f, 12f); lineTo(19f, 12f)
    }

    val Reset: ImageVector = buildIcon("Reset") {
        moveTo(5f, 12f)
        curveTo(5f, 8.1f, 8.1f, 5f, 12f, 5f)
        curveTo(15.9f, 5f, 19f, 8.1f, 19f, 12f)
        curveTo(19f, 15.9f, 15.9f, 19f, 12f, 19f)
        curveTo(9.7f, 19f, 7.6f, 17.9f, 6.4f, 16f)
        moveTo(5f, 7.5f); lineTo(5f, 12f); lineTo(9.5f, 12f)
    }

    val ChevronRight: ImageVector = buildIcon("ChevronRight") {
        moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
    }

    val Spark: ImageVector = buildIcon("Spark") {
        moveTo(12f, 3f); lineTo(14.4f, 9.6f); lineTo(21f, 12f); lineTo(14.4f, 14.4f)
        lineTo(12f, 21f); lineTo(9.6f, 14.4f); lineTo(3f, 12f); lineTo(9.6f, 9.6f); close()
    }

    val Trash: ImageVector = buildIcon("Trash") {
        moveTo(5f, 7f); lineTo(19f, 7f)
        moveTo(9f, 7f); lineTo(9f, 4.5f); lineTo(15f, 4.5f); lineTo(15f, 7f)
        moveTo(7f, 7f); lineTo(8f, 20f); lineTo(16f, 20f); lineTo(17f, 7f)
    }
}
