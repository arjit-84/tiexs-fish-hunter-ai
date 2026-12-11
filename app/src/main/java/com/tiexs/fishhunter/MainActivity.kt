package com.tiexs.fishhunter

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    companion object {
        private const val REQ_CAPTURE = 4101
        private const val REQ_OVERLAY = 4102
    }

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(6, 21, 43)
        window.navigationBarColor = Color.rgb(6, 21, 43)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28)
            setBackgroundColor(Color.rgb(6, 21, 43))
        }
        val title = TextView(this).apply {
            text = "TIEX’S\nFISH HUNTER AI"
            textSize = 29f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "DEMO ASSISTANT • ALPHA\nPengamatan visual layar — bukan akses server game."
            textSize = 14f
            setTextColor(Color.rgb(175, 218, 245))
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 22)
        }
        status = TextView(this).apply {
            text = "Status: belum aktif"
            textSize = 14f
            setTextColor(Color.rgb(120, 230, 190))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 18)
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(status)
        root.addView(actionButton("AKTIFKAN PENGAMATAN LAYAR") { beginCaptureSetup() })
        root.addView(actionButton("HENTIKAN PENGAMATAN") {
            stopService(Intent(this, ScreenCaptureService::class.java))
            status.text = "Status: dihentikan"
        })
        val note = TextView(this).apply {
            text = "\nMode manual/otomatis dan deteksi ikan menyusul setelah pipeline visual diuji. Gunakan hanya di game DEMO dan patuhi aturan game."
            textSize = 12f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 22, 0, 0)
        }
        root.addView(note)
        setContentView(root)
    }

    private fun actionButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = 12
            layoutParams = params
        }

    private fun beginCaptureSetup() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivityForResult(intent, REQ_OVERLAY)
            return
        }
        requestCaptureConsent()
    }

    private fun requestCaptureConsent() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), REQ_CAPTURE)
    }

    @Deprecated("Legacy callback retained for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_OVERLAY) {
            if (Settings.canDrawOverlays(this)) requestCaptureConsent()
            else Toast.makeText(this, "Izin tampilan mengambang belum diberikan.", Toast.LENGTH_LONG).show()
        } else if (requestCode == REQ_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                val service = Intent(this, ScreenCaptureService::class.java).apply {
                    putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service) else startService(service)
                status.text = "Status: izin diberikan, memulai pengamatan…"
            } else {
                status.text = "Status: izin tangkap layar ditolak"
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && ScreenCaptureService.isRunning) {
            status.text = "Status: pengamatan layar aktif"
        }
    }
}
