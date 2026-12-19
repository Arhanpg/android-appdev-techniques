package com.bennyplo.designgraphicswithopengl;

/**
 * Static non-indexed triangle-list geometry for the course's square pyramid.
 * Four side faces x three vertices = twelve submitted vertices.
 * Positions are repeated between faces because each face has its own UVs.
 */
public final class PyramidMesh {
    private PyramidMesh() { }

    public static final int COMPONENTS_PER_POSITION = 3;
    public static final int COMPONENTS_PER_UV = 2;
    public static final int FACE_COUNT = 4;
    public static final int VERTEX_COUNT = FACE_COUNT * 3;

    // Face order: front (A,B,C), right (A,C,D), back (A,D,E), left (A,E,B).
    public static final float[] VERTICES = {
            // Front
             0.0f,  1.0f,  0.0f,
            -1.0f, -1.0f,  1.0f,
             1.0f, -1.0f,  1.0f,

            // Right
             0.0f,  1.0f,  0.0f,
             1.0f, -1.0f,  1.0f,
             1.0f, -1.0f, -1.0f,

            // Back
             0.0f,  1.0f,  0.0f,
             1.0f, -1.0f, -1.0f,
            -1.0f, -1.0f, -1.0f,

            // Left
             0.0f,  1.0f,  0.0f,
            -1.0f, -1.0f, -1.0f,
            -1.0f, -1.0f,  1.0f
    };

    // Every face maps the full image: top-centre at apex, lower corners at base.
    public static final float[] UVS = {
            // Front: A, B, C
            0.5f, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f,

            // Right: A, C, D
            0.5f, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f,

            // Back: A, D, E
            0.5f, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f,

            // Left: A, E, B — UVs follow this face's actual vertex order.
            0.5f, 0.0f, 1.0f, 1.0f, 0.0f, 1.0f
    };

    public static float[] copyVertices() {
        return VERTICES.clone();
    }

    public static float[] copyUvs() {
        return UVS.clone();
    }
}
