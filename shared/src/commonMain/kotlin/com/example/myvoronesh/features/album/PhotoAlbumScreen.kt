package com.example.myvoronesh.features.album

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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myvoronesh.core.ui.components.AmbientGlowBackground
import com.example.myvoronesh.core.ui.components.HighlightPillText
import com.example.myvoronesh.core.ui.components.PrimaryPillButton
import com.example.myvoronesh.core.ui.components.SectionEyebrow
import com.example.myvoronesh.core.ui.components.TonedRemoteImage
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import com.example.myvoronesh.features.album.models.Photo
import com.example.myvoronesh.features.album.models.PublicPhoto
import com.example.myvoronesh.features.map.ZoomablePhotoLightbox
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.album_empty_subtitle
import myvoronesh.shared.generated.resources.album_empty_title
import myvoronesh.shared.generated.resources.album_hero
import myvoronesh.shared.generated.resources.album_public_empty_subtitle
import myvoronesh.shared.generated.resources.album_public_empty_title
import myvoronesh.shared.generated.resources.album_subhead
import myvoronesh.shared.generated.resources.album_tab_mine
import myvoronesh.shared.generated.resources.album_tab_public
import myvoronesh.shared.generated.resources.album_title
import myvoronesh.shared.generated.resources.common_cancel
import myvoronesh.shared.generated.resources.common_delete
import myvoronesh.shared.generated.resources.common_retry
import myvoronesh.shared.generated.resources.photo_delete_dialog_message
import myvoronesh.shared.generated.resources.photo_delete_dialog_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private enum class AlbumTab { MINE, PUBLIC }

@Composable
fun PhotoAlbumScreen(
    viewModel: PhotoAlbumViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val tokens = MyVoroneshTheme.colors

    var activeTab by remember { mutableStateOf(AlbumTab.MINE) }
    var lightboxImage by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var photoToDelete by remember { mutableStateOf<Photo?>(null) }

    LaunchedEffect(Unit) {
        viewModel.loadPhotos()
        viewModel.loadPublicPhotos()
    }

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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        SectionEyebrow(text = stringResource(Res.string.album_title))
                        Spacer(modifier = Modifier.height(6.dp))
                        HighlightPillText(
                            markupText = stringResource(Res.string.album_hero),
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 32.sp,
                                lineHeight = 36.sp
                            ),
                            uppercase = true
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(Res.string.album_subhead),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.muted
                        )
                    }

                    val badgeCount = if (activeTab == AlbumTab.MINE) state.totalPhotos else state.publicPhotos.size
                    if (badgeCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = tokens.yellow,
                            contentColor = tokens.onYellow
                        ) {
                            Text(
                                text = "$badgeCount",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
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
                        AlbumTab.MINE to stringResource(Res.string.album_tab_mine),
                        AlbumTab.PUBLIC to stringResource(Res.string.album_tab_public)
                    )
                    tabs.forEach { (tab, label) ->
                        val active = activeTab == tab
                        Surface(
                            onClick = {
                                activeTab = tab
                                if (tab == AlbumTab.PUBLIC) viewModel.loadPublicPhotos()
                            },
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

            if (activeTab == AlbumTab.MINE) {
                if (state.isLoading && state.photosByLocation.isEmpty()) {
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
                } else if (!state.error.isNullOrBlank() && state.photosByLocation.isEmpty()) {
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
                                    onClick = viewModel::loadPhotos,
                                    height = 44.dp
                                )
                            }
                        }
                    }
                } else if (state.photosByLocation.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = tokens.yellow,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = stringResource(Res.string.album_empty_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.text,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = stringResource(Res.string.album_empty_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.muted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(state.photosByLocation, key = { it.pointId }) { group ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.locationName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.text,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${group.questName} · ${group.date}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tokens.muted
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = tokens.card2,
                                    border = BorderStroke(1.dp, tokens.line)
                                ) {
                                    Text(
                                        text = "${group.photos.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tokens.text,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            val rows = group.photos.chunked(2)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                rows.forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowItems.forEach { photo ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .border(1.dp, tokens.lineStrong, RoundedCornerShape(20.dp))
                                                    .clickable {
                                                        val url = photo.imageUrl ?: photo.thumbnailUrl
                                                        if (url != null) {
                                                            lightboxImage = url to photo.description
                                                        }
                                                    }
                                            ) {
                                                TonedRemoteImage(
                                                    model = photo.thumbnailUrl ?: photo.imageUrl,
                                                    contentDescription = photo.description,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                Surface(
                                                    onClick = { photoToDelete = photo },
                                                    shape = CircleShape,
                                                    color = Color.Black.copy(alpha = 0.65f),
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                        .size(28.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Delete,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (rowItems.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (state.isLoadingPublic && state.publicPhotos.isEmpty()) {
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
                } else if (state.publicPhotos.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.lineStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = tokens.yellow,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = stringResource(Res.string.album_public_empty_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.text,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = stringResource(Res.string.album_public_empty_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.muted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(state.publicPhotos, key = { it.id }) { photo ->
                        PublicPhotoCard(
                            photo = photo,
                            onOpenLightbox = {
                                val url = photo.imageUrl ?: photo.thumbnailUrl
                                if (url != null) {
                                    lightboxImage = url to (photo.description.ifBlank { photo.pointTitle })
                                }
                            },
                            onToggleLike = { viewModel.togglePublicPhotoLike(photo.id) }
                        )
                    }
                }
            }
        }
    }

    val lightbox = lightboxImage
    if (lightbox != null) {
        ZoomablePhotoLightbox(
            imageUrl = lightbox.first,
            caption = lightbox.second,
            onDismiss = { lightboxImage = null }
        )
    }

    val targetDelete = photoToDelete
    if (targetDelete != null) {
        AlertDialog(
            onDismissRequest = { photoToDelete = null },
            title = { Text(stringResource(Res.string.photo_delete_dialog_title)) },
            text = { Text(stringResource(Res.string.photo_delete_dialog_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        photoToDelete = null
                        viewModel.deletePhoto(targetDelete.id)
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
private fun PublicPhotoCard(
    photo: PublicPhoto,
    onOpenLightbox: () -> Unit,
    onToggleLike: () -> Unit
) {
    val tokens = MyVoroneshTheme.colors

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = tokens.card,
        border = BorderStroke(1.dp, tokens.lineStrong),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = photo.userName,
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.text,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = photo.pointTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onToggleLike,
                    shape = CircleShape,
                    color = if (photo.likedByMe) tokens.yellow.copy(alpha = 0.16f) else tokens.card2,
                    border = BorderStroke(
                        1.dp,
                        if (photo.likedByMe) tokens.yellow else tokens.lineStrong
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (photo.likedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = if (photo.likedByMe) tokens.yellow else tokens.muted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${photo.likesCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (photo.likedByMe) tokens.yellow else tokens.text,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, tokens.line, RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenLightbox)
            ) {
                TonedRemoteImage(
                    model = photo.thumbnailUrl ?: photo.imageUrl,
                    contentDescription = photo.description,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (photo.description.isNotBlank()) {
                Text(
                    text = photo.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted
                )
            }
        }
    }
}
