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
    fun analyzeDevice(deviceName: String, connectionType: String): AcousticCurve {
        val name = deviceName.lowercase()

        return when {
            name.contains("jbl") || name.contains("flip") || name.contains("charge") ||
            name.contains("boom") || name.contains("bose") || name.contains("speaker") ||
            name.contains("bocina") || name.contains("marshall") -> {
                AcousticCurve(
                    profileTitle = "Outdoor Acoustic & Sub-Harmonic",
                    category = "Bocina Externa Detectada",
                    bandGainsDb = floatArrayOf(6.5f, 5.0f, 2.0f, -1.5f, 0.0f, 1.5f, 3.0f, 4.5f, 5.5f, 6.0f),
                    bassBoostIntensity = 0.85f,
                    clarityPresence = 0.75f
                )
            }
            name.contains("sony") || name.contains("wh-") || name.contains("wf-") ||
            name.contains("sennheiser") || name.contains("beyer") || name.contains("audio-technica") -> {
                AcousticCurve(
                    profileTitle = "Hi-Res Reference & Wide Stage",
                    category = "Audífonos Audiófilos",
                    bandGainsDb = floatArrayOf(3.5f, 2.5f, 0.5f, -0.5f, 0.5f, 1.0f, 2.0f, 3.5f, 4.5f, 5.0f),
                    bassBoostIntensity = 0.55f,
                    clarityPresence = 0.90f
                )
            }
            name.contains("buds") || name.contains("airpods") || name.contains("tws") ||
            name.contains("pods") || name.contains("kz") || name.contains("xiaomi") ||
            name.contains("redmi") || name.contains("huawei") -> {
                AcousticCurve(
                    profileTitle = "Deep Sub-Bass & Vocal Crystal",
                    category = "Audífonos In-Ear / TWS",
                    bandGainsDb = floatArrayOf(5.5f, 4.2f, 1.0f, -2.0f, 0.5f, 2.0f, 3.5f, 4.0f, 4.5f, 4.0f),
                    bassBoostIntensity = 0.75f,
                    clarityPresence = 0.85f
                )
            }
            connectionType == "WIRED" -> {
                AcousticCurve(
                    profileTitle = "Lossless Direct DAC Drive",
                    category = "Salida Cableada / USB-DAC",
                    bandGainsDb = floatArrayOf(4.0f, 3.0f, 1.0f, -1.0f, 0.0f, 1.5f, 2.5f, 3.5f, 4.5f, 5.0f),
                    bassBoostIntensity = 0.65f,
                    clarityPresence = 0.88f
                )
            }
            else -> {
                AcousticCurve(
                    profileTitle = "MikeSonic Signature HD",
                    category = "Dispositivo Inalámbrico",
                    bandGainsDb = floatArrayOf(4.8f, 3.5f, 1.2f, -1.2f, 0.5f, 1.8f, 3.0f, 4.0f, 4.8f, 4.5f),
                    bassBoostIntensity = 0.70f,
                    clarityPresence = 0.82f
                )
            }
        }
    }
}
