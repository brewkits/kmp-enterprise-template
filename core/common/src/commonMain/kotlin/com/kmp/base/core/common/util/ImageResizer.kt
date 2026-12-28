package com.kmp.base.core.common.util

/**
 * Cross-platform image resizer and compressor.
 *
 * Used to reduce payload size before uploading to the server.
 */
expect class ImageResizer() {
    /**
     * Resizes the image to fit within the specified dimensions while maintaining aspect ratio.
     * Compresses the result to JPEG format with the given quality (0-100).
     */
    suspend fun compress(
        imageData: ByteArray,
        maxWidth: Int = 1024,
        maxHeight: Int = 1024,
        quality: Int = 80
    ): ByteArray

    /**
     * Resizes and compresses an image directly from a file path using streams.
     * This is significantly more memory-efficient than loading the entire image into a ByteArray first.
     */
    suspend fun compressFromPath(
        path: String,
        maxWidth: Int = 1024,
        maxHeight: Int = 1024,
        quality: Int = 80
    ): ByteArray
}
