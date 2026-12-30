package com.example.minecraftclone

import android.content.Context
import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

// Sun and clouds of the sky.
// Low and medium: flat clouds and a plain sun disc.
// High: cloud blocks with thickness, light and shadow (volume look), sun with glow.
// Ultra: two cloud layers of 3D blocks and the widest sun glow.
class SkyRenderer(private val context: Context) {

    private var program = 0
    private var uMVP = 0
    private var uShift = 0
    private var uCam = 0
    private var uLightDir = 0
    private var uLitColor = 0
    private var uShadeColor = 0
    private var uFade = 0
    private var uColor = 0
    private var uRadial = 0
    private var uAlpha = 0
    private var uError = false

    private var cloudVbo = 0
    private var sunVbo = 0
    private var cloudVertices = 0
    private var cloudBuilt = false

    // What the built cloud mesh belongs to.
    private var builtQuality = -1
    private var builtCx = Int.MIN_VALUE
    private var builtCz = Int.MIN_VALUE
    private var builtOffX = Int.MIN_VALUE
    private var builtOffZ = Int.MIN_VALUE
    private var builtRadius = -1

    private val builder = MeshBuilder()
    private val sunData = FloatArray(6 * 8)
    // One direct buffer and one set of corners for every sun layer:
    // no new objects every frame.
    private val sunBuffer = ByteBuffer.allocateDirect(sunData.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val sunCornerX = floatArrayOf(-1f, 1f, 1f, -1f)
    private val sunCornerY = floatArrayOf(-1f, -1f, 1f, 1f)
    private val sunOrder = intArrayOf(0, 1, 2, 0, 2, 3)

    // One layer of the sun: scale of the disc half size, r, g, b, alpha,
    // inner radius and falloff power. Each quality level adds a softer layer.
    private val sunDisc = floatArrayOf(1.0f, 1.00f, 0.97f, 0.82f, 1.0f, 0.86f, 1.0f)
    private val sunGlow = floatArrayOf(2.2f, 1.00f, 0.88f, 0.60f, 0.42f, 0.0f, 2.0f)
    private val sunHalo = floatArrayOf(4.4f, 1.00f, 0.80f, 0.50f, 0.20f, 0.0f, 3.0f)
    private val sunWide = floatArrayOf(8.0f, 1.00f, 0.78f, 0.45f, 0.10f, 0.0f, 4.0f)
    private val layersLow = arrayOf(sunDisc)
    private val layersMedium = arrayOf(sunGlow, sunDisc)
    private val layersHigh = arrayOf(sunHalo, sunGlow, sunDisc)
    private val layersUltra = arrayOf(sunWide, sunHalo, sunGlow, sunDisc)

    fun onSurfaceCreated() {
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (program == 0) return
        uMVP = GLES30.glGetUniformLocation(program, "uMVP")
        uShift = GLES30.glGetUniformLocation(program, "uShift")
        uCam = GLES30.glGetUniformLocation(program, "uCam")
        uLightDir = GLES30.glGetUniformLocation(program, "uLightDir")
        uLitColor = GLES30.glGetUniformLocation(program, "uLitColor")
        uShadeColor = GLES30.glGetUniformLocation(program, "uShadeColor")
        uFade = GLES30.glGetUniformLocation(program, "uFade")
        uColor = GLES30.glGetUniformLocation(program, "uColor")
        uRadial = GLES30.glGetUniformLocation(program, "uRadial")
        uAlpha = GLES30.glGetUniformLocation(program, "uAlpha")

        val ids = IntArray(2)
        GLES30.glGenBuffers(2, ids, 0)
        cloudVbo = ids[0]
        sunVbo = ids[1]
        cloudVertices = 0
        cloudBuilt = false
        builtQuality = -1
        builtRadius = -1
    }

    // Draws the sun and the clouds. Call it after the world uniforms are set and
    // before the terrain, then select the world program again.
    fun draw(
        mvp: FloatArray,
        eye: FloatArray,
        fwd: FloatArray,
        sunDir: FloatArray,
        day: Float,
        rain: Float,
        quality: Int,
        far: Float,
        time: Float
    ) {
        if (program == 0) return
        GLES30.glUseProgram(program)
        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvp, 0)
        GLES30.glUniform3f(uCam, eye[0], eye[1], eye[2])

        val len = sqrt(sunDir[0] * sunDir[0] + sunDir[1] * sunDir[1] + sunDir[2] * sunDir[2])
            .coerceAtLeast(0.001f)
        val lx = sunDir[0] / len
        val ly = sunDir[1] / len
        val lz = sunDir[2] / len
        GLES30.glUniform3f(uLightDir, lx, ly, lz)

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        drawSun(eye, fwd, lx, ly, lz, day, rain, quality, far)
        drawClouds(eye, day, rain, quality, far, time)

        // The world needs its depth writes back.
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawSun(
        eye: FloatArray, fwd: FloatArray,
        lx: Float, ly: Float, lz: Float,
        day: Float, rain: Float, quality: Int, far: Float
    ) {
        // The sun fades into the night and behind the rain.
        val vis = ((day - 0.02f) / 0.28f).coerceIn(0f, 1f) * (1f - 0.75f * rain)
        if (vis <= 0.01f) return

        // Billboards: right = forward x up, up = right x forward.
        val fx = fwd[0]
        val fy = fwd[1]
        val fz = fwd[2]
        var rx = -fz
        var rz = fx
        val rl = sqrt(rx * rx + rz * rz)
        if (rl < 0.001f) {
            rx = 1f
            rz = 0f
        } else {
            rx /= rl
            rz /= rl
        }
        val ux = -rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy

        val dist = (far * 0.8f).coerceAtLeast(16f)
        val cx = eye[0] + lx * dist
        val cy = eye[1] + ly * dist
        val cz = eye[2] + lz * dist
        // Half size of the disc, in world units at the sun distance.
        val unit = dist * 0.045f

        val layers = when (quality) {
            0 -> layersLow
            1 -> layersMedium
            2 -> layersHigh
            else -> layersUltra
        }

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUniform3f(uShift, 0f, 0f, 0f)
        GLES30.glUniform4f(uColor, 0f, 0f, 0f, 0f)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, sunVbo)
        bindAttribs()

        for (layer in layers) {
            val scale = layer[0]
            val half = unit * scale
            // Corner offsets: (-right -up), (+right -up), (+right +up), (-right +up).
            for (k in 0 until 6) {
                val corner = sunOrder[k]
                val cxr = sunCornerX[corner]
                val cyr = sunCornerY[corner]
                val dx = rx * cxr * half + ux * cyr * half
                val dy = uy * cyr * half
                val dz = rz * cxr * half + uz * cyr * half
                val o = k * 8
                sunData[o] = cx + dx
                sunData[o + 1] = cy + dy
                sunData[o + 2] = cz + dz
                sunData[o + 3] = 0f
                sunData[o + 4] = 1f
                sunData[o + 5] = 0f
                sunData[o + 6] = (cxr + 1f) * 0.5f
                sunData[o + 7] = (cyr + 1f) * 0.5f
            }
            sunBuffer.put(sunData).position(0)
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, sunData.size * 4, sunBuffer,
                GLES30.GL_DYNAMIC_DRAW)
            GLES30.glUniform4f(uColor, layer[1], layer[2], layer[3], layer[4])
            GLES30.glUniform4f(uRadial, layer[5], layer[6], 1f, 0f)
            GLES30.glUniform1f(uAlpha, vis)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        }
        GLES30.glUniform4f(uRadial, 0f, 0f, 0f, 0f)
    }

    private fun drawClouds(
        eye: FloatArray,
        day: Float, rain: Float, quality: Int, far: Float, time: Float
    ) {
        val cell = 12f
        // Wind: the cloud layer drifts, always the same way.
        val totX = time * 2.0f
        val totZ = time * 0.8f
        val offX = floor(totX / cell).toInt()
        val offZ = floor(totZ / cell).toInt()
        val shiftX = totX - offX * cell
        val shiftZ = totZ - offZ * cell

        val fadeEnd = far * 0.95f
        val fadeStart = far * 0.40f
        val cx = floor(eye[0] / cell).toInt()
        val cz = floor(eye[2] / cell).toInt()
        val radius = ceil(fadeEnd / cell).toInt() + 1

        if (cloudVbo == 0 || !cloudBuilt || builtQuality != quality || builtRadius != radius ||
            abs(cx - builtCx) >= 2 || abs(cz - builtCz) >= 2 ||
            builtOffX != offX || builtOffZ != offZ) {
            buildClouds(cx, cz, radius, offX, offZ, quality)
            builtQuality = quality
            builtRadius = radius
            builtCx = cx
            builtCz = cz
            builtOffX = offX
            builtOffZ = offZ
        }
        if (cloudVertices == 0) return

        // The clouds follow the day: white at noon, dark blue-grey at night.
        val bright = (0.32f + 0.68f * day) * (1f - 0.35f * rain)
        GLES30.glUniform3f(uShift, shiftX, 0f, shiftZ)
        GLES30.glUniform3f(uLitColor, 0.98f * bright, 0.97f * bright, 0.95f * bright)
        GLES30.glUniform3f(uShadeColor, 0.62f * bright, 0.68f * bright, 0.80f * bright)
        GLES30.glUniform2f(uFade, fadeStart, fadeEnd)
        GLES30.glUniform4f(uColor, 0f, 0f, 0f, 0f)
        GLES30.glUniform4f(uRadial, 0f, 0f, 0f, 0f)
        GLES30.glUniform1f(uAlpha, if (quality >= 2) 0.90f else 0.80f)

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, cloudVbo)
        bindAttribs()
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, cloudVertices)
    }

    private fun bindAttribs() {
        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24)
    }

    // Cloud blocks around the player. A cell is a cloud when the smooth noise
    // under it is high enough, so the clouds form wide raised groups.
    private fun cover(gx: Int, gz: Int, quality: Int, deck: Int): Boolean {
        val scale = if (deck == 0) 5f else 3.5f
        val ox = if (deck == 0) 13.7f else 41.2f
        val oz = if (deck == 0) 7.3f else 29.8f
        var n = noise(gx / scale + ox, gz / scale + oz)
        if (quality >= 3 && deck == 0) {
            n = 0.75f * n + 0.25f * noise(gx / 1.8f + 3.1f, gz / 1.8f + 9.4f)
        }
        return n > if (deck == 0) 0.57f else 0.60f
    }

    private fun buildClouds(cx: Int, cz: Int, radius: Int, offX: Int, offZ: Int, quality: Int) {
        builder.reset()
        val volumetric = quality >= 2
        val cell = 12f
        val decks = if (quality >= 3) 2 else 1
        val thick = if (quality >= 3) 7f else 6f
        for (deck in 0 until decks) {
            val baseY = if (deck == 0) 74f else 88f
            val t = if (volumetric) thick else 0f
            for (gx in (cx - radius)..(cx + radius)) {
                val x0 = gx * cell
                val x1 = x0 + cell
                for (gz in (cz - radius)..(cz + radius)) {
                    if (!cover(gx + offX, gz + offZ, quality, deck)) continue
                    val z0 = gz * cell
                    val z1 = z0 + cell
                    val top = baseY + t
                    // Top face, lit from above.
                    builder.quad(x0, top, z1, x1, top, z1, x1, top, z0, x0, top, z0, 0f, 1f, 0f)
                    if (!volumetric) continue
                    // Sides only where the neighbour cell is empty: no hidden faces.
                    if (!cover(gx + 1 + offX, gz + offZ, quality, deck)) {
                        builder.quad(x1, baseY, z1, x1, baseY, z0, x1, top, z0, x1, top, z1, 1f, 0f, 0f)
                    }
                    if (!cover(gx - 1 + offX, gz + offZ, quality, deck)) {
                        builder.quad(x0, baseY, z0, x0, baseY, z1, x0, top, z1, x0, top, z0, -1f, 0f, 0f)
                    }
                    if (!cover(gx + offX, gz + 1 + offZ, quality, deck)) {
                        builder.quad(x0, baseY, z1, x1, baseY, z1, x1, top, z1, x0, top, z1, 0f, 0f, 1f)
                    }
                    if (!cover(gx + offX, gz - 1 + offZ, quality, deck)) {
                        builder.quad(x1, baseY, z0, x0, baseY, z0, x0, top, z0, x1, top, z0, 0f, 0f, -1f)
                    }
                }
            }
        }
        cloudVertices = builder.size / 8
        if (cloudVertices == 0) {
            cloudBuilt = true
            return
        }
        val buf = ByteBuffer.allocateDirect(builder.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(builder.data, 0, builder.size).position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, cloudVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, builder.size * 4, buf,
            GLES30.GL_DYNAMIC_DRAW)
        cloudBuilt = true
    }

    // Smooth 0 .. 1 noise on a whole number grid: the same place gives the same value.
    private fun hash(x: Int, z: Int): Float {
        var h = x * 374761393 + z * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0x7fffffff).toFloat() / 2147483647f
    }

    private fun noise(x: Float, z: Float): Float {
        val ix = floor(x).toInt()
        val iz = floor(z).toInt()
        val fx = x - ix
        val fz = z - iz
        val sx = fx * fx * (3f - 2f * fx)
        val sz = fz * fz * (3f - 2f * fz)
        val a = hash(ix, iz)
        val b = hash(ix + 1, iz)
        val c = hash(ix, iz + 1)
        val d = hash(ix + 1, iz + 1)
        val top = a + (b - a) * sx
        val bot = c + (d - c) * sx
        return top + (bot - top) * sz
    }

    private fun createProgram(vs: String, fs: String): Int {
        val v = compile(GLES30.GL_VERTEX_SHADER, vs, T.t("вершинный"))
        val f = compile(GLES30.GL_FRAGMENT_SHADER, fs, T.t("фрагментный"))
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
            val log = GLES30.glGetProgramInfoLog(p).trim()
            GLES30.glDeleteProgram(p)
            note("Небо: шейдер не слинковался: $log")
            return 0
        }
        return p
    }

    private fun compile(type: Int, src: String, stage: String): Int {
        val sh = GLES30.glCreateShader(type)
        GLES30.glShaderSource(sh, src.trimIndent())
        GLES30.glCompileShader(sh)
        val status = IntArray(1)
        GLES30.glGetShaderiv(sh, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(sh).trim()
            GLES30.glDeleteShader(sh)
            note("Небо: $stage шейдер не собрался: $log")
            return 0
        }
        return sh
    }

    // One line to errors.log, only once for the same text.
    private fun note(text: String) {
        if (uError) return
        uError = true
        CrashLog.note(context, text)
    }

    // Growable list of vertices: 3 position, 3 normal, 2 uv floats each.
    private class MeshBuilder {
        var data = FloatArray(8 * 512)
        var size = 0

        fun reset() {
            size = 0
        }

        private fun vert(
            x: Float, y: Float, z: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            if (size + 8 > data.size) data = data.copyOf(data.size * 2)
            data[size++] = x
            data[size++] = y
            data[size++] = z
            data[size++] = nx
            data[size++] = ny
            data[size++] = nz
            data[size++] = 0f
            data[size++] = 0f
        }

        // Corners in counter clockwise order, seen from the normal side.
        fun quad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            vert(ax, ay, az, nx, ny, nz)
            vert(bx, by, bz, nx, ny, nz)
            vert(cx, cy, cz, nx, ny, nz)
            vert(ax, ay, az, nx, ny, nz)
            vert(cx, cy, cz, nx, ny, nz)
            vert(dx, dy, dz, nx, ny, nz)
        }
    }

    private companion object {
        const val VERTEX_SHADER = """
            #version 300 es
            layout(location=0) in vec3 aPos;
            layout(location=1) in vec3 aNormal;
            layout(location=2) in vec2 aUV;
            uniform mat4 uMVP;
            uniform vec3 uShift;
            out vec3 vPos;
            out vec3 vNormal;
            out vec2 vUV;
            void main() {
                vec3 p = aPos + uShift;
                vPos = p;
                vNormal = aNormal;
                vUV = aUV;
                gl_Position = uMVP * vec4(p, 1.0);
            }
        """

        const val FRAGMENT_SHADER = """
            #version 300 es
            precision mediump float;
            in vec3 vPos;
            in vec3 vNormal;
            in vec2 vUV;
            uniform vec3 uCam;
            uniform vec3 uLightDir;
            uniform vec3 uLitColor;
            uniform vec3 uShadeColor;
            uniform vec2 uFade;
            uniform vec4 uColor;
            uniform vec4 uRadial;
            uniform float uAlpha;
            out vec4 outColor;
            void main() {
                if (uRadial.z > 0.5) {
                    // Sun layer: round falloff from the middle of the quad.
                    float r = length(vUV * 2.0 - 1.0);
                    float edge = 1.0 - smoothstep(uRadial.x, 1.0, r);
                    float a = pow(edge, uRadial.y) * uColor.a * uAlpha;
                    if (a < 0.003) discard;
                    outColor = vec4(uColor.rgb, a);
                    return;
                }
                // Cloud face: sun light from above, dark under side and far fog.
                vec3 n = normalize(vNormal);
                float l = max(dot(n, normalize(uLightDir)), 0.0);
                if (!gl_FrontFacing) l *= 0.35;
                vec3 c = mix(uShadeColor, uLitColor, l);
                float dist = distance(vPos, uCam);
                float fade = 1.0 - clamp((dist - uFade.x) / max(uFade.y - uFade.x, 0.001), 0.0, 1.0);
                float a = uAlpha * fade;
                if (a < 0.01) discard;
                outColor = vec4(c, a);
            }
        """
    }
}
