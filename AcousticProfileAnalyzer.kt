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
    fun analyzeDevice(deviceName: String, connectionType: String): AcousticCurve {
        val name = deviceName.lowercase()

        return when {
            // Bocinas exteriores (JBL, Bose, Harman, Marshall, Boombox, Speaker)
            name.contains("jbl") || name.contains("flip") || name.contains("charge") ||
            name.contains("boom") || name.contains("bose") || name.contains("speaker") ||
            name.contains("bocina") || name.contains("marshall") -> {
                AcousticCurve(
                    profileTitle = "Warm Sub-Bass & Open Stage",
                    category = "Bocina Externa Detectada",
                    bandGainsDb = floatArrayOf(5.0f, 4.5f, 2.5f, -0.8f, 0.5f, 0.8f, 1.4f, 2.0f, 2.6f, 3.0f),
                    bassBoostIntensity = 0.85f,
                    clarityPresence = 0.75f
                )
            }
            // Audífonos Hi-Fi / Sony / Sennheiser / Over-Ear
            name.contains("sony") || name.contains("wh-") || name.contains("wf-") ||
            name.contains("sennheiser") || name.contains("beyer") || name.contains("audio-technica") -> {
                AcousticCurve(
                    profileTitle = "Velvet Sub-Bass & Reference",
                    category = "Audífonos Audiófilos",
                    bandGainsDb = floatArrayOf(3.8f, 3.2f, 1.5f, -0.4f, 0.4f, 0.6f, 1.0f, 1.6f, 2.2f, 2.6f),
                    bassBoostIntensity = 0.65f,
                    clarityPresence = 0.88f
                )
            }
            // Audífonos In-Ear / TWS / Redmi Buds / AirPods / Galaxy Buds / KZ
            name.contains("buds") || name.contains("airpods") || name.contains("tws") ||
            name.contains("pods") || name.contains("kz") || name.contains("xiaomi") ||
            name.contains("redmi") || name.contains("huawei") -> {
                AcousticCurve(
                    profileTitle = "Velvet Sub-Bass & Warm Vocal",
                    category = "Audífonos In-Ear / TWS",
                    bandGainsDb = floatArrayOf(4.8f, 4.2f, 2.0f, -1.0f, 0.4f, 0.8f, 1.2f, 1.8f, 2.2f, 2.4f),
                    bassBoostIntensity = 0.80f,
                    clarityPresence = 0.82f
                )
            }
            // DAC USB o Cableado genérico
            connectionType == "WIRED" -> {
                AcousticCurve(
                    profileTitle = "Analog Warmth & Direct DAC",
                    category = "Salida Cableada / USB-DAC",
                    bandGainsDb = floatArrayOf(4.0f, 3.4f, 1.6f, -0.6f, 0.3f, 0.7f, 1.2f, 1.8f, 2.4f, 2.8f),
                    bassBoostIntensity = 0.70f,
                    clarityPresence = 0.85f
                )
            }
            else -> {
                AcousticCurve(
                    profileTitle = "MikeSonic Velvet HD",
                    category = "Dispositivo Inalámbrico",
                    bandGainsDb = floatArrayOf(4.4f, 3.8f, 1.8f, -0.8f, 0.4f, 0.8f, 1.2f, 1.8f, 2.2f, 2.5f),
                    bassBoostIntensity = 0.75f,
                    clarityPresence = 0.80f
                )
            }
        }
    }
}
