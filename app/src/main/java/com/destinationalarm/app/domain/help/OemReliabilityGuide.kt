package com.destinationalarm.app.domain.help

import com.destinationalarm.app.domain.model.AppLanguage

enum class OemBrand(val displayName: String) {
    XIAOMI("Xiaomi / Redmi / POCO"),
    OPPO("Oppo"),
    VIVO("Vivo / iQOO"),
    REALME("Realme"),
    SAMSUNG("Samsung"),
    INFINIX_TECNO("Infinix / Tecno / itel"),
    OTHER("Other Android"),
}

data class OemGuide(
    val brand: OemBrand,
    val riskSummaryEn: String,
    val riskSummaryBn: String,
    val stepsEn: List<String>,
    val stepsBn: List<String>,
)

object OemReliabilityGuide {
    fun detectBrand(
        manufacturer: String,
        brand: String = "",
    ): OemBrand {
        val combined = "$manufacturer $brand".lowercase()
        return when {
            combined.contains("xiaomi") || combined.contains("redmi") || combined.contains("poco") ->
                OemBrand.XIAOMI
            combined.contains("oppo") -> OemBrand.OPPO
            combined.contains("vivo") || combined.contains("iqoo") -> OemBrand.VIVO
            combined.contains("realme") -> OemBrand.REALME
            combined.contains("samsung") -> OemBrand.SAMSUNG
            combined.contains("infinix") || combined.contains("tecno") || combined.contains("itel") ->
                OemBrand.INFINIX_TECNO
            else -> OemBrand.OTHER
        }
    }

    val allGuides: List<OemGuide> =
        listOf(
            OemGuide(
                brand = OemBrand.XIAOMI,
                riskSummaryEn =
                    "MIUI / HyperOS aggressively kills background location apps " +
                        "unless Autostart and No Restrictions are enabled.",
                riskSummaryBn =
                    "Xiaomi/Redmi ফোন অটোস্টার্ট ও No restrictions চালু না থাকলে " +
                        "ব্যাকগ্রাউন্ড লোকেশন বন্ধ করে দেয়।",
                stepsEn =
                    listOf(
                        "Open Settings > Apps > Manage apps > NearBy Alert > enable Autostart.",
                        "In Battery saver inside App Info, select \"No restrictions\".",
                        "In Other permissions, enable \"Show on Lock screen\" and " +
                            "\"Display pop-up windows while running in the background\".",
                        "Open Recent Apps, long-press NearBy Alert, and tap the Padlock icon to lock it in memory.",
                    ),
                stepsBn =
                    listOf(
                        "Settings > Apps > Manage apps > NearBy Alert এ গিয়ে Autostart চালু করুন।",
                        "Battery saver অপশনে গিয়ে \"No restrictions\" সিলেক্ট করুন।",
                        "Other permissions এ \"Show on Lock screen\" এবং \"Display pop-up windows\" চালু করুন।",
                        "Recent Apps খুলে অ্যাপটি চেপে ধরে তালা (Lock) আইকনে ট্যাপ করুন।",
                    ),
            ),
            OemGuide(
                brand = OemBrand.OPPO,
                riskSummaryEn =
                    "ColorOS kills GPS tracking after screen lock unless " +
                        "Background Activity and Auto-launch are enabled.",
                riskSummaryBn = "Oppo ColorOS স্ক্রিন লক হলে ব্যাকগ্রাউন্ড GPS বন্ধ করে দিতে পারে।",
                stepsEn =
                    listOf(
                        "Open App Info > Battery usage > enable \"Allow background activity\" " +
                            "and \"Allow auto-launch\".",
                        "Disable Sleep Standby Optimization in Settings > Battery > More settings.",
                        "Lock NearBy Alert in the Recent Apps switcher (tap three dots > Lock).",
                    ),
                stepsBn =
                    listOf(
                        "App Info > Battery usage এ গিয়ে \"Allow background activity\" " +
                            "এবং \"Allow auto-launch\" চালু করুন।",
                        "Settings > Battery > More settings থেকে Sleep Standby Optimization বন্ধ করুন।",
                        "Recent Apps এ অ্যাপের ওপর থ্রি-ডটে ট্যাপ করে Lock করুন।",
                    ),
            ),
            OemGuide(
                brand = OemBrand.VIVO,
                riskSummaryEn =
                    "Funtouch OS suspends background GPS unless " +
                        "High Background Power Consumption is allowed.",
                riskSummaryBn = "Vivo ফোনে High background power consumption চালু না থাকলে ট্র্যাকিং থেমে যায়।",
                stepsEn =
                    listOf(
                        "Open Settings > Battery > Background power consumption management > " +
                            "NearBy Alert > select \"High background power consumption\".",
                        "Open iManager > App Manager > Autostart and toggle NearBy Alert ON.",
                        "Swipe down on the card in Recent Apps to Lock it.",
                    ),
                stepsBn =
                    listOf(
                        "Settings > Battery > Background power consumption > NearBy Alert এ " +
                            "\"High background power consumption\" দিন।",
                        "iManager > App Manager > Autostart থেকে অ্যাপটি চালু করুন।",
                        "Recent Apps এ কার্ডটি নিচে টেনে বা মেনু থেকে Lock করুন।",
                    ),
            ),
            OemGuide(
                brand = OemBrand.REALME,
                riskSummaryEn =
                    "Realme UI restricts background services during sleep unless " +
                        "Battery optimization is set to Don't optimize.",
                riskSummaryBn = "Realme UI রাতে ব্যাকগ্রাউন্ড সার্ভিস থামিয়ে দেয় যদি অপ্টিমাইজেশন বন্ধ না করা হয়।",
                stepsEn =
                    listOf(
                        "Open App Info > Battery usage > allow \"Allow foreground activity\", " +
                            "\"Allow background activity\", and \"Allow auto launch\".",
                        "Set Battery optimization to \"Don't optimize\".",
                        "Lock the app in Recent Apps before sleeping on the bus.",
                    ),
                stepsBn =
                    listOf(
                        "App Info > Battery usage থেকে background activity এবং auto launch চালু করুন।",
                        "Battery optimization অপশনে \"Don't optimize\" দিন।",
                        "বাসে ঘুমানোর আগে Recent Apps এ অ্যাপটি Lock করুন।",
                    ),
            ),
            OemGuide(
                brand = OemBrand.SAMSUNG,
                riskSummaryEn =
                    "One UI puts apps to sleep automatically unless added to " +
                        "Never sleeping apps with Unrestricted battery.",
                riskSummaryBn = "Samsung One UI অ্যাপকে অটো-স্লিপে পাঠিয়ে দেয় যদি Unrestricted না করা হয়।",
                stepsEn =
                    listOf(
                        "Open App Info > Battery > select \"Unrestricted\".",
                        "Open Settings > Battery & Device Care > Battery > " +
                            "Background usage limits > \"Never sleeping apps\" > add NearBy Alert.",
                        "Ensure Adaptive Battery / Power Saving Mode is turned off during long bus trips.",
                    ),
                stepsBn =
                    listOf(
                        "App Info > Battery এ গিয়ে \"Unrestricted\" সিলেক্ট করুন।",
                        "Settings > Device Care > Battery > Background usage limits > " +
                            "\"Never sleeping apps\" এ NearBy Alert যোগ করুন।",
                        "দীর্ঘ ভ্রমণের সময় Power Saving Mode বন্ধ রাখুন।",
                    ),
            ),
            OemGuide(
                brand = OemBrand.INFINIX_TECNO,
                riskSummaryEn =
                    "XOS / HiOS uses Phone Master & Power Marathon which can " +
                        "terminate background GPS services.",
                riskSummaryBn =
                    "Infinix/Tecno এর Phone Master ও Power Marathon " +
                        "ব্যাকগ্রাউন্ড অ্যাপ বন্ধ করে দিতে পারে।",
                stepsEn =
                    listOf(
                        "Open Phone Master > Toolbox > Auto-start Management > enable NearBy Alert.",
                        "Open App Info > Battery > select \"Unrestricted\" or \"Don't optimize\".",
                        "Disable Power Marathon / Ultra Power Saving during your trip.",
                        "Lock NearBy Alert in the Recent Apps view.",
                    ),
                stepsBn =
                    listOf(
                        "Phone Master > Auto-start Management থেকে NearBy Alert চালু করুন।",
                        "App Info > Battery থেকে \"Unrestricted\" বা \"Don't optimize\" সিলেক্ট করুন।",
                        "যাত্রার সময় Power Marathon বন্ধ রাখুন এবং Recent Apps এ লক করুন।",
                    ),
            ),
            OemGuide(
                brand = OemBrand.OTHER,
                riskSummaryEn = "Standard Android Doze mode can delay updates unless battery optimization is disabled.",
                riskSummaryBn = "সাধারণ অ্যান্ড্রয়েডে Doze মোড এড়াতে ব্যাটারি অপ্টিমাইজেশন বন্ধ রাখুন।",
                stepsEn =
                    listOf(
                        "Open App Info > Battery > select \"Unrestricted\" / \"Don't optimize\".",
                        "Ensure Location permission is set to \"Allow all the time\".",
                        "Avoid swiping the app out of Recent Apps while tracking is active.",
                    ),
                stepsBn =
                    listOf(
                        "App Info > Battery থেকে \"Unrestricted\" বা \"Don't optimize\" দিন।",
                        "Location permission \"Allow all the time\" সেট করুন।",
                        "ট্র্যাকিং চালু অবস্থায় Recent Apps থেকে অ্যাপটি সরাতে যাবেন না।",
                    ),
            ),
        )

    fun guideFor(
        brand: OemBrand,
        language: AppLanguage,
    ): Pair<String, List<String>> {
        val entry = allGuides.firstOrNull { it.brand == brand } ?: allGuides.last()
        return if (language == AppLanguage.BANGLA) {
            entry.riskSummaryBn to entry.stepsBn
        } else {
            entry.riskSummaryEn to entry.stepsEn
        }
    }
}
