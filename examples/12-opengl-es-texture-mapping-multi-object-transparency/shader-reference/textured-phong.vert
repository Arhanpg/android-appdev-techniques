attribute vec3 aVertexPosition;
attribute vec3 aVertexNormal;
attribute vec2 aTextureCoordinate;

uniform mat4 uModelViewMatrix;
uniform mat4 uMVPMatrix;
uniform mat3 uNormalMatrix;

varying vec3 vPositionEye;
varying vec3 vNormalEye;
varying vec2 vTextureCoordinate;

void main() {
    vec4 positionEye =
        uModelViewMatrix * vec4(aVertexPosition, 1.0);

    vPositionEye = positionEye.xyz;
    vNormalEye = normalize(uNormalMatrix * aVertexNormal);
    vTextureCoordinate = aTextureCoordinate;

    gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);
}
