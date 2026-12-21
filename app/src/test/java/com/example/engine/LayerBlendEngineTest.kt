package com.example.engine

import com.example.model.BlendMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 🧪 Batería exhaustiva de pruebas unitarias para el motor de fusión de capas (LayerBlendEngine).
 * Valida matemáticamente el comportamiento sobre fondos blanco, gris y negro con diversos colores y opacidades.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LayerBlendEngineTest {

    private val engine = LayerBlendEngine.defaultInstance

    // Helper colors
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val gray = 0xFF808080.toInt()
    private val red = 0xFFFF0000.toInt()
    private val green = 0xFF00FF00.toInt()
    private val blue = 0xFF0000FF.toInt()
    private val transparent = 0x00000000

    private fun getA(argb: Int): Int = (argb ushr 24) and 0xFF
    private fun getR(argb: Int): Int = (argb ushr 16) and 0xFF
    private fun getG(argb: Int): Int = (argb ushr 8) and 0xFF
    private fun getB(argb: Int): Int = argb and 0xFF

    private fun assertColorNear(expected: Int, actual: Int, tolerance: Int = 3) {
        val expA = getA(expected); val actA = getA(actual)
        val expR = getR(expected); val actR = getR(actual)
        val expG = getG(expected); val actG = getG(actual)
        val expB = getB(expected); val actB = getB(actual)

        assertTrue(
            "Alpha mismatch: expected $expA but got $actA (exp=0x${Integer.toHexString(expected)}, act=0x${Integer.toHexString(actual)})",
            abs(expA - actA) <= tolerance
        )
        assertTrue(
            "Red mismatch: expected $expR but got $actR (exp=0x${Integer.toHexString(expected)}, act=0x${Integer.toHexString(actual)})",
            abs(expR - actR) <= tolerance
        )
        assertTrue(
            "Green mismatch: expected $expG but got $actG (exp=0x${Integer.toHexString(expected)}, act=0x${Integer.toHexString(actual)})",
            abs(expG - actG) <= tolerance
        )
        assertTrue(
            "Blue mismatch: expected $expB but got $actB (exp=0x${Integer.toHexString(expected)}, act=0x${Integer.toHexString(actual)})",
            abs(expB - actB) <= tolerance
        )
    }

    @Test
    fun testNormalBlend() {
        // Red over white -> Red
        val res = engine.blendSinglePixel(white, red, 1.0f, BlendMode.NORMAL)
        assertColorNear(red, res)

        // Transparent over white -> White untouched
        val resTrans = engine.blendSinglePixel(white, transparent, 1.0f, BlendMode.NORMAL)
        assertEquals(white, resTrans)

        // 50% opacity red over white -> Pink (255, 128, 128)
        val resHalf = engine.blendSinglePixel(white, red, 0.5f, BlendMode.NORMAL)
        assertColorNear(0xFFFF7F7F.toInt(), resHalf)
    }

    @Test
    fun testMultiplyBlend() {
        // Red (1,0,0) * White (1,1,1) = Red (1,0,0)
        val resRedWhite = engine.blendSinglePixel(white, red, 1.0f, BlendMode.MULTIPLY)
        assertColorNear(red, resRedWhite)

        // Red (1,0,0) * Blue (0,0,1) = Black (0,0,0)
        val resRedBlue = engine.blendSinglePixel(blue, red, 1.0f, BlendMode.MULTIPLY)
        assertColorNear(black, resRedBlue)

        // Gray (0.5) * Gray (0.5) = Dark Gray (0.25 -> ~64)
        val resGrayGray = engine.blendSinglePixel(gray, gray, 1.0f, BlendMode.MULTIPLY)
        assertColorNear(0xFF404040.toInt(), resGrayGray)

        // Transparent over White in Multiply must NOT darken or erase the backdrop
        val resTrans = engine.blendSinglePixel(white, transparent, 1.0f, BlendMode.MULTIPLY)
        assertEquals(white, resTrans)
    }

    @Test
    fun testScreenBlend() {
        // Red (1,0,0) Screen Green (0,1,0) = Yellow (1,1,0)
        val resRedGreen = engine.blendSinglePixel(green, red, 1.0f, BlendMode.SCREEN)
        assertColorNear(0xFFFFFF00.toInt(), resRedGreen)

        // Any color Screen Black (0,0,0) = Original color
        val resRedBlack = engine.blendSinglePixel(black, red, 1.0f, BlendMode.SCREEN)
        assertColorNear(red, resRedBlack)

        // Any color Screen White (1,1,1) = White
        val resRedWhite = engine.blendSinglePixel(white, red, 1.0f, BlendMode.SCREEN)
        assertColorNear(white, resRedWhite)
    }

    @Test
    fun testOverlayBlend() {
        // Overlay over Gray (0.5):
        // White overlay on Gray -> White
        val resWhiteGray = engine.blendSinglePixel(gray, white, 1.0f, BlendMode.OVERLAY)
        assertColorNear(white, resWhiteGray)

        // Black overlay on Gray -> Black
        val resBlackGray = engine.blendSinglePixel(gray, black, 1.0f, BlendMode.OVERLAY)
        assertColorNear(black, resBlackGray)

        // Gray overlay on Gray -> Gray
        val resGrayGray = engine.blendSinglePixel(gray, gray, 1.0f, BlendMode.OVERLAY)
        assertColorNear(gray, resGrayGray)
    }

    @Test
    fun testDifferenceBlend() {
        // Difference Red against White -> Cyan (0, 1, 1) = 0xFF00FFFF
        val resRedWhite = engine.blendSinglePixel(white, red, 1.0f, BlendMode.DIFFERENCE)
        assertColorNear(0xFF00FFFF.toInt(), resRedWhite)

        // Difference Red against Red -> Black (0, 0, 0)
        val resRedRed = engine.blendSinglePixel(red, red, 1.0f, BlendMode.DIFFERENCE)
        assertColorNear(black, resRedRed)

        // Difference White against Black -> White
        val resWhiteBlack = engine.blendSinglePixel(black, white, 1.0f, BlendMode.DIFFERENCE)
        assertColorNear(white, resWhiteBlack)
    }

    @Test
    fun testAddAndSubtractBlend() {
        // Add: Red + Green = Yellow (255, 255, 0)
        val resAdd = engine.blendSinglePixel(green, red, 1.0f, BlendMode.ADD)
        assertColorNear(0xFFFFFF00.toInt(), resAdd)

        // Subtract: White - Red = Cyan (0, 255, 255)
        val resSub = engine.blendSinglePixel(white, red, 1.0f, BlendMode.SUBTRACT)
        assertColorNear(0xFF00FFFF.toInt(), resSub)

        // Subtract: Red - White = Black (0, 0, 0 clamped)
        val resSubClamp = engine.blendSinglePixel(red, white, 1.0f, BlendMode.SUBTRACT)
        assertColorNear(black, resSubClamp)
    }

    @Test
    fun testDarkenAndLightenBlend() {
        // Darken: min(Red, Green) -> Black
        val resDark = engine.blendSinglePixel(green, red, 1.0f, BlendMode.DARKEN)
        assertColorNear(black, resDark)

        // Lighten: max(Red, Green) -> Yellow
        val resLight = engine.blendSinglePixel(green, red, 1.0f, BlendMode.LIGHTEN)
        assertColorNear(0xFFFFFF00.toInt(), resLight)
    }

    @Test
    fun testOpacityPreservation() {
        // 0% opacity source layer must leave destination 100% untouched
        val resZero = engine.blendSinglePixel(white, red, 0.0f, BlendMode.MULTIPLY)
        assertEquals(white, resZero)

        val resZeroDiff = engine.blendSinglePixel(gray, red, 0.0f, BlendMode.DIFFERENCE)
        assertEquals(gray, resZeroDiff)
    }
}
