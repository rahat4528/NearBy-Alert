package com.destinationalarm.app.domain.model

enum class DistanceUnit {
    AUTO_METRIC,
    METERS_ONLY,
    KILOMETERS_ONLY
}

enum class MapProviderPreference {
    AUTO,
    GOOGLE_MAPS,
    OPEN_STREET_MAP
}

enum class AppLanguage {
    ENGLISH,
    BANGLA
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

data class AppSettings(
    val distanceUnit: DistanceUnit = DistanceUnit.AUTO_METRIC,
    val mapProvider: MapProviderPreference = MapProviderPreference.OPEN_STREET_MAP,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultRadiusMeters: Int = Destination.DEFAULT_RADIUS_METERS
)
