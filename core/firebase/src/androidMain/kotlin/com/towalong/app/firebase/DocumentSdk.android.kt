package com.towalong.app.firebase

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.towalong.app.model.AppError
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

internal actual fun documentSdk(): DocumentSdk = object : DocumentSdk {
    private val firestore = FirebaseFirestore.getInstance()

    override fun observe(path: String): Flow<Map<String, Any?>?> = callbackFlow {
        val registration = firestore.document(path).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                close(error.asFailure())
            } else if (snapshot != null && (snapshot.exists() || !snapshot.metadata.isFromCache)) {
                // "Not in the cache" is not "does not exist": an offline start must not look like a new account.
                trySend(snapshot.data)
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun get(path: String): Map<String, Any?>? = translating { firestore.document(path).get().await().data }

    override suspend fun set(path: String, data: Map<String, Any?>) {
        translating { firestore.document(path).set(data).await() }
    }

    override suspend fun update(path: String, data: Map<String, Any?>) {
        translating { firestore.document(path).update(data).await() }
    }

    override suspend fun delete(path: String) {
        translating { firestore.document(path).delete().await() }
    }

    override fun observeWhere(
        collection: String,
        equals: Map<String, Any>,
        among: Pair<String, List<Any>>?,
        between: Between?,
    ): Flow<Map<String, Map<String, Any?>>> = callbackFlow {
        var query: Query = firestore.collection(collection)
        equals.forEach { (field, value) -> query = query.whereEqualTo(field, value) }
        among?.let { (field, values) -> query = query.whereIn(field, values) }
        between?.let { query = query.whereGreaterThanOrEqualTo(it.field, it.from).whereLessThan(it.field, it.until) }
        val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                close(error.asFailure())
            } else if (snapshot != null && (!snapshot.isEmpty || !snapshot.metadata.isFromCache)) {
                trySend(snapshot.documents.associate { it.id to it.data.orEmpty() })
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun write(writes: List<Write>) {
        translating {
            val batch = firestore.batch()
            writes.forEach { write ->
                val document = firestore.document(write.path)
                when (write) {
                    is Write.Set -> batch.set(document, write.data)
                    is Write.Update -> batch.update(document, write.data)
                }
            }
            batch.commit().await()
        }
    }
}

private fun Exception.asFailure() = FirebaseFailure(
    when ((this as? FirebaseFirestoreException)?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> AppError.NotAllowed
        FirebaseFirestoreException.Code.UNAVAILABLE -> AppError.Network
        else -> AppError.Unexpected(message)
    },
)

private suspend fun <T> translating(block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    throw e.asFailure()
}
