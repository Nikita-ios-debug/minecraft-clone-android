package com.example.minecraftclone

data class BlockPosition(val x: Int, val y: Int, val z: Int) {
    fun add(dx: Int, dy: Int, dz: Int) = BlockPosition(x + dx, y + dy, z + dz)
}
