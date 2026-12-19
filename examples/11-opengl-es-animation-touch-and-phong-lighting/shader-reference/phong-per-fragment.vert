attribute vec3 aVertexPosition;
attribute vec3 aVertexNormal;
attribute vec4 aVertexColor;

uniform mat4 uModelViewMatrix;
uniform mat4 uMVPMatrix;
uniform mat3 uNormalMatrix;

varying vec3 vPositionEye;
varying vec3 vNormalEye;
varying vec4 vColor;

void main() {
    vec4 positionEye =
        uModelViewMatrix * vec4(aVertexPosition, 1.0);

    vPositionEye = positionEye.xyz;
    vNormalEye = normalize(uNormalMatrix * aVertexNormal);
    vColor = aVertexColor;

    // Projection is used only for clip-space position.
    gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);
}
