package com.example.jarvisai.presentation.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.presentation.components.JarvisOutlinedButton
import com.example.jarvisai.presentation.components.JarvisSectionLabel
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.jarvisOutlinedFieldColors
import com.example.jarvisai.presentation.components.jarvisSliderColors
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisMonoFont
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisPrimaryLight
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary
import kotlin.math.abs
import kotlin.math.roundToInt

data class GenerationPreset(
    val title: String,
    val description: String,
    val temp: Float,
    val topP: Float,
    val topK: Int
)

val GENERATION_PRESETS = listOf(
    GenerationPreset(
        title = "Preciso",
        description = "Directo y exacto",
        temp = 0.2f,
        topP = 0.8f,
        topK = 20
    ),
    GenerationPreset(
        title = "Equilibrado",
        description = "Uso diario",
        temp = 0.7f,
        topP = 0.9f,
        topK = 40
    ),
    GenerationPreset(
        title = "Creativo",
        description = "Más variedad",
        temp = 1.15f,
        topP = 0.95f,
        topK = 60
    )
)

@Composable
fun GenerationParamsSection(
    settings: GenerationSettings,
    onUpdateTemperature: (Float) -> Unit,
    onUpdateTopP: (Float) -> Unit,
    onUpdateTopK: (Int) -> Unit,
    onUpdateSystemPrompt: (String) -> Unit,
    onResetSystemPrompt: () -> Unit = { onUpdateSystemPrompt(GenerationSettings.DEFAULT_SYSTEM_PROMPT) },
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
    ) {
        JarvisSectionLabel(title = "Modos de respuesta")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
        ) {
            GENERATION_PRESETS.forEach { preset ->
                val isSelected = abs(settings.temperature - preset.temp) < 0.05f
                Surface(
                    onClick = {
                        onUpdateTemperature(preset.temp)
                        onUpdateTopP(preset.topP)
                        onUpdateTopK(preset.topK)
                    },
                    shape = RoundedCornerShape(JarvisRadii.sm),
                    color = if (isSelected) JarvisPrimary.copy(alpha = 0.14f) else JarvisSurfaceElevated,
                    border = BorderStroke(
                        if (isSelected) JarvisSizes.borderActive else JarvisSizes.border,
                        if (isSelected) JarvisPrimary else JarvisBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = JarvisSizes.minTouchTarget)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = JarvisSpacing.sm, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) JarvisPrimary else JarvisTextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = preset.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextTertiary,
                            fontSize = 10.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        SliderParameterCard(
            title = "Creatividad (Temperatura)",
            valueText = String.format("%.2f", settings.temperature),
            value = settings.temperature,
            valueRange = 0.0f..1.5f,
            steps = 14,
            hint = "Valores bajos dan respuestas más precisas; altos aportan mayor variedad.",
            onValueChange = onUpdateTemperature
        )

        SliderParameterCard(
            title = "Vocabulario (Top-P)",
            valueText = String.format("%.2f", settings.topP),
            value = settings.topP,
            valueRange = 0.1f..1.0f,
            steps = 8,
            hint = "Controla la amplitud de palabras consideradas al responder.",
            onValueChange = onUpdateTopP
        )

        SliderParameterCard(
            title = "Enfoque (Top-K)",
            valueText = "${settings.topK}",
            value = settings.topK.toFloat(),
            valueRange = 1f..100f,
            steps = 98,
            hint = "Limita la selección a las opciones más probables en cada frase.",
            onValueChange = { onUpdateTopK(it.roundToInt()) }
        )

        Spacer(modifier = Modifier.height(JarvisSpacing.xxs))

        // Custom System Instructions (Module B)
        val isCustomPrompt = settings.hasCustomSystemPrompt
        JarvisSectionLabel(
            title = "Instrucciones personalizadas",
            trailing = {
                JarvisStatusPill(
                    text = if (isCustomPrompt) "Personalizada" else "Predeterminada",
                    color = if (isCustomPrompt) JarvisAccentGreen else JarvisTextTertiary
                )
            }
        )

        Text(
            text = "Se integra junto a la identidad del agente, tu perfil y la memoria relevante sin sobrescribirse.",
            style = MaterialTheme.typography.bodySmall,
            color = JarvisTextSecondary
        )

        OutlinedTextField(
            value = settings.systemPrompt,
            onValueChange = onUpdateSystemPrompt,
            minLines = 3,
            maxLines = 6,
            placeholder = {
                Text(
                    text = GenerationSettings.DEFAULT_SYSTEM_PROMPT,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            supportingText = {
                Text(
                    text = "${settings.systemPrompt.length} caracteres",
                    fontFamily = JarvisMonoFont,
                    fontSize = 10.sp,
                    color = JarvisTextTertiary
                )
            },
            colors = jarvisOutlinedFieldColors(),
            shape = RoundedCornerShape(JarvisRadii.sm),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("system_prompt_input")
        )

        if (isCustomPrompt) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onResetSystemPrompt,
                    modifier = Modifier.testTag("reset_system_prompt_button")
                ) {
                    Text(
                        text = "Restablecer instrucción",
                        style = MaterialTheme.typography.labelLarge,
                        color = JarvisPrimaryLight
                    )
                }
            }
        }

        JarvisOutlinedButton(
            text = "Restablecer parámetros",
            icon = Icons.Default.RestartAlt,
            accentColor = JarvisTextPrimary,
            onClick = onResetDefaults,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reset_generation_params_button")
        )
    }
}

@Composable
private fun SliderParameterCard(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    hint: String,
    onValueChange: (Float) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(JarvisRadii.sm),
        color = JarvisSurfaceElevated,
        border = BorderStroke(JarvisSizes.border, JarvisBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(JarvisSpacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = JarvisTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = valueText,
                    fontFamily = JarvisMonoFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = JarvisPrimary
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = JarvisTextSecondary
            )
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                colors = jarvisSliderColors()
            )
        }
    }
}
