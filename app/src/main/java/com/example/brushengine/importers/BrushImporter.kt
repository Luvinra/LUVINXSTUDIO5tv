package com.example.brushengine.importers

import com.example.brushengine.presets.BrushPresetDefinition
import java.io.InputStream

enum class ImportCompatibilityLevel {
    FULL,
    PARTIAL,
    TIP_ONLY,
    UNSUPPORTED
}

data class BrushImportResult(
    val status: ImportCompatibilityLevel,
    val brushes: List<BrushPresetDefinition>,
    val notes: String = ""
)

interface BrushImporter {
    fun canImport(extension: String): Boolean
    fun importBrush(inputStream: InputStream, originalFileName: String): BrushImportResult
}
