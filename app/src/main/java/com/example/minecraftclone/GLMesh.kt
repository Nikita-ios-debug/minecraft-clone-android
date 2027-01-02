package com.example.minecraftclone

import android.graphics.Color
import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder

// A small mesh for the block highlight, the cracks and the animals.
// Vertex layout is the same as a chunk mesh: position, normal, uv (8 floats).
class GLMesh(
    private val vertices: FloatArray,
    private val indices: ShortArray,
    private val mode: Int
) {
    private var vbo = 0
    private var ibo = 0
    private var uploaded = false
    private var instVbo = 0
    private var instBuffer: java.nio.FloatBuffer? = null

    private val vertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(vertices).position(0) }
    private val indexBuffer = ByteBuffer.allocateDirect(indices.size * 2)
        .order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(indices).position(0) }

    fun upload() {
        if (uploaded) return
        val ids = IntArray(2)
        GLES30.glGenBuffers(2, ids, 0)
        vbo = ids[0]
        ibo = ids[1]
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4,
            vertexBuffer, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2,
            indexBuffer, GLES30.GL_STATIC_DRAW)
        uploaded = true
    }

    fun draw(attribPos: Int, attribNorm: Int, attribUV: Int) {
        if (!uploaded) upload()
        if (!uploaded) return
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glEnableVertexAttribArray(attribPos)
        GLES30.glVertexAttribPointer(attribPos, 3, GLES30.GL_FLOAT, false,
            ChunkRenderer.STRIDE_BYTES, 0)
        GLES30.glEnableVertexAttribArray(attribNorm)
        GLES30.glVertexAttribPointer(attribNorm, 3, GLES30.GL_FLOAT, false,
            ChunkRenderer.STRIDE_BYTES, 12)
        GLES30.glEnableVertexAttribArray(attribUV)
        GLES30.glVertexAttribPointer(attribUV, 2, GLES30.GL_FLOAT, false,
            ChunkRenderer.STRIDE_BYTES, 24)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glDrawElements(mode, indices.size, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    // Draws the same mesh many times in one call. Each instance is 12 floats:
    // colour r, g, b, a, position x, y, z, 1, scale x, y, z, yaw in radians.
    fun drawInstanced(
        attribPos: Int, attribNorm: Int, attribUV: Int,
        locColor: Int, locPos: Int, locParams: Int,
        data: FloatArray, count: Int
    ) {
        if (count <= 0) return
        if (!uploaded) upload()
        if (!uploaded) return
        if (instVbo == 0) {
            val ids = IntArray(1)
            GLES30.glGenBuffers(1, ids, 0)
            instVbo = ids[0]
        }
        val floats = count * 12
        val old = instBuffer
        val buf: java.nio.FloatBuffer = if (old != null && old.capacity() >= floats) {
            old
        } else {
            ByteBuffer.allocateDirect(floats * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer().also { instBuffer = it }
        }
        buf.clear()
        buf.put(data, 0, floats).position(0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glEnableVertexAttribArray(attribPos)
        GLES30.glVertexAttribPointer(attribPos, 3, GLES30.GL_FLOAT, false,
            ChunkRenderer.STRIDE_BYTES, 0)
        GLES30.glEnableVertexAttribArray(attribNorm)
        GLES30.glVertexAttribPointer(attribNorm, 3, GLES30.GL_FLOAT, false,
            ChunkRenderer.STRIDE_BYTES, 12)
        GLES30.glEnableVertexAttribArray(attribUV)
        GLES30.glVertexAttribPointer(attribUV, 2, GLES30.GL_FLOAT, false,
            ChunkRenderer.STRIDE_BYTES, 24)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, floats * 4, buf, GLES30.GL_DYNAMIC_DRAW)
        val stride = 12 * 4
        GLES30.glEnableVertexAttribArray(locColor)
        GLES30.glVertexAttribPointer(locColor, 4, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glVertexAttribDivisor(locColor, 1)
        GLES30.glEnableVertexAttribArray(locPos)
        GLES30.glVertexAttribPointer(locPos, 4, GLES30.GL_FLOAT, false, stride, 16)
        GLES30.glVertexAttribDivisor(locPos, 1)
        GLES30.glEnableVertexAttribArray(locParams)
        GLES30.glVertexAttribPointer(locParams, 4, GLES30.GL_FLOAT, false, stride, 32)
        GLES30.glVertexAttribDivisor(locParams, 1)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glDrawElementsInstanced(mode, indices.size, GLES30.GL_UNSIGNED_SHORT, 0, count)

        // Back to a plain mesh for the next draw call.
        GLES30.glVertexAttribDivisor(locColor, 0)
        GLES30.glVertexAttribDivisor(locPos, 0)
        GLES30.glVertexAttribDivisor(locParams, 0)
        GLES30.glDisableVertexAttribArray(locColor)
        GLES30.glDisableVertexAttribArray(locPos)
        GLES30.glDisableVertexAttribArray(locParams)
    }
}

// Meshes and textures that the game draws on top of the chunks.
// A new GL context loses all of them, so clear() runs in onSurfaceCreated.
object ExtraGL {
    private var cube: GLMesh? = null
    private var edges: GLMesh? = null
    private var crackTexture = 0
    private var whiteTexture = 0

    fun clear() {
        // The old ids belong to a dead context. Do not delete them there.
        cube = null
        edges = null
        crackTexture = 0
        whiteTexture = 0
    }

    // A cube of size 1 around the origin, used for animals and for cracks.
    fun cube(): GLMesh {
        cube?.let { return it }
        val verts = ArrayList<Float>(6 * 4 * 8)
        val idx = ArrayList<Short>(36)
        val h = 0.5f

        fun quad(
            x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float,
            flip: Boolean = false
        ) {
            val base = (verts.size / 8).toShort()
            for ((x, y, z, u, v) in listOf(
                listOf(x0, y0, z0, 0f, 1f), listOf(x1, y1, z1, 1f, 1f),
                listOf(x2, y2, z2, 1f, 0f), listOf(x3, y3, z3, 0f, 0f)
            )) {
                verts.add(x); verts.add(y); verts.add(z)
                verts.add(nx); verts.add(ny); verts.add(nz)
                verts.add(u); verts.add(v)
            }
            // The side faces are clockwise from outside: wind them the other way.
            if (flip) {
                idx.add(base); idx.add((base + 2).toShort()); idx.add((base + 1).toShort())
                idx.add(base); idx.add((base + 3).toShort()); idx.add((base + 2).toShort())
            } else {
                idx.add(base); idx.add((base + 1).toShort()); idx.add((base + 2).toShort())
                idx.add(base); idx.add((base + 2).toShort()); idx.add((base + 3).toShort())
            }
        }

        quad(h, -h, -h, h, -h, h, h, h, h, h, h, -h, 1f, 0f, 0f, true)
        quad(-h, -h, h, -h, -h, -h, -h, h, -h, -h, h, h, -1f, 0f, 0f, true)
        quad(-h, h, -h, -h, h, h, h, h, h, h, h, -h, 0f, 1f, 0f)
        quad(-h, -h, h, -h, -h, -h, h, -h, -h, h, -h, h, 0f, -1f, 0f)
        quad(h, -h, h, -h, -h, h, -h, h, h, h, h, h, 0f, 0f, 1f, true)
        quad(-h, -h, -h, h, -h, -h, h, h, -h, -h, h, -h, 0f, 0f, -1f, true)

        val mesh = GLMesh(verts.toFloatArray(), idx.toShortArray(), GLES30.GL_TRIANGLES)
        mesh.upload()
        cube = mesh
        return mesh
    }

    // The 12 edges of the same cube, drawn as lines for the block highlight.
    fun edges(): GLMesh {
        edges?.let { return it }
        val h = 0.5f
        val corners = floatArrayOf(
            -h, -h, -h, h, -h, -h, h, h, -h, -h, h, -h,
            -h, -h, h, h, -h, h, h, h, h, -h, h, h
        )
        val pairs = shortArrayOf(
            0, 1, 1, 2, 2, 3, 3, 0,
            4, 5, 5, 6, 6, 7, 7, 4,
            0, 4, 1, 5, 2, 6, 3, 7
        )
        val verts = FloatArray(8 * 8)
        for (i in 0 until 8) {
            verts[i * 8] = corners[i * 3]
            verts[i * 8 + 1] = corners[i * 3 + 1]
            verts[i * 8 + 2] = corners[i * 3 + 2]
            verts[i * 8 + 3] = 0f
            verts[i * 8 + 4] = 1f
            verts[i * 8 + 5] = 0f
        }
        val mesh = GLMesh(verts, pairs, GLES30.GL_LINES)
        mesh.upload()
        edges = mesh
        return mesh
    }

    fun crack(): Int {
        if (crackTexture != 0) return crackTexture
        val size = 64
        val pixels = IntArray(size * size)
        val rnd = java.util.Random(4242L)
        for (i in 0 until 12) {
            var x = size / 2f
            var y = size / 2f
            val angle = rnd.nextFloat() * 6.283f
            var dx = Math.cos(angle.toDouble()).toFloat()
            var dy = Math.sin(angle.toDouble()).toFloat()
            val steps = 18 + rnd.nextInt(22)
            for (s in 0 until steps) {
                val xi = x.toInt()
                val yi = y.toInt()
                if (xi in 0 until size && yi in 0 until size) pixels[yi * size + xi] = 0xFF101010.toInt()
                x += dx
                y += dy
                dx += (rnd.nextFloat() - 0.5f) * 0.25f
                dy += (rnd.nextFloat() - 0.5f) * 0.25f
            }
        }
        crackTexture = upload(pixels, size)
        return crackTexture
    }

    fun white(): Int {
        if (whiteTexture != 0) return whiteTexture
        whiteTexture = upload(IntArray(1) { Color.WHITE }, 1)
        return whiteTexture
    }

    private fun upload(pixels: IntArray, size: Int): Int {
        val bytes = ByteArray(pixels.size * 4)
        for (i in pixels.indices) {
            val c = pixels[i]
            bytes[i * 4] = Color.red(c).toByte()
            bytes[i * 4 + 1] = Color.green(c).toByte()
            bytes[i * 4 + 2] = Color.blue(c).toByte()
            bytes[i * 4 + 3] = Color.alpha(c).toByte()
        }
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        if (ids[0] == 0) return 0
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, size, size, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, ByteBuffer.wrap(bytes))
        return ids[0]
    }
}
