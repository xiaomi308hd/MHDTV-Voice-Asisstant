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
        val target = text.replace(prefix, "")
        if (!text.contains("ứng dụng")) {
            val i = Channels.find(c, target)
            if (i >= 0) return start(c, Intent(c, PlayerActivity::class.java).putExtra("index", i))
        }
        return openApp(c, target)
    }

    private fun start(c: Context, i: Intent) =
        runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    private fun searchYouTube(c: Context, q: String): Boolean {
        val view = Intent(Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q)))
        return start(c, Intent(view).setPackage("com.google.android.youtube.tv")) || start(c, view)
    }

    private fun openApp(c: Context, name: String): Boolean {
        val pm = c.packageManager
        val wanted = if (normalize(name) == "youtube") "com.google.android.youtube.tv" else null
        val pkg = wanted ?: listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
            .flatMap { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0) }
            .firstOrNull { normalize(it.loadLabel(pm).toString()) == normalize(name) }
            ?.activityInfo?.packageName ?: return false
        val launch = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
        return launch != null && start(c, launch)
    }
}
