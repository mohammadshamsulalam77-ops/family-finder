package com.familyfinder.app.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.familyfinder.app.R
import com.familyfinder.app.main.MainActivity

object NotificationHelper {
    const val CHANNEL_LOCATION = "location_sharing"
    const val CHANNEL_RING = "ring_alerts"
    const val CHANNEL_INVITATION = "family_invitations"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val locationChannel = NotificationChannel(
            CHANNEL_LOCATION,
            context.getString(R.string.location_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        locationChannel.description = "Shows when live location sharing is active"

        val ringSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val ringChannel = NotificationChannel(
            CHANNEL_RING,
            context.getString(R.string.ring_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Vibration and ringtone for family ring requests"
            setSound(ringSound, audioAttributes)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 1000, 1000)
        }

        val invitationChannel = NotificationChannel(
            CHANNEL_INVITATION,
            context.getString(R.string.invitation_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        )
        invitationChannel.description = "Family connection invitations"

        manager.createNotificationChannels(
            listOf(locationChannel, ringChannel, invitationChannel)
        )
    }

    fun locationNotification(context: Context, highAccuracy: Boolean): Notification {
        return NotificationCompat.Builder(context, CHANNEL_LOCATION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(
                if (highAccuracy) {
                    "High accuracy location sharing is active"
                } else {
                    "Normal battery-saving location sharing is active"
                }
            )
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(openAppPendingIntent(context))
            .build()
    }

    fun showRing(context: Context, fromName: String, requestId: String) {
        val ringSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val stopIntent = Intent(context, RingStopReceiver::class.java)
            .putExtra(RingStopReceiver.EXTRA_REQUEST_ID, requestId)
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            requestId.hashCode(),
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_RING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$fromName is ringing you")
            .setContentText("Use Stop ring to silence the alert")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(ringSound)
            .setVibrate(longArrayOf(0, 1000, 1000))
            .setTimeoutAfter(60_000)
            .setContentIntent(openAppPendingIntent(context))
            .setAutoCancel(true)
            .addAction(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_notification,
                    context.getString(R.string.stop_ring),
                    stopPendingIntent
                ).build()
            )
            .build()
        notify(context, requestId.hashCode(), notification)
    }

    fun showInvitation(context: Context, fromName: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_INVITATION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Family invitation")
            .setContentText("$fromName wants to connect with you")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppPendingIntent(context))
            .setAutoCancel(true)
            .build()
        notify(context, CHANNEL_INVITATION.hashCode(), notification)
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notify(context: Context, id: Int, notification: Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }
}
