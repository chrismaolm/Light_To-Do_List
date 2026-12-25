package com.example.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalSemanticColors
import kotlinx.coroutines.launch

/**
 * Immersive frosted-glass host.
 * Blurs ONLY the underlying content layer on API 31+ while a modal is active,
 * and removes the blur modifier immediately after closing to release GPU resources.
 * On API < 31, falls back to a higher-opacity tinted scrim over crisp content.
 */
@Composable
fun FrostedGlassHost(
    blurActive: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit
) {
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val reduceMotion = rememberReduceMotion()
    val blurRadius by animateDpAsState(
        targetValue = if (blurActive && supportsBlur && !reduceMotion) 18.dp else 0.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 200),
        label = "hostBlur"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (supportsBlur && blurRadius > 0.5.dp) {
                        Modifier.blur(blurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                    } else {
                        Modifier
                    }
                ),
            content = content
        )
        overlay()
    }
}

/**
 * Borderless, shadowless, content-hugging frosted-glass dialog (wrapContentSize, 220..340dp).
 * Never applies blur to itself; relies on FrostedGlassHost blurring only the underlying layer.
 */
@Composable
fun FrostedGlassDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val reduceMotion = rememberReduceMotion()
    val semantic = LocalSemanticColors.current

    val scrimColor = if (supportsBlur) {
        semantic.glassScrim
    } else {
        MaterialTheme.colorScheme.background.copy(alpha = if (semantic.isDark) 0.76f else 0.72f)
    }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (reduceMotion) 0 else 220)),
        exit = fadeOut(tween(if (reduceMotion) 0 else 180))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = if (reduceMotion) fadeIn(tween(0)) else fadeIn(tween(220)) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                ),
                exit = if (reduceMotion) fadeOut(tween(0)) else fadeOut(tween(170)) + scaleOut(
                    targetScale = 0.95f
                )
            ) {
                Column(
                    modifier = modifier
                        .wrapContentSize()
                        .widthIn(min = 220.dp, max = 340.dp)
                        .clip(AppShapes.GlassDialog)
                        .background(semantic.glassSurface, AppShapes.GlassDialog)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = content
                )
            }
        }
    }
}

/**
 * Borderless, shadowless bottom sheet sized strictly to content (wrapContentHeight).
 * Vertical drag-to-dismiss attaches to the top handle area so text editing & chip taps never conflict.
 */
@Composable
fun FrostedGlassSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val reduceMotion = rememberReduceMotion()
    val semantic = LocalSemanticColors.current
    val dismissThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val dragOffsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(visible) {
        if (visible) {
            dragOffsetY.snapTo(0f)
        }
    }

    val scrimColor = if (supportsBlur) {
        semantic.glassScrim
    } else {
        MaterialTheme.colorScheme.background.copy(alpha = if (semantic.isDark) 0.76f else 0.72f)
    }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (reduceMotion) 0 else 220)),
        exit = fadeOut(tween(if (reduceMotion) 0 else 180))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = if (reduceMotion) {
                    fadeIn(tween(0))
                } else {
                    slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f)
                    ) + fadeIn(tween(180))
                },
                exit = if (reduceMotion) {
                    fadeOut(tween(0))
                } else {
                    slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = tween(200)
                    ) + fadeOut(tween(160))
                }
            ) {
                Column(
                    modifier = modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .widthIn(max = 560.dp)
                        .graphicsLayer { translationY = dragOffsetY.value.coerceAtLeast(0f) }
                        .clip(AppShapes.GlassBottomSheet)
                        .background(semantic.glassSurface, AppShapes.GlassBottomSheet)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(start = 20.dp, end = 20.dp, bottom = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Dedicated drag-handle strip to avoid gesture conflict with text input
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .pointerInput(dismissThresholdPx) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragOffsetY.value > dismissThresholdPx) {
                                            onDismiss()
                                        } else {
                                            scope.launch {
                                                dragOffsetY.animateTo(
                                                    0f,
                                                    spring(dampingRatio = 0.72f, stiffness = 420f)
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        scope.launch {
                                            dragOffsetY.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.72f, stiffness = 420f)
                                            )
                                        }
                                    },
                                    onVerticalDrag = { _, dragAmount ->
                                        scope.launch {
                                            val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                            dragOffsetY.snapTo(next)
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(AppShapes.Pill)
                                .background(
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                )
                        )
                    }
                    content()
                }
            }
        }
    }
}
