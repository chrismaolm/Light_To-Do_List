package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppShapes

@Immutable
data class OverflowMenuAction(
    val icon: ImageVector,
    val label: String,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Borderless floating-island overflow dropdown menu (18dp outer, 10dp item feedback radius).
 * Destructive actions are anchored at the bottom separated by extra top spacing (no dividers).
 */
@Composable
fun ItemOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    actions: List<OverflowMenuAction>,
    modifier: Modifier = Modifier
) {
    val regularActions = remember(actions) { actions.filterNot { it.isDestructive } }
    val destructiveActions = remember(actions) { actions.filter { it.isDestructive } }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = modifier
            .widthIn(min = 160.dp, max = 220.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, AppShapes.OverflowMenu),
        shape = AppShapes.OverflowMenu,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            regularActions.forEach { action ->
                OverflowMenuItemRow(action = action, onDismiss = onDismiss)
            }
            if (destructiveActions.isNotEmpty()) {
                if (regularActions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
                destructiveActions.forEach { action ->
                    OverflowMenuItemRow(action = action, onDismiss = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun OverflowMenuItemRow(
    action: OverflowMenuAction,
    onDismiss: () -> Unit
) {
    val interactionSource = remember(action.label) { MutableInteractionSource() }
    val contentColor: Color = if (action.isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(AppShapes.MenuItem)
            .bouncyClickable(
                debounceMs = 200L,
                hapticTier = if (action.isDestructive) HapticTier.REJECT else HapticTier.TICK,
                interactionSource = interactionSource,
                onClick = {
                    onDismiss()
                    action.onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = action.label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
