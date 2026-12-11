package com.tiexs.fishhunter

/**
 * Boundary for a real on-device detector (for example, a reviewed YOLO
 * TFLite model). Implementations must return normalized frame coordinates.
 *
 * This interface deliberately has no fake/default detector: until a trained
 * model is installed, callers must report detector unavailable rather than
 * treating an empty result as proof that no targets exist.
 */
interface FishDetector {
    val isReady: Boolean
    fun detect(frame: android.graphics.Bitmap): List<FishDetection>
}

/** Explicit state shown by the app while detector/model integration is pending. */
enum class FishDetectorState {
    MODEL_MISSING,
    READY,
    ERROR
}

/**
 * Validates detector output before it enters the tracking pipeline.
 * A detector exception is surfaced as ERROR; it is never converted into
 * a successful "no fish" result.
 */
class FishDetectionRunner(
    private val detector: FishDetector,
    private val pipeline: FishTargetPipeline
) {
    @Volatile
    var state: FishDetectorState = if (detector.isReady) {
        FishDetectorState.READY
    } else {
        FishDetectorState.MODEL_MISSING
    }
        private set

    fun analyze(frame: android.graphics.Bitmap): FishTargetFrameResult? {
        if (!detector.isReady) {
            state = FishDetectorState.MODEL_MISSING
            return null
        }

        return try {
            val detections = detector.detect(frame).filter { it.isValid() }
            state = FishDetectorState.READY
            pipeline.processFrame(detections)
        } catch (error: Exception) {
            state = FishDetectorState.ERROR
            null
        }
    }
}
