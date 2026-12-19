package com.example.texturemapping;

/**
 * Generates texture coordinates for a latitude/longitude sphere and a
 * sectioned connector. Output is row-major, with two floats (u,v) per vertex.
 * Vertex ordering must match the geometry generator exactly.
 */
public final class TextureCoordinates {
    private TextureCoordinates() { }

    public static float[] createSphereUv(
            int latitudeSegments,
            int longitudeSegments,
            boolean flipV
    ) {
        validateSegments(latitudeSegments, longitudeSegments);
        int vertexCount = checkedVertexCount(latitudeSegments, longitudeSegments);
        float[] uv = new float[vertexCount * 2];
        int index = 0;

        for (int row = 0; row <= latitudeSegments; row++) {
            float rowFraction = row / (float) latitudeSegments;
            float v = flipV ? 1f - rowFraction : rowFraction;

            for (int column = 0; column <= longitudeSegments; column++) {
                float u = column / (float) longitudeSegments;
                uv[index++] = u;
                uv[index++] = v;
            }
        }
        return uv;
    }

    /**
     * Creates UVs for a connector whose vertices are ordered by section
     * first and longitude column second. The final section reaches v=1.
     */
    public static float[] createConnectorUv(
            int sectionCount,
            int longitudeSegments,
            boolean flipV
    ) {
        validateSegments(sectionCount, longitudeSegments);
        int vertexCount = checkedVertexCount(sectionCount, longitudeSegments);
        float[] uv = new float[vertexCount * 2];
        int index = 0;

        for (int section = 0; section <= sectionCount; section++) {
            float sectionFraction = section / (float) sectionCount;
            float v = flipV ? 1f - sectionFraction : sectionFraction;

            for (int column = 0; column <= longitudeSegments; column++) {
                float u = column / (float) longitudeSegments;
                uv[index++] = u;
                uv[index++] = v;
            }
        }
        return uv;
    }

    private static void validateSegments(int verticalSegments, int longitudeSegments) {
        if (verticalSegments <= 0 || longitudeSegments <= 0) {
            throw new IllegalArgumentException("segment counts must be positive");
        }
        checkedVertexCount(verticalSegments, longitudeSegments);
    }

    private static int checkedVertexCount(int verticalSegments, int longitudeSegments) {
        long vertexCount = ((long) verticalSegments + 1L)
                * ((long) longitudeSegments + 1L);
        if (vertexCount > Integer.MAX_VALUE / 2) {
            throw new IllegalArgumentException("mesh is too large for a Java float array");
        }
        return (int) vertexCount;
    }
}
