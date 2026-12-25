package com.example.ui.components

import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Draw-phase jelly elastic overscroll with single-pulse light tick haptic on threshold crossing.
 * Works on both full lists and empty draggable pages with zero recomposition during scroll.
 */
fun Modifier.jellyOverscroll(
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    val reduceMotion = rememberReduceMotion()
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val offsetPx = remember { Animatable(0f) }
    val maxPullPx = remember(density) { with(density) { 88.dp.toPx() } }
    val hapticThresholdPx = remember(density) { with(density) { 42.dp.toPx() } }
    var hapticFiredForPull by remember { mutableStateOf(false) }

    val connection = remember(reduceMotion, maxPullPx, hapticThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (reduceMotion || source != NestedScrollSource.UserInput) return Offset.Zero
                val current = offsetPx.value
                // Pulling back toward rest consumes the jelly offset before scrolling content
                if ((current > 0f && available.y < 0f) || (current < 0f && available.y > 0f)) {
                    val delta = available.y
                    val target = if (current > 0f) (current + delta).coerceAtLeast(0f)
                    else (current + delta).coerceAtMost(0f)
                    val consumedY = target - current
                    scope.launch { offsetPx.snapTo(target) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (reduceMotion || source != NestedScrollSource.UserInput) return Offset.Zero
                if (abs(available.y) > 0.5f) {
                    val current = offsetPx.value
                    val resistance = (1f - (abs(current) / maxPullPx).coerceIn(0f, 0.85f)) * 0.42f
                    val next = (current + available.y * resistance).coerceIn(-maxPullPx, maxPullPx)
                    if (!hapticFiredForPull && abs(next) >= hapticThresholdPx) {
                        hapticFiredForPull = true
                        try {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        } catch (_: Exception) {
                        }
                    }
                    scope.launch { offsetPx.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                hapticFiredForPull = false
                if (offsetPx.value != 0f) {
                    offsetPx.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = 360f)
                    )
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                hapticFiredForPull = false
                if (offsetPx.value != 0f) {
                    offsetPx.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = 360f)
                    )
                }
                return Velocity.Zero
            }
        }
    }

    this
        .nestedScroll(connection)
        .graphicsLayer {
            val y = offsetPx.value
            val fraction = (abs(y) / maxPullPx).coerceIn(0f, 1f)
            translationY = y * 0.55f
            scaleY = 1f + fraction * 0.032f
            transformOrigin = if (y >= 0f) TransformOrigin(0.5f, 0f) else TransformOrigin(0.5f, 1f)
        }
}

/**
 * Draw-phase scroll-direction top-bar visibility controller.
 * Scrolling up hides the top bar (fade + slight upward shift); scrolling down reveals it immediately.
 */
@Stable
class TopBarRevealState(
    private val thresholdPx: Float,
    private val reduceMotion: Boolean
) {
    var visible by mutableStateOf(true)
        internal set

    private var accumulatedDelta by mutableFloatStateOf(0f)

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val dy = available.y
            if (dy == 0f) return Offset.Zero
            if ((dy > 0f && accumulatedDelta < 0f) || (dy < 0f && accumulatedDelta > 0f)) {
                accumulatedDelta = 0f
            }
            accumulatedDelta += dy
            if (accumulatedDelta < -thresholdPx && visible) {
                visible = false
                accumulatedDelta = 0f
            } else if (accumulatedDelta > thresholdPx * 0.65f && !visible) {
                visible = true
                accumulatedDelta = 0f
            }
            return Offset.Zero
        }
    }

    fun showImmediately() {
        visible = true
        accumulatedDelta = 0f
    }

    @Composable
    fun animatedVisibilityProgress(): Float {
        val target = if (visible) 1f else 0f
        return animateFloatAsState(
            targetValue = target,
            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 210),
            label = "topBarReveal"
        ).value
    }
}

@Composable
fun rememberTopBarRevealState(reduceMotion: Boolean = rememberReduceMotion()): TopBarRevealState {
    val density = LocalDensity.current
    val thresholdPx = remember(density) { with(density) { 18.dp.toPx() } }
    return remember(thresholdPx, reduceMotion) {
        TopBarRevealState(thresholdPx = thresholdPx, reduceMotion = reduceMotion)
    }
}
