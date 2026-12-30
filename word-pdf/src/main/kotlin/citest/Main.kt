package citest

import android.graphics.Bitmap
import com.paperknifeplus.app.data.docx.DocxWriter
import com.paperknifeplus.app.data.docx.PdfToDocx
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import javax.imageio.ImageIO
import kotlin.system.exitProcess

/**
 * Desktop CLI that runs PaperKnife+'s PDF -> DOCX conversion core on a JVM.
 *
 * Usage: citest.MainKt <input.pdf> <output.docx> <pagesDir>
 *
 * pagesDir must contain page-000.png, page-001.png, ... rendered at 150 dpi
 * (see scripts/render_pages.py). The bitmaps are fed to PdfToDocx through the
 * same pageBitmapProvider callback the Android app uses.
 */
fun main(args: Array<String>) {
    if (args.size < 3) {
        System.err.println("Usage: citest.MainKt <input.pdf> <output.docx> <pagesDir>")
        exitProcess(2)
    }
    val inputFile = File(args[0])
    val outputFile = File(args[1])
    val pagesDir = File(args[2])

    if (!inputFile.isFile) {
        System.err.println("Error: input PDF not found: ${inputFile.path}")
        exitProcess(2)
    }
    if (!pagesDir.isDirectory) {
        System.err.println("Error: pages directory not found: ${pagesDir.path}")
        exitProcess(2)
    }

    var exitCode = 0
    var document: PDDocument? = null
    try {
        document = try {
            PDDocument.load(FileInputStream(inputFile))
        } catch (t: Throwable) {
            System.err.println("Error: failed to load PDF '${inputFile.path}': ${t.message}")
            t.printStackTrace(System.err)
            exitCode = 1
            null
        }

        if (document != null) {
            val pageCount = document.numberOfPages
            val missing = ArrayList<File>()
            for (pageIndex in 0 until pageCount) {
                val pageFile = pageFile(pagesDir, pageIndex)
                if (!pageFile.isFile) missing.add(pageFile)
            }
            if (missing.isNotEmpty()) {
                System.err.println(
                    "Error: missing rendered page image(s) for ${inputFile.name}: " +
                        missing.joinToString(", ") { it.name } +
                        " (run scripts/render_pages.py <input.pdf> ${pagesDir.path} 150)"
                )
                exitCode = 2
            } else {
                var providerError: Throwable? = null
                val docx = try {
                    PdfToDocx.convert(
                        document,
                        onProgress = null,
                        pageBitmapProvider = { pageIndex, _ ->
                            try {
                                loadPageBitmap(pageFile(pagesDir, pageIndex))
                            } catch (t: Throwable) {
                                if (providerError == null) providerError = t
                                throw t
                            }
                        }
                    )
                } catch (t: Throwable) {
                    System.err.println("Error: PDF -> DOCX conversion failed: ${t.message}")
                    t.printStackTrace(System.err)
                    exitCode = 1
                    null
                }

                if (docx != null) {
                    val error = providerError
                    if (error != null) {
                        System.err.println("Error: failed to load page bitmap: ${error.message}")
                        error.printStackTrace(System.err)
                        exitCode = 1
                    } else {
                        outputFile.parentFile?.mkdirs()
                        FileOutputStream(outputFile).use { out ->
                            DocxWriter.write(docx, out)
                        }
                        println(
                            "Converted ${inputFile.name} -> ${outputFile.name} " +
                                "(${docx.pages.size} page(s), ${outputFile.length()} bytes)"
                        )
                    }
                }
            }
        }
    } catch (t: Throwable) {
        System.err.println("Error: unexpected failure: ${t.message}")
        t.printStackTrace(System.err)
        exitCode = 1
    } finally {
        if (document != null) {
            try {
                document.close()
            } catch (t: Throwable) {
                System.err.println("Warning: failed to close PDF: ${t.message}")
            }
        }
    }
    if (exitCode != 0) exitProcess(exitCode)
}

private fun pageFile(pagesDir: File, pageIndex: Int): File =
    File(pagesDir, String.format(Locale.ROOT, "page-%03d.png", pageIndex))

private fun loadPageBitmap(file: File): Bitmap {
    val image = ImageIO.read(file)
        ?: throw IOException("ImageIO.read returned null for ${file.path}")
    val width = image.width
    val height = image.height
    if (width <= 0 || height <= 0) {
        throw IOException("Invalid page image dimensions for ${file.path}: ${width}x$height")
    }
    val pixels = IntArray(width * height)
    image.getRGB(0, 0, width, height, pixels, 0, width)
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}
