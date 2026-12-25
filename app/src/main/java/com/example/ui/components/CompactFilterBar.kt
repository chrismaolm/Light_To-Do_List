package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppShapes

@Immutable
data class CompactFilterOption<T>(
    val value: T,
    val label: String,
    val count: Int? = null
)

/**
 * Horizontal compact text filter bar with a single unified feedback source:
 * - Outer Box is a purely transparent >= 48x48dp accessible hit area (indication = null, no clip/bg),
 *   eliminating outer ripple/state-layer boxes on press, hover, or focus.
 * - Inner Row is the sole 28dp visible micro-chip (9dp radius):
 *   selection renders a single subtle tint layer; press applies only draw-phase scale & alpha.
 */
@Composable
fun <T> CompactFilterBar(
    options: List<CompactFilterOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = rememberReduceMotion()
    val view = LocalView.current

    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            key(option.value) {
                val isSelected = option.value == selected
                val interactionSource = remember(option.value) { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                var lastClickTime by remember(option.value) { mutableLongStateOf(0L) }

                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(if (reduceMotion) 0 else 170),
                    label = "filterBg"
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(if (reduceMotion) 0 else 170),
                    label = "filterText"
                )
                val pressScale by animateFloatAsState(
                    targetValue = if (isPressed && !reduceMotion) 0.95f else 1f,
                    animationSpec = tween(if (reduceMotion) 0 else 120),
                    label = "filterPressScale"
                )
                val pressAlpha by animateFloatAsState(
                    targetValue = if (isPressed) 0.72f else 1f,
                    animationSpec = tween(if (reduceMotion) 0 else 120),
                    label = "filterPressAlpha"
                )

                // Transparent expanded touch target: no background, no clip, no ripple/state-layer
                Box(
                    modifier = Modifier
                        .widthIn(min = 48.dp)
                        .heightIn(min = 48.dp)
                        .testTag("filter_tab_${option.value.toString().lowercase()}")
                        .selectable(
                            selected = isSelected,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastClickTime >= 150L) {
                                    lastClickTime = now
                                    performHaptic(view, HapticTier.TICK)
                                    onSelect(option.value)
                                }
                            }
                        )
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Single visual layer: 28dp compact capsule (9dp radius)
                    // Selection = one tint layer; Press = subtle scale + alpha on draw phase only
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .graphicsLayer {
                                scaleX = pressScale
                                scaleY = pressScale
                                alpha = pressAlpha
                            }
                            .clip(AppShapes.FilterTab)
                            .background(bgColor, AppShapes.FilterTab)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = option.label,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = textColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (option.count != null && option.count > 0) {
                            Text(
                                text = option.count.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = textColor.copy(alpha = 0.65f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
