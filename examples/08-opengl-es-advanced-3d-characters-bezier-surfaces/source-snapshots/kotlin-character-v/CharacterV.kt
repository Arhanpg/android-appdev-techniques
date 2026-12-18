package com.example.test

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

class CharacterV {

    companion object {
        val CharVVertex = floatArrayOf(
            // Front surface (z = +1.0)
            -2.0f,  2.0f,  1.0f, // 0: Top-Left outer
            -1.0f,  2.0f,  1.0f, // 1: Top-Left inner
             0.0f,  0.0f,  1.0f, // 2: Middle V dip
             1.0f,  2.0f,  1.0f, // 3: Top-Right inner
             2.0f,  2.0f,  1.0f, // 4: Top-Right outer
             0.0f, -2.0f,  1.0f, // 5: Bottom V tip

            // Back surface (z = -1.0)
            -2.0f,  2.0f, -1.0f, // 6: Top-Left outer back
            -1.0f,  2.0f, -1.0f, // 7: Top-Left inner back
             0.0f,  0.0f, -1.0f, // 8: Middle V dip back
             1.0f,  2.0f, -1.0f, // 9: Top-Right inner back
             2.0f,  2.0f, -1.0f, // 10: Top-Right outer back
             0.0f, -2.0f, -1.0f  // 11: Bottom V tip back
        )

        val CharIndex = shortArrayOf(
            // Front surface (4 triangles)
            0, 1, 5,
            1, 2, 5,
            2, 3, 5,
            3, 4, 5,

            // Back surface (4 triangles)
            6, 11, 7,
            7, 11, 8,
            8, 11, 9,
            9, 11, 10,

            // Side surface: Left outer (2 triangles)
            0, 5, 6,
            5, 11, 6,

            // Side surface: Left inner (2 triangles)
            1, 7, 2,
            7, 8, 2,

            // Side surface: Right inner (2 triangles)
            2, 8, 3,
            8, 9, 3,

            // Side surface: Right outer (2 triangles)
            4, 10, 5,
            10, 11, 5,

            // Top surface: Left top cap (2 triangles)
            0, 6, 1,
            6, 7, 1,

            // Top surface: Right top cap (2 triangles)
            3, 9, 4,
            9, 10, 4
        )

        val CharVColor = floatArrayOf(
            // Front surface: blue
            0f, 0f, 1f, 1f,
            0f, 0f, 1f, 1f,
            0f, 0f, 1f, 1f,
            0f, 0f, 1f, 1f,
            0f, 0f, 1f, 1f,
            0f, 0f, 1f, 1f,

            // Back surface: cyan
            0f, 1f, 1f, 1f,
            0f, 1f, 1f, 1f,
            0f, 1f, 1f, 1f,
            0f, 1f, 1f, 1f,
            0f, 1f, 1f, 1f,
            0f, 1f, 1f, 1f
        )
    }

    private val vertexBuffer: FloatBuffer
    private val colorBuffer: FloatBuffer
    private val indexBuffer: ShortBuffer

    init {
        vertexBuffer = ByteBuffer.allocateDirect(CharVVertex.size * 4).run {
            order(ByteOrder.nativeOrder())
            asFloatBuffer().apply {
                put(CharVVertex)
                position(0)
            }
        }

        colorBuffer = ByteBuffer.allocateDirect(CharVColor.size * 4).run {
            order(ByteOrder.nativeOrder())
            asFloatBuffer().apply {
                put(CharVColor)
                position(0)
            }
        }

        indexBuffer = ByteBuffer.allocateDirect(CharIndex.size * 2).run {
            order(ByteOrder.nativeOrder())
            asShortBuffer().apply {
                put(CharIndex)
                position(0)
            }
        }
    }

    fun draw(positionHandle: Int, colorHandle: Int) {
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(
            positionHandle, 3, GLES20.GL_FLOAT, false, 12, vertexBuffer
        )

        GLES20.glEnableVertexAttribArray(colorHandle)
        GLES20.glVertexAttribPointer(
            colorHandle, 4, GLES20.GL_FLOAT, false, 16, colorBuffer
        )

        GLES20.glDrawElements(
            GLES20.GL_TRIANGLES,
            CharIndex.size,
            GLES20.GL_UNSIGNED_SHORT,
            indexBuffer
        )

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(colorHandle)
    }
}
