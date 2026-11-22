package pl.nightbosman.klisza.core.model

data class Watermark(
    val text: String = "",
    val sizePercent: Int = 4,
    val x: Float = .5f,
    val y: Float = .5f,
    val transparency: Int = 60,
    val color: WatermarkColor = WatermarkColor.AUTO,
    val mode: WatermarkMode = WatermarkMode.SINGLE,
) {
    init {
        require(text.length <= MAX_TEXT_LENGTH && '\n' !in text && '\r' !in text)
        require(sizePercent in SIZE_RANGE && transparency in 0..100)
        require(x in 0f..1f && y in 0f..1f)
    }

    companion object {
        const val MAX_TEXT_LENGTH = 120
        val SIZE_RANGE = 1..15
    }
}

data class WatermarkPreset(val id: String, val name: String, val watermark: Watermark) {
    companion object { const val MAX_NAME_LENGTH = 60 }
}
