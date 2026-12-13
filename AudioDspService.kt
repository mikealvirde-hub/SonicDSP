package com.mikesonic.dsp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.audiofx.DynamicsProcessing
import android.os.IBinder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

class AudioDspService : Service() {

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

        var bassMultiplier = 1.0f
        var clarityMultiplier = 1.0f
        private var instance: AudioDspService? = null

        fun updateRealtimeTuning(bass: Float, clarity: Float) {
            bassMultiplier = bass
            clarityMultiplier = clarity
            instance?.applyDspParameters()
        }

        fun refreshBluetoothCodec() {
            val svc = instance ?: return
            ShizukuCodecManager.optimizeBluetoothCodec(svc) { status ->
                _codecStatus.value = status
            }
        }
    }

    private var dynamicsProcessing: DynamicsProcessing? = null
    private val frequencies = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val deviceName = intent?.getStringExtra("DEVICE_NAME") ?: "Salida Externa"
        val deviceType = intent?.getStringExtra("DEVICE_TYPE") ?: "BLUETOOTH"

        _activeDeviceName.value = deviceName
        val curve = AcousticProfileAnalyzer.analyzeDevice(deviceName, deviceType)
        _activeCurve.value = curve
        _isRunning.value = true

        val notification = Notification.Builder(this, "mikesonic_channel")
            .setContentTitle("MikeSonic DSP • $deviceName")
            .setContentText("Perfil: ${curve.profileTitle}")
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setOngoing(true)
            .build()

        startForeground(1001, notification)

        ShizukuCodecManager.optimizeBluetoothCodec(this) { status ->
            _codecStatus.value = status
        }

        initHardwareDsp()
        applyDspParameters()

        return START_STICKY
    }

    private fun initHardwareDsp() {
        try {
            dynamicsProcessing?.release()
            // Etapa única Post-EQ de 10 bandas + Limitador limpio (sin Pre-EQ duplicado ni MBC sin calibrar)
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                false, 0,
                false, 0,
                true, 10,
                true
            ).build()

            dynamicsProcessing = DynamicsProcessing(0, 0, config).apply {
                enabled = true
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun applyDspParameters() {
        val dp = dynamicsProcessing ?: return
        val curve = _activeCurve.value ?: return

        try {
            var maxPositiveGain = 0f
            val finalGains = FloatArray(frequencies.size)

            for (i in frequencies.indices) {
                val baseGain = curve.bandGainsDb[i]
                val adjustedGain = when {
                    i <= 1 -> baseGain * bassMultiplier
                    i >= 6 -> baseGain * clarityMultiplier
                    else -> baseGain
                }.coerceIn(-8f, 8f)

                finalGains[i] = adjustedGain
                if (adjustedGain > maxPositiveGain) {
                    maxPositiveGain = adjustedGain
                }
            }

            // Headroom negativo automático para evitar saturación y bombeo en el limitador
            val preAmpCompensation = -max(0f, maxPositiveGain * 0.65f)

            for (ch in 0..1) {
                dp.setInputGainbyChannelIndex(ch, preAmpCompensation)

                for (i in frequencies.indices) {
                    val band = DynamicsProcessing.EqBand(true, frequencies[i], finalGains[i])
                    dp.setPostEqBandByChannelIndex(ch, i, band)
                }

                val limiter = DynamicsProcessing.Limiter(
                    true, true, 0, 2.0f, 80.0f, 3.0f, -0.3f, 0.0f
                )
                dp.setLimiterByChannelIndex(ch, limiter)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        _activeDeviceName.value = "Desconectado (Motor en reposo)"
        dynamicsProcessing?.enabled = false
        dynamicsProcessing?.release()
        dynamicsProcessing = null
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
