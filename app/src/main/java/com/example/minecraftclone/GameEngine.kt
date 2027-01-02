package com.example.minecraftclone

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import kotlin.math.abs
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ThreadLocalRandom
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
    // Rain timer. Nothing about it is saved: every start begins dry.
    private val weather = Weather()
    var seed: Int = startSeed

    @Volatile
    private var lookJoystick: JoystickView? = null

    // Gamepad sticks, set by the activity. Null when no gamepad is used.
    @Volatile
    var gamepad: GamepadInput? = null

    // Safe to read from the UI thread: the crafting screen shows these numbers.
    var blockCounts: AtomicIntegerArray = AtomicIntegerArray(BlockType.values().size)

    // Tools and ingots. Same idea as blockCounts: the UI thread reads them.
    val itemCounts = AtomicIntegerArray(ItemType.values().size)
    private val itemDurability = AtomicIntegerArray(ItemType.values().size)

    // The tool in the hand. Null means the bare hand.
    @Volatile
    var heldTool: ItemType? = null
        private set

    // Block under the crosshair this frame. The furnace button reads it.
    @Volatile
    var targetBlockType = BlockType.AIR
        private set

    // Look speed from the settings.
    @Volatile
    var sensitivity = 1f

    // Move speed multiplier of the left stick, from the settings.
    @Volatile
    var moveSensitivity = 1f

    // Gamepad move stick speed multiplier, from the settings.
    @Volatile
    var padMoveSensitivity = 1f

    // Gamepad right stick look speed, from the settings.
    @Volatile
    var padLookSensitivity = 1f

    // Mouse look speed, from the settings.
    @Volatile
    var mouseSensitivity = 1f

    // Keyboard and mouse input, set by the activity. Null when not used.
    @Volatile
    var keyboardMouse: KeyboardMouseInput? = null
    private val mouseLookBuf = FloatArray(2)

    // Field of view in degrees, from the settings.
    @Volatile
    var fov = 75f

    // Invert the up and down look.
    @Volatile
    var invertY = false

    // HUD switches from the settings.
    @Volatile
    var showHud = true

    @Volatile
    var showFps = true

    // Coordinates line in the information panel.
    @Volatile
    var showCoords = true

    // Creative mode: placing and breaking blocks costs nothing.
    @Volatile
    var creative = false

    // Save the world every 30 seconds. The pause save always works.
    @Volatile
    var autoSave = true

    // Player statistics. They go into the save file and the information panel.
    @Volatile
    private var placedCount = 0
    @Volatile
    private var brokenCount = 0
    @Volatile
    private var distanceWalked = 0f

    // Player health: 20 points, one heart is 2 points.
    private var health = MAX_HEALTH
    private var lastDamageAt = 0L
    private var lastRegenAt = 0L
    private var lastEnemySpawn = 0L
    @Volatile
    private var deaths = 0
    // The player can turn the night enemies off in the settings.
    @Volatile
    var enemiesEnabled = true

    // Every placed torch. The nearest eight light the blocks around them.
    private val torches = ArrayList<BlockPosition>()
    private val torchPos = FloatArray(8 * 3)
    private val torchDist = FloatArray(8)
    private var torchCount = 0
    private var uTorchCount = 0
    private var uTorchPos = 0
    private var uTorchPower = 0

    // How far a torch lights the world and keeps the zombies away.
    private val torchRange = 6f

    // The game stops updating while the pause screen is open.
    @Volatile
    private var paused = false

    private val mobs = ArrayList<Mob>()

    // Broken blocks waiting on the ground to be picked up.
    private val drops = ArrayList<ItemDrop>()

    // The renderer must not touch the world before initialize() has finished.
    @Volatile
    private var ready = false
    val isReady: Boolean get() = ready
    // The chunk under the player gets its mesh on the first frame after the load.
    private var spawnMeshReady = false
    private var updateErrorLogged = false
    private var drawErrorLogged = false
    // Triangles sent to the phone in this frame, for errors.log.
    private var drawnTriangles = 0
    // Time the player has spent inside solid blocks. An old save can hold
    // such a spot: the player would see only the blue sky inside the ground.
    private var stuckTime = 0f
    // Frame time chosen by the player. 0 means no limit.
    private val frameLimiter = FrameLimiter()
    // Frames painted so far. Zero after six seconds means the GL context failed.
    @Volatile
    var framesDrawn = 0
        private set
    // The GLSL error text when a shader does not build. The UI shows it on top
    // of the game, so a broken shader is never just a blue sky. Null means fine.
    @Volatile
    var shaderError: String? = null
        private set
    // The last error written to errors.log: a retry every 2 seconds must not
    // fill the file with the same lines.
    private var lastShaderErrorNote = ""
    // Frame numbers for the screen when nothing is drawn. Null means fine.
    // A screenshot then tells why the world is missing.
    @Volatile
    var statusLine: String? = null
        private set

    // Block picked in the save. The UI thread applies it: a View must not be
    // changed from the load thread.
    @Volatile
    private var savedSelected = -1

    fun takeSavedSelected(): Int {
        val value = savedSelected
        savedSelected = -1
        return value
    }

    private val loadedChunks = HashMap<ChunkKey, List<ChunkRenderer.MeshData>>()
    private val buildQueue = ArrayDeque<ChunkKey>()
    // Chunks that must be rebuilt because a block next to them changed.
    private val dirtyChunks = LinkedHashSet<ChunkKey>()
    // Hard limit. A long queue would show old meshes for seconds while the player runs.
    private val maxDirtyChunks = 24
    private var renderDistance = 4
    private var budgetNoteDone = false

    // One renderer object for the whole game: it holds no per-chunk state.
    private lateinit var chunkRenderer: ChunkRenderer

    // Sun and clouds. The better the quality, the finer they look.
    private val skyRenderer = SkyRenderer(context)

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
    private var uRoughness = 0
    private var uMetalness = 0
    private var uCamPos = 0
    private var uFogColor = 0
    private var uFogStart = 0
    private var uFogEnd = 0
    private var uUnderwater = 0
    private var uTime = 0
    private var uWater = 0
    // Last water flag sent to the shader: no repeat uniform calls per mesh.
    private var lastWaterUniform = -1f
    private var lastReflectUniform = -1

    // Planar reflections: the world is drawn mirrored about the water surface
    // into a small offscreen picture, and water samples that picture.
    private var uReflectPass = 0
    private var uClipY = 0
    private var uReflect = 0
    private var uResolution = 0
    private var uReflTex = 0
    private var reflFbo = 0
    private var reflTex = 0
    private var reflDepth = 0
    private var reflW = 0
    private var reflH = 0
    private var reflReady = false
    private var waterPlaneY = Float.NaN
    private var nextWaterScan = 0L
    private val reflView = FloatArray(16)
    private val reflMvp = FloatArray(16)
    private val reflEye = FloatArray(3)
    private var frameTargetFbo = 0
    private var uEmissive = 0

    // Emissive bloom: the scene goes to an offscreen picture, bright warm pixels
    // are blurred and added back on the screen.
    private var sceneFbo = 0
    private var sceneTex = 0
    private var sceneDepth = 0
    private var sceneW = 0
    private var sceneH = 0
    private var sceneReady = false
    private var bloomFboA = 0
    private var bloomTexA = 0
    private var bloomFboB = 0
    private var bloomTexB = 0
    private var bloomFboC = 0
    private var bloomTexC = 0
    private var bloomW = 0
    private var bloomH = 0
    private var postProgram = 0
    private var postTex = 0
    private var postTex2 = 0
    private var postMode = 0
    private var postThreshold = 0
    private var postTexel = 0
    private var postStrength = 0
    private var postTex3 = 0
    private var postSunUV = 0
    private var postRays = 0
    private val sunWorld = FloatArray(4)
    private val sunClip = FloatArray(4)
    private var uCrack = 0
    private var uColor = 0
    private var uInstanced = 0
    // Attributes for GPU instancing: colour, position, scale and yaw per instance.
    private var attribInstColor = -1
    private var attribInstPos = -1
    private var attribInstParams = -1
    private var mobInstances = FloatArray(0)
    private var dropInstances = FloatArray(0)

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val skyColor = FloatArray(3)

    // Break progress: the player holds the break button.
    private var breaking = false
    private var breakTarget: BlockPosition? = null
    private var breakProgress = 0f
    private var breakSoundDelay = 0f

    // The block under the crosshair, found once per frame.
    private var frameHit: RayHit? = null
    private var targetName = ""

    // Name of the world, shown in the HUD and on the pause screen.
    @Volatile
    var worldName = ""

    // Reused arrays: no new objects for the camera and the sun every frame.
    private val eyeBuf = FloatArray(3)
    private val fwdBuf = FloatArray(3)
    private val sunDirBuf = FloatArray(3)
    private val sunColorBuf = FloatArray(3)

    private var stepDelay = 0f
    private var lastTime = System.currentTimeMillis()
    private var startTime = System.currentTimeMillis()
    private var lastChunkUpdate = 0L
    private var lastSave = 0L
    // Time of the last real save, shown in the HUD. 0 means "not saved yet".
    @Volatile
    private var lastSavedAt = 0L
    private var lastProgramTry = 0L
    private var lastAmbient = 0L
    private var lastMobSound = 0L
    private var fpsCounter = 0
    private var lastFpsTime = System.currentTimeMillis()
    // Read by the pause screen on the UI thread, so it must be volatile.
    @Volatile
    private var currentFps = 60
    private var runMode = false
    var autoJump = true
    private var distanceSetting = 0
    private var wasInWater = false
    private var lastDayTime = 0.25f
    private var surfaceWidth = 1
    private var surfaceHeight = 1

    var qualityLevel = 1
        private set
    // True when the quality came from the player or from the settings file.
    private var qualityChosen = false

    init {
        // The inventory shows how many blocks the player holds.
        inventory.countProvider = { type -> blockCounts.get(type.id) }
    }

    // The hotbar redraws only when a count changes. It does not poll the counts.
    private fun refreshInventory() {
        inventory.post { inventory.invalidate() }
    }

    fun setLookJoystick(j: JoystickView) { lookJoystick = j }

    fun setPaused(value: Boolean) {
        paused = value
        if (value) {
            endBreak()
            stepDelay = 0f
            // The music stops on the pause screen and comes back in the game.
            SoundManager.stopMusic()
        } else {
            if (::dayNight.isInitialized) SoundManager.startMusic(dayNight.isNight())
            // Do not count the pause time as one long frame.
            lastTime = System.currentTimeMillis()
        }
    }

    // Short line for the pause screen: world, time and frame rate.
    fun pauseInfo(): String {
        val clock = if (::dayNight.isInitialized) dayNight.clockText() else "--:--"
        val day = if (::dayNight.isInitialized) dayNight.dayNumber else 1
        val mode = if (creative) T.t("творческий") else T.t("выживание")
        return T.f("Мир: {}  •  {}  •  день {}  •  сид {}\nРежим: {}  •  FPS {}",
            worldName, clock, day, seed, mode, currentFps)
    }

    // Full statistics for the pause screen.
    fun statsText(): String {
        if (!::dayNight.isInitialized) return T.t("Мир ещё не готов")
        val clock = dayNight.clockText()
        val day = dayNight.dayNumber
        val biome = generator.biomeMapper.biomeAt(floorInt(player.x), floorInt(player.z))
        val minutes = (distanceWalked / 4f).toInt()
        return buildString {
            append(T.t("Мир: ")).append(worldName).append('\n')
            append(T.t("Сид: ")).append(seed).append('\n')
            append(T.t("Время: ")).append(clock).append(T.t(", день ")).append(day).append('\n')
            append(T.t("Биом: ")).append(biome.displayName).append('\n')
            append(T.t("Координаты: ")).append(player.x.toInt()).append(", ")
            append(player.y.toInt()).append(", ").append(player.z.toInt()).append('\n')
            append(T.t("Поставлено блоков: ")).append(placedCount).append('\n')
            append(T.t("Сломано блоков: ")).append(brokenCount).append('\n')
            append(T.t("Пройдено: ")).append(distanceWalked.toInt()).append(T.t(" м ("))
            append(minutes).append(T.t(" мин)"))
            append(T.t("\nРежим: ")).append(if (creative) T.t("творческий") else T.t("выживание"))
            append(T.t("\nЗдоровье: ")).append(health.toInt()).append('/').append(MAX_HEALTH.toInt())
            append(T.t("\nСмертей: ")).append(deaths)
            append("\nFPS: ").append(currentFps)
        }
    }

    fun setQuality(level: Int) {
        val next = level.coerceIn(0, 3)
        val changed = next != qualityLevel
        qualityLevel = next
        qualityChosen = true
        // The player may pick the distance by hand; it wins over the quality level.
        renderDistance = if (distanceSetting in 2..12) distanceSetting else when (qualityLevel) {
            0 -> 3
            1 -> 4
            2 -> 6
            else -> 10
        }
        // The phone memory is the real limit: never plan more chunks than it holds.
        renderDistance = renderDistance.coerceAtMost(chunkBudget())
        // High and ultra use bigger block pictures (512 and 1024 pixels).
        ChunkRenderer.setTextureQuality(qualityLevel)
        updateProjection()
        // A new distance takes effect at once: old far chunks are dropped.
        if (changed && ready) {
            for (key in loadedChunks.keys.toList()) {
                if (maxOf(Math.abs(key.x - playerChunk().x), Math.abs(key.z - playerChunk().z)) > renderDistance + 1) {
                    releaseMeshes(key)
                    world.unloadChunk(key)
                }
            }
            refreshDrawOrder()
            lastChunkUpdate = 0L
        }
    }

    // Slider in the settings: 2 .. 12 chunks, or the value of the quality level.
    fun setRenderDistance(chunks: Int) {
        distanceSetting = chunks.coerceIn(0, 12)
        setQuality(qualityLevel)
    }

    fun applyFov(value: Float) {
        fov = value.coerceIn(60f, 100f)
        updateProjection()
    }

    fun setDayMinutes(minutes: Float) {
        if (::dayNight.isInitialized) dayNight.setDayLength(minutes * 60f)
    }

    private fun updateProjection() {
        val w = maxOf(surfaceWidth, 1)
        val h = maxOf(surfaceHeight, 1)
        // The far plane follows the render distance, so far chunks are not cut off.
        val far = (renderDistance * 16 + 40).coerceIn(80, 260).toFloat()
        Matrix.perspectiveM(projMatrix, 0, fov, w.toFloat() / h.toFloat(), 0.1f, far)
    }

    fun initialize() {
        distanceSetting = Settings.renderDistance(context)
        autoJump = Settings.autoJump(context)
        SoundManager.musicVolume = Settings.musicVolume(context)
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
        moveSensitivity = Settings.moveSensitivity(context)
        padMoveSensitivity = Settings.padMoveSensitivity(context)
        padLookSensitivity = Settings.padLookSensitivity(context)
        mouseSensitivity = Settings.mouseSensitivity(context)
        fov = Settings.fov(context)
        invertY = Settings.invertY(context)
        showHud = Settings.showHud(context)
        showFps = Settings.showFps(context)
        showCoords = Settings.showCoords(context)
        creative = Settings.creative(context)
        autoSave = Settings.autoSave(context)

        var savedPos: FloatArray? = null
        var savedCounts: IntArray? = null
        var savedItems: IntArray? = null
        var savedDurability: IntArray? = null
        var savedDay = 1
        var savedPlaced = 0
        var savedBroken = 0
        var savedDistance = 0f
        var savedHealth = MAX_HEALTH
        SaveManager.load(context, worldId)?.let { save ->
            if (save.seed != 0) seed = save.seed
            savedPos = floatArrayOf(save.px, save.py, save.pz)
            savedCounts = save.blockCounts
            savedItems = save.itemCounts
            savedDurability = save.itemDurability
            savedDay = save.day
            savedPlaced = save.placed
            savedBroken = save.broken
            savedDistance = save.distance
            savedHealth = save.health
            player.yaw = save.yaw
            player.pitch = save.pitch
            savedSelected = inventory.blockTypes.indexOf(save.selected)
            // Do not write these blocks now: chunk generation would overwrite them.
            // They stay pending and are applied after their chunk is generated.
            for ((pos, type, _) in save.modified) {
                world.addPendingMod(pos, type)
                if (type == BlockType.TORCH) torches.add(pos)
            }
        }

        generator = WorldGenerator(seed)
        dayNight = DayNightCycle()
        dayNight.setDayLength(Settings.dayMinutes(context) * 60f)
        // The day counter and the statistics come back with the world.
        dayNight.restoreDay(savedDay)
        placedCount = savedPlaced
        brokenCount = savedBroken
        distanceWalked = savedDistance
        health = savedHealth.coerceIn(1f, MAX_HEALTH)
        enemiesEnabled = Settings.enemies(context)
        lastDayTime = dayNight.timeOfDay
        chunkRenderer = ChunkRenderer(world, context)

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
        // The saved supply wins over the start supply, even when every count is zero.
        savedCounts?.let { counts ->
            if (counts.isNotEmpty()) {
                for (i in counts.indices) {
                    if (i < blockCounts.length()) blockCounts.set(i, maxOf(0, counts[i]))
                }
            }
        }

        // Tools and ingots come back too. Older saves have none.
        savedItems?.let { counts ->
            for (i in counts.indices) {
                if (i < itemCounts.length()) itemCounts.set(i, maxOf(0, counts[i]))
            }
        }
        // A tool that was used keeps its points. A new tool is full.
        for (type in ItemType.values()) {
            if (!type.isTool || itemCounts.get(type.id) <= 0) continue
            val saved = savedDurability?.getOrNull(type.id) ?: 0
            itemDurability.set(type.id, if (saved in 1..type.durability) saved else type.durability)
        }
        refreshInventory()

        // The player must stand on solid ground from the first frame: only the
        // spawn chunk is generated here, the rest one chunk per frame.
        val spawnChunk = ChunkKey(
            Math.floorDiv(floorInt(player.x), world.chunkSize),
            Math.floorDiv(floorInt(player.z), world.chunkSize)
        )
        if (!world.isChunkGenerated(spawnChunk)) generateChunk(spawnChunk)

        // Ground level at the start point, for errors.log. A saved spot inside
        // the ground is lifted at once instead of a blue screen.
        val startSurface = generator.surfaceHeight(floorInt(player.x), floorInt(player.z))
        CrashLog.note(context, "Старт игрока: x=${player.x} y=${player.y} z=${player.z}, " +
            "поверхность $startSurface")
        unstuckPlayer()

        ready = true
    }

    // Free memory based quality for the first start on this phone.
    fun detectQuality(): Int {
        val mb = Settings.totalMemoryMb(context)
        return when {
            mb < 2048 -> 0
            mb < 4096 -> 1
            else -> 2
        }
    }

    // Real chunk limit of this phone, the same value the settings screen shows.
    private fun chunkBudget(): Int = Settings.maxChunks(context)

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

    // First free spot above the ground at this place.
    private fun freeYAbove(x: Float, z: Float): Float {
        val ground = maxOf(generator.surfaceHeight(floorInt(x), floorInt(z)) + 1,
            WorldGenerator.SEA_LEVEL + 1)
        var y = ground
        while (y < 200) {
            if (!isColliding(x, y.toFloat(), z)) return y.toFloat()
            y++
        }
        return ground.toFloat()
    }

    // A save from an older version can hold a spot inside the ground. Put the
    // player on the surface: inside the rock only a blue sky is visible.
    private fun unstuckPlayer(): Boolean {
        if (!isColliding(player.x, player.y, player.z)) return false
        val oldY = player.y
        val y = freeYAbove(player.x, player.z)
        player.spawn(player.x, y, player.z)
        CrashLog.note(context, "Игрок был внутри блоков: поднят с y=$oldY на y=$y")
        return true
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        try {
            val version = GLES30.glGetString(GLES30.GL_VERSION) ?: "unknown"
            val renderer = GLES30.glGetString(GLES30.GL_RENDERER) ?: "unknown"
            Log.i("GameEngine", "OpenGL ES version: $version")
            // Evidence in errors.log: the GL thread started and chose a config.
            CrashLog.note(context, "GL-поток запустился: OpenGL ES $version, $renderer, EGL-конфиг ${GameSurfaceView.chosenConfigInfo}")

            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glCullFace(GLES30.GL_BACK)

            createPrograms()
            skyRenderer.onSurfaceCreated()
            postProgram = 0
            createPostProgram()

            // New or restored GL context: old buffers and textures are gone.
            ChunkRenderer.clearTextureCache()
            ExtraGL.clear()
            // The old buffers belong to the dead context.
            reflFbo = 0
            reflTex = 0
            reflDepth = 0
            reflReady = false
            sceneFbo = 0
            sceneTex = 0
            sceneDepth = 0
            bloomFboA = 0
            bloomTexA = 0
            bloomFboB = 0
            bloomTexB = 0
            bloomFboC = 0
            bloomTexC = 0
            sceneReady = false
            waterPlaneY = Float.NaN
            nextWaterScan = 0L
            loadedChunks.clear()
            buildQueue.clear()
            dirtyChunks.clear()
            mobs.clear()
            drawOrder = emptyList()
            // The new context has no meshes: build the ground under the player again.
            spawnMeshReady = false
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
        // A good program clears the message the screen and the log hold.
        shaderError = null
        lastShaderErrorNote = ""
        attribPos = GLES30.glGetAttribLocation(program, "aPos")
        attribNorm = GLES30.glGetAttribLocation(program, "aNorm")
        attribUV = GLES30.glGetAttribLocation(program, "aUV")
        attribInstColor = GLES30.glGetAttribLocation(program, "aInstColor")
        attribInstPos = GLES30.glGetAttribLocation(program, "aInstPos")
        attribInstParams = GLES30.glGetAttribLocation(program, "aInstParams")
        uInstanced = GLES30.glGetUniformLocation(program, "uInstanced")
        uMVP = GLES30.glGetUniformLocation(program, "uMVP")
        uModel = GLES30.glGetUniformLocation(program, "uModel")
        uLightDir = GLES30.glGetUniformLocation(program, "uLightDir")
        uLightColor = GLES30.glGetUniformLocation(program, "uLightColor")
        uAmbient = GLES30.glGetUniformLocation(program, "uAmbient")
        uRoughness = GLES30.glGetUniformLocation(program, "uRoughness")
        uMetalness = GLES30.glGetUniformLocation(program, "uMetalness")
        uCamPos = GLES30.glGetUniformLocation(program, "uCamPos")
        uFogColor = GLES30.glGetUniformLocation(program, "uFogColor")
        uFogStart = GLES30.glGetUniformLocation(program, "uFogStart")
        uFogEnd = GLES30.glGetUniformLocation(program, "uFogEnd")
        uUnderwater = GLES30.glGetUniformLocation(program, "uUnderwater")
        uTime = GLES30.glGetUniformLocation(program, "uTime")
        uWater = GLES30.glGetUniformLocation(program, "uWater")
        uCrack = GLES30.glGetUniformLocation(program, "uCrack")
        uColor = GLES30.glGetUniformLocation(program, "uColor")
        uTorchCount = GLES30.glGetUniformLocation(program, "uTorchCount")
        uTorchPos = GLES30.glGetUniformLocation(program, "uTorchPos[0]")
        uTorchPower = GLES30.glGetUniformLocation(program, "uTorchPower")
        uReflectPass = GLES30.glGetUniformLocation(program, "uReflectPass")
        uClipY = GLES30.glGetUniformLocation(program, "uClipY")
        uReflect = GLES30.glGetUniformLocation(program, "uReflect")
        uResolution = GLES30.glGetUniformLocation(program, "uResolution")
        uReflTex = GLES30.glGetUniformLocation(program, "uReflTex")
        uEmissive = GLES30.glGetUniformLocation(program, "uEmissive")
        return true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = maxOf(width, 1)
        surfaceHeight = maxOf(height, 1)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        updateProjection()
        createReflectionBuffer()
        createSceneBuffer()
    }

    // Builds the small post-processing shader: bright pass, blur, composite.
    // A failure here is not fatal: the game then draws the frame directly.
    private fun createPostProgram() {
        postProgram = createProgram(POST_VERTEX_SHADER, POST_FRAGMENT_SHADER, reportError = false)
        if (postProgram == 0) {
            CrashLog.note(context, "Пост-обработка выключена: шейдер не собрался")
            return
        }
        GLES30.glUseProgram(postProgram)
        postTex = GLES30.glGetUniformLocation(postProgram, "uTex")
        postTex2 = GLES30.glGetUniformLocation(postProgram, "uTex2")
        postMode = GLES30.glGetUniformLocation(postProgram, "uMode")
        postThreshold = GLES30.glGetUniformLocation(postProgram, "uThreshold")
        postTexel = GLES30.glGetUniformLocation(postProgram, "uTexel")
        postStrength = GLES30.glGetUniformLocation(postProgram, "uStrength")
        postTex3 = GLES30.glGetUniformLocation(postProgram, "uTex3")
        postSunUV = GLES30.glGetUniformLocation(postProgram, "uSunUV")
        postRays = GLES30.glGetUniformLocation(postProgram, "uRays")
        GLES30.glUniform1i(postTex, 0)
        GLES30.glUniform1i(postTex2, 1)
        GLES30.glUniform1i(postTex3, 2)
        GLES30.glUseProgram(0)
    }

    private fun newColorTexture(w: Int, h: Int): Int {
        val t = IntArray(1)
        GLES30.glGenTextures(1, t, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA,
            w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        return t[0]
    }

    private fun newFramebuffer(): Int {
        val f = IntArray(1)
        GLES30.glGenFramebuffers(1, f, 0)
        return f[0]
    }

    // Scene picture (full size, with depth) and two quarter-size blur pictures.
    private fun createSceneBuffer() {
        val w = maxOf(1, surfaceWidth)
        val h = maxOf(1, surfaceHeight)
        val bw = maxOf(1, w / 4)
        val bh = maxOf(1, h / 4)
        if (sceneFbo != 0 && sceneTex != 0 && bloomFboA != 0 && bloomFboB != 0 &&
            bloomFboC != 0 && w == sceneW && h == sceneH && bw == bloomW && bh == bloomH) {
            sceneReady = true
            return
        }
        destroySceneBuffer()
        try {
            sceneTex = newColorTexture(w, h)
            sceneFbo = newFramebuffer()
            val rbs = IntArray(1)
            GLES30.glGenRenderbuffers(1, rbs, 0)
            sceneDepth = rbs[0]
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, sceneDepth)
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, w, h)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, sceneTex, 0)
            GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
                GLES30.GL_RENDERBUFFER, sceneDepth)
            var ok = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE

            bloomTexA = newColorTexture(bw, bh)
            bloomFboA = newFramebuffer()
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, bloomTexA, 0)
            ok = ok && GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE

            bloomTexB = newColorTexture(bw, bh)
            bloomFboB = newFramebuffer()
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboB)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, bloomTexB, 0)
            ok = ok && GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE

            bloomTexC = newColorTexture(bw, bh)
            bloomFboC = newFramebuffer()
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboC)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, bloomTexC, 0)
            ok = ok && GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            if (ok) {
                sceneW = w
                sceneH = h
                bloomW = bw
                bloomH = bh
                sceneReady = true
            } else {
                CrashLog.note(context, "Bloom недоступен: буфер неполный")
                destroySceneBuffer()
            }
        } catch (e: Exception) {
            Log.e("GameEngine", "createSceneBuffer error: ${e.message}")
            destroySceneBuffer()
        }
    }

    private fun destroySceneBuffer() {
        sceneReady = false
        if (sceneFbo != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(sceneFbo), 0)
            sceneFbo = 0
        }
        if (sceneTex != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(sceneTex), 0)
            sceneTex = 0
        }
        if (sceneDepth != 0) {
            GLES30.glDeleteRenderbuffers(1, intArrayOf(sceneDepth), 0)
            sceneDepth = 0
        }
        if (bloomFboA != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(bloomFboA), 0)
            bloomFboA = 0
        }
        if (bloomTexA != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(bloomTexA), 0)
            bloomTexA = 0
        }
        if (bloomFboB != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(bloomFboB), 0)
            bloomFboB = 0
        }
        if (bloomTexB != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(bloomTexB), 0)
            bloomTexB = 0
        }
        if (bloomFboC != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(bloomFboC), 0)
            bloomFboC = 0
        }
        if (bloomTexC != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(bloomTexC), 0)
            bloomTexC = 0
        }
        sceneW = 0
        sceneH = 0
        bloomW = 0
        bloomH = 0
    }

    // Bright pass, two blur passes, sun ray passes and the final blend onto the screen.
    private fun drawPostProcess(day: Float, rain: Float) {
        if (postProgram == 0 || !sceneReady) return
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        for (i in 0..5) GLES30.glDisableVertexAttribArray(i)
        // Clear old GL errors, so only errors of this pass can turn it off.
        var guard = 0
        while (GLES30.glGetError() != GLES30.GL_NO_ERROR && guard < 8) guard++
        GLES30.glUseProgram(postProgram)
        GLES30.glUniform1i(postTex, 0)
        GLES30.glUniform1i(postTex2, 1)

        // 1. Keep only bright warm pixels into the small picture.
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
        GLES30.glViewport(0, 0, bloomW, bloomH)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
        GLES30.glUniform1i(postMode, 0)
        GLES30.glUniform1f(postThreshold, 0.6f)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        // 2. Blur left to right, then top to bottom.
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboB)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA)
        GLES30.glUniform1i(postMode, 1)
        GLES30.glUniform2f(postTexel, 1f / bloomW, 0f)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexB)
        GLES30.glUniform2f(postTexel, 0f, 1f / bloomH)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        // 3. Sun shafts: bright sky pixels, then a blur along the line to the sun.
        val sl = kotlin.math.sqrt(sunDirBuf[0] * sunDirBuf[0] + sunDirBuf[1] * sunDirBuf[1] +
            sunDirBuf[2] * sunDirBuf[2]).coerceAtLeast(0.001f)
        val nx = sunDirBuf[0] / sl
        val ny = sunDirBuf[1] / sl
        val nz = sunDirBuf[2] / sl
        sunWorld[0] = eyeBuf[0] + nx * 100f
        sunWorld[1] = eyeBuf[1] + ny * 100f
        sunWorld[2] = eyeBuf[2] + nz * 100f
        sunWorld[3] = 1f
        Matrix.multiplyMV(sunClip, 0, mvpMatrix, 0, sunWorld, 0)
        var sunU = 0.5f
        var sunV = 0.5f
        var raysOn = false
        if (sunClip[3] > 0.001f) {
            sunU = sunClip[0] / sunClip[3] * 0.5f + 0.5f
            sunV = sunClip[1] / sunClip[3] * 0.5f + 0.5f
            raysOn = sunU > -0.6f && sunU < 1.6f && sunV > -0.6f && sunV < 1.6f
        }
        val sunVis = ((day - 0.02f) / 0.28f).coerceIn(0f, 1f) * (1f - 0.75f * rain)
        val rayStrength = 0.55f * sunVis
        if (rayStrength <= 0.01f) raysOn = false

        if (raysOn) {
            // Source picture: only the bright sun disc and its glow.
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboB)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
            GLES30.glUniform1i(postMode, 3)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
            // Radial blur toward the sun.
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboC)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexB)
            GLES30.glUniform1i(postMode, 4)
            GLES30.glUniform2f(postSunUV, sunU, sunV)
            GLES30.glUniform1f(postRays, rayStrength)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboC)
            GLES30.glClearColor(0f, 0f, 0f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        }

        // 4. Scene plus the blurred glow and the sun shafts on the screen.
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexC)
        GLES30.glUniform1i(postMode, 2)
        GLES30.glUniform1f(postStrength, 0.9f)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        val err = GLES30.glGetError()
        if (err != GLES30.GL_NO_ERROR) {
            // The driver could not finish the post pass: next frame draws directly.
            CrashLog.note(context, "Пост-обработка выключена: ошибка GL $err")
            if (postProgram != 0) GLES30.glDeleteProgram(postProgram)
            postProgram = 0
        }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    // Offscreen picture for planar reflections: half the screen, with depth.
    private fun createReflectionBuffer() {
        val w = maxOf(64, surfaceWidth / 2)
        val h = maxOf(64, surfaceHeight / 2)
        if (reflFbo != 0 && reflTex != 0 && w == reflW && h == reflH) {
            reflReady = true
            return
        }
        destroyReflectionBuffer()
        try {
            val fbos = IntArray(1)
            GLES30.glGenFramebuffers(1, fbos, 0)
            reflFbo = fbos[0]
            val texs = IntArray(1)
            GLES30.glGenTextures(1, texs, 0)
            reflTex = texs[0]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, reflTex)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA,
                w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)

            val rbs = IntArray(1)
            GLES30.glGenRenderbuffers(1, rbs, 0)
            reflDepth = rbs[0]
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, reflDepth)
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, w, h)

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, reflFbo)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, reflTex, 0)
            GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
                GLES30.GL_RENDERBUFFER, reflDepth)
            val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            reflReady = status == GLES30.GL_FRAMEBUFFER_COMPLETE
            if (reflReady) {
                reflW = w
                reflH = h
            } else {
                CrashLog.note(context, "Зеркало воды недоступно: статус буфера $status")
                destroyReflectionBuffer()
            }
        } catch (e: Exception) {
            Log.e("GameEngine", "createReflectionBuffer error: ${e.message}")
            destroyReflectionBuffer()
        }
    }

    private fun destroyReflectionBuffer() {
        reflReady = false
        if (reflFbo != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(reflFbo), 0)
            reflFbo = 0
        }
        if (reflTex != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(reflTex), 0)
            reflTex = 0
        }
        if (reflDepth != 0) {
            GLES30.glDeleteRenderbuffers(1, intArrayOf(reflDepth), 0)
            reflDepth = 0
        }
        reflW = 0
        reflH = 0
    }

    // Surface height of the water block nearest to the player, or NaN when there is none.
    private fun findWaterPlane(): Float {
        val px = floorInt(player.x)
        val pz = floorInt(player.z)
        val py = floorInt(player.y)
        val r = 24
        var best = Float.NaN
        var bestD = r * r + 1
        var dz = -r
        while (dz <= r) {
            var dx = -r
            while (dx <= r) {
                val d2 = dx * dx + dz * dz
                if (d2 <= r * r && d2 < bestD) {
                    var y = py + 6
                    while (y >= py - 10) {
                        if (world.getBlock(px + dx, y, pz + dz) == BlockType.WATER &&
                            world.getBlock(px + dx, y + 1, pz + dz) != BlockType.WATER) {
                            best = y + 0.5f
                            bestD = d2
                            break
                        }
                        y--
                    }
                }
                dx += 2
            }
            dz += 2
        }
        return best
    }

    // Draws the world mirrored about the water plane into the reflection buffer.
    private fun drawReflectionPass() {
        if (!reflReady || reflFbo == 0 || program == 0) return
        if (player.inWater || waterPlaneY != waterPlaneY) return
        val plane = waterPlaneY
        reflEye[0] = eyeBuf[0]
        reflEye[1] = 2f * plane - eyeBuf[1]
        reflEye[2] = eyeBuf[2]
        Matrix.setLookAtM(reflView, 0, reflEye[0], reflEye[1], reflEye[2],
            reflEye[0] + fwdBuf[0], reflEye[1] - fwdBuf[1], reflEye[2] + fwdBuf[2],
            0f, 1f, 0f)
        Matrix.multiplyMM(reflMvp, 0, projMatrix, 0, reflView, 0)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, reflFbo)
        GLES30.glViewport(0, 0, reflW, reflH)
        GLES30.glClearColor(skyColor[0], skyColor[1], skyColor[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUniformMatrix4fv(uMVP, 1, false, reflMvp, 0)
        GLES30.glUniform1i(uReflectPass, 1)
        GLES30.glUniform1f(uClipY, plane)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        // A mirror flips the winding of every triangle.
        GLES30.glFrontFace(GLES30.GL_CW)
        for ((_, meshes) in loadedChunks) {
            for (mesh in meshes) {
                if (!mesh.type.isTransparent) drawMesh(mesh)
            }
        }
        drawMobs()
        drawDrops()
        GLES30.glFrontFace(GLES30.GL_CCW)
        GLES30.glUniform1i(uReflectPass, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, frameTargetFbo)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
    }

    // 0 fps means no limit.
    fun setFrameLimit(fps: Int) = frameLimiter.setFps(fps)

    override fun onDrawFrame(gl: GL10?) {
        frameLimiter.waitForFrame()
        // Paint the sky first. The screen must never stay black, not even while
        // the world loads or when one game system fails.
        val skyDay = if (::dayNight.isInitialized) dayNight.dayFactor() else 0.5f
        GLES30.glClearColor(0.05f + 0.50f * skyDay, 0.07f + 0.68f * skyDay,
            0.15f + 0.85f * skyDay, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        if (framesDrawn == 0) CrashLog.note(context, T.t("Первый кадр нарисован"))
        framesDrawn++
        try {
            if (!ready) return
            drawnTriangles = 0
            val now = System.currentTimeMillis()
            val dt = ((now - lastTime) / 1000f).coerceIn(0.001f, 0.1f)
            lastTime = now

            if (!spawnMeshReady) {
                // The ground around the player is ready on the first frame, so
                // the player never stands in empty space while the rest loads.
                val pc = playerChunk()
                for (dx in -1..1) {
                    for (dz in -1..1) ensureChunk(ChunkKey(pc.x + dx, pc.z + dz))
                }
                spawnMeshReady = true
                CrashLog.note(context, "Первый вид готов: чанков ${loadedChunks.size}")
            }
            // Safety net: an empty world is built again instead of staying empty.
            if (loadedChunks.isEmpty() && framesDrawn > 60) {
                ensureChunk(playerChunk())
                CrashLog.note(context, T.t("Мир был пуст: чанк под игроком построен заново"))
            }

            // One failed system must not freeze the whole picture.
            try {
                if (!paused) update(dt)
            } catch (e: Exception) {
                if (!updateErrorLogged) {
                    updateErrorLogged = true
                    Log.e("GameEngine", "update error: ${e.message}")
                    CrashLog.note(context, "Game update failed: ${e.javaClass.simpleName}: ${e.message}")
                }
            }

            // A failed shader is retried now and then instead of a black screen forever.
            if (program == 0 && now - lastProgramTry > 2000) {
                lastProgramTry = now
                createPrograms()
            }

            val day = dayNight.dayFactor()
            // Rain makes the sky darker and the light softer.
            val rain = weather.strength
            val skyDark = 1f - 0.45f * rain
            skyColor[0] = (0.05f + 0.50f * day) * skyDark
            skyColor[1] = (0.07f + 0.68f * day) * skyDark
            skyColor[2] = (0.15f + 0.85f * day) * skyDark
            if (program == 0) return

            player.eyeInto(eyeBuf)
            player.forwardInto(fwdBuf)
            Matrix.setLookAtM(viewMatrix, 0, eyeBuf[0], eyeBuf[1], eyeBuf[2],
                eyeBuf[0] + fwdBuf[0], eyeBuf[1] + fwdBuf[1], eyeBuf[2] + fwdBuf[2], 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            GLES30.glUseProgram(program)
            GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
            GLES30.glUniform1f(uTime, ((now - startTime) % 100000).toFloat() / 1000f)
            GLES30.glUniform1f(uCrack, 0f)
            GLES30.glUniform4f(uColor, 0f, 0f, 0f, 0f)
            GLES30.glUniform1f(uWater, 0f)
            lastWaterUniform = 0f
            GLES30.glUniform1i(uReflect, 0)
            lastReflectUniform = -1
            GLES30.glUniform1i(uReflectPass, 0)
            GLES30.glUniform1f(uEmissive, 0f)
            GLES30.glUniform2f(uResolution, surfaceWidth.toFloat(), surfaceHeight.toFloat())
            GLES30.glUniform1i(uReflTex, 1)
            Matrix.setIdentityM(modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)

            // Find the water surface near the player a few times a second.
            if (now >= nextWaterScan) {
                nextWaterScan = now + 500L
                waterPlaneY = if (player.inWater) Float.NaN else findWaterPlane()
            }
            if (player.inWater) waterPlaneY = Float.NaN

            GLES30.glUniform3f(uCamPos, eyeBuf[0], eyeBuf[1], eyeBuf[2])
            GLES30.glUniform1f(uRoughness, 0.85f)
            GLES30.glUniform1f(uMetalness, 0f)
            GLES30.glUniform3f(uLightDir, sunDirBuf[0], sunDirBuf[1], sunDirBuf[2])
            GLES30.glUniform3f(uLightColor, sunColorBuf[0], sunColorBuf[1], sunColorBuf[2])
            GLES30.glUniform1f(uAmbient, (0.22f + day * 0.33f) * (1f - 0.25f * rain))
            uploadTorches(eyeBuf[0], eyeBuf[1], eyeBuf[2])
            // The torch light is soft by day and bright at night.
            GLES30.glUniform1f(uTorchPower, 1.15f - day * 0.55f)

            // Fog ends where the visible chunks end, so they do not pop in suddenly.
            val fogEnd = when (qualityLevel) { 0 -> 45f; 1 -> 70f; 2 -> 105f; else -> 165f }
            if (player.inWater) {
                GLES30.glUniform3f(uFogColor, 0.1f, 0.3f, 0.6f)
                GLES30.glUniform1f(uFogStart, 2f)
                GLES30.glUniform1f(uFogEnd, 12f)
                GLES30.glUniform1f(uUnderwater, 1f)
            } else {
                // The fog takes the colour of the biome: warm sand, cold snow, green forest.
                val fogBiome = generator.biomeMapper.biomeAt(floorInt(player.x), floorInt(player.z))
                val kr = when (fogBiome) {
                    Biome.DESERT -> 0.10f
                    Biome.TUNDRA -> -0.01f
                    Biome.FOREST -> -0.02f
                    Biome.OCEAN -> -0.02f
                    else -> 0f
                }
                val kg = when (fogBiome) {
                    Biome.DESERT -> 0.05f
                    Biome.FOREST -> 0.02f
                    else -> 0f
                }
                val kb = when (fogBiome) {
                    Biome.TUNDRA -> 0.05f
                    Biome.OCEAN -> 0.06f
                    Biome.DESERT -> -0.03f
                    else -> 0f
                }
                GLES30.glUniform3f(uFogColor,
                    (skyColor[0] * 0.85f + 0.1f + kr).coerceIn(0f, 1f),
                    (skyColor[1] * 0.85f + 0.12f + kg).coerceIn(0f, 1f),
                    (skyColor[2] * 0.85f + 0.12f + kb).coerceIn(0f, 1f))
                GLES30.glUniform1f(uFogStart, fogEnd * 0.6f)
                GLES30.glUniform1f(uFogEnd, fogEnd)
                GLES30.glUniform1f(uUnderwater, 0f)
            }

            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

            // The scene goes to an offscreen picture when the bloom pass is ready.
            val usePost = sceneReady && postProgram != 0
            frameTargetFbo = if (usePost) sceneFbo else 0
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, frameTargetFbo)
            GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
            GLES30.glClearColor(skyColor[0], skyColor[1], skyColor[2], 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

            // Mirror image of the world for the water surface.
            drawReflectionPass()
            GLES30.glUseProgram(program)
            GLES30.glUniform1i(uReflectPass, 0)
            GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
            Matrix.setIdentityM(modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES30.glUniform4f(uColor, 0f, 0f, 0f, 0f)

            // Sun and clouds sit behind the world: the sky pass goes first, then
            // the world program comes back with all its uniforms still in place.
            val farPlane = (renderDistance * 16 + 40).coerceIn(80, 260).toFloat()
            skyRenderer.draw(mvpMatrix, eyeBuf, fwdBuf, sunDirBuf, day, rain,
                qualityLevel, farPlane, ((now - startTime) % 100000).toFloat() / 1000f)
            GLES30.glUseProgram(program)

            // Opaque faces first: they write depth and must not hide behind water.
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            for ((_, meshes) in loadedChunks) {
                for (mesh in meshes) {
                    if (!mesh.type.isTransparent) drawMesh(mesh)
                }
            }

            drawMobs()
            drawDrops()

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
            lastWaterUniform = 0f
            GLES30.glUniform1i(uReflect, 0)
            lastReflectUniform = -1
            Matrix.setIdentityM(modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)

            // Bright pixels get a soft glow, then the picture goes to the screen.
            if (usePost) drawPostProcess(day, rain)

            // A blue screen with a working HUD means no triangles reached the
            // screen. This line says which part stopped.
            if (framesDrawn == 120 || framesDrawn == 600) {
                CrashLog.note(context, "Кадр $framesDrawn: чанков ${loadedChunks.size}, " +
                    "треугольников $drawnTriangles, шейдер $program, ошибка GL " +
                    "${GLES30.glGetError()}, игрок ${player.x} ${player.y} ${player.z}, " +
                    "экран ${surfaceWidth}x${surfaceHeight}")
            }
            // Nothing on the screen: show the same numbers on the screen itself.
            if (framesDrawn > 180) {
                if (drawnTriangles == 0 && statusLine == null) {
                    statusLine = "Земля не видна: чанков ${loadedChunks.size}, " +
                        "треугольников $drawnTriangles, шейдер $program, " +
                        "игрок ${player.x.toInt()} ${player.y.toInt()} ${player.z.toInt()}"
                    CrashLog.note(context, "Нет треугольников на кадре: ${statusLine.orEmpty()}")
                } else if (drawnTriangles > 0) {
                    statusLine = null
                }
            }

            fpsCounter++
            if (now - lastFpsTime > 500) {
                val raw = (fpsCounter * 1000 / (now - lastFpsTime)).toInt()
                // A light smoothing hides single slow frames.
                currentFps = (currentFps * 2 + raw) / 3
                fpsCounter = 0
                lastFpsTime = now
                pushHud()
            }
        } catch (e: Exception) {
            Log.e("GameEngine", "onDrawFrame error: ${e.message}")
            // A draw error stops the terrain from showing. Write the first one
            // to errors.log, so the cause is known from the phone.
            if (!drawErrorLogged) {
                drawErrorLogged = true
                CrashLog.note(context, "Draw failed: ${e.javaClass.simpleName}: ${e.message} " +
                    "at ${e.stackTrace.firstOrNull()}")
            }
        }
    }

    private fun pushHud() {
        val biome = generator.biomeMapper.biomeAt(floorInt(player.x), floorInt(player.z))
        val clock = dayNight.clockText()
        val day = dayNight.dayNumber
        val facing = player.facing()
        val speed = player.speed()
        val target = targetName
        val quality = qualityLevel
        val soundOn = SoundManager.enabled
        val hudOn = showHud
        val fpsOn = showFps
        val selected = inventory.selectedType
        val count = blockCounts.get(selected.id)
        val px = player.x; val py = player.y; val pz = player.z
        val time = dayNight.timeOfDay
        val fps = currentFps
        val world = worldName
        val underwater = player.inWater
        val savedAt = lastSavedAt
        val coordsOn = showCoords
        val creativeOn = creative
        val placed = placedCount
        val broken = brokenCount
        val distance = distanceWalked
        val hp = health
        val tool = heldTool?.let {
            "${it.icon} ${it.displayName}  ${itemDurability.get(it.id)}/${it.durability}"
        } ?: ""
        surfaceView.post {
            hud.update(px, py, pz, time, clock, biome, selected, fps, count,
                facing, speed, target, quality, soundOn, day, hudOn, fpsOn,
                world, underwater, savedAt, coordsOn, creativeOn, placed, broken, distance, hp,
                tool, weather.strength)
        }
    }

    private fun drawMesh(mesh: ChunkRenderer.MeshData) {
        if (!mesh.uploaded) mesh.uploadToGL()
        drawnTriangles += mesh.indexCount / 3
        val water = if (mesh.type == BlockType.WATER) 1f else 0f
        if (water != lastWaterUniform) {
            GLES30.glUniform1f(uWater, water)
            lastWaterUniform = water
        }
        GLES30.glUniform1f(uRoughness, mesh.type.roughness)
        GLES30.glUniform1f(uMetalness, mesh.type.metalness)
        GLES30.glUniform1f(uEmissive, mesh.type.emissive)
        val reflect = if (mesh.type == BlockType.WATER && reflReady && !player.inWater &&
            waterPlaneY == waterPlaneY && reflTex != 0) 1 else 0
        if (reflect != lastReflectUniform) {
            GLES30.glUniform1i(uReflect, reflect)
            lastReflectUniform = reflect
        }
        if (reflect == 1) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, reflTex)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        }
        mesh.draw(attribPos, attribNorm, attribUV)
    }

    // Writes one instance: colour, position, scale and yaw for the instanced shader.
    private fun putInstance(
        arr: FloatArray, index: Int, color: Int,
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float, yawRad: Float
    ) {
        val o = index * 12
        arr[o] = android.graphics.Color.red(color) / 255f
        arr[o + 1] = android.graphics.Color.green(color) / 255f
        arr[o + 2] = android.graphics.Color.blue(color) / 255f
        arr[o + 3] = 1f
        arr[o + 4] = cx
        arr[o + 5] = cy
        arr[o + 6] = cz
        arr[o + 7] = 1f
        arr[o + 8] = sx
        arr[o + 9] = sy
        arr[o + 10] = sz
        arr[o + 11] = yawRad
    }

    // Animals: two flat coloured cubes each, body and head. All in one instanced draw.
    private fun drawMobs() {
        if (mobs.isEmpty()) return
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        val count = mobs.size * 2
        if (mobInstances.size < count * 12) mobInstances = FloatArray(count * 12)
        var n = 0
        for (mob in mobs) {
            val kind = mob.kind
            val s = mob.scale
            val yawRad = mob.yaw
            putInstance(mobInstances, n++, kind.color,
                mob.x, mob.y + kind.height * s / 2f, mob.z,
                kind.width * s, kind.height * s, kind.width * 1.5f * s, yawRad)
            val fx = Math.sin(mob.yaw.toDouble()).toFloat()
            val fz = Math.cos(mob.yaw.toDouble()).toFloat()
            // The head bobs a little while the animal walks.
            val bob = kotlin.math.sin(mob.phase.toDouble()).toFloat() * 0.04f
            val headY = mob.y + kind.height * s + 0.18f * s + bob
            putInstance(mobInstances, n++, darken(kind.color),
                mob.x + fx * kind.width * s * 0.6f, headY, mob.z + fz * kind.width * s * 0.6f,
                0.42f * s, 0.38f * s, 0.42f * s, yawRad)
        }
        drawInstances(mobInstances, count)
        drawnTriangles += count * 12
        GLES30.glUniform4f(uColor, 0f, 0f, 0f, 0f)
    }

    // Dropped blocks: small spinning cubes in the colour of the block. One instanced draw.
    private fun drawDrops() {
        if (drops.isEmpty()) return
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        val count = drops.size
        if (dropInstances.size < count * 12) dropInstances = FloatArray(count * 12)
        var n = 0
        for (drop in drops) {
            val yawRad = Math.toRadians(drop.spin.toDouble()).toFloat()
            putInstance(dropInstances, n++, drop.type.baseColor(),
                drop.x, drop.renderY, drop.z, 0.3f, 0.3f, 0.3f, yawRad)
        }
        drawInstances(dropInstances, count)
        drawnTriangles += count * 12
        GLES30.glUniform4f(uColor, 0f, 0f, 0f, 0f)
    }

    private fun drawInstances(data: FloatArray, count: Int) {
        if (count <= 0 || attribInstColor < 0 || attribInstPos < 0 || attribInstParams < 0) return
        GLES30.glUniform1f(uRoughness, 0.85f)
        GLES30.glUniform1f(uMetalness, 0f)
        GLES30.glUniform1f(uEmissive, 0f)
        GLES30.glUniform1i(uInstanced, 1)
        ExtraGL.cube().drawInstanced(attribPos, attribNorm, attribUV,
            attribInstColor, attribInstPos, attribInstParams, data, count)
        GLES30.glUniform1i(uInstanced, 0)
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
        val hit = frameHit
        val target = hit?.pos ?: breakTarget
        if (target == null || world.getBlock(target) == BlockType.AIR) return

        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUniform1f(uRoughness, 0.9f)
        GLES30.glUniform1f(uMetalness, 0f)
        GLES30.glUniform1f(uEmissive, 0f)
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
        // Four steps, so the player sees how far the work is.
        if (breakTarget != null && breakProgress > 0f) {
            val step = ((breakProgress * 4f).toInt() + 1).coerceIn(1, 4) / 4f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, target.x.toFloat(), target.y.toFloat(), target.z.toFloat())
            Matrix.scaleM(modelMatrix, 0, 1.01f, 1.01f, 1.01f)
            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES30.glUniform1f(uCrack, step * 0.85f)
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
        weather.update(dt)
        val wasX = player.x
        val wasZ = player.z
        val pad = gamepad
        val padX = ((pad?.moveX ?: 0f) * padMoveSensitivity).coerceIn(-1f, 1f)
        val padZ = ((pad?.moveY ?: 0f) * padMoveSensitivity).coerceIn(-1f, 1f)
        val kb = keyboardMouse
        val kbX = kb?.moveX ?: 0f
        val kbZ = kb?.moveY ?: 0f
        val jx = (joystick.vector[0] + padX + kbX).coerceIn(-1f, 1f)
        val jz = (joystick.vector[1] + padZ + kbZ).coerceIn(-1f, 1f)
        val nowInWater = isInWater(player.x, player.y, player.z)
        if (nowInWater && !wasInWater) SoundManager.playSplash()
        wasInWater = nowInWater
        player.inWater = nowInWater
        val padMag = if (pad != null) GamepadInput.magnitude(pad.moveX, pad.moveY) else 0f
        val kbRun = kb != null && kb.runHeld && kb.moveY < -0.1f
        val running = runMode || joystick.magnitude > 0.9f || padMag > 0.9f || kbRun
        player.moveScale = moveSensitivity
        player.move(jx, jz, running)

        val touchLook = lookJoystick
        if (touchLook != null && touchLook.magnitude > 0.05f) {
            val sens = 0.03f * sensitivity
            val dy = touchLook.vector[1] * sens * (if (invertY) -1f else 1f)
            player.rotate(touchLook.vector[0] * sens, dy)
        } else if (pad != null && (abs(pad.lookX) > 0.01f || abs(pad.lookY) > 0.01f)) {
            val sens = 0.03f * padLookSensitivity
            val dy = pad.lookY * sens * (if (invertY) -1f else 1f)
            player.rotate(pad.lookX * sens, dy)
        }
        // Mouse look: the movement of the mouse since the last frame.
        if (kb != null) {
            kb.consumeLook(mouseLookBuf)
            if (abs(mouseLookBuf[0]) > 0.001f || abs(mouseLookBuf[1]) > 0.001f) {
                val sens = 0.0025f * mouseSensitivity
                val dy = mouseLookBuf[1] * sens * (if (invertY) -1f else 1f)
                player.rotate(mouseLookBuf[0] * sens, dy)
            }
        }

        applyPhysics(dt)
        // Inside the ground the player sees only the sky: lift the player out.
        if (isColliding(player.x, player.y, player.z)) {
            stuckTime += dt
            if (stuckTime > 0.5f) {
                stuckTime = 0f
                unstuckPlayer()
            }
        } else {
            stuckTime = 0f
        }
        if (autoJump) tryAutoJump()
        updateHealth()
        // Distance walked, for the information panel and the save file.
        val stepX = player.x - wasX
        val stepZ = player.z - wasZ
        distanceWalked += Math.sqrt((stepX * stepX + stepZ * stepZ).toDouble()).toFloat()
        dayNight.update(dt)
        // The sun vectors are the same for the whole frame.
        val ld = dayNight.sunDirection()
        sunDirBuf[0] = ld[0]; sunDirBuf[1] = ld[1]; sunDirBuf[2] = ld[2]
        val lc = dayNight.sunColor()
        sunColorBuf[0] = lc[0]; sunColorBuf[1] = lc[1]; sunColorBuf[2] = lc[2]
        // A new day starts when the clock wraps around midnight.
        if (dayNight.timeOfDay < lastDayTime - 0.5f) dayNight.advanceDay()
        lastDayTime = dayNight.timeOfDay

        frameHit = raycast()
        val hitBlock = frameHit?.let { world.getBlock(it.pos) } ?: BlockType.AIR
        targetBlockType = hitBlock
        targetName = if (hitBlock == BlockType.AIR) "" else hitBlock.displayName
        updateBreaking(dt)
        updateSteps(dt, running)
        updateMobs(dt)
        updateDrops(dt)
        updateEnemies()
        updateAmbient()

        val now = System.currentTimeMillis()
        if (now - lastChunkUpdate > 500) {
            loadChunksAroundPlayer()
            lastChunkUpdate = now
        }

        // One chunk per frame: generate it (if new) and build its mesh.
        if (buildQueue.isNotEmpty()) {
            val key = buildQueue.removeFirst()
            if (!world.isChunkGenerated(key)) generateChunk(key)
            releaseMeshes(key)
            loadedChunks[key] = chunkRenderer.buildChunkMeshes(key)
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
                loadedChunks[key] = chunkRenderer.buildChunkMeshes(key)
            }
        }

        if (autoSave && now - lastSave > 30000) {
            lastSave = now
            // Save on a worker thread: the JSON write must not stall the frame.
            Thread { saveWorld() }.start()
        }
    }

    // Sends the eight nearest torches to the shader. No new objects every frame.
    private fun uploadTorches(cx: Float, cy: Float, cz: Float) {
        for (i in 0 until 8) torchDist[i] = Float.MAX_VALUE
        var count = 0
        val limit = torchRange * torchRange
        for (t in torches) {
            val x = t.x + 0.5f
            val y = t.y + 0.5f
            val z = t.z + 0.5f
            val dx = x - cx
            val dy = y - cy
            val dz = z - cz
            val d2 = dx * dx + dy * dy + dz * dz
            if (d2 > limit) continue
            var slot = -1
            for (i in 0 until 8) {
                if (d2 < torchDist[i]) {
                    slot = i
                    break
                }
            }
            if (slot < 0) continue
            var i = 7
            while (i > slot) {
                torchDist[i] = torchDist[i - 1]
                torchPos[i * 3] = torchPos[(i - 1) * 3]
                torchPos[i * 3 + 1] = torchPos[(i - 1) * 3 + 1]
                torchPos[i * 3 + 2] = torchPos[(i - 1) * 3 + 2]
                i--
            }
            torchDist[slot] = d2
            torchPos[slot * 3] = x
            torchPos[slot * 3 + 1] = y
            torchPos[slot * 3 + 2] = z
            if (count < 8) count++
        }
        torchCount = count
        GLES30.glUniform1i(uTorchCount, count)
        if (count > 0) GLES30.glUniform3fv(uTorchPos, count * 3, torchPos, 0)
    }

    // True when a torch stands close enough to keep the zombies away.
    private fun isLit(x: Float, y: Float, z: Float): Boolean {
        val limit = torchRange * torchRange
        for (t in torches) {
            val dx = t.x + 0.5f - x
            val dy = t.y + 0.5f - y
            val dz = t.z + 0.5f - z
            if (dx * dx + dy * dy + dz * dz <= limit) return true
        }
        return false
    }

    // Music follows the day and the night. One quiet sound plays now and then.
    private fun updateAmbient() {
        val night = dayNight.isNight()
        if (SoundManager.enabled && SoundManager.musicVolume > 0f) SoundManager.startMusic(night)
        else SoundManager.stopMusic()

        val now = System.currentTimeMillis()
        if (now - lastAmbient < 12000) return
        lastAmbient = now
        val x = floorInt(player.x)
        val z = floorInt(player.z)
        val surface = generator.surfaceHeight(x, z)
        val biome = generator.biomeMapper.biomeAt(x, z)
        when {
            // Deep under the ground: only drops of water.
            player.y < surface - 4f -> SoundManager.playDrip()
            night -> { SoundManager.playAmbient(true); SoundManager.playCrickets() }
            biome == Biome.MOUNTAINS && player.y > 18f -> SoundManager.playWind()
            else -> { SoundManager.playAmbient(false); SoundManager.playBirds() }
        }
    }

    // Walk into a one block step: the player jumps over it alone.
    private fun tryAutoJump() {
        if (!player.isGrounded || player.inWater || !player.isMoving()) return
        val len = Math.sqrt((player.vx * player.vx + player.vz * player.vz).toDouble()).toFloat()
        if (len < 0.2f) return
        val ax = floorInt(player.x + player.vx / len * 0.6f)
        val az = floorInt(player.z + player.vz / len * 0.6f)
        val feetY = floorInt(player.y + 0.1f)
        val blocked = world.getBlock(ax, feetY, az).isSolid
        val free = !world.getBlock(ax, feetY + 1, az).isSolid &&
                !world.getBlock(ax, feetY + 2, az).isSolid
        if (blocked && free) player.jump()
    }

    // The player holds the break button: cracks grow, then the block falls.
    fun beginBreak() {
        if (paused) return
        breaking = true
        breakTarget = null
        breakProgress = 0f
        breakSoundDelay = 0f
    }

    fun endBreak() {
        breaking = false
        breakTarget = null
        breakProgress = 0f
        breakSoundDelay = 0f
    }

    private fun updateBreaking(dt: Float) {
        if (!breaking) return
        val hit = frameHit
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
        breakProgress += dt * toolSpeed(type) / type.breakTime
        breakSoundDelay -= dt
        if (breakSoundDelay <= 0f) {
            breakSoundDelay = 0.22f
            SoundManager.playHit(type)
        }
        if (breakProgress >= 1f) {
            removeBlock(target, type)
            wearTool(type)
            breakProgress = 0f
            breakTarget = null
        }
    }

    // A matching tool mines faster. The bare hand is always speed 1.
    private fun toolSpeed(type: BlockType): Float {
        val tool = heldTool ?: return 1f
        return if (tool.fits(type)) tool.speed else 1f
    }

    // A tool loses one point of durability for every block it breaks.
    private fun wearTool(type: BlockType) {
        val tool = heldTool ?: return
        if (!tool.fits(type) || creative) return
        val left = itemDurability.get(tool.id) - 1
        itemDurability.set(tool.id, left.coerceAtLeast(0))
        if (left > 0) return
        // The tool is done: take it out of the bag.
        itemCounts.set(tool.id, 0)
        heldTool = null
        val name = tool.displayName
        surfaceView.post {
            android.widget.Toast.makeText(context, T.f("{} сломалась", name),
                android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateSteps(dt: Float, running: Boolean) {
        if (!player.isGrounded || !player.isMoving() || player.inWater) {
            stepDelay = 0f
            return
        }
        stepDelay -= dt
        if (stepDelay > 0f) return
        stepDelay = if (running) 0.3f else 0.45f
        val ground = world.getBlock(
            floorInt(player.x), floorInt(player.y - 0.2f), floorInt(player.z))
        SoundManager.playStep(ground, running)
    }

    // Health: slow healing, then the hearts come back one by one.
    private fun updateHealth() {
        if (creative) {
            health = MAX_HEALTH
            return
        }
        val now = System.currentTimeMillis()
        if (health < MAX_HEALTH && now - lastDamageAt > 8000 && now - lastRegenAt > 2000) {
            lastRegenAt = now
            health = (health + 1f).coerceAtMost(MAX_HEALTH)
        }
    }

    // One source of damage for falls and for enemies.
    private fun damagePlayer(amount: Float) {
        if (creative || amount <= 0f) return
        health = (health - amount).coerceAtLeast(0f)
        lastDamageAt = System.currentTimeMillis()
        SoundManager.playHurt()
        Vibrate.breakTick(context)
        if (health <= 0f) respawn()
    }

    // Death: back to the spawn point with full health. The world stays as it is.
    private fun respawn() {
        deaths++
        health = MAX_HEALTH
        teleportToSpawn()
        surfaceView.post {
            android.widget.Toast.makeText(context, T.t("Вы погибли. Возврат на спавн."),
                android.widget.Toast.LENGTH_LONG).show()
        }
        Thread { saveWorld() }.start()
    }

    private fun enemyLimit(): Int = when (qualityLevel) {
        0 -> 2
        1 -> 3
        2 -> 5
        else -> 7
    }

        // Zombies come out at night and burn away in the morning.
    private fun updateEnemies() {
        if (!enemiesEnabled) return
        val now = System.currentTimeMillis()
        if (now - lastEnemySpawn < 2500) return
        lastEnemySpawn = now

        if (!dayNight.isNight()) {
            mobs.removeAll { it.kind.hostile }
            return
        }
        val count = mobs.count { it.kind.hostile }
        if (count >= enemyLimit()) return
        val rnd = ThreadLocalRandom.current()
        val angle = rnd.nextFloat() * 6.283f
        val distance = 12f + rnd.nextFloat() * 12f
        val x = player.x + Math.sin(angle.toDouble()).toFloat() * distance
        val z = player.z + Math.cos(angle.toDouble()).toFloat() * distance
        val ground = generator.surfaceHeight(floorInt(x), floorInt(z))
        if (ground <= WorldGenerator.SEA_LEVEL) return
        // The feet must stand on solid ground and the body must have room.
        if (!world.getBlock(floorInt(x), ground, floorInt(z)).isSolid) return
        if (world.getBlock(floorInt(x), ground + 1, floorInt(z)).isSolid) return
        if (world.getBlock(floorInt(x), ground + 2, floorInt(z)).isSolid) return
        // A lit place is safe: no zombie spawns in the light of a torch.
        if (isLit(x, ground + 1f, z)) return
        val mob = Mob(x, z, MobKind.ZOMBIE)
        mob.spawnAt(x, z, ground + 0.5f)
        mobs.add(mob)
    }

    private fun mobLimit(): Int = when (qualityLevel) {
        0 -> 6
        1 -> 10
        2 -> 14
        else -> 20
    }

    private fun updateMobs(dt: Float) {
        if (mobs.isEmpty()) return
        val maxDistance = renderDistance + 2
        val pc = playerChunk()
        mobs.removeAll {
            maxOf(Math.abs(floorInt(it.x) / 16 - pc.x), Math.abs(floorInt(it.z) / 16 - pc.z)) > maxDistance
        }
        for (mob in mobs) {
            if (mob.kind.hostile) {
                updateZombie(mob, dt)
                continue
            }
            // An animal runs away when the player comes too close.
            val pdx = mob.x - player.x
            val pdz = mob.z - player.z
            if (pdx * pdx + pdz * pdz < 25f) mob.fleeFrom(player.x, player.z)
            // Look at the ground ahead first: an animal never walks onto water.
            val nextX = mob.x + Math.sin(mob.yaw.toDouble()).toFloat() * mob.kind.speed * dt
            val nextZ = mob.z + Math.cos(mob.yaw.toDouble()).toFloat() * mob.kind.speed * dt
            val groundAhead = generator.surfaceHeight(floorInt(nextX), floorInt(nextZ))
            if (groundAhead <= WorldGenerator.SEA_LEVEL) {
                mob.turnAround()
                continue
            }
            // A cliff ahead: the animal turns instead of falling down.
            val ownGround = generator.surfaceHeight(floorInt(mob.x), floorInt(mob.z))
            if (ownGround - groundAhead > 2) {
                mob.turnAround()
                continue
            }
            // A wall or a tree in the way: turn around instead of walking into it.
            if (world.getBlock(floorInt(nextX), groundAhead + 1, floorInt(nextZ)).isSolid) {
                mob.turnAround()
                continue
            }
            val moved = mob.update(dt)
            if (!moved) continue
            val ground = generator.surfaceHeight(floorInt(mob.x), floorInt(mob.z))
            if (ground <= WorldGenerator.SEA_LEVEL) continue
            // Move up and down smoothly instead of jumping one block at a time.
            val targetY = ground + 0.5f
            mob.y += (targetY - mob.y) * 0.35f
        }
        // A nearby animal makes a sound now and then.
        val now = System.currentTimeMillis()
        if (now - lastMobSound > 9000 && mobs.isNotEmpty()) {
            lastMobSound = now
            val mob = mobs[ThreadLocalRandom.current().nextInt(mobs.size)]
            val dx = mob.x - player.x
            val dz = mob.z - player.z
            if (dx * dx + dz * dz < 18f * 18f) SoundManager.playMob(mob.kind)
        }
    }

    // Items bob in place. The player picks them up by walking close.
    private fun updateDrops(dt: Float) {
        if (drops.isEmpty()) return
        val reach = 1.8f * 1.8f
        val maxDistance = (renderDistance * 16 + 16).toFloat()
        val maxDistance2 = maxDistance * maxDistance
        var i = 0
        while (i < drops.size) {
            val drop = drops[i]
            drop.update(dt)
            val dx = player.x - drop.x
            val dy = player.y + 0.9f - drop.renderY
            val dz = player.z - drop.z
            if (drop.age > 0.35f && dx * dx + dy * dy + dz * dz < reach) {
                blockCounts.addAndGet(drop.type.id, 1)
                drops.removeAt(i)
                SoundManager.playPickup()
                refreshInventory()
                continue
            }
            // An item far behind or lying for five minutes goes away.
            if (drop.age > 300f || dx * dx + dz * dz > maxDistance2) {
                drops.removeAt(i)
                continue
            }
            i++
        }
    }

    // A zombie walks at the player, stops at arm length and hits now and then.
    private fun updateZombie(mob: Mob, dt: Float) {
        mob.attackCooldown = (mob.attackCooldown - dt).coerceAtLeast(0f)
        val dx = player.x - mob.x
        val dz = player.z - mob.z
        val distance2 = dx * dx + dz * dz

        if (isLit(mob.x, mob.y + 0.5f, mob.z)) {
            // In the light of a torch: step back and keep away.
            mob.yaw = Math.atan2((mob.x - player.x).toDouble(), (mob.z - player.z).toDouble()).toFloat()
            mob.step(dt * 0.7f)
        } else if (distance2 > 22f * 22f) {
            // Too far: walk at random like a lost animal.
            mob.update(dt)
        } else if (distance2 > 1.6f) {
            // Look one step ahead: no walking into water or off a cliff.
            val yaw = Math.atan2(dx.toDouble(), dz.toDouble()).toFloat()
            val nextX = mob.x + Math.sin(yaw.toDouble()).toFloat() * 0.6f
            val nextZ = mob.z + Math.cos(yaw.toDouble()).toFloat() * 0.6f
            val ahead = generator.surfaceHeight(floorInt(nextX), floorInt(nextZ))
            val own = generator.surfaceHeight(floorInt(mob.x), floorInt(mob.z))
            if (ahead > WorldGenerator.SEA_LEVEL && own - ahead <= 2) {
                mob.chase(player.x, player.z, dt)
            }
        } else if (mob.attackCooldown <= 0f) {
            // A wall between the two stops the hit: no damage through blocks.
            if (hasLineOfSight(mob)) {
                mob.attackCooldown = 1.2f
                damagePlayer(3f)
            }
        }

        // Stand on the ground.
        val ground = generator.surfaceHeight(floorInt(mob.x), floorInt(mob.z))
        if (ground > WorldGenerator.SEA_LEVEL) {
            val targetY = ground + 0.5f
            mob.y += (targetY - mob.y) * 0.25f
        }

        // A growl now and then, only when the zombie is close.
        val now = System.currentTimeMillis()
        if (now - lastMobSound > 7000 && distance2 < 12f * 12f) {
            lastMobSound = now
            SoundManager.playMob(MobKind.ZOMBIE)
        }
    }

    // True when no solid block stands between the zombie head and the player eyes.
    private fun hasLineOfSight(mob: Mob): Boolean {
        val fromX = mob.x
        val fromY = mob.y + mob.kind.height * mob.scale * 0.7f
        val fromZ = mob.z
        val toX = player.x
        val toY = player.y + Player.EYE_HEIGHT
        val toZ = player.z
        val dx = toX - fromX
        val dy = toY - fromY
        val dz = toZ - fromZ
        val distance = Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat()
        // One check every 0.2 of a block: a one block wall is never missed.
        val steps = (distance / 0.2f).toInt().coerceAtLeast(1)
        for (i in 1 until steps) {
            val t = i / steps.toFloat()
            val x = floorInt(fromX + dx * t)
            val y = floorInt(fromY + dy * t)
            val z = floorInt(fromZ + dz * t)
            if (world.getBlock(x, y, z).isSolid) return false
        }
        return true
    }

    private fun maybeSpawnMob(key: ChunkKey) {
        if (mobs.size >= mobLimit()) return
        val rnd = ThreadLocalRandom.current()
        if (rnd.nextFloat() > 0.18f) return
        val x = key.x * world.chunkSize + rnd.nextInt(world.chunkSize) + 0.5f
        val z = key.z * world.chunkSize + rnd.nextInt(world.chunkSize) + 0.5f
        val ground = generator.surfaceHeight(floorInt(x), floorInt(z))
        if (ground <= WorldGenerator.SEA_LEVEL) return
        val biome = generator.biomeMapper.biomeAt(floorInt(x), floorInt(z))
        if (biome == Biome.OCEAN) return
        val dx = x - player.x
        val dz = z - player.z
        val distance = Math.sqrt((dx * dx + dz * dz).toDouble()).toFloat()
        // Do not drop an animal right in front of the player.
        if (distance < 6f) return
        // Every biome has its own animals.
        val kind = when (biome) {
            Biome.DESERT -> MobKind.RABBIT
            Biome.TUNDRA -> if (rnd.nextBoolean()) MobKind.WOLF else MobKind.RABBIT
            Biome.MOUNTAINS -> MobKind.WOLF
            else -> when (rnd.nextInt(5)) {
                0 -> MobKind.PIG
                1 -> MobKind.SHEEP
                2 -> MobKind.COW
                3 -> MobKind.CHICKEN
                else -> MobKind.HORSE
            }
        }
        val baby = rnd.nextFloat() < 0.15f
        val mob = Mob(x, z, kind, baby)
        mob.spawnAt(x, z, ground + 0.5f)
        mobs.add(mob)
    }

    private fun isInWater(px: Float, py: Float, pz: Float): Boolean =
        world.getBlock(floorInt(px), floorInt(py + 0.5f), floorInt(pz)) == BlockType.WATER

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
            if (player.vy < 0f) {
                player.isGrounded = true
                // A fall from more than about four blocks hurts.
                val fall = -player.vy
                if (fall > 14f) damagePlayer((fall - 14f) * 0.9f)
            }
            player.vy = 0f
        }
    }

    private fun isColliding(px: Float, py: Float, pz: Float): Boolean {
        val r = Player.RADIUS
        val minX = floorInt(px - r); val maxX = floorInt(px + r)
        val minY = floorInt(py); val maxY = floorInt(py + Player.HEIGHT)
        val minZ = floorInt(pz - r); val maxZ = floorInt(pz + r)
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (world.getBlock(x, y, z).isSolid) return true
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
        // Phone memory sets the real limit, not the slider: a phone that cannot
        // hold every chunk keeps the nearest ones only.
        val room = chunkBudget() - loadedChunks.size
        if (needed.size > room) {
            if (!budgetNoteDone) {
                budgetNoteDone = true
                CrashLog.note(context, T.t("Дальность ограничена памятью телефона: ") +
                    "${chunkBudget()} чанков, дальность $renderDistance")
            }
            while (needed.size > room.coerceAtLeast(1)) needed.removeAt(needed.size - 1)
        }
        // Keep the queue while it makes progress: clearing it every half second
        // stopped a far chunk from ever reaching the front.
        if (needed != buildQueue.toList()) {
            buildQueue.clear()
            buildQueue.addAll(needed)
        }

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
        if (!world.isChunkGenerated(key)) generateChunk(key)
        if (loadedChunks[key] == null) {
            releaseMeshes(key)
            loadedChunks[key] = chunkRenderer.buildChunkMeshes(key)
            refreshDrawOrder()
        }
    }

    // Delete the GL buffers of one chunk. Textures are shared and stay.
    private fun releaseMeshes(key: ChunkKey) {
        loadedChunks.remove(key)?.forEach { it.release() }
    }

    // Free every GL buffer. Called when the game screen closes.
    fun shutdown() {
        for (key in loadedChunks.keys.toList()) releaseMeshes(key)
        loadedChunks.clear()
        buildQueue.clear()
        dirtyChunks.clear()
        mobs.clear()
        drops.clear()
        drawOrder = emptyList()
        frameHit = null
        targetName = ""
        world.unloadAll()
        ready = false
    }

    // One tap of the place button.
    fun placeBlock() {
        val hit = frameHit ?: raycast() ?: return
        val sel = inventory.selectedType
        if (sel == BlockType.AIR) return
        // Creative mode builds without limits. Survival needs a block in the bag.
        if (!creative && blockCounts.get(sel.id) <= 0) return
        val place = hit.pos.add(hit.normal[0].toInt(), hit.normal[1].toInt(), hit.normal[2].toInt())
        // Never put a block inside the player: the player would be stuck.
        if (blockHitsPlayer(place)) return
        if (world.getBlock(place) != BlockType.AIR && world.getBlock(place) != BlockType.WATER) return
        // Flowers, tall grass and torches need solid ground under them.
        if (sel == BlockType.FLOWER || sel == BlockType.TALL_GRASS || sel == BlockType.TORCH) {
            if (!world.getBlock(place.x, place.y - 1, place.z).isSolid) return
        }
        world.setBlock(sel, place)
        if (sel == BlockType.TORCH) torches.add(place)
        if (!creative) blockCounts.decrementAndGet(sel.id)
        refreshInventory()
        placedCount++
        SoundManager.playPlace()
        rebuildAround(place)
    }

    // Break a block fully. The block falls out as an item to pick up.
    private fun removeBlock(pos: BlockPosition, type: BlockType) {
        world.setBlock(BlockType.AIR, pos)
        if (type == BlockType.TORCH) torches.remove(pos)
        // Find the first solid block below, so the item falls down to it.
        var below = pos.y - 1
        val lowest = maxOf(pos.y - 24, 0)
        while (below > lowest && !world.getBlock(pos.x, below, pos.z).isSolid) below--
        val restY = if (world.getBlock(pos.x, below, pos.z).isSolid) below + 0.65f
            else pos.y.toFloat()
        drops.add(ItemDrop(type, pos.x.toFloat(), pos.y.toFloat(), restY, pos.z.toFloat()))
        // A cap keeps many breaks in one spot cheap.
        while (drops.size > 128) drops.removeAt(0)
        brokenCount++
        SoundManager.playBreak(type)
        Vibrate.breakTick(context)
        rebuildAround(pos)
    }

    // Does the block cube touch the player body?
    private fun blockHitsPlayer(pos: BlockPosition): Boolean {
        val r = Player.RADIUS
        val pMinX = player.x - r; val pMaxX = player.x + r
        val pMinY = player.y; val pMaxY = player.y + Player.HEIGHT
        val pMinZ = player.z - r; val pMaxZ = player.z + r
        val bMinX = pos.x - 0.5f; val bMaxX = pos.x + 0.5f
        val bMinY = pos.y - 0.5f; val bMaxY = pos.y + 0.5f
        val bMinZ = pos.z - 0.5f; val bMaxZ = pos.z + 0.5f
        return pMaxX > bMinX && pMinX < bMaxX &&
                pMaxY > bMinY && pMinY < bMaxY &&
                pMaxZ > bMinZ && pMinZ < bMaxZ
    }

    private fun rebuildAround(pos: BlockPosition) {
        // Only mark the chunks: the rebuild runs later, one chunk per frame.
        // Player edits are never trimmed away, so no block change gets lost.
        // No list is built here: this runs on every placed and broken block.
        markDirty(world.chunkKey(pos))
        markDirty(world.chunkKey(pos.add(1, 0, 0)))
        markDirty(world.chunkKey(pos.add(-1, 0, 0)))
        markDirty(world.chunkKey(pos.add(0, 1, 0)))
        markDirty(world.chunkKey(pos.add(0, -1, 0)))
        markDirty(world.chunkKey(pos.add(0, 0, 1)))
        markDirty(world.chunkKey(pos.add(0, 0, -1)))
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
                refreshInventory()
            }
            surfaceView.post { done(ok) }
        }
    }

    fun itemCount(type: ItemType): Int = itemCounts.get(type.id)

    fun durabilityOf(type: ItemType): Int = itemDurability.get(type.id)

    // Take a tool in the hand, or put it away with null.
    fun selectTool(type: ItemType?) {
        heldTool = if (type != null && itemCounts.get(type.id) > 0) type else null
    }

    // Build a tool. A new tool starts with full durability.
    fun craftTool(recipe: ToolRecipe, done: (Boolean) -> Unit) {
        surfaceView.queueEvent {
            val blockOk = recipe.inputBlock?.let { blockCounts.get(it.id) >= recipe.inputCount } ?: true
            val itemOk = recipe.inputItem?.let { itemCounts.get(it.id) >= recipe.inputCount } ?: true
            val ok = blockOk && itemOk
            if (ok) {
                recipe.inputBlock?.let { blockCounts.addAndGet(it.id, -recipe.inputCount) }
                recipe.inputItem?.let { itemCounts.addAndGet(it.id, -recipe.inputCount) }
                itemCounts.addAndGet(recipe.output.id, 1)
                itemDurability.set(recipe.output.id, recipe.output.durability)
                // A new tool goes into the hand at once, so it is easy to find.
                if (heldTool == null) heldTool = recipe.output
                refreshInventory()
            }
            surfaceView.post { done(ok) }
        }
    }

    // The furnace: one ore in, one ingot out. No fuel is needed yet.
    fun smelt(recipe: SmeltRecipe, done: (Boolean) -> Unit) {
        surfaceView.queueEvent {
            val ok = blockCounts.get(recipe.input.id) >= recipe.inputCount
            if (ok) {
                blockCounts.addAndGet(recipe.input.id, -recipe.inputCount)
                recipe.outputBlock?.let { blockCounts.addAndGet(it.id, recipe.outputCount) }
                recipe.outputItem?.let { itemCounts.addAndGet(it.id, recipe.outputCount) }
                refreshInventory()
            }
            surfaceView.post { done(ok) }
        }
    }

    // Block under the crosshair, within the reach of the player hand.
    private fun raycast(): RayHit? {
        player.eyeInto(eyeBuf)
        player.forwardInto(fwdBuf)
        val cp = eyeBuf
        val dir = fwdBuf
        var px = floorInt(cp[0])
        var py = floorInt(cp[1])
        var pz = floorInt(cp[2])
        val sx = if (dir[0] > 0) 1 else -1
        val sy = if (dir[1] > 0) 1 else -1
        val sz = if (dir[2] > 0) 1 else -1
        val tdx = if (Math.abs(dir[0]) > 0.0001f) Math.abs(1f / dir[0]) else Float.POSITIVE_INFINITY
        val tdy = if (Math.abs(dir[1]) > 0.0001f) Math.abs(1f / dir[1]) else Float.POSITIVE_INFINITY
        val tdz = if (Math.abs(dir[2]) > 0.0001f) Math.abs(1f / dir[2]) else Float.POSITIVE_INFINITY
        var tmx = if (Math.abs(dir[0]) > 0.0001f) Math.abs((px - cp[0]) / dir[0]) else Float.POSITIVE_INFINITY
        var tmy = if (Math.abs(dir[1]) > 0.0001f) Math.abs((py - cp[1]) / dir[1]) else Float.POSITIVE_INFINITY
        var tmz = if (Math.abs(dir[2]) > 0.0001f) Math.abs((pz - cp[2]) / dir[2]) else Float.POSITIVE_INFINITY
        var nx = 0f; var ny = 1f; var nz = 0f

        for (i in 0 until 50) {
            val block = world.getBlock(px, py, pz)
            // A torch is soft, but the hand must still find it to break it.
            if (block.isSolid || block == BlockType.TORCH) {
                // The hand reaches only a few blocks: no building from far away.
                val dx = px + 0.5f - cp[0]
                val dy = py + 0.5f - cp[1]
                val dz = pz + 0.5f - cp[2]
                if (dx * dx + dy * dy + dz * dz > (Player.REACH + 0.9f) * (Player.REACH + 0.9f)) return null
                return RayHit(BlockPosition(px, py, pz), floatArrayOf(nx, ny, nz))
            }
            if (tmx < tmy && tmx < tmz) {
                px += sx; tmx += tdx
                nx = -sx.toFloat(); ny = 0f; nz = 0f
            } else if (tmy < tmz) {
                py += sy; tmy += tdy
                nx = 0f; ny = -sy.toFloat(); nz = 0f
            } else {
                pz += sz; tmz += tdz
                nx = 0f; ny = 0f; nz = -sz.toFloat()
            }
        }
        return null
    }

    data class RayHit(val pos: BlockPosition, val normal: FloatArray)

    // One save at a time: the autosave and the pause save may overlap.
    @Synchronized
    fun saveWorld() {
        val counts = IntArray(blockCounts.length()) { blockCounts.get(it) }
        val items = IntArray(itemCounts.length()) { itemCounts.get(it) }
        val durability = IntArray(itemDurability.length()) { itemDurability.get(it) }
        SaveManager.save(
            context, worldId, world, player, inventory.selectedType, seed, counts,
            day = if (::dayNight.isInitialized) dayNight.dayNumber else 1,
            placed = placedCount,
            broken = brokenCount,
            distance = distanceWalked,
            health = health,
            itemCounts = items,
            itemDurability = durability
        )
        lastSavedAt = System.currentTimeMillis()
    }

    private fun createProgram(vs: String, fs: String, reportError: Boolean = true): Int {
        val v = loadShader(GLES30.GL_VERTEX_SHADER, vs, reportError)
        val f = loadShader(GLES30.GL_FRAGMENT_SHADER, fs, reportError)
        if (v == 0 || f == 0) {
            if (v != 0) GLES30.glDeleteShader(v)
            if (f != 0) GLES30.glDeleteShader(f)
            return 0
        }
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, v)
        GLES30.glAttachShader(p, f)
        GLES30.glLinkProgram(p)
        GLES30.glDeleteShader(v)
        GLES30.glDeleteShader(f)
        val status = IntArray(1)
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val message = GLES30.glGetProgramInfoLog(p)
            if (reportError) setShaderError("Шейдер не собрался: $message")
            GLES30.glDeleteProgram(p)
            return 0
        }
        return p
    }

    private fun loadShader(type: Int, src: String, reportError: Boolean = true): Int {
        val sh = GLES30.glCreateShader(type)
        // #version must be the first text of the shader. Some phone drivers
        // reject an empty line before it, so the indent goes away.
        GLES30.glShaderSource(sh, src.trimIndent())
        GLES30.glCompileShader(sh)
        val status = IntArray(1)
        GLES30.glGetShaderiv(sh, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val stage = if (type == GLES30.GL_VERTEX_SHADER) T.t("вершинного") else T.t("фрагментного")
            val message = GLES30.glGetShaderInfoLog(sh)
            if (reportError) setShaderError("Ошибка $stage шейдера: $message")
            GLES30.glDeleteShader(sh)
            return 0
        }
        return sh
    }

    // Keep the error for the screen and write it to the log once, not at every try.
    private fun setShaderError(message: String) {
        val text = message.trim()
        shaderError = text
        if (text == lastShaderErrorNote) return
        lastShaderErrorNote = text
        Log.e("GameEngine", text)
        CrashLog.note(context, text)
    }

    // Floor for negative numbers too: toInt() would round toward zero.
    private fun floorInt(v: Float): Int = Math.floor(v.toDouble()).toInt()

    companion object {
        // Ten hearts, two points each.
        const val MAX_HEALTH = 20f

        const val POST_VERTEX_SHADER = """
            #version 300 es
            out vec2 vUV;
            void main() {
                vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
                vUV = p;
                gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
            }
        """

        const val POST_FRAGMENT_SHADER = """
            #version 300 es
            precision mediump float;
            in vec2 vUV;
            uniform sampler2D uTex;
            uniform sampler2D uTex2;
            uniform sampler2D uTex3;
            uniform int uMode;
            uniform float uThreshold;
            uniform vec2 uTexel;
            uniform float uStrength;
            uniform vec2 uSunUV;
            uniform float uRays;
            out vec4 outColor;
            // Color grading: contrast, saturation, warm highlights, cool shadows,
            // filmic tone curve and a soft dark edge.
            vec3 grade(vec3 c) {
                c *= 1.04;
                c = (c - 0.5) * 1.08 + 0.5;
                float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
                c = mix(vec3(l), c, 1.12);
                c += vec3(0.030, 0.012, -0.030) * smoothstep(0.35, 1.0, l);
                c += vec3(-0.012, 0.0, 0.018) * (1.0 - smoothstep(0.0, 0.45, l));
                // ACES filmic curve for a gentle highlight roll-off.
                c = clamp((c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14), 0.0, 1.0);
                float d = distance(vUV, vec2(0.5));
                c *= 1.0 - 0.18 * smoothstep(0.35, 0.85, d);
                return c;
            }
            void main() {
                if (uMode == 0) {
                    // Bright pass: warm and bright pixels only (flames, fire).
                    vec3 c = texture(uTex, vUV).rgb;
                    float warm = c.r - c.b;
                    float l = max(c.r, max(c.g, c.b));
                    float m = smoothstep(0.35, 0.65, warm) * smoothstep(uThreshold, uThreshold + 0.3, l);
                    outColor = vec4(c * m, 1.0);
                } else if (uMode == 1) {
                    // One direction of a 9-tap Gaussian blur.
                    vec3 sum = vec3(0.0);
                    float wsum = 0.0;
                    for (int i = -4; i <= 4; i++) {
                        float fi = float(i);
                        float w = exp(-fi * fi / 8.0);
                        sum += texture(uTex, vUV + uTexel * fi).rgb * w;
                        wsum += w;
                    }
                    outColor = vec4(sum / wsum, 1.0);
                } else if (uMode == 3) {
                    // Sun source: very bright pixels that are not blue sky.
                    vec3 c = texture(uTex, vUV).rgb;
                    float l = max(c.r, max(c.g, c.b));
                    float m = smoothstep(0.82, 0.95, l) * smoothstep(-0.02, 0.12, c.r - c.b);
                    outColor = vec4(c * m, 1.0);
                } else if (uMode == 4) {
                    // Volumetric light: march from each pixel toward the sun and
                    // add up what is in between, so light spills out of the sun.
                    const int STEPS = 32;
                    vec2 delta = (vUV - uSunUV) * (0.9 / float(STEPS));
                    vec2 uv = vUV;
                    vec3 sum = vec3(0.0);
                    float w = 1.0;
                    float wsum = 0.0;
                    for (int i = 0; i < STEPS; i++) {
                        sum += texture(uTex, clamp(uv, vec2(0.001), vec2(0.999))).rgb * w;
                        wsum += w;
                        w *= 0.96;
                        uv -= delta;
                    }
                    outColor = vec4(sum / wsum * uRays, 1.0);
                } else {
                    vec3 scene = texture(uTex, vUV).rgb;
                    vec3 bloom = texture(uTex2, vUV).rgb;
                    vec3 rays = texture(uTex3, vUV).rgb;
                    vec3 c = scene + bloom * uStrength + rays;
                    outColor = vec4(grade(c), 1.0);
                }
            }
        """

        const val VERTEX_SHADER = """
            #version 300 es
            layout(location=0) in vec3 aPos;
            layout(location=1) in vec3 aNorm;
            layout(location=2) in vec2 aUV;
            layout(location=3) in vec4 aInstColor;
            layout(location=4) in vec4 aInstPos;
            layout(location=5) in vec4 aInstParams;
            uniform mat4 uMVP;
            uniform mat4 uModel;
            uniform int uInstanced;
            out vec3 vNorm;
            out vec2 vUV;
            out float vDist;
            out vec3 vWorld;
            out vec3 vColor;
            void main() {
                vec4 world;
                if (uInstanced == 1) {
                    float c = cos(aInstParams.w);
                    float s = sin(aInstParams.w);
                    vec3 p = aPos * aInstParams.xyz;
                    vec3 rp = vec3(p.x * c + p.z * s, p.y, -p.x * s + p.z * c);
                    world = uModel * vec4(rp + aInstPos.xyz, 1.0);
                    vNorm = vec3(aNorm.x * c + aNorm.z * s, aNorm.y, -aNorm.x * s + aNorm.z * c);
                    vColor = aInstColor.rgb;
                } else {
                    world = uModel * vec4(aPos, 1.0);
                    vNorm = aNorm;
                    vColor = vec3(0.0);
                }
                gl_Position = uMVP * world;
                vUV = aUV;
                vDist = -(uMVP * world).z;
                vWorld = world.xyz;
            }
        """

        const val FRAGMENT_SHADER = """
            #version 300 es
            precision mediump float;
            in vec3 vNorm;
            in vec2 vUV;
            in float vDist;
            in vec3 vWorld;
            in vec3 vColor;
            uniform int uInstanced;
            uniform int uTorchCount;
            uniform vec3 uTorchPos[8];
            uniform float uTorchPower;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform float uAmbient;
            uniform float uRoughness;
            uniform float uMetalness;
            uniform float uEmissive;
            uniform vec3 uCamPos;
            uniform vec3 uFogColor;
            uniform float uFogStart;
            uniform float uFogEnd;
            uniform float uUnderwater;
            uniform float uTime;
            uniform float uWater;
            uniform float uCrack;
            uniform vec4 uColor;
            uniform int uReflectPass;
            uniform float uClipY;
            uniform int uReflect;
            uniform vec2 uResolution;
            uniform sampler2D uTex;
            uniform sampler2D uReflTex;
            out vec4 outColor;
            const float PI = 3.14159265;
            float distributionGGX(float NdotH, float a) {
                float a2 = a * a;
                float d = NdotH * NdotH * (a2 - 1.0) + 1.0;
                return a2 / max(PI * d * d, 0.00001);
            }
            float geometrySchlick(float NdotV, float k) {
                return NdotV / max(NdotV * (1.0 - k) + k, 0.00001);
            }
            float geometrySmith(float NdotV, float NdotL, float k) {
                return geometrySchlick(NdotV, k) * geometrySchlick(NdotL, k);
            }
            vec3 fresnelSchlick(float cosTheta, vec3 F0) {
                return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
            }
            // One light: Lambert diffuse plus Cook-Torrance specular for a PBR surface.
            vec3 pbrLight(vec3 N, vec3 V, vec3 L, vec3 radiance, vec3 base, float metal,
                          float a, float k, vec3 F0, float NdotV) {
                float NdotL = max(dot(N, L), 0.0);
                if (NdotL <= 0.0) return vec3(0.0);
                vec3 H = normalize(V + L);
                float NdotH = max(dot(N, H), 0.0);
                float HdotV = max(dot(H, V), 0.0);
                float D = distributionGGX(NdotH, a);
                float G = geometrySmith(NdotV, NdotL, k);
                vec3 F = fresnelSchlick(HdotV, F0);
                vec3 spec = D * G * F / max(4.0 * NdotV * NdotL, 0.001);
                vec3 kD = (vec3(1.0) - F) * (1.0 - metal);
                return (kD * base + spec) * radiance * NdotL;
            }
            void main() {
                // In the mirror pass only the part above the water surface is drawn.
                if (uReflectPass == 1 && vWorld.y < uClipY) discard;

                // Break cracks: dark lines over the block, no lighting.
                if (uCrack > 0.001) {
                    float a = texture(uTex, vUV).a * uCrack;
                    outColor = vec4(0.05, 0.05, 0.06, a);
                    return;
                }

                vec3 base;
                float alpha = 1.0;
                // "flat" is a reserved word in GLSL ES 3.0: the shader did not
                // compile with it, so the whole world stayed blue.
                bool plainColor = uInstanced == 1 || uColor.a > 0.0;
                if (uInstanced == 1) {
                    base = vColor;
                    alpha = 1.0;
                } else if (uColor.a > 0.0) {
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

                // PBR surface: roughness and metal come from the block type.
                vec3 N = normalize(vNorm);
                vec3 V = normalize(uCamPos - vWorld);
                float rough = clamp(uRoughness, 0.05, 1.0);
                float metal = clamp(uMetalness, 0.0, 1.0);
                vec3 albedo = base * (1.0 - metal);
                vec3 F0 = mix(vec3(0.04), base, metal);
                float a = rough * rough;
                float k = (rough + 1.0) * (rough + 1.0) / 8.0;
                float NdotV = max(dot(N, V), 0.001);

                // Ambient fill plus a soft sky reflection on smooth surfaces.
                vec3 lit = albedo * uAmbient;
                lit += F0 * uAmbient * (1.0 - rough) * 0.5;

                // Sun or moon as one directional light.
                vec3 sunDir = normalize(uLightDir);
                lit += pbrLight(N, V, sunDir, uLightColor, base, metal, a, k, F0, NdotV);
                lit = (lit - 0.5) * 1.1 + 0.5;

                // Warm light of the nearest torches. Eight at most.
                if (uTorchCount > 0) {
                    for (int i = 0; i < 8; i++) {
                        if (i >= uTorchCount) break;
                        vec3 toTorch = uTorchPos[i] - vWorld;
                        float d = length(toTorch);
                        float f = clamp(1.0 - d / 7.0, 0.0, 1.0);
                        if (f <= 0.0) continue;
                        float power = f * f * uTorchPower;
                        vec3 light = vec3(1.0, 0.72, 0.38) * power;
                        vec3 Lp = toTorch / max(d, 0.001);
                        lit += pbrLight(N, V, Lp, light, base, metal, a, k, F0, NdotV);
                        lit += albedo * light * 0.35;
                    }
                }

                // Emissive pixels (the flame of a torch) glow on their own.
                if (uEmissive > 0.001) {
                    float glow = smoothstep(0.55, 0.9, max(base.r, max(base.g, base.b)));
                    lit += base * uEmissive * glow * 2.2;
                }

                // Water shows the mirrored world: the reflection picture, wobbling
                // with the waves. Fresnel makes it stronger at low view angles.
                if (uReflect == 1) {
                    vec2 nUV = gl_FragCoord.xy / uResolution;
                    float wob = sin(uTime * 1.8 + vWorld.z * 1.1) * 0.004
                              + sin(uTime * 2.3 + vWorld.x * 0.7) * 0.003;
                    vec2 ruv = clamp(nUV + vec2(wob, wob * 0.6), vec2(0.002), vec2(0.998));
                    vec3 refl = texture(uReflTex, ruv).rgb;
                    float fres = pow(clamp(1.0 - NdotV, 0.0, 1.0), 3.0);
                    float k = mix(0.22, 0.72, fres);
                    lit = mix(lit, refl, k);
                }

                if (uUnderwater > 0.5) {
                    lit = mix(lit, vec3(0.1, 0.3, 0.6), 0.4);
                }

                float fog = clamp((vDist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
                outColor = vec4(mix(lit, uFogColor, fog), alpha);
            }
        """

    }
}
