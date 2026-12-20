package com.example.test

import android.opengl.GLES20
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.pow
import kotlin.math.sin

class BezierVase3D(
    private val bottomColor: FloatArray = floatArrayOf(1.0f, 0.0f, 0.0f, 1.0f), // Red bottom
    private val topColor: FloatArray = floatArrayOf(1.0f, 1.0f, 0.0f, 1.0f),    // Yellow top
    private val scaleXZ: Float = 0.095f,
    private val scaleY: Float = 0.42f
) {

    companion object {
        private const val TAG = "BezierVase3D"

        // Exact cubic Bezier control points from Capstone 2 Assignment Step 6
        val CONTROL_X = floatArrayOf(
            2f, 2.5f, 2.2f, 2f, 0f, -3.5f, -1.5f, 1.5f,
            2.5f, 2f, 3.5f, 2.8f, 2f, 3.2f, 2.5f, 2f
        )
        val CONTROL_Y = floatArrayOf(
            3.5f, 3.7f, 4f, 4.5f, 4f, 3f, -1.5f, -1f,
            0f, 0.5f, 0.8f, 1.3f, 2f, 2.5f, 3f, 3.5f
        )

        data class VaseMesh(
            val vertices: FloatArray,
            val colors: FloatArray,
            val indices: ShortArray,
            val ringPoints: Int,
            val layers: Int
        )

        /**
         * Generates the 3D fluted vase mesh from the 5 cubic Bezier segments
         * modulated vertically by the assignment sine-wave radius: r = sin(2y) + 1.8.
         */
        fun buildVaseMesh(
            bottomColor: FloatArray = floatArrayOf(1f, 0f, 0f, 1f),
            topColor: FloatArray = floatArrayOf(1f, 1f, 0f, 1f),
            scaleXZ: Float = 0.095f,
            scaleY: Float = 0.42f,
            samplesPerSeg: Int = 10,
            layerSteps: Int = 20
        ): VaseMesh {
            val numSegs = (CONTROL_X.size - 1) / 3 // 5 cubic Bezier segments

            // Evaluate closed 2D Bezier cross-section once
            val profileX = mutableListOf<Float>()
            val profileZ = mutableListOf<Float>()
            for (seg in 0 until numSegs) {
                val tidx = seg * 3
                val count = if (seg == numSegs - 1) samplesPerSeg else samplesPerSeg
                for (s in 0 until count) {
                    val t = s.toFloat() / samplesPerSeg.toFloat()
                    val omt = 1.0 - t
                    val x = (omt.pow(3) * CONTROL_X[tidx] +
                        3.0 * t * omt.pow(2) * CONTROL_X[tidx + 1] +
                        3.0 * t * t * omt * CONTROL_X[tidx + 2] +
                        t.toDouble().pow(3) * CONTROL_X[tidx + 3]).toFloat()
                    val z = (omt.pow(3) * CONTROL_Y[tidx] +
                        3.0 * t * omt.pow(2) * CONTROL_Y[tidx + 1] +
                        3.0 * t * t * omt * CONTROL_Y[tidx + 2] +
                        t.toDouble().pow(3) * CONTROL_Y[tidx + 3]).toFloat()
                    profileX.add(x)
                    profileZ.add(z)
                }
            }

            // Compute centroid of profile so vase spins cleanly about the Y axis
            var cx = 0f
            var cz = 0f
            for (i in profileX.indices) {
                cx += profileX[i]
                cz += profileZ[i]
            }
            cx /= profileX.size.toFloat()
            cz /= profileZ.size.toFloat()

            val ringPoints = profileX.size
            val layers = layerSteps + 1

            // Reserve space for side layers + bottom center cap vertex for solid base
            val totalVerts = layers * ringPoints + 1
            val vertices = FloatArray(totalVerts * 3)
            val colors = FloatArray(totalVerts * 4)

            var vi = 0
            var ci = 0
            for (l in 0 until layers) {
                val vNorm = l.toFloat() / layerSteps.toFloat() // 0 bottom -> 1 top
                val yParam = -1.0f + 2.0f * vNorm               // y in [-1, 1]
                // Exact sine-wave radius equation from assignment step 6iii
                val r = (sin(2.0 * yParam.toDouble()) + 1.8).toFloat()

                // Linear gradient from bottomColor (red) to topColor (yellow)
                val baseR = bottomColor[0] + (topColor[0] - bottomColor[0]) * vNorm
                val baseG = bottomColor[1] + (topColor[1] - bottomColor[1]) * vNorm
                val baseB = bottomColor[2] + (topColor[2] - bottomColor[2]) * vNorm

                for (p in 0 until ringPoints) {
                    val x = (profileX[p] - cx) * (r / 2.2f) * scaleXZ
                    val y = yParam * scaleY
                    val z = (profileZ[p] - cz) * (r / 2.2f) * scaleXZ

                    // Subtle rim-angle shading so fluted Bezier lobes read unmistakably in 3D
                    val lobeShade = 0.78f + 0.22f * ((profileX[p] - cx) / 3.8f + 0.5f).coerceIn(0f, 1f)
                    vertices[vi++] = x
                    vertices[vi++] = y
                    vertices[vi++] = z

                    colors[ci++] = (baseR * lobeShade).coerceIn(0f, 1f)
                    colors[ci++] = (baseG * lobeShade).coerceIn(0f, 1f)
                    colors[ci++] = (baseB * lobeShade).coerceIn(0f, 1f)
                    colors[ci++] = 1.0f
                }
            }

            // Bottom center vertex for closing base
            val bottomCenterIdx = layers * ringPoints
            vertices[vi++] = 0f
            vertices[vi++] = -scaleY
            vertices[vi] = 0f
            colors[ci++] = bottomColor[0] * 0.45f
            colors[ci++] = bottomColor[1] * 0.45f
            colors[ci++] = bottomColor[2] * 0.45f
            colors[ci] = 1.0f

            // Build triangle indices per assignment step 6iv: (v0, vn+0, vn+1) and (v0, vn+1, v1)
            val indicesList = mutableListOf<Short>()
            for (l in 0 until layers - 1) {
                val row = l * ringPoints
                val nextRow = (l + 1) * ringPoints
                for (p in 0 until ringPoints) {
                    val pNext = (p + 1) % ringPoints
                    val v0 = (row + p).toShort()
                    val v1 = (row + pNext).toShort()
                    val vn0 = (nextRow + p).toShort()
                    val vn1 = (nextRow + pNext).toShort()

                    indicesList.add(v0)
                    indicesList.add(vn0)
                    indicesList.add(vn1)

                    indicesList.add(v0)
                    indicesList.add(vn1)
                    indicesList.add(v1)
                }
            }

            // Close bottom base
            for (p in 0 until ringPoints) {
                val pNext = (p + 1) % ringPoints
                indicesList.add(bottomCenterIdx.toShort())
                indicesList.add(pNext.toShort())
                indicesList.add(p.toShort())
            }

            return VaseMesh(vertices, colors, indicesList.toShortArray(), ringPoints, layers)
        }
    }

    private val mesh = buildVaseMesh(bottomColor, topColor, scaleXZ, scaleY)

    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(mesh.vertices.size * 4).run {
        order(ByteOrder.nativeOrder())
        asFloatBuffer().apply { put(mesh.vertices); position(0) }
    }

    private val colorBuffer: FloatBuffer = ByteBuffer.allocateDirect(mesh.colors.size * 4).run {
        order(ByteOrder.nativeOrder())
        asFloatBuffer().apply { put(mesh.colors); position(0) }
    }

    private val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(mesh.indices.size * 2).run {
        order(ByteOrder.nativeOrder())
        asShortBuffer().apply { put(mesh.indices); position(0) }
    }

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        attribute vec3 aPosition;
        attribute vec4 aColor;
        varying vec4 vColor;

        void main() {
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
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

    private fun initProgram() {
        if (program != 0) return
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
        }
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        colorHandle = GLES20.glGetAttribLocation(program, "aColor")
        mvpMatrixHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix")
    }

    fun draw(mvpMatrix: FloatArray) {
        initProgram()
        GLES20.glUseProgram(program)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        colorBuffer.position(0)
        GLES20.glEnableVertexAttribArray(colorHandle)
        GLES20.glVertexAttribPointer(colorHandle, 4, GLES20.GL_FLOAT, false, 0, colorBuffer)

        GLES20.glUniformMatrix4fv(mvpMatrixHandle, 1, false, mvpMatrix, 0)

        indexBuffer.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, mesh.indices.size, GLES20.GL_UNSIGNED_SHORT, indexBuffer)

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(colorHandle)
    }

    private fun compileShader(type: Int, code: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, code)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                Log.e(TAG, "Shader error: ${GLES20.glGetShaderInfoLog(shader)}")
            }
        }
    }
}
