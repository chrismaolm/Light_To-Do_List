package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalSemanticColors
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicLong

enum class FloatingToastVariant {
    CAPSULE,
    SUCCESS,
    ERROR,
    ACTION_PILL
}

@Immutable
data class FloatingToastItem(
    val id: Long,
    val message: String,
    val variant: FloatingToastVariant = FloatingToastVariant.CAPSULE,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val durationMs: Long = if (actionLabel != null) 3600L else 2200L
)

class FloatingToastController {
    private val nextId = AtomicLong(1L)
    val items = mutableStateListOf<FloatingToastItem>()

    fun show(
        message: String,
        variant: FloatingToastVariant = FloatingToastVariant.CAPSULE,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        val effectiveVariant = if (actionLabel != null) FloatingToastVariant.ACTION_PILL else variant
        val item = FloatingToastItem(
            id = nextId.getAndIncrement(),
            message = message,
            variant = effectiveVariant,
            actionLabel = actionLabel,
            onAction = onAction,
            durationMs = if (actionLabel != null) 3600L else 2200L
        )
        // Strictly cap at 2 concurrent floating toasts, replacing the oldest
        while (items.size >= MAX_CONCURRENT) {
            items.removeAt(0)
        }
        items.add(item)
    }

    fun dismiss(id: Long) {
        items.removeAll { it.id == id }
    }

    private companion object {
        const val MAX_CONCURRENT = 2
    }
}

@Composable
fun rememberFloatingToastController(): FloatingToastController =
    remember { FloatingToastController() }

/**
 * Floating borderless, shadowless pill toast/snackbar host.
 * Adaptive width (max 85% screen width), swipe up/down to dismiss, max 2 concurrent.
 */
@Composable
fun FloatingToastHost(
    controller: FloatingToastController,
    modifier: Modifier = Modifier
) {
    val reduceMotion = rememberReduceMotion()

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        val maxToastWidth = maxWidth * 0.85f
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            controller.items.forEach { toast ->
                LaunchedEffect(toast.id) {
                    delay(toast.durationMs)
                    controller.dismiss(toast.id)
                }
                AnimatedVisibility(
                    visible = true,
                    enter = if (reduceMotion) fadeIn(tween(0))
                    else fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                    exit = if (reduceMotion) fadeOut(tween(0))
                    else fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 2 }
                ) {
                    FloatingToastPill(
                        item = toast,
                        maxWidth = maxToastWidth,
                        onDismiss = { controller.dismiss(toast.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingToastPill(
    item: FloatingToastItem,
    maxWidth: androidx.compose.ui.unit.Dp,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val dismissPx = with(LocalDensity.current) { 36.dp.toPx() }
    var dragY by remember(item.id) { mutableFloatStateOf(0f) }

    val (bgColor, fgColor, iconVector) = when (item.variant) {
        FloatingToastVariant.SUCCESS -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.94f),
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.CheckCircleOutline
        )
        FloatingToastVariant.ERROR -> Triple(
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.95f),
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.ErrorOutline
        )
        FloatingToastVariant.ACTION_PILL,
        FloatingToastVariant.CAPSULE -> Triple(
            if (semantic.isDark) {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f)
            },
            MaterialTheme.colorScheme.onSurface,
            Icons.Rounded.Info
        )
    }

    Row(
        modifier = Modifier
            .wrapContentWidth()
            .widthIn(max = maxWidth)
            .graphicsLayer { translationY = dragY }
            .clip(AppShapes.Pill)
            .background(bgColor, AppShapes.Pill)
            .pointerInput(item.id) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (kotlin.math.abs(dragY) >= dismissPx) {
                            onDismiss()
                        } else {
                            dragY = 0f
                        }
                    },
                    onDragCancel = { dragY = 0f },
                    onVerticalDrag = { _, delta -> dragY += delta }
                )
            }
            .padding(
                start = 16.dp,
                end = if (item.actionLabel != null) 8.dp else 16.dp,
                top = 10.dp,
                bottom = 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (item.variant == FloatingToastVariant.SUCCESS || item.variant == FloatingToastVariant.ERROR) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = item.message,
            style = MaterialTheme.typography.bodyMedium,
            color = fgColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (item.actionLabel != null && item.onAction != null) {
            val actionInteraction = remember(item.id) { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(AppShapes.Pill)
                    .bouncyClickable(
                        debounceMs = 200L,
                        hapticTier = HapticTier.CONFIRM,
                        interactionSource = actionInteraction,
                        onClick = {
                            item.onAction.invoke()
                            onDismiss()
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
