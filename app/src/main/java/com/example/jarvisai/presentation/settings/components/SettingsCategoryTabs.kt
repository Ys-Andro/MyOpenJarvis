package com.example.jarvisai.presentation.settings.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisMotion
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisPrimaryContainer
import com.example.jarvisai.ui.theme.JarvisPrimaryLight
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextSecondary

enum class SettingsCategory(val title: String, val icon: ImageVector) {
    ALL("Todo", Icons.Default.Apps),
    MODELS_API("Proveedores", Icons.Default.Key),
    USER_PROFILE("Perfil", Icons.Default.Person),
    AGENTS("Personalidad", Icons.Default.SmartToy),
    PARAMETERS("Respuesta", Icons.Default.Tune),
    VOICE("Voz", Icons.Default.RecordVoiceOver),
    DEVICE_CONTROL("Dispositivo", Icons.Default.Smartphone),
    DATA("Memoria", Icons.Default.Description)
}

@Composable
fun SettingsCategoryTabs(
    selectedCategory: SettingsCategory,
    onSelectCategory: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
    ) {
        SettingsCategory.entries.forEach { category ->
            val isSelected = selectedCategory == category
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) JarvisPrimaryContainer else JarvisSurfaceVariant.copy(alpha = 0.6f),
                animationSpec = tween(JarvisMotion.fastMs),
                label = "tab_bg"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) JarvisPrimary.copy(alpha = 0.65f) else JarvisBorder,
                animationSpec = tween(JarvisMotion.fastMs),
                label = "tab_border"
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) JarvisPrimaryLight else JarvisTextSecondary,
                animationSpec = tween(JarvisMotion.fastMs),
                label = "tab_content"
            )

            Surface(
                onClick = { onSelectCategory(category) },
                shape = RoundedCornerShape(JarvisRadii.pill),
                color = bgColor,
                border = BorderStroke(JarvisSizes.border, borderColor),
                modifier = Modifier.heightIn(min = JarvisSizes.minTouchTarget)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
