package com.familyfinder.app.notify

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class RingMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        FcmTokenManager.onNewToken(this, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        when (message.data["type"]) {
            "ring" -> NotificationHelper.showRing(
                this,
                message.data["fromName"] ?: "Family member",
                message.data["requestId"] ?: "ring"
            )
            "invitation" -> NotificationHelper.showInvitation(
                this,
                message.data["fromName"] ?: "Family member"
            )
        }
    }
}
