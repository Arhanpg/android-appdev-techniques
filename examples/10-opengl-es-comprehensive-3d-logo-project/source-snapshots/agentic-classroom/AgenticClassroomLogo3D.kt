package com.example.test

import android.opengl.GLES20
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class AgenticClassroomLogo3D {

    companion object {
        fun sampleCubicBezier(
            p0: Pair<Float, Float>,
            p1: Pair<Float, Float>,
            p2: Pair<Float, Float>,
            p3: Pair<Float, Float>,
            steps: Int = 10
        ): List<Pair<Float, Float>> {
            val pts = mutableListOf<Pair<Float, Float>>()
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val u = 1f - t
                val x = u * u * u * p0.first + 3f * u * u * t * p1.first + 3f * u * t * t * p2.first + t * t * t * p3.first
                val y = u * u * u * p0.second + 3f * u * u * t * p1.second + 3f * u * t * t * p2.second + t * t * t * p3.second
                pts.add(Pair(x, y))
            }
            return pts
        }

        fun sampleArcBezier(cx: Float, cy: Float, rx: Float, ry: Float, startAngle: Float, endAngle: Float, steps: Int = 12): List<Pair<Float, Float>> {
            val pts = mutableListOf<Pair<Float, Float>>()
            for (i in 0..steps) {
                val alpha = startAngle + (endAngle - startAngle) * (i.toFloat() / steps)
                val rad = Math.toRadians(alpha.toDouble())
                val x = cx + rx * cos(rad).toFloat()
                val y = cy + ry * sin(rad).toFloat()
                pts.add(Pair(x, y))
            }
            return pts
        }

        val CharMVertex = floatArrayOf(
            -7.0f, -5.0f, 1.0f,  -5.0f,  5.0f, 1.0f,  -3.0f,  1.0f, 1.0f,  -4.0f, -5.0f, 1.0f,  -2.0f,  5.0f, 1.0f,   0.0f, -1.0f, 1.0f,  -1.0f, -5.0f, 1.0f,
             1.0f, -5.0f, 1.0f,   0.0f, -1.0f, 1.0f,   2.0f,  5.0f, 1.0f,   4.0f, -5.0f, 1.0f,   3.0f,  1.0f, 1.0f,   5.0f,  5.0f, 1.0f,   7.0f, -5.0f, 1.0f,

            -7.0f, -5.0f,-1.0f,  -5.0f,  5.0f,-1.0f,  -3.0f,  1.0f,-1.0f,  -4.0f, -5.0f,-1.0f,  -2.0f,  5.0f,-1.0f,   0.0f, -1.0f,-1.0f,  -1.0f, -5.0f,-1.0f,
             1.0f, -5.0f,-1.0f,   0.0f, -1.0f,-1.0f,   2.0f,  5.0f,-1.0f,   4.0f, -5.0f,-1.0f,   3.0f,  1.0f,-1.0f,   5.0f,  5.0f,-1.0f,   7.0f, -5.0f,-1.0f
        )
    }

    class CustomMesh3D(
        val vertices: FloatArray,
        val normals: FloatArray,
        val colors: FloatArray,
        val indices: ShortArray
    ) {
        val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4).run {
            order(ByteOrder.nativeOrder())
            asFloatBuffer().apply { put(vertices); position(0) }
        }

        val normalBuffer: FloatBuffer = ByteBuffer.allocateDirect(normals.size * 4).run {
            order(ByteOrder.nativeOrder())
            asFloatBuffer().apply { put(normals); position(0) }
        }

        val colorBuffer: FloatBuffer = ByteBuffer.allocateDirect(colors.size * 4).run {
            order(ByteOrder.nativeOrder())
            asFloatBuffer().apply { put(colors); position(0) }
        }

        val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2).run {
            order(ByteOrder.nativeOrder())
            asShortBuffer().apply { put(indices); position(0) }
        }

        fun draw(posHandle: Int, normHandle: Int, colorHandle: Int) {
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 12, vertexBuffer)

            GLES20.glEnableVertexAttribArray(normHandle)
            GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, 12, normalBuffer)

            GLES20.glEnableVertexAttribArray(colorHandle)
            GLES20.glVertexAttribPointer(colorHandle, 4, GLES20.GL_FLOAT, false, 16, colorBuffer)

            GLES20.glDrawElements(GLES20.GL_TRIANGLES, indices.size, GLES20.GL_UNSIGNED_SHORT, indexBuffer)

            GLES20.glDisableVertexAttribArray(posHandle)
            GLES20.glDisableVertexAttribArray(normHandle)
            GLES20.glDisableVertexAttribArray(colorHandle)
        }
    }

    // 3D Graduation Cap Emblem
    private val gradCapMesh: CustomMesh3D = buildGraduationCap()

    // 3D Extruded Letters
    private val meshA: CustomMesh3D = buildLetterA()
    private val meshG: CustomMesh3D = buildLetterG()
    private val meshE: CustomMesh3D = buildLetterE()
    private val meshN: CustomMesh3D = buildLetterN()
    private val meshT: CustomMesh3D = buildLetterT()
    private val meshI: CustomMesh3D = buildLetterI()
    private val meshC: CustomMesh3D = buildLetterC()
    private val meshL: CustomMesh3D = buildLetterL()
    private val meshS: CustomMesh3D = buildLetterS()
    private val meshR: CustomMesh3D = buildLetterR()
    private val meshO: CustomMesh3D = buildLetterO()
    private val meshM: CustomMesh3D = buildLetterM()

    // Line 1: "AGENTIC" (Y = +1.5)
    private val line1Letters = arrayOf(
        Pair(meshA, -27.0f),
        Pair(meshG, -18.0f),
        Pair(meshE,  -9.0f),
        Pair(meshN,   0.0f),
        Pair(meshT,   9.0f),
        Pair(meshI,  18.0f),
        Pair(meshC,  27.0f)
    )

    // Line 2: "CLASSROOM" (Y = -7.5)
    private val line2Letters = arrayOf(
        Pair(meshC, -34.0f),
        Pair(meshL, -25.5f),
        Pair(meshA, -17.0f),
        Pair(meshS,  -8.5f),
        Pair(meshS,   0.0f),
        Pair(meshR,   8.5f),
        Pair(meshO,  17.0f),
        Pair(meshO,  25.5f),
        Pair(meshM,  34.0f)
    )

    fun drawLogo(
        posHandle: Int,
        normHandle: Int,
        colorHandle: Int,
        baseModelMatrix: FloatArray,
        viewMatrix: FloatArray,
        projMatrix: FloatArray,
        mvpHandle: Int,
        modelHandle: Int,
        normMatrixHandle: Int
    ) {
        val elementModelMatrix = FloatArray(16)
        val tempModelMatrix = FloatArray(16)
        val mvpMatrix = FloatArray(16)
        val normalMatrix = FloatArray(9)

        // 1. Draw 3D Graduation Cap Emblem at Top (Y = +11.0)
        drawElementAt(gradCapMesh, 0f, 11.0f, posHandle, normHandle, colorHandle, baseModelMatrix, viewMatrix, projMatrix, mvpHandle, modelHandle, normMatrixHandle, elementModelMatrix, tempModelMatrix, mvpMatrix, normalMatrix)

        // 2. Draw Line 1: "AGENTIC" (Y = +1.5)
        for (item in line1Letters) {
            drawElementAt(item.first, item.second, 1.5f, posHandle, normHandle, colorHandle, baseModelMatrix, viewMatrix, projMatrix, mvpHandle, modelHandle, normMatrixHandle, elementModelMatrix, tempModelMatrix, mvpMatrix, normalMatrix)
        }

        // 3. Draw Line 2: "CLASSROOM" (Y = -7.5)
        for (item in line2Letters) {
            drawElementAt(item.first, item.second, -7.5f, posHandle, normHandle, colorHandle, baseModelMatrix, viewMatrix, projMatrix, mvpHandle, modelHandle, normMatrixHandle, elementModelMatrix, tempModelMatrix, mvpMatrix, normalMatrix)
        }
    }

    private fun drawElementAt(
        mesh: CustomMesh3D,
        x: Float,
        y: Float,
        posHandle: Int,
        normHandle: Int,
        colorHandle: Int,
        baseModelMatrix: FloatArray,
        viewMatrix: FloatArray,
        projMatrix: FloatArray,
        mvpHandle: Int,
        modelHandle: Int,
        normMatrixHandle: Int,
        elementModelMatrix: FloatArray,
        tempModelMatrix: FloatArray,
        mvpMatrix: FloatArray,
        normalMatrix: FloatArray
    ) {
        Matrix.setIdentityM(elementModelMatrix, 0)
        Matrix.translateM(elementModelMatrix, 0, x, y, 0f)

        Matrix.multiplyMM(tempModelMatrix, 0, baseModelMatrix, 0, elementModelMatrix, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, tempModelMatrix, 0)

        // Build Normal Matrix (Upper 3x3 of Model Matrix)
        normalMatrix[0] = tempModelMatrix[0]; normalMatrix[1] = tempModelMatrix[1]; normalMatrix[2] = tempModelMatrix[2]
        normalMatrix[3] = tempModelMatrix[4]; normalMatrix[4] = tempModelMatrix[5]; normalMatrix[5] = tempModelMatrix[6]
        normalMatrix[6] = tempModelMatrix[8]; normalMatrix[7] = tempModelMatrix[9]; normalMatrix[8] = tempModelMatrix[10]
        GLES20.glUniformMatrix3fv(normMatrixHandle, 1, false, normalMatrix, 0)

        val finalTemp = FloatArray(16)
        Matrix.multiplyMM(finalTemp, 0, viewMatrix, 0, tempModelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, finalTemp, 0)

        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0)

        mesh.draw(posHandle, normHandle, colorHandle)
    }

    // --- EMBLEM & LETTER MESH BUILDERS ---

    private fun createExtrudedMesh(front2D: FloatArray, sideIndices: ShortArray, frontTriangles: ShortArray): CustomMesh3D {
        val vertCount2D = front2D.size / 2
        val vList = mutableListOf<Float>()
        val nList = mutableListOf<Float>()
        val cList = mutableListOf<Float>()
        val iList = mutableListOf<Short>()

        // Primary Metallic Front Color (#00E5FF Cyan)
        val frontColor = floatArrayOf(0.0f, 0.90f, 1.0f, 1.0f)
        // Secondary Dark Metallic Side Color (#004D73 Slate)
        val sideColor = floatArrayOf(0.0f, 0.30f, 0.45f, 1.0f)

        // 1. Front Vertices (z = +1.0)
        for (i in 0 until vertCount2D) {
            vList.add(front2D[i * 2]); vList.add(front2D[i * 2 + 1]); vList.add(1.0f)
            nList.add(0f); nList.add(0f); nList.add(1.0f)
            cList.add(frontColor[0]); cList.add(frontColor[1]); cList.add(frontColor[2]); cList.add(frontColor[3])
        }

        // 2. Back Vertices (z = -1.0)
        for (i in 0 until vertCount2D) {
            vList.add(front2D[i * 2]); vList.add(front2D[i * 2 + 1]); vList.add(-1.0f)
            nList.add(0f); nList.add(0f); nList.add(-1.0f)
            cList.add(sideColor[0]); cList.add(sideColor[1]); cList.add(sideColor[2]); cList.add(sideColor[3])
        }

        // 3. Side Wall Vertices (for crisp side normals)
        val sideStartIdx = (vertCount2D * 2).toShort()
        for (i in 0 until vertCount2D) {
            val nextI = (i + 1) % vertCount2D
            val x0 = front2D[i * 2];     val y0 = front2D[i * 2 + 1]
            val x1 = front2D[nextI * 2]; val y1 = front2D[nextI * 2 + 1]

            val dx = x1 - x0
            val dy = y1 - y0
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-5f)
            val nx = dy / len
            val ny = -dx / len

            vList.add(x0); vList.add(y0); vList.add(1.0f)
            nList.add(nx); nList.add(ny); nList.add(0f)
            cList.add(sideColor[0]); cList.add(sideColor[1]); cList.add(sideColor[2]); cList.add(sideColor[3])

            vList.add(x1); vList.add(y1); vList.add(1.0f)
            nList.add(nx); nList.add(ny); nList.add(0f)
            cList.add(sideColor[0]); cList.add(sideColor[1]); cList.add(sideColor[2]); cList.add(sideColor[3])

            vList.add(x0); vList.add(y0); vList.add(-1.0f)
            nList.add(nx); nList.add(ny); nList.add(0f)
            cList.add(sideColor[0]); cList.add(sideColor[1]); cList.add(sideColor[2]); cList.add(sideColor[3])

            vList.add(x1); vList.add(y1); vList.add(-1.0f)
            nList.add(nx); nList.add(ny); nList.add(0f)
            cList.add(sideColor[0]); cList.add(sideColor[1]); cList.add(sideColor[2]); cList.add(sideColor[3])

            val base = (sideStartIdx + i * 4).toShort()
            iList.add(base); iList.add((base + 1).toShort()); iList.add((base + 2).toShort())
            iList.add((base + 1).toShort()); iList.add((base + 3).toShort()); iList.add((base + 2).toShort())
        }

        // Front Triangles
        for (idx in frontTriangles) {
            iList.add(idx)
        }

        // Back Triangles
        val offset = vertCount2D.toShort()
        for (idx in frontTriangles) {
            iList.add((idx + offset).toShort())
        }

        return CustomMesh3D(vList.toFloatArray(), nList.toFloatArray(), cList.toFloatArray(), iList.toShortArray())
    }

    private fun buildGraduationCap(): CustomMesh3D {
        val domeBezier = sampleArcBezier(0f, -1f, 8f, 5f, 0f, 180f, 12)
        val vList = mutableListOf<Float>()
        val nList = mutableListOf<Float>()
        val cList = mutableListOf<Float>()

        val goldColor = floatArrayOf(1.0f, 0.82f, 0.10f, 1.0f)

        // Diamond Plate
        vList.addAll(listOf(0f, 4f, 1.5f, 12f, 0f, 1.5f, 0f, -4f, 1.5f, -12f, 0f, 1.5f))
        for (i in 0..3) {
            nList.addAll(listOf(0f, 0f, 1f))
            cList.addAll(listOf(goldColor[0], goldColor[1], goldColor[2], goldColor[3]))
        }

        vList.addAll(listOf(0f, 4f, -1.5f, 12f, 0f, -1.5f, 0f, -4f, -1.5f, -12f, 0f, -1.5f))
        for (i in 0..3) {
            nList.addAll(listOf(0f, 0f, -1f))
            cList.addAll(listOf(goldColor[0]*0.7f, goldColor[1]*0.7f, goldColor[2]*0.7f, 1f))
        }

        for (pt in domeBezier) {
            vList.add(pt.first); vList.add(pt.second); vList.add(1f)
            nList.addAll(listOf(0f, 1f, 0.5f))
            cList.addAll(listOf(goldColor[0], goldColor[1], goldColor[2], 1f))
        }

        val idxs = shortArrayOf(
            0,1,2, 0,2,3, 4,6,5, 4,7,6, 0,3,7, 0,7,4, 1,5,6, 1,6,2,
            8,9,10, 8,10,11, 12,14,13, 12,15,14
        )
        return CustomMesh3D(vList.toFloatArray(), nList.toFloatArray(), cList.toFloatArray(), idxs)
    }

    private fun buildLetterM(): CustomMesh3D {
        val verts = CharMVertex.clone()
        val count = verts.size / 3
        val norms = FloatArray(verts.size)
        val colors = FloatArray(count * 4)

        val frontC = floatArrayOf(0.0f, 0.90f, 1.0f, 1.0f)
        val sideC  = floatArrayOf(0.0f, 0.30f, 0.45f, 1.0f)

        for (i in 0 until count) {
            val z = verts[i * 3 + 2]
            val isFront = z > 0f
            norms[i * 3] = 0f; norms[i * 3 + 1] = 0f; norms[i * 3 + 2] = if (isFront) 1f else -1f

            val c = if (isFront) frontC else sideC
            colors[i * 4] = c[0]; colors[i * 4 + 1] = c[1]; colors[i * 4 + 2] = c[2]; colors[i * 4 + 3] = c[3]
        }

        val idxs = shortArrayOf(
            0,1,3, 1,2,3, 2,4,5, 4,6,5, 2,5,6, 2,6,7, 7,8,9, 8,11,9, 9,11,12, 10,11,12, 10,12,13,
            14,17,15, 15,17,16, 16,19,18, 18,19,20, 21,22,23, 22,23,25, 23,25,26, 24,26,27,
            0,3,17, 0,17,14, 1,0,14, 1,14,15, 4,1,15, 4,15,18, 12,9,23, 12,23,26, 13,12,26, 13,26,27, 10,13,27, 10,27,24
        )
        return CustomMesh3D(verts, norms, colors, idxs)
    }

    private fun buildLetterA(): CustomMesh3D {
        val shape2D = floatArrayOf(
            -3f,-4f,  -1f,-4f,  0f,4f,  -1f,4f,  1f,-4f,  3f,-4f,  1f,4f,  0f,4f
        )
        val frontTris = shortArrayOf(0,1,2, 0,2,3, 4,5,6, 4,6,7)
        return createExtrudedMesh(shape2D, shortArrayOf(), frontTris)
    }

    private fun buildLetterG(): CustomMesh3D {
        val arcPts = sampleArcBezier(0f, 0f, 3.5f, 4f, 40f, 320f, 10)
        val shape2D = mutableListOf<Float>()
        for (pt in arcPts) { shape2D.add(pt.first); shape2D.add(pt.second) }
        shape2D.addAll(listOf(0f,-1f, 3f,-1f, 3f,0.5f, 0f,0.5f))

        val frontTris = shortArrayOf(0,1,2, 0,2,3, 0,3,4, 0,4,5, 0,5,6, 0,6,7, 8,9,10, 8,10,11)
        return createExtrudedMesh(shape2D.toFloatArray(), shortArrayOf(), frontTris)
    }

    private fun buildLetterC(): CustomMesh3D {
        val arcPts = sampleArcBezier(0f, 0f, 3.5f, 4f, 35f, 325f, 10)
        val shape2D = mutableListOf<Float>()
        for (pt in arcPts) { shape2D.add(pt.first); shape2D.add(pt.second) }

        val frontTris = shortArrayOf(0,1,2, 0,2,3, 0,3,4, 0,4,5, 0,5,6, 0,6,7, 0,7,8)
        return createExtrudedMesh(shape2D.toFloatArray(), shortArrayOf(), frontTris)
    }

    private fun buildLetterS(): CustomMesh3D {
        val topArc = sampleArcBezier(0f, 2f, 2.5f, 2f, 0f, 200f, 6)
        val botArc = sampleArcBezier(0f, -2f, 2.5f, 2f, 180f, 360f, 6)
        val shape2D = mutableListOf<Float>()

        for (pt in topArc) { shape2D.add(pt.first); shape2D.add(pt.second) }
        for (pt in botArc) { shape2D.add(pt.first); shape2D.add(pt.second) }

        val frontTris = shortArrayOf(0,1,2, 0,2,3, 0,3,4, 5,6,7, 5,7,8, 5,8,9)
        return createExtrudedMesh(shape2D.toFloatArray(), shortArrayOf(), frontTris)
    }

    private fun buildLetterR(): CustomMesh3D {
        val bezierPts = sampleArcBezier(1.5f, 2.2f, 2.5f, 2.2f, 270f, 90f, 6)
        val shape2D = mutableListOf<Float>()

        shape2D.addAll(listOf(-2.5f,-4f, -0.8f,-4f, -0.8f,4.5f, -2.5f,4.5f))
        for (pt in bezierPts) { shape2D.add(pt.first); shape2D.add(pt.second) }
        shape2D.addAll(listOf(0f,0f, 2.5f,-4f, 3.8f,-4f, 1.3f,0f))

        val frontTris = shortArrayOf(0,1,2, 0,2,3, 4,5,6, 4,6,7, 8,9,10, 8,10,11)
        return createExtrudedMesh(shape2D.toFloatArray(), shortArrayOf(), frontTris)
    }

    private fun buildLetterO(): CustomMesh3D {
        val outerArc = sampleArcBezier(0f, 0f, 3.2f, 4f, 0f, 360f, 12)
        val shape2D = mutableListOf<Float>()

        for (pt in outerArc) { shape2D.add(pt.first); shape2D.add(pt.second) }

        val frontTris = shortArrayOf(0,1,2, 0,2,3, 0,3,4, 0,4,5, 0,5,6, 0,6,7, 0,7,8, 0,8,9, 0,9,10)
        return createExtrudedMesh(shape2D.toFloatArray(), shortArrayOf(), frontTris)
    }

    private fun buildLetterE(): CustomMesh3D {
        val shape2D = floatArrayOf(
            -2.5f,-4f,  -0.8f,-4f,  -0.8f,4f,  -2.5f,4f,
            -0.8f,2.5f,  2.5f,2.5f,  2.5f,4f,  -0.8f,4f,
            -0.8f,-0.7f, 2.0f,-0.7f, 2.0f,0.7f, -0.8f,0.7f,
            -0.8f,-4f,   2.5f,-4f,   2.5f,-2.5f, -0.8f,-2.5f
        )
        val frontTris = shortArrayOf(0,1,2, 0,2,3, 4,5,6, 4,6,7, 8,9,10, 8,10,11, 12,13,14, 12,14,15)
        return createExtrudedMesh(shape2D, shortArrayOf(), frontTris)
    }

    private fun buildLetterN(): CustomMesh3D {
        val shape2D = floatArrayOf(
            -2.5f,-4f, -1.0f,-4f, -1.0f,4f, -2.5f,4f,
             1.0f,-4f,  2.5f,-4f,  2.5f,4f,  1.0f,4f,
            -1.0f, 2f,  1.0f,-4f,  2.5f,-4f,  0.5f, 2f
        )
        val frontTris = shortArrayOf(0,1,2, 0,2,3, 4,5,6, 4,6,7, 8,9,10, 8,10,11)
        return createExtrudedMesh(shape2D, shortArrayOf(), frontTris)
    }

    private fun buildLetterT(): CustomMesh3D {
        val shape2D = floatArrayOf(
            -1.0f,-4f,  1.0f,-4f,  1.0f,4f, -1.0f,4f,
            -3.0f,2.5f, 3.0f,2.5f, 3.0f,4f, -3.0f,4f
        )
        val frontTris = shortArrayOf(0,1,2, 0,2,3, 4,5,6, 4,6,7)
        return createExtrudedMesh(shape2D, shortArrayOf(), frontTris)
    }

    private fun buildLetterI(): CustomMesh3D {
        val shape2D = floatArrayOf(
            -1.2f,-4f,  1.2f,-4f,  1.2f,4f, -1.2f,4f
        )
        val frontTris = shortArrayOf(0,1,2, 0,2,3)
        return createExtrudedMesh(shape2D, shortArrayOf(), frontTris)
    }

    private fun buildLetterL(): CustomMesh3D {
        val shape2D = floatArrayOf(
            -2.5f,-4f, -0.8f,-4f, -0.8f,4f, -2.5f,4f,
            -0.8f,-4f,  2.5f,-4f,  2.5f,-2.5f, -0.8f,-2.5f
        )
        val frontTris = shortArrayOf(0,1,2, 0,2,3, 4,5,6, 4,6,7)
        return createExtrudedMesh(shape2D, shortArrayOf(), frontTris)
    }
}
