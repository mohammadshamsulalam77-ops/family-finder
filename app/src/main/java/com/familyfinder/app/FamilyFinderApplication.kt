package com.familyfinder.app

import android.app.Application
import android.content.Intent
import android.util.Log
import android.widget.Toast
import com.familyfinder.app.notify.NotificationHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class FamilyFinderApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DIAGNOSTIC) installCrashHandler()
        NotificationHelper.createChannels(this)
        if (!isFirebaseConfigured() || FirebaseApp.getApps(this).isNotEmpty()) return

        val optionsBuilder = FirebaseOptions.Builder()
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
        if (BuildConfig.FIREBASE_STORAGE_BUCKET.isNotBlank()) {
            optionsBuilder.setStorageBucket(BuildConfig.FIREBASE_STORAGE_BUCKET)
        }
        if (BuildConfig.FIREBASE_MESSAGING_SENDER_ID.isNotBlank()) {
            optionsBuilder.setGcmSenderId(BuildConfig.FIREBASE_MESSAGING_SENDER_ID)
        }
        FirebaseApp.initializeApp(this, optionsBuilder.build())
    }

    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("FamilyFinder", "Uncaught exception", throwable)
            try {
                Toast.makeText(
                    this,
                    "Family Finder error: ${throwable.javaClass.simpleName}",
                    Toast.LENGTH_LONG
                ).show()
                val intent = Intent(this, CrashActivity::class.java).apply {
                    putExtra(CrashActivity.EXTRA_ERROR, Log.getStackTraceString(throwable))
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            } catch (_: Exception) {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    companion object {
        fun isFirebaseConfigured(): Boolean {
            return BuildConfig.FIREBASE_API_KEY.isNotBlank() &&
                BuildConfig.FIREBASE_APP_ID.isNotBlank() &&
                BuildConfig.FIREBASE_PROJECT_ID.isNotBlank()
        }
    }
}
