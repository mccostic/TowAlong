package com.towalong.app.firebase

import com.towalong.app.model.AppError
import kotlinx.coroutines.flow.Flow

/*
 * The seam between shared code and the native SDKs. Each platform implements these; everything that
 * decides anything sits above them, in common code, where it is tested.
 */

/** What a platform throws, having already translated its SDK's error. */
internal class FirebaseFailure(val error: AppError) : Exception(error.toString())

internal interface AuthSdk {
    /** The signed-in user's id, or null; emits on every change. */
    val userId: Flow<String?>
    val currentUserId: String?

    /** What the sign-in method already knows, to prefill the account form. */
    val knownName: String?
    val knownPhone: String?

    /** Returns once the message is on its way, or the phone has verified itself and signed in. */
    suspend fun sendCode(phone: String)
    suspend fun confirmCode(code: String)

    /** False if the person closed Google's chooser. */
    suspend fun signInWithGoogle(): Boolean
    suspend fun signOut()
}

/** Firestore documents as plain maps. Paths look like `users/{uid}`. */
internal interface DocumentSdk {
    /** The document, or null while it does not exist. Silent until that is known for certain. */
    fun observe(path: String): Flow<Map<String, Any?>?>
    suspend fun get(path: String): Map<String, Any?>?
    suspend fun set(path: String, data: Map<String, Any?>)
    suspend fun update(path: String, data: Map<String, Any?>)
    suspend fun delete(path: String)

    /**
     * The documents of [collection] whose fields equal [equals], by id, again when any changes. Silent until
     * there is something in the cache or the server has answered. [among] further asks for a field to be one of
     * several values, and [between] for a number field to be within bounds.
     */
    fun observeWhere(
        collection: String,
        equals: Map<String, Any> = emptyMap(),
        among: Pair<String, List<Any>>? = null,
        between: Between? = null,
    ): Flow<Map<String, Map<String, Any?>>>

    /** All of the writes happen, or none. */
    suspend fun write(writes: List<Write>)
}

/** [field] from [from] up to, not including, [until]. */
internal data class Between(val field: String, val from: Long, val until: Long)

internal sealed interface Write {
    val path: String
    val data: Map<String, Any?>

    data class Set(override val path: String, override val data: Map<String, Any?>) : Write
    data class Update(override val path: String, override val data: Map<String, Any?>) : Write
}

/** Cloud Storage. */
internal interface FileSdk {
    suspend fun upload(path: String, bytes: ByteArray, contentType: String)

    suspend fun download(path: String, maxBytes: Int): ByteArray
}

internal interface MessagingSdk {
    /** What to address a push to (an installation ID on Android, a token on iOS), again when it changes. */
    val tokens: Flow<String>
    val platform: String
}

internal expect fun authSdk(): AuthSdk
internal expect fun documentSdk(): DocumentSdk
internal expect fun fileSdk(): FileSdk
internal expect fun messagingSdk(): MessagingSdk

/** Crashlytics and Analytics. */
internal expect fun telemetrySdk(): com.towalong.app.data.Telemetry
