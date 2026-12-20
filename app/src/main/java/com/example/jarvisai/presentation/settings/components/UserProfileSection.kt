package com.example.jarvisai.presentation.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.AddressingStyle
import com.example.jarvisai.domain.model.PersonalityTone
import com.example.jarvisai.domain.model.UserProfile
import com.example.jarvisai.presentation.components.JarvisCard
import com.example.jarvisai.presentation.components.JarvisIconBadge
import com.example.jarvisai.presentation.components.JarvisInfoBanner
import com.example.jarvisai.presentation.components.JarvisOutlinedButton
import com.example.jarvisai.presentation.components.JarvisPrimaryButton
import com.example.jarvisai.presentation.components.JarvisSectionLabel
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.jarvisOutlinedFieldColors
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisBackground
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisBorderGlow
import com.example.jarvisai.ui.theme.JarvisBorderSubtle
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProfileSection(
    userProfile: UserProfile,
    onSaveProfile: (UserProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember(userProfile.name) { mutableStateOf(userProfile.name) }
    var nickname by remember(userProfile.nickname) { mutableStateOf(userProfile.nickname) }
    var selectedAddressingStyle by remember(userProfile.addressingStyle) { mutableStateOf(userProfile.addressingStyle) }
    var selectedTone by remember(userProfile.personalityTone) { mutableStateOf(userProfile.personalityTone) }
    var profession by remember(userProfile.profession) { mutableStateOf(userProfile.profession) }
    var interests by remember(userProfile.interests) { mutableStateOf(userProfile.interests) }
    var currentGoals by remember(userProfile.currentGoals) { mutableStateOf(userProfile.currentGoals) }
    var keyFacts by remember(userProfile.keyFacts) { mutableStateOf(userProfile.keyFacts) }
    var customInstructions by remember(userProfile.customInstructions) { mutableStateOf(userProfile.customInstructions) }

    var hasSavedFeedback by remember { mutableStateOf(false) }

    val liveProfile = remember(
        name,
        nickname,
        selectedAddressingStyle,
        selectedTone,
        profession,
        interests,
        currentGoals,
        keyFacts,
        customInstructions
    ) {
        UserProfile(
            name = name,
            nickname = nickname,
            addressingStyle = selectedAddressingStyle,
            personalityTone = selectedTone,
            profession = profession,
            interests = interests,
            currentGoals = currentGoals,
            keyFacts = keyFacts,
            customInstructions = customInstructions
        )
    }

    val fieldShape = RoundedCornerShape(JarvisRadii.sm)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = JarvisSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.lg)
    ) {
        // Overview header + status pill
        JarvisCard(
            containerColor = JarvisSurfaceElevated,
            borderColor = JarvisPrimary.copy(alpha = 0.25f),
            contentPadding = PaddingValues(JarvisSpacing.md)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
            ) {
                JarvisIconBadge(
                    icon = Icons.Default.Person,
                    tint = JarvisPrimary,
                    size = JarvisSizes.iconContainerMd,
                    iconSize = JarvisSizes.iconMd
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                    ) {
                        Text(
                            text = "Perfil personal",
                            style = MaterialTheme.typography.titleSmall,
                            color = JarvisTextPrimary
                        )
                        JarvisStatusPill(
                            text = if (liveProfile.isConfigured) "Configurado" else "Básico",
                            color = if (liveProfile.isConfigured) JarvisAccentGreen else JarvisAccentOrange,
                            showDot = true
                        )
                    }
                    Text(
                        text = "Define cómo debe llamarte Jarvis, su tono y el contexto personal que tendrá presente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )
                }
            }
        }

        // Live greeting preview
        JarvisCard(
            containerColor = JarvisSurfaceElevated,
            borderColor = JarvisBorderGlow.copy(alpha = 0.55f),
            contentPadding = PaddingValues(JarvisSpacing.md)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = JarvisAccentGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Vista previa del saludo",
                        style = MaterialTheme.typography.labelLarge,
                        color = JarvisAccentGold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(JarvisRadii.sm),
                    color = JarvisBackground.copy(alpha = 0.65f),
                    border = BorderStroke(JarvisSizes.borderThin, JarvisBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = liveProfile.getSampleGreeting(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextPrimary,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(JarvisSpacing.md)
                    )
                }
            }
        }

        // 1. Identidad
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
            JarvisSectionLabel(title = "Identidad y vocativo")

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    hasSavedFeedback = false
                },
                label = { Text("Nombre") },
                placeholder = { Text("Ej. Luis, Carlos, Valeria...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_profile_name_input"),
                colors = jarvisOutlinedFieldColors(),
                shape = fieldShape
            )

            OutlinedTextField(
                value = nickname,
                onValueChange = {
                    nickname = it
                    hasSavedFeedback = false
                },
                label = { Text("Apodo o título preferido") },
                placeholder = { Text("Ej. Jefe, Comandante, Ingeniero...") },
                supportingText = {
                    Text("Jarvis usará este trato para saludarte.")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_profile_nickname_input"),
                colors = jarvisOutlinedFieldColors(),
                shape = fieldShape
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                val suggestions = listOf("Señor Stark", "Jefe", "Comandante", "Ingeniero", "Tony", "Maestro")
                suggestions.forEach { suggestion ->
                    val isSelected = nickname.equals(suggestion, ignoreCase = true)
                    Surface(
                        onClick = {
                            nickname = suggestion
                            hasSavedFeedback = false
                        },
                        shape = RoundedCornerShape(JarvisRadii.pill),
                        color = if (isSelected) JarvisPrimary.copy(alpha = 0.18f) else JarvisSurfaceVariant,
                        border = BorderStroke(
                            JarvisSizes.borderThin,
                            if (isSelected) JarvisPrimary else JarvisBorderSubtle
                        ),
                        modifier = Modifier
                            .heightIn(min = JarvisSizes.minTouchTarget)
                            .testTag("nickname_chip_$suggestion")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) JarvisPrimary else JarvisTextSecondary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // 2. Forma de tratamiento
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)) {
            JarvisSectionLabel(title = "Forma de tratamiento")

            AddressingStyle.values().forEach { style ->
                val isSelected = selectedAddressingStyle == style
                SelectableOptionRow(
                    title = style.displayName,
                    description = style.description,
                    isSelected = isSelected,
                    accentColor = JarvisPrimary,
                    onClick = {
                        selectedAddressingStyle = style
                        hasSavedFeedback = false
                    },
                    modifier = Modifier.testTag("addressing_style_${style.id}")
                )
            }
        }

        // 3. Tono y personalidad
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)) {
            JarvisSectionLabel(title = "Tono y personalidad")

            PersonalityTone.values().forEach { tone ->
                val isSelected = selectedTone == tone
                SelectableOptionRow(
                    title = tone.displayName,
                    description = tone.description,
                    isSelected = isSelected,
                    accentColor = JarvisAccentCyan,
                    onClick = {
                        selectedTone = tone
                        hasSavedFeedback = false
                    },
                    modifier = Modifier.testTag("personality_tone_${tone.id}")
                )
            }
        }

        // 4. Contexto profesional y metas
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
            JarvisSectionLabel(title = "Profesión, intereses y metas")

            OutlinedTextField(
                value = profession,
                onValueChange = {
                    profession = it
                    hasSavedFeedback = false
                },
                label = { Text("Profesión u ocupación") },
                placeholder = { Text("Ej. Desarrollador, Estudiante, Ingeniero...") },
                supportingText = {
                    Text("Adapta ejemplos y nivel técnico a tu área.")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_profile_profession_input"),
                colors = jarvisOutlinedFieldColors(),
                shape = fieldShape
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                val profList = listOf("Desarrollador Software", "Estudiante", "Ingeniero", "Diseñador", "Emprendedor", "Médico")
                profList.forEach { prof ->
                    val isSelected = profession.equals(prof, ignoreCase = true)
                    Surface(
                        onClick = {
                            profession = prof
                            hasSavedFeedback = false
                        },
                        shape = RoundedCornerShape(JarvisRadii.pill),
                        color = if (isSelected) JarvisPrimary.copy(alpha = 0.18f) else JarvisSurfaceVariant,
                        border = BorderStroke(
                            JarvisSizes.borderThin,
                            if (isSelected) JarvisPrimary else JarvisBorderSubtle
                        ),
                        modifier = Modifier.heightIn(min = JarvisSizes.minTouchTarget)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = prof,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) JarvisPrimary else JarvisTextSecondary
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = interests,
                onValueChange = {
                    interests = it
                    hasSavedFeedback = false
                },
                label = { Text("Intereses y aficiones") },
                placeholder = { Text("Ej. Robótica, música, ciencia, programación...") },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_profile_interests_input"),
                colors = jarvisOutlinedFieldColors(),
                shape = fieldShape
            )

            OutlinedTextField(
                value = currentGoals,
                onValueChange = {
                    currentGoals = it
                    hasSavedFeedback = false
                },
                label = { Text("Objetivos actuales") },
                placeholder = { Text("Ej. Lanzar mi app Android, aprender Kotlin...") },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_profile_goals_input"),
                colors = jarvisOutlinedFieldColors(),
                shape = fieldShape
            )
        }

        // 5. Datos clave e instrucciones
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
            JarvisSectionLabel(title = "Datos clave e instrucciones")

            OutlinedTextField(
                value = keyFacts,
                onValueChange = {
                    keyFacts = it
                    hasSavedFeedback = false
                },
                label = { Text("Datos que Jarvis debe recordar") },
                placeholder = { Text("Ej. Trabajo en remoto, prefiero ejemplos en Kotlin...") },
                singleLine = false,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_profile_facts_input"),
                colors = jarvisOutlinedFieldColors(),
                shape = fieldShape
            )

            OutlinedTextField(
                value = customInstructions,
                onValueChange = {
                    customInstructions = it
                    hasSavedFeedback = false
                },
                label = { Text("Instrucciones de comportamiento") },
                placeholder = { Text("Ej. Sé conciso, evita rodeos y sugiere mejoras prácticas...") },
                supportingText = {
                    Text("Complementan el prompt del sistema sin sobrescribir tus reglas.")
                },
                singleLine = false,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_profile_custom_instructions_input"),
                colors = jarvisOutlinedFieldColors(),
                shape = fieldShape
            )
        }

        // Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
        ) {
            JarvisPrimaryButton(
                text = "Guardar perfil",
                icon = Icons.Default.Save,
                onClick = {
                    onSaveProfile(liveProfile)
                    hasSavedFeedback = true
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("save_user_profile_button")
            )

            JarvisOutlinedButton(
                text = "Limpiar",
                icon = Icons.Default.CleaningServices,
                accentColor = JarvisTextSecondary,
                onClick = {
                    name = ""
                    nickname = ""
                    selectedAddressingStyle = AddressingStyle.SIR_JARVIS
                    selectedTone = PersonalityTone.LOYAL_BUTLER
                    profession = ""
                    interests = ""
                    currentGoals = ""
                    keyFacts = ""
                    customInstructions = ""
                    hasSavedFeedback = false
                    onSaveProfile(UserProfile())
                },
                modifier = Modifier.testTag("reset_user_profile_button")
            )
        }

        AnimatedVisibility(
            visible = hasSavedFeedback,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            JarvisInfoBanner(
                message = "Perfil guardado. Jarvis adaptará su trato y respuestas de inmediato.",
                accentColor = JarvisAccentGreen,
                icon = Icons.Default.Check,
                onDismiss = { hasSavedFeedback = false }
            )
        }
    }
}

@Composable
private fun SelectableOptionRow(
    title: String,
    description: String,
    isSelected: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(JarvisRadii.sm),
        color = if (isSelected) accentColor.copy(alpha = 0.12f) else JarvisSurfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            JarvisSizes.border,
            if (isSelected) accentColor.copy(alpha = 0.7f) else JarvisBorderSubtle
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = JarvisSizes.minTouchTarget)
            .clip(RoundedCornerShape(JarvisRadii.sm))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        color = if (isSelected) accentColor else JarvisBorder,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isSelected) JarvisTextPrimary else JarvisTextSecondary,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextTertiary,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}
