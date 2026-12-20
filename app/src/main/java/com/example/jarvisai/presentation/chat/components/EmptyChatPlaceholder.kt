package com.example.jarvisai.presentation.chat.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.jarvisai.presentation.components.JarvisIconBadge
import com.example.jarvisai.ui.mascot.MascotHolographicStage
import com.example.jarvisai.ui.mascot.MascotState
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisAccentViolet
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisDisplayFont
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisPrimaryLight
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary

@Composable
internal fun EmptyChatPlaceholder(
    docsCount: Int = 0,
    onConfigureModelClick: () -> Unit,
    onOpenLiveMode: () -> Unit,
    onOpenDocuments: () -> Unit,
    onOpenDeviceControl: () -> Unit,
    onOpenAgentPlanner: () -> Unit,
    onOpenMemory: () -> Unit,
    onQuickActionClick: (String, Boolean) -> Unit,
    userCallSign: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MascotHolographicStage(
            mascotSize = 190.dp,
            state = MascotState.IDLE,
            userCallSign = userCallSign,
            onLiveModeClick = onOpenLiveMode,
            onDeviceControlClick = onOpenDeviceControl,
            onQuickPromptClick = onQuickActionClick
        )

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = JarvisSpacing.maxContentWidth),
            verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                TacticalFeatureCard(
                    title = "Voz en directo",
                    subtitle = "Conversación continua",
                    icon = Icons.Default.GraphicEq,
                    accentColor = JarvisPrimary,
                    onClick = onOpenLiveMode,
                    modifier = Modifier.weight(1f)
                )
                TacticalFeatureCard(
                    title = "Documentos",
                    subtitle = if (docsCount > 0) "$docsCount archivos guardados" else "Subir PDF, DOCX o TXT",
                    icon = Icons.Default.Description,
                    accentColor = JarvisAccentCyan,
                    onClick = onOpenDocuments,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                TacticalFeatureCard(
                    title = "Control móvil",
                    subtitle = "Linterna, volumen y accesos",
                    icon = Icons.Default.Smartphone,
                    accentColor = JarvisAccentGreen,
                    onClick = onOpenDeviceControl,
                    modifier = Modifier.weight(1f)
                )
                TacticalFeatureCard(
                    title = "Planificador",
                    subtitle = "Divide objetivos por pasos",
                    icon = Icons.Default.AutoAwesome,
                    accentColor = JarvisPrimaryLight,
                    onClick = onOpenAgentPlanner,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                TacticalFeatureCard(
                    title = "Memoria",
                    subtitle = "Datos y preferencias clave",
                    icon = Icons.Default.Memory,
                    accentColor = JarvisAccentViolet,
                    onClick = onOpenMemory,
                    modifier = Modifier.weight(1f)
                )
                TacticalFeatureCard(
                    title = "Ajustes e IA",
                    subtitle = "Proveedores, claves y voz",
                    icon = Icons.Default.Settings,
                    accentColor = JarvisAccentOrange,
                    onClick = onConfigureModelClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TacticalFeatureCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(JarvisRadii.md),
        color = JarvisSurfaceElevated,
        border = BorderStroke(JarvisSizes.border, JarvisBorder),
        modifier = modifier.height(92.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(JarvisSpacing.md),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            JarvisIconBadge(
                icon = icon,
                tint = accentColor,
                size = 32.dp,
                iconSize = 17.dp,
                cornerRadius = JarvisRadii.sm
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = JarvisTextPrimary,
                    fontFamily = JarvisDisplayFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
