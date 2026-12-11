package com.destinationalarm.app.ui.i18n

import com.destinationalarm.app.domain.model.AppLanguage
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppStringsTest {

    @Test
    fun `English and Bangla string bundles are complete and distinct`() {
        val en = AppStringsProvider.forLanguage(AppLanguage.ENGLISH)
        val bn = AppStringsProvider.forLanguage(AppLanguage.BANGLA)

        assertThat(en.setDestination).isEqualTo("Set Destination")
        assertThat(bn.setDestination).isNotEmpty()
        assertThat(bn.setDestination).isNotEqualTo(en.setDestination)
        assertThat(bn.stopAlarmBtn).isNotEmpty()
        assertThat(bn.snoozeBtn).isNotEmpty()
    }
}
