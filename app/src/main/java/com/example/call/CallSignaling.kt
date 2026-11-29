package com.example.call

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * WebRTC signaling through Firestore:
 *   devices/{deviceId}/calls/{callId}                 offer, answer, status
 *   devices/{deviceId}/calls/{callId}/candidates/{id} ICE candidates from each side
 * Security rules limit this to the target phone and its active caregivers.
 */
class CallSignaling(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    data class CallDoc(
        val id: String,
        val callerUid: String,
        val callerName: String,
        val status: String,
        val offerSdp: String?,
        val answerSdp: String?,
        val createdAt: Long
    )

    data class Candidate(val sdpMid: String?, val sdpMLineIndex: Int, val sdp: String)

    private fun calls(deviceId: String) = db.collection("devices").document(deviceId).collection("calls")

    suspend fun createCall(deviceId: String, callerUid: String, callerName: String, offerSdp: String): String {
        val ref = calls(deviceId).document()
        ref.set(
            mapOf(
                "callerUid" to callerUid,
                "callerName" to callerName,
                "status" to STATUS_RINGING,
                "offer" to mapOf("type" to "offer", "sdp" to offerSdp),
                "createdAt" to System.currentTimeMillis()
            )
        ).await()
        return ref.id
    }

    suspend fun answer(deviceId: String, callId: String, answerSdp: String) {
        calls(deviceId).document(callId).update(
            mapOf("answer" to mapOf("type" to "answer", "sdp" to answerSdp), "status" to STATUS_ACTIVE, "answeredAt" to FieldValue.serverTimestamp())
        ).await()
    }

    suspend fun setStatus(deviceId: String, callId: String, status: String) {
        try {
            calls(deviceId).document(callId).update(mapOf("status" to status, "endedAt" to System.currentTimeMillis())).await()
        } catch (_: Exception) {
            // Best effort: the other side also times out.
        }
    }

    suspend fun addCandidate(deviceId: String, callId: String, from: String, c: Candidate) {
        calls(deviceId).document(callId).collection("candidates").add(
            mapOf("from" to from, "sdpMid" to c.sdpMid, "sdpMLineIndex" to c.sdpMLineIndex, "candidate" to c.sdp)
        ).await()
    }

    fun observeCall(deviceId: String, callId: String): Flow<CallDoc?> = callbackFlow {
        val reg = calls(deviceId).document(callId).addSnapshotListener { snap, _ ->
            trySend(snap?.takeIf { it.exists() }?.let { toCall(it.id, it.data.orEmpty()) })
        }
        awaitClose { reg.remove() }
    }

    /** Candidates sent by the other side ([from] is "caller" or "callee"). */
    fun observeCandidates(deviceId: String, callId: String, from: String): Flow<Candidate> = callbackFlow {
        val reg = calls(deviceId).document(callId).collection("candidates")
            .whereEqualTo("from", from)
            .addSnapshotListener { snap, _ ->
                snap?.documentChanges?.forEach { ch ->
                    val d = ch.document
                    val sdp = d.getString("candidate") ?: return@forEach
                    trySend(Candidate(d.getString("sdpMid"), (d.getLong("sdpMLineIndex") ?: 0L).toInt(), sdp))
                }
            }
        awaitClose { reg.remove() }
    }

    /** Target phone: the newest call that is still ringing. */
    fun observeRinging(deviceId: String): Flow<CallDoc?> = callbackFlow {
        val reg = calls(deviceId)
            .whereEqualTo("status", STATUS_RINGING)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(1)
            .addSnapshotListener { snap, _ ->
                val doc = snap?.documents?.firstOrNull()
                val call = doc?.let { toCall(it.id, it.data.orEmpty()) }
                // Ignore stale calls left ringing by a caregiver that went away.
                trySend(call?.takeIf { System.currentTimeMillis() - it.createdAt < RING_TIMEOUT_MS })
            }
        awaitClose { reg.remove() }
    }

    @Suppress("UNCHECKED_CAST")
    private fun toCall(id: String, m: Map<String, Any?>) = CallDoc(
        id = id,
        callerUid = m["callerUid"] as? String ?: "",
        callerName = m["callerName"] as? String ?: "",
        status = m["status"] as? String ?: "",
        offerSdp = (m["offer"] as? Map<String, Any?>)?.get("sdp") as? String,
        answerSdp = (m["answer"] as? Map<String, Any?>)?.get("sdp") as? String,
        createdAt = (m["createdAt"] as? Number)?.toLong() ?: 0L
    )

    companion object {
        const val STATUS_RINGING = "ringing"
        const val STATUS_ACTIVE = "active"
        const val STATUS_ENDED = "ended"
        const val STATUS_DECLINED = "declined"
        const val FROM_CALLER = "caller"
        const val FROM_CALLEE = "callee"
        const val RING_TIMEOUT_MS = 45_000L
    }
}
