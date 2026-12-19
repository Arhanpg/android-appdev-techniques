package com.example.graphicslighting;

/**
 * CPU reference for the classic Phong model with one global ambient term
 * and zero or more attenuated point lights.
 *
 * This class is intentionally independent of Android and GLES. The GLSL
 * equivalent lives in shader-reference/multi-light-phong.frag.
 *
 * All positions and directions passed to evaluate() must use one coordinate
 * space. The companion GLSL uses eye space.
 */
public final class PhongLightingModel {
    private static final float EPSILON = 1.0e-6f;

    private PhongLightingModel() { }

    /**
     * Returns an unclamped linear RGB result. The caller decides how to
     * tone-map/clamp the result for its framebuffer.
     */
    public static float[] evaluate(
            float[] position,
            float[] normal,
            float[] directionToViewer,
            Material material,
            float[] ambientLightColor,
            Light... lights
    ) {
        requireVector3(position, "position");
        float[] n = LightingMath.normalize3(normal);
        float[] v = LightingMath.normalize3(directionToViewer);

        if (material == null) {
            throw new IllegalArgumentException("material must not be null");
        }
        requireColor(ambientLightColor, "ambientLightColor");
        if (lights == null) {
            throw new IllegalArgumentException("lights must not be null");
        }

        // The model described in the lecture adds global ambient once,
        // outside the summation over direct point lights.
        float[] result = multiply(
                material.baseColor,
                multiply(material.ambient, ambientLightColor)
        );

        for (Light light : lights) {
            if (light == null) {
                throw new IllegalArgumentException("light entries must not be null");
            }

            float[] toLight = subtract(light.position, position);
            float distanceSquared = LightingMath.dot3(toLight, toLight);
            if (distanceSquared <= EPSILON) {
                // Direction to a light colocated with the surface point is undefined.
                continue;
            }

            float distance = (float) Math.sqrt(distanceSquared);
            float[] l = scale(toLight, 1.0f / distance);
            float nDotL = Math.max(LightingMath.dot3(n, l), 0.0f);

            // A light behind the surface contributes neither direct diffuse
            // nor direct specular reflection in this classic local model.
            if (nDotL <= 0.0f) {
                continue;
            }

            float attenuation = LightingMath.attenuation(
                    distance,
                    light.attenuation[0],
                    light.attenuation[1],
                    light.attenuation[2]
            );

            float diffuseWeight = attenuation * nDotL;
            float[] diffuse = scale(
                    multiply(
                            material.baseColor,
                            multiply(material.diffuse, light.diffuseColor)
                    ),
                    diffuseWeight
            );

            float specularWeight = attenuation * LightingMath.phongSpecular(
                    n,
                    l,
                    v,
                    material.shininess
            );
            float[] specular = scale(
                    multiply(material.specular, light.specularColor),
                    specularWeight
            );

            result = add(result, add(diffuse, specular));
        }

        return result;
    }

    public static final class Material {
        public final float[] baseColor;
        public final float[] ambient;
        public final float[] diffuse;
        public final float[] specular;
        public final float shininess;

        public Material(
                float[] baseColor,
                float[] ambient,
                float[] diffuse,
                float[] specular,
                float shininess
        ) {
            this.baseColor = copyColor(baseColor, "baseColor");
            this.ambient = copyColor(ambient, "ambient");
            this.diffuse = copyColor(diffuse, "diffuse");
            this.specular = copyColor(specular, "specular");

            if (Float.isNaN(shininess) || Float.isInfinite(shininess) || shininess <= 0f) {
                throw new IllegalArgumentException("shininess must be finite and positive");
            }
            this.shininess = shininess;
        }
    }

    public static final class Light {
        public final float[] position;
        public final float[] diffuseColor;
        public final float[] specularColor;
        public final float[] attenuation;

        public Light(
                float[] position,
                float[] diffuseColor,
                float[] specularColor,
                float[] attenuation
        ) {
            this.position = copyVector(position, "position");
            this.diffuseColor = copyColor(diffuseColor, "diffuseColor");
            this.specularColor = copyColor(specularColor, "specularColor");

            if (attenuation == null || attenuation.length < 3) {
                throw new IllegalArgumentException("attenuation must contain (a,b,c)");
            }
            this.attenuation = new float[] {
                    attenuation[0], attenuation[1], attenuation[2]
            };

            // Validate all coefficients and prevent an all-zero denominator.
            LightingMath.attenuation(0f,
                    this.attenuation[0],
                    this.attenuation[1],
                    this.attenuation[2]);
        }
    }

    private static float[] copyVector(float[] value, String name) {
        requireVector3(value, name);
        return new float[] { value[0], value[1], value[2] };
    }

    private static float[] copyColor(float[] value, String name) {
        requireColor(value, name);
        return new float[] { value[0], value[1], value[2] };
    }

    private static void requireVector3(float[] value, String name) {
        if (value == null || value.length < 3) {
            throw new IllegalArgumentException(name + " must contain at least three components");
        }
        for (int i = 0; i < 3; i++) {
            if (Float.isNaN(value[i]) || Float.isInfinite(value[i])) {
                throw new IllegalArgumentException(name + " components must be finite");
            }
        }
    }

    private static void requireColor(float[] value, String name) {
        requireVector3(value, name);
        for (int i = 0; i < 3; i++) {
            if (value[i] < 0f) {
                throw new IllegalArgumentException(name + " components must be non-negative");
            }
        }
    }

    private static float[] add(float[] a, float[] b) {
        return new float[] { a[0] + b[0], a[1] + b[1], a[2] + b[2] };
    }

    private static float[] subtract(float[] a, float[] b) {
        return new float[] { a[0] - b[0], a[1] - b[1], a[2] - b[2] };
    }

    private static float[] multiply(float[] a, float[] b) {
        return new float[] { a[0] * b[0], a[1] * b[1], a[2] * b[2] };
    }

    private static float[] scale(float[] value, float factor) {
        return new float[] {
                value[0] * factor,
                value[1] * factor,
                value[2] * factor
        };
    }
}
