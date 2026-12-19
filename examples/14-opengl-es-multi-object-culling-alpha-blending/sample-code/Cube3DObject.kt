package com.example.opengl.lesson14

/**
 * A 2 x 2 x 2 cube centred at the origin. Every face is two outward-wound
 * triangles, for 36 vertices total.
 */
class Cube3DObject : ColoredMeshObject(
    vertices = CUBE_VERTICES,
    rgba = floatArrayOf(0f, 0f, 1f, 0.55f)
) {
    companion object {
        val CUBE_VERTICES = floatArrayOf(
            // Front (+Z)
            -1f, -1f,  1f,   1f, -1f,  1f,   1f,  1f,  1f,
            -1f, -1f,  1f,   1f,  1f,  1f,  -1f,  1f,  1f,

            // Back (-Z)
             1f, -1f, -1f,  -1f, -1f, -1f,  -1f,  1f, -1f,
             1f, -1f, -1f,  -1f,  1f, -1f,   1f,  1f, -1f,

            // Left (-X)
            -1f, -1f, -1f,  -1f, -1f,  1f,  -1f,  1f,  1f,
            -1f, -1f, -1f,  -1f,  1f,  1f,  -1f,  1f, -1f,

            // Right (+X)
             1f, -1f,  1f,   1f, -1f, -1f,   1f,  1f, -1f,
             1f, -1f,  1f,   1f,  1f, -1f,   1f,  1f,  1f,

            // Top (+Y)
            -1f,  1f,  1f,   1f,  1f,  1f,   1f,  1f, -1f,
            -1f,  1f,  1f,   1f,  1f, -1f,  -1f,  1f, -1f,

            // Bottom (-Y)
            -1f, -1f, -1f,   1f, -1f, -1f,   1f, -1f,  1f,
            -1f, -1f, -1f,   1f, -1f,  1f,  -1f, -1f,  1f
        )
    }
}
