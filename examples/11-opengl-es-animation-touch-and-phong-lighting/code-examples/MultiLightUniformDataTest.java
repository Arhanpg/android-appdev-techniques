package com.example.graphicslighting;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MultiLightUniformDataTest {
    private static final float EPS = 1.0e-6f;

    @Test
    public void packsTwoLightsAsContiguousVec3Arrays() {
        MultiLightUniformData.PackedLights packed = MultiLightUniformData.pack(
                new MultiLightUniformData.LightData(
                        new float[] {1f, 2f, 3f},
                        new float[] {1f, 0f, 0f},
                        new float[] {0.5f, 0.5f, 0.5f},
                        new float[] {1f, 0.1f, 0.01f}
                ),
                new MultiLightUniformData.LightData(
                        new float[] {-1f, 0f, 4f},
                        new float[] {0f, 1f, 0f},
                        new float[] {1f, 1f, 1f},
                        new float[] {1f, 0.2f, 0.03f}
                )
        );

        assertEquals(1f, packed.positionsEye[0], EPS);
        assertEquals(3f, packed.positionsEye[2], EPS);
        assertEquals(-1f, packed.positionsEye[3], EPS);
        assertEquals(4f, packed.positionsEye[5], EPS);
        assertEquals(1f, packed.diffuseColors[0], EPS);
        assertEquals(1f, packed.diffuseColors[4], EPS);
        assertEquals(0.03f, packed.attenuation[5], EPS);
    }

    @Test
    public void unusedLightSlotIsDisabledSafely() {
        MultiLightUniformData.PackedLights packed = MultiLightUniformData.pack(
                new MultiLightUniformData.LightData(
                        new float[] {0f, 1f, 2f},
                        new float[] {1f, 1f, 1f},
                        new float[] {1f, 1f, 1f},
                        new float[] {1f, 0f, 0f}
                )
        );

        assertEquals(0f, packed.diffuseColors[3], EPS);
        assertEquals(0f, packed.specularColors[3], EPS);
        assertEquals(1f, packed.attenuation[3], EPS);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsMoreThanShaderMaximum() {
        MultiLightUniformData.pack(
                new MultiLightUniformData.LightData(
                        new float[] {0f, 0f, 1f},
                        new float[] {1f, 1f, 1f},
                        new float[] {1f, 1f, 1f},
                        new float[] {1f, 0f, 0f}
                ),
                new MultiLightUniformData.LightData(
                        new float[] {0f, 0f, 2f},
                        new float[] {1f, 1f, 1f},
                        new float[] {1f, 1f, 1f},
                        new float[] {1f, 0f, 0f}
                ),
                new MultiLightUniformData.LightData(
                        new float[] {0f, 0f, 3f},
                        new float[] {1f, 1f, 1f},
                        new float[] {1f, 1f, 1f},
                        new float[] {1f, 0f, 0f}
                )
        );
    }
}
