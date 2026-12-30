package com.towalong.app.firebase

import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.towalong.app.model.AppError
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.tasks.await

internal actual fun fileSdk(): FileSdk = object : FileSdk {
    override suspend fun upload(path: String, bytes: ByteArray, contentType: String) = translating {
        val metadata = StorageMetadata.Builder().setContentType(contentType).build()
        FirebaseStorage.getInstance().getReference(path).putBytes(bytes, metadata).await()
        Unit
    }

    override suspend fun download(path: String, maxBytes: Int): ByteArray = translating {
        FirebaseStorage.getInstance().getReference(path).getBytes(maxBytes.toLong()).await()
    }
}

private suspend fun <T> translating(block: suspend () -> T): T = try {
    block()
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
