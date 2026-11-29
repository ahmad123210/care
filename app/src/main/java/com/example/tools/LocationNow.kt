package com.example.tools

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** One fresh location fix, for "Send my location" and the caregiver's "Locate now". */
object LocationNow {
    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Returns (lat, lng), or null without permission, without a fix, or after 20 seconds. */
    @SuppressLint("MissingPermission")
    suspend fun fetch(context: Context): Pair<Double, Double>? {
        if (!hasPermission(context)) return null
        val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)
        return try {
            val cts = CancellationTokenSource()
            val loc = withTimeoutOrNull(20_000L) {
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            } ?: run {
                cts.cancel()
                client.lastLocation.await()
            }
            loc?.let { it.latitude to it.longitude }
        } catch (_: Exception) {
            null
        }
    }
}
