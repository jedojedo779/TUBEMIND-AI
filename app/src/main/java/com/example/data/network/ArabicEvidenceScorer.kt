package com.example.data.network

import kotlin.math.max

enum class ArabicEvidenceType {
    API_CAPTION_TRACK,
    SUBTITLE_FILE_METADATA,
    OFFICIAL_PROVIDER_INFO,
    API_NO_ARABIC_TRACK,
    PROVIDER_NO_ARABIC,
    SOURCE_UNREACHABLE,
    INSUFFICIENT_EVIDENCE
}

data class ArabicEvidence(
    val type: ArabicEvidenceType,
    val isPositive: Boolean,
    val baseWeight: Int,
    val sourceMatch: Double,
    val checkedAt: Long,
    val expiresAt: Long,
    val sourceId: String,
    val evidenceId: String? = null,
    val languageCode: String? = null
)

data class EvidenceScore(
    val evidence: ArabicEvidence,
    val freshness: Double,
    val finalScore: Double
)

class ArabicEvidenceScorer {

    fun score(
        evidence: ArabicEvidence,
        now: Long = System.currentTimeMillis()
    ): EvidenceScore {

        val freshness =
            calculateFreshness(
                checkedAt = evidence.checkedAt,
                expiresAt = evidence.expiresAt,
                now = now
            )

        val finalScore =
            evidence.baseWeight *
                evidence.sourceMatch *
                freshness

        return EvidenceScore(
            evidence = evidence,
            freshness = freshness,
            finalScore = finalScore
        )
    }

    private fun calculateFreshness(
        checkedAt: Long,
        expiresAt: Long,
        now: Long
    ): Double {

        if (now < checkedAt) {
            return 1.0
        }

        if (expiresAt <= checkedAt) {
            return 0.0
        }

        if (now >= expiresAt) {
            return 0.0
        }

        val totalLifetime =
            expiresAt - checkedAt

        val remainingLifetime =
            expiresAt - now

        return max(
            0.0,
            remainingLifetime.toDouble() /
                totalLifetime.toDouble()
        )
    }

    fun calculateBaseWeight(
        type: ArabicEvidenceType
    ): Int {

        return when (type) {

            ArabicEvidenceType.API_CAPTION_TRACK ->
                100

            ArabicEvidenceType.SUBTITLE_FILE_METADATA ->
                90

            ArabicEvidenceType.OFFICIAL_PROVIDER_INFO ->
                75

            ArabicEvidenceType.API_NO_ARABIC_TRACK ->
                80

            ArabicEvidenceType.PROVIDER_NO_ARABIC ->
                75

            ArabicEvidenceType.SOURCE_UNREACHABLE ->
                0

            ArabicEvidenceType.INSUFFICIENT_EVIDENCE ->
                0
        }
    }

    fun calculateSourceMatch(
        exactSourceMatch: Boolean,
        exactVideoMatch: Boolean,
        exactEpisodeMatch: Boolean
    ): Double {

        if (exactSourceMatch && exactVideoMatch) {
            return 1.0
        }

        if (exactSourceMatch && exactEpisodeMatch) {
            return 0.9
        }

        if (exactEpisodeMatch) {
            return 0.7
        }

        if (exactSourceMatch) {
            return 0.6
        }

        return 0.1
    }
}
