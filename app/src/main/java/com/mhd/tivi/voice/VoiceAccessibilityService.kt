package com.mhd.tivi.voice

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/** VietmiTV approach: take the mic key and listen ourselves, so no text scraping. */
class VoiceAccessibilityService : AccessibilityService() {
    private var panel: VoicePanel? = null

    override fun onServiceConnected() {
        instance = this
        panel = VoicePanel(this)
    }

    fun showPanel(delayMs: Long = 0) {
        panel?.show(delayMs)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        Log.d("MiTVVoice", "key=${event.keyCode} action=${event.action}")
        val mic = event.keyCode == KeyEvent.KEYCODE_VOICE_ASSIST ||
            event.keyCode == KeyEvent.KEYCODE_ASSIST ||
            event.keyCode == KeyEvent.KEYCODE_SEARCH
        if (!mic) {
            if (event.keyCode != KeyEvent.KEYCODE_BACK || panel?.isShowing != true) return false
            if (event.action == KeyEvent.ACTION_UP) panel?.hide()
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) showPanel()
        // held like a walkie-talkie: releasing ends the sentence
        if (event.action == KeyEvent.ACTION_UP && event.eventTime - event.downTime > 600) panel?.stop()
        return true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        panel?.hide()
        instance = null
        super.onDestroy()
    }

    companion object {
        var instance: VoiceAccessibilityService? = null
            private set
    }
}
