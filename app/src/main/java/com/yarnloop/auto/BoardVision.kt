package com.yarnloop.auto

import android.graphics.Bitmap
import android.graphics.Color

/** Local color vision. It reports observations, never guessed game moves. */
object BoardVision {
    data class SpoolObservation(val row: Int, val column: Int, val color: String, val confidence: Float)

    fun inspect(bitmap: Bitmap): List<SpoolObservation> {
        require(bitmap.width > 0 && bitmap.height > 0) { "Bitmap must not be empty" }
        val w = bitmap.width
        val h = bitmap.height
        val xs = floatArrayOf(.34f, .50f, .66f)
        val ys = floatArrayOf(.74f, .82f, .90f)
        val result = mutableListOf<SpoolObservation>()
        ys.forEachIndexed { r, yf ->
            xs.forEachIndexed { c, xf ->
                val cx = (w * xf).toInt().coerceIn(0, w - 1)
                val cy = (h * yf).toInt().coerceIn(0, h - 1)
                val samples = mutableListOf<Int>()
                for (dy in -5..5 step 2) for (dx in -5..5 step 2) {
                    val x = (cx + dx).coerceIn(0, w - 1)
                    val y = (cy + dy).coerceIn(0, h - 1)
                    samples += bitmap.getPixel(x, y)
                }
                val classified = samples.map(::classify).filter { it != "unknown" }
                val winner = classified.groupingBy { it }.eachCount().maxByOrNull { it.value }
                val name = winner?.key ?: "unknown"
                val confidence = winner?.value?.toFloat()?.div(samples.size) ?: 0f
                result += SpoolObservation(r + 1, c + 1, name, confidence)
            }
        }
        return result
    }

    private fun classify(color: Int): String {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        val hue = hsv[0]
        if (hsv[2] < .22f) return "black"
        if (hsv[1] < .20f) return "unknown"
        return when {
            hue < 12f || hue >= 345f -> "red"
            hue < 42f -> "orange"
            hue < 68f -> "yellow"
            hue < 160f -> "green"
            hue < 195f -> "cyan"
            hue < 255f -> "blue"
            hue < 300f -> "purple"
            else -> "pink"
        }
    }
}
