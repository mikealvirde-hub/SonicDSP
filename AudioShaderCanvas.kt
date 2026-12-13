package com.mikesonic.dsp

import android.graphics.RuntimeShader
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.unit.dp

private const val SONIC_WAVE_SHADER = """
    uniform float2 resolution;
    uniform float time;
    uniform float bassEnergy;
    uniform float clarityEnergy;
    uniform float activeState;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / resolution;
        float2 p = uv * 2.0 - 1.0;
        p.x *= resolution.x / resolution.y;

        float speed = mix(0.4, 2.4, activeState);
        float amp = mix(0.04, 0.16 + (0.24 * bassEnergy), activeState);

        float wave1 = sin(p.x * 3.5 + time * speed) * amp * cos(p.x * 1.5 - time * 0.8);
        float d1 = abs(p.y - wave1);
        float glow1 = (0.014 + 0.012 * clarityEnergy) / (d1 + 0.015);

        float wave2 = cos(p.x * 6.0 - time * (speed * 1.4)) * (amp * 0.7);
        float d2 = abs(p.y - wave2);
        float glow2 = 0.014 / (d2 + 0.018);

        float3 bg = float3(0.043, 0.055, 0.078);
        float3 cyan = float3(0.0, 0.96, 0.83);
        float3 purple = float3(0.61, 0.36, 0.90);

        float3 color = bg + (cyan * glow1) + (purple * glow2);
        return half4(color, 1.0);
    }
"""

@Composable
fun AudioShaderCanvas(
    isActive: Boolean,
    bassLevel: Float,
    clarityLevel: Float
) {
    val shader = remember { RuntimeShader(SONIC_WAVE_SHADER) }
    val infiniteTransition = rememberInfiniteTransition(label = "shader_time")
    val time by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 62.83f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "time"
    )

    val activeSmooth by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(600),
        label = "activeState"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(165.dp)
    ) {
        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("time", time)
        shader.setFloatUniform("bassEnergy", bassLevel)
        shader.setFloatUniform("clarityEnergy", clarityLevel)
        shader.setFloatUniform("activeState", activeSmooth)

        drawRect(brush = ShaderBrush(shader))
    }
}
