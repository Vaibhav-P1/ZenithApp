package com.example.zenith.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import com.example.zenith.ui.theme.LocalMotionPolicy
import com.example.zenith.ui.theme.MotionPolicy
import com.example.zenith.ui.theme.ZenithMotion

/** Shrinks to 96% while pressed. Pass the same interactionSource the clickable uses. */
fun Modifier.pressScale(interactionSource: MutableInteractionSource): Modifier = composed {
    if (LocalMotionPolicy.current == MotionPolicy.Reduced) return@composed this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(ZenithMotion.INSTANT),
        label = "pressScale"
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
}
