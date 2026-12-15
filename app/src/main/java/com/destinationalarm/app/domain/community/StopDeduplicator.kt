package com.destinationalarm.app.domain.community

import com.destinationalarm.app.domain.util.DistanceCalculator
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin client-side duplicate detector matching the Supabase SQL trigger:
 * rejects suggestions within [radiusMeters] of an existing non-hidden stop whose
 * Bangla or English name meets [similarityThreshold].
 */
class StopDeduplicator(
    private val radiusMeters: Double = DEFAULT_DUPLICATE_RADIUS_METERS,
    private val similarityThreshold: Double = DEFAULT_SIMILARITY_THRESHOLD,
) {
    fun checkDuplicate(
        candidateNameBn: String,
        candidateNameEn: String,
        candidateLat: Double,
        candidateLng: Double,
        existingStops: List<CommunityStop>,
    ): DuplicateCheckResult {
        var bestConflict: CommunityStop? = null
        var bestSimilarity = 0.0
        var bestDistance = Double.MAX_VALUE

        for (existing in existingStops) {
            if (existing.status == CommunityStopStatus.HIDDEN) continue

            val dist =
                DistanceCalculator.haversineDistanceMeters(
                    candidateLat,
                    candidateLng,
                    existing.latitude,
                    existing.longitude,
                )
            if (dist > radiusMeters) continue

            val enSim = computeNameSimilarity(candidateNameEn, existing.nameEn)
            val bnSim = computeNameSimilarity(candidateNameBn, existing.nameBn)
            val similarity = max(enSim, bnSim)

            if (similarity >= similarityThreshold && similarity > bestSimilarity) {
                bestSimilarity = similarity
                bestConflict = existing
                bestDistance = dist
            }
        }

        return if (bestConflict != null) {
            DuplicateCheckResult(
                isDuplicate = true,
                conflictingStop = bestConflict,
                distanceMeters = bestDistance,
                nameSimilarity = bestSimilarity,
            )
        } else {
            DuplicateCheckResult(isDuplicate = false)
        }
    }

    companion object {
        const val DEFAULT_DUPLICATE_RADIUS_METERS = 150.0
        const val DEFAULT_SIMILARITY_THRESHOLD = 0.55

        private val NOISE_WORDS =
            setOf(
                "bus",
                "stand",
                "stop",
                "stoppage",
                "station",
                "terminal",
                "counter",
                "mor",
                "more",
                "circle",
                "বাস",
                "স্ট্যান্ড",
                "স্টপ",
                "টার্মিনাল",
                "কাউন্টার",
                "মোড়",
                "মোড়",
            )

        fun normalizeStopName(raw: String): String {
            val cleaned =
                raw.trim()
                    .lowercase()
                    .replace(Regex("[^\\p{L}\\p{Nd}\\s]"), " ")
            val tokens =
                cleaned
                    .split(Regex("\\s+"))
                    .filter { it.isNotBlank() && it !in NOISE_WORDS }
            return if (tokens.isNotEmpty()) {
                tokens.joinToString(" ")
            } else {
                cleaned.replace(Regex("\\s+"), " ").trim()
            }
        }

        fun computeNameSimilarity(
            first: String,
            second: String,
        ): Double {
            val a = normalizeStopName(first)
            val b = normalizeStopName(second)
            if (a.isBlank() || b.isBlank()) return 0.0
            if (a == b) return 1.0
            if (a.contains(b) || b.contains(a)) {
                val shorter = min(a.length, b.length).toDouble()
                val longer = max(a.length, b.length).toDouble()
                return (0.75 + 0.25 * (shorter / longer)).coerceIn(0.0, 1.0)
            }

            val editRatio = normalizedLevenshteinSimilarity(a, b)
            val tokenRatio = tokenJaccardSimilarity(a, b)
            return max(editRatio, tokenRatio)
        }

        private fun tokenJaccardSimilarity(
            a: String,
            b: String,
        ): Double {
            val tokensA = a.split(" ").filter { it.isNotBlank() }.toSet()
            val tokensB = b.split(" ").filter { it.isNotBlank() }.toSet()
            if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
            val intersection = tokensA.intersect(tokensB).size.toDouble()
            val union = tokensA.union(tokensB).size.toDouble()
            return if (union == 0.0) 0.0 else intersection / union
        }

        private fun normalizedLevenshteinSimilarity(
            a: String,
            b: String,
        ): Double {
            val maxLen = max(a.length, b.length)
            if (maxLen == 0) return 1.0
            val prev = IntArray(b.length + 1) { it }
            val curr = IntArray(b.length + 1)
            for (i in 1..a.length) {
                curr[0] = i
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
                }
                curr.copyInto(prev)
            }
            return 1.0 - (prev[b.length].toDouble() / maxLen.toDouble())
        }
    }
}
