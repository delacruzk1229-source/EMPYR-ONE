package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import coil.compose.rememberAsyncImagePainter

/**
 * Shows uploaded event artwork without cropping or stretching it.
 * The rendered height follows the image's intrinsic width/height ratio.
 */
@Composable
fun EventPhoto(
    photoUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val painter = rememberAsyncImagePainter(model = photoUrl)
    val intrinsicSize = painter.intrinsicSize
    val ratio = remember(intrinsicSize) {
        if (
            intrinsicSize != Size.Unspecified &&
            intrinsicSize.width.isFinite() &&
            intrinsicSize.height.isFinite() &&
            intrinsicSize.width > 0f &&
            intrinsicSize.height > 0f
        ) intrinsicSize.width / intrinsicSize.height else 16f / 9f
    }

    Image(
        painter = painter,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(14.dp))
    )
}
