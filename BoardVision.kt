package com.yarnloop.auto

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min

/** Lightweight on-device color sampler. It deliberately reports observations, not guessed moves. */
object BoardVision {
    data class SpoolObservation(val row: Int, val column: Int, val color: String, val confidence: Float)

    fun inspect(bitmap: Bitmap): List<SpoolObservation> {
        val w = bitmap.width
        val h = bitmap.height
        // Yarn Loop's lower spool rack is approximately in this normalized area.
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
                val classified = samples.map { classify(it) }.filter { it.first != "unknown" }
                val winner = classified.groupingBy { it.first }.eachCount().maxByOrNull { it.value }
                val name = winner?.key ?: "unknown"
                val confidence = if (classified.isEmpty()) 0f else (winner!!.value.toFloat() / samples.size)
                result += SpoolObservation(r + 1, c + 1, name, confidence)
            }
        }
        return result
    }

    private fun classify(color: Int): Pair<String, Float> {
        val red = Color.red(color).toFloat()
        val green = Color.green(color).toFloat()
        val blue = Color.blue(color).toFloat()
        val hi = max(red, max(green, blue))
        val lo = min(red, min(green, blue))
        if (hi < 65f) return "black" to 1f
        if (hi - lo < 35f) return "unknown" to 0f
        return when {
            blue > red * 1.18f && blue > green * 1.12f -> "blue" to 1f
            green > red * 1.18f && green > blue * .92f -> "green" to 1f
            red > blue * 1.18f && green < red * .78f -> "orange" to 1f
            red > 150 && blue > 100 && green < 170 -> "pink" to 1f
            else -> "unknown" to 0f
        }
    }
}
