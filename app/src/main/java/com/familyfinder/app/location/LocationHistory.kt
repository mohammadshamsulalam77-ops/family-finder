package com.familyfinder.app.location

import android.content.Context
import android.location.Location
import org.json.JSONArray
import org.json.JSONObject

object LocationHistory {
    private const val PREFS_NAME = "family_finder_location_history"
    private const val KEY_ENTRIES = "entries"
    private const val MAX_ENTRIES = 50

    data class Entry(
        val latitude: Double,
        val longitude: Double,
        val timestamp: Long
    )

    fun add(context: Context, location: Location) {
        val entries = load(context).toMutableList()
        entries.add(0, Entry(location.latitude, location.longitude, System.currentTimeMillis()))
        val json = JSONArray()
        entries.take(MAX_ENTRIES).forEach { entry ->
            json.put(
                JSONObject()
                    .put("latitude", entry.latitude)
                    .put("longitude", entry.longitude)
                    .put("timestamp", entry.timestamp)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENTRIES, json.toString())
            .apply()
    }

    fun load(context: Context): List<Entry> {
        val value = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val json = JSONArray(value)
            buildList {
                for (index in 0 until json.length()) {
                    val item = json.getJSONObject(index)
                    add(
                        Entry(
                            item.getDouble("latitude"),
                            item.getDouble("longitude"),
                            item.getLong("timestamp")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ENTRIES)
            .apply()
    }
}
