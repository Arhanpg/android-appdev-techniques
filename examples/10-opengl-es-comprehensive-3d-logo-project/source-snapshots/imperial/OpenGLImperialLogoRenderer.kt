package com.example.test

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class OpenGLImperialLogoRenderer : GLSurfaceView.Renderer {

    enum class ColorStyle { PURE_WHITE, BRIGHT_BLUE }

    var currentColorStyle = ColorStyle.PURE_WHITE

    var rotX = -15f
    var rotY = 25f
    var rotZ = 0f
    var scaleFactor = 0.038f
    var isAutoRotating = true

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec4 aPosition;
        attribute vec3 aNormal;
        varying vec3 vNormal;
        varying vec3 vPosition;

        void main() {
            gl_Position = uMVPMatrix * aPosition;
            vNormal = mat3(uModelMatrix) * aNormal;
            vPosition = vec3(uModelMatrix * aPosition);
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec3 vNormal;
        varying vec3 vPosition;
        uniform vec4 uColor;
        uniform vec3 uLightPos;

        void main() {
            vec3 norm = normalize(vNormal);
            vec3 lightDir = normalize(uLightPos - vPosition);
            float diff = max(dot(norm, lightDir), 0.30);
            vec3 finalColor = uColor.rgb * (diff + 0.40);
            gl_FragColor = vec4(finalColor, uColor.a);
        }
    """.trimIndent()

    private var program = 0
    private var positionHandle = 0
    private var normalHandle = 0
    private var mvpMatrixHandle = 0
    private var modelMatrixHandle = 0
    private var colorHandle = 0
    private var lightPosHandle = 0

    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val baseModelMatrix = FloatArray(16)

    val imperialLogo3D = ImperialLogo3D()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Dark background matching graduation photo / assignment background
        GLES20.glClearColor(0.08f, 0.08f, 0.10f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        val vertexShader = loadShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)

        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vertexShader)
            GLES20.glAttachShader(it, fragmentShader)
            GLES20.glLinkProgram(it)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / Math.max(1, height).toFloat()

        // Perspective / Orthographic 3D camera projection matrix
        Matrix.orthoM(projectionMatrix, 0, -aspect * 2.2f, aspect * 2.2f, -2.2f, 2.2f, -10f, 10f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0f, 5f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        GLES20.glUseProgram(program)

        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        normalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        mvpMatrixHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        modelMatrixHandle = GLES20.glGetUniformLocation(program, "uModelMatrix")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        lightPosHandle = GLES20.glGetUniformLocation(program, "uLightPos")

        // Light Position in world space
        GLES20.glUniform3f(lightPosHandle, 5f, 10f, 15f)

        // Set Color (Pure White matching photo vs Bright Blue matching GIF)
        val colorRGBA = if (currentColorStyle == ColorStyle.PURE_WHITE) {
            floatArrayOf(0.96f, 0.96f, 0.96f, 1.0f)
        } else {
            floatArrayOf(0.20f, 0.60f, 1.0f, 1.0f)
        }
        GLES20.glUniform4fv(colorHandle, 1, colorRGBA, 0)

        // Build Base Model Matrix with Rotations & Scaling
        Matrix.setIdentityM(baseModelMatrix, 0)
        Matrix.rotateM(baseModelMatrix, 0, rotX, 1f, 0f, 0f)
        Matrix.rotateM(baseModelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.rotateM(baseModelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(baseModelMatrix, 0, scaleFactor, scaleFactor, scaleFactor)

        // Draw 3D Text Logo "IMPERIAL"
        imperialLogo3D.drawWord(
            positionHandle,
            normalHandle,
            baseModelMatrix,
            viewMatrix,
            projectionMatrix,
            mvpMatrixHandle,
            modelMatrixHandle
        )
    }

    private fun loadShader(type: Int, shaderCode: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, shaderCode)
            GLES20.glCompileShader(shader)
        }
    }

    fun resetLogoRotations() {
        rotX = -15f
        rotY = 25f
        rotZ = 0f
        scaleFactor = 0.038f
        isAutoRotating = true
    }
}
