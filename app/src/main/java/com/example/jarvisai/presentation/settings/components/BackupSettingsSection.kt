package com.example.jarvisai.presentation.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.jarvisai.presentation.components.JarvisOutlinedButton
import com.example.jarvisai.presentation.components.JarvisPrimaryButton
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary

@Composable
internal fun BackupSettingsSection(
    onExportClick: () -> Unit,
    onRestoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
    ) {
        Text(
            text = "Guarda una copia local en formato .jarvis para conservar tu historial y recuerdos al cambiar de dispositivo.",
            style = MaterialTheme.typography.bodySmall,
            color = JarvisTextSecondary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
        ) {
            JarvisPrimaryButton(
                text = "Exportar",
                icon = Icons.Default.Upload,
                onClick = onExportClick,
                modifier = Modifier.weight(1f)
            )
            JarvisOutlinedButton(
                text = "Restaurar",
                icon = Icons.Default.Download,
                accentColor = JarvisTextPrimary,
                onClick = onRestoreClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
