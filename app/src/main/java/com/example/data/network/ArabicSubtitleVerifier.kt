package com.example.data.network

enum class ArabicSubtitleStatus {
    VERIFIED,
    NOT_AVAILABLE,
    UNKNOWN
}

enum class ArabicConflictType {
    NO_CONFLICT,
    SAME_SOURCE_CONFLICT,
    DIFFERENT_SOURCE_RESULTS,
    STALE_EVIDENCE,
    IDENTITY_MISMATCH,
    TEMPORARY_PROVIDER_ERROR
}

enum class ArabicStatusTransitionReason {
    VERIFIED_BY_STRONG_POSITIVE_EVIDENCE,
    NOT_AVAILABLE_BY_STRONG_NEGATIVE_EVIDENCE,
    STRONG_CONFLICT,
    INSUFFICIENT_EVIDENCE,
    VERIFICATION_EXPIRED,
    SOURCE_UNREACHABLE
}

data class ArabicVerificationDecision(
    val status: ArabicSubtitleStatus,
    val positiveScore: Double,
    val negativeScore: Double,
    val hasStrongConflict: Boolean,
    val conflictType: ArabicConflictType,
    val reason: ArabicStatusTransitionReason
)

class ArabicSubtitleVerifier(
    private val scorer: ArabicEvidenceScorer =
        ArabicEvidenceScorer()
) {

    companion object {

        private const val VERIFIED_THRESHOLD = 80.0

        private const val NOT_AVAILABLE_THRESHOLD = 80.0
    }

    fun verify(
        evidence: List<ArabicEvidence>,
        now: Long = System.currentTimeMillis()
    ): ArabicVerificationDecision {

        if (evidence.isEmpty()) {

            return ArabicVerificationDecision(
                status = ArabicSubtitleStatus.UNKNOWN,
                positiveScore = 0.0,
                negativeScore = 0.0,
                hasStrongConflict = false,
                conflictType =
                    ArabicConflictType.NO_CONFLICT,
                reason =
                    ArabicStatusTransitionReason
                        .INSUFFICIENT_EVIDENCE
            )
        }

        val scoredEvidence =
            evidence.map { item ->
                scorer.score(
                    evidence = item,
                    now = now
                )
            }

        val validEvidence =
            scoredEvidence.filter {
                it.freshness > 0.0
            }

        if (validEvidence.isEmpty()) {

            return ArabicVerificationDecision(
                status = ArabicSubtitleStatus.UNKNOWN,
                positiveScore = 0.0,
                negativeScore = 0.0,
                hasStrongConflict = false,
                conflictType =
                    ArabicConflictType.STALE_EVIDENCE,
                reason =
                    ArabicStatusTransitionReason
                        .VERIFICATION_EXPIRED
            )
        }

        val positiveScore =
            validEvidence
                .filter { it.evidence.isPositive }
                .maxOfOrNull { it.finalScore }
                ?: 0.0

        val negativeScore =
            validEvidence
                .filter { !it.evidence.isPositive }
                .maxOfOrNull { it.finalScore }
                ?: 0.0

        val hasStrongPositive =
            positiveScore >= VERIFIED_THRESHOLD

        val hasStrongNegative =
            negativeScore >= NOT_AVAILABLE_THRESHOLD

        if (hasStrongPositive && hasStrongNegative) {

            return ArabicVerificationDecision(
                status = ArabicSubtitleStatus.UNKNOWN,
                positiveScore = positiveScore,
                negativeScore = negativeScore,
                hasStrongConflict = true,
                conflictType =
                    ArabicConflictType.SAME_SOURCE_CONFLICT,
                reason =
                    ArabicStatusTransitionReason
                        .STRONG_CONFLICT
            )
        }

        if (hasStrongPositive) {

            return ArabicVerificationDecision(
                status = ArabicSubtitleStatus.VERIFIED,
                positiveScore = positiveScore,
                negativeScore = negativeScore,
                hasStrongConflict = false,
                conflictType =
                    ArabicConflictType.NO_CONFLICT,
                reason =
                    ArabicStatusTransitionReason
                        .VERIFIED_BY_STRONG_POSITIVE_EVIDENCE
            )
        }

        if (hasStrongNegative) {

            return ArabicVerificationDecision(
                status = ArabicSubtitleStatus.NOT_AVAILABLE,
                positiveScore = positiveScore,
                negativeScore = negativeScore,
                hasStrongConflict = false,
                conflictType =
                    ArabicConflictType.NO_CONFLICT,
                reason =
                    ArabicStatusTransitionReason
                        .NOT_AVAILABLE_BY_STRONG_NEGATIVE_EVIDENCE
            )
        }

        return ArabicVerificationDecision(
            status = ArabicSubtitleStatus.UNKNOWN,
            positiveScore = positiveScore,
            negativeScore = negativeScore,
            hasStrongConflict = false,
            conflictType =
                ArabicConflictType.NO_CONFLICT,
            reason =
                ArabicStatusTransitionReason
                    .INSUFFICIENT_EVIDENCE
        )
    }
}
