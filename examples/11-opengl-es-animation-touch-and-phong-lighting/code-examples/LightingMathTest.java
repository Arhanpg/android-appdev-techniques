package com.example.graphicslighting;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class LightingMathTest {
    private static final float EPS = 1.0e-5f;

    @Test
    public void inverseSquareIntensityFallsByFourAtDoubleDistance() {
        float near = LightingMath.inverseSquareWeight(2.0f, 10.0f);
        float far = LightingMath.inverseSquareWeight(4.0f, 10.0f);
        assertEquals(2.5f, near, EPS);
        assertEquals(0.625f, far, EPS);
        assertEquals(near / 4.0f, far, EPS);
    }

    @Test
    public void polynomialAttenuationUsesConstantLinearAndQuadraticTerms() {
        float value = LightingMath.attenuation(2.0f, 1.0f, 0.14f, 0.07f);
        assertEquals(1.0f / 1.56f, value, EPS);
        assertEquals(1.0f, LightingMath.attenuation(0.0f, 1.0f, 0.14f, 0.07f), EPS);
    }

    @Test
    public void lambertIsOneForAlignedVectors() {
        assertEquals(
                1.0f,
                LightingMath.lambertDiffuse(
                        new float[] {0f, 0f, 1f},
                        new float[] {0f, 0f, 1f}
                ),
                EPS
        );
    }

    @Test
    public void lambertClampsBackFacingLightToZero() {
        assertEquals(
                0.0f,
                LightingMath.lambertDiffuse(
                        new float[] {0f, 0f, 1f},
                        new float[] {0f, 0f, -1f}
                ),
                EPS
        );
    }

    @Test(expected = IllegalArgumentException.class)
    public void normalizeRejectsZeroLengthNormal() {
        LightingMath.normalize3(new float[] {0f, 0f, 0f});
    }

    @Test(expected = IllegalArgumentException.class)
    public void attenuationRejectsAllZeroCoefficients() {
        LightingMath.attenuation(2f, 0f, 0f, 0f);
    }

    @Test
    public void phongHighlightIsMaximumWhenReflectionAndViewAlign() {
        assertEquals(
                1.0f,
                LightingMath.phongSpecular(
                        new float[] {0f, 0f, 1f},
                        new float[] {0f, 0f, 1f},
                        new float[] {0f, 0f, 1f},
                        32.0f
                ),
                EPS
        );
    }
}
