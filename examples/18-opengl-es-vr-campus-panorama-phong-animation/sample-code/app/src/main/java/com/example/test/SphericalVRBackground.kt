package com.example.test

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class SphericalVRBackground {

    companion object {
        private const val TAG = "SphericalVRBackground"

        fun buildSphereGeometry(radius: Float, stacks: Int, slices: Int): Triple<FloatArray, FloatArray, ShortArray> {
            val verts = mutableListOf<Float>()
            val uvs = mutableListOf<Float>()
            val indices = mutableListOf<Short>()

            // Offset azimuth so the iconic Imperial College courtyard (white + green glass buildings)
            // faces straight ahead down -Z without horizontal mirroring.
            val phiOffset = 0.66 * PI

            for (i in 0..stacks) {
                val theta = i * PI / stacks
                val sinTheta = sin(theta).toFloat()
                val cosTheta = cos(theta).toFloat()

                for (j in 0..slices) {
                    val phi = (j * 2.0 * PI / slices) + phiOffset
                    val sinPhi = sin(phi).toFloat()
                    val cosPhi = cos(phi).toFloat()

                    val x = radius * sinTheta * cosPhi
                    val y = radius * cosTheta
                    val z = radius * sinTheta * sinPhi

                    // Standard non-mirrored equirectangular mapping when viewed from inside the sphere
                    val u = j.toFloat() / slices
                    val v = i.toFloat() / stacks

                    verts.add(x)
                    verts.add(y)
                    verts.add(z)
                    uvs.add(u)
                    uvs.add(v)
                }
            }

            for (i in 0 until stacks) {
                for (j in 0 until slices) {
                    val first = (i * (slices + 1) + j).toShort()
                    val second = (first + slices + 1).toShort()

                    indices.add(first)
                    indices.add((first + 1).toShort())
                    indices.add(second)

                    indices.add(second)
                    indices.add((first + 1).toShort())
                    indices.add((second + 1).toShort())
                }
            }

            return Triple(verts.toFloatArray(), uvs.toFloatArray(), indices.toShortArray())
        }
    }

    private val sphereData = buildSphereGeometry(50.0f, 36, 36)
    private val verts = sphereData.first
    private val uvs = sphereData.second
    private val indices = sphereData.third

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        attribute vec4 aPosition;
        attribute vec2 aTexCoord;
        varying vec2 vTexCoord;

        void main() {
            gl_Position = uMVPMatrix * aPosition;
            vTexCoord = aTexCoord;
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec2 vTexCoord;
        uniform sampler2D uTexture;

        void main() {
            gl_FragColor = texture2D(uTexture, vTexCoord);
        }
    """.trimIndent()

    private var mProgram = 0
    private var positionHandle = 0
    private var texCoordHandle = 0
    private var mvpMatrixHandle = 0
    private var textureHandle = 0

    private var mTextureID = 0

    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(verts.size * 4).run {
        order(ByteOrder.nativeOrder())
        asFloatBuffer().apply { put(verts); position(0) }
    }

    private val uvBuffer: FloatBuffer = ByteBuffer.allocateDirect(uvs.size * 4).run {
        order(ByteOrder.nativeOrder())
        asFloatBuffer().apply { put(uvs); position(0) }
    }

    private val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2).run {
        order(ByteOrder.nativeOrder())
        asShortBuffer().apply { put(indices); position(0) }
    }

    fun loadTexture(context: Context) {
        if (mTextureID != 0) return

        val options = BitmapFactory.Options().apply { inScaled = false }
        val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.world, options)
        if (bitmap == null) {
            Log.e(TAG, "Failed to decode R.drawable.world")
            return
        }

        val textureIds = IntArray(1)
        GLES20.glGenTextures(1, textureIds, 0)
        mTextureID = textureIds[0]

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, mTextureID)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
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
            texCoordHandle = GLES20.glGetAttribLocation(mProgram, "aTexCoord")
            mvpMatrixHandle = GLES20.glGetUniformLocation(mProgram, "uMVPMatrix")
            textureHandle = GLES20.glGetUniformLocation(mProgram, "uTexture")
        }
    }

    fun draw(mvpMatrix: FloatArray) {
        initProgram()
        if (mTextureID == 0) return

        GLES20.glUseProgram(mProgram)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(false)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        uvBuffer.position(0)
        GLES20.glEnableVertexAttribArray(texCoordHandle)
        GLES20.glVertexAttribPointer(texCoordHandle, 2, GLES20.GL_FLOAT, false, 0, uvBuffer)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, mTextureID)
        GLES20.glUniform1i(textureHandle, 0)

        GLES20.glUniformMatrix4fv(mvpMatrixHandle, 1, false, mvpMatrix, 0)

        indexBuffer.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indices.size, GLES20.GL_UNSIGNED_SHORT, indexBuffer)

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(texCoordHandle)
        GLES20.glDepthMask(true)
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
