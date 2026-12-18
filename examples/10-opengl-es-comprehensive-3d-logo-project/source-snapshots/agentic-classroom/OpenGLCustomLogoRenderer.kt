package com.example.test

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class OpenGLCustomLogoRenderer : GLSurfaceView.Renderer {

    enum class ColorStyle { CYAN_METALLIC, GOLD_METALLIC }

    var currentColorStyle = ColorStyle.CYAN_METALLIC

    var rotX = -10f
    var rotY = 15f
    var rotZ = 0f
    var scaleFactor = 0.18f // 7x larger default scale factor to fill screen!
    var isAutoRotating = true

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        uniform mat3 uNormalMatrix;
        attribute vec4 aPosition;
        attribute vec3 aNormal;
        attribute vec4 aColor;

        varying vec3 vNormal;
        varying vec3 vPosition;
        varying vec4 vColor;

        void main() {
            gl_Position = uMVPMatrix * aPosition;
            vPosition = vec3(uModelMatrix * aPosition);
            vNormal = normalize(uNormalMatrix * aNormal);
            vColor = aColor;
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec3 vNormal;
        varying vec3 vPosition;
        varying vec4 vColor;

        uniform vec3 uLightPos;
        uniform vec3 uViewPos;
        uniform vec4 uSolidColor;

        void main() {
            vec3 baseColor = vColor.rgb * uSolidColor.rgb;
            vec3 norm = normalize(vNormal);
            vec3 lightDir = normalize(uLightPos - vPosition);
            vec3 viewDir = normalize(uViewPos - vPosition);
            vec3 halfDir = normalize(lightDir + viewDir);

            // Ambient
            vec3 ambient = 0.40 * baseColor;

            // Diffuse
            float diff = max(dot(norm, lightDir), 0.0);
            vec3 diffuse = diff * baseColor * 0.75;

            // Blinn-Phong Specular Highlight (Shininess 32.0)
            float spec = pow(max(dot(norm, halfDir), 0.0), 32.0);
            vec3 specular = vec3(0.9, 0.95, 1.0) * spec * 0.60;

            vec3 finalColor = ambient + diffuse + specular;
            gl_FragColor = vec4(finalColor, uSolidColor.a);
        }
    """.trimIndent()

    private var program = 0
    private var positionHandle = 0
    private var normalHandle = 0
    private var colorHandle = 0
    private var mvpMatrixHandle = 0
    private var modelMatrixHandle = 0
    private var normMatrixHandle = 0
    private var solidColorHandle = 0
    private var lightPosHandle = 0
    private var viewPosHandle = 0

    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val baseModelMatrix = FloatArray(16)

    val logo3D = AgenticClassroomLogo3D()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Metallic dark background matching concept image
        GLES20.glClearColor(0.06f, 0.08f, 0.14f, 1.0f)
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

        // 3D Perspective Projection Matrix at distance 32.0f
        Matrix.perspectiveM(projectionMatrix, 0, 45f, aspect, 0.1f, 100f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0f, 32f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        GLES20.glUseProgram(program)

        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        normalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        colorHandle = GLES20.glGetAttribLocation(program, "aColor")

        mvpMatrixHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        modelMatrixHandle = GLES20.glGetUniformLocation(program, "uModelMatrix")
        normMatrixHandle = GLES20.glGetUniformLocation(program, "uNormalMatrix")
        solidColorHandle = GLES20.glGetUniformLocation(program, "uSolidColor")
        lightPosHandle = GLES20.glGetUniformLocation(program, "uLightPos")
        viewPosHandle = GLES20.glGetUniformLocation(program, "uViewPos")

        // Light & View positions for Blinn-Phong specular shader
        GLES20.glUniform3f(lightPosHandle, 12f, 25f, 35f)
        GLES20.glUniform3f(viewPosHandle, 0f, 0f, 32f)

        // Color multiplier for Cyan vs Gold mode
        val colorRGBA = if (currentColorStyle == ColorStyle.CYAN_METALLIC) {
            floatArrayOf(1.0f, 1.0f, 1.0f, 1.0f) // Cyan theme
        } else {
            floatArrayOf(1.0f, 0.82f, 0.10f, 1.0f) // Gold theme
        }
        GLES20.glUniform4fv(solidColorHandle, 1, colorRGBA, 0)

        // Base Model Matrix
        Matrix.setIdentityM(baseModelMatrix, 0)
        Matrix.rotateM(baseModelMatrix, 0, rotX, 1f, 0f, 0f)
        Matrix.rotateM(baseModelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.rotateM(baseModelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(baseModelMatrix, 0, scaleFactor, scaleFactor, scaleFactor)

        logo3D.drawLogo(
            positionHandle,
            normalHandle,
            colorHandle,
            baseModelMatrix,
            viewMatrix,
            projectionMatrix,
            mvpMatrixHandle,
            modelMatrixHandle,
            normMatrixHandle
        )
    }

    private fun loadShader(type: Int, shaderCode: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, shaderCode)
            GLES20.glCompileShader(shader)
        }
    }

    fun resetLogoRotations() {
        rotX = -10f
        rotY = 15f
        rotZ = 0f
        scaleFactor = 0.18f
        isAutoRotating = true
    }
}
