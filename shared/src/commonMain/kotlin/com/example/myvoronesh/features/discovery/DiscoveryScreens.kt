package com.example.myvoronesh.features.discovery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddRoad
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myvoronesh.core.platform.AudioGuidePlayer
import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.MapPin
import com.example.myvoronesh.core.platform.NativeVoronezhMap
import com.example.myvoronesh.core.ui.components.AmbientGlowBackground
import com.example.myvoronesh.core.ui.components.AudioEqualizerBars
import com.example.myvoronesh.core.ui.components.BackIconButton
import com.example.myvoronesh.core.ui.components.DesignInputField
import com.example.myvoronesh.core.ui.components.DesignSwitch
import com.example.myvoronesh.core.ui.components.GhostPillButton
import com.example.myvoronesh.core.ui.components.HighlightPillText
import com.example.myvoronesh.core.ui.components.PrimaryPillButton
import com.example.myvoronesh.core.ui.components.QuestMarkDot
import com.example.myvoronesh.core.ui.components.SectionEyebrow
import com.example.myvoronesh.core.ui.components.TonedImage
import com.example.myvoronesh.core.ui.components.TonedRemoteImage
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import com.example.myvoronesh.core.ui.theme.QuestPalette
import com.example.myvoronesh.core.utils.formatDistanceMeters
import com.example.myvoronesh.core.utils.haversineDistanceMeters
import com.example.myvoronesh.data.local.QuestThemeCatalog
import com.example.myvoronesh.features.map.MapViewModel
import com.example.myvoronesh.features.map.models.QuestPoint
import com.example.myvoronesh.features.quests.QuestsViewModel
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.catalog_filter_all
import myvoronesh.shared.generated.resources.catalog_hero
import myvoronesh.shared.generated.resources.catalog_title
import myvoronesh.shared.generated.resources.catalog_view_list
import myvoronesh.shared.generated.resources.catalog_view_map
import myvoronesh.shared.generated.resources.common_back
import myvoronesh.shared.generated.resources.common_skip
import myvoronesh.shared.generated.resources.feed_curated_eyebrow
import myvoronesh.shared.generated.resources.feed_hero
import myvoronesh.shared.generated.resources.feed_open_catalog
import myvoronesh.shared.generated.resources.feed_open_route_builder
import myvoronesh.shared.generated.resources.feed_recommended_eyebrow
import myvoronesh.shared.generated.resources.feed_search_placeholder
import myvoronesh.shared.generated.resources.feed_title
import myvoronesh.shared.generated.resources.interests_eyebrow
import myvoronesh.shared.generated.resources.interests_hero
import myvoronesh.shared.generated.resources.interests_save_cta
import myvoronesh.shared.generated.resources.interests_subhead
import myvoronesh.shared.generated.resources.poi_detail_add_to_route
import myvoronesh.shared.generated.resources.poi_detail_coordinates
import myvoronesh.shared.generated.resources.poi_detail_duration
import myvoronesh.shared.generated.resources.poi_detail_in_route
import myvoronesh.shared.generated.resources.point_address_unknown
import myvoronesh.shared.generated.resources.point_audio_listen
import myvoronesh.shared.generated.resources.point_audio_stop
import myvoronesh.shared.generated.resources.point_visited_label
import myvoronesh.shared.generated.resources.route_builder_browse_cta
import myvoronesh.shared.generated.resources.route_builder_empty_subtitle
import myvoronesh.shared.generated.resources.route_builder_empty_title
import myvoronesh.shared.generated.resources.route_builder_hero
import myvoronesh.shared.generated.resources.route_builder_optimize
import myvoronesh.shared.generated.resources.route_builder_start
import myvoronesh.shared.generated.resources.route_builder_title
import myvoronesh.shared.generated.resources.route_nav_completed_title
import myvoronesh.shared.generated.resources.route_nav_finish
import myvoronesh.shared.generated.resources.route_nav_mark_visited
import myvoronesh.shared.generated.resources.route_nav_next_stop
import myvoronesh.shared.generated.resources.route_nav_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

// 1. InterestsOnboardingScreen
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterestsOnboardingScreen(
    showBackButton: Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
    discoveryViewModel: DiscoveryViewModel = koinViewModel()
) {
    val selected by discoveryViewModel.selectedInterests.collectAsState()
    val tokens = MyVoroneshTheme.colors

    AmbientGlowBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        BackIconButton(
                            onClick = onBack,
                            contentDescription = stringResource(Res.string.common_back)
                        )
                    } else {
                        Spacer(modifier = Modifier.width(42.dp))
                    }

                    Text(
                        text = stringResource(Res.string.common_skip),
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.muted,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                discoveryViewModel.completeInterestsOnboarding()
                                onDone()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                SectionEyebrow(text = stringResource(Res.string.interests_eyebrow))
                HighlightPillText(
                    markupText = stringResource(Res.string.interests_hero),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 34.sp,
                        lineHeight = 38.sp
                    ),
                    uppercase = true
                )
                Text(
                    text = stringResource(Res.string.interests_subhead),
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.muted
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuestThemeCatalog.themes.forEach { theme ->
                        val active = theme.id in selected
                        val accent = QuestPalette.accentFor(theme.id, tokens.isDark)
                        Surface(
                            onClick = { discoveryViewModel.toggleInterest(theme.id) },
                            shape = RoundedCornerShape(22.dp),
                            color = if (active) tokens.yellow else tokens.card,
                            contentColor = if (active) tokens.onYellow else tokens.text,
                            border = BorderStroke(
                                1.dp,
                                if (active) tokens.yellow else accent.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.fillMaxWidth(0.48f)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    QuestMarkDot(accentColor = accent, size = 20.dp)
                                    if (active) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = theme.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = theme.subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) tokens.onYellow.copy(alpha = 0.8f) else tokens.muted,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            PrimaryPillButton(
                text = stringResource(Res.string.interests_save_cta),
                onClick = {
                    discoveryViewModel.completeInterestsOnboarding()
                    onDone()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// 2. HomeFeedScreen
@Composable
fun HomeFeedScreen(
    onBack: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenRouteBuilder: () -> Unit,
    onOpenQuestDetail: (String) -> Unit,
    onOpenPoiDetail: (String) -> Unit,
    discoveryViewModel: DiscoveryViewModel = koinViewModel(),
    mapViewModel: MapViewModel = koinViewModel(),
    questsViewModel: QuestsViewModel = koinViewModel()
) {
    val mapState by mapViewModel.uiState.collectAsState()
    val quests by questsViewModel.allQuests.collectAsState()
    val interests by discoveryViewModel.selectedInterests.collectAsState()
    val basketIds by discoveryViewModel.basketPointIds.collectAsState()
    val favoriteIds by discoveryViewModel.favoritePointIds.collectAsState()
    val searchQuery by discoveryViewModel.searchQuery.collectAsState()
    val userLocation by discoveryViewModel.userLocation.collectAsState()
    val tokens = MyVoroneshTheme.colors

    LaunchedEffect(Unit) {
        discoveryViewModel.refreshLocation()
    }

    val ranked = remember(mapState.questPoints, interests, userLocation, searchQuery) {
        val base = discoveryViewModel.rankFeed(mapState.questPoints)
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) base else base.filter {
            it.point.title.lowercase().contains(q) ||
                it.point.description.lowercase().contains(q) ||
                (it.point.address?.lowercase()?.contains(q) == true)
        }
    }

    AmbientGlowBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = onOpenCatalog,
                            shape = CircleShape,
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong)
                        ) {
                            Text(
                                text = stringResource(Res.string.feed_open_catalog),
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.text,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }

                        Surface(
                            onClick = onOpenRouteBuilder,
                            shape = CircleShape,
                            color = tokens.yellow,
                            contentColor = tokens.onYellow
                        ) {
                            Text(
                                text = stringResource(Res.string.feed_open_route_builder, basketIds.size),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            item {
                Column {
                    SectionEyebrow(text = stringResource(Res.string.feed_title))
                    Spacer(modifier = Modifier.height(6.dp))
                    HighlightPillText(
                        markupText = stringResource(Res.string.feed_hero),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 32.sp,
                            lineHeight = 36.sp
                        ),
                        uppercase = true
                    )
                }
            }

            item {
                DesignInputField(
                    value = searchQuery,
                    onValueChange = discoveryViewModel::setSearchQuery,
                    placeholder = stringResource(Res.string.feed_search_placeholder),
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = tokens.muted
                        )
                    }
                )
            }

            if (quests.isNotEmpty()) {
                item {
                    SectionEyebrow(text = stringResource(Res.string.feed_curated_eyebrow))
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(quests, key = { it.id }) { quest ->
                            val accent = QuestPalette.accentFor(quest.id, tokens.isDark)
                            Surface(
                                onClick = { onOpenQuestDetail(quest.id) },
                                shape = RoundedCornerShape(22.dp),
                                color = tokens.card,
                                border = BorderStroke(1.dp, tokens.lineStrong),
                                modifier = Modifier.width(204.dp)
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(104.dp)
                                    ) {
                                        TonedImage(
                                            painter = painterResource(quest.imageRes),
                                            contentDescription = quest.title,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color.Transparent, tokens.card.copy(alpha = 0.85f))
                                                    )
                                                )
                                        )
                                        QuestMarkDot(
                                            accentColor = accent,
                                            size = 22.dp,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(10.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = quest.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tokens.text,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${quest.estimatedTimeMinutes} мин",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.muted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionEyebrow(text = stringResource(Res.string.feed_recommended_eyebrow))
            }

            items(ranked, key = { it.point.id }) { scored ->
                PoiCardRow(
                    point = scored.point,
                    distanceMeters = scored.distanceMeters,
                    isFavorite = scored.point.id in favoriteIds,
                    inRoute = scored.point.id in basketIds,
                    onClick = { onOpenPoiDetail(scored.point.id) },
                    onToggleFavorite = { discoveryViewModel.toggleFavorite(scored.point.id) },
                    onToggleRoute = {
                        if (scored.point.id in basketIds) {
                            discoveryViewModel.removeFromRoute(scored.point.id)
                        } else {
                            discoveryViewModel.addToRoute(scored.point.id)
                        }
                    }
                )
            }
        }
    }
}

// 3. CatalogScreen
@Composable
fun CatalogScreen(
    onBack: () -> Unit,
    onOpenPoiDetail: (String) -> Unit,
    onOpenRouteBuilder: () -> Unit,
    discoveryViewModel: DiscoveryViewModel = koinViewModel(),
    mapViewModel: MapViewModel = koinViewModel()
) {
    val mapState by mapViewModel.uiState.collectAsState()
    val searchQuery by discoveryViewModel.searchQuery.collectAsState()
    val selectedTheme by discoveryViewModel.selectedThemeFilter.collectAsState()
    val isMapMode by discoveryViewModel.catalogMapMode.collectAsState()
    val basketIds by discoveryViewModel.basketPointIds.collectAsState()
    val favoriteIds by discoveryViewModel.favoritePointIds.collectAsState()
    val userLocation by discoveryViewModel.userLocation.collectAsState()
    val tokens = MyVoroneshTheme.colors

    val filteredPoints = remember(mapState.questPoints, searchQuery, selectedTheme) {
        mapState.questPoints.filter { pt ->
            val matchesTheme = selectedTheme == null || pt.questId == selectedTheme
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                pt.title.lowercase().contains(q) ||
                pt.description.lowercase().contains(q)
            matchesTheme && matchesQuery
        }
    }

    AmbientGlowBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BackIconButton(
                        onClick = onBack,
                        contentDescription = stringResource(Res.string.common_back)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { discoveryViewModel.setCatalogMapMode(!isMapMode) },
                            shape = CircleShape,
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isMapMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.Map,
                                    contentDescription = null,
                                    tint = tokens.yellow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isMapMode) {
                                        stringResource(Res.string.catalog_view_list)
                                    } else {
                                        stringResource(Res.string.catalog_view_map)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.text
                                )
                            }
                        }

                        if (basketIds.isNotEmpty()) {
                            Surface(
                                onClick = onOpenRouteBuilder,
                                shape = CircleShape,
                                color = tokens.yellow,
                                contentColor = tokens.onYellow
                            ) {
                                Text(
                                    text = "${basketIds.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                SectionEyebrow(text = stringResource(Res.string.catalog_title))
                HighlightPillText(
                    markupText = stringResource(Res.string.catalog_hero),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = 30.sp,
                        lineHeight = 34.sp
                    ),
                    uppercase = true
                )

                DesignInputField(
                    value = searchQuery,
                    onValueChange = discoveryViewModel::setSearchQuery,
                    placeholder = stringResource(Res.string.feed_search_placeholder),
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = tokens.muted
                        )
                    }
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        val active = selectedTheme == null
                        Surface(
                            onClick = { discoveryViewModel.setThemeFilter(null) },
                            shape = CircleShape,
                            color = if (active) tokens.yellow else tokens.card,
                            contentColor = if (active) tokens.onYellow else tokens.text,
                            border = BorderStroke(1.dp, if (active) tokens.yellow else tokens.lineStrong)
                        ) {
                            Text(
                                text = stringResource(Res.string.catalog_filter_all),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }

                    items(QuestThemeCatalog.themes, key = { it.id }) { theme ->
                        val active = selectedTheme == theme.id
                        Surface(
                            onClick = {
                                discoveryViewModel.setThemeFilter(if (active) null else theme.id)
                            },
                            shape = CircleShape,
                            color = if (active) tokens.yellow else tokens.card,
                            contentColor = if (active) tokens.onYellow else tokens.text,
                            border = BorderStroke(1.dp, if (active) tokens.yellow else tokens.lineStrong)
                        ) {
                            Text(
                                text = theme.title,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (isMapMode) {
                val pins = remember(filteredPoints, tokens.isDark) {
                    filteredPoints.map {
                        MapPin(
                            id = it.id,
                            questId = it.questId,
                            title = it.title,
                            latitude = it.latitude,
                            longitude = it.longitude,
                            visited = it.visited,
                            accentColorHex = QuestPalette.accentHexFor(it.questId, tokens.isDark)
                        )
                    }
                }
                NativeVoronezhMap(
                    pins = pins,
                    routePoints = emptyList(),
                    userLocation = userLocation,
                    focusTarget = null,
                    mapUpdateTrigger = filteredPoints.size,
                    onPinClick = { id -> onOpenPoiDetail(id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(24.dp))
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredPoints, key = { it.id }) { pt ->
                        val distance = userLocation?.let {
                            haversineDistanceMeters(it.latitude, it.longitude, pt.latitude, pt.longitude)
                        }
                        PoiCardRow(
                            point = pt,
                            distanceMeters = distance,
                            isFavorite = pt.id in favoriteIds,
                            inRoute = pt.id in basketIds,
                            onClick = { onOpenPoiDetail(pt.id) },
                            onToggleFavorite = { discoveryViewModel.toggleFavorite(pt.id) },
                            onToggleRoute = {
                                if (pt.id in basketIds) {
                                    discoveryViewModel.removeFromRoute(pt.id)
                                } else {
                                    discoveryViewModel.addToRoute(pt.id)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

// 4. PoiDetailScreen
@Composable
fun PoiDetailScreen(
    pointId: String,
    onBack: () -> Unit,
    onOpenRouteBuilder: () -> Unit,
    mapViewModel: MapViewModel = koinViewModel(),
    discoveryViewModel: DiscoveryViewModel = koinViewModel(),
    audioPlayer: AudioGuidePlayer = org.koin.compose.koinInject()
) {
    val mapState by mapViewModel.uiState.collectAsState()
    val favoriteIds by discoveryViewModel.favoritePointIds.collectAsState()
    val basketIds by discoveryViewModel.basketPointIds.collectAsState()
    val tokens = MyVoroneshTheme.colors

    val point = mapState.questPoints.find { it.id == pointId }
        ?: mapState.visiblePoints.find { it.id == pointId }

    val playingPointId by audioPlayer.playingPointId.collectAsState()
    val isAudioPlaying = playingPointId == point?.id

    DisposableEffect(pointId) {
        onDispose { audioPlayer.stop() }
    }

    AmbientGlowBackground {
        if (point == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(20.dp)
            ) {
                BackIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(Res.string.common_back)
                )
            }
        } else {
            val isFavorite = point.id in favoriteIds
            val inRoute = point.id in basketIds
            val accent = QuestPalette.accentFor(point.questId, tokens.isDark)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BackIconButton(
                            onClick = onBack,
                            contentDescription = stringResource(Res.string.common_back)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { discoveryViewModel.toggleFavorite(point.id) },
                                shape = CircleShape,
                                color = tokens.card,
                                border = BorderStroke(1.dp, tokens.lineStrong),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (isFavorite) tokens.yellow else tokens.text,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (basketIds.isNotEmpty()) {
                                Surface(
                                    onClick = onOpenRouteBuilder,
                                    shape = CircleShape,
                                    color = tokens.yellow,
                                    contentColor = tokens.onYellow
                                ) {
                                    Text(
                                        text = "${basketIds.size}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .border(1.dp, tokens.lineStrong, RoundedCornerShape(28.dp))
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
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QuestMarkDot(accentColor = accent, size = 16.dp)
                                Text(
                                    text = stringResource(Res.string.poi_detail_duration, point.visitDurationMin),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.text
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = point.title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = tokens.text,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = point.address ?: stringResource(Res.string.point_address_unknown),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.muted
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            DesignSwitch(
                                checked = point.visited,
                                onCheckedChange = { mapViewModel.toggleVisited(point.id, it) }
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(Res.string.point_visited_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (point.visited) tokens.success else tokens.muted
                            )
                        }
                    }

                    Text(
                        text = point.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.text
                    )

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
                                    tint = if (isAudioPlaying) tokens.onYellow else tokens.yellow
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

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = tokens.card,
                        border = BorderStroke(1.dp, tokens.lineStrong),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = stringResource(Res.string.poi_detail_coordinates),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.muted
                                )
                                Text(
                                    text = "${point.latitude}, ${point.longitude}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.text
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = tokens.yellow
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    PrimaryPillButton(
                        text = if (inRoute) {
                            stringResource(Res.string.poi_detail_in_route)
                        } else {
                            stringResource(Res.string.poi_detail_add_to_route)
                        },
                        onClick = {
                            if (inRoute) {
                                discoveryViewModel.removeFromRoute(point.id)
                            } else {
                                discoveryViewModel.addToRoute(point.id)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// 5. RouteBuilderScreen
@Composable
fun RouteBuilderScreen(
    onBack: () -> Unit,
    onBrowseCatalog: () -> Unit,
    onStartNavigation: () -> Unit,
    discoveryViewModel: DiscoveryViewModel = koinViewModel(),
    mapViewModel: MapViewModel = koinViewModel()
) {
    val mapState by mapViewModel.uiState.collectAsState()
    val basketIds by discoveryViewModel.basketPointIds.collectAsState()
    val userLocation by discoveryViewModel.userLocation.collectAsState()
    val tokens = MyVoroneshTheme.colors

    val basketPoints = remember(mapState.questPoints, basketIds) {
        discoveryViewModel.basketPoints(mapState.questPoints)
    }
    val totalDistance = remember(basketPoints, userLocation) {
        discoveryViewModel.basketTotalDistanceMeters(mapState.questPoints)
    }

    AmbientGlowBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(Res.string.common_back)
                )
                if (basketPoints.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = tokens.card,
                        border = BorderStroke(1.dp, tokens.lineStrong)
                    ) {
                        Text(
                            text = "${basketPoints.size} · ${formatDistanceMeters(totalDistance)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.yellow,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Column {
                SectionEyebrow(text = stringResource(Res.string.route_builder_title))
                Spacer(modifier = Modifier.height(6.dp))
                HighlightPillText(
                    markupText = stringResource(Res.string.route_builder_hero),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = 30.sp,
                        lineHeight = 34.sp
                    ),
                    uppercase = true
                )
            }

            if (basketPoints.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = tokens.card,
                    border = BorderStroke(1.dp, tokens.lineStrong),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddRoad,
                            contentDescription = null,
                            tint = tokens.yellow,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(Res.string.route_builder_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.text,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(Res.string.route_builder_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.muted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        PrimaryPillButton(
                            text = stringResource(Res.string.route_builder_browse_cta),
                            onClick = onBrowseCatalog,
                            height = 46.dp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(basketPoints, key = { _, p -> p.id }) { idx, pt ->
                        val accent = QuestPalette.accentFor(pt.questId, tokens.isDark)
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.Black,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pt.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.text,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = pt.address ?: pt.description,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tokens.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = { discoveryViewModel.moveRoutePoint(idx, idx - 1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = null,
                                        tint = if (idx > 0) tokens.text else tokens.faint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { discoveryViewModel.moveRoutePoint(idx, idx + 1) },
                                    enabled = idx < basketPoints.lastIndex,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = null,
                                        tint = if (idx < basketPoints.lastIndex) tokens.text else tokens.faint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { discoveryViewModel.removeFromRoute(pt.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = tokens.danger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (basketPoints.size >= 3) {
                        GhostPillButton(
                            text = stringResource(Res.string.route_builder_optimize),
                            onClick = { discoveryViewModel.optimizeRoute(mapState.questPoints) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    PrimaryPillButton(
                        text = stringResource(Res.string.route_builder_start),
                        onClick = {
                            discoveryViewModel.startNavigation()
                            onStartNavigation()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// 6. RouteNavigationScreen
@Composable
fun RouteNavigationScreen(
    onBack: () -> Unit,
    onCompleted: () -> Unit,
    discoveryViewModel: DiscoveryViewModel = koinViewModel(),
    mapViewModel: MapViewModel = koinViewModel()
) {
    val mapState by mapViewModel.uiState.collectAsState()
    val basketIds by discoveryViewModel.basketPointIds.collectAsState()
    val userLocation by discoveryViewModel.userLocation.collectAsState()
    val activeStep by discoveryViewModel.activeNavIndex.collectAsState()
    val tokens = MyVoroneshTheme.colors

    LaunchedEffect(Unit) {
        discoveryViewModel.refreshLocation()
    }

    val routePoints = remember(mapState.questPoints, basketIds) {
        discoveryViewModel.basketPoints(mapState.questPoints)
    }
    val safeStep = activeStep.coerceIn(0, (routePoints.size - 1).coerceAtLeast(0))
    val currentStop = routePoints.getOrNull(safeStep)

    val liveDistance = remember(currentStop, userLocation) {
        if (currentStop != null && userLocation != null) {
            haversineDistanceMeters(
                userLocation!!.latitude,
                userLocation!!.longitude,
                currentStop.latitude,
                currentStop.longitude
            )
        } else {
            null
        }
    }

    val pins = remember(routePoints, safeStep, tokens.isDark) {
        routePoints.mapIndexed { index, pt ->
            MapPin(
                id = pt.id,
                questId = pt.questId,
                title = "${index + 1}. ${pt.title}",
                latitude = pt.latitude,
                longitude = pt.longitude,
                visited = pt.visited,
                accentColorHex = QuestPalette.accentHexFor(pt.questId, tokens.isDark),
                isSelected = index == safeStep
            )
        }
    }
    val polyline = remember(routePoints) {
        routePoints.map { GeoPoint(it.latitude, it.longitude) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NativeVoronezhMap(
            pins = pins,
            routePoints = polyline,
            userLocation = userLocation,
            focusTarget = currentStop?.let { GeoPoint(it.latitude, it.longitude) },
            mapUpdateTrigger = safeStep,
            onPinClick = { clickedId ->
                val idx = routePoints.indexOfFirst { it.id == clickedId }
                if (idx >= 0) discoveryViewModel.setActiveNavStep(idx)
            },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackIconButton(
                onClick = onBack,
                contentDescription = stringResource(Res.string.common_back)
            )
            Surface(
                shape = CircleShape,
                color = tokens.nav,
                border = BorderStroke(1.dp, tokens.lineStrong)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        contentDescription = null,
                        tint = tokens.yellow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${stringResource(Res.string.route_nav_title)} ${safeStep + 1}/${routePoints.size.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.text,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (currentStop != null) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = tokens.card,
                border = BorderStroke(1.dp, tokens.lineStrong),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionEyebrow(text = stringResource(Res.string.route_nav_next_stop))
                        if (liveDistance != null) {
                            Surface(
                                shape = CircleShape,
                                color = tokens.yellow,
                                contentColor = tokens.onYellow
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MyLocation,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = formatDistanceMeters(liveDistance),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "${safeStep + 1}. ${currentStop.title}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = tokens.text,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = currentStop.address ?: currentStop.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val isLastStop = safeStep >= routePoints.lastIndex
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrimaryPillButton(
                            text = if (isLastStop && currentStop.visited) {
                                stringResource(Res.string.route_nav_finish)
                            } else {
                                stringResource(Res.string.route_nav_mark_visited)
                            },
                            onClick = {
                                if (!currentStop.visited) {
                                    mapViewModel.toggleVisited(currentStop.id, true)
                                }
                                if (isLastStop) {
                                    val title = "Маршрут (${routePoints.size} точек)"
                                    discoveryViewModel.completeActiveRoute(title, routePoints)
                                    onCompleted()
                                } else {
                                    discoveryViewModel.setActiveNavStep(safeStep + 1)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PoiCardRow(
    point: QuestPoint,
    distanceMeters: Double?,
    isFavorite: Boolean,
    inRoute: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleRoute: () -> Unit
) {
    val tokens = MyVoroneshTheme.colors
    val accent = QuestPalette.accentFor(point.questId, tokens.isDark)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = tokens.card,
        border = BorderStroke(1.dp, tokens.lineStrong),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            ) {
                if (!point.imageUrl.isNullOrBlank()) {
                    TonedRemoteImage(
                        model = point.imageUrl,
                        contentDescription = point.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    TonedImage(
                        painter = painterResource(point.imageRes),
                        contentDescription = point.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuestMarkDot(accentColor = accent, size = 14.dp)
                    Text(
                        text = point.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.text,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = point.address ?: point.description,
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessTime,
                        contentDescription = null,
                        tint = tokens.muted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${point.visitDurationMin} мин",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.muted
                    )
                    if (distanceMeters != null) {
                        Text(
                            text = "· ${formatDistanceMeters(distanceMeters)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.yellow,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (isFavorite) tokens.yellow else tokens.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Surface(
                    onClick = onToggleRoute,
                    shape = CircleShape,
                    color = if (inRoute) tokens.yellow else tokens.card2,
                    contentColor = if (inRoute) tokens.onYellow else tokens.text,
                    border = BorderStroke(1.dp, if (inRoute) tokens.yellow else tokens.lineStrong),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (inRoute) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
