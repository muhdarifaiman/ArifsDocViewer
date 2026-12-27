package com.arifsdocviewer.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.ui.theme.ExpressiveMotion
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.delay

enum class ActionFeedbackKind {
    LOADING,
    SAVED,
    DELETED,
    INFO,
    ERROR,
}

data class ActionFeedbackMessage(
    val id: Long,
    val text: String,
    val kind: ActionFeedbackKind,
    val durationMs: Long = 2400L,
)

@Stable
class ActionFeedbackState {
    private var nextId by mutableLongStateOf(0L)
    var current by mutableStateOf<ActionFeedbackMessage?>(null)
        private set

    fun showLoading(text: String) {
        current = ActionFeedbackMessage(
            id = ++nextId,
            text = text,
            kind = ActionFeedbackKind.LOADING,
            durationMs = Long.MAX_VALUE,
        )
    }

    fun showSaved(text: String = "Saved") {
        current = ActionFeedbackMessage(
            id = ++nextId,
            text = text,
            kind = ActionFeedbackKind.SAVED,
            durationMs = 2400L,
        )
    }

    fun showDeleted(text: String) {
        current = ActionFeedbackMessage(
            id = ++nextId,
            text = text,
            kind = ActionFeedbackKind.DELETED,
            durationMs = 2600L,
        )
    }

    fun showInfo(text: String) {
        current = ActionFeedbackMessage(
            id = ++nextId,
            text = text,
            kind = ActionFeedbackKind.INFO,
            durationMs = 2200L,
        )
    }

    fun showError(text: String) {
        current = ActionFeedbackMessage(
            id = ++nextId,
            text = text,
            kind = ActionFeedbackKind.ERROR,
            durationMs = 3200L,
        )
    }

    fun dismiss() {
        current = null
    }
}

@Composable
fun rememberActionFeedbackState(): ActionFeedbackState = remember { ActionFeedbackState() }

/**
 * Floating Material Expressive pill that gives crisp, unmistakable visual & haptic feedback
 * for every user action (Saving -> animated Saved checkmark, Deleting, Loading, Info, Errors).
 */
@Composable
fun ActionFeedbackHost(
    state: ActionFeedbackState,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalMotionEnabled.current
    val haptic = LocalHapticFeedback.current
    val message = state.current

    LaunchedEffect(message?.id) {
        val msg = message ?: return@LaunchedEffect
        if (msg.kind == ActionFeedbackKind.SAVED || msg.kind == ActionFeedbackKind.DELETED) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        if (msg.kind != ActionFeedbackKind.LOADING) {
            delay(msg.durationMs)
            if (state.current?.id == msg.id) {
                state.dismiss()
            }
        }
    }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        AnimatedVisibility(
            visible = message != null,
            enter = if (motionEnabled) {
                slideInVertically(ExpressiveMotion.intOffsetSpring(true)) { it / 2 } +
                    scaleIn(ExpressiveMotion.floatSpring(true, bouncy = true), initialScale = 0.88f) +
                    fadeIn(ExpressiveMotion.floatSpring(true))
            } else {
                fadeIn(ExpressiveMotion.floatSpring(false))
            },
            exit = if (motionEnabled) {
                slideOutVertically(ExpressiveMotion.intOffsetSpring(true)) { it / 3 } +
                    scaleOut(ExpressiveMotion.floatSpring(true), targetScale = 0.92f) +
                    fadeOut(ExpressiveMotion.floatSpring(true))
            } else {
                fadeOut(ExpressiveMotion.floatSpring(false))
            },
        ) {
            val active = message ?: return@AnimatedVisibility
            val containerColor: Color
            val contentColor: Color
            when (active.kind) {
                ActionFeedbackKind.SAVED -> {
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                }
                ActionFeedbackKind.DELETED, ActionFeedbackKind.ERROR -> {
                    containerColor = MaterialTheme.colorScheme.errorContainer
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                }
                ActionFeedbackKind.LOADING, ActionFeedbackKind.INFO -> {
                    containerColor = MaterialTheme.colorScheme.inverseSurface
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                }
            }

            // Bouncy pop animation for the Saved checkmark icon
            val iconPop = remember(active.id) { Animatable(if (motionEnabled && active.kind == ActionFeedbackKind.SAVED) 0.4f else 1f) }
            LaunchedEffect(active.id, motionEnabled) {
                if (motionEnabled && active.kind == ActionFeedbackKind.SAVED) {
                    iconPop.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.45f,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = containerColor,
                contentColor = contentColor,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                ) {
                    when (active.kind) {
                        ActionFeedbackKind.LOADING -> {
                            CircularProgressIndicator(
                                strokeWidth = 2.2.dp,
                                color = contentColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        ActionFeedbackKind.SAVED -> {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = iconPop.value
                                        scaleY = iconPop.value
                                    },
                            )
                        }
                        ActionFeedbackKind.DELETED -> {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        ActionFeedbackKind.ERROR -> {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        ActionFeedbackKind.INFO -> {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    Text(
                        text = active.text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
