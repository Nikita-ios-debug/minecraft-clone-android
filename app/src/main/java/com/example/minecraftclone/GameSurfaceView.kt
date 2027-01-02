package com.example.minecraftclone

import android.content.Context
import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay

class GameSurfaceView(context: Context) : GLSurfaceView(context) {

    // The EGL bit that marks a config for OpenGL ES 2 and newer.
    companion object {
        const val EGL_OPENGL_ES2_BIT = 4
        // The config that was chosen, for errors.log.
        @Volatile
        var chosenConfigInfo = T.t("не выбран")
    }

    init {
        // Order matters: the context version and the config chooser must be set
        // before setRenderer starts the GL thread.
        setEGLContextClientVersion(3)
        setEGLConfigChooser(FallbackConfigChooser())
        // The default render mode draws without a frame cap, so the screen
        // refresh rate is the only limit. See FrameRate.
        preserveEGLContextOnPause = true
    }

    // Some phones have no RGBA8888 config with a 24 bit depth buffer. A missing
    // config used to stop the GL thread and leave a black screen, so try
    // simpler configs before giving up.
    private class FallbackConfigChooser : EGLConfigChooser {
        private val specs = arrayOf(
            intArrayOf(
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 24,
                EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT, EGL10.EGL_NONE
            ),
            intArrayOf(
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT, EGL10.EGL_NONE
            ),
            intArrayOf(
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT, EGL10.EGL_NONE
            )
        )

        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            for (spec in specs) {
                val count = IntArray(1)
                val found = egl.eglChooseConfig(display, spec, null, 0, count)
                if (!found || count[0] <= 0) continue
                val configs = arrayOfNulls<EGLConfig>(count[0])
                if (!egl.eglChooseConfig(display, spec, configs, count[0], count)) continue
                for (config in configs) {
                    if (config != null) {
                        chosenConfigInfo = describe(egl, display, config, spec)
                        return config
                    }
                }
            }
            chosenConfigInfo = T.t("нет подходящего EGL-конфига")
            throw IllegalArgumentException("No EGL config for this phone")
        }

        private fun describe(egl: EGL10, display: EGLDisplay, config: EGLConfig, spec: IntArray): String {
            fun size(attr: Int): Int {
                val value = IntArray(1)
                return if (egl.eglGetConfigAttrib(display, config, attr, value)) value[0] else -1
            }
            val r = size(EGL10.EGL_RED_SIZE)
            val g = size(EGL10.EGL_GREEN_SIZE)
            val b = size(EGL10.EGL_BLUE_SIZE)
            val a = size(EGL10.EGL_ALPHA_SIZE)
            val d = size(EGL10.EGL_DEPTH_SIZE)
            val s = size(EGL10.EGL_STENCIL_SIZE)
            val depth = spec.getOrNull(9) ?: 0
            return "RGBA $r/$g/$b/$a, глубина $d, трафарет $s (запрос: глубина $depth)"
        }
    }
}
