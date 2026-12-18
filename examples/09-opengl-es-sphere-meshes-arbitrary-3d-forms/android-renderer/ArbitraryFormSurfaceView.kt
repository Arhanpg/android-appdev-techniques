package com.example.graphics.sphere

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.MotionEvent

/**
 * Minimal interactive host for ArbitraryFormRenderer.
 * Touch deltas are forwarded to the renderer on the GL thread.
 */
class ArbitraryFormSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    val renderer = ArbitraryFormRenderer()
    private var previousX = 0f
    private var previousY = 0f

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
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                performClick()
                previousX = event.x
                previousY = event.y
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val deltaX = event.x - previousX
                val deltaY = event.y - previousY
                previousX = event.x
                previousY = event.y

                queueEvent {
                    renderer.rotationY = (renderer.rotationY + deltaX * 0.5f) % 360f
                    renderer.rotationX = (renderer.rotationX + deltaY * 0.5f) % 360f
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    fun setAutoRotate(enabled: Boolean) {
        queueEvent { renderer.autoRotate = enabled }
    }

    fun resetView() {
        queueEvent {
            renderer.rotationX = 18f
            renderer.rotationY = -22f
            renderer.rotationZ = 0f
            renderer.scaleFactor = 1f
            renderer.autoRotate = false
        }
    }
}
