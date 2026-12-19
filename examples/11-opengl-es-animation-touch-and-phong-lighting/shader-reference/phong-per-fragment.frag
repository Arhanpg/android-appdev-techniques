precision mediump float;

varying vec3 vPositionEye;
varying vec3 vNormalEye;
varying vec4 vColor;

uniform vec3 uLightPositionEye;
uniform vec3 uAmbientColor;
uniform vec4 uDiffuseColor;
uniform vec4 uSpecularColor;
uniform vec3 uAttenuation;       // (constant, linear, quadratic)
uniform float uMaterialShininess;

void main() {
    vec3 toLight = uLightPositionEye - vPositionEye;
    float lightDistance = length(toLight);
    vec3 L = toLight / max(lightDistance, 0.0001);

    vec3 N = normalize(vNormalEye);
    vec3 V = normalize(-vPositionEye);

    float attenuationDenominator =
        uAttenuation.x
        + uAttenuation.y * lightDistance
        + uAttenuation.z * lightDistance * lightDistance;

    float attenuation =
        1.0 / max(attenuationDenominator, 0.0001);

    float nDotL = max(dot(N, L), 0.0);

    vec3 ambient =
        vColor.rgb * uAmbientColor;

    vec3 diffuse =
        vColor.rgb * uDiffuseColor.rgb
        * nDotL * attenuation;

    vec3 specular = vec3(0.0);
    if (nDotL > 0.0) {
        vec3 R = reflect(-L, N);
        float specularWeight =
            pow(max(dot(R, V), 0.0), uMaterialShininess);
        specular =
            uSpecularColor.rgb * specularWeight * attenuation;
    }

    vec3 finalRgb = ambient + diffuse + specular;
    gl_FragColor = vec4(finalRgb, vColor.a);
}
