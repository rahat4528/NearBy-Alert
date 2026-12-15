package com.destinationalarm.app.domain.voice

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NumberToBanglaFormatterTest {
    @Test
    fun `formats key Bangla edge cases 10, 100, 500, 999, 1000, 1500, 2500`() {
        val m10 = NumberToBanglaFormatter.formatBanglaDistance(10.0)
        assertThat(m10.numeralText).isEqualTo("১০ মিটার")
        assertThat(m10.spokenWords).isEqualTo("দশ মিটার")

        val m100 = NumberToBanglaFormatter.formatBanglaDistance(100.0)
        assertThat(m100.numeralText).isEqualTo("১০০ মিটার")
        assertThat(m100.spokenWords).isEqualTo("একশ মিটার")

        val m500 = NumberToBanglaFormatter.formatBanglaDistance(500.0)
        assertThat(m500.numeralText).isEqualTo("৫০০ মিটার")
        assertThat(m500.spokenWords).isEqualTo("পাঁচশ মিটার")

        val m999 = NumberToBanglaFormatter.formatBanglaDistance(999.0)
        assertThat(m999.numeralText).isEqualTo("৯৯৯ মিটার")
        assertThat(m999.spokenWords).isEqualTo("নয়শ নিরানব্বই মিটার")

        val km1 = NumberToBanglaFormatter.formatBanglaDistance(1000.0)
        assertThat(km1.numeralText).isEqualTo("১ কিলোমিটার")
        assertThat(km1.spokenWords).isEqualTo("এক কিলোমিটার")

        val km1Half = NumberToBanglaFormatter.formatBanglaDistance(1500.0)
        assertThat(km1Half.numeralText).isEqualTo("দেড় কিলোমিটার")
        assertThat(km1Half.spokenWords).isEqualTo("দেড় কিলোমিটার")

        val km2Half = NumberToBanglaFormatter.formatBanglaDistance(2500.0)
        assertThat(km2Half.numeralText).isEqualTo("আড়াই কিলোমিটার")
        assertThat(km2Half.spokenWords).isEqualTo("আড়াই কিলোমিটার")
    }

    @Test
    fun `handles zero, rounding up to 1 km, and multi-kilometer decimals safely`() {
        assertThat(NumberToBanglaFormatter.formatBanglaDistance(-5.0).numeralText).isEqualTo("০ মিটার")
        assertThat(NumberToBanglaFormatter.formatBanglaDistance(1980.0).spokenWords).isEqualTo("দুই কিলোমিটার")
        assertThat(NumberToBanglaFormatter.formatBanglaDistance(3500.0).spokenWords).isEqualTo("সাড়ে তিন কিলোমিটার")
        assertThat(NumberToBanglaFormatter.formatBanglaDistance(4200.0).spokenWords)
            .isEqualTo("চার দশমিক দুই কিলোমিটার")
    }

    @Test
    fun `formats English distances cleanly`() {
        assertThat(NumberToBanglaFormatter.formatEnglishDistance(1.0)).isEqualTo("1 meter")
        assertThat(NumberToBanglaFormatter.formatEnglishDistance(100.0)).isEqualTo("100 meters")
        assertThat(NumberToBanglaFormatter.formatEnglishDistance(1000.0)).isEqualTo("1 kilometer")
        assertThat(NumberToBanglaFormatter.formatEnglishDistance(2000.0)).isEqualTo("2 kilometers")
        assertThat(NumberToBanglaFormatter.formatEnglishDistance(1500.0)).isEqualTo("1.5 kilometers")
        assertThat(NumberToBanglaFormatter.formatEnglishDistance(2500.0)).isEqualTo("2.5 kilometers")
    }

    @Test
    fun `converts integers, negatives, and mixed digit strings into Bangla words and numerals`() {
        assertThat(NumberToBanglaFormatter.integerToBanglaWords(-3)).isEqualTo("শূন্য")
        assertThat(NumberToBanglaFormatter.integerToBanglaWords(200)).isEqualTo("দুইশ")
        assertThat(NumberToBanglaFormatter.integerToBanglaWords(1_000)).isEqualTo("এক হাজার")
        assertThat(NumberToBanglaFormatter.integerToBanglaWords(2_350)).isEqualTo("দুই হাজার তিনশ পঞ্চাশ")
        assertThat(NumberToBanglaFormatter.integerToBanglaWords(1_200_000)).contains("হাজার")
        assertThat(NumberToBanglaFormatter.toBanglaDigits(405)).isEqualTo("৪০৫")
        assertThat(NumberToBanglaFormatter.toBanglaDigits("12.5 km")).isEqualTo("১২.৫ km")
    }
}
