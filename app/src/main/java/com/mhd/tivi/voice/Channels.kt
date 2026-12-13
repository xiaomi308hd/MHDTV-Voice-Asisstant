package com.mhd.tivi.voice

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

data class Channel(
    val name: String, val url: String,
    val options: Map<String, String> // http-user-agent, http-referrer, license_key, manifest_type
)

fun normalize(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "").replace('đ', 'd')
    .replace(Regex("\\b(cong|plus)\\b"), "+").replace(Regex("[^a-z0-9+]"), "")

/** The user's own M3U playlist, cached so voice commands work right after boot. */
object Channels {
    private fun prefs(c: Context) = c.getSharedPreferences("tv", Context.MODE_PRIVATE)
    fun url(c: Context) = "https://raw.githubusercontent.com/guiterhd-bit/direct-link/refs/heads/main/playlist.M3U"

    fun list(c: Context): List<Channel> {
        val saved = prefs(c).getString("m3u", null)
        return parse(saved ?: c.assets.open("iptvjk.m3u").bufferedReader().use { it.readText() })
    }

    private fun parse(text: String): List<Channel> {
        var name: String? = null
        val options = mutableMapOf<String, String>()
        val result = mutableListOf<Channel>()
        for (line in text.lineSequence().map { it.trim() }) {
            if (line.startsWith("#EXTINF")) {
                name = line.substringAfterLast(',').trim()
                options.clear()
                for (attr in listOf("group-title", "tvg-logo", "tvg-id"))
                    options[attr] = line.substringAfter("$attr=\"", "").substringBefore('"')
            } else if (line.startsWith("#EXTVLCOPT:") || line.startsWith("#KODIPROP:")) {
                val pair = line.substringAfter(':')
                options[pair.substringBefore('=').substringAfterLast('.')] = pair.substringAfter('=')
            } else if (line.isNotEmpty() && !line.startsWith("#")) {
                name?.let { result.add(Channel(it, line, options.toMap())) }
                name = null
            }
        }
        return result
    }

    /** Blocking: call off the main thread. */
    fun load(c: Context, url: String): Int {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 10000
        con.readTimeout = 15000
        val text = con.inputStream.bufferedReader().use { it.readText() }
        val count = parse(text).size
        if (count > 0) prefs(c).edit().putString("m3u", text).apply()
        return count
    }

    private val numbers = listOf("một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín", "mười")

    private fun key(s: String): String {
        val words = s.lowercase().replace("truyền hình", " ").split(Regex("[\\s]+"))
            .filter { it !in listOf("th", "đài", "hd", "fhd", "50fps") }
            .map { val n = numbers.indexOf(it); if (n >= 0) "${n + 1}" else it }
        return normalize(words.joinToString(" ")).replace("thvl", "vinhlong")
            .replace("hanoitv", "hanoi").replace("danangtv", "danang")
    }

    fun find(c: Context, spoken: String): Int {
        val q = key(spoken)
        if (q.isEmpty()) return -1
        // "THVL1 | TH Vĩnh Long" can be called by either part
        val keys = list(c).map { channel -> channel.name.replace(Regex("\\(.*?\\)|（.*?）"), "")
            .split(Regex("\\||\\s-\\s|(?<=\\d)-")).map { key(it) } }
        val exact = keys.indexOfFirst { q in it }
        return if (exact >= 0) exact else keys.indexOfFirst { "${q}1" in it }
    }
}
