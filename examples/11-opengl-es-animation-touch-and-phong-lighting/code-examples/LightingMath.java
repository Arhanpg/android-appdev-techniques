package com.example.graphicslighting;

/**
 * Small CPU-side reference equations for the animation/lighting module.
 * These helpers make the core math independently testable without an EGL context.
 */
public final class LightingMath {
    private static final float EPSILON = 1.0e-6f;

    private LightingMath() { }

    public static float inverseSquareWeight(float distance, float sourceIntensity) {
        requireNonNegative(distance, "distance");
        requireNonNegative(sourceIntensity, "sourceIntensity");
        float distanceSquared = distance * distance;
        return sourceIntensity / Math.max(distanceSquared, EPSILON);
    }

    /** A(d) = 1 / (a + b*d + c*d*d). */
    public static float attenuation(float distance, float a, float b, float c) {
        requireNonNegative(distance, "distance");
        requireNonNegative(a, "constant attenuation");
        requireNonNegative(b, "linear attenuation");
        requireNonNegative(c, "quadratic attenuation");
        if (a == 0.0f && b == 0.0f && c == 0.0f) {
            throw new IllegalArgumentException("At least one attenuation coefficient must be positive");
        }

        float denominator = a + b * distance + c * distance * distance;
        return 1.0f / Math.max(denominator, EPSILON);
    }

    /** Lambert diffuse weight: max(dot(normalize(N), normalize(L)), 0). */
    public static float lambertDiffuse(float[] normal, float[] directionToLight) {
        float[] n = normalize3(normal);
        float[] l = normalize3(directionToLight);
        return Math.max(dot3(n, l), 0.0f);
    }

    /** Phong specular weight using R = reflect(-L, N). */
    public static float phongSpecular(
            float[] normal,
            float[] directionToLight,
            float[] directionToViewer,
            float shininess
    ) {
        if (Float.isNaN(shininess) || Float.isInfinite(shininess) || shininess <= 0.0f) {
            throw new IllegalArgumentException("shininess must be finite and positive");
        }

        float[] n = normalize3(normal);
        float[] l = normalize3(directionToLight);
        float[] v = normalize3(directionToViewer);

        float nDotL = Math.max(dot3(n, l), 0.0f);
        if (nDotL <= 0.0f) {
            return 0.0f;
        }

        float[] reflected = new float[] {
                2.0f * nDotL * n[0] - l[0],
                2.0f * nDotL * n[1] - l[1],
                2.0f * nDotL * n[2] - l[2]
        };
        reflected = normalize3(reflected);

        float rDotV = Math.max(dot3(reflected, v), 0.0f);
        return (float) Math.pow(rDotV, shininess);
    }

    public static float dot3(float[] lhs, float[] rhs) {
        requireVector3(lhs, "lhs");
        requireVector3(rhs, "rhs");
        return lhs[0] * rhs[0] + lhs[1] * rhs[1] + lhs[2] * rhs[2];
    }

    public static float[] normalize3(float[] vector) {
        requireVector3(vector, "vector");
        float lengthSquared = dot3(vector, vector);
        if (lengthSquared <= EPSILON) {
            throw new IllegalArgumentException("Cannot normalize a zero-length vector");
        }
        float inverseLength = 1.0f / (float) Math.sqrt(lengthSquared);
        return new float[] {
                vector[0] * inverseLength,
                vector[1] * inverseLength,
                vector[2] * inverseLength
        };
    }

    private static void requireVector3(float[] vector, String name) {
        if (vector == null || vector.length < 3) {
            throw new IllegalArgumentException(name + " must contain at least three components");
        }
        for (int i = 0; i < 3; i++) {
            if (Float.isNaN(vector[i]) || Float.isInfinite(vector[i])) {
                throw new IllegalArgumentException(name + " components must be finite");
            }
        }
    }

    private static void requireNonNegative(float value, String name) {
        if (Float.isNaN(value) || Float.isInfinite(value) || value < 0.0f) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }
}
