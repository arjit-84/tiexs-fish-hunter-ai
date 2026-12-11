package com.tiexs.fishhunter

/**
 * Safe target guidance for the visible-screen assistant.
 *
 * AUTO chooses an observed candidate using measured DEMO economy profiles.
 * MANUAL follows the candidate selected by the operator.
 *
 * The result is guidance data only: this class does not rotate a game cannon,
 * inject touch events, fire, or interact with a game client.
 */
enum class HunterMode {
    AUTO,
    MANUAL
}

data class VisibleFishCandidate(
    val id: String,
    val targetClass: String,
    /** Normalized center coordinate in the captured game frame (0.0..1.0). */
    val centerX: Float,
    /** Normalized center coordinate in the captured game frame (0.0..1.0). */
    val centerY: Float,
    val visible: Boolean = true
)

data class AimGuidance(
    val mode: HunterMode,
    val targetId: String?,
    val targetClass: String?,
    val aimX: Float?,
    val aimY: Float?,
    val estimatedNetCoinsPerSecond: Double?,
    val message: String
)

object TargetModeEngine {

    /**
     * AUTO: choose the most economical eligible target class from observed
     * session profiles, then point to a visible candidate of that class.
     *
     * MANUAL: use the candidate ID explicitly selected by the operator.
     * Manual guidance does not override the operator's choice.
     */
    fun guide(
        mode: HunterMode,
        candidates: List<VisibleFishCandidate>,
        economyProfiles: List<TargetEconomyProfile>,
        manualTargetId: String? = null
    ): AimGuidance {
        val visible = candidates.filter {
            it.visible &&
                it.id.isNotBlank() &&
                it.centerX.isFinite() &&
                it.centerY.isFinite() &&
                it.centerX in 0f..1f &&
                it.centerY in 0f..1f
        }

        if (mode == HunterMode.MANUAL) {
            val chosen = visible.firstOrNull { it.id == manualTargetId }
                ?: return AimGuidance(
                    mode, null, null, null, null, null,
                    "Pilih target yang terlihat di layar. TIEX hanya memberi panduan arah."
                )
            return AimGuidance(
                mode = mode,
                targetId = chosen.id,
                targetClass = chosen.targetClass,
                aimX = chosen.centerX,
                aimY = chosen.centerY,
                estimatedNetCoinsPerSecond = null,
                message = "Target manual dipilih operator. Arahkan meriam ke titik sasaran dan lakukan tembakan sendiri."
            )
        }

        val decision = EconomicTargetSelector.choose(economyProfiles)
        val bestClass = decision.targetClass
            ?: return AimGuidance(
                mode, null, null, null, null, null,
                "Belum ada bukti ekonomi DEMO yang cukup. AUTO belum merekomendasikan target."
            )

        val chosen = visible
            .filter { it.targetClass == bestClass }
            .minByOrNull { distanceFromFrameCenter(it.centerX, it.centerY) }
            ?: return AimGuidance(
                mode, null, bestClass, null, null,
                decision.expectedNetCoinsPerSecond,
                "Kelas target paling ekonomis terukur adalah $bestClass, tetapi belum terlihat pada frame ini."
            )

        return AimGuidance(
            mode = mode,
            targetId = chosen.id,
            targetClass = chosen.targetClass,
            aimX = chosen.centerX,
            aimY = chosen.centerY,
            estimatedNetCoinsPerSecond = decision.expectedNetCoinsPerSecond,
            message = "Rekomendasi AUTO berdasarkan hasil DEMO teramati. Titik sasaran ditampilkan sebagai panduan; operator tetap menembak sendiri."
        )
    }

    private fun distanceFromFrameCenter(x: Float, y: Float): Double {
        val dx = x - 0.5
        val dy = y - 0.5
        return dx * dx + dy * dy
    }
}
