package com.example.test

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.MotionEvent
import java.util.Timer
import java.util.TimerTask

class OpenGLImperialLogoSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    val renderer = OpenGLImperialLogoRenderer()
    var rotationSpeed = 1.0f

    private var timer: Timer? = null
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    init {
        setEGLContextClientVersion(2) // OpenGL ES 2.0
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY

        startRotationTimer()
    }

    fun startRotationTimer() {
        stopRotationTimer()
        timer = Timer()
        val task = object : TimerTask() {
            override fun run() {
                if (renderer.isAutoRotating) {
                    renderer.rotY = (renderer.rotY + 0.8f * rotationSpeed) % 360f
                    requestRender() // update the view
                }
            }
        }
        timer?.schedule(task, 100, 30) // ~33 FPS rotation loop
    }

    fun stopRotationTimer() {
        timer?.cancel()
        timer = null
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopRotationTimer()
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

    fun setAutoRotate(enabled: Boolean) {
        renderer.isAutoRotating = enabled
    }

    fun resetLogoRotations() {
        renderer.resetLogoRotations()
    }
}
