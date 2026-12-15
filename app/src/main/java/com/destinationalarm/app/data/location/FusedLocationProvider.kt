package com.destinationalarm.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.repository.LocationProvider
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FusedLocationProvider
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val fusedClient: FusedLocationProviderClient,
    ) : LocationProvider {
        @SuppressLint("MissingPermission")
        override suspend fun getCurrentOrLastKnownLocation(): GeoPoint? {
            if (!hasLocationPermission()) return null

            val lastKnown = runCatching { fusedClient.lastLocation.await() }.getOrNull()
            if (lastKnown != null) {
                return GeoPoint(lastKnown.latitude, lastKnown.longitude)
            }

            val cts = CancellationTokenSource()
            return try {
                withTimeoutOrNull(5_000L) {
                    val fresh =
                        fusedClient.getCurrentLocation(
                            Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                            cts.token,
                        ).await()
                    fresh?.let { GeoPoint(it.latitude, it.longitude) }
                }
            } catch (_: Exception) {
                null
            } finally {
                cts.cancel()
            }
        }

        private fun hasLocationPermission(): Boolean {
            val fine =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED
            val coarse =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED
            return fine || coarse
        }
    }
