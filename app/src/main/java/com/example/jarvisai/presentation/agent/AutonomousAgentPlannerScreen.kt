package com.example.jarvisai.presentation.agent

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.jarvisai.data.agent.TaskStatus
import com.example.jarvisai.presentation.chat.components.ActionConfirmationDialog
import com.example.jarvisai.presentation.chat.components.SimpleMarkdownText
import com.example.jarvisai.presentation.components.JarvisCard
import com.example.jarvisai.presentation.components.JarvisEmptyState
import com.example.jarvisai.presentation.components.JarvisSectionLabel
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.JarvisSubtleDivider
import com.example.jarvisai.presentation.components.JarvisTopAppBar
import com.example.jarvisai.presentation.components.jarvisOutlinedFieldColors
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBackground
import com.example.jarvisai.ui.theme.JarvisOnPrimary
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary

@Composable
fun AutonomousAgentPlannerScreen(
    viewModel: AutonomousAgentPlannerViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { error ->
            snackbarHostState.showSnackbar(error)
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
                title = "Planificador",
                subtitle = "Divide objetivos complejos en pasos",
                onBackClick = onBackClick,
                actions = {
                    if (uiState.finalSynthesis != null || uiState.tasks.isNotEmpty()) {
                        IconButton(onClick = { viewModel.resetPlan() }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reiniciar plan",
                                tint = JarvisTextSecondary
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = JarvisSpacing.maxContentWidth)
                    .padding(horizontal = JarvisSpacing.screenHorizontal, vertical = JarvisSpacing.screenVertical),
                verticalArrangement = Arrangement.spacedBy(JarvisSpacing.lg)
            ) {
                // Goal Input Card
                JarvisCard(
                    containerColor = JarvisSurfaceElevated,
                    contentPadding = PaddingValues(JarvisSpacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
                        JarvisSectionLabel(title = "Objetivo")

                        OutlinedTextField(
                            value = uiState.goalInput,
                            onValueChange = viewModel::onGoalInputChange,
                            placeholder = {
                                Text(
                                    text = "Ej. «Organiza un viaje de fin de semana dentro de mi presupuesto»",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 96.dp),
                            shape = RoundedCornerShape(JarvisRadii.sm),
                            colors = jarvisOutlinedFieldColors(),
                            enabled = !uiState.isExecuting
                        )

                        Button(
                            onClick = { viewModel.startAutonomousExecution() },
                            enabled = uiState.goalInput.trim().isNotEmpty() && !uiState.isExecuting,
                            shape = RoundedCornerShape(JarvisRadii.sm),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JarvisPrimary,
                                contentColor = JarvisOnPrimary,
                                disabledContainerColor = JarvisSurfaceVariant,
                                disabledContentColor = JarvisTextTertiary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = JarvisSizes.buttonHeight)
                        ) {
                            if (uiState.isExecuting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = JarvisOnPrimary
                                )
                                Spacer(modifier = Modifier.width(JarvisSpacing.sm))
                                Text(
                                    text = "Ejecutando plan...",
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(JarvisSpacing.sm))
                                Text(
                                    text = "Generar y ejecutar plan",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                if (uiState.tasks.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                    ) {
                        item {
                            JarvisSectionLabel(title = "Pasos del plan")
                        }

                        items(uiState.tasks) { task ->
                            val (statusLabel, statusColor) = taskStatusPresentation(task.status)
                            JarvisCard(
                                contentPadding = PaddingValues(JarvisSpacing.md)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(statusColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when (task.status) {
                                            TaskStatus.COMPLETED -> Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = statusColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            TaskStatus.RUNNING -> CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                color = statusColor
                                            )
                                            else -> Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(statusColor)
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = JarvisTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(JarvisSpacing.sm))
                                            JarvisStatusPill(
                                                text = statusLabel,
                                                color = statusColor
                                            )
                                        }
                                        Text(
                                            text = task.error ?: task.outputResult ?: task.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (task.error != null) JarvisAccentRed else JarvisTextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        uiState.finalSynthesis?.let { synthesis ->
                            item {
                                Spacer(modifier = Modifier.height(JarvisSpacing.xs))
                                JarvisCard(
                                    containerColor = JarvisSurfaceElevated,
                                    borderColor = JarvisPrimary.copy(alpha = 0.55f),
                                    contentPadding = PaddingValues(JarvisSpacing.lg)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Psychology,
                                                contentDescription = null,
                                                tint = JarvisPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Resultado final",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = JarvisPrimary
                                            )
                                        }
                                        JarvisSubtleDivider()
                                        SimpleMarkdownText(
                                            content = synthesis,
                                            textColor = JarvisTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    JarvisEmptyState(
                        icon = Icons.Default.Psychology,
                        title = "Planificación paso a paso",
                        subtitle = "Describe una meta compleja y Jarvis la dividirá en tareas claras con una propuesta final.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }

    val pendingAction = uiState.pendingActionConfirmation
    if (pendingAction != null) {
        ActionConfirmationDialog(
            request = pendingAction,
            onConfirm = viewModel::confirmPendingAction,
            onCancel = viewModel::cancelPendingAction
        )
    }
}

private fun taskStatusPresentation(status: TaskStatus) = when (status) {
    TaskStatus.COMPLETED -> "Completado" to JarvisAccentGreen
    TaskStatus.RUNNING -> "En curso" to JarvisAccentCyan
    TaskStatus.WAITING_CONFIRMATION -> "Confirmar" to JarvisAccentOrange
    TaskStatus.FAILED -> "Error" to JarvisAccentRed
    else -> "Pendiente" to JarvisTextTertiary
}
