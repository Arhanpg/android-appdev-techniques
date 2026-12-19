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
