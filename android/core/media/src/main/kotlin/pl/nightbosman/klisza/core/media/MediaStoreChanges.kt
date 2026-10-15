package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

fun mediaStoreChanges(resolver: ContentResolver): Flow<Unit> = callbackFlow {
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { trySend(Unit) }
    }
    resolver.registerContentObserver(Uri.parse("content://media"), true, observer)
    trySend(Unit)
    awaitClose { resolver.unregisterContentObserver(observer) }
}
