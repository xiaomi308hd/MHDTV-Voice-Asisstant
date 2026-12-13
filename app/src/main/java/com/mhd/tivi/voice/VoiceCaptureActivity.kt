package com.mhd.tivi.voice

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

/** Bottom-edge voice panel and Vietnamese speech capture. */
class VoiceCaptureActivity : Activity(), RecognitionListener {
    private var recognizer: SpeechRecognizer? = null
    private lateinit var status: TextView
    private lateinit var result: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            setPadding(48, 24, 48, 36)
            setBackgroundColor(0x0010131B)
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(36, 24, 36, 24)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xEE171D2A.toInt())
                cornerRadius = 28f
                setStroke(2, 0xFF65D6FF.toInt())
            }
        }
        status = TextView(this).apply {
            text = "MiTV Assistant · Đang khởi tạo micro…"
            textSize = 22f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        result = TextView(this).apply {
            text = "Hãy nói tên kênh hoặc ứng dụng"
            textSize = 18f
            setTextColor(0xFFB9C7D8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 14, 0, 0)
        }
        panel.addView(status)
        panel.addView(result)
        root.addView(panel, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO)
        } else startRecognition()
    }

    private fun startRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "Không tìm thấy dịch vụ nhận dạng giọng nói"
            return
        }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { it.setRecognitionListener(this) }
        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        status.text = "Đang nghe…"
        recognizer?.startListening(request)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (requestCode == REQUEST_AUDIO && results.firstOrNull() == PackageManager.PERMISSION_GRANTED) startRecognition()
        else status.text = "Cần cấp quyền micro để sử dụng trợ lý"
    }

    override fun onReadyForSpeech(params: Bundle?) { status.text = "MiTV Assistant · Đang nghe" }
    override fun onBeginningOfSpeech() { status.text = "Đang nhận giọng nói…" }
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEndOfSpeech() { status.text = "Đang xử lý…" }
    override fun onError(error: Int) { status.text = "Không nhận được giọng nói (mã $error)" }
    override fun onResults(results: Bundle?) {
        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        result.text = spoken.ifBlank { "Chưa nhận được nội dung" }
        status.text = "Đã nhận lệnh"
        // TODO: route parsed channel/app commands into the migrated MiTV MainActivity.
    }
    override fun onPartialResults(partialResults: Bundle?) {
        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!partial.isNullOrBlank()) result.text = partial
    }
    override fun onEvent(eventType: Int, params: Bundle?) = Unit

    override fun onDestroy() {
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_AUDIO = 410
        fun launch(activity: Activity) {
            activity.startActivity(Intent(activity, VoiceCaptureActivity::class.java))
        }
    }
}
