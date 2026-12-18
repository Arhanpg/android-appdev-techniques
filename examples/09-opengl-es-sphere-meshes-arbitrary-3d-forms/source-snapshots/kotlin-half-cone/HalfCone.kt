package com.example.test

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reformatted Kotlin source snapshot from Test2(3).zip; implementation logic is preserved.
 *
 * Important distinction: this is an interleaved outer/inner ring strip
 * demonstration. It is not the lecture's latitude/longitude sphere mesh
 * or its two-sphere connector.
 */
class HalfCone(
    var rOuter: Float = 0.60f,
    var zOuter: Float = 0.50f,
    var rInner: Float = 0.35f,
    var zInner: Float = -0.50f,
    var segments: Int = 72,
    var outerColor: FloatArray = floatArrayOf(1.0f, 0.0f, 1.0f, 1.0f),
    var innerColor: FloatArray = floatArrayOf(1.0f, 0.0f, 0.0f, 1.0f)
) {
    private lateinit var vertexBuffer: FloatBuffer
    private lateinit var colorBuffer: FloatBuffer
    private var vertexCount = 0

    init {
        rebuildBuffers()
    }

    fun rebuildBuffers() {
        val count = (segments + 1) * 2
        vertexCount = count

        val coords = FloatArray(count * 3)
        val colors = FloatArray(count * 4)

        for (i in 0..segments) {
            val angle = (2.0 * Math.PI * i / segments).toFloat()
            val cosA = cos(angle.toDouble()).toFloat()
            val sinA = sin(angle.toDouble()).toFloat()

            val vOuterIdx = (i * 2) * 3
            coords[vOuterIdx] = rOuter * cosA
            coords[vOuterIdx + 1] = rOuter * sinA
            coords[vOuterIdx + 2] = zOuter

            val cOuterIdx = (i * 2) * 4
            colors[cOuterIdx] = outerColor[0]
            colors[cOuterIdx + 1] = outerColor[1]
            colors[cOuterIdx + 2] = outerColor[2]
            colors[cOuterIdx + 3] = outerColor[3]

            val vInnerIdx = (i * 2 + 1) * 3
            coords[vInnerIdx] = rInner * cosA
            coords[vInnerIdx + 1] = rInner * sinA
            coords[vInnerIdx + 2] = zInner

            val cInnerIdx = (i * 2 + 1) * 4
            colors[cInnerIdx] = innerColor[0]
            colors[cInnerIdx + 1] = innerColor[1]
            colors[cInnerIdx + 2] = innerColor[2]
            colors[cInnerIdx + 3] = innerColor[3]
        }

        vertexBuffer = ByteBuffer.allocateDirect(coords.size * 4).run {
            order(ByteOrder.nativeOrder())
            asFloatBuffer().apply {
                put(coords)
                position(0)
            }
        }

        colorBuffer = ByteBuffer.allocateDirect(colors.size * 4).run {
            order(ByteOrder.nativeOrder())
            asFloatBuffer().apply {
                put(colors)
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

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, vertexCount)

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(colorHandle)
    }
}
