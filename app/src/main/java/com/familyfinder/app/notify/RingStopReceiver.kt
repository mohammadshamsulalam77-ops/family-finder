package com.familyfinder.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationManagerCompat

@Suppress("DEPRECATION")
class RingStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val requestId = intent.getStringExtra(EXTRA_REQUEST_ID) ?: return
        NotificationManagerCompat.from(context).cancel(requestId.hashCode())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator?.cancel()
        } else {
            context.getSystemService(Vibrator::class.java)?.cancel()
        }
    }

    companion object {
        const val EXTRA_REQUEST_ID = "requestId"
    }
}
