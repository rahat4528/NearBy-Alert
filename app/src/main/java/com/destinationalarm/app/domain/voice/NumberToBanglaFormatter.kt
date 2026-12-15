package com.destinationalarm.app.domain.voice

import kotlin.math.roundToInt

/**
 * Pure Kotlin formatter converting metric distances into Bangla Unicode numerals
 * and natural spoken Bangla words (e.g., ১০০, ৫০০, ১ কিলোমিটার, দেড় কিলোমিটার).
 */
object NumberToBanglaFormatter {
    private val BANGLA_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    // Complete 0..99 Bangla cardinal lexicon for natural spoken numbers (e.g. 999 -> নয়শ নিরানব্বই)
    private val BANGLA_0_TO_99 =
        arrayOf(
            "শূন্য", "এক", "দুই", "তিন", "চার",
            "পাঁচ", "ছয়", "সাত", "আট", "নয়",
            "দশ", "এগারো", "বারো", "তেরো", "চৌদ্দ",
            "পনেরো", "ষোলো", "সতেরো", "আঠারো", "উনিশ",
            "বিশ", "একুশ", "বাইশ", "তেইশ", "চব্বিশ",
            "পঁচিশ", "ছাব্বিশ", "সাতাশ", "আঠাশ", "উনত্রিশ",
            "ত্রিশ", "একত্রিশ", "বত্রিশ", "তেত্রিশ", "চৌত্রিশ",
            "পঁয়ত্রিশ", "ছত্রিশ", "সাতত্রিশ", "আটত্রিশ", "উনচল্লিশ",
            "চল্লিশ", "একচল্লিশ", "বিয়াল্লিশ", "তেতাল্লিশ", "চুয়াল্লিশ",
            "পঁয়তাল্লিশ", "ছেচল্লিশ", "সাতচল্লিশ", "আটচল্লিশ", "উনপঞ্চাশ",
            "পঞ্চাশ", "একান্ন", "বাহান্ন", "তিপ্পান্ন", "চুয়ান্ন",
            "পঞ্চান্ন", "ছাপ্পান্ন", "সাতান্ন", "আটান্ন", "উনষাট",
            "ষাট", "একষট্টি", "বাষট্টি", "তেষট্টি", "চৌষট্টি",
            "পঁয়ষট্টি", "ছেষট্টি", "সাতষট্টি", "আটষট্টি", "উনসত্তর",
            "সত্তর", "একাত্তর", "বাহাত্তর", "তিয়াত্তর", "চুয়াত্তর",
            "পঁচাত্তর", "ছিয়াত্তর", "সাতাত্তর", "আটাত্তর", "উনআশি",
            "আশি", "একাশি", "বিরাশি", "তিরাশি", "চুরাশি",
            "পঁচাশি", "ছিয়াশি", "সাতাশি", "আটাশি", "উননব্বই",
            "নব্বই", "একানব্বই", "বিরানব্বই", "তিরানব্বই", "চুরানব্বই",
            "পঁচানব্বই", "ছিয়ানব্বই", "সাতানব্বই", "আটানব্বই", "নিরানব্বই",
        )

    data class FormattedDistance(
        val numeralText: String,
        val spokenWords: String,
    )

    fun toBanglaDigits(number: Int): String = toBanglaDigits(number.toString())

    fun toBanglaDigits(raw: String): String =
        buildString(raw.length) {
            for (ch in raw) {
                if (ch in '0'..'9') {
                    append(BANGLA_DIGITS[ch - '0'])
                } else {
                    append(ch)
                }
            }
        }

    fun integerToBanglaWords(value: Int): String {
        if (value < 0) return "শূন্য"
        if (value < 100) return BANGLA_0_TO_99[value]
        if (value < 1_000) {
            val hundreds = value / 100
            val remainder = value % 100
            val hundredPrefix = "${BANGLA_0_TO_99[hundreds]}শ"
            return if (remainder == 0) {
                hundredPrefix
            } else {
                "$hundredPrefix ${BANGLA_0_TO_99[remainder]}"
            }
        }
        val thousands = value / 1_000
        val remainder = value % 1_000
        val thousandPart =
            if (thousands < 1_000) {
                "${integerToBanglaWords(thousands)} হাজার"
            } else {
                "${toBanglaDigits(thousands)} হাজার"
            }
        return if (remainder == 0) {
            thousandPart
        } else {
            "$thousandPart ${integerToBanglaWords(remainder)}"
        }
    }

    fun formatBanglaDistance(distanceMeters: Double): FormattedDistance {
        val safeMeters = distanceMeters.coerceAtLeast(0.0).roundToInt()
        if (safeMeters < 1_000) {
            return FormattedDistance(
                numeralText = "${toBanglaDigits(safeMeters)} মিটার",
                spokenWords = "${integerToBanglaWords(safeMeters)} মিটার",
            )
        }

        val wholeKm = safeMeters / 1_000
        val remMeters = safeMeters % 1_000
        // Round remainder to nearest 100m for clean spoken/display kilometer increments
        val tenthKm = ((remMeters + 50) / 100).coerceIn(0, 10)
        val adjustedKm = if (tenthKm == 10) wholeKm + 1 else wholeKm
        val adjustedTenths = if (tenthKm == 10) 0 else tenthKm

        if (adjustedTenths == 0) {
            return FormattedDistance(
                numeralText = "${toBanglaDigits(adjustedKm)} কিলোমিটার",
                spokenWords = "${integerToBanglaWords(adjustedKm)} কিলোমিটার",
            )
        }

        if (adjustedKm == 1 && adjustedTenths == 5) {
            return FormattedDistance(
                numeralText = "দেড় কিলোমিটার",
                spokenWords = "দেড় কিলোমিটার",
            )
        }

        if (adjustedKm == 2 && adjustedTenths == 5) {
            return FormattedDistance(
                numeralText = "আড়াই কিলোমিটার",
                spokenWords = "আড়াই কিলোমিটার",
            )
        }

        if (adjustedTenths == 5 && adjustedKm >= 3) {
            val words = "সাড়ে ${integerToBanglaWords(adjustedKm)} কিলোমিটার"
            return FormattedDistance(
                numeralText = "${toBanglaDigits("$adjustedKm.5")} কিলোমিটার",
                spokenWords = words,
            )
        }

        val decimalDisplay = "${toBanglaDigits("$adjustedKm.$adjustedTenths")} কিলোমিটার"
        val decimalSpoken =
            "${integerToBanglaWords(adjustedKm)} দশমিক ${integerToBanglaWords(adjustedTenths)} কিলোমিটার"
        return FormattedDistance(
            numeralText = decimalDisplay,
            spokenWords = decimalSpoken,
        )
    }

    fun formatEnglishDistance(distanceMeters: Double): String {
        val safeMeters = distanceMeters.coerceAtLeast(0.0).roundToInt()
        if (safeMeters < 1_000) {
            return if (safeMeters == 1) "1 meter" else "$safeMeters meters"
        }
        val roundedTenths = ((safeMeters + 50) / 100)
        val wholeKm = roundedTenths / 10
        val tenths = roundedTenths % 10
        return if (tenths == 0) {
            if (wholeKm == 1) "1 kilometer" else "$wholeKm kilometers"
        } else {
            "$wholeKm.$tenths kilometers"
        }
    }
}
