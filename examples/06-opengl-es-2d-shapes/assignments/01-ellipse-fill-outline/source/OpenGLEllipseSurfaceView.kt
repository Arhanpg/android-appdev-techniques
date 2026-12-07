package com.example.test

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet

class OpenGLEllipseSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    val renderer = OpenGLEllipseRenderer()

    init {
        setEGLContextClientVersion(2) // OpenGL ES 2.0
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun updateEllipseDimensions(a: Float, b: Float, segments: Int) {
        renderer.updateEllipseParams(a, b, segments)
    }

    fun setFillColorRGBA(r: Float, g: Float, b: Float, a: Float = 1.0f) {
        renderer.fillColorRGBA[0] = r
        renderer.fillColorRGBA[1] = g
        renderer.fillColorRGBA[2] = b
        renderer.fillColorRGBA[3] = a
    }

    fun setBorderColorRGBA(r: Float, g: Float, b: Float, a: Float = 1.0f) {
        renderer.borderColorRGBA[0] = r
        renderer.borderColorRGBA[1] = g
        renderer.borderColorRGBA[2] = b
        renderer.borderColorRGBA[3] = a
    }

    fun setBorderWidth(widthPx: Float) {
        renderer.borderWidthPx = widthPx
    }
}
