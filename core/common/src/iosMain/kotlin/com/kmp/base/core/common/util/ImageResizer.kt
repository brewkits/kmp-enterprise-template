package com.kmp.base.core.common.util

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.dataWithBytes
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.posix.memcpy

/**
 * iOS implementation using UIImage and Core Graphics.
 */
@OptIn(ExperimentalForeignApi::class)
actual class ImageResizer actual constructor() {
    actual suspend fun compress(
        imageData: ByteArray,
        maxWidth: Int,
        maxHeight: Int,
        quality: Int
    ): ByteArray =
        withContext(Dispatchers.Default) {
            val data = imageData.toNSData()
            val image = UIImage.imageWithData(data) ?: return@withContext imageData
            processUIImage(image, maxWidth, maxHeight, quality) ?: imageData
        }

    actual suspend fun compressFromPath(
        path: String,
        maxWidth: Int,
        maxHeight: Int,
        quality: Int
    ): ByteArray =
        withContext(Dispatchers.Default) {
            val image = UIImage.imageWithContentsOfFile(path)
                ?: throw IllegalArgumentException("Could not load image from path: $path")
            processUIImage(image, maxWidth, maxHeight, quality) ?: byteArrayOf()
        }

    private fun processUIImage(
        image: UIImage,
        maxWidth: Int,
        maxHeight: Int,
        quality: Int
    ): ByteArray? {
        val width = image.size.useContents { width }
        val height = image.size.useContents { height }

        var newWidth = width
        var newHeight = height

        if (width > maxWidth || height > maxHeight) {
            val ratio = minOf(maxWidth.toDouble() / width, maxHeight.toDouble() / height)
            newWidth = width * ratio
            newHeight = height * ratio
        }

        // autoreleasepool ensures UIKit objects are released immediately
        val compressedData: NSData? = autoreleasepool {
            val size = CGSizeMake(newWidth, newHeight)
            UIGraphicsBeginImageContextWithOptions(size, false, 1.0)
            image.drawInRect(CGRectMake(0.0, 0.0, newWidth, newHeight))
            val resizedImage = UIGraphicsGetImageFromCurrentImageContext()
            UIGraphicsEndImageContext()
            UIImageJPEGRepresentation(resizedImage ?: return@autoreleasepool null, quality.toDouble() / 100.0)
        }

        return compressedData?.toByteArray()
    }

    private fun ByteArray.toNSData(): NSData =
        usePinned { pinned ->
            NSData.dataWithBytes(pinned.addressOf(0), size.toULong())!!
        }

    private fun NSData.toByteArray(): ByteArray {
        val len = this.length.toInt()
        val byteArray = ByteArray(len)
        if (len > 0) {
            byteArray.usePinned { pinned ->
                memcpy(pinned.addressOf(0), this.bytes, len.toULong())
            }
        }
        return byteArray
    }
}
