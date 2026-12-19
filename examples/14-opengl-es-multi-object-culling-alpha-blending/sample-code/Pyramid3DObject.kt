package com.example.opengl.lesson14

/**
 * A square-based pyramid with four triangular side faces.
 * The apex is at (0, 2, 0); the base lies in the y = -1 plane.
 */
class Pyramid3DObject : ColoredMeshObject(
    vertices = PYRAMID_VERTICES,
    rgba = floatArrayOf(1f, 0f, 0f, 1f)
) {
    companion object {
        val PYRAMID_VERTICES = floatArrayOf(
            // Front: apex, front-left, front-right
             0f,  2f,  0f,
            -1f, -1f,  1f,
             1f, -1f,  1f,

            // Right: apex, front-right, back-right
             0f,  2f,  0f,
             1f, -1f,  1f,
             1f, -1f, -1f,

            // Back: apex, back-right, back-left
             0f,  2f,  0f,
             1f, -1f, -1f,
            -1f, -1f, -1f,

            // Left: apex, back-left, front-left
             0f,  2f,  0f,
            -1f, -1f, -1f,
            -1f, -1f,  1f
        )
    }
}
