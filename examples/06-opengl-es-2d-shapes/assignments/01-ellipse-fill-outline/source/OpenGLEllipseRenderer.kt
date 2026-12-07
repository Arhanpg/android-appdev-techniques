package com.example.test

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class OpenGLEllipseRenderer : GLSurfaceView.Renderer {

    var semiAxisA = 0.45f
    var semiAxisB = 0.70f
    var segmentsCount = 72

    var fillColorRGBA = floatArrayOf(0.55f, 0.02f, 0.02f, 1.0f)   // Deep Red / Maroon
    var borderColorRGBA = floatArrayOf(0.0f, 0.85f, 0.0f, 1.0f)   // Bright Green
    var borderWidthPx = 6.0f

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        attribute vec4 aPosition;
        void main() {
            gl_Position = uMVPMatrix * aPosition;
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        uniform vec4 uColor;
        void main() {
            gl_FragColor = uColor;
        }
    """.trimIndent()

    private var program = 0
    private var positionHandle = 0
    private var colorHandle = 0
    private var mvpMatrixHandle = 0

    private val mvpMatrix = FloatArray(16)
    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)

    private lateinit var ellipseVertexBuffer: FloatBuffer
    private var isBufferDirty = true

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f) // Black background matching assignment screenshot

        val vertexShader = loadShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)

        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vertexShader)
            GLES20.glAttachShader(it, fragmentShader)
            GLES20.glLinkProgram(it)
        }

        rebuildEllipseBuffer()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / Math.max(1, height).toFloat()

        // Orthographic aspect ratio projection
        Matrix.orthoM(projectionMatrix, 0, -aspect, aspect, -1.0f, 1.0f, -1.0f, 1.0f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        if (isBufferDirty) {
            rebuildEllipseBuffer()
            isBufferDirty = false
        }

        GLES20.glUseProgram(program)

        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        mvpMatrixHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix")

        Matrix.setIdentityM(modelMatrix, 0)

        val tempMatrix = FloatArray(16)
        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, tempMatrix, 0)

        GLES20.glUniformMatrix4fv(mvpMatrixHandle, 1, false, mvpMatrix, 0)

        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, ellipseVertexBuffer)

        // --- STEP 1: Draw Interior Filled Ellipse using GL_TRIANGLE_FAN ---
        GLES20.glUniform4fv(colorHandle, 1, fillColorRGBA, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_FAN, 0, segmentsCount + 2)

        // --- STEP 2: Draw Line Border along Perimeter using GL_LINE_LOOP ---
        GLES20.glLineWidth(borderWidthPx)
        GLES20.glUniform4fv(colorHandle, 1, borderColorRGBA, 0)
        GLES20.glDrawArrays(GLES20.GL_LINE_LOOP, 1, segmentsCount)

        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    fun updateEllipseParams(a: Float, b: Float, segments: Int) {
        semiAxisA = a
        semiAxisB = b
        segmentsCount = segments.coerceAtLeast(12)
        isBufferDirty = true
    }

    private fun rebuildEllipseBuffer() {
        val totalVerts = segmentsCount + 2
        val coords = FloatArray(totalVerts * 3)

        // Center vertex
        coords[0] = 0f
        coords[1] = 0f
        coords[2] = 0f

        for (i in 0..segmentsCount) {
            val angle = (2.0 * Math.PI * i / segmentsCount).toFloat()
            val x = semiAxisA * cos(angle.toDouble()).toFloat()
            val y = semiAxisB * sin(angle.toDouble()).toFloat()

            val idx = (i + 1) * 3
            coords[idx] = x
            coords[idx + 1] = y
            coords[idx + 2] = 0f
        }

        ellipseVertexBuffer = ByteBuffer.allocateDirect(coords.size * 4).run {
            order(ByteOrder.nativeOrder())
            asFloatBuffer().apply {
                put(coords)
                position(0)
            }
        }
    }

    private fun loadShader(type: Int, shaderCode: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, shaderCode)
            GLES20.glCompileShader(shader)
        }
    }
}
