package com.example.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.model.BlendMode
import com.example.model.Document
import com.example.model.DocumentSettings
import com.example.model.ExportFormat
import com.example.model.Layer
import com.example.model.LayerFolder
import com.example.model.RecentProject
import com.example.model.WorkspaceMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StorageManager(private val context: Context) {
    val projectsDir: File = File(context.filesDir, "projects").apply { mkdirs() }
    val customBrushesDir: File = File(context.filesDir, "custom_brushes").apply { mkdirs() }
    val brushTipsDir: File = File(customBrushesDir, "tips").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("LUVINXSTUDIO_PREFS", Context.MODE_PRIVATE)

    private fun linkOrCopyFile(src: File, dst: File): Boolean {
        if (!src.exists() || !src.isFile) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                java.nio.file.Files.createLink(dst.toPath(), src.toPath())
                return true
            } catch (_: Exception) {
                // Fallback to buffered file copy below
            }
        }
        src.copyTo(dst, overwrite = true)
        return true
    }

    /**
     * Atomically saves a Document and its composite thumbnail to disk.
     * Supports incremental saves: clean layers/masks not in [dirtyLayerIds] / [dirtyMaskIds]
     * are hardlinked or copied directly from the previous project directory without re-encoding PNG.
     */
    suspend fun saveProject(
        doc: Document,
        compositeBitmap: Bitmap,
        dirtyLayerIds: Set<Long>? = null,
        dirtyMaskIds: Set<Long>? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val docDir = File(projectsDir, doc.id.toString())
            val tmpDir = File(projectsDir, "${doc.id}_tmp")
            val backupDir = File(projectsDir, "${doc.id}_backup")

            // Ensure clean temporary directory
            if (tmpDir.exists()) tmpDir.deleteRecursively()
            tmpDir.mkdirs()

            val encodeSemaphore = Semaphore(4)

            // 1. Save each layer & mask bitmap (incremental reuse for clean layers, parallel PNG for dirty layers)
            coroutineScope {
                doc.layers.map { layer ->
                    async(Dispatchers.IO) {
                        val bmp = layer.bitmap
                        if (bmp != null && !bmp.isRecycled) {
                            val layerDest = File(tmpDir, "layer_${layer.id}.png")
                            val prevLayerFile = File(docDir, "layer_${layer.id}.png")
                            val canReuseLayer = dirtyLayerIds != null &&
                                !dirtyLayerIds.contains(layer.id) &&
                                prevLayerFile.exists()
                            if (!canReuseLayer || !linkOrCopyFile(prevLayerFile, layerDest)) {
                                encodeSemaphore.withPermit {
                                    BufferedOutputStream(FileOutputStream(layerDest), 32 * 1024).use { bos ->
                                        bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
                                        bos.flush()
                                    }
                                }
                            }
                        }

                        val maskBmp = layer.maskBitmap
                        if (maskBmp != null && !maskBmp.isRecycled) {
                            val maskDest = File(tmpDir, "mask_${layer.id}.png")
                            val prevMaskFile = File(docDir, "mask_${layer.id}.png")
                            val canReuseMask = dirtyMaskIds != null &&
                                !dirtyMaskIds.contains(layer.id) &&
                                prevMaskFile.exists()
                            if (!canReuseMask || !linkOrCopyFile(prevMaskFile, maskDest)) {
                                encodeSemaphore.withPermit {
                                    BufferedOutputStream(FileOutputStream(maskDest), 32 * 1024).use { bos ->
                                        maskBmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
                                        bos.flush()
                                    }
                                }
                            }
                        }
                    }
                }.awaitAll()
            }

            // 2. Generate and save composite thumbnail
            val thumbFile = File(tmpDir, "thumbnail.jpg")
            if (!compositeBitmap.isRecycled) {
                val targetThumbW = 360
                val targetThumbH = ((targetThumbW.toFloat() * compositeBitmap.height) / compositeBitmap.width).toInt().coerceIn(120, 720)
                val thumbBmp = Bitmap.createScaledBitmap(compositeBitmap, targetThumbW, targetThumbH, true)
                FileOutputStream(thumbFile).use { fos ->
                    thumbBmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                    fos.flush()
                }
                if (thumbBmp != compositeBitmap) {
                    thumbBmp.recycle()
                }
            }

            // 3. Save metadata JSON
            val metaObj = JSONObject().apply {
                put("id", doc.id)
                put("name", doc.name)
                put("projectType", doc.projectType.name)
                put("width", doc.settings.width)
                put("height", doc.settings.height)
                put("dpi", doc.settings.dpi)
                put("backgroundColor", doc.settings.backgroundColor.value.toLong())
                put("activeLayerId", doc.activeLayerId)
                put("activeAnimationFolderId", doc.activeAnimationFolderId ?: -1L)
                put("currentFrameIndex", doc.currentFrameIndex)
                put("createdAt", doc.createdAt)
                put("modifiedAt", System.currentTimeMillis())

                // Animation Settings
                val animSettingsObj = JSONObject().apply {
                    put("fps", doc.animationSettings.fps)
                    put("totalFrames", doc.animationSettings.totalFrames)
                    put("playbackStartFrame", doc.animationSettings.playbackStartFrame)
                    put("playbackEndFrame", doc.animationSettings.playbackEndFrame)
                    put("isLooping", doc.animationSettings.isLooping)

                    // Onion Skin Settings
                    val onionObj = JSONObject().apply {
                        put("enabled", doc.animationSettings.onionSkin.enabled)
                        put("prevFramesCount", doc.animationSettings.onionSkin.prevFramesCount)
                        put("nextFramesCount", doc.animationSettings.onionSkin.nextFramesCount)
                        put("prevFrameColor", doc.animationSettings.onionSkin.prevFrameColor.value.toLong())
                        put("nextFrameColor", doc.animationSettings.onionSkin.nextFrameColor.value.toLong())
                        put("startOpacity", doc.animationSettings.onionSkin.startOpacity.toDouble())
                        put("falloff", doc.animationSettings.onionSkin.falloff.toDouble())
                    }
                    put("onionSkin", onionObj)
                }
                put("animationSettings", animSettingsObj)

                // Animation Folders & Cels
                val animFoldersArray = JSONArray()
                for (af in doc.animationFolders) {
                    val afObj = JSONObject().apply {
                        put("id", af.id)
                        put("name", af.name)
                        put("visible", af.visible)
                        put("locked", af.locked)
                        put("opacity", af.opacity.toDouble())
                        put("blendMode", af.blendMode.name)
                        put("colorTag", af.colorTag.value.toLong())

                        val celsArray = JSONArray()
                        for (cel in af.cels) {
                            val cObj = JSONObject().apply {
                                put("id", cel.id)
                                put("frameIndex", cel.frameIndex)
                                put("layerId", cel.layerId)
                                put("durationFrames", cel.durationFrames)
                                put("name", cel.name)
                            }
                            celsArray.put(cObj)
                        }
                        put("cels", celsArray)
                    }
                    animFoldersArray.put(afObj)
                }
                put("animationFolders", animFoldersArray)

                // Folders
                val foldersArray = JSONArray()
                for (folder in doc.folders) {
                    val fObj = JSONObject().apply {
                        put("id", folder.id)
                        put("name", folder.name)
                        put("isExpanded", folder.isExpanded)
                        put("visible", folder.visible)
                        put("locked", folder.locked)
                        put("opacity", folder.opacity.toDouble())
                        put("blendMode", folder.blendMode.name)
                    }
                    foldersArray.put(fObj)
                }
                put("folders", foldersArray)

                // Layers
                val layersArray = JSONArray()
                for (l in doc.layers) {
                    val lObj = JSONObject().apply {
                        put("id", l.id)
                        put("name", l.name)
                        put("visible", l.visible)
                        put("locked", l.locked)
                        put("alphaLocked", l.alphaLocked)
                        put("opacity", l.opacity.toDouble())
                        put("blendMode", l.blendMode.name)
                        put("x", l.x.toDouble())
                        put("y", l.y.toDouble())
                        put("scale", l.scale.toDouble())
                        put("rotation", l.rotation.toDouble())
                        put("parentFolderId", l.parentFolderId ?: -1L)
                        put("clipToBelow", l.clipToBelow)
                        put("isClippingMask", l.isClippingMask)
                        put("maskEnabled", l.maskEnabled)
                        put("isMaskActive", l.isMaskActive)
                    }
                    layersArray.put(lObj)
                }
                put("layers", layersArray)
            }

            val metaFile = File(tmpDir, "project.json")
            metaFile.writeText(metaObj.toString())

            // 4. ATOMIC SWAP:
            // Rename existing docDir -> backupDir
            if (docDir.exists()) {
                if (backupDir.exists()) backupDir.deleteRecursively()
                docDir.renameTo(backupDir)
            }

            // Rename tmpDir -> docDir
            val swapSuccess = tmpDir.renameTo(docDir)
            if (!swapSuccess) {
                // Restore backup if tmp rename failed
                if (backupDir.exists() && !docDir.exists()) {
                    backupDir.renameTo(docDir)
                }
                throw IllegalStateException("No se pudo completar el guardado atómico del proyecto.")
            }

            // Clean up backup directory
            if (backupDir.exists()) {
                backupDir.deleteRecursively()
            }

            Result.success(docDir.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Loads a project by its unique ID. Reads metadata and loads all layer bitmaps into memory.
     */
    suspend fun loadProject(projectId: Long): Result<Document> = withContext(Dispatchers.IO) {
        try {
            val docDir = File(projectsDir, projectId.toString())
            if (!docDir.exists() || !docDir.isDirectory) {
                return@withContext Result.failure(IllegalArgumentException("El proyecto no existe en el almacenamiento."))
            }

            val metaFile = File(docDir, "project.json")
            if (!metaFile.exists()) {
                return@withContext Result.failure(IllegalStateException("Archivo de configuración del proyecto no encontrado."))
            }

            val json = JSONObject(metaFile.readText())
            val id = json.optLong("id", projectId)
            val name = json.optString("name", "Ilustración Sin Título")
            val width = json.optInt("width", 1920)
            val height = json.optInt("height", 1080)
            val dpi = json.optInt("dpi", 300)
            val bgColVal = json.optLong("backgroundColor", androidx.compose.ui.graphics.Color.White.value.toLong())
            val activeLayerId = json.optLong("activeLayerId", 1L)
            val createdAt = json.optLong("createdAt", System.currentTimeMillis())
            val modifiedAt = json.optLong("modifiedAt", System.currentTimeMillis())

            val settings = DocumentSettings(
                width = width,
                height = height,
                dpi = dpi,
                backgroundColor = androidx.compose.ui.graphics.Color(bgColVal.toULong())
            )

            // Folders
            val folders = mutableListOf<LayerFolder>()
            val foldersArray = json.optJSONArray("folders")
            if (foldersArray != null) {
                for (i in 0 until foldersArray.length()) {
                    val fObj = foldersArray.getJSONObject(i)
                    val blendModeStr = fObj.optString("blendMode", BlendMode.NORMAL.name)
                    val blendMode = runCatching { BlendMode.valueOf(blendModeStr) }.getOrDefault(BlendMode.NORMAL)
                    folders.add(
                        LayerFolder(
                            id = fObj.optLong("id", System.currentTimeMillis() + i),
                            name = fObj.optString("name", "Carpeta ${i + 1}"),
                            isExpanded = fObj.optBoolean("isExpanded", true),
                            visible = fObj.optBoolean("visible", true),
                            locked = fObj.optBoolean("locked", false),
                            opacity = fObj.optDouble("opacity", 1.0).toFloat(),
                            blendMode = blendMode
                        )
                    )
                }
            }

            // Layers (bounded parallel PNG decoding preserving layer z-order)
            val layers = mutableListOf<Layer>()
            val layersArray = json.optJSONArray("layers")
            if (layersArray != null && layersArray.length() > 0) {
                val decodeSemaphore = Semaphore(4)
                val decodedLayers = coroutineScope {
                    (0 until layersArray.length()).map { i ->
                        val lObj = layersArray.getJSONObject(i)
                        async(Dispatchers.IO) {
                            val layerId = lObj.optLong("id", (i + 1).toLong())
                            val layerName = lObj.optString("name", "Capa ${i + 1}")
                            val visible = lObj.optBoolean("visible", true)
                            val locked = lObj.optBoolean("locked", false)
                            val alphaLocked = lObj.optBoolean("alphaLocked", false)
                            val opacity = lObj.optDouble("opacity", 1.0).toFloat()
                            val blendModeStr = lObj.optString("blendMode", BlendMode.NORMAL.name)
                            val blendMode = runCatching { BlendMode.valueOf(blendModeStr) }.getOrDefault(BlendMode.NORMAL)
                            val x = lObj.optDouble("x", 0.0).toFloat()
                            val y = lObj.optDouble("y", 0.0).toFloat()
                            val scale = lObj.optDouble("scale", 1.0).toFloat()
                            val rotation = lObj.optDouble("rotation", 0.0).toFloat()
                            val parentFolderIdRaw = lObj.optLong("parentFolderId", -1L)
                            val parentFolderId = if (parentFolderIdRaw != -1L) parentFolderIdRaw else null
                            val clipToBelow = lObj.optBoolean("clipToBelow", false)
                            val isClippingMask = lObj.optBoolean("isClippingMask", false)
                            val maskEnabled = lObj.optBoolean("maskEnabled", true)
                            val isMaskActive = lObj.optBoolean("isMaskActive", false)

                            val layerFile = File(docDir, "layer_${layerId}.png")
                            val bitmap: Bitmap? = decodeSemaphore.withPermit {
                                if (layerFile.exists()) {
                                    val options = BitmapFactory.Options().apply {
                                        inPreferredConfig = Bitmap.Config.ARGB_8888
                                        inMutable = true
                                    }
                                    BitmapFactory.decodeFile(layerFile.absolutePath, options)
                                } else {
                                    com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
                                        .acquire(width, height, Bitmap.Config.ARGB_8888)
                                }
                            }

                            val maskFile = File(docDir, "mask_${layerId}.png")
                            val maskBitmap: Bitmap? = if (maskFile.exists()) {
                                decodeSemaphore.withPermit {
                                    val options = BitmapFactory.Options().apply {
                                        inPreferredConfig = Bitmap.Config.ARGB_8888
                                        inMutable = true
                                    }
                                    BitmapFactory.decodeFile(maskFile.absolutePath, options)
                                }
                            } else null

                            Layer(
                                id = layerId,
                                name = layerName,
                                visible = visible,
                                locked = locked,
                                alphaLocked = alphaLocked,
                                opacity = opacity,
                                blendMode = blendMode,
                                x = x,
                                y = y,
                                scale = scale,
                                rotation = rotation,
                                parentFolderId = parentFolderId,
                                clipToBelow = clipToBelow,
                                isClippingMask = isClippingMask,
                                bitmap = bitmap,
                                maskBitmap = maskBitmap,
                                maskEnabled = maskEnabled,
                                isMaskActive = isMaskActive
                            )
                        }
                    }.awaitAll()
                }
                layers.addAll(decodedLayers)
            } else {
                // Fallback default layer
                val defaultBmp = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
                    .acquire(width, height, Bitmap.Config.ARGB_8888)
                layers.add(Layer(id = 1L, name = "Capa 1", visible = true, bitmap = defaultBmp))
            }

            val projectTypeStr = json.optString("projectType", com.example.model.ProjectType.ILLUSTRATION.name)
            val projectType = runCatching { com.example.model.ProjectType.valueOf(projectTypeStr) }.getOrDefault(com.example.model.ProjectType.ILLUSTRATION)
            val activeAnimationFolderIdRaw = json.optLong("activeAnimationFolderId", -1L)
            val activeAnimationFolderId = if (activeAnimationFolderIdRaw != -1L) activeAnimationFolderIdRaw else null
            val currentFrameIndex = json.optInt("currentFrameIndex", 0)

            // Animation Settings
            val animSettingsJson = json.optJSONObject("animationSettings")
            val animSettings = if (animSettingsJson != null) {
                val onionJson = animSettingsJson.optJSONObject("onionSkin")
                val onionConfig = if (onionJson != null) {
                    val prevColorVal = onionJson.optLong("prevFrameColor", androidx.compose.ui.graphics.Color(0xFFFF3366).value.toLong())
                    val nextColorVal = onionJson.optLong("nextFrameColor", androidx.compose.ui.graphics.Color(0xFF00E5FF).value.toLong())
                    com.example.model.OnionSkinConfig(
                        enabled = onionJson.optBoolean("enabled", false),
                        prevFramesCount = onionJson.optInt("prevFramesCount", 2),
                        nextFramesCount = onionJson.optInt("nextFramesCount", 1),
                        prevFrameColor = androidx.compose.ui.graphics.Color(prevColorVal.toULong()),
                        nextFrameColor = androidx.compose.ui.graphics.Color(nextColorVal.toULong()),
                        startOpacity = onionJson.optDouble("startOpacity", 0.55).toFloat(),
                        falloff = onionJson.optDouble("falloff", 0.50).toFloat()
                    )
                } else {
                    com.example.model.OnionSkinConfig()
                }

                com.example.model.AnimationProjectSettings(
                    fps = animSettingsJson.optInt("fps", 24),
                    totalFrames = animSettingsJson.optInt("totalFrames", 24),
                    playbackStartFrame = animSettingsJson.optInt("playbackStartFrame", 0),
                    playbackEndFrame = animSettingsJson.optInt("playbackEndFrame", 23),
                    isLooping = animSettingsJson.optBoolean("isLooping", true),
                    onionSkin = onionConfig
                )
            } else {
                com.example.model.AnimationProjectSettings()
            }

            // Animation Folders
            val animFolders = mutableListOf<com.example.model.AnimationTrackFolder>()
            val animFoldersArray = json.optJSONArray("animationFolders")
            if (animFoldersArray != null) {
                for (i in 0 until animFoldersArray.length()) {
                    val afObj = animFoldersArray.getJSONObject(i)
                    val blendModeStr = afObj.optString("blendMode", BlendMode.NORMAL.name)
                    val blendMode = runCatching { BlendMode.valueOf(blendModeStr) }.getOrDefault(BlendMode.NORMAL)
                    val colorTagVal = afObj.optLong("colorTag", androidx.compose.ui.graphics.Color(0xFF2979FF).value.toLong())

                    val cels = mutableListOf<com.example.model.AnimationCel>()
                    val celsArray = afObj.optJSONArray("cels")
                    if (celsArray != null) {
                        for (c in 0 until celsArray.length()) {
                            val cObj = celsArray.getJSONObject(c)
                            cels.add(
                                com.example.model.AnimationCel(
                                    id = cObj.optLong("id", System.currentTimeMillis() + c),
                                    frameIndex = cObj.optInt("frameIndex", c),
                                    layerId = cObj.optLong("layerId", 1L),
                                    durationFrames = cObj.optInt("durationFrames", 1),
                                    name = cObj.optString("name", "Cel ${c + 1}")
                                )
                            )
                        }
                    }

                    animFolders.add(
                        com.example.model.AnimationTrackFolder(
                            id = afObj.optLong("id", System.currentTimeMillis() + i),
                            name = afObj.optString("name", "Carpeta Animación ${i + 1}"),
                            visible = afObj.optBoolean("visible", true),
                            locked = afObj.optBoolean("locked", false),
                            opacity = afObj.optDouble("opacity", 1.0).toFloat(),
                            blendMode = blendMode,
                            cels = cels,
                            colorTag = androidx.compose.ui.graphics.Color(colorTagVal.toULong())
                        )
                    )
                }
            }

            val validActiveId = if (layers.any { it.id == activeLayerId }) activeLayerId else layers.first().id

            val doc = Document(
                id = id,
                name = name,
                projectType = projectType,
                settings = settings,
                animationSettings = animSettings,
                animationFolders = animFolders,
                layers = layers,
                folders = folders,
                activeLayerId = validActiveId,
                activeAnimationFolderId = activeAnimationFolderId,
                currentFrameIndex = currentFrameIndex,
                createdAt = createdAt,
                modifiedAt = modifiedAt
            )

            Result.success(doc)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Retrieves all user projects from disk, sorted by last modified timestamp descending.
     */
    fun getAllProjects(): List<RecentProject> {
        val projects = mutableListOf<RecentProject>()
        val projectDirs = projectsDir.listFiles { f -> f.isDirectory && !f.name.endsWith("_tmp") && !f.name.endsWith("_backup") } ?: emptyArray()

        for (dir in projectDirs) {
            val metaFile = File(dir, "project.json")
            if (metaFile.exists()) {
                try {
                    val json = JSONObject(metaFile.readText())
                    val thumbFile = File(dir, "thumbnail.jpg")
                    val layersArray = json.optJSONArray("layers")
                    val layerCount = layersArray?.length() ?: 1
                    val projectTypeStr = json.optString("projectType", com.example.model.ProjectType.ILLUSTRATION.name)
                    val projectType = runCatching { com.example.model.ProjectType.valueOf(projectTypeStr) }.getOrDefault(com.example.model.ProjectType.ILLUSTRATION)
                    val animSettingsObj = json.optJSONObject("animationSettings")
                    val fps = animSettingsObj?.optInt("fps", 24) ?: 24
                    val totalFrames = animSettingsObj?.optInt("totalFrames", 1) ?: 1

                    projects.add(
                        RecentProject(
                            id = json.optLong("id", dir.name.toLongOrNull() ?: 0L),
                            name = json.optString("name", "Sin título"),
                            filePath = metaFile.absolutePath,
                            thumbnailPath = if (thumbFile.exists()) thumbFile.absolutePath else null,
                            lastModified = json.optLong("modifiedAt", metaFile.lastModified()),
                            width = json.optInt("width", 1920),
                            height = json.optInt("height", 1080),
                            layerCount = layerCount,
                            projectType = projectType,
                            fps = fps,
                            totalFrames = totalFrames
                        )
                    )
                } catch (_: Exception) {}
            }
        }
        return projects.sortedByDescending { it.lastModified }
    }

    fun getRecentProjects(): List<RecentProject> = getAllProjects()

    /**
     * Deletes a project and all associated files permanently.
     */
    suspend fun deleteProject(projectId: Long): Boolean = withContext(Dispatchers.IO) {
        try {
            val docDir = File(projectsDir, projectId.toString())
            val tmpDir = File(projectsDir, "${projectId}_tmp")
            val backupDir = File(projectsDir, "${projectId}_backup")
            if (tmpDir.exists()) tmpDir.deleteRecursively()
            if (backupDir.exists()) backupDir.deleteRecursively()
            if (docDir.exists()) {
                docDir.deleteRecursively()
            } else false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Duplicates an existing project completely, giving it a new unique ID and independent files.
     */
    suspend fun duplicateProject(projectId: Long): Result<RecentProject> = withContext(Dispatchers.IO) {
        try {
            val srcDir = File(projectsDir, projectId.toString())
            if (!srcDir.exists() || !srcDir.isDirectory) {
                return@withContext Result.failure(IllegalArgumentException("El proyecto origen no existe."))
            }

            val metaFile = File(srcDir, "project.json")
            if (!metaFile.exists()) {
                return@withContext Result.failure(IllegalStateException("No se encontró project.json en el proyecto origen."))
            }

            val newId = System.currentTimeMillis()
            val dstDir = File(projectsDir, newId.toString())
            dstDir.mkdirs()

            // Copy layer PNGs and thumbnail
            srcDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("layer_") || file.name.startsWith("mask_") || file.name == "thumbnail.jpg") {
                    file.copyTo(File(dstDir, file.name), overwrite = true)
                }
            }

            // Read metadata, update id, name, createdAt, modifiedAt
            val json = JSONObject(metaFile.readText())
            val originalName = json.optString("name", "Ilustración")
            val newName = "$originalName (Copia)"
            val width = json.optInt("width", 1920)
            val height = json.optInt("height", 1080)
            val layersArray = json.optJSONArray("layers")
            val layerCount = layersArray?.length() ?: 1

            json.put("id", newId)
            json.put("name", newName)
            json.put("createdAt", System.currentTimeMillis())
            json.put("modifiedAt", System.currentTimeMillis())

            File(dstDir, "project.json").writeText(json.toString())

            val thumbFile = File(dstDir, "thumbnail.jpg")
            val duplicated = RecentProject(
                id = newId,
                name = newName,
                filePath = File(dstDir, "project.json").absolutePath,
                thumbnailPath = if (thumbFile.exists()) thumbFile.absolutePath else null,
                lastModified = System.currentTimeMillis(),
                width = width,
                height = height,
                layerCount = layerCount
            )

            Result.success(duplicated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getWorkspaceMode(): WorkspaceMode {
        val modeStr = prefs.getString("workspace_mode", WorkspaceMode.SIMPLE.name) ?: WorkspaceMode.SIMPLE.name
        return try {
            WorkspaceMode.valueOf(modeStr)
        } catch (_: Exception) {
            WorkspaceMode.SIMPLE
        }
    }

    fun setWorkspaceMode(mode: WorkspaceMode) {
        prefs.edit().putString("workspace_mode", mode.name).apply()
    }

    fun getAppThemeConfig(): com.example.model.AppThemeConfig {
        val primary = prefs.getLong("theme_primary", 0xFFD0BCFF)
        val surface = prefs.getLong("theme_surface", 0xFF1A1C22)
        val surfaceContainer = prefs.getLong("theme_surface_container", 0xFF24262E)
        val galleryBg = prefs.getLong("theme_gallery_bg", 0xFF111318)
        val canvasBg = prefs.getLong("theme_canvas_bg", 0xFF2D2D2D)
        val preset = prefs.getString("theme_preset", "Violeta Obsidiana") ?: "Violeta Obsidiana"
        return com.example.model.AppThemeConfig(
            primaryColor = primary,
            surfaceColor = surface,
            surfaceContainerColor = surfaceContainer,
            galleryBgColor = galleryBg,
            canvasBgColor = canvasBg,
            presetName = preset
        )
    }

    fun setAppThemeConfig(config: com.example.model.AppThemeConfig) {
        prefs.edit()
            .putLong("theme_primary", config.primaryColor)
            .putLong("theme_surface", config.surfaceColor)
            .putLong("theme_surface_container", config.surfaceContainerColor)
            .putLong("theme_gallery_bg", config.galleryBgColor)
            .putLong("theme_canvas_bg", config.canvasBgColor)
            .putString("theme_preset", config.presetName)
            .apply()
    }

    fun getBrushSectionOrder(): List<com.example.model.BrushSectionId> {
        val saved = prefs.getString("brush_section_order", null) ?: return com.example.model.PanelLayoutDefaults.defaultBrushSections
        return try {
            val arr = JSONArray(saved)
            val list = mutableListOf<com.example.model.BrushSectionId>()
            for (i in 0 until arr.length()) {
                val name = arr.getString(i)
                try {
                    list.add(com.example.model.BrushSectionId.valueOf(name))
                } catch (_: Exception) {}
            }
            if (list.isEmpty()) com.example.model.PanelLayoutDefaults.defaultBrushSections else list
        } catch (_: Exception) {
            com.example.model.PanelLayoutDefaults.defaultBrushSections
        }
    }

    fun setBrushSectionOrder(order: List<com.example.model.BrushSectionId>) {
        val arr = JSONArray()
        for (item in order) {
            arr.put(item.name)
        }
        prefs.edit().putString("brush_section_order", arr.toString()).apply()
    }

    fun getColorSectionOrder(): List<com.example.model.ColorSectionId> {
        val saved = prefs.getString("color_section_order", null) ?: return com.example.model.PanelLayoutDefaults.defaultColorSections
        return try {
            val arr = JSONArray(saved)
            val list = mutableListOf<com.example.model.ColorSectionId>()
            for (i in 0 until arr.length()) {
                val name = arr.getString(i)
                try {
                    list.add(com.example.model.ColorSectionId.valueOf(name))
                } catch (_: Exception) {}
            }
            if (list.isEmpty()) com.example.model.PanelLayoutDefaults.defaultColorSections else list
        } catch (_: Exception) {
            com.example.model.PanelLayoutDefaults.defaultColorSections
        }
    }

    fun setColorSectionOrder(order: List<com.example.model.ColorSectionId>) {
        val arr = JSONArray()
        for (item in order) {
            arr.put(item.name)
        }
        prefs.edit().putString("color_section_order", arr.toString()).apply()
    }

    /**
     * Renames a project on disk in its project.json metadata.
     */
    suspend fun renameProject(projectId: Long, newName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            if (newName.isBlank()) return@withContext false
            val docDir = File(projectsDir, projectId.toString())
            val metaFile = File(docDir, "project.json")
            if (!metaFile.exists()) return@withContext false

            val json = JSONObject(metaFile.readText())
            json.put("name", newName.trim())
            json.put("modifiedAt", System.currentTimeMillis())
            metaFile.writeText(json.toString())
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Exports a rendered bitmap or full multi-layer document to a cache/export file for sharing or saving.
     */
    suspend fun exportImage(
        bitmap: Bitmap,
        format: ExportFormat,
        quality: Int,
        document: Document? = null,
        pdfPageSize: com.example.export.PdfEpubExporter.PdfPageSize = com.example.export.PdfEpubExporter.PdfPageSize.CANVAS_MATCH,
        isMangaRtl: Boolean = false
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val baseName = document?.name?.takeIf { it.isNotBlank() } ?: "LIVINX_${timeStamp}"
            val sanitizedName = baseName.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val fileName = "${sanitizedName}_${timeStamp}.${format.extension}"

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)

            when (format) {
                ExportFormat.PNG -> {
                    FileOutputStream(outFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        out.flush()
                    }
                }
                ExportFormat.JPG -> {
                    FileOutputStream(outFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(10, 100), out)
                        out.flush()
                    }
                }
                ExportFormat.WEBP -> {
                    FileOutputStream(outFile).use { out ->
                        val compressFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            Bitmap.CompressFormat.JPEG
                        }
                        bitmap.compress(compressFormat, quality.coerceIn(10, 100), out)
                        out.flush()
                    }
                }
                ExportFormat.PSD -> {
                    val docToExport = document ?: Document(
                        id = System.currentTimeMillis(),
                        name = "LIVINX Artwork",
                        settings = DocumentSettings(width = bitmap.width, height = bitmap.height),
                        layers = listOf(Layer(id = 1L, name = "Capa 1", bitmap = bitmap))
                    )
                    com.example.export.PsdExporter.exportToPsd(docToExport, bitmap, outFile)
                }
                ExportFormat.PDF -> {
                    val docToExport = document ?: Document(
                        id = System.currentTimeMillis(),
                        name = "LIVINX Artwork",
                        settings = DocumentSettings(width = bitmap.width, height = bitmap.height)
                    )
                    com.example.export.PdfEpubExporter.exportToPdf(
                        document = docToExport,
                        pages = listOf(bitmap),
                        outputFile = outFile,
                        pageSize = pdfPageSize
                    )
                }
                ExportFormat.EPUB -> {
                    val docToExport = document ?: Document(
                        id = System.currentTimeMillis(),
                        name = "LIVINX Artwork",
                        settings = DocumentSettings(width = bitmap.width, height = bitmap.height)
                    )
                    com.example.export.PdfEpubExporter.exportToEpub(
                        document = docToExport,
                        pages = listOf(bitmap),
                        outputFile = outFile,
                        bookTitle = docToExport.name,
                        isMangaRtl = isMangaRtl
                    )
                }
                ExportFormat.MP4 -> throw IllegalArgumentException("Utilice Timelapse para exportar en MP4")
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportBrushFile(
        brush: com.example.model.BrushPreset,
        format: com.example.model.BrushFormat
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val safeName = brush.name.ifBlank { "Pincel" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val ext = when (format) {
                com.example.model.BrushFormat.ABR -> "abr"
                com.example.model.BrushFormat.SUT -> "sut"
                com.example.model.BrushFormat.VBR -> "vbr"
                com.example.model.BrushFormat.PNG -> "png"
                else -> "abr"
            }
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "${safeName}.${ext}")

            FileOutputStream(outFile).use { fos ->
                when (format) {
                    com.example.model.BrushFormat.ABR -> {
                        com.example.brushengine.exporters.AbrBrushExporter.exportBrush(brush, fos)
                    }
                    com.example.model.BrushFormat.SUT -> {
                        com.example.brushengine.exporters.SutBrushExporter.exportBrush(brush, fos)
                    }
                    com.example.model.BrushFormat.VBR -> {
                        val veyraDef = com.example.brushengine.veyra.compat.VeyraCompatibilityAdapter.toVeyraDefinition(brush)
                        val json = com.example.brushengine.veyra.io.VeyraBrushSerializer.serialize(veyraDef)
                        fos.write(json.toByteArray(Charsets.UTF_8))
                    }
                    else -> {
                        val tipBmp = com.example.brushengine.exporters.BrushParamAnalyzer.buildCanonicalTipMask(brush, 256)
                        tipBmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                        if (tipBmp !== brush.customTipBitmap && !tipBmp.isRecycled) tipBmp.recycle()
                    }
                }
                fos.flush()
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareExportedFile(uri: Uri, mimeType: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Compartir Arte LIVINXSTUDIO").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /**
     * Persiste la lista de pinceles personalizados y sus puntas muestreadas en almacenamiento interno.
     */
    suspend fun saveCustomBrushes(brushes: List<com.example.model.BrushPreset>): Boolean = withContext(Dispatchers.IO) {
        try {
            val presetsJsonArray = JSONArray()

            for (preset in brushes) {
                // Save tip bitmap to file if present
                var tipFilePath = preset.customTipUri
                val tipBitmap = preset.customTipBitmap
                if (tipBitmap != null && !tipBitmap.isRecycled) {
                    val tipFile = File(brushTipsDir, "tip_${preset.id}.png")
                    FileOutputStream(tipFile).use { fos ->
                        tipBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                        fos.flush()
                    }
                    tipFilePath = tipFile.absolutePath
                }

                val brushToSave = if (tipFilePath != preset.customTipUri) {
                    preset.copy(customTipUri = tipFilePath)
                } else {
                    preset
                }

                val jsonStr = com.example.brushengine.presets.BrushJsonSerializer.serializePresetToJson(brushToSave)
                presetsJsonArray.put(JSONObject(jsonStr))
            }

            val masterFile = File(customBrushesDir, "custom_presets.json")
            val tmpFile = File(customBrushesDir, "custom_presets_tmp.json")
            tmpFile.writeText(presetsJsonArray.toString())
            if (masterFile.exists()) masterFile.delete()
            tmpFile.renameTo(masterFile)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Carga todos los pinceles personalizados y sus máscaras bitmap desde el almacenamiento interno.
     */
    suspend fun loadCustomBrushes(): List<com.example.model.BrushPreset> = withContext(Dispatchers.IO) {
        try {
            val masterFile = File(customBrushesDir, "custom_presets.json")
            if (!masterFile.exists()) return@withContext emptyList()

            val jsonArray = JSONArray(masterFile.readText())
            val result = ArrayList<com.example.model.BrushPreset>()

            for (i in 0 until jsonArray.length()) {
                val jsonObject = jsonArray.getJSONObject(i)
                val preset = com.example.brushengine.presets.BrushJsonSerializer.deserializePresetFromJson(jsonObject.toString())
                if (preset != null) {
                    var finalPreset = preset
                    val tipUri = preset.customTipUri
                    if (!tipUri.isNullOrBlank()) {
                        val tipFile = File(tipUri)
                        if (tipFile.exists()) {
                            try {
                                val bmp = BitmapFactory.decodeFile(tipFile.absolutePath)
                                if (bmp != null) {
                                    finalPreset = finalPreset.copy(customTipBitmap = bmp)
                                }
                            } catch (_: Exception) {}
                        }
                    }
                    result.add(finalPreset)
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Elimina un pincel personalizado y su archivo de punta en disco.
     */
    suspend fun deleteCustomBrush(brushId: Long): Boolean = withContext(Dispatchers.IO) {
        try {
            val tipFile = File(brushTipsDir, "tip_${brushId}.png")
            if (tipFile.exists()) tipFile.delete()

            val current = loadCustomBrushes()
            val filtered = current.filter { it.id != brushId }
            saveCustomBrushes(filtered)
        } catch (_: Exception) {
            false
        }
    }
}
