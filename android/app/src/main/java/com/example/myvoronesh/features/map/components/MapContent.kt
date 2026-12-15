package com.example.myvoronesh.features.map.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myvoronesh.R
import com.example.myvoronesh.core.platform.NativeVoronezhMap
import com.example.myvoronesh.core.platform.MapPin
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import com.example.myvoronesh.core.ui.theme.QuestPalette
import com.example.myvoronesh.features.map.MapViewModel

@Composable
fun MapContent(
    viewModel: MapViewModel,
    mapUpdateTrigger: Int,
    onQuestsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = MyVoroneshTheme.colors.isDark
    val pins = uiState.visiblePoints.map { point ->
        MapPin(
            id = point.id,
            questId = point.questId,
            title = point.title,
            latitude = point.latitude,
            longitude = point.longitude,
            visited = point.visited,
            accentColorHex = QuestPalette.accentHexFor(point.questId, isDark),
            isSelected = uiState.selectedPoint?.id == point.id
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        NativeVoronezhMap(
            pins = pins,
            routePoints = uiState.activeRoutePoints,
            userLocation = null,
            focusTarget = uiState.focusTarget,
            mapUpdateTrigger = mapUpdateTrigger,
            onPinClick = viewModel::onPinSelected,
            modifier = Modifier.fillMaxSize()
        )

        FloatingActionButton(
            onClick = onQuestsClick,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 48.dp, end = 16.dp)
                .size(43.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(17.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.maps),
                contentDescription = stringResource(R.string.map_quests_cd),
                modifier = Modifier
                    .size(25.dp)
                    .alpha(0.85f)
            )
        }

        if (uiState.visiblePoints.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 48.dp, start = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                )
            ) {
                Text(
                    text = stringResource(R.string.map_points_count, uiState.visiblePoints.size),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
