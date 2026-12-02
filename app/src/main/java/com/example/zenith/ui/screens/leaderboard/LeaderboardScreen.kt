package com.example.zenith.ui.screens.leaderboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.R
import com.example.zenith.domain.leaderboard.BoardWindow
import com.example.zenith.domain.leaderboard.RankGap
import com.example.zenith.domain.model.LeaderboardEntry
import com.example.zenith.domain.model.LeaderboardPeriod
import com.example.zenith.ui.components.ZenithSegmentedControl
import com.example.zenith.ui.theme.*
import com.example.zenith.ui.util.formatDuration
import com.example.zenith.viewmodel.LeaderboardViewModel

// ─────────────────────────────────────────────────────────────────────────────
// LeaderboardScreen — the wrapper reads the view model; LeaderboardContent is stateless so it
// can be shown with fake data.
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun LeaderboardScreen(
    viewModel: LeaderboardViewModel = hiltViewModel()
) {
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val entries        by viewModel.leaderboardEntries.collectAsStateWithLifecycle()
    val isLoading      by viewModel.isLoading.collectAsStateWithLifecycle()
    val loadError      by viewModel.loadError.collectAsStateWithLifecycle()
    val isRefreshing   by viewModel.isRefreshing.collectAsStateWithLifecycle()

    LeaderboardContent(
        period = selectedPeriod,
        entries = entries,
        isLoading = isLoading,
        loadError = loadError,
        onPeriodSelect = viewModel::onPeriodSelect,
        onRetry = viewModel::retry,
        isRefreshing = isRefreshing,
        onRefresh = viewModel::refresh
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardContent(
    period: LeaderboardPeriod,
    entries: List<LeaderboardEntry>,
    isLoading: Boolean,
    loadError: Boolean,
    onPeriodSelect: (LeaderboardPeriod) -> Unit,
    onRetry: () -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = onRetry
) {
    val me = entries.firstOrNull { it.isCurrentUser }
    val window = BoardWindow.of(entries)

    Box(
        modifier = Modifier.fillMaxSize().background(ZenithBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = ZenithSpacing.gutter)
                .padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.leaderboard_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ZenithPlatinum
                )
                Text(
                    text = stringResource(R.string.leaderboard_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZenithMuted
                )
            }

            ZenithSegmentedControl(
                options = LeaderboardPeriod.entries,
                selected = period,
                label = { stringResource(it.tabLabel()) },
                onSelect = onPeriodSelect
            )

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when {
                // Shimmering placeholder rows instead of a bare spinner.
                isLoading -> SkeletonBoard()

                // Could not load: say so and offer a retry, never show it as "empty".
                loadError -> CenteredState {
                    Text(stringResource(R.string.leaderboard_error_title), style = MaterialTheme.typography.titleMedium, color = ZenithSilver, textAlign = TextAlign.Center)
                    Text(stringResource(R.string.leaderboard_error_message), style = MaterialTheme.typography.bodyMedium, color = ZenithMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                    TextButton(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) {
                        Text(stringResource(R.string.action_retry))
                    }
                }

                entries.isEmpty() -> CenteredState {
                    Text(stringResource(R.string.leaderboard_empty_title), style = MaterialTheme.typography.titleMedium, color = ZenithSilver)
                    Text(stringResource(R.string.leaderboard_empty_message), style = MaterialTheme.typography.bodyMedium, color = ZenithMuted, modifier = Modifier.padding(top = 6.dp))
                }

                else -> {
                    YourRankCard(me = me, gap = RankGap.of(entries))
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 120.dp),   // clears the floating nav
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(
                                text = stringResource(period.topLabel()),
                                style = MaterialTheme.typography.labelMedium,
                                color = ZenithMuted,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        // Rows are keyed by account, so after a refresh they slide to their new ranks.
                        itemsIndexed(window.top, key = { _, it -> it.userId }) { index, entry ->
                            LeaderboardRow(entry, Modifier.animateItem(placementSpec = rowPlacement()).staggerIn(index, period))
                        }
                        window.gap?.let { gap -> item(key = "gap") { GapMarker(gap) } }
                        window.me?.let { mine ->
                            item(key = mine.userId) {
                                LeaderboardRow(mine, Modifier.animateItem(placementSpec = rowPlacement()))
                            }
                        }
                    }
                }
            }
            }
            }
        }
    }
}

@Composable
private fun rowPlacement(): androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset>? =
    if (LocalMotionPolicy.current == MotionPolicy.Reduced) null
    else tween(600, easing = ZenithMotion.Emphasized)

// The first 8 rows rise in 50 ms apart when the board opens or the period changes.
@Composable
private fun Modifier.staggerIn(index: Int, period: LeaderboardPeriod): Modifier {
    if (index >= 8 || LocalMotionPolicy.current == MotionPolicy.Reduced) return this
    val progress = remember(period) { Animatable(0f) }
    LaunchedEffect(period) {
        progress.animateTo(1f, tween(480, delayMillis = index * 50, easing = ZenithMotion.Emphasized))
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 14.dp.toPx()
    }
}

// Placeholder rank card and rows that shimmer while the board loads; still with animations off.
@Composable
private fun SkeletonBoard() {
    val loading = stringResource(R.string.leaderboard_loading)
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val shimmer = if (reduced) 0.6f else rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.35f, targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "skeletonAlpha"
    ).value
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = loading }
    ) {
        Box(Modifier.fillMaxWidth().height(84.dp).graphicsLayer { alpha = shimmer }.clip(ShapeLarge).background(ZenithSurfaceVar))
        Spacer(Modifier.height(6.dp))
        repeat(6) {
            Box(Modifier.fillMaxWidth().height(60.dp).graphicsLayer { alpha = shimmer }.clip(ShapeMedium).background(ZenithSurface))
        }
    }
}

@Composable
private fun CenteredState(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(bottom = 120.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

private fun LeaderboardPeriod.tabLabel() = when (this) {
    LeaderboardPeriod.DAILY    -> R.string.leaderboard_tab_today
    LeaderboardPeriod.WEEKLY   -> R.string.leaderboard_tab_week
    LeaderboardPeriod.MONTHLY  -> R.string.leaderboard_tab_month
    LeaderboardPeriod.ALL_TIME -> R.string.leaderboard_tab_all_time
}

private fun LeaderboardPeriod.topLabel() = when (this) {
    LeaderboardPeriod.DAILY    -> R.string.leaderboard_top_today
    LeaderboardPeriod.WEEKLY   -> R.string.leaderboard_top_week
    LeaderboardPeriod.MONTHLY  -> R.string.leaderboard_top_month
    LeaderboardPeriod.ALL_TIME -> R.string.leaderboard_top_all_time
}

// ── Your rank: amber outline ─────────────────────────────────────────────────

@Composable
private fun YourRankCard(me: LeaderboardEntry?, gap: RankGap?) {
    if (me == null) {
        // Signed in but not on the board: a hint instead of a rank.
        Text(
            text = stringResource(R.string.leaderboard_not_ranked),
            style = MaterialTheme.typography.bodyMedium,
            color = ZenithSilver,
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeLarge)
                .background(ZenithSurfaceVar)
                .border(1.dp, ZenithBorderSubtle, ShapeLarge)
                .padding(16.dp)
        )
        return
    }
    val duration = formatDuration(me.totalSeconds)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeLarge)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithAmber.copy(alpha = 0.45f), ShapeLarge)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Column {
            Text(stringResource(R.string.leaderboard_your_rank), style = MaterialTheme.typography.labelMedium, color = ZenithAmber, fontWeight = FontWeight.SemiBold)
            // A new rank slides up into place.
            AnimatedContent(
                targetState = me.rank,
                transitionSpec = {
                    (slideInVertically(ZenithMotion.springSoft()) { it } + fadeIn()) togetherWith
                        (slideOutVertically(tween(ZenithMotion.QUICK)) { -it } + fadeOut(tween(ZenithMotion.QUICK)))
                },
                label = "yourRank"
            ) { rank ->
                Text("#$rank", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraLight), color = ZenithPlatinum)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(duration, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Light), color = ZenithPlatinum)
            Text(
                text = if (gap != null) stringResource(R.string.leaderboard_to_reach, formatDuration(gap.secondsToReach), gap.nextRank)
                else stringResource(R.string.leaderboard_you_lead),
                style = MaterialTheme.typography.bodySmall,
                color = ZenithSilver
            )
        }
    }
}

// ── One row ──────────────────────────────────────────────────────────────────

@Composable
private fun LeaderboardRow(entry: LeaderboardEntry, modifier: Modifier = Modifier) {
    val duration = formatDuration(entry.totalSeconds)
    val description = stringResource(
        if (entry.isCurrentUser) R.string.leaderboard_row_description_you else R.string.leaderboard_row_description,
        entry.rank, entry.displayName, duration
    )
    val shape = ShapeMedium
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(shape)
            .background(if (entry.isCurrentUser) Color(0x1AFFFFFF) else ZenithSurface)
            .border(1.dp, if (entry.isCurrentUser) ZenithAmber.copy(alpha = 0.45f) else ZenithBorderSubtle, shape)
            .padding(start = 12.dp, end = 16.dp)
            .clearAndSetSemantics { contentDescription = description }   // one announcement per row
    ) {
        RankMark(entry.rank, entry.isCurrentUser)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(36.dp).clip(CircleShape).background(ZenithSurfaceVar).border(1.dp, ZenithBorderMid, CircleShape)
        ) {
            Text(
                text = entry.displayName.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Light),
                color = ZenithPlatinum
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = entry.displayName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = ZenithPlatinum,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (entry.isCurrentUser) YouPill()
        }
        Text(duration, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Light), color = ZenithPlatinum)
    }
}

// #1 filled platinum, #2 and #3 outlined, the rest plain numbers. No medals, no gold/silver/bronze.
@Composable
private fun RankMark(rank: Int, isMe: Boolean) {
    val number = rank.toString()
    when (rank) {
        1 -> Box(Modifier.size(32.dp).clip(CircleShape).background(ZenithPlatinum), Alignment.Center) {
            Text(number, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ZenithBlack)
        }
        2, 3 -> Box(
            Modifier.size(32.dp).border(1.5.dp, if (rank == 2) ZenithSilver else ZenithMuted, CircleShape),
            Alignment.Center
        ) {
            Text(number, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ZenithPlatinum)
        }
        else -> Box(Modifier.width(32.dp), Alignment.Center) {
            Text(
                number,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isMe) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isMe) ZenithPlatinum else ZenithSilver
            )
        }
    }
}

@Composable
private fun YouPill() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(22.dp)
            .clip(ShapePill)
            .border(1.dp, ZenithAmber.copy(alpha = 0.5f), ShapePill)
            .padding(horizontal = 10.dp)
    ) {
        Text(stringResource(R.string.leaderboard_you), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = ZenithAmber)
    }
}

@Composable
private fun GapMarker(hidden: IntRange) {
    val text = if (hidden.first == hidden.last) stringResource(R.string.leaderboard_rank_between_one, hidden.first)
    else stringResource(R.string.leaderboard_ranks_between, hidden.first, hidden.last)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Spacer(Modifier.weight(1f).height(1.dp).background(ZenithBorderSubtle))
        Text(text, style = MaterialTheme.typography.labelMedium, color = ZenithMuted)
        Spacer(Modifier.weight(1f).height(1.dp).background(ZenithBorderSubtle))
    }
}
