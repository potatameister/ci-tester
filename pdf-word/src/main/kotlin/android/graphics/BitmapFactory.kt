package android.graphics

import java.awt.image.BufferedImage
import java.io.File
import java.io.InputStream
import javax.imageio.ImageIO

/** Desktop-JVM stand-in for android.graphics.BitmapFactory backed by ImageIO. */
object BitmapFactory {
    class Options {
        @JvmField
        var inJustDecodeBounds: Boolean = false

        @JvmField
        var outWidth: Int = -1

        @JvmField
        var outHeight: Int = -1
    }

    @JvmStatic
    fun decodeStream(stream: InputStream): Bitmap? =
        decodeStream(stream, null, null)

    @JvmStatic
    fun decodeStream(stream: InputStream, outPadding: Rect?, options: Options?): Bitmap? {
        return try {
            val image = ImageIO.read(stream) ?: return null
            if (outPadding != null) {
                outPadding.set(0, 0, 0, 0)
            }
            if (options != null) {
                options.outWidth = image.width
                options.outHeight = image.height
                if (options.inJustDecodeBounds) return null
            }
            imageToBitmap(image)
        } catch (e: Exception) {
            null
        }
    }

    @JvmStatic
    fun decodeFile(pathName: String): Bitmap? {
        return try {
            val file = File(pathName)
            if (!file.isFile) return null
            file.inputStream().use { decodeStream(it, null, null) }
        } catch (e: Exception) {
            null
        }
    }

    internal fun imageToBitmap(image: BufferedImage): Bitmap {
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        val rgb = image.getRGB(0, 0, width, height, pixels, 0, width)
        // getRGB already fills pixels; keep the local reference for clarity.
        if (rgb.size == pixels.size && rgb !== pixels) {
            System.arraycopy(rgb, 0, pixels, 0, pixels.size)
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }
}
