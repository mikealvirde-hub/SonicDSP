package com.mikesonic.dsp

data class AcousticCurve(
    val profileTitle: String,
    val category: String,
    val bandGainsDb: FloatArray,
    val bassBoostIntensity: Float,
    val clarityPresence: Float
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as AcousticCurve
        return profileTitle == other.profileTitle &&
            category == other.category &&
            bandGainsDb.contentEquals(other.bandGainsDb) &&
            bassBoostIntensity == other.bassBoostIntensity &&
            clarityPresence == other.clarityPresence
    }

    override fun hashCode(): Int {
        var result = profileTitle.hashCode()
        result = 31 * result + category.hashCode()
        result = 31 * result + bandGainsDb.contentHashCode()
        result = 31 * result + bassBoostIntensity.hashCode()
        result = 31 * result + clarityPresence.hashCode()
        return result
    }
}

object AcousticProfileAnalyzer {
    // 10 bandas: 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz
    // Ganancias calibradas para etapa única (sin duplicar Pre+Post EQ)
    fun analyzeDevice(deviceName: String, connectionType: String): AcousticCurve {
        val name = deviceName.lowercase()

        return when {
            // Bocinas exteriores (JBL, Bose, Harman, Marshall, Boombox, Speaker)
            name.contains("jbl") || name.contains("flip") || name.contains("charge") ||
            name.contains("boom") || name.contains("bose") || name.contains("speaker") ||
            name.contains("bocina") || name.contains("marshall") -> {
                AcousticCurve(
                    profileTitle = "Outdoor Acoustic & Sub-Harmonic",
                    category = "Bocina Externa Detectada",
                    bandGainsDb = floatArrayOf(4.2f, 3.2f, 1.0f, -1.5f, 0.0f, 1.0f, 2.0f, 2.8f, 3.2f, 3.5f),
                    bassBoostIntensity = 0.85f,
                    clarityPresence = 0.75f
                )
            }
            // Audífonos Hi-Fi / Sony / Sennheiser / Over-Ear
            name.contains("sony") || name.contains("wh-") || name.contains("wf-") ||
            name.contains("sennheiser") || name.contains("beyer") || name.contains("audio-technica") -> {
                AcousticCurve(
                    profileTitle = "Hi-Res Reference & Wide Stage",
                    category = "Audífonos Audiófilos",
                    bandGainsDb = floatArrayOf(2.5f, 1.8f, 0.4f, -0.6f, 0.4f, 0.8f, 1.5f, 2.2f, 2.8f, 3.0f),
                    bassBoostIntensity = 0.55f,
                    clarityPresence = 0.90f
                )
            }
            // Audífonos In-Ear / TWS / Redmi Buds / AirPods / Galaxy Buds / KZ
            name.contains("buds") || name.contains("airpods") || name.contains("tws") ||
            name.contains("pods") || name.contains("kz") || name.contains("xiaomi") ||
            name.contains("redmi") || name.contains("huawei") -> {
                AcousticCurve(
                    profileTitle = "Clean Sub-Bass & Vocal Crystal",
                    category = "Audífonos In-Ear / TWS",
                    bandGainsDb = floatArrayOf(3.8f, 2.6f, -0.5f, -2.5f, 0.4f, 1.4f, 2.4f, 2.8f, 2.2f, 2.0f),
                    bassBoostIntensity = 0.75f,
                    clarityPresence = 0.85f
                )
            }
            // DAC USB o Cableado genérico
            connectionType == "WIRED" -> {
                AcousticCurve(
                    profileTitle = "Lossless Direct DAC Drive",
                    category = "Salida Cableada / USB-DAC",
                    bandGainsDb = floatArrayOf(2.8f, 2.0f, 0.5f, -1.0f, 0.0f, 1.0f, 1.8f, 2.4f, 2.8f, 3.0f),
                    bassBoostIntensity = 0.65f,
                    clarityPresence = 0.88f
                )
            }
            else -> {
                AcousticCurve(
                    profileTitle = "MikeSonic Signature HD",
                    category = "Dispositivo Inalámbrico",
                    bandGainsDb = floatArrayOf(3.2f, 2.2f, 0.4f, -1.4f, 0.4f, 1.2f, 2.0f, 2.6f, 2.8f, 2.5f),
                    bassBoostIntensity = 0.70f,
                    clarityPresence = 0.82f
                )
            }
        }
    }
}
