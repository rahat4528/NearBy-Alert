package com.destinationalarm.app.domain.help

import com.destinationalarm.app.domain.model.AppLanguage
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OemReliabilityGuideTest {

    @Test
    fun `detectBrand identifies common Bangladeshi phone manufacturers`() {
        assertThat(OemReliabilityGuide.detectBrand("Xiaomi", "Redmi"))
            .isEqualTo(OemBrand.XIAOMI)
        assertThat(OemReliabilityGuide.detectBrand("POCO", "poco"))
            .isEqualTo(OemBrand.XIAOMI)
        assertThat(OemReliabilityGuide.detectBrand("OPPO"))
            .isEqualTo(OemBrand.OPPO)
        assertThat(OemReliabilityGuide.detectBrand("vivo"))
            .isEqualTo(OemBrand.VIVO)
        assertThat(OemReliabilityGuide.detectBrand("realme"))
            .isEqualTo(OemBrand.REALME)
        assertThat(OemReliabilityGuide.detectBrand("samsung"))
            .isEqualTo(OemBrand.SAMSUNG)
        assertThat(OemReliabilityGuide.detectBrand("INFINIX MOBILITY LIMITED"))
            .isEqualTo(OemBrand.INFINIX_TECNO)
        assertThat(OemReliabilityGuide.detectBrand("TECNO"))
            .isEqualTo(OemBrand.INFINIX_TECNO)
        assertThat(OemReliabilityGuide.detectBrand("Google", "Pixel"))
            .isEqualTo(OemBrand.OTHER)
    }

    @Test
    fun `every OEM brand provides non-empty English and Bangla steps`() {
        OemBrand.entries.forEach { brand ->
            val (enSummary, enSteps) = OemReliabilityGuide.guideFor(brand, AppLanguage.ENGLISH)
            val (bnSummary, bnSteps) = OemReliabilityGuide.guideFor(brand, AppLanguage.BANGLA)

            assertThat(enSummary).isNotEmpty()
            assertThat(enSteps).isNotEmpty()
            assertThat(bnSummary).isNotEmpty()
            assertThat(bnSteps).isNotEmpty()
        }
    }
}
