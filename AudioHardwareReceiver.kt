package com.mikesonic.dsp

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Build

class AudioHardwareReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return

        when (action) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
                val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: ""
                if (sessionId > 0) {
                    AudioDspService.registerAudioSession(sessionId, pkg)
                }
            }
            AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
                if (sessionId > 0) {
                    AudioDspService.unregisterAudioSession(sessionId)
                }
            }
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }
                if (state == BluetoothProfile.STATE_CONNECTED) {
                    val name = try {
                        device?.name ?: "Audífonos Bluetooth"
                    } catch (e: SecurityException) {
                        "Bluetooth Hi-Fi"
                    }
                    startDsp(context, name, "BLUETOOTH")
                } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                    checkAndStopIfNoExternalAudio(context)
                }
            }
            Intent.ACTION_HEADSET_PLUG -> {
                val state = intent.getIntExtra("state", -1)
                val name = intent.getStringExtra("name")?.takeIf { it.isNotBlank() } ?: "Audífonos Cableados / DAC"
                if (state == 1) {
                    startDsp(context, name, "WIRED")
                } else if (state == 0) {
                    checkAndStopIfNoExternalAudio(context)
                }
            }
        }
    }

    private fun startDsp(context: Context, deviceName: String, type: String) {
        val serviceIntent = Intent(context, AudioDspService::class.java).apply {
            putExtra("DEVICE_NAME", deviceName)
            putExtra("DEVICE_TYPE", type)
        }
        context.startForegroundService(serviceIntent)
    }

    private fun checkAndStopIfNoExternalAudio(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val hasExternal = devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (!hasExternal) {
            context.stopService(Intent(context, AudioDspService::class.java))
        }
    }
}
