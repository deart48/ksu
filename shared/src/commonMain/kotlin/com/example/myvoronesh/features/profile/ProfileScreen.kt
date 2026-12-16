package com.example.myvoronesh.features.profile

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.myvoronesh.core.platform.rememberMediaPicker
import com.example.myvoronesh.core.ui.components.AmbientGlowBackground
import com.example.myvoronesh.core.ui.components.DesignInputField
import com.example.myvoronesh.core.ui.components.DesignSwitch
import com.example.myvoronesh.core.ui.components.GhostPillButton
import com.example.myvoronesh.core.ui.components.HighlightPillText
import com.example.myvoronesh.core.ui.components.PrimaryPillButton
import com.example.myvoronesh.core.ui.components.SectionEyebrow
import com.example.myvoronesh.core.ui.components.TonedRemoteImage
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import com.example.myvoronesh.core.utils.formatBirthDate
import com.example.myvoronesh.core.utils.formatDistanceMeters
import com.example.myvoronesh.core.utils.isValidBirthDate
import com.example.myvoronesh.data.local.OfflineSyncManager
import com.example.myvoronesh.data.local.SavedRoute
import com.example.myvoronesh.features.discovery.DiscoveryViewModel
import com.example.myvoronesh.features.map.MapViewModel
import com.example.myvoronesh.features.map.models.QuestPoint
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.common_cancel
import myvoronesh.shared.generated.resources.common_save
import myvoronesh.shared.generated.resources.edit_profile_birth_date_incomplete
import myvoronesh.shared.generated.resources.edit_profile_birth_date_invalid
import myvoronesh.shared.generated.resources.edit_profile_birth_date_label
import myvoronesh.shared.generated.resources.edit_profile_birth_date_placeholder
import myvoronesh.shared.generated.resources.edit_profile_email_label
import myvoronesh.shared.generated.resources.edit_profile_email_placeholder
import myvoronesh.shared.generated.resources.edit_profile_name_label
import myvoronesh.shared.generated.resources.edit_profile_name_placeholder
import myvoronesh.shared.generated.resources.edit_profile_name_required
import myvoronesh.shared.generated.resources.edit_profile_title
import myvoronesh.shared.generated.resources.offline_mode_badge
import myvoronesh.shared.generated.resources.offline_sync_all_synced
import myvoronesh.shared.generated.resources.offline_sync_pending
import myvoronesh.shared.generated.resources.offline_sync_retry
import myvoronesh.shared.generated.resources.offline_sync_status_title
import myvoronesh.shared.generated.resources.offline_sync_syncing
import myvoronesh.shared.generated.resources.profile_achievements_shortcut
import myvoronesh.shared.generated.resources.profile_avatar_cd
import myvoronesh.shared.generated.resources.profile_avatar_hint
import myvoronesh.shared.generated.resources.profile_birth_date
import myvoronesh.shared.generated.resources.profile_dark_theme
import myvoronesh.shared.generated.resources.profile_default_name
import myvoronesh.shared.generated.resources.profile_email
import myvoronesh.shared.generated.resources.profile_email_unset
import myvoronesh.shared.generated.resources.profile_empty_subtitle
import myvoronesh.shared.generated.resources.profile_empty_title
import myvoronesh.shared.generated.resources.profile_favorites_empty
import myvoronesh.shared.generated.resources.profile_help_contact
import myvoronesh.shared.generated.resources.profile_help_title
import myvoronesh.shared.generated.resources.profile_logout
import myvoronesh.shared.generated.resources.profile_logout_message
import myvoronesh.shared.generated.resources.profile_logout_stay
import myvoronesh.shared.generated.resources.profile_logout_title
import myvoronesh.shared.generated.resources.profile_manage_interests
import myvoronesh.shared.generated.resources.profile_routes_empty
import myvoronesh.shared.generated.resources.profile_routes_meta
import myvoronesh.shared.generated.resources.profile_streak_days
import myvoronesh.shared.generated.resources.profile_streak_title
import myvoronesh.shared.generated.resources.profile_tab_favorites
import myvoronesh.shared.generated.resources.profile_tab_info
import myvoronesh.shared.generated.resources.profile_tab_routes
import myvoronesh.shared.generated.resources.profile_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import kotlinx.coroutines.launch

private enum class ProfileSubTab { INFO, FAVORITES, ROUTES }

@Composable
fun ProfileScreen(
    isDarkTheme: Boolean,
    onLoggedOut: () -> Unit,
    onOpenGoalsTab: () -> Unit,
    onOpenInterests: () -> Unit,
    onOpenPoiDetail: (String) -> Unit,
    onReplayRoute: (List<QuestPoint>) -> Unit,
    profileViewModel: ProfileViewModel = koinViewModel(),
    discoveryViewModel: DiscoveryViewModel = koinViewModel(),
    mapViewModel: MapViewModel = koinViewModel(),
    offlineSyncManager: OfflineSyncManager = koinInject()
) {
    val state by profileViewModel.uiState.collectAsState()
    val favoriteIds by discoveryViewModel.favoritePointIds.collectAsState()
    val savedRoutes by discoveryViewModel.savedRoutes.collectAsState()
    val localStreakDays by discoveryViewModel.activityStreakDays.collectAsState()
    val selectedInterests by discoveryViewModel.selectedInterests.collectAsState()
    val availableThemes by discoveryViewModel.availableThemes.collectAsState()
    val mapState by mapViewModel.uiState.collectAsState()
    val isOnline by offlineSyncManager.isOnline.collectAsState()
    val pendingSyncCount by offlineSyncManager.pendingCount.collectAsState()
    val isSyncing by offlineSyncManager.isSyncing.collectAsState()
    val scope = rememberCoroutineScope()
    val tokens = MyVoroneshTheme.colors

    val streakDays = maxOf(state.profile.streakDays, localStreakDays)

    var activeSubTab by remember { mutableStateOf(ProfileSubTab.INFO) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val mediaPicker = rememberMediaPicker { picked ->
        if (picked != null) {
            profileViewModel.uploadAvatar(picked)
        }
    }

    LaunchedEffect(Unit) {
        profileViewModel.loadProfile()
        discoveryViewModel.syncFavoritesAndRoutes()
        discoveryViewModel.loadTagsAndInterests()
    }

    val favoritePoints = remember(mapState.questPoints, favoriteIds) {
        mapState.questPoints.filter { it.id in favoriteIds }
    }

    val displayName = state.profile.name.ifBlank { stringResource(Res.string.profile_default_name) }
    val initials = displayName.trim().split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "Я" }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionEyebrow(text = stringResource(Res.string.profile_title))
                    Surface(
                        onClick = profileViewModel::showEditDialog,
                        shape = CircleShape,
                        color = tokens.card,
                        border = BorderStroke(1.dp, tokens.lineStrong),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = tokens.yellow,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // 132dp Yellow Circle Avatar + Name + Email
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Box(
                            modifier = Modifier
                                .size(132.dp)
                                .clip(CircleShape)
                                .background(tokens.yellow)
                                .border(3.dp, tokens.lineStrong, CircleShape)
                                .clickable { mediaPicker() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (!state.profile.avatarFullUrl.isNullOrBlank()) {
                                TonedRemoteImage(
                                    model = state.profile.avatarFullUrl,
                                    contentDescription = stringResource(Res.string.profile_avatar_cd),
                                    contentScale = ContentScale.Crop,
                                    applyTone = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp),
                                    color = tokens.onYellow,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (state.isUploadingAvatar) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(tokens.bg.copy(alpha = 0.6f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = tokens.yellow)
                                }
                            }
                        }

                        Surface(
                            onClick = { mediaPicker() },
                            shape = CircleShape,
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = tokens.text,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineLarge,
                        color = tokens.text,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.profile.email.ifBlank { stringResource(Res.string.profile_email_unset) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(Res.string.profile_avatar_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.faint,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Segmented Sub-tabs: Profile / Favorites / Routes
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
                        ProfileSubTab.INFO to stringResource(Res.string.profile_tab_info),
                        ProfileSubTab.FAVORITES to "${stringResource(Res.string.profile_tab_favorites)} (${favoritePoints.size})",
                        ProfileSubTab.ROUTES to "${stringResource(Res.string.profile_tab_routes)} (${savedRoutes.size})"
                    )
                    tabs.forEach { (tab, label) ->
                        val active = activeSubTab == tab
                        Surface(
                            onClick = { activeSubTab = tab },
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
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            when (activeSubTab) {
                ProfileSubTab.INFO -> {
                    // Streak + Achievements shortcut
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = tokens.card,
                                border = BorderStroke(1.dp, tokens.lineStrong),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = tokens.yellow,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(Res.string.profile_streak_title),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.muted
                                        )
                                        Text(
                                            text = stringResource(Res.string.profile_streak_days, streakDays),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tokens.text,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = onOpenGoalsTab,
                                shape = RoundedCornerShape(20.dp),
                                color = tokens.card,
                                border = BorderStroke(1.dp, tokens.lineStrong),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = tokens.yellow,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = stringResource(Res.string.profile_achievements_shortcut),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.text,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }

                    // Profile Info card
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (state.profile.name.isBlank() && state.profile.email.isBlank() && state.profile.birthDate.isBlank()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = profileViewModel::showEditDialog)
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = stringResource(Res.string.profile_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.text,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(Res.string.profile_empty_subtitle),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.muted
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Cake,
                                            contentDescription = null,
                                            tint = tokens.yellow,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Column {
                                            Text(
                                                text = stringResource(Res.string.profile_birth_date),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.muted
                                            )
                                            Text(
                                                text = state.profile.birthDate.ifBlank { "—" },
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = tokens.text
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Email,
                                            contentDescription = null,
                                            tint = tokens.yellow,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Column {
                                            Text(
                                                text = stringResource(Res.string.profile_email),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.muted
                                            )
                                            Text(
                                                text = state.profile.email.ifBlank { "—" },
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = tokens.text
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Manage Interests shortcut
                    item {
                        Surface(
                            onClick = onOpenInterests,
                            shape = RoundedCornerShape(22.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = tokens.yellow,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(Res.string.profile_manage_interests),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.text,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${selectedInterests.size} / ${availableThemes.size.coerceAtLeast(6)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.muted
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = tokens.muted
                                )
                            }
                        }
                    }

                    // Dark Theme Toggle
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DarkMode,
                                        contentDescription = null,
                                        tint = tokens.yellow,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = stringResource(Res.string.profile_dark_theme),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.text,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                DesignSwitch(
                                    checked = isDarkTheme,
                                    onCheckedChange = { profileViewModel.toggleDarkTheme() }
                                )
                            }
                        }
                    }

                    // Offline & Sync status card
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            !isOnline -> Icons.Rounded.CloudOff
                                            pendingSyncCount > 0 -> Icons.Rounded.Sync
                                            else -> Icons.Rounded.CloudDone
                                        },
                                        contentDescription = null,
                                        tint = if (!isOnline) tokens.muted else if (pendingSyncCount > 0) tokens.yellow else tokens.success,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(Res.string.offline_sync_status_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.text,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = when {
                                                isSyncing -> stringResource(Res.string.offline_sync_syncing)
                                                !isOnline -> stringResource(Res.string.offline_mode_badge)
                                                pendingSyncCount > 0 -> stringResource(Res.string.offline_sync_pending, pendingSyncCount)
                                                else -> stringResource(Res.string.offline_sync_all_synced)
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = tokens.muted
                                        )
                                    }
                                }
                                if (isOnline && pendingSyncCount > 0 && !isSyncing) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                offlineSyncManager.flushPendingActions()
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.offline_sync_retry),
                                            color = tokens.yellow,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Telegram @helpme card
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SupportAgent,
                                    contentDescription = null,
                                    tint = tokens.yellow,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(Res.string.profile_help_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.text,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(Res.string.profile_help_contact),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.muted
                                    )
                                }
                            }
                        }
                    }

                    // Logout button
                    item {
                        Surface(
                            onClick = { showLogoutConfirm = true },
                            shape = RoundedCornerShape(22.dp),
                            color = tokens.danger.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, tokens.danger.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    tint = tokens.danger,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = stringResource(Res.string.profile_logout),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.danger,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                ProfileSubTab.FAVORITES -> {
                    if (favoritePoints.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = tokens.card,
                                border = BorderStroke(1.dp, tokens.lineStrong),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = tokens.yellow,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Text(
                                        text = stringResource(Res.string.profile_favorites_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.muted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(favoritePoints, key = { it.id }) { pt ->
                            Surface(
                                onClick = { onOpenPoiDetail(pt.id) },
                                shape = RoundedCornerShape(20.dp),
                                color = tokens.card,
                                border = BorderStroke(1.dp, tokens.lineStrong),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pt.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.text,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = pt.address ?: pt.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = tokens.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { discoveryViewModel.toggleFavorite(pt.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = null,
                                            tint = tokens.yellow
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ProfileSubTab.ROUTES -> {
                    if (savedRoutes.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = tokens.card,
                                border = BorderStroke(1.dp, tokens.lineStrong),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Route,
                                        contentDescription = null,
                                        tint = tokens.yellow,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Text(
                                        text = stringResource(Res.string.profile_routes_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.muted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(savedRoutes, key = { it.id }) { route: SavedRoute ->
                            val byId = mapState.questPoints.associateBy { it.id }
                            val routePoints = route.pointIds.mapNotNull { byId[it] }
                            Surface(
                                onClick = {
                                    if (routePoints.isNotEmpty()) {
                                        onReplayRoute(routePoints)
                                    }
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = tokens.card,
                                border = BorderStroke(1.dp, tokens.lineStrong),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = route.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.text,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = stringResource(
                                                Res.string.profile_routes_meta,
                                                route.pointIds.size,
                                                formatDistanceMeters(route.distanceMeters.toDouble()),
                                                route.algorithm
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = tokens.muted
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { discoveryViewModel.deleteSavedRoute(route.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = null,
                                                tint = tokens.muted
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = tokens.yellow
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showEditDialog) {
        EditProfileDialog(
            initialName = state.profile.name,
            initialBirthDate = state.profile.birthDate,
            initialEmail = state.profile.email,
            isSaving = state.isSaving,
            onDismiss = profileViewModel::hideEditDialog,
            onSave = { name, birthDate, email ->
                profileViewModel.updateProfile(name, birthDate, email)
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(stringResource(Res.string.profile_logout_title)) },
            text = { Text(stringResource(Res.string.profile_logout_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        profileViewModel.logout(onLoggedOut)
                    }
                ) {
                    Text(stringResource(Res.string.profile_logout), color = tokens.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text(stringResource(Res.string.profile_logout_stay))
                }
            }
        )
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialBirthDate: String,
    initialEmail: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val tokens = MyVoroneshTheme.colors
    var name by remember { mutableStateOf(initialName) }
    var birthDate by remember { mutableStateOf(initialBirthDate) }
    var email by remember { mutableStateOf(initialEmail) }

    var nameError by remember { mutableStateOf(false) }
    var birthError by remember { mutableStateOf<String?>(null) }

    val nameReqMsg = stringResource(Res.string.edit_profile_name_required)
    val birthIncompleteMsg = stringResource(Res.string.edit_profile_birth_date_incomplete)
    val birthInvalidMsg = stringResource(Res.string.edit_profile_birth_date_invalid)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = tokens.card,
            border = BorderStroke(1.dp, tokens.lineStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HighlightPillText(
                    markupText = stringResource(Res.string.edit_profile_title),
                    style = MaterialTheme.typography.headlineMedium,
                    uppercase = true
                )

                DesignInputField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = false
                    },
                    label = stringResource(Res.string.edit_profile_name_label),
                    placeholder = stringResource(Res.string.edit_profile_name_placeholder),
                    isError = nameError,
                    errorText = if (nameError) nameReqMsg else null
                )

                DesignInputField(
                    value = birthDate,
                    onValueChange = {
                        birthDate = formatBirthDate(it)
                        birthError = null
                    },
                    label = stringResource(Res.string.edit_profile_birth_date_label),
                    placeholder = stringResource(Res.string.edit_profile_birth_date_placeholder),
                    isError = birthError != null,
                    errorText = birthError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                DesignInputField(
                    value = email,
                    onValueChange = { email = it },
                    label = stringResource(Res.string.edit_profile_email_label),
                    placeholder = stringResource(Res.string.edit_profile_email_placeholder),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GhostPillButton(
                        text = stringResource(Res.string.common_cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        height = 48.dp
                    )
                    PrimaryPillButton(
                        text = stringResource(Res.string.common_save),
                        isLoading = isSaving,
                        onClick = {
                            if (name.isBlank()) {
                                nameError = true
                                return@PrimaryPillButton
                            }
                            if (birthDate.isNotBlank()) {
                                if (birthDate.length < 10) {
                                    birthError = birthIncompleteMsg
                                    return@PrimaryPillButton
                                }
                                if (!isValidBirthDate(birthDate)) {
                                    birthError = birthInvalidMsg
                                    return@PrimaryPillButton
                                }
                            }
                            onSave(name, birthDate, email)
                        },
                        modifier = Modifier.weight(1f),
                        height = 48.dp
                    )
                }
            }
        }
    }
}
