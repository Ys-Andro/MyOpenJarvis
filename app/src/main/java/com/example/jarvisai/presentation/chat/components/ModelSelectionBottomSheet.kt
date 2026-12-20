package com.example.jarvisai.presentation.chat.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.presentation.components.JARVIS_PROVIDER_VISUALS
import com.example.jarvisai.presentation.components.JarvisEmptyState
import com.example.jarvisai.presentation.components.JarvisIconBadge
import com.example.jarvisai.presentation.components.JarvisSearchField
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.JarvisSubtleDivider
import com.example.jarvisai.presentation.components.providerVisuals
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectionBottomSheet(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    selectedModelId: String,
    onModelSelected: (String) -> Unit,
    isProviderReady: (ModelProvider) -> Boolean,
    onConfigureKeysClick: () -> Unit,
    discoveredModelsByProvider: Map<ModelProvider, List<String>> = emptyMap(),
    modifier: Modifier = Modifier
) {
    if (!isOpen) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedProviderFilter by remember { mutableStateOf<ModelProvider?>(null) }
    var filterOnlyMultimodal by remember { mutableStateOf(false) }

    val allModels = remember(discoveredModelsByProvider) {
        val base = ModelRegistry.ALL_MODELS
        val knownIds = base.map { it.id }.toSet()
        val dynamic = discoveredModelsByProvider.values.flatten()
            .filter { it.isNotBlank() && it !in knownIds }
            .distinct()
            .mapNotNull { id -> CloudAiModel.findByIdOrNull(id, discoveredModelsByProvider) }
        base + dynamic
    }

    val currentModel = remember(selectedModelId, discoveredModelsByProvider) {
        CloudAiModel.findByIdOrNull(selectedModelId, discoveredModelsByProvider)
    }

    val groupedModels = remember(searchQuery, selectedProviderFilter, filterOnlyMultimodal, allModels) {
        val filtered = allModels.filter { model ->
            val matchesProvider = selectedProviderFilter == null || model.provider == selectedProviderFilter
            val matchesVision = !filterOnlyMultimodal || model.modalities.supportsImages
            val matchesSearch = searchQuery.isBlank() ||
                model.id.contains(searchQuery, ignoreCase = true) ||
                model.name.contains(searchQuery, ignoreCase = true) ||
                model.provider.displayName.contains(searchQuery, ignoreCase = true) ||
                model.description.contains(searchQuery, ignoreCase = true)
            matchesProvider && matchesVision && matchesSearch
        }
        JARVIS_PROVIDER_VISUALS.mapNotNull { meta ->
            val items = filtered.filter { it.provider == meta.provider }
            if (items.isEmpty()) null else meta.provider to items
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = JarvisSurfaceElevated,
        scrimColor = Color.Black.copy(alpha = 0.72f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(JarvisRadii.pill))
                    .background(JarvisBorder)
            )
        },
        shape = RoundedCornerShape(topStart = JarvisRadii.xl, topEnd = JarvisRadii.xl),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = JarvisSpacing.md)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = JarvisSpacing.lg, vertical = JarvisSpacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Modelos de IA",
                        style = MaterialTheme.typography.titleLarge,
                        color = JarvisTextPrimary
                    )
                    Text(
                        text = "${allModels.size} modelos en ${JARVIS_PROVIDER_VISUALS.size} proveedores",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar selector",
                        tint = JarvisTextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = JarvisSpacing.lg, vertical = JarvisSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                JarvisSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Buscar modelo o proveedor..."
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                ) {
                    FilterChipPill(
                        label = "Todos",
                        icon = Icons.Default.Layers,
                        isSelected = selectedProviderFilter == null && !filterOnlyMultimodal,
                        accentColor = JarvisPrimary,
                        onClick = {
                            selectedProviderFilter = null
                            filterOnlyMultimodal = false
                        }
                    )

                    FilterChipPill(
                        label = "Con visión",
                        icon = Icons.Default.Image,
                        isSelected = filterOnlyMultimodal,
                        accentColor = JarvisAccentGreen,
                        onClick = { filterOnlyMultimodal = !filterOnlyMultimodal }
                    )

                    JARVIS_PROVIDER_VISUALS.forEach { meta ->
                        FilterChipPill(
                            label = meta.shortName,
                            icon = meta.icon,
                            isSelected = selectedProviderFilter == meta.provider,
                            accentColor = meta.brandColor,
                            onClick = {
                                selectedProviderFilter = if (selectedProviderFilter == meta.provider) {
                                    null
                                } else {
                                    meta.provider
                                }
                            }
                        )
                    }
                }
            }

            JarvisSubtleDivider()

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 460.dp),
                contentPadding = PaddingValues(
                    horizontal = JarvisSpacing.lg,
                    vertical = JarvisSpacing.md
                ),
                verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                if (currentModel == null && searchQuery.isBlank()) {
                    item(key = "unknown_model_warning") {
                        Surface(
                            shape = RoundedCornerShape(JarvisRadii.md),
                            color = JarvisAccentRed.copy(alpha = 0.1f),
                            border = BorderStroke(JarvisSizes.border, JarvisAccentRed.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(JarvisSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Modelo no registrado: $selectedModelId",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = JarvisAccentRed
                                )
                                Text(
                                    text = "El identificador activo no pertenece al catálogo verificado. Elige un modelo válido.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JarvisTextSecondary
                                )
                            }
                        }
                    }
                }

                if (groupedModels.isEmpty()) {
                    item(key = "empty_models") {
                        JarvisEmptyState(
                            icon = Icons.Default.Search,
                            title = "Sin coincidencias",
                            subtitle = if (filterOnlyMultimodal) {
                                "Ningún modelo compatible con imágenes coincide con el filtro actual."
                            } else {
                                "No encontramos modelos para \"$searchQuery\"."
                            }
                        )
                    }
                } else {
                    groupedModels.forEach { (provider, models) ->
                        val meta = providerVisuals(provider)
                        val isReady = isProviderReady(provider)

                        item(key = "header_${provider.id}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = JarvisSpacing.xs, bottom = JarvisSpacing.xxs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    JarvisIconBadge(
                                        icon = meta.icon,
                                        tint = meta.brandColor,
                                        size = 28.dp,
                                        iconSize = 15.dp,
                                        cornerRadius = JarvisRadii.xs
                                    )
                                    Text(
                                        text = meta.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = JarvisTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "(${models.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = JarvisTextTertiary
                                    )
                                }

                                JarvisStatusPill(
                                    text = if (isReady) "Configurado" else "Sin clave",
                                    color = if (isReady) JarvisAccentGreen else JarvisAccentGold,
                                    showDot = true
                                )
                            }
                        }

                        items(
                            items = models,
                            key = { it.id }
                        ) { model ->
                            GroupedModelCard(
                                model = model,
                                isSelected = model.id == selectedModelId,
                                isProviderReady = isReady,
                                brandColor = meta.brandColor,
                                onClick = {
                                    onModelSelected(model.id)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(JarvisSpacing.sm))

            Surface(
                onClick = {
                    onDismiss()
                    onConfigureKeysClick()
                },
                shape = RoundedCornerShape(JarvisRadii.md),
                color = JarvisSurface,
                border = BorderStroke(JarvisSizes.border, JarvisBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = JarvisSpacing.lg)
                    .heightIn(min = JarvisSizes.minTouchTarget)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = JarvisPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Administrar proveedores y claves API",
                            style = MaterialTheme.typography.labelLarge,
                            color = JarvisTextPrimary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = JarvisPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
