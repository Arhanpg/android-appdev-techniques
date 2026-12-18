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

class OpenGLPentagonPrismRenderer : GLSurfaceView.Renderer {

    var rotX = 0f
    var rotY = 30f // Initial 30° Y-axis assignment rotation
    var rotZ = 30f // Initial 30° Z-axis assignment rotation
    var scaleFactor = 0.85f
    var isAutoRotating = false

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        attribute vec4 aPosition;
        attribute vec4 aColor;
        varying vec4 vColor;
        void main() {
            gl_Position = uMVPMatrix * aPosition;
            vColor = aColor;
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec4 vColor;
        void main() {
            gl_FragColor = vColor;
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

    // Buffers for 7 distinct faces
    private lateinit var frontPentagonVertexBuffer: FloatBuffer
    private lateinit var frontPentagonColorBuffer: FloatBuffer
    private lateinit var backPentagonVertexBuffer: FloatBuffer
    private lateinit var backPentagonColorBuffer: FloatBuffer
    private val sideFaceVertexBuffers = mutableListOf<FloatBuffer>()
    private val sideFaceColorBuffers = mutableListOf<FloatBuffer>()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        val vertexShader = loadShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)

        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vertexShader)
            GLES20.glAttachShader(it, fragmentShader)
            GLES20.glLinkProgram(it)
        }

        buildPentagonPrismBuffers()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / Math.max(1, height).toFloat()

        // The current implementation uses an orthographic projection.
        Matrix.orthoM(projectionMatrix, 0, -aspect * 1.5f, aspect * 1.5f, -1.5f, 1.5f, -10f, 10f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0f, 3f, 0f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        if (isAutoRotating) {
            rotY = (rotY + 1.2f) % 360f
        }

        GLES20.glUseProgram(program)

        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        colorHandle = GLES20.glGetAttribLocation(program, "aColor")
        mvpMatrixHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix")

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, scaleFactor, scaleFactor, scaleFactor)

        val tempMatrix = FloatArray(16)
        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, tempMatrix, 0)

        GLES20.glUniformMatrix4fv(mvpMatrixHandle, 1, false, mvpMatrix, 0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glEnableVertexAttribArray(colorHandle)

        // Front pentagonal cap (blue)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, frontPentagonVertexBuffer)
        GLES20.glVertexAttribPointer(colorHandle, 4, GLES20.GL_FLOAT, false, 16, frontPentagonColorBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_FAN, 0, 7)

        // Back pentagonal cap (red)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, backPentagonVertexBuffer)
        GLES20.glVertexAttribPointer(colorHandle, 4, GLES20.GL_FLOAT, false, 16, backPentagonColorBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_FAN, 0, 7)

        // Five rectangular side faces
        for (i in 0 until 5) {
            GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, sideFaceVertexBuffers[i])
            GLES20.glVertexAttribPointer(colorHandle, 4, GLES20.GL_FLOAT, false, 16, sideFaceColorBuffers[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(colorHandle)
    }

    private fun buildPentagonPrismBuffers() {
        val r = 0.8506508f
        val zFront = 0.5f
        val zBack = -0.5f

        val frontVerts = Array(5) { i ->
            val angle = (2.0 * Math.PI * i / 5.0 + Math.PI / 2.0).toFloat()
            floatArrayOf(r * cos(angle.toDouble()).toFloat(), r * sin(angle.toDouble()).toFloat(), zFront)
        }

        val backVerts = Array(5) { i ->
            val angle = (2.0 * Math.PI * i / 5.0 + Math.PI / 2.0).toFloat()
            floatArrayOf(r * cos(angle.toDouble()).toFloat(), r * sin(angle.toDouble()).toFloat(), zBack)
        }

        val frontCoords = FloatArray(7 * 3)
        frontCoords[0] = 0f; frontCoords[1] = 0f; frontCoords[2] = zFront
        for (i in 0..5) {
            val v = frontVerts[i % 5]
            val idx = (i + 1) * 3
            frontCoords[idx] = v[0]; frontCoords[idx + 1] = v[1]; frontCoords[idx + 2] = v[2]
        }
        val blueColor = floatArrayOf(0.0f, 0.4f, 1.0f, 1.0f)
        frontPentagonVertexBuffer = createFloatBuffer(frontCoords)
        frontPentagonColorBuffer = createUniformColorBuffer(7, blueColor)

        val backCoords = FloatArray(7 * 3)
        backCoords[0] = 0f; backCoords[1] = 0f; backCoords[2] = zBack
        for (i in 0..5) {
            val v = backVerts[5 - (i % 5) - 1]
            val idx = (i + 1) * 3
            backCoords[idx] = v[0]; backCoords[idx + 1] = v[1]; backCoords[idx + 2] = v[2]
        }
        val redColor = floatArrayOf(1.0f, 0.0f, 0.0f, 1.0f)
        backPentagonVertexBuffer = createFloatBuffer(backCoords)
        backPentagonColorBuffer = createUniformColorBuffer(7, redColor)

        val sideColors = arrayOf(
            floatArrayOf(0.0f, 0.85f, 0.0f, 1.0f),
            floatArrayOf(1.0f, 0.90f, 0.0f, 1.0f),
            floatArrayOf(1.0f, 0.0f, 1.0f, 1.0f),
            floatArrayOf(0.0f, 0.90f, 1.0f, 1.0f),
            floatArrayOf(1.0f, 1.0f, 1.0f, 1.0f)
        )

        sideFaceVertexBuffers.clear()
        sideFaceColorBuffers.clear()

        for (i in 0 until 5) {
            val nextI = (i + 1) % 5
            val pA = frontVerts[i]
            val pB = frontVerts[nextI]
            val pC = backVerts[i]
            val pD = backVerts[nextI]
            val sideCoords = floatArrayOf(
                pA[0], pA[1], pA[2],
                pB[0], pB[1], pB[2],
                pC[0], pC[1], pC[2],
                pD[0], pD[1], pD[2]
            )
            sideFaceVertexBuffers.add(createFloatBuffer(sideCoords))
            sideFaceColorBuffers.add(createUniformColorBuffer(4, sideColors[i]))
        }
    }

    private fun createFloatBuffer(arr: FloatArray): FloatBuffer {
        return ByteBuffer.allocateDirect(arr.size * 4).run {
            order(ByteOrder.nativeOrder())
            asFloatBuffer().apply {
                put(arr)
                position(0)
            }
        }
    }

    private fun createUniformColorBuffer(count: Int, colorRGBA: FloatArray): FloatBuffer {
        val colors = FloatArray(count * 4)
        for (i in 0 until count) {
            colors[i * 4] = colorRGBA[0]
            colors[i * 4 + 1] = colorRGBA[1]
            colors[i * 4 + 2] = colorRGBA[2]
            colors[i * 4 + 3] = colorRGBA[3]
        }
        return createFloatBuffer(colors)
    }

    private fun loadShader(type: Int, shaderCode: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, shaderCode)
            GLES20.glCompileShader(shader)
        }
    }

    fun resetAssignmentRotations() {
        rotX = 0f
        rotY = 30f
        rotZ = 30f
        scaleFactor = 0.85f
        isAutoRotating = false
    }
}
