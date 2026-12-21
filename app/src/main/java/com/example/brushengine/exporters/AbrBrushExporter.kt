package com.example.brushengine.exporters

import android.graphics.Bitmap
import com.example.model.BrushPreset
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.OutputStream
import kotlin.math.pow

/**
 * Exportador binario de pinceles de Adobe Photoshop (.ABR v6.2).
 * Escribe:
 * - '8BIMsamp': máscara muestreada de 8 bits con compresión PackBits RLE por línea
 * - '8BIMpatt': texturas reales de papel/grano incrustadas cuando están presentes
 * - '8BIMdesc': ActionDescriptor v16 completo con diámetro, espaciado, dureza, redondez, ángulo,
 *   dispersión, flujo, curva de presión ('pCrv' + 'Pt  '), modo de fusión ('Bmd '/'BlnM'),
 *   textura ('Txtr'), grano, bordes húmedos y estado Dura/Regular/Suave/Difu.
 */
object AbrBrushExporter {

    fun exportBrush(preset: BrushPreset, outputStream: OutputStream) {
        exportBrushes(listOf(preset), outputStream)
    }

    fun exportBrushes(presets: List<BrushPreset>, outputStream: OutputStream) {
        if (presets.isEmpty()) return

        val sampBytes = buildSampBlock(presets)
        val pattBytes = buildPattBlock(presets)
        val descBytes = buildDescBlock(presets)

        val out = DataOutputStream(outputStream)
        // Cabecera ABR v6.2
        out.writeShort(6)
        out.writeShort(2)

        writeResourceBlock(out, "samp", sampBytes)
        if (pattBytes.isNotEmpty()) {
            writeResourceBlock(out, "patt", pattBytes)
        }
        writeResourceBlock(out, "desc", descBytes)
        out.flush()
    }

    private fun writeResourceBlock(out: DataOutputStream, tag: String, payload: ByteArray) {
        out.writeBytes("8BIM")
        out.writeBytes(tag)
        out.writeInt(payload.size)
        out.write(payload)
        if (payload.size % 2 != 0) {
            out.writeByte(0)
        }
    }

    private fun buildSampBlock(presets: List<BrushPreset>): ByteArray {
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)

        presets.forEachIndexed { idx, preset ->
            val tipDim = preset.size.toInt().coerceIn(64, 256)
            val tipBmp = BrushParamAnalyzer.buildCanonicalTipMask(preset, tipDim)
            val w = tipBmp.width
            val h = tipBmp.height
            val alphaBytes = BrushParamAnalyzer.extractGrayscaleAlphaBytes(tipBmp)
            if (tipBmp !== preset.customTipBitmap && !tipBmp.isRecycled) {
                tipBmp.recycle()
            }

            val sampleId = sampleIdFor(idx, preset)
            val idBytes = sampleId.toByteArray(Charsets.US_ASCII)

            val compressedRows = ArrayList<ByteArray>(h)
            for (row in 0 until h) {
                val rowSlice = ByteArray(w)
                System.arraycopy(alphaBytes, row * w, rowSlice, 0, w)
                compressedRows.add(packBitsEncode(rowSlice))
            }

            val itemBody = ByteArrayOutputStream()
            val itemOut = DataOutputStream(itemBody)
            itemOut.writeByte(idBytes.size)
            itemOut.write(idBytes)
            itemOut.writeInt(0)
            itemOut.writeInt(0)
            itemOut.writeInt(h)
            itemOut.writeInt(w)
            itemOut.writeShort(8) // depth = 8 bits
            itemOut.writeByte(1)  // compression = PackBits RLE
            for (cRow in compressedRows) {
                itemOut.writeShort(cRow.size)
            }
            for (cRow in compressedRows) {
                itemOut.write(cRow)
            }
            itemOut.flush()

            val bodyBytes = itemBody.toByteArray()
            dos.writeInt(bodyBytes.size)
            dos.write(bodyBytes)
        }

        dos.flush()
        return baos.toByteArray()
    }

    private fun buildPattBlock(presets: List<BrushPreset>): ByteArray {
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)
        var anyPattern = false

        presets.forEachIndexed { idx, preset ->
            val grainBmp = preset.customGrainBitmap ?: return@forEachIndexed
            if (grainBmp.isRecycled || grainBmp.width <= 0 || grainBmp.height <= 0) return@forEachIndexed
            anyPattern = true

            val w = grainBmp.width.coerceAtMost(256)
            val h = grainBmp.height.coerceAtMost(256)
            val working = if (grainBmp.width == w && grainBmp.height == h) {
                grainBmp
            } else {
                Bitmap.createScaledBitmap(grainBmp, w, h, true)
            }

            val pixels = IntArray(w * h)
            working.getPixels(pixels, 0, w, 0, 0, w, h)
            if (working !== grainBmp && !working.isRecycled) working.recycle()

            val grayPlane = ByteArray(w * h) { i ->
                val a = (pixels[i] ushr 24) and 0xFF
                a.toByte()
            }

            val compressedRows = ArrayList<ByteArray>(h)
            for (row in 0 until h) {
                val slice = ByteArray(w)
                System.arraycopy(grayPlane, row * w, slice, 0, w)
                compressedRows.add(packBitsEncode(slice))
            }

            val chanBaos = ByteArrayOutputStream()
            val chanOut = DataOutputStream(chanBaos)
            chanOut.writeInt(8) // pixelDepth1
            chanOut.writeInt(0) // top
            chanOut.writeInt(0) // left
            chanOut.writeInt(h) // bottom
            chanOut.writeInt(w) // right
            chanOut.writeShort(8) // pixelDepth2
            chanOut.writeByte(1) // RLE compression
            for (cRow in compressedRows) {
                chanOut.writeShort(cRow.size)
            }
            for (cRow in compressedRows) {
                chanOut.write(cRow)
            }
            chanOut.flush()
            val chanBytes = chanBaos.toByteArray()

            val patId = patternIdFor(idx, preset)
            val idBytes = patId.toByteArray(Charsets.US_ASCII)
            val patName = "${preset.name}_Grain"

            val itemBaos = ByteArrayOutputStream()
            val itemOut = DataOutputStream(itemBaos)
            itemOut.writeInt(1) // pattern version 1
            itemOut.writeInt(1) // imageMode = 1 (Grayscale)
            itemOut.writeShort(h)
            itemOut.writeShort(w)
            writeUnicodeString(itemOut, patName)
            itemOut.writeByte(idBytes.size)
            itemOut.write(idBytes)

            // Virtual Memory Array (VMA)
            val vmaBodyLen = 16 + 4 + 4 + 4 + chanBytes.size
            itemOut.writeInt(3) // vmaVersion
            itemOut.writeInt(vmaBodyLen)
            itemOut.writeInt(0)
            itemOut.writeInt(0)
            itemOut.writeInt(h)
            itemOut.writeInt(w)
            itemOut.writeInt(1) // maxChannels = 1
            itemOut.writeInt(1) // written = 1
            itemOut.writeInt(chanBytes.size)
            itemOut.write(chanBytes)
            itemOut.flush()

            val itemBytes = itemBaos.toByteArray()
            dos.writeInt(itemBytes.size)
            dos.write(itemBytes)
            val rem = baos.size() % 4
            if (rem != 0) {
                for (p in 0 until (4 - rem)) dos.writeByte(0)
            }
        }

        if (!anyPattern) return ByteArray(0)
        dos.flush()
        return baos.toByteArray()
    }

    private fun buildDescBlock(presets: List<BrushPreset>): ByteArray {
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)

        // Versión ActionDescriptor v16
        dos.writeInt(16)
        writeDescriptorHeader(dos, className = "", classId = "null")
        // 1 item: lista "Brsh"
        dos.writeInt(1)
        writeKey(dos, "Brsh")
        dos.writeBytes("VlLs")
        dos.writeInt(presets.size)

        presets.forEachIndexed { idx, preset ->
            dos.writeBytes("Objc")
            writeBrushDescriptor(dos, idx, preset)
        }

        dos.flush()
        return baos.toByteArray()
    }

    private fun writeBrushDescriptor(dos: DataOutputStream, idx: Int, preset: BrushPreset) {
        writeDescriptorHeader(dos, className = preset.name, classId = "Brsh")

        val fieldsBaos = ByteArrayOutputStream()
        val fOut = DataOutputStream(fieldsBaos)
        var fieldCount = 0

        fun addField(block: (DataOutputStream) -> Unit) {
            block(fOut)
            fieldCount++
        }

        addField { writeTextField(it, "Nm  ", preset.name) }
        addField { writeTextField(it, "sampledData", sampleIdFor(idx, preset)) }
        addField { writeUnitFloatField(it, "Dmtr", "#Pxl", preset.size.toDouble()) }
        addField { writeUnitFloatField(it, "Spcn", "#Prc", (preset.spacing * 100f).toDouble()) }
        addField { writeUnitFloatField(it, "Hrdn", "#Prc", (preset.hardness * 100f).toDouble()) }
        addField { writeUnitFloatField(it, "Rndn", "#Prc", (preset.roundness * 100f).toDouble()) }
        addField { writeUnitFloatField(it, "Angl", "#Ang", preset.angle.toDouble()) }
        addField { writeUnitFloatField(it, "Sctr", "#Prc", (preset.scatter * 100f).toDouble()) }
        addField { writeUnitFloatField(it, "Opct", "#Prc", (preset.opacity * 100f).toDouble()) }
        addField { writeUnitFloatField(it, "Flw ", "#Prc", (preset.flow * 100f).toDouble()) }

        addField { writeBoolField(it, "szJt", preset.dynamicsSizeEnabled && preset.pressureSensitivity > 0f) }
        addField { writeBoolField(it, "opJt", preset.dynamicsOpacityEnabled && preset.pressureOpacity > 0f) }
        addField { writeBoolField(it, "flJt", preset.dynamicsFlowEnabled) }

        addField {
            writeEnumField(
                it,
                "Bmd ",
                "BlnM",
                BrushParamAnalyzer.blendModeToPhotoshopFourCC(preset.brushBlendMode)
            )
        }
        addField { writeTextField(it, "edgM", preset.edgeMode.name) }
        addField { writeTextField(it, "tipS", preset.tipShape.name) }
        addField { writeDoubleField(it, "smth", preset.smoothing.toDouble()) }
        addField { writeDoubleField(it, "minR", preset.minSizeRatio.toDouble()) }
        addField { writeDoubleField(it, "pSns", preset.pressureSensitivity.toDouble()) }
        addField { writeDoubleField(it, "pOpa", preset.pressureOpacity.toDouble()) }
        addField { writeDoubleField(it, "pCrv", preset.pressureCurveExponent.toDouble()) }
        addField { writeDoubleField(it, "tSns", preset.tiltSensitivity.toDouble()) }
        addField { writeBoolField(it, "flwS", preset.followStroke) }
        addField { writeDoubleField(it, "jtSz", preset.jitterSize.toDouble()) }
        addField { writeDoubleField(it, "jtAn", preset.jitterAngle.toDouble()) }
        addField { writeLongField(it, "sctC", preset.scatterCount) }
        addField { writeTextField(it, "grnT", preset.grain.name) }
        addField { writeDoubleField(it, "grnD", preset.grainDepth.toDouble()) }
        addField { writeDoubleField(it, "grnS", preset.grainScale.toDouble()) }
        addField { writeBoolField(it, "grnM", preset.grainMoving) }
        addField { writeBoolField(it, "wetE", preset.wetEdges) }
        addField { writeDoubleField(it, "wetI", preset.wetEdgesIntensity.toDouble()) }

        // Sub-descriptor "Crv " estándar de Photoshop con puntos Hrzn/Vrtc para fidelidad de curva
        addField { writeCurveListField(it, preset.minSizeRatio, preset.pressureCurveExponent) }

        val hasCustomGrain = preset.customGrainBitmap != null && !preset.customGrainBitmap!!.isRecycled
        if (hasCustomGrain) {
            addField { writeBoolField(it, "useTexture", true) }
            addField {
                writeTextureObjectField(
                    it,
                    patId = patternIdFor(idx, preset),
                    patName = "${preset.name}_Grain",
                    depthPct = (preset.grainDepth * 100f).toDouble(),
                    scalePct = (preset.grainScale * 100f).toDouble(),
                    grainMoving = preset.grainMoving
                )
            }
        }

        fOut.flush()
        dos.writeInt(fieldCount)
        dos.write(fieldsBaos.toByteArray())
    }

    private fun writeCurveListField(dos: DataOutputStream, minSizeRatio: Float, curveExp: Float) {
        writeKey(dos, "Crv ")
        dos.writeBytes("VlLs")
        val xs = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1.0f)
        dos.writeInt(xs.size)
        val minR = minSizeRatio.coerceIn(0.01f, 0.95f)
        for (x in xs) {
            val y = (minR + (1f - minR) * x.pow(curveExp.coerceIn(0.25f, 3.0f))).coerceIn(0f, 1f)
            dos.writeBytes("Objc")
            writeDescriptorHeader(dos, className = "", classId = "Pt  ")
            dos.writeInt(2)
            writeDoubleField(dos, "Hrzn", (x * 255.0))
            writeDoubleField(dos, "Vrtc", (y * 255.0))
        }
    }

    private fun writeTextureObjectField(
        dos: DataOutputStream,
        patId: String,
        patName: String,
        depthPct: Double,
        scalePct: Double,
        grainMoving: Boolean
    ) {
        writeKey(dos, "Txtr")
        dos.writeBytes("Objc")
        writeDescriptorHeader(dos, className = patName, classId = "Ptrn")
        dos.writeInt(5)
        writeTextField(dos, "Nm  ", patName)
        writeTextField(dos, "Idnt", patId)
        writeUnitFloatField(dos, "Dpth", "#Prc", depthPct)
        writeUnitFloatField(dos, "Scl ", "#Prc", scalePct)
        writeBoolField(dos, "TxtC", grainMoving)
    }

    private fun writeDescriptorHeader(dos: DataOutputStream, className: String, classId: String) {
        writeUnicodeString(dos, className)
        writeKey(dos, classId)
    }

    private fun writeKey(dos: DataOutputStream, key: String) {
        val bytes = key.toByteArray(Charsets.UTF_8)
        if (bytes.size == 4) {
            dos.writeInt(0)
            dos.write(bytes)
        } else {
            dos.writeInt(bytes.size)
            dos.write(bytes)
        }
    }

    private fun writeUnicodeString(dos: DataOutputStream, text: String) {
        dos.writeInt(text.length + 1)
        for (ch in text) dos.writeChar(ch.code)
        dos.writeChar(0)
    }

    private fun writeTextField(dos: DataOutputStream, key: String, value: String) {
        writeKey(dos, key)
        dos.writeBytes("TEXT")
        writeUnicodeString(dos, value)
    }

    private fun writeEnumField(dos: DataOutputStream, key: String, enumType: String, enumVal: String) {
        writeKey(dos, key)
        dos.writeBytes("enum")
        writeKey(dos, enumType)
        writeKey(dos, enumVal)
    }

    private fun writeUnitFloatField(dos: DataOutputStream, key: String, unit: String, value: Double) {
        writeKey(dos, key)
        dos.writeBytes("UntF")
        dos.writeBytes(unit.padEnd(4, ' ').take(4))
        dos.writeDouble(value)
    }

    private fun writeDoubleField(dos: DataOutputStream, key: String, value: Double) {
        writeKey(dos, key)
        dos.writeBytes("doub")
        dos.writeDouble(value)
    }

    private fun writeBoolField(dos: DataOutputStream, key: String, value: Boolean) {
        writeKey(dos, key)
        dos.writeBytes("bool")
        dos.writeBoolean(value)
    }

    private fun writeLongField(dos: DataOutputStream, key: String, value: Int) {
        writeKey(dos, key)
        dos.writeBytes("long")
        dos.writeInt(value)
    }

    private fun sampleIdFor(idx: Int, preset: BrushPreset): String =
        "luv_${idx}_${preset.id}"

    private fun patternIdFor(idx: Int, preset: BrushPreset): String =
        "luv_pat_${idx}_${preset.id}"

    private fun packBitsEncode(row: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(row.size + 16)
        var i = 0
        val n = row.size
        while (i < n) {
            var run = 1
            while (i + run < n && run < 128 && row[i + run] == row[i]) {
                run++
            }
            if (run >= 3) {
                out.write(-(run - 1))
                out.write(row[i].toInt() and 0xFF)
                i += run
            } else {
                val litStart = i
                var litCount = 0
                while (i < n && litCount < 128) {
                    var nextRun = 1
                    while (i + nextRun < n && nextRun < 3 && row[i + nextRun] == row[i]) {
                        nextRun++
                    }
                    if (nextRun >= 3 && litCount > 0) break
                    i++
                    litCount++
                }
                out.write(litCount - 1)
                for (k in litStart until litStart + litCount) {
                    out.write(row[k].toInt() and 0xFF)
                }
            }
        }
        return out.toByteArray()
    }
}
