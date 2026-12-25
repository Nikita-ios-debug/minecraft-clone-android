package com.example.minecraftclone

import android.content.Context
import android.opengl.GLSurfaceView

class GameSurfaceView(context: Context) : GLSurfaceView(context) {
    var engine: GameEngine? = null
}