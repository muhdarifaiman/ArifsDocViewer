package com.arifsdocviewer.app.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/**
 * Global toggle for Material 3 Expressive animations across the app.
 * Controlled from Settings -> Motion -> Expressive Animations.
 */
val LocalMotionEnabled = compositionLocalOf { true }

object ExpressiveMotion {

    @Composable
    fun <T> spatialSpring(): FiniteAnimationSpec<T> =
        if (LocalMotionEnabled.current) {
            spring(
                dampingRatio = 0.85f,
                stiffness = 400f,
            )
        } else {
            snap()
        }

    @Composable
    fun <T> fastEffectsSpring(): FiniteAnimationSpec<T> =
        if (LocalMotionEnabled.current) {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            )
        } else {
            snap()
        }

    @Composable
    fun <T> bouncySpring(): FiniteAnimationSpec<T> =
        if (LocalMotionEnabled.current) {
            spring(
                dampingRatio = 0.62f,
                stiffness = Spring.StiffnessMediumLow,
            )
        } else {
            snap()
        }

    /**
     * Smooth Material 3 Expressive spatial spring for screen/sheet sliding.
     */
    fun spatialOffset(enabled: Boolean): FiniteAnimationSpec<IntOffset> =
        if (enabled) {
            spring(
                dampingRatio = 0.88f,
                stiffness = 420f,
            )
        } else {
            snap()
        }

    /**
     * Smooth Material 3 Expressive spatial spring for container/screen scaling.
     */
    fun spatialScale(enabled: Boolean): FiniteAnimationSpec<Float> =
        if (enabled) {
            spring(
                dampingRatio = 0.86f,
                stiffness = 420f,
            )
        } else {
            snap()
        }

    /**
     * Critically damped opacity/fade enter curve — never uses an underdamped spring
     * so alpha never overshoots or flickers during screen transitions.
     */
    fun effectsFadeIn(enabled: Boolean, durationMs: Int = 220): FiniteAnimationSpec<Float> =
        if (enabled) {
            tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        } else {
            snap()
        }

    /**
     * Fast, clean opacity exit curve paired with spatial motion.
     */
    fun effectsFadeOut(enabled: Boolean, durationMs: Int = 160): FiniteAnimationSpec<Float> =
        if (enabled) {
            tween(durationMillis = durationMs, easing = LinearOutSlowInEasing)
        } else {
            snap()
        }

    fun intOffsetSpring(enabled: Boolean): FiniteAnimationSpec<IntOffset> = spatialOffset(enabled)

    fun floatSpring(enabled: Boolean, bouncy: Boolean = false): FiniteAnimationSpec<Float> =
        if (enabled) {
            spring(
                dampingRatio = if (bouncy) 0.62f else 0.86f,
                stiffness = 420f,
            )
        } else {
            snap()
        }

    /**
     * Critically damped Dp spring (no bounce) so Dp values animating toward 0.dp
     * (padding, margins, borders) can never overshoot into illegal negative values.
     */
    fun dpSpring(enabled: Boolean): FiniteAnimationSpec<Dp> =
        if (enabled) {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            )
        } else {
            snap()
        }
}

/**
 * Adds subtle Material 3 Expressive spring scale feedback when pressed.
 */
fun Modifier.expressivePressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.95f,
): Modifier = composed {
    val motionEnabled = LocalMotionEnabled.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (motionEnabled && isPressed) pressedScale else 1f,
        animationSpec = ExpressiveMotion.floatSpring(motionEnabled, bouncy = true),
        label = "expressivePressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
