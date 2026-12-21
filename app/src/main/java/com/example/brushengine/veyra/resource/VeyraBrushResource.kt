package com.example.brushengine.veyra.resource

/**
 * Tipos de recursos disponibles en Veyra Brush Engine.
 */
enum class VeyraResourceType {
    PROCEDURAL_CIRCLE,
    PROCEDURAL_ELLIPSE,
    PROCEDURAL_CHISEL,
    PROCEDURAL_BRISTLE,
    PROCEDURAL_AIRBRUSH,
    PROCEDURAL_SPLATTER,
    BITMAP_MASK,
    GRAYSCALE_MASK,
    TEXTURE_GRAIN,
    CUSTOM_SHAPE
}

/**
 * Formato de color/canal del recurso.
 */
enum class VeyraResourceFormat {
    ALPHA_8,
    ARGB_8888,
    RGB_565,
    VECTOR_PATH,
    PROCEDURAL
}

/**
 * Compresión de los datos del recurso.
 */
enum class VeyraCompressionType {
    NONE,
    RLE,
    PNG_BASE64,
    RAW_BASE64,
    GZIP
}

/**
 * Representación abstracta e independiente de plataforma de un recurso de pincel (punta, máscara o textura).
 * No depende directamente de `android.graphics.Bitmap`, facilitando exportación .vbr, serialización y GPU loading.
 */
data class VeyraBrushResource(
    val resourceId: String,
    val type: VeyraResourceType = VeyraResourceType.PROCEDURAL_CIRCLE,
    val width: Int = 128,
    val height: Int = 128,
    val format: VeyraResourceFormat = VeyraResourceFormat.ALPHA_8,
    val compression: VeyraCompressionType = VeyraCompressionType.NONE,
    val encodedData: String? = null,
    val proceduralParams: Map<String, Float> = emptyMap()
) {
    companion object {
        fun createProcedural(
            type: VeyraResourceType,
            hardness: Float = 0.85f,
            roundness: Float = 1.0f,
            extraParams: Map<String, Float> = emptyMap()
        ): VeyraBrushResource {
            val params = HashMap<String, Float>(extraParams)
            params["hardness"] = hardness
            params["roundness"] = roundness
            return VeyraBrushResource(
                resourceId = "proc_${type.name.lowercase()}_${(hardness * 100).toInt()}_${(roundness * 100).toInt()}",
                type = type,
                width = 256,
                height = 256,
                format = VeyraResourceFormat.PROCEDURAL,
                compression = VeyraCompressionType.NONE,
                proceduralParams = params
            )
        }
    }
}

/**
 * Modo de mezcla de textura sobre el trazo.
 */
enum class VeyraTextureBlendMode {
    MULTIPLY,
    SUBTRACT,
    OVERLAY,
    HEIGHTMAP
}

/**
 * Modo de repetición / envoltura de textura.
 */
enum class VeyraTextureWrapping {
    REPEAT,
    CLAMP,
    MIRROR
}

/**
 * Definición de textura para pinceles de Veyra.
 */
data class VeyraBrushTextureDefinition(
    val resource: VeyraBrushResource? = null,
    val scale: Float = 1.0f,
    val rotation: Float = 0f,
    val depth: Float = 0.5f,
    val contrast: Float = 1.0f,
    val mode: VeyraTextureBlendMode = VeyraTextureBlendMode.MULTIPLY,
    val wrapping: VeyraTextureWrapping = VeyraTextureWrapping.REPEAT,
    val followStroke: Boolean = false,
    val canvasPaperTextureEnabled: Boolean = false,
    val canvasPaperTextureDepth: Float = 0.4f,
    val canvasPaperTextureScale: Float = 1.0f
)
