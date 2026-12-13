package com.mhd.tivi.voice

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import kotlin.concurrent.thread

private class Holder(view: View) : RecyclerView.ViewHolder(view)

class MainActivity : Activity() {
    private lateinit var rows: RecyclerView
    private var channels = emptyList<Channel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rows = RecyclerView(this).apply { layoutManager = LinearLayoutManager(context) }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#10131B"))
            setPadding(dp(32), dp(16), dp(32), 0)
            addView(Button(context).apply {
                text = "🎤 Nói lệnh"
                setOnClickListener { VoiceCaptureActivity.launch(this@MainActivity) }
            }, ViewGroup.LayoutParams(dp(180), dp(48)))
            addView(rows)
        })
        show(Channels.list(this))
        thread {
            runCatching { Channels.load(applicationContext, Channels.url(this)) }
            val fresh = Channels.list(applicationContext)
            runOnUiThread { if (fresh != channels) show(fresh) }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(size: Float) = TextView(this).apply {
        textSize = size
        setTextColor(Color.WHITE)
        setSingleLine()
        ellipsize = TextUtils.TruncateAt.END
    }

    private fun adapter(count: Int, create: () -> View, bind: (View, Int) -> Unit) =
        object : RecyclerView.Adapter<Holder>() {
            override fun getItemCount() = count
            override fun onCreateViewHolder(parent: ViewGroup, type: Int) = Holder(create())
            override fun onBindViewHolder(holder: Holder, position: Int) = bind(holder.itemView, position)
        }

    private fun show(list: List<Channel>) {
        channels = list
        val groups = list.indices.groupBy { list[it].options["group-title"].orEmpty() }.toList()
        rows.adapter = adapter(groups.size, {
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = RecyclerView.LayoutParams(-1, -2)
                addView(label(20f).apply { setPadding(dp(8), dp(12), 0, dp(4)) })
                addView(RecyclerView(context).apply {
                    layoutManager = LinearLayoutManager(context, RecyclerView.HORIZONTAL, false)
                    clipToPadding = false
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                })
            }
        }) { view, position ->
            val (title, indexes) = groups[position]
            val row = view as LinearLayout
            (row.getChildAt(0) as TextView).text = title
            (row.getChildAt(1) as RecyclerView).adapter =
                adapter(indexes.size, ::card) { v, i -> bindCard(v as LinearLayout, indexes[i]) }
        }
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        isFocusable = true
        layoutParams = RecyclerView.LayoutParams(dp(176), -2).apply { marginEnd = dp(16) }
        addView(ImageView(context).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#252B3A"))
                cornerRadius = dp(12).toFloat()
            }
            clipToOutline = true
        }, LinearLayout.LayoutParams(-1, dp(99)))
        addView(label(15f).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        })
        setOnFocusChangeListener { v, focused ->
            val scale = if (focused) 1.1f else 1f
            v.animate().scaleX(scale).scaleY(scale).setDuration(120).start()
            v.alpha = if (focused) 1f else 0.85f
        }
        alpha = 0.85f
    }

    private fun bindCard(card: LinearLayout, index: Int) {
        val channel = channels[index]
        val image = card.getChildAt(0) as ImageView
        (card.getChildAt(1) as TextView).text = channel.name.substringBefore('|').trim()
        val local = resources.getIdentifier(
            normalize(channel.name).removeSuffix("hd"), "drawable", packageName)
        val pad = if (local != 0) 0 else dp(14)
        image.setPadding(pad, pad, pad, pad)
        image.scaleType = if (local != 0) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
        Glide.with(this).load(if (local != 0) local else channel.options["tvg-logo"]).into(image)
        card.setOnClickListener {
            startActivity(Intent(this, PlayerActivity::class.java).putExtra("index", index))
        }
    }
}
