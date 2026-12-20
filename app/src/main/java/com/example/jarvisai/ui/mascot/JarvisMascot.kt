package com.example.jarvisai.ui.mascot

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Official Jarvis 3.0 Mascot Palette (shared across mascot renderers)
internal val MascotCyan = Color(0xFF00E5FF)
internal val MascotBlue = Color(0xFF0091FF)
internal val MascotSilver = Color(0xFFE6F1FF)
internal val MascotSilverDark = Color(0xFFC0D2E8)
internal val MascotBlack = Color(0xFF0A0F14)
internal val MascotJointGray = Color(0xFF2A2F3A)
internal val MascotWarningRed = Color(0xFFFF3D57)
internal val MascotSuccessGreen = Color(0xFF00E676)

/**
 * JARVIS 3.0 Official Visual Mascot Component.
 * Layered procedural vector rendering with natural animations;
 * facial expressions and holographic overlays live in dedicated renderer files.
 */
@Composable
fun JarvisMascot(
    state: MascotState = MascotState.IDLE,
    expression: MascotExpression = MascotExpression.SERENO,
    size: Dp = 220.dp,
    audioAmplitude: Float = 0f,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val smoothAmplitude by animateFloatAsState(
        targetValue = audioAmplitude.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
        label = "mascot_amplitude"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_mascot_anim")

    val breathProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(if (state == MascotState.SLEEPING) 4000 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "breath_progress"
    )

    val blinkPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "blink_phase"
    )
    val isBlinking = (blinkPhase > 0.94f) && (state != MascotState.SLEEPING) && (expression != MascotExpression.DORMIDO)

    val haloRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_rotation"
    )

    val speechWave by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "speech_wave"
    )

    val actionPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "action_pulse"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val breathOffset = sin(breathProgress) * (h * 0.018f)

            val headTiltDegrees = when (expression) {
                MascotExpression.CURIOSO -> 7.5f
                MascotExpression.PENSANDO -> -5f
                MascotExpression.FELIZ -> 3.5f
                MascotExpression.SORPRENDIDO -> -3f
                MascotExpression.TRISTE -> -4f
                MascotExpression.DORMIDO -> 6f
                else -> if (state == MascotState.THINKING) -4.5f else 0f
            }

            drawMascotGroundShadow(w, h, breathOffset, state)
            drawMascotLegs(w, h, breathOffset)
            drawMascotTorso(w, h, breathOffset)
            drawMascotArms(w, h, breathOffset, state, expression, speechWave)
            drawMascotHeadAndFace(
                w = w,
                h = h,
                breathOffset = breathOffset,
                tiltDegrees = headTiltDegrees,
                state = state,
                expression = expression,
                isBlinking = isBlinking,
                amplitude = smoothAmplitude,
                haloRotation = haloRotation,
                speechWave = speechWave
            )
            drawMascotStateOverlays(
                w = w,
                h = h,
                breathOffset = breathOffset,
                state = state,
                expression = expression,
                breathProgress = breathProgress,
                actionPulse = actionPulse
            )
        }
    }
}

private fun DrawScope.drawMascotGroundShadow(w: Float, h: Float, breathOffset: Float, state: MascotState) {
    val shadowY = h * 0.94f
    val shadowWidth = w * 0.52f * (1f - (breathOffset / (h * 0.2f)))
    val shadowHeight = h * 0.075f

    val auraColor = when (state) {
        MascotState.LIVE, MascotState.SPEAKING -> MascotCyan.copy(alpha = 0.35f)
        MascotState.LISTENING -> MascotCyan.copy(alpha = 0.45f)
        MascotState.THINKING -> MascotBlue.copy(alpha = 0.35f)
        MascotState.EXECUTING_ACTION -> MascotCyan.copy(alpha = 0.5f)
        MascotState.ERROR -> MascotWarningRed.copy(alpha = 0.3f)
        MascotState.SUCCESS -> MascotSuccessGreen.copy(alpha = 0.45f)
        MascotState.SLEEPING -> MascotCyan.copy(alpha = 0.12f)
        else -> MascotCyan.copy(alpha = 0.22f)
    }

    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(auraColor, Color.Transparent),
            center = Offset(w * 0.5f, shadowY),
            radius = shadowWidth * 0.85f
        ),
        topLeft = Offset(w * 0.5f - shadowWidth * 0.65f, shadowY - shadowHeight * 0.5f),
        size = Size(shadowWidth * 1.3f, shadowHeight * 1.6f)
    )

    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x99000000), Color.Transparent),
            center = Offset(w * 0.5f, shadowY),
            radius = shadowWidth * 0.5f
        ),
        topLeft = Offset(w * 0.5f - shadowWidth * 0.5f, shadowY - shadowHeight * 0.45f),
        size = Size(shadowWidth, shadowHeight * 0.9f)
    )
}

private fun DrawScope.drawMascotLegs(w: Float, h: Float, breathOffset: Float) {
    val leftLegX = w * 0.41f
    val rightLegX = w * 0.59f
    val legY = h * 0.81f + (breathOffset * 0.3f)
    val footWidth = w * 0.125f
    val footHeight = h * 0.08f

    listOf(leftLegX, rightLegX).forEach { cx ->
        drawRoundRect(
            color = MascotJointGray,
            topLeft = Offset(cx - footWidth * 0.35f, legY - h * 0.02f),
            size = Size(footWidth * 0.7f, h * 0.04f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(MascotSilver, MascotSilverDark),
                startY = legY,
                endY = legY + footHeight
            ),
            topLeft = Offset(cx - footWidth * 0.5f, legY),
            size = Size(footWidth, footHeight),
            cornerRadius = CornerRadius(footWidth * 0.45f, footWidth * 0.45f)
        )
        drawRoundRect(
            color = MascotCyan.copy(alpha = 0.7f),
            topLeft = Offset(cx - footWidth * 0.42f, legY + footHeight * 0.75f),
            size = Size(footWidth * 0.84f, footHeight * 0.18f),
            cornerRadius = CornerRadius(2f, 2f)
        )
    }
}

private fun DrawScope.drawMascotTorso(w: Float, h: Float, breathOffset: Float) {
    val torsoCenterX = w * 0.5f
    val torsoTopY = h * 0.58f + breathOffset
    val torsoWidth = w * 0.34f
    val torsoHeight = h * 0.25f

    drawRoundRect(
        color = MascotJointGray,
        topLeft = Offset(torsoCenterX - torsoWidth * 0.22f, torsoTopY - h * 0.035f),
        size = Size(torsoWidth * 0.44f, h * 0.055f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(MascotSilver, Color(0xFFD6E4F0), MascotSilverDark),
            startY = torsoTopY,
            endY = torsoTopY + torsoHeight
        ),
        topLeft = Offset(torsoCenterX - torsoWidth * 0.5f, torsoTopY),
        size = Size(torsoWidth, torsoHeight),
        cornerRadius = CornerRadius(torsoWidth * 0.38f, torsoWidth * 0.38f)
    )

    val sideCutWidth = torsoWidth * 0.12f
    listOf(torsoCenterX - torsoWidth * 0.44f, torsoCenterX + torsoWidth * 0.32f).forEach { cutX ->
        drawRoundRect(
            color = MascotJointGray.copy(alpha = 0.5f),
            topLeft = Offset(cutX, torsoTopY + torsoHeight * 0.22f),
            size = Size(sideCutWidth, torsoHeight * 0.5f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }

    val emblemCenterY = torsoTopY + torsoHeight * 0.38f
    val emblemRadius = torsoWidth * 0.16f

    drawCircle(color = MascotBlack, radius = emblemRadius, center = Offset(torsoCenterX, emblemCenterY))
    drawCircle(color = MascotCyan.copy(alpha = 0.35f), radius = emblemRadius * 1.35f, center = Offset(torsoCenterX, emblemCenterY))

    val emblemPath = Path().apply {
        moveTo(torsoCenterX, emblemCenterY - emblemRadius * 0.65f)
        lineTo(torsoCenterX + emblemRadius * 0.6f, emblemCenterY + emblemRadius * 0.5f)
        lineTo(torsoCenterX - emblemRadius * 0.6f, emblemCenterY + emblemRadius * 0.5f)
        close()
    }
    drawPath(path = emblemPath, color = MascotCyan, style = Stroke(width = 2.5f))
    drawCircle(color = Color.White, radius = emblemRadius * 0.25f, center = Offset(torsoCenterX, emblemCenterY + emblemRadius * 0.05f))

    drawRoundRect(
        color = MascotBlack.copy(alpha = 0.85f),
        topLeft = Offset(torsoCenterX - torsoWidth * 0.38f, torsoTopY + torsoHeight * 0.82f),
        size = Size(torsoWidth * 0.76f, torsoHeight * 0.12f),
        cornerRadius = CornerRadius(3f, 3f)
    )
}

private fun DrawScope.drawMascotArms(
    w: Float,
    h: Float,
    breathOffset: Float,
    state: MascotState,
    expression: MascotExpression,
    speechWave: Float
) {
    val torsoY = h * 0.58f + breathOffset
    val leftShoulderX = w * 0.33f
    val rightShoulderX = w * 0.67f
    val armWidth = w * 0.09f
    val armLength = h * 0.17f

    when {
        expression == MascotExpression.EMOCIONADO || expression == MascotExpression.SORPRENDIDO || state == MascotState.SUCCESS -> {
            drawArmCapsule(leftShoulderX, torsoY, armWidth, armLength, angleDeg = -135f, withCuff = false)
            drawArmCapsule(rightShoulderX, torsoY, armWidth, armLength, angleDeg = 135f, withCuff = false)
        }
        expression == MascotExpression.PENSANDO || state == MascotState.THINKING -> {
            drawArmCapsule(leftShoulderX, torsoY, armWidth, armLength, angleDeg = 15f, withCuff = true)
            drawArmCapsule(rightShoulderX, torsoY, armWidth, armLength * 0.88f, angleDeg = -70f, withCuff = false)
        }
        state == MascotState.EXECUTING_ACTION -> {
            drawArmCapsule(leftShoulderX, torsoY, armWidth, armLength * 0.85f, angleDeg = 45f, withCuff = false)
            drawArmCapsule(rightShoulderX, torsoY, armWidth, armLength * 0.85f, angleDeg = -45f, withCuff = false)
        }
        state == MascotState.SPEAKING -> {
            val leftSway = sin(speechWave) * 12f
            val rightSway = cos(speechWave) * 14f
            drawArmCapsule(leftShoulderX, torsoY, armWidth, armLength, angleDeg = 20f + leftSway, withCuff = true)
            drawArmCapsule(rightShoulderX, torsoY, armWidth, armLength, angleDeg = -22f - rightSway, withCuff = true)
        }
        expression == MascotExpression.CURIOSO -> {
            drawArmCapsule(leftShoulderX, torsoY, armWidth, armLength, angleDeg = 12f, withCuff = true)
            drawArmCapsule(rightShoulderX, torsoY, armWidth, armLength, angleDeg = -42f, withCuff = true)
        }
        else -> {
            drawArmCapsule(leftShoulderX, torsoY, armWidth, armLength, angleDeg = 15f, withCuff = true)
            drawArmCapsule(rightShoulderX, torsoY, armWidth, armLength, angleDeg = -15f, withCuff = true)
        }
    }
}

private fun DrawScope.drawArmCapsule(
    shoulderX: Float,
    shoulderY: Float,
    armW: Float,
    armL: Float,
    angleDeg: Float,
    withCuff: Boolean
) {
    rotate(angleDeg, pivot = Offset(shoulderX, shoulderY)) {
        drawCircle(color = MascotJointGray, radius = armW * 0.55f, center = Offset(shoulderX, shoulderY))
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(MascotSilver, MascotSilverDark), startY = shoulderY, endY = shoulderY + armL),
            topLeft = Offset(shoulderX - armW * 0.5f, shoulderY),
            size = Size(armW, armL),
            cornerRadius = CornerRadius(armW * 0.45f, armW * 0.45f)
        )
        val handY = shoulderY + armL
        if (withCuff) {
            drawCircle(color = MascotJointGray, radius = armW * 0.52f, center = Offset(shoulderX, handY))
            drawCircle(color = MascotSilver, radius = armW * 0.5f, center = Offset(shoulderX, handY + armW * 0.2f))
        } else {
            drawCircle(color = MascotSilver, radius = armW * 0.52f, center = Offset(shoulderX, handY))
        }
    }
}

private fun DrawScope.drawMascotHeadAndFace(
    w: Float,
    h: Float,
    breathOffset: Float,
    tiltDegrees: Float,
    state: MascotState,
    expression: MascotExpression,
    isBlinking: Boolean,
    amplitude: Float,
    haloRotation: Float,
    speechWave: Float
) {
    val headCenterX = w * 0.5f
    val headCenterY = h * 0.36f + breathOffset
    val headWidth = w * 0.64f
    val headHeight = h * 0.44f

    rotate(tiltDegrees, pivot = Offset(headCenterX, headCenterY)) {
        val headGlowColor = when (state) {
            MascotState.LIVE, MascotState.SPEAKING -> MascotCyan.copy(alpha = 0.28f)
            MascotState.LISTENING -> MascotCyan.copy(alpha = 0.38f + amplitude * 0.3f)
            MascotState.THINKING -> MascotBlue.copy(alpha = 0.32f)
            MascotState.EXECUTING_ACTION -> MascotCyan.copy(alpha = 0.4f)
            MascotState.ERROR -> MascotWarningRed.copy(alpha = 0.25f)
            MascotState.SUCCESS -> MascotSuccessGreen.copy(alpha = 0.35f)
            else -> MascotCyan.copy(alpha = 0.15f)
        }

        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(headGlowColor, Color.Transparent),
                center = Offset(headCenterX, headCenterY),
                radius = headWidth * 0.72f
            ),
            topLeft = Offset(headCenterX - headWidth * 0.65f, headCenterY - headHeight * 0.65f),
            size = Size(headWidth * 1.3f, headHeight * 1.3f)
        )

        if (state == MascotState.THINKING || expression == MascotExpression.PENSANDO) {
            drawThinkingHalo(headCenterX, headCenterY - headHeight * 0.52f, headWidth * 0.45f, haloRotation)
        }

        val earOffset = headWidth * 0.48f
        val earRadius = headHeight * 0.24f
        drawMascotEarmuffs(
            leftX = headCenterX - earOffset,
            rightX = headCenterX + earOffset,
            y = headCenterY,
            radius = earRadius,
            state = state,
            amplitude = amplitude
        )

        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFFFFF), MascotSilver, MascotSilverDark),
                startY = headCenterY - headHeight * 0.5f,
                endY = headCenterY + headHeight * 0.5f
            ),
            topLeft = Offset(headCenterX - headWidth * 0.5f, headCenterY - headHeight * 0.5f),
            size = Size(headWidth, headHeight),
            cornerRadius = CornerRadius(headWidth * 0.46f, headHeight * 0.48f)
        )

        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.7f), Color.Transparent),
                startY = headCenterY - headHeight * 0.46f,
                endY = headCenterY - headHeight * 0.2f
            ),
            topLeft = Offset(headCenterX - headWidth * 0.28f, headCenterY - headHeight * 0.48f),
            size = Size(headWidth * 0.56f, headHeight * 0.22f)
        )

        val badgeY = headCenterY - headHeight * 0.38f
        val badgeSize = headWidth * 0.055f
        val badgePath = Path().apply {
            moveTo(headCenterX, badgeY - badgeSize)
            lineTo(headCenterX + badgeSize * 0.85f, badgeY + badgeSize * 0.6f)
            lineTo(headCenterX - badgeSize * 0.85f, badgeY + badgeSize * 0.6f)
            close()
        }
        drawPath(badgePath, color = MascotCyan, style = Fill)

        val visorWidth = headWidth * 0.76f
        val visorHeight = headHeight * 0.68f
        val visorTop = headCenterY - visorHeight * 0.46f
        val visorLeft = headCenterX - visorWidth * 0.5f

        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0F1824), MascotBlack, Color(0xFF070B10)),
                startY = visorTop,
                endY = visorTop + visorHeight
            ),
            topLeft = Offset(visorLeft, visorTop),
            size = Size(visorWidth, visorHeight),
            cornerRadius = CornerRadius(visorWidth * 0.38f, visorHeight * 0.44f)
        )
        drawRoundRect(
            color = MascotCyan.copy(alpha = 0.25f),
            topLeft = Offset(visorLeft, visorTop),
            size = Size(visorWidth, visorHeight),
            cornerRadius = CornerRadius(visorWidth * 0.38f, visorHeight * 0.44f),
            style = Stroke(width = 1.5f)
        )

        val glassArcPath = Path().apply {
            moveTo(visorLeft + visorWidth * 0.15f, visorTop + visorHeight * 0.12f)
            quadraticTo(
                headCenterX, visorTop + visorHeight * 0.08f,
                visorLeft + visorWidth * 0.85f, visorTop + visorHeight * 0.12f
            )
        }
        drawPath(glassArcPath, color = Color.White.copy(alpha = 0.25f), style = Stroke(width = 2.5f, cap = StrokeCap.Round))

        drawMascotEyes(
            centerX = headCenterX,
            centerY = headCenterY + headHeight * 0.02f,
            visorW = visorWidth,
            visorH = visorHeight,
            expression = expression,
            isBlinking = isBlinking
        )

        if (state == MascotState.SPEAKING) {
            drawVisorSpeechWaves(headCenterX, headCenterY + visorHeight * 0.3f, visorWidth * 0.36f, speechWave)
        }
    }
}
