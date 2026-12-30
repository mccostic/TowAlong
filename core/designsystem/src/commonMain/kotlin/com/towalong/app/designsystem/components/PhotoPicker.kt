package com.towalong.app.designsystem.components

import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.towalong.app.model.DocumentFile
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.ImageFormat
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.compressImage
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberCameraPickerLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * Returns a function that asks for pictures: one from the camera, or up to [max] from the library. They come
 * back as JPEGs no bigger than a screen needs, so they upload quickly and every phone can show them.
 */
@Composable
fun rememberPhotoPicker(title: String, max: Int = 1, onPhotos: (List<DocumentFile>) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    val picked: (List<PlatformFile>) -> Unit = { files ->
        // Some older phones let more be picked than asked for.
        val wanted = files.take(max.coerceAtLeast(1))
        if (wanted.isNotEmpty()) {
            scope.launch { onPhotos(wanted.map { jpeg(it) }) }
        }
    }
    val camera = rememberCameraPickerLauncher { file -> picked(listOfNotNull(file)) }
    // Android refuses a multiple choice of fewer than two, so the last one is picked singly.
    val one = rememberFilePickerLauncher(FileKitType.Image) { file -> picked(listOfNotNull(file)) }
    val several = rememberFilePickerLauncher(FileKitType.Image, FileKitMode.Multiple(max.coerceAtLeast(2))) { files ->
        picked(files.orEmpty())
    }

    if (asking) {
        TowAlongBottomSheet(title, { asking = false }) {
            TowAlongActionRow(TowAlongIcons.Upload, stringResource(Res.string.take_photo), {
                asking = false
                camera.launch()
            })
            TowAlongActionRow(TowAlongIcons.List, stringResource(Res.string.from_library), {
                asking = false
                if (max > 1) several.launch() else one.launch()
            })
        }
    }
    return { asking = true }
}

private suspend fun jpeg(file: PlatformFile): DocumentFile {
    val bytes = try {
        FileKit.compressImage(file, ImageFormat.JPEG, quality = 80, maxWidth = 1600, maxHeight = 1600)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Not a picture: handed on empty, which the form refuses with a reason.
        ByteArray(0)
    }
    return DocumentFile("photo.jpg", bytes)
}
