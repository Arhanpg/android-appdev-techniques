package com.example.texturemapping;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class TextureCoordinatesTest {
    private static final float EPS = 1.0e-6f;

    @Test
    public void sphereGridIncludesBothUvEndpoints() {
        float[] uv = TextureCoordinates.createSphereUv(2, 4, false);
        assertEquals(2 * 3 * 5, uv.length);
        assertEquals(0f, uv[0], EPS);
        assertEquals(0f, uv[1], EPS);
        int lastVertex = (3 * 5 - 1) * 2;
        assertEquals(1f, uv[lastVertex], EPS);
        assertEquals(1f, uv[lastVertex + 1], EPS);
    }

    @Test
    public void longitudeSeamUsesUZeroAndUOne() {
        float[] uv = TextureCoordinates.createSphereUv(1, 4, false);
        assertEquals(0f, uv[0], EPS);
        assertEquals(1f, uv[8], EPS);
    }

    @Test
    public void flipVReversesOnlyVerticalCoordinates() {
        float[] normal = TextureCoordinates.createSphereUv(2, 2, false);
        float[] flipped = TextureCoordinates.createSphereUv(2, 2, true);
        for (int i = 0; i < normal.length; i += 2) {
            assertEquals(normal[i], flipped[i], EPS);
            assertEquals(1f, normal[i + 1] + flipped[i + 1], EPS);
        }
    }

    @Test
    public void connectorUvUsesEqualSectionBands() {
        float[] uv = TextureCoordinates.createConnectorUv(3, 2, false);
        assertEquals(0f, uv[1], EPS);
        assertEquals(1f / 3f, uv[7], EPS);
        assertEquals(2f / 3f, uv[13], EPS);
        assertEquals(1f, uv[19], EPS);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsZeroLongitudeSegments() {
        TextureCoordinates.createSphereUv(10, 0, false);
    }
}
