package com.tiexs.fishhunter

/**
 * Evidence-based target ranking for the user's own DEMO observations.
 *
 * This selector never reads hidden game/server state and never estimates a
 * catch rate from fish colour, size, or animation. The caller must provide
 * measured demo-session outcomes for each target class.
 */
data class TargetEconomyProfile(
    val targetClass: String,
    val rewardCoins: Double,
    val shotCostCoins: Double,
    val attempts: Int,
    val catches: Int,
    val elapsedSeconds: Double
)

data class TargetEconomyDecision(
    val targetClass: String?,
    val expectedNetCoinsPerCatch: Double?,
    val expectedNetCoinsPerSecond: Double?,
    val confidence: Double,
    val reason: String
)

object EconomicTargetSelector {
    // Require enough observed attempts before ranking a target class.
    private const val MIN_ATTEMPTS = 5
    private const val MIN_CATCHES = 1

    /**
     * Ranks only profiles with valid, observed DEMO evidence.
     *
     * Average shots per successful catch is used as the cost estimate.
     * A small Laplace-smoothed success rate is reported as confidence context,
     * not as a promise that the next target will be caught.
     */
    fun choose(profiles: List<TargetEconomyProfile>): TargetEconomyDecision {
        val eligible = profiles.mapNotNull { profile ->
            if (profile.targetClass.isBlank() ||
                !profile.rewardCoins.isFinite() || profile.rewardCoins <= 0.0 ||
                !profile.shotCostCoins.isFinite() || profile.shotCostCoins <= 0.0 ||
                profile.attempts < MIN_ATTEMPTS ||
                profile.catches < MIN_CATCHES ||
                profile.catches > profile.attempts ||
                !profile.elapsedSeconds.isFinite() || profile.elapsedSeconds <= 0.0
            ) return@mapNotNull null

            val averageShotsPerCatch = profile.attempts.toDouble() / profile.catches
            val netPerCatch = profile.rewardCoins -
                (averageShotsPerCatch * profile.shotCostCoins)
            val netPerSecond = netPerCatch /
                (profile.elapsedSeconds / profile.catches)
            val observedSuccessRate =
                (profile.catches + 1.0) / (profile.attempts + 2.0)

            RankedTarget(profile, netPerCatch, netPerSecond, observedSuccessRate)
        }.filter { it.netPerCatch > 0.0 && it.netPerSecond > 0.0 }

        val best = eligible.maxByOrNull { it.netPerSecond }
            ?: return TargetEconomyDecision(
                targetClass = null,
                expectedNetCoinsPerCatch = null,
                expectedNetCoinsPerSecond = null,
                confidence = 0.0,
                reason = "Belum ada target dengan bukti DEMO cukup dan estimasi hasil bersih positif. Jangan menembak otomatis."
            )

        return TargetEconomyDecision(
            targetClass = best.profile.targetClass,
            expectedNetCoinsPerCatch = best.netPerCatch,
            expectedNetCoinsPerSecond = best.netPerSecond,
            confidence = best.observedSuccessRate,
            reason = "Dipilih dari hasil DEMO teramati: estimasi hasil bersih per detik tertinggi. Bukan jaminan tangkapan berikutnya."
        )
    }

    private data class RankedTarget(
        val profile: TargetEconomyProfile,
        val netPerCatch: Double,
        val netPerSecond: Double,
        val observedSuccessRate: Double
    )
}
