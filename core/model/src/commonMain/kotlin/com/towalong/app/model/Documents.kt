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
    val photoProblem: Problem?
        get() = problem ?: if (contentType?.startsWith("image/") == true) null else Problem.NOT_A_PHOTO

    /** Why it can't be handed in, or null if it can. firebase/storage.rules has the same limits. */
    val problem: Problem?
        get() = when {
            contentType == null -> Problem.NOT_A_PHOTO_OR_PDF
            bytes.isEmpty() -> Problem.EMPTY_FILE
            bytes.size > MAX_BYTES -> Problem.FILE_TOO_BIG
            else -> null
        }

    companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
    }
}
