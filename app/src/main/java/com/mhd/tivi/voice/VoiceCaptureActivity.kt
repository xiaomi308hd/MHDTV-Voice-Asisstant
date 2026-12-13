package com.mhd.tivi.voice

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

/** Invisible entry point: asks for the mic permission, then shows the overlay. */
class VoiceCaptureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO)
        } else open()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) open() else finish()
    }

    private fun open() {
        val service = VoiceAccessibilityService.instance
        if (service != null) {
            service.showPanel()
        } else {
            Toast.makeText(this, "Hãy bật dịch vụ trợ năng MiHD GGTV", Toast.LENGTH_LONG).show()
            runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        finish()
    }

    companion object {
        private const val REQUEST_AUDIO = 410
        fun launch(activity: Activity) {
            activity.startActivity(Intent(activity, VoiceCaptureActivity::class.java))
        }
    }
}
