package com.example.test

import android.opengl.GLES20
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.sqrt

class ImperialLogo3D {

    companion object {
        fun sampleQuadraticBezier(
            p0: Pair<Float, Float>,
            p1: Pair<Float, Float>,
            p2: Pair<Float, Float>,
            steps: Int = 10
        ): List<Pair<Float, Float>> {
            val pts = mutableListOf<Pair<Float, Float>>()
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val u = 1f - t
                val x = u * u * p0.first + 2f * u * t * p1.first + t * t * p2.first
                val y = u * u * p0.second + 2f * u * t * p1.second + t * t * p2.second
                pts.add(Pair(x, y))
            }
            return pts
        }

        // --- LETTER 'M' VERTICES (Assignment Spec Diagram) ---
        val CharMVertex = floatArrayOf(
            // Front face (z = +1.0)
            -7.0f, -5.0f, 1.0f, // 0
            -5.0f,  5.0f, 1.0f, // 1
            -3.0f,  1.0f, 1.0f, // 2
            -4.0f, -5.0f, 1.0f, // 3
            -2.0f,  5.0f, 1.0f, // 4
             0.0f, -1.0f, 1.0f, // 5
            -1.0f, -5.0f, 1.0f, // 6
             1.0f, -5.0f, 1.0f, // 7
             0.0f, -1.0f, 1.0f, // 8
             2.0f,  5.0f, 1.0f, // 9
             4.0f, -5.0f, 1.0f, // 10
             3.0f,  1.0f, 1.0f, // 11
             5.0f,  5.0f, 1.0f, // 12
             7.0f, -5.0f, 1.0f, // 13

            // Back face (z = -1.0)
            -7.0f, -5.0f, -1.0f, // 14
            -5.0f,  5.0f, -1.0f, // 15
            -3.0f,  1.0f, -1.0f, // 16
            -4.0f, -5.0f, -1.0f, // 17
            -2.0f,  5.0f, -1.0f, // 18
             0.0f, -1.0f, -1.0f, // 19
            -1.0f, -5.0f, -1.0f, // 20
             1.0f, -5.0f, -1.0f, // 21
             0.0f, -1.0f, -1.0f, // 22
             2.0f,  5.0f, -1.0f, // 23
             4.0f, -5.0f, -1.0f, // 24
             3.0f,  1.0f, -1.0f, // 25
             5.0f,  5.0f, -1.0f, // 26
             7.0f, -5.0f, -1.0f  // 27
        )
    }

    class LetterMesh(
        val vertices: FloatArray,
        val normals: FloatArray,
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

        val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2).run {
            order(ByteOrder.nativeOrder())
            asShortBuffer().apply { put(indices); position(0) }
        }

        fun draw(posHandle: Int, normHandle: Int) {
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 12, vertexBuffer)

            GLES20.glEnableVertexAttribArray(normHandle)
            GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, 12, normalBuffer)

            GLES20.glDrawElements(GLES20.GL_TRIANGLES, indices.size, GLES20.GL_UNSIGNED_SHORT, indexBuffer)

            GLES20.glDisableVertexAttribArray(posHandle)
            GLES20.glDisableVertexAttribArray(normHandle)
        }
    }

    private val meshI: LetterMesh = buildLetterI()
    private val meshM: LetterMesh = buildLetterM()
    private val meshP: LetterMesh = buildLetterP()
    private val meshE: LetterMesh = buildLetterE()
    private val meshR: LetterMesh = buildLetterR()
    private val meshA: LetterMesh = buildLetterA()
    private val meshL: LetterMesh = buildLetterL()

    // 8 Letters forming "IMPERIAL"
    private val wordLetters = arrayOf(
        Pair(meshI, -45.0f), // I
        Pair(meshM, -34.0f), // M
        Pair(meshP, -20.0f), // P
        Pair(meshE,  -8.0f), // E
        Pair(meshR,   4.0f), // R
        Pair(meshI,  16.0f), // I
        Pair(meshA,  25.0f), // A
        Pair(meshL,  37.0f)  // L
    )

    fun drawWord(
        posHandle: Int,
        normHandle: Int,
        baseModelMatrix: FloatArray,
        viewMatrix: FloatArray,
        projMatrix: FloatArray,
        mvpHandle: Int,
        modelHandle: Int
    ) {
        val letterModelMatrix = FloatArray(16)
        val tempMatrix = FloatArray(16)
        val mvpMatrix = FloatArray(16)

        for (item in wordLetters) {
            val mesh = item.first
            val xOffset = item.second

            // Apply X translation for letter spacing
            Matrix.setIdentityM(letterModelMatrix, 0)
            Matrix.translateM(letterModelMatrix, 0, xOffset, 0f, 0f)

            // Multiply with base rotation/scale model matrix
            Matrix.multiplyMM(tempMatrix, 0, baseModelMatrix, 0, letterModelMatrix, 0)

            // Send Model Matrix to GPU for lighting
            GLES20.glUniformMatrix4fv(modelHandle, 1, false, tempMatrix, 0)

            // Combine MVP = Projection * View * Model
            val finalTemp = FloatArray(16)
            Matrix.multiplyMM(finalTemp, 0, viewMatrix, 0, tempMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, finalTemp, 0)

            GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0)

            // Draw current letter mesh
            mesh.draw(posHandle, normHandle)
        }
    }

    // --- MESH BUILDERS ---

    private fun buildLetterI(): LetterMesh {
        val verts = floatArrayOf(
            -1.5f, -5f,  1f,   1.5f, -5f,  1f,   1.5f,  5f,  1f,  -1.5f,  5f,  1f, // Front
            -1.5f, -5f, -1f,   1.5f, -5f, -1f,   1.5f,  5f, -1f,  -1.5f,  5f, -1f  // Back
        )
        val norms = calculateNormals(verts)
        val idxs = shortArrayOf(
            0,1,2, 0,2,3,
            4,6,5, 4,7,6,
            0,3,7, 0,7,4,
            1,5,6, 1,6,2,
            3,2,6, 3,6,7,
            0,4,5, 0,5,1
        )
        return LetterMesh(verts, norms, idxs)
    }

    private fun buildLetterM(): LetterMesh {
        val verts = CharMVertex.clone()
        val norms = calculateNormals(verts)
        val idxs = shortArrayOf(
            // Front triangles
            0,1,3, 1,2,3, 2,4,5, 4,6,5, 2,5,6, 2,6,7,
            7,8,9, 8,11,9, 9,11,12, 10,11,12, 10,12,13,
            // Back triangles
            14,17,15, 15,17,16, 16,19,18, 18,19,20,
            21,22,23, 22,23,25, 23,25,26, 24,26,27,
            // Sides
            0,3,17, 0,17,14, 1,0,14, 1,14,15, 4,1,15, 4,15,18,
            12,9,23, 12,23,26, 13,12,26, 13,26,27, 10,13,27, 10,27,24
        )
        return LetterMesh(verts, norms, idxs)
    }

    private fun buildLetterP(): LetterMesh {
        // Spine + Quadratic Bézier Curve loop
        val bezierPts = sampleQuadraticBezier(
            Pair(1.5f, 5f),
            Pair(5.5f, 2.5f),
            Pair(1.5f, 0f),
            8
        )

        val vList = mutableListOf<Float>()
        // Spine front
        vList.addAll(listOf(-1.5f,-5f,1f, 1.5f,-5f,1f, 1.5f,5f,1f, -1.5f,5f,1f))
        // Curve loop front
        for (pt in bezierPts) {
            vList.add(pt.first); vList.add(pt.second); vList.add(1f)
        }

        // Spine back
        vList.addAll(listOf(-1.5f,-5f,-1f, 1.5f,-5f,-1f, 1.5f,5f,-1f, -1.5f,5f,-1f))
        // Curve loop back
        for (pt in bezierPts) {
            vList.add(pt.first); vList.add(pt.second); vList.add(-1f)
        }

        val verts = vList.toFloatArray()
        val norms = calculateNormals(verts)

        val iList = mutableListOf<Short>()
        // Spine front/back
        iList.addAll(listOf(0,1,2, 0,2,3, 4,6,5, 4,7,6))

        // Loop triangles front
        val frontStart = 4
        for (k in 0 until bezierPts.size - 1) {
            iList.add(2.toShort())
            iList.add((frontStart + k).toShort())
            iList.add((frontStart + k + 1).toShort())
        }

        // Loop triangles back
        val backStart = frontStart + bezierPts.size + 4
        for (k in 0 until bezierPts.size - 1) {
            iList.add((frontStart + 4 + 2).toShort())
            iList.add((backStart + k + 1).toShort())
            iList.add((backStart + k).toShort())
        }

        // Sides
        iList.addAll(listOf(0,3,7, 0,7,4, 0,4,5, 0,5,1))

        return LetterMesh(verts, norms, iList.toShortArray())
    }

    private fun buildLetterR(): LetterMesh {
        // Similar to P + Sloped Right Leg
        val pMesh = buildLetterP()
        val legVerts = floatArrayOf(
            0.5f, 0f, 1f,  3.5f,-5f, 1f,  5.0f,-5f, 1f,  2.0f, 0f, 1f,
            0.5f, 0f,-1f,  3.5f,-5f,-1f,  5.0f,-5f,-1f,  2.0f, 0f,-1f
        )

        val combinedVerts = pMesh.vertices + legVerts
        val combinedNorms = calculateNormals(combinedVerts)

        val legStart = (pMesh.vertices.size / 3).toShort()
        val legIdxs = shortArrayOf(
            legStart, (legStart+1).toShort(), (legStart+2).toShort(),
            legStart, (legStart+2).toShort(), (legStart+3).toShort(),
            (legStart+4).toShort(), (legStart+6).toShort(), (legStart+5).toShort(),
            (legStart+4).toShort(), (legStart+7).toShort(), (legStart+6).toShort()
        )

        val combinedIdxs = pMesh.indices + legIdxs
        return LetterMesh(combinedVerts, combinedNorms, combinedIdxs)
    }

    private fun buildLetterE(): LetterMesh {
        val verts = floatArrayOf(
            // Spine
            -2.5f,-5f, 1f,  -0.5f,-5f, 1f,  -0.5f, 5f, 1f,  -2.5f, 5f, 1f,
            -2.5f,-5f,-1f,  -0.5f,-5f,-1f,  -0.5f, 5f,-1f,  -2.5f, 5f,-1f,
            // Top bar
            -0.5f, 3.2f, 1f,  2.5f, 3.2f, 1f,  2.5f, 5f, 1f,  -0.5f, 5f, 1f,
            -0.5f, 3.2f,-1f,  2.5f, 3.2f,-1f,  2.5f, 5f,-1f,  -0.5f, 5f,-1f,
            // Middle bar
            -0.5f,-0.9f, 1f,  2.0f,-0.9f, 1f,  2.0f, 0.9f, 1f,  -0.5f, 0.9f, 1f,
            -0.5f,-0.9f,-1f,  2.0f,-0.9f,-1f,  2.0f, 0.9f,-1f,  -0.5f, 0.9f,-1f,
            // Bottom bar
            -0.5f,-5f, 1f,  2.5f,-5f, 1f,  2.5f,-3.2f, 1f,  -0.5f,-3.2f, 1f,
            -0.5f,-5f,-1f,  2.5f,-5f,-1f,  2.5f,-3.2f,-1f,  -0.5f,-3.2f,-1f
        )
        val norms = calculateNormals(verts)
        val idxs = shortArrayOf(
            0,1,2, 0,2,3, 4,6,5, 4,7,6,
            8,9,10, 8,10,11, 12,14,13, 12,15,14,
            16,17,18, 16,18,19, 20,22,21, 20,23,22,
            24,25,26, 24,26,27, 28,30,29, 28,31,30
        )
        return LetterMesh(verts, norms, idxs)
    }

    private fun buildLetterA(): LetterMesh {
        val verts = floatArrayOf(
            // Left leg
            -3.5f,-5f, 1f,  -1.5f,-5f, 1f,   0.0f, 5f, 1f,  -1.0f, 5f, 1f,
            -3.5f,-5f,-1f,  -1.5f,-5f,-1f,   0.0f, 5f,-1f,  -1.0f, 5f,-1f,
            // Right leg
            1.5f,-5f, 1f,   3.5f,-5f, 1f,   1.0f, 5f, 1f,   0.0f, 5f, 1f,
            1.5f,-5f,-1f,   3.5f,-5f,-1f,   1.0f, 5f,-1f,   0.0f, 5f,-1f,
            // Crossbar
            -1.2f,-1f, 1f,   1.2f,-1f, 1f,   1.0f, 0.5f, 1f, -1.0f, 0.5f, 1f,
            -1.2f,-1f,-1f,   1.2f,-1f,-1f,   1.0f, 0.5f,-1f, -1.0f, 0.5f,-1f
        )
        val norms = calculateNormals(verts)
        val idxs = shortArrayOf(
            0,1,2, 0,2,3, 4,6,5, 4,7,6,
            8,9,10, 8,10,11, 12,14,13, 12,15,14,
            16,17,18, 16,18,19, 20,22,21, 20,23,22
        )
        return LetterMesh(verts, norms, idxs)
    }

    private fun buildLetterL(): LetterMesh {
        val verts = floatArrayOf(
            // Vertical spine
            -2.5f,-5f, 1f,  -0.5f,-5f, 1f,  -0.5f, 5f, 1f,  -2.5f, 5f, 1f,
            -2.5f,-5f,-1f,  -0.5f,-5f,-1f,  -0.5f, 5f,-1f,  -2.5f, 5f,-1f,
            // Bottom horizontal bar
            -0.5f,-5f, 1f,   2.5f,-5f, 1f,   2.5f,-3.2f, 1f, -0.5f,-3.2f, 1f,
            -0.5f,-5f,-1f,   2.5f,-5f,-1f,   2.5f,-3.2f,-1f, -0.5f,-3.2f,-1f
        )
        val norms = calculateNormals(verts)
        val idxs = shortArrayOf(
            0,1,2, 0,2,3, 4,6,5, 4,7,6,
            8,9,10, 8,10,11, 12,14,13, 12,15,14
        )
        return LetterMesh(verts, norms, idxs)
    }

    private fun calculateNormals(verts: FloatArray): FloatArray {
        val count = verts.size / 3
        val norms = FloatArray(verts.size)
        for (i in 0 until count) {
            val z = verts[i * 3 + 2]
            // Front face normals point out (+Z), Back face normals point back (-Z)
            val nz = if (z >= 0f) 1.0f else -1.0f
            norms[i * 3] = 0f
            norms[i * 3 + 1] = 0f
            norms[i * 3 + 2] = nz
        }
        return norms
    }
}
