package com.example.minecraftclone

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

class ChunkRenderer(private val world: World) {

    // Vertex layout: position (3 floats), normal (3 floats), uv (2 floats).
    companion object {
        const val FLOATS_PER_VERTEX = 8
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

        // One texture per block type for the whole game, not one per chunk mesh.
        private val textures = HashMap<BlockType, Int>()

        // Call after a new GL context: the old texture ids are gone.
        fun clearTextureCache() {
            textures.clear()
        }

        private fun textureFor(type: BlockType): Int {
            textures[type]?.let { if (it != 0) return it }
            val tex = uploadTexture(type)
            textures[type] = tex
            return tex
        }

        private fun uploadTexture(type: BlockType): Int {
            val bytes = type.generateTextureBytes()
            val tex = IntArray(1)
            GLES30.glGenTextures(1, tex, 0)
            if (tex[0] == 0) return 0
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA,
                64, 64, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, ByteBuffer.wrap(bytes))
            return tex[0]
        }
    }

    inner class MeshData(
        val type: BlockType,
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

            textureId = textureFor(type)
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

    fun buildChunkMeshes(key: ChunkKey): List<MeshData> {
        val blocks = world.blocksInChunk(key)
        val byType = blocks.groupBy({ it.second }, { it.first })
        val meshes = mutableListOf<MeshData>()
        for ((type, positions) in byType) {
            val mesh = buildMeshForType(type, positions)
            if (mesh.vertexCount > 0) meshes.add(mesh)
        }
        return meshes
    }

    private fun buildMeshForType(type: BlockType, positions: List<BlockPosition>): MeshData {
        val verts = ArrayList<Float>(positions.size * 6 * FLOATS_PER_VERTEX)
        val idx = ArrayList<Short>(positions.size * 6 * 6)

        for (p in positions) {
            val cx = p.x.toFloat()
            val cy = p.y.toFloat()
            val cz = p.z.toFloat()
            val h = 0.5f

            if (shouldRender(p.add(1, 0, 0), type)) {
                addQuad(verts, idx, cx + h, cy - h, cz - h,
                    cx + h, cy - h, cz + h, cx + h, cy + h, cz + h, cx + h, cy + h, cz - h,
                    1f, 0f, 0f)
            }
            if (shouldRender(p.add(-1, 0, 0), type)) {
                addQuad(verts, idx, cx - h, cy - h, cz + h,
                    cx - h, cy - h, cz - h, cx - h, cy + h, cz - h, cx - h, cy + h, cz + h,
                    -1f, 0f, 0f)
            }
            if (shouldRender(p.add(0, 1, 0), type)) {
                addQuad(verts, idx, cx - h, cy + h, cz - h,
                    cx - h, cy + h, cz + h, cx + h, cy + h, cz + h, cx + h, cy + h, cz - h,
                    0f, 1f, 0f)
            }
            if (shouldRender(p.add(0, -1, 0), type)) {
                addQuad(verts, idx, cx - h, cy - h, cz + h,
                    cx - h, cy - h, cz - h, cx + h, cy - h, cz - h, cx + h, cy - h, cz + h,
                    0f, -1f, 0f)
            }
            if (shouldRender(p.add(0, 0, 1), type)) {
                addQuad(verts, idx, cx + h, cy - h, cz + h,
                    cx - h, cy - h, cz + h, cx - h, cy + h, cz + h, cx + h, cy + h, cz + h,
                    0f, 0f, 1f)
            }
            if (shouldRender(p.add(0, 0, -1), type)) {
                addQuad(verts, idx, cx - h, cy - h, cz - h,
                    cx + h, cy - h, cz - h, cx + h, cy + h, cz - h, cx - h, cy + h, cz - h,
                    0f, 0f, -1f)
            }
        }

        val vArr = verts.toFloatArray()
        val iArr = idx.toShortArray()
        val vBuf = ByteBuffer.allocateDirect(vArr.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        vBuf.put(vArr).position(0)
        val iBuf = ByteBuffer.allocateDirect(iArr.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer()
        iBuf.put(iArr).position(0)

        return MeshData(type, vBuf, iBuf, vArr.size / FLOATS_PER_VERTEX, iArr.size)
    }

    private fun addQuad(
        verts: ArrayList<Float>, idx: ArrayList<Short>,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        val base = (verts.size / FLOATS_PER_VERTEX).toShort()
        verts.add(x0); verts.add(y0); verts.add(z0)
        verts.add(nx); verts.add(ny); verts.add(nz)
        verts.add(0f); verts.add(1f)
        verts.add(x1); verts.add(y1); verts.add(z1)
        verts.add(nx); verts.add(ny); verts.add(nz)
        verts.add(1f); verts.add(1f)
        verts.add(x2); verts.add(y2); verts.add(z2)
        verts.add(nx); verts.add(ny); verts.add(nz)
        verts.add(1f); verts.add(0f)
        verts.add(x3); verts.add(y3); verts.add(z3)
        verts.add(nx); verts.add(ny); verts.add(nz)
        verts.add(0f); verts.add(0f)

        idx.add(base)
        idx.add((base + 1).toShort())
        idx.add((base + 2).toShort())
        idx.add(base)
        idx.add((base + 2).toShort())
        idx.add((base + 3).toShort())
    }

    private fun shouldRender(neighbor: BlockPosition, type: BlockType): Boolean {
        val nt = world.getBlock(neighbor)
        if (nt == BlockType.AIR) return true
        if (nt == BlockType.WATER) return type != BlockType.WATER
        if (nt == BlockType.GLASS) return type != BlockType.GLASS
        if (nt == BlockType.LEAVES) return type != BlockType.LEAVES
        if (nt == BlockType.TALL_GRASS) return type != BlockType.TALL_GRASS
        return !nt.isTransparent
    }
}
