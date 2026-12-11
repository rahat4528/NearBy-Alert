package com.destinationalarm.app.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.destinationalarm.app.domain.model.AppLanguage

data class AppStrings(
    val appSubtitle: String,
    val setDestination: String,
    val setDestinationSub: String,
    val noActiveAlarm: String,
    val noActiveAlarmSub: String,
    val favorites: String,
    val noFavorites: String,
    val noFavoritesSub: String,
    val recentStops: String,
    val armAlarm: String,
    val liveMap: String,
    val resumeTrip: String,
    val editStop: String,
    val testAlarm: String,
    val searchStopHint: String,
    val tapMapHint: String,
    val wakeupRadius: String,
    val setDestinationAlarm: String,
    val distanceLeft: String,
    val etaLabel: String,
    val busSpeed: String,
    val gpsAccuracy: String,
    val cancelTracking: String,
    val settingsTitle: String,
    val onboardingTitle: String,
    val onboardingSubtitle: String,
    val continueToApp: String,
    val oemHelpTitle: String,
    val oemHelpSubtitle: String,
    val stopAlarmBtn: String,
    val snoozeBtn: String,
    val approachingAlertLabel: String
)

object AppStringsProvider {
    val english = AppStrings(
        appSubtitle = "Wake up before your stop",
        setDestination = "Set Destination",
        setDestinationSub = "Tap map or search any Dhaka stop",
        noActiveAlarm = "No active destination alarm",
        noActiveAlarmSub = "Pick a stop above to set your wake-up radius.",
        favorites = "Favorites",
        noFavorites = "No saved favorites yet",
        noFavoritesSub = "Pin Home, Office, or University on the map to wake up in 1 tap.",
        recentStops = "Recent Stops",
        armAlarm = "Arm Alarm",
        liveMap = "Live Map",
        resumeTrip = "Resume Trip",
        editStop = "Edit Stop",
        testAlarm = "Test Alarm",
        searchStopHint = "Search Dhaka stop or area...",
        tapMapHint = "Tap or long-press map to drop stop pin",
        wakeupRadius = "Wake-up Radius",
        setDestinationAlarm = "Set Destination Alarm",
        distanceLeft = "Distance Left",
        etaLabel = "ETA",
        busSpeed = "Bus Speed",
        gpsAccuracy = "GPS Accuracy",
        cancelTracking = "Cancel Tracking",
        settingsTitle = "Settings",
        onboardingTitle = "Reliability Setup",
        onboardingSubtitle = "Allow these permissions so the alarm wakes you reliably even with screen off or Doze mode.",
        continueToApp = "Continue to App",
        oemHelpTitle = "Keep It Working",
        oemHelpSubtitle = "Phone-specific steps so Android does not kill tracking during your sleep.",
        stopAlarmBtn = "I'm Awake / Stop Alarm",
        snoozeBtn = "Snooze 1 min",
        approachingAlertLabel = "WAKE UP • APPROACHING STOP"
    )

    val bangla = AppStrings(
        appSubtitle = "স্টপের আগেই আপনাকে জাগিয়ে তুলবে",
        setDestination = "গন্তব্য নির্ধারণ করুন",
        setDestinationSub = "ম্যাপে ট্যাপ করুন বা ঢাকার স্টপ খুঁজুন",
        noActiveAlarm = "কোনো সক্রিয় অ্যালার্ম নেই",
        noActiveAlarmSub = "অ্যালার্ম দিতে উপরে গন্তব্য নির্বাচন করুন।",
        favorites = "প্রিয় স্টপ",
        noFavorites = "কোনো প্রিয় স্টপ সংরক্ষিত নেই",
        noFavoritesSub = "বাড়ি, অফিস বা ভার্সিটি সেভ করুন ১ ট্যাপে চালু করতে।",
        recentStops = "সাম্প্রতিক স্টপ",
        armAlarm = "চালু করুন",
        liveMap = "লাইভ ম্যাপ",
        resumeTrip = "পুনরায় চালু",
        editStop = "পরিবর্তন",
        testAlarm = "টেস্ট অ্যালার্ম",
        searchStopHint = "ঢাকার স্টপ বা এলাকা খুঁজুন...",
        tapMapHint = "পিন বসাতে ম্যাপে ট্যাপ বা চাপ দিয়ে ধরুন",
        wakeupRadius = "অ্যালার্ম দূরত্ব",
        setDestinationAlarm = "অ্যালার্ম সেট করুন",
        distanceLeft = "বাকি দূরত্ব",
        etaLabel = "সম্ভাব্য সময়",
        busSpeed = "বাসের গতি",
        gpsAccuracy = "জিপিএস নির্ভুলতা",
        cancelTracking = "ট্র্যাকিং বাতিল করুন",
        settingsTitle = "সেটিংস",
        onboardingTitle = "নির্ভরযোগ্যতা সেটআপ",
        onboardingSubtitle = "স্ক্রিন বন্ধ থাকলেও যেন অ্যালার্ম ঠিকমতো বাজে তার জন্য অনুমতিগুলো দিন।",
        continueToApp = "অ্যাপে প্রবেশ করুন",
        oemHelpTitle = "অ্যাপ চালু রাখার গাইড",
        oemHelpSubtitle = "ঘুমের সময় ফোন যেন অ্যাপ বন্ধ না করে তার জন্য আপনার ব্র্যান্ডের ধাপগুলো দেখুন।",
        stopAlarmBtn = "আমি জেগে আছি / অ্যালার্ম বন্ধ করুন",
        snoozeBtn = "১ মিনিট স্নুজ",
        approachingAlertLabel = "জেগে উঠুন • স্টপের কাছাকাছি"
    )

    fun forLanguage(language: AppLanguage): AppStrings = when (language) {
        AppLanguage.ENGLISH -> english
        AppLanguage.BANGLA -> bangla
    }
}

val LocalAppStrings = staticCompositionLocalOf { AppStringsProvider.english }
