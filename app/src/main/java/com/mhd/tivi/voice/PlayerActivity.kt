package com.mhd.tivi.voice

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Base64
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs
import android.view.WindowManager
import android.widget.Toast
import kotlin.concurrent.thread
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class PlayerActivity : Activity() {
    private var player: ExoPlayer? = null
    private lateinit var view: PlayerView
    private var index = 0
    private lateinit var ui: PlayerUi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        view = PlayerView(this).apply { useController = false }
        ui = PlayerUi(this, view) { picked -> index = picked; play() }
        setContentView(ui.root)
        thread { runCatching { Epg.load("https://lichphatsong.io.vn/epg.xml") } }
        index = intent.getIntExtra("index", 0)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        index = intent.getIntExtra("index", index)
        play()
    }

    override fun onStart() {
        super.onStart()
        player = ExoPlayer.Builder(this).build().also {
            view.player = it
            it.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) = toast("Không thể phát kênh")
            })
        }
        play()
    }

    override fun onStop() {
        player?.release()
        player = null
        super.onStop()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun play() {
        val list = Channels.list(this)
        if (list.isEmpty()) return finish()
        index = index.mod(list.size)
        ui.showBar(list[index])
        val channel = list[index]
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        channel.options["http-user-agent"]?.let { http.setUserAgent(it) }
        channel.options["http-referrer"]?.let { http.setDefaultRequestProperties(mapOf("Referer" to it)) }
        val factory = DefaultMediaSourceFactory(this).setDataSourceFactory(http)
        channel.options["license_key"]?.takeIf { it.contains(':') }?.let { pair ->
            val json = """{"keys":[{"kty":"oct","kid":"${b64(pair.substringBefore(':'))}","k":"${b64(pair.substringAfter(':'))}"}],"type":"temporary"}"""
            val drm = DefaultDrmSessionManager.Builder()
                .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                .build(LocalMediaDrmCallback(json.toByteArray()))
            factory.setDrmSessionManagerProvider { drm }
        }
        val item = MediaItem.Builder().setUri(channel.url)
        when (channel.options["manifest_type"]) {
            "hls" -> item.setMimeType(MimeTypes.APPLICATION_M3U8)
            "mpd", "dash" -> item.setMimeType(MimeTypes.APPLICATION_MPD)
        }
        player?.run {
            setMediaSource(factory.createMediaSource(item.build()))
            prepare()
            playWhenReady = true
        }
    }

    private fun b64(hex: String) = Base64.encodeToString(
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray(),
        Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
    )

    // Touch: tap = channel list, swipe up/down = change channel
    private val gestures by lazy {
        GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                if (!ui.panelOpen) ui.openPanel(index)
                else if (ui.isOutsidePanel(e.x)) ui.closePanel()
                return true
            }
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (ui.panelOpen || abs(vy) < abs(vx)) return false
                index += if (vy < 0) 1 else -1
                play()
                return true
            }
        })
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        gestures.onTouchEvent(event)
        return super.dispatchTouchEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        val key = event.keyCode
        if (ui.panelOpen) {
            val step = when (key) {
                KeyEvent.KEYCODE_DPAD_LEFT -> -1
                KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                else -> 0
            }
            if (step != 0 || key == KeyEvent.KEYCODE_BACK) {
                if (down) { if (step != 0) ui.changeGroup(step) else ui.closePanel() }
                return true
            }
            return super.dispatchKeyEvent(event)
        }
        val zap = when (key) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> 1
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> -1
            else -> 0
        }
        val open = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER ||
            key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_MENU
        if (zap == 0 && !open) return super.dispatchKeyEvent(event)
        // act on key-up for OK so the same press does not also pick a row
        if (zap != 0 && down) { index += zap; play() }
        if (open && !down) ui.openPanel(index)
        return true
    }
}
