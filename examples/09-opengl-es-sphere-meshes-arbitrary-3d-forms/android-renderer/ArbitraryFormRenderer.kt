package com.example.graphics.sphere

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * GLES 2.0 renderer showing how the pure SphereConnectorMeshBuilder output
 * can be uploaded and drawn as three separate indexed meshes.
 *
 * All OpenGL object creation and draw operations run on the GLSurfaceView
 * rendering thread through these Renderer callbacks.
 */
class ArbitraryFormRenderer : GLSurfaceView.Renderer {

    @Volatile var rotationX = 18f
    @Volatile var rotationY = -22f
    @Volatile var rotationZ = 0f
    @Volatile var scaleFactor = 1f
    @Volatile var autoRotate = false

    private val vertexShaderSource = """
        attribute vec3 aPosition;
        attribute vec4 aColor;
        uniform mat4 uMVPMatrix;
        varying vec4 vColor;

        void main() {
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
            vColor = aColor;
        }
    """.trimIndent()

    private val fragmentShaderSource = """
        precision mediump float;
        varying vec4 vColor;

        void main() {
            gl_FragColor = vColor;
        }
    """.trimIndent()

    private var program = 0
    private var positionHandle = -1
    private var colorHandle = -1
    private var mvpHandle = -1

    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val viewModelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private lateinit var upperSphere: GpuMesh
    private lateinit var lowerSphere: GpuMesh
    private lateinit var connector: GpuMesh

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.96f, 0.97f, 0.99f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)

        program = createProgram(vertexShaderSource, fragmentShaderSource)
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        colorHandle = GLES20.glGetAttribLocation(program, "aColor")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix")

        check(positionHandle >= 0) { "aPosition attribute was not found in the linked shader" }
        check(colorHandle >= 0) { "aColor attribute was not found in the linked shader" }
        check(mvpHandle >= 0) { "uMVPMatrix uniform was not found in the linked shader" }

        // The selected latitude boundaries are deliberately open so the
        // connector surface can join the spheres without hidden overlapping caps.
        val upper = SphereConnectorMeshBuilder.buildSphere(
            radius = 2f,
            latitudeSegments = 30,
            longitudeSegments = 30,
            centerY = 3f,
            startRow = 0,
            endRow = 20,
            colorStart = floatArrayOf(1f, 0f, 0f, 1f),
            colorEnd = floatArrayOf(1f, 0.8f, 0f, 1f)
        )

        val lower = SphereConnectorMeshBuilder.buildSphere(
            radius = 2f,
            latitudeSegments = 30,
            longitudeSegments = 30,
            centerY = -3f,
            startRow = 10,
            endRow = 30,
            colorStart = floatArrayOf(0f, 0.7f, 0f, 1f),
            colorEnd = floatArrayOf(0.55f, 1f, 0f, 1f)
        )

        val bridge = SphereConnectorMeshBuilder.buildConnector(
            rings = SphereConnectorMeshBuilder.lectureStyleConnectorProfile(
                sphereRadius = 2f,
                centerDistance = 3f,
                latitudeSegments = 30
            ),
            longitudeSegments = 30,
            colorStart = floatArrayOf(0f, 1f, 0f, 1f),
            colorEnd = floatArrayOf(1f, 0.1f, 0f, 1f)
        )

        upperSphere = GpuMesh(upper)
        lowerSphere = GpuMesh(lower)
        connector = GpuMesh(bridge)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val safeHeight = height.coerceAtLeast(1)
        val aspect = width.toFloat() / safeHeight.toFloat()

        // Frustum is sized at the near plane. Camera distance controls framing.
        Matrix.frustumM(
            projectionMatrix, 0,
            -aspect, aspect,
            -1f, 1f,
            1f, 40f
        )

        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, 0f, 14f,
            0f, 0f, 0f,
            0f, 1f, 0f
        )
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        if (autoRotate) {
            rotationY = (rotationY + 0.5f) % 360f
        }

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, rotationX, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, rotationY, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, rotationZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, scaleFactor, scaleFactor, scaleFactor)

        Matrix.multiplyMM(viewModelMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, viewModelMatrix, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0)

        upperSphere.draw(positionHandle, colorHandle)
        lowerSphere.draw(positionHandle, colorHandle)
        connector.draw(positionHandle, colorHandle)
    }

    private class GpuMesh(mesh: IndexedColorMesh) {
        private val positions: FloatBuffer =
            ByteBuffer.allocateDirect(mesh.positions.size * 4).run {
                order(ByteOrder.nativeOrder())
                asFloatBuffer().apply {
                    put(mesh.positions)
                    position(0)
                }
            }

        private val colors: FloatBuffer =
            ByteBuffer.allocateDirect(mesh.colors.size * 4).run {
                order(ByteOrder.nativeOrder())
                asFloatBuffer().apply {
                    put(mesh.colors)
                    position(0)
                }
            }

        private val indices: ShortBuffer =
            ByteBuffer.allocateDirect(mesh.indices.size * 2).run {
                order(ByteOrder.nativeOrder())
                asShortBuffer().apply {
                    put(mesh.indices)
                    position(0)
                }
            }

        private val indexCount = mesh.indexCount

        fun draw(positionHandle: Int, colorHandle: Int) {
            positions.position(0)
            colors.position(0)
            indices.position(0)

            GLES20.glEnableVertexAttribArray(positionHandle)
            GLES20.glVertexAttribPointer(
                positionHandle, 3, GLES20.GL_FLOAT, false, 0, positions
            )

            GLES20.glEnableVertexAttribArray(colorHandle)
            GLES20.glVertexAttribPointer(
                colorHandle, 4, GLES20.GL_FLOAT, false, 0, colors
            )

            GLES20.glDrawElements(
                GLES20.GL_TRIANGLES,
                indexCount,
                GLES20.GL_UNSIGNED_SHORT,
                indices
            )
        }
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)

        val linkedProgram = GLES20.glCreateProgram()
        check(linkedProgram != 0) { "glCreateProgram returned 0" }

        GLES20.glAttachShader(linkedProgram, vertexShader)
        GLES20.glAttachShader(linkedProgram, fragmentShader)
        GLES20.glLinkProgram(linkedProgram)

        val status = IntArray(1)
        GLES20.glGetProgramiv(linkedProgram, GLES20.GL_LINK_STATUS, status, 0)
        val infoLog = GLES20.glGetProgramInfoLog(linkedProgram)

        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)

        check(status[0] == GLES20.GL_TRUE) {
            "Program link failed: $infoLog"
        }
        return linkedProgram
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        check(shader != 0) { "glCreateShader returned 0 for type=$type" }

        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)

        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        val infoLog = GLES20.glGetShaderInfoLog(shader)

        check(status[0] == GLES20.GL_TRUE) {
            GLES20.glDeleteShader(shader)
            "Shader compilation failed: $infoLog"
        }
        return shader
    }
}
