package com.tiexs.fishhunter

import android.app.Service
import android.content.Intent
import android.os.IBinder

/** Placeholder only: MediaProjection permission flow and lifecycle must be implemented and tested before capture. */
class ScreenCaptureService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
