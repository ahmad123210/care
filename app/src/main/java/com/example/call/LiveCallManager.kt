package com.example.call

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.webrtc.PeerConnection

/**
 * Live two-way audio between a caregiver and the target phone over WebRTC.
 *
 * The caregiver calls; the target phone rings and the person answers, unless they
 * turned on auto-answer (child mode) in this phone's settings. Either side can hang up.
 * Audio is never recorded.
 */
object LiveCallManager {

    sealed interface State {
        data object Idle : State
        data class Outgoing(val deviceId: String) : State
        data class Incoming(val deviceId: String, val callId: String, val callerName: String) : State
        data class Connecting(val deviceId: String) : State
        data class Connected(val deviceId: String, val muted: Boolean, val since: Long) : State
        data class Ended(val reason: Reason) : State
    }

    enum class Reason { HUNG_UP, NO_ANSWER, DECLINED, FAILED, NO_PERMISSION }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val signaling by lazy { CallSignaling() }
    private var peer: AudioPeer? = null
    private var callJob: Job? = null
    @Volatile private var deviceId: String? = null
    @Volatile private var callId: String? = null

    private const val MAX_CALL_MS = 30 * 60 * 1000L

    val isBusy: Boolean get() = _state.value.let { it !is State.Idle && it !is State.Ended }

    /** Caregiver: call the target phone [targetDeviceId]. */
    fun startCall(context: Context, targetDeviceId: String, myUid: String, myName: String) {
        if (isBusy || targetDeviceId.isBlank() || myUid.isBlank()) return
        val app = context.applicationContext
        deviceId = targetDeviceId
        _state.value = State.Outgoing(targetDeviceId)
        callJob = scope.launch {
            try {
                val p = newPeer(app, targetDeviceId, CallSignaling.FROM_CALLER)
                val offer = p.createOffer()
                val id = signaling.createCall(targetDeviceId, myUid, myName, offer)
                callId = id
                flushPendingCandidates()

                // Ring for a while, then give up.
                val ringTimeout = launch {
                    delay(CallSignaling.RING_TIMEOUT_MS)
                    if (_state.value is State.Outgoing) end(Reason.NO_ANSWER)
                }
                launch {
                    signaling.observeCandidates(targetDeviceId, id, CallSignaling.FROM_CALLEE).collect { peer?.addRemoteCandidate(it) }
                }
                var answered = false
                signaling.observeCall(targetDeviceId, id).collect { call ->
                    when {
                        call == null -> end(Reason.FAILED)
                        call.status == CallSignaling.STATUS_DECLINED -> end(Reason.DECLINED)
                        call.status == CallSignaling.STATUS_ENDED -> end(Reason.HUNG_UP)
                        !answered && call.answerSdp != null -> {
                            answered = true
                            ringTimeout.cancel()
                            _state.value = State.Connecting(targetDeviceId)
                            peer?.setAnswer(call.answerSdp)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Call failed: ${e.message}")
                end(Reason.FAILED)
            }
        }
    }

    /** Target phone: a call is ringing. */
    fun onIncoming(targetDeviceId: String, call: CallSignaling.CallDoc) {
        if (isBusy) return
        deviceId = targetDeviceId
        callId = call.id
        _state.value = State.Incoming(targetDeviceId, call.id, call.callerName)
        callJob?.cancel()
        callJob = scope.launch {
            // The caller gives up or hangs up before an answer.
            signaling.observeCall(targetDeviceId, call.id).collect { c ->
                if (_state.value is State.Incoming && (c == null || c.status != CallSignaling.STATUS_RINGING)) {
                    reset()
                }
            }
        }
        scope.launch {
            delay(CallSignaling.RING_TIMEOUT_MS)
            if ((_state.value as? State.Incoming)?.callId == call.id) reset()
        }
    }

    /** Target phone: answer the ringing call. */
    fun answer(context: Context) {
        val incoming = _state.value as? State.Incoming ?: return
        val app = context.applicationContext
        if (!hasMic(app)) {
            decline()
            _state.value = State.Ended(Reason.NO_PERMISSION)
            return
        }
        _state.value = State.Connecting(incoming.deviceId)
        callJob?.cancel()
        callJob = scope.launch {
            try {
                val call = signaling.observeCall(incoming.deviceId, incoming.callId).first() ?: return@launch end(Reason.FAILED)
                val offer = call.offerSdp ?: return@launch end(Reason.FAILED)
                val p = newPeer(app, incoming.deviceId, CallSignaling.FROM_CALLEE)
                val answer = p.acceptOffer(offer)
                signaling.answer(incoming.deviceId, incoming.callId, answer)
                flushPendingCandidates()
                launch {
                    signaling.observeCandidates(incoming.deviceId, incoming.callId, CallSignaling.FROM_CALLER).collect { peer?.addRemoteCandidate(it) }
                }
                signaling.observeCall(incoming.deviceId, incoming.callId).collect { c ->
                    if (c == null || c.status == CallSignaling.STATUS_ENDED) end(Reason.HUNG_UP)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Answer failed: ${e.message}")
                end(Reason.FAILED)
            }
        }
    }

    fun decline() {
        val incoming = _state.value as? State.Incoming ?: return
        scope.launch { signaling.setStatus(incoming.deviceId, incoming.callId, CallSignaling.STATUS_DECLINED) }
        reset()
    }

    fun hangUp() {
        when (_state.value) {
            is State.Idle, is State.Ended -> Unit
            is State.Incoming -> decline()
            else -> end(Reason.HUNG_UP)
        }
    }

    fun toggleMute() {
        val s = _state.value as? State.Connected ?: return
        peer?.setMuted(!s.muted)
        _state.value = s.copy(muted = !s.muted)
    }

    fun dismissEnded() {
        if (_state.value is State.Ended) _state.value = State.Idle
    }

    // ------------------------------------------------------------------ internals

    private val pendingCandidates = mutableListOf<Pair<String, CallSignaling.Candidate>>()

    private fun newPeer(context: Context, targetDeviceId: String, mySide: String): AudioPeer {
        val p = AudioPeer(
            context = context,
            iceServers = iceServers(),
            sendAudio = hasMic(context),
            iceSink = { ice ->
                val c = CallSignaling.Candidate(ice.sdpMid, ice.sdpMLineIndex, ice.sdp)
                val id = callId
                if (id == null) synchronized(pendingCandidates) { pendingCandidates += mySide to c }
                else scope.launch { runCatching { signaling.addCandidate(targetDeviceId, id, mySide, c) } }
            },
            stateSink = { st ->
                when (st) {
                    PeerConnection.PeerConnectionState.CONNECTED ->
                        _state.value = State.Connected(targetDeviceId, muted = false, since = System.currentTimeMillis())
                    PeerConnection.PeerConnectionState.FAILED -> end(Reason.FAILED)
                    else -> Unit
                }
            }
        )
        peer = p
        scope.launch {
            delay(MAX_CALL_MS)
            if (peer === p) end(Reason.HUNG_UP)
        }
        return p
    }

    private suspend fun flushPendingCandidates() {
        val id = callId ?: return
        val dev = deviceId ?: return
        val list = synchronized(pendingCandidates) { pendingCandidates.toList().also { pendingCandidates.clear() } }
        list.forEach { (side, c) -> runCatching { signaling.addCandidate(dev, id, side, c) } }
    }

    private fun end(reason: Reason) {
        val dev = deviceId
        val id = callId
        if (dev != null && id != null) {
            scope.launch { signaling.setStatus(dev, id, CallSignaling.STATUS_ENDED) }
        }
        reset()
        _state.value = State.Ended(reason)
    }

    private fun reset() {
        callJob?.cancel()
        callJob = null
        peer?.close()
        peer = null
        callId = null
        deviceId = null
        synchronized(pendingCandidates) { pendingCandidates.clear() }
        _state.value = State.Idle
    }

    private fun hasMic(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Public STUN, plus an optional TURN server from .env for phones behind strict NATs. */
    private fun iceServers(): List<PeerConnection.IceServer> = buildList {
        add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
        if (BuildConfig.WEBRTC_TURN_URL.isNotBlank()) {
            add(
                PeerConnection.IceServer.builder(BuildConfig.WEBRTC_TURN_URL)
                    .setUsername(BuildConfig.WEBRTC_TURN_USER)
                    .setPassword(BuildConfig.WEBRTC_TURN_PASSWORD)
                    .createIceServer()
            )
        }
    }

    private const val TAG = "LiveCall"
}
