package pl.nightbosman.klisza.core.media

import android.util.Xml
import java.io.StringReader
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

internal data class XmpTraits(val motion: Boolean = false, val hdr: Boolean = false, val videoLength: Long? = null) {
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
            var itemCount = 0
            var primary = false
            var lastVideoLength: Long? = null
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
                        itemCount = 0
                        primary = false
                        lastVideoLength = null
                    }
                    namespace == CONTAINER && name == "Item" && directoryDepth > 0 -> {
                        val semantic = parser.getAttributeValue(ITEM, "Semantic")
                        val mime = parser.getAttributeValue(ITEM, "Mime")
                        if (itemCount++ == 0) primary = semantic == "Primary" && mime?.startsWith("image/") == true
                        lastVideoLength = if (primary && semantic == "MotionPhoto" &&
                            (mime == "video/mp4" || mime == "video/quicktime")) {
                            parser.getAttributeValue(ITEM, "Length")?.trim()?.toLongOrNull()
                        } else null
                    }
                    namespace == CAMERA && name in cameraProperties || namespace == HDR && name == "Version" ->
                        property(namespace, name, parser.nextText())
                }
            }
            val length = when (motion) {
                true -> lastVideoLength
                false -> null
                null -> microVideoOffset.takeIf { microVideo }
            }
            return XmpTraits(motion ?: microVideo, hdr, length)
        }
    }
}
