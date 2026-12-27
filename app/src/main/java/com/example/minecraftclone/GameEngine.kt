package com.example.minecraftclone

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GameEngine(
    private val context: Context,
    private val surfaceView: GLSurfaceView,
    private val joystick: JoystickView,
    private val inventory: InventoryView,
    private val hud: HudView
) : GLSurfaceView.Renderer {

    var world: World = World()
    lateinit var generator: WorldGenerator
    var player: Player = Player()
    lateinit var dayNight: DayNightCycle
    var seed: Int = 0

    @Volatile
    private var lookJoystick: JoystickView? = null
    var blockCounts: IntArray = IntArray(BlockType.values().size) { 0 }

    // The renderer must not touch the world before initialize() has finished.
    @Volatile
    private var ready = false
    val isReady: Boolean get() = ready

    private val loadedChunks = HashMap<ChunkKey, List<ChunkRenderer.MeshData>>()
    private val buildQueue = ArrayDeque<ChunkKey>()
    // Chunks that must be rebuilt because a block next to them changed.
    private val dirtyChunks = LinkedHashSet<ChunkKey>()
    // Hard limit. A long queue would show old meshes for seconds while the player runs.
    private val maxDirtyChunks = 24
    private var renderDistance = 4

    // Far to near order of the loaded chunks, for the transparent draw pass.
    private var drawOrder: List<ChunkKey> = emptyList()
    private val drawOrderSet = HashSet<ChunkKey>()

    private var program = 0
    private var attribPos = 0
    private var attribNorm = 0
    private var attribUV = 0
    private var uMVP = 0
    private var uLightDir = 0
    private var uLightColor = 0
    private var uAmbient = 0
    private var uFogColor = 0
    private var uFogStart = 0
    private var uFogEnd = 0
    private var uUnderwater = 0
    private var uTime = 0
    private var uWater = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastTime = System.currentTimeMillis()
    private var startTime = System.currentTimeMillis()
    private var lastChunkUpdate = 0L
    private var lastSave = 0L
    private var lastProgramTry = 0L
    private var fpsCounter = 0
    private var lastFpsTime = System.currentTimeMillis()
    private var currentFps = 60
    private var runMode = false

    var qualityLevel = 1
        private set
    // True when the quality came from the player or from the settings file.
    private var qualityChosen = false

    fun setLookJoystick(j: JoystickView) { lookJoystick = j }

    fun setQuality(level: Int) {
        qualityLevel = level.coerceIn(0, 2)
        qualityChosen = true
        renderDistance = when (qualityLevel) {
            0 -> 3
            1 -> 4
            else -> 6
        }
    }

    fun initialize() {
        // Never overwrite a quality level that the player already picked.
        if (!qualityChosen) {
            val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            val saved = prefs.getInt("quality", -1)
            if (saved >= 0) {
                setQuality(saved)
            } else {
                setQuality(detectQuality())
                prefs.edit().putInt("quality", qualityLevel).apply()
            }
        }

        seed = (0..999999).random()

        var savedPos: FloatArray? = null
        var savedCounts: IntArray? = null
        SaveManager.load(context)?.let { save ->
            seed = save.seed
            savedPos = floatArrayOf(save.px, save.py, save.pz)
            savedCounts = save.blockCounts
            player.yaw = save.yaw
            player.pitch = save.pitch
            val idx = inventory.blockTypes.indexOf(save.selected)
            if (idx >= 0) inventory.selectedIndex = idx
            // Do not write these blocks now: chunk generation would overwrite them.
            // They stay pending and are applied after their chunk is generated.
            for ((pos, type, _) in save.modified) {
                world.addPendingMod(pos, type)
            }
        }

        generator = WorldGenerator(seed)
        dayNight = DayNightCycle()

        val sp = savedPos
        if (sp != null) player.spawn(sp[0], sp[1], sp[2])
        else player.spawn(0f, spawnY(0, 0), 0f)

        // Save when the app goes to the background, not in the middle of the game.
        lastSave = System.currentTimeMillis()

        blockCounts[BlockType.GRASS.id] = 64
        blockCounts[BlockType.DIRT.id] = 32
        blockCounts[BlockType.STONE.id] = 32
        blockCounts[BlockType.WOOD.id] = 16
        blockCounts[BlockType.GLASS.id] = 8
        // Every block of the inventory must be placeable, so give each one a start supply.
        for (type in inventory.blockTypes) {
            if (blockCounts[type.id] == 0) blockCounts[type.id] = 16
        }
        // The saved supply wins over the start supply.
        savedCounts?.let { counts ->
            if (counts.any { it > 0 }) {
                for (i in counts.indices) {
                    if (i < blockCounts.size) blockCounts[i] = counts[i]
                }
            }
        }

        // The player must stand on solid ground from the first frame: only the
        // spawn chunk is generated here, the rest one chunk per frame.
        val spawnChunk = ChunkKey(Math.floorDiv(floorInt(player.x), world.chunkSize),
            Math.floorDiv(floorInt(player.z), world.chunkSize))
        if (world.blocksInChunk(spawnChunk).isEmpty()) generateChunk(spawnChunk)

        ready = true
    }

    // Free memory based quality for the first start on this phone.
    private fun detectQuality(): Int {
        return try {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(mi)
            val totalMemMB = mi.totalMem / (1024 * 1024)
            when {
                totalMemMB < 2048 -> {
                    Log.w("GameEngine", "Low memory device ($totalMemMB MB) - Low quality")
                    0
                }
                totalMemMB < 4096 -> 1
                else -> 2
            }
        } catch (e: Exception) {
            1
        }
    }

    fun setRunMode(run: Boolean) { runMode = run }

    // Load the chunk under the spawn point and put the player above it.
    fun teleportToSpawn() {
        val key = ChunkKey(Math.floorDiv(0, world.chunkSize), Math.floorDiv(0, world.chunkSize))
        ensureChunk(key)
        player.spawn(0f, spawnY(0, 0), 0f)
    }

    // Never spawn under the sea surface.
    private fun spawnY(x: Int, z: Int): Float =
        maxOf(generator.surfaceHeight(x, z) + 2, WorldGenerator.SEA_LEVEL + 2).toFloat()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        try {
            val version = GLES30.glGetString(GLES30.GL_VERSION) ?: "unknown"
            Log.i("GameEngine", "OpenGL ES version: $version")

            GLES30.glClearColor(0.55f, 0.75f, 1.0f, 1.0f)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glCullFace(GLES30.GL_BACK)

            createPrograms()

            // New or restored GL context: old buffers and textures are gone.
            // Drop the cached meshes so every chunk builds and uploads them again.
            ChunkRenderer.clearTextureCache()
            loadedChunks.clear()
            buildQueue.clear()
            dirtyChunks.clear()
            drawOrder = emptyList()
            drawOrderSet.clear()
            lastChunkUpdate = 0L
        } catch (e: Exception) {
            Log.e("GameEngine", "onSurfaceCreated error: ${e.message}")
        }
    }

    // Build the shader program and read its locations. Returns true on success.
    private fun createPrograms(): Boolean {
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (program == 0) {
            Log.e("GameEngine", "Failed to create shader program")
            return false
        }
        attribPos = GLES30.glGetAttribLocation(program, "aPos")
        attribNorm = GLES30.glGetAttribLocation(program, "aNorm")
        attribUV = GLES30.glGetAttribLocation(program, "aUV")
        uMVP = GLES30.glGetUniformLocation(program, "uMVP")
        uLightDir = GLES30.glGetUniformLocation(program, "uLightDir")
        uLightColor = GLES30.glGetUniformLocation(program, "uLightColor")
        uAmbient = GLES30.glGetUniformLocation(program, "uAmbient")
        uFogColor = GLES30.glGetUniformLocation(program, "uFogColor")
        uFogStart = GLES30.glGetUniformLocation(program, "uFogStart")
        uFogEnd = GLES30.glGetUniformLocation(program, "uFogEnd")
        uUnderwater = GLES30.glGetUniformLocation(program, "uUnderwater")
        uTime = GLES30.glGetUniformLocation(program, "uTime")
        uWater = GLES30.glGetUniformLocation(program, "uWater")
        return true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val w = maxOf(width, 1)
        val h = maxOf(height, 1)
        GLES30.glViewport(0, 0, w, h)
        Matrix.perspectiveM(projMatrix, 0, 75f, w.toFloat() / h.toFloat(), 0.1f, 180f)
    }

    override fun onDrawFrame(gl: GL10?) {
        try {
            if (!ready) return
            val now = System.currentTimeMillis()
            val dt = ((now - lastTime) / 1000f).coerceIn(0.001f, 0.1f)
            lastTime = now

            update(dt)

            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

            // A failed shader is retried now and then instead of a black screen forever.
            if (program == 0 && now - lastProgramTry > 2000) {
                lastProgramTry = now
                createPrograms()
            }
            if (program == 0) return

            val eye = player.eyePos()
            val fwd = player.forwardVector()
            Matrix.setLookAtM(viewMatrix, 0, eye[0], eye[1], eye[2],
                eye[0] + fwd[0], eye[1] + fwd[1], eye[2] + fwd[2], 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            GLES30.glUseProgram(program)
            GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
            GLES30.glUniform1f(uTime, ((now - startTime) % 100000).toFloat() / 1000f)

            val ld = dayNight.sunDirection()
            GLES30.glUniform3f(uLightDir, ld[0], ld[1], ld[2])
            val lc = dayNight.sunColor()
            GLES30.glUniform3f(uLightColor, lc[0], lc[1], lc[2])
            GLES30.glUniform1f(uAmbient, 0.3f + dayNight.dayFactor() * 0.3f)

            // Fog ends where the visible chunks end, so they do not pop in suddenly.
            val fogEnd = when (qualityLevel) { 0 -> 45f; 1 -> 70f; else -> 105f }
            if (player.inWater) {
                GLES30.glUniform3f(uFogColor, 0.1f, 0.3f, 0.6f)
                GLES30.glUniform1f(uFogStart, 2f)
                GLES30.glUniform1f(uFogEnd, 12f)
                GLES30.glUniform1f(uUnderwater, 1f)
            } else {
                GLES30.glUniform3f(uFogColor, 0.7f, 0.8f, 0.95f)
                GLES30.glUniform1f(uFogStart, fogEnd * 0.6f)
                GLES30.glUniform1f(uFogEnd, fogEnd)
                GLES30.glUniform1f(uUnderwater, 0f)
            }

            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

            // Opaque faces first: they write depth and must not hide behind water.
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            for ((_, meshes) in loadedChunks) {
                for (mesh in meshes) {
                    if (!mesh.type.isTransparent) drawMesh(mesh)
                }
            }

            // Transparent faces last, far to near, so water and glass blend in order.
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            for (key in drawOrder) {
                val meshes = loadedChunks[key] ?: continue
                for (mesh in meshes) {
                    if (mesh.type.isTransparent) drawMesh(mesh)
                }
            }
            // Chunks built after the last sort: draw them too.
            for ((key, meshes) in loadedChunks) {
                if (drawOrderSet.contains(key)) continue
                for (mesh in meshes) {
                    if (mesh.type.isTransparent) drawMesh(mesh)
                }
            }
            GLES30.glEnable(GLES30.GL_CULL_FACE)

            fpsCounter++
            if (now - lastFpsTime > 500) {
                currentFps = (fpsCounter * 1000 / (now - lastFpsTime)).toInt()
                fpsCounter = 0
                lastFpsTime = now
                val biome = generator.biomeMapper.biomeAt(floorInt(player.x), floorInt(player.z))
                surfaceView.post {
                    hud.update(player.x, player.y, player.z, dayNight.timeOfDay, biome,
                        inventory.selectedType, currentFps, blockCounts[inventory.selectedType.id])
                }
            }
        } catch (e: Exception) {
            Log.e("GameEngine", "onDrawFrame error: ${e.message}")
        }
    }

    private fun drawMesh(mesh: ChunkRenderer.MeshData) {
        if (!mesh.uploaded) mesh.uploadToGL()
        GLES30.glUniform1f(uWater, if (mesh.type == BlockType.WATER) 1f else 0f)
        mesh.draw(attribPos, attribNorm, attribUV)
    }

    private fun update(dt: Float) {
        val jx = joystick.vector[0]
        val jz = joystick.vector[1]
        player.inWater = isInWater(player.x, player.y, player.z)
        player.move(jx, jz, runMode || joystick.magnitude > 0.9f)

        lookJoystick?.let { lj ->
            if (lj.magnitude > 0.05f) {
                val sens = 0.03f
                player.rotate(lj.vector[0] * sens, lj.vector[1] * sens)
            }
        }

        applyPhysics(dt)
        dayNight.update(dt)

        val now = System.currentTimeMillis()
        if (now - lastChunkUpdate > 500) {
            loadChunksAroundPlayer()
            lastChunkUpdate = now
        }

        // One chunk per frame: generate it (if new) and build its mesh.
        if (buildQueue.isNotEmpty()) {
            val key = buildQueue.removeFirst()
            if (world.blocksInChunk(key).isEmpty()) generateChunk(key)
            releaseMeshes(key)
            loadedChunks[key] = ChunkRenderer(world).buildChunkMeshes(key)
            refreshDrawOrder()
        }

        // A small number of rebuilt chunks per frame keeps the frame rate smooth.
        // A full queue gets two per frame so it always drains.
        val perFrame = if (dirtyChunks.size > 8) 2 else 1
        repeat(perFrame) {
            if (dirtyChunks.isEmpty()) return@repeat
            val iter = dirtyChunks.iterator()
            val key = iter.next()
            iter.remove()
            if (loadedChunks.containsKey(key)) {
                releaseMeshes(key)
                loadedChunks[key] = ChunkRenderer(world).buildChunkMeshes(key)
            }
        }

        if (now - lastSave > 30000) {
            lastSave = now
            // Save on a worker thread: the JSON write must not stall the frame.
            Thread { saveWorld() }.start()
        }
    }

    private fun isInWater(px: Float, py: Float, pz: Float): Boolean =
        world.getBlock(BlockPosition(floorInt(px), floorInt(py + 0.5f), floorInt(pz))) == BlockType.WATER

    private fun applyPhysics(dt: Float) {
        player.gravityStep(dt)
        val newX = player.x + player.vx * dt
        if (!isColliding(newX, player.y, player.z)) player.x = newX else player.vx = 0f
        val newZ = player.z + player.vz * dt
        if (!isColliding(player.x, player.y, newZ)) player.z = newZ else player.vz = 0f
        val newY = player.y + player.vy * dt
        if (!isColliding(player.x, newY, player.z)) {
            player.y = newY
            player.isGrounded = false
        } else {
            if (player.vy < 0f) player.isGrounded = true
            player.vy = 0f
        }
    }

    private fun isColliding(px: Float, py: Float, pz: Float): Boolean {
        val r = 0.3f
        val minX = floorInt(px - r); val maxX = floorInt(px + r)
        val minY = floorInt(py); val maxY = floorInt(py + 1.7f)
        val minZ = floorInt(pz - r); val maxZ = floorInt(pz + r)
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (world.getBlock(BlockPosition(x, y, z)).isSolid) return true
        }
        return false
    }

    private fun playerChunk(): ChunkKey = ChunkKey(
        Math.floorDiv(floorInt(player.x), world.chunkSize),
        Math.floorDiv(floorInt(player.z), world.chunkSize)
    )

    private fun refreshDrawOrder() {
        val pc = playerChunk()
        drawOrder = loadedChunks.keys.sortedByDescending {
            maxOf(Math.abs(it.x - pc.x), Math.abs(it.z - pc.z))
        }
        drawOrderSet.clear()
        drawOrderSet.addAll(drawOrder)
    }

    // Only queue chunks here. Generation runs one chunk per frame in update(),
    // so the first load no longer freezes the game.
    private fun loadChunksAroundPlayer() {
        val pc = playerChunk()
        val needed = ArrayList<ChunkKey>()
        for (dx in -renderDistance..renderDistance) {
            for (dz in -renderDistance..renderDistance) {
                val key = ChunkKey(pc.x + dx, pc.z + dz)
                if (loadedChunks[key] == null) needed.add(key)
            }
        }
        // Nearest chunks first: the ground under the player appears first.
        needed.sortBy { maxOf(Math.abs(it.x - pc.x), Math.abs(it.z - pc.z)) }
        buildQueue.clear()
        buildQueue.addAll(needed)

        // Unload far chunks: free the mesh and the blocks. Edits stay pending.
        val toRemove = loadedChunks.keys.filter {
            maxOf(Math.abs(it.x - pc.x), Math.abs(it.z - pc.z)) > renderDistance + 1
        }
        for (k in toRemove) {
            releaseMeshes(k)
            world.unloadChunk(k)
        }
        refreshDrawOrder()
    }

    private fun generateChunk(key: ChunkKey) {
        // Trees and houses reach into the next chunk. Remember which
        // neighbours really got blocks, and rebuild only those.
        world.beginGeneration(key)
        generator.generateChunk(key, world)
        for (touched in world.endGeneration()) markDirty(touched, limited = true)
        world.applyPendingMods(key)
    }

    // Generate and build one chunk at once. Used for the spawn and the home button.
    private fun ensureChunk(key: ChunkKey) {
        if (world.blocksInChunk(key).isEmpty()) generateChunk(key)
        if (loadedChunks[key] == null) {
            releaseMeshes(key)
            loadedChunks[key] = ChunkRenderer(world).buildChunkMeshes(key)
            refreshDrawOrder()
        }
    }

    // Delete the GL buffers of one chunk. Textures are shared and stay.
    private fun releaseMeshes(key: ChunkKey) {
        loadedChunks.remove(key)?.forEach { it.release() }
    }

    fun breakBlock() {
        val hit = raycast() ?: return
        val old = world.getBlock(hit.pos)
        // Bedrock is the unbreakable world floor.
        if (old == BlockType.BEDROCK) return
        world.setBlock(BlockType.AIR, hit.pos)
        blockCounts[old.id]++
        SoundManager.playBreak(old)
        rebuildAround(hit.pos)
    }

    fun placeBlock() {
        val hit = raycast() ?: return
        val sel = inventory.selectedType
        if (blockCounts[sel.id] <= 0) return
        val place = hit.pos.add(hit.normal[0].toInt(), hit.normal[1].toInt(), hit.normal[2].toInt())
        // Never put a block inside the player: the player would be stuck.
        if (blockHitsPlayer(place)) return
        world.setBlock(sel, place)
        blockCounts[sel.id]--
        SoundManager.playPlace()
        rebuildAround(place)
    }

    // Does the block cube touch the player body?
    private fun blockHitsPlayer(pos: BlockPosition): Boolean {
        val r = 0.3f
        val pMinX = player.x - r; val pMaxX = player.x + r
        val pMinY = player.y; val pMaxY = player.y + 1.7f
        val pMinZ = player.z - r; val pMaxZ = player.z + r
        val bMinX = pos.x - 0.5f; val bMaxX = pos.x + 0.5f
        val bMinY = pos.y - 0.5f; val bMaxY = pos.y + 0.5f
        val bMinZ = pos.z - 0.5f; val bMaxZ = pos.z + 0.5f
        return pMaxX > bMinX && pMinX < bMaxX &&
                pMaxY > bMinY && pMinY < bMaxY &&
                pMaxZ > bMinZ && pMinZ < bMaxZ
    }

    private fun rebuildAround(pos: BlockPosition) {
        val positions = listOf(
            pos, pos.add(1, 0, 0), pos.add(-1, 0, 0),
            pos.add(0, 1, 0), pos.add(0, -1, 0),
            pos.add(0, 0, 1), pos.add(0, 0, -1)
        )
        // Only mark the chunks: the rebuild runs later, one chunk per frame.
        // Player edits are never trimmed away, so no block change gets lost.
        for (p in positions) markDirty(world.chunkKey(p))
    }

    // limited = true is the generation path: a full queue takes no new marks.
    // The far chunk keeps its old mesh, which is cheaper than a frame spike.
    // Player edits pass limited = false, so they are never dropped.
    private fun markDirty(key: ChunkKey, limited: Boolean = false) {
        if (!loadedChunks.containsKey(key)) return
        if (limited && dirtyChunks.size >= maxDirtyChunks && !dirtyChunks.contains(key)) return
        dirtyChunks.add(key)
    }

    private fun raycast(): RayHit? {
        val cp = player.eyePos()
        val dir = player.forwardVector()
        var p = BlockPosition(
            floorInt(cp[0]), floorInt(cp[1]), floorInt(cp[2])
        )
        val sx = if (dir[0] > 0) 1 else -1
        val sy = if (dir[1] > 0) 1 else -1
        val sz = if (dir[2] > 0) 1 else -1
        val tdx = if (Math.abs(dir[0]) > 0.0001f) Math.abs(1f / dir[0]) else Float.POSITIVE_INFINITY
        val tdy = if (Math.abs(dir[1]) > 0.0001f) Math.abs(1f / dir[1]) else Float.POSITIVE_INFINITY
        val tdz = if (Math.abs(dir[2]) > 0.0001f) Math.abs(1f / dir[2]) else Float.POSITIVE_INFINITY
        var tmx = if (Math.abs(dir[0]) > 0.0001f) Math.abs((p.x - cp[0]) / dir[0]) else Float.POSITIVE_INFINITY
        var tmy = if (Math.abs(dir[1]) > 0.0001f) Math.abs((p.y - cp[1]) / dir[1]) else Float.POSITIVE_INFINITY
        var tmz = if (Math.abs(dir[2]) > 0.0001f) Math.abs((p.z - cp[2]) / dir[2]) else Float.POSITIVE_INFINITY
        var normal = floatArrayOf(0f, 1f, 0f)

        for (i in 0 until 50) {
            if (world.getBlock(p).isSolid) return RayHit(p, normal)
            if (tmx < tmy && tmx < tmz) {
                p = p.add(sx, 0, 0); tmx += tdx
                normal = floatArrayOf(-sx.toFloat(), 0f, 0f)
            } else if (tmy < tmz) {
                p = p.add(0, sy, 0); tmy += tdy
                normal = floatArrayOf(0f, -sy.toFloat(), 0f)
            } else {
                p = p.add(0, 0, sz); tmz += tdz
                normal = floatArrayOf(0f, 0f, -sz.toFloat())
            }
        }
        return null
    }

    data class RayHit(val pos: BlockPosition, val normal: FloatArray)

    // One save at a time: the autosave and the pause save may overlap.
    @Synchronized
    fun saveWorld() {
        SaveManager.save(context, world, player, inventory.selectedType, seed, blockCounts)
    }

    private fun createProgram(vs: String, fs: String): Int {
        val v = loadShader(GLES30.GL_VERTEX_SHADER, vs)
        val f = loadShader(GLES30.GL_FRAGMENT_SHADER, fs)
        if (v == 0 || f == 0) return 0
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, v)
        GLES30.glAttachShader(p, f)
        GLES30.glLinkProgram(p)
        GLES30.glDeleteShader(v)
        GLES30.glDeleteShader(f)
        val status = IntArray(1)
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("GameEngine", "Program link error: ${GLES30.glGetProgramInfoLog(p)}")
            GLES30.glDeleteProgram(p)
            return 0
        }
        return p
    }

    private fun loadShader(type: Int, src: String): Int {
        val sh = GLES30.glCreateShader(type)
        GLES30.glShaderSource(sh, src)
        GLES30.glCompileShader(sh)
        val status = IntArray(1)
        GLES30.glGetShaderiv(sh, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("GameEngine", "Shader compile error: ${GLES30.glGetShaderInfoLog(sh)}")
            GLES30.glDeleteShader(sh)
            return 0
        }
        return sh
    }

    // Floor for negative numbers too: toInt() would round toward zero.
    private fun floorInt(v: Float): Int = Math.floor(v.toDouble()).toInt()

    companion object {
        const val VERTEX_SHADER = """
            #version 300 es
            layout(location=0) in vec3 aPos;
            layout(location=1) in vec3 aNorm;
            layout(location=2) in vec2 aUV;
            uniform mat4 uMVP;
            out vec3 vNorm;
            out vec2 vUV;
            out float vDist;
            void main() {
                gl_Position = uMVP * vec4(aPos, 1.0);
                vNorm = aNorm;
                vUV = aUV;
                vDist = -(uMVP * vec4(aPos, 1.0)).z;
            }
        """

        const val FRAGMENT_SHADER = """
            #version 300 es
            precision mediump float;
            in vec3 vNorm;
            in vec2 vUV;
            in float vDist;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform float uAmbient;
            uniform vec3 uFogColor;
            uniform float uFogStart;
            uniform float uFogEnd;
            uniform float uUnderwater;
            uniform float uTime;
            uniform float uWater;
            uniform sampler2D uTex;
            out vec4 outColor;
            void main() {
                vec3 n = normalize(vNorm);
                vec3 l = normalize(uLightDir);
                float diff = max(dot(n, l), 0.0);

                vec3 viewDir = normalize(vec3(0.0, 0.0, 1.0));
                vec3 halfVec = normalize(l + viewDir);
                float spec = pow(max(dot(n, halfVec), 0.0), 32.0);

                // Only water moves. Other blocks keep a steady texture.
                vec2 uv = vUV;
                if (uWater > 0.5) {
                    uv.x += sin(uTime * 2.0 + vUV.y * 6.0) * 0.02;
                    uv.y += cos(uTime * 2.0 + vUV.x * 6.0) * 0.02;
                }

                vec4 base = texture(uTex, uv);
                // Cut out pixels with zero alpha (holes in leaves, tall grass).
                if (base.a < 0.1) discard;

                vec3 lit = base.rgb * (uAmbient + diff * uLightColor);
                lit += vec3(1.0, 1.0, 1.0) * spec * 0.15;
                lit = (lit - 0.5) * 1.1 + 0.5;

                if (uUnderwater > 0.5) {
                    lit = mix(lit, vec3(0.1, 0.3, 0.6), 0.4);
                }

                float fog = clamp((vDist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
                vec3 final = mix(lit, uFogColor, fog);
                outColor = vec4(final, base.a);
            }
        """
    }
}
