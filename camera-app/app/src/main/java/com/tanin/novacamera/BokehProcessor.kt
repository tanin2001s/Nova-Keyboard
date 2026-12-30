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

            val r = mix(Color.red(soft), Color.red(sharp), blend)
            val g = mix(Color.green(soft), Color.green(sharp), blend)
            val b = mix(Color.blue(soft), Color.blue(sharp), blend)

            // Subtle contrast and colour lift for the "clean up" part of the preset.
            val average = (r + g + b) / 3f
            val cleanR = (((average + (r - average) * 1.035f - 127f) * 1.025f) + 129f)
                .roundToInt().coerceIn(0, 255)
            val cleanG = (((average + (g - average) * 1.035f - 127f) * 1.025f) + 129f)
                .roundToInt().coerceIn(0, 255)
            val cleanB = (((average + (b - average) * 1.035f - 127f) * 1.025f) + 129f)
                .roundToInt().coerceIn(0, 255)
            output[i] = Color.rgb(cleanR, cleanG, cleanB)
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(output, 0, width, 0, 0, width, height)
        if (working !== source && !working.isRecycled) working.recycle()
        return result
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
