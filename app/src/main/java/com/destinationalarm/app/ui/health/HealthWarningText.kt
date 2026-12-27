package com.destinationalarm.app.ui.health

import androidx.annotation.StringRes
import com.destinationalarm.app.R
import com.destinationalarm.app.domain.health.HealthIssueType

@get:StringRes
val HealthIssueType.titleRes: Int
    get() =
        when (this) {
            HealthIssueType.GPS_DISABLED -> R.string.health_gps_disabled_title
            HealthIssueType.LOCATION_PERMISSION_MISSING -> R.string.health_location_permission_title
            HealthIssueType.NO_GPS_FIX_TOO_LONG -> R.string.health_no_fix_title
            HealthIssueType.LOW_BATTERY -> R.string.health_low_battery_title
            HealthIssueType.BACKGROUND_LOCATION_MISSING -> R.string.health_background_location_title
            HealthIssueType.FULL_SCREEN_INTENT_MISSING -> R.string.health_full_screen_title
            HealthIssueType.ALARM_MUTED_BY_DND -> R.string.health_dnd_title
        }

@get:StringRes
val HealthIssueType.messageRes: Int
    get() =
        when (this) {
            HealthIssueType.GPS_DISABLED -> R.string.health_gps_disabled_message
            HealthIssueType.LOCATION_PERMISSION_MISSING -> R.string.health_location_permission_message
            HealthIssueType.NO_GPS_FIX_TOO_LONG -> R.string.health_no_fix_message
            HealthIssueType.LOW_BATTERY -> R.string.health_low_battery_message
            HealthIssueType.BACKGROUND_LOCATION_MISSING -> R.string.health_background_location_message
            HealthIssueType.FULL_SCREEN_INTENT_MISSING -> R.string.health_full_screen_message
            HealthIssueType.ALARM_MUTED_BY_DND -> R.string.health_dnd_message
        }
