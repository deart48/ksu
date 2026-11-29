package com.example.myvoronesh.features.map

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myvoronesh.R
import com.example.myvoronesh.core.ui.theme.OnYellow
import com.example.myvoronesh.core.ui.theme.Yelloww
import com.example.myvoronesh.features.album.PhotoAlbumScreen
import com.example.myvoronesh.features.goals.GoalsScreen
import com.example.myvoronesh.features.map.components.MapContent
import com.example.myvoronesh.features.map.components.PointBottomSheet
import com.example.myvoronesh.features.profile.ProfileScreen
import com.example.myvoronesh.features.quests.EmptyQuestsDialog
import com.example.myvoronesh.features.quests.QuestDialog
import com.example.myvoronesh.features.quests.QuestsScreen
import com.example.myvoronesh.features.quests.QuestsViewModel
import org.koin.androidx.compose.koinViewModel

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun MapScreen(
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = koinViewModel(),
    questsViewModel: QuestsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val questsForDialog by questsViewModel.questsForDialog.collectAsStateWithLifecycle()
    var showQuestDialog by remember { mutableStateOf(false) }

    var mapUpdateTrigger by remember { mutableIntStateOf(0) }

    Box(modifier = modifier.fillMaxSize()) {
        when (uiState.selectedScreen) {
            BottomNavScreen.MAP -> {
                MapContent(
                    viewModel = viewModel,
                    mapUpdateTrigger = mapUpdateTrigger,
                    onQuestsClick = { showQuestDialog = true }
                )
            }
            BottomNavScreen.PROFILE -> {
                ProfileScreen(
                    onBackClick = {
                        viewModel.selectScreen(BottomNavScreen.MAP)
                    },
                    onLogoutClick = onLogout
                )
            }
            BottomNavScreen.GALLERY -> {
                PhotoAlbumScreen(
                    onBackClick = {
                        viewModel.selectScreen(BottomNavScreen.MAP)
                    }
                )
            }
            BottomNavScreen.QUESTS -> {
                QuestsScreen(
                    onBackClick = {
                        viewModel.selectScreen(BottomNavScreen.MAP)
                    },
                    viewModel = questsViewModel
                )
            }
            BottomNavScreen.GOALS -> {
                GoalsScreen(
                    onBackClick = {
                        viewModel.selectScreen(BottomNavScreen.MAP)
                    }
                )
            }
        }

        if (showQuestDialog) {
            if (questsForDialog.isNotEmpty()) {
                QuestDialog(
                    onDismiss = { showQuestDialog = false },
                    quests = questsForDialog,
                    onQuestToggle = { questId, isActive ->
                        questsViewModel.toggleQuestInDialog(questId, isActive)
                    },
                    onSave = {
                        showQuestDialog = false
                    },
                    onMapNeedRefresh = {
                        mapUpdateTrigger++
                    }
                )
            } else {
                EmptyQuestsDialog(
                    onDismiss = { showQuestDialog = false },
                    onGoToQuests = {
                        showQuestDialog = false
                        viewModel.selectScreen(BottomNavScreen.QUESTS)
                    },
                    onMapNeedRefresh = {
                        mapUpdateTrigger++
                    }
                )
            }
        }

        BottomAppBar(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .padding(horizontal = 12.dp)
            ) {
                NavButtonLeft(
                    iconRes = R.drawable.account,
                    label = stringResource(R.string.nav_profile),
                    isSelected = uiState.selectedScreen == BottomNavScreen.PROFILE,
                    onClick = {
                        viewModel.selectScreen(BottomNavScreen.PROFILE)
                    }
                )
                NavButtonLeft(
                    iconRes = R.drawable.mapp,
                    label = stringResource(R.string.nav_gallery),
                    isSelected = uiState.selectedScreen == BottomNavScreen.GALLERY,
                    onClick = {
                        viewModel.selectScreen(BottomNavScreen.GALLERY)
                    }
                )
                NavButtonFalse(
                    iconRes = R.drawable.map,
                    contentDescription = stringResource(R.string.nav_map),
                    isSelected = uiState.selectedScreen == BottomNavScreen.MAP,
                    onClick = {
                        viewModel.selectScreen(BottomNavScreen.MAP)
                    }
                )
                NavButtonRight(
                    iconRes = R.drawable.photo,
                    label = stringResource(R.string.nav_quests),
                    isSelected = uiState.selectedScreen == BottomNavScreen.QUESTS,
                    onClick = {
                        viewModel.selectScreen(BottomNavScreen.QUESTS)
                    }
                )
                NavButtonRight(
                    iconRes = R.drawable.trophy,
                    label = stringResource(R.string.nav_goals),
                    isSelected = uiState.selectedScreen == BottomNavScreen.GOALS,
                    onClick = {
                        viewModel.selectScreen(BottomNavScreen.GOALS)
                    }
                )
            }
        }
    }

    uiState.selectedPoint?.let { point ->
        PointBottomSheet(
            point = point,
            onDismiss = { viewModel.dismissBottomSheet() },
            onVisitToggle = { visited ->
                viewModel.toggleVisited(point.id, visited)
            }
        )
    }
}

@Composable
private fun NavButtonRight(
    iconRes: Int,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundColor = if (isSelected) Yelloww else MaterialTheme.colorScheme.surface
    val textColor = if (isSelected) OnYellow else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .animateContentSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = textColor,
                modifier = Modifier.size(24.dp)
            )
            if (isSelected) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun NavButtonLeft(
    iconRes: Int,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundColor = if (isSelected) Yelloww else MaterialTheme.colorScheme.surface
    val textColor = if (isSelected) OnYellow else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .animateContentSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isSelected) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = textColor,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun NavButtonFalse(
    iconRes: Int,
    contentDescription: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundColor = if (isSelected) Yelloww else MaterialTheme.colorScheme.surface
    val contentColor = if (isSelected) OnYellow else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .size(48.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(24.dp)
        )
    }
}
