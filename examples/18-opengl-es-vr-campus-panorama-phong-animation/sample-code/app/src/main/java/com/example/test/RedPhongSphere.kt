package com.example.test

import android.opengl.GLES20
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class RedPhongSphere {

    companion object {
        private const val TAG = "RedPhongSphere"

        fun buildSphereGeometry(radius: Float, stacks: Int, slices: Int): Triple<FloatArray, FloatArray, ShortArray> {
            val verts = mutableListOf<Float>()
            val normals = mutableListOf<Float>()
            val indices = mutableListOf<Short>()

            for (i in 0..stacks) {
                val theta = i * PI / stacks
                val sinTheta = sin(theta).toFloat()
                val cosTheta = cos(theta).toFloat()

                for (j in 0..slices) {
                    val phi = j * 2.0 * PI / slices
                    val sinPhi = sin(phi).toFloat()
                    val cosPhi = cos(phi).toFloat()

                    val x = radius * sinTheta * cosPhi
                    val y = radius * cosTheta
                    val z = radius * sinTheta * sinPhi

                    val nx = sinTheta * cosPhi
                    val ny = cosTheta
                    val nz = sinTheta * sinPhi

                    verts.add(x); verts.add(y); verts.add(z)
                    normals.add(nx); normals.add(ny); normals.add(nz)
                }
            }

            for (i in 0 until stacks) {
                for (j in 0 until slices) {
                    val first = (i * (slices + 1) + j).toShort()
                    val second = (first + slices + 1).toShort()

                    indices.add(first)
                    indices.add(second)
                    indices.add((first + 1).toShort())

                    indices.add((first + 1).toShort())
                    indices.add(second)
                    indices.add((second + 1).toShort())
                }
            }

            return Triple(verts.toFloatArray(), normals.toFloatArray(), indices.toShortArray())
        }
    }

    private val sphereData = buildSphereGeometry(0.15f, 32, 32)
    private val verts = sphereData.first
    private val normals = sphereData.second
    private val indices = sphereData.third

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec4 aPosition;
        attribute vec3 aNormal;
        varying vec3 vPosition;
        varying vec3 vNormal;
        varying vec3 vLocalNormal;

        void main() {
            vec4 worldPos = uModelMatrix * aPosition;
            vPosition = worldPos.xyz;
            vNormal = mat3(uModelMatrix) * aNormal;
            vLocalNormal = aNormal;
            gl_Position = uMVPMatrix * aPosition;
        }
    """.trimIndent()

    // Phong Reflection Model Fragment Shader per Step 6c & 6d.
    // Primary light source is strictly at uLightPos = (0, 0, -10).
    private val fragmentShaderCode = """
        precision mediump float;
        varying vec3 vPosition;
        varying vec3 vNormal;
        varying vec3 vLocalNormal;
        uniform vec3 uLightPos;
        uniform vec4 uColor;

        void main() {
            vec3 N = normalize(vNormal);
            vec3 V = normalize(-vPosition);

            // Primary Phong light at (0, 0, -10)
            vec3 L = normalize(uLightPos - vPosition);
            vec3 R = reflect(-L, N);
            float diffBack = max(dot(N, L), 0.0);
            float specBack = pow(max(dot(R, V), 0.0), 32.0);

            // Subtle sky/courtyard bounce light
            vec3 Lfill = normalize(vec3(0.45, 0.55, 1.0));
            vec3 Rfill = reflect(-Lfill, N);
            float diffFill = max(dot(N, Lfill), 0.0);
            float specFill = pow(max(dot(Rfill, V), 0.0), 28.0);

            float spinSheen = 0.90 + 0.10 * cos(atan(vLocalNormal.z, vLocalNormal.x) * 2.0);

            float ambient = 0.24;
            float diffuse = diffBack * 0.70 + diffFill * 0.68;
            float specular = specBack * 0.60 + specFill * 0.55;

            vec3 color = uColor.rgb * spinSheen * (ambient + diffuse) + vec3(1.0) * specular;
            gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
        }
    """.trimIndent()

    private var mProgram = 0
    private var positionHandle = 0
    private var normalHandle = 0
    private var mvpMatrixHandle = 0
    private var modelMatrixHandle = 0
    private var lightPosHandle = 0
    private var colorHandle = 0

    val lightPos = floatArrayOf(0.0f, 0.0f, -10.0f)
    val redColor = floatArrayOf(1.0f, 0.0f, 0.0f, 1.0f)

    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(verts.size * 4).run {
        order(ByteOrder.nativeOrder())
        asFloatBuffer().apply { put(verts); position(0) }
    }

    private val normalBuffer: FloatBuffer = ByteBuffer.allocateDirect(normals.size * 4).run {
        order(ByteOrder.nativeOrder())
        asFloatBuffer().apply { put(normals); position(0) }
    }

    private val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2).run {
        order(ByteOrder.nativeOrder())
        asShortBuffer().apply { put(indices); position(0) }
    }

    private fun initProgram() {
        if (mProgram == 0) {
            val vertexShader = loadShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
            val fragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)

            mProgram = GLES20.glCreateProgram().also {
                GLES20.glAttachShader(it, vertexShader)
                GLES20.glAttachShader(it, fragmentShader)
                GLES20.glLinkProgram(it)
            }
            positionHandle = GLES20.glGetAttribLocation(mProgram, "aPosition")
            normalHandle = GLES20.glGetAttribLocation(mProgram, "aNormal")
            mvpMatrixHandle = GLES20.glGetUniformLocation(mProgram, "uMVPMatrix")
            modelMatrixHandle = GLES20.glGetUniformLocation(mProgram, "uModelMatrix")
            lightPosHandle = GLES20.glGetUniformLocation(mProgram, "uLightPos")
            colorHandle = GLES20.glGetUniformLocation(mProgram, "uColor")
        }
    }

    fun draw(mvpMatrix: FloatArray, modelMatrix: FloatArray) {
        initProgram()
        GLES20.glUseProgram(mProgram)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        normalBuffer.position(0)
        GLES20.glEnableVertexAttribArray(normalHandle)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 0, normalBuffer)

        GLES20.glUniformMatrix4fv(mvpMatrixHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(modelMatrixHandle, 1, false, modelMatrix, 0)
        GLES20.glUniform3fv(lightPosHandle, 1, lightPos, 0)
        GLES20.glUniform4fv(colorHandle, 1, redColor, 0)

        indexBuffer.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indices.size, GLES20.GL_UNSIGNED_SHORT, indexBuffer)

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(normalHandle)
    }

    private fun loadShader(type: Int, shaderCode: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, shaderCode)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                Log.e(TAG, "Shader compile error: " + GLES20.glGetShaderInfoLog(shader))
            }
        }
    }
}
