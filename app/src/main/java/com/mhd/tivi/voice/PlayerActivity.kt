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
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class PlayerActivity : Activity() {
    private var player: ExoPlayer? = null
    private lateinit var view: PlayerView
    private var index = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        view = PlayerView(this).apply { useController = false }
        setContentView(view)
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
        index = Math.floorMod(index, list.size)
        toast(list[index].name)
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

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> index++
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> index--
            else -> return super.onKeyDown(keyCode, event)
        }
        play()
        return true
    }
}
