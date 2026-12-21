package com.familyfinder.app.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat
import com.familyfinder.app.notify.NotificationHelper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class LocationForegroundService : Service() {
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val db by lazy { FirebaseFirestore.getInstance() }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.lastOrNull()?.let { uploadLocation(it) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        NotificationHelper.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSharing()
        } else {
            startSharing()
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startSharing() {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null || !hasLocationPermission()) {
            stopSharing()
            return
        }

        fusedLocationClient.removeLocationUpdates(locationCallback)
        val highAccuracy = LocationSettings.isHighAccuracy(this)
        val notification = NotificationHelper.locationNotification(this, highAccuracy)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val request = if (highAccuracy) {
            LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                HIGH_ACCURACY_UPDATE_INTERVAL_MILLIS
            )
                .setMinUpdateIntervalMillis(HIGH_ACCURACY_FASTEST_UPDATE_INTERVAL_MILLIS)
                .setMaxUpdateDelayMillis(HIGH_ACCURACY_MAX_UPDATE_DELAY_MILLIS)
                .build()
        } else {
            LocationRequest.Builder(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                UPDATE_INTERVAL_MILLIS
            )
                .setMinUpdateIntervalMillis(FASTEST_UPDATE_INTERVAL_MILLIS)
                .setMaxUpdateDelayMillis(MAX_UPDATE_DELAY_MILLIS)
                .build()
        }

        fusedLocationClient.getLastLocation().addOnSuccessListener { location ->
            location?.let { uploadLocation(it) }
        }
        fusedLocationClient.requestLocationUpdates(
            request,
            locationCallback,
            Looper.getMainLooper()
        )
    }

    private fun uploadLocation(location: Location) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val batteryManager = getSystemService(BatteryManager::class.java)
        val batteryLevel = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val data = hashMapOf<String, Any>(
            "uid" to user.uid,
            "email" to (user.email ?: ""),
            "displayName" to (user.displayName ?: user.email ?: "Family member"),
            "latitude" to location.latitude,
            "longitude" to location.longitude,
            "accuracy" to location.accuracy,
            "timestamp" to FieldValue.serverTimestamp(),
            "sharingEnabled" to true
        )
        if (batteryLevel >= 0) data["batteryLevel"] = batteryLevel
        db.collection("locations").document(user.uid).set(data)
        LocationHistory.add(this, location)
    }

    private fun stopSharing() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        deleteLocation()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun deleteLocation() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        db.collection("locations").document(uid).delete()
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onDestroy() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        deleteLocation()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.familyfinder.app.action.START_LOCATION"
        const val ACTION_STOP = "com.familyfinder.app.action.STOP_LOCATION"
        private const val NOTIFICATION_ID = 1001
        private const val UPDATE_INTERVAL_MILLIS = 60_000L
        private const val FASTEST_UPDATE_INTERVAL_MILLIS = 30_000L
        private const val MAX_UPDATE_DELAY_MILLIS = 120_000L
        private const val HIGH_ACCURACY_UPDATE_INTERVAL_MILLIS = 15_000L
        private const val HIGH_ACCURACY_FASTEST_UPDATE_INTERVAL_MILLIS = 5_000L
        private const val HIGH_ACCURACY_MAX_UPDATE_DELAY_MILLIS = 30_000L
    }
}
