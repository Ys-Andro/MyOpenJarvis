package com.example.jarvisai.presentation.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.presentation.models.ModelsUiState
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary

@Composable
fun NvidiaAiSettingsSection(
    uiState: ModelsUiState,
    onSaveNvidiaApiKey: (String) -> Unit,
    onDeleteNvidiaApiKey: () -> Unit,
    onVerifyApiKey: (String, String) -> Unit,
    onClearValidation: () -> Unit = {},
    onSelectModel: (String) -> Unit = {},
    onToggleFallback: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentKey = uiState.providerApiKeys["nvidia"] ?: ""
    val connectionState = uiState.providerConnectionStates["nvidia"]
    var keyInput by remember(currentKey) { mutableStateOf(currentKey) }
    var isPasswordVisible by remember { mutableStateOf(false) }

    val nvidiaCatalog = remember {
        ModelRegistry.ALL_MODELS.filter { it.provider == ModelProvider.NVIDIA }
    }
    val reasoningModels = remember(nvidiaCatalog) {
        nvidiaCatalog.filter { !it.supportsImages && it.generationCapabilities.supportsReasoning }
            .map { it.id to "${it.name} (${it.id})" }
    }
    val fastModels = remember(nvidiaCatalog) {
        nvidiaCatalog.filter { !it.supportsImages && !it.generationCapabilities.supportsReasoning }
            .map { it.id to "${it.name} (${it.id})" }
    }
    val visionModels = remember(nvidiaCatalog) {
        nvidiaCatalog.filter { it.supportsImages }
            .map { it.id to "${it.name} (${it.id})" }
    }

    val activeNvidiaModel = remember(uiState.selectedGeminiModel, nvidiaCatalog) {
        nvidiaCatalog.firstOrNull { it.id == uiState.selectedGeminiModel }
    }

    var reasoningExpanded by remember { mutableStateOf(false) }
    var fastExpanded by remember { mutableStateOf(false) }
    var visionExpanded by remember { mutableStateOf(false) }

    val nvidiaBrandColor = Color(0xFF76B900)
    val (badgeLabel, badgeColor) = resolveBadgeAppearance(
        connectionState = connectionState,
        hasSavedKey = currentKey.isNotBlank(),
        hasCustomEndpoint = false,
        isCustomProvider = false
    )

    Column(modifier = modifier.fillMaxWidth()) {
        // Section Header Info
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(JarvisSurfaceElevated)
                .border(1.dp, JarvisBorder, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "NVIDIA AI (NIM) & NEMOTRON",
                        color = nvidiaBrandColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Surface(
                        color = badgeColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = badgeLabel,
                            color = badgeColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "Aceleración NVIDIA NIM para razonamiento Nemotron, baja latencia y visión multimodal. Nunca sustituye silenciosamente a otros proveedores.",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // API Key Input
        Text(
            text = "LLAVE API DE NVIDIA (NVIDIA_API_KEY)",
            color = JarvisTextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
            value = keyInput,
            onValueChange = {
                keyInput = it
                onClearValidation()
            },
            placeholder = {
                Text(
                    text = "nvapi-...",
                    color = JarvisTextSecondary.copy(alpha = 0.4f),
                    fontSize = 12.sp
                )
            },
            singleLine = true,
            visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (keyInput.isNotEmpty()) {
                        IconButton(onClick = {
                            keyInput = ""
                            onClearValidation()
                        }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Limpiar",
                                tint = JarvisTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                        Icon(
                            imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Ver clave",
                            tint = nvidiaBrandColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = nvidiaBrandColor,
                unfocusedBorderColor = JarvisBorder,
                focusedTextColor = JarvisTextPrimary,
                unfocusedTextColor = JarvisTextPrimary,
                focusedContainerColor = JarvisSurfaceVariant,
                unfocusedContainerColor = JarvisSurfaceVariant
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("nvidia_api_key_input")
        )

        val isValidating = connectionState?.isValidating == true
        val lastValidation = connectionState?.lastValidation

        AnimatedVisibility(visible = isValidating || lastValidation != null) {
            if (isValidating) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = JarvisAccentCyan
                    )
                    Text(
                        text = "Verificando clave y acceso a modelos en NVIDIA NIM...",
                        color = JarvisAccentCyan,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else if (lastValidation != null) {
                val (statusIcon, statusColor) = resolveStatusVisuals(lastValidation.status)
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = lastValidation.status.displayLabel,
                        tint = statusColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${lastValidation.status.displayLabel}: ${lastValidation.message}",
                        color = statusColor,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onVerifyApiKey("nvidia", keyInput) },
                enabled = !isValidating,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, JarvisBorder),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("verify_nvidia_key_button")
            ) {
                if (isValidating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = nvidiaBrandColor
                    )
                } else {
                    Text(
                        text = "VERIFICAR",
                        color = nvidiaBrandColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Button(
                onClick = { onSaveNvidiaApiKey(keyInput.trim()) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = nvidiaBrandColor),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("save_nvidia_key_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        tint = Color(0xFF030712),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (currentKey.isNotBlank()) "MODIFICAR" else "GUARDAR",
                        color = Color(0xFF030712),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            if (currentKey.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        keyInput = ""
                        onDeleteNvidiaApiKey()
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, JarvisAccentRed.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisAccentRed),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_nvidia_key_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar clave NVIDIA",
                        tint = JarvisAccentRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Synced Controlled Fallback Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(JarvisSurfaceElevated)
                .border(1.dp, JarvisBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Respaldo Controlado entre Proveedores",
                    color = JarvisTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Solo cambia a un proveedor alternativo si el modelo elegido falla o no soporta la modalidad, informándote en el chat",
                    color = JarvisTextSecondary,
                    fontSize = 10.sp
                )
            }
            Switch(
                checked = uiState.fallbackEnabled,
                onCheckedChange = onToggleFallback,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = nvidiaBrandColor,
                    checkedTrackColor = nvidiaBrandColor.copy(alpha = 0.35f)
                ),
                modifier = Modifier.testTag("nvidia_auto_routing_switch")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ACTIVAR MODELO NVIDIA NIM",
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Surface(
                color = if (activeNvidiaModel != null) nvidiaBrandColor.copy(alpha = 0.16f) else JarvisSurfaceVariant,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.5.dp, if (activeNvidiaModel != null) nvidiaBrandColor else JarvisBorder)
            ) {
                Text(
                    text = activeNvidiaModel?.name ?: "Otro proveedor activo",
                    color = if (activeNvidiaModel != null) nvidiaBrandColor else JarvisTextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (reasoningModels.isNotEmpty()) {
            ModelDropdownSelector(
                label = "Razonamiento Profundo (Solo texto)",
                selectedModelName = reasoningModels.firstOrNull { it.first == uiState.selectedGeminiModel }?.second
                    ?: "Elegir modelo de razonamiento...",
                expanded = reasoningExpanded,
                onExpandChange = { reasoningExpanded = it },
                models = reasoningModels,
                onSelect = { id ->
                    reasoningExpanded = false
                    onSelectModel(id)
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (fastModels.isNotEmpty()) {
            ModelDropdownSelector(
                label = "Baja Latencia / Lightning (Solo texto)",
                selectedModelName = fastModels.firstOrNull { it.first == uiState.selectedGeminiModel }?.second
                    ?: "Elegir modelo rápido...",
                expanded = fastExpanded,
                onExpandChange = { fastExpanded = it },
                models = fastModels,
                onSelect = { id ->
                    fastExpanded = false
                    onSelectModel(id)
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (visionModels.isNotEmpty()) {
            ModelDropdownSelector(
                label = "Visión Multimodal (Texto e Imágenes)",
                selectedModelName = visionModels.firstOrNull { it.first == uiState.selectedGeminiModel }?.second
                    ?: "Elegir modelo multimodal...",
                expanded = visionExpanded,
                onExpandChange = { visionExpanded = it },
                models = visionModels,
                onSelect = { id ->
                    visionExpanded = false
                    onSelectModel(id)
                }
            )
        }
    }
}

@Composable
private fun ModelDropdownSelector(
    label: String,
    selectedModelName: String,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    models: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = JarvisTextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(JarvisSurfaceVariant)
                .border(1.dp, JarvisBorder, RoundedCornerShape(8.dp))
                .clickable { onExpandChange(!expanded) }
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedModelName,
                    color = JarvisTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = JarvisPrimary
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandChange(false) },
                modifier = Modifier.background(JarvisSurface)
            ) {
                models.forEach { (id, name) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = name,
                                color = JarvisTextPrimary,
                                fontSize = 11.sp
                            )
                        },
                        onClick = { onSelect(id) }
                    )
                }
            }
        }
    }
}
