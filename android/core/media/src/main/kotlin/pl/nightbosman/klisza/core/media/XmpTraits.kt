package pl.nightbosman.klisza.core.media

import android.util.Xml
import java.io.StringReader
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

internal data class XmpTraits(
    val motion: Boolean = false,
    val hdr: Boolean = false,
    val videoLength: Long? = null,
    val videoOffsetFromEnd: Long? = videoLength,
) {
    private data class ContainerItem(val semantic: String?, val mime: String?, val length: Long, val padding: Long)

    companion object {
        private const val CAMERA = "http://ns.google.com/photos/1.0/camera/"
        private const val CONTAINER = "http://ns.google.com/photos/1.0/container/"
        private const val ITEM = "http://ns.google.com/photos/1.0/container/item/"
        private const val HDR = "http://ns.adobe.com/hdr-gain-map/1.0/"
        private val cameraProperties = setOf("MotionPhoto", "MicroVideo", "MicroVideoOffset")

        fun read(xmp: String?): XmpTraits {
            if (xmp == null || xmp.length > 1_048_576) return XmpTraits()
            if (!xmp.contains("ns.google.com/photos/1.0/") && !xmp.contains("hdr-gain-map")) return XmpTraits()
            return try {
                parse(Xml.newPullParser().apply {
                    setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                    setInput(StringReader(xmp))
                })
            } catch (_: XmlPullParserException) {
                XmpTraits()
            } catch (_: java.io.IOException) {
                XmpTraits()
            }
        }

        private fun parse(parser: XmlPullParser): XmpTraits {
            var motion: Boolean? = null
            var microVideo = false
            var microVideoOffset: Long? = null
            var hdr = false
            var directoryDepth = 0
            val directoryItems = ArrayList<ContainerItem>(4)
            fun property(namespace: String?, name: String, value: String) {
                if (namespace == CAMERA) when (name) {
                    "MotionPhoto" -> motion = value.trim().toIntOrNull() == 1
                    "MicroVideo" -> microVideo = value.trim().toIntOrNull() == 1
                    "MicroVideoOffset" -> microVideoOffset = value.trim().toLongOrNull()
                }
                if (namespace == HDR && name == "Version" && value.isNotBlank()) hdr = true
            }
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.END_TAG && parser.depth == directoryDepth) directoryDepth = 0
                if (parser.eventType != XmlPullParser.START_TAG) continue
                for (index in 0 until parser.attributeCount) property(
                    parser.getAttributeNamespace(index), parser.getAttributeName(index), parser.getAttributeValue(index))
                val namespace = parser.namespace
                val name = parser.name
                when {
                    namespace == CONTAINER && name == "Directory" -> {
                        directoryDepth = parser.depth
                        directoryItems.clear()
                    }
                    namespace == CONTAINER && name == "Item" && directoryDepth > 0 -> {
                        directoryItems.add(ContainerItem(
                            semantic = parser.getAttributeValue(ITEM, "Semantic"),
                            mime = parser.getAttributeValue(ITEM, "Mime"),
                            length = parser.getAttributeValue(ITEM, "Length")?.trim()?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                            padding = parser.getAttributeValue(ITEM, "Padding")?.trim()?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                        ))
                    }
                    namespace == CAMERA && name in cameraProperties || namespace == HDR && name == "Version" ->
                        property(namespace, name, parser.nextText())
                }
            }
            val (length, offsetFromEnd) = when (motion) {
                true -> resolveContainerVideo(directoryItems)
                false -> null to null
                null -> microVideoOffset.takeIf { microVideo }.let { it to it }
            }
            return XmpTraits(motion ?: microVideo, hdr, length, offsetFromEnd)
        }

        // Preserve MotionPhoto items followed by a trailing GainMap by summing subsequent lengths and padding.
        private fun resolveContainerVideo(items: List<ContainerItem>): Pair<Long?, Long?> {
            val first = items.firstOrNull() ?: return null to null
            if (first.semantic != "Primary" || first.mime?.startsWith("image/") != true) return null to null
            val index = items.indexOfLast {
                it.semantic == "MotionPhoto" && (it.mime == "video/mp4" || it.mime == "video/quicktime") && it.length > 0L
            }
            if (index <= 0) return null to null
            val video = items[index]
            var fromEnd = video.length
            fun addSafe(delta: Long): Boolean {
                if (delta < 0L || delta > Long.MAX_VALUE - fromEnd) return false
                fromEnd += delta
                return true
            }
            if (!addSafe(video.padding)) return null to null
            for (next in index + 1 until items.size) {
                if (!addSafe(items[next].length) || !addSafe(items[next].padding)) return null to null
            }
            return video.length to fromEnd
        }
    }
}
