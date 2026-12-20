package com.example.jarvisai.presentation.settings.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.Agent
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisBorder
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
fun AgentSelectorSection(
    selectedAgentId: String,
    onSelectAgent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
    ) {
        Agent.DEFAULT_AGENTS.forEach { agent ->
            val isSelected = selectedAgentId == agent.id
            AgentCard(
                agent = agent,
                isSelected = isSelected,
                onSelect = { onSelectAgent(agent.id) }
            )
        }
    }
}

@Composable
private fun AgentCard(
    agent: Agent,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("agent_card_${agent.id}"),
        onClick = onSelect,
        shape = RoundedCornerShape(JarvisRadii.md),
        color = if (isSelected) JarvisPrimary.copy(alpha = 0.08f) else JarvisSurfaceElevated,
        border = BorderStroke(
            if (isSelected) JarvisSizes.borderActive else JarvisSizes.border,
            if (isSelected) JarvisPrimary else JarvisBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(JarvisSpacing.md),
            verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(JarvisRadii.sm))
                            .background(
                                if (isSelected) JarvisPrimary.copy(alpha = 0.16f) else JarvisSurfaceVariant
                            )
                            .border(
                                JarvisSizes.borderThin,
                                if (isSelected) JarvisPrimary.copy(alpha = 0.5f) else JarvisBorder,
                                RoundedCornerShape(JarvisRadii.sm)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = agent.icon, fontSize = 20.sp)
                    }

                    Spacer(modifier = Modifier.width(JarvisSpacing.md))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = agent.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) JarvisPrimary else JarvisTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = agent.roleDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isSelected) {
                    Spacer(modifier = Modifier.width(JarvisSpacing.sm))
                    JarvisStatusPill(text = "Activo", color = JarvisAccentGreen)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(JarvisRadii.xs))
                    .background(JarvisSurfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = JarvisSpacing.sm, vertical = 6.dp)
            ) {
                Text(
                    text = agent.systemPrompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
