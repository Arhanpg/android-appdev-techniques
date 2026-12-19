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
        int vertexCount = (latitudeSegments + 1) * (longitudeSegments + 1);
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
        int vertexCount = (sectionCount + 1) * (longitudeSegments + 1);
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
        long vertexCount = (long) (verticalSegments + 1) * (longitudeSegments + 1);
        if (vertexCount > Integer.MAX_VALUE / 2) {
            throw new IllegalArgumentException("mesh is too large for a Java float array");
        }
    }
}
