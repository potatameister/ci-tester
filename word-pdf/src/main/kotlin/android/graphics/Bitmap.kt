package android.graphics

import java.awt.image.BufferedImage
import java.io.OutputStream
import java.nio.Buffer
import java.nio.ByteBuffer
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.floor

/**
 * Desktop-JVM stand-in for android.graphics.Bitmap.
 *
 * Pixels are stored as standard ARGB ints regardless of Config, converted at
 * buffer boundaries where PDFBox expects Android's packed layouts (notably
 * RGBA byte order for ARGB_8888 and one alpha byte per pixel for ALPHA_8).
 */
class Bitmap private constructor(
    private val pixels: IntArray,
    val width: Int,
    val height: Int,
    val config: Config,
    private val mutable: Boolean
) {
    enum class Config { ALPHA_8, RGB_565, ARGB_4444, ARGB_8888, RGBA_F16, HARDWARE }

    enum class CompressFormat { JPEG, PNG, WEBP, WEBP_LOSSY, WEBP_LOSSLESS }

    private var recycled: Boolean = false

    val isRecycled: Boolean
        get() = recycled

    val isMutable: Boolean
        get() = mutable

    val rowBytes: Int
        get() = when (config) {
            Config.ALPHA_8 -> width
            Config.RGB_565, Config.ARGB_4444 -> width * 2
            else -> width * 4
        }

    val byteCount: Int
        get() = rowBytes * height

    val colorSpace: ColorSpace?
        get() = null

    fun hasAlpha(): Boolean = when (config) {
        Config.RGB_565 -> false
        else -> true
    }

    internal fun pixelArray(): IntArray = pixels

    fun recycle() {
        recycled = true
    }

    fun eraseColor(color: Int) {
        if (recycled) return
        val pixel = normalizePixel(color, config)
        pixels.fill(pixel)
    }

    fun getPixel(x: Int, y: Int): Int {
        if (recycled) throw IllegalStateException("Bitmap is recycled")
        if (x < 0 || y < 0 || x >= width || y >= height) {
            throw IllegalArgumentException("x/y out of bounds: $x,$y (${width}x$height)")
        }
        return pixels[y * width + x]
    }

    fun setPixel(x: Int, y: Int, color: Int) {
        if (recycled) throw IllegalStateException("Bitmap is recycled")
        if (x < 0 || y < 0 || x >= width || y >= height) {
            throw IllegalArgumentException("x/y out of bounds: $x,$y (${width}x$height)")
        }
        pixels[y * width + x] = normalizePixel(color, config)
    }

    fun getPixels(
        pixels: IntArray,
        offset: Int,
        stride: Int,
        x: Int,
        y: Int,
        width: Int,
        height: Int
    ) {
        if (recycled) throw IllegalStateException("Bitmap is recycled")
        if (x < 0 || y < 0 || width < 0 || height < 0 || x + width > this.width || y + height > this.height) {
            throw IllegalArgumentException("getPixels region out of bounds")
        }
        if (stride < width) throw IllegalArgumentException("stride must be >= width")
        var dst = offset
        for (row in 0 until height) {
            val srcRow = (y + row) * this.width + x
            if (stride == width) {
                System.arraycopy(this.pixels, srcRow, pixels, dst, width)
            } else {
                System.arraycopy(this.pixels, srcRow, pixels, dst, width)
            }
            dst += stride
        }
    }

    fun setPixels(
        pixels: IntArray,
        offset: Int,
        stride: Int,
        x: Int,
        y: Int,
        width: Int,
        height: Int
    ) {
        if (recycled) throw IllegalStateException("Bitmap is recycled")
        if (x < 0 || y < 0 || width < 0 || height < 0 || x + width > this.width || y + height > this.height) {
            throw IllegalArgumentException("setPixels region out of bounds")
        }
        if (stride < width) throw IllegalArgumentException("stride must be >= width")
        var src = offset
        for (row in 0 until height) {
            val dstRow = (y + row) * this.width + x
            if (config == Config.ARGB_8888 || config == Config.RGBA_F16 || config == Config.HARDWARE) {
                System.arraycopy(pixels, src, this.pixels, dstRow, width)
            } else {
                for (col in 0 until width) {
                    this.pixels[dstRow + col] = normalizePixel(pixels[src + col], config)
                }
            }
            src += stride
        }
    }

    fun copy(config: Config, isMutable: Boolean): Bitmap? {
        if (recycled) return null
        val converted = IntArray(pixels.size)
        for (i in pixels.indices) {
            converted[i] = normalizePixel(pixels[i], config)
        }
        return Bitmap(converted, width, height, config, isMutable)
    }

    fun copyPixelsToBuffer(dst: Buffer) {
        if (recycled) throw IllegalStateException("Bitmap is recycled")
        val buffer = dst as? ByteBuffer
            ?: throw IllegalArgumentException("Only ByteBuffer is supported")
        when (config) {
            Config.ALPHA_8 -> {
                for (p in pixels) buffer.put(((p ushr 24) and 0xFF).toByte())
            }
            Config.RGB_565 -> {
                for (p in pixels) {
                    val v = toRgb565(p)
                    buffer.put((v and 0xFF).toByte())
                    buffer.put(((v ushr 8) and 0xFF).toByte())
                }
            }
            Config.ARGB_4444 -> {
                for (p in pixels) {
                    val v = toArgb4444(p)
                    buffer.put((v and 0xFF).toByte())
                    buffer.put(((v ushr 8) and 0xFF).toByte())
                }
            }
            else -> {
                // Android ARGB_8888 native memory is R, G, B, A byte order.
                for (p in pixels) {
                    buffer.put(((p ushr 16) and 0xFF).toByte())
                    buffer.put(((p ushr 8) and 0xFF).toByte())
                    buffer.put((p and 0xFF).toByte())
                    buffer.put(((p ushr 24) and 0xFF).toByte())
                }
            }
        }
    }

    fun copyPixelsFromBuffer(src: Buffer) {
        if (recycled) throw IllegalStateException("Bitmap is recycled")
        val buffer = src as? ByteBuffer
            ?: throw IllegalArgumentException("Only ByteBuffer is supported")
        when (config) {
            Config.ALPHA_8 -> {
                for (i in pixels.indices) {
                    val a = buffer.get().toInt() and 0xFF
                    pixels[i] = a shl 24
                }
            }
            Config.RGB_565 -> {
                for (i in pixels.indices) {
                    val lo = buffer.get().toInt() and 0xFF
                    val hi = buffer.get().toInt() and 0xFF
                    pixels[i] = fromRgb565(lo or (hi shl 8))
                }
            }
            Config.ARGB_4444 -> {
                for (i in pixels.indices) {
                    val lo = buffer.get().toInt() and 0xFF
                    val hi = buffer.get().toInt() and 0xFF
                    pixels[i] = fromArgb4444(lo or (hi shl 8))
                }
            }
            else -> {
                for (i in pixels.indices) {
                    val r = buffer.get().toInt() and 0xFF
                    val g = buffer.get().toInt() and 0xFF
                    val b = buffer.get().toInt() and 0xFF
                    val a = buffer.get().toInt() and 0xFF
                    pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
    }

    fun extractAlpha(): Bitmap {
        if (recycled) throw IllegalStateException("Bitmap is recycled")
        val out = IntArray(pixels.size)
        for (i in pixels.indices) {
            out[i] = pixels[i] and -0x1000000 // keep only alpha bits
        }
        return Bitmap(out, width, height, Config.ALPHA_8, true)
    }

    fun compress(format: CompressFormat, quality: Int, stream: OutputStream): Boolean {
        if (recycled) return false
        return try {
            when (format) {
                CompressFormat.PNG, CompressFormat.WEBP, CompressFormat.WEBP_LOSSLESS -> {
                    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
                    image.setRGB(0, 0, width, height, pixels, 0, width)
                    ImageIO.write(image, "png", stream)
                }
                CompressFormat.JPEG, CompressFormat.WEBP_LOSSY -> {
                    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
                    val rgb = IntArray(pixels.size)
                    for (i in pixels.indices) {
                        val p = pixels[i]
                        val a = (p ushr 24) and 0xFF
                        if (a == 255) {
                            rgb[i] = p and 0x00FFFFFF
                        } else {
                            val r = (p ushr 16) and 0xFF
                            val g = (p ushr 8) and 0xFF
                            val b = p and 0xFF
                            val inv = 255 - a
                            val cr = (r * a + 255 * inv + 127) / 255
                            val cg = (g * a + 255 * inv + 127) / 255
                            val cb = (b * a + 255 * inv + 127) / 255
                            rgb[i] = (cr shl 16) or (cg shl 8) or cb
                        }
                    }
                    image.setRGB(0, 0, width, height, rgb, 0, width)
                    writeJpeg(image, quality, stream)
                }
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun writeJpeg(image: BufferedImage, quality: Int, stream: OutputStream): Boolean {
        val writers = ImageIO.getImageWritersByFormatName("jpeg")
        if (!writers.hasNext()) return false
        val writer = writers.next()
        try {
            val ios = ImageIO.createImageOutputStream(stream) ?: return false
            writer.output = ios
            val param = writer.defaultWriteParam
            if (param.canWriteCompressed()) {
                param.compressionMode = ImageWriteParam.MODE_EXPLICIT
                param.compressionQuality = quality.coerceIn(0, 100) / 100f
            }
            writer.write(null, IIOImage(image, null, null), param)
            ios.flush()
            ios.close()
            return true
        } finally {
            writer.dispose()
        }
    }

    companion object {
        @JvmStatic
        fun createBitmap(width: Int, height: Int, config: Config): Bitmap {
            if (width <= 0 || height <= 0) {
                throw IllegalArgumentException("width and height must be > 0")
            }
            return Bitmap(IntArray(width * height), width, height, config, true)
        }

        @JvmStatic
        fun createBitmap(
            width: Int,
            height: Int,
            config: Config,
            hasAlpha: Boolean,
            colorSpace: ColorSpace?
        ): Bitmap = createBitmap(width, height, config)

        @JvmStatic
        fun createBitmap(colors: IntArray, width: Int, height: Int, config: Config): Bitmap =
            createBitmap(colors, 0, width, width, height, config)

        @JvmStatic
        fun createBitmap(
            colors: IntArray,
            offset: Int,
            stride: Int,
            width: Int,
            height: Int,
            config: Config
        ): Bitmap {
            if (width <= 0 || height <= 0) {
                throw IllegalArgumentException("width and height must be > 0")
            }
            val out = IntArray(width * height)
            for (row in 0 until height) {
                val srcRow = offset + row * stride
                for (col in 0 until width) {
                    out[row * width + col] = normalizePixel(colors[srcRow + col], config)
                }
            }
            return Bitmap(out, width, height, config, true)
        }

        @JvmStatic
        fun createBitmap(src: Bitmap, x: Int, y: Int, width: Int, height: Int): Bitmap {
            if (src.isRecycled) throw IllegalStateException("Bitmap is recycled")
            if (x < 0 || y < 0 || width <= 0 || height <= 0 ||
                x + width > src.width || y + height > src.height
            ) {
                throw IllegalArgumentException("createBitmap crop out of bounds")
            }
            val out = IntArray(width * height)
            val source = src.pixelArray()
            for (row in 0 until height) {
                System.arraycopy(source, (y + row) * src.width + x, out, row * width, width)
            }
            return Bitmap(out, width, height, src.config, true)
        }

        @JvmStatic
        fun createScaledBitmap(src: Bitmap, dstWidth: Int, dstHeight: Int, filter: Boolean): Bitmap {
            if (src.isRecycled) throw IllegalStateException("Bitmap is recycled")
            if (dstWidth <= 0 || dstHeight <= 0) {
                throw IllegalArgumentException("destination dimensions must be > 0")
            }
            val source = src.pixelArray()
            val sw = src.width
            val sh = src.height
            val out = IntArray(dstWidth * dstHeight)
            if (!filter) {
                for (y in 0 until dstHeight) {
                    val sy = ((y + 0.5f) * sh / dstHeight).toInt().coerceIn(0, sh - 1)
                    for (x in 0 until dstWidth) {
                        val sx = ((x + 0.5f) * sw / dstWidth).toInt().coerceIn(0, sw - 1)
                        out[y * dstWidth + x] = source[sy * sw + sx]
                    }
                }
            } else {
                val xRatio = if (dstWidth > 1) (sw - 1).toFloat() / (dstWidth - 1) else 0f
                val yRatio = if (dstHeight > 1) (sh - 1).toFloat() / (dstHeight - 1) else 0f
                for (y in 0 until dstHeight) {
                    val fy = y * yRatio
                    val y0 = floor(fy).toInt().coerceIn(0, sh - 1)
                    val y1 = (y0 + 1).coerceAtMost(sh - 1)
                    val dy = fy - y0
                    for (x in 0 until dstWidth) {
                        val fx = x * xRatio
                        val x0 = floor(fx).toInt().coerceIn(0, sw - 1)
                        val x1 = (x0 + 1).coerceAtMost(sw - 1)
                        val dx = fx - x0
                        val p00 = source[y0 * sw + x0]
                        val p10 = source[y0 * sw + x1]
                        val p01 = source[y1 * sw + x0]
                        val p11 = source[y1 * sw + x1]
                        out[y * dstWidth + x] = blendBilinear(p00, p10, p01, p11, dx, dy)
                    }
                }
            }
            return Bitmap(out, dstWidth, dstHeight, src.config, true)
        }

        private fun blendChannel(a: Int, b: Int, c: Int, d: Int, dx: Float, dy: Float): Int {
            val top = a + (b - a) * dx
            val bottom = c + (d - c) * dx
            return (top + (bottom - top) * dy + 0.5f).toInt().coerceIn(0, 255)
        }

        private fun blendBilinear(p00: Int, p10: Int, p01: Int, p11: Int, dx: Float, dy: Float): Int {
            val a = blendChannel(
                (p00 ushr 24) and 0xFF, (p10 ushr 24) and 0xFF,
                (p01 ushr 24) and 0xFF, (p11 ushr 24) and 0xFF, dx, dy
            )
            val r = blendChannel(
                (p00 ushr 16) and 0xFF, (p10 ushr 16) and 0xFF,
                (p01 ushr 16) and 0xFF, (p11 ushr 16) and 0xFF, dx, dy
            )
            val g = blendChannel(
                (p00 ushr 8) and 0xFF, (p10 ushr 8) and 0xFF,
                (p01 ushr 8) and 0xFF, (p11 ushr 8) and 0xFF, dx, dy
            )
            val bl = blendChannel(
                p00 and 0xFF, p10 and 0xFF,
                p01 and 0xFF, p11 and 0xFF, dx, dy
            )
            return (a shl 24) or (r shl 16) or (g shl 8) or bl
        }
    }
}

private fun normalizePixel(color: Int, config: Bitmap.Config): Int {
    return when (config) {
        Bitmap.Config.ALPHA_8 -> color and -0x1000000
        Bitmap.Config.RGB_565 -> fromRgb565(toRgb565(color))
        Bitmap.Config.ARGB_4444 -> fromArgb4444(toArgb4444(color))
        else -> color
    }
}

private fun toRgb565(color: Int): Int {
    val r = ((color ushr 16) and 0xFF) shr 3
    val g = ((color ushr 8) and 0xFF) shr 2
    val b = (color and 0xFF) shr 3
    return (r shl 11) or (g shl 5) or b
}

private fun fromRgb565(value: Int): Int {
    val r5 = (value ushr 11) and 0x1F
    val g6 = (value ushr 5) and 0x3F
    val b5 = value and 0x1F
    val r = (r5 shl 3) or (r5 shr 2)
    val g = (g6 shl 2) or (g6 shr 4)
    val b = (b5 shl 3) or (b5 shr 2)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

private fun toArgb4444(color: Int): Int {
    val a = ((color ushr 24) and 0xFF) shr 4
    val r = ((color ushr 16) and 0xFF) shr 4
    val g = ((color ushr 8) and 0xFF) shr 4
    val b = (color and 0xFF) shr 4
    return (a shl 12) or (r shl 8) or (g shl 4) or b
}

private fun fromArgb4444(value: Int): Int {
    val a4 = (value ushr 12) and 0xF
    val r4 = (value ushr 8) and 0xF
    val g4 = (value ushr 4) and 0xF
    val b4 = value and 0xF
    val a = (a4 shl 4) or a4
    val r = (r4 shl 4) or r4
    val g = (g4 shl 4) or g4
    val b = (b4 shl 4) or b4
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}
