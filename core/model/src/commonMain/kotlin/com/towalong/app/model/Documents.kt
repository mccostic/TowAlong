package com.towalong.app.model

/** A file a company hands in to be approved. */
class DocumentFile(val name: String, val bytes: ByteArray) {
    /** Null if it is not a photo or a PDF. */
    val contentType: String?
        get() = when (name.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "heic", "heif" -> "image/heic"
            "webp" -> "image/webp"
            else -> null
        }

    /** Why it isn't a usable picture, or null if it is. */
    val photoProblem: String?
        get() = problem ?: if (contentType?.startsWith("image/") == true) null else "Choose a photo"

    /** Why it can't be handed in, or null if it can. firebase/storage.rules has the same limits. */
    val problem: String?
        get() = when {
            contentType == null -> "Choose a photo or a PDF"
            bytes.isEmpty() -> "That file is empty"
            bytes.size > MAX_BYTES -> "That file is over 5 MB"
            else -> null
        }

    companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
    }
}
