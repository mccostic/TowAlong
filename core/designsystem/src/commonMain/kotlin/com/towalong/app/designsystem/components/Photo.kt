package com.towalong.app.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.theme.TowAlong
import org.jetbrains.compose.resources.decodeToImageBitmap

/** A square thumbnail. [bytes] is null while the picture is being fetched. */
@Composable
fun TowAlongPhoto(bytes: ByteArray?, description: String, modifier: Modifier = Modifier) {
    val image = remember(bytes) { bytes?.let { runCatching { it.decodeToImageBitmap() }.getOrNull() } }
    Box(
        modifier.size(96.dp).clip(RoundedCornerShape(TowAlong.shapes.md)).background(TowAlong.colors.surfaceMuted),
        Alignment.Center,
    ) {
        if (image == null) {
            TowAlongIcon(TowAlongIcons.Upload, description, tint = TowAlong.colors.contentMuted)
        } else {
            Image(image, description, Modifier.size(96.dp), contentScale = ContentScale.Crop)
        }
    }
}
