package com.mhd.tivi.voice

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast

/** Overlay when the accessibility service is on (TV), else the system speech dialog (phones). */
class VoiceCaptureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        if (VoiceAccessibilityService.instance == null) {
            val speech = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            runCatching { startActivityForResult(speech, REQUEST_SPEECH) }
                .onFailure { toast("Máy chưa có dịch vụ nhận dạng giọng nói"); finish() }
        } else if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO)
        } else open()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (spoken != null && !Commands.run(this, spoken)) toast("Không tìm thấy: $spoken")
        finish()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) open() else finish()
    }

    private fun open() {
        VoiceAccessibilityService.instance?.showPanel()
        finish()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    companion object {
        private const val REQUEST_AUDIO = 410
        private const val REQUEST_SPEECH = 411
        fun launch(activity: Activity) {
            activity.startActivity(Intent(activity, VoiceCaptureActivity::class.java))
        }
    }
}
