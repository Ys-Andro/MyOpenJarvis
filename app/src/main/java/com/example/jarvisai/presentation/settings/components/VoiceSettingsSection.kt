package com.example.jarvisai.presentation.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.presentation.components.JarvisPrimaryButton
import com.example.jarvisai.presentation.components.JarvisSectionLabel
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.jarvisSliderColors
import com.example.jarvisai.presentation.components.jarvisSwitchColors
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisMonoFont
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary
import kotlin.math.abs

data class VoiceOption(
    val id: String,
    val title: String,
    val tag: String,
    val description: String
)

val VOICE_OPTIONS = listOf(
    VoiceOption(
        id = "",
        title = "Voz del sistema",
        tag = "Predet.",
        description = "Utiliza la voz configurada en tu dispositivo."
    ),
    VoiceOption(
        id = "es-es-x-eee#male_1-local",
        title = "Español (Masculina)",
        tag = "ES",
        description = "Pronunciación en español para las respuestas."
    ),
    VoiceOption(
        id = "en-gb-x-rjs#male_1-local",
        title = "Inglés (Británica)",
        tag = "UK",
        description = "Acento británico clásico."
    ),
    VoiceOption(
        id = "en-us-x-sfg#male_1-local",
        title = "Inglés (Norteamericana)",
        tag = "US",
        description = "Tono claro y directo."
    )
)

data class VoiceTonePreset(
    val label: String,
    val pitch: Float,
    val speed: Float
)

val VOICE_PRESETS = listOf(
    VoiceTonePreset("Grave", 0.82f, 1.0f),
    VoiceTonePreset("Natural", 1.0f, 1.0f),
    VoiceTonePreset("Rápida", 0.90f, 1.25f),
    VoiceTonePreset("Pausada", 0.75f, 0.90f)
)

@Composable
fun VoiceSettingsSection(
    settings: GenerationSettings,
    onUpdateAutoTts: (Boolean) -> Unit,
    onUpdateVoiceName: (String) -> Unit,
    onUpdateSpeed: (Float) -> Unit,
    onUpdatePitch: (Float) -> Unit,
    onTestVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
    ) {
        // Auto TTS toggle
        Surface(
            shape = RoundedCornerShape(JarvisRadii.sm),
            color = JarvisSurfaceElevated,
            border = BorderStroke(JarvisSizes.border, JarvisBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lectura en voz alta",
                        style = MaterialTheme.typography.titleSmall,
                        color = JarvisTextPrimary
                    )
                    Text(
                        text = "Reproduce automáticamente cada respuesta al terminar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )
                }
                Switch(
                    checked = settings.autoTts,
                    onCheckedChange = onUpdateAutoTts,
                    colors = jarvisSwitchColors(),
                    modifier = Modifier.testTag("auto_tts_switch")
                )
            }
        }

        // Tone presets
        JarvisSectionLabel(title = "Tonos rápidos")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
        ) {
            VOICE_PRESETS.forEach { preset ->
                val isSelected = abs(settings.ttsPitch - preset.pitch) < 0.04f &&
                    abs(settings.ttsSpeed - preset.speed) < 0.06f

                Surface(
                    onClick = {
                        onUpdatePitch(preset.pitch)
                        onUpdateSpeed(preset.speed)
                    },
                    shape = RoundedCornerShape(JarvisRadii.sm),
                    color = if (isSelected) JarvisPrimary.copy(alpha = 0.14f) else JarvisSurfaceElevated,
                    border = BorderStroke(
                        JarvisSizes.border,
                        if (isSelected) JarvisPrimary else JarvisBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = JarvisSizes.minTouchTarget)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) JarvisPrimary else JarvisTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Voice selection
        JarvisSectionLabel(title = "Voces disponibles")
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)) {
            VOICE_OPTIONS.forEach { voice ->
                val isSelected = settings.androidVoiceName == voice.id
                Surface(
                    onClick = { onUpdateVoiceName(voice.id) },
                    shape = RoundedCornerShape(JarvisRadii.sm),
                    color = if (isSelected) JarvisPrimary.copy(alpha = 0.1f) else JarvisSurfaceElevated,
                    border = BorderStroke(
                        if (isSelected) JarvisSizes.borderActive else JarvisSizes.border,
                        if (isSelected) JarvisPrimary else JarvisBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                            ) {
                                Text(
                                    text = voice.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) JarvisPrimary else JarvisTextPrimary
                                )
                                Text(
                                    text = voice.tag,
                                    fontFamily = JarvisMonoFont,
                                    fontSize = 10.sp,
                                    color = JarvisTextTertiary
                                )
                            }
                            Text(
                                text = voice.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisTextSecondary
                            )
                        }
                        if (isSelected) {
                            JarvisStatusPill(text = "Activa", color = JarvisAccentGreen)
                        }
                    }
                }
            }
        }

        // Pitch & speed sliders
        Surface(
            shape = RoundedCornerShape(JarvisRadii.sm),
            color = JarvisSurfaceElevated,
            border = BorderStroke(JarvisSizes.border, JarvisBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(JarvisSpacing.md),
                verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tono",
                        style = MaterialTheme.typography.titleSmall,
                        color = JarvisTextPrimary
                    )
                    Text(
                        text = String.format("%.2fx", settings.ttsPitch),
                        fontFamily = JarvisMonoFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = JarvisPrimary
                    )
                }
                Slider(
                    value = settings.ttsPitch,
                    onValueChange = onUpdatePitch,
                    valueRange = 0.5f..1.5f,
                    steps = 10,
                    colors = jarvisSliderColors()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Velocidad",
                        style = MaterialTheme.typography.titleSmall,
                        color = JarvisTextPrimary
                    )
                    Text(
                        text = String.format("%.2fx", settings.ttsSpeed),
                        fontFamily = JarvisMonoFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = JarvisPrimary
                    )
                }
                Slider(
                    value = settings.ttsSpeed,
                    onValueChange = onUpdateSpeed,
                    valueRange = 0.5f..2.0f,
                    steps = 15,
                    colors = jarvisSliderColors()
                )
            }
        }

        JarvisPrimaryButton(
            text = "Probar voz",
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            onClick = onTestVoice,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("test_voice_button")
        )
    }
}
