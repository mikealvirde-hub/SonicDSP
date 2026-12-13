package com.mikesonic.dsp

data class AcousticCurve(
    val profileTitle: String,
    val category: String,
    val bandGainsDb: FloatArray,
    val defaultBassBoost: Float,
    val defaultClarity: Float,
    val defaultSpatialWidth: Float
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as AcousticCurve
        return profileTitle == other.profileTitle &&
            category == other.category &&
            bandGainsDb.contentEquals(other.bandGainsDb) &&
            defaultBassBoost == other.defaultBassBoost &&
            defaultClarity == other.defaultClarity &&
            defaultSpatialWidth == other.defaultSpatialWidth
    }

    override fun hashCode(): Int {
        var result = profileTitle.hashCode()
        result = 31 * result + category.hashCode()
        result = 31 * result + bandGainsDb.contentHashCode()
        result = 31 * result + defaultBassBoost.hashCode()
        result = 31 * result + defaultClarity.hashCode()
        result = 31 * result + defaultSpatialWidth.hashCode()
        return result
    }
}

object AcousticProfileAnalyzer {
    // Bandas de corte superior: 45Hz, 90Hz, 180Hz, 350Hz, 700Hz, 1.4kHz, 2.8kHz, 5.6kHz, 11kHz, 20kHz
    // Ganancias suaves y musicales (máximo +/- 3.5 dB) para evitar clipping en el DAC del teléfono/tablet.
    fun analyzeDevice(deviceName: String, connectionType: String): AcousticCurve {
        val name = deviceName.lowercase()

        return when {
            name.contains("jbl") || name.contains("flip") || name.contains("charge") ||
            name.contains("boom") || name.contains("bose") || name.contains("speaker") ||
            name.contains("bocina") || name.contains("marshall") -> {
                AcousticCurve(
                    profileTitle = "Analog Sub-Harmonic & Open Field",
                    category = "Bocina Externa Detectada",
                    bandGainsDb = floatArrayOf(2.8f, 2.2f, 1.0f, -0.5f, 0.2f, 0.5f, 1.0f, 1.5f, 2.0f, 2.2f),
                    defaultBassBoost = 0.55f,
                    defaultClarity = 0.50f,
                    defaultSpatialWidth = 0.45f
                )
            }
            name.contains("sony") || name.contains("wh-") || name.contains("wf-") ||
            name.contains("sennheiser") || name.contains("beyer") || name.contains("audio-technica") -> {
                AcousticCurve(
                    profileTitle = "Hi-Res Velvet & Wide Soundstage",
                    category = "Audífonos Audiófilos",
                    bandGainsDb = floatArrayOf(2.0f, 1.5f, 0.5f, -0.3f, 0.2f, 0.4f, 0.8f, 1.2f, 1.8f, 2.0f),
                    defaultBassBoost = 0.40f,
                    defaultClarity = 0.55f,
                    defaultSpatialWidth = 0.60f
                )
            }
            name.contains("buds") || name.contains("airpods") || name.contains("tws") ||
            name.contains("pods") || name.contains("kz") || name.contains("xiaomi") ||
            name.contains("redmi") || name.contains("huawei") -> {
                AcousticCurve(
                    profileTitle = "Velvet Sub-Bass & Wide Stage",
                    category = "Audífonos In-Ear / TWS",
                    bandGainsDb = floatArrayOf(2.4f, 1.8f, 0.6f, -1.2f, 0.3f, 0.6f, 0.8f, 1.4f, 1.8f, 2.0f),
                    defaultBassBoost = 0.50f,
                    defaultClarity = 0.50f,
                    defaultSpatialWidth = 0.65f
                )
            }
            connectionType == "WIRED" -> {
                AcousticCurve(
                    profileTitle = "Lossless Analog Warmth",
                    category = "Salida Cableada / USB-DAC",
                    bandGainsDb = floatArrayOf(2.2f, 1.6f, 0.6f, -0.4f, 0.2f, 0.4f, 0.8f, 1.4f, 1.8f, 2.2f),
                    defaultBassBoost = 0.45f,
                    defaultClarity = 0.50f,
                    defaultSpatialWidth = 0.55f
                )
            }
            else -> {
                AcousticCurve(
                    profileTitle = "MikeSonic Velvet Acoustic",
                    category = "Dispositivo Inalámbrico",
                    bandGainsDb = floatArrayOf(2.4f, 1.8f, 0.6f, -0.8f, 0.2f, 0.5f, 0.8f, 1.4f, 1.8f, 2.0f),
                    defaultBassBoost = 0.48f,
                    defaultClarity = 0.50f,
                    defaultSpatialWidth = 0.60f
                )
            }
        }
    }
}
