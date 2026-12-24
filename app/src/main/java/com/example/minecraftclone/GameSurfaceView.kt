package com.example.minecraftclone

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent

class GameSurfaceView(context: Context) : GLSurfaceView(context) {
    var engine: GameEngine? = null
    private var lastX = 0f
    private var lastY = 0f
    private var pointerId = -1

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pointerId = event.getPointerId(0)
                lastX = event.x
                lastY = event.y
            }
            MotionEvent.ACTION_MOVE -> {
                val idx = event.findPointerIndex(pointerId)
                if (idx >= 0) {
                    val dx = event.getX(idx) - lastX
                    val dy = event.getY(idx) - lastY
                    lastX = event.getX(idx)
                    lastY = event.getY(idx)
                    engine?.player?.rotate(dx * 0.005f, dy * 0.005f)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                pointerId = -1
            }
        }
        return true
    }
}
