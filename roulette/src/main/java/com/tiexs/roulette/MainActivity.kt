package com.tiexs.roulette

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
        }
        root.addView(TextView(this).apply {
            text = "TIEXS ROULETTE AI\n\nPencatat hasil & analisis statistik roulette.\nBukan alat untuk memastikan angka berikutnya."
            textSize = 20f
            gravity = Gravity.CENTER
        }, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val permission = Button(this).apply { text = "IZINKAN TAMPIL DI ATAS APLIKASI" }
        val start = Button(this).apply { text = "MULAI BUBBLE LIVE" }
        val stop = Button(this).apply { text = "STOP BUBBLE" }
        root.addView(permission)
        root.addView(start)
        root.addView(stop)
        setContentView(root)
        permission.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }
        start.setOnClickListener {
            if (Settings.canDrawOverlays(this)) startService(Intent(this, FloatingService::class.java))
            else permission.performClick()
        }
        stop.setOnClickListener { stopService(Intent(this, FloatingService::class.java)) }
    }
}
