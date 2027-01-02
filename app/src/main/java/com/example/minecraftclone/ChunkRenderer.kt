package com.example.minecraftclone

import android.content.Context
import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

class ChunkRenderer(private val world: World, private val context: Context) {

    // Vertex layout: position (3 floats), normal (3 floats), uv (2 floats).
    companion object {
        const val FLOATS_PER_VERTEX = 8
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

        // One GL texture per picture for the whole game, not one per chunk mesh.
        private val textures = HashMap<String, Int>()

        // Picture size of the block textures: 16, 512 (high) or 1024 (ultra).
        @Volatile
        var textureSize = TexturePack.SIZE
            private set

        // The quality level changed: drop the old textures, the next draw loads new ones.
        fun setTextureQuality(quality: Int) {
            val size = TexturePack.sizeFor(quality)
            if (size == textureSize) return
            synchronized(textures) {
                textureSize = size
                for (id in textures.values) {
                    if (id != 0) try { GLES30.glDeleteTextures(1, intArrayOf(id), 0) } catch (_: Exception) {}
                }
                textures.clear()
            }
        }

        // Call after a new GL context: the old texture ids are gone.
        fun clearTextureCache() {
            synchronized(textures) {
                for (id in textures.values) {
                    if (id != 0) try { GLES30.glDeleteTextures(1, intArrayOf(id), 0) } catch (_: Exception) {}
                }
                textures.clear()
            }
        }
    }

    private fun textureFor(name: String, fallback: BlockType): Int {
        val size = textureSize
        val key = "$size|$name"
        synchronized(textures) { textures[key]?.let { if (it != 0) return it } }
        val tex = uploadTexture(name, fallback, size)
        synchronized(textures) { textures[key] = tex }
        return tex
    }

    private fun uploadTexture(name: String, fallback: BlockType, size: Int): Int {
        // The PNG file wins. BlockType draws a picture only when the file is missing.
        val bytes = TexturePack.rgba(context, name, size)
            ?: TexturePack.upscale(fallback.generateTextureBytes(), size)
        val tex = IntArray(1)
        GLES30.glGenTextures(1, tex, 0)
        if (tex[0] == 0) return 0
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        // Crisp pixels close up, mipmaps far away: no shimmering on the horizon.
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER,
            GLES30.GL_NEAREST_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA,
            size, size, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, ByteBuffer.wrap(bytes))
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        return tex[0]
    }

    inner class MeshData(
        val type: BlockType,
        val texName: String,
        val vertexBuffer: FloatBuffer,
        val indexBuffer: ShortBuffer,
        val vertexCount: Int,
        val indexCount: Int
    ) {
        var vbo = 0
        var ibo = 0
        var textureId = 0
        var uploaded = false

        fun uploadToGL() {
            if (uploaded) return
            val va = IntArray(1)
            GLES30.glGenBuffers(1, va, 0)
            vbo = va[0]
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER,
                vertexBuffer.capacity() * 4, vertexBuffer, GLES30.GL_STATIC_DRAW)

            val ia = IntArray(1)
            GLES30.glGenBuffers(1, ia, 0)
            ibo = ia[0]
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER,
                indexBuffer.capacity() * 2, indexBuffer, GLES30.GL_STATIC_DRAW)

            textureId = textureFor(texName, type)
            uploaded = true
        }

        // Free the GL buffers of this mesh. The shared block textures stay alive.
        fun release() {
            if (!uploaded) return
            GLES30.glDeleteBuffers(1, intArrayOf(vbo), 0)
            GLES30.glDeleteBuffers(1, intArrayOf(ibo), 0)
            vbo = 0
            ibo = 0
            uploaded = false
        }

        fun draw(attribPos: Int, attribNorm: Int, attribUV: Int) {
            if (!uploaded) return
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
            GLES30.glEnableVertexAttribArray(attribPos)
            GLES30.glVertexAttribPointer(attribPos, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 0)
            GLES30.glEnableVertexAttribArray(attribNorm)
            GLES30.glVertexAttribPointer(attribNorm, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 12)
            GLES30.glEnableVertexAttribArray(attribUV)
            GLES30.glVertexAttribPointer(attribUV, 2, GLES30.GL_FLOAT, false, STRIDE_BYTES, 24)

            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        }
    }

    // Blocks of one type and one picture share a mesh.
    // Plain arrays, not boxed lists: chunk rebuilds run on every block edit.
    private class MeshBuilder(val type: BlockType, val texName: String) {
        var verts = FloatArray(FLOATS_PER_VERTEX * 64)
        var vertCount = 0
        var idx = ShortArray(96)
        var idxCount = 0

        fun addQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float,
            flip: Boolean = false,
            u0: Float = 0f,
            u1: Float = 1f,
            vTop: Float = 0f,
            vBottom: Float = 1f
        ) {
            var v = vertCount * FLOATS_PER_VERTEX
            if (v + 4 * FLOATS_PER_VERTEX > verts.size) verts = verts.copyOf(verts.size * 2)
            val base = vertCount.toShort()
            fun vertex(x: Float, y: Float, z: Float, u: Float, vv: Float) {
                verts[v++] = x; verts[v++] = y; verts[v++] = z
                verts[v++] = nx; verts[v++] = ny; verts[v++] = nz
                verts[v++] = u; verts[v++] = vv
            }
            vertex(x0, y0, z0, u0, vBottom)
            vertex(x1, y1, z1, u1, vBottom)
            vertex(x2, y2, z2, u1, vTop)
            vertex(x3, y3, z3, u0, vTop)
            vertCount += 4

            var i = idxCount
            if (i + 6 > idx.size) idx = idx.copyOf(idx.size * 2)

            // The side faces are given in clockwise order from outside, so only
            // here the two triangles are wound the other way. Without this the
            // phone drops the walls and only the tops of the blocks show.
            if (flip) {
                idx[i++] = base
                idx[i++] = (base + 2).toShort()
                idx[i++] = (base + 1).toShort()
                idx[i++] = base
                idx[i++] = (base + 3).toShort()
                idx[i++] = (base + 2).toShort()
            } else {
                idx[i++] = base
                idx[i++] = (base + 1).toShort()
                idx[i++] = (base + 2).toShort()
                idx[i++] = base
                idx[i++] = (base + 2).toShort()
                idx[i++] = (base + 3).toShort()
            }
            idxCount = i
        }
    }

    fun buildChunkMeshes(key: ChunkKey): List<MeshData> {
        val entries = world.chunkEntries(key) ?: return emptyList()
        // Two levels: block type, then picture name. No key string per face.
        val builders = LinkedHashMap<Int, LinkedHashMap<String, MeshBuilder>>()

        for (entry in entries) {
            val p = entry.key
            val type = entry.value
            val cx = p.x.toFloat()
            val cy = p.y.toFloat()
            val cz = p.z.toFloat()
            val h = 0.5f

            // A torch is a small stick with a flame, not a full block.
            if (type == BlockType.TORCH) {
                val tex = TexturePack.cachedName(type, 0)
                val typeBuilders = builders.getOrPut(type.id) { LinkedHashMap() }
                val builder = typeBuilders.getOrPut(tex) { MeshBuilder(type, tex) }
                addTorch(builder, cx, cy, cz)
                continue
            }

            for (face in 0 until 6) {
                val nx = when (face) { 0 -> 1; 1 -> -1; else -> 0 }
                val ny = when (face) { 2 -> 1; 3 -> -1; else -> 0 }
                val nz = when (face) { 4 -> 1; 5 -> -1; else -> 0 }
                if (!shouldRender(p.x + nx, p.y + ny, p.z + nz, type)) continue

                val tex = TexturePack.cachedName(type, face)
                val typeBuilders = builders.getOrPut(type.id) { LinkedHashMap() }
                val builder = typeBuilders.getOrPut(tex) { MeshBuilder(type, tex) }
                when (face) {
                    0 -> builder.addQuad(cx + h, cy - h, cz - h, cx + h, cy - h, cz + h,
                        cx + h, cy + h, cz + h, cx + h, cy + h, cz - h, 1f, 0f, 0f, true)
                    1 -> builder.addQuad(cx - h, cy - h, cz + h, cx - h, cy - h, cz - h,
                        cx - h, cy + h, cz - h, cx - h, cy + h, cz + h, -1f, 0f, 0f, true)
                    2 -> builder.addQuad(cx - h, cy + h, cz - h, cx - h, cy + h, cz + h,
                        cx + h, cy + h, cz + h, cx + h, cy + h, cz - h, 0f, 1f, 0f)
                    3 -> builder.addQuad(cx - h, cy - h, cz + h, cx - h, cy - h, cz - h,
                        cx + h, cy - h, cz - h, cx + h, cy - h, cz + h, 0f, -1f, 0f)
                    4 -> builder.addQuad(cx + h, cy - h, cz + h, cx - h, cy - h, cz + h,
                        cx - h, cy + h, cz + h, cx + h, cy + h, cz + h, 0f, 0f, 1f, true)
                    else -> builder.addQuad(cx - h, cy - h, cz - h, cx + h, cy - h, cz - h,
                        cx + h, cy + h, cz - h, cx - h, cy + h, cz - h, 0f, 0f, -1f, true)
                }
            }
        }

        val meshes = ArrayList<MeshData>(builders.size)
        for (typeBuilders in builders.values) {
            for (builder in typeBuilders.values) {
                if (builder.idxCount == 0) continue
                meshes.add(toMesh(builder))
            }
        }
        return meshes
    }

    // Torch: a thin wooden stick at the bottom with a small flame on top.
    // The UV windows pick the stick and flame parts of the 16 x 16 torch picture.
    private fun addTorch(b: MeshBuilder, cx: Float, cy: Float, cz: Float) {
        val bottom = cy - 0.5f
        val stickHalf = 0.0625f
        val stickTop = cy + 0.125f
        val flameHalf = 0.09375f
        val flameBottom = cy + 0.0625f
        val flameTop = cy + 0.375f

        fun sides(h: Float, y0: Float, y1: Float, u0: Float, u1: Float, vt: Float, vb: Float) {
            b.addQuad(cx + h, y0, cz - h, cx + h, y0, cz + h,
                cx + h, y1, cz + h, cx + h, y1, cz - h, 1f, 0f, 0f, true, u0, u1, vt, vb)
            b.addQuad(cx - h, y0, cz + h, cx - h, y0, cz - h,
                cx - h, y1, cz - h, cx - h, y1, cz + h, -1f, 0f, 0f, true, u0, u1, vt, vb)
            b.addQuad(cx + h, y0, cz + h, cx - h, y0, cz + h,
                cx - h, y1, cz + h, cx + h, y1, cz + h, 0f, 0f, 1f, true, u0, u1, vt, vb)
            b.addQuad(cx - h, y0, cz - h, cx + h, y0, cz - h,
                cx + h, y1, cz - h, cx - h, y1, cz - h, 0f, 0f, -1f, true, u0, u1, vt, vb)
        }

        // Stick: picture columns 7..9, rows 8..16.
        sides(stickHalf, bottom, stickTop, 7f / 16f, 9f / 16f, 8f / 16f, 1f)
        // Flame: picture columns 6..10, rows 2..8. The alpha cutout shapes the tip.
        sides(flameHalf, flameBottom, flameTop, 6f / 16f, 10f / 16f, 2f / 16f, 8f / 16f)
        // Flame top: bright yellow middle.
        b.addQuad(cx - flameHalf, flameTop, cz - flameHalf, cx - flameHalf, flameTop, cz + flameHalf,
            cx + flameHalf, flameTop, cz + flameHalf, cx + flameHalf, flameTop, cz - flameHalf,
            0f, 1f, 0f, false, 7f / 16f, 9f / 16f, 2f / 16f, 4f / 16f)
    }

    private fun toMesh(builder: MeshBuilder): MeshData {
        val vFloats = builder.vertCount * FLOATS_PER_VERTEX
        val vBuf = ByteBuffer.allocateDirect(vFloats * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        vBuf.put(builder.verts, 0, vFloats).position(0)
        val iCount = builder.idxCount
        val iBuf = ByteBuffer.allocateDirect(iCount * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer()
        iBuf.put(builder.idx, 0, iCount).position(0)
        return MeshData(builder.type, builder.texName, vBuf, iBuf,
            builder.vertCount, iCount)
    }

    private fun shouldRender(x: Int, y: Int, z: Int, type: BlockType): Boolean {
        val nt = world.getBlock(x, y, z)
        if (nt == BlockType.AIR) return true
        if (nt == BlockType.WATER) return type != BlockType.WATER
        if (nt == BlockType.GLASS) return type != BlockType.GLASS
        if (nt == BlockType.LEAVES) return type != BlockType.LEAVES
        if (nt == BlockType.TALL_GRASS) return type != BlockType.TALL_GRASS
        if (nt == BlockType.FLOWER) return type != BlockType.FLOWER
        // A torch is thin: keep the faces of the blocks behind it.
        if (nt == BlockType.TORCH) return type != BlockType.TORCH
        return !nt.isTransparent
    }
}
