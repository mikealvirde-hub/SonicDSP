package com.mikesonic.dsp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        AudioDspService.refreshBluetoothCodec()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestAudioAndBtPermissions()
        checkAlreadyConnectedHardware()

        setContent {
            MikeSonicScreen(
                onRequestShizuku = {
                    if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                        Shizuku.requestPermission(101)
                    }
                }
            )
        }
    }

    private fun requestAudioAndBtPermissions() {
        val perms = mutableListOf(Manifest.permission.MODIFY_AUDIO_SETTINGS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    private fun checkAlreadyConnectedHardware() {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        val external = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (external != null) {
            val intent = Intent(this, AudioDspService::class.java).apply {
                putExtra("DEVICE_NAME", external.productName.toString())
                putExtra("DEVICE_TYPE", if (external.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) "BLUETOOTH" else "WIRED")
            }
            startForegroundService(intent)
        }
    }
}

@Composable
fun MikeSonicScreen(onRequestShizuku: () -> Unit) {
    val isRunning by AudioDspService.isRunning.collectAsState()
    val deviceName by AudioDspService.activeDeviceName.collectAsState()
    val curve by AudioDspService.activeCurve.collectAsState()
    val codecStatus by AudioDspService.codecStatus.collectAsState()
    val engineMode by AudioDspService.activeEngineMode.collectAsState()

    var bassBoost by remember { mutableFloatStateOf(AudioDspService.bassLevel) }
    var clarityBoost by remember { mutableFloatStateOf(AudioDspService.clarityLevel) }
    var spatialBoost by remember { mutableFloatStateOf(AudioDspService.spatialLevel) }
    var shizukuGranted by remember { mutableStateOf(ShizukuCodecManager.isShizukuReady()) }

    LaunchedEffect(curve) {
        curve?.let {
            bassBoost = it.defaultBassBoost
            clarityBoost = it.defaultClarity
            spatialBoost = it.defaultSpatialWidth
        }
    }

    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            shizukuGranted = granted
            if (granted) {
                AudioDspService.refreshBluetoothCodec()
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        onDispose {
            Shizuku.removeRequestPermissionResultListener(listener)
        }
    }

    val bgDark = Color(0xFF0B0E14)
    val cardDark = Color(0xFF141923)
    val accentCyan = Color(0xFF00F5D4)
    val accentPurple = Color(0xFF9B5DE5)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = bgDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "MikeSonic DSP 🐻",
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Motor Acústico Multi-Etapa Zero-Idle",
                        color = Color(0xFF8A94A6),
                        fontSize = 12.sp
                    )
                }

                AssistChip(
                    onClick = {
                        onRequestShizuku()
                        shizukuGranted = ShizukuCodecManager.isShizukuReady()
                    },
                    label = {
                        Text(
                            text = if (shizukuGranted) "Shizuku Activo" else "Activar Shizuku",
                            color = if (shizukuGranted) accentCyan else Color.White,
                            fontSize = 12.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = if (shizukuGranted) accentCyan else accentPurple,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    shape = RoundedCornerShape(50)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardDark)
            ) {
                AudioShaderCanvas(
                    isActive = isRunning,
                    bassLevel = bassBoost,
                    clarityLevel = clarityBoost
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = if (isRunning) "CONECTADO • $engineMode" else "EN REPOSO • CONECTA AUDÍFONOS O BOCINA",
                        color = if (isRunning) accentCyan else Color(0xFF8A94A6),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = deviceName,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardDark)
            ) {
                Column(
                    modifier = Modifier.padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Headphones, contentDescription = null, tint = accentPurple)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = curve?.category ?: "Esperando hardware de audio...",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Perfil Auto-Calibrado: ${curve?.profileTitle ?: "Inactivo (0% CPU)"}",
                        color = Color(0xFFB0BAC9),
                        fontSize = 13.sp
                    )
                    HorizontalDivider(color = Color(0xFF232B3A))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CodecBadge("CÓDEC", codecStatus.activeCodecName, accentCyan)
                        CodecBadge("MUESTREO", codecStatus.sampleRateHz, Color.White)
                        CodecBadge("PROFUNDIDAD", codecStatus.bitsPerSample, accentPurple)
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardDark)
            ) {
                Column(
                    modifier = Modifier.padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accentCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Motores Activos en Tiempo Real", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    Text("Sub-Bass Analógico (${(bassBoost * 100).toInt()}%)", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Slider(
                        value = bassBoost,
                        onValueChange = {
                            bassBoost = it
                            AudioDspService.updateRealtimeTuning(bassBoost, clarityBoost, spatialBoost)
                        },
                        valueRange = 0.0f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = accentCyan, activeTrackColor = accentCyan)
                    )

                    Text("Nitidez & Aire Vocal (${(clarityBoost * 100).toInt()}%)", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Slider(
                        value = clarityBoost,
                        onValueChange = {
                            clarityBoost = it
                            AudioDspService.updateRealtimeTuning(bassBoost, clarityBoost, spatialBoost)
                        },
                        valueRange = 0.0f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = accentPurple, activeTrackColor = accentPurple)
                    )

                    Text("Amplitud Estéreo 3D (${(spatialBoost * 100).toInt()}%)", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Slider(
                        value = spatialBoost,
                        onValueChange = {
                            spatialBoost = it
                            AudioDspService.updateRealtimeTuning(bassBoost, clarityBoost, spatialBoost)
                        },
                        valueRange = 0.0f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = accentCyan, activeTrackColor = accentPurple)
                    )
                }
            }
        }
    }
}

@Composable
fun CodecBadge(title: String, value: String, valueColor: Color) {
    Column {
        Text(text = title, color = Color(0xFF64748B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(text = value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
