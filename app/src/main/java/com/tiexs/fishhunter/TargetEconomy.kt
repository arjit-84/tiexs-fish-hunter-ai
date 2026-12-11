package com.tiexs.fishhunter

/**
 * Lightweight arithmetic for demo-only target evaluation.
 *
 * This class does not detect fish or read game values. Callers must supply
 * values that were actually read from the visible screen and mark uncertain
 * observations as null.
 */
data class TargetEconomyInput(
    val rewardCoins: Double?,
    val shotCostCoins: Double?,
    val observedShots: Int?,
    val attributionCertain: Boolean
)

enum class TargetEconomyStatus {
    VALUE_UNKNOWN,
    INSUFFICIENT_EVIDENCE,
    COST_RISING,
    REWARD_ABOVE_OBSERVED_SPEND
}

data class TargetEconomyResult(
    val status: TargetEconomyStatus,
    val observedSpendCoins: Double?,
    val breakEvenShotBudget: Double?,
    val remainingBudgetCoins: Double?,
    val note: String
)

object TargetEconomy {
    /**
     * Fast O(1) calculation. No probability or guaranteed-catch estimate is made.
     */
    fun evaluate(input: TargetEconomyInput): TargetEconomyResult {
        val reward = input.rewardCoins
        val shotCost = input.shotCostCoins
        if (reward == null || shotCost == null ||
            !reward.isFinite() || !shotCost.isFinite() ||
            reward < 0.0 || shotCost <= 0.0
        ) {
            return TargetEconomyResult(
                TargetEconomyStatus.VALUE_UNKNOWN, null, null, null,
                "Nilai hadiah atau biaya tembakan belum terbaca dengan pasti."
            )
        }

        val shots = input.observedShots
        if (!input.attributionCertain || shots == null || shots < 0) {
            return TargetEconomyResult(
                TargetEconomyStatus.INSUFFICIENT_EVIDENCE, null,
                reward / shotCost, null,
                "Hubungan tembakan dengan target belum dapat dipastikan."
            )
        }

        val spend = shots * shotCost
        val remaining = reward - spend
        val status = if (remaining <= reward * 0.25) {
            TargetEconomyStatus.COST_RISING
        } else {
            TargetEconomyStatus.REWARD_ABOVE_OBSERVED_SPEND
        }

        return TargetEconomyResult(
            status = status,
            observedSpendCoins = spend,
            breakEvenShotBudget = reward / shotCost,
            remainingBudgetCoins = remaining,
            note = if (remaining >= 0.0) {
                "Imbalan terlihat masih di atas biaya tembakan yang teramati; hasil tangkapan tidak dijamin."
            } else {
                "Biaya tembakan teramati sudah melampaui nilai imbalan yang terlihat."
            }
        )
    }
}
