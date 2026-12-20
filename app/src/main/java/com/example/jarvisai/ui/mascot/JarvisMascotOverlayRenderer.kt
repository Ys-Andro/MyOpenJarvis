package com.example.jarvisai.ui.mascot

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin

internal fun DrawScope.drawMascotStateOverlays(
    w: Float,
    h: Float,
    breathOffset: Float,
    state: MascotState,
    expression: MascotExpression,
    breathProgress: Float,
    actionPulse: Float
) {
    val headCenterX = w * 0.5f
    val headCenterY = h * 0.36f + breathOffset

    when {
        expression == MascotExpression.CURIOSO -> {
            drawHologramSymbol(headCenterX + w * 0.32f, headCenterY - h * 0.22f, MascotCyan)
        }
        expression == MascotExpression.SORPRENDIDO -> {
            drawHologramSymbol(headCenterX + w * 0.26f, headCenterY - h * 0.25f, MascotCyan)
        }
        expression == MascotExpression.DORMIDO || state == MascotState.SLEEPING -> {
            val z1Y = headCenterY - h * 0.2f - (sin(breathProgress) * 6f)
            val z2Y = headCenterY - h * 0.28f - (cos(breathProgress) * 6f)
            drawHologramMarker(headCenterX + w * 0.28f, z1Y, MascotCyan.copy(alpha = 0.7f), 12f)
            drawHologramMarker(headCenterX + w * 0.36f, z2Y, MascotCyan.copy(alpha = 0.9f), 18f)
        }
        expression == MascotExpression.ENOJADO -> {
            drawAngrySpark(headCenterX + w * 0.22f, headCenterY - h * 0.22f)
        }
        state == MascotState.EXECUTING_ACTION -> {
            drawActionHolographicTablet(w * 0.5f, h * 0.68f + breathOffset, w * 0.38f, h * 0.2f, actionPulse)
        }
        state == MascotState.SUCCESS -> {
            drawSuccessBadge(w * 0.5f, h * 0.68f + breathOffset, w * 0.16f)
        }
        state == MascotState.ERROR -> {
            drawErrorBadge(headCenterX + w * 0.28f, headCenterY - h * 0.22f, w * 0.12f)
        }
    }
}

private fun DrawScope.drawActionHolographicTablet(cx: Float, cy: Float, width: Float, height: Float, pulse: Float) {
    val tabletRect = Rect(cx - width * 0.5f, cy - height * 0.5f, cx + width * 0.5f, cy + height * 0.5f)
    drawRoundRect(
        color = Color(0x3300E5FF),
        topLeft = Offset(tabletRect.left, tabletRect.top),
        size = Size(width, height),
        cornerRadius = CornerRadius(8f, 8f)
    )
    drawRoundRect(
        color = MascotCyan.copy(alpha = 0.85f),
        topLeft = Offset(tabletRect.left, tabletRect.top),
        size = Size(width, height),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 2f)
    )

    val lineCount = 3
    for (i in 0 until lineCount) {
        val y = tabletRect.top + (i + 1) * (height / (lineCount + 1))
        drawLine(
            color = MascotCyan.copy(alpha = 0.6f + pulse * 0.3f),
            start = Offset(tabletRect.left + width * 0.15f, y),
            end = Offset(tabletRect.right - width * 0.15f, y),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSuccessBadge(cx: Float, cy: Float, radius: Float) {
    drawCircle(color = MascotSuccessGreen.copy(alpha = 0.35f), radius = radius * 1.4f, center = Offset(cx, cy))
    drawCircle(color = MascotBlack, radius = radius, center = Offset(cx, cy))
    drawCircle(color = MascotSuccessGreen, radius = radius, center = Offset(cx, cy), style = Stroke(width = 3f))

    val checkPath = Path().apply {
        moveTo(cx - radius * 0.45f, cy)
        lineTo(cx - radius * 0.1f, cy + radius * 0.4f)
        lineTo(cx + radius * 0.48f, cy - radius * 0.35f)
    }
    drawPath(checkPath, color = MascotSuccessGreen, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
}

private fun DrawScope.drawErrorBadge(cx: Float, cy: Float, radius: Float) {
    val triPath = Path().apply {
        moveTo(cx, cy - radius)
        lineTo(cx + radius * 0.86f, cy + radius * 0.6f)
        lineTo(cx - radius * 0.86f, cy + radius * 0.6f)
        close()
    }
    drawPath(triPath, color = MascotWarningRed.copy(alpha = 0.35f), style = Fill)
    drawPath(triPath, color = MascotWarningRed, style = Stroke(width = 2.5f))
    drawLine(
        color = Color.White,
        start = Offset(cx, cy - radius * 0.4f),
        end = Offset(cx, cy + radius * 0.1f),
        strokeWidth = 2.5f,
        cap = StrokeCap.Round
    )
    drawCircle(color = Color.White, radius = 1.8f, center = Offset(cx, cy + radius * 0.35f))
}

private fun DrawScope.drawAngrySpark(cx: Float, cy: Float) {
    val sparkPath = Path().apply {
        moveTo(cx - 6f, cy - 6f); lineTo(cx + 6f, cy + 6f)
        moveTo(cx + 6f, cy - 6f); lineTo(cx - 6f, cy + 6f)
    }
    drawPath(sparkPath, color = MascotWarningRed, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
}

private fun DrawScope.drawHologramSymbol(cx: Float, cy: Float, color: Color) {
    drawCircle(color = color.copy(alpha = 0.2f), radius = 14f, center = Offset(cx, cy))
    drawHologramMarker(cx - 4f, cy + 5f, color, 14f)
}

private fun DrawScope.drawHologramMarker(x: Float, y: Float, color: Color, sizeSp: Float) {
    drawCircle(color = color, radius = sizeSp * 0.45f, center = Offset(x, y), style = Stroke(width = 1.8f))
}
