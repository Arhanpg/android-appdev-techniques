attribute vec3 aVertexPosition;
attribute vec3 aVertexNormal;
attribute vec4 aVertexColor;

uniform mat4 uModelViewMatrix;
uniform mat4 uMVPMatrix;
uniform mat3 uNormalMatrix;

varying vec3 vPositionEye;
varying vec3 vNormalEye;
varying vec4 vMaterialColor;

void main() {
    vec4 positionEye =
        uModelViewMatrix * vec4(aVertexPosition, 1.0);

    vPositionEye = positionEye.xyz;
    vNormalEye = normalize(uNormalMatrix * aVertexNormal);
    vMaterialColor = aVertexColor;

    // Projection is reserved for clip-space positioning.
    gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);
}
