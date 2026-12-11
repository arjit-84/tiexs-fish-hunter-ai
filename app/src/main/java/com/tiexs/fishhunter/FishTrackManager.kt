package com.tiexs.fishhunter

import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight frame-to-frame tracker for detector boxes.
 *
 * Input boxes must come from a reviewed/on-device visual detector. This class
 * assigns stable short-lived IDs and estimates screen-space motion only; it
 * does not infer catch probability or interact with the game.
 */
data class FishDetection(
    val targetClass: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float
) {
    fun isValid(): Boolean =
        targetClass.isNotBlank() &&
            left.isFinite() && top.isFinite() &&
            right.isFinite() && bottom.isFinite() &&
            confidence.isFinite() &&
            confidence in 0f..1f &&
            left >= 0f && top >= 0f &&
            right <= 1f && bottom <= 1f &&
            right > left && bottom > top
}

data class TrackedFish(
    val id: String,
    val targetClass: String,
    val centerX: Float,
    val centerY: Float,
    val velocityX: Float,
    val velocityY: Float,
    val confidence: Float,
    val missedFrames: Int
) {
    fun asCandidate(): VisibleFishCandidate = VisibleFishCandidate(
        id = id,
        targetClass = targetClass,
        centerX = centerX,
        centerY = centerY,
        visible = missedFrames == 0
    )
}

class FishTrackManager(
    private val minimumIou: Float = 0.20f,
    private val maximumMissedFrames: Int = 4,
    private val smoothing: Float = 0.65f
) {
    private data class Track(
        val id: String,
        val targetClass: String,
        var left: Float,
        var top: Float,
        var right: Float,
        var bottom: Float,
        var velocityX: Float = 0f,
        var velocityY: Float = 0f,
        var confidence: Float = 0f,
        var missedFrames: Int = 0
    )

    private val tracks = mutableListOf<Track>()
    private var nextId = 1L

    init {
        require(minimumIou in 0f..1f)
        require(maximumMissedFrames >= 0)
        require(smoothing in 0f..1f)
    }

    @Synchronized
    fun update(detections: List<FishDetection>): List<TrackedFish> {
        val valid = detections.filter { it.isValid() }
        val unmatched = tracks.toMutableSet()
        val matches = mutableListOf<Pair<Track, FishDetection>>()

        // Greedy highest-IoU matching, restricted to the same target class.
        val possible = tracks.flatMap { track ->
            valid.mapNotNull { detection ->
                if (track.targetClass != detection.targetClass) null
                else {
                    val overlap = iou(track, detection)
                    if (overlap >= minimumIou) Triple(track, detection, overlap) else null
                }
            }
        }.sortedByDescending { it.third }

        val usedDetections = mutableSetOf<FishDetection>()
        for ((track, detection, _) in possible) {
            if (track in unmatched && detection !in usedDetections) {
                matches += track to detection
                unmatched.remove(track)
                usedDetections += detection
            }
        }

        for ((track, detection) in matches) {
            val oldX = (track.left + track.right) / 2f
            val oldY = (track.top + track.bottom) / 2f
            val newX = (detection.left + detection.right) / 2f
            val newY = (detection.top + detection.bottom) / 2f
            val rawVx = newX - oldX
            val rawVy = newY - oldY

            track.velocityX = smoothing * rawVx + (1f - smoothing) * track.velocityX
            track.velocityY = smoothing * rawVy + (1f - smoothing) * track.velocityY
            track.left = detection.left
            track.top = detection.top
            track.right = detection.right
            track.bottom = detection.bottom
            track.confidence = detection.confidence
            track.missedFrames = 0
        }

        for (track in unmatched) track.missedFrames += 1
        tracks.removeAll { it.missedFrames > maximumMissedFrames }

        for (detection in valid) {
            if (detection !in usedDetections) {
                tracks += Track(
                    id = "fish-${nextId++}",
                    targetClass = detection.targetClass,
                    left = detection.left,
                    top = detection.top,
                    right = detection.right,
                    bottom = detection.bottom,
                    confidence = detection.confidence
                )
            }
        }

        return tracks.map { track ->
            val centerX = (track.left + track.right) / 2f
            val centerY = (track.top + track.bottom) / 2f
            TrackedFish(
                id = track.id,
                targetClass = track.targetClass,
                centerX = centerX,
                centerY = centerY,
                velocityX = track.velocityX,
                velocityY = track.velocityY,
                confidence = track.confidence,
                missedFrames = track.missedFrames
            )
        }
    }

    /** Short-horizon screen-position estimate; clamp to normalized frame. */
    @Synchronized
    fun predictCenter(trackId: String, framesAhead: Int = 1): Pair<Float, Float>? {
        if (framesAhead < 0) return null
        val track = tracks.firstOrNull { it.id == trackId && it.missedFrames == 0 }
            ?: return null
        val x = (track.left + track.right) / 2f + track.velocityX * framesAhead
        val y = (track.top + track.bottom) / 2f + track.velocityY * framesAhead
        return x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
    }

    @Synchronized
    fun reset() {
        tracks.clear()
        nextId = 1L
    }

    private fun iou(track: Track, detection: FishDetection): Float {
        val intersectionLeft = max(track.left, detection.left)
        val intersectionTop = max(track.top, detection.top)
        val intersectionRight = min(track.right, detection.right)
        val intersectionBottom = min(track.bottom, detection.bottom)
        val intersectionWidth = max(0f, intersectionRight - intersectionLeft)
        val intersectionHeight = max(0f, intersectionBottom - intersectionTop)
        val intersection = intersectionWidth * intersectionHeight
        val trackArea = (track.right - track.left) * (track.bottom - track.top)
        val detectionArea = (detection.right - detection.left) *
            (detection.bottom - detection.top)
        val union = trackArea + detectionArea - intersection
        return if (union > 0f) intersection / union else 0f
    }
}
