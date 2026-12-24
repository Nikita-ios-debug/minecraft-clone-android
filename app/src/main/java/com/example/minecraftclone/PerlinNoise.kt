package com.example.minecraftclone

import kotlin.math.floor

class PerlinNoise(seed: Int = 0) {
    private val p: IntArray

    init {
        val arr = IntArray(256) { it }
        var state = seed.toLong() and 0xFFFFFFFFL
        state = (state + 0x9E3779B97F4A7C15uL.toLong()) and 0xFFFFFFFFL
        fun next(): Long {
            state = (state * 6364136223846793005L + 1442695040888963407L) and 0xFFFFFFFFFFFFL
            return state
        }
        for (i in 255 downTo 1) {
            val j = (next() % (i + 1)).toInt()
            val t = arr[i]; arr[i] = arr[j]; arr[j] = t
        }
        p = IntArray(512) { arr[it % 256] }
    }

    fun noise(x: Double, y: Double): Double {
        val xi = floor(x).toInt() and 255
        val yi = floor(y).toInt() and 255
        val xf = x - floor(x); val yf = y - floor(y)
        val u = fade(xf); val v = fade(yf)
        val aa = p[p[xi] + yi]; val ab = p[p[xi] + yi + 1]
        val ba = p[p[xi + 1] + yi]; val bb = p[p[xi + 1] + yi + 1]
        val x1 = lerp(grad(aa, xf, yf), grad(ba, xf - 1, yf), u)
        val x2 = lerp(grad(ab, xf, yf - 1), grad(bb, xf - 1, yf - 1), u)
        return lerp(x1, x2, v)
    }

    fun noise3D(x: Double, y: Double, z: Double): Double {
        val xi = floor(x).toInt() and 255
        val yi = floor(y).toInt() and 255
        val zi = floor(z).toInt() and 255
        val xf = x - floor(x); val yf = y - floor(y); val zf = z - floor(z)
        val u = fade(xf); val v = fade(yf); val w = fade(zf)
        val aaa = p[p[p[xi] + yi] + zi]; val aba = p[p[p[xi] + yi + 1] + zi]
        val aab = p[p[p[xi] + yi] + zi + 1]; val abb = p[p[p[xi] + yi + 1] + zi + 1]
        val baa = p[p[p[xi + 1] + yi] + zi]; val bba = p[p[p[xi + 1] + yi + 1] + zi]
        val bab = p[p[p[xi + 1] + yi] + zi + 1]; val bbb = p[p[p[xi + 1] + yi + 1] + zi + 1]
        val y1 = lerp(
            lerp(grad3(aaa, xf, yf, zf), grad3(baa, xf - 1, yf, zf), u),
            lerp(grad3(aba, xf, yf - 1, zf), grad3(bba, xf - 1, yf - 1, zf), u), v
        )
        val y2 = lerp(
            lerp(grad3(aab, xf, yf, zf - 1), grad3(bab, xf - 1, yf, zf - 1), u),
            lerp(grad3(abb, xf, yf - 1, zf - 1), grad3(bbb, xf - 1, yf - 1, zf - 1), u), v
        )
        return lerp(y1, y2, w)
    }

    fun fbm(x: Double, y: Double, octaves: Int = 4): Double {
        var total = 0.0; var amp = 1.0; var freq = 1.0; var maxV = 0.0
        for (i in 0 until octaves) {
            total += noise(x * freq, y * freq) * amp
            maxV += amp; amp *= 0.5; freq *= 2.0
        }
        return total / maxV
    }

    private fun fade(t: Double) = t * t * t * (t * (t * 6 - 15) + 10)
    private fun lerp(a: Double, b: Double, t: Double) = a + t * (b - a)
    private fun grad(h: Int, x: Double, y: Double): Double {
        val hh = h and 3
        val u = if (hh < 2) x else y
        val v = if (hh < 2) y else x
        return if ((hh and 2) == 0) u else v
    }
    private fun grad3(h: Int, x: Double, y: Double, z: Double): Double {
        val hh = h and 15
        val u = if (hh < 8) x else y
        val v = if (hh < 4) y else (if (hh == 12 || hh == 14) x else z)
        return (if ((hh and 1) == 0) u else -u) + (if ((hh and 2) == 0) v else -v)
    }
}
