package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import com.example.brushengine.exporters.AbrBrushExporter
import com.example.brushengine.exporters.BrushParamAnalyzer
import com.example.brushengine.exporters.SutBrushExporter
import com.example.brushengine.importers.AbrBrushImporter
import com.example.brushengine.importers.ImportCompatibilityLevel
import com.example.brushengine.importers.SutBrushImporter
import com.example.model.BrushEdgeMode
import com.example.model.BrushPreset
import com.example.model.BrushTipShape
import com.example.model.DocumentSettings
import com.example.model.GrainType
import com.example.model.Layer
import com.example.state.EditorState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BrushEngineAndExportTest {

    @Test
    fun strokeRendererHandlesAllFourEdgeStatesWithDistinctFalloff() {
        val renderer = StrokeRenderer()
        val size = 128

        fun renderStampAlphaProfile(mode: BrushEdgeMode, id: Long): IntArray {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val preset = BrushPreset(
                id = id,
                name = mode.label,
                size = 64f,
                opacity = 1f,
                flow = 1f,
                spacing = 0.25f,
                hardness = mode.targetHardness,
                tipShape = if (mode == BrushEdgeMode.DIFU) BrushTipShape.AIRBRUSH else BrushTipShape.ROUND,
                color = androidx.compose.ui.graphics.Color(0xFF102030),
                edgeMode = mode
            )
            renderer.begin(bmp, preset, smoothing = 0f)
            renderer.addPoint(64f, 64f, 1f, 0f)
            renderer.end()

            val row = IntArray(size)
            for (x in 0 until size) {
                row[x] = Color.alpha(bmp.getPixel(x, 64))
            }
            bmp.recycle()
            return row
        }

        val duraRow = renderStampAlphaProfile(BrushEdgeMode.DURA, 1L)
        val regularRow = renderStampAlphaProfile(BrushEdgeMode.REGULAR, 2L)
        val suaveRow = renderStampAlphaProfile(BrushEdgeMode.SUAVE, 3L)
        val difuRow = renderStampAlphaProfile(BrushEdgeMode.DIFU, 4L)

        // Center must be inked in all modes
        assertTrue(duraRow[64] > 200)
        assertTrue(regularRow[64] > 180)
        assertTrue(suaveRow[64] > 120)
        assertTrue(difuRow[64] > 20)

        // DURA retains high alpha near the border whereas DIFU tapers smoothly outward
        assertTrue(duraRow[90] > difuRow[90])
        assertTrue(difuRow[64] > difuRow[80])
        assertTrue(difuRow[80] > difuRow[95])
        assertTrue(regularRow[84] >= suaveRow[84])
    }

    @Test
    fun strokeRendererRespectsAlphaLockAndSelectionClip() {
        val renderer = StrokeRenderer()
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint().apply { color = Color.RED }
        canvas.drawRect(0f, 0f, 32f, 64f, p)

        val clip = Path().apply {
            addRect(0f, 0f, 64f, 32f, Path.Direction.CW)
        }
        val preset = BrushPreset(
            id = 10L,
            name = "Lock Test",
            size = 40f,
            opacity = 1f,
            flow = 1f,
            hardness = 1f,
            color = androidx.compose.ui.graphics.Color(0xFF0000FF),
            edgeMode = BrushEdgeMode.DURA
        )

        renderer.begin(
            layer = bmp,
            preset = preset,
            smoothing = 0f,
            alphaLocked = true,
            selectionPath = clip
        )
        renderer.addPoint(16f, 16f, 1f, 0f)
        renderer.addPoint(48f, 48f, 1f, 0f)
        renderer.end()

        // Pixel at (48, 16) was transparent -> alphaLocked must keep it transparent
        assertEquals(0, Color.alpha(bmp.getPixel(48, 16)))
        // Pixel at (16, 48) is outside selection clip -> must stay original RED
        assertEquals(Color.RED, bmp.getPixel(16, 48))
        // Pixel at (16, 16) is inside painted area AND selection -> must become BLUE
        assertEquals(Color.BLUE, bmp.getPixel(16, 16))
        bmp.recycle()
    }

    @Test
    fun abrExportAndImportRoundTripPreservesShapeAndParameters() {
        val original = BrushPreset(
            id = 20L,
            name = "Acuarela Pro ABR",
            size = 84f,
            opacity = 0.85f,
            flow = 0.55f,
            hardness = 0.35f,
            spacing = 0.14f,
            roundness = 0.72f,
            angle = 25f,
            scatter = 0.22f,
            scatterCount = 2,
            jitterSize = 0.15f,
            jitterAngle = 0.3f,
            grain = GrainType.PAPER,
            grainDepth = 0.5f,
            grainScale = 1.4f,
            grainMoving = true,
            wetEdges = true,
            wetEdgesIntensity = 0.65f,
            pressureSensitivity = 1.3f,
            minSizeRatio = 0.2f,
            pressureOpacity = 0.5f,
            smoothing = 0.45f,
            followStroke = true,
            tipShape = BrushTipShape.ELLIPSE,
            edgeMode = BrushEdgeMode.SUAVE
        )

        val baos = ByteArrayOutputStream()
        AbrBrushExporter.exportBrush(original, baos)
        val abrBytes = baos.toByteArray()
        assertTrue(abrBytes.size > 100)

        val importer = AbrBrushImporter()
        val result = importer.importBrush(ByteArrayInputStream(abrBytes), "acuarela_pro.abr")
        assertEquals(ImportCompatibilityLevel.FULL, result.status)
        assertEquals(1, result.brushes.size)

        val imported = result.brushes.first()
        assertEquals("Acuarela Pro ABR", imported.name)
        assertEquals(84f, imported.diameter, 2f)
        assertEquals(0.14f, imported.spacingRatio, 0.03f)
        assertEquals(0.35f, imported.tip.hardness, 0.08f)
        assertEquals(0.55f, imported.flow, 0.05f)
        assertEquals(BrushEdgeMode.SUAVE, imported.edgeMode)
        assertEquals(GrainType.PAPER, imported.grainType)
        assertTrue(imported.wetEdges)
        assertNotNull(imported.tip.sampledMask)
        assertTrue((imported.tip.sampledMask?.width ?: 0) >= 64)
    }

    @Test
    fun sutExportAndImportRoundTripPreservesCspParametersAndMask() {
        val original = BrushPreset(
            id = 30L,
            name = "Pluma Manga G-Pen",
            size = 42f,
            opacity = 0.95f,
            flow = 0.9f,
            hardness = 0.96f,
            spacing = 0.08f,
            roundness = 1.0f,
            angle = 12f,
            smoothing = 0.62f,
            pressureSensitivity = 1.6f,
            minSizeRatio = 0.08f,
            dynamicsSizeEnabled = true,
            dynamicsOpacityEnabled = false,
            dynamicsFlowEnabled = true,
            followStroke = true,
            grain = GrainType.CHARCOAL,
            grainDepth = 0.4f,
            grainScale = 1.1f,
            wetEdges = false,
            tipShape = BrushTipShape.SQUARE,
            edgeMode = BrushEdgeMode.DURA
        )

        val baos = ByteArrayOutputStream()
        SutBrushExporter.exportBrush(original, baos)
        val sutBytes = baos.toByteArray()
        assertTrue(String(sutBytes, 0, 15, Charsets.US_ASCII).startsWith("SQLite format 3"))

        val importer = SutBrushImporter()
        val result = importer.importBrush(ByteArrayInputStream(sutBytes), "gpen_manga.sut")
        assertEquals(ImportCompatibilityLevel.FULL, result.status)
        assertEquals(1, result.brushes.size)

        val imported = result.brushes.first()
        assertEquals("Pluma Manga G-Pen", imported.name)
        assertEquals(42f, imported.diameter, 1f)
        assertEquals(0.62f, imported.stabilizationWeight, 0.03f)
        assertEquals(0.9f, imported.flow, 0.03f)
        assertEquals(BrushEdgeMode.DURA, imported.edgeMode)
        assertEquals(GrainType.CHARCOAL, imported.grainType)
        assertNotNull(imported.tip.sampledMask)
    }

    @Test
    fun brushParamAnalyzerInfersEdgeModesFromTips() {
        val difuTip = BrushParamAnalyzer.buildCanonicalTipMask(
            BrushPreset(
                id = 40L,
                name = "Aerógrafo",
                size = 96f,
                hardness = 0.02f,
                tipShape = BrushTipShape.AIRBRUSH,
                edgeMode = BrushEdgeMode.DIFU
            ),
            targetSize = 96
        )
        val analysis = BrushParamAnalyzer.analyzeTipBitmap(difuTip)
        assertTrue(
            "Expected soft edge mode for airbrush tip, got ${analysis.estimatedEdgeMode}",
            analysis.estimatedEdgeMode == BrushEdgeMode.DIFU || analysis.estimatedEdgeMode == BrushEdgeMode.SUAVE
        )
        assertTrue(analysis.estimatedHardness < 0.45f)
        difuTip.recycle()
    }

    @Test
    fun floodFillDilationAndMagicWandWorkCleanly() {
        val engine = DrawingEngine()
        val layer = Layer(id = 50L, name = "Capa")
        val bmp = engine.ensureLayerBitmap(layer, 80, 80)
        val canvas = android.graphics.Canvas(bmp)
        val borderPaint = android.graphics.Paint().apply {
            color = Color.BLACK
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRect(10f, 10f, 70f, 70f, borderPaint)

        engine.executeFloodFill(
            layer = layer,
            docWidth = 80,
            docHeight = 80,
            startX = 40,
            startY = 40,
            fillColor = androidx.compose.ui.graphics.Color(0xFF00AAFF),
            tolerance = 16f,
            areaScaling = 1
        )
        assertEquals(0xFF00AAFF.toInt(), bmp.getPixel(40, 40))
        assertEquals(0, Color.alpha(bmp.getPixel(2, 2)))

        val wandPts = engine.findMagicWandSelection(layer, 80, 80, 40, 40, tolerance = 20f)
        assertNotNull(wandPts)
        assertTrue((wandPts?.size ?: 0) >= 3)
        bmp.recycle()
    }

    @Test
    fun editorStateMaskUndoRedoRestoresMaskBitmap() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val editorState = EditorState(context)
        editorState.createNewDocument(DocumentSettings(64, 64, 150), "Mask Undo")
        val doc = editorState.document!!
        val activeId = doc.activeLayerId
        editorState.addLayerMask(activeId)
        val mask = editorState.document!!.layers.find { it.id == activeId }?.maskBitmap!!
        assertEquals(Color.WHITE, mask.getPixel(32, 32))

        // Paint on layer and undo/redo cleanly with active mask attached
        editorState.onTouchDown(Offset(20f, 20f), 1f)
        editorState.onTouchMove(Offset(44f, 44f), 1f)
        editorState.onTouchUp()
        assertFalse(mask.isRecycled)
        assertTrue(editorState.canUndo)

        editorState.undo()
        assertTrue(editorState.canRedo)
        val restoredMask = editorState.document!!.layers.find { it.id == activeId }?.maskBitmap!!
        assertFalse(restoredMask.isRecycled)

        editorState.redo()
        val redoneMask = editorState.document!!.layers.find { it.id == activeId }?.maskBitmap!!
        assertFalse(redoneMask.isRecycled)
    }

    @Test
    fun abrImporterDecodesPhotoshopCcPaddedSampPatternCurveAndBlendMode() {
        val grainBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                val lum = if ((x / 4 + y / 4) % 2 == 0) 220 else 70
                grainBitmap.setPixel(x, y, Color.argb(lum, lum, lum, lum))
            }
        }
        val original = BrushPreset(
            id = 60L,
            name = "Carboncillo PS CC",
            size = 48f,
            opacity = 0.9f,
            flow = 0.7f,
            hardness = 0.75f,
            spacing = 0.1f,
            brushBlendMode = com.example.model.BlendMode.MULTIPLY,
            pressureCurveExponent = 1.85f,
            grain = GrainType.CHARCOAL,
            grainDepth = 0.65f,
            grainScale = 1.2f,
            grainMoving = true,
            customGrainBitmap = grainBitmap,
            tipShape = BrushTipShape.FLAT_BRISTLE,
            edgeMode = BrushEdgeMode.REGULAR
        )

        val exported = ByteArrayOutputStream()
        AbrBrushExporter.exportBrush(original, exported)
        val rawAbr = exported.toByteArray()

        // Verificar que la importación del ABR con 8BIMpatt + Crv + BlnM recupera todo con fidelidad
        val result = AbrBrushImporter().importBrush(ByteArrayInputStream(rawAbr), "ps_cc_brush.abr")
        assertEquals(ImportCompatibilityLevel.FULL, result.status)
        assertEquals(1, result.brushes.size)

        val imported = result.brushes.first()
        assertEquals(com.example.brushengine.blending.BrushBlendMode.MULTIPLY, imported.blendMode)
        assertTrue(
            "Expected firm curve exponent > 1.3, got ${imported.pressureCurveExponent}",
            imported.pressureCurveExponent > 1.3f
        )
        assertNotNull("Expected custom grain texture extracted from 8BIMpatt", imported.customGrainBitmap)
        assertNotNull(imported.importAnalysisSummary)
        assertTrue(imported.importAnalysisSummary!!.contains("Multiplicar"))
        assertTrue(imported.importAnalysisSummary!!.contains("Textura real"))

        // También probar decodificación de cabecera 'samp' estilo Photoshop CC con 264 bytes de relleno tras el ID
        val ccPaddedAbr = buildPhotoshopCcPaddedAbrSample(32, 32)
        val ccRes = AbrBrushImporter().importBrush(ByteArrayInputStream(ccPaddedAbr), "cc_padded.abr")
        assertEquals(ImportCompatibilityLevel.FULL, ccRes.status)
        assertEquals(1, ccRes.brushes.size)
        assertNotNull(ccRes.brushes.first().tip.sampledMask)

        grainBitmap.recycle()
    }

    @Test
    fun sutImporterParsesCelsysColumnsCurveBlobAndSeparatesTextureRow() {
        val grainBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                val lum = ((x * 7 + y * 13) % 255)
                grainBitmap.setPixel(x, y, Color.argb(lum, lum, lum, lum))
            }
        }
        val original = BrushPreset(
            id = 70L,
            name = "Acuarela CSP Real",
            size = 54f,
            opacity = 0.8f,
            flow = 0.6f,
            hardness = 0.35f,
            spacing = 0.08f,
            brushBlendMode = com.example.model.BlendMode.SCREEN,
            pressureCurveExponent = 0.55f,
            grain = GrainType.PAPER,
            grainDepth = 0.7f,
            grainScale = 1.3f,
            wetEdges = true,
            wetEdgesIntensity = 0.75f,
            customGrainBitmap = grainBitmap,
            tipShape = BrushTipShape.ROUND,
            edgeMode = BrushEdgeMode.SUAVE
        )

        val baos = ByteArrayOutputStream()
        SutBrushExporter.exportBrush(original, baos)
        val sutBytes = baos.toByteArray()

        val result = SutBrushImporter().importBrush(ByteArrayInputStream(sutBytes), "acuarela_csp.sut")
        assertEquals(ImportCompatibilityLevel.FULL, result.status)
        // Debe producir 1 solo pincel (la segunda fila MaterialFile es textura, no pincel duplicado)
        assertEquals(1, result.brushes.size)

        val imported = result.brushes.first()
        assertEquals(com.example.brushengine.blending.BrushBlendMode.SCREEN, imported.blendMode)
        assertTrue(
            "Expected soft curve exponent < 0.8, got ${imported.pressureCurveExponent}",
            imported.pressureCurveExponent < 0.8f
        )
        assertNotNull("Expected custom grain texture extracted from MaterialFile", imported.customGrainBitmap)
        assertTrue(imported.wetEdges)
        assertNotNull(imported.importAnalysisSummary)
        assertTrue(imported.importAnalysisSummary!!.contains("Textura real"))

        grainBitmap.recycle()
    }

    @Test
    fun strokeRendererAppliesCustomGrainAndPressureCurveExponent() {
        val renderer = StrokeRenderer()
        val grainBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                val alpha = if ((x + y) % 4 == 0) 240 else 30
                grainBitmap.setPixel(x, y, Color.argb(alpha, 255, 255, 255))
            }
        }

        val softCurvePreset = BrushPreset(
            id = 80L,
            name = "Custom Tex Soft Curve",
            size = 50f,
            opacity = 1f,
            flow = 1f,
            hardness = 0.95f,
            grain = GrainType.PAPER,
            grainDepth = 0.9f,
            customGrainBitmap = grainBitmap,
            pressureCurveExponent = 0.5f,
            edgeMode = BrushEdgeMode.DURA,
            color = androidx.compose.ui.graphics.Color(0xFF000000)
        )
        val firmCurvePreset = softCurvePreset.copy(id = 81L, pressureCurveExponent = 2.2f)

        val bmpSoft = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        renderer.begin(bmpSoft, softCurvePreset, smoothing = 0f)
        renderer.addPoint(48f, 48f, 0.35f, 0f)
        renderer.end()

        val bmpFirm = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        renderer.begin(bmpFirm, firmCurvePreset, smoothing = 0f)
        renderer.addPoint(48f, 48f, 0.35f, 0f)
        renderer.end()

        var softCount = 0
        var firmCount = 0
        for (y in 0 until 96) {
            for (x in 0 until 96) {
                if (Color.alpha(bmpSoft.getPixel(x, y)) > 16) softCount++
                if (Color.alpha(bmpFirm.getPixel(x, y)) > 16) firmCount++
            }
        }
        assertTrue("Soft curve at 0.35 pressure should produce wider dab than firm curve", softCount > firmCount)

        bmpSoft.recycle()
        bmpFirm.recycle()
        grainBitmap.recycle()
    }

    private fun buildPhotoshopCcPaddedAbrSample(w: Int, h: Int): ByteArray {
        val sampleId = "cc_tip_01"
        val idBytes = sampleId.toByteArray(Charsets.US_ASCII)
        val rawPixels = ByteArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val dx = x - w / 2f
            val dy = y - h / 2f
            if (dx * dx + dy * dy < (w * 0.4f) * (w * 0.4f)) 240.toByte() else 0
        }
        val itemBaos = ByteArrayOutputStream()
        val itemOut = java.io.DataOutputStream(itemBaos)
        itemOut.writeByte(idBytes.size)
        itemOut.write(idBytes)
        // 264 bytes de cabecera extra típica de Photoshop CC antes de top/left/bottom/right
        itemOut.write(ByteArray(264))
        itemOut.writeInt(0)
        itemOut.writeInt(0)
        itemOut.writeInt(h)
        itemOut.writeInt(w)
        itemOut.writeShort(8)
        itemOut.writeByte(0) // raw uncompressed
        itemOut.write(rawPixels)
        itemOut.flush()
        val itemBytes = itemBaos.toByteArray()

        val sampBaos = ByteArrayOutputStream()
        val sampOut = java.io.DataOutputStream(sampBaos)
        sampOut.writeInt(itemBytes.size)
        sampOut.write(itemBytes)
        sampOut.flush()
        val sampPayload = sampBaos.toByteArray()

        val abr = ByteArrayOutputStream()
        val out = java.io.DataOutputStream(abr)
        out.writeShort(6)
        out.writeShort(2)
        out.writeBytes("8BIMsamp")
        out.writeInt(sampPayload.size)
        out.write(sampPayload)
        if (sampPayload.size % 2 != 0) out.writeByte(0)
        out.flush()
        return abr.toByteArray()
    }
}
