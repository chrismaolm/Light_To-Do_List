package com.example.ui.components

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalSemanticColors

enum class HapticTier {
    NONE,
    TICK,
    CONFIRM,
    REJECT
}

fun performHaptic(view: android.view.View, tier: HapticTier) {
    val constant = when (tier) {
        HapticTier.NONE -> return
        HapticTier.TICK -> HapticFeedbackConstants.CLOCK_TICK
        HapticTier.CONFIRM -> HapticFeedbackConstants.CONFIRM
        HapticTier.REJECT -> HapticFeedbackConstants.REJECT
    }
    try {
        view.performHapticFeedback(constant)
    } catch (_: Exception) {
    }
}

fun Modifier.bouncyScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bouncyScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Strictly bounded ripple clickable with debounce and zero-latency visual/haptic response.
 * Always place AFTER shadow() and clip(shape) and background().
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    debounceMs: Long = 320L,
    hapticTier: HapticTier = HapticTier.CONFIRM,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    interactionSource: MutableInteractionSource? = null,
    onClick: () -> Unit
): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val view = LocalView.current
    val ownedSource = remember { MutableInteractionSource() }
    val activeSource = interactionSource ?: ownedSource
    val isExternalSource = interactionSource != null
    val isPressed by activeSource.collectIsPressedAsState()
    var lastClickTime by remember { mutableLongStateOf(0L) }

    val scale by animateFloatAsState(
        targetValue = if (!isExternalSource && isPressed && enabled && !reduceMotion) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bouncyScale"
    )

    this
        .then(
            if (isExternalSource) {
                Modifier
            } else {
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
            }
        )
        .clickable(
            interactionSource = activeSource,
            indication = ripple(bounded = true),
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role
        ) {
            val now = SystemClock.elapsedRealtime()
            if (debounceMs <= 0L || now - lastClickTime >= debounceMs) {
                lastClickTime = now
                performHaptic(view, hapticTier)
                onClick()
            }
        }
}

/**
 * Pill action button — borderless floating island style, default wrapContentWidth(),
 * single restrained tinted shadow only on primary buttons in light mode (0dp in dark).
 */
@Composable
fun FeedbackPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    elevation: Dp = 3.dp,
    pressedElevation: Dp = 0.dp,
    debounceMs: Long = 350L,
    hapticTier: HapticTier = HapticTier.CONFIRM,
    contentPadding: PaddingValues = PaddingValues(horizontal = 22.dp, vertical = 11.dp),
    content: @Composable RowScope.() -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    val semantic = LocalSemanticColors.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var lastClickTime by remember { mutableLongStateOf(0L) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "pillScale"
    )
    val effectiveBaseElevation = if (semantic.isDark) 0.dp else elevation
    val currentElevation by animateDpAsState(
        targetValue = when {
            !enabled || semantic.isDark -> 0.dp
            isPressed -> pressedElevation
            else -> effectiveBaseElevation
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pillElevation"
    )
    val shadowTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    val actualContainer = if (enabled) containerColor else containerColor.copy(alpha = 0.45f)
    val actualContent = if (enabled) contentColor else contentColor.copy(alpha = 0.48f)

    Box(
        modifier = modifier
            .wrapContentWidth()
            .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = currentElevation,
                shape = AppShapes.Pill,
                ambientColor = shadowTint,
                spotColor = shadowTint
            )
            .clip(AppShapes.Pill)
            .background(actualContainer, AppShapes.Pill)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = enabled,
                role = Role.Button
            ) {
                val now = SystemClock.elapsedRealtime()
                if (debounceMs <= 0L || now - lastClickTime >= debounceMs) {
                    lastClickTime = now
                    performHaptic(view, hapticTier)
                    onClick()
                }
            }
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides actualContent) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

/**
 * Naked borderless icon button (transparent by default) with 48dp touch target,
 * 0.90f bouncy scale, and bounded circular ripple.
 */
@Composable
fun FeedbackIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = Color.Transparent,
    iconSize: Dp = 23.dp,
    debounceMs: Long = 260L,
    hapticTier: HapticTier = HapticTier.TICK
) {
    val reduceMotion = rememberReduceMotion()
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var lastClickTime by remember { mutableLongStateOf(0L) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "iconScale"
    )
    val effectiveTint = if (enabled) tint else tint.copy(alpha = 0.38f)

    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(AppShapes.IconButton)
            .then(
                if (containerColor != Color.Transparent) {
                    Modifier.background(containerColor, AppShapes.IconButton)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = enabled,
                role = Role.Button
            ) {
                val now = SystemClock.elapsedRealtime()
                if (debounceMs <= 0L || now - lastClickTime >= debounceMs) {
                    lastClickTime = now
                    performHaptic(view, hapticTier)
                    onClick()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = effectiveTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Floating Action Button with single subtle tinted shadow in light mode (0dp in dark) and 0.92f bounce.
 */
@Composable
fun FeedbackFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    val reduceMotion = rememberReduceMotion()
    val semantic = LocalSemanticColors.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var lastClickTime by remember { mutableLongStateOf(0L) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "fabScale"
    )
    val elevation by animateDpAsState(
        targetValue = when {
            semantic.isDark -> 0.dp
            isPressed -> 1.dp
            else -> 4.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fabElevation"
    )
    val shadowTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)

    Box(
        modifier = modifier
            .size(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = elevation,
                shape = AppShapes.Fab,
                ambientColor = shadowTint,
                spotColor = shadowTint
            )
            .clip(AppShapes.Fab)
            .background(containerColor, AppShapes.Fab)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button
            ) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastClickTime >= 320L) {
                    lastClickTime = now
                    performHaptic(view, HapticTier.CONFIRM)
                    onClick()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(26.dp)
        )
    }
}
