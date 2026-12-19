precision mediump float;

varying vec2 vTextureCoordinate;
uniform sampler2D uTextureSampler;

void main() {
    vec4 texel = texture2D(uTextureSampler, vTextureCoordinate);

    // Pixels in the removed image background have alpha near zero.
    // discard prevents those pixels from writing colour or depth.
    if (texel.a < 0.1) {
        discard;
    }

    gl_FragColor = texel;
}
