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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.myvoronesh.features.map.GeoCheckInFeedback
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
import myvoronesh.shared.generated.resources.common_minutes_short
import myvoronesh.shared.generated.resources.common_skip
import myvoronesh.shared.generated.resources.feed_curated_eyebrow
import myvoronesh.shared.generated.resources.feed_hero
import myvoronesh.shared.generated.resources.feed_open_catalog
import myvoronesh.shared.generated.resources.feed_open_route_builder
import myvoronesh.shared.generated.resources.feed_rating_label
import myvoronesh.shared.generated.resources.feed_recommended_eyebrow
import myvoronesh.shared.generated.resources.feed_search_placeholder
import myvoronesh.shared.generated.resources.feed_strategy_content
import myvoronesh.shared.generated.resources.feed_strategy_hybrid
import myvoronesh.shared.generated.resources.feed_title
import myvoronesh.shared.generated.resources.geo_checkin_accuracy
import myvoronesh.shared.generated.resources.geo_checkin_manual
import myvoronesh.shared.generated.resources.geo_checkin_offline_queued
import myvoronesh.shared.generated.resources.geo_checkin_rejected_distance
import myvoronesh.shared.generated.resources.geo_checkin_rejected_teleport
import myvoronesh.shared.generated.resources.geo_checkin_rejected_title
import myvoronesh.shared.generated.resources.geo_checkin_verified
import myvoronesh.shared.generated.resources.interests_eyebrow
import myvoronesh.shared.generated.resources.interests_hero
import myvoronesh.shared.generated.resources.interests_save_cta
import myvoronesh.shared.generated.resources.interests_subhead
import myvoronesh.shared.generated.resources.poi_detail_add_to_route
import myvoronesh.shared.generated.resources.poi_detail_coordinates
import myvoronesh.shared.generated.resources.poi_detail_duration
import myvoronesh.shared.generated.resources.poi_detail_in_route
import myvoronesh.shared.generated.resources.poi_rate_notes_placeholder
import myvoronesh.shared.generated.resources.poi_rate_saved
import myvoronesh.shared.generated.resources.poi_rate_submit
import myvoronesh.shared.generated.resources.poi_rate_your_visit
import myvoronesh.shared.generated.resources.poi_reviews_empty
import myvoronesh.shared.generated.resources.poi_reviews_title
import myvoronesh.shared.generated.resources.point_address_unknown
import myvoronesh.shared.generated.resources.point_audio_listen
import myvoronesh.shared.generated.resources.point_audio_stop
import myvoronesh.shared.generated.resources.point_visited_label
import myvoronesh.shared.generated.resources.route_algo_exact
import myvoronesh.shared.generated.resources.route_algo_label
import myvoronesh.shared.generated.resources.route_algo_nn
import myvoronesh.shared.generated.resources.route_algo_two_opt
import myvoronesh.shared.generated.resources.route_builder_browse_cta
import myvoronesh.shared.generated.resources.route_builder_empty_subtitle
import myvoronesh.shared.generated.resources.route_builder_empty_title
import myvoronesh.shared.generated.resources.route_builder_hero
import myvoronesh.shared.generated.resources.route_builder_start
import myvoronesh.shared.generated.resources.route_builder_title
import myvoronesh.shared.generated.resources.route_comparison_row
import myvoronesh.shared.generated.resources.route_comparison_title
import myvoronesh.shared.generated.resources.route_default_name
import myvoronesh.shared.generated.resources.route_nav_finish
import myvoronesh.shared.generated.resources.route_nav_mark_visited
import myvoronesh.shared.generated.resources.route_nav_next_stop
import myvoronesh.shared.generated.resources.route_nav_title
import myvoronesh.shared.generated.resources.route_optimize_action
import myvoronesh.shared.generated.resources.route_save_cta
import myvoronesh.shared.generated.resources.route_save_title_placeholder
import myvoronesh.shared.generated.resources.route_saved_toast
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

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
    val themes by discoveryViewModel.availableThemes.collectAsState()
    val tokens = MyVoroneshTheme.colors

    LaunchedEffect(Unit) {
        discoveryViewModel.loadTagsAndInterests()
    }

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
                                discoveryViewModel.completeInterestsOnboarding { onDone() }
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
                    themes.forEach { theme ->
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
                    discoveryViewModel.completeInterestsOnboarding { onDone() }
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
    val feedResponse by discoveryViewModel.feedResponse.collectAsState()
    val isFeedLoading by discoveryViewModel.isFeedLoading.collectAsState()
    val tokens = MyVoroneshTheme.colors

    LaunchedEffect(Unit) {
        discoveryViewModel.refreshLocation()
        discoveryViewModel.loadTagsAndInterests()
        discoveryViewModel.loadFeed()
    }

    LaunchedEffect(interests, userLocation) {
        discoveryViewModel.loadFeed()
    }

    val ranked = remember(mapState.questPoints, interests, userLocation, searchQuery, feedResponse) {
        val base = discoveryViewModel.rankFeed(mapState.questPoints)
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) base else base.filter {
            it.point.title.lowercase().contains(q) ||
                it.point.description.lowercase().contains(q) ||
                (it.point.address?.lowercase()?.contains(q) == true) ||
                it.tags.any { tag -> tag.lowercase().contains(q) }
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
                    if (feedResponse != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = tokens.card2,
                            border = BorderStroke(1.dp, tokens.lineStrong)
                        ) {
                            Text(
                                text = if (feedResponse!!.switchingThresholdMet) {
                                    stringResource(Res.string.feed_strategy_hybrid)
                                } else {
                                    stringResource(Res.string.feed_strategy_content)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.yellow,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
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
                                            text = stringResource(
                                                Res.string.common_minutes_short,
                                                quest.estimatedTimeMinutes
                                            ),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionEyebrow(text = stringResource(Res.string.feed_recommended_eyebrow))
                    if (isFeedLoading) {
                        CircularProgressIndicator(
                            color = tokens.yellow,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            items(ranked, key = { it.point.id }) { scored ->
                PoiCardRow(
                    point = scored.point,
                    distanceMeters = scored.distanceMeters,
                    reason = scored.reason,
                    averageRating = scored.averageRating,
                    ratingsCount = scored.ratingsCount,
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
    val themes by discoveryViewModel.availableThemes.collectAsState()
    val searchQuery by discoveryViewModel.searchQuery.collectAsState()
    val selectedTheme by discoveryViewModel.selectedThemeFilter.collectAsState()
    val isMapMode by discoveryViewModel.catalogMapMode.collectAsState()
    val basketIds by discoveryViewModel.basketPointIds.collectAsState()
    val favoriteIds by discoveryViewModel.favoritePointIds.collectAsState()
    val userLocation by discoveryViewModel.userLocation.collectAsState()
    val tokens = MyVoroneshTheme.colors

    LaunchedEffect(Unit) {
        discoveryViewModel.loadTagsAndInterests()
    }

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

                    items(themes, key = { it.id }) { theme ->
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
                            reason = null,
                            averageRating = null,
                            ratingsCount = 0,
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
    val reviewsMap by discoveryViewModel.pointReviews.collectAsState()
    val isSubmittingReview by discoveryViewModel.isSubmittingReview.collectAsState()
    val tokens = MyVoroneshTheme.colors

    val point = mapState.questPoints.find { it.id == pointId }
        ?: mapState.visiblePoints.find { it.id == pointId }

    val reviewsData = reviewsMap[pointId]
    var selectedRating by remember(pointId) { mutableIntStateOf(5) }
    var reviewNotes by remember(pointId) { mutableStateOf("") }
    var reviewFeedback by remember(pointId) { mutableStateOf<String?>(null) }
    val reviewSavedLabel = stringResource(Res.string.poi_rate_saved)

    val playingPointId by audioPlayer.playingPointId.collectAsState()
    val isAudioPlaying = playingPointId == point?.id

    LaunchedEffect(pointId) {
        discoveryViewModel.refreshLocation()
        discoveryViewModel.recordPoiView(pointId)
        discoveryViewModel.loadPointReviews(pointId)
    }

    DisposableEffect(pointId) {
        onDispose {
            audioPlayer.stop()
            mapViewModel.clearGeoFeedback()
        }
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
            val geoFeedback = mapState.geoFeedback?.takeIf { it.pointId == point.id }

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

                    if (geoFeedback != null) {
                        GeoCheckInFeedbackBanner(feedback = geoFeedback)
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

                    // Reviews & Rating section
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = tokens.card,
                        border = BorderStroke(1.dp, tokens.lineStrong),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(Res.string.poi_reviews_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.text,
                                    fontWeight = FontWeight.Bold
                                )
                                if (reviewsData?.averageRating != null) {
                                    val formatted = formatOneDecimal(reviewsData.averageRating)
                                    Text(
                                        text = stringResource(
                                            Res.string.feed_rating_label,
                                            formatted,
                                            reviewsData.ratingsCount
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.yellow,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = stringResource(Res.string.poi_rate_your_visit),
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.muted
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (star in 1..5) {
                                    val active = star <= selectedRating
                                    IconButton(
                                        onClick = { selectedRating = star },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (active) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = null,
                                            tint = if (active) tokens.yellow else tokens.muted,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }

                            DesignInputField(
                                value = reviewNotes,
                                onValueChange = {
                                    reviewNotes = it
                                    reviewFeedback = null
                                },
                                placeholder = stringResource(Res.string.poi_rate_notes_placeholder)
                            )

                            PrimaryPillButton(
                                text = stringResource(Res.string.poi_rate_submit),
                                isLoading = isSubmittingReview,
                                height = 44.dp,
                                onClick = {
                                    discoveryViewModel.submitPointRating(
                                        pointId = point.id,
                                        rating = selectedRating,
                                        notes = reviewNotes
                                    ) { ok, err ->
                                        reviewFeedback = if (ok) {
                                            reviewNotes = ""
                                            reviewSavedLabel
                                        } else {
                                            err
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (!reviewFeedback.isNullOrBlank()) {
                                Text(
                                    text = reviewFeedback!!,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.yellow
                                )
                            }

                            val reviews = reviewsData?.reviews.orEmpty()
                            if (reviews.isEmpty()) {
                                Text(
                                    text = stringResource(Res.string.poi_reviews_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.muted
                                )
                            } else {
                                reviews.take(5).forEach { review ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = tokens.card2,
                                        border = BorderStroke(1.dp, tokens.line),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = review.userName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = tokens.text,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "★ ${review.rating}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = tokens.yellow,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (!review.notes.isNullOrBlank()) {
                                                Text(
                                                    text = review.notes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.muted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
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
    val selectedAlgo by discoveryViewModel.selectedTspAlgorithm.collectAsState()
    val optimizationResult by discoveryViewModel.optimizationResult.collectAsState()
    val isOptimizing by discoveryViewModel.isOptimizing.collectAsState()
    val isSavingRoute by discoveryViewModel.isSavingRoute.collectAsState()
    val tokens = MyVoroneshTheme.colors

    var routeTitle by remember { mutableStateOf("") }
    var routeSavedNotice by remember { mutableStateOf(false) }

    val basketPoints = remember(mapState.questPoints, basketIds) {
        discoveryViewModel.basketPoints(mapState.questPoints)
    }
    val totalDistance = remember(basketPoints, userLocation, optimizationResult) {
        optimizationResult?.totalDistanceMeters
            ?: discoveryViewModel.basketTotalDistanceMeters(mapState.questPoints)
    }

    val defaultRouteTitle = stringResource(Res.string.route_default_name, basketPoints.size)

    AmbientGlowBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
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

                    if (basketPoints.size >= 2) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = tokens.card,
                                border = BorderStroke(1.dp, tokens.lineStrong),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = stringResource(Res.string.route_algo_label),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.text,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val algorithms = buildList {
                                        add("nn" to stringResource(Res.string.route_algo_nn))
                                        add("2-opt" to stringResource(Res.string.route_algo_two_opt))
                                        if (basketPoints.size <= 14) {
                                            add("exact" to stringResource(Res.string.route_algo_exact))
                                        }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(algorithms) { (algoId, label) ->
                                            val active = selectedAlgo == algoId
                                            Surface(
                                                onClick = { discoveryViewModel.setTspAlgorithm(algoId) },
                                                shape = CircleShape,
                                                color = if (active) tokens.yellow else tokens.card2,
                                                contentColor = if (active) tokens.onYellow else tokens.text,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (active) tokens.yellow else tokens.lineStrong
                                                )
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (optimizationResult != null && optimizationResult!!.comparisons.isNotEmpty()) {
                                        Text(
                                            text = stringResource(Res.string.route_comparison_title),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.muted
                                        )
                                        optimizationResult!!.comparisons.forEach { cmp ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        Res.string.route_comparison_row,
                                                        cmp.algorithm,
                                                        formatDistanceMeters(cmp.totalDistanceMeters),
                                                        cmp.improvementVsOriginalPercent.roundToInt().coerceAtLeast(0)
                                                    ),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (cmp.algorithm == optimizationResult!!.algorithmUsed) {
                                                        tokens.yellow
                                                    } else {
                                                        tokens.text
                                                    },
                                                    fontWeight = if (cmp.algorithm == optimizationResult!!.algorithmUsed) {
                                                        FontWeight.Bold
                                                    } else {
                                                        FontWeight.Normal
                                                    }
                                                )
                                                Text(
                                                    text = "${formatOneDecimal(cmp.computationTimeMs)} ms",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.muted
                                                )
                                            }
                                        }
                                    }

                                    DesignInputField(
                                        value = routeTitle,
                                        onValueChange = {
                                            routeTitle = it
                                            routeSavedNotice = false
                                        },
                                        placeholder = stringResource(Res.string.route_save_title_placeholder)
                                    )

                                    GhostPillButton(
                                        text = stringResource(Res.string.route_save_cta),
                                        onClick = {
                                            val finalTitle = routeTitle.trim().ifBlank { defaultRouteTitle }
                                            discoveryViewModel.saveCurrentRoute(finalTitle, basketPoints) {
                                                routeSavedNotice = true
                                            }
                                        },
                                        height = 44.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    if (routeSavedNotice && !isSavingRoute) {
                                        Text(
                                            text = stringResource(Res.string.route_saved_toast),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.success
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (basketPoints.size >= 3) {
                        GhostPillButton(
                            text = stringResource(Res.string.route_optimize_action, selectedAlgo),
                            onClick = { discoveryViewModel.optimizeRouteWithServer(mapState.questPoints) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (isOptimizing) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = tokens.yellow, modifier = Modifier.size(22.dp))
                        }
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

    DisposableEffect(Unit) {
        onDispose { mapViewModel.clearGeoFeedback() }
    }

    val routePoints = remember(mapState.questPoints, basketIds) {
        discoveryViewModel.basketPoints(mapState.questPoints)
    }
    val safeStep = activeStep.coerceIn(0, (routePoints.size - 1).coerceAtLeast(0))
    val currentStop = routePoints.getOrNull(safeStep)
    val defaultRouteTitle = stringResource(Res.string.route_default_name, routePoints.size)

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
            val geoFeedback = mapState.geoFeedback?.takeIf { it.pointId == currentStop.id }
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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            userLocation?.accuracyMeters?.let { acc ->
                                Text(
                                    text = stringResource(Res.string.geo_checkin_accuracy, acc.roundToInt()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.muted
                                )
                            }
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
                    }

                    if (geoFeedback != null) {
                        GeoCheckInFeedbackBanner(feedback = geoFeedback)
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
                                    discoveryViewModel.completeActiveRoute(defaultRouteTitle, routePoints)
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
fun GeoCheckInFeedbackBanner(feedback: GeoCheckInFeedback) {
    val tokens = MyVoroneshTheme.colors
    val isRejected = !feedback.accepted
    val borderColor = if (isRejected) tokens.danger else tokens.success
    val bgColor = borderColor.copy(alpha = 0.14f)

    val message = when {
        isRejected && feedback.plausibilityStatus == "TELEPORT_SUSPECTED" -> {
            val kmh = ((feedback.speedFromPreviousMps ?: 0.0) * 3.6)
            stringResource(Res.string.geo_checkin_rejected_teleport, formatOneDecimal(kmh))
        }
        isRejected && feedback.distanceToPointMeters != null -> {
            stringResource(
                Res.string.geo_checkin_rejected_distance,
                feedback.distanceToPointMeters.roundToInt(),
                (feedback.effectiveRadiusMeters ?: 250.0).roundToInt()
            )
        }
        isRejected -> {
            feedback.serverMessage ?: stringResource(Res.string.geo_checkin_rejected_title)
        }
        feedback.queuedOffline -> {
            stringResource(Res.string.geo_checkin_offline_queued)
        }
        feedback.geoVerified -> {
            stringResource(
                Res.string.geo_checkin_verified,
                (feedback.distanceToPointMeters ?: 0.0).roundToInt()
            )
        }
        else -> {
            stringResource(Res.string.geo_checkin_manual)
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isRejected) Icons.Rounded.ErrorOutline else Icons.Rounded.Verified,
                contentDescription = null,
                tint = borderColor,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.text
            )
        }
    }
}

@Composable
private fun PoiCardRow(
    point: QuestPoint,
    distanceMeters: Double?,
    reason: String?,
    averageRating: Double?,
    ratingsCount: Int,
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
                    text = reason?.takeIf { it.isNotBlank() } ?: (point.address ?: point.description),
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
                        text = stringResource(Res.string.common_minutes_short, point.visitDurationMin),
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
                    if (averageRating != null && ratingsCount > 0) {
                        Text(
                            text = "· ★ ${formatOneDecimal(averageRating)}",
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

private fun formatOneDecimal(value: Double): String {
    val tenths = (value * 10.0).roundToInt()
    val whole = tenths / 10
    val frac = kotlin.math.abs(tenths % 10)
    return "$whole.$frac"
}
