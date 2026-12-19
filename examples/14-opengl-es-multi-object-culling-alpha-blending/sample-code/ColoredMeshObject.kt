package com.example.opengl.lesson14

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * A coloured, non-indexed triangle mesh with its own linked shader program.
 *
 * Construct and call createOnGlThread()/draw() only while the GLSurfaceView
 * GL thread has a current context. Each instance owns a separate program.
 */
open class ColoredMeshObject(
    vertices: FloatArray,
    rgba: FloatArray
) {
    private val vertexData = vertices.clone()
    private val materialColor = rgba.clone()

    private lateinit var vertexBuffer: FloatBuffer
    private var program = 0
    private var positionHandle = -1
    private var mvpHandle = -1
    private var colorHandle = -1

    private val vertexShaderSource = """
        uniform mat4 uMVPMatrix;
        attribute vec4 aPosition;

        void main() {
            gl_Position = uMVPMatrix * aPosition;
        }
    """.trimIndent()

    private val fragmentShaderSource = """
        precision mediump float;
        uniform vec4 uColor;

        void main() {
            gl_FragColor = uColor;
        }
    """.trimIndent()

    init {
        require(vertexData.isNotEmpty() && vertexData.size % 9 == 0) {
            "Triangle-list position data must contain 3 vertices per triangle."
        }
        require(materialColor.size == 4) {
            "Material colour must contain red, green, blue and alpha."
        }
        require(materialColor.all { it in 0f..1f }) {
            "Material components must be within 0..1."
        }
    }

    fun createOnGlThread() {
        check(program == 0) { "This object has already been created." }

        val bytes = ByteBuffer
            .allocateDirect(vertexData.size * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
        vertexBuffer = bytes.asFloatBuffer().apply {
            put(vertexData)
            position(0)
        }

        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderSource)
        val fragmentShader = try {
            compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderSource)
        } catch (error: RuntimeException) {
            GLES20.glDeleteShader(vertexShader)
            throw error
        }

        val newProgram = GLES20.glCreateProgram()
        check(newProgram != 0) { "glCreateProgram returned 0." }

        GLES20.glAttachShader(newProgram, vertexShader)
        GLES20.glAttachShader(newProgram, fragmentShader)
        GLES20.glLinkProgram(newProgram)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(newProgram, GLES20.GL_LINK_STATUS, linkStatus, 0)
        val linkLog = GLES20.glGetProgramInfoLog(newProgram)

        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)

        if (linkStatus[0] == 0) {
            GLES20.glDeleteProgram(newProgram)
            error("Program link failed: $linkLog")
        }

        val position = GLES20.glGetAttribLocation(newProgram, "aPosition")
        val mvp = GLES20.glGetUniformLocation(newProgram, "uMVPMatrix")
        val color = GLES20.glGetUniformLocation(newProgram, "uColor")

        if (position < 0 || mvp < 0 || color < 0) {
            GLES20.glDeleteProgram(newProgram)
            error("A required shader attribute/uniform was optimised out or not found.")
        }

        program = newProgram
        positionHandle = position
        mvpHandle = mvp
        colorHandle = color
    }

    fun draw(mvpMatrix: FloatArray) {
        require(mvpMatrix.size >= 16) { "MVP matrix must contain 16 floats." }
        check(program != 0) { "Call createOnGlThread() before draw()." }

        // Programs are global GL state. Reactivate this object's own program.
        GLES20.glUseProgram(program)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(
            positionHandle,
            3,
            GLES20.GL_FLOAT,
            false,
            3 * Float.SIZE_BYTES,
            vertexBuffer
        )

        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniform4fv(colorHandle, 1, materialColor, 0)

        GLES20.glDrawArrays(
            GLES20.GL_TRIANGLES,
            0,
            vertexData.size / 3
        )

        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    fun release() {
        if (program != 0) {
            GLES20.glDeleteProgram(program)
            program = 0
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        check(shader != 0) { "glCreateShader returned 0." }

        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)

        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("Shader compilation failed: $log")
        }
        return shader
    }
}
