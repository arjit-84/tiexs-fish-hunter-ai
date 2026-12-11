package com.tiexs.fishhunter

/**
 * Pure-Kotlin bridge from detector output to tracking and target guidance.
 *
 * The caller supplies detections from a reviewed on-device detector and
 * economy profiles collected from DEMO observations. No screen capture,
 * touch injection, firing, or game-client access happens here.
 */
data class FishTargetFrameResult(
    val tracks: List<TrackedFish>,
    val guidance: AimGuidance
)

class FishTargetPipeline(
    private val tracker: FishTrackManager = FishTrackManager()
) {
    private var economyProfiles: List<TargetEconomyProfile> = emptyList()
    private var mode: HunterMode = HunterMode.AUTO
    private var manualTargetId: String? = null

    @Synchronized
    fun setMode(newMode: HunterMode) {
        mode = newMode
        if (newMode == HunterMode.AUTO) manualTargetId = null
    }

    @Synchronized
    fun setEconomyProfiles(profiles: List<TargetEconomyProfile>) {
        // Copy caller-owned data so later mutations cannot change a decision.
        economyProfiles = profiles.toList()
    }

    @Synchronized
    fun selectManualTarget(trackId: String?) {
        manualTargetId = trackId?.takeIf { it.isNotBlank() }
    }

    /**
     * Process one detector frame. Empty detections age existing tracks;
     * invalid boxes are discarded by FishTrackManager.
     */
    @Synchronized
    fun processFrame(detections: List<FishDetection>): FishTargetFrameResult {
        val tracks = tracker.update(detections)
        val guidance = TargetModeEngine.guide(
            mode = mode,
            candidates = tracks.map { it.asCandidate() },
            economyProfiles = economyProfiles,
            manualTargetId = manualTargetId
        )
        return FishTargetFrameResult(
            tracks = tracks.toList(),
            guidance = guidance
        )
    }

    @Synchronized
    fun reset() {
        tracker.reset()
        manualTargetId = null
    }
}
