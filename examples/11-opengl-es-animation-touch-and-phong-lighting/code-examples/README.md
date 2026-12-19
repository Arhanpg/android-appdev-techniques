# CPU-side lighting equation examples

The classes in this folder isolate lighting equations from Android views and GLES state. That makes their inputs, expected ranges and edge cases easy to test.

## LightingMath.java

- inverseSquareWeight(distance, sourceIntensity) calculates sourceIntensity / distance² with a small denominator floor.
- attenuation(distance, a, b, c) calculates 1 / (a + b·distance + c·distance²).
- lambertDiffuse(normal, directionToLight) normalises both vectors, calculates their dot product and clamps negative values to zero.
- phongSpecular(normal, directionToLight, directionToViewer, shininess) calculates the Phong reflection-vector highlight.
- normalize3(vector) rejects a zero-length vector rather than generating NaN components.

All vector arguments are XYZ arrays. The lighting helpers expect direction vectors, not screen coordinates. The shader references use eye-space coordinates; callers should transform their vectors into the same space before comparing them.

## LightingMathTest.java

The JUnit tests cover:
- inverse-square falloff: doubling distance reduces the ideal point-source term to one quarter;
- polynomial attenuation with the example coefficients (1, 0.14, 0.07);
- Lambert response for aligned and back-facing vectors;
- a maximum Phong highlight when the reflected light and view directions align.

These tests verify the equations only. They do not test Android lifecycle, OpenGL shader compilation, buffer binding, rasterization or visual output.

## PhongLightingModel.java

A CPU-side implementation of the exact model used in the specular/Phong lesson:

- one global ambient contribution, evaluated once;
- each point light contributes an attenuated Lambert diffuse term;
- each point light contributes an attenuated Phong specular term;
- a back-facing light contributes neither direct term;
- all returned RGB values remain unclamped linear values so the caller can choose its display/tone-mapping policy.

The nested Material class stores base, ambient, diffuse and specular RGB coefficients plus shininess. The Light class stores eye-space position, diffuse/specular light colours and (a,b,c) attenuation coefficients.

Inputs passed to evaluate() must be expressed in one coordinate space. The corresponding GLSL reference uses eye space.

## MultiLightUniformData.java

Packs two point lights into contiguous float arrays matching the GLSL vec3 arrays. The positions must already be in eye space. An unused light slot is disabled with zero diffuse/specular colours and a safe constant attenuation denominator.

The two-light cap is deliberate: it keeps the sample conservative for the OpenGL ES 2.0 minimum fragment uniform budget. Query GL_MAX_FRAGMENT_UNIFORM_VECTORS and verify shader linking before increasing the cap on a particular device.

## New tests

- PhongLightingModelTest.java checks ambient being added once, accumulation of a second direct light, suppression of back-facing direct light, and a Lambert diffuse sample.
- MultiLightUniformDataTest.java checks packed vec3 layout, safe disabled slots and rejection beyond the shader's maximum.
- LightingMathTest.java continues to check inverse-square falloff, polynomial attenuation, Lambert response, Phong alignment and invalid inputs.

These CPU tests do not test Android view lifecycle, EGL context creation, GLSL compilation/linking, GPU rendering or visual appearance. Those still need to be validated in an Android build and emulator/device.
