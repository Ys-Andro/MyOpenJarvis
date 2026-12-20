package com.example.jarvisai.ui.mascot

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.abs
import kotlin.math.sin

internal fun DrawScope.drawMascotEarmuffs(
    leftX: Float,
    rightX: Float,
    y: Float,
    radius: Float,
    state: MascotState,
    amplitude: Float
) {
    listOf(leftX, rightX).forEachIndexed { index, cx ->
        val isLeft = index == 0

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(MascotSilver, MascotJointGray),
                center = Offset(cx, y),
                radius = radius
            ),
            radius = radius,
            center = Offset(cx, y)
        )

        drawCircle(color = MascotBlack, radius = radius * 0.65f, center = Offset(cx, y))
        drawCircle(
            color = MascotCyan,
            radius = radius * 0.45f,
            center = Offset(cx, y),
            style = Stroke(width = 2.5f)
        )
        drawCircle(color = Color.White, radius = radius * 0.18f, center = Offset(cx, y))

        if (state == MascotState.LISTENING || state == MascotState.LIVE) {
            val waveColor = MascotCyan.copy(alpha = 0.75f)
            val baseSpread = radius * (1.3f + amplitude * 0.6f)

            for (ring in 1..2) {
                val ringRadius = baseSpread + (ring * radius * 0.5f)
                val arcStartAngle = if (isLeft) 110f else -70f
                drawArc(
                    color = waveColor.copy(alpha = (0.8f - ring * 0.3f).coerceAtLeast(0.1f)),
                    startAngle = arcStartAngle,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx - ringRadius, y - ringRadius),
                    size = Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = 2.8f - ring * 0.6f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

internal fun DrawScope.drawThinkingHalo(cx: Float, cy: Float, radius: Float, rotation: Float) {
    rotate(rotation, pivot = Offset(cx, cy)) {
        drawOval(
            brush = Brush.sweepGradient(
                listOf(MascotCyan, MascotBlue, Color.Transparent, MascotCyan)
            ),
            topLeft = Offset(cx - radius, cy - radius * 0.35f),
            size = Size(radius * 2f, radius * 0.7f),
            style = Stroke(width = 3.5f)
        )
        drawCircle(color = Color.White, radius = 3.5f, center = Offset(cx + radius * 0.9f, cy))
        drawCircle(color = MascotCyan, radius = 3f, center = Offset(cx - radius * 0.9f, cy))
    }
}

internal fun DrawScope.drawMascotEyes(
    centerX: Float,
    centerY: Float,
    visorW: Float,
    visorH: Float,
    expression: MascotExpression,
    isBlinking: Boolean
) {
    val eyeSpacing = visorW * 0.22f
    val eyeWidth = visorW * 0.165f
    val eyeHeight = visorH * 0.28f

    val leftEyeCenter = Offset(centerX - eyeSpacing, centerY)
    val rightEyeCenter = Offset(centerX + eyeSpacing, centerY)

    if (isBlinking) {
        listOf(leftEyeCenter, rightEyeCenter).forEach { center ->
            drawLine(
                color = MascotCyan,
                start = Offset(center.x - eyeWidth * 0.5f, center.y),
                end = Offset(center.x + eyeWidth * 0.5f, center.y),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
        return
    }

    when (expression) {
        MascotExpression.FELIZ -> listOf(leftEyeCenter, rightEyeCenter).forEach {
            drawHappyEyeArc(it, eyeWidth, eyeHeight)
        }
        MascotExpression.CURIOSO -> listOf(leftEyeCenter, rightEyeCenter).forEach {
            drawRoundEyeCircle(it, eyeWidth * 0.5f)
        }
        MascotExpression.PENSANDO -> listOf(leftEyeCenter, rightEyeCenter).forEach { center ->
            drawRoundEyeCircle(Offset(center.x + eyeWidth * 0.15f, center.y - eyeHeight * 0.15f), eyeWidth * 0.44f)
        }
        MascotExpression.SORPRENDIDO -> listOf(leftEyeCenter, rightEyeCenter).forEach {
            drawSurprisedEye(it, eyeWidth * 0.58f)
        }
        MascotExpression.TRISTE -> {
            drawSadEye(leftEyeCenter, eyeWidth, eyeHeight, isLeft = true)
            drawSadEye(rightEyeCenter, eyeWidth, eyeHeight, isLeft = false)
        }
        MascotExpression.ENOJADO -> {
            drawAngryEye(leftEyeCenter, eyeWidth, eyeHeight, isLeft = true)
            drawAngryEye(rightEyeCenter, eyeWidth, eyeHeight, isLeft = false)
        }
        MascotExpression.ASOMBRADO -> listOf(leftEyeCenter, rightEyeCenter).forEach {
            drawSurprisedEye(it, eyeWidth * 0.52f)
        }
        MascotExpression.SERENO -> listOf(leftEyeCenter, rightEyeCenter).forEach {
            drawSereneEye(it, eyeWidth)
        }
        MascotExpression.DORMIDO -> listOf(leftEyeCenter, rightEyeCenter).forEach {
            drawSleepingEyeArc(it, eyeWidth, eyeHeight)
        }
        MascotExpression.EMOCIONADO -> listOf(leftEyeCenter, rightEyeCenter).forEach {
            drawStarEye(it, eyeWidth * 0.55f)
        }
    }
}

private fun DrawScope.drawHappyEyeArc(center: Offset, w: Float, h: Float) {
    val path = Path().apply {
        moveTo(center.x - w * 0.5f, center.y + h * 0.2f)
        quadraticTo(center.x, center.y - h * 0.55f, center.x + w * 0.5f, center.y + h * 0.2f)
    }
    drawPath(path, color = MascotCyan.copy(alpha = 0.45f), style = Stroke(width = 8f, cap = StrokeCap.Round))
    drawPath(path, color = MascotCyan, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
    drawPath(path, color = Color.White, style = Stroke(width = 1.8f, cap = StrokeCap.Round))
}

private fun DrawScope.drawRoundEyeCircle(center: Offset, radius: Float) {
    drawCircle(color = MascotCyan.copy(alpha = 0.35f), radius = radius * 1.35f, center = center)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, MascotCyan, MascotBlue),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
    val highlightOffset = Offset(center.x - radius * 0.32f, center.y - radius * 0.32f)
    drawCircle(color = Color.White, radius = radius * 0.28f, center = highlightOffset)
}

private fun DrawScope.drawSurprisedEye(center: Offset, radius: Float) {
    drawCircle(color = MascotCyan.copy(alpha = 0.4f), radius = radius * 1.4f, center = center)
    drawCircle(color = MascotCyan, radius = radius, center = center, style = Stroke(width = 4f))
    drawCircle(color = Color.White, radius = radius * 0.45f, center = center)
}

private fun DrawScope.drawSadEye(center: Offset, w: Float, h: Float, isLeft: Boolean) {
    val path = Path().apply {
        if (isLeft) {
            moveTo(center.x - w * 0.5f, center.y + h * 0.3f)
            quadraticTo(center.x, center.y - h * 0.1f, center.x + w * 0.5f, center.y - h * 0.3f)
        } else {
            moveTo(center.x - w * 0.5f, center.y - h * 0.3f)
            quadraticTo(center.x, center.y - h * 0.1f, center.x + w * 0.5f, center.y + h * 0.3f)
        }
    }
    drawPath(path, color = MascotCyan, style = Stroke(width = 4.2f, cap = StrokeCap.Round))
}

private fun DrawScope.drawAngryEye(center: Offset, w: Float, h: Float, isLeft: Boolean) {
    val path = Path().apply {
        if (isLeft) {
            moveTo(center.x - w * 0.5f, center.y - h * 0.35f)
            lineTo(center.x + w * 0.5f, center.y + h * 0.25f)
        } else {
            moveTo(center.x - w * 0.5f, center.y + h * 0.25f)
            lineTo(center.x + w * 0.5f, center.y - h * 0.35f)
        }
    }
    drawPath(path, color = MascotWarningRed.copy(alpha = 0.5f), style = Stroke(width = 7f, cap = StrokeCap.Round))
    drawPath(path, color = MascotCyan, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
}

private fun DrawScope.drawSereneEye(center: Offset, w: Float) {
    drawLine(
        color = MascotCyan,
        start = Offset(center.x - w * 0.48f, center.y),
        end = Offset(center.x + w * 0.48f, center.y),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawSleepingEyeArc(center: Offset, w: Float, h: Float) {
    val path = Path().apply {
        moveTo(center.x - w * 0.5f, center.y - h * 0.1f)
        quadraticTo(center.x, center.y + h * 0.4f, center.x + w * 0.5f, center.y - h * 0.1f)
    }
    drawPath(path, color = MascotCyan.copy(alpha = 0.7f), style = Stroke(width = 3.5f, cap = StrokeCap.Round))
}

private fun DrawScope.drawStarEye(center: Offset, radius: Float) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius * 1.3f)
        quadraticTo(center.x, center.y, center.x + radius * 1.3f, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius * 1.3f)
        quadraticTo(center.x, center.y, center.x - radius * 1.3f, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius * 1.3f)
        close()
    }
    drawCircle(color = MascotCyan.copy(alpha = 0.4f), radius = radius * 1.5f, center = center)
    drawPath(path, color = MascotCyan, style = Fill)
    drawCircle(color = Color.White, radius = radius * 0.3f, center = center)
}

internal fun DrawScope.drawVisorSpeechWaves(cx: Float, cy: Float, width: Float, wavePhase: Float) {
    val barCount = 5
    val barSpacing = width / (barCount + 1)

    for (i in 1..barCount) {
        val barX = cx - (width * 0.5f) + (i * barSpacing)
        val heightMultiplier = sin(wavePhase + (i * 1.2f))
        val barHeight = 8f + abs(heightMultiplier) * 14f

        drawLine(
            color = MascotCyan,
            start = Offset(barX, cy - barHeight * 0.5f),
            end = Offset(barX, cy + barHeight * 0.5f),
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
    }
}
