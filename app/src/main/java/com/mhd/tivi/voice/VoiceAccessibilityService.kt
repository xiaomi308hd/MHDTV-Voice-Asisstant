package com.mhd.tivi.voice

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/** Catches the remote mic key and covers Google TV's assistant with our overlay. */
class VoiceAccessibilityService : AccessibilityService() {
    private var panel: VoicePanel? = null
    private var lastTakeover = 0L

    override fun onServiceConnected() {
        instance = this
        panel = VoicePanel(this)
    }

    fun showPanel(delayMs: Long = 0) {
        panel?.show(delayMs)
    }

    // Fallback for remotes whose mic key never reaches onKeyEvent.
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName?.toString() != ASSISTANT_PACKAGE) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastTakeover < 3000) return
        lastTakeover = now
        performGlobalAction(GLOBAL_ACTION_BACK) // close it so the mic is released
        showPanel(600)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        Log.d("MiTVVoice", "key=${event.keyCode} action=${event.action}")
        val mic = event.keyCode == KeyEvent.KEYCODE_ASSIST ||
            event.keyCode == KeyEvent.KEYCODE_VOICE_ASSIST ||
            event.keyCode == KeyEvent.KEYCODE_SEARCH
        val back = event.keyCode == KeyEvent.KEYCODE_BACK && panel?.isShowing == true
        if (!mic && !back) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (mic) {
                lastTakeover = SystemClock.elapsedRealtime()
                showPanel()
            } else panel?.hide()
        }
        return true // consume DOWN and UP
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        panel?.hide()
        instance = null
        super.onDestroy()
    }

    companion object {
        private const val ASSISTANT_PACKAGE = "com.google.android.katniss"
        var instance: VoiceAccessibilityService? = null
            private set
    }
}
