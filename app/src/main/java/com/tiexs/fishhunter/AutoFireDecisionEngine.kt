package com.tiexs.fishhunter

/**
 * Offline AUTO FIRE decision logic for TIEX Fish Lab only.
 * Emits simulated decisions; it has no Android input, accessibility,
 * overlay-touch, game-client, or real firing integration.
 */
enum class AutoFireStatus {
    SIMULATED_FIRE,
    WAITING_FOR_STABLE_TARGET,
    WAITING_FOR_COOLDOWN,
    BLOCKED_NOT_DEMO,
    BLOCKED_DETECTOR_NOT_READY,
    BLOCKED_LOW_CONFIDENCE,
    BLOCKED_BUDGET_LIMIT,
    BLOCKED_INVALID_INPUT
}

data class AutoFireInput(
    val demoSessionActive: Boolean,
    val simulationEnabled: Boolean,
    val detectorReady: Boolean,
    val targetId: String?,
    val confidence: Float,
    val stableFrames: Int,
    val cooldownReady: Boolean,
    val shotsUsed: Int,
    val shotBudget: Int
)

data class AutoFireDecision(
    val status: AutoFireStatus,
    val targetId: String?,
    val simulatedShotNumber: Int?,
    val message: String
)

object AutoFireDecisionEngine {
    private const val MIN_CONFIDENCE = 0.80f
    private const val MIN_STABLE_FRAMES = 4

    /** A simulated shot is possible only in an explicitly enabled offline demo. */
    fun evaluate(input: AutoFireInput): AutoFireDecision {
        if (!input.demoSessionActive || !input.simulationEnabled) {
            return blocked(AutoFireStatus.BLOCKED_NOT_DEMO,
                "AUTO FIRE diblokir: aktifkan simulasi offline TIEX Fish Lab.")
        }
        if (!input.detectorReady) {
            return blocked(AutoFireStatus.BLOCKED_DETECTOR_NOT_READY,
                "Menunggu model deteksi ikan yang siap.")
        }
        if (input.targetId.isNullOrBlank() || input.stableFrames < 0 ||
            !input.confidence.isFinite() || input.confidence !in 0f..1f ||
            input.shotsUsed < 0 || input.shotBudget < 0) {
            return blocked(AutoFireStatus.BLOCKED_INVALID_INPUT,
                "Data target atau anggaran simulasi tidak valid.")
        }
        if (input.confidence < MIN_CONFIDENCE) {
            return blocked(AutoFireStatus.BLOCKED_LOW_CONFIDENCE,
                "Tahan tembakan simulasi: keyakinan deteksi belum mencapai 80%.")
        }
        if (input.stableFrames < MIN_STABLE_FRAMES) {
            return blocked(AutoFireStatus.WAITING_FOR_STABLE_TARGET,
                "Menunggu target stabil selama minimal 4 frame.")
        }
        if (!input.cooldownReady) {
            return blocked(AutoFireStatus.WAITING_FOR_COOLDOWN,
                "Menunggu jeda antar-tembakan simulasi.")
        }
        if (input.shotsUsed >= input.shotBudget) {
            return blocked(AutoFireStatus.BLOCKED_BUDGET_LIMIT,
                "Batas tembakan simulasi tercapai. Evaluasi biaya sebelum melanjutkan.")
        }

        val nextShot = input.shotsUsed + 1
        return AutoFireDecision(
            status = AutoFireStatus.SIMULATED_FIRE,
            targetId = input.targetId,
            simulatedShotNumber = nextShot,
            message = "TEMBAKAN SIMULASI #$nextShot pada ${input.targetId}. Tidak ada sentuhan atau tembakan pada game."
        )
    }

    private fun blocked(status: AutoFireStatus, message: String) =
        AutoFireDecision(status, null, null, message)
}
