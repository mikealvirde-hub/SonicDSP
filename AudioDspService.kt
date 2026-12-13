package com.mikesonic.dsp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Virtualizer
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

class AudioDspService : Service() {

    private class SessionPipeline(
        val sessionId: Int,
        val bassBoost: BassBoost?,
        val virtualizer: Virtualizer?,
        val dynamics: DynamicsProcessing?
    ) {
        fun release() {
            try { bassBoost?.enabled = false; bassBoost?.release() } catch (_: Exception) {}
            try { virtualizer?.enabled = false; virtualizer?.release() } catch (_: Exception) {}
            try { dynamics?.enabled = false; dynamics?.release() } catch (_: Exception) {}
        }
    }

    companion object {
        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()

        private val _activeDeviceName = MutableStateFlow("Esperando conexión...")
        val activeDeviceName = _activeDeviceName.asStateFlow()

        private val _activeCurve = MutableStateFlow<AcousticCurve?>(null)
        val activeCurve = _activeCurve.asStateFlow()

        private val _codecStatus = MutableStateFlow(
            ShizukuCodecManager.CodecStatus("Standby", "-", "-", false)
        )
        val codecStatus = _codecStatus.asStateFlow()

        private val _activeEngineMode = MutableStateFlow("En reposo")
        val activeEngineMode = _activeEngineMode.asStateFlow()

        var bassLevel = 0.50f
        var clarityLevel = 0.50f
        var spatialLevel = 0.60f

        private val activeSessions = ConcurrentHashMap<Int, String>()
        private var instance: AudioDspService? = null

        fun registerAudioSession(sessionId: Int, packageName: String) {
            if (sessionId <= 0) return
            activeSessions[sessionId] = packageName
            instance?.attachPipelineToSession(sessionId)
        }

        fun unregisterAudioSession(sessionId: Int) {
            activeSessions.remove(sessionId)
            instance?.detachPipelineFromSession(sessionId)
        }

        fun updateRealtimeTuning(bass: Float, clarity: Float, spatial: Float) {
            bassLevel = bass
            clarityLevel = clarity
            spatialLevel = spatial
            instance?.applyAllPipelines()
        }

        fun refreshBluetoothCodec() {
            val svc = instance ?: return
            ShizukuCodecManager.optimizeBluetoothCodec(svc) { status ->
                _codecStatus.value = status
            }
        }
    }

    private val pipelines = ConcurrentHashMap<Int, SessionPipeline>()
    // Frecuencias de corte superior (cutoffFrequency) correctas para DynamicsProcessing PostEQ
    private val cutoffFrequencies = floatArrayOf(
        45f, 90f, 180f, 350f, 700f, 1400f, 2800f, 5600f, 11000f, 20000f
    )

    private val dynamicSessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
            if (sessionId <= 0) return
            when (intent.action) {
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                    val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: ""
                    registerAudioSession(sessionId, pkg)
                }
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                    unregisterAudioSession(sessionId)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(dynamicSessionReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(dynamicSessionReceiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val deviceName = intent?.getStringExtra("DEVICE_NAME") ?: "Salida Externa"
        val deviceType = intent?.getStringExtra("DEVICE_TYPE") ?: "BLUETOOTH"

        _activeDeviceName.value = deviceName
        val curve = AcousticProfileAnalyzer.analyzeDevice(deviceName, deviceType)
        _activeCurve.value = curve
        bassLevel = curve.defaultBassBoost
        clarityLevel = curve.defaultClarity
        spatialLevel = curve.defaultSpatialWidth
        _isRunning.value = true

        val notification = Notification.Builder(this, "mikesonic_channel")
            .setContentTitle("MikeSonic DSP • $deviceName")
            .setContentText("Motor Híbrido: ${curve.profileTitle}")
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setOngoing(true)
            .build()

        startForeground(1001, notification)

        ShizukuCodecManager.optimizeBluetoothCodec(this) { status ->
            _codecStatus.value = status
        }

        // Enganchar a sesiones de reproductores activas (Spotify, YouTube, etc.) o al bus maestro (0) como respaldo
        if (activeSessions.isNotEmpty()) {
            activeSessions.keys.forEach { attachPipelineToSession(it) }
        } else {
            attachPipelineToSession(0)
        }

        return START_STICKY
    }

    fun attachPipelineToSession(sessionId: Int) {
        if (!_isRunning.value) return
        // Si llega una sesión dedicada (>0), liberar el respaldo global (0) para no duplicar procesamiento
        if (sessionId > 0 && pipelines.containsKey(0)) {
            detachPipelineFromSession(0)
        }
        if (pipelines.containsKey(sessionId)) {
            applyToPipeline(pipelines[sessionId]!!)
            return
        }

        try {
            // 1. Motor Hardware BassBoost (Sub-grave analógico sin saturar medios)
            val bb = try {
                BassBoost(0, sessionId).apply { enabled = true }
            } catch (_: Exception) { null }

            // 2. Motor Hardware Virtualizer (Escena estéreo abierta, elimina sonido cónico)
            val virt = try {
                Virtualizer(0, sessionId).apply { enabled = true }
            } catch (_: Exception) { null }

            // 3. Motor Paramétrico DynamicsProcessing (Post-EQ 10 bandas + Limiter suave)
            val dp = try {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    false, 0,
                    false, 0,
                    true, 10,
                    true
                ).build()
                DynamicsProcessing(0, sessionId, config).apply { enabled = true }
            } catch (_: Exception) { null }

            val pipeline = SessionPipeline(sessionId, bb, virt, dp)
            pipelines[sessionId] = pipeline
            applyToPipeline(pipeline)

            val sessionCount = pipelines.keys.count { it > 0 }
            _activeEngineMode.value = if (sessionCount > 0) {
                "Sesión Directa Hi-Fi ($sessionCount app activa)"
            } else {
                "Mix Global Adaptativo (Hardware DSP)"
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun detachPipelineFromSession(sessionId: Int) {
        pipelines.remove(sessionId)?.release()
        if (pipelines.isEmpty() && _isRunning.value) {
            attachPipelineToSession(0)
        }
    }

    fun applyAllPipelines() {
        pipelines.values.forEach { applyToPipeline(it) }
    }

    private fun applyToPipeline(pipeline: SessionPipeline) {
        val curve = _activeCurve.value ?: return

        // 1. BassBoost nativo calibrado entre 0 y 550 mB (nunca 1000 mB para evitar distorsión)
        pipeline.bassBoost?.let { bb ->
            try {
                if (bb.strengthSupported) {
                    val strength = (bassLevel * 550f).toInt().coerceIn(0, 650).toShort()
                    bb.setStrength(strength)
                }
            } catch (_: Exception) {}
        }

        // 2. Virtualizer estéreo para abrir el escenario y quitar el sonido encajonado
        pipeline.virtualizer?.let { virt ->
            try {
                if (virt.strengthSupported) {
                    val strength = (spatialLevel * 600f).toInt().coerceIn(0, 750).toShort()
                    virt.setStrength(strength)
                }
            } catch (_: Exception) {}
        }

        // 3. Ecualización de precisión suave + Headroom negativo + Limitador transparente
        pipeline.dynamics?.let { dp ->
            try {
                val bassScale = 0.6f + (bassLevel * 0.8f)       // 0.6x a 1.4x
                val clarityScale = 0.6f + (clarityLevel * 0.8f) // 0.6x a 1.4x

                val finalGains = FloatArray(cutoffFrequencies.size)
                var maxGain = 0f

                for (i in cutoffFrequencies.indices) {
                    val base = curve.bandGainsDb[i]
                    val g = when {
                        i <= 2 -> base * bassScale
                        i >= 6 -> base * clarityScale
                        else -> base
                    }.coerceIn(-3.5f, 4.0f)

                    finalGains[i] = g
                    if (g > maxGain) maxGain = g
                }

                // Compensación de ganancia de entrada (evita que el DAC Bluetooth sature)
                val headroomDb = -(maxGain + (bassLevel * 2.2f)).coerceIn(1.5f, 6.0f)

                for (ch in 0..1) {
                    val channel = dp.getChannelByChannelIndex(ch)
                    channel.inputGain = headroomDb
                    dp.setChannelTo(ch, channel)

                    for (i in cutoffFrequencies.indices) {
                        val band = DynamicsProcessing.EqBand(true, cutoffFrequencies[i], finalGains[i])
                        dp.setPostEqBandByChannelIndex(ch, i, band)
                    }

                    val limiter = DynamicsProcessing.Limiter(
                        true, true, 0, 5.0f, 100.0f, 2.5f, -0.5f, 0.0f
                    )
                    dp.setLimiterByChannelIndex(ch, limiter)
                }
            } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(dynamicSessionReceiver) } catch (_: Exception) {}
        pipelines.values.forEach { it.release() }
        pipelines.clear()
        _isRunning.value = false
        _activeEngineMode.value = "En reposo"
        _activeDeviceName.value = "Desconectado (Motor en reposo)"
        instance = null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            "mikesonic_channel",
            "Motor de Audio MikeSonic",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
