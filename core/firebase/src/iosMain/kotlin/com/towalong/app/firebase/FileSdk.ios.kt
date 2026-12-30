@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.towalong.app.firebase

import com.towalong.app.model.AppError
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.create
import swiftPMImport.com.towalong.core.firebase.FIRStorage
import swiftPMImport.com.towalong.core.firebase.FIRStorageMetadata

internal actual fun fileSdk(): FileSdk = object : FileSdk {
    override suspend fun upload(path: String, bytes: ByteArray, contentType: String) {
        // The repository refuses empty files, which have no first byte to point at.
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        val metadata = FIRStorageMetadata()
        metadata.setContentType(contentType)
        awaitCompletion<Unit>(::translate) { done ->
            FIRStorage.storage().referenceWithPath(path).putData(data, metadata) { _, error -> done(Unit, error) }
        }
    }

    override suspend fun download(path: String, maxBytes: Int): ByteArray {
        val data = awaitCompletion<NSData>(::translate) { done ->
            FIRStorage.storage().referenceWithPath(path).dataWithMaxSize(maxBytes.toLong()) { data, error -> done(data, error) }
        } ?: throw FirebaseFailure(AppError.Unexpected("The file came back empty"))
        val length = data.length.toInt()
        return if (length == 0) ByteArray(0) else data.bytes!!.readBytes(length)
    }
}

/** The numbers are FIRStorageErrorCode values. */
private fun translate(error: NSError) = FirebaseFailure(
    when (error.code.toInt()) {
        -13021 -> AppError.NotAllowed
        -13030 -> AppError.Network
        else -> AppError.Unexpected(error.localizedDescription)
    },
)
