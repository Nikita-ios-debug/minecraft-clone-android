package com.example.minecraftclone

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.util.concurrent.atomic.AtomicIntegerArray
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GameEngine(
    private val context: Context,
    private val surfaceView: GLSurfaceView,
    private val joystick: JoystickView,
    private val inventory: InventoryView,
    private val hud: HudView,
    private val worldId: String,
    private val startSeed: Int
) : GLSurfaceView.Renderer {

    var world: World = World()
    lateinit var generator: WorldGenerator
    var player: Player = Player()
    lateinit var dayNight: DayNightCycle
    var seed: Int = startSeed

    @Volatile
    private var lookJoystick: JoystickView? = null

    // Safe to read from the UI thread: the crafting screen shows these numbers.
    var blockCounts: AtomicIntegerArray = AtomicIntegerArray(BlockType.values().size)

    // Look speed from the settings.
    @Volatile
    var sensitivity = 1f

    private val mobs = ArrayList<Mob>()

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

    private var program = 0
    private var attribPos = 0
    private var attribNorm = 0
    private var attribUV = 0
    private var uMVP = 0
    private var uModel = 0
    private var uLightDir = 0
    private var uLightColor = 0
    private var uAmbient = 0
    private var uFogColor = 0
    private var uFogStart = 0
    private var uFogEnd = 0
    private var uUnderwater = 0
    private var uTime = 0
    private var uWater = 0
    private var uCrack = 0
    private var uColor = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)

    // Break progress: the player holds the break button.
    private var breaking = false
    private var breakTarget: BlockPosition? = null
    private var breakProgress = 0f
    private var breakSoundDelay = 0f

    private var stepDelay = 0f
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

    init {
        // The inventory shows how many blocks the player holds.
        inventory.countProvider = { type -> blockCounts.get(type.id) }
    }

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
            // No saved level yet: pick one by the phone memory and keep it.
            if (Settings.hasQuality(context)) setQuality(Settings.quality(context))
            else {
                setQuality(detectQuality())
                Settings.setQuality(context, qualityLevel)
            }
        }
        sensitivity = Settings.sensitivity(context)

        var savedPos: FloatArray? = null
        var savedCounts: IntArray? = null
        SaveManager.load(context, worldId)?.let { save ->
            if (save.seed != 0) seed = save.seed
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

        // Start supply of every block, so the inventory is never empty.
        for (type in inventory.blockTypes) blockCounts.set(type.id, 16)
        blockCounts.set(BlockType.GRASS.id, 64)
        blockCounts.set(BlockType.DIRT.id, 32)
        blockCounts.set(BlockType.STONE.id, 32)
        blockCounts.set(BlockType.WOOD.id, 16)
        blockCounts.set(BlockType.GLASS.id, 8)
        // The saved supply wins over the start supply.
        savedCounts?.let { counts ->
            if (counts.any { it > 0 }) {
                for (i in counts.indices) {
                    if (i < blockCounts.length()) blockCounts.set(i, maxOf(0, counts[i]))
                }
            }
        }

        // The player must stand on solid ground from the first frame: only the
        // spawn chunk is generated here, the rest one chunk per frame.
        val spawnChunk = ChunkKey(
            Math.floorDiv(floorInt(player.x), world.chunkSize),
            Math.floorDiv(floorInt(player.z), world.chunkSize)
        )
        if (world.blocksInChunk(spawnChunk).isEmpty()) generateChunk(spawnChunk)

        ready = true
    }

    // Free memory based quality for the first start on this phone.
    fun detectQuality(): Int {
        return try {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(mi)
            val totalMemMB = mi.totalMem / (1024 * 1024)
            when {
                totalMemMB < 2048 -> 0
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
        val key = ChunkKey(0, 0)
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

            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glCullFace(GLES30.GL_BACK)

            createPrograms()

            // New or restored GL context: old buffers and textures are gone.
            ChunkRenderer.clearTextureCache()
            ExtraGL.clear()
            loadedChunks.clear()
            buildQueue.clear()
            dirtyChunks.clear()
            mobs.clear()
            drawOrder = emptyList()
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
        uModel = GLES30.glGetUniformLocation(program, "uModel")
        uLightDir = GLES30.glGetUniformLocation(program, "uLightDir")
        uLightColor = GLES30.glGetUniformLocation(program, "uLightColor")
        uAmbient = GLES30.glGetUniformLocation(program, "uAmbient")
        uFogColor = GLES30.glGetUniformLocation(program, "uFogColor")
        uFogStart = GLES30.glGetUniformLocation(program, "uFogStart")
        uFogEnd = GLES30.glGetUniformLocation(program, "uFogEnd")
        uUnderwater = GLES30.glGetUniformLocation(program, "uUnderwater")
        uTime = GLES30.glGetUniformLocation(program, "uTime")
        uWater = GLES30.glGetUniformLocation(program, "uWater")
        uCrack = GLES30.glGetUniformLocation(program, "uCrack")
        uColor = GLES30.glGetUniformLocation(program, "uColor")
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

            // A failed shader is retried now and then instead of a black screen forever.
            if (program == 0 && now - lastProgramTry > 2000) {
                lastProgramTry = now
                createPrograms()
            }

            val day = dayNight.dayFactor()
            val sky = floatArrayOf(
                0.05f + 0.50f * day,
                0.07f + 0.68f * day,
                0.15f + 0.85f * day
            )
            GLES30.glClearColor(sky[0], sky[1], sky[2], 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            if (program == 0) return

            val eye = player.eyePos()
            val fwd = player.forwardVector()
            Matrix.setLookAtM(viewMatrix, 0, eye[0], eye[1], eye[2],
                eye[0] + fwd[0], eye[1] + fwd[1], eye[2] + fwd[2], 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            GLES30.glUseProgram(program)
            GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
            GLES30.glUniform1f(uTime, ((now - startTime) % 100000).toFloat() / 1000f)
            GLES30.glUniform1f(uCrack, 0f)
            GLES30.glUniform4f(uColor, 0f, 0f, 0f, 0f)
            GLES30.glUniform1f(uWater, 0f)
            Matrix.setIdentityM(modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)

            val ld = dayNight.sunDirection()
            GLES30.glUniform3f(uLightDir, ld[0], ld[1], ld[2])
            val lc = dayNight.sunColor()
            GLES30.glUniform3f(uLightColor, lc[0], lc[1], lc[2])
            GLES30.glUniform1f(uAmbient, 0.22f + day * 0.33f)

            // Fog ends where the visible chunks end, so they do not pop in suddenly.
            val fogEnd = when (qualityLevel) { 0 -> 45f; 1 -> 70f; else -> 105f }
            if (player.inWater) {
                GLES30.glUniform3f(uFogColor, 0.1f, 0.3f, 0.6f)
                GLES30.glUniform1f(uFogStart, 2f)
                GLES30.glUniform1f(uFogEnd, 12f)
                GLES30.glUniform1f(uUnderwater, 1f)
            } else {
                GLES30.glUniform3f(uFogColor, sky[0] * 0.85f + 0.1f,
                    sky[1] * 0.85f + 0.12f, sky[2] * 0.85f + 0.12f)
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

            drawMobs()

            // Transparent faces last, far to near, so water and glass blend in order.
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            for (key in drawOrder) {
                val meshes = loadedChunks[key] ?: continue
                for (mesh in meshes) {
                    if (mesh.type.isTransparent) drawMesh(mesh)
                }
            }
            GLES30.glEnable(GLES30.GL_CULL_FACE)

            drawBlockOverlay()

            // Reset the shared state for the next frame.
            GLES30.glUniform1f(uCrack, 0f)
            GLES30.glUniform4f(uColor, 0f, 0f, 0f, 0f)
            GLES30.glUniform1f(uWater, 0f)
            Matrix.setIdentityM(modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)

            fpsCounter++
            if (now - lastFpsTime > 500) {
                currentFps = (fpsCounter * 1000 / (now - lastFpsTime)).toInt()
                fpsCounter = 0
                lastFpsTime = now
                val biome = generator.biomeMapper.biomeAt(floorInt(player.x), floorInt(player.z))
                surfaceView.post {
                    hud.update(player.x, player.y, player.z, dayNight.timeOfDay, biome,
                        inventory.selectedType, currentFps,
                        blockCounts.get(inventory.selectedType.id))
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

    // Animals: two flat coloured cubes, body and head.
    private fun drawMobs() {
        if (mobs.isEmpty()) return
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        for (mob in mobs) {
            val kind = mob.kind
            val yawDegrees = Math.toDegrees(mob.yaw.toDouble()).toFloat()
            drawFlatCube(kind.color, mob.x, mob.y + kind.height / 2f, mob.z,
                kind.width, kind.height, kind.width * 1.5f, yawDegrees)
            val fx = Math.sin(mob.yaw.toDouble()).toFloat()
            val fz = Math.cos(mob.yaw.toDouble()).toFloat()
            val headY = mob.y + kind.height + 0.18f
            drawFlatCube(darken(kind.color), mob.x + fx * kind.width * 0.6f, headY,
                mob.z + fz * kind.width * 0.6f, 0.42f, 0.38f, 0.42f, yawDegrees)
        }
        GLES30.glUniform4f(uColor, 0f, 0f, 0f, 0f)
    }

    private fun drawFlatCube(
        color: Int, cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float, yawDegrees: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cx, cy, cz)
        if (yawDegrees != 0f) Matrix.rotateM(modelMatrix, 0, yawDegrees, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uColor,
            android.graphics.Color.red(color) / 255f,
            android.graphics.Color.green(color) / 255f,
            android.graphics.Color.blue(color) / 255f, 1f)
        ExtraGL.cube().draw(attribPos, attribNorm, attribUV)
        Matrix.setIdentityM(modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    }

    private fun darken(color: Int): Int = android.graphics.Color.rgb(
        (android.graphics.Color.red(color) * 0.8f).toInt(),
        (android.graphics.Color.green(color) * 0.8f).toInt(),
        (android.graphics.Color.blue(color) * 0.8f).toInt()
    )

    // The outline of the block under the crosshair and the cracks while it breaks.
    private fun drawBlockOverlay() {
        val hit = raycast()
        val target = hit?.pos ?: breakTarget
        if (target == null || world.getBlock(target) == BlockType.AIR) return

        GLES30.glDisable(GLES30.GL_CULL_FACE)
        // Outline: white lines a little outside the block faces.
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, target.x.toFloat(), target.y.toFloat(), target.z.toFloat())
        Matrix.scaleM(modelMatrix, 0, 1.004f, 1.004f, 1.004f)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uColor, 1f, 1f, 1f, 0.35f)
        val tex = ExtraGL.white()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
        ExtraGL.edges().draw(attribPos, attribNorm, attribUV)

        // Cracks: the same cube with the crack texture, transparent between the lines.
        if (breakTarget != null && breakProgress > 0f) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, target.x.toFloat(), target.y.toFloat(), target.z.toFloat())
            Matrix.scaleM(modelMatrix, 0, 1.01f, 1.01f, 1.01f)
            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES30.glUniform1f(uCrack, breakProgress * 0.85f)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ExtraGL.crack())
            ExtraGL.cube().draw(attribPos, attribNorm, attribUV)
        }

        Matrix.setIdentityM(modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform1f(uCrack, 0f)
        GLES30.glUniform4f(uColor, 0f, 0f, 0f, 0f)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    private fun update(dt: Float) {
        val jx = joystick.vector[0]
        val jz = joystick.vector[1]
        player.inWater = isInWater(player.x, player.y, player.z)
        val running = runMode || joystick.magnitude > 0.9f
        player.move(jx, jz, running)

        lookJoystick?.let { lj ->
            if (lj.magnitude > 0.05f) {
                val sens = 0.03f * sensitivity
                player.rotate(lj.vector[0] * sens, lj.vector[1] * sens)
            }
        }

        applyPhysics(dt)
        dayNight.update(dt)
        updateBreaking(dt)
        updateSteps(dt, running)
        updateMobs(dt)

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
            loadedChunks[key] = ChunkRenderer(world, context).buildChunkMeshes(key)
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
                loadedChunks[key] = ChunkRenderer(world, context).buildChunkMeshes(key)
            }
        }

        if (now - lastSave > 30000) {
            lastSave = now
            // Save on a worker thread: the JSON write must not stall the frame.
            Thread { saveWorld() }.start()
        }
    }

    // The player holds the break button: cracks grow, then the block falls.
    fun beginBreak() {
        breaking = true
        breakTarget = null
        breakProgress = 0f
        breakSoundDelay = 0f
    }

    fun endBreak() {
        breaking = false
        breakTarget = null
        breakProgress = 0f
    }

    private fun updateBreaking(dt: Float) {
        if (!breaking) return
        val hit = raycast()
        val target = hit?.pos
        if (target == null) {
            breakTarget = null
            breakProgress = 0f
            return
        }
        val type = world.getBlock(target)
        if (type == BlockType.AIR || type == BlockType.BEDROCK || type == BlockType.WATER) {
            breakTarget = target
            breakProgress = 0f
            return
        }
        if (target != breakTarget) {
            breakTarget = target
            breakProgress = 0f
            breakSoundDelay = 0f
        }
        breakProgress += dt / type.breakTime
        breakSoundDelay -= dt
        if (breakSoundDelay <= 0f) {
            breakSoundDelay = 0.22f
            SoundManager.playHit(type)
        }
        if (breakProgress >= 1f) {
            removeBlock(target, type)
            breakProgress = 0f
            breakTarget = null
        }
    }

    private fun updateSteps(dt: Float, running: Boolean) {
        val speed = Math.sqrt((player.vx * player.vx + player.vz * player.vz).toDouble()).toFloat()
        if (!player.isGrounded || speed < 0.5f || player.inWater) {
            stepDelay = 0f
            return
        }
        stepDelay -= dt
        if (stepDelay > 0f) return
        stepDelay = if (running) 0.3f else 0.45f
        val ground = world.getBlock(BlockPosition(
            floorInt(player.x), floorInt(player.y - 0.2f), floorInt(player.z)))
        SoundManager.playStep(ground, running)
    }

    private fun updateMobs(dt: Float) {
        if (mobs.isEmpty()) return
        val maxDistance = renderDistance + 2
        val pc = playerChunk()
        mobs.removeAll {
            maxOf(Math.abs(floorInt(it.x) / 16 - pc.x), Math.abs(floorInt(it.z) / 16 - pc.z)) > maxDistance
        }
        for (mob in mobs) {
            val moved = mob.update(dt)
            if (!moved) continue
            val ground = generator.surfaceHeight(floorInt(mob.x), floorInt(mob.z))
            if (ground <= WorldGenerator.SEA_LEVEL) {
                // Do not walk on water: stay at the last dry place.
                mob.update(-dt)
                continue
            }
            mob.y = ground + 0.5f
        }
    }

    private fun maybeSpawnMob(key: ChunkKey) {
        if (mobs.size >= 10) return
        if (Math.random() > 0.18) return
        val rnd = java.util.Random()
        val x = key.x * world.chunkSize + rnd.nextInt(world.chunkSize) + 0.5f
        val z = key.z * world.chunkSize + rnd.nextInt(world.chunkSize) + 0.5f
        val ground = generator.surfaceHeight(floorInt(x), floorInt(z))
        if (ground <= WorldGenerator.SEA_LEVEL) return
        val dx = x - player.x
        val dz = z - player.z
        val distance = Math.sqrt((dx * dx + dz * dz).toDouble()).toFloat()
        // Do not drop an animal right in front of the player.
        if (distance < 6f) return
        val kind = MobKind.values()[rnd.nextInt(MobKind.values().size)]
        val mob = Mob(x, z, kind)
        mob.spawnAt(x, z, ground + 0.5f)
        mobs.add(mob)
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

    // Called after every change of loadedChunks, so drawOrder always matches it.
    private fun refreshDrawOrder() {
        val pc = playerChunk()
        drawOrder = loadedChunks.keys.sortedByDescending {
            maxOf(Math.abs(it.x - pc.x), Math.abs(it.z - pc.z))
        }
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
        maybeSpawnMob(key)
    }

    // Generate and build one chunk at once. Used for the spawn and the home button.
    private fun ensureChunk(key: ChunkKey) {
        if (world.blocksInChunk(key).isEmpty()) generateChunk(key)
        if (loadedChunks[key] == null) {
            releaseMeshes(key)
            loadedChunks[key] = ChunkRenderer(world, context).buildChunkMeshes(key)
            refreshDrawOrder()
        }
    }

    // Delete the GL buffers of one chunk. Textures are shared and stay.
    private fun releaseMeshes(key: ChunkKey) {
        loadedChunks.remove(key)?.forEach { it.release() }
    }

    // One tap of the place button.
    fun placeBlock() {
        val hit = raycast() ?: return
        val sel = inventory.selectedType
        if (sel == BlockType.AIR || blockCounts.get(sel.id) <= 0) return
        val place = hit.pos.add(hit.normal[0].toInt(), hit.normal[1].toInt(), hit.normal[2].toInt())
        // Never put a block inside the player: the player would be stuck.
        if (blockHitsPlayer(place)) return
        if (world.getBlock(place) != BlockType.AIR && world.getBlock(place) != BlockType.WATER) return
        world.setBlock(sel, place)
        blockCounts.decrementAndGet(sel.id)
        SoundManager.playPlace()
        rebuildAround(place)
    }

    // Break a block fully. The block goes to the inventory supply.
    private fun removeBlock(pos: BlockPosition, type: BlockType) {
        world.setBlock(BlockType.AIR, pos)
        blockCounts.incrementAndGet(type.id)
        SoundManager.playBreak(type)
        rebuildAround(pos)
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

    // Crafting: check the supply and swap the blocks. Runs on the GL thread.
    fun craft(recipe: Recipe, done: (Boolean) -> Unit) {
        surfaceView.queueEvent {
            val ok = blockCounts.get(recipe.input.id) >= recipe.inputCount
            if (ok) {
                blockCounts.addAndGet(recipe.input.id, -recipe.inputCount)
                blockCounts.addAndGet(recipe.output.id, recipe.outputCount)
            }
            surfaceView.post { done(ok) }
        }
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
        val counts = IntArray(blockCounts.length()) { blockCounts.get(it) }
        SaveManager.save(context, worldId, world, player, inventory.selectedType, seed, counts)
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
            uniform mat4 uModel;
            out vec3 vNorm;
            out vec2 vUV;
            out float vDist;
            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                gl_Position = uMVP * world;
                vNorm = aNorm;
                vUV = aUV;
                vDist = -(uMVP * world).z;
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
            uniform float uCrack;
            uniform vec4 uColor;
            uniform sampler2D uTex;
            out vec4 outColor;
            void main() {
                vec3 n = normalize(vNorm);
                vec3 l = normalize(uLightDir);
                float diff = max(dot(n, l), 0.0);

                // Break cracks: dark lines over the block, no lighting.
                if (uCrack > 0.001) {
                    float a = texture(uTex, vUV).a * uCrack;
                    outColor = vec4(0.05, 0.05, 0.06, a);
                    return;
                }

                vec3 base;
                float alpha = 1.0;
                bool flat = uColor.a > 0.0;
                if (flat) {
                    base = uColor.rgb;
                    alpha = uColor.a;
                } else {
                    vec2 uv = vUV;
                    // Only water moves. Other blocks keep a steady texture.
                    if (uWater > 0.5) {
                        uv.x += sin(uTime * 2.0 + vUV.y * 6.0) * 0.02;
                        uv.y += cos(uTime * 2.0 + vUV.x * 6.0) * 0.02;
                    }
                    vec4 texel = texture(uTex, uv);
                    // Cut out pixels with zero alpha (holes in leaves, tall grass).
                    if (texel.a < 0.1) discard;
                    base = texel.rgb;
                    alpha = texel.a;
                }

                vec3 lit = base * (uAmbient + diff * uLightColor);
                if (!flat) {
                    vec3 viewDir = normalize(vec3(0.0, 0.0, 1.0));
                    vec3 halfVec = normalize(l + viewDir);
                    float spec = pow(max(dot(n, halfVec), 0.0), 32.0);
                    lit += vec3(1.0, 1.0, 1.0) * spec * 0.15;
                }
                lit = (lit - 0.5) * 1.1 + 0.5;

                if (uUnderwater > 0.5) {
                    lit = mix(lit, vec3(0.1, 0.3, 0.6), 0.4);
                }

                float fog = clamp((vDist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
                outColor = vec4(mix(lit, uFogColor, fog), alpha);
            }
        """
    }
}
