package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ThemeMode
import com.example.ui.theme.AppShapes

@Composable
fun ThemeSegmentedCapsule(
    selectedMode: ThemeMode,
    onModeSelected: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf(
        Triple(ThemeMode.SYSTEM, Icons.Rounded.BrightnessAuto, stringResource(R.string.cd_theme_system)),
        Triple(ThemeMode.LIGHT, Icons.Rounded.LightMode, stringResource(R.string.cd_theme_light)),
        Triple(ThemeMode.DARK, Icons.Rounded.DarkMode, stringResource(R.string.cd_theme_dark))
    )

    Row(
        modifier = modifier
            .clip(AppShapes.SegmentContainer)
            .background(MaterialTheme.colorScheme.surfaceContainer, AppShapes.SegmentContainer)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (mode, icon, label) ->
            ThemeSegmentItem(
                icon = icon,
                contentDescription = label,
                isSelected = selectedMode == mode,
                testTag = "theme_segment_${mode.name.lowercase()}",
                onClick = { onModeSelected(mode) }
            )
        }
    }
}

@Composable
private fun ThemeSegmentItem(
    icon: ImageVector,
    contentDescription: String,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "segmentBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "segmentTint"
    )

    val interactionSource = remember(testTag) { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .testTag(testTag)
            .semantics { selected = isSelected }
            .height(48.dp)
            .width(56.dp)
            .bouncyScale(interactionSource, pressedScale = 0.90f)
            .clip(AppShapes.SegmentItem)
            .background(containerColor, AppShapes.SegmentItem)
            .bouncyClickable(
                debounceMs = 120L,
                hapticTier = HapticTier.TICK,
                interactionSource = interactionSource,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
    }
}
