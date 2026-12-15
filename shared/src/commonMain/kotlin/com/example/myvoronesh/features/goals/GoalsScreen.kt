package com.example.myvoronesh.features.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.example.myvoronesh.core.ui.components.AmbientGlowBackground
import com.example.myvoronesh.core.ui.components.HighlightPillText
import com.example.myvoronesh.core.ui.components.PrimaryPillButton
import com.example.myvoronesh.core.ui.components.SectionEyebrow
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import com.example.myvoronesh.core.ui.theme.QuestPalette
import com.example.myvoronesh.features.goals.models.AchievementItem
import com.example.myvoronesh.features.goals.models.Goal
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.common_retry
import myvoronesh.shared.generated.resources.goals_achievements_eyebrow
import myvoronesh.shared.generated.resources.goals_completed_label
import myvoronesh.shared.generated.resources.goals_empty
import myvoronesh.shared.generated.resources.goals_hero
import myvoronesh.shared.generated.resources.goals_progress_by_quests
import myvoronesh.shared.generated.resources.goals_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun GoalsScreen(
    viewModel: GoalsViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val tokens = MyVoroneshTheme.colors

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
                Column {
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
            }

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

                // Achievements header
                if (state.achievements.isNotEmpty()) {
                    item {
                        SectionEyebrow(text = stringResource(Res.string.goals_achievements_eyebrow))
                    }

                    // Featured full-width achievements (3)
                    items(featuredAchievements, key = { it.id }) { item ->
                        FeaturedAchievementCard(item = item)
                    }

                    // Remaining 7 achievements in 2-column grid
                    items(gridAchievements) { rowPair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowPair.forEach { item ->
                                GridAchievementCard(
                                    item = item,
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

            // Base ring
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

                // Faint track per quest segment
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
private fun FeaturedAchievementCard(item: AchievementItem) {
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
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${item.current}/${item.target}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.muted
                )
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
                Text(
                    text = "${item.current}/${item.target}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.unlocked) tokens.yellow else tokens.muted,
                    fontWeight = FontWeight.Bold
                )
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
