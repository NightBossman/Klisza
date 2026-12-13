package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.database.ContentObserver
import android.net.Uri
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

fun mediaStoreChanges(resolver: ContentResolver): Flow<Unit> = callbackFlow {
    // A null handler dispatches directly on Binder threads instead of waking the main looper.
    val observer = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) { trySend(Unit) }
    }
    resolver.registerContentObserver(Uri.parse("content://media"), true, observer)
    trySend(Unit)
    awaitClose { resolver.unregisterContentObserver(observer) }
}
