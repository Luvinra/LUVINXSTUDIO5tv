package com.example.brushengine.rendering

import android.graphics.Rect
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Acumulador de rectángulo sucio (Dirty Rect) para invalidaciones ultrarrápidas del lienzo.
 */
class DirtyRectCollector {

    private var left = Int.MAX_VALUE
    private var top = Int.MAX_VALUE
    private var right = Int.MIN_VALUE
    private var bottom = Int.MIN_VALUE
    private var hasDabs = false

    fun reset() {
        left = Int.MAX_VALUE
        top = Int.MAX_VALUE
        right = Int.MIN_VALUE
        bottom = Int.MIN_VALUE
        hasDabs = false
    }

    fun includeDab(centerX: Float, centerY: Float, radius: Float) {
        hasDabs = true
        val padding = 4 // Margen de seguridad para antialiasing
        val l = floor(centerX - radius - padding).toInt()
        val t = floor(centerY - radius - padding).toInt()
        val r = (centerX + radius + padding).toInt() + 1
        val b = (centerY + radius + padding).toInt() + 1

        left = min(left, l)
        top = min(top, t)
        right = max(right, r)
        bottom = max(bottom, b)
    }

    fun getDirtyRect(boundsLimit: Rect? = null): Rect? {
        if (!hasDabs) return null
        val rect = Rect(left, top, right, bottom)
        if (boundsLimit != null) {
            rect.intersect(boundsLimit)
        }
        return rect
    }
}
