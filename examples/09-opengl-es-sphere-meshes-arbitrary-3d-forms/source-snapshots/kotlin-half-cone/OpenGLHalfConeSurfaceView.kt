package com.example.test

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.MotionEvent

/** Exact GLSurfaceView wrapper snapshot from Test2(3).zip. */
class OpenGLHalfConeSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    val renderer = OpenGLHalfConeRenderer()
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                performClick()
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                renderer.rotY = (renderer.rotY + dx * 0.5f) % 360f
                renderer.rotX = (renderer.rotX + dy * 0.5f) % 360f
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    fun setAutoRotate(enabled: Boolean) {
        renderer.isAutoRotating = enabled
    }

    fun resetAssignmentRotations() {
        renderer.resetAssignmentRotations()
    }
}
