package com.example.graphicslighting;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class PhongLightingModelTest {
    private static final float EPS = 1.0e-5f;

    private static PhongLightingModel.Material material(
            float[] ambient, float[] diffuse, float[] specular, float shininess) {
        return new PhongLightingModel.Material(
                new float[] {1f, 1f, 1f},
                ambient,
                diffuse,
                specular,
                shininess
        );
    }

    private static PhongLightingModel.Light whiteLight(float z) {
        return new PhongLightingModel.Light(
                new float[] {0f, 0f, z},
                new float[] {1f, 1f, 1f},
                new float[] {1f, 1f, 1f},
                new float[] {1f, 0f, 0f}
        );
    }

    @Test
    public void ambientContributionExistsWithoutPointLights() {
        float[] result = PhongLightingModel.evaluate(
                new float[] {0f, 0f, 0f},
                new float[] {0f, 0f, 1f},
                new float[] {0f, 0f, 1f},
                material(
                        new float[] {0.2f, 0.4f, 0.6f},
                        new float[] {0f, 0f, 0f},
                        new float[] {0f, 0f, 0f},
                        16f
                ),
                new float[] {0.5f, 0.5f, 0.5f}
        );

        assertEquals(0.1f, result[0], EPS);
        assertEquals(0.2f, result[1], EPS);
        assertEquals(0.3f, result[2], EPS);
    }

    @Test
    public void aSecondIdenticalPointLightAddsDirectLightButNotGlobalAmbientAgain() {
        PhongLightingModel.Material material = material(
                new float[] {0.2f, 0.2f, 0.2f},
                new float[] {0f, 0f, 0f},
                new float[] {0.5f, 0.5f, 0.5f},
                16f
        );

        float[] ambient = new float[] {0.5f, 0.5f, 0.5f};
        float[] position = new float[] {0f, 0f, 0f};
        float[] normal = new float[] {0f, 0f, 1f};
        float[] viewer = new float[] {0f, 0f, 1f};

        float[] oneLight = PhongLightingModel.evaluate(
                position, normal, viewer, material, ambient, whiteLight(1f)
        );
        float[] twoLights = PhongLightingModel.evaluate(
                position, normal, viewer, material, ambient,
                whiteLight(1f), whiteLight(1f)
        );

        // Ambient = 0.2 * 0.5 = 0.1; one specular source adds 0.5.
        assertEquals(0.6f, oneLight[0], EPS);
        // The second direct source adds another 0.5; ambient remains 0.1.
        assertEquals(1.1f, twoLights[0], EPS);
    }

    @Test
    public void backFacingLightDoesNotContributeDirectDiffuseOrSpecular() {
        PhongLightingModel.Light behind = new PhongLightingModel.Light(
                new float[] {0f, 0f, -1f},
                new float[] {1f, 1f, 1f},
                new float[] {1f, 1f, 1f},
                new float[] {1f, 0f, 0f}
        );

        float[] result = PhongLightingModel.evaluate(
                new float[] {0f, 0f, 0f},
                new float[] {0f, 0f, 1f},
                new float[] {0f, 0f, 1f},
                material(
                        new float[] {0f, 0f, 0f},
                        new float[] {1f, 1f, 1f},
                        new float[] {1f, 1f, 1f},
                        24f
                ),
                new float[] {0f, 0f, 0f},
                behind
        );

        assertEquals(0f, result[0], EPS);
        assertEquals(0f, result[1], EPS);
        assertEquals(0f, result[2], EPS);
    }

    @Test
    public void diffuseContributionUsesLambertCosineAndAttenuation() {
        PhongLightingModel.Light light = new PhongLightingModel.Light(
                new float[] {0f, 0f, 2f},
                new float[] {1f, 1f, 1f},
                new float[] {0f, 0f, 0f},
                new float[] {1f, 0f, 0f}
        );

        float[] result = PhongLightingModel.evaluate(
                new float[] {0f, 0f, 0f},
                new float[] {0f, 0f, 1f},
                new float[] {0f, 0f, 1f},
                material(
                        new float[] {0f, 0f, 0f},
                        new float[] {0.5f, 0.5f, 0.5f},
                        new float[] {0f, 0f, 0f},
                        16f
                ),
                new float[] {0f, 0f, 0f},
                light
        );

        assertEquals(0.5f, result[0], EPS);
    }
}
