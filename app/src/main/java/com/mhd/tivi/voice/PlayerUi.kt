package com.mhd.tivi.voice

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.bumptech.glide.Glide
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** MiHD TiVi style: channel panel on the left, info bar at the bottom. */
class PlayerUi(private val activity: Activity, video: View, private val pick: (Int) -> Unit) {
    private fun dp(v: Int) = (v * activity.resources.displayMetrics.density).toInt()
    private fun label(size: Float, color: Int = Color.WHITE) = TextView(activity).apply {
        textSize = size
        setTextColor(color)
        setSingleLine()
    }
    private fun logo() = ImageView(activity).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
    private val shade = Color.parseColor("#E0101318")
    private val muted = Color.parseColor("#C9C2B0")

    private val header = label(18f).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(12)) }
    private val list = ListView(activity).apply {
        selector = StateListDrawable().apply {
            addState(intArrayOf(), ColorDrawable(Color.parseColor("#6671C71D")))
        }
    }
    private val panel = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(shade)
        visibility = View.GONE
        addView(header)
        addView(list)
    }
    private val barLogo = logo()
    private val title = label(22f)
    private val now = label(16f)
    private val next = label(14f, muted)
    private val clock = label(20f)
    private val bar = LinearLayout(activity).apply {
        setBackgroundColor(shade)
        setPadding(dp(24), dp(14), dp(24), dp(14))
        gravity = Gravity.CENTER_VERTICAL
        visibility = View.GONE
        addView(barLogo, LinearLayout.LayoutParams(dp(120), dp(68)))
        addView(LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), 0)
            addView(title)
            addView(now)
            addView(next)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(clock)
    }
    val root = FrameLayout(activity).apply {
        addView(video)
        addView(panel, FrameLayout.LayoutParams(dp(340), -1, Gravity.START))
        addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
    }
    private val hideBar = Runnable { bar.visibility = View.GONE }

    private var channels = emptyList<Channel>()
    private var groups = emptyList<Pair<String, List<Int>>>()
    private var group = 0
    val panelOpen get() = panel.visibility == View.VISIBLE

    fun showBar(channel: Channel) {
        val time = SimpleDateFormat("HH:mm", Locale.US)
        val shows = Epg.nowAndNext(channel.options["tvg-id"].orEmpty())
        fun text(s: Show) = "${time.format(Date(s.start))} – ${time.format(Date(s.stop))}  ${s.title}"
        title.text = channel.name
        now.text = shows.getOrNull(0)?.let { "▶ " + text(it) } ?: "Chưa có thông tin lịch phát"
        next.text = shows.getOrNull(1)?.let { "Tiếp theo: " + text(it) }.orEmpty()
        clock.text = time.format(Date())
        Glide.with(activity).load(channel.options["tvg-logo"]).into(barLogo)
        bar.visibility = View.VISIBLE
        bar.removeCallbacks(hideBar)
        bar.postDelayed(hideBar, 5000)
    }

    fun openPanel(current: Int) {
        channels = Channels.list(activity)
        groups = channels.indices.groupBy { channels[it].options["group-title"].orEmpty() }.toList()
        group = groups.indexOfFirst { current in it.second }.coerceAtLeast(0)
        bar.visibility = View.GONE
        panel.visibility = View.VISIBLE
        fill(current)
    }

    fun changeGroup(step: Int) {
        group = (group + step).mod(groups.size)
        fill(-1)
    }

    fun isOutsidePanel(x: Float) = x > panel.width

    init {
        // tap the left/right half of the group title to switch group
        header.setOnTouchListener { v, e ->
            if (e.action == MotionEvent.ACTION_UP) changeGroup(if (e.x < v.width / 2) -1 else 1)
            true
        }
    }

    fun closePanel() { panel.visibility = View.GONE }

    private fun fill(current: Int) {
        val (name, indexes) = groups[group]
        header.text = "◀  $name (${indexes.size})  ▶"
        list.adapter = object : BaseAdapter() {
            override fun getCount() = indexes.size
            override fun getItem(p: Int) = indexes[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, old: View?, parent: ViewGroup): View {
                val channel = channels[indexes[p]]
                val row = LinearLayout(activity).apply {
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    gravity = Gravity.CENTER_VERTICAL
                }
                val image = logo()
                row.addView(image, LinearLayout.LayoutParams(dp(64), dp(36)))
                row.addView(label(17f).apply {
                    text = "${indexes[p] + 1}  ${channel.name.substringBefore('|')}"
                    setPadding(dp(12), 0, 0, 0)
                })
                Glide.with(activity).load(channel.options["tvg-logo"]).into(image)
                return row
            }
        }
        list.setOnItemClickListener { _, _, p, _ -> closePanel(); pick(indexes[p]) }
        list.setSelection(indexes.indexOf(current).coerceAtLeast(0))
        list.requestFocus()
    }
}
