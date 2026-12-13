package com.mhd.tivi.voice

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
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
        // Google TV's own engine (Katniss) without opening the Assistant screen
        val katniss = service.packageManager
            .queryIntentServices(Intent("android.speech.RecognitionService"), 0)
            .firstOrNull { it.serviceInfo.packageName == "com.google.android.katniss" }
            ?.serviceInfo?.let { ComponentName(it.packageName, it.name) }
        recognizer = (if (katniss != null) SpeechRecognizer.createSpeechRecognizer(service, katniss)
        else SpeechRecognizer.createSpeechRecognizer(service)).also {
            it.setRecognitionListener(this)
            it.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            })
        }
        handler.postDelayed({ if (heard.isEmpty()) finish("Hết thời gian chờ") else execute(heard) }, 10000)
    }

    private var heard = ""

    private fun execute(spoken: String) {
        val message = Commands.fromAssistant(service, spoken)
        if (message == null) finish("Không tìm thấy: $spoken") else finish(message)
    }

    fun stop() {
        recognizer?.stopListening()
    }

    fun hide() {
        heard = ""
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

    override fun onResults(results: Bundle?) {
        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        execute(spoken)
    }
    override fun onPartialResults(partialResults: Bundle?) {
        partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            ?.takeIf { it.isNotBlank() }?.let { heard = it; view?.text = it }
    }
    override fun onReadyForSpeech(params: Bundle?) { view?.text = "Đang nghe…" }
    override fun onError(error: Int) = finish("Không nhận được giọng nói (mã $error)")
    override fun onBeginningOfSpeech() = Unit
    override fun onEndOfSpeech() = Unit
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEvent(eventType: Int, params: Bundle?) = Unit
}
