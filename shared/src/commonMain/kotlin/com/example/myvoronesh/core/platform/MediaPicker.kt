package com.example.myvoronesh.core.platform

import androidx.compose.runtime.Composable

class PickedImage(
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String
)

@Composable
expect fun rememberMediaPicker(
    onImagePicked: (PickedImage?) -> Unit
): () -> Unit
