package com.example.minecraftclone

import android.content.Context
import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay

class GameSurfaceView(context: Context) : GLSurfaceView(context) {

    // The EGL bit that marks a config for OpenGL ES 2 and newer.
    private companion object {
        const val EGL_OPENGL_ES2_BIT = 4
    }

    init {
        // Order matters: the context version and the config chooser must be set
        // before setRenderer starts the GL thread.
        setEGLContextClientVersion(3)
        setEGLConfigChooser(FallbackConfigChooser())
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
                    if (config != null) return config
                }
            }
            throw IllegalArgumentException("No EGL config for this phone")
        }
    }
}
