package com.example.myvoronesh.features.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.myvoronesh.core.platform.AchievementShareCardData
import com.example.myvoronesh.core.platform.rememberAchievementCardSharer
import com.example.myvoronesh.core.ui.components.AmbientGlowBackground
import com.example.myvoronesh.core.ui.components.HighlightPillText
import com.example.myvoronesh.core.ui.components.PrimaryPillButton
import com.example.myvoronesh.core.ui.components.SectionEyebrow
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import com.example.myvoronesh.core.ui.theme.QuestPalette
import com.example.myvoronesh.data.remote.LeaderboardEntryDto
import com.example.myvoronesh.features.goals.models.AchievementItem
import com.example.myvoronesh.features.goals.models.Goal
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.common_close
import myvoronesh.shared.generated.resources.common_retry
import myvoronesh.shared.generated.resources.goals_achievement_points
import myvoronesh.shared.generated.resources.goals_achievements_eyebrow
import myvoronesh.shared.generated.resources.goals_completed_label
import myvoronesh.shared.generated.resources.goals_empty
import myvoronesh.shared.generated.resources.goals_hero
import myvoronesh.shared.generated.resources.goals_leaderboard_empty
import myvoronesh.shared.generated.resources.goals_leaderboard_meta
import myvoronesh.shared.generated.resources.goals_leaderboard_score
import myvoronesh.shared.generated.resources.goals_progress_by_quests
import myvoronesh.shared.generated.resources.goals_share_card_chooser
import myvoronesh.shared.generated.resources.goals_share_card_cta
import myvoronesh.shared.generated.resources.goals_share_card_failed
import myvoronesh.shared.generated.resources.goals_share_card_in_progress
import myvoronesh.shared.generated.resources.goals_share_card_message
import myvoronesh.shared.generated.resources.goals_share_card_streak
import myvoronesh.shared.generated.resources.goals_share_card_title
import myvoronesh.shared.generated.resources.goals_share_card_unlocked
import myvoronesh.shared.generated.resources.goals_streak_badge
import myvoronesh.shared.generated.resources.goals_tab_achievements
import myvoronesh.shared.generated.resources.goals_tab_leaderboard
import myvoronesh.shared.generated.resources.goals_title
import myvoronesh.shared.generated.resources.profile_default_name
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private enum class GoalsSubTab { ACHIEVEMENTS, LEADERBOARD }

@Composable
fun GoalsScreen(
    viewModel: GoalsViewModel = koinViewModel(),
    explorerName: String? = null
) {
    val state by viewModel.uiState.collectAsState()
    val tokens = MyVoroneshTheme.colors

    var activeTab by remember { mutableStateOf(GoalsSubTab.ACHIEVEMENTS) }
    var shareTarget by remember { mutableStateOf<AchievementItem?>(null) }

    LaunchedEffect(Unit) {
        viewModel.loadGoals()
    }

    val featuredAchievements = state.achievements.filter { it.featured }
    val gridAchievements = state.achievements.filterNot { it.featured }.chunked(2)

    AmbientGlowBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 16.dp,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SectionEyebrow(text = stringResource(Res.string.goals_title))
                        Spacer(modifier = Modifier.height(6.dp))
                        HighlightPillText(
                            markupText = stringResource(Res.string.goals_hero),
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 32.sp,
                                lineHeight = 36.sp
                            ),
                            uppercase = true
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = tokens.card,
                        border = BorderStroke(1.dp, tokens.lineStrong)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = tokens.yellow,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(
                                    Res.string.goals_streak_badge,
                                    state.streakDays,
                                    state.longestStreakDays
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.text,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(tokens.card)
                        .border(1.dp, tokens.lineStrong, CircleShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(
                        GoalsSubTab.ACHIEVEMENTS to stringResource(Res.string.goals_tab_achievements),
                        GoalsSubTab.LEADERBOARD to stringResource(Res.string.goals_tab_leaderboard)
                    )
                    tabs.forEach { (tab, label) ->
                        val active = activeTab == tab
                        Surface(
                            onClick = { activeTab = tab },
                            shape = CircleShape,
                            color = if (active) tokens.yellow else tokens.card,
                            contentColor = if (active) tokens.onYellow else tokens.muted,
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (activeTab == GoalsSubTab.ACHIEVEMENTS) {
                if (state.isLoading && state.statistics.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = tokens.yellow)
                        }
                    }
                } else if (!state.error.isNullOrBlank() && state.statistics.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = state.error!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.danger,
                                    textAlign = TextAlign.Center
                                )
                                PrimaryPillButton(
                                    text = stringResource(Res.string.common_retry),
                                    onClick = viewModel::loadGoals,
                                    height = 44.dp
                                )
                            }
                        }
                    }
                } else {
                    // 3-column summary stats
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            state.statistics.forEach { stat ->
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = tokens.card,
                                    border = BorderStroke(1.dp, tokens.lineStrong),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = stat.value,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = stat.color,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = stat.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Segmented Canvas Donut + 6-Quest Legend
                    item {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = stringResource(Res.string.goals_progress_by_quests),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.text,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                SegmentedQuestDonut(
                                    quests = state.questsProgress,
                                    overallProgress = state.overallProgress,
                                    centerLabel = stringResource(Res.string.goals_completed_label)
                                )

                                if (state.questsProgress.isEmpty()) {
                                    Text(
                                        text = stringResource(Res.string.goals_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.muted
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        state.questsProgress.forEach { goal ->
                                            val accent = QuestPalette.accentFor(goal.id, tokens.isDark)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(accent)
                                                    )
                                                    Text(
                                                        text = goal.name,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = tokens.text,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = "${goal.completed}/${goal.total}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = accent,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.achievements.isNotEmpty()) {
                        item {
                            SectionEyebrow(text = stringResource(Res.string.goals_achievements_eyebrow))
                        }

                        items(featuredAchievements, key = { it.id }) { item ->
                            FeaturedAchievementCard(
                                item = item,
                                onShare = { shareTarget = item }
                            )
                        }

                        items(gridAchievements) { rowPair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowPair.forEach { item ->
                                    GridAchievementCard(
                                        item = item,
                                        onShare = { shareTarget = item },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowPair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            } else {
                // Leaderboard Tab
                state.currentUserRank?.let { me ->
                    item {
                        LeaderboardRowCard(entry = me, highlight = true)
                    }
                }

                if (state.leaderboard.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(Res.string.goals_leaderboard_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                } else {
                    items(state.leaderboard, key = { it.userId }) { entry ->
                        LeaderboardRowCard(
                            entry = entry,
                            highlight = entry.userId == state.currentUserRank?.userId
                        )
                    }
                }
            }
        }
    }

    val cardTarget = shareTarget
    if (cardTarget != null) {
        AchievementShareDialog(
            item = cardTarget,
            explorerName = explorerName?.takeIf { it.isNotBlank() }
                ?: state.currentUserRank?.name
                ?: stringResource(Res.string.profile_default_name),
            streakDays = state.streakDays,
            onDismiss = { shareTarget = null }
        )
    }
}

@Composable
private fun AchievementShareDialog(
    item: AchievementItem,
    explorerName: String,
    streakDays: Int,
    onDismiss: () -> Unit
) {
    val tokens = MyVoroneshTheme.colors
    val sharer = rememberAchievementCardSharer()
    var shareError by remember { mutableStateOf(false) }

    val badgeText = if (item.unlocked) {
        stringResource(Res.string.goals_share_card_unlocked)
    } else {
        stringResource(Res.string.goals_share_card_in_progress)
    }
    val streakBadge = stringResource(Res.string.goals_share_card_streak, streakDays)
    val rewardBadge = stringResource(Res.string.goals_achievement_points, item.pointsReward)
    val chooserTitle = stringResource(Res.string.goals_share_card_chooser)
    val shareMessage = stringResource(
        Res.string.goals_share_card_message,
        item.title,
        "${item.current}/${item.target}"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = tokens.card,
            border = BorderStroke(1.dp, if (item.unlocked) tokens.yellow else tokens.lineStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionEyebrow(text = stringResource(Res.string.goals_share_card_title))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(Res.string.common_close),
                            tint = tokens.muted
                        )
                    }
                }

                // Styled visual preview matching exported 1080x1350 PNG
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF151821),
                    border = BorderStroke(
                        1.5.dp,
                        if (item.unlocked) tokens.yellow else Color(0xFF2E3342)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = CircleShape, color = tokens.yellow) {
                                Text(
                                    text = "MyVORONESH",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF111318),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.unlocked) Color(0xFFA8FFA6) else Color(0xFFB4BAC9),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (item.unlocked) tokens.yellow else Color(0xFF242937),
                                modifier = Modifier.size(50.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = achievementIcon(item.iconName),
                                        contentDescription = null,
                                        tint = if (item.unlocked) Color(0xFF111318) else Color(0xFF8A91A3),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "${item.current}/${item.target}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.yellow,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = explorerName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFB4BAC9)
                                )
                            }
                        }

                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFC2C7D6)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = streakBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.yellow,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (item.pointsReward > 0) {
                                Text(
                                    text = rewardBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.yellow,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (shareError) {
                    Text(
                        text = stringResource(Res.string.goals_share_card_failed),
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.danger
                    )
                }

                PrimaryPillButton(
                    text = stringResource(Res.string.goals_share_card_cta),
                    onClick = {
                        val ok = sharer(
                            AchievementShareCardData(
                                id = item.id,
                                title = item.title,
                                subtitle = item.subtitle,
                                progressLabel = "${item.current}/${item.target}",
                                unlocked = item.unlocked,
                                explorerName = explorerName,
                                streakDays = streakDays,
                                pointsReward = item.pointsReward,
                                unlockedBadgeLabel = badgeText,
                                streakBadgeLabel = streakBadge,
                                rewardBadgeLabel = rewardBadge,
                                chooserTitle = chooserTitle,
                                shareMessage = shareMessage
                            )
                        )
                        shareError = !ok
                        if (ok) onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun LeaderboardRowCard(
    entry: LeaderboardEntryDto,
    highlight: Boolean
) {
    val tokens = MyVoroneshTheme.colors

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (highlight) tokens.yellow.copy(alpha = 0.14f) else tokens.card,
        border = BorderStroke(
            1.dp,
            if (highlight) tokens.yellow else tokens.lineStrong
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (entry.rank <= 3) tokens.yellow else tokens.card2,
                contentColor = if (entry.rank <= 3) tokens.onYellow else tokens.text,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#${entry.rank}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.text,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        Res.string.goals_leaderboard_meta,
                        entry.visitedPoints,
                        entry.achievementsCount,
                        entry.streakDays
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.muted
                )
            }

            Text(
                text = stringResource(Res.string.goals_leaderboard_score, entry.totalScore),
                style = MaterialTheme.typography.titleSmall,
                color = tokens.yellow,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SegmentedQuestDonut(
    quests: List<Goal>,
    overallProgress: Int,
    centerLabel: String
) {
    val tokens = MyVoroneshTheme.colors

    Box(
        modifier = Modifier.size(188.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 18.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = tokens.line,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx)
            )

            val totalAll = quests.sumOf { it.total.coerceAtLeast(1) }.coerceAtLeast(1)
            val gapDegrees = if (quests.size > 1) 4f else 0f
            var cursor = -90f

            quests.forEach { goal ->
                val sliceTotal = goal.total.coerceAtLeast(1)
                val fullSliceAngle = (sliceTotal.toFloat() / totalAll.toFloat()) * 360f
                val usableAngle = (fullSliceAngle - gapDegrees).coerceAtLeast(0f)
                val doneRatio = if (goal.total > 0) {
                    (goal.completed.toFloat() / goal.total.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val accent = QuestPalette.accentFor(goal.id, tokens.isDark)

                drawArc(
                    color = accent.copy(alpha = 0.16f),
                    startAngle = cursor,
                    sweepAngle = usableAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                if (doneRatio > 0f) {
                    drawArc(
                        color = accent,
                        startAngle = cursor,
                        sweepAngle = (usableAngle * doneRatio).coerceAtLeast(2f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                cursor += fullSliceAngle
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$overallProgress%",
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp),
                color = tokens.text,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.muted
            )
        }
    }
}

@Composable
private fun FeaturedAchievementCard(
    item: AchievementItem,
    onShare: () -> Unit
) {
    val tokens = MyVoroneshTheme.colors
    val accent = if (item.unlocked) tokens.yellow else tokens.muted

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = tokens.card,
        border = BorderStroke(
            1.dp,
            if (item.unlocked) tokens.yellow.copy(alpha = 0.65f) else tokens.lineStrong
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (item.unlocked) tokens.yellow else tokens.card2,
                contentColor = if (item.unlocked) tokens.onYellow else tokens.muted,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = achievementIcon(item.iconName),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.text,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${item.current}/${item.target}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onShare, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(Res.string.goals_share_card_cta),
                                tint = accent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.muted
                )
                if (item.pointsReward > 0) {
                    Text(
                        text = stringResource(Res.string.goals_achievement_points, item.pointsReward),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                LinearProgressIndicator(
                    progress = { item.progress },
                    color = if (item.unlocked) tokens.yellow else tokens.lineStrong,
                    trackColor = tokens.line,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )
            }
        }
    }
}

@Composable
private fun GridAchievementCard(
    item: AchievementItem,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = MyVoroneshTheme.colors

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = tokens.card,
        border = BorderStroke(
            1.dp,
            if (item.unlocked) tokens.yellow.copy(alpha = 0.65f) else tokens.lineStrong
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (item.unlocked) tokens.yellow else tokens.card2,
                    contentColor = if (item.unlocked) tokens.onYellow else tokens.muted,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = achievementIcon(item.iconName),
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${item.current}/${item.target}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.unlocked) tokens.yellow else tokens.muted,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onShare, modifier = Modifier.size(24.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(Res.string.goals_share_card_cta),
                            tint = if (item.unlocked) tokens.yellow else tokens.muted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = tokens.text,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            LinearProgressIndicator(
                progress = { item.progress },
                color = if (item.unlocked) tokens.yellow else tokens.lineStrong,
                trackColor = tokens.line,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
            )
        }
    }
}

private fun achievementIcon(iconName: String): ImageVector = when (iconName) {
    "footprints" -> Icons.AutoMirrored.Rounded.DirectionsWalk
    "landmark" -> Icons.Rounded.AccountBalance
    "trophy" -> Icons.Rounded.EmojiEvents
    "compass" -> Icons.Rounded.Explore
    "camera" -> Icons.Rounded.PhotoCamera
    "award" -> Icons.Rounded.WorkspacePremium
    "book" -> Icons.AutoMirrored.Rounded.MenuBook
    "music" -> Icons.Rounded.MusicNote
    "trees" -> Icons.Rounded.Park
    "palette" -> Icons.Rounded.Palette
    else -> Icons.Rounded.AutoAwesome
}
