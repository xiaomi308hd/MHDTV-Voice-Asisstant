package com.mhd.tivi.voice

import android.content.Context
import android.content.Intent
import android.net.Uri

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
