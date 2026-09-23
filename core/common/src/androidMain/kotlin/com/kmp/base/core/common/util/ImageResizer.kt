package com.kmp.base.core.common.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileInputStream

/**
 * Android implementation using standard Bitmap API.
 *
 * 🚀 OOM PREVENTION: This implementation uses subsampling (inSampleSize) and streams
 * to avoid loading full-resolution bitmaps into memory on low-RAM devices (MinSdk 26).
 */
actual class ImageResizer actual constructor() {
    actual suspend fun compress(
        imageData: ByteArray,
        maxWidth: Int,
        maxHeight: Int,
        quality: Int
    ): ByteArray =
        withContext(Dispatchers.Default) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(imageData, 0, imageData.size, options)

            val inSampleSize = calculateInSampleSize(options, maxWidth, maxHeight)

            val sampledBitmap = BitmapFactory.decodeByteArray(
                imageData,
                0,
                imageData.size,
                BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            ) ?: return@withContext imageData

            processBitmap(sampledBitmap, maxWidth, maxHeight, quality)
        }

    actual suspend fun compressFromPath(
        path: String,
        maxWidth: Int,
        maxHeight: Int,
        quality: Int
    ): ByteArray =
        withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }

            // Step 1: Decode only the dimensions without loading pixels
            FileInputStream(path).use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }

            val inSampleSize = calculateInSampleSize(options, maxWidth, maxHeight)

            // Step 2: Load the downsampled version directly from disk
            val sampledBitmap = FileInputStream(path).use { stream ->
                BitmapFactory.decodeStream(
                    stream,
                    null,
                    BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
                )
            } ?: throw IllegalArgumentException("Could not decode bitmap from path: $path")

            processBitmap(sampledBitmap, maxWidth, maxHeight, quality)
        }

    private fun processBitmap(
        bitmap: Bitmap,
        maxWidth: Int,
        maxHeight: Int,
        quality: Int
    ): ByteArray {
        val sampledWidth = bitmap.width
        val sampledHeight = bitmap.height
        val residualScale = if (sampledWidth > maxWidth || sampledHeight > maxHeight) {
            minOf(maxWidth.toFloat() / sampledWidth, maxHeight.toFloat() / sampledHeight)
        } else {
            1f
        }

        val resizedBitmap = if (residualScale < 1f) {
            val matrix = Matrix().apply { postScale(residualScale, residualScale) }
            Bitmap
                .createBitmap(bitmap, 0, 0, sampledWidth, sampledHeight, matrix, true)
                .also { bitmap.recycle() }
        } else {
            bitmap
        }

        val outputStream = ByteArrayOutputStream()
        resizedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
        val result = outputStream.toByteArray()

        resizedBitmap.recycle()
        return result
    }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        maxWidth: Int,
        maxHeight: Int
    ): Int {
        val srcWidth = options.outWidth
        val srcHeight = options.outHeight
        var inSampleSize = 1

        if (srcWidth > maxWidth || srcHeight > maxHeight) {
            while (srcWidth / (inSampleSize * 2) >= maxWidth &&
                srcHeight / (inSampleSize * 2) >= maxHeight
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
