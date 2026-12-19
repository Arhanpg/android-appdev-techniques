attribute vec3 aVertexPosition;
attribute vec4 aVertexColor;

uniform mat4 uModelViewMatrix;
uniform mat4 uMVPMatrix;
uniform vec3 uPointLightPositionEye;
uniform float uPointLightIntensity;

varying vec4 vColor;
varying float vPointLightWeighting;

void main() {
    vec4 positionEye = uModelViewMatrix * vec4(aVertexPosition, 1.0);
    vec3 lightDelta = uPointLightPositionEye - positionEye.xyz;
    float distanceSquared = max(dot(lightDelta, lightDelta), 0.0001);

    // Distance-only illustration: deliberately no Lambert normal term yet.
    vPointLightWeighting = uPointLightIntensity / distanceSquared;
    vColor = aVertexColor;
    gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);
}
