package pl.nightbosman.klisza.core.data

import java.util.UUID
import kotlin.math.roundToInt
import pl.nightbosman.klisza.core.model.Watermark
import pl.nightbosman.klisza.core.model.WatermarkPreset

class WatermarkPresets(private val metadata: MetadataDao) {
    suspend fun load(): List<WatermarkPreset> = metadata.presetsByUse().map { entry ->
        WatermarkPreset(entry.presetId, entry.name, Watermark(
            text = entry.text.replace('\n', ' ').replace('\r', ' ').take(Watermark.MAX_TEXT_LENGTH),
            sizePercent = entry.sizePercent.roundToInt().coerceIn(Watermark.SIZE_RANGE),
            x = entry.positionX.coerceIn(0f, 1f), y = entry.positionY.coerceIn(0f, 1f),
            transparency = 100 - (entry.opacity * 100).roundToInt().coerceIn(0, 100),
            color = entry.color, mode = entry.mode,
        ))
    }

    suspend fun save(name: String, watermark: Watermark) {
        require(name.isNotBlank() && name.length <= WatermarkPreset.MAX_NAME_LENGTH)
        metadata.saveNamedPreset(WatermarkPresetEntity(UUID.randomUUID().toString(), name, watermark.text,
            watermark.sizePercent.toFloat(), watermark.x, watermark.y, (100 - watermark.transparency) / 100f,
            watermark.color, watermark.mode, System.currentTimeMillis()))
    }

    suspend fun use(preset: WatermarkPreset) {
        metadata.markPresetUsed(preset.id, System.currentTimeMillis())
    }
}
