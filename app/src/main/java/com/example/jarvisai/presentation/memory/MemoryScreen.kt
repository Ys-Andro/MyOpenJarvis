package com.example.jarvisai.presentation.memory

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.jarvisai.domain.model.MemoryItem
import com.example.jarvisai.presentation.components.JarvisCard
import com.example.jarvisai.presentation.components.JarvisEmptyState
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.JarvisTopAppBar
import com.example.jarvisai.presentation.components.jarvisOutlinedFieldColors
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBackground
import com.example.jarvisai.ui.theme.JarvisOnPrimary
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary

@Composable
fun MemoryScreen(
    viewModel: MemoryViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val memories by viewModel.memories.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var keyInput by remember { mutableStateOf("") }
    var valueInput by remember { mutableStateOf("") }
    var categoryInput by remember { mutableStateOf("Personal") }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(JarvisBackground),
        containerColor = JarvisBackground,
        topBar = {
            JarvisTopAppBar(
                title = "Memoria",
                subtitle = if (memories.isEmpty()) "Sin notas guardadas" else "${memories.size} notas activas",
                onBackClick = onBackClick
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    keyInput = ""
                    valueInput = ""
                    categoryInput = "Personal"
                    showAddDialog = true
                },
                containerColor = JarvisPrimary,
                contentColor = JarvisOnPrimary,
                shape = CircleShape,
                modifier = Modifier.navigationBarsPadding()
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Añadir nota")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = JarvisSpacing.maxContentWidth)
                    .padding(horizontal = JarvisSpacing.screenHorizontal, vertical = JarvisSpacing.screenVertical)
            ) {
                Text(
                    text = "Guarda datos y preferencias para que Jarvis los tenga presentes al responderte.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JarvisTextSecondary,
                    modifier = Modifier.padding(bottom = JarvisSpacing.lg)
                )

                if (memories.isEmpty()) {
                    JarvisEmptyState(
                        icon = Icons.Default.Memory,
                        title = "Aún no hay notas en memoria",
                        subtitle = "Añade datos clave sobre ti, tu trabajo o tus preferencias.",
                        actionLabel = "Añadir nota",
                        onActionClick = {
                            keyInput = ""
                            valueInput = ""
                            categoryInput = "Personal"
                            showAddDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                    ) {
                        items(memories, key = { it.id }) { memory ->
                            MemoryItemCard(
                                memory = memory,
                                onDelete = { viewModel.deleteMemory(memory.id) }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(72.dp)) }
                    }
                }
            }
        }

        if (showAddDialog) {
            val fieldShape = RoundedCornerShape(JarvisRadii.sm)
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                containerColor = JarvisSurface,
                shape = RoundedCornerShape(JarvisRadii.lg),
                title = {
                    Text(
                        text = "Nueva nota",
                        style = MaterialTheme.typography.titleLarge,
                        color = JarvisTextPrimary
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = { keyInput = it },
                            label = { Text("Título (ej. Mi trabajo)") },
                            singleLine = true,
                            shape = fieldShape,
                            colors = jarvisOutlinedFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = valueInput,
                            onValueChange = { valueInput = it },
                            label = { Text("Detalle") },
                            maxLines = 4,
                            shape = fieldShape,
                            colors = jarvisOutlinedFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = categoryInput,
                            onValueChange = { categoryInput = it },
                            label = { Text("Categoría") },
                            placeholder = { Text("Personal, Trabajo, Preferencias") },
                            singleLine = true,
                            shape = fieldShape,
                            colors = jarvisOutlinedFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (keyInput.isNotBlank() && valueInput.isNotBlank()) {
                                viewModel.saveMemory(keyInput.trim(), valueInput.trim(), categoryInput.trim().ifBlank { "Personal" })
                                showAddDialog = false
                            }
                        },
                        enabled = keyInput.isNotBlank() && valueInput.isNotBlank(),
                        colors = ButtonDefaults.textButtonColors(contentColor = JarvisPrimary)
                    ) {
                        Text("Guardar", fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showAddDialog = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = JarvisTextSecondary)
                    ) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

@Composable
fun MemoryItemCard(
    memory: MemoryItem,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    JarvisCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = JarvisSpacing.lg,
            end = JarvisSpacing.xs,
            top = JarvisSpacing.sm,
            bottom = JarvisSpacing.md
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                ) {
                    Text(
                        text = memory.key,
                        style = MaterialTheme.typography.titleSmall,
                        color = JarvisPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    JarvisStatusPill(
                        text = memory.category,
                        color = JarvisPrimary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar nota",
                        tint = JarvisAccentRed.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = memory.value,
                style = MaterialTheme.typography.bodyMedium,
                color = JarvisTextPrimary,
                modifier = Modifier.padding(end = JarvisSpacing.md)
            )
        }
    }
}
