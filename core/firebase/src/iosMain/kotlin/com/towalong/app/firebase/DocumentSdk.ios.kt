@file:OptIn(ExperimentalForeignApi::class)

package com.towalong.app.firebase

import com.towalong.app.model.AppError
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.Foundation.NSError
import platform.Foundation.NSNumber
import swiftPMImport.com.towalong.core.firebase.FIRDocumentSnapshot
import swiftPMImport.com.towalong.core.firebase.FIRFirestore
import swiftPMImport.com.towalong.core.firebase.FIRQuery
import swiftPMImport.com.towalong.core.firebase.FIRQueryDocumentSnapshot

internal actual fun documentSdk(): DocumentSdk = object : DocumentSdk {
    private val firestore = FIRFirestore.firestore()

    override fun observe(path: String): Flow<Map<String, Any?>?> = callbackFlow {
        val registration = firestore.documentWithPath(path)
            .addSnapshotListenerWithIncludeMetadataChanges(true) { snapshot, error ->
                if (error != null) {
                    close(translate(error))
                } else if (snapshot != null && (snapshot.exists || !snapshot.metadata.fromCache)) {
                    // "Not in the cache" is not "does not exist": an offline start must not look like a new account.
                    trySend(snapshot.fields())
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun get(path: String): Map<String, Any?>? = awaitCompletion<FIRDocumentSnapshot>(::translate) { done ->
        firestore.documentWithPath(path).getDocumentWithCompletion { snapshot, error -> done(snapshot, error) }
    }?.fields()

    override suspend fun set(path: String, data: Map<String, Any?>) {
        awaitCompletion<Unit>(::translate) { done ->
            firestore.documentWithPath(path).setData(data.toNative()) { error -> done(Unit, error) }
        }
    }

    override suspend fun update(path: String, data: Map<String, Any?>) {
        awaitCompletion<Unit>(::translate) { done ->
            firestore.documentWithPath(path).updateData(data.toNative()) { error -> done(Unit, error) }
        }
    }

    override suspend fun delete(path: String) {
        awaitCompletion<Unit>(::translate) { done ->
            firestore.documentWithPath(path).deleteDocumentWithCompletion { error -> done(Unit, error) }
        }
    }

    override fun observeWhere(
        collection: String,
        equals: Map<String, Any>,
        among: Pair<String, List<Any>>?,
        between: Between?,
    ): Flow<Map<String, Map<String, Any?>>> = callbackFlow {
        var query: FIRQuery = firestore.collectionWithPath(collection)
        equals.forEach { (field, value) -> query = query.queryWhereField(field, isEqualTo = value) }
        among?.let { (field, values) -> query = query.queryWhereField(field, `in` = values) }
        between?.let {
            query = query.queryWhereField(it.field, isGreaterThanOrEqualTo = it.from).queryWhereField(it.field, isLessThan = it.until)
        }
        val registration = query.addSnapshotListenerWithIncludeMetadataChanges(true) { snapshot, error ->
            if (error != null) {
                close(translate(error))
            } else if (snapshot != null) {
                val documents = snapshot.documents.filterIsInstance<FIRQueryDocumentSnapshot>()
                if (documents.isNotEmpty() || !snapshot.metadata.fromCache) {
                    trySend(documents.associate { it.documentID to it.fields().orEmpty() })
                }
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun write(writes: List<Write>) {
        awaitCompletion<Unit>(::translate) { done ->
            val batch = firestore.batch()
            writes.forEach { write ->
                val document = firestore.documentWithPath(write.path)
                when (write) {
                    is Write.Set -> batch.setData(write.data.toNative(), forDocument = document)
                    is Write.Update -> batch.updateData(write.data.toNative(), forDocument = document)
                }
            }
            batch.commitWithCompletion { error -> done(Unit, error) }
        }
    }
}

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.toNative(): Map<Any?, *> = this as Map<Any?, *>

private fun FIRDocumentSnapshot.fields(): Map<String, Any?>? = data()?.entries?.associate { (key, value) -> key.toString() to plain(value) }

/** Numbers can arrive as NSNumber, which common code cannot see, including inside lists. */
private fun plain(value: Any?): Any? = when (value) {
    is NSNumber -> value.doubleValue
    is List<*> -> value.map(::plain)
    else -> value
}

/** The numbers are FIRFirestoreErrorCode values. */
private fun translate(error: NSError) = FirebaseFailure(
    when (error.code.toInt()) {
        7 -> AppError.NotAllowed
        14 -> AppError.Network
        else -> AppError.Unexpected(error.localizedDescription)
    },
)
