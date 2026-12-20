package com.example.test

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.MotionEvent
import java.util.Timer
import java.util.TimerTask

class OpenGLVRCampusSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    val renderer = OpenGLVRCampusRenderer(context)
    private var animationTimer: Timer? = null
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    init {
        setEGLContextClientVersion(2) // OpenGL ES 2.0
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    // Steps 6e & 8: Timer to spin the red sphere around Y-axis and animate the wandering avatar
    fun startAnimationTimer() {
        stopAnimationTimer()
        animationTimer = Timer("VRCampusAnimationTimer", true).apply {
            schedule(object : TimerTask() {
                override fun run() {
                    renderer.stepAnimationTimers()
                }
            }, 50L, 33L) // ~30 FPS animation update
        }
    }

    fun stopAnimationTimer() {
        animationTimer?.cancel()
        animationTimer = null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAnimationTimer()
    }

    override fun onDetachedFromWindow() {
        stopAnimationTimer()
        super.onDetachedFromWindow()
    }

    override fun onResume() {
        super.onResume()
        startAnimationTimer()
    }

    override fun onPause() {
        stopAnimationTimer()
        super.onPause()
    }

    // Step 4e: Function to rotate scene from sensor angles
    fun sensorRotates(xangle: Float, yangle: Float, zangle: Float) {
        if (renderer.isSensorEnabled) {
            renderer.setYAngle(-yangle)
            renderer.setXAngle(xangle)
            renderer.setZAngle(zangle)
        }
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

                renderer.rotY = (renderer.rotY + dx * 0.4f) % 360f
                renderer.rotX = (renderer.rotX + dy * 0.4f) % 360f

                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    fun setSensorEnabled(enabled: Boolean) {
        renderer.isSensorEnabled = enabled
    }

    fun setAnimationRunning(running: Boolean) {
        renderer.isAnimationRunning = running
    }

    fun resetView() {
        renderer.resetView()
    }
}
