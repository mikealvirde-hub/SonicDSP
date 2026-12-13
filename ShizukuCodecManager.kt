package com.mikesonic.dsp

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothCodecConfig
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

object ShizukuCodecManager {

    data class CodecStatus(
        val activeCodecName: String,
        val sampleRateHz: String,
        val bitsPerSample: String,
        val shizukuElevated: Boolean
    )

    fun isShizukuReady(): Boolean {
        return try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    fun optimizeBluetoothCodec(context: Context, onResult: (CodecStatus) -> Unit) {
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = btManager?.adapter

        if (adapter == null || !adapter.isEnabled) {
            onResult(CodecStatus("PCM Direct (Cable/DAC)", "48.0 kHz", "24-bit", isShizukuReady()))
            return
        }

        adapter.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                val a2dp = proxy as BluetoothA2dp
                try {
                    val connectedDevices = try {
                        a2dp.connectedDevices
                    } catch (se: SecurityException) {
                        emptyList()
                    }
                    val targetDevice: BluetoothDevice? = connectedDevices.firstOrNull()

                    if (targetDevice != null) {
                        val getCodecStatusMethod = BluetoothA2dp::class.java.getMethod(
                            "getCodecStatus", BluetoothDevice::class.java
                        )
                        val codecStatusObj = getCodecStatusMethod.invoke(a2dp, targetDevice)

                        if (codecStatusObj != null) {
                            val getSelectableMethod = codecStatusObj.javaClass.getMethod("getCodecsSelectableCapabilities")
                            @Suppress("UNCHECKED_CAST")
                            val selectableList = getSelectableMethod.invoke(codecStatusObj) as? List<BluetoothCodecConfig>

                            val bestConfig = selectableList?.maxByOrNull { config ->
                                when (config.codecType) {
                                    4 -> 100
                                    3 -> 80
                                    2 -> 60
                                    1 -> 40
                                    else -> 20
                                }
                            }

                            if (bestConfig != null && isShizukuReady()) {
                                try {
                                    val newConfig = BluetoothCodecConfig.Builder()
                                        .setCodecType(bestConfig.codecType)
                                        .setCodecPriority(BluetoothCodecConfig.CODEC_PRIORITY_HIGHEST)
                                        .setSampleRate(bestConfig.sampleRate)
                                        .setBitsPerSample(bestConfig.bitsPerSample)
                                        .setChannelMode(BluetoothCodecConfig.CHANNEL_MODE_STEREO)
                                        .setCodecSpecific1(if (bestConfig.codecType == 4) 1000L else 0L)
                                        .build()

                                    val setPrefMethod = BluetoothA2dp::class.java.getMethod(
                                        "setCodecConfigPreference",
                                        BluetoothDevice::class.java,
                                        BluetoothCodecConfig::class.java
                                    )
                                    setPrefMethod.invoke(a2dp, targetDevice, newConfig)
                                } catch (_: Exception) {
                                }
                            }

                            val updatedStatusObj = getCodecStatusMethod.invoke(a2dp, targetDevice) ?: codecStatusObj
                            val getCodecConfigMethod = updatedStatusObj.javaClass.getMethod("getCodecConfig")
                            val currentConfig = getCodecConfigMethod.invoke(updatedStatusObj) as? BluetoothCodecConfig

                            val codecLabel = when (currentConfig?.codecType) {
                                4 -> "LDAC Hi-Res (990kbps)"
                                3 -> "Qualcomm aptX HD"
                                2 -> "Qualcomm aptX"
                                1 -> "AAC HD"
                                0 -> "SBC Bitpool Max"
                                else -> "Bluetooth A2DP HD"
                            }

                            val srLabel = when (currentConfig?.sampleRate) {
                                BluetoothCodecConfig.SAMPLE_RATE_96000 -> "96.0 kHz"
                                BluetoothCodecConfig.SAMPLE_RATE_88200 -> "88.2 kHz"
                                BluetoothCodecConfig.SAMPLE_RATE_48000 -> "48.0 kHz"
                                BluetoothCodecConfig.SAMPLE_RATE_44100 -> "44.1 kHz"
                                else -> "48.0 kHz"
                            }

                            val bitsLabel = when (currentConfig?.bitsPerSample) {
                                BluetoothCodecConfig.BITS_PER_SAMPLE_32 -> "32-bit"
                                BluetoothCodecConfig.BITS_PER_SAMPLE_24 -> "24-bit"
                                BluetoothCodecConfig.BITS_PER_SAMPLE_16 -> "16-bit"
                                else -> "16-bit"
                            }

                            onResult(CodecStatus(codecLabel, srLabel, bitsLabel, isShizukuReady()))
                        } else {
                            onResult(CodecStatus("Bluetooth A2DP", "44.1 / 48 kHz", "16-bit", isShizukuReady()))
                        }
                    } else {
                        onResult(CodecStatus("PCM Direct (Cable/DAC)", "48.0 kHz", "24-bit", isShizukuReady()))
                    }
                } catch (e: Exception) {
                    onResult(CodecStatus("Bluetooth A2DP", "48.0 kHz", "16-bit", isShizukuReady()))
                } finally {
                    adapter.closeProfileProxy(BluetoothProfile.A2DP, a2dp)
                }
            }

            override fun onServiceDisconnected(profile: Int) {}
        }, BluetoothProfile.A2DP)
    }
}
