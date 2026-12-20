package com.example.jarvisai.presentation.library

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DeleteOutline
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
import com.example.jarvisai.domain.model.Conversation
import com.example.jarvisai.presentation.components.JarvisCard
import com.example.jarvisai.presentation.components.JarvisEmptyState
import com.example.jarvisai.presentation.components.JarvisIconBadge
import com.example.jarvisai.presentation.components.JarvisSearchField
import com.example.jarvisai.presentation.components.JarvisTopAppBar
import com.example.jarvisai.presentation.components.jarvisOutlinedFieldColors
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBackground
import com.example.jarvisai.ui.theme.JarvisMonoFont
import com.example.jarvisai.ui.theme.JarvisOnPrimary
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onConversationSelected: (String) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    var newConvTitle by remember { mutableStateOf("") }
    var conversationToDelete by remember { mutableStateOf<Conversation?>(null) }

    val filteredConversations = remember(uiState.conversations, uiState.searchQuery) {
        if (uiState.searchQuery.isBlank()) {
            uiState.conversations
        } else {
            uiState.conversations.filter {
                it.title.contains(uiState.searchQuery, ignoreCase = true)
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(JarvisBackground),
        containerColor = JarvisBackground,
        topBar = {
            JarvisTopAppBar(
                title = "Historial",
                subtitle = if (uiState.conversations.isEmpty()) {
                    "Sin conversaciones guardadas"
                } else {
                    "${uiState.conversations.size} conversaciones"
                },
                onBackClick = onBackClick,
                bottomContent = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = JarvisSpacing.screenHorizontal,
                                end = JarvisSpacing.screenHorizontal,
                                bottom = JarvisSpacing.md
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        JarvisSearchField(
                            query = uiState.searchQuery,
                            onQueryChange = viewModel::onSearchQueryChange,
                            placeholder = "Buscar conversaciones...",
                            modifier = Modifier.widthIn(max = JarvisSpacing.maxContentWidth)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.openCreateDialog() },
                containerColor = JarvisPrimary,
                contentColor = JarvisOnPrimary,
                shape = CircleShape,
                modifier = Modifier.navigationBarsPadding()
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Nueva conversación"
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (filteredConversations.isEmpty()) {
                JarvisEmptyState(
                    icon = Icons.Default.ChatBubbleOutline,
                    title = if (uiState.searchQuery.isNotBlank()) {
                        "Sin coincidencias"
                    } else {
                        "Aún no hay conversaciones"
                    },
                    subtitle = if (uiState.searchQuery.isNotBlank()) {
                        "Prueba con otro término de búsqueda."
                    } else {
                        "Crea una conversación nueva para empezar a hablar con Jarvis."
                    },
                    actionLabel = if (uiState.searchQuery.isNotBlank()) null else "Nueva conversación",
                    onActionClick = if (uiState.searchQuery.isNotBlank()) null else {
                        { viewModel.openCreateDialog() }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = JarvisSpacing.maxContentWidth)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = JarvisSpacing.maxContentWidth),
                    contentPadding = PaddingValues(
                        horizontal = JarvisSpacing.screenHorizontal,
                        vertical = JarvisSpacing.screenVertical
                    ),
                    verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                ) {
                    items(
                        items = filteredConversations,
                        key = { it.id }
                    ) { conversation ->
                        ConversationItemCard(
                            conversation = conversation,
                            onClick = { onConversationSelected(conversation.id) },
                            onDeleteClick = { conversationToDelete = conversation }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (uiState.showCreateDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.closeCreateDialog() },
            containerColor = JarvisSurface,
            shape = RoundedCornerShape(JarvisRadii.lg),
            title = {
                Text(
                    text = "Nueva conversación",
                    style = MaterialTheme.typography.titleLarge,
                    color = JarvisTextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
                    Text(
                        text = "Introduce un título o déjalo vacío para asignarlo automáticamente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary
                    )
                    OutlinedTextField(
                        value = newConvTitle,
                        onValueChange = { newConvTitle = it },
                        placeholder = { Text("Ej. Análisis de código, ideas...") },
                        singleLine = true,
                        shape = RoundedCornerShape(JarvisRadii.sm),
                        colors = jarvisOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val title = newConvTitle.trim()
                        newConvTitle = ""
                        viewModel.createNewConversation(title) { id ->
                            onConversationSelected(id)
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = JarvisPrimary)
                ) {
                    Text("Crear", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        newConvTitle = ""
                        viewModel.closeCreateDialog()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = JarvisTextSecondary)
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    conversationToDelete?.let { conv ->
        AlertDialog(
            onDismissRequest = { conversationToDelete = null },
            containerColor = JarvisSurface,
            shape = RoundedCornerShape(JarvisRadii.lg),
            title = {
                Text(
                    text = "Eliminar conversación",
                    style = MaterialTheme.typography.titleLarge,
                    color = JarvisAccentRed
                )
            },
            text = {
                Text(
                    text = "¿Seguro que deseas eliminar '${conv.title}' y todos sus mensajes?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JarvisTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteConversation(conv.id)
                        conversationToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = JarvisAccentRed)
                ) {
                    Text("Eliminar", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { conversationToDelete = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = JarvisTextSecondary)
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun ConversationItemCard(
    conversation: Conversation,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formattedDate = remember(conversation.updatedAt) {
        SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(conversation.updatedAt))
    }

    JarvisCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = JarvisSpacing.md,
            end = JarvisSpacing.xs,
            top = JarvisSpacing.md,
            bottom = JarvisSpacing.md
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JarvisIconBadge(
                    icon = Icons.Default.ChatBubbleOutline,
                    tint = JarvisPrimary,
                    size = 40.dp,
                    iconSize = 20.dp
                )
                Spacer(modifier = Modifier.width(JarvisSpacing.md))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = JarvisTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextSecondary,
                            fontFamily = JarvisMonoFont
                        )
                        Text(
                            text = "· ${conversation.messageCount} msgs",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisPrimary,
                            fontFamily = JarvisMonoFont
                        )
                    }
                }
            }

            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Eliminar conversación",
                    tint = JarvisTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
