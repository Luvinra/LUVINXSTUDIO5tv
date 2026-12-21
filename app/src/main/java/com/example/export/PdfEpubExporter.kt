package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import com.example.model.Document
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Comic, Manga & Illustration Exporter for PDF and EPUB format.
 *
 * Supports:
 * - High-DPI Print-ready PDF documents (Single page or multi-page fanzine / illustration book)
 * - Standard Japanese Manga B5 / A4 / US Comic trim margins & page numbering
 * - Standards-compliant Fixed-Layout EPUB 3.0 packaging with manga right-to-left (RTL) or western (LTR) page progression
 */
object PdfEpubExporter {

    enum class PdfPageSize(val label: String, val widthPt: Int, val heightPt: Int) {
        CANVAS_MATCH("Tamaño Lienzo 1:1", 0, 0),
        A4_PRINT("A4 Impresión (595 x 842 pt)", 595, 842),
        B5_MANGA("B5 Manga Japonés (516 x 729 pt)", 516, 729),
        US_COMIC("Cómic Americano (477 x 738 pt)", 477, 738)
    }

    /**
     * Exports the project or page list into a high-quality PDF document.
     */
    suspend fun exportToPdf(
        document: Document,
        pages: List<Bitmap>,
        outputFile: File,
        pageSize: PdfPageSize = PdfPageSize.CANVAS_MATCH,
        includePageNumbers: Boolean = true,
        author: String = "LIVINXSTUDIO Creator"
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val pdfDoc = PdfDocument()

            for (pageIndex in pages.indices) {
                val pageBmp = pages[pageIndex]
                val (pageWidth, pageHeight) = if (pageSize == PdfPageSize.CANVAS_MATCH) {
                    Pair(pageBmp.width, pageBmp.height)
                } else {
                    Pair(pageSize.widthPt, pageSize.heightPt)
                }

                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
                val page = pdfDoc.startPage(pageInfo)
                val canvas = page.canvas

                // Background
                canvas.drawColor(Color.WHITE)

                // Scale and center illustration bitmap
                val destRect = if (pageSize == PdfPageSize.CANVAS_MATCH) {
                    Rect(0, 0, pageWidth, pageHeight)
                } else {
                    val scale = minOf(
                        (pageWidth - 36f) / pageBmp.width,
                        (pageHeight - 54f) / pageBmp.height
                    )
                    val fitW = (pageBmp.width * scale).toInt()
                    val fitH = (pageBmp.height * scale).toInt()
                    val offsetX = (pageWidth - fitW) / 2
                    val offsetY = ((pageHeight - fitH) / 2) - 8
                    Rect(offsetX, offsetY, offsetX + fitW, offsetY + fitH)
                }

                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(pageBmp, null, destRect, paint)

                // Page numbering footer if requested
                if (includePageNumbers && pages.size > 1) {
                    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.DKGRAY
                        textSize = 10f
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("${pageIndex + 1}", pageWidth / 2f, pageHeight - 16f, footerPaint)
                }

                pdfDoc.finishPage(page)
            }

            FileOutputStream(outputFile).use { fos ->
                pdfDoc.writeTo(fos)
                fos.flush()
            }
            pdfDoc.close()

            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Exports a Fixed-Layout EPUB 3.0 package (.epub) ready for digital comic readers.
     */
    suspend fun exportToEpub(
        document: Document,
        pages: List<Bitmap>,
        outputFile: File,
        bookTitle: String = document.name,
        isMangaRtl: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            FileOutputStream(outputFile).use { fos ->
                val zipOut = ZipOutputStream(fos)

                // 1. mimetype file must be stored uncompressed (STORED) as first entry
                val mimeBytes = "application/epub+zip".toByteArray(Charsets.US_ASCII)
                val mimeEntry = ZipEntry("mimetype").apply {
                    method = ZipEntry.STORED
                    size = mimeBytes.size.toLong()
                    compressedSize = mimeBytes.size.toLong()
                    val crc = CRC32()
                    crc.update(mimeBytes)
                    setCrc(crc.value)
                }
                zipOut.putNextEntry(mimeEntry)
                zipOut.write(mimeBytes)
                zipOut.closeEntry()

                // 2. META-INF/container.xml
                val containerXml = """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
    <rootfiles>
        <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
    </rootfiles>
</container>""".trimIndent()
                writeZipEntry(zipOut, "META-INF/container.xml", containerXml.toByteArray(Charsets.UTF_8))

                // 3. Write Pages Images and XHTML wrappers
                val width = document.settings.width
                val height = document.settings.height

                val manifestItems = StringBuilder()
                val spineItems = StringBuilder()

                for (idx in pages.indices) {
                    val pageNum = idx + 1
                    val imgBytes = ByteArrayOutputStream()
                    pages[idx].compress(Bitmap.CompressFormat.JPEG, 92, imgBytes)
                    writeZipEntry(zipOut, "OEBPS/images/page_$pageNum.jpg", imgBytes.toByteArray())

                    // XHTML wrapper
                    val xhtmlContent = """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<head>
    <meta charset="utf-8"/>
    <meta name="viewport" content="width=$width, height=$height"/>
    <title>Página $pageNum</title>
    <style type="text/css">
        body { margin: 0; padding: 0; background-color: #000000; text-align: center; }
        img { width: 100vw; height: 100vh; object-fit: contain; }
    </style>
</head>
<body>
    <img src="images/page_$pageNum.jpg" alt="Página $pageNum"/>
</body>
</html>""".trimIndent()
                    writeZipEntry(zipOut, "OEBPS/page_$pageNum.xhtml", xhtmlContent.toByteArray(Charsets.UTF_8))

                    manifestItems.append("        <item id=\"img_$pageNum\" href=\"images/page_$pageNum.jpg\" media-type=\"image/jpeg\"/>\n")
                    manifestItems.append("        <item id=\"page_$pageNum\" href=\"page_$pageNum.xhtml\" media-type=\"application/xhtml+xml\"/>\n")
                    spineItems.append("        <itemref idref=\"page_$pageNum\"/>\n")
                }

                // 4. Navigation Document (nav.xhtml)
                val navXhtml = """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<head><title>Índice</title></head>
<body>
    <nav epub:type="toc" id="toc">
        <h1>Índice de Páginas</h1>
        <ol>
            <li><a href="page_1.xhtml">Portada / Inicio</a></li>
        </ol>
    </nav>
</body>
</html>""".trimIndent()
                writeZipEntry(zipOut, "OEBPS/nav.xhtml", navXhtml.toByteArray(Charsets.UTF_8))

                // 5. Package OPF (content.opf)
                val pageProgression = if (isMangaRtl) "page-progression-direction=\"rtl\"" else "page-progression-direction=\"ltr\""
                val contentOpf = """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" unique-identifier="pub-id" version="3.0" prefix="rendition: http://www.idpf.org/vocab/rendition/#">
    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
        <dc:identifier id="pub-id">urn:uuid:${document.id}</dc:identifier>
        <dc:title>$bookTitle</dc:title>
        <dc:language>es</dc:language>
        <dc:creator>LIVINXSTUDIO</dc:creator>
        <meta property="dcterms:modified">${java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())}</meta>
        <meta property="rendition:layout">pre-paginated</meta>
        <meta property="rendition:orientation">auto</meta>
        <meta property="rendition:spread">auto</meta>
    </metadata>
    <manifest>
        <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
$manifestItems
    </manifest>
    <spine $pageProgression>
$spineItems
    </spine>
</package>""".trimIndent()
                writeZipEntry(zipOut, "OEBPS/content.opf", contentOpf.toByteArray(Charsets.UTF_8))

                zipOut.finish()
                zipOut.flush()
            }
            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeZipEntry(zipOut: ZipOutputStream, path: String, data: ByteArray) {
        val entry = ZipEntry(path)
        zipOut.putNextEntry(entry)
        zipOut.write(data)
        zipOut.closeEntry()
    }
}
