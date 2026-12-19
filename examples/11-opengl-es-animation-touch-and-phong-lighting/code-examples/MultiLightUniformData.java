package com.example.graphicslighting;

/**
 * Packs point-light vectors into contiguous arrays for GLSL ES 1.00 uniforms.
 *
 * The multi-light reference shader deliberately supports two point lights
 * to stay within the OpenGL ES 2.0 minimum fragment-uniform budget.
 * All supplied positions must already be transformed into eye space.
 */
public final class MultiLightUniformData {
    public static final int MAX_POINT_LIGHTS = 2;

    private MultiLightUniformData() { }

    public static PackedLights pack(LightData... lights) {
        if (lights == null) {
            throw new IllegalArgumentException("lights must not be null");
        }
        if (lights.length > MAX_POINT_LIGHTS) {
            throw new IllegalArgumentException(
                    "This ES 2.0 reference supports at most "
                            + MAX_POINT_LIGHTS + " point lights"
            );
        }

        float[] positions = new float[MAX_POINT_LIGHTS * 3];
        float[] diffuse = new float[MAX_POINT_LIGHTS * 3];
        float[] specular = new float[MAX_POINT_LIGHTS * 3];
        float[] attenuation = new float[MAX_POINT_LIGHTS * 3];

        // A disabled light has zero diffuse/specular colour and safe
        // constant attenuation. It therefore adds no direct illumination.
        for (int i = 0; i < MAX_POINT_LIGHTS; i++) {
            attenuation[i * 3] = 1f;
            attenuation[i * 3 + 1] = 0f;
            attenuation[i * 3 + 2] = 0f;
        }

        for (int i = 0; i < lights.length; i++) {
            LightData light = lights[i];
            if (light == null) {
                throw new IllegalArgumentException("light entries must not be null");
            }

            copy3(light.positionEye, positions, i * 3);
            copy3(light.diffuseColor, diffuse, i * 3);
            copy3(light.specularColor, specular, i * 3);
            copy3(light.attenuation, attenuation, i * 3);
        }

        return new PackedLights(positions, diffuse, specular, attenuation);
    }

    public static final class LightData {
        public final float[] positionEye;
        public final float[] diffuseColor;
        public final float[] specularColor;
        public final float[] attenuation;

        public LightData(
                float[] positionEye,
                float[] diffuseColor,
                float[] specularColor,
                float[] attenuation
        ) {
            this.positionEye = copyAndValidate3(positionEye, "positionEye", false);
            this.diffuseColor = copyAndValidate3(diffuseColor, "diffuseColor", true);
            this.specularColor = copyAndValidate3(specularColor, "specularColor", true);
            this.attenuation = copyAndValidate3(attenuation, "attenuation", true);

            // A point light needs a positive attenuation denominator.
            LightingMath.attenuation(
                    0f,
                    this.attenuation[0],
                    this.attenuation[1],
                    this.attenuation[2]
            );
        }
    }

    public static final class PackedLights {
        public final float[] positionsEye;
        public final float[] diffuseColors;
        public final float[] specularColors;
        public final float[] attenuation;

        private PackedLights(
                float[] positionsEye,
                float[] diffuseColors,
                float[] specularColors,
                float[] attenuation
        ) {
            this.positionsEye = positionsEye;
            this.diffuseColors = diffuseColors;
            this.specularColors = specularColors;
            this.attenuation = attenuation;
        }
    }

    private static float[] copyAndValidate3(float[] source, String name, boolean nonNegative) {
        if (source == null || source.length < 3) {
            throw new IllegalArgumentException(name + " must contain three components");
        }

        float[] result = new float[] { source[0], source[1], source[2] };
        for (float value : result) {
            if (Float.isNaN(value) || Float.isInfinite(value)) {
                throw new IllegalArgumentException(name + " must contain finite values");
            }
            if (nonNegative && value < 0f) {
                throw new IllegalArgumentException(name + " must be non-negative");
            }
        }
        return result;
    }

    private static void copy3(float[] source, float[] destination, int offset) {
        destination[offset] = source[0];
        destination[offset + 1] = source[1];
        destination[offset + 2] = source[2];
    }
}
