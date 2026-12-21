package com.familyfinder.app.notify

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging

object FcmTokenManager {
    private const val PREFS_NAME = "fcm_token_store"
    private const val KEY_TOKEN = "token"

    fun onNewToken(context: Context, token: String) {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        preferences.edit().putString(KEY_TOKEN, token).apply()
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        writeToken(uid, token) {
            preferences.edit().remove(KEY_TOKEN).apply()
        }
    }

    fun uploadCurrentToken(context: Context) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            writeToken(uid, token) {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(KEY_TOKEN)
                    .apply()
            }
        }
    }

    private fun writeToken(uid: String, token: String, onSuccess: () -> Unit) {
        val data = hashMapOf<String, Any>(
            "uid" to uid,
            "token" to token,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirebaseFirestore.getInstance()
            .collection("fcmTokens")
            .document(uid)
            .set(data)
            .addOnSuccessListener { onSuccess() }
    }
}
