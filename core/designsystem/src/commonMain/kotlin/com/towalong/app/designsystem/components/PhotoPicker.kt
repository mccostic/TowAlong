package com.towalong.app.designsystem.components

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
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberCameraPickerLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * Returns a function that asks for a picture, from the camera or the library. It comes back as a JPEG no
 * bigger than a screen needs, so it uploads quickly and every phone can show it.
 */
@Composable
fun rememberPhotoPicker(title: String, onPhoto: (DocumentFile) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    val picked: (PlatformFile?) -> Unit = { file ->
        if (file != null) {
            scope.launch {
                val jpeg = try {
                    FileKit.compressImage(file, ImageFormat.JPEG, quality = 80, maxWidth = 1600, maxHeight = 1600)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Not a picture: handed on empty, which the form refuses with a reason.
                    ByteArray(0)
                }
                onPhoto(DocumentFile("photo.jpg", jpeg))
            }
        }
    }
    val camera = rememberCameraPickerLauncher(onResult = picked)
    val library = rememberFilePickerLauncher(FileKitType.Image, onResult = picked)

    if (asking) {
        TowAlongBottomSheet(title, { asking = false }) {
            TowAlongActionRow(TowAlongIcons.Upload, "Take a photo", {
                asking = false
                camera.launch()
            })
            TowAlongActionRow(TowAlongIcons.List, "Choose from library", {
                asking = false
                library.launch()
            })
        }
    }
    return { asking = true }
}
