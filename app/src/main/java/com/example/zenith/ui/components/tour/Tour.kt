package com.example.zenith.ui.components.tour

import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.zenith.R
import com.example.zenith.domain.onboarding.TourFlow
import com.example.zenith.domain.onboarding.TourTarget
import com.example.zenith.ui.theme.LocalMotionPolicy
import com.example.zenith.ui.theme.MotionPolicy
import com.example.zenith.ui.theme.ShapeMedium
import com.example.zenith.ui.theme.ZenithBorderMid
import com.example.zenith.ui.theme.ZenithMotion
import com.example.zenith.ui.theme.ZenithMuted
import com.example.zenith.ui.theme.ZenithPlatinum
import com.example.zenith.ui.theme.ZenithSilver
import com.example.zenith.ui.theme.ZenithSpacing
import com.example.zenith.ui.theme.ZenithSurface

// ─────────────────────────────────────────────────────────────────────────────
// Guided tour: a dim layer with a cut-out around a real control and a short tip.
// Controls opt in with Modifier.tourTarget(...); the overlay reads their positions.
// ─────────────────────────────────────────────────────────────────────────────

/** Where each tagged control is on screen, which one the tour shows, and how to replay it. */
@Stable
class TourController(val replay: () -> Unit) {
    internal val bounds = mutableStateMapOf<TourTarget, Rect>()
    var active: TourTarget? by mutableStateOf(null)
        internal set
}

val LocalTour = staticCompositionLocalOf<TourController?> { null }

/** Marks this control as a tour stop; it scrolls into view when its step comes up. */
fun Modifier.tourTarget(target: TourTarget): Modifier = composed {
    val tour = LocalTour.current ?: return@composed this
    val requester = remember { BringIntoViewRequester() }
    DisposableEffect(tour, target) { onDispose { tour.bounds.remove(target) } }
    LaunchedEffect(tour.active == target) {
        if (tour.active == target) requester.bringIntoView()
    }
    this
        .bringIntoViewRequester(requester)
        .onGloballyPositioned { tour.bounds[target] = it.boundsInRoot() }
}

@Composable
fun TourOverlay(
    controller: TourController,
    stepIndex: Int,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val step = TourFlow.steps[stepIndex]
    LaunchedEffect(step.target) { controller.active = step.target }
    DisposableEffect(Unit) { onDispose { controller.active = null } }

    val target = controller.bounds[step.target]
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val pad = with(LocalDensity.current) { 8.dp.toPx() }
    val hole = target?.inflate(pad)
    // The cut-out glides from one control to the next (jumps with animations off).
    val shown by animateValueAsState(
        targetValue = hole ?: Rect.Zero,
        typeConverter = Rect.VectorConverter,
        animationSpec = tween(if (reduced) 0 else ZenithMotion.STANDARD, easing = ZenithMotion.Emphasized),
        label = "tourHole"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Swallows every touch outside the tip, so nothing underneath is pressed by mistake.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            drawRect(Color.Black.copy(alpha = 0.78f))
            if (hole != null) {
                val corner = CornerRadius(20.dp.toPx())
                drawRoundRect(
                    color = Color.Transparent, topLeft = shown.topLeft, size = shown.size,
                    cornerRadius = corner, blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = ZenithPlatinum.copy(alpha = 0.7f), topLeft = shown.topLeft, size = shown.size,
                    cornerRadius = corner, style = Stroke(1.5.dp.toPx())
                )
            }
        }

        val density = LocalDensity.current
        val safe = WindowInsets.safeDrawing
        TipCard(
            stepIndex = stepIndex,
            onNext = onNext,
            onSkip = onSkip,
            modifier = Modifier
                .padding(horizontal = ZenithSpacing.gutter)
                .placeNear(hole, top = safe.getTop(density), bottom = safe.getBottom(density))
        )
    }
}

// Under the control when it sits in the top half of the screen, above it otherwise; centred
// while the control has not been laid out yet (for example right after switching tabs).
// The overlay fills the window from its top-left corner, so window coordinates apply directly;
// [top] and [bottom] keep the tip clear of the status and navigation bars.
private fun Modifier.placeNear(hole: Rect?, top: Int, bottom: Int): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    layout(width, height) {
        val gap = 16.dp.roundToPx()
        val x = (width - placeable.width) / 2
        val y = when {
            hole == null -> (height - placeable.height) / 2
            hole.center.y < height / 2 -> hole.bottom.toInt() + gap
            else -> hole.top.toInt() - gap - placeable.height
        }.coerceIn(top, (height - bottom - placeable.height).coerceAtLeast(top))
        placeable.place(x, y)
    }
}

@Composable
private fun TipCard(stepIndex: Int, onNext: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    val total = TourFlow.steps.size
    val (title, body) = tipText(TourFlow.steps[stepIndex].target)
    val last = stepIndex == total - 1
    Column(
        modifier = modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .background(ZenithSurface, ShapeMedium)
            .border(1.dp, ZenithBorderMid, ShapeMedium)
            .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            stringResource(R.string.tour_step_count, stepIndex + 1, total),
            style = MaterialTheme.typography.labelMedium,
            color = ZenithMuted
        )
        Text(
            title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = ZenithPlatinum
        )
        Text(body, style = MaterialTheme.typography.bodyMedium, color = ZenithSilver, modifier = Modifier.padding(end = 8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            if (!last) {
                TextButton(onClick = onSkip) {
                    Text(stringResource(R.string.tour_skip), style = MaterialTheme.typography.labelLarge, color = ZenithMuted)
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onNext) {
                Text(
                    stringResource(if (last) R.string.tour_done else R.string.tour_next),
                    style = MaterialTheme.typography.labelLarge,
                    color = ZenithPlatinum
                )
            }
        }
    }
}

@Composable
private fun tipText(target: TourTarget): Pair<String, String> = when (target) {
    TourTarget.START -> stringResource(R.string.tour_start_title) to stringResource(R.string.tour_start_body)
    TourTarget.SUBJECTS -> stringResource(R.string.tour_subjects_title) to stringResource(R.string.tour_subjects_body)
    TourTarget.FIRST_SUBJECT -> stringResource(R.string.tour_delete_title) to stringResource(R.string.tour_delete_body)
    TourTarget.NAV_ANALYTICS -> stringResource(R.string.tour_analytics_title) to stringResource(R.string.tour_analytics_body)
    TourTarget.NAV_LEADERBOARD -> stringResource(R.string.tour_leaderboard_title) to stringResource(R.string.tour_leaderboard_body)
    TourTarget.HISTORY -> stringResource(R.string.tour_history_title) to stringResource(R.string.tour_history_body)
    TourTarget.SHARE_CARD -> stringResource(R.string.tour_share_title) to stringResource(R.string.tour_share_body)
}
