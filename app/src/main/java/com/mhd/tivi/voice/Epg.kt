package com.mhd.tivi.voice

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

class Show(val start: Long, val stop: Long, val title: String)

object Epg {
    @Volatile private var data: Map<String, List<Show>> = emptyMap()

    /** Blocking: call off the main thread. */
    fun load(url: String) {
        if (data.isNotEmpty()) return
        val format = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
        val result = HashMap<String, MutableList<Show>>()
        val now = System.currentTimeMillis()
        URL(url).openStream().use { input ->
            val x = Xml.newPullParser().apply { setInput(input, null) }
            while (x.next() != XmlPullParser.END_DOCUMENT) {
                if (x.eventType != XmlPullParser.START_TAG || x.name != "programme") continue
                val id = x.getAttributeValue(null, "channel") ?: continue
                val start = format.parse(x.getAttributeValue(null, "start") ?: continue)?.time ?: continue
                val stop = format.parse(x.getAttributeValue(null, "stop") ?: continue)?.time ?: continue
                if (stop < now) continue
                while (x.next() != XmlPullParser.END_DOCUMENT) {
                    if (x.eventType == XmlPullParser.START_TAG && x.name == "title") {
                        result.getOrPut(id) { mutableListOf() }.add(Show(start, stop, x.nextText()))
                        break
                    }
                    if (x.eventType == XmlPullParser.END_TAG && x.name == "programme") break
                }
            }
        }
        data = result
    }

    fun nowAndNext(id: String): List<Show> {
        val now = System.currentTimeMillis()
        return data[id].orEmpty().filter { it.stop > now }.sortedBy { it.start }.take(2)
    }
}
