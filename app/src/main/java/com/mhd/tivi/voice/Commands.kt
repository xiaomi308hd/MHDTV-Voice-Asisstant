package com.mhd.tivi.voice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper

object Commands {
    private val youtube = Regex("^(?:(?:mở|tìm kiếm|tìm|xem)\\s+)?(.*?)\\s*(?:trên\\s+)?youtube\\s*(.*)$")
    private val prefix = Regex("^(?:(?:mở|xem|bật|chuyển)\\s+)?(?:sang\\s+)?(?:kênh\\s+|ứng dụng\\s+)?")

    fun run(c: Context, spoken: String): Boolean {
        val text = spoken.lowercase().trim()
        youtube.find(text)?.let { m ->
            val query = m.groupValues.drop(1).joinToString(" ").trim()
            return if (query.isEmpty()) openApp(c, "youtube") else searchYouTube(c, query)
        }
        Regex("^(?:tìm|xem)\\s+(.+?)\\s+trên\\s+(.+)$").find(text)?.let { m ->
            return searchApp(c, m.groupValues[1], m.groupValues[2])
        }
        val target = text.replace(prefix, "")
        Regex("^(?:số\\s+)?(\\d{1,3})$").find(target.removePrefix("số "))?.let { m ->
            val i = m.groupValues[1].toInt() - 1
            return i in Channels.list(c).indices &&
                start(c, Intent(c, PlayerActivity::class.java).putExtra("index", i))
        }
        if (!text.contains("ứng dụng")) {
            val i = Channels.find(c, target)
            if (i >= 0) return start(c, Intent(c, PlayerActivity::class.java).putExtra("index", i))
        }
        return !text.contains("kênh") && openApp(c, target)
    }

    private const val TIZEN = "io.gh.reisxd.tizentube.cobalt"

    /** Channel -> our player, app name -> open it, anything else -> TizenTube search. */
    fun fromAssistant(c: Context, spoken: String): String? {
        val text = spoken.lowercase().trim().trimEnd('.', '?', '!')
        if (text.isEmpty()) return null
        fun viaRun() = if (run(c, text)) "Đang mở…" else null
        if (text.startsWith("mở ứng dụng") || (text.contains(" trên ") && !text.endsWith("youtube") &&
                !text.endsWith("tizentube"))) return viaRun()
        val target = text.replace(prefix, "")
        var i = Channels.find(c, target)
        if (i < 0 && text.contains("kênh")) i = (target.removePrefix("số ").toIntOrNull() ?: 0) - 1
        val channel = Channels.list(c).getOrNull(i)
        if (channel != null) {
            start(c, Intent(c, PlayerActivity::class.java).putExtra("index", i))
            return "Đang mở ${channel.name}"
        }
        val pm = c.packageManager
        val isApp = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0)
            .any { normalize(it.loadLabel(pm).toString()) == normalize(target) }
        if (target == "youtube" || target == "tizentube") {
            val open = c.packageManager.getLeanbackLaunchIntentForPackage(TIZEN)
                ?: c.packageManager.getLaunchIntentForPackage(TIZEN)
            return if (open != null && start(c, open)) "Đang mở TizenTube" else viaRun()
        }
        if (isApp) return viaRun()
        val query = text.replace(Regex("^(tìm kiếm|tìm|mở|xem|bật)\\s+"), "")
            .replace(Regex("\\s*(trên )?(youtube|tizentube)$"), "")
        val search = Intent(Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)))
            .setClassName(TIZEN, "dev.cobalt.app.MainActivity")
        val later = Handler(Looper.getMainLooper())
        if (!start(c, search)) return "Chưa cài TizenTube"
        // TizenTube drops the link on a cold start, so send it once more
        later.postDelayed({ start(c, search) }, 6000)
        return "Tìm trên TizenTube: $query"
    }

    private fun start(c: Context, i: Intent) =
        runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    private fun searchYouTube(c: Context, q: String): Boolean {
        val view = Intent(Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q)))
        return start(c, Intent(view).setPackage("com.google.android.youtube.tv")) || start(c, view)
    }

    private fun searchApp(c: Context, query: String, app: String): Boolean {
        val pm = c.packageManager
        val pkg = listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
            .flatMap { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0) }
            .firstOrNull { normalize(it.loadLabel(pm).toString()) == normalize(app) }
            ?.activityInfo?.packageName ?: return false
        val search = Intent(Intent.ACTION_SEARCH).setPackage(pkg).putExtra("query", query)
        return start(c, search) || openApp(c, app)
    }

    private fun openApp(c: Context, name: String): Boolean {
        val pm = c.packageManager
        val wanted = if (normalize(name) != "youtube") null else
            listOf("com.google.android.youtube.tv", "com.google.android.youtube")
                .firstOrNull { pm.getLaunchIntentForPackage(it) != null || pm.getLeanbackLaunchIntentForPackage(it) != null }
        val pkg = wanted ?: listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
            .flatMap { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0) }
            .firstOrNull { normalize(it.loadLabel(pm).toString()) == normalize(name) }
            ?.activityInfo?.packageName ?: return false
        val launch = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
        return launch != null && start(c, launch)
    }
}
