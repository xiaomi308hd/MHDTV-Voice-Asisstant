package com.mhd.tivi.voice

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.widget.TextView

/** Temporary shell: integrate the existing MiTV home/player screens here after source migration. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = TextView(this).apply {
            text = "MiTV\nVoice assistant prototype\n\nPackage: com.mhd.tivi"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xFF10131B.toInt())
        }
        setContentView(label)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_ASSIST || keyCode == KeyEvent.KEYCODE_VOICE_ASSIST) {
            VoiceCaptureActivity.launch(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
