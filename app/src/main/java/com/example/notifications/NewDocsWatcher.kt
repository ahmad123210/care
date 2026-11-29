package com.example.notifications

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query

/**
 * Calls [onNew] for each document added to [query] after the listener has caught up with
 * the server, so old history never turns into a burst of notifications. Clock independent:
 * it relies on Firestore's change feed, not on timestamps written by another phone.
 * Reconnects by itself after an error (for example a token refresh or a network drop).
 */
class NewDocsWatcher(
    private val query: Query,
    private val onNew: (DocumentSnapshot) -> Unit
) {
    private var reg: ListenerRegistration? = null
    private var caughtUp = false
    private var stopped = false
    private val handler = Handler(Looper.getMainLooper())

    fun start(): NewDocsWatcher {
        stopped = false
        caughtUp = false
        reg = query.addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) {
                Log.w(TAG, "Listener error, retrying: ${err.message}")
                reg?.remove()
                reg = null
                if (!stopped) handler.postDelayed({ if (!stopped) start() }, RETRY_MS)
                return@addSnapshotListener
            }
            if (snap == null) return@addSnapshotListener
            if (!caughtUp) {
                if (!snap.metadata.isFromCache) caughtUp = true
                return@addSnapshotListener
            }
            snap.documentChanges
                .filter { it.type == DocumentChange.Type.ADDED && !it.document.metadata.hasPendingWrites() }
                .forEach { onNew(it.document) }
        }
        return this
    }

    fun stop() {
        stopped = true
        handler.removeCallbacksAndMessages(null)
        reg?.remove()
        reg = null
    }

    private companion object {
        const val TAG = "NewDocsWatcher"
        const val RETRY_MS = 10_000L
    }
}
