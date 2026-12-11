package com.destinationalarm.app.domain.repository

import com.destinationalarm.app.domain.model.GeoPoint

interface LocationProvider {
    suspend fun getCurrentOrLastKnownLocation(): GeoPoint?
}
