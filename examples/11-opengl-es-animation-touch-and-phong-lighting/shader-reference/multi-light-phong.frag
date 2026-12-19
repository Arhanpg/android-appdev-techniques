precision mediump float;

#define MAX_POINT_LIGHTS 4

varying vec3 vPositionEye;
varying vec3 vNormalEye;
varying vec4 vMaterialColor;

uniform vec3 uAmbientLightColor;
uniform vec3 uKa;
uniform vec3 uKd;
uniform vec3 uKs;
uniform float uShininess;

// Every light position is in eye space.
// Each attenuation vector is (constant, linear, quadratic).
uniform vec3 uLightPositionsEye[MAX_POINT_LIGHTS];
uniform vec3 uLightDiffuseColors[MAX_POINT_LIGHTS];
uniform vec3 uLightSpecularColors[MAX_POINT_LIGHTS];
uniform vec3 uLightAttenuation[MAX_POINT_LIGHTS];

void main() {
    vec3 N = normalize(vNormalEye);
    vec3 V = normalize(-vPositionEye);

    // The lesson model adds one global ambient term outside the light sum.
    vec3 ambient =
        vMaterialColor.rgb * uKa * uAmbientLightColor;

    vec3 directLighting = vec3(0.0);

    // A compile-time fixed loop is suitable for GLSL ES 1.00 drivers.
    // Disable unused slots by setting their diffuse/specular colours to zero.
    for (int i = 0; i < MAX_POINT_LIGHTS; ++i) {
        vec3 toLight = uLightPositionsEye[i] - vPositionEye;
        float lightDistance = length(toLight);
        vec3 L = toLight / max(lightDistance, 0.0001);

        vec3 attenuationCoefficients = uLightAttenuation[i];
        float denominator =
            attenuationCoefficients.x
            + attenuationCoefficients.y * lightDistance
            + attenuationCoefficients.z * lightDistance * lightDistance;

        float attenuation = 1.0 / max(denominator, 0.0001);
        float nDotL = max(dot(N, L), 0.0);

        if (nDotL > 0.0) {
            vec3 diffuse =
                vMaterialColor.rgb
                * uKd
                * uLightDiffuseColors[i]
                * nDotL;

            vec3 R = reflect(-L, N);
            float rDotV = max(dot(R, V), 0.0);
            float specularWeight = pow(rDotV, uShininess);

            vec3 specular =
                uKs
                * uLightSpecularColors[i]
                * specularWeight;

            directLighting += attenuation * (diffuse + specular);
        }
    }

    vec3 finalColor = ambient + directLighting;
    gl_FragColor = vec4(finalColor, vMaterialColor.a);
}
