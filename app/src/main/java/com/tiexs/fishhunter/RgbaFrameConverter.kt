package com.tiexs.fishhunter

import android.graphics.Bitmap
import android.graphics.Color
import android.media.Image
import java.nio.ByteBuffer

/**
 * Converts an ImageReader RGBA_8888 frame to a tightly packed ARGB bitmap.
 *
 * Image.Plane rowStride may include padding and pixelStride may be larger
 * than four bytes; both are honored. The returned bitmap is owned by caller.
 */
object RgbaFrameConverter {
    fun toBitmap(image: Image): Bitmap {
        require(image.format == android.graphics.PixelFormat.RGBA_8888) {
            "Expected RGBA_8888 image, received format=${image.format}"
        }
        require(image.planes.isNotEmpty()) { "Image has no pixel plane" }

        val plane = image.planes[0]
        val buffer: ByteBuffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        require(pixelStride >= 4 && rowStride > 0) {
            "Unsupported plane layout: rowStride=$rowStride pixelStride=$pixelStride"
        }

        val crop = image.cropRect
        val width = crop.width()
        val height = crop.height()
        require(width > 0 && height > 0) { "Image crop is empty" }

        val pixels = IntArray(width * height)
        val basePosition = buffer.position()
        for (y in 0 until height) {
            val rowStart = basePosition + (crop.top + y) * rowStride
            for (x in 0 until width) {
                val offset = rowStart + (crop.left + x) * pixelStride
                require(offset + 3 < buffer.limit()) {
                    "Pixel buffer ended before requested crop"
                }
                val red = buffer.get(offset).toInt() and 0xFF
                val green = buffer.get(offset + 1).toInt() and 0xFF
                val blue = buffer.get(offset + 2).toInt() and 0xFF
                val alpha = buffer.get(offset + 3).toInt() and 0xFF
                pixels[y * width + x] = Color.argb(alpha, red, green, blue)
            }
        }

        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }
}
