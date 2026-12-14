package com.mikesonic.dsp

data class AcousticCurve(
    val profileTitle: String,
    val category: String,
    val bandGainsDb: FloatArray,
    val preampGainDb: Float,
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
            preampGainDb == other.preampGainDb &&
            defaultBassBoost == other.defaultBassBoost &&
            defaultClarity == other.defaultClarity &&
            defaultSpatialWidth == other.defaultSpatialWidth
    }

    override fun hashCode(): Int {
        var result = profileTitle.hashCode()
        result = 31 * result + category.hashCode()
        result = 31 * result + bandGainsDb.contentHashCode()
        result = 31 * result + preampGainDb.hashCode()
        result = 31 * result + defaultBassBoost.hashCode()
        result = 31 * result + defaultClarity.hashCode()
        result = 31 * result + defaultSpatialWidth.hashCode()
        return result
    }
}

object AcousticProfileAnalyzer {
    // 10 bandas: 45Hz, 90Hz, 180Hz, 350Hz, 700Hz, 1.4kHz, 2.8kHz, 5.6kHz, 11kHz, 20kHz
    fun analyzeDevice(deviceName: String, connectionType: String): AcousticCurve {
        val name = deviceName.lowercase()

        return when {
            // Popcorn BM1 (Códec AAC: buen grave nativo, solo requiere suavizar pico vocal en 2.8-5.6kHz y dar volumen limpio)
            name.contains("popcorn") || name.contains("bm1") -> {
                AcousticCurve(
                    profileTitle = "AAC Studio Silk & Punch",
                    category = "Popcorn BM1 (AAC HD)",
                    bandGainsDb = floatArrayOf(1.6f, 1.2f, 0.3f, -0.4f, 0.4f, 0.6f, -0.6f, 0.8f, 1.6f, 2.0f),
                    preampGainDb = 2.8f,
                    defaultBassBoost = 0.38f,
                    defaultClarity = 0.45f,
                    defaultSpatialWidth = 0.40f
                )
            }
            // Redmi Buds / Xiaomi / TWS SBC (Necesita compensar el recorte cónico de 250-700Hz y levantar sub-grave + brillo)
            name.contains("redmi") || name.contains("buds") || name.contains("xiaomi") ||
            name.contains("airpods") || name.contains("tws") || name.contains("kz") -> {
                AcousticCurve(
                    profileTitle = "SBC Anti-Cone & Deep Sub-Bass",
                    category = "In-Ear TWS (Compensación SBC)",
                    bandGainsDb = floatArrayOf(2.8f, 2.2f, 0.5f, -1.6f, -0.8f, 0.8f, 1.4f, 1.8f, 2.2f, 2.4f),
                    preampGainDb = 3.5f,
                    defaultBassBoost = 0.55f,
                    defaultClarity = 0.58f,
                    defaultSpatialWidth = 0.48f
                )
            }
            // Bocinas exteriores (JBL, Bose, Harman, Marshall)
            name.contains("jbl") || name.contains("flip") || name.contains("charge") ||
            name.contains("boom") || name.contains("bose") || name.contains("speaker") ||
            name.contains("bocina") || name.contains("marshall") -> {
                AcousticCurve(
                    profileTitle = "Outdoor Sub-Harmonic Boost",
                    category = "Bocina Externa",
                    bandGainsDb = floatArrayOf(3.0f, 2.4f, 1.0f, -0.6f, 0.3f, 0.6f, 1.2f, 1.6f, 2.0f, 2.2f),
                    preampGainDb = 3.2f,
                    defaultBassBoost = 0.60f,
                    defaultClarity = 0.55f,
                    defaultSpatialWidth = 0.45f
                )
            }
            // Cableado / USB-DAC
            connectionType == "WIRED" -> {
                AcousticCurve(
                    profileTitle = "Direct DAC Hi-Fi Drive",
                    category = "Salida Cableada / USB-DAC",
                    bandGainsDb = floatArrayOf(2.0f, 1.5f, 0.5f, -0.4f, 0.2f, 0.5f, 0.9f, 1.4f, 1.8f, 2.0f),
                    preampGainDb = 2.5f,
                    defaultBassBoost = 0.45f,
                    defaultClarity = 0.50f,
                    defaultSpatialWidth = 0.45f
                )
            }
            else -> {
                AcousticCurve(
                    profileTitle = "MikeSonic Velvet HD",
                    category = "Dispositivo Bluetooth",
                    bandGainsDb = floatArrayOf(2.2f, 1.6f, 0.5f, -0.8f, 0.2f, 0.6f, 1.0f, 1.5f, 1.8f, 2.0f),
                    preampGainDb = 3.0f,
                    defaultBassBoost = 0.48f,
                    defaultClarity = 0.52f,
                    defaultSpatialWidth = 0.45f
                )
            }
        }
    }
}
