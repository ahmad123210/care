package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.BatteryManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class TelemetryData(
    val currentDb: Int = 25,
    val movementStatus: String = com.example.data.model.MovementStatus.STILL,
    val batteryPct: Int = 100,
    val isCharging: Boolean = false,
    val isFallDetected: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    /** On-device cry classifier result (child mode). */
    val isCrying: Boolean = false,
    val cryScore: Float = 0f
)

/**
 * Real Sensor Monitoring Manager for Target Phone (Baby / Elderly).
 * Measures REAL ambient acoustic sound from hardware microphone,
 * accelerometer movements, and battery level without artificial simulation.
 */
class SensorMonitorManager(private val context: Context) : SensorEventListener {

    private val _telemetry = MutableStateFlow(TelemetryData())
    val telemetry: StateFlow<TelemetryData> = _telemetry.asStateFlow()

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var audioRecord: AudioRecord? = null
    private var isRecordingAudio = false
    private var monitorJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default)

    @Volatile private var currentDbLevel = 25
    private var lastAccMagnitude = 9.8f
    private var fallDetectedCountdown = 0
    private var audioJob: Job? = null

    /** Set by the monitoring service in child mode; null disables cry detection. */
    @Volatile var cryDetector: com.example.detection.CryDetector? = null
    @Volatile private var cryScore = 0f
    @Volatile private var cryHits = 0
    private val CryDetectorThreshold = com.example.detection.CryDetector.CRY_THRESHOLD
    private val fallDetector = com.example.detection.FallDetector()

    /** Emits when a complete fall pattern (free fall, impact, stillness) is recognised. */
    private val _fallCandidates = kotlinx.coroutines.flow.MutableSharedFlow<Long>(extraBufferCapacity = 4)
    val fallCandidates: kotlinx.coroutines.flow.SharedFlow<Long> = _fallCandidates

    fun startMonitoring() {
        stopMonitoring()

        // 1. Register Accelerometer sensor
        if (accelerometer != null) {
            sensorManager?.registerListener(
                this,
                accelerometer,
                // ~50 Hz is needed to see the short free-fall phase of a fall.
                SensorManager.SENSOR_DELAY_GAME
            )
        }

        // 2. Continuous microphone reading: decibel level and on-device cry detection.
        //    Raw audio is never stored or sent.
        audioJob = scope.launch(Dispatchers.IO) {
            val audioBuffer = ShortArray(2048)
            var windowPeakDb = 20
            var windowStart = System.currentTimeMillis()
            while (isActive) {
                if (micPaused) {
                    // A live call is using the microphone.
                    releaseRecorder()
                    delay(500L)
                    continue
                }
                if (!isRecordingAudio || audioRecord == null) {
                    initAudioRecordSafely()
                    if (!isRecordingAudio) { delay(2_000L); continue }
                }
                try {
                    val readSize = audioRecord?.read(audioBuffer, 0, audioBuffer.size) ?: 0
                    if (readSize > 0) {
                        var sum = 0.0
                        for (i in 0 until readSize) {
                            val v = audioBuffer[i].toDouble()
                            sum += v * v
                        }
                        val rms = sqrt(sum / readSize)
                        // Calibrated Sound Pressure Level (SPL) formula from PCM16 RMS
                        val db = (if (rms > 1.0) (20 * log10(rms) + 12).toInt() else 20).coerceIn(20, 100)
                        windowPeakDb = maxOf(windowPeakDb, db)
                        val now = System.currentTimeMillis()
                        if (now - windowStart >= 500L) {
                            currentDbLevel = windowPeakDb
                            windowPeakDb = 20
                            windowStart = now
                        }
                        cryDetector?.feed(audioBuffer, readSize)?.let { score ->
                            cryScore = score
                            cryHits = if (score >= CryDetectorThreshold) minOf(cryHits + 1, 5) else maxOf(cryHits - 1, 0)
                        }
                    } else {
                        delay(50L)
                    }
                } catch (e: Exception) {
                    Log.w("CareMonitorSensor", "Audio sampling note: ${e.message}")
                    delay(500L)
                }
            }
        }

        // 3. Telemetry snapshot every 500 ms.
        monitorJob = scope.launch {
            while (isActive) {
                // Check battery
                val (batteryPct, isCharging) = getBatteryInfo()

                // Movement status
                val isFall = fallDetectedCountdown > 0
                if (isFall) {
                    fallDetectedCountdown--
                }
                val movementText = when {
                    isFall -> com.example.data.model.MovementStatus.SUDDEN
                    lastAccMagnitude > 14f -> com.example.data.model.MovementStatus.ACTIVE
                    lastAccMagnitude > 10.8f -> com.example.data.model.MovementStatus.LIGHT
                    else -> com.example.data.model.MovementStatus.STILL
                }

                val (lat, lng) = getLocationSafely()

                _telemetry.value = TelemetryData(
                    currentDb = currentDbLevel,
                    movementStatus = movementText,
                    batteryPct = batteryPct,
                    isCharging = isCharging,
                    isFallDetected = false,
                    latitude = lat,
                    longitude = lng,
                    // Two consecutive crying seconds avoid one-off false positives.
                    isCrying = cryHits >= 2,
                    cryScore = cryScore
                )

                delay(500L)
            }
        }
    }

    // Fused location (Google Play services): accurate fixes with balanced power use.
    private val fusedClient by lazy {
        try { com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(context) } catch (_: Exception) { null }
    }
    @Volatile private var lastLat = 0.0
    @Volatile private var lastLng = 0.0
    private var locationCallback: com.google.android.gms.location.LocationCallback? = null

    /** Set to false when the person on the target phone turns location sharing off. */
    @Volatile var shareLocation: Boolean = true

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (locationCallback != null || !hasLocationPermission()) return
        val client = fusedClient ?: return
        try {
            val request = com.google.android.gms.location.LocationRequest.Builder(
                com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY, 60_000L
            ).setMinUpdateIntervalMillis(30_000L).build()
            val cb = object : com.google.android.gms.location.LocationCallback() {
                override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                    result.lastLocation?.let {
                        lastLat = it.latitude
                        lastLng = it.longitude
                    }
                }
            }
            client.lastLocation.addOnSuccessListener { loc ->
                if (loc != null && lastLat == 0.0) {
                    lastLat = loc.latitude
                    lastLng = loc.longitude
                }
            }
            client.requestLocationUpdates(request, cb, android.os.Looper.getMainLooper())
            locationCallback = cb
        } catch (e: Exception) {
            Log.w("CareMonitorSensor", "Location updates unavailable: ${e.message}")
        }
    }

    private fun stopLocationUpdates() {
        locationCallback?.let { cb -> try { fusedClient?.removeLocationUpdates(cb) } catch (_: Exception) {} }
        locationCallback = null
    }

    private fun getLocationSafely(): Pair<Double, Double> {
        if (!shareLocation) return Pair(0.0, 0.0)
        if (locationCallback == null) startLocationUpdates()
        return Pair(lastLat, lastLng)
    }

    @SuppressLint("MissingPermission")
    private fun initAudioRecordSafely() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            isRecordingAudio = false
            return
        }

        if (isRecordingAudio && audioRecord != null) return

        try {
            val sampleRate = 44100
            val channelConfig = AudioFormat.CHANNEL_IN_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minBufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            val bufferSize = (minBufferSize * 2).coerceAtLeast(2048)

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                bufferSize
            )

            if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                recorder.startRecording()
                audioRecord = recorder
                isRecordingAudio = true
                Log.i("CareMonitorSensor", "Hardware microphone measuring REAL ambient decibels")
            } else {
                recorder.release()
                isRecordingAudio = false
            }
        } catch (e: Exception) {
            Log.e("CareMonitorSensor", "Failed to init AudioRecord", e)
            isRecordingAudio = false
        }
    }

    /** Set while a live call uses the microphone, so the level meter lets go of it. */
    @Volatile var micPaused: Boolean = false

    private fun releaseRecorder() {
        if (audioRecord == null) return
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {}
        audioRecord = null
        isRecordingAudio = false
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
        audioJob?.cancel()
        audioJob = null
        stopLocationUpdates()

        try {
            sensorManager?.unregisterListener(this)
        } catch (_: Exception) {}

        if (isRecordingAudio) {
            try {
                audioRecord?.stop()
                audioRecord?.release()
            } catch (_: Exception) {}
            audioRecord = null
            isRecordingAudio = false
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val magnitude = sqrt((x * x + y * y + z * z).toDouble()).toFloat()

            if (fallDetector.feed(magnitude, System.currentTimeMillis())) {
                // Shown as "sudden movement" while the person is asked whether they are OK;
                // the confirmed fall flag is set by FallAlertCoordinator.
                fallDetectedCountdown = 8
                _fallCandidates.tryEmit(System.currentTimeMillis())
                Log.w("CareMonitorSensor", "Fall pattern detected")
            }
            lastAccMagnitude = magnitude
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun getBatteryInfo(): Pair<Int, Boolean> {
        return try {
            val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val batteryStatus = context.registerReceiver(null, intentFilter)
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

            val pct = if (level >= 0 && scale > 0) ((level / scale.toFloat()) * 100).toInt() else 100
            Pair(pct, isCharging)
        } catch (_: Exception) {
            Pair(100, false)
        }
    }
}
