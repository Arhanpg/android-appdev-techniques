package com.bennyplo.designgraphicswithopengl;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PyramidMeshTest {
    private static final float EPS = 1.0e-6f;

    @Test
    public void positionAndUvArraysDescribeTwelveVertices() {
        assertEquals(12, PyramidMesh.VERTICES.length / 3);
        assertEquals(12, PyramidMesh.UVS.length / 2);
        assertEquals(12, PyramidMesh.VERTEX_COUNT);
    }

    @Test
    public void eachFacePlacesImageTopCentreAtApex() {
        for (int face = 0; face < PyramidMesh.FACE_COUNT; face++) {
            int uvIndex = face * 6;
            assertEquals(0.5f, PyramidMesh.UVS[uvIndex], EPS);
            assertEquals(0.0f, PyramidMesh.UVS[uvIndex + 1], EPS);

            int vertexIndex = face * 9;
            assertEquals(0.0f, PyramidMesh.VERTICES[vertexIndex], EPS);
            assertEquals(1.0f, PyramidMesh.VERTICES[vertexIndex + 1], EPS);
            assertEquals(0.0f, PyramidMesh.VERTICES[vertexIndex + 2], EPS);
        }
    }

    @Test
    public void firstThreeFacesMapBottomCornersLeftToRight() {
        for (int face = 0; face < 3; face++) {
            int uvIndex = face * 6;
            assertEquals(0.0f, PyramidMesh.UVS[uvIndex + 2], EPS);
            assertEquals(1.0f, PyramidMesh.UVS[uvIndex + 3], EPS);
            assertEquals(1.0f, PyramidMesh.UVS[uvIndex + 4], EPS);
            assertEquals(1.0f, PyramidMesh.UVS[uvIndex + 5], EPS);
        }
    }

    @Test
    public void leftFaceUvOrderFollowsItsBaseVertexOrder() {
        int i = 18;
        assertEquals(0.5f, PyramidMesh.UVS[i], EPS);
        assertEquals(0.0f, PyramidMesh.UVS[i + 1], EPS);
        assertEquals(1.0f, PyramidMesh.UVS[i + 2], EPS);
        assertEquals(1.0f, PyramidMesh.UVS[i + 3], EPS);
        assertEquals(0.0f, PyramidMesh.UVS[i + 4], EPS);
        assertEquals(1.0f, PyramidMesh.UVS[i + 5], EPS);
    }

    @Test
    public void baseVerticesLieOnYMinusOnePlane() {
        for (int vertex = 0; vertex < PyramidMesh.VERTEX_COUNT; vertex++) {
            int i = vertex * 3;
            float y = PyramidMesh.VERTICES[i + 1];
            if (Math.abs(y - 1.0f) > EPS) {
                assertEquals(-1.0f, y, EPS);
            }
        }
    }
}
