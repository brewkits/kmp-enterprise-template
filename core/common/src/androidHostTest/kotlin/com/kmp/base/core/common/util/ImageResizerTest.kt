package com.kmp.base.core.common.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageResizerTest {
    private fun image(
        width: Int,
        height: Int
    ): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private fun sizeOf(bytes: ByteArray): Pair<Int, Int> {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        return bitmap.width to bitmap.height
    }

    @Test
    fun `a large picture is made to fit and keeps its proportions`() =
        runBlocking {
            assertEquals(400 to 200, sizeOf(ImageResizer().compress(image(1600, 800), 400, 400, 80)))
            assertEquals(150 to 300, sizeOf(ImageResizer().compress(image(500, 1000), 300, 300, 80)))
        }

    @Test
    fun `a small picture is not enlarged`() =
        runBlocking {
            val resized = ImageResizer().compress(image(50, 40), 400, 400, 80)
            assertEquals(50 to 40, sizeOf(resized))
        }

    @Test
    fun `a file is resized the same way`() =
        runBlocking {
            val file = File.createTempFile("picture", ".png").apply { writeBytes(image(1600, 800)) }
            assertEquals(400 to 200, sizeOf(ImageResizer().compressFromPath(file.path, 400, 400, 80)))
        }

    @Test
    fun `bytes that are not a picture come back as they were`() =
        runBlocking {
            val bytes = ByteArray(20) { it.toByte() }
            assertContentEquals(bytes, ImageResizer().compress(bytes, 100, 100, 80))
        }
}
