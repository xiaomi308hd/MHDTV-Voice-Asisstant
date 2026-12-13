package com.mhd.tivi.voice

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.text.Normalizer

/** Bottom overlay plus Vietnamese speech capture. */
class VoicePanel(private val service: AccessibilityService) : RecognitionListener {
    private val windows = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var view: TextView? = null
    private var recognizer: SpeechRecognizer? = null
    val isShowing get() = view != null

    fun show(delayMs: Long) {
        hide()
        val text = TextView(service).apply {
            textSize = 22f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(48, 36, 48, 36)
            background = GradientDrawable().apply {
                setColor(0xF2171D2A.toInt())
                cornerRadius = 28f
                setStroke(2, 0xFF65D6FF.toInt())
            }
            this.text = "Đang khởi tạo micro…"
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM }
        windows.addView(text, params)
        view = text
        handler.postDelayed({ listen() }, delayMs)
    }

    private fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(service)) return finish("Không có dịch vụ nhận dạng giọng nói")
        recognizer = SpeechRecognizer.createSpeechRecognizer(service).also {
            it.setRecognitionListener(this)
            it.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            })
        }
        handler.postDelayed({ finish("Hết thời gian chờ") }, 10000)
    }

    fun hide() {
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        view?.let { windows.removeView(it) }
        view = null
    }

    private fun finish(message: String) {
        handler.removeCallbacksAndMessages(null)
        view?.text = message
        handler.postDelayed({ hide() }, 2000)
    }

    private fun normalize(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace(Regex("[^a-z0-9+]"), "")

    private fun openApp(spoken: String): Boolean {
        val wanted = normalize(spoken.lowercase().removePrefix("mở ").removePrefix("ứng dụng "))
        val pm = service.packageManager
        val apps = listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER).flatMap {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0)
        }
        val app = apps.firstOrNull { normalize(it.loadLabel(pm).toString()) == wanted } ?: return false
        val pkg = app.activityInfo.packageName
        val launch = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg) ?: return false
        service.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    override fun onResults(results: Bundle?) {
        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        if (openApp(spoken)) hide() else finish("Chưa hỗ trợ lệnh: $spoken")
    }
    override fun onPartialResults(partialResults: Bundle?) {
        partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            ?.takeIf { it.isNotBlank() }?.let { view?.text = it }
    }
    override fun onReadyForSpeech(params: Bundle?) { view?.text = "Đang nghe…" }
    override fun onError(error: Int) = finish("Không nhận được giọng nói (mã $error)")
    override fun onBeginningOfSpeech() = Unit
    override fun onEndOfSpeech() = Unit
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEvent(eventType: Int, params: Bundle?) = Unit
}
