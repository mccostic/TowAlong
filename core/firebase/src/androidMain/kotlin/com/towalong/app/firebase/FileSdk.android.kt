package com.towalong.app.firebase

import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.towalong.app.model.AppError
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.tasks.await

internal actual fun fileSdk(): FileSdk = object : FileSdk {
    override suspend fun upload(path: String, bytes: ByteArray, contentType: String) {
        try {
            val metadata = StorageMetadata.Builder().setContentType(contentType).build()
            FirebaseStorage.getInstance().getReference(path).putBytes(bytes, metadata).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw FirebaseFailure(
                when ((e as? StorageException)?.errorCode) {
                    StorageException.ERROR_NOT_AUTHORIZED -> AppError.NotAllowed
                    StorageException.ERROR_RETRY_LIMIT_EXCEEDED -> AppError.Network
                    else -> AppError.Unexpected(e.message)
                },
            )
        }
    }
}
