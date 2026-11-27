package com.selenium.lightmeter.sensors

import android.content.Context
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import androidx.camera.core.ImageProxy
import com.selenium.lightmeter.domain.ExposureMath
import com.selenium.lightmeter.domain.ViewfinderMeteringPattern
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot

data class ReflectedReading(
    val ev100: Double,
    val cameraAperture: Float,
    val cameraShutterSec: Double,
    val cameraIso: Int,
    val spotDeltaEv: Double
)

/**
 * Stateless helper for Camera2 exposure metadata extraction, Y-plane ROI luminance analysis
 * (Center-Weighted and Spot), 35mm-equivalent focal length computation, and reference thumbnail capture.
 */
object ReflectedCameraMeter {

    data class CameraFrameMetadata(
        val aperture: Float,
        val exposureTimeSec: Double,
        val iso: Int,
        val frameEv100: Double
    )

    fun extractMetadata(result: TotalCaptureResult): CameraFrameMetadata? {
        val aperture = result.get(CaptureResult.LENS_APERTURE) ?: return null
        val exposureNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: return null
        val iso = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: return null
        if (aperture <= 0f || exposureNs <= 0L || iso <= 0) return null

        val exposureSec = exposureNs / 1_000_000_000.0
        val ev100 = ExposureMath.reflectedEv100FromMetadata(
            apertureFNumber = aperture.toDouble(),
            exposureTimeSeconds = exposureSec,
            isoSensitivity = iso
        )
        return CameraFrameMetadata(
            aperture = aperture,
            exposureTimeSec = exposureSec,
            iso = iso,
            frameEv100 = ev100
        )
    }

    /**
     * Analyzes the Y (luminance) plane of an ImageProxy without allocating bitmaps.
     * Computes delta EV of the selected ROI (spot or center-weighted) relative to the overall frame.
     *
     * @param spotNormX Normalized X [0..1] in portrait viewfinder coordinates.
     * @param spotNormY Normalized Y [0..1] in portrait viewfinder coordinates.
     */
    fun analyzeYPlaneDeltaEv(
        image: ImageProxy,
        pattern: ViewfinderMeteringPattern,
        spotNormX: Float,
        spotNormY: Float
    ): Double {
        val plane = image.planes.firstOrNull() ?: return 0.0
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return 0.0

        // Map portrait viewfinder coordinates into sensor buffer coordinates based on rotationDegrees
        val (sensorX, sensorY) = when (image.imageInfo.rotationDegrees) {
            90 -> spotNormY to (1f - spotNormX)
            180 -> (1f - spotNormX) to (1f - spotNormY)
            270 -> (1f - spotNormY) to spotNormX
            else -> spotNormX to spotNormY
        }

        val cx = (sensorX.coerceIn(0.05f, 0.95f) * width)
        val cy = (sensorY.coerceIn(0.05f, 0.95f) * height)
        val spotRadius = minOf(width, height) * 0.06f
        val centerRadius = minOf(width, height) * 0.25f

        val stepX = (width / 48).coerceAtLeast(1)
        val stepY = (height / 48).coerceAtLeast(1)

        var frameSum = 0.0
        var frameCount = 0
        var roiSum = 0.0
        var roiCount = 0

        var y = 0
        while (y < height) {
            val rowOffset = y * rowStride
            var x = 0
            while (x < width) {
                val idx = rowOffset + x * pixelStride
                if (idx < buffer.limit()) {
                    val yByte = (buffer.get(idx).toInt() and 0xFF).toDouble()
                    val lin = ExposureMath.srgbLumaToLinear(yByte)
                    frameSum += lin
                    frameCount++

                    when (pattern) {
                        ViewfinderMeteringPattern.SPOT -> {
                            val dist = hypot((x - cx).toDouble(), (y - cy).toDouble())
                            if (dist <= spotRadius) {
                                roiSum += lin
                                roiCount++
                            }
                        }

                        ViewfinderMeteringPattern.CENTER_WEIGHTED -> {
                            val dist = hypot((x - width * 0.5), (y - height * 0.5))
                            if (dist <= centerRadius) {
                                roiSum += lin
                                roiCount++
                            }
                        }
                    }
                }
                x += stepX
            }
            y += stepY
        }

        if (frameCount == 0 || roiCount == 0) return 0.0
        val frameMean = frameSum / frameCount
        val roiMean = roiSum / roiCount

        val effectiveRoi = when (pattern) {
            ViewfinderMeteringPattern.SPOT -> roiMean
            ViewfinderMeteringPattern.CENTER_WEIGHTED -> (0.65 * roiMean + 0.35 * frameMean)
        }
        return ExposureMath.spotLumaDeltaEv(
            roiLinearLuma = effectiveRoi,
            frameLinearLuma = frameMean
        )
    }

    fun compute35mmEquivalentFocalLength(characteristics: CameraCharacteristics): Float {
        val physicalSize = characteristics.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val focalLengths = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        val focal = focalLengths?.firstOrNull() ?: return 24f
        if (physicalSize == null) return 24f
        return ExposureMath.equivalent35mmFocalLength(
            physicalFocalLengthMm = focal,
            sensorWidthMm = physicalSize.width,
            sensorHeightMm = physicalSize.height
        )
    }

    /**
     * Compresses a viewfinder bitmap to a lightweight JPEG thumbnail in app-private storage.
     */
    fun saveReferenceThumbnail(context: Context, bitmap: Bitmap): String? {
        return runCatching {
            val dir = File(context.filesDir, "frame_thumbs").apply { mkdirs() }
            val maxDim = 480
            val scale = minOf(
                1f,
                maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
            )
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val file = File(dir, "ref_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            file.absolutePath
        }.getOrNull()
    }
}
