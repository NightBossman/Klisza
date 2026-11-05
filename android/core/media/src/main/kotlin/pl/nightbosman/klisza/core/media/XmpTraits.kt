package pl.nightbosman.klisza.core.media

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

internal object XmpTraits {
    fun read(xmp: String?): Pair<Boolean, Boolean> {
        if (xmp == null || xmp.length > 1_048_576) return false to false
        var motion = false
        var hdr = false
        try {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(StringReader(xmp))
            }
            fun attribute(namespace: String?, name: String?, value: String?) {
                if (namespace == "http://ns.google.com/photos/1.0/camera/" &&
                    name in listOf("MotionPhoto", "MicroVideo") && value?.trim() == "1") motion = true
                if (namespace == "http://ns.adobe.com/hdr-gain-map/1.0/" && name == "Version" &&
                    !value.isNullOrBlank()) hdr = true
            }
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                for (index in 0 until parser.attributeCount)
                    attribute(parser.getAttributeNamespace(index), parser.getAttributeName(index), parser.getAttributeValue(index))
                val namespace = parser.namespace
                val name = parser.name
                if (namespace in listOf("http://ns.google.com/photos/1.0/camera/", "http://ns.adobe.com/hdr-gain-map/1.0/"))
                    attribute(namespace, name, parser.nextText())
            }
        } catch (_: org.xmlpull.v1.XmlPullParserException) { return false to false }
        catch (_: java.io.IOException) { return false to false }
        return motion to hdr
    }
}
