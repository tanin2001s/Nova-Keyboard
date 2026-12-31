package com.tanin.novacamera

import android.graphics.Bitmap
import android.graphics.Color
import java.nio.ByteOrder
import com.google.mlkit.vision.segmentation.SegmentationMask
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Local photo finishing for the fixed "Clean up image and hard Bokeh effect" preset.
 * The person mask is produced on-device by ML Kit; no captured image is uploaded.
 */
object BokehProcessor {

    private const val MAX_OUTPUT_EDGE = 2200

    fun apply(source: Bitmap, mask: SegmentationMask): Bitmap {
        val scale = min(1f, MAX_OUTPUT_EDGE.toFloat() / max(source.width, source.height))
        val width = max(1, (source.width * scale).roundToInt())
        val height = max(1, (source.height * scale).roundToInt())

        val working = if (width != source.width || height != source.height) {
            Bitmap.createScaledBitmap(source, width, height, true)
        } else {
            source
        }

        val pixels = IntArray(width * height)
        working.getPixels(pixels, 0, width, 0, 0, width, height)

        val maskWidth = mask.width
        val maskHeight = mask.height
        val maskBuffer = mask.buffer.duplicate().order(ByteOrder.nativeOrder()).asFloatBuffer()
        maskBuffer.rewind()
        val maskValues = FloatArray(maskBuffer.remaining())
        maskBuffer.get(maskValues)

        if (maskValues.size < maskWidth * maskHeight) {
            throw IllegalStateException("The portrait mask was incomplete.")
        }

        // Edge-aware style cleanup: suppress fine sensor noise, then restore
        // local edge contrast so the person does not become waxy or soft.
        val denoised = denoisePixels(pixels, width, height)
        val foreground = FloatArray(width * height)
        var subjectPixels = 0
        for (y in 0 until height) {
            val my = (y.toFloat() * maskHeight / height).toInt().coerceIn(0, maskHeight - 1)
            for (x in 0 until width) {
                val mx = (x.toFloat() * maskWidth / width).toInt().coerceIn(0, maskWidth - 1)
                val confidence = maskValues[my * maskWidth + mx].coerceIn(0f, 1f)
                val alpha = smoothStep(0.38f, 0.76f, confidence)
                val index = y * width + x
                foreground[index] = alpha
                if (alpha > 0.5f) subjectPixels++
            }
        }

        val subjectRatio = subjectPixels.toFloat() / (width * height)
        if (subjectRatio < 0.012f || subjectRatio > 0.988f) {
            throw IllegalStateException("A clear person could not be separated from the background.")
        }

        // Three sliding-window box passes approximate a soft Gaussian lens blur.
        val radius = max(14, min(31, max(width, height) / 72))
        var blurred = pixels
        repeat(3) {
            val horizontal = boxBlurHorizontal(blurred, width, height, radius)
            blurred = boxBlurVertical(horizontal, width, height, radius)
        }

        val output = IntArray(width * height)
        for (i in pixels.indices) {
            val blend = foreground[i]
            val sharp = pixels[i]
            val soft = blurred[i]

            val baseR = mix(Color.red(soft), Color.red(sharp), blend)
            val baseG = mix(Color.green(soft), Color.green(sharp), blend)
            val baseB = mix(Color.blue(soft), Color.blue(sharp), blend)

            // Apply cleanup to the subject only; preserve the deliberately blurred background.
            val cleanStrength = smoothStep(0.18f, 0.82f, blend)
            val denoiseColor = denoised[i]
            val originalColor = pixels[i]
            val edgeR = (Color.red(originalColor) - Color.red(denoiseColor)) * 0.72f
            val edgeG = (Color.green(originalColor) - Color.green(denoiseColor)) * 0.72f
            val edgeB = (Color.blue(originalColor) - Color.blue(denoiseColor)) * 0.72f

            val r = baseR + (Color.red(denoiseColor) - baseR) * cleanStrength + edgeR * cleanStrength
            val g = baseG + (Color.green(denoiseColor) - baseG) * cleanStrength + edgeG * cleanStrength
            val b = baseB + (Color.blue(denoiseColor) - baseB) * cleanStrength + edgeB * cleanStrength

            // Lift dim midtones and improve clarity without aggressively clipping highlights.
            val cleanR = toneMap(r, 1.075f).roundToInt().coerceIn(0, 255)
            val cleanG = toneMap(g, 1.075f).roundToInt().coerceIn(0, 255)
            val cleanB = toneMap(b, 1.075f).roundToInt().coerceIn(0, 255)
            output[i] = Color.rgb(cleanR, cleanG, cleanB)
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(output, 0, width, 0, 0, width, height)
        if (working !== source && !working.isRecycled) working.recycle()
        return result
    }


    private fun toneMap(value: Float, contrast: Float): Float {
        val lifted = (value / 255f).coerceIn(0f, 1f)
        val gammaLift = kotlin.math.pow(lifted.toDouble(), 0.92).toFloat()
        return ((gammaLift - 0.5f) * contrast + 0.5f) * 255f
    }

    private fun denoisePixels(source: IntArray, width: Int, height: Int): IntArray {
        val output = IntArray(source.size)
        for (y in 0 until height) {
            val up = max(0, y - 1) * width
            val row = y * width
            val down = min(height - 1, y + 1) * width
            for (x in 0 until width) {
                val left = max(0, x - 1)
                val right = min(width - 1, x + 1)
                val center = source[row + x]
                val p1 = source[up + left]
                val p2 = source[up + x]
                val p3 = source[up + right]
                val p4 = source[row + left]
                val p5 = source[row + right]
                val p6 = source[down + left]
                val p7 = source[down + x]
                val p8 = source[down + right]

                // A center-weighted 3x3 filter reduces high-frequency sensor grain.
                val r = (Color.red(center) * 4 + Color.red(p1) + Color.red(p2) +
                    Color.red(p3) + Color.red(p4) + Color.red(p5) +
                    Color.red(p6) + Color.red(p7) + Color.red(p8)) / 12
                val g = (Color.green(center) * 4 + Color.green(p1) + Color.green(p2) +
                    Color.green(p3) + Color.green(p4) + Color.green(p5) +
                    Color.green(p6) + Color.green(p7) + Color.green(p8)) / 12
                val b = (Color.blue(center) * 4 + Color.blue(p1) + Color.blue(p2) +
                    Color.blue(p3) + Color.blue(p4) + Color.blue(p5) +
                    Color.blue(p6) + Color.blue(p7) + Color.blue(p8)) / 12
                output[row + x] = Color.rgb(r, g, b)
            }
        }
        return output
    }

    private fun smoothStep(low: Float, high: Float, value: Float): Float {
        val t = ((value - low) / (high - low)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun mix(background: Int, foreground: Int, alpha: Float): Int {
        return (background * (1f - alpha) + foreground * alpha).roundToInt().coerceIn(0, 255)
    }

    private fun boxBlurHorizontal(
        source: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ): IntArray {
        val output = IntArray(source.size)
        val diameter = radius * 2 + 1

        for (y in 0 until height) {
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (offset in -radius..radius) {
                val color = source[y * width + offset.coerceIn(0, width - 1)]
                sumR += Color.red(color)
                sumG += Color.green(color)
                sumB += Color.blue(color)
            }

            for (x in 0 until width) {
                output[y * width + x] = Color.rgb(
                    sumR / diameter,
                    sumG / diameter,
                    sumB / diameter
                )
                val removeX = (x - radius).coerceIn(0, width - 1)
                val addX = (x + radius + 1).coerceIn(0, width - 1)
                val remove = source[y * width + removeX]
                val add = source[y * width + addX]
                sumR += Color.red(add) - Color.red(remove)
                sumG += Color.green(add) - Color.green(remove)
                sumB += Color.blue(add) - Color.blue(remove)
            }
        }
        return output
    }

    private fun boxBlurVertical(
        source: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ): IntArray {
        val output = IntArray(source.size)
        val diameter = radius * 2 + 1

        for (x in 0 until width) {
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (offset in -radius..radius) {
                val color = source[offset.coerceIn(0, height - 1) * width + x]
                sumR += Color.red(color)
                sumG += Color.green(color)
                sumB += Color.blue(color)
            }

            for (y in 0 until height) {
                output[y * width + x] = Color.rgb(
                    sumR / diameter,
                    sumG / diameter,
                    sumB / diameter
                )
                val removeY = (y - radius).coerceIn(0, height - 1)
                val addY = (y + radius + 1).coerceIn(0, height - 1)
                val remove = source[removeY * width + x]
                val add = source[addY * width + x]
                sumR += Color.red(add) - Color.red(remove)
                sumG += Color.green(add) - Color.green(remove)
                sumB += Color.blue(add) - Color.blue(remove)
            }
        }
        return output
    }
}
