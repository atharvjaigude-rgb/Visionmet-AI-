package com.example.vision

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.model.DetectedObstacle
import com.example.model.ObstacleCategory
import com.example.model.VisionSettings
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabel
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min

data class FrameAnalysisResult(
    val obstacles: List<DetectedObstacle>,
    val frameWidth: Int,
    val frameHeight: Int,
    val inferenceTimeMs: Long
)

class ObstacleAnalyzer(
    private val settingsProvider: () -> VisionSettings,
    private val onResult: (FrameAnalysisResult) -> Unit
) : ImageAnalysis.Analyzer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val isBusy = AtomicBoolean(false)

    private val objectDetector: ObjectDetector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
    )

    private val imageLabeler: ImageLabeler = ImageLabeling.getClient(
        ImageLabelerOptions.Builder()
            .setConfidenceThreshold(0.45f)
            .build()
    )

    override fun analyze(imageProxy: ImageProxy) {
        if (!isBusy.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val startMs = SystemClock.elapsedRealtime()
        val rotationDegrees = imageProxy.imageInfo.rotationDegrees

        val rawBitmap = try {
            imageProxy.toBitmap()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to convert ImageProxy to Bitmap", e)
            imageProxy.close()
            isBusy.set(false)
            return
        } finally {
            // Safe to close immediately after toBitmap() completes
            imageProxy.close()
        }

        val uprightBitmap = rotateBitmapIfNeeded(rawBitmap, rotationDegrees)
        if (uprightBitmap !== rawBitmap) {
            rawBitmap.recycle()
        }

        scope.launch {
            try {
                val frameW = uprightBitmap.width.coerceAtLeast(1)
                val frameH = uprightBitmap.height.coerceAtLeast(1)
                val settings = settingsProvider()
                val thresholdRatio = (settings.thresholdPercent / 100f).coerceIn(0.04f, 0.50f)

                val inputImage = InputImage.fromBitmap(uprightBitmap, 0)
                val rawObjects = objectDetector.process(inputImage).awaitResult()

                val detectedList = mutableListOf<DetectedObstacle>()

                for ((index, obj) in rawObjects.withIndex()) {
                    val box = clampRect(obj.boundingBox, frameW, frameH)
                    if (box.width() < 24 || box.height() < 24) continue

                    val crop = Bitmap.createBitmap(
                        uprightBitmap,
                        box.left,
                        box.top,
                        box.width(),
                        box.height()
                    )
                    val cropLabels = try {
                        imageLabeler.process(InputImage.fromBitmap(crop, 0)).awaitResult()
                    } finally {
                        crop.recycle()
                    }

                    val classification = classifyObstacle(obj, cropLabels)
                    val boxArea = (box.width().toFloat() * box.height().toFloat())
                    val frameArea = (frameW.toFloat() * frameH.toFloat())
                    val areaCoverage = (boxArea / frameArea).coerceIn(0f, 1f)
                    val heightCoverage = (box.height().toFloat() / frameH.toFloat()).coerceIn(0f, 1f)
                    val effectiveCoverage = max(areaCoverage, heightCoverage * 0.45f)

                    val inDanger = effectiveCoverage >= thresholdRatio
                    val enabled = settings.isCategoryEnabled(classification.category)

                    detectedList.add(
                        DetectedObstacle(
                            id = obj.trackingId ?: index,
                            category = classification.category,
                            rawLabel = classification.displayTag,
                            confidence = classification.confidence,
                            normLeft = box.left.toFloat() / frameW,
                            normTop = box.top.toFloat() / frameH,
                            normRight = box.right.toFloat() / frameW,
                            normBottom = box.bottom.toFloat() / frameH,
                            frameCoverage = areaCoverage,
                            isInDangerZone = inDanger,
                            isFilterEnabled = enabled
                        )
                    )
                }

                // Close-range fallback: if an obstacle fills almost the entire camera view,
                // ML Kit ObjectDetector may emit 0 boxes; verify via full-frame ImageLabeler.
                if (detectedList.isEmpty()) {
                    val fullLabels = imageLabeler.process(inputImage).awaitResult()
                    val closeObstacle = detectCloseRangeLabel(fullLabels)
                    if (closeObstacle != null) {
                        val enabled = settings.isCategoryEnabled(closeObstacle.category)
                        detectedList.add(
                            DetectedObstacle(
                                id = -1,
                                category = closeObstacle.category,
                                rawLabel = closeObstacle.displayTag,
                                confidence = closeObstacle.confidence,
                                normLeft = 0.12f,
                                normTop = 0.16f,
                                normRight = 0.88f,
                                normBottom = 0.86f,
                                frameCoverage = 0.53f,
                                isInDangerZone = true,
                                isFilterEnabled = enabled
                            )
                        )
                    }
                }

                val elapsed = SystemClock.elapsedRealtime() - startMs
                onResult(
                    FrameAnalysisResult(
                        obstacles = detectedList.sortedByDescending { it.frameCoverage },
                        frameWidth = frameW,
                        frameHeight = frameH,
                        inferenceTimeMs = elapsed
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Frame inference error", e)
            } finally {
                uprightBitmap.recycle()
                isBusy.set(false)
            }
        }
    }

    private data class ClassificationOutcome(
        val category: ObstacleCategory,
        val displayTag: String,
        val confidence: Float
    )

    private fun classifyObstacle(
        obj: DetectedObject,
        cropLabels: List<ImageLabel>
    ): ClassificationOutcome {
        // 1. Prioritize explicit Chair / Table / Person fine-grained labels
        for (label in cropLabels.sortedByDescending { it.confidence }) {
            val text = label.text.lowercase()
            when {
                CHAIR_KEYWORDS.any { text.contains(it) } -> {
                    return ClassificationOutcome(ObstacleCategory.CHAIR, label.text, label.confidence)
                }
                TABLE_KEYWORDS.any { text.contains(it) } -> {
                    return ClassificationOutcome(ObstacleCategory.TABLE, label.text, label.confidence)
                }
                PERSON_KEYWORDS.any { text.contains(it) } -> {
                    return ClassificationOutcome(ObstacleCategory.PERSON, label.text, label.confidence)
                }
            }
        }

        // 2. Check ML Kit ObjectDetector coarse categories & fine crop top label
        val topCrop = cropLabels.maxByOrNull { it.confidence }
        val coarse = obj.labels.maxByOrNull { it.confidence }

        if (coarse != null) {
            val coarseText = coarse.text.lowercase()
            if (coarseText.contains("fashion") && topCrop != null &&
                PERSON_CONTEXT_KEYWORDS.any { topCrop.text.lowercase().contains(it) }
            ) {
                return ClassificationOutcome(
                    ObstacleCategory.PERSON,
                    "Person",
                    max(coarse.confidence, topCrop.confidence)
                )
            }
            if (coarseText.contains("home") && topCrop != null) {
                val lower = topCrop.text.lowercase()
                if (lower.contains("furniture") || lower.contains("wood")) {
                    return ClassificationOutcome(
                        ObstacleCategory.OTHER,
                        topCrop.text,
                        max(coarse.confidence, topCrop.confidence)
                    )
                }
            }
        }

        val bestConfidence = topCrop?.confidence ?: coarse?.confidence ?: 0.65f
        val bestTag = topCrop?.text ?: coarse?.text ?: "Obstacle"
        return ClassificationOutcome(
            category = ObstacleCategory.OTHER,
            displayTag = bestTag,
            confidence = bestConfidence
        )
    }

    private fun detectCloseRangeLabel(labels: List<ImageLabel>): ClassificationOutcome? {
        for (label in labels.sortedByDescending { it.confidence }) {
            if (label.confidence < 0.68f) continue
            val text = label.text.lowercase()
            when {
                CHAIR_KEYWORDS.any { text.contains(it) } ->
                    return ClassificationOutcome(ObstacleCategory.CHAIR, label.text, label.confidence)
                TABLE_KEYWORDS.any { text.contains(it) } ->
                    return ClassificationOutcome(ObstacleCategory.TABLE, label.text, label.confidence)
                PERSON_KEYWORDS.any { text.contains(it) } ->
                    return ClassificationOutcome(ObstacleCategory.PERSON, label.text, label.confidence)
                CLOSE_OBSTACLE_KEYWORDS.any { text.contains(it) } ->
                    return ClassificationOutcome(ObstacleCategory.OTHER, label.text, label.confidence)
            }
        }
        return null
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, rotationDegrees: Int): Bitmap {
        if (rotationDegrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun clampRect(rect: Rect, maxW: Int, maxH: Int): Rect {
        val left = max(0, min(rect.left, maxW - 1))
        val top = max(0, min(rect.top, maxH - 1))
        val right = max(left + 1, min(rect.right, maxW))
        val bottom = max(top + 1, min(rect.bottom, maxH))
        return Rect(left, top, right, bottom)
    }

    fun close() {
        objectDetector.close()
        imageLabeler.close()
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }.addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
    }

    companion object {
        private const val TAG = "ObstacleAnalyzer"

        private val CHAIR_KEYWORDS = listOf(
            "chair", "armchair", "stool", "bench", "couch", "sofa", "seat", "recliner"
        )
        private val TABLE_KEYWORDS = listOf(
            "table", "desk", "countertop", "nightstand", "coffee table", "dining table", "stand"
        )
        private val PERSON_KEYWORDS = listOf(
            "person", "human", "man", "woman", "child", "boy", "girl", "face",
            "people", "standing", "sitting", "selfie", "smile", "crowd"
        )
        private val PERSON_CONTEXT_KEYWORDS = listOf(
            "hair", "skin", "shirt", "jacket", "glasses", "eyewear", "shoe", "jeans"
        )
        private val CLOSE_OBSTACLE_KEYWORDS = listOf(
            "door", "wall", "furniture", "cabinet", "shelf", "stairs", "railing", "box", "bag"
        )
    }
}
