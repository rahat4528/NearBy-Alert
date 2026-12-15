package com.destinationalarm.app.domain.community

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StopDeduplicatorTest {
    private val deduplicator = StopDeduplicator()

    private val existingStops =
        listOf(
            CommunityStop(
                id = "stop-1",
                nameBn = "ফার্মগেট বাস স্ট্যান্ড",
                nameEn = "Farmgate Bus Stand",
                latitude = 23.7561,
                longitude = 90.3872,
                status = CommunityStopStatus.APPROVED,
            ),
            CommunityStop(
                id = "stop-2",
                nameBn = "গোপন স্টপ",
                nameEn = "Hidden Stop",
                latitude = 23.7562,
                longitude = 90.3873,
                status = CommunityStopStatus.HIDDEN,
            ),
        )

    @Test
    fun `rejects similar English stop name within 150m`() {
        val result =
            deduplicator.checkDuplicate(
                candidateNameBn = "অন্য নাম",
                candidateNameEn = "Farm Gate Stoppage",
                // ~33 m away from stop-1
                candidateLat = 23.7564,
                candidateLng = 90.3872,
                existingStops = existingStops,
            )

        assertThat(result.isDuplicate).isTrue()
        assertThat(result.conflictingStop?.id).isEqualTo("stop-1")
        assertThat(result.nameSimilarity).isAtLeast(0.55)
    }

    @Test
    fun `rejects matching Bangla name even when English transliteration differs`() {
        val result =
            deduplicator.checkDuplicate(
                candidateNameBn = "ফার্মগেট বাস",
                candidateNameEn = "Tejgaon College Gate",
                // ~55 m away from stop-1
                candidateLat = 23.7566,
                candidateLng = 90.3872,
                existingStops = existingStops,
            )

        assertThat(result.isDuplicate).isTrue()
        assertThat(result.conflictingStop?.id).isEqualTo("stop-1")
    }

    @Test
    fun `allows distinct stop name even when close to an existing stop`() {
        val result =
            deduplicator.checkDuplicate(
                candidateNameBn = "কামাল আতাতুর্ক এভিনিউ",
                candidateNameEn = "Kazi Nazrul Islam Ave",
                candidateLat = 23.7563,
                candidateLng = 90.3873,
                existingStops = existingStops,
            )

        assertThat(result.isDuplicate).isFalse()
        assertThat(result.conflictingStop).isNull()
    }

    @Test
    fun `allows same stop name beyond 150m radius and ignores hidden stops`() {
        val farResult =
            deduplicator.checkDuplicate(
                candidateNameBn = "ফার্মগেট বাস স্ট্যান্ড",
                candidateNameEn = "Farmgate Bus Stand",
                // ~430 m north
                candidateLat = 23.7600,
                candidateLng = 90.3872,
                existingStops = existingStops,
            )
        assertThat(farResult.isDuplicate).isFalse()

        val hiddenMatch =
            deduplicator.checkDuplicate(
                candidateNameBn = "গোপন স্টপ",
                candidateNameEn = "Hidden Stop",
                candidateLat = 23.7562,
                candidateLng = 90.3873,
                existingStops = existingStops,
            )
        assertThat(hiddenMatch.isDuplicate).isFalse()
    }
}
