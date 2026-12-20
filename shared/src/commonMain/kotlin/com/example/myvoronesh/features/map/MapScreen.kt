package com.example.myvoronesh.features.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AddRoad
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myvoronesh.core.platform.AudioGuidePlayer
import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.MapPin
import com.example.myvoronesh.core.platform.NativeVoronezhMap
import com.example.myvoronesh.core.platform.rememberMediaPicker
import com.example.myvoronesh.core.ui.components.AudioEqualizerBars
import com.example.myvoronesh.core.ui.components.DesignSwitch
import com.example.myvoronesh.core.ui.components.GhostPillButton
import com.example.myvoronesh.core.ui.components.HighlightPillText
import com.example.myvoronesh.core.ui.components.PrimaryPillButton
import com.example.myvoronesh.core.ui.components.QuestMarkDot
import com.example.myvoronesh.core.ui.components.TonedImage
import com.example.myvoronesh.core.ui.components.TonedRemoteImage
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import com.example.myvoronesh.core.ui.theme.QuestPalette
import com.example.myvoronesh.data.local.DiscoveryRepository
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.PhotoDto
import com.example.myvoronesh.features.discovery.GeoCheckInFeedbackBanner
import com.example.myvoronesh.features.map.models.QuestPoint
import com.example.myvoronesh.features.quests.QuestsViewModel
import com.example.myvoronesh.features.quests.models.Quest
import kotlinx.coroutines.launch
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.common_cancel
import myvoronesh.shared.generated.resources.common_close
import myvoronesh.shared.generated.resources.common_delete
import myvoronesh.shared.generated.resources.common_done
import myvoronesh.shared.generated.resources.map_catalog_chip
import myvoronesh.shared.generated.resources.map_empty_cta
import myvoronesh.shared.generated.resources.map_empty_subtitle
import myvoronesh.shared.generated.resources.map_empty_title
import myvoronesh.shared.generated.resources.map_feed_chip
import myvoronesh.shared.generated.resources.map_legend_ahead
import myvoronesh.shared.generated.resources.map_legend_visited
import myvoronesh.shared.generated.resources.map_points_count
import myvoronesh.shared.generated.resources.map_quests_cd
import myvoronesh.shared.generated.resources.map_title
import myvoronesh.shared.generated.resources.photo_delete_dialog_message
import myvoronesh.shared.generated.resources.photo_delete_dialog_title
import myvoronesh.shared.generated.resources.poi_detail_duration
import myvoronesh.shared.generated.resources.poi_detail_in_route
import myvoronesh.shared.generated.resources.point_add_to_route
import myvoronesh.shared.generated.resources.point_address_unknown
import myvoronesh.shared.generated.resources.point_audio_hint
import myvoronesh.shared.generated.resources.point_audio_listen
import myvoronesh.shared.generated.resources.point_audio_stop
import myvoronesh.shared.generated.resources.point_more_details
import myvoronesh.shared.generated.resources.point_photo_fullscreen_cd
import myvoronesh.shared.generated.resources.point_photo_make_public
import myvoronesh.shared.generated.resources.point_photos_count
import myvoronesh.shared.generated.resources.point_uploading_photo
import myvoronesh.shared.generated.resources.point_visited_label
import myvoronesh.shared.generated.resources.point_your_photos
import myvoronesh.shared.generated.resources.quest_dialog_empty_subtitle
import myvoronesh.shared.generated.resources.quest_dialog_empty_title
import myvoronesh.shared.generated.resources.quest_dialog_go_to_quests
import myvoronesh.shared.generated.resources.quest_dialog_subtitle_active
import myvoronesh.shared.generated.resources.quest_dialog_subtitle_empty
import myvoronesh.shared.generated.resources.quest_dialog_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onOpenQuestsTab: () -> Unit,
    onOpenFeed: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenRouteBuilder: () -> Unit,
    onOpenPoiDetail: (String) -> Unit,
    routeBasketIds: List<String>,
    favoriteIds: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onAddToRoute: (String) -> Unit,
    onRemoveFromRoute: (String) -> Unit,
    onRefreshAlbumAndGoals: () -> Unit = {},
    mapViewModel: MapViewModel = koinViewModel(),
    questsViewModel: QuestsViewModel = koinViewModel()
) {
    val mapState by mapViewModel.uiState.collectAsState()
    val userLocation by mapViewModel.userLocation.collectAsState()
    val questsForDialog by questsViewModel.questsForDialog.collectAsState()
    val tokens = MyVoroneshTheme.colors

    var showQuestModal by remember { mutableStateOf(false) }

    val pins = remember(mapState.visiblePoints, mapState.selectedPoint?.id, tokens.isDark) {
        mapState.visiblePoints.map { point ->
            MapPin(
                id = point.id,
                questId = point.questId,
                title = point.title,
                latitude = point.latitude,
                longitude = point.longitude,
                visited = point.visited,
                accentColorHex = QuestPalette.accentHexFor(point.questId, tokens.isDark),
                isSelected = mapState.selectedPoint?.id == point.id
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NativeVoronezhMap(
            pins = pins,
            routePoints = mapState.activeRoutePoints,
            userLocation = userLocation,
            focusTarget = mapState.focusTarget,
            mapUpdateTrigger = mapState.visiblePoints.size,
            onPinClick = { pinId -> mapViewModel.onPinSelected(pinId) },
            modifier = Modifier.fillMaxSize()
        )

        // Top floating header bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = tokens.nav,
                    border = BorderStroke(1.dp, tokens.lineStrong),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = null,
                            tint = tokens.yellow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(Res.string.map_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.text,
                            fontWeight = FontWeight.Bold
                        )
                        if (mapState.visiblePoints.isNotEmpty()) {
                            Text(
                                text = stringResource(Res.string.map_points_count, mapState.visiblePoints.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.muted
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onOpenFeed,
                        shape = CircleShape,
                        color = tokens.nav,
                        border = BorderStroke(1.dp, tokens.lineStrong),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Explore,
                                contentDescription = null,
                                tint = tokens.yellow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(Res.string.map_feed_chip),
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.text
                            )
                        }
                    }

                    Surface(
                        onClick = { showQuestModal = true },
                        shape = CircleShape,
                        color = tokens.yellow,
                        contentColor = tokens.onYellow,
                        shadowElevation = 6.dp
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(Res.string.map_quests_cd),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Legend + quick catalog/route pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = tokens.nav,
                    border = BorderStroke(1.dp, tokens.lineStrong)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(tokens.yellow)
                            )
                            Text(
                                text = stringResource(Res.string.map_legend_ahead),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.text
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(tokens.success)
                            )
                            Text(
                                text = stringResource(Res.string.map_legend_visited),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.text
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onOpenCatalog,
                        shape = CircleShape,
                        color = tokens.nav,
                        border = BorderStroke(1.dp, tokens.lineStrong)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = tokens.muted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(Res.string.map_catalog_chip),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.text
                            )
                        }
                    }

                    if (routeBasketIds.isNotEmpty()) {
                        Surface(
                            onClick = onOpenRouteBuilder,
                            shape = CircleShape,
                            color = tokens.yellow,
                            contentColor = tokens.onYellow
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddRoad,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${routeBasketIds.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Empty state card when no visible points
        if (!mapState.isLoading && mapState.visiblePoints.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = tokens.nav,
                border = BorderStroke(1.dp, tokens.lineStrong),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 28.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = tokens.yellow,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(Res.string.map_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.text,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(Res.string.map_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    PrimaryPillButton(
                        text = stringResource(Res.string.map_empty_cta),
                        onClick = { showQuestModal = true },
                        height = 46.dp
                    )
                }
            }
        }

        // Point Bottom Sheet
        val selectedPoint = mapState.selectedPoint
        if (selectedPoint != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val feedback = mapState.geoFeedback?.takeIf { it.pointId == selectedPoint.id }
            ModalBottomSheet(
                onDismissRequest = {
                    mapViewModel.clearGeoFeedback()
                    mapViewModel.dismissBottomSheet()
                },
                sheetState = sheetState,
                containerColor = tokens.card,
                contentColor = tokens.text,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                PointBottomSheetContent(
                    point = selectedPoint,
                    isFavorite = selectedPoint.id in favoriteIds,
                    inRoute = selectedPoint.id in routeBasketIds,
                    geoFeedback = feedback,
                    onToggleVisited = { visited ->
                        mapViewModel.toggleVisited(selectedPoint.id, visited)
                        onRefreshAlbumAndGoals()
                    },
                    onToggleFavorite = { onToggleFavorite(selectedPoint.id) },
                    onToggleRoute = {
                        if (selectedPoint.id in routeBasketIds) {
                            onRemoveFromRoute(selectedPoint.id)
                        } else {
                            onAddToRoute(selectedPoint.id)
                        }
                    },
                    onOpenFullDetail = {
                        mapViewModel.dismissBottomSheet()
                        onOpenPoiDetail(selectedPoint.id)
                    },
                    onPhotoChanged = onRefreshAlbumAndGoals
                )
            }
        }

        // Quest Selection Modal ("Выбери свой путь")
        if (showQuestModal) {
            QuestSelectionModal(
                quests = questsForDialog,
                onToggleQuest = { id, enabled -> questsViewModel.toggleQuestInDialog(id, enabled) },
                onDismiss = { showQuestModal = false },
                onGoToQuests = {
                    showQuestModal = false
                    onOpenQuestsTab()
                }
            )
        }
    }
}

@Composable
private fun PointBottomSheetContent(
    point: QuestPoint,
    isFavorite: Boolean,
    inRoute: Boolean,
    geoFeedback: GeoCheckInFeedback?,
    onToggleVisited: (Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleRoute: () -> Unit,
    onOpenFullDetail: () -> Unit,
    onPhotoChanged: () -> Unit,
    apiService: ApiService = koinInject(),
    discoveryRepository: DiscoveryRepository = koinInject(),
    audioPlayer: AudioGuidePlayer = koinInject()
) {
    val tokens = MyVoroneshTheme.colors
    val questAccent = QuestPalette.accentFor(point.questId, tokens.isDark)
    val scope = rememberCoroutineScope()

    val playingPointId by audioPlayer.playingPointId.collectAsState()
    val isAudioPlaying = playingPointId == point.id

    var photos by remember(point.id) { mutableStateOf<List<PhotoDto>>(emptyList()) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadPublic by remember { mutableStateOf(true) }
    var lightboxUrl by remember { mutableStateOf<String?>(null) }
    var photoToDelete by remember { mutableStateOf<PhotoDto?>(null) }

    LaunchedEffect(point.id) {
        runCatching { discoveryRepository.recordPoiView(point.id) }
        runCatching { apiService.getPointPhotos(point.id) }
            .onSuccess { res ->
                if (res.success && res.data != null) {
                    photos = res.data
                }
            }
    }

    DisposableEffect(point.id) {
        onDispose {
            audioPlayer.stop()
        }
    }

    val mediaPicker = rememberMediaPicker { picked ->
        if (picked != null) {
            isUploading = true
            scope.launch {
                runCatching {
                    apiService.uploadPhoto(
                        pointId = point.id,
                        description = point.title,
                        image = picked,
                        isPublic = uploadPublic
                    )
                }.onSuccess {
                    runCatching { apiService.getPointPhotos(point.id) }
                        .onSuccess { listRes ->
                            if (listRes.success && listRes.data != null) {
                                photos = listRes.data
                            }
                        }
                    onPhotoChanged()
                }
                isUploading = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cover photo + badges
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, tokens.lineStrong, RoundedCornerShape(22.dp))
        ) {
            if (!point.imageUrl.isNullOrBlank()) {
                TonedRemoteImage(
                    model = point.imageUrl,
                    contentDescription = point.title,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                TonedImage(
                    painter = painterResource(point.imageRes),
                    contentDescription = point.title,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Surface(
                shape = CircleShape,
                color = tokens.bg.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, questAccent.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuestMarkDot(accentColor = questAccent, size = 16.dp)
                    Text(
                        text = stringResource(Res.string.poi_detail_duration, point.visitDurationMin),
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.text
                    )
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tokens.bg.copy(alpha = 0.8f))
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = if (isFavorite) tokens.yellow else tokens.text,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Title + Address + Visited Toggle Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = point.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.text,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = tokens.muted,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = point.address ?: stringResource(Res.string.point_address_unknown),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                DesignSwitch(
                    checked = point.visited,
                    onCheckedChange = onToggleVisited
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.point_visited_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (point.visited) tokens.success else tokens.muted
                )
            }
        }

        if (geoFeedback != null) {
            GeoCheckInFeedbackBanner(feedback = geoFeedback)
        }

        Text(
            text = point.description,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.muted
        )

        // Audio Guide button with animated equalizer bars
        Surface(
            onClick = {
                audioPlayer.playOrStop(
                    pointId = point.id,
                    audioUrl = point.audioUrl,
                    fallbackText = "${point.title}. ${point.description}"
                )
            },
            shape = RoundedCornerShape(18.dp),
            color = if (isAudioPlaying) tokens.yellow else tokens.card2,
            border = BorderStroke(1.dp, if (isAudioPlaying) tokens.yellow else tokens.lineStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isAudioPlaying) Icons.Rounded.Stop else Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = if (isAudioPlaying) tokens.onYellow else tokens.yellow,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isAudioPlaying) {
                            stringResource(Res.string.point_audio_stop)
                        } else {
                            stringResource(Res.string.point_audio_listen)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isAudioPlaying) tokens.onYellow else tokens.text,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isAudioPlaying) {
                    AudioEqualizerBars(color = tokens.onYellow)
                }
            }
        }

        if (isAudioPlaying) {
            Text(
                text = stringResource(Res.string.point_audio_hint),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.muted
            )
        }

        // Hybrid CTA row: Full Card + Add to Route
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GhostPillButton(
                text = stringResource(Res.string.point_more_details),
                onClick = onOpenFullDetail,
                modifier = Modifier.weight(1f),
                height = 46.dp
            )
            PrimaryPillButton(
                text = if (inRoute) {
                    stringResource(Res.string.poi_detail_in_route)
                } else {
                    stringResource(Res.string.point_add_to_route)
                },
                onClick = onToggleRoute,
                modifier = Modifier.weight(1f),
                height = 46.dp
            )
        }

        // User Photos Section
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.point_your_photos),
                style = MaterialTheme.typography.titleMedium,
                color = tokens.text,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(Res.string.point_photos_count, photos.size),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.muted
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.point_photo_make_public),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.muted
            )
            DesignSwitch(
                checked = uploadPublic,
                onCheckedChange = { uploadPublic = it }
            )
        }

        if (isUploading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    color = tokens.yellow,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(Res.string.point_uploading_photo),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.muted
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            item {
                Surface(
                    onClick = { mediaPicker() },
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.card2,
                    border = BorderStroke(1.dp, tokens.lineStrong),
                    modifier = Modifier.size(76.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AddAPhoto,
                            contentDescription = null,
                            tint = tokens.yellow,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            items(photos, key = { it.id }) { photo ->
                val full = MediaUrlResolver.resolve(photo.fullUrl, photo.photoUrl)
                val thumb = MediaUrlResolver.resolve(photo.thumbnailFullUrl, photo.thumbnailUrl) ?: full
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, tokens.lineStrong, RoundedCornerShape(16.dp))
                        .clickable { if (full != null) lightboxUrl = full }
                ) {
                    TonedRemoteImage(
                        model = thumb,
                        contentDescription = photo.description,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        onClick = { photoToDelete = photo },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (lightboxUrl != null) {
        ZoomablePhotoLightbox(
            imageUrl = lightboxUrl!!,
            onDismiss = { lightboxUrl = null }
        )
    }

    if (photoToDelete != null) {
        val target = photoToDelete!!
        AlertDialog(
            onDismissRequest = { photoToDelete = null },
            title = { Text(stringResource(Res.string.photo_delete_dialog_title)) },
            text = { Text(stringResource(Res.string.photo_delete_dialog_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        photoToDelete = null
                        scope.launch {
                            runCatching { apiService.deletePhoto(target.id) }
                                .onSuccess {
                                    photos = photos.filterNot { it.id == target.id }
                                    onPhotoChanged()
                                }
                        }
                    }
                ) {
                    Text(stringResource(Res.string.common_delete), color = tokens.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { photoToDelete = null }) {
                    Text(stringResource(Res.string.common_cancel))
                }
            }
        )
    }
}

@Composable
fun QuestSelectionModal(
    quests: List<Quest>,
    onToggleQuest: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
    onGoToQuests: () -> Unit
) {
    val tokens = MyVoroneshTheme.colors

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = tokens.card,
            border = BorderStroke(1.dp, tokens.lineStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    HighlightPillText(
                        markupText = stringResource(Res.string.quest_dialog_title),
                        style = MaterialTheme.typography.headlineMedium,
                        uppercase = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(Res.string.common_close),
                            tint = tokens.muted
                        )
                    }
                }

                Text(
                    text = if (quests.isEmpty()) {
                        stringResource(Res.string.quest_dialog_subtitle_empty)
                    } else {
                        stringResource(Res.string.quest_dialog_subtitle_active)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.muted
                )

                if (quests.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = tokens.card2,
                        border = BorderStroke(1.dp, tokens.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = tokens.yellow,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(Res.string.quest_dialog_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.text
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(Res.string.quest_dialog_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.muted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    PrimaryPillButton(
                        text = stringResource(Res.string.quest_dialog_go_to_quests),
                        onClick = onGoToQuests,
                        modifier = Modifier.fillMaxWidth(),
                        height = 48.dp
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(quests, key = { it.id }) { quest ->
                            val accent = QuestPalette.accentFor(quest.id, tokens.isDark)
                            Surface(
                                onClick = { onToggleQuest(quest.id, !quest.isEnabled) },
                                shape = RoundedCornerShape(18.dp),
                                color = if (quest.isEnabled) tokens.card2 else tokens.bg,
                                border = BorderStroke(
                                    1.dp,
                                    if (quest.isEnabled) accent.copy(alpha = 0.65f) else tokens.line
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        QuestMarkDot(accentColor = accent, size = 24.dp)
                                        Text(
                                            text = quest.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = tokens.text,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = if (quest.isEnabled) tokens.yellow else tokens.card,
                                        border = BorderStroke(
                                            1.dp,
                                            if (quest.isEnabled) tokens.yellow else tokens.lineStrong
                                        ),
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        if (quest.isEnabled) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = tokens.onYellow,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    PrimaryPillButton(
                        text = stringResource(Res.string.common_done),
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        height = 48.dp
                    )
                }
            }
        }
    }
}

@Composable
fun ZoomablePhotoLightbox(
    imageUrl: String,
    caption: String? = null,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 3.5f)
                    }
                }
        ) {
            TonedRemoteImage(
                model = imageUrl,
                contentDescription = caption ?: stringResource(Res.string.point_photo_fullscreen_cd),
                contentScale = ContentScale.Fit,
                applyTone = false,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = scale, scaleY = scale)
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.common_close),
                    tint = Color.White
                )
            }

            if (!caption.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(24.dp)
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
