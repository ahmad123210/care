package com.example.call

import android.content.Context
import android.media.AudioManager
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

/** One audio-only WebRTC peer connection. Audio goes directly between the phones when possible. */
class AudioPeer(
    context: Context,
    iceServers: List<PeerConnection.IceServer>,
    sendAudio: Boolean,
    private val iceSink: (IceCandidate) -> Unit,
    private val stateSink: (PeerConnection.PeerConnectionState) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val pc: PeerConnection
    private var localTrack: AudioTrack? = null

    init {
        val factory = factory(appContext)
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        pc = factory.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {}
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(candidate: IceCandidate) = iceSink(candidate)
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {}
            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) = stateSink(newState)
        }) ?: error("Could not create a WebRTC connection")

        if (sendAudio) {
            val source = factory.createAudioSource(MediaConstraints())
            localTrack = factory.createAudioTrack("care-audio", source).also { pc.addTrack(it, listOf("care-stream")) }
        }
        // Speaker on, so a caregiver can hear the room without holding the phone.
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = true
    }

    private val receiveAudio = MediaConstraints().apply {
        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
    }

    suspend fun createOffer(): String {
        val sdp = suspendSdp<SessionDescription> { pc.createOffer(it, receiveAudio) }
        suspendSdp<Unit> { pc.setLocalDescription(it, sdp) }
        return sdp.description
    }

    suspend fun acceptOffer(offerSdp: String): String {
        suspendSdp<Unit> { pc.setRemoteDescription(it, SessionDescription(SessionDescription.Type.OFFER, offerSdp)) }
        val answer = suspendSdp<SessionDescription> { pc.createAnswer(it, receiveAudio) }
        suspendSdp<Unit> { pc.setLocalDescription(it, answer) }
        return answer.description
    }

    suspend fun setAnswer(answerSdp: String) {
        suspendSdp<Unit> { pc.setRemoteDescription(it, SessionDescription(SessionDescription.Type.ANSWER, answerSdp)) }
    }

    fun addRemoteCandidate(c: CallSignaling.Candidate) {
        pc.addIceCandidate(IceCandidate(c.sdpMid, c.sdpMLineIndex, c.sdp))
    }

    fun setMuted(muted: Boolean) {
        localTrack?.setEnabled(!muted)
    }

    fun close() {
        try { pc.close() } catch (_: Exception) {}
        try { pc.dispose() } catch (_: Exception) {}
        localTrack = null
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = false
        audioManager.mode = AudioManager.MODE_NORMAL
    }

    /** Bridges the callback-based SdpObserver to coroutines. */
    @Suppress("UNCHECKED_CAST")
    private suspend fun <T> suspendSdp(start: (SdpObserver) -> Unit): T = suspendCoroutine { cont ->
        start(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription) = cont.resume(sdp as T)
            override fun onSetSuccess() = cont.resume(Unit as T)
            override fun onCreateFailure(error: String?) = cont.resumeWithException(IllegalStateException(error))
            override fun onSetFailure(error: String?) = cont.resumeWithException(IllegalStateException(error))
        })
    }

    companion object {
        @Volatile private var factory: PeerConnectionFactory? = null

        private fun factory(context: Context): PeerConnectionFactory = factory ?: synchronized(this) {
            factory ?: run {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions()
                )
                val adm = JavaAudioDeviceModule.builder(context)
                    .setUseHardwareAcousticEchoCanceler(true)
                    .setUseHardwareNoiseSuppressor(true)
                    .createAudioDeviceModule()
                PeerConnectionFactory.builder().setAudioDeviceModule(adm).createPeerConnectionFactory()
                    .also { factory = it }
            }
        }
    }
}
