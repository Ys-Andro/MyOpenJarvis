package com.example.jarvisai.presentation.documents

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.jarvisai.domain.model.DocumentItem
import com.example.jarvisai.presentation.components.JarvisCard
import com.example.jarvisai.presentation.components.JarvisEmptyState
import com.example.jarvisai.presentation.components.JarvisOutlinedButton
import com.example.jarvisai.presentation.components.JarvisPrimaryButton
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.JarvisTopAppBar
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBackground
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisMonoFont
import com.example.jarvisai.ui.theme.JarvisOnPrimary
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SUPPORTED_DOC_MIME_TYPES = arrayOf(
    "application/pdf",
    "text/plain",
    "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "text/*",
    "*/*"
)

@Composable
fun DocumentsScreen(
    viewModel: DocumentsViewModel,
    onBackClick: () -> Unit,
    onConsultInChat: (DocumentItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val snackbarHostState = remember { SnackbarHostState() }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.uploadAndParseDocument(context, uri)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.dismissError()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(JarvisBackground),
        containerColor = JarvisBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            JarvisTopAppBar(
                title = "Documentos",
                subtitle = "PDF, DOCX, TXT y código",
                onBackClick = onBackClick
            )
        },
        floatingActionButton = {
            if (uiState.documents.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { filePickerLauncher.launch(SUPPORTED_DOC_MIME_TYPES) },
                    containerColor = JarvisPrimary,
                    contentColor = JarvisOnPrimary,
                    shape = RoundedCornerShape(JarvisRadii.md),
                    modifier = Modifier.navigationBarsPadding(),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null
                        )
                    },
                    text = {
                        Text(
                            text = "Subir archivo",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                uiState.isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
                    ) {
                        CircularProgressIndicator(color = JarvisPrimary)
                        Text(
                            text = "Analizando contenido del documento...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextSecondary
                        )
                    }
                }

                uiState.documents.isEmpty() -> {
                    JarvisEmptyState(
                        icon = Icons.Default.Description,
                        title = "Aún no hay documentos",
                        subtitle = "Sube archivos PDF, Word o texto para que Jarvis los analice y puedas hacer preguntas.",
                        actionLabel = "Seleccionar archivo",
                        onActionClick = { filePickerLauncher.launch(SUPPORTED_DOC_MIME_TYPES) },
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = JarvisSpacing.maxContentWidth)
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = JarvisSpacing.maxContentWidth),
                        contentPadding = PaddingValues(
                            horizontal = JarvisSpacing.screenHorizontal,
                            vertical = JarvisSpacing.screenVertical
                        ),
                        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
                    ) {
                        items(uiState.documents, key = { it.id }) { doc ->
                            DocumentCard(
                                document = doc,
                                dateFormat = dateFormat,
                                onClick = { viewModel.selectDocument(doc) },
                                onConsultInChat = { onConsultInChat(doc) },
                                onDelete = { viewModel.deleteDocument(doc.id) }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(72.dp)) }
                    }
                }
            }

            uiState.selectedDocument?.let { doc ->
                AlertDialog(
                    onDismissRequest = { viewModel.selectDocument(null) },
                    containerColor = JarvisSurface,
                    shape = RoundedCornerShape(JarvisRadii.lg),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                                contentDescription = null,
                                tint = JarvisPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(JarvisSpacing.sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = JarvisTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${doc.fileType} · ${dateFormat.format(Date(doc.createdAt))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JarvisTextSecondary
                                )
                            }
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)) {
                            Text(
                                text = "Contenido extraído",
                                style = MaterialTheme.typography.labelMedium,
                                color = JarvisPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 340.dp)
                                    .clip(RoundedCornerShape(JarvisRadii.sm))
                                    .background(JarvisSurfaceVariant)
                                    .border(JarvisSizes.borderThin, JarvisBorder, RoundedCornerShape(JarvisRadii.sm))
                                    .padding(JarvisSpacing.md)
                            ) {
                                LazyColumn {
                                    item {
                                        Text(
                                            text = doc.content,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = JarvisTextPrimary,
                                            fontFamily = JarvisMonoFont
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                viewModel.selectDocument(null)
                                onConsultInChat(doc)
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = JarvisPrimary)
                        ) {
                            Text("Preguntar en chat", fontWeight = FontWeight.SemiBold)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { viewModel.selectDocument(null) },
                            colors = ButtonDefaults.textButtonColors(contentColor = JarvisTextSecondary)
                        ) {
                            Text("Cerrar")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DocumentCard(
    document: DocumentItem,
    dateFormat: SimpleDateFormat,
    onClick: () -> Unit,
    onConsultInChat: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = when (document.fileType.uppercase(Locale.getDefault())) {
        "PDF" -> JarvisAccentRed
        "DOCX", "DOC" -> JarvisAccentCyan
        else -> JarvisPrimary
    }

    JarvisCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(JarvisSpacing.md),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JarvisStatusPill(
                    text = document.fileType,
                    color = badgeColor,
                    useMono = true
                )
                Spacer(modifier = Modifier.width(JarvisSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = document.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = JarvisTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dateFormat.format(Date(document.createdAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar documento",
                        tint = JarvisTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            val snippet = remember(document.content) {
                document.content.lines().filter { it.isNotBlank() }.take(2).joinToString(" ")
            }
            if (snippet.isNotBlank()) {
                Text(
                    text = snippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                JarvisOutlinedButton(
                    text = "Leer",
                    onClick = onClick,
                    accentColor = JarvisTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                JarvisPrimaryButton(
                    text = "Preguntar",
                    icon = Icons.AutoMirrored.Filled.Chat,
                    onClick = onConsultInChat,
                    modifier = Modifier.weight(1.4f)
                )
            }
        }
    }
}
