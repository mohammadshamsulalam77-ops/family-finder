package com.familyfinder.app.location

import android.content.Context

object LocationSettings {
    const val PREFS_NAME = "family_finder_preferences"
    const val KEY_SHARING = "location_sharing"
    const val KEY_HIGH_ACCURACY = "high_accuracy"

    fun isHighAccuracy(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_HIGH_ACCURACY, false)
    }
}
