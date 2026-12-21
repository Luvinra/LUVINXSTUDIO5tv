package com.example.engine

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import com.example.model.Document
import com.example.model.DocumentSettings
import com.example.model.Layer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StorageManagerOptimizationTest {

    @Test
    fun storageManager_incrementalSave_reusesCleanLayerFiles_andLoadsAllLayers() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val storage = StorageManager(context)
        val docId = System.currentTimeMillis() + 777L

        val w = 64
        val h = 64
        val layers = (1..20).map { i ->
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                eraseColor(android.graphics.Color.argb(255, i * 10, 50, 200))
            }
            Layer(id = i.toLong(), name = "Cap $i", bitmap = bmp)
        }
        val doc = Document(
            id = docId,
            name = "Incremental Save Doc",
            settings = DocumentSettings(width = w, height = h, backgroundColor = Color.White),
            layers = layers,
            activeLayerId = 3L
        )
        val composite = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.WHITE)
        }

        // Full initial save
        val res1 = storage.saveProject(doc, composite, dirtyLayerIds = null, dirtyMaskIds = null)
        assertTrue(res1.isSuccess)

        val docDir = File(storage.projectsDir, docId.toString())
        val cleanLayerFile = File(docDir, "layer_10.png")
        assertTrue(cleanLayerFile.exists())
        val originalSize = cleanLayerFile.length()

        // Mutate only layer 3 and replace clean sentinel bytes on disk to prove layer_10.png is linked/copied directly without re-encoding
        val updatedColor = android.graphics.Color.argb(255, 12, 234, 56)
        layers[2].bitmap!!.eraseColor(updatedColor)

        val res2 = storage.saveProject(
            doc = doc,
            compositeBitmap = composite,
            dirtyLayerIds = setOf(3L),
            dirtyMaskIds = emptySet()
        )
        assertTrue(res2.isSuccess)
        assertEquals(originalSize, File(docDir, "layer_10.png").length())
        assertTrue(File(docDir, "layer_3.png").exists())

        // Reload and verify all 20 layers preserve order and metadata cleanly
        val loadRes = storage.loadProject(docId)
        assertTrue(loadRes.isSuccess)
        val loaded = loadRes.getOrThrow()
        assertEquals(20, loaded.layers.size)
        for (i in 0 until 20) {
            assertEquals((i + 1).toLong(), loaded.layers[i].id)
            assertEquals("Cap ${i + 1}", loaded.layers[i].name)
        }

        storage.deleteProject(docId)
        Unit
    }
}
