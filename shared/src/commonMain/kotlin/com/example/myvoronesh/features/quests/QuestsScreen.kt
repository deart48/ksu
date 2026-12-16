package com.example.myvoronesh.features.quests

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myvoronesh.core.ui.components.AmbientGlowBackground
import com.example.myvoronesh.core.ui.components.BackIconButton
import com.example.myvoronesh.core.ui.components.HighlightPillText
import com.example.myvoronesh.core.ui.components.PrimaryPillButton
import com.example.myvoronesh.core.ui.components.QuestMarkDot
import com.example.myvoronesh.core.ui.components.SectionEyebrow
import com.example.myvoronesh.core.ui.components.TonedImage
import com.example.myvoronesh.core.ui.components.TonedRemoteImage
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import com.example.myvoronesh.core.ui.theme.QuestPalette
import com.example.myvoronesh.features.map.MapViewModel
import com.example.myvoronesh.features.map.models.QuestPoint
import com.example.myvoronesh.features.quests.models.Quest
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.common_back
import myvoronesh.shared.generated.resources.poi_detail_duration
import myvoronesh.shared.generated.resources.quest_detail_completed_cta
import myvoronesh.shared.generated.resources.quest_detail_header
import myvoronesh.shared.generated.resources.quest_detail_open_map
import myvoronesh.shared.generated.resources.quest_detail_points_eyebrow
import myvoronesh.shared.generated.resources.quest_detail_progress
import myvoronesh.shared.generated.resources.quest_offline_download
import myvoronesh.shared.generated.resources.quest_offline_download_failed
import myvoronesh.shared.generated.resources.quest_offline_downloaded
import myvoronesh.shared.generated.resources.quest_offline_downloaded_badge
import myvoronesh.shared.generated.resources.quest_offline_downloading
import myvoronesh.shared.generated.resources.quest_offline_saved_summary
import myvoronesh.shared.generated.resources.quests_add_pill
import myvoronesh.shared.generated.resources.quests_added_pill
import myvoronesh.shared.generated.resources.quests_hero
import myvoronesh.shared.generated.resources.quests_start_route_cta
import myvoronesh.shared.generated.resources.quests_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun QuestsScreen(
    onOpenQuestDetail: (String) -> Unit,
    onStartRouteOnMap: () -> Unit,
    questsViewModel: QuestsViewModel = koinViewModel(),
    mapViewModel: MapViewModel = koinViewModel()
) {
    val quests by questsViewModel.allQuests.collectAsState()
    val selectedIds by questsViewModel.selectedQuestIds.collectAsState()
    val offlineDownloadedIds by questsViewModel.offlineDownloadedQuestIds.collectAsState()
    val mapState by mapViewModel.uiState.collectAsState()
    val tokens = MyVoroneshTheme.colors

    val selectedCount = selectedIds.size

    AmbientGlowBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 16.dp,
                    bottom = if (selectedCount > 0) 176.dp else 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            SectionEyebrow(text = stringResource(Res.string.quests_title))
                            Spacer(modifier = Modifier.height(6.dp))
                            HighlightPillText(
                                markupText = stringResource(Res.string.quests_hero),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontSize = 32.sp,
                                    lineHeight = 36.sp
                                ),
                                uppercase = true
                            )
                        }

                        if (selectedCount > 0) {
                            Surface(
                                shape = CircleShape,
                                color = tokens.yellow,
                                contentColor = tokens.onYellow
                            ) {
                                Text(
                                    text = "$selectedCount / ${quests.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                items(quests, key = { it.id }) { quest ->
                    val isSelected = quest.id in selectedIds
                    val questPoints = mapState.questPoints.filter { it.questId == quest.id }
                    val doneCount = questPoints.count { it.visited }.takeIf { questPoints.isNotEmpty() }
                        ?: quest.completedPoints
                    val totalCount = questPoints.size.takeIf { it > 0 } ?: quest.totalPoints

                    QuestCardItem(
                        quest = quest,
                        isSelected = isSelected,
                        isOfflineDownloaded = quest.id in offlineDownloadedIds,
                        doneCount = doneCount,
                        totalCount = totalCount,
                        onOpenDetail = { onOpenQuestDetail(quest.id) },
                        onToggleSelect = { questsViewModel.toggleQuestSelection(quest.id) }
                    )
                }
            }

            if (selectedCount > 0) {
                PrimaryPillButton(
                    text = stringResource(Res.string.quests_start_route_cta),
                    onClick = onStartRouteOnMap,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 104.dp)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun QuestCardItem(
    quest: Quest,
    isSelected: Boolean,
    isOfflineDownloaded: Boolean,
    doneCount: Int,
    totalCount: Int,
    onOpenDetail: () -> Unit,
    onToggleSelect: () -> Unit
) {
    val tokens = MyVoroneshTheme.colors
    val accent = QuestPalette.accentFor(quest.id, tokens.isDark)

    Surface(
        onClick = onOpenDetail,
        shape = RoundedCornerShape(26.dp),
        color = tokens.card,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) tokens.yellow else tokens.lineStrong
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            ) {
                if (!quest.imageUrl.isNullOrBlank()) {
                    TonedRemoteImage(
                        model = quest.imageUrl,
                        contentDescription = quest.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    TonedImage(
                        painter = painterResource(quest.imageRes),
                        contentDescription = quest.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, tokens.card.copy(alpha = 0.9f))
                            )
                        )
                )

                Surface(
                    shape = CircleShape,
                    color = tokens.bg.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuestMarkDot(accentColor = accent, size = 16.dp)
                        Text(
                            text = if (totalCount > 0) "$doneCount / $totalCount" else "${quest.estimatedTimeMinutes} мин",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.text
                        )
                    }
                }

                Surface(
                    onClick = onToggleSelect,
                    shape = CircleShape,
                    color = if (isSelected) tokens.yellow else tokens.bg.copy(alpha = 0.85f),
                    contentColor = if (isSelected) tokens.onYellow else tokens.text,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) tokens.yellow else tokens.lineStrong
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isSelected) {
                                stringResource(Res.string.quests_added_pill)
                            } else {
                                stringResource(Res.string.quests_add_pill)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = quest.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.text,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }

            if (quest.description.isNotBlank() || totalCount > 0) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (quest.description.isNotBlank()) {
                        Text(
                            text = quest.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = tokens.muted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(Res.string.poi_detail_duration, quest.estimatedTimeMinutes),
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.muted
                            )
                            if (isOfflineDownloaded) {
                                Surface(
                                    shape = CircleShape,
                                    color = tokens.success.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, tokens.success.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDone,
                                            contentDescription = null,
                                            tint = tokens.success,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = stringResource(Res.string.quest_offline_downloaded_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.success,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = tokens.yellow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QuestDetailScreen(
    questId: String,
    onBack: () -> Unit,
    onOpenPointOnMap: (QuestPoint) -> Unit,
    onOpenRouteNavigation: (List<QuestPoint>) -> Unit,
    onOpenPoiDetail: (String) -> Unit,
    questsViewModel: QuestsViewModel = koinViewModel(),
    mapViewModel: MapViewModel = koinViewModel()
) {
    val quests by questsViewModel.allQuests.collectAsState()
    val offlineDownloadedIds by questsViewModel.offlineDownloadedQuestIds.collectAsState()
    val downloadingIds by questsViewModel.downloadingQuestIds.collectAsState()
    val lastDownloadResult by questsViewModel.lastDownloadResult.collectAsState()
    val mapState by mapViewModel.uiState.collectAsState()
    val tokens = MyVoroneshTheme.colors

    val isDownloaded = questId in offlineDownloadedIds
    val isDownloading = questId in downloadingIds
    val downloadFeedback = lastDownloadResult?.takeIf { it.questId == questId }

    val quest = quests.find { it.id == questId }
    val questPoints = mapState.questPoints
        .filter { it.questId == questId }
        .sortedBy { it.orderIndex }

    val doneCount = questPoints.count { it.visited }
    val totalCount = questPoints.size
    val progressFrac = if (totalCount > 0) doneCount.toFloat() / totalCount else 0f
    val accent = QuestPalette.accentFor(questId, tokens.isDark)

    AmbientGlowBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 14.dp,
                    bottom = 110.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BackIconButton(
                            onClick = onBack,
                            contentDescription = stringResource(Res.string.common_back)
                        )
                        Surface(
                            shape = CircleShape,
                            color = tokens.card,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QuestMarkDot(accentColor = accent, size = 16.dp)
                                Text(
                                    text = stringResource(Res.string.quest_detail_header),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.text
                                )
                            }
                        }
                    }
                }

                if (quest != null) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .border(1.dp, tokens.lineStrong, RoundedCornerShape(28.dp))
                        ) {
                            if (!quest.imageUrl.isNullOrBlank()) {
                                TonedRemoteImage(
                                    model = quest.imageUrl,
                                    contentDescription = quest.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                TonedImage(
                                    painter = painterResource(quest.imageRes),
                                    contentDescription = quest.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, tokens.bg.copy(alpha = 0.88f))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(18.dp)
                            ) {
                                Text(
                                    text = quest.title,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = tokens.text,
                                    fontWeight = FontWeight.Bold
                                )
                                if (quest.description.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = quest.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.muted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = tokens.card,
                        border = BorderStroke(1.dp, tokens.lineStrong),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(Res.string.quest_detail_progress),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.text,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$doneCount / $totalCount",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progressFrac },
                                color = accent,
                                trackColor = tokens.line,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }

                item {
                    Surface(
                        onClick = {
                            if (!isDownloading) {
                                questsViewModel.downloadQuestOffline(questId)
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = if (isDownloaded) tokens.success.copy(alpha = 0.12f) else tokens.card,
                        border = BorderStroke(
                            1.dp,
                            if (isDownloaded) tokens.success.copy(alpha = 0.55f) else tokens.lineStrong
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (isDownloading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = tokens.yellow
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isDownloaded) {
                                                Icons.Rounded.CloudDone
                                            } else {
                                                Icons.Rounded.CloudDownload
                                            },
                                            contentDescription = null,
                                            tint = if (isDownloaded) tokens.success else tokens.yellow,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Text(
                                        text = when {
                                            isDownloading -> stringResource(Res.string.quest_offline_downloading)
                                            isDownloaded -> stringResource(Res.string.quest_offline_downloaded)
                                            else -> stringResource(Res.string.quest_offline_download)
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.text,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = tokens.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (downloadFeedback != null) {
                                Text(
                                    text = if (downloadFeedback.success) {
                                        stringResource(
                                            Res.string.quest_offline_saved_summary,
                                            downloadFeedback.pointsCached,
                                            downloadFeedback.imagesPrefetched
                                        )
                                    } else {
                                        stringResource(
                                            Res.string.quest_offline_download_failed,
                                            downloadFeedback.errorMessage ?: ""
                                        )
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (downloadFeedback.success) tokens.success else tokens.danger
                                )
                            }
                        }
                    }
                }

                item {
                    SectionEyebrow(text = stringResource(Res.string.quest_detail_points_eyebrow))
                }

                itemsIndexed(questPoints, key = { _, pt -> pt.id }) { idx, pt ->
                    Surface(
                        onClick = { onOpenPoiDetail(pt.id) },
                        shape = RoundedCornerShape(20.dp),
                        color = tokens.card,
                        border = BorderStroke(
                            1.dp,
                            if (pt.visited) tokens.success.copy(alpha = 0.55f) else tokens.lineStrong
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
                                color = if (pt.visited) tokens.success else accent,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (pt.visited) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.Black,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.Black,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pt.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.text,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pt.address ?: pt.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = { onOpenPointOnMap(pt) },
                                shape = CircleShape,
                                color = tokens.card2,
                                border = BorderStroke(1.dp, tokens.lineStrong),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = tokens.yellow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (questPoints.isNotEmpty()) {
                val allDone = doneCount >= totalCount && totalCount > 0
                PrimaryPillButton(
                    text = if (allDone) {
                        stringResource(Res.string.quest_detail_completed_cta)
                    } else {
                        stringResource(Res.string.quest_detail_open_map)
                    },
                    onClick = { onOpenRouteNavigation(questPoints) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                        .fillMaxWidth()
                )
            }
        }
    }
}
