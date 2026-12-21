package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.ui.graphics.Color
import com.example.brushengine.veyra.cache.VeyraBitmapPool
import com.example.export.PsdExporter
import com.example.layers.LayerCompositor
import com.example.model.BlendMode
import com.example.model.Document
import com.example.model.DocumentSettings
import com.example.model.Layer
import com.example.state.HistoryManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LargeProjectOptimizationTest {

    private fun createSolidLayerBitmap(w: Int, h: Int, colorArgb: Int): Bitmap {
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            eraseColor(colorArgb)
        }
    }

    @Test
    fun historyManager_40Layers_usesCoWAndRegionPatch_andEvictsCleanly() {
        val pool = VeyraBitmapPool(maxPoolSizeBytes = 32L * 1024L * 1024L)
        val history = HistoryManager(pool)

        val w = 256
        val h = 256
        val layers = (1..40).map { i ->
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            if (i <= 10) {
                bmp.eraseColor(android.graphics.Color.argb(255, i * 20, 80, 120))
            }
            Layer(id = i.toLong(), name = "Capa $i", bitmap = bmp)
        }
        var doc = Document(
            id = 100L,
            name = "Big 40",
            settings = DocumentSettings(width = w, height = h, backgroundColor = Color.White),
            layers = layers,
            activeLayerId = 5L
        )

        // Initial snapshot: 10 non-blank layers * 256KB = 2.5MB; 30 blank layers = 0 bytes
        history.saveState(doc)
        val baseMem = history.memoryUsageBytes
        assertEquals(10L * w * h * 4L, baseMem)

        val activeLayer = layers[4] // id = 5L
        val activeBmp = activeLayer.bitmap!!
        val beforeColor = activeBmp.getPixel(32, 32)

        // Draw 3 small sequential strokes on layer 5
        val patchRects = listOf(
            Rect(20, 20, 48, 48),
            Rect(60, 60, 88, 88),
            Rect(100, 100, 130, 130)
        )
        val paintColors = intArrayOf(
            android.graphics.Color.RED,
            android.graphics.Color.GREEN,
            android.graphics.Color.BLUE
        )
        val paint = Paint()

        for (step in patchRects.indices) {
            val r = patchRects[step]
            paint.color = paintColors[step]
            Canvas(activeBmp).drawRect(r, paint)
            history.markLayerLiveMutated(activeLayer.id)
            history.saveState(
                doc = doc,
                changedLayerIds = setOf(activeLayer.id),
                dirtyRect = r,
                maxSteps = 20
            )
        }

        val after3PatchesMem = history.memoryUsageBytes
        assertTrue(
            "Expected regional patch delta < 250KB, got ${after3PatchesMem - baseMem}",
            (after3PatchesMem - baseMem) < 250L * 1024L
        )

        // Helper to apply undo/redo cleanly
        fun undoAndApply() {
            val prevIdx = history.currentIndex
            assertTrue(history.undo())
            val res = history.restoreAt(history.currentIndex, prevIdx, doc) { rw, rh ->
                pool.acquire(rw, rh, Bitmap.Config.ARGB_8888)
            }
            assertNotNull(res)
            doc = res!!.first
        }

        fun redoAndApply() {
            val prevIdx = history.currentIndex
            assertTrue(history.redo())
            val res = history.restoreAt(history.currentIndex, prevIdx, doc) { rw, rh ->
                pool.acquire(rw, rh, Bitmap.Config.ARGB_8888)
            }
            assertNotNull(res)
            doc = res!!.first
        }

        // Undo step 3 -> restored to green at (70,70), original at (110,110)
        undoAndApply()
        var currentActiveBmp = doc.layers.first { it.id == 5L }.bitmap!!
        assertEquals(android.graphics.Color.GREEN, currentActiveBmp.getPixel(70, 70))
        assertEquals(beforeColor, currentActiveBmp.getPixel(110, 110))

        // Undo step 2
        undoAndApply()
        currentActiveBmp = doc.layers.first { it.id == 5L }.bitmap!!
        assertEquals(beforeColor, currentActiveBmp.getPixel(70, 70))

        // Undo step 1
        undoAndApply()
        currentActiveBmp = doc.layers.first { it.id == 5L }.bitmap!!
        assertEquals(beforeColor, currentActiveBmp.getPixel(32, 32))

        // Redo forward 2 steps -> red & green present
        redoAndApply()
        currentActiveBmp = doc.layers.first { it.id == 5L }.bitmap!!
        assertEquals(android.graphics.Color.RED, currentActiveBmp.getPixel(32, 32))

        redoAndApply()
        currentActiveBmp = doc.layers.first { it.id == 5L }.bitmap!!
        assertEquals(android.graphics.Color.GREEN, currentActiveBmp.getPixel(70, 70))

        // Force eviction of entry 0 (promoting entry 1) by saving with maxSteps = 2
        val r4 = Rect(140, 140, 160, 160)
        paint.color = android.graphics.Color.YELLOW
        Canvas(currentActiveBmp).drawRect(r4, paint)
        history.markLayerLiveMutated(5L)
        history.saveState(
            doc = doc,
            changedLayerIds = setOf(5L),
            dirtyRect = r4,
            maxSteps = 2
        )

        assertEquals(2, history.size)
        undoAndApply()
        currentActiveBmp = doc.layers.first { it.id == 5L }.bitmap!!
        assertEquals(beforeColor, currentActiveBmp.getPixel(150, 150))
        assertEquals(android.graphics.Color.GREEN, currentActiveBmp.getPixel(70, 70))
    }

    @Test
    fun drawingEngine_35LayersSandwichCacheAndDirtyRect_matchesReferenceCompositor() {
        val engine = DrawingEngine()
        val refCompositor = LayerCompositor()
        val w = 128
        val h = 128

        val layers = (1..35).map { idx ->
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val p = Paint()
            when (idx) {
                10 -> {
                    p.color = android.graphics.Color.argb(200, 30, 120, 220)
                    c.drawRect(10f, 10f, 100f, 100f, p)
                }
                11 -> {
                    p.color = android.graphics.Color.argb(255, 255, 80, 40)
                    c.drawCircle(60f, 60f, 45f, p)
                }
                18 -> {
                    p.color = android.graphics.Color.argb(180, 220, 200, 40)
                    c.drawRect(20f, 30f, 110f, 115f, p)
                }
                25 -> {
                    p.color = android.graphics.Color.argb(160, 40, 200, 90)
                    c.drawRect(40f, 20f, 115f, 95f, p)
                }
                else -> {
                    if (idx % 5 == 0) {
                        p.color = android.graphics.Color.argb(80, (idx * 7) % 255, 100, 180)
                        c.drawRect(idx.toFloat(), idx.toFloat(), (idx + 30).toFloat(), (idx + 30).toFloat(), p)
                    }
                }
            }
            Layer(
                id = idx.toLong(),
                name = "Layer $idx",
                bitmap = bmp,
                blendMode = when (idx) {
                    18 -> BlendMode.MULTIPLY
                    25 -> BlendMode.SCREEN
                    else -> BlendMode.NORMAL
                },
                opacity = if (idx == 18) 0.75f else 1f,
                clipToBelow = (idx == 11),
                isClippingMask = (idx == 11)
            )
        }

        val doc = Document(
            id = 202L,
            name = "35 Layers Blend Test",
            settings = DocumentSettings(width = w, height = h, backgroundColor = Color.White),
            layers = layers,
            activeLayerId = 18L
        )

        val versions = HashMap<Long, Int>()
        val engineOut = createSolidLayerBitmap(w, h, 0)
        val refOut = createSolidLayerBitmap(w, h, 0)

        // 1. Cold full composite
        engine.renderComposite(doc, engineOut, layerContentVersions = versions)
        refCompositor.compositeDocument(doc, refOut)
        assertBitmapsNear(refOut, engineOut, tolerance = 2)

        // 2. Dirty region edit on active layer 18 using sandwich + dirtyRect fast path
        val dirty = Rect(50, 50, 90, 90)
        val p = Paint().apply { color = android.graphics.Color.MAGENTA }
        Canvas(layers[17].bitmap!!).drawRect(dirty, p)
        versions[18L] = 2

        engine.renderComposite(
            document = doc,
            destBitmap = engineOut,
            layerContentVersions = versions,
            dirtyRect = dirty,
            previousComposite = engineOut
        )
        refCompositor.compositeDocument(doc, refOut)
        assertBitmapsNear(refOut, engineOut, tolerance = 2)

        // 3. Edit clipping mask layer 11 (with base 10) using sandwich cache
        val docClip = doc.copy(activeLayerId = 11L)
        Canvas(layers[10].bitmap!!).drawCircle(50f, 50f, 20f, Paint().apply { color = android.graphics.Color.CYAN })
        versions[11L] = 2

        engine.renderComposite(docClip, engineOut, layerContentVersions = versions)
        refCompositor.compositeDocument(docClip, refOut)
        assertBitmapsNear(refOut, engineOut, tolerance = 2)
    }

    @Test
    fun psdExporter_streamingMultiLayerExport_writesValidPsdAndCleansTempFiles() = runBlocking {
        val outDir = kotlin.io.path.createTempDirectory("psd_test").toFile()
        val outFile = File(outDir, "sample.psd")

        val w = 96
        val h = 64
        val layers = (1..8).map { i ->
            Layer(
                id = i.toLong(),
                name = "Layer_$i",
                bitmap = createSolidLayerBitmap(w, h, android.graphics.Color.argb(255, i * 25, 90, 140)),
                blendMode = if (i == 4) BlendMode.MULTIPLY else BlendMode.NORMAL,
                opacity = 0.8f
            )
        }
        val doc = Document(
            id = 505L,
            name = "PSD Stream Test",
            settings = DocumentSettings(width = w, height = h, dpi = 300, backgroundColor = Color.White),
            layers = layers,
            activeLayerId = 1L
        )
        val composite = createSolidLayerBitmap(w, h, android.graphics.Color.WHITE)

        val res = PsdExporter.exportToPsd(doc, composite, outFile)
        assertTrue(res.isSuccess)
        assertTrue(outFile.exists())
        assertTrue(outFile.length() > 1000L)

        // Ensure no leaked .tmp files remain
        val leftoverTemps = outDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
        assertTrue("Leftover temp files: $leftoverTemps", leftoverTemps.isEmpty())

        // Validate PSD Header & Section offsets
        DataInputStream(FileInputStream(outFile)).use { dis ->
            val sig = ByteArray(4)
            dis.readFully(sig)
            assertEquals("8BPS", String(sig))
            assertEquals(1, dis.readUnsignedShort()) // version
            dis.skipBytes(6) // reserved
            assertEquals(4, dis.readUnsignedShort()) // channels
            assertEquals(h, dis.readInt())
            assertEquals(w, dis.readInt())
            assertEquals(8, dis.readUnsignedShort()) // depth
            assertEquals(3, dis.readUnsignedShort()) // RGB
            assertEquals(0, dis.readInt()) // color mode data len
            val imageResLen = dis.readInt()
            assertTrue(imageResLen > 0)
            dis.skipBytes(imageResLen)

            val layerAndMaskLen = dis.readInt()
            assertTrue(layerAndMaskLen > 8)
            val layerInfoLen = dis.readInt()
            assertTrue(layerInfoLen > 0)
            val psdLayerCount = dis.readUnsignedShort()
            assertEquals(8, psdLayerCount)
        }

        outDir.deleteRecursively()
        Unit
    }

    private fun assertBitmapsNear(expected: Bitmap, actual: Bitmap, tolerance: Int) {
        assertEquals(expected.width, actual.width)
        assertEquals(expected.height, actual.height)
        val count = expected.width * expected.height
        val expPx = IntArray(count)
        val actPx = IntArray(count)
        expected.getPixels(expPx, 0, expected.width, 0, 0, expected.width, expected.height)
        actual.getPixels(actPx, 0, actual.width, 0, 0, actual.width, actual.height)

        for (i in 0 until count) {
            val e = expPx[i]
            val a = actPx[i]
            val da = abs(((e ushr 24) and 0xFF) - ((a ushr 24) and 0xFF))
            val dr = abs(((e ushr 16) and 0xFF) - ((a ushr 16) and 0xFF))
            val dg = abs(((e ushr 8) and 0xFF) - ((a ushr 8) and 0xFF))
            val db = abs((e and 0xFF) - (a and 0xFF))
            assertFalse(
                "Pixel mismatch at idx=$i exp=0x${Integer.toHexString(e)} act=0x${Integer.toHexString(a)}",
                da > tolerance || dr > tolerance || dg > tolerance || db > tolerance
            )
        }
    }
}
