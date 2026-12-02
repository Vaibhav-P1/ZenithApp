package com.example.zenith.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.zenith.R
import com.example.zenith.ui.theme.*

/** Whether the banner's auto-dismiss countdown should run right now. */
fun bannerCountdownRuns(hasPending: Boolean, noteSheetOpen: Boolean, coveredByModal: Boolean): Boolean =
    hasPending && !noteSheetOpen && !coveredByModal

// "25 min of Physics saved" with an Add note action (Part 5, canvas board "Home").
// The session is already stored before this shows; it only offers the optional note.
@Composable
fun SavedBanner(
    visible: Boolean,
    minutes: Int,
    subject: String,
    onAddNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    AnimatedVisibility(
        visible = visible,
        enter = if (reduced) fadeIn(tween(ZenithMotion.QUICK))
                else slideInVertically(tween(ZenithMotion.EMPHASIZED, easing = ZenithMotion.Emphasized)) { -it } + fadeIn(),
        exit = if (reduced) fadeOut(tween(ZenithMotion.QUICK))
               else slideOutVertically(tween(ZenithMotion.STANDARD)) { -it / 2 } + fadeOut(tween(ZenithMotion.STANDARD)),
        modifier = modifier
    ) {
        val tick = remember { Animatable(if (reduced) 1f else 0f) }
        LaunchedEffect(Unit) {
            tick.animateTo(1f, ZenithMotion.springSoft())
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = ZenithSpacing.gutter, vertical = 8.dp)
                .clip(ShapeMedium)
                .background(ZenithContainerHigh)
                .border(1.dp, ZenithEmerald.copy(alpha = 0.35f), ShapeMedium)
                .padding(start = 16.dp, end = 4.dp)
                .heightIn(min = 56.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        ) {
            Icon(
                Icons.Rounded.Check, contentDescription = null, tint = ZenithEmerald,
                modifier = Modifier.size(22.dp).graphicsLayer {
                    scaleX = tick.value; scaleY = tick.value; alpha = tick.value.coerceIn(0f, 1f)
                }
            )
            Text(
                stringResource(R.string.saved_banner_text, minutes.coerceAtLeast(1), subject),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = ZenithPlatinum,
                modifier = Modifier.weight(1f)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(ShapePill)
                    .clickable(role = Role.Button, onClick = onAddNote)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    stringResource(R.string.saved_banner_add_note),
                    style = MaterialTheme.typography.labelLarge,
                    color = ZenithSilver
                )
            }
        }
    }
}
