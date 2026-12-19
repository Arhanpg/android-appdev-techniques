precision mediump float;

varying vec3 vPositionEye;
varying vec3 vNormalEye;
varying vec2 vTextureCoordinate;

uniform sampler2D uTextureSampler;
uniform bool uUseTexture;
uniform vec4 uMaterialColor;

uniform vec3 uLightPositionEye;
uniform vec3 uAmbientColor;
uniform vec3 uDiffuseLightColor;
uniform vec3 uSpecularLightColor;
uniform vec3 uMaterialSpecular;
uniform float uShininess;
uniform vec3 uAttenuation;

void main() {
    vec4 baseColor = uMaterialColor;
    if (uUseTexture) {
        baseColor = texture2D(uTextureSampler, vTextureCoordinate);
    }

    vec3 toLight = uLightPositionEye - vPositionEye;
    float distanceToLight = length(toLight);
    vec3 L = toLight / max(distanceToLight, 0.0001);
    vec3 N = normalize(vNormalEye);
    vec3 V = normalize(-vPositionEye);

    float denominator =
        uAttenuation.x
        + uAttenuation.y * distanceToLight
        + uAttenuation.z * distanceToLight * distanceToLight;
    float attenuation = 1.0 / max(denominator, 0.0001);

    float nDotL = max(dot(N, L), 0.0);
    vec3 ambient = baseColor.rgb * uAmbientColor;
    vec3 diffuse = baseColor.rgb * uDiffuseLightColor * nDotL * attenuation;

    vec3 specular = vec3(0.0);
    if (nDotL > 0.0) {
        vec3 R = reflect(-L, N);
        float highlight = pow(max(dot(R, V), 0.0), uShininess);
        specular = uMaterialSpecular * uSpecularLightColor * highlight * attenuation;
    }

    // Preserve texture alpha so the renderer's blending pass can use it.
    gl_FragColor = vec4(ambient + diffuse + specular, baseColor.a);
}
